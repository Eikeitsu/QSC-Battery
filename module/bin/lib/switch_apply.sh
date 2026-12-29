#!/system/bin/sh
# switch: apply resume / current / description

if [ -f "$DATADIR/power_switch" ] && [ "$module_off" != "1" ]; then
	temp_ready=1
	battery_ready=1
	app_ready=1
	if [ -f "$DATADIR/temp_switch" ]; then
		if [ "$temperature_switch" = "1" -a -n "$temperature_switch_start" -a "$temperature" -gt "$temperature_switch_start" ]; then
			temp_ready=0
		else
			cpu_log2=1
		fi
	fi
	if [ -f "$DATADIR/battery_switch" ]; then
		if [ "$power_stop" -le "100" -a "$power_stop" -gt "$power_start" -a "$battery_level" -gt "$power_start" ]; then
			# 仍高于恢复电量：仅在停充时段内继续维持；时段外允许恢复
			if qsc_power_stop_schedule_active; then
				battery_ready=0
			fi
		fi
	elif [ ! -f "$DATADIR/temp_switch" ] && [ ! -f "$DATADIR/app_stop_flag" ]; then
		# 无任何原因标记：旧版孤儿停充，保守按电量门闩，避免高电量误恢复
		if [ "$power_stop" -le "100" -a "$power_stop" -gt "$power_start" -a "$battery_level" -gt "$power_start" ]; then
			if qsc_power_stop_schedule_active; then
				battery_ready=0
			fi
		fi
	fi
	# 有 temp_switch / app_stop_flag 但无 battery_switch：不套用电量门闩，
	# 否则 App/温控停充后条件消失仍要等到电量≤power_start 才能恢复。
	if [ -f "$DATADIR/app_stop_flag" ]; then
		if [ "$app_stop" = "1" ] && [ "$app_stop_hit" = "1" ]; then
			app_ready=0
		fi
	fi
	# 低电量紧急恢复：温控与按 App 停充这两个 latch 只看温度/进程，
	# 条件不消失就一直不恢复，手机能被一路锁到 0% 充不进电。
	# 低于安全线时无条件放行，先保证充上。
	# 故意不覆盖 battery_ready：那是用户自己设的停充/恢复电量（有人会把
	# power_start 设成 10%），紧急线不该去推翻显式配置。
	if [ "$battery_level" -le "$QSC_EMERGENCY_LEVEL" ] 2>/dev/null; then
		if [ "$temp_ready" = "0" ] || [ "$app_ready" = "0" ]; then
			qsc_log_once emerg_resume warn \
				"$(qsc_t log.emergency_resume "battery_level=$battery_level" "emergency_level=$QSC_EMERGENCY_LEVEL") qsc_event=resume_force"
			qsc_notify qsc_resume "$(qsc_t notify.title)" \
				"$(qsc_t notify.resume_low "battery_level=$battery_level")"
			type qsc_event_warn >/dev/null 2>&1 &&
				qsc_event_warn "低电量紧急恢复（≤${QSC_EMERGENCY_LEVEL}%）"
		fi
		temp_ready=1
		app_ready=1
	fi
	if [ "$temp_ready" = "1" -a "$battery_ready" = "1" -a "$app_ready" = "1" ]; then
		sleep 3
		qsc_power_start
		if [ "$start_ok" = "1" ]; then
			rm -f "$DATADIR/power_switch" "$DATADIR/temp_switch" "$DATADIR/battery_switch" "$DATADIR/app_stop_flag"
			rm -f "$DATADIR/resume_fail_hint" "$DATADIR/.qscd_maintain_stable"
			rm -f "$DATADIR/charge_full_done" "$DATADIR/charge_full_since" "$DATADIR/now_c"
			qsc_clear_active_switch
			qsc_log_once_clear resume_fail
		else
			# 还原失败在这里原先完全静默：标记留着、节点还停着、用户只看到充不进电
			touch "$DATADIR/resume_fail_hint"
			qsc_log_once resume_fail error "$(qsc_t log.resume_failed) qsc_event=resume_failed"
		fi
		if [ "$log_log2" = "1" ]; then
			if [ "$cpu_log2" = "1" ]; then
				qsc_log_event info resume_temp "$(qsc_t log.resume_temp "battery_level=$battery_level" "temperature=$temperature" "node=$start_node" "value=$start_val")${QSC_BATTERY_TEMP_INFO:+ $QSC_BATTERY_TEMP_INFO}"
				qsc_notify qsc_resume "$(qsc_t notify.title)" \
					"$(qsc_t notify.resume_temp "temperature=$temperature" "battery_level=$battery_level")"
				type qsc_event_start >/dev/null 2>&1 &&
					qsc_event_start "温度恢复 ${temperature}°C"
			else
				qsc_log_event info resume "$(qsc_t log.resume_level "battery_level=$battery_level" "node=$start_node" "value=$start_val")"
				qsc_notify qsc_resume "$(qsc_t notify.title)" \
					"$(qsc_t notify.resume_ok "battery_level=$battery_level")"
				type qsc_event_start >/dev/null 2>&1 &&
					qsc_event_start "恢复充电"
			fi
		fi
	fi
fi

# 供电开关未停充时，若已安装电流控制组件则应用策略（兼容模式跳过，避免与其它限流模块抢写）
# 同样只在「该评估充电」时写，避免停充后仍写电流节点与小米充电服务互抢
compatibility_mode="${QSCV_compatibility_mode}"
[ -n "$compatibility_mode" ] || compatibility_mode=0
if [ -f "$DATADIR/compat_hint" ] && [ "$compatibility_mode" != "1" ]; then
	_ch="$(cat "$DATADIR/compat_hint" 2>/dev/null | tr -d '\r\n')"
	[ -n "$_ch" ] && qsc_log_once compat_mod warn "检测到其它充电/限流模块($_ch)，建议开启兼容模式"
fi
if [ "$charge_eval" = "1" ] && [ ! -f "$DATADIR/power_switch" ] && [ "$module_off" != "1" ]; then
	if [ "$compatibility_mode" = "1" ]; then
		qsc_log_once compat warn "兼容模式开启，已跳过电流控制"
		rm -f "$DATADIR/current_mode_tag"
		rm -f "$DATADIR/current_reaffirm_ts" "$DATADIR/current_drift_streak"
		if type qsc_bypass_hw_off >/dev/null 2>&1; then
			qsc_bypass_hw_off
		fi
		type qsc_bypass_oplus_off >/dev/null 2>&1 && qsc_bypass_oplus_off
		type qsc_usb_slow_block_clear >/dev/null 2>&1 && qsc_usb_slow_block_clear
	elif type qsc_apply_current_control >/dev/null 2>&1; then
		qsc_log_once_clear compat
		# 电流控制开启且探测列表为空时，充电中重探测
		_cc="$(qsc_current_conf_get current_control 2>/dev/null)"
		if [ "$_cc" = "1" ] \
			&& [ ! -s "${CH_CURR_CTRL_FILES:-$DATADIR/ch_curr_ctrl_files}" ] \
			&& type qsc_current_is_charging >/dev/null 2>&1 \
			&& qsc_current_is_charging \
			&& type qsc_current_probe_ctrl_files >/dev/null 2>&1; then
			qsc_current_probe_ctrl_files
		fi
		qsc_apply_current_control
		type qsc_usb_slow_block_tick >/dev/null 2>&1 && qsc_usb_slow_block_tick
	elif [ -f "$CURRENT_CONF" ]; then
		qsc_log_once no_cc error "存在 current.json 但缺少 current.sh，请重新安装并勾选电流控制"
		type qsc_usb_slow_block_tick >/dev/null 2>&1 && qsc_usb_slow_block_tick
	fi
else
	# 未评估充电、已停充、或模块关闭：清旁路与 USB 慢充门禁
	rm -f "$DATADIR/current_mode_tag"
	rm -f "$DATADIR/current_reaffirm_ts" "$DATADIR/current_drift_streak"
	if type qsc_bypass_hw_off >/dev/null 2>&1; then
		qsc_bypass_hw_off
	fi
	type qsc_bypass_oplus_off >/dev/null 2>&1 && qsc_bypass_oplus_off
	type qsc_usb_slow_block_clear >/dev/null 2>&1 && qsc_usb_slow_block_clear
	rm -f "$DATADIR/usb_slow_block_logged"
fi

# 历史采样 + 循环间隔
if type qsc_history_sample >/dev/null 2>&1; then
	qsc_history_sample "$history_enable" "$history_interval_sec" "$battery_level" "$temperature"
fi
if type qsc_health_sample_daily >/dev/null 2>&1; then
	qsc_health_sample_daily
fi
if type qsc_ps_load_conf >/dev/null 2>&1; then
	qsc_ps_load_conf
	_plugged=0
	[ -n "$battery_powered" ] && _plugged=1
	_temp_stop=""
	[ "$temperature_switch" = "1" ] && _temp_stop="$temperature_switch_stop"
	qsc_write_loop_sleep_value \
		"$(qsc_ps_next_sleep "$battery_level" "$power_stop" "$_plugged" \
			"$temperature" "$_temp_stop")"
elif type qsc_write_loop_sleep >/dev/null 2>&1; then
	qsc_write_loop_sleep 3 "$loop_interval_maintain_sec"
fi

qsc_refresh_module_description
type qsc_notify_power_status >/dev/null 2>&1 && qsc_notify_power_status
type qsc_low_batt_guard >/dev/null 2>&1 && qsc_low_batt_guard

qsc_debug_step 9
#version=20260805
# ##
