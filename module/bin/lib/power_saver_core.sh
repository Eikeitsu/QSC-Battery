#!/system/bin/sh
# power_saver: conf / logging helpers
# 省电：自适应轮询间隔 + 未插电快路径判定
# 设计目标：不插电时把主循环从「每 3 秒 fork 一次 qsc_switch」降到
# 「每 N 秒读一个 online 文件」，且全程不产生子进程。

QSC_PS_CONF_LOADED=0
QSC_PS_WAKE_COUNT=0
QSC_PS_LAST_WAKE_REASON=""
QSC_PS_PARK_WAKES=0
QSC_PS_HB_WRITES=0
QSC_PS_LAST_PARK_SEC=0
QSC_PS_WAIT_FAILURES=0
QSC_PS_WAIT_NEXT_RETRY=0
QSC_PS_NATIVE_MODE=""
QSC_PS_DESC_WRITES=0
# 省电诊断计数（仅 diagnostic_on 时落盘；默认路径只占内存）
QSC_PS_SLEEP_SEC_SUM=0
QSC_PS_SLEEP_COUNT=0
QSC_PS_DESC_IDLE_SKIPS=0
QSC_PS_VIEWER_HITS=0
QSC_PS_STAT_PERIOD_START=0
QSC_PS_STAT_CAP_START=""
QSC_PS_STAT_MA_SUM=0
QSC_PS_STAT_MA_N=0

# 仅在用户开启 debug_on 时落盘；默认路径不增加日志写入。
# 签名与 qsc_log_once 相同（key level msg），但 debug 下每轮都打，便于排障。
qsc_ps_dbg() {
	qsc_debug_enabled || return 0
	_qsc_ps_dbg_k="$1"
	_qsc_ps_dbg_l="$2"
	shift 2
	qsc_log "$_qsc_ps_dbg_l" "[$_qsc_ps_dbg_k] $*"
}

qsc_ps_native_impl_label() {
	case "$(cat "$DATADIR/native_impl_used" 2>/dev/null | tr -d ' \r\n')" in
		c|C) echo "C" ;;
		rust|Rust) echo "Rust" ;;
		*) echo "未知" ;;
	esac
}

# 服务启动时写一条 INFO，WebUI 日志页默认可见。
qsc_ps_log_startup() {
	local mode impl
	if [ ! -x "$BINDIR/qscd" ]; then
		qsc_log info "事件等待器未安装，主循环使用定时轮询"
		return 0
	fi
	impl="$(qsc_ps_native_impl_label)"
	mode="wait-event"
	qsc_ps_watch_supported && mode="watch"
	qsc_log info "事件等待器已启用（${impl} 版，${mode}）"
}

qsc_ps_native_parse_stderr() {
	local file="$1"
	QSC_PS_NATIVE_WAKE=""
	QSC_PS_NATIVE_ERROR=""
	[ -n "$file" ] && [ -f "$file" ] || return 0
	QSC_PS_NATIVE_WAKE="$(awk -F= '/wake=/{print $2; exit}' "$file" 2>/dev/null | tr -d ' \r\n')"
	QSC_PS_NATIVE_ERROR="$(awk -F= '/reason=/{print $2; exit}' "$file" 2>/dev/null | tr -d ' \r\n')"
}

qsc_ps_log_native_wake() {
	local wake="${QSC_PS_NATIVE_WAKE:-ok}"
	local mode="${QSC_PS_NATIVE_MODE:-wait}"
	local human="" msg
	case "$wake" in
		event|ok) human="收到供电变化，开始检查" ;;
		timeout) human="等待超时，按计划检查" ;;
		# 稳态超时本就是计划内巡检，勿写成「被叫醒」以免排障误读
		maintain_stable) human="维持稳态，按计划巡检" ;;
		maintain_need) human="维持需复评" ;;
		*) human="被叫醒（原因：$wake）" ;;
	esac
	msg="${mode}: ${human}"
	qsc_ps_record_wake "${mode}: ${wake}"
	# 详细调试时落盘；字面量 "qscd ${msg}" 为热更新契约冻结格式
	qsc_debug_enabled || return 0
	qsc_log debug "qscd ${msg}"
}

qsc_ps_record_wake() {
	QSC_PS_WAKE_COUNT=$((QSC_PS_WAKE_COUNT + 1))
	QSC_PS_LAST_WAKE_REASON="$1"
	# DeepPark 驻停期间的唤醒单独计数，便于一夜对照
	case "${QSC_PS_MODE:-}" in
		deep|screen_off)
			QSC_PS_PARK_WAKES=$((${QSC_PS_PARK_WAKES:-0} + 1))
			;;
	esac
}

# 无 fork 读取单行文件；成功置 QSC_PS_VAL
qsc_ps_read() {
	QSC_PS_VAL=""
	[ -r "$1" ] || return 1
	# sysfs 单行节点：read 内建即可，read 失败但已读到内容也算成功
	IFS= read -r QSC_PS_VAL <"$1" 2>/dev/null
	[ -n "$QSC_PS_VAL" ]
}

# 配置内容指纹（cksum）：避免 Magisk 刷新 module.prop / 挂载抖动导致 mtime 变新却内容未变，
# 从而每轮误报「已重载配置」。
qsc_ps_conf_fingerprint() {
	local power="$1" conf="$2" notify="${3:-${NOTIFY_CONF:-}}" fp=""
	if [ -f "$power" ]; then
		fp="p:$(cksum "$power" 2>/dev/null | awk '{print $1"-"$2}')"
	else
		fp="p:-"
	fi
	if [ -f "$conf" ]; then
		fp="${fp}|c:$(cksum "$conf" 2>/dev/null | awk '{print $1"-"$2}')"
	else
		fp="${fp}|c:-"
	fi
	if [ -n "$notify" ] && [ -f "$notify" ]; then
		fp="${fp}|n:$(cksum "$notify" 2>/dev/null | awk '{print $1"-"$2}')"
	else
		fp="${fp}|n:-"
	fi
	printf '%s\n' "$fp"
}

# 解析 power.conf（省电键）+ config.conf（停充/温控阈值，供 watch 使用）
# 哨兵：内容指纹 .conf_fingerprint；或 data/conf_reload_req（App/WebUI 保存 bump）
# 未变则立刻返回，不重读全文。QSC_PS_CONF_RELOADED=1 表示本轮确实重载了。
qsc_ps_load_conf() {
	local fp_file="$DATADIR/.conf_fingerprint"
	local bump="$DATADIR/conf_reload_req"
	local power="${POWER_CONF:-$CONFDIR/power.conf}"
	local conf="${CONF:-}"
	local notify="${NOTIFY_CONF:-$CONFDIR/notify.conf}"
	local line k v
	local need=0
	local was_loaded="${QSC_PS_CONF_LOADED:-0}"
	local fp_now fp_old conf_sig

	QSC_PS_CONF_RELOADED=0
	fp_now="$(qsc_ps_conf_fingerprint "$power" "$conf" "$notify")"

	if [ -f "$bump" ]; then
		need=1
		rm -f "$bump" 2>/dev/null || true
	elif [ "$QSC_PS_CONF_LOADED" != "1" ]; then
		need=1
	elif [ ! -f "$fp_file" ]; then
		need=1
	else
		IFS= read -r fp_old <"$fp_file" 2>/dev/null || fp_old=
		[ "$fp_now" = "$fp_old" ] || need=1
	fi
	[ "$need" = "1" ] || return 0

	QSC_PS_CONF_RELOADED=1

	QSC_PS_ENABLE=1
	QSC_PS_IDLE=90
	QSC_PS_IDLE_NATIVE=1800
	QSC_PS_PLUGGED=15
	QSC_PS_PLUGGED_NATIVE=90
	QSC_PS_STOP=101
	QSC_PS_TEMP_ON=1
	QSC_PS_TEMP_STOP=999
	QSC_PS_NEAR=3
	QSC_PS_LOOP=3
	QSC_PS_MAINTAIN=30
	QSC_PS_NATIVE=1
	QSC_PS_PROFILE=balanced
	QSC_PS_SCREEN_OFF_SAVER=1
	QSC_PS_NIGHT_SAVER=1
	QSC_PS_DEEP_ENABLE=1
	QSC_PS_DEEP_AFTER=600
	QSC_PS_DEEP_IDLE=3600
	# deep_full_gap / FULL_MAX_GAP：兼容读写；未插电策略已不强制满轮
	QSC_PS_DEEP_FULL_GAP=7200
	QSC_PS_HB_SEC=600
	QSC_PS_SCREEN_DUMPSYS=0
	QSC_PS_SCREEN_OFF_ENTER=90
	QSC_PS_IDLE_NATIVE_SET=0
	QSC_PS_DEEP_IDLE_SET=0
	QSC_PS_HB_SET=0
	QSC_PS_FULL_MAX_GAP=1800

	QSC_PS_CONF_LOADED=1

	# 1) power.conf
	if [ -f "$power" ]; then
		while IFS= read -r line || [ -n "$line" ]; do
			case "$line" in
				\#*|"") continue ;;
				*=*) ;;
				*) continue ;;
			esac
			k="${line%%=*}"
			v="${line#*=}"
			case "$k" in
				power_saver) QSC_PS_ENABLE="$v" ;;
				power_profile) QSC_PS_PROFILE="$v" ;;
				screen_off_saver) QSC_PS_SCREEN_OFF_SAVER="$v" ;;
				night_saver) QSC_PS_NIGHT_SAVER="$v" ;;
				deep_idle_enable) QSC_PS_DEEP_ENABLE="$v" ;;
				deep_after_sec) QSC_PS_DEEP_AFTER="$v" ;;
				deep_idle_sec) QSC_PS_DEEP_IDLE="$v"; QSC_PS_DEEP_IDLE_SET=1 ;;
				deep_full_gap_sec) QSC_PS_DEEP_FULL_GAP="$v" ;;
				heartbeat_sec) QSC_PS_HB_SEC="$v"; QSC_PS_HB_SET=1 ;;
				screen_probe_dumpsys) QSC_PS_SCREEN_DUMPSYS="$v" ;;
				screen_off_enter_sec) QSC_PS_SCREEN_OFF_ENTER="$v" ;;
				loop_interval_idle_sec) QSC_PS_IDLE="$v" ;;
				loop_interval_idle_native_sec) QSC_PS_IDLE_NATIVE="$v"; QSC_PS_IDLE_NATIVE_SET=1 ;;
				loop_interval_plugged_sec) QSC_PS_PLUGGED="$v" ;;
				loop_interval_plugged_native_sec) QSC_PS_PLUGGED_NATIVE="$v" ;;
				loop_interval_near_window) QSC_PS_NEAR="$v" ;;
				loop_interval_sec) QSC_PS_LOOP="$v" ;;
				loop_interval_maintain_sec) QSC_PS_MAINTAIN="$v" ;;
				native_daemon) QSC_PS_NATIVE="$v" ;;
				description_enable) QSCV_description_enable="$v" ;;
				stop_hold_wakelock) QSCV_stop_hold_wakelock="$v" ;;
				# native_impl：安装/守护选择用；运行时策略不读
				desc_viewer_pkgs) QSCV_desc_viewer_pkgs="$v" ;;
			esac
		done <"$power"
	fi

	# 2) config.conf：仅阈值（watch / lean 维持需要）+ 旧 shut_down 别名
	QSCV_shut_down="${QSCV_shut_down:-0}"
	QSCV_power_start=""
	QSC_PS_STOP_SCHED=0
	if [ -f "$conf" ]; then
		while IFS= read -r line || [ -n "$line" ]; do
			case "$line" in
				\#*|"") continue ;;
				*=*) ;;
				*) continue ;;
			esac
			k="${line%%=*}"
			v="${line#*=}"
			case "$k" in
				power_stop) QSC_PS_STOP="$v" ;;
				power_start) QSCV_power_start="${v%"$QSC_CR"}" ;;
				power_stop_schedule) QSC_PS_STOP_SCHED=1 ;;
				temperature_switch) QSC_PS_TEMP_ON="$v" ;;
				temperature_switch_stop) QSC_PS_TEMP_STOP="$v" ;;
				shut_down) QSCV_shut_down="$v" ;;
			esac
		done <"$conf"
	fi

	# 3) notify.conf：低电/过温防护（默 0；关则 lean 路径几乎零开销）
	QSCV_low_batt_warn=0
	QSCV_low_batt_shutdown=0
	QSCV_low_batt_shutdown_delay_sec=60
	QSCV_low_batt_shutdown_min_uptime_sec=900
	QSCV_low_batt_temp_shutdown=0
	if [ -f "$notify" ]; then
		while IFS= read -r line || [ -n "$line" ]; do
			case "$line" in
				\#*|"") continue ;;
				*=*) ;;
				*) continue ;;
			esac
			k="${line%%=*}"
			v="${line#*=}"
			case "$k" in
				low_batt_warn) QSCV_low_batt_warn="$v" ;;
				low_batt_shutdown) QSCV_low_batt_shutdown="$v" ;;
				low_batt_shutdown_delay_sec) QSCV_low_batt_shutdown_delay_sec="$v" ;;
				low_batt_shutdown_min_uptime_sec) QSCV_low_batt_shutdown_min_uptime_sec="$v" ;;
				low_batt_temp_shutdown) QSCV_low_batt_temp_shutdown="$v" ;;
				shut_down)
					[ "${QSCV_low_batt_shutdown:-0}" = "0" ] && QSCV_low_batt_shutdown="$v"
					;;
			esac
		done <"$notify"
	fi

	case "$QSC_PS_PROFILE" in
		balanced|aggressive|custom) ;;
		*) QSC_PS_PROFILE=balanced ;;
	esac

	# 省电轮询钳位；温控上下限与 WebUI LIMITS.tempSwitchMin/Max 对齐
	QSC_PS_ENABLE="$(qsc_clamp_int "$QSC_PS_ENABLE" 0 1 1)"
	QSC_PS_IDLE="$(qsc_clamp_int "$QSC_PS_IDLE" 3 300 90)"
	# DeepPark v2：native idle / deep idle 允许小时级超时（插拔仍即时醒）
	QSC_PS_IDLE_NATIVE="$(qsc_clamp_int "$QSC_PS_IDLE_NATIVE" 0 7200 1800)"
	QSC_PS_PLUGGED="$(qsc_clamp_int "$QSC_PS_PLUGGED" 2 120 15)"
	QSC_PS_PLUGGED_NATIVE="$(qsc_clamp_int "$QSC_PS_PLUGGED_NATIVE" 0 300 90)"
	QSC_PS_STOP="$(qsc_clamp_int "$QSC_PS_STOP" 1 255 101)"
	QSC_PS_TEMP_ON="$(qsc_clamp_int "$QSC_PS_TEMP_ON" 0 1 1)"
	QSC_PS_TEMP_STOP="$(qsc_clamp_int "$QSC_PS_TEMP_STOP" 25 70 60)"
	[ "$QSC_PS_TEMP_ON" = "1" ] || QSC_PS_TEMP_STOP=999
	QSC_PS_NEAR="$(qsc_clamp_int "$QSC_PS_NEAR" 1 20 3)"
	QSC_PS_LOOP="$(qsc_clamp_int "$QSC_PS_LOOP" 2 60 3)"
	QSC_PS_MAINTAIN="$(qsc_clamp_int "$QSC_PS_MAINTAIN" 3 600 30)"
	QSC_PS_NATIVE="$(qsc_clamp_int "$QSC_PS_NATIVE" 0 1 1)"
	QSC_PS_SCREEN_OFF_SAVER="$(qsc_clamp_int "$QSC_PS_SCREEN_OFF_SAVER" 0 1 1)"
	QSC_PS_NIGHT_SAVER="$(qsc_clamp_int "$QSC_PS_NIGHT_SAVER" 0 1 1)"
	QSC_PS_DEEP_ENABLE="$(qsc_clamp_int "$QSC_PS_DEEP_ENABLE" 0 1 1)"
	QSC_PS_DEEP_AFTER="$(qsc_clamp_int "$QSC_PS_DEEP_AFTER" 60 7200 600)"
	QSC_PS_DEEP_IDLE="$(qsc_clamp_int "$QSC_PS_DEEP_IDLE" 60 14400 3600)"
	QSC_PS_DEEP_FULL_GAP="$(qsc_clamp_int "$QSC_PS_DEEP_FULL_GAP" 600 14400 7200)"
	QSC_PS_HB_SEC="$(qsc_clamp_int "$QSC_PS_HB_SEC" 60 3600 600)"
	QSC_PS_SCREEN_DUMPSYS="$(qsc_clamp_int "$QSC_PS_SCREEN_DUMPSYS" 0 1 0)"
	QSC_PS_SCREEN_OFF_ENTER="$(qsc_clamp_int "${QSC_PS_SCREEN_OFF_ENTER:-90}" 0 600 90)"
	QSCV_description_enable="$(qsc_clamp_int "${QSCV_description_enable:-1}" 0 1 1)"
	description_enable="$QSCV_description_enable"

	type qsc_ps_apply_profile_defaults >/dev/null 2>&1 &&
		qsc_ps_apply_profile_defaults

	# 重新算指纹（读盘后文件偶发被外部改写时仍对齐当前内容）
	fp_now="$(qsc_ps_conf_fingerprint "$power" "$conf" "$notify")"
	printf '%s\n' "$fp_now" >"$fp_file" 2>/dev/null || true
	# 清理旧 mtime 哨兵（升级兼容）
	rm -f "$DATADIR/.power_conf_seen" "$DATADIR/.conf_seen" 2>/dev/null || true

	# 只在关键运行参数相对上次日志有变化时打印，避免无意义刷屏
	conf_sig="${QSC_PS_PROFILE}|${QSC_PS_ENABLE}|${QSC_PS_IDLE_NATIVE}|${QSC_PS_IDLE}|${QSC_PS_PLUGGED}|${QSC_PS_MAINTAIN}|${QSC_PS_STOP}|${QSC_PS_TEMP_ON}|${QSC_PS_TEMP_STOP}"
	if [ "$was_loaded" = "1" ] && [ "$conf_sig" != "${QSC_PS_CONF_SIG:-}" ]; then
		qsc_log info "已重载配置（profile=${QSC_PS_PROFILE} saver=${QSC_PS_ENABLE} idle_native=${QSC_PS_IDLE_NATIVE}s）"
	fi
	QSC_PS_CONF_SIG="$conf_sig"
	type qsc_xp_sync_fg_policy >/dev/null 2>&1 &&
		qsc_xp_sync_fg_policy >/dev/null 2>&1 || true
	return 0
}

# App / WebUI / CLI：保存配置后 bump，服务下一轮（或 lean 醒时）强制重载
qsc_conf_notify_reload() {
	mkdir -p "$DATADIR" 2>/dev/null || true
	: >"$DATADIR/conf_reload_req" 2>/dev/null || true
}

# 单调秒（/proc/uptime 整数部分），避免快路径每轮 fork 一次 date
qsc_ps_now() {
	local up rest
	QSC_PS_NOW=0
	if IFS=' ' read -r up rest </proc/uptime 2>/dev/null; then
		QSC_PS_NOW="${up%%.*}"
	fi
	case "$QSC_PS_NOW" in
		""|*[!0-9]*) QSC_PS_NOW=0 ;;
	esac
}

# 插电判定：只读 power_supply 节点，无 fork
