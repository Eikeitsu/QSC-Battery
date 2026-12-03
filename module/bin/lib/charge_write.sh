#!/system/bin/sh
# charge: write / switch list helpers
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

# 记录本次生效的开关条目（path,start=,stop=），供息屏期间单节点重申。
# active_switch=末位（qscd maintain 只盯一条）；active_switches=本轮盲写全集（恢复必须全清）。
qsc_save_active_switch() {
	local entry="$1"
	entry="$(echo "$entry" | tr -d ' \r\n')"
	[ -n "$entry" ] || return 1
	mkdir -p "$DATADIR" 2>/dev/null
	echo "$entry" >"$DATADIR/active_switch" 2>/dev/null
	if [ -f "$DATADIR/active_switches" ] &&
		grep -Fqx "$entry" "$DATADIR/active_switches" 2>/dev/null; then
		:
	else
		echo "$entry" >>"$DATADIR/active_switches" 2>/dev/null
	fi
}

qsc_clear_active_switch() {
	rm -f "$DATADIR/active_switch" "$DATADIR/active_switches" 2>/dev/null
}

# 粗判是否已停充（供 verify / 调试 / 假停充自愈）。
# 注意：不能对 current_now 取绝对值后当「仍在充」——停充后手机负载放电常 >150mA，
# 小米等还会把符号反着报（本机日志：充电为负、放电为正）。Discharging = 未从适配器取电。
# K90U/MCA：充电中也常报 Not charging；若再把该 status 一律当已停，假停充自愈永远不触发。
# 口径：current_now 可能是 mA（|I|<10000）或 µA；小米负向大电流 = 仍在从适配器取电。
qsc_charge_looks_stopped() {
	local st raw abs ua_abs
	st="$(cat "$PSDIR/battery/status" 2>/dev/null | tr -d '\r\n')"
	raw="$(cat "$PSDIR/battery/current_now" 2>/dev/null | tr -d ' \r\n')"
	case "$raw" in
		""|*[!0-9-]*)
			abs=0
			ua_abs=0
			;;
		*)
			abs="${raw#-}"
			case "$abs" in
				""|*[!0-9]*) abs=0 ;;
			esac
			ua_abs="$abs"
			# |I|<10000 更像 mA（1.5A→1500）
			if [ "$ua_abs" -gt 0 ] 2>/dev/null && [ "$ua_abs" -lt 10000 ] 2>/dev/null; then
				ua_abs=$((ua_abs * 1000))
			fi
			;;
	esac
	case "$st" in
		Discharging|discharging)
			# 放电态：大电流是负载耗电，不是假停充
			return 0
			;;
		"Not charging"|Notcharging|not_charging|Full|full)
			# 近零/涓流
			[ "$ua_abs" -lt 80000 ] 2>/dev/null && return 0
			# 负向大电流：MCA 充电中也报 Not charging，视为未停住
			case "$raw" in
				-*)
					[ "$ua_abs" -ge 150000 ] 2>/dev/null && return 1
					;;
			esac
			# 正向大电流：多为停充后负载放电
			return 0
			;;
		Charging|charging)
			# 浮充/涓流：接近 0 视为已停住
			[ "$ua_abs" -lt 80000 ] 2>/dev/null && return 0
			# 仍有明显电流 → 未停住（已做 mA→µA）
			[ "$ua_abs" -ge 150000 ] 2>/dev/null && return 1
			return 1
			;;
	esac
	# 未知 status：退回电流幅度（保守：大电流当未停）
	[ "$ua_abs" -lt 80000 ] 2>/dev/null && return 0
	[ "$ua_abs" -ge 150000 ] 2>/dev/null && return 1
	return 1
}

# active_switch 节点是否仍停在停充值（假停充自愈前先看，避免误还原）
qsc_active_stop_node_holds() {
	local entry route stop_val cur
	[ -f "$DATADIR/active_switch" ] || return 1
	entry="$(cat "$DATADIR/active_switch" 2>/dev/null | tr -d ' \r\n')"
	[ -n "$entry" ] || return 1
	qsc_parse_normalized_switch_entry "$entry" || return 1
	route="$QSC_SW_ROUTE"
	stop_val="$QSC_SW_STOP"
	[ -n "$route" ] && [ -n "$stop_val" ] || return 1
	[ -e "$route" ] || return 1
	cur="$(cat "$route" 2>/dev/null | tr -d ' \r\n')"
	[ -n "$cur" ] || return 1
	[ "$cur" = "$stop_val" ]
}

# 事后电流硬复核开关（默认关，对齐 0814 写成功即认）。
# switch_hard_verify=1 时：MCA/列表 MCA 名节点写后看电流，失败则拉黑并改试其它节点。
qsc_switch_hard_verify_on() {
	[ "$(qsc_clamp_int "${QSCV_switch_hard_verify:-0}" 0 1 0)" = "1" ]
}

# MCA 停充复核：等待后看电流；仍大则失败（仅 switch_hard_verify=1 时由调用方采纳）
qsc_mca_stop_verify() {
	local _vd _cur _st
	_vd="$(qsc_clamp_int "${QSCV_switch_verify_sec:-1}" 0 5 1)"
	[ "$_vd" -gt 0 ] 2>/dev/null && sleep "$_vd"
	_cur="$(cat "$PSDIR/battery/current_now" 2>/dev/null | tr -d ' \r\n')"
	_st="$(cat "$PSDIR/battery/status" 2>/dev/null | tr -d '\r\n')"
	if qsc_charge_looks_stopped; then
		qsc_dbg "MCA verify OK cur=${_cur:-?} status=${_st:-?}"
		return 0
	fi
	sleep 1
	_cur="$(cat "$PSDIR/battery/current_now" 2>/dev/null | tr -d ' \r\n')"
	_st="$(cat "$PSDIR/battery/status" 2>/dev/null | tr -d '\r\n')"
	if qsc_charge_looks_stopped; then
		qsc_dbg "MCA verify OK after retry cur=${_cur:-?} status=${_st:-?}"
		return 0
	fi
	qsc_dbg "MCA verify FAIL cur=${_cur:-?} status=${_st:-?}"
	return 1
}

qsc_mca_mark_ineffective() {
	local why="${1:-电流仍高}"
	mkdir -p "$DATADIR" 2>/dev/null
	touch "$DATADIR/mca_ineffective" 2>/dev/null
	qsc_log_once mca_ineffective warn \
		"MCA 写入成功但未真正停充（${why}），本启动周期改试其它节点"
	qsc_dbg "已标记 mca_ineffective why=$why"
}

qsc_mca_skip_stop() {
	[ -f "$DATADIR/mca_ineffective" ]
}

# 仅重写 data/active_switch；MCA 节点不加 chmod
qsc_reaffirm_active_stop() {
	local entry route val
	[ -f "$DATADIR/active_switch" ] || return 1
	entry="$(cat "$DATADIR/active_switch" 2>/dev/null | tr -d ' \r\n')"
	[ -n "$entry" ] || return 1
	qsc_parse_normalized_switch_entry "$entry" || return 1
	route="$QSC_SW_ROUTE"
	# MCA handle_state 等可能不是普通文件；写路径曾用 -e/qsc_mca_node_ok，重申勿更严
	if [ ! -f "$route" ]; then
		if type qsc_mca_node_ok >/dev/null 2>&1 && qsc_mca_node_ok "$route"; then
			:
		elif [ -e "$route" ]; then
			:
		else
			return 1
		fi
	fi
	val="$QSC_SW_STOP"
	[ -n "$val" ] || return 1
	if qsc_is_end_threshold_node "$route"; then
		val="$(qsc_end_threshold_stop_val "$val")"
	fi
	case "$route" in
		*handle_state*|*stop_handle_charge*)
			qsc_mca_raw_echo "$route" "$val" || return 1
			;;
		*)
			qsc_write_node "$route" "$val" || return 1
			;;
	esac
	stop_ok=1
	stop_nodes="$route=$val (reaffirm)"
	log_log=1
	return 0
}

# 停充且仍插电时可选持有内核 wakelock，避免深睡后节点被改回 → 回充亮屏死循环（魅族等）
QSC_WAKELOCK_NAME="qsc_stop_chg"

# 解析 stop_hold_wakelock：优先 QSCV_*（qsc_conf_scan），缺省 auto
qsc_stop_wakelock_mode() {
	local mode="${QSCV_stop_hold_wakelock:-}" f
	if [ -z "$mode" ]; then
		for f in "${POWER_CONF:-}" "$CONF"; do
			[ -n "$f" ] && [ -f "$f" ] || continue
			mode="$(sed -n 's/^stop_hold_wakelock=//p' "$f" 2>/dev/null | head -n1 | tr -d ' \r\n')"
			[ -n "$mode" ] && break
		done
	fi
	echo "${mode:-auto}"
}

qsc_stop_wakelock_wanted() {
	local mode brand manufacturer _as
	mode="$(qsc_stop_wakelock_mode)"
	case "$mode" in
		1|on|true) return 0 ;;
		0|off|false) return 1 ;;
		auto|*)
			brand="$(getprop ro.product.brand 2>/dev/null | tr '[:upper:]' '[:lower:]')"
			manufacturer="$(getprop ro.product.manufacturer 2>/dev/null | tr '[:upper:]' '[:lower:]')"
			case "$brand-$manufacturer" in
				*meizu*|*flyme*) return 0 ;;
			esac
			# xm_power 主路径：靠投票+维持重申即可，不因本机仍有 handle_state 就挡 Doze
			if type qsc_stop_route_is_xm_power >/dev/null 2>&1 && qsc_stop_route_is_xm_power; then
				return 1
			fi
			# 仅当实际停充落到 handle_state / stop_handle_charge 时才自动持锁
			# （深睡易被 OEM 改回；xm_power 优先成功时不会进这里）
			if [ -f "$DATADIR/active_switch" ]; then
				_as="$(cat "$DATADIR/active_switch" 2>/dev/null)"
				case "$_as" in
					*handle_state*|*stop_handle_charge*) return 0 ;;
				esac
			fi
			return 1
			;;
	esac
}

qsc_stop_wakelock_acquire() {
	local mode
	[ -f /sys/power/wake_lock ] || return 1
	qsc_stop_wakelock_wanted || return 1
	# auto：仅息屏/夜间持锁（深睡回充风险在息屏）；亮屏释放，避免日用一直挡 Doze。
	# 强制开(1)仍持续持锁。探测失败当作亮屏（少持锁）；宁可不挡 Doze，靠 maintain 重申。
	mode="$(qsc_stop_wakelock_mode)"
	case "$mode" in
		1|on|true) ;;
		auto|*)
			type qsc_ps_now >/dev/null 2>&1 && qsc_ps_now
			if type qsc_ps_wakelock_screen_wants_hold >/dev/null 2>&1; then
				if ! qsc_ps_wakelock_screen_wants_hold; then
					qsc_stop_wakelock_release
					return 1
				fi
			fi
			;;
	esac
	if [ ! -f "$DATADIR/wakelock_held" ]; then
		echo "$QSC_WAKELOCK_NAME" > /sys/power/wake_lock 2>/dev/null || return 1
		touch "$DATADIR/wakelock_held" 2>/dev/null
		qsc_log_once wl_on debug "停充持锁：已阻止深睡回充（$QSC_WAKELOCK_NAME）"
	fi
	return 0
}

qsc_stop_wakelock_release() {
	[ -f /sys/power/wake_unlock ] || {
		rm -f "$DATADIR/wakelock_held" 2>/dev/null
		return 0
	}
	if [ -f "$DATADIR/wakelock_held" ]; then
		echo "$QSC_WAKELOCK_NAME" > /sys/power/wake_unlock 2>/dev/null
		rm -f "$DATADIR/wakelock_held" 2>/dev/null
		qsc_log_once_clear wl_on
	fi
	return 0
}

# 本机是否走 MCA（需周期性重申 handle_state；持锁不能代替重申）
qsc_device_is_mca() {
	[ "$(qsc_profile_get mca 2>/dev/null)" = "1" ] && return 0
	[ -f /sys/devices/platform/soc/soc:mca_business_charger/handle_state ] && return 0
	[ -f /sys/devices/platform/soc/soc:mca_charger/handle_state ] && return 0
	[ -e /sys/devices/platform/soc@0/soc:mca_charger/handle_state ] && return 0
	[ -e /sys/devices/platform/soc@0/mca_charger/handle_state ] && return 0
	[ -e /sys/class/xm_power/charger/mca_business_charger/handle_state ] && return 0
	[ -e /sys/class/xm_power/charger/mca_charger/handle_state ] && return 0
	# 机型 ABI：xm_power 投票也会被 OEM 改回，同样需要重申
	type qsc_xm_power_available >/dev/null 2>&1 && qsc_xm_power_available && return 0
	[ -e /sys/class/xm_power/charger/charge_interface/charge_enable ] && return 0
	[ -e /sys/class/xm_power/charger/charge_interface/input_suspend ] && return 0
	return 1
}

# 插电且处于停充态：仅 MCA/preferred 持续重申（非 MCA 停充成功后不再写节点，避免小米 OS2 闪充）
qsc_maintain_stop_while_plugged() {
	local online _ts _now _cur _st _age _grace _node_hold _as_entry _as_route _as_val _keep_full
	local _stable _last_rf _rf_gap _rf_min _fake_last _is_mca
	[ -f "$DATADIR/power_switch" ] || {
		qsc_stop_wakelock_release
		return 1
	}
	# 停充后 dumpsys 可能短暂无 powered:true；统一走 qsc_ps_plugged（已含 online 扫）
	if [ -z "$battery_powered" ] && type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged; then
		battery_powered="powered: true"
		qsc_dbg "maintain：qsc_ps_plugged 兜底仍插电"
	fi
	[ -n "$battery_powered" ] || {
		qsc_dbg "maintain：判定已不插电，释放持锁"
		qsc_stop_wakelock_release
		return 1
	}

	# handle_state 路径才按「MCA 勤重申」；xm_power 主路径按非 handle 拉长间隔（少写、少持锁）
	_is_mca=0
	if type qsc_stop_route_is_xm_power >/dev/null 2>&1 && qsc_stop_route_is_xm_power; then
		_is_mca=0
	elif type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
		_is_mca=1
	fi

	# 假停充自愈：
	# 标记已超过数秒且仍像在充 → 清标记，让主循环重新走完整停充分支。
	# 停充后短时间内 OEM（尤其 input_suspend）常仍报 Charging / 中等电流，
	# 若立刻还原会「停充几秒又恢复」；充满再停还会丢掉已满足条件又重等 wait_sec。
	# 宽限期内只重申，不清标记；已有 charge_full_done 时同样只重申。
	# 节点仍停在 stop 值 / status=Discharging：视为真停充（负载放电≠假停充）。
	_ts="$(cat "$DATADIR/power_stop_ts" 2>/dev/null | tr -d ' \r\n')"
	_now="$(date +%s 2>/dev/null | tr -d ' \r\n')"
	case "$_ts" in ""|*[!0-9]*) _ts=0 ;; esac
	case "$_now" in ""|*[!0-9]*) _now=0 ;; esac
	_node_hold=0
	_stable=0
	if [ "$_now" -gt 0 ] && [ "$_ts" -gt 0 ] && [ $((_now - _ts)) -ge 8 ]; then
		_cur="$(cat "$PSDIR/battery/current_now" 2>/dev/null | tr -d ' \r\n')"
		_st="$(cat "$PSDIR/battery/status" 2>/dev/null | tr -d '\r\n')"
		_age=$((_now - _ts))
		# 通用更宽：OEM 停充后短时仍报 Charging/中等电流很常见
		_grace=180
		_as_route=''
		_as_val=''
		if [ -f "$DATADIR/active_switch" ]; then
			_as_entry="$(cat "$DATADIR/active_switch" 2>/dev/null | tr -d ' \r\n')"
			if qsc_parse_normalized_switch_entry "$_as_entry"; then
				_as_route="$QSC_SW_ROUTE"
				[ -n "$_as_route" ] && [ -e "$_as_route" ] &&
					_as_val="$(cat "$_as_route" 2>/dev/null | tr -d ' \r\n')"
			fi
		fi
		if qsc_active_stop_node_holds; then
			_node_hold=1
		fi
		if [ "$_node_hold" = "1" ]; then
			# 节点还停着：负载放电常见，多数只重申。
			# 例外：K90U 等写成功但无效时 status 仍 Not charging、电流仍为充电方向，
			# 宽限后拉黑该 MCA 节点并清标记，让主循环改走 xm_power/其它节点。
			qsc_dbg "maintain：节点仍停充 age=${_age}s cur=${_cur:-?} status=${_st:-?} node=${_as_route:-?}=${_as_val:-?}"
			if qsc_charge_looks_stopped; then
				_stable=1
			elif [ "$_age" -lt 45 ] 2>/dev/null || [ -f "$DATADIR/charge_full_done" ]; then
				# hold 但仍像在充：比普通假停充更短宽限，尽快换 xm_power
				qsc_dbg "节点 hold 但电流仍像在充，宽限中：age=${_age}s"
			else
				_fake_last="$(cat "$DATADIR/.fake_stop_at" 2>/dev/null | tr -d ' \r\n')"
				case "$_fake_last" in ""|*[!0-9]*) _fake_last=0 ;; esac
				if [ "$_fake_last" -gt 0 ] 2>/dev/null &&
					[ $((_now - _fake_last)) -lt 300 ] 2>/dev/null; then
					qsc_dbg "无效节点冷却中：只重申 age=${_age}s"
				else
					type qsc_mca_mark_ineffective >/dev/null 2>&1 &&
						qsc_mca_mark_ineffective "${_as_route:-node} hold但电流仍像在充"
					qsc_log_once fake_stop warn \
						"假停充：节点停充值仍在但电流像在充，拉黑后清标记并改试其它路径"
					qsc_dbg "fake_stop 触发（hold+仍充）age=${_age}s cur=${_cur:-?} status=${_st:-?} node=${_as_route:-?}=${_as_val:-?}"
					printf '%s\n' "$_now" >"$DATADIR/.fake_stop_at" 2>/dev/null
					if type qsc_power_start >/dev/null 2>&1; then
						qsc_power_start
					fi
					_keep_full=0
					[ -f "$DATADIR/charge_full_done" ] && _keep_full=1
					rm -f "$DATADIR/power_switch" "$DATADIR/active_switch" \
						"$DATADIR/power_on" "$DATADIR/power_off" \
						"$DATADIR/.orphan_checked_at" \
						"$DATADIR/.qscd_maintain_stable" 2>/dev/null
					[ "$_keep_full" = "1" ] && touch "$DATADIR/charge_full_done" 2>/dev/null
					qsc_stop_wakelock_release
					return 1
				fi
			fi
		elif ! qsc_charge_looks_stopped; then
			if [ "$_age" -lt "$_grace" ] 2>/dev/null || [ -f "$DATADIR/charge_full_done" ]; then
				qsc_dbg "假停充可疑但宽限/闩锁中：仅重申 age=${_age}s cur=${_cur:-?} status=${_st:-?} node=${_as_route:-?}=${_as_val:-?}"
			else
				# 连续清标记冷却：避免一夜反复「还原→再停」加热
				_fake_last="$(cat "$DATADIR/.fake_stop_at" 2>/dev/null | tr -d ' \r\n')"
				case "$_fake_last" in ""|*[!0-9]*) _fake_last=0 ;; esac
				if [ "$_fake_last" -gt 0 ] 2>/dev/null &&
					[ $((_now - _fake_last)) -lt 300 ] 2>/dev/null; then
					qsc_dbg "假停充冷却中：只重申 age=${_age}s since_clear=$((_now - _fake_last))s"
				else
					qsc_log_once fake_stop warn \
						"假停充：已标记停充但电流仍高，先还原节点再清标记并重试停充"
					qsc_dbg "fake_stop 触发 age=${_age}s cur=${_cur:-?} status=${_st:-?} node=${_as_route:-?}=${_as_val:-?} hold=0"
					printf '%s\n' "$_now" >"$DATADIR/.fake_stop_at" 2>/dev/null
					if type qsc_power_start >/dev/null 2>&1; then
						qsc_power_start
					fi
					_keep_full=0
					[ -f "$DATADIR/charge_full_done" ] && _keep_full=1
					rm -f "$DATADIR/power_switch" "$DATADIR/active_switch" \
						"$DATADIR/power_on" "$DATADIR/power_off" \
						"$DATADIR/.orphan_checked_at" \
						"$DATADIR/.qscd_maintain_stable" 2>/dev/null
					[ "$_keep_full" = "1" ] && touch "$DATADIR/charge_full_done" 2>/dev/null
					qsc_stop_wakelock_release
					return 1
				fi
			fi
		else
			qsc_dbg "maintain：停充态正常 age=${_age}s cur=${_cur:-?} status=${_st:-?} node=${_as_route:-?}=${_as_val:-?}"
			_stable=1
		fi
	fi

	# 按场景决定持锁或释放（auto 亮屏会释放）
	if ! qsc_stop_wakelock_acquire; then
		:
	fi

	# 停充已稳：节流写节点。非 MCA 约 180s+；MCA 跟 maintain 间隔（夜间约 90s），
	# 不再每 30s 抢写 handle_state（K90U 等过夜发热/掉电主因之一）
	# OPlus mmi：系统也会改回，但过勤重申会拖热；稳态至少 120s
	if [ "$_stable" = "1" ]; then
		_last_rf="$(cat "$DATADIR/.maintain_reaffirm_at" 2>/dev/null | tr -d ' \r\n')"
		case "$_last_rf" in ""|*[!0-9]*) _last_rf=0 ;; esac
		if [ "$_is_mca" = "1" ]; then
			_rf_min=60
			type qsc_ps_maintain_secs >/dev/null 2>&1 && qsc_ps_maintain_secs
			[ "${QSC_PS_MAINTAIN_EFF:-0}" -gt "$_rf_min" ] 2>/dev/null &&
				_rf_min="$QSC_PS_MAINTAIN_EFF"
			_rf_min="$(qsc_clamp_int "$_rf_min" 45 180 60)"
		elif type qsc_device_is_oplus >/dev/null 2>&1 && qsc_device_is_oplus; then
			_rf_min=120
			type qsc_ps_maintain_secs >/dev/null 2>&1 && qsc_ps_maintain_secs
			[ "${QSC_PS_MAINTAIN_EFF:-0}" -gt "$_rf_min" ] 2>/dev/null &&
				_rf_min="$QSC_PS_MAINTAIN_EFF"
			_rf_min="$(qsc_clamp_int "$_rf_min" 90 300 120)"
		else
			_rf_min=180
			type qsc_ps_maintain_secs >/dev/null 2>&1 && qsc_ps_maintain_secs
			[ "${QSC_PS_MAINTAIN_EFF:-0}" -gt "$_rf_min" ] 2>/dev/null &&
				_rf_min="$QSC_PS_MAINTAIN_EFF"
		fi
		_rf_gap=$((_now - _last_rf))
		if [ "$_last_rf" -gt 0 ] 2>/dev/null &&
			[ "$_rf_gap" -ge 0 ] 2>/dev/null &&
			[ "$_rf_gap" -lt "$_rf_min" ] 2>/dev/null; then
			qsc_dbg "maintain：稳态跳过重申 gap=${_rf_gap}s < ${_rf_min}s mca=$_is_mca"
			return 0
		fi
	fi

	# xm_power 优先重申（与 power_stop 一致）
	if type qsc_xm_power_vote >/dev/null 2>&1 && qsc_xm_power_vote stop; then
		touch "$DATADIR/xm_power_stop" 2>/dev/null
		[ "$_now" -gt 0 ] && printf '%s\n' "$_now" >"$DATADIR/.maintain_reaffirm_at" 2>/dev/null
		qsc_log_once maintain_reaffirm debug "维持重申：xm_power 投票"
		qsc_dbg "maintain：xm_power 重申成功"
		return 0
	fi
	# 兜底：handle_state；成功后仍补投 xm_power
	if qsc_mca_write stop; then
		qsc_xm_power_vote stop >/dev/null 2>&1 || true
		rm -f "$DATADIR/xm_power_stop" 2>/dev/null
		[ "$_now" -gt 0 ] && printf '%s\n' "$_now" >"$DATADIR/.maintain_reaffirm_at" 2>/dev/null
		qsc_log_once maintain_reaffirm debug "维持重申：MCA handle_state 兜底"
		qsc_dbg "maintain：MCA handle_state 兜底重申成功"
		return 0
	fi
	# preferred（测开关）或 active_switch：停充期间持续重申，防 OEM 改回
	qsc_load_device_profile 2>/dev/null || true
	if [ -n "$QSC_PREF_PATH" ] && [ -f "$QSC_PREF_PATH" ]; then
		if qsc_pref_write stop; then
			[ "$_now" -gt 0 ] && printf '%s\n' "$_now" >"$DATADIR/.maintain_reaffirm_at" 2>/dev/null
			qsc_dbg "maintain：preferred 重申成功 $QSC_PREF_PATH"
			return 0
		fi
	fi
	if [ -f "$DATADIR/active_switch" ]; then
		if qsc_reaffirm_active_stop; then
			[ "$_now" -gt 0 ] && printf '%s\n' "$_now" >"$DATADIR/.maintain_reaffirm_at" 2>/dev/null
			qsc_dbg "maintain：active_switch 重申成功"
			return 0
		fi
		qsc_dbg "maintain：active_switch 重申失败"
	fi
	return 0
}

# 组装 switch_list：扫描结果 + 兜底；并加载用户 power_switch
qsc_build_switch_list() {
	switch_list="$(cat "$LIST_SWITCH" 2>/dev/null)"
	switch_list="$switch_list $QSC_FALLBACK_SWITCHES"
	qsc_load_device_profile
	qsc_load_user_switches
}
