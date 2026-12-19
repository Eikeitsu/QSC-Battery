#!/system/bin/sh
# service: one loop iteration (defined as function so `return` replaces sourced `continue`)

# lean idle/maintain 抽出（异常出口注释见该文件）
. "$LIBDIR/service_loop_lean.sh"

# XP 路径：主服务消费边沿 + 刷简介；停掉遗留 worker。
# 无 XP：按需启停 dumpsys 降级 worker。

# 深度驻停 harden：强制静态简介、停 worker、清假「在看」
# 例外：管理器 viewer 边沿待消费时不硬清「在看」，留给 ondemand 刷简介
qsc_service_deeppark_harden() {
	_need=0
	case "${QSC_PS_TIER:-}" in
		deep_park) _need=1 ;;
	esac
	case "${QSC_PS_MODE:-}" in
		deep|screen_off) _need=1 ;;
	esac
	[ "${QSC_PS_DESC_POLICY:-}" = "static" ] && _need=1
	[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] && _need=1
	[ "$_need" = "1" ] || return 0
	QSC_PS_DESC_FORCE_STATIC=1
	QSC_PS_DESC_POLICY=static
	_viewer_door=0
	if type qsc_manager_viewer_xp_edge_pending >/dev/null 2>&1 &&
		qsc_manager_viewer_xp_edge_pending; then
		_viewer_door=1
	fi
	if [ "$_viewer_door" != "1" ]; then
		type qsc_desc_viewing_clear >/dev/null 2>&1 && qsc_desc_viewing_clear
	fi
	type qsc_stop_description_worker >/dev/null 2>&1 &&
		qsc_stop_description_worker
	QSC_PS_SCREEN_DUMPSYS=0
	return 0
}

# lean 醒来是否需要跑简介管家（有边沿/观看/需启停或停掉遗留 worker）
qsc_service_desc_work_needed() {
	# 遗留 worker 仍在跑：必须 sync 去停掉（含 DeepPark）
	_desc_pid="$(cat "$DATADIR/description_worker.pid" 2>/dev/null | tr -d ' \r\n')"
	case "$_desc_pid" in
		""|*[!0-9]*) ;;
		*)
			if kill -0 "$_desc_pid" 2>/dev/null; then
				return 0
			fi
			;;
	esac
	# 管理器门：深度驻停中也允许消费 viewer enter/leave
	if type qsc_manager_viewer_xp_edge_pending >/dev/null 2>&1 &&
		qsc_manager_viewer_xp_edge_pending; then
		return 0
	fi
	if type qsc_desc_viewing_active >/dev/null 2>&1 &&
		qsc_desc_viewing_active; then
		return 0
	fi
	# 深度驻停 / 强制静态：无管理器边沿则不跑简介
	case "${QSC_PS_TIER:-}" in
		deep_park) return 1 ;;
	esac
	case "${QSC_PS_MODE:-}" in
		deep|screen_off) return 1 ;;
	esac
	[ "${QSC_PS_DESC_POLICY:-}" = "static" ] && return 1
	[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] && return 1
	# 有 XP：仅 pending/观看/遗留 worker
	if type qsc_fg_xp_ready >/dev/null 2>&1 && qsc_fg_xp_ready; then
		return 1
	fi
	# 无 XP：需要拉起或停掉降级 worker 时才跑
	if type qsc_description_enabled >/dev/null 2>&1 &&
		! qsc_description_enabled; then
		return 1
	fi
	if type qsc_ps_desc_worker_wanted >/dev/null 2>&1 &&
		qsc_ps_desc_worker_wanted; then
		return 0
	fi
	return 1
}

qsc_service_desc_ondemand_sync() {
	local _rising=0 _viewing=0 _xp=0 _rc _was_viewing=0
	type qsc_ps_policy_refresh >/dev/null 2>&1 && qsc_ps_policy_refresh

	if type qsc_fg_xp_ready >/dev/null 2>&1 && qsc_fg_xp_ready; then
		_xp=1
	fi

	if type qsc_desc_viewing_active >/dev/null 2>&1 &&
		qsc_desc_viewing_active; then
		_was_viewing=1
	fi

	# XP enter/leave 待消费：主服务先吃边沿
	_had_edge=0
	if type qsc_manager_viewer_xp_edge_pending >/dev/null 2>&1 &&
		qsc_manager_viewer_xp_edge_pending; then
		_had_edge=1
		QSC_PS_SCREEN_CACHE_AT=0
		type qsc_ps_now >/dev/null 2>&1 && qsc_ps_now
		if type qsc_manager_viewer_consume_xp_edge >/dev/null 2>&1; then
			qsc_manager_viewer_consume_xp_edge || true
			[ "${QSC_MANAGER_VIEWER_RISING:-0}" = "1" ] && _rising=1
		fi
	fi

	if type qsc_desc_viewing_active >/dev/null 2>&1 &&
		qsc_desc_viewing_active; then
		_viewing=1
	fi
	# 刚消费到边沿且仍在看：强制写简介（含补发 enter，避免指纹卡住）
	if [ "$_had_edge" = "1" ] && [ "$_viewing" = "1" ]; then
		_rising=1
	fi

	# 息屏清观看：XP 报 screen=off，或未开辅助时用 Magisk 息屏探测
	if [ "$_viewing" = "1" ]; then
		_clear_view=0
		if [ -f /data/system/qsc_xp_screen ]; then
			_mt="$(stat -c %Y /data/system/qsc_xp_screen 2>/dev/null || echo 0)"
			_nows="$(date +%s 2>/dev/null || echo 0)"
			_st="$(awk -F'\t' 'NF{print $NF; exit}' /data/system/qsc_xp_screen 2>/dev/null | tr -d ' \r\n')"
			if [ "$_st" = "off" ] &&
				[ "$_mt" -gt 0 ] 2>/dev/null &&
				[ "$((_nows - _mt))" -ge 0 ] 2>/dev/null &&
				[ "$((_nows - _mt))" -le 8 ] 2>/dev/null; then
				_clear_view=1
			fi
		fi
		if [ "$_clear_view" != "1" ] &&
			{ [ "$_xp" != "1" ] || [ ! -f /data/system/qsc_xp_want_screen ]; } &&
			type qsc_ps_screen_is_off >/dev/null 2>&1 &&
			qsc_ps_screen_is_off; then
			_clear_view=1
		fi
		if [ "$_clear_view" = "1" ]; then
			type qsc_desc_viewing_clear >/dev/null 2>&1 && qsc_desc_viewing_clear
			_viewing=0
			_rising=0
		fi
	fi

	if [ "$_xp" = "1" ]; then
		# 有 XP：绝不跑第二进程（含遗留 worker）
		type qsc_stop_description_worker >/dev/null 2>&1 &&
			qsc_stop_description_worker
		# 刚离开：恢复静态简介，避免列表卡在旧电量
		if [ "$_was_viewing" = "1" ] && [ "$_viewing" != "1" ]; then
			type qsc_description_restore_static >/dev/null 2>&1 &&
				qsc_description_restore_static
		fi
		if [ "$_viewing" = "1" ] &&
			type qsc_ps_refresh_desc >/dev/null 2>&1; then
			type qsc_ps_now >/dev/null 2>&1 && qsc_ps_now
			if [ "$_rising" = "1" ]; then
				QSC_PS_DESC_FORCE=1
				QSC_PS_DESC_MIN_GAP=15
				QSC_PS_DESC_SIG=""
				QSC_PS_DESC_STATE_SIG=""
				QSC_PS_DESC_TS=0
			else
				QSC_PS_DESC_MIN_GAP=45
			fi
			qsc_ps_refresh_desc "${QSC_PS_NOW:-0}"
			_rc="$?"
			QSC_PS_DESC_FORCE=0
			if [ "$_rising" = "1" ] && [ "$_rc" -eq 0 ] 2>/dev/null; then
				type qsc_dbg >/dev/null 2>&1 &&
					qsc_dbg "desc refreshed after manager enter"
			elif [ "$_rising" = "1" ]; then
				type qsc_dbg >/dev/null 2>&1 &&
					qsc_dbg "desc refresh failed rc=${_rc}"
			fi
		fi
		return 0
	fi

	# 无 XP：dumpsys 降级 worker
	_desc_want=0
	if type qsc_ps_desc_worker_wanted >/dev/null 2>&1; then
		qsc_ps_desc_worker_wanted && _desc_want=1
	fi
	if [ "$_desc_want" = "1" ]; then
		type qsc_start_description_worker >/dev/null 2>&1 &&
			qsc_start_description_worker
	else
		type qsc_stop_description_worker >/dev/null 2>&1 &&
			qsc_stop_description_worker
		if [ "$_was_viewing" = "1" ] && [ "$_viewing" != "1" ]; then
			type qsc_description_restore_static >/dev/null 2>&1 &&
				qsc_description_restore_static
		fi
	fi
}

qsc_service_unplug_housekeep() {
	local do_flush="${1:-0}"
	qsc_ps_now
	_now="$QSC_PS_NOW"
	qsc_service_heartbeat
	if type qsc_ps_plugged >/dev/null 2>&1 && ! qsc_ps_plugged; then
		# lean 路径可能跳过 qsc_switch：在此补记拔线边沿，避免 charge_events 漏 UNPLUG
		if [ -f "$DATADIR/power_on" ] || [ -f "$DATADIR/.plug_seen" ]; then
			type qsc_note_unplug_edge >/dev/null 2>&1 &&
				qsc_note_unplug_edge "充电器拔出"
		fi
		# 边沿已记过但仍卡停充节点 / power_switch：确认线已拔后再还原
		# （内部会查 unplug_restore + qsc_charger_really_gone，避免停充假拔线误清）
		if type qsc_unplug_restore_after_edge >/dev/null 2>&1; then
			if [ -f "$DATADIR/power_switch" ] ||
				{ type qsc_sticky_stop_nodes_present >/dev/null 2>&1 &&
					qsc_sticky_stop_nodes_present; }; then
				qsc_unplug_restore_after_edge >/dev/null 2>&1 || true
			fi
		fi
	fi
	if type qsc_xp_sync_fg_policy >/dev/null 2>&1; then
		_xp_plugged=0
		type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged && _xp_plugged=1
		_xp_prev="$(cat "$DATADIR/.xp_fg_plugged" 2>/dev/null | tr -d ' \r\n')"
		if [ "$_xp_plugged" != "$_xp_prev" ]; then
			printf '%s\n' "$_xp_plugged" >"$DATADIR/.xp_fg_plugged" 2>/dev/null
			qsc_xp_sync_fg_policy >/dev/null 2>&1 || true
		fi
	fi
	if type qsc_description_enabled >/dev/null 2>&1; then
		qsc_service_desc_ondemand_sync
	fi
	# 无人看：仅尝试状态突变简介（refresh 内部会跳过纯电量抖动）；观看中已由 ondemand 刷过
	if type qsc_ps_refresh_desc >/dev/null 2>&1; then
		if ! type qsc_desc_viewing_active >/dev/null 2>&1 ||
			! qsc_desc_viewing_active; then
			# DeepPark / 强制静态：不碰电量快照，避免无意义 sysfs
			if type qsc_ps_desc_suppressed >/dev/null 2>&1 &&
				qsc_ps_desc_suppressed; then
				:
			else
				qsc_ps_refresh_desc "$_now"
			fi
		fi
	fi
	if [ "$do_flush" = "1" ] &&
		type qsc_history_flush_pending >/dev/null 2>&1; then
		qsc_history_flush_pending
	fi
	# 低电防护：两阈值均关时函数内立刻 return
	type qsc_low_batt_guard >/dev/null 2>&1 && qsc_low_batt_guard
}

qsc_service_loop_once() {
	QSC_SERVICE_LOOP_COUNT=$((QSC_SERVICE_LOOP_COUNT + 1))
	qsc_hot_finalize_maybe
	# 省电快路径：未插电且未维持停充时，本轮只读几个 online 节点就睡，
	# 不 fork qsc_switch.sh（那会重新解析约 90KB 脚本并触发多次写盘）。
	if type qsc_ps_load_conf >/dev/null 2>&1; then
		# 智能插座：先采样 VBUS/MCA 通断边沿（可打断 lean / maintain）
		_adapter_edge=0
		if type qsc_ps_handle_adapter_power_edges >/dev/null 2>&1 &&
			qsc_ps_handle_adapter_power_edges; then
			_adapter_edge=1
			QSC_SERVICE_LEAN_IDLE=0
			rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
			qsc_runtime_trace "H1" "adapter_power_edge" "$QSC_SERVICE_LOOP_COUNT"
		fi
		# —— 未插电 lean 再入：几乎只 wait（异常出口见 service_loop_lean.sh）——
		if [ "${QSC_SERVICE_LEAN_IDLE:-0}" = "1" ] &&
			type qsc_service_lean_idle_should_break >/dev/null 2>&1 &&
			qsc_service_lean_idle_should_break; then
			QSC_SERVICE_LEAN_IDLE=0
			qsc_runtime_trace "H1" "lean_break_restore" "$QSC_SERVICE_LOOP_COUNT"
		fi
		if type qsc_service_lean_idle_step >/dev/null 2>&1 &&
			qsc_service_lean_idle_step; then
			return 0
		fi

		qsc_ps_load_conf
		qsc_ps_now
		_now="$QSC_PS_NOW"
		# region agent log
		qsc_runtime_trace "H1" "loop_enter" "$QSC_SERVICE_LOOP_COUNT:$_now"
		# endregion
		# —— 插电停充 lean 维持（Rust maintain-stable）——
		if type qsc_service_lean_maintain_step >/dev/null 2>&1 &&
			qsc_service_lean_maintain_step; then
			return 0
		fi
		qsc_service_unplug_housekeep 0
		# region agent log
		qsc_runtime_trace "H1" "after_description" "$QSC_SERVICE_LOOP_COUNT"
		# endregion
		# 拔电后立即落盘未满批次的充电采样（仅从插电/满轮退出 lean 时）
		# region agent log
		qsc_runtime_trace "H5" "flush_check" "$QSC_SERVICE_LOOP_COUNT"
		# endregion
		if ! qsc_ps_plugged && type qsc_history_flush_pending >/dev/null 2>&1; then
			# region agent log
			qsc_runtime_trace "H5" "flush_enter" "$QSC_SERVICE_LOOP_COUNT"
			# endregion
			qsc_history_flush_pending
			# region agent log
			_flush_rc="$?"
			qsc_runtime_trace "H5" "flush_exit" "$_flush_rc"
			# endregion
		fi
		# region agent log
		qsc_ps_can_skip_round "$_now"
		_skip_rc="$?"
		qsc_runtime_trace "H1" "skip_result" "$_skip_rc"
		# endregion
		if [ "$_skip_rc" -eq 0 ]; then
			QSC_SERVICE_SKIP_ROUNDS=$((${QSC_SERVICE_SKIP_ROUNDS:-0} + 1))
			QSC_SERVICE_LEAN_IDLE=1
			type qsc_ps_near_release >/dev/null 2>&1 && qsc_ps_near_release
			# 未插电不再发供电状态通知（无充电态可报）
			if type qsc_ps_idle_secs >/dev/null 2>&1; then
				qsc_ps_idle_secs
			else
				QSC_PS_IDLE_EFF="${QSC_PS_IDLE:-30}"
			fi
			qsc_ps_wait "$QSC_PS_IDLE_EFF"
			# region agent log
			_wait_rc="$?"
			qsc_runtime_trace "H1" "wait_exit" "$_wait_rc"
			# endregion
			QSC_PS_SCREEN_CACHE_AT=0
			type qsc_ps_now >/dev/null 2>&1 && qsc_ps_now
			if type qsc_service_desc_work_needed >/dev/null 2>&1 &&
				qsc_service_desc_work_needed &&
				type qsc_service_desc_ondemand_sync >/dev/null 2>&1; then
				qsc_service_desc_ondemand_sync
			fi
			return 0
		fi
		QSC_SERVICE_LEAN_IDLE=0
		[ "$_now" -gt 0 ] 2>/dev/null && QSC_PS_LAST_FULL="$_now"
		# 满轮会自己改简介，快路径的缓存指纹随之失效
		QSC_PS_DESC_SIG=""
		QSC_PS_DESC_STATE_SIG=""
	fi

	QSC_SERVICE_LEAN_IDLE=0
	QSC_SERVICE_FULL_ROUNDS=$((QSC_SERVICE_FULL_ROUNDS + 1))
	# 停充决策属于可恢复的单轮任务，不能让某个 sysfs/系统服务调用把
	# 主循环永久占住；超时后下一轮会继续刷新简介和重新评估。
	# region agent log
	qsc_runtime_trace "H6" "switch_enter" "$QSC_SERVICE_FULL_ROUNDS"
	# endregion
	# 满轮前清稳态标记：本轮 switch 后再由 qscd wait 重新判定
	rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
	if type qsc_ps_native_exec >/dev/null 2>&1; then
		qsc_ps_native_exec 45 "$BINDIR/qsc_switch.sh" > /dev/null 2>&1
	else
		"$BINDIR/qsc_switch.sh" > /dev/null 2>&1
	fi
	# region agent log
	_switch_rc="$?"
	qsc_runtime_trace "H6" "switch_exit" "$_switch_rc"
	# endregion
	# qsc_switch 期间电量/供电状态可能已经变化；等待前再刷新一次，
	# 避免 module.prop 在下一次 qscd 唤醒前继续显示旧快照。
	if type qsc_ps_load_conf >/dev/null 2>&1 && type qsc_ps_refresh_desc >/dev/null 2>&1; then
		qsc_ps_load_conf
		qsc_ps_now
		qsc_ps_refresh_desc "${QSC_PS_NOW:-0}"
		# region agent log
		qsc_runtime_trace "H8" "post_switch_description" "$?"
		# endregion
	fi
	_sleep="$(cat "$DATADIR/loop_sleep" 2>/dev/null | tr -d ' \r\n')"
	case "$_sleep" in
		""|*[!0-9]*) _sleep=3 ;;
	esac
	[ "$_sleep" -ge 2 ] 2>/dev/null || _sleep=3
	[ "$_sleep" -le 300 ] 2>/dev/null || _sleep=300
	# 近阈值阶梯：收紧间隔，并保证息屏休眠中也按时醒来
	if type qsc_ps_near_plan >/dev/null 2>&1 && qsc_ps_near_plan "$_sleep"; then
		_sleep="$QSC_PS_NEAR_EFF"
	fi
	QSC_PS_WAIT_FALLBACK="$_sleep"
	# region agent log
	qsc_runtime_trace "H1" "wait_enter" "$_sleep"
	# endregion
	qsc_ps_wait "$_sleep"
	# region agent log
	_wait_rc="$?"
	qsc_runtime_trace "H1" "wait_exit" "$_wait_rc"
	# endregion
	type qsc_ps_near_after_wait >/dev/null 2>&1 && qsc_ps_near_after_wait
}
