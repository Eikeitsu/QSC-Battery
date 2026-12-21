#!/system/bin/sh
# lean idle / maintain：从主循环抽出，异常出口集中注释，避免误跑满轮费电
#
# 未插电 lean 禁止再入的出口（任一成立则清 LEAN_IDLE、走满轮）：
#   - adapter_power 通断边沿
#   - power_on 仍在（需满轮记拔线）
#   - power_switch + unplug_restore（需还原停充节点）
#   - sticky 停充节点仍在 + unplug_restore
#   - 漏判未插电但 |I|≥150mA（禁止 DeepPark 跳过停充评估）
#
# 插电 maintain lean 退出再跑满轮：
#   - 电量 ≤ 恢复阈值
#   - 无适配器供电（VBUS/MCA 假插电）

# 拔线保留停充且已满足恢复条件：该交满轮提前解除停充（switch_apply 未插电也会恢复）。
# 否则再插电时节点仍停着，系统看不到充电器、不发插电广播，只能等驻停超时
qsc_service_unplugged_latch_due() {
	[ -f "$DATADIR/power_switch" ] || return 1
	type qsc_ps_resume_ready >/dev/null 2>&1 || return 1
	qsc_ps_resume_ready
}

# 评估是否应打断未插电 lean；返回 0=应打断
qsc_service_lean_idle_should_break() {
	[ "${_adapter_edge:-0}" = "1" ] && return 0
	[ -f "$DATADIR/power_on" ] && return 0
	qsc_service_unplugged_latch_due && return 0
	if [ -f "$DATADIR/power_switch" ] &&
		type qsc_unplug_restore_enabled >/dev/null 2>&1 &&
		qsc_unplug_restore_enabled; then
		return 0
	fi
	if type qsc_sticky_stop_nodes_present >/dev/null 2>&1 &&
		type qsc_unplug_restore_enabled >/dev/null 2>&1 &&
		qsc_unplug_restore_enabled &&
		qsc_sticky_stop_nodes_present; then
		return 0
	fi
	return 1
}

# 未插电 lean 一步：心跳 → harden → housekeep → wait → 可选简介
# 返回 0=本轮已处理完（loop_once 应 return）；1=未进入 lean
qsc_service_lean_idle_step() {
	[ "${QSC_SERVICE_LEAN_IDLE:-0}" = "1" ] || return 1
	[ ! -f "$MODULE_OFF_FLAG" ] || return 1
	type qsc_ps_plugged >/dev/null 2>&1 || return 1
	# 插电缓存按秒记，可能是上次醒来那一刻、充电器还没握手完时读的：重扫
	QSC_PS_PLUG_CACHE_AT=0
	qsc_ps_plugged && return 1
	if type qsc_ps_charging_current_live >/dev/null 2>&1 &&
		qsc_ps_charging_current_live; then
		return 1
	fi

	qsc_ps_load_conf
	qsc_ps_now
	_now="$QSC_PS_NOW"
	# region agent log
	qsc_runtime_trace "H1" "loop_lean" "$QSC_SERVICE_LOOP_COUNT:$_now:${QSC_PS_CONF_RELOADED:-0}"
	# endregion
	qsc_service_heartbeat
	# 先算 idle/策略，再 harden（DeferProbe 依赖 idle_secs → policy_refresh）
	if type qsc_ps_idle_secs >/dev/null 2>&1; then
		qsc_ps_idle_secs
	else
		QSC_PS_IDLE_EFF="${QSC_PS_IDLE:-30}"
	fi
	type qsc_service_deeppark_harden >/dev/null 2>&1 &&
		qsc_service_deeppark_harden
	# 每次 lean 唤醒都做轻量拔线管家（含卡死节点还原）；勿只在改配置时跑
	qsc_service_unplug_housekeep 0
	type qsc_service_deeppark_harden >/dev/null 2>&1 &&
		qsc_service_deeppark_harden
	# 还原后若仍需满轮（失败重试），退出 lean 走完整路径
	if [ -f "$DATADIR/power_switch" ] &&
		type qsc_unplug_restore_enabled >/dev/null 2>&1 &&
		qsc_unplug_restore_enabled; then
		QSC_SERVICE_LEAN_IDLE=0
		qsc_runtime_trace "H1" "lean_exit_after_housekeep" "$QSC_SERVICE_LOOP_COUNT"
		return 1
	fi
	# 本步途中才判出插电（拔线保留停充时 input_suspend=1，系统与 XP 都看不到插电，
	# qscd 又以启动时的插电态为基线）：此时按未插电长睡，要等下次被别的事叫醒才恢复充电
	QSC_PS_PLUG_CACHE_AT=0
	if qsc_ps_plugged; then
		QSC_SERVICE_LEAN_IDLE=0
		qsc_runtime_trace "H1" "lean_exit_plugged" "$QSC_SERVICE_LOOP_COUNT"
		return 1
	fi
	if qsc_service_unplugged_latch_due; then
		QSC_SERVICE_LEAN_IDLE=0
		qsc_runtime_trace "H1" "lean_exit_latch_due" "$QSC_SERVICE_LOOP_COUNT"
		return 1
	fi
	QSC_PS_LAST_PARK_SEC="${QSC_PS_IDLE_EFF:-30}"
	QSC_SERVICE_SKIP_ROUNDS=$((${QSC_SERVICE_SKIP_ROUNDS:-0} + 1))
	type qsc_ps_near_release >/dev/null 2>&1 && qsc_ps_near_release
	qsc_ps_wait "${QSC_PS_IDLE_EFF:-30}"
	# region agent log
	_wait_rc="$?"
	qsc_runtime_trace "H1" "wait_exit" "$_wait_rc"
	# endregion
	# 等待返回：有边沿/观看才立刻 sync（含深度驻停被 viewer 门叫醒）
	QSC_PS_SCREEN_CACHE_AT=0
	type qsc_ps_now >/dev/null 2>&1 && qsc_ps_now
	type qsc_ps_idle_secs >/dev/null 2>&1 && qsc_ps_idle_secs
	# 仍驻停则 harden；有 viewer 待消费时 harden 不会清「在看」
	type qsc_service_deeppark_harden >/dev/null 2>&1 &&
		qsc_service_deeppark_harden
	if type qsc_service_desc_work_needed >/dev/null 2>&1 &&
		qsc_service_desc_work_needed &&
		type qsc_service_desc_ondemand_sync >/dev/null 2>&1; then
		qsc_service_desc_ondemand_sync
	fi
	return 0
}

# 插电停充 lean 维持一步。返回 0=已 sleep 完；1=未进入 / 已清稳态改走满轮
qsc_service_lean_maintain_step() {
	_lean_maintain=0
	if [ "${_adapter_edge:-0}" != "1" ] &&
		[ -f "$DATADIR/power_switch" ] &&
		[ ! -f "$MODULE_OFF_FLAG" ] &&
		type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged &&
		type qsc_native_has >/dev/null 2>&1 && qsc_native_has maintain-stable &&
		[ "$(cat "$DATADIR/.qscd_maintain_stable" 2>/dev/null | tr -d ' \r\n')" = "1" ]; then
		_lean_maintain=1
	fi
	[ "$_lean_maintain" = "1" ] || return 1

	# App 停充、配置刚改：恢复条件只有满轮能判，直接退出 lean
	if [ -f "$DATADIR/app_stop_flag" ] || [ "${QSC_PS_CONF_RELOADED:-0}" = "1" ]; then
		rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
		return 1
	fi
	# 满轮会恢复充电（电量与温度条件都已满足）：必须退出 lean 交满轮去恢复，否则会卡停充到拔线。
	# 只看电量会在温度仍偏高时反复退出 lean，所以这里与 switch_apply 同口径判断
	if qsc_ps_resume_ready; then
		qsc_log info "$(qsc_t log.lean_resume_ready)"
		rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
		qsc_runtime_trace "H1" "lean_maintain_resume" "$QSC_SERVICE_LOOP_COUNT"
		return 1
	fi
	if type qsc_ps_adapter_power_live >/dev/null 2>&1 &&
		! qsc_ps_adapter_power_live; then
		# 粘 UCSI 仍报插电但 VBUS 已无：退出 lean，交给拔线/通电边沿
		type qsc_ps_adapter_power_dump >/dev/null 2>&1 &&
			qsc_ps_adapter_power_dump "lean_exit" 1
		qsc_log info "$(qsc_t log.lean_no_adapter)"
		rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
		QSC_PS_PLUG_CACHE_AT=0
		return 1
	fi

	qsc_service_heartbeat
	type qsc_low_batt_guard >/dev/null 2>&1 && qsc_low_batt_guard
	# MCA：跳过满轮 qsc_switch，但仍按节流窗口轻量重申 handle_state
	if type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
		type qsc_maintain_stop_while_plugged >/dev/null 2>&1 &&
			qsc_maintain_stop_while_plugged || true
	fi
	QSC_PS_MAINTAIN_BASE_EFF=""
	if type qsc_ps_maintain_secs >/dev/null 2>&1; then
		qsc_ps_maintain_secs lean resume
		_m="${QSC_PS_MAINTAIN_EFF:-${QSC_PS_MAINTAIN:-30}}"
	else
		_m="${QSC_PS_MAINTAIN:-30}"
		[ "$_m" -lt 90 ] 2>/dev/null && _m=90
	fi
	# 停充时段：窗口结束前必须醒来，交满轮去恢复（窗口结束后电量门闩解除）
	if qsc_ps_schedule_secs_left && [ "$QSC_PS_SCHED_LEFT" -lt "$_m" ] 2>/dev/null; then
		_m="$QSC_PS_SCHED_LEFT"
		[ "$_m" -lt 5 ] 2>/dev/null && _m=5
	fi
	# qscd 失效时的兜底睡眠：未拉长的基础值，且不超过本轮巡检时长
	# 接近恢复阈值：按阶梯收紧，闹钟保证息屏休眠中也按时复查
	if type qsc_ps_near_plan >/dev/null 2>&1 && qsc_ps_near_plan "$_m"; then
		_m="$QSC_PS_NEAR_EFF"
	fi
	_fb="${QSC_PS_MAINTAIN_BASE_EFF:-$_m}"
	[ "$_fb" -gt "$_m" ] 2>/dev/null && _fb="$_m"
	QSC_PS_WAIT_FALLBACK="$_fb"
	QSC_SERVICE_SKIP_ROUNDS=$((${QSC_SERVICE_SKIP_ROUNDS:-0} + 1))
	QSC_PS_LAST_PARK_SEC="$_m"
	qsc_dbg "$(qsc_t log.lean_maintain_next "next=$_m" "fallback=$_fb")"
	qsc_runtime_trace "H1" "loop_lean_maintain" "$QSC_SERVICE_LOOP_COUNT:$_m"
	qsc_ps_wait "$_m"
	_wait_rc="$?"
	qsc_runtime_trace "H1" "wait_exit" "$_wait_rc"
	type qsc_ps_near_after_wait >/dev/null 2>&1 && qsc_ps_near_after_wait
	return 0
}
