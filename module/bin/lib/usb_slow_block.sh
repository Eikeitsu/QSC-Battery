#!/system/bin/sh
# 禁止 USB / 低速充电（Scene 同类）：电量足够时拦截 SDP/电脑口等慢充。
# 只写 input_current_limit / input_suspend；从不关 usb/online。

QSC_USB_SLOW_ICL_CANDIDATES="\
/sys/class/power_supply/usb/input_current_limit \
/sys/class/power_supply/usb/current_max \
/sys/class/power_supply/pc_port/input_current_limit"

QSC_USB_SLOW_SUSPEND_CANDIDATES="\
/sys/class/power_supply/usb/input_suspend \
/sys/class/power_supply/pc_port/input_suspend \
/sys/class/power_supply/qc_usb/input_suspend"

# 快充/协议口：明确非慢充
qsc_usb_slow_is_fast_token() {
	case "$1" in
		# 更具体的子串放前面，避免 *DCP*/*PD* 盖住 HVDCP/PPS（SC2221/SC2222）
		*HVDCP*|*PPS*|*DCP*|*CDP*|*PD*|*QC*|*UFCS*|*SVOOC*|*Dash*|*Super*|*Wireless*|*WLS*|*APPLE*)
			return 0
			;;
	esac
	return 1
}

# 慢充口 token
qsc_usb_slow_is_slow_token() {
	case "$1" in
		SDP|USB|Usb|USB_SDP|USB_DCP_SDP) return 0 ;;
		*SDP*) return 0 ;;
	esac
	return 1
}

# 判定当前是否为慢充口（SDP / USB / 电脑口）
qsc_usb_slow_is_slow_adapter() {
	local v p bracket
	v="$(cat /sys/class/power_supply/usb/usb_type 2>/dev/null | tr -d '\r\n')"
	if [ -n "$v" ]; then
		bracket="$(printf '%s' "$v" | sed -n 's/.*\[\([^]]*\)\].*/\1/p')"
		if [ -n "$bracket" ]; then
			qsc_usb_slow_is_fast_token "$bracket" && return 1
			qsc_usb_slow_is_slow_token "$bracket" && return 0
		fi
		qsc_usb_slow_is_fast_token "$v" && return 1
		qsc_usb_slow_is_slow_token "$v" && return 0
	fi
	for p in /sys/class/power_supply/usb/real_type \
		/sys/class/power_supply/usb/type \
		/sys/class/power_supply/pc_port/type; do
		[ -f "$p" ] || continue
		v="$(cat "$p" 2>/dev/null | tr -d ' \r\n')"
		case "$v" in
			""|Unknown|UNKNOWN|None|NONE) continue ;;
		esac
		qsc_usb_slow_is_fast_token "$v" && return 1
		qsc_usb_slow_is_slow_token "$v" && return 0
	done
	v="$(cat /sys/class/power_supply/pc_port/online 2>/dev/null | tr -d ' \r\n')"
	[ "$v" = "1" ] && return 0
	return 1
}

qsc_usb_slow_block_clear() {
	local node prev
	node="$(cat "$DATADIR/usb_slow_block_node" 2>/dev/null | tr -d ' \r\n')"
	prev="$(cat "$DATADIR/usb_slow_block_prev" 2>/dev/null | tr -d ' \r\n')"
	if [ -n "$node" ] && [ -f "$node" ] && [ -n "$prev" ]; then
		chmod 0644 "$node" 2>/dev/null
		echo "$prev" >"$node" 2>/dev/null || true
	fi
	rm -f "$DATADIR/usb_slow_block_mode" "$DATADIR/usb_slow_block_node" \
		"$DATADIR/usb_slow_block_prev" "$DATADIR/usb_slow_block_active"
	return 0
}

# 尝试限制慢充口输入；成功返回 0
qsc_usb_slow_block_apply() {
	local node cur
	node="$(cat "$DATADIR/usb_slow_block_node" 2>/dev/null | tr -d ' \r\n')"
	if [ -n "$node" ] && [ -f "$node" ] && [ -f "$DATADIR/usb_slow_block_active" ]; then
		case "$(cat "$DATADIR/usb_slow_block_mode" 2>/dev/null | tr -d ' \r\n')" in
			icl)
				chmod 0644 "$node" 2>/dev/null
				echo 0 >"$node" 2>/dev/null || echo 50000 >"$node" 2>/dev/null || true
				return 0
				;;
			suspend)
				chmod 0644 "$node" 2>/dev/null
				echo 1 >"$node" 2>/dev/null || true
				return 0
				;;
		esac
	fi

	for node in $QSC_USB_SLOW_ICL_CANDIDATES; do
		[ -f "$node" ] || continue
		cur="$(cat "$node" 2>/dev/null | tr -d ' \r\n')"
		case "$cur" in
			""|*[!0-9-]*) continue ;;
		esac
		chmod 0644 "$node" 2>/dev/null
		echo "$cur" >"$DATADIR/usb_slow_block_prev" 2>/dev/null
		echo "$node" >"$DATADIR/usb_slow_block_node" 2>/dev/null
		echo icl >"$DATADIR/usb_slow_block_mode" 2>/dev/null
		if echo 0 >"$node" 2>/dev/null || echo 50000 >"$node" 2>/dev/null; then
			touch "$DATADIR/usb_slow_block_active" 2>/dev/null
			return 0
		fi
		rm -f "$DATADIR/usb_slow_block_prev" "$DATADIR/usb_slow_block_node" \
			"$DATADIR/usb_slow_block_mode"
	done

	for node in $QSC_USB_SLOW_SUSPEND_CANDIDATES; do
		[ -f "$node" ] || continue
		cur="$(cat "$node" 2>/dev/null | tr -d ' \r\n')"
		case "$cur" in
			0|1) ;;
			*) continue ;;
		esac
		chmod 0644 "$node" 2>/dev/null
		echo "$cur" >"$DATADIR/usb_slow_block_prev" 2>/dev/null
		echo "$node" >"$DATADIR/usb_slow_block_node" 2>/dev/null
		echo suspend >"$DATADIR/usb_slow_block_mode" 2>/dev/null
		if echo 1 >"$node" 2>/dev/null; then
			touch "$DATADIR/usb_slow_block_active" 2>/dev/null
			return 0
		fi
		rm -f "$DATADIR/usb_slow_block_prev" "$DATADIR/usb_slow_block_node" \
			"$DATADIR/usb_slow_block_mode"
	done
	return 1
}

# 主循环调用：依赖 battery_level / battery_powered
qsc_usb_slow_block_tick() {
	local en min_lv
	[ -f "$CURRENT_CONF" ] || {
		qsc_usb_slow_block_clear
		return 0
	}
	en="$(qsc_current_conf_get usb_slow_block_enable 2>/dev/null)"
	en="$(qsc_clamp_int "${en:-0}" 0 1 0)"
	if [ "$en" != "1" ]; then
		qsc_usb_slow_block_clear
		rm -f "$DATADIR/usb_slow_block_logged"
		return 0
	fi
	min_lv="$(qsc_current_conf_get usb_slow_block_min_level 2>/dev/null)"
	min_lv="$(qsc_clamp_int "${min_lv:-10}" 1 50 10)"

	if [ -z "$battery_powered" ] || [ -z "$battery_level" ]; then
		qsc_usb_slow_block_clear
		return 0
	fi
	if [ "$battery_level" -lt "$min_lv" ] 2>/dev/null; then
		qsc_usb_slow_block_clear
		return 0
	fi

	if ! qsc_usb_slow_is_slow_adapter; then
		qsc_usb_slow_block_clear
		return 0
	fi

	if qsc_usb_slow_block_apply; then
		if [ ! -f "$DATADIR/usb_slow_block_logged" ]; then
			qsc_log info "电量$battery_level 禁止 USB/低速充电：已限制慢充口输入"
			touch "$DATADIR/usb_slow_block_logged" 2>/dev/null
		fi
	else
		qsc_log_once usb_slow_fail debug "禁止 USB/低速：无可用 input 节点，已跳过"
	fi
	return 0
}
