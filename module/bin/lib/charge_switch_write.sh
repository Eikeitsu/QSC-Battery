#!/system/bin/sh
# 充电：开关节点解析 / 盲写（由 charge_write.sh 加载）

qsc_write_node() {
	local node="$1"
	local val="$2"
	local key
	chmod 0644 "$node" 2>/dev/null
	if ! echo "$val" > "$node" 2>/dev/null; then
		key="$(echo "$node" | tr / _)"
		qsc_log_once "wn_$key" warn "写入节点失败 $node ← $val"
		return 1
	fi
	return 0
}

# MCA handle_state：直接 echo，避免 chmod 破坏权限（小米17/K90 实测要点）
# 部分内核 sysfs 属性 test -f 会漏，与 qsc_mca_node_ok 一样用 -e
qsc_mca_raw_echo() {
	local node="$1"
	local val="$2"
	[ -e "$node" ] || return 1
	echo "$val" > "$node" 2>/dev/null || return 1
	return 0
}

# 解析已规范化的 entry（path,start=X,stop=Y）→ QSC_SW_ROUTE / QSC_SW_START / QSC_SW_STOP
# 避免各处重复 echo|sed；stop 值里遗留的 _ 转空格（与历史 normalize 一致）
qsc_parse_normalized_switch_entry() {
	QSC_SW_ROUTE=
	QSC_SW_START=
	QSC_SW_STOP=
	local e="$1" rest
	case "$e" in
		*,start=*,stop=*) ;;
		*) return 1 ;;
	esac
	QSC_SW_ROUTE="${e%%,start=*}"
	rest="${e#*,start=}"
	QSC_SW_START="${rest%%,stop=*}"
	QSC_SW_STOP="${rest#*,stop=}"
	case "$QSC_SW_STOP" in
		*_*) QSC_SW_STOP="$(printf '%s' "$QSC_SW_STOP" | tr '_' ' ')" ;;
	esac
	[ -n "$QSC_SW_ROUTE" ] || return 1
	return 0
}

# 将一行配置规范为 path,start=X,stop=Y（兼容 [] 与 :: 空格写法）
qsc_normalize_power_switch_entry() {
	local raw="$1"
	local body path start stop
	raw="$(echo "$raw" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')"
	[ -n "$raw" ] || return 1
	case "$raw" in
		\#*) return 1 ;;
	esac
	# power_switch=[...] 或 power_switch=...
	case "$raw" in
		power_switch=\[*\])
			body="$(echo "$raw" | sed 's/^power_switch=\[//;s/\]$//')"
			;;
		power_switch=*)
			body="$(echo "$raw" | sed 's/^power_switch=//')"
			;;
		*)
			body="$raw"
			;;
	esac
	body="$(echo "$body" | sed 's/::/_/g')"
	# 已是内部逗号格式
	case "$body" in
		*,start=*,stop=*)
			echo "$body"
			return 0
			;;
	esac
	path="$(echo "$body" | awk '{print $1}')"
	start="$(echo "$body" | sed -n 's/.*start=\([^[:space:]]*\).*/\1/p')"
	stop="$(echo "$body" | sed -n 's/.*stop=\([^[:space:]]*\).*/\1/p')"
	[ -n "$path" ] && [ -n "$start" ] && [ -n "$stop" ] || return 1
	echo "${path},start=${start},stop=${stop}"
}

# 读取 config.conf 中用户自定义供电开关（可多行）
qsc_load_user_switches() {
	local line entry
	QSC_USER_SWITCHES=""
	[ -f "$CONF" ] || return 0
	local n=0
	while IFS= read -r line || [ -n "$line" ]; do
		case "$line" in
			power_switch=*)
				entry="$(qsc_normalize_power_switch_entry "$line")" || {
					qsc_log_once "psw_bad_$n" warn "忽略无效 power_switch 行"
					continue
				}
				QSC_USER_SWITCHES="$QSC_USER_SWITCHES $entry"
				n=$((n + 1))
				;;
		esac
	done <"$CONF"
	if [ "$n" -gt 0 ]; then
		qsc_log_once user_sw debug "已加载 ${n} 条自定义供电开关"
	fi
}

# 策略/温控类节点：不是可靠供电开关，自动扫描与盲写一律跳过（用户显式 power_switch 仍可用）
# night_charging / cool_mode / batt_protect
# charge_control_end_threshold：写停充百分比，0=关闭；勿与 charge_control_limit（电流档）混淆
qsc_is_policy_switch_node() {
	case "$1" in
		*night_charging*|*cool_mode*|*batt_protect*|*smart_charging*|*adapter_cc_mode*|\
		*step_charging*|*restrict_chg*|*restricted_charging*|\
		*charge_control_start*|*charge_control_limit*|*thermal_input*)
			return 0
			;;
	esac
	return 1
}

qsc_is_end_threshold_node() {
	case "$1" in
		*charge_control_end_threshold*) return 0 ;;
	esac
	return 1
}

# end_threshold 停充值：占位 pct/空/1 → 配置停止电量
qsc_end_threshold_stop_val() {
	local lvl="${1:-}"
	case "$lvl" in
		""|1|pct|PCT)
			lvl="${power_stop:-${QSCV_power_stop:-}}"
			;;
	esac
	case "$lvl" in
		""|*[!0-9]*|110) lvl=80 ;;
	esac
	if [ "$lvl" -lt 1 ] 2>/dev/null; then
		lvl=1
	elif [ "$lvl" -gt 100 ] 2>/dev/null; then
		lvl=100
	fi
	echo "$lvl"
}

# MCA 节点：直接 raw echo；若走 verify+chmod 易回滚或弄坏权限
qsc_is_mca_switch_node() {
	case "$1" in
		*handle_state*|*stop_handle_charge*) return 0 ;;
	esac
	return 1
}

# ColorOS / 一加 / OPPO：mmi_charging_enable 族
qsc_device_is_oplus() {
	[ -e /sys/class/oplus_chg/battery/mmi_charging_enable ] && return 0
	[ -e /sys/devices/virtual/oplus_chg/battery/mmi_charging_enable ] && return 0
	[ -d /sys/class/oplus_chg ] && return 0
	[ -d /sys/devices/virtual/oplus_chg ] && return 0
	return 1
}

qsc_is_oplus_mmi_node() {
	case "$1" in
		*oplus_chg*mmi_charging_enable*|*mmi_charging_enable*) return 0 ;;
	esac
	return 1
}

# 节点去重键：优先 inode，避免 class/virtual 双路径写同一文件两遍（一加 15T 日志）
qsc_switch_route_id() {
	local p="$1" id
	[ -e "$p" ] || {
		echo "$p"
		return 0
	}
	id="$(ls -i "$p" 2>/dev/null | awk '{print $1; exit}')"
	case "$id" in
		""|*[!0-9]*) echo "$p" ;;
		*) echo "i:$id" ;;
	esac
}

# 按列表写停充/恢复。
# stop + first/verify：逐个尝试；verify 时写入后检查是否真停充
# MCA 节点：raw echo、不做硬回滚（专用路径）
qsc_write_switch_list() {
	local mode="$1"
	local list="$2"
	local first_only="${3:-}"
	local allow_policy="${4:-}"
	local i route val start_val _wrote _is_mca _rid _seen=" " _oplus_mmi_done=0
	for i in $list; do
		qsc_parse_normalized_switch_entry "$i" || continue
		route="$QSC_SW_ROUTE"
		_is_mca=0
		if qsc_is_mca_switch_node "$route"; then
			# 非 MCA 机型跳过列表里的 handle_state（避免误写/白耗校验）
			[ "${QSC_MCA:-0}" = "1" ] || continue
			_is_mca=1
			qsc_mca_node_ok "$route" 2>/dev/null || [ -e "$route" ] || continue
		else
			[ -f "$route" ] || continue
		fi
		if [ "$allow_policy" != "1" ] && qsc_is_policy_switch_node "$route"; then
			continue
		fi
		# class/virtual 同 inode：只写一次
		_rid="$(qsc_switch_route_id "$route")"
		case "$_seen" in
			*" $_rid "*) continue ;;
		esac
		# OPlus：mmi 写成功后跳过其余 mmi 路径（双路径重复）
		if [ "$_oplus_mmi_done" = "1" ] && qsc_is_oplus_mmi_node "$route"; then
			continue
		fi
		if [ "$mode" = "stop" ]; then
			val="$QSC_SW_STOP"
			if qsc_is_end_threshold_node "$route"; then
				val="$(qsc_end_threshold_stop_val "$val")"
			fi
			_wrote=0
			if [ "$_is_mca" = "1" ]; then
				qsc_mca_raw_echo "$route" "$val" && _wrote=1
			else
				qsc_write_node "$route" "$val" && _wrote=1
			fi
			if [ "$_wrote" = "1" ]; then
				_seen="${_seen}${_rid} "
				# 默认写成功即认（0814）。switch_hard_verify=1 时对 MCA 名节点做电流硬复核；
				# first_only=verify 时对非 MCA 节点做电流硬回滚（末位兜底 / 关盲写）。
				if [ "$_is_mca" = "1" ] && qsc_switch_hard_verify_on; then
					if ! qsc_mca_stop_verify; then
						qsc_mca_mark_ineffective "$route"
						qsc_dbg "列表 MCA 硬复核失败，跳过 $route"
						continue
					fi
				elif [ "$_is_mca" != "1" ] && [ "$first_only" = "verify" ]; then
					_vd="$(qsc_clamp_int "${QSCV_switch_verify_sec:-1}" 0 5 1)"
					[ "$_vd" -gt 0 ] 2>/dev/null && sleep "$_vd"
					if ! qsc_charge_looks_stopped; then
						start_val="$QSC_SW_START"
						case "$start_val" in
							*_*) start_val="$(printf '%s' "$start_val" | tr '_' ' ')" ;;
						esac
						qsc_write_node "$route" "$start_val" 2>/dev/null || true
						qsc_log_once "sw_ineff_${route##*/}" warn "节点写入成功但未停充，已跳过 $route"
						qsc_dbg "列表节点 verify 失败已回滚 $route"
						continue
					fi
				fi
				stop_nodes="$stop_nodes $route=$val"
				[ "$_is_mca" = "1" ] && stop_nodes="$stop_nodes (MCA)"
				log_log=1
				stop_ok=1
				qsc_dbg "停充写入成功 route=$route val=$val mca=$_is_mca mode=$first_only"
				qsc_save_active_switch "$i"
				if qsc_is_oplus_mmi_node "$route"; then
					_oplus_mmi_done=1
				fi
				if [ "$_is_mca" = "1" ] && type qsc_write_device_profile >/dev/null 2>&1; then
					qsc_write_device_profile "$route" >/dev/null 2>&1 || true
				fi
				# OPlus：mmi 一旦成功即收工，避免盲写其它节点与系统互抢发热
				if [ "$_oplus_mmi_done" = "1" ] && type qsc_device_is_oplus >/dev/null 2>&1 &&
					qsc_device_is_oplus; then
					return 0
				fi
				if [ "$first_only" = "first" ] || [ "$first_only" = "verify" ]; then
					return 0
				fi
			fi
		else
			val="$QSC_SW_START"
			case "$val" in
				*_*) val="$(printf '%s' "$val" | tr '_' ' ')" ;;
			esac
			_wrote=0
			if [ "$_is_mca" = "1" ]; then
				qsc_mca_raw_echo "$route" "$val" && _wrote=1
			else
				qsc_write_node "$route" "$val" && _wrote=1
			fi
			if [ "$_wrote" = "1" ]; then
				_seen="${_seen}${_rid} "
				start_node="$route"
				start_val="$val"
				log_log2=1
				start_ok=1
				if qsc_is_oplus_mmi_node "$route"; then
					_oplus_mmi_done=1
					type qsc_device_is_oplus >/dev/null 2>&1 && qsc_device_is_oplus && return 0
				fi
			fi
		fi
	done
}
