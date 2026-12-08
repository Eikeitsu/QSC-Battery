#!/system/bin/sh
# charge: MCA / preferred / power stop-start-reset
# 停充写入语义对齐 v2026.08.14：写成功即认；仅 MCA=1 走专用路径。
# 用法：qsc_mca_write stop | qsc_mca_write start

# 机型 ABI：xm_power charge_interface（部分小米 HyperOS）
# charge_enable 用 qsc 客户端真正关充；input_suspend 用 micharge 客户端把状态推成 DISCHARGING。
# K90U诊断同时有 class 与 soc:mca_charge_interface，两处都投一票更稳。
QSC_XM_POWER_EN="/sys/class/xm_power/charger/charge_interface/charge_enable"
QSC_XM_POWER_SUS="/sys/class/xm_power/charger/charge_interface/input_suspend"
QSC_MCA_IF_EN="/sys/devices/platform/soc/soc:mca_charge_interface/charge_enable"
QSC_MCA_IF_SUS="/sys/devices/platform/soc/soc:mca_charge_interface/input_suspend"

qsc_xm_power_available() {
	[ -e "$QSC_XM_POWER_EN" ] || [ -e "$QSC_XM_POWER_SUS" ] ||
		[ -e "$QSC_MCA_IF_EN" ] || [ -e "$QSC_MCA_IF_SUS" ]
}

# 向投票节点写「client all N」；读回已含目标则跳过。返回 0=至少一处成功或已是目标。
qsc_xm_power_vote_one() {
	local node="$1" needle="$2" payload="$3" cur
	[ -e "$node" ] || return 1
	cur="$(cat "$node" 2>/dev/null | tr -d '\r')"
	case "$cur" in
		*"$needle"*) return 0 ;;
	esac
	printf '%s\n' "$payload" >"$node" 2>/dev/null || return 1
	return 0
}

# stop|start；有节点才写。返回 0=本机有 xm_power/mca_charge_interface 且投票成功。
qsc_xm_power_vote() {
	local label="$1" ok=0
	qsc_xm_power_available || return 1
	case "$label" in
		stop)
			# 真停充
			if qsc_xm_power_vote_one "$QSC_XM_POWER_EN" "qsc 0" "qsc all 0"; then
				ok=1
			fi
			if qsc_xm_power_vote_one "$QSC_MCA_IF_EN" "qsc 0" "qsc all 0"; then
				ok=1
			fi
			# 状态显示 / 图标侧
			if qsc_xm_power_vote_one "$QSC_XM_POWER_SUS" "micharge 1" "micharge all 1"; then
				ok=1
			fi
			if qsc_xm_power_vote_one "$QSC_MCA_IF_SUS" "micharge 1" "micharge all 1"; then
				ok=1
			fi
			;;
		start)
			if qsc_xm_power_vote_one "$QSC_XM_POWER_EN" "qsc 1" "qsc all 1"; then
				ok=1
			fi
			if qsc_xm_power_vote_one "$QSC_MCA_IF_EN" "qsc 1" "qsc all 1"; then
				ok=1
			fi
			if qsc_xm_power_vote_one "$QSC_XM_POWER_SUS" "micharge 0" "micharge all 0"; then
				ok=1
			fi
			if qsc_xm_power_vote_one "$QSC_MCA_IF_SUS" "micharge 0" "micharge all 0"; then
				ok=1
			fi
			;;
		*) return 1 ;;
	esac
	[ "$ok" = "1" ] || return 1
	qsc_dbg "xm_power vote $label ok"
	return 0
}

qsc_mca_write() {
	local label="$1"
	local val="" path="" cand
	case "$label" in
		stop) val=1 ;;
		start) val=0 ;;
		*) return 1 ;;
	esac

	qsc_load_device_profile 2>/dev/null || true

	# 对齐 0814：未标 MCA=1 不走专用路径（不盲扫 handle_state）
	[ "${QSC_MCA:-0}" = "1" ] || return 1

	# 曾判定无效（硬复核失败 / maintain 发现 hold 但仍在充）：本启动周期跳过 MCA，改试 xm_power/列表
	if [ "$label" = "stop" ] && qsc_mca_skip_stop; then
		qsc_dbg "跳过 MCA（mca_ineffective）"
		return 1
	fi

	# 1) 已缓存且仍存在的路径优先
	if qsc_mca_node_ok "$QSC_MCA_PATH" 2>/dev/null || { [ -n "$QSC_MCA_PATH" ] && [ -e "$QSC_MCA_PATH" ]; }; then
		if qsc_mca_raw_echo "$QSC_MCA_PATH" "$val"; then
			path="$QSC_MCA_PATH"
		fi
	fi

	# 2) 候选 / find（仅 MCA=1）
	if [ -z "$path" ]; then
		for cand in $QSC_MCA_CANDIDATES $QSC_MCA_STOP_HANDLE_CANDIDATES; do
			qsc_mca_node_ok "$cand" 2>/dev/null || [ -e "$cand" ] || continue
			if qsc_mca_raw_echo "$cand" "$val"; then
				path="$cand"
				break
			fi
		done
	fi

	if [ -z "$path" ]; then
		cand="$(qsc_find_mca_path 2>/dev/null)" || cand=""
		if { qsc_mca_node_ok "$cand" 2>/dev/null || [ -e "$cand" ]; } && qsc_mca_raw_echo "$cand" "$val"; then
			path="$cand"
		fi
	fi

	if [ -z "$path" ]; then
		qsc_dbg "MCA节点探测失败：profile_mca=$(qsc_profile_get mca 2>/dev/null) profile_path=$(qsc_profile_get mca_path 2>/dev/null)"
		return 1
	fi

	if qsc_debug_enabled; then
		_mca_readback=""
		qsc_read_node "$path" && _mca_readback="$QSC_NODE_VAL"
		qsc_dbg "MCA写入：mode=$label path=$path request=$val readback=${_mca_readback:-?}"
	fi

	QSC_MCA=1
	QSC_MCA_PATH="$path"
	QSC_MCA_STOP=1
	QSC_MCA_START=0
	if [ "$(qsc_profile_get mca_path 2>/dev/null)" != "$path" ]; then
		qsc_write_device_profile "$path" >/dev/null 2>&1 || true
	fi
	if [ "$label" = "stop" ]; then
		# 默认写成功即认；switch_hard_verify=1 时事后电流复核，失败则拉黑并改试列表
		if qsc_switch_hard_verify_on; then
			if ! qsc_mca_stop_verify; then
				qsc_mca_mark_ineffective "$path"
				stop_ok=0
				qsc_dbg "MCA 硬复核失败 path=$path"
				return 1
			fi
			rm -f "$DATADIR/mca_ineffective" 2>/dev/null
			qsc_log_once_clear mca_ineffective 2>/dev/null || true
		elif qsc_debug_enabled && ! qsc_charge_looks_stopped; then
			qsc_dbg "MCA 写入后瞬时仍像在充（hard_verify 关，不回滚）"
		fi
		stop_nodes="$path=$val (MCA)"
		log_log=1
		stop_ok=1
		qsc_save_active_switch "${path},start=0,stop=1"
		qsc_dbg "MCA stop 成功 path=$path"
	else
		start_node="$path"
		start_val="$val"
		log_log2=1
		start_ok=1
		qsc_dbg "MCA start 成功 path=$path"
	fi
	return 0
}

# 有 preferred_switch 时优先写该节点；MCA 机型仍优先 MCA
qsc_pref_write() {
	local mode="$1"
	local val
	qsc_load_device_profile
	[ -n "$QSC_PREF_PATH" ] && [ -f "$QSC_PREF_PATH" ] || return 1
	if [ "$mode" = "stop" ]; then
		val="$QSC_PREF_STOP"
		[ -n "$val" ] || return 1
		if type qsc_is_end_threshold_node >/dev/null 2>&1 &&
			qsc_is_end_threshold_node "$QSC_PREF_PATH"; then
			val="$(qsc_end_threshold_stop_val "$val")"
		fi
		qsc_write_node "$QSC_PREF_PATH" "$val" || return 1
		stop_nodes="$QSC_PREF_PATH=$val (preferred)"
		log_log=1
		stop_ok=1
		qsc_save_active_switch "${QSC_PREF_PATH},start=${QSC_PREF_START},stop=${QSC_PREF_STOP}"
	else
		val="$QSC_PREF_START"
		[ -n "$val" ] || return 1
		# end_threshold：恢复充电写 0 关闭上限
		if type qsc_is_end_threshold_node >/dev/null 2>&1 &&
			qsc_is_end_threshold_node "$QSC_PREF_PATH"; then
			val="0"
		fi
		qsc_write_node "$QSC_PREF_PATH" "$val" || return 1
		start_node="$QSC_PREF_PATH"
		start_val="$val"
		log_log2=1
		start_ok=1
	fi
	return 0
}

# 当前停充主路径是否为 xm_power（投票），而非 handle_state。
# 用于：不自动持锁、维持间隔按非 handle 路径拉长。
qsc_stop_route_is_xm_power() {
	[ -f "$DATADIR/xm_power_stop" ] && return 0
	if [ -f "$DATADIR/active_switch" ]; then
		case "$(cat "$DATADIR/active_switch" 2>/dev/null)" in
			*charge_enable*|*input_suspend*|*xm_power*|*mca_charge_interface*) return 0 ;;
		esac
	fi
	return 1
}

# 显式 route kind（持锁/维持间隔可只读此字段，避免散落 is_mca && !xm_power）
# 输出到 QSC_PS_ROUTE_KIND：xm_power|mca_handle|preferred|user|fallback|none
qsc_ps_route_kind_refresh() {
	if type qsc_stop_route_is_xm_power >/dev/null 2>&1 && qsc_stop_route_is_xm_power; then
		QSC_PS_ROUTE_KIND=xm_power
		return 0
	fi
	if [ -f "$DATADIR/power_switch" ] &&
		type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
		QSC_PS_ROUTE_KIND=mca_handle
		return 0
	fi
	if [ -f "$DATADIR/preferred_switch" ] && [ -f "$DATADIR/power_switch" ]; then
		QSC_PS_ROUTE_KIND=preferred
		return 0
	fi
	if [ -f "$DATADIR/power_switch" ]; then
		QSC_PS_ROUTE_KIND=fallback
		return 0
	fi
	QSC_PS_ROUTE_KIND=none
	return 0
}

qsc_power_stop() {
	stop_ok=0
	stop_nodes=""
	local _batch
	qsc_load_device_profile 2>/dev/null || true
	_batch="$(qsc_clamp_int "${QSCV_switch_batch_blind:-1}" 0 1 1)"
	# 新一轮停充：丢掉上一轮 active 全集，避免恢复时拼到陈旧节点
	rm -f "$DATADIR/active_switches" 2>/dev/null
	qsc_dbg "power_stop 开始 batch=$_batch mca=${QSC_MCA:-?} mca_path=${QSC_MCA_PATH:-?}"
	# xm_power 优先（17 Pro / K90U 实测主控）；成功则不再抢写 handle_state，少持锁、少重申
	if qsc_xm_power_vote stop; then
		stop_ok=1
		stop_nodes="${stop_nodes} xm_power"
		# 与 mca_write/pref 对齐：否则 first_stop 不记 CHARGE_STOP / INFO「停止充电」
		log_log=1
		touch "$DATADIR/xm_power_stop" 2>/dev/null
		qsc_save_active_switch "${QSC_XM_POWER_EN},start=qsc_all_1,stop=qsc_all_0" 2>/dev/null || true
		qsc_log info "$(qsc_t log.stop_route_xm_power "nodes=$stop_nodes")"
		qsc_dbg "power_stop：xm_power 优先成功 [$stop_nodes]"
		return
	fi
	# 兜底：handle_state / stop_handle_charge（仅 MCA=1）；成功后仍补投 xm_power 改善图标/状态
	if qsc_mca_write stop; then
		qsc_xm_power_vote stop >/dev/null 2>&1 || true
		rm -f "$DATADIR/xm_power_stop" 2>/dev/null
		qsc_log info "$(qsc_t log.stop_route_mca "nodes=$stop_nodes")"
		qsc_dbg "power_stop：MCA handle_state 兜底成功 [$stop_nodes]"
		return
	fi
	if qsc_pref_write stop; then
		qsc_log info "$(qsc_t log.stop_route_preferred "nodes=$stop_nodes")"
		qsc_dbg "power_stop：preferred 成功 [$stop_nodes]"
		return
	fi
	if [ -n "$QSC_USER_SWITCHES" ]; then
		# 用户显式配置：写入成功即认（允许策略类节点）
		qsc_write_switch_list stop "$QSC_USER_SWITCHES" first 1
		if [ "$stop_ok" = "1" ]; then
			stop_nodes="$stop_nodes (user)"
			qsc_dbg "power_stop：用户开关成功 [$stop_nodes]"
			return
		fi
	fi
	if [ "$_batch" = "1" ]; then
		# 对齐 0814 / 现行默认：全量盲写，写成功即认（瞬时大电流不硬回滚）
		qsc_write_switch_list stop "$switch_list"
		if [ "$stop_ok" = "1" ] && qsc_debug_enabled; then
			if type qsc_charge_looks_stopped >/dev/null 2>&1 && ! qsc_charge_looks_stopped; then
				qsc_dbg "盲写已认停充，瞬时电流仍高（对齐0814不回滚）"
			fi
		fi
	else
		# 可选：逐节点电流校验（非 0814 默认；用户关盲写时启用）
		qsc_write_switch_list stop "$switch_list" verify
	fi
	if [ "$stop_ok" = "1" ]; then
		qsc_dbg "power_stop：列表成功 batch=$_batch [$stop_nodes]"
		return
	fi
	# 末位兜底：电流墙 / 端口 suspend（仍做校验，避免误伤快充协商）
	qsc_write_switch_list stop "$QSC_LAST_RESORT_SWITCHES" verify
	qsc_dbg "power_stop：末位兜底 stop_ok=$stop_ok [$stop_nodes]"
}

# 还原 active_switch(es) 里记下的节点；不提前收工（batch 兄弟节点交给后续列表清）
qsc_power_start_restore_active() {
	local _file _as _ar _av _ok _any=0
	if [ -f "$DATADIR/active_switches" ]; then
		_file="$DATADIR/active_switches"
	elif [ -f "$DATADIR/active_switch" ]; then
		_file="$DATADIR/active_switch"
	else
		return 1
	fi
	# 重定向 while：同 shell，可回写 start_ok
	while IFS= read -r _as || [ -n "$_as" ]; do
		_as="$(printf '%s' "$_as" | tr -d ' \r\n')"
		[ -n "$_as" ] || continue
		qsc_parse_normalized_switch_entry "$_as" || continue
		_ar="$QSC_SW_ROUTE"
		_av="$QSC_SW_START"
		case "$_av" in
			*_*) _av="$(printf '%s' "$_av" | tr '_' ' ')" ;;
		esac
		[ -n "$_ar" ] && [ -n "$_av" ] || continue
		[ -f "$_ar" ] || [ -e "$_ar" ] || continue
		_ok=0
		case "$_ar" in
			*handle_state*|*stop_handle_charge*)
				qsc_mca_raw_echo "$_ar" "$_av" && _ok=1
				;;
			*)
				qsc_write_node "$_ar" "$_av" && _ok=1
				;;
		esac
		if [ "$_ok" = "1" ]; then
			_any=1
			start_node="$_ar"
			start_val="$_av"
			log_log2=1
			start_ok=1
			qsc_dbg "power_start：还原 active 节点 $_ar <- $_av"
		fi
	done <"$_file"
	[ "$_any" = "1" ]
}

qsc_power_start() {
	start_ok=0
	start_node=""
	start_val=""
	local _had_xm=0
	[ -f "$DATADIR/xm_power_stop" ] && _had_xm=1
	# 先撤 xm_power 投票（主路径优先时这里就是真正的恢复）
	qsc_xm_power_vote start >/dev/null 2>&1 || true
	rm -f "$DATADIR/xm_power_stop" 2>/dev/null
	# 本轮以 xm_power 为主停充：vote start 已执行，直接收尾（不必再动 handle_state）
	if [ "$_had_xm" = "1" ]; then
		start_ok=1
		start_node="$QSC_XM_POWER_EN"
		start_val="qsc all 1"
		log_log2=1
		qsc_clear_active_switch
		qsc_stop_wakelock_release
		return
	fi
	# 曾走 handle_state 兜底：再还原 MCA
	if qsc_mca_write start; then
		qsc_clear_active_switch
		qsc_stop_wakelock_release
		return
	fi
	if qsc_pref_write start; then
		qsc_clear_active_switch
		qsc_stop_wakelock_release
		return
	fi
	if [ -n "$QSC_USER_SWITCHES" ]; then
		qsc_write_switch_list start "$QSC_USER_SWITCHES" "" 1
	fi
	# 盲写可能写过多个节点，active_switch 只留末位；必须还原全集且继续扫列表
	qsc_power_start_restore_active || true
	qsc_write_switch_list start "$switch_list"
	if [ "$start_ok" != "1" ]; then
		qsc_write_switch_list start "$QSC_LAST_RESORT_SWITCHES"
	fi
	qsc_clear_active_switch
	qsc_stop_wakelock_release
}

qsc_power_reset() {
	sleep 2
	qsc_power_stop
	sleep 1
	qsc_power_start
}

# 停充成功后多久之内不下「拔线」结论（秒）
# 一加/ColorOS：停充后 online/VBUS 抖动更久，过短会假拔线→还原→再停，整夜发热
QSC_UNPLUG_COOLDOWN=90
if type qsc_device_is_oplus >/dev/null 2>&1 && qsc_device_is_oplus; then
	QSC_UNPLUG_COOLDOWN=180
fi

# 充电器是不是真被拔了。
#
# 不能只看 online 掉 0 或 status 不是 Charging：本模块的停充手段里就有端口
# suspend 与电流墙，写下去之后 usb/online 会变 0、status 也可能变成
# Discharging，看起来和拔线一模一样。据此还原节点就会在阈值处反复启停
# （电量到 100% 停充，下一轮误判成拔线又还原，于是立刻重新充电）。
#
# 所以这里只认「线还插着」的正面证据，任何一条成立就判定没拔：
#   1) present 且有 VBUS/类型旁证（孤立 present 在 K90U 未插电也会粘住）
#   2) type / VBUS 电压等物理存在信号
#   3) 距上次停充不足 QSC_UNPLUG_COOLDOWN 秒（停充瞬间信号会抖；
#      冷却期内也允许单信 present 顶住）
# 不再单信 status=Not charging（K90U 未插电待机也报这个）。
