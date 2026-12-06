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

# 评估是否应打断未插电 lean；返回 0=应打断
qsc_service_lean_idle_should_break() {
	[ "${_adapter_edge:-0}" = "1" ] && return 0
	[ -f "$DATADIR/power_on" ] && return 0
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
	# 未插电强制放锁，避免残留 wake_lock 挡系统 Doze
	type qsc_stop_wakelock_release >/dev/null 2>&1 &&
		qsc_stop_wakelock_release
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
	QSC_PS_LAST_PARK_SEC="${QSC_PS_IDLE_EFF:-30}"
	QSC_SERVICE_SKIP_ROUNDS=$((${QSC_SERVICE_SKIP_ROUNDS:-0} + 1))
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

	# lean 不跑 qsc_switch：温控 / App / 停充时段的恢复条件只有满轮能判；
	# 配置刚改也要满轮按新阈值复评
	if [ -f "$DATADIR/temp_switch" ] || [ -f "$DATADIR/app_stop_flag" ] ||
		[ "${QSC_PS_STOP_SCHED:-0}" = "1" ] || [ "${QSC_PS_CONF_RELOADED:-0}" = "1" ]; then
		rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
		return 1
	fi
	# 电量恢复必须在此拦截，否则会卡停充到拔线；阈值纠正与 switch_prelude 一致
	_lm_lvl="$(cat "${PSDIR:-/sys/class/power_supply}/battery/capacity" 2>/dev/null | tr -d ' \r\n')"
	_lm_start="$(qsc_clamp_int "${QSCV_power_start:-}" 1 100 95)"
	_lm_stop="${QSC_PS_STOP:-101}"
	if [ "$_lm_stop" -le 100 ] 2>/dev/null && [ "$_lm_stop" -le "$_lm_start" ] 2>/dev/null; then
		if [ "$_lm_stop" -gt 5 ] 2>/dev/null; then
			_lm_start=$((_lm_stop - 5))
		else
			_lm_start=1
		fi
	fi
	case "$_lm_lvl" in ""|*[!0-9]*) _lm_lvl="" ;; esac
	if [ -n "$_lm_lvl" ] && [ "$_lm_lvl" -le "$_lm_start" ] 2>/dev/null; then
		qsc_log info "停充维持：电量${_lm_lvl}≤恢复${_lm_start}，退出 lean 跑满轮"
		rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
		qsc_runtime_trace "H1" "lean_maintain_resume" "$QSC_SERVICE_LOOP_COUNT:$_lm_lvl:$_lm_start"
		return 1
	fi
	if type qsc_ps_adapter_power_live >/dev/null 2>&1 &&
		! qsc_ps_adapter_power_live; then
		# 粘 UCSI 仍报插电但 VBUS 已无：退出 lean，交给拔线/通电边沿
		type qsc_ps_adapter_power_dump >/dev/null 2>&1 &&
			qsc_ps_adapter_power_dump "lean_exit" 1
		qsc_log info "停充维持：无适配器供电（VBUS/MCA），退出 lean"
		rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
		QSC_PS_PLUG_CACHE_AT=0
		return 1
	fi

	qsc_service_heartbeat
	type qsc_stop_wakelock_acquire >/dev/null 2>&1 &&
		qsc_stop_wakelock_acquire || true
	type qsc_low_batt_guard >/dev/null 2>&1 && qsc_low_batt_guard
	# MCA：跳过满轮 qsc_switch，但仍按节流窗口轻量重申 handle_state
	if type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
		type qsc_maintain_stop_while_plugged >/dev/null 2>&1 &&
			qsc_maintain_stop_while_plugged || true
	fi
	if type qsc_ps_maintain_secs >/dev/null 2>&1; then
		qsc_ps_maintain_secs lean
		_m="${QSC_PS_MAINTAIN_EFF:-${QSC_PS_MAINTAIN:-30}}"
	else
		_m="${QSC_PS_MAINTAIN:-30}"
		[ "$_m" -lt 90 ] 2>/dev/null && _m=90
	fi
	QSC_SERVICE_SKIP_ROUNDS=$((${QSC_SERVICE_SKIP_ROUNDS:-0} + 1))
	QSC_PS_LAST_PARK_SEC="$_m"
	qsc_dbg "停充维持巡检：电量${_lm_lvl:-?} 恢复≤${_lm_start} 下次${_m}s"
	qsc_runtime_trace "H1" "loop_lean_maintain" "$QSC_SERVICE_LOOP_COUNT:$_m"
	qsc_ps_wait "$_m"
	_wait_rc="$?"
	qsc_runtime_trace "H1" "wait_exit" "$_wait_rc"
	return 0
}
