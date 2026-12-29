#!/system/bin/sh
# 通用小工具：超时读节点、温度归一化、调试步进、配置钳位

# 正常由 common.sh 的 qsc_init_paths 设好；这里兜一道底，
# 免得有人直接 source 某个 lib 时把路径拼成 /battery/capacity 这种废路径
PSDIR="${PSDIR:-/sys/class/power_supply}"

# 调试开关：看 data/debug_on（或 QSC_DEBUG=1），约 2s 缓存以便热路径少 stat，
# 仍可随开随关（进程生命周期不再永久缓存）。
qsc_debug_enabled() {
	local now=0 up rest
	if [ -n "${QSC_PS_NOW:-}" ] && [ "$QSC_PS_NOW" -gt 0 ] 2>/dev/null; then
		now="$QSC_PS_NOW"
	elif IFS=' ' read -r up rest </proc/uptime 2>/dev/null; then
		now="${up%%.*}"
	fi
	case "$now" in ""|*[!0-9]*) now=0 ;; esac
	if [ -n "${QSC_DEBUG_CACHE_AT:-}" ] && [ "$now" -gt 0 ] &&
		[ $((now - QSC_DEBUG_CACHE_AT)) -lt 2 ] 2>/dev/null; then
		[ "${QSC_DEBUG_ON:-0}" = "1" ]
		return $?
	fi
	QSC_DEBUG_CACHE_AT="$now"
	if [ "${QSC_DEBUG:-0}" = "1" ] || [ -f "$DATADIR/debug_on" ]; then
		QSC_DEBUG_ON=1
	else
		QSC_DEBUG_ON=0
	fi
	[ "$QSC_DEBUG_ON" = "1" ]
}

# 详细排障日志：仅 debug_on 时写入 log.log；可每轮刷屏，勿用 log_once。
qsc_dbg() {
	qsc_debug_enabled || return 0
	qsc_log debug "$@"
}

# 默认不写盘：主循环每轮 9 次步进日志会带来数十万次/天的小写入。
# 需要排障时 touch data/debug_on（或 export QSC_DEBUG=1 / App·WebUI 开关）。
qsc_debug_step() {
	qsc_debug_enabled || return 0
	echo "$(date +%F_%T) step$1" >> "$DATADIR/debug.log"
	qsc_trim_file_bytes "$DATADIR/debug.log" 262144 131072
}

# 按字节裁剪日志：超过 max 时只保留末尾 keep 字节。失败静默。
# 用于 debug.log / 运行日志等会持续追加的文件，避免占满 /data。
qsc_trim_file_bytes() {
	local file="$1" max="$2" keep="$3" size
	[ -f "$file" ] || return 0
	case "$max" in ""|*[!0-9]*) return 0 ;; esac
	case "$keep" in ""|*[!0-9]*) return 0 ;; esac
	size="$(wc -c <"$file" 2>/dev/null | tr -d ' ')"
	case "$size" in ""|*[!0-9]*) return 0 ;; esac
	[ "$size" -gt "$max" ] 2>/dev/null || return 0
	tail -c "$keep" "$file" >"$file.trim.$$" 2>/dev/null &&
		mv -f "$file.trim.$$" "$file" 2>/dev/null
	rm -f "$file.trim.$$" 2>/dev/null
	return 0
}

# 按行数裁剪日志：超过 max 行时只保留末尾 keep 行。
qsc_trim_file_lines() {
	local file="$1" max="$2" keep="$3" n
	[ -f "$file" ] || return 0
	case "$max" in ""|*[!0-9]*) return 0 ;; esac
	case "$keep" in ""|*[!0-9]*) return 0 ;; esac
	n="$(wc -l <"$file" 2>/dev/null | tr -d ' ')"
	case "$n" in ""|*[!0-9]*) return 0 ;; esac
	[ "$n" -gt "$max" ] 2>/dev/null || return 0
	tail -n "$keep" "$file" >"$file.trim.$$" 2>/dev/null &&
		mv -f "$file.trim.$$" "$file" 2>/dev/null
	rm -f "$file.trim.$$" 2>/dev/null
	return 0
}

# 服务启动时清理临时文件，并对可能胀大的调试日志做容量控制。
# 不删 charge_events / charge_history / health_history / log.log：那是用户可见历史。
qsc_boot_cleanup_logs() {
	rm -f "$DATADIR/startup.log" \
		"$DATADIR/service_diag" \
		"$DATADIR"/qscd_wait_error.* \
		"$DATADIR"/temp_div_*.tmp.* \
		"$DATADIR/qscd_unusable.tmp" 2>/dev/null
	# 温度除数跨重启保留，只清校准状态，让本次开机复核一次
	rm -f "$DATADIR"/.temp_calib_* 2>/dev/null
	# 开关测试日志偶发残留，开机清掉即可（不是充放电历史）
	rm -f "$DATADIR/switch_test.log" \
		"$DATADIR/switch_test_bg.log" \
		"$DATADIR/switch_test_status" 2>/dev/null
	# debug.log：跨重启保留链路，但按 256KiB 封顶，避免 debug_on 忘关撑爆分区
	qsc_trim_file_bytes "$DATADIR/debug.log" 262144 131072
	# 运行日志软上限：与 switch_eval 一致；debug_on 时保留更长窗口，避免过夜 rise/fall 被裁掉
	if qsc_debug_enabled; then
		qsc_trim_file_lines "${LOG_FILE:-$DATADIR/log.log}" 2000 1500
	else
		qsc_trim_file_lines "${LOG_FILE:-$DATADIR/log.log}" 800 600
	fi
	# 电流失败黑名单（#6）：历史无上限可胀到数十 GB，启动时按体积处理
	if type qsc_ch_curr_session_fail_sanitize >/dev/null 2>&1; then
		qsc_ch_curr_session_fail_sanitize
	elif [ -f "$DATADIR/.ch_curr_session_fail" ]; then
		_sf_sz="$(stat -c %s "$DATADIR/.ch_curr_session_fail" 2>/dev/null)"
		case "$_sf_sz" in
			""|*[!0-9]*)
				_sf_sz="$(wc -c <"$DATADIR/.ch_curr_session_fail" 2>/dev/null | tr -d ' ')"
				;;
		esac
		case "$_sf_sz" in ""|*[!0-9]*) _sf_sz=0 ;; esac
		if [ "$_sf_sz" -gt 1048576 ] 2>/dev/null; then
			rm -f "$DATADIR/.ch_curr_session_fail" \
				"$DATADIR/.ch_curr_sf2" "$DATADIR/.ch_curr_sf_u" 2>/dev/null
		elif [ "$_sf_sz" -gt 65536 ] 2>/dev/null; then
			sort -u "$DATADIR/.ch_curr_session_fail" -o "$DATADIR/.ch_curr_sf_u" 2>/dev/null &&
				mv -f "$DATADIR/.ch_curr_sf_u" "$DATADIR/.ch_curr_session_fail" 2>/dev/null ||
				rm -f "$DATADIR/.ch_curr_session_fail" "$DATADIR/.ch_curr_sf_u" 2>/dev/null
		fi
	fi
}

# 单行节点快速读取：纯内建，无 fork、不写临时文件。结果放 QSC_NODE_VAL。
# 仅用于 power_supply 等已知不会阻塞的节点；未知节点仍走 qsc_safe_cat。
# 注意：热路径请直接用本函数 + $QSC_NODE_VAL，套 $(...) 会重新引入一次 fork。
qsc_read_node() {
	QSC_NODE_VAL=""
	[ -r "$1" ] || return 1
	IFS= read -r QSC_NODE_VAL <"$1" 2>/dev/null
	[ -n "$QSC_NODE_VAL" ]
}

# 需要在 $(...) 里取值的场合
qsc_cat_node() {
	qsc_read_node "$1" || return 1
	echo "$QSC_NODE_VAL"
}

QSC_CR="$(printf '\r')"

# 一次遍历多个 conf，把白名单键写成 QSCV_<key>（全内建，无 fork）。
# 多行键（power_switch / *_schedule）不在此处理，仍由各自逻辑 grep。
qsc_conf_scan_file() {
	local file="$1" line k v
	[ -f "$file" ] || return 1
	while IFS= read -r line || [ -n "$line" ]; do
		case "$line" in
			\#*|"") continue ;;
			*=*) ;;
			*) continue ;;
		esac
		k="${line%%=*}"
		v="${line#*=}"
		case "$v" in
			*"$QSC_CR") v="${v%"$QSC_CR"}" ;;
		esac
		case "$k" in
			power_stop|power_start|power_stop_time|charge_full|charge_full_mode \
			|charge_full_wait_sec|power_reset|unplug_restore \
			|compatibility_mode|shut_down \
			|loop_interval_maintain_sec|switch_verify_sec|switch_batch_blind|switch_hard_verify|wireless_policy \
			|app_stop|app_stop_list|history_enable|history_interval_sec \
			|temperature_switch|temperature_switch_stop|temperature_switch_start \
			|description_enable|chart_show|notify_power_status|notify_charge_event \
			|low_batt_warn|low_batt_shutdown|low_batt_shutdown_delay_sec \
			|low_batt_shutdown_min_uptime_sec|low_batt_temp_shutdown \
			|native_daemon|native_impl|power_saver|power_profile \
			|screen_off_saver|night_saver|deep_idle_enable|heartbeat_sec|desc_viewer_pkgs|screen_off_enter_sec)
				eval "QSCV_$k=\$v"
				;;
		esac
	done <"$file"
	return 0
}

qsc_conf_scan() {
	qsc_conf_scan_file "$CONF"
	[ -n "${POWER_CONF:-}" ] && qsc_conf_scan_file "$POWER_CONF"
	[ -n "${NOTIFY_CONF:-}" ] && qsc_conf_scan_file "$NOTIFY_CONF"
	return 0
}

# 避免个别 sysfs 读阻塞拖死主循环
qsc_safe_cat() {
	# 临时文件按「进程号+节点名」区分：服务循环/测开关/快照会并发读不同节点，
	# 共用一个文件会互相覆盖（实测 status 被读成 battery_snapshot_at 的时间戳）。
	local _tmp="$DATADIR/.safe_tmp.$$.${1##*/}"
	local _pid _i
	cat "$1" > "$_tmp" 2>/dev/null &
	_pid=$!
	for _i in 1 2; do
		if [ ! -d "/proc/$_pid" ]; then break; fi
		sleep 1
	done
	kill $_pid 2>/dev/null
	cat "$_tmp" 2>/dev/null
	rm -f "$_tmp" 2>/dev/null
}

# ---- 电池温度换算 ----
# 每个 sysfs 温度节点有自己固定的单位（1 / 0.1 / 0.01 / 0.001°C），不能按单次
# 读数大小去猜：0.1°C 节点低于 10°C 时读数 < 100，会被当成整数摄氏度（#59）。
# 首次读数与 dumpsys battery（恒为 0.1°C）对照，定出除数存入 data/temp_div_<节点>，
# shell 与 Rust qscd 共用；每次服务启动复核一次，复核失败沿用旧值。
# 尚未定出除数时按内核 power_supply 标准 0.1°C 处理。

# 规整整数读数 → _QSC_TEMP_INT（去空白、前导零；过长拒绝，防 32 位算术溢出）
_qsc_temp_int() {
	local v="$1" d sign=""
	case "$v" in
		*[!0-9-]*) v="$(printf '%s' "$v" | tr -d ' \t\r\n')" ;;
	esac
	d="$v"
	case "$v" in -*) sign="-"; d="${v#-}" ;; esac
	case "$d" in ""|*[!0-9]*) return 1 ;; esac
	while :; do
		case "$d" in 0?*) d="${d#0}" ;; *) break ;; esac
	done
	[ "${#d}" -le 7 ] || return 1
	[ "$d" = "0" ] && sign=""
	_QSC_TEMP_INT="$sign$d"
	return 0
}

# 取 dumpsys battery 原文（限时，调用方输出被占用时只在 $(...) 内使用）
_qsc_temp_dumpsys() {
	if command -v timeout >/dev/null 2>&1; then
		timeout 5 dumpsys battery 2>/dev/null
	else
		dumpsys battery 2>/dev/null
	fi
}

# dumpsys battery 取温度原值（0.1°C）：仅匹配行首 temperature:，取首条
qsc_dumpsys_temp() {
	printf '%s\n' "$1" | awk '/^[[:space:]]*temperature:[[:space:]]+/ { sub(/\r$/, ""); print $2; exit }'
}

# 对照 dumpsys 原值 $2 选出节点原值 $1 的除数 → _QSC_TEMP_MATCH
# 量程相差 10 倍，按比例落在 [0.5, 2] 倍内判定，容得下几度的传感器偏差与缓存滞后。
# 接近 0°C 时各档分不清，放弃本次，稍后重试。
_qsc_temp_match() {
	local raw="$1" ref="$2" b cand s a
	_QSC_TEMP_MATCH=""
	[ "$ref" -ge -200 ] && [ "$ref" -le 900 ] || return 1
	b="${ref#-}"
	[ "$b" -ge 50 ] || return 1
	case "$raw" in
		-*) case "$ref" in -*) ;; *) return 1 ;; esac ;;
		*) case "$ref" in -*) return 1 ;; esac ;;
	esac
	for cand in 1 10 100 1000; do
		s=$((raw * 10 / cand))
		a="${s#-}"
		if [ "$((a * 2))" -ge "$b" ] && [ "$a" -le "$((b * 2))" ]; then
			_QSC_TEMP_MATCH="$cand"
			return 0
		fi
	done
	return 1
}

_qsc_temp_log() {
	_qsc_log_write "$@" >>"${LOG_FILE:-$DATADIR/log.log}" 2>/dev/null || true
}

# 到期则与 dumpsys 对照一次。$1=节点键 $2=原值 $3=已存除数（可空）
# 成功写 _QSC_TEMP_MATCH
_qsc_temp_calibrate() {
	local key="$1" raw="$2" old="$3" state tries="0" now="" rest dump ref delay
	local mark="$DATADIR/.temp_calib_$1"
	_QSC_TEMP_MATCH=""
	state=""
	if [ -r "$mark" ]; then
		IFS=' ' read -r state tries <"$mark" 2>/dev/null
		[ "$state" = "done" ] && return 1
	fi
	command -v dumpsys >/dev/null 2>&1 || return 1
	case "$tries" in ""|*[!0-9]*) tries=0 ;; esac
	IFS=' ' read -r now rest </proc/uptime 2>/dev/null
	now="${now%%.*}"
	case "$now" in ""|*[!0-9]*) now="$(date +%s 2>/dev/null)" ;; esac
	case "$now" in ""|*[!0-9]*) return 1 ;; esac
	case "$state" in
		""|*[!0-9]*) ;;
		*)
			# 超过最大退避说明是重启前的残留，忽略
			if [ "$now" -lt "$state" ] && [ "$((state - now))" -le 1800 ]; then
				return 1
			fi
			;;
	esac
	tries=$((tries + 1))
	# 开机早期系统服务未就绪：先每分钟重试，之后放慢到半小时
	delay=1800
	[ "$tries" -lt 6 ] && delay=60
	# 先记退避，并发的其它进程不会同时去问 dumpsys
	{ printf '%s %s\n' "$((now + delay))" "$tries" >"$mark"; } 2>/dev/null || return 1

	dump="$(_qsc_temp_dumpsys)"
	case "$dump" in
		"") return 1 ;;
		# dumpsys battery set 冻结的假数据不能当参照
		*"UPDATES STOPPED"*) return 1 ;;
	esac
	ref="$(qsc_dumpsys_temp "$dump")"
	_qsc_temp_int "$ref" || return 1
	ref="$_QSC_TEMP_INT"
	if ! _qsc_temp_match "$raw" "$ref"; then
		[ "$tries" -eq 6 ] &&
			_qsc_temp_log warn "温度单位未能确认 node=$key raw=$raw dumpsys=$ref，沿用除数 ${old:-auto}，稍后重试"
		return 1
	fi
	if [ "$_QSC_TEMP_MATCH" != "$old" ]; then
		if ! { printf '%s\n' "$_QSC_TEMP_MATCH" >"$DATADIR/temp_div_$key.tmp.$$" &&
			mv -f "$DATADIR/temp_div_$key.tmp.$$" "$DATADIR/temp_div_$key"; } 2>/dev/null; then
			rm -f "$DATADIR/temp_div_$key.tmp.$$" 2>/dev/null
		fi
		_qsc_temp_log info "温度单位已确认 node=$key raw=$raw dumpsys=$ref div=$_QSC_TEMP_MATCH"
	fi
	{ printf 'done\n' >"$mark"; } 2>/dev/null
	return 0
}

# 无 fork 换算。$1=原值 $2=来源（节点路径或 dumpsys，缺省 battery/temp）
# 结果：QSC_TEMP_C（整数°C，无效为空）QSC_TEMP_RAW QSC_TEMP_DIV QSC_TEMP_SRC
qsc_temp_convert() {
	local raw src div="" key abs done_mark
	QSC_TEMP_C=""
	QSC_TEMP_RAW=""
	QSC_TEMP_DIV=""
	QSC_TEMP_SRC=""
	_qsc_temp_int "$1" || return 1
	raw="$_QSC_TEMP_INT"
	case "${2:-battery/temp}" in
		dumpsys) src=dumpsys; key=""; div=10 ;;
		*bms/temp) src=bms/temp; key=bms ;;
		*batt_temp) src=battery/batt_temp; key=batt_temp ;;
		*battery/temp) src=battery/temp; key=battery ;;
		*) src="$2"; key="" ;;
	esac
	QSC_TEMP_RAW="$raw"
	QSC_TEMP_SRC="$src"
	if [ -n "$key" ] && [ -n "${DATADIR:-}" ]; then
		if [ -r "$DATADIR/temp_div_$key" ]; then
			IFS= read -r div <"$DATADIR/temp_div_$key" 2>/dev/null
			case "$div" in 1|10|100|1000) ;; *) div="" ;; esac
		fi
		done_mark=""
		if [ -n "$div" ] && [ -r "$DATADIR/.temp_calib_$key" ]; then
			IFS=' ' read -r done_mark abs <"$DATADIR/.temp_calib_$key" 2>/dev/null
		fi
		if [ "$done_mark" != "done" ] && _qsc_temp_calibrate "$key" "$raw" "$div"; then
			div="$_QSC_TEMP_MATCH"
		fi
		# 已存除数算出范围外的值：可能当初定错了，按退避节奏重新对照
		if [ -n "$div" ] &&
			[ "$done_mark" = "done" ] &&
			{ [ "$((raw / div))" -gt 100 ] || [ "$((raw / div))" -lt -20 ]; }; then
			rm -f "$DATADIR/.temp_calib_$key" 2>/dev/null
			if _qsc_temp_calibrate "$key" "$raw" "$div"; then
				div="$_QSC_TEMP_MATCH"
			fi
		fi
	fi
	if [ -z "$div" ]; then
		abs="${raw#-}"
		if [ "$abs" -ge 10000 ]; then
			div=1000
		elif [ "$abs" -ge 1000 ]; then
			div=100
		else
			div=10
		fi
	fi
	QSC_TEMP_DIV="$div"
	abs=$((raw / div))
	[ "$abs" -ge -20 ] && [ "$abs" -le 100 ] || return 1
	QSC_TEMP_C="$abs"
	return 0
}

# dumpsys/sysfs 温度统一到摄氏度整数。$1=原值 [$2=来源]
qsc_normalize_temperature() {
	qsc_temp_convert "$1" "${2:-}" || return 1
	echo "$QSC_TEMP_C"
}

# dumpsys battery 取电量：仅匹配行首 level:，取首条（适配 Android 16 多字段）
qsc_dumpsys_level() {
	echo "$1" | awk '/^[[:space:]]*level:[[:space:]]+/ { print $2; exit }'
}

# 整数钳位：qsc_clamp_int 值 最小 最大 默认
qsc_clamp_int() {
	local v="$1" lo="$2" hi="$3" def="$4"
	case "$v" in
		""|*[!0-9-]*) echo "$def"; return 0 ;;
	esac
	# 拒绝过大位数（防天文数字拖垮算术）
	case "${v#-}" in
		???????????????*) echo "$def"; return 0 ;;
	esac
	if [ "$v" -lt "$lo" ] 2>/dev/null; then
		echo "$lo"
	elif [ "$v" -gt "$hi" ] 2>/dev/null; then
		echo "$hi"
	else
		echo "$v"
	fi
}

# 电量阈值：1–100 或 110=关闭
qsc_clamp_level_or_off() {
	local v="$1" def="${2:-110}"
	case "$v" in
		""|*[!0-9]*) echo "$def"; return 0 ;;
	esac
	if [ "$v" = "110" ]; then
		echo 110
	elif [ "$v" -ge 1 ] 2>/dev/null && [ "$v" -le 100 ] 2>/dev/null; then
		echo "$v"
	else
		echo "$def"
	fi
}

# 运行日志：YYYY-MM-DD_HH:MM:SS [LEVEL] 内容
# LEVEL: info | warn | error | debug
qsc_log() {
	_qsc_log_write "$@" >>"$LOG_FILE"
}

# 带稳定机器标记的运行日志（WebUI 会话解析优先认 qsc_event=）
# $1=level  $2=event_id(stop|stop_temp|resume|unplug_clear|…)  rest=message
qsc_log_event() {
	_qsc_ev_lvl="$1"
	_qsc_ev_id="$2"
	shift 2
	qsc_log "$_qsc_ev_lvl" "$* qsc_event=${_qsc_ev_id}"
}

# 覆盖写入（重建 log.log）
qsc_log_new() {
	_qsc_log_write "$@" >"$LOG_FILE"
}

# 仅当 KEY 对应内容变化时写入，避免 3 秒主循环刷屏
qsc_log_once() {
	_qsc_okey="$1"
	_qsc_olvl="$2"
	shift 2
	_qsc_omsg="$*"
	_qsc_of="$DATADIR/.log_once_${_qsc_okey}"
	mkdir -p "$DATADIR" 2>/dev/null
	# 内建 read 比较，避免主循环里每次判重都 fork 一个 cat
	_qsc_oprev=""
	if [ -r "$_qsc_of" ]; then
		IFS= read -r _qsc_oprev <"$_qsc_of" 2>/dev/null
		[ "$_qsc_oprev" = "$_qsc_omsg" ] && return 0
	fi
	printf '%s\n' "$_qsc_omsg" >"$_qsc_of"
	qsc_log "$_qsc_olvl" "$_qsc_omsg"
}

qsc_log_once_clear() {
	rm -f "$DATADIR/.log_once_$1"
}

# XP 稀疏日志（与 system_server 同格式 epoch_ms\tLEVEL\tmsg），供 APP/WebUI LSP 页读取
qsc_xp_file_log() {
	local lvl="${1:-INFO}" msg ms
	shift
	msg="$*"
	case "$lvl" in
		info|INFO) lvl=INFO ;;
		warn|WARN) lvl=WARN ;;
		error|ERROR) lvl=ERROR ;;
		debug|DEBUG) lvl=DEBUG ;;
		*) lvl=INFO ;;
	esac
	mkdir -p "$DATADIR" 2>/dev/null || true
	ms="$(date +%s%3N 2>/dev/null || echo "$(date +%s)000")"
	printf '%s\t%s\t%s\n' "$ms" "$lvl" "$msg" >>"$DATADIR/xp.log" 2>/dev/null || true
	# 限制体积
	if [ -f "$DATADIR/xp.log" ]; then
		_xp_sz="$(wc -c <"$DATADIR/xp.log" 2>/dev/null || echo 0)"
		case "$_xp_sz" in ""|*[!0-9]*) _xp_sz=0 ;; esac
		if [ "$_xp_sz" -gt 48000 ] 2>/dev/null; then
			tail -c 24000 "$DATADIR/xp.log" >"$DATADIR/xp.log.tmp" 2>/dev/null &&
				mv -f "$DATADIR/xp.log.tmp" "$DATADIR/xp.log" 2>/dev/null
		fi
	fi
}

# system_server（XP）需写的总线文件：root 预建必须 0666。
# 曾用 0644 → 消费/占位后 XP append 失败（viewer write failed），简介永不勤刷。
qsc_xp_chmod_bus() {
	local f="$1"
	[ -n "$f" ] && [ -e "$f" ] || return 1
	chmod 0666 "$f" 2>/dev/null || true
}

# 截断为空占位（consume / 补发 enter 前），并清写盘熔断标记
qsc_xp_touch_bus() {
	local f="$1"
	[ -n "$f" ] || return 1
	[ -d /data/system ] || return 1
	: >"$f" 2>/dev/null || touch "$f" 2>/dev/null || return 1
	qsc_xp_chmod_bus "$f"
	rm -f /data/system/qsc_xp_write_disabled 2>/dev/null || true
	return 0
}

# 不截断：仅保证存在且 XP 可写（inotify 挂接用）
qsc_xp_ensure_bus() {
	local f="$1"
	[ -n "$f" ] || return 1
	[ -d /data/system ] || return 1
	if [ ! -e "$f" ]; then
		: >"$f" 2>/dev/null || touch "$f" 2>/dev/null || return 1
	fi
	qsc_xp_chmod_bus "$f"
	return 0
}

# 写入内容并保持 XP 可追加（热更新补发 enter 等）
qsc_xp_write_bus() {
	local f="$1"
	shift
	[ -n "$f" ] || return 1
	[ -d /data/system ] || return 1
	printf '%s' "$*" >"$f" 2>/dev/null || return 1
	qsc_xp_chmod_bus "$f"
	rm -f /data/system/qsc_xp_write_disabled 2>/dev/null || true
	return 0
}

# 启动时：预置可写日志/存活落点 + 记录探活（不 cat 全量，避免重启重复；APP 会合并多路径）
qsc_xp_bootstrap_logs() {
	mkdir -p "$DATADIR" 2>/dev/null || true
	touch /data/system/qsc_xp.log /data/local/tmp/qsc_xp.log 2>/dev/null || true
	chmod 666 /data/system/qsc_xp.log /data/local/tmp/qsc_xp.log 2>/dev/null || true
	# 边沿占位：必须 0666，否则 Magisk 重建后 system_server 写不进
	if [ -d /data/system ]; then
		type qsc_xp_ensure_bus >/dev/null 2>&1 && {
			qsc_xp_ensure_bus /data/system/qsc_xp_viewer
			qsc_xp_ensure_bus /data/system/qsc_xp_fg
			qsc_xp_ensure_bus /data/system/qsc_xp_fg_edge
			qsc_xp_ensure_bus /data/system/qsc_xp_wake
			qsc_xp_ensure_bus /data/system/qsc_xp_plug
			qsc_xp_ensure_bus /data/system/qsc_xp_screen
			qsc_xp_ensure_bus /data/system/qsc_xp_doze
		}
		# 纠正历史 0644 残留，并允许 XP 从 write_disabled 恢复
		rm -f /data/system/qsc_xp_write_disabled 2>/dev/null || true
	fi
	# 不要预建空的 alive 文件：空文件会被误判为已注入
	_alive=0
	for _p in /data/system/qsc_xp_alive /data/local/tmp/qsc_xp_alive \
		/cache/qsc_xp_alive "$DATADIR/xp_alive"; do
		if [ -s "$_p" ] && grep -q alive "$_p" 2>/dev/null; then
			_alive=1
			break
		fi
	done
	if [ "$_alive" = "1" ]; then
		qsc_xp_file_log INFO "ok magisk: xp alive present (③ injected)"
	elif [ -f /data/system/qsc_xp_off ]; then
		qsc_xp_file_log WARN "magisk: xp soft-off (/data/system/qsc_xp_off)"
	elif grep -E 'ok loaded in system_server|BatteryService hooked' \
		/data/system/qsc_xp.log /data/local/tmp/qsc_xp.log "$DATADIR/xp.log" \
		>/dev/null 2>&1; then
		qsc_xp_file_log INFO "ok magisk: xp log shows injection (alive file may be blocked)"
	else
		# 与「作用域检测」无关：仅表示 system_server 未写出存活证据
		qsc_xp_file_log WARN "magisk: xp alive missing (③ not injected — enable module, scope=system, reboot)"
	fi
}

_qsc_log_write() {
	local lvl="${1:-info}"
	shift
	case "$lvl" in
		info|INFO) lvl=INFO ;;
		warn|WARN) lvl=WARN ;;
		error|ERROR) lvl=ERROR ;;
		debug|DEBUG) lvl=DEBUG ;;
		*) lvl=INFO ;;
	esac
	echo "$(date +%F_%T) [$lvl] $*"
}

# 系统通知：notify_charge_event=1 时发送；失败静默
# $1=tag(qsc_stop|qsc_resume|qsc_fail)  $2=标题  $3=正文
qsc_notify_conf() {
	if [ -n "${NOTIFY_CONF:-}" ] && [ -f "$NOTIFY_CONF" ]; then
		echo "$NOTIFY_CONF"
	else
		echo "$CONF"
	fi
}

qsc_notify_quiet_now() {
	local range start end line any=0 nconf
	nconf="$(qsc_notify_conf)"
	[ -f "$nconf" ] || return 1
	while IFS= read -r line || [ -n "$line" ]; do
		range="$(printf '%s' "$line" | sed 's/^notify_quiet_schedule=//;s/^\[//;s/\]$//' | tr -d ' \r\n')"
		[ -n "$range" ] || continue
		any=1
		case "$range" in
			*-*-*) continue ;;
			*-*)
				start="${range%%-*}"
				end="${range#*-}"
				if qsc_time_in_range "$start" "$end"; then
					return 0
				fi
				;;
		esac
	done <<EOF
$(grep '^notify_quiet_schedule=' "$nconf" 2>/dev/null)
EOF
	return 1
}

qsc_notify_kind_allowed() {
	local tag="$1" kinds need nconf
	nconf="$(qsc_notify_conf)"
	kinds="$(sed -n 's/^notify_charge_kinds=//p' "$nconf" 2>/dev/null | head -n1 | tr -d ' \r\n')"
	[ -n "$kinds" ] || kinds="stop,resume,fail"
	case "$tag" in
		qsc_stop) need=stop ;;
		qsc_resume) need=resume ;;
		qsc_fail) need=fail ;;
		*) return 0 ;;
	esac
	case ",$kinds," in
		*",$need,"*) return 0 ;;
	esac
	return 1
}

qsc_notify() {
	local tag="$1" title="$2" body="$3" en nconf
	[ -n "$tag" ] && [ -n "$body" ] || return 0
	nconf="$(qsc_notify_conf)"
	[ -f "$nconf" ] || return 0
	en="$(sed -n 's/^notify_charge_event=//p' "$nconf" 2>/dev/null | head -n1 | tr -d ' \r\n')"
	[ "$en" = "1" ] || return 0
	qsc_notify_kind_allowed "$tag" || return 0
	# 勿扰时段内不发（失败通知仍发，避免用户错过异常）
	if [ "$tag" != "qsc_fail" ] && qsc_notify_quiet_now; then
		return 0
	fi
	title="${title:-$(qsc_t notify.title)}"
	tag="$(printf '%s' "$tag" | tr -d "'\"\r\n")"
	title="$(printf '%s' "$title" | tr -d "'\"\r\n")"
	body="$(printf '%s' "$body" | tr -d "'\"\r\n")"
	if command -v su >/dev/null 2>&1; then
		su -lp 2000 -c "cmd notification post -t '$title' '$tag' '$body'" >/dev/null 2>&1 && return 0
	fi
	cmd notification post -t "$title" "$tag" "$body" >/dev/null 2>&1 || true
}

# 取消指定 tag 的通知（失败静默）
qsc_notify_cancel() {
	local tag="$1"
	[ -n "$tag" ] || return 0
	tag="$(printf '%s' "$tag" | tr -d "'\"\r\n")"
	if command -v su >/dev/null 2>&1; then
		su -lp 2000 -c "cmd notification cancel '$tag'" >/dev/null 2>&1 && return 0
	fi
	cmd notification cancel "$tag" >/dev/null 2>&1 || true
}

# 常显功耗通知：把当前电量/温度/电流挂在状态栏，供快速查看待机耗电
# 配置 notify_power_status=1 开启；同文案会节流，避免每轮狂刷。
qsc_notify_power_status() {
	local en level temp ua ma abs_ua body title prev now force="$1"
	local batt_status flow _last nconf
	nconf="$(qsc_notify_conf)"
	[ -f "$nconf" ] || return 0
	en="$(sed -n 's/^notify_power_status=//p' "$nconf" 2>/dev/null | head -n1 | tr -d ' \r\n')"
	if [ "$en" != "1" ]; then
		if [ -f "$DATADIR/power_status_notify_on" ]; then
			qsc_notify_cancel qsc_power
			rm -f "$DATADIR/power_status_notify_on" \
				"$DATADIR/power_status_notify_body" \
				"$DATADIR/power_status_notify_at" 2>/dev/null
		fi
		return 0
	fi
	touch "$DATADIR/power_status_notify_on" 2>/dev/null
	level="$(qsc_cat_node "$PSDIR/battery/capacity" 2>/dev/null)"
	[ -z "$level" ] && level="--"
	temp="$(qsc_cat_node "$PSDIR/battery/temp" 2>/dev/null)"
	if [ -n "$temp" ] && type qsc_normalize_temperature >/dev/null 2>&1; then
		temp="$(qsc_normalize_temperature "$temp" "$PSDIR/battery/temp" 2>/dev/null)" || temp=""
	fi
	[ -z "$temp" ] && temp="--"
	ua="$(qsc_cat_node "$PSDIR/battery/current_now" 2>/dev/null)"
	uv="$(qsc_cat_node "$PSDIR/battery/voltage_now" 2>/dev/null)"
	batt_status="$(qsc_cat_node "$PSDIR/battery/status" 2>/dev/null)"
	case "$ua" in
		""|*[!0-9-]*) ma="--" ;;
		*)
			abs_ua="${ua#-}"
			case "$abs_ua" in ""|*[!0-9]*) ma="--" ;;
				*) ma=$((abs_ua / 1000)) ;;
			esac
			;;
	esac
	# 瞬时功耗估算：P(W) ≈ |I(µA)| × V(µV) / 1e12；无电压节点时仅显示 mA
	watts="--"
	case "$uv" in
		""|*[!0-9]*) ;;
		*)
			if [ "$ma" != "--" ]; then
				abs_uv="$uv"
				# mW = mA × mV / 1000
				_mv=$((abs_uv / 1000))
				_mw=$((ma * _mv / 1000))
				_w=$((_mw / 1000))
				_frac=$(((_mw % 1000) / 10))
				case "$_frac" in
					[0-9]) _frac="0${_frac}" ;;
				esac
				watts="${_w}.${_frac}W"
			fi
			;;
	esac
	if [ -f "$DATADIR/power_switch" ]; then
		flow="$(qsc_t notify.power_flow_stopped)"
	else
		case "$batt_status" in
			Charging|Full) flow="$(qsc_t notify.power_flow_charging)" ;;
			Discharging) flow="$(qsc_t notify.power_flow_discharging)" ;;
			"Not charging") flow="$(qsc_t notify.power_flow_not_charging)" ;;
			*)
				if [ "$ma" != "--" ] && [ "$ua" != "${ua#-}" ]; then
					flow="$(qsc_t notify.power_flow_discharging)"
				elif [ "$ma" != "--" ]; then
					flow="$(qsc_t notify.power_flow_charging)"
				else
					flow="$(qsc_t notify.power_flow_monitoring)"
				fi
				;;
		esac
	fi
	if [ "$ma" = "--" ]; then
		body="$(qsc_t notify.power_body "battery_level=$level" "temperature=$temp" "flow=$flow")"
	elif [ "$watts" = "--" ]; then
		body="$(qsc_t notify.power_body_current "battery_level=$level" "temperature=$temp" "flow=$flow" "current=$ma")"
	else
		body="$(qsc_t notify.power_body_watts "battery_level=$level" "temperature=$temp" "flow=$flow" "current=$ma" "watts=$watts")"
	fi
	title="$(qsc_t notify.power_title)"
	prev="$(cat "$DATADIR/power_status_notify_body" 2>/dev/null | tr -d '\r\n')"
	now="$(date +%s 2>/dev/null)"
	case "$now" in ""|*[!0-9]*) now=0 ;; esac
	if [ "$force" != "1" ] && [ "$body" = "$prev" ]; then
		_last="$(cat "$DATADIR/power_status_notify_at" 2>/dev/null | tr -d ' \r\n')"
		case "$_last" in ""|*[!0-9]*) _last=0 ;; esac
		# 文案未变时最多 60 秒刷新一次，防止系统吞掉常驻通知
		[ "$((now - _last))" -lt 60 ] 2>/dev/null && return 0
	fi
	printf '%s\n' "$body" >"$DATADIR/power_status_notify_body" 2>/dev/null
	printf '%s\n' "$now" >"$DATADIR/power_status_notify_at" 2>/dev/null
	title="$(printf '%s' "$title" | tr -d "'\"\r\n")"
	body="$(printf '%s' "$body" | tr -d "'\"\r\n")"
	if command -v su >/dev/null 2>&1; then
		su -lp 2000 -c "cmd notification post -t '$title' 'qsc_power' '$body'" >/dev/null 2>&1 && return 0
	fi
	cmd notification post -t "$title" "qsc_power" "$body" >/dev/null 2>&1 || true
}

# HH:MM → 当日分钟数（0–1439）；非法返回空
qsc_hm_to_min() {
	local hm="$1" h m
	hm="$(printf '%s' "$hm" | tr -d ' \r\n')"
	case "$hm" in
		[0-1][0-9]:[0-5][0-9] | 2[0-3]:[0-5][0-9]) ;;
		*) return 1 ;;
	esac
	h="${hm%%:*}"
	m="${hm##*:}"
	h="${h#0}"
	m="${m#0}"
	[ -n "$h" ] || h=0
	[ -n "$m" ] || m=0
	echo $((h * 60 + m))
}

# 当前时刻是否落在 start-end（支持跨天：22:00-08:00）
qsc_time_in_range() {
	local start="$1" end="$2" now_hm now_m start_m end_m
	now_hm="$(date +%H:%M 2>/dev/null)" || return 1
	now_m="$(qsc_hm_to_min "$now_hm")" || return 1
	start_m="$(qsc_hm_to_min "$start")" || return 1
	end_m="$(qsc_hm_to_min "$end")" || return 1
	if [ "$start_m" -le "$end_m" ]; then
		[ "$now_m" -ge "$start_m" ] && [ "$now_m" -lt "$end_m" ]
	else
		[ "$now_m" -ge "$start_m" ] || [ "$now_m" -lt "$end_m" ]
	fi
}

# 电量停充时段：无配置或任一命中 → 0（可生效）；有配置但未命中 → 1
qsc_power_stop_schedule_active() {
	local range start end any=0 line
	[ -f "$CONF" ] || return 0
	while IFS= read -r line || [ -n "$line" ]; do
		range="$(printf '%s' "$line" | sed 's/^power_stop_schedule=//;s/^\[//;s/\]$//' | tr -d ' \r\n')"
		[ -n "$range" ] || continue
		any=1
		case "$range" in
			*-*-*) continue ;;
			*-*)
				start="${range%%-*}"
				end="${range#*-}"
				if qsc_time_in_range "$start" "$end"; then
					return 0
				fi
				;;
		esac
	done <<EOF
$(grep '^power_stop_schedule=' "$CONF" 2>/dev/null)
EOF
	[ "$any" = "0" ] && return 0
	return 1
}

# 带超时的内核短锁（$1=锁名 $2=秒）。超时由内核自动释放，进程被杀也不会残留。
# 纳秒用字符串拼接：mksh 算术是 32 位
qsc_wakelock_hold() {
	local node="${QSC_SYSFS_ROOT:-}/sys/power/wake_lock"
	case "$2" in ""|0|*[!0-9]*) return 1 ;; esac
	[ -w "$node" ] || return 1
	echo "$1 ${2}000000000" >"$node" 2>/dev/null
}

qsc_wakelock_release() {
	local node="${QSC_SYSFS_ROOT:-}/sys/power/wake_unlock"
	[ -w "$node" ] || return 1
	echo "$1" >"$node" 2>/dev/null
}

# 兼容旧名
_debug_step() { qsc_debug_step "$@"; }
_safe_cat() { qsc_safe_cat "$@"; }
_normalize_temperature() { qsc_normalize_temperature "$@"; }
