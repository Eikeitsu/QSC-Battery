#!/system/bin/sh
# 分级省电：SleepPlan / 驻停会话 / DeferProbe / 简介策略

. "$LIBDIR/power_policy_scene.sh"

# SleepPlan：由 MODE/场景填 WAKE_MASK 等；native_wait / harden 只读这些字段
qsc_ps_sleep_plan_sync() {
	local mask="plug" desc_on=0
	if [ "${QSC_PS_PROFILE:-balanced}" != "aggressive" ] &&
		type qsc_description_enabled >/dev/null 2>&1 &&
		qsc_description_enabled; then
		desc_on=1
		mask="plug,viewer"
	fi
	case "${QSC_PS_MODE:-}" in
		deep)
			QSC_PS_TIER=deep_park
			QSC_PS_WAKE_MASK="$mask"
			QSC_PS_LEAN_OK=1
			QSC_PS_DESC_POLICY=static
			QSC_PS_PROBE_SCREEN=0
			QSC_PS_DESC_FORCE_STATIC=1
			;;
		screen_off)
			QSC_PS_TIER=deep_park
			QSC_PS_WAKE_MASK="$mask"
			QSC_PS_LEAN_OK=1
			QSC_PS_DESC_POLICY=static
			QSC_PS_PROBE_SCREEN=0
			QSC_PS_DESC_FORCE_STATIC=1
			;;
		park)
			QSC_PS_TIER=day_park
			if [ "$desc_on" = "1" ]; then
				QSC_PS_WAKE_MASK="plug,viewer,screen,doze"
			else
				QSC_PS_WAKE_MASK="plug,screen,doze"
			fi
			QSC_PS_LEAN_OK=1
			QSC_PS_DESC_POLICY=ondemand
			QSC_PS_PROBE_SCREEN=1
			;;
		maintain)
			QSC_PS_TIER=maintain
			QSC_PS_WAKE_MASK="$mask"
			QSC_PS_LEAN_OK=1
			if [ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ]; then
				QSC_PS_DESC_POLICY=static
				QSC_PS_PROBE_SCREEN=0
			else
				QSC_PS_DESC_POLICY=ondemand
				QSC_PS_PROBE_SCREEN=1
				[ "$desc_on" = "1" ] &&
					QSC_PS_WAKE_MASK="plug,viewer,screen,doze"
			fi
			;;
		plugged)
			QSC_PS_TIER=plugged
			QSC_PS_WAKE_MASK="plug,viewer,screen,doze"
			QSC_PS_LEAN_OK=0
			QSC_PS_DESC_POLICY=ondemand
			QSC_PS_PROBE_SCREEN=1
			;;
		*)
			QSC_PS_TIER=active
			QSC_PS_WAKE_MASK="plug,viewer,screen,doze"
			QSC_PS_LEAN_OK=0
			QSC_PS_DESC_POLICY=ondemand
			QSC_PS_PROBE_SCREEN=1
			;;
	esac
	[ "${QSC_PS_PROFILE:-balanced}" = "aggressive" ] && {
		QSC_PS_DESC_POLICY=static
		QSC_PS_DESC_FORCE_STATIC=1
	}
}

# wake_mask 是否含某源（comma 列表）
qsc_ps_wake_mask_has() {
	case ",${QSC_PS_WAKE_MASK:-}," in
		*",$1,"*) return 0 ;;
	esac
	return 1
}

qsc_ps_park_session_begin() {
	local label="$1" now="${QSC_PS_NOW:-0}" zh
	QSC_PS_PARK_ACTIVE=1
	QSC_PS_PARK_LABEL="$label"
	QSC_PS_PARK_SINCE="$now"
	QSC_PS_PARK_WAKES0="${QSC_PS_WAKE_COUNT:-0}"
	QSC_PS_PARK_LOOPS0="${QSC_SERVICE_LOOP_COUNT:-0}"
	QSC_PS_PARK_SKIPS0="${QSC_SERVICE_SKIP_ROUNDS:-0}"
	QSC_PS_PARK_FULL0="${QSC_SERVICE_FULL_ROUNDS:-0}"
	QSC_PS_PARK_SLEEP_SUM0="${QSC_PS_SLEEP_SEC_SUM:-0}"
	QSC_PS_PARK_SLEEP_N0="${QSC_PS_SLEEP_COUNT:-0}"
	QSC_PS_PARK_DESC_W0="${QSC_PS_DESC_WRITES:-0}"
	zh="$(qsc_ps_park_label_zh "$label")"
	qsc_log debug "进入${zh}（目标少唤醒；idle≈${QSC_PS_IDLE_EFF:-?}s）"
}

qsc_ps_park_session_end() {
	local now="${QSC_PS_NOW:-0}" label="${QSC_PS_PARK_LABEL:-}" zh
	local elapsed wakes loops skips full sleep_sum sleep_n desc_w
	local avg_sleep wph verdict mins _wph_a _wph_b

	[ "${QSC_PS_PARK_ACTIVE:-0}" = "1" ] || return 0
	case "$now" in ""|*[!0-9]*) now=0 ;; esac
	elapsed=$((now - ${QSC_PS_PARK_SINCE:-0}))
	[ "$elapsed" -lt 1 ] 2>/dev/null && elapsed=1

	wakes=$((${QSC_PS_WAKE_COUNT:-0} - ${QSC_PS_PARK_WAKES0:-0}))
	loops=$((${QSC_SERVICE_LOOP_COUNT:-0} - ${QSC_PS_PARK_LOOPS0:-0}))
	skips=$((${QSC_SERVICE_SKIP_ROUNDS:-0} - ${QSC_PS_PARK_SKIPS0:-0}))
	full=$((${QSC_SERVICE_FULL_ROUNDS:-0} - ${QSC_PS_PARK_FULL0:-0}))
	sleep_sum=$((${QSC_PS_SLEEP_SEC_SUM:-0} - ${QSC_PS_PARK_SLEEP_SUM0:-0}))
	sleep_n=$((${QSC_PS_SLEEP_COUNT:-0} - ${QSC_PS_PARK_SLEEP_N0:-0}))
	desc_w=$((${QSC_PS_DESC_WRITES:-0} - ${QSC_PS_PARK_DESC_W0:-0}))
	[ "$wakes" -lt 0 ] 2>/dev/null && wakes=0
	[ "$loops" -lt 0 ] 2>/dev/null && loops=0
	[ "$skips" -lt 0 ] 2>/dev/null && skips=0
	[ "$full" -lt 0 ] 2>/dev/null && full=0
	[ "$sleep_sum" -lt 0 ] 2>/dev/null && sleep_sum=0
	[ "$sleep_n" -lt 0 ] 2>/dev/null && sleep_n=0
	[ "$desc_w" -lt 0 ] 2>/dev/null && desc_w=0

	avg_sleep=0
	[ "$sleep_n" -gt 0 ] 2>/dev/null && avg_sleep=$((sleep_sum / sleep_n))
	wph=$((wakes * 36000 / elapsed))
	_wph_a=$((wph / 10))
	_wph_b=$((wph % 10))

	if [ "$avg_sleep" -ge 500 ] 2>/dev/null || [ "$wakes" -eq 0 ] ||
		[ "$((wakes * 3600))" -le "$((8 * elapsed))" ] 2>/dev/null; then
		verdict="接近少唤醒待机"
	elif [ "$avg_sleep" -ge 180 ] 2>/dev/null; then
		verdict="中等（可再查 qscd/持锁）"
	else
		verdict="唤醒偏勤"
	fi

	zh="$(qsc_ps_park_label_zh "$label")"
	mins=$((elapsed / 60))
	[ "$mins" -lt 1 ] 2>/dev/null && mins=1
	QSC_PS_PARK_LAST_SUMMARY="退出${zh} ${mins}m：唤醒${wakes}次(≈${_wph_a}.${_wph_b}/h) skip ${skips}/${loops} 满轮${full} 均睡${avg_sleep}s 简介写${desc_w} → ${verdict}"
	# 过短驻停（常见于亮灭闪动）不刷 INFO，避免误导且少写盘
	# 深睡段即使略短也写 INFO（用户更关心过夜总结）
	_min="${QSC_PS_PARK_MIN_SUMMARY:-180}"
	case "$label" in
		deep|night) [ "$_min" -gt 60 ] 2>/dev/null && _min=60 ;;
	esac
	if [ "$elapsed" -lt "$_min" ] 2>/dev/null; then
		qsc_log debug "短驻停忽略总结（${elapsed}s<${_min}s）: $QSC_PS_PARK_LAST_SUMMARY"
	else
		qsc_log info "$QSC_PS_PARK_LAST_SUMMARY"
		printf '%s\n' "$QSC_PS_PARK_LAST_SUMMARY" >"$DATADIR/park_last_summary" 2>/dev/null
	fi

	QSC_PS_PARK_ACTIVE=0
	QSC_PS_PARK_LABEL=
	QSC_PS_PARK_SINCE=0
}

# 在 policy_refresh 末尾调用：边沿日志 + 驻停段总结 + 简介 worker 门禁
qsc_ps_policy_edge_log() {
	local prev="${QSC_PS_MODE_WAS:-}" cur="${QSC_PS_MODE:-}"
	local tier new_park=0 zh _mr

	tier="$(qsc_ps_park_tier)"
	[ -n "$tier" ] && new_park=1

	if [ -n "$prev" ] && [ "$prev" != "$cur" ]; then
		case "$prev:$cur" in
			screen_off:deep|deep:screen_off)
				qsc_log debug "省电档切换 ${prev}→${cur}（同属驻停段）"
				;;
			*)
				case "$cur" in
					deep|screen_off) ;;
					*)
						case "$prev" in
							deep|screen_off) ;;
							*)
								qsc_log debug "运行模式 ${prev}→${cur}"
								;;
						esac
						;;
				esac
				;;
		esac
		# 进入停充维持：标明投票 / handle_state / 其它，便于 MCA 对照非 MCA
		if [ "$cur" = "maintain" ] && [ "$prev" != "maintain" ]; then
			_mr="节点重申"
			if type qsc_stop_route_is_xm_power >/dev/null 2>&1 && qsc_stop_route_is_xm_power; then
				_mr="xm_power 投票重申（Rust maintain-stable lean，少持锁）"
			elif type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
				_mr="MCA handle_state 重申（Rust maintain-stable lean）"
			fi
			qsc_log info "停充维持方案：$_mr"
		fi
	fi

	if [ "$new_park" = "1" ]; then
		QSC_PS_EXIT_HITS=0
		if [ "${QSC_PS_PARK_ACTIVE:-0}" != "1" ]; then
			qsc_ps_park_session_begin "$tier"
			# 进入深度驻停：停简介 worker，少一个常驻 shell
			type qsc_stop_description_worker >/dev/null 2>&1 &&
				qsc_stop_description_worker
			type qsc_description_restore_static >/dev/null 2>&1 &&
				qsc_description_restore_static
		elif [ -n "$tier" ] && [ "$tier" != "${QSC_PS_PARK_LABEL:-}" ]; then
			zh="$(qsc_ps_park_label_zh "$tier")"
			qsc_log debug "驻停加深为${zh}"
			QSC_PS_PARK_LABEL="$tier"
		fi
	else
		if [ "${QSC_PS_PARK_ACTIVE:-0}" = "1" ]; then
			qsc_ps_park_session_end
			# 离开驻停：按需拉起（有 enter/观看才要）
			if type qsc_ps_desc_worker_wanted >/dev/null 2>&1 &&
				qsc_ps_desc_worker_wanted; then
				type qsc_start_description_worker >/dev/null 2>&1 &&
					qsc_start_description_worker
			fi
		fi
	fi

	QSC_PS_MODE_WAS="$cur"
}

# 对 deep/screen_off 应用深度驻停 sleep（满档 / 浅档）
qsc_ps_apply_deep_park_idle() {
	local kind="${1:-deep}"
	if [ "$kind" = "screen_off" ]; then
		QSC_PS_MODE=screen_off
		QSC_PS_DEEP=0
		QSC_PS_SCREEN_OFF=1
		QSC_PS_IDLE_EFF="${QSC_PS_IDLE:-90}"
		qsc_ps_native_ready 2>/dev/null &&
			[ "${QSC_PS_IDLE_NATIVE:-0}" -gt "$QSC_PS_IDLE_EFF" ] 2>/dev/null &&
			QSC_PS_IDLE_EFF="$QSC_PS_IDLE_NATIVE"
		QSC_PS_IDLE_EFF=$((QSC_PS_IDLE_EFF + QSC_PS_IDLE_EFF / 2))
		[ "$QSC_PS_IDLE_EFF" -gt 7200 ] 2>/dev/null && QSC_PS_IDLE_EFF=7200
	else
		QSC_PS_MODE=deep
		QSC_PS_DEEP=1
		QSC_PS_SCREEN_OFF=1
		QSC_PS_IDLE_EFF="${QSC_PS_DEEP_IDLE:-3600}"
		QSC_PS_HB_SEC="$(qsc_clamp_int "${QSC_PS_HB_SEC:-600}" 180 3600 600)"
	fi
	QSC_PS_DESC_FORCE_STATIC=1
	QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
	QSC_PS_LAST_PARK_SEC="$QSC_PS_IDLE_EFF"
	qsc_ps_sleep_plan_sync
}

qsc_ps_apply_day_park_idle() {
	QSC_PS_MODE=park
	QSC_PS_DEEP=0
	QSC_PS_SCREEN_OFF=0
	QSC_PS_DESC_FORCE_STATIC=0
	QSC_PS_IDLE_EFF="${QSC_PS_IDLE:-90}"
	qsc_ps_native_ready 2>/dev/null &&
		[ "${QSC_PS_IDLE_NATIVE:-0}" -gt "$QSC_PS_IDLE_EFF" ] 2>/dev/null &&
		QSC_PS_IDLE_EFF="$QSC_PS_IDLE_NATIVE"
	QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
	QSC_PS_LAST_PARK_SEC="$QSC_PS_IDLE_EFF"
	qsc_ps_sleep_plan_sync
}

# DeferProbe：驻停 lean 醒多数轮次跳过亮度，沿用上一档 SleepPlan
# 返回 0=已延期处理；1=需全量探测
qsc_ps_policy_try_defer_probe() {
	local max=2 n kind=
	case "${QSC_PS_MODE_WAS:-}" in
		deep|screen_off)
			kind=deep
			max="${QSC_PS_DEFER_MAX_DEEP:-${QSC_PS_DEEP_STICKY_MAX:-2}}"
			;;
		park)
			kind=day
			max="${QSC_PS_DEFER_MAX_DAY:-${QSC_PS_DAY_STICKY_MAX:-4}}"
			[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] && return 1
			;;
		*) return 1 ;;
	esac
	[ "${QSC_PS_CONF_RELOADED:-0}" = "1" ] && return 1
	case "$max" in ""|*[!0-9]*) max=2 ;; esac
	[ "$max" -lt 1 ] 2>/dev/null && max=1
	n=$((${QSC_PS_DEFER_N:-0} + 1))
	QSC_PS_DEFER_N="$n"
	if [ $((n % (max + 1))) -eq 0 ] 2>/dev/null; then
		return 1
	fi
	if [ "$kind" = "deep" ]; then
		qsc_ps_apply_deep_park_idle "${QSC_PS_MODE_WAS}"
	else
		qsc_ps_apply_day_park_idle
	fi
	return 0
}

# ExitConfirm：离开深度驻停需连续 2 次全量探测都非深档（不跟亮屏即时退）
# cand=候选 MODE；若拦截则改写 QSC_PS_MODE 并 return 0
qsc_ps_policy_exit_confirm() {
	local cand="$1" was="${QSC_PS_MODE_WAS:-}"
	case "$was" in
		deep|screen_off) ;;
		*)
			QSC_PS_EXIT_HITS=0
			return 1
			;;
	esac
	case "$cand" in
		deep|screen_off)
			QSC_PS_EXIT_HITS=0
			return 1
			;;
	esac
	QSC_PS_EXIT_HITS=$((${QSC_PS_EXIT_HITS:-0} + 1))
	if [ "${QSC_PS_EXIT_HITS:-0}" -lt 2 ] 2>/dev/null; then
		qsc_ps_apply_deep_park_idle "$was"
		return 0
	fi
	QSC_PS_EXIT_HITS=0
	return 1
}

qsc_ps_policy_refresh() {
	local plugged=0 now="${QSC_PS_NOW:-0}" cand=

	QSC_PS_MODE=active
	QSC_PS_DESC_FORCE_STATIC=0

	qsc_ps_apply_profile_defaults
	[ "${QSC_PS_PROFILE:-balanced}" = "aggressive" ] &&
		QSC_PS_DESC_FORCE_STATIC=1

	if type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged; then
		plugged=1
	fi

	# 未插电 DeferProbe：不读亮度，直接再睡（拔线迟滞未插电也不卡 maintain）
	if [ "$plugged" != "1" ] && qsc_ps_policy_try_defer_probe; then
		qsc_ps_policy_edge_log
		return 0
	fi
	QSC_PS_DEFER_N=0

	qsc_ps_policy_scene

	# 仍插电 + 停充标记 → maintain
	if [ "$plugged" = "1" ] &&
		[ -f "$DATADIR/power_switch" ] && [ ! -f "$MODULE_OFF_FLAG" ]; then
		QSC_PS_MODE=maintain
		qsc_ps_maintain_secs
		if [ "${QSC_PS_SCREEN_OFF:-0}" = "1" ] || [ "${QSC_PS_DEEP:-0}" = "1" ]; then
			QSC_PS_DESC_FORCE_STATIC=1
		fi
		qsc_ps_sleep_plan_sync
		qsc_ps_policy_edge_log
		return 0
	fi

	# 未插电待拔线还原：短 park，抑制深度驻停
	if [ "$plugged" != "1" ] && [ ! -f "$MODULE_OFF_FLAG" ] &&
		type qsc_unplug_restore_enabled >/dev/null 2>&1 &&
		qsc_unplug_restore_enabled; then
		_need_restore=0
		[ -f "$DATADIR/power_switch" ] && _need_restore=1
		if [ "$_need_restore" != "1" ] &&
			type qsc_sticky_stop_nodes_present >/dev/null 2>&1 &&
			qsc_sticky_stop_nodes_present; then
			_need_restore=1
		fi
		if [ "$_need_restore" = "1" ]; then
			QSC_PS_MODE=park
			QSC_PS_IDLE_EFF="$(qsc_clamp_int "${QSC_PS_IDLE:-30}" 5 120 30)"
			QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
			QSC_PS_DESC_FORCE_STATIC=1
			QSC_PS_TIER=restore
			QSC_PS_WAKE_MASK=plug,viewer
			QSC_PS_LEAN_OK=0
			QSC_PS_DESC_POLICY=static
			QSC_PS_PROBE_SCREEN=0
			qsc_ps_dbg ps_restore debug "待拔线还原，抑制深度驻停 idle=${QSC_PS_IDLE_EFF}"
			qsc_ps_policy_edge_log
			return 0
		fi
	fi

	if [ "$plugged" = "1" ]; then
		QSC_PS_MODE=plugged
		QSC_PS_EXIT_HITS=0
		qsc_ps_sleep_plan_sync
		qsc_ps_policy_edge_log
		return 0
	fi

	# 未插电候选档：夜间/长息屏→深度满档；短息屏够 enter→浅档；否则日用驻停
	cand=park
	if [ "${QSC_PS_DEEP:-0}" = "1" ]; then
		cand=deep
	elif [ "${QSC_PS_SCREEN_OFF:-0}" = "1" ]; then
		_enter="${QSC_PS_SCREEN_OFF_ENTER:-90}"
		_since="${QSC_PS_SCREEN_OFF_SINCE:-0}"
		case "$_enter" in ""|*[!0-9]*) _enter=90 ;; esac
		if [ "$now" -gt 0 ] 2>/dev/null &&
			[ "$_since" -gt 0 ] 2>/dev/null &&
			[ "$((now - _since))" -ge "$_enter" ] 2>/dev/null; then
			cand=screen_off
		fi
	fi

	# ExitConfirm：不因亮屏即时退深度驻停
	if qsc_ps_policy_exit_confirm "$cand"; then
		qsc_ps_policy_edge_log
		return 0
	fi

	case "$cand" in
		deep) qsc_ps_apply_deep_park_idle deep ;;
		screen_off) qsc_ps_apply_deep_park_idle screen_off ;;
		*) qsc_ps_apply_day_park_idle ;;
	esac
	qsc_ps_policy_edge_log
	return 0
}

qsc_ps_desc_suppressed() {
	[ "${QSC_PS_DESC_POLICY:-}" = "static" ] && return 0
	[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] && return 0
	[ "${QSC_PS_PROFILE:-balanced}" = "aggressive" ] && return 0
	case "${QSC_PS_TIER:-}" in
		deep_park) return 0 ;;
	esac
	[ "${QSC_PS_DEEP:-0}" = "1" ] && return 0
	[ "${QSC_PS_SCREEN_OFF:-0}" = "1" ] && [ "${QSC_PS_SCREEN_OFF_SAVER:-0}" = "1" ] && return 0
	return 1
}

# 是否应跑简介 worker（按需）。
# 有 XP：主服务吃 enter/leave 并刷简介，永不启第二进程（避免双写/假刷新）。
# 无 XP：亮屏 dumpsys 降级 worker（约数十秒级响应，不过夜常驻）。
qsc_ps_desc_worker_wanted() {
	type qsc_description_enabled >/dev/null 2>&1 || return 1
	qsc_description_enabled || return 1
	[ "${QSC_PS_PROFILE:-balanced}" = "aggressive" ] && return 1
	[ "${QSC_PS_DESC_POLICY:-}" = "static" ] && return 1
	[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] && return 1
	case "${QSC_PS_TIER:-}" in
		deep_park) return 1 ;;
	esac
	case "${QSC_PS_MODE:-}" in
		deep|screen_off) return 1 ;;
	esac

	# XP 健康：简介交给主循环，worker 一律不要
	if type qsc_fg_xp_ready >/dev/null 2>&1 && qsc_fg_xp_ready; then
		return 1
	fi

	[ "${QSC_PS_PARK_ACTIVE:-0}" = "1" ] &&
		type qsc_ps_screen_is_off >/dev/null 2>&1 &&
		qsc_ps_screen_is_off &&
		return 1

	if type qsc_ps_screen_is_off >/dev/null 2>&1 && qsc_ps_screen_is_off; then
		return 1
	fi
	return 0
}
