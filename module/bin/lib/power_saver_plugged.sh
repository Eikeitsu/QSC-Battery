#!/system/bin/sh
# power_saver: plugged detection
qsc_ps_plugged() {
	local now="${QSC_PS_NOW:-0}"
	if [ "$now" -gt 0 ] 2>/dev/null &&
		[ "$now" = "${QSC_PS_PLUG_CACHE_AT:-}" ]; then
		[ "${QSC_PS_PLUG_CACHE_VAL:-0}" = "1" ]
		return $?
	fi
	if qsc_ps_plugged_scan; then
		QSC_PS_PLUG_CACHE_VAL=1
		QSC_PS_PLUG_CACHE_AT="$now"
		return 0
	fi
	QSC_PS_PLUG_CACHE_VAL=0
	QSC_PS_PLUG_CACHE_AT="$now"
	return 1
}

# 明显在放电 / 靠电池：戳破 present 假插电。
# 注意：MCA/K90U 插电充电时常报 Not charging 且 |I| 很大——绝不能据此判放电，
# 否则会否决 present/VBUS，整轮 charge_eval=0（多机停充失效的常见原因）。
qsc_ps_looks_discharging() {
	local st
	if qsc_ps_read "$PSDIR/battery/status"; then
		st="$QSC_PS_VAL"
		case "$st" in
			Discharging|discharging) ;;
			*) return 1 ;;
		esac
	else
		return 1
	fi
	# 仅 status=Discharging 时，|I|>10mA 视为在耗电（含 mA 口径）
	qsc_ps_current_abs_ua || return 1
	[ "${QSC_PS_CUR_UA:-0}" -gt 10000 ] 2>/dev/null
}

# USB VBUS 约 >3V（µV 或 mV）
# µV：>3_000_000 直接信；mV(3k..20k) 仅当 usb present/online=1（避免 18000/25000 噪声假插电）。
qsc_ps_vbus_live() {
	local v _uo _up
	qsc_ps_read "$PSDIR/usb/voltage_now" || return 1
	v="$QSC_PS_VAL"
	case "$v" in
		""|*[!0-9]*) return 1 ;;
	esac
	if [ "$v" -gt 3000000 ] 2>/dev/null; then
		return 0
	fi
	# mV 口径：无端口旁证不认（Pixel/K90U 未插电噪声常落在此区间）
	if [ "$v" -ge 3000 ] 2>/dev/null && [ "$v" -le 20000 ] 2>/dev/null; then
		_uo=""
		_up=""
		qsc_ps_read "$PSDIR/usb/online" && _uo="$QSC_PS_VAL"
		qsc_ps_read "$PSDIR/usb/present" && _up="$QSC_PS_VAL"
		[ "$_uo" = "1" ] || [ "$_up" = "1" ] || return 1
		return 0
	fi
	return 1
}

# 充电口类型非 Unknown/None（含 MCA real_type：K90U 等 usb/type 常一直 Unknown）
# Pixel：usb/type 恒为 USB（插拔不变）——不当证据；看 usb_type 方括号选型。
qsc_ps_type_live() {
	local p v
	# usb_type："Unknown SDP [DCP]" / "[Unknown] SDP…" —— 方括号内为当前选型
	if qsc_ps_read "$PSDIR/usb/usb_type"; then
		v="$QSC_PS_VAL"
		case "$v" in
			*"[Unknown]"*|*"[UNKNOWN]"*|*"[None]"*|*"[NONE]"*) ;;
			*"["*"]"*) return 0 ;;
		esac
	fi
	for p in "$PSDIR/usb/real_type" "$PSDIR/usb/type" \
		/sys/devices/platform/soc/soc:mca_business_charger/real_type \
		/sys/devices/platform/soc/soc:mca_charger/real_type \
		/sys/class/xm_power/charger/mca_business_charger/real_type; do
		if qsc_ps_read "$p"; then
			v="$QSC_PS_VAL"
			case "$v" in
				""|Unknown|UNKNOWN|None|NONE|USB) ;;
				*) return 0 ;;
			esac
		fi
	done
	return 1
}

# K90U/MCA：未插电基线 real_type=Unknown、power_max=0、quick_charge_type=0；
# 插电后即使 online=0 / 掉 VBUS，这三项也会非空/非零，作强适配器证据。
qsc_ps_mca_adapter_live() {
	local p v
	for p in \
		/sys/devices/platform/soc/soc:mca_business_charger/real_type \
		/sys/devices/platform/soc/soc:mca_charger/real_type \
		/sys/class/xm_power/charger/mca_business_charger/real_type; do
		if qsc_ps_read "$p"; then
			v="$QSC_PS_VAL"
			case "$v" in
				""|Unknown|UNKNOWN|None|NONE) ;;
				*) return 0 ;;
			esac
		fi
	done
	for p in \
		/sys/devices/platform/soc/soc:mca_business_charger/power_max \
		/sys/devices/platform/soc/soc:mca_business_charger/quick_charge_type \
		/sys/devices/platform/soc/soc:mca_strategy_quick_charge/power_max \
		/sys/devices/platform/soc/soc:mca_strategy_quick_charge/quick_charge_type; do
		if qsc_ps_read "$p"; then
			v="$QSC_PS_VAL"
			case "$v" in
				""|*[!0-9]*) ;;
				0) ;;
				*) return 0 ;;
			esac
		fi
	done
	return 1
}

# 把 current_now 归一成 µA 绝对值（有的机报 mA）。
# 结果写入 QSC_PS_CUR_UA；失败返回 1。
qsc_ps_current_abs_ua() {
	local p cur cur_int
	QSC_PS_CUR_UA=0
	for p in "$PSDIR/battery/current_now" \
		"$PSDIR/bms/current_now" \
		"$PSDIR/soc/current_now"; do
		if qsc_ps_read "$p"; then
			cur="$QSC_PS_VAL"
			case "$cur" in
				-|""|*[!0-9-]*) continue ;;
			esac
			cur_int="${cur#-}"
			case "$cur_int" in
				""|*[!0-9]*) continue ;;
			esac
			# |I|<10000 更像 mA（1.5A→1500）；常见充电电流远大于 10A(µA 口径)
			if [ "$cur_int" -gt 0 ] 2>/dev/null && [ "$cur_int" -lt 10000 ] 2>/dev/null; then
				cur_int=$((cur_int * 1000))
			fi
			QSC_PS_CUR_UA="$cur_int"
			return 0
		fi
	done
	return 1
}

# 明显在充电：|I|≥150mA。MTK/MCA 常 online=0 + Not charging 但仍大电流。
# K90U 未插电待机也常 |I|≥150mA 且 status=Discharging（诊断约 193~357mA）——
# 绝不能单靠绝对值判「在充」，否则 Action 假插电、DeepPark lean 永远进不去。
qsc_ps_charging_current_live() {
	if qsc_ps_looks_discharging; then
		return 1
	fi
	if qsc_ps_read "$PSDIR/battery/status"; then
		case "$QSC_PS_VAL" in
			Discharging|discharging) return 1 ;;
		esac
	fi
	qsc_ps_current_abs_ua || return 1
	[ "${QSC_PS_CUR_UA:-0}" -ge 150000 ] 2>/dev/null
}

# 电池侧充电态（非 Discharging）
qsc_ps_status_charge_like() {
	local st
	qsc_ps_read "$PSDIR/battery/status" || return 1
	st="$QSC_PS_VAL"
	case "$st" in
		Charging|charging|Full|full|"Not charging"|Notcharging|not_charging) return 0 ;;
	esac
	return 1
}

# XP 插拔事实（仅注入且文件可读时）。无 XP → 返回 1，调用方当没这路。
# 成功时：QSC_PS_XP_PLUG=plug|unplug，QSC_PS_XP_PLUG_AGE=秒。
qsc_ps_xp_plug_read() {
	local f=/data/system/qsc_xp_plug line st mt now
	QSC_PS_XP_PLUG=""
	QSC_PS_XP_PLUG_AGE=999999
	[ -f /data/system/qsc_xp_off ] && return 1
	type qsc_fg_xp_injected >/dev/null 2>&1 || return 1
	qsc_fg_xp_injected || return 1
	[ -f "$f" ] || return 1
	IFS= read -r line <"$f" 2>/dev/null || return 1
	st="$(printf '%s' "$line" | awk -F'\t' 'NF{print $NF; exit}' | tr -d ' \r\n')"
	case "$st" in
		plug|unplug) ;;
		*) return 1 ;;
	esac
	mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
	now="$(date +%s 2>/dev/null || echo 0)"
	case "$mt:$now" in *[!0-9:]*) return 1 ;; esac
	QSC_PS_XP_PLUG="$st"
	QSC_PS_XP_PLUG_AGE=$((now - mt))
	[ "$QSC_PS_XP_PLUG_AGE" -ge 0 ] 2>/dev/null || QSC_PS_XP_PLUG_AGE=999999
	return 0
}

# 近窗内 XP 报 unplug（否决粘 present）
qsc_ps_xp_plug_recent_unplug() {
	qsc_ps_xp_plug_read || return 1
	[ "$QSC_PS_XP_PLUG" = "unplug" ] || return 1
	[ "${QSC_PS_XP_PLUG_AGE:-999999}" -le "${QSC_XP_UNPLUG_HINT_SEC:-120}" ] 2>/dev/null
}

# XP 认为仍插着（边沿为 plug；年龄不限，直到下一次 unplug）
qsc_ps_xp_plug_says_plugged() {
	qsc_ps_xp_plug_read || return 1
	[ "$QSC_PS_XP_PLUG" = "plug" ]
}

# present=1 旁证：优先 VBUS / 类型 / 大电流；
# MCA 充电时常掉 VBUS 且 online=0，允许「present + 充电态」；
# 有 XP 时：近期 unplug 否决孤立 present；plug 可作为旁证。
# 停充标记冷却期内允许单信 present；
# 过期后孤立 present（且放电）视为未插电，避免粘 present + 残留 power_switch。
qsc_ps_present_corroborated() {
	local now last
	# XP 刚报拔线：不要用孤立 present 撑住「已插电」（K90U 粘 present）
	if qsc_ps_xp_plug_recent_unplug; then
		qsc_ps_dbg ps_xp_plug debug "XP 近期 unplug，否决孤立 present 旁证"
		return 1
	fi
	qsc_ps_vbus_live && return 0
	qsc_ps_type_live && return 0
	qsc_ps_mca_adapter_live && return 0
	qsc_ps_charging_current_live && return 0
	if qsc_ps_xp_plug_says_plugged; then
		qsc_ps_dbg ps_xp_plug debug "XP plug 旁证 present"
		return 0
	fi
	# MCA/xm_power：线还在但 VBUS/online 被掐时，允许 present + Charging/Full。
	# 不把 Not charging 算进来：K90U 未插电待机也常报 Not charging + 粘 present，
	# 会误判成已插电（Action 测开关、拔线检测都会坏）。停充维持靠 VBUS/类型/MCA 适配器信号。
	if type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
		if qsc_ps_read "$PSDIR/battery/status"; then
			case "$QSC_PS_VAL" in
				Charging|charging|Full|full)
					if ! qsc_ps_looks_discharging; then
						return 0
					fi
					;;
			esac
		fi
	fi
	if [ -f "$DATADIR/power_switch" ]; then
		now="$(date +%s 2>/dev/null)"
		last="$(cat "$DATADIR/power_stop_ts" 2>/dev/null | tr -d ' \r\n')"
		case "$last" in ""|*[!0-9]*) last=0 ;; esac
		if [ -n "$now" ] && [ "$last" -gt 0 ] 2>/dev/null \
			&& [ "$((now - last))" -lt "${QSC_UNPLUG_COOLDOWN:-90}" ] 2>/dev/null; then
			return 0
		fi
	fi
	return 1
}

# online=1 旁证（usb/ac 等）。
# MCA 充电常报 Not charging + online=1（可无 VBUS 节点），必须放行。
# 仅明显放电时要求 VBUS/MCA，避免 K90U 假 PLUG。
# 智能插座：UCSI 粘 online 走 qsc_ps_ucsi_online_ok；供电消失靠 adapter_power 边沿。
qsc_ps_online_corroborated() {
	if qsc_ps_looks_discharging; then
		qsc_ps_vbus_live && return 0
		qsc_ps_mca_adapter_live && return 0
		return 1
	fi
	return 0
}

# UCSI/TCPM online=1：比 usb/online 更容易粘住。
# 停充中 / Not charging / 放电 → 必须 VBUS 或 MCA 适配器，否则视为智能插座已断电。
qsc_ps_ucsi_online_ok() {
	local st=""
	if qsc_ps_vbus_live || qsc_ps_mca_adapter_live; then
		return 0
	fi
	if [ -f "$DATADIR/power_switch" ]; then
		return 1
	fi
	if qsc_ps_looks_discharging; then
		return 1
	fi
	if qsc_ps_read "$PSDIR/battery/status"; then
		st="$QSC_PS_VAL"
		case "$st" in
			"Not charging"|Notcharging|not_charging) return 1 ;;
		esac
	fi
	# Charging/Full 等：允许单信 UCSI（Pixel TCPM）
	return 0
}

# 适配器是否真的在供电（VBUS / MCA 能力）。线还插着但智能插座断电时为假。
qsc_ps_adapter_power_live() {
	qsc_ps_vbus_live && return 0
	qsc_ps_mca_adapter_live && return 0
	return 1
}

# 详细日志：智能插座/供电排障快照。why=rise|fall|sample|lean_exit；force=1 边沿必打。
# 平常约 90s 一条，避免 maintain 整夜刷屏。
qsc_ps_adapter_power_dump() {
	local why="${1:-sample}" force="${2:-0}" now=0 last=0
	local live=0 plugged=0 vbus=0 mca=0
	local _uo _up _uv _ut _urt _st _cur _ucsi _as _is _cs _xp _pmax
	type qsc_debug_enabled >/dev/null 2>&1 || return 0
	qsc_debug_enabled || return 0
	now="${QSC_PS_NOW:-0}"
	case "$now" in ""|*[!0-9]*) now="$(date +%s 2>/dev/null | tr -d ' \r\n')" ;; esac
	case "$now" in ""|*[!0-9]*) now=0 ;; esac
	if [ "$force" != "1" ] && [ "$now" -gt 0 ] 2>/dev/null; then
		last="${QSC_PS_ADAPTER_DUMP_AT:-0}"
		case "$last" in ""|*[!0-9]*) last=0 ;; esac
		[ "$last" -gt 0 ] 2>/dev/null &&
			[ $((now - last)) -lt 90 ] 2>/dev/null && return 0
		QSC_PS_ADAPTER_DUMP_AT="$now"
	elif [ "$now" -gt 0 ] 2>/dev/null; then
		QSC_PS_ADAPTER_DUMP_AT="$now"
	fi
	qsc_ps_adapter_power_live && live=1
	type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged && plugged=1
	type qsc_ps_vbus_live >/dev/null 2>&1 && qsc_ps_vbus_live && vbus=1
	type qsc_ps_mca_adapter_live >/dev/null 2>&1 && qsc_ps_mca_adapter_live && mca=1
	_uo="$(cat "$PSDIR/usb/online" 2>/dev/null | tr -d ' \r\n')"
	_up="$(cat "$PSDIR/usb/present" 2>/dev/null | tr -d ' \r\n')"
	_uv="$(cat "$PSDIR/usb/voltage_now" 2>/dev/null | tr -d ' \r\n')"
	_ut="$(cat "$PSDIR/usb/type" 2>/dev/null | tr -d '\r\n' | tr ' ' '_')"
	_urt="$(cat "$PSDIR/usb/real_type" 2>/dev/null | tr -d '\r\n' | tr ' ' '_')"
	_st="$(cat "$PSDIR/battery/status" 2>/dev/null | tr -d '\r\n' | tr ' ' '_')"
	_cur="$(cat "$PSDIR/battery/current_now" 2>/dev/null | tr -d ' \r\n')"
	_ucsi=""
	for _p in "$PSDIR"/ucsi-source-psy*/online "$PSDIR"/ucsi*/online \
		"$PSDIR"/tcpm-source-psy*/online; do
		[ -e "$_p" ] || continue
		_ucsi="$(cat "$_p" 2>/dev/null | tr -d ' \r\n')"
		[ -n "$_ucsi" ] && break
	done
	_pmax="$(cat /sys/devices/platform/soc/soc:mca_business_charger/power_max 2>/dev/null | tr -d ' \r\n')"
	[ -n "$_pmax" ] ||
		_pmax="$(cat /sys/class/xm_power/charger/mca_business_charger/power_max 2>/dev/null | tr -d ' \r\n')"
	_as="$(cat "$DATADIR/active_switch" 2>/dev/null | tr -d ' \r\n')"
	_is="$(cat /sys/class/qcom-battery/input_suspend 2>/dev/null | tr -d ' \r\n')"
	[ -n "$_is" ] ||
		_is="$(cat "$PSDIR/battery/input_suspend" 2>/dev/null | tr -d ' \r\n')"
	_cs="$(cat /sys/class/qcom-battery/charging_suspend_battery 2>/dev/null | tr -d ' \r\n')"
	_xp="$(cat /data/system/qsc_xp_plug 2>/dev/null | head -n1 | tr -d '\r\n' | tr ' ' '_')"
	qsc_dbg "adapter_pwr[$why] live=$live plugged=$plugged vbus=$vbus mca=$mca usb_online=${_uo:-?} usb_present=${_up:-?} vbus_uv=${_uv:-?} ucsi=${_ucsi:-?} type=${_ut:-?} real_type=${_urt:-?} status=${_st:-?} cur=${_cur:-?} mca_pmax=${_pmax:-?} power_switch=$([ -f "$DATADIR/power_switch" ] && echo 1 || echo 0) active=${_as:--} input_suspend=${_is:-?} chg_suspend=${_cs:-?} xp_plug=${_xp:-?}"
}

# 采样并比较上一拍适配器供电。stdout 无输出；返回码：
# 0=无边沿/首样  1=通电上升沿  2=断电下降沿
qsc_ps_adapter_power_edge() {
	local live=0 prev
	qsc_ps_adapter_power_live && live=1
	prev="$(cat "$DATADIR/.adapter_power" 2>/dev/null | tr -d ' \r\n')"
	printf '%s\n' "$live" >"$DATADIR/.adapter_power" 2>/dev/null
	case "$prev" in
		0|1) ;;
		*)
			# 首样也打一帧，便于对照「停充后基线」
			qsc_ps_adapter_power_dump "init" 1
			return 0
			;;
	esac
	if [ "$prev" = "0" ] && [ "$live" = "1" ]; then
		return 1
	fi
	if [ "$prev" = "1" ] && [ "$live" = "0" ]; then
		return 2
	fi
	return 0
}

# 智能插座通断：下降沿按拔线还原；上升沿清停充迟滞并当新插电。
# 返回 0=处理了边沿（调用方应退出 lean / 跑满轮）；1=无边沿。
qsc_ps_handle_adapter_power_edges() {
	local edge=0
	type qsc_ps_adapter_power_edge >/dev/null 2>&1 || return 1
	qsc_ps_adapter_power_edge
	edge=$?
	case "$edge" in
		1)
			# 通电：即使此前被粘 UCSI 当成「一直插着」，也按新插电复评
			QSC_PS_PLUG_CACHE_AT=0
			QSC_PS_PLUG_CACHE_VAL=0
			rm -f "$DATADIR/.qscd_maintain_stable" \
				"$DATADIR/.unplug_noted" "$DATADIR/unplug_streak" 2>/dev/null
			qsc_ps_adapter_power_dump "rise" 1
			qsc_log info "检测到适配器通电（VBUS/MCA），按新插电复评"
			if [ -f "$DATADIR/power_switch" ] &&
				type qsc_unplug_restore_enabled >/dev/null 2>&1 &&
				qsc_unplug_restore_enabled; then
				# 断电边沿若漏检，回电时清掉停充迟滞，否则会卡到 power_start
				type qsc_build_switch_list >/dev/null 2>&1 &&
					qsc_build_switch_list 2>/dev/null || true
				if type qsc_power_start >/dev/null 2>&1; then
					start_ok=0
					qsc_power_start
					if [ "${start_ok:-0}" = "1" ]; then
						rm -f "$DATADIR/power_switch" "$DATADIR/temp_switch" \
							"$DATADIR/battery_switch" "$DATADIR/app_stop_flag" \
							"$DATADIR/resume_fail_hint" \
							"$DATADIR/charge_full_done" "$DATADIR/charge_full_since" \
							"$DATADIR/now_c" 2>/dev/null
						type qsc_clear_active_switch >/dev/null 2>&1 &&
							qsc_clear_active_switch
						type qsc_stop_wakelock_release >/dev/null 2>&1 &&
							qsc_stop_wakelock_release
						qsc_log info "适配器通电：已清除停充迟滞 [$start_node <- $start_val]"
					fi
				fi
			fi
			rm -f "$DATADIR/power_off" 2>/dev/null
			touch "$DATADIR/power_on" "$DATADIR/.plug_seen" 2>/dev/null
			type qsc_event_plug >/dev/null 2>&1 &&
				qsc_event_plug "适配器通电（智能插座/供电恢复）"
			return 0
			;;
		2)
			QSC_PS_PLUG_CACHE_AT=0
			QSC_PS_PLUG_CACHE_VAL=0
			rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
			qsc_ps_adapter_power_dump "fall" 1
			qsc_log info "检测到适配器断电（智能插座/供电断开），按拔线处理"
			type qsc_note_unplug_edge >/dev/null 2>&1 &&
				qsc_note_unplug_edge "适配器断电"
			if type qsc_unplug_restore_enabled >/dev/null 2>&1 &&
				qsc_unplug_restore_enabled; then
				if [ -f "$DATADIR/power_switch" ] ||
					{ type qsc_sticky_stop_nodes_present >/dev/null 2>&1 &&
						qsc_sticky_stop_nodes_present; }; then
					type qsc_build_switch_list >/dev/null 2>&1 &&
						qsc_build_switch_list 2>/dev/null || true
					if type qsc_power_start >/dev/null 2>&1; then
						start_ok=0
						qsc_power_start
						if [ "${start_ok:-0}" = "1" ]; then
							rm -f "$DATADIR/power_switch" "$DATADIR/temp_switch" \
								"$DATADIR/battery_switch" "$DATADIR/app_stop_flag" \
								"$DATADIR/resume_fail_hint" \
								"$DATADIR/charge_full_done" "$DATADIR/charge_full_since" \
								"$DATADIR/now_c" 2>/dev/null
							type qsc_clear_active_switch >/dev/null 2>&1 &&
								qsc_clear_active_switch
							type qsc_stop_wakelock_release >/dev/null 2>&1 &&
								qsc_stop_wakelock_release
							qsc_log info "适配器断电：已还原充电节点 [$start_node <- $start_val]"
						else
							touch "$DATADIR/resume_fail_hint" 2>/dev/null
							qsc_log_once adapter_off warn "适配器断电后还原节点失败，将重试"
						fi
					fi
				fi
			fi
			return 0
			;;
	esac
	# 无边沿：详细日志下周期性采样，对照粘 online / 掉 VBUS
	qsc_ps_adapter_power_dump "sample" 0
	return 1
}

qsc_ps_any_port_present() {
	local p
	for p in "$PSDIR/usb/present" "$PSDIR/qc_usb/present" \
		"$PSDIR/wireless/present" "$PSDIR/ac/present" \
		"$PSDIR/main-charger/present"; do
		if qsc_ps_read "$p" && [ "$QSC_PS_VAL" = "1" ]; then
			return 0
		fi
	done
	return 1
}

qsc_ps_any_port_online() {
	local p
	for p in "$PSDIR/usb/online" \
		"$PSDIR/qc_usb/online" \
		"$PSDIR/ac/online" \
		"$PSDIR/dc/online" \
		"$PSDIR/wireless/online" \
		"$PSDIR/charger/online" \
		"$PSDIR/main-charger/online" \
		"$PSDIR/battery/charger_online"; do
		if qsc_ps_read "$p" && [ "$QSC_PS_VAL" = "1" ]; then
			return 0
		fi
	done
	for p in "$PSDIR"/ucsi*/online "$PSDIR"/ucsi-source-psy*/online \
		"$PSDIR"/tcpm-source-psy*/online "$PSDIR"/tcpm*/online; do
		[ -e "$p" ] || continue
		if qsc_ps_read "$p" && [ "$QSC_PS_VAL" = "1" ]; then
			# 停充/Not charging 时 UCSI 常粘住，须 VBUS/MCA
			if qsc_ps_ucsi_online_ok; then
				return 0
			fi
		fi
	done
	return 1
}

qsc_ps_plugged_scan() {
	local p v
	for p in "$PSDIR/usb/online" \
		"$PSDIR/qc_usb/online" \
		"$PSDIR/ac/online" \
		"$PSDIR/dc/online" \
		"$PSDIR/wireless/online" \
		"$PSDIR/charger/online" \
		"$PSDIR/main-charger/online" \
		"$PSDIR/battery/charger_online"; do
		if qsc_ps_read "$p" && [ "$QSC_PS_VAL" = "1" ]; then
			if ! qsc_ps_online_corroborated; then
				qsc_ps_dbg ps_online debug "忽略 $p=1：放电中且无 VBUS/MCA 旁证"
				continue
			fi
			qsc_ps_dbg ps_online debug "判定已插电：$p=1"
			return 0
		fi
	done
	# K90U：UCSI；Pixel Tensor：tcpm-source-psy-*（插电常与 usb/online 同步）
	for p in "$PSDIR"/ucsi*/online "$PSDIR"/ucsi-source-psy*/online \
		"$PSDIR"/tcpm-source-psy*/online "$PSDIR"/tcpm*/online; do
		[ -e "$p" ] || continue
		if qsc_ps_read "$p" && [ "$QSC_PS_VAL" = "1" ]; then
			if ! qsc_ps_ucsi_online_ok; then
				qsc_ps_dbg ps_online debug "忽略 UCSI/TCPM online=1：无 VBUS/MCA（$p）"
				continue
			fi
			qsc_ps_dbg ps_online debug "判定已插电：UCSI/TCPM online=1（$p）"
			return 0
		fi
	done
	# K90U / MCA：online 常为 0；present 需旁证（见 qsc_ps_present_corroborated）
	# 注意：未插电时 wireless/main-charger 的 voltage_now≈电池电压——绝不能当 VBUS。
	for p in "$PSDIR/usb/present" "$PSDIR/qc_usb/present" \
		"$PSDIR/wireless/present" "$PSDIR/ac/present" \
		"$PSDIR/main-charger/present"; do
		if qsc_ps_read "$p" && [ "$QSC_PS_VAL" = "1" ]; then
			# VBUS/类型/MCA 适配器优先：停充后会放电，不能先因放电否决真插电
			if qsc_ps_vbus_live || qsc_ps_type_live || qsc_ps_mca_adapter_live; then
				qsc_ps_dbg ps_present debug "判定已插电：${p##*/}=1（有 VBUS/类型/MCA 旁证）"
				return 0
			fi
			# XP 近期 unplug + 放电：粘 present 直接丢掉（无 XP 不进此支）
			if qsc_ps_xp_plug_recent_unplug && qsc_ps_looks_discharging; then
				qsc_ps_dbg ps_xp_plug debug "忽略粘 ${p##*/}=1：XP unplug + 放电"
				continue
			fi
			if qsc_ps_looks_discharging; then
				qsc_ps_dbg ps_present debug "忽略孤立 ${p##*/}=1：伴随明显放电且无旁证"
				continue
			fi
			if ! qsc_ps_present_corroborated; then
				qsc_ps_dbg ps_present debug "忽略孤立 ${p##*/}=1（无 VBUS/类型/电流/MCA/XP 旁证）"
				continue
			fi
			qsc_ps_dbg ps_present debug "判定已插电：${p##*/}=1（online 可能为 0）"
			return 0
		fi
	done
	# 类型/MCA/VBUS 不能单信：K90U 未插电时类型偶发抖动，会假 PLUG/UNPLUG
	if qsc_ps_type_live || qsc_ps_mca_adapter_live; then
		if qsc_ps_any_port_online || qsc_ps_any_port_present || qsc_ps_vbus_live; then
			qsc_ps_dbg ps_type debug "判定已插电：类型/MCA + 端口/VBUS"
			return 0
		fi
		qsc_ps_dbg ps_type debug "忽略孤立类型/MCA（无 online/present/VBUS）"
	fi
	if qsc_ps_vbus_live; then
		v="$QSC_PS_VAL"
		# 放电且无端口时，孤立 VBUS 也不可靠；有 online/present 才认
		if qsc_ps_looks_discharging && ! qsc_ps_any_port_online && ! qsc_ps_any_port_present; then
			qsc_ps_dbg ps_voltage debug "忽略孤立 USB 电压（放电且无端口）：$v"
		else
			qsc_ps_dbg ps_voltage debug "判定已插电：USB 电压有效（$v）"
			return 0
		fi
	fi
	# Charging/Full：一加等机型未插电仍可能报 Charging——无端口证据时不得单信。
	# Not charging：无端口证据时忽略（K90U 未插电待机也报）。
	# 例外：非 Discharging 且 |I|≥150mA 视为仍在充（K60U MTK 常见 online=0 + Not charging）。
	if qsc_ps_read "$PSDIR/battery/status"; then
		case "$QSC_PS_VAL" in
			Charging|Full)
				if qsc_ps_read "$PSDIR/battery/online" && [ "$QSC_PS_VAL" = "1" ]; then
					qsc_ps_dbg ps_status debug "判定已插电：battery/online=1"
					return 0
				fi
				if qsc_ps_charging_current_live; then
					qsc_ps_dbg ps_current debug "判定已插电：Charging/Full 且 |I|≥150mA"
					return 0
				fi
				qsc_ps_dbg ps_status debug "忽略孤立 status（无端口 online/present）"
				;;
			"Not charging")
				if qsc_ps_looks_discharging; then
					qsc_ps_dbg ps_status debug "判定未插电：Not charging 且放电中"
					return 1
				fi
				if qsc_ps_charging_current_live; then
					qsc_ps_dbg ps_current debug "判定已插电：Not charging 但 |I|≥150mA（MTK 常见）"
					return 0
				fi
				qsc_ps_dbg ps_status debug "忽略孤立 Not charging（无端口证据，避免假插电）"
				;;
		esac
	fi
	qsc_ps_dbg ps_none debug "判定未插电：无 online/present/VBUS/类型/MCA/大电流证据"
	return 1
}

# 未插电且无停充维持时可跳过整轮；简介由 worker/XP，不再靠 FULL_MAX_GAP 强行满轮。
# （变量仍保留，深睡路径可能写入，仅作兼容/诊断。）
QSC_PS_FULL_MAX_GAP=1800
