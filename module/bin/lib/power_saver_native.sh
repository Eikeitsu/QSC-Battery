#!/system/bin/sh
# 省电：qscd / native wait（由 power_saver_idle.sh 加载）

qsc_ps_native_ready() {
	local now
	[ "${QSC_PS_NATIVE:-1}" = "1" ] || return 1
	[ -x "$BINDIR/qscd" ] || return 1
	if [ "$QSC_PS_WAIT_HELPER_OK" != "1" ]; then
		now="${QSC_PS_NOW:-0}"
		case "$now" in ""|*[!0-9]*) now=0 ;; esac
		[ "$now" -gt 0 ] || qsc_ps_now
		[ "${QSC_PS_NOW:-0}" -ge "${QSC_PS_WAIT_NEXT_RETRY:-0}" ] 2>/dev/null || return 1
	fi
	return 0
}

# 未插电该睡多久，结果写入 QSC_PS_IDLE_EFF。
# 有守护时可以睡得更久：插电由 uevent 立刻叫醒，等待间隔不再决定响应速度，
# 而它恰好是待机功耗的主要旋钮。没有守护则必须沿用 loop_interval_idle_sec，
# 否则插上充电器要等满一个间隔才被发现。
qsc_ps_idle_secs() {
	QSC_PS_IDLE_EFF="${QSC_PS_IDLE:-30}"
	QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
	# Doze active / 广播等边沿：立刻短醒复评（无 XP 不会置位）
	if [ "${QSC_PS_XP_FORCE_EVAL:-0}" = "1" ] ||
		{ type qsc_ps_xp_doze_active_fresh >/dev/null 2>&1 &&
			qsc_ps_xp_doze_active_fresh; }; then
		QSC_PS_IDLE_EFF=5
		QSC_PS_WAIT_FALLBACK=5
		QSC_PS_XP_FORCE_EVAL=0
		return 0
	fi
	# 正在看管理器：主服务短睡自己刷简介（有 XP 时无 worker）
	if type qsc_desc_viewing_active >/dev/null 2>&1 &&
		qsc_desc_viewing_active; then
		if type qsc_ps_screen_is_off >/dev/null 2>&1 &&
			qsc_ps_screen_is_off; then
			type qsc_desc_viewing_clear >/dev/null 2>&1 &&
				qsc_desc_viewing_clear
		else
			if type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged; then
				QSC_PS_IDLE_EFF=45
			else
				QSC_PS_IDLE_EFF=60
			fi
			QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
			return 0
		fi
	fi
	qsc_ps_native_ready || {
		type qsc_ps_policy_refresh >/dev/null 2>&1 && qsc_ps_policy_refresh
		type qsc_ps_xp_doze_stretch >/dev/null 2>&1 && qsc_ps_xp_doze_stretch
		# 无可用 qscd 时禁止沿用小时级 DeepPark：否则盲睡期间插电要等到超时才被发现
		# （K90U：XP 有时不写 wake plug，只能靠轮询 online）。
		case "${QSC_PS_IDLE_EFF:-}" in
			""|*[!0-9]*) QSC_PS_IDLE_EFF=90 ;;
			*)
				[ "$QSC_PS_IDLE_EFF" -gt 180 ] 2>/dev/null &&
					QSC_PS_IDLE_EFF=180
				;;
		esac
		QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
		return 0
	}
	[ "${QSC_PS_IDLE_NATIVE:-0}" -gt "$QSC_PS_IDLE_EFF" ] 2>/dev/null \
		&& QSC_PS_IDLE_EFF="$QSC_PS_IDLE_NATIVE"
	# 档位 / 息屏 / 夜间 DeepPark 可再放大（仅未插电）
	type qsc_ps_policy_refresh >/dev/null 2>&1 && qsc_ps_policy_refresh
	# XP Doze idle：在策略之上再拉长（无 XP / 非 idle 则原样）
	type qsc_ps_xp_doze_stretch >/dev/null 2>&1 && qsc_ps_xp_doze_stretch
	QSC_PS_WAIT_FALLBACK="$QSC_PS_IDLE_EFF"
	return 0
}

# 守护是否支持 watch（带阈值的等待）。每个进程只问一次；
# C 版不认 features 子命令会退出 2，即视为不支持，自动沿用 wait-event。
# 守护支持哪些扩展子命令。C 版不认 features（退出 2），输出为空即视为
# 无扩展能力，一切自动沿用老路径。
# 结论缓存到 data/qscd_features：qsc_switch.sh 是另一个进程，让它也能只读文件
# 而不必再 fork 一次二进制（换二进制或重启服务时清掉重新问）。
QSC_NATIVE_FEATURES=""

qsc_native_has() {
	local want="$1"
	if [ -z "$QSC_NATIVE_FEATURES" ]; then
		QSC_NATIVE_FEATURES="$(cat "$DATADIR/qscd_features" 2>/dev/null | tr -d '\r\n')"
	fi
	if [ -z "$QSC_NATIVE_FEATURES" ]; then
		[ -x "$BINDIR/qscd" ] || return 1
		QSC_NATIVE_FEATURES="$("$BINDIR/qscd" features 2>/dev/null | tr -d '\r\n')"
		# 用 "-" 占位，免得每轮都去 fork 一次问同一个答案
		[ -n "$QSC_NATIVE_FEATURES" ] || QSC_NATIVE_FEATURES="-"
		echo "$QSC_NATIVE_FEATURES" >"$DATADIR/qscd_features" 2>/dev/null
	fi
	case " $QSC_NATIVE_FEATURES " in
		*" $want "*) return 0 ;;
	esac
	return 1
}

qsc_ps_watch_supported() {
	qsc_native_has watch
}

qsc_ps_native_exec() {
	local secs="$1" limit marker rc pid killer
	shift
	case "$secs" in ""|*[!0-9]*) secs=30 ;; esac
	# 只兜真挂死：深睡唤醒后 qscd 超时收尾读节点可能慢数秒，余量过小会把
	# 正常超时误杀成 rc=124，并误报「事件等待器不可用」
	limit=$((secs + 60))
	marker="$DATADIR/.qsc_exec_done.$$"
	rm -f "$marker" 2>/dev/null
	# 子进程跑 qscd（可阻塞数十～数百秒）。禁止用 sleep 1 轮询：那会把
	# 「事件等待省电」打回成约 1Hz 的 shell 唤醒，待机比纯 sleep 还费电。
	# 主路径 wait 子进程；旁路 sleep+kill 仅作挂死兜底，平时不醒来。
	(
		"$@"
		rc="$?"
		printf '%s\n' "$rc" >"$marker" 2>/dev/null
		exit "$rc"
	) &
	pid=$!
	(
		sleep "$limit"
		if [ ! -f "$marker" ]; then
			kill -9 "$pid" 2>/dev/null
		fi
	) &
	killer=$!
	wait "$pid" 2>/dev/null
	rc="$?"
	kill "$killer" 2>/dev/null
	wait "$killer" 2>/dev/null || true
	if [ -f "$marker" ]; then
		rc="$(cat "$marker" 2>/dev/null | tr -d ' \r\n')"
		rm -f "$marker" 2>/dev/null
		case "$rc" in ""|*[!0-9]*) rc=124 ;; esac
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H3" "native_launcher" "wait:$rc"
		# endregion
		return "$rc"
	fi
	rm -f "$marker" 2>/dev/null
	# region agent log
	type qsc_runtime_trace >/dev/null 2>&1 &&
		qsc_runtime_trace "H3" "native_launcher" "wait:124"
	# endregion
	return 124
}

# 交给守护等待。支持 watch 时把阈值一起交下去：充电中「离阈值还远」的
# uevent 由它自己吞掉，不再每轮叫醒 shell；插拔与跨阈值仍立即返回。
# 未插电 / 停充维持：只关心插拔（哨兵 --temp-stop 999），不把电流温度噪声当事件。
qsc_ps_native_wait() {
	local secs="$1" floor="$2" rc error_file wake_args=""
	error_file="$DATADIR/qscd_wait_error.$$"
	# Rust wake-file：只消费 SleepPlan 的 WAKE_MASK（无 plan 时兜底：plug + 条件 viewer）
	if type qsc_native_has >/dev/null 2>&1 && qsc_native_has wake-file &&
		[ -d /data/system ]; then
		_mask="${QSC_PS_WAKE_MASK:-}"
		if [ -z "$_mask" ]; then
			_mask=plug
			case "${QSC_PS_MODE:-}" in
				deep|screen_off) ;;
				*)
					[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] ||
						_mask="plug,viewer,screen,doze"
					;;
			esac
			if type qsc_description_enabled >/dev/null 2>&1 &&
				qsc_description_enabled &&
				[ "${QSC_PS_PROFILE:-balanced}" != "aggressive" ]; then
				case ",$_mask," in
					*,viewer,*) ;;
					*) _mask="$_mask,viewer" ;;
				esac
			fi
		fi
		QSC_PS_WAKE_MASK="$_mask"
		_wm_has() {
			case ",${QSC_PS_WAKE_MASK:-}," in *",$1,"*) return 0 ;; esac
			return 1
		}
		if _wm_has plug; then
			type qsc_xp_ensure_bus >/dev/null 2>&1 &&
				qsc_xp_ensure_bus /data/system/qsc_xp_plug || true
			wake_args="--wake-file /data/system/qsc_xp_plug"
		fi
		if _wm_has viewer; then
			type qsc_xp_ensure_bus >/dev/null 2>&1 &&
				qsc_xp_ensure_bus /data/system/qsc_xp_viewer || true
			wake_args="$wake_args --wake-file /data/system/qsc_xp_viewer"
		fi
		if _wm_has screen; then
			type qsc_xp_ensure_bus >/dev/null 2>&1 &&
				qsc_xp_ensure_bus /data/system/qsc_xp_screen || true
			wake_args="$wake_args --wake-file /data/system/qsc_xp_screen"
		fi
		if _wm_has doze; then
			type qsc_xp_ensure_bus >/dev/null 2>&1 &&
				qsc_xp_ensure_bus /data/system/qsc_xp_doze || true
			wake_args="$wake_args --wake-file /data/system/qsc_xp_doze"
		fi
		# 广播 / 前台边沿：非深度驻停且用户开了策略时挂
		case "${QSC_PS_TIER:-}" in
			deep_park) ;;
			*)
				if [ -f /data/system/qsc_xp_want_bcast ]; then
					type qsc_xp_ensure_bus >/dev/null 2>&1 &&
						qsc_xp_ensure_bus /data/system/qsc_xp_bcast || true
					wake_args="$wake_args --wake-file /data/system/qsc_xp_bcast"
				fi
				if [ -f /data/system/qsc_xp_fg_policy ] &&
					{ grep -q '^game=1' /data/system/qsc_xp_fg_policy 2>/dev/null ||
						grep -q '^app_stop=1' /data/system/qsc_xp_fg_policy 2>/dev/null; }; then
					type qsc_xp_ensure_bus >/dev/null 2>&1 &&
						qsc_xp_ensure_bus /data/system/qsc_xp_fg_edge || true
					wake_args="$wake_args --wake-file /data/system/qsc_xp_fg_edge"
				fi
				;;
		esac
	fi
	qsc_dbg "qscd wait 进入 secs=$secs floor=$floor watch=$([ -x "$BINDIR/qscd" ] && qsc_ps_watch_supported && echo 1 || echo 0) switch=$([ -f "$DATADIR/power_switch" ] && echo 1 || echo 0) alarm=${QSC_PS_NEAR_ALARM:-0}"
	# 近阈值闹钟（qsc_ps_near_plan 置位且守护支持时）：休眠中到点叫醒并交接短锁
	_near_args=""
	[ "${QSC_PS_NEAR_ALARM:-0}" = "1" ] &&
		_near_args="--alarm --hold-ms ${QSC_NEAR_HANDOFF_MS:-5000}"
	if qsc_ps_watch_supported; then
		QSC_PS_NATIVE_MODE=watch
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H3" "native_wait_enter" "$QSC_PS_NATIVE_MODE:$secs:$floor"
		# endregion
		if [ ! -f "$DATADIR/power_switch" ] && qsc_ps_plugged; then
			# shellcheck disable=SC2086
			qsc_ps_native_exec "$secs" "$BINDIR/qscd" watch --max "$secs" --floor "$floor" \
				--stop "${QSC_PS_STOP:-101}" --near "${QSC_PS_NEAR:-3}" \
				--temp-stop "${QSC_PS_TEMP_STOP:-999}" $_near_args $wake_args > /dev/null 2>"$error_file"
			rc="$?"
		elif [ -f "$DATADIR/power_switch" ] && qsc_ps_plugged &&
			type qsc_native_has >/dev/null 2>&1 && qsc_native_has maintain-stable; then
			# Rust：插电停充维持 — 稳态噪声不叫醒；超时写 .qscd_maintain_stable
			# 未插电即使有 power_switch（拔线迟滞）也不走 maintain
			# C 版无此 feature，走下方仅 temp-stop 999 / wait-event
			_resume_args=""
			if qsc_native_has maintain-resume && qsc_ps_resume_points; then
				[ -n "$QSC_PS_RESUME" ] && _resume_args="--resume $QSC_PS_RESUME"
				if [ -n "$QSC_PS_RESUME_TEMP" ] && qsc_native_has maintain-resume-temp; then
					_resume_args="$_resume_args --resume-temp $QSC_PS_RESUME_TEMP"
				fi
			fi
			# 巡检拉长后，亮灭屏边沿要及时通知 qscd；它不会强制满轮（见 qscd screen_only）
			if qsc_native_has maintain-resume && qsc_native_has wake-file && [ -d /data/system ]; then
				case " $wake_args " in
					*qsc_xp_screen*) ;;
					*)
						type qsc_xp_ensure_bus >/dev/null 2>&1 &&
							qsc_xp_ensure_bus /data/system/qsc_xp_screen || true
						wake_args="$wake_args --wake-file /data/system/qsc_xp_screen"
						;;
				esac
			fi
			# shellcheck disable=SC2086
			qsc_ps_native_exec "$secs" "$BINDIR/qscd" watch --max "$secs" --floor "$floor" \
				--temp-stop 999 --maintain \
				--marker "$DATADIR/power_switch" \
				--active-switch "$DATADIR/active_switch" \
				--datadir "$DATADIR" \
				$_resume_args $_near_args $wake_args > /dev/null 2>"$error_file"
			rc="$?"
		else
			# 未插电 DeepPark：
			# - 有 XP：一次长等（uevent + qsc_xp_plug wake-file），醒后查一次插电
			# - 无 XP：分段≤300s + 段间查插电（避免盲睡 3600s）
			# 插电灵敏度靠 XP/MCA 事实总线，不靠把 DeepPark 拆成勤轮询。
			_xp_edge=0
			type qsc_ps_xp_event_ok >/dev/null 2>&1 && qsc_ps_xp_event_ok && _xp_edge=1
			_park_seg=$secs
			_do_park_seg=0
			case "${QSC_PS_TIER:-}" in
				deep_park) _do_park_seg=1 ;;
			esac
			case "${QSC_PS_MODE:-}" in
				deep|screen_off) _do_park_seg=1 ;;
			esac
			[ "${QSC_PS_PARK_ACTIVE:-0}" = "1" ] && _do_park_seg=1
			# 仅无 XP 时强制短段；有 XP 保持一次长等以利 Doze
			if [ "$_do_park_seg" = "1" ] && [ "$_xp_edge" != "1" ]; then
				[ "$_park_seg" -gt 300 ] 2>/dev/null && _park_seg=300
			else
				_do_park_seg=0
			fi
			# 拔线保留停充：跌破恢复点叫醒一次，满轮提前解除停充（旧二进制忽略该参数）
			_idle_resume=""
			if [ -f "$DATADIR/power_switch" ] && qsc_ps_resume_points &&
				[ -n "$QSC_PS_RESUME" ]; then
				_idle_resume="--resume $QSC_PS_RESUME"
			fi
			_park_left=$secs
			rc=124
			_ran=0
			# 至少跑一轮：secs=0（自测瞬时 wait）也必须调到 qscd
			while [ "$_ran" = "0" ] || [ "$_park_left" -gt 0 ] 2>/dev/null; do
				_this=$_park_seg
				if [ "$_park_left" -le 0 ] 2>/dev/null; then
					_this=0
				elif [ "$_park_left" -lt "$_this" ] 2>/dev/null; then
					_this=$_park_left
				fi
				# shellcheck disable=SC2086
				qsc_ps_native_exec "$_this" "$BINDIR/qscd" watch --max "$_this" --floor "$floor" \
					--stop "${QSC_PS_STOP:-80}" --near "${QSC_PS_NEAR:-3}" \
					--temp-stop 999 $_idle_resume $wake_args > /dev/null 2>"$error_file"
				rc="$?"
				_ran=1
				qsc_ps_native_parse_stderr "$error_file"
				# 醒后轻量确认：已插电则当成功（事件漏报时的最后一米）
				if type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged; then
					rc=0
					[ -n "${QSC_PS_NATIVE_WAKE:-}" ] || QSC_PS_NATIVE_WAKE=plug_poll
					break
				fi
				[ "$rc" -eq 0 ] 2>/dev/null && break
				[ "$_park_left" -le 0 ] 2>/dev/null && break
				_park_left=$((_park_left - _this))
				# 无 XP 分段超时才继续；挂死/非 124 交给上层
				[ "$_do_park_seg" = "1" ] || break
				[ "$rc" -eq 124 ] 2>/dev/null || break
				[ "$_park_left" -gt 0 ] 2>/dev/null || break
			done
		fi
	else
		# C 版只有 wait-event（无法过滤）。未插电：fallback
		# （有 XP 靠边沿；无 XP 驻停时分段查插电）
		if ! qsc_ps_plugged; then
			QSC_PS_NATIVE_MODE=sleep-idle
			QSC_PS_NATIVE_ERROR=idle_no_watch
			# region agent log
			type qsc_runtime_trace >/dev/null 2>&1 &&
				qsc_runtime_trace "H3" "native_wait_enter" "$QSC_PS_NATIVE_MODE:$secs:$floor"
			# endregion
			qsc_ps_fallback_sleep "$secs"
			rc=0
			rm -f "$error_file" 2>/dev/null
			# region agent log
			type qsc_runtime_trace >/dev/null 2>&1 &&
				qsc_runtime_trace "H3" "native_wait_exit" "$QSC_PS_NATIVE_MODE:$rc"
			# endregion
			return 0
		fi
		QSC_PS_NATIVE_MODE=wait-event
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H3" "native_wait_enter" "$QSC_PS_NATIVE_MODE:$secs:$floor"
		# endregion
		qsc_ps_native_exec "$secs" "$BINDIR/qscd" wait-event "$secs" "$floor" \
			> /dev/null 2>"$error_file"
		rc="$?"
	fi
	# region agent log
	type qsc_runtime_trace >/dev/null 2>&1 &&
		qsc_runtime_trace "H3" "native_wait_exit" "$QSC_PS_NATIVE_MODE:$rc"
	# endregion
	if [ "$rc" -eq 124 ]; then
		QSC_PS_NATIVE_ERROR=timeout
	else
		qsc_ps_native_parse_stderr "$error_file"
	fi
	# rc=0 且仅有 wake=（无 reason=，如 maintain_stable）时标 ok，勿误标 wait_failed
	if [ -z "$QSC_PS_NATIVE_ERROR" ]; then
		if [ "$rc" -eq 0 ]; then
			QSC_PS_NATIVE_ERROR=ok
		else
			QSC_PS_NATIVE_ERROR=wait_failed
		fi
	fi
	qsc_dbg "qscd wait 结束 mode=${QSC_PS_NATIVE_MODE:-?} rc=$rc err=${QSC_PS_NATIVE_ERROR:-?} secs=$secs floor=$floor"
	rm -f "$error_file" 2>/dev/null
	# region agent log
	type qsc_runtime_trace >/dev/null 2>&1 &&
		qsc_runtime_trace "H3" "native_wait_reason" "$QSC_PS_NATIVE_MODE:$rc:$QSC_PS_NATIVE_ERROR:${QSC_PS_NATIVE_WAKE:-}"
	# endregion
	if [ "$rc" -eq 0 ]; then
		qsc_ps_log_native_wake
		return 0
	fi
	return "$rc"
}

qsc_ps_mark_native_failure() {
	local rc="$1" now="${QSC_PS_NOW:-0}" reason="${QSC_PS_NATIVE_ERROR:-wait_failed}" wall
	# qscd 失效后稳态标记不再可信（它不会再被改写）：清掉，下一轮退出 lean 走满轮
	rm -f "$DATADIR/.qscd_maintain_stable" 2>/dev/null
	wall="$(date +%F_%T 2>/dev/null)"
	case "$now" in ""|*[!0-9]*) now=0 ;; esac
	case "$reason" in ""|*[!a-zA-Z0-9_-]*) reason=wait_failed ;;
	esac
	printf 'reason=%s\nmode=%s\nrc=%s\nat=%s\ntime=%s\n' \
		"$reason" "${QSC_PS_NATIVE_MODE:-unknown}" "$rc" "$now" "$wall" \
		>"$DATADIR/qscd_unusable.tmp" 2>/dev/null &&
		mv -f "$DATADIR/qscd_unusable.tmp" "$DATADIR/qscd_unusable" 2>/dev/null
	# 武装 XP 边沿唤醒（system_server 写 /data/system/qsc_xp_wake）；软关闭则跳过
	if [ -f /data/system/qsc_xp_off ]; then
		type qsc_xp_file_log >/dev/null 2>&1 &&
			qsc_xp_file_log WARN "magisk: xp soft-off, skip arm (qscd unusable reason=$reason)"
		return 0
	fi
	touch /data/system/qsc_xp_arm 2>/dev/null || true
	type qsc_xp_file_log >/dev/null 2>&1 &&
		qsc_xp_file_log WARN "ok magisk: xp armed (qscd unusable reason=$reason)"
}
