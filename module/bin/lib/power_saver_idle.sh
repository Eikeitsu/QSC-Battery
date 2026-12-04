#!/system/bin/sh
# power_saver: idle / native wait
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
	limit=$((secs + 5))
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
	qsc_dbg "qscd wait 进入 secs=$secs floor=$floor watch=$([ -x "$BINDIR/qscd" ] && qsc_ps_watch_supported && echo 1 || echo 0) switch=$([ -f "$DATADIR/power_switch" ] && echo 1 || echo 0)"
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
				--temp-stop "${QSC_PS_TEMP_STOP:-999}" $wake_args > /dev/null 2>"$error_file"
			rc="$?"
		elif [ -f "$DATADIR/power_switch" ] && qsc_ps_plugged &&
			type qsc_native_has >/dev/null 2>&1 && qsc_native_has maintain-stable; then
			# Rust：插电停充维持 — 稳态噪声不叫醒；超时写 .qscd_maintain_stable
			# 未插电即使有 power_switch（拔线迟滞）也不走 maintain
			# C 版无此 feature，走下方仅 temp-stop 999 / wait-event
			# shellcheck disable=SC2086
			qsc_ps_native_exec "$secs" "$BINDIR/qscd" watch --max "$secs" --floor "$floor" \
				--temp-stop 999 --maintain \
				--marker "$DATADIR/power_switch" \
				--active-switch "$DATADIR/active_switch" \
				--datadir "$DATADIR" \
				$wake_args > /dev/null 2>"$error_file"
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
					--temp-stop 999 $wake_args > /dev/null 2>"$error_file"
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

# XP 唤醒文件是否在近几秒内更新（root 可读 /data/system）
qsc_ps_xp_wake_fresh() {
	local f=/data/system/qsc_xp_wake mt now
	[ -f "$f" ] || return 1
	mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
	now="$(date +%s 2>/dev/null || echo 0)"
	case "$mt:$now" in *[!0-9:]*) return 1 ;; esac
	[ "$mt" -gt 0 ] 2>/dev/null && [ "$((now - mt))" -le 20 ] 2>/dev/null
}

# 插拔事实边沿（不依赖 arm；无 XP 则文件不更新）
qsc_ps_xp_plug_fresh() {
	local f=/data/system/qsc_xp_plug mt now
	[ -f /data/system/qsc_xp_off ] && return 1
	[ -f "$f" ] || return 1
	mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
	now="$(date +%s 2>/dev/null || echo 0)"
	case "$mt:$now" in *[!0-9:]*) return 1 ;; esac
	[ "$mt" -gt 0 ] 2>/dev/null && [ "$((now - mt))" -le 20 ] 2>/dev/null
}

# 深睡可否纯事件驱动：XP 已注入且未软关（否则走分段查插电兜底）
qsc_ps_xp_event_ok() {
	[ -f /data/system/qsc_xp_off ] && return 1
	type qsc_fg_xp_injected >/dev/null 2>&1 || return 1
	qsc_fg_xp_injected
}

# 读 Doze 事实 → QSC_PS_XP_DOZE=idle|active，QSC_PS_XP_DOZE_AGE
qsc_ps_xp_doze_read() {
	local f=/data/system/qsc_xp_doze line st mt now
	QSC_PS_XP_DOZE=""
	QSC_PS_XP_DOZE_AGE=999999
	[ -f /data/system/qsc_xp_off ] && return 1
	type qsc_fg_xp_injected >/dev/null 2>&1 || return 1
	qsc_fg_xp_injected || return 1
	[ -f "$f" ] || return 1
	IFS= read -r line <"$f" 2>/dev/null || return 1
	st="$(printf '%s' "$line" | awk -F'\t' 'NF{print $NF; exit}' | tr -d ' \r\n')"
	case "$st" in idle|active) ;; *) return 1 ;; esac
	mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
	now="$(date +%s 2>/dev/null || echo 0)"
	case "$mt:$now" in *[!0-9:]*) return 1 ;; esac
	QSC_PS_XP_DOZE="$st"
	QSC_PS_XP_DOZE_AGE=$((now - mt))
	[ "$QSC_PS_XP_DOZE_AGE" -ge 0 ] 2>/dev/null || QSC_PS_XP_DOZE_AGE=999999
	return 0
}

# 刚出 Doze（active 且新鲜）→ 应立刻复评，勿长睡
qsc_ps_xp_doze_active_fresh() {
	qsc_ps_xp_doze_read || return 1
	[ "$QSC_PS_XP_DOZE" = "active" ] || return 1
	[ "${QSC_PS_XP_DOZE_AGE:-999999}" -le 30 ] 2>/dev/null
}

# 广播边沿新鲜（须 want_bcast；默认关）
qsc_ps_xp_bcast_fresh() {
	local f=/data/system/qsc_xp_bcast mt now
	[ -f /data/system/qsc_xp_off ] && return 1
	[ -f /data/system/qsc_xp_want_bcast ] || return 1
	[ -f "$f" ] || return 1
	mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
	now="$(date +%s 2>/dev/null || echo 0)"
	case "$mt:$now" in *[!0-9:]*) return 1 ;; esac
	[ "$mt" -gt 0 ] 2>/dev/null && [ "$((now - mt))" -le 20 ] 2>/dev/null
}

# wait/边沿醒来后：bump 配置重载，强制下一轮完整评估
qsc_ps_xp_bump_eval() {
	local why="${1:-xp_edge}"
	: >"$DATADIR/conf_reload_req" 2>/dev/null || true
	QSC_PS_XP_FORCE_EVAL=1
	type qsc_dbg >/dev/null 2>&1 && qsc_dbg "XP 边沿触发复评 ($why)"
}

# 消费 Doze active / 广播 / 插拔事实 → 短睡 + conf_reload（无 XP 无操作）
qsc_ps_xp_consume_eval_edges() {
	QSC_PS_XP_FORCE_EVAL=0
	[ -f /data/system/qsc_xp_off ] && return 1
	type qsc_fg_xp_injected >/dev/null 2>&1 || return 1
	qsc_fg_xp_injected || return 1
	if qsc_ps_xp_doze_active_fresh; then
		qsc_ps_xp_bump_eval "doze_active"
		return 0
	fi
	if qsc_ps_xp_bcast_fresh; then
		qsc_ps_xp_bump_eval "bcast"
		return 0
	fi
	if type qsc_ps_xp_plug_fresh >/dev/null 2>&1 && qsc_ps_xp_plug_fresh; then
		qsc_ps_xp_bump_eval "plug"
		return 0
	fi
	return 1
}

# XP Doze 为 idle 且边沿不太旧 → 拉长未插电 sleep（无 XP 原样）
qsc_ps_xp_doze_stretch() {
	local f=/data/system/qsc_xp_doze
	[ -f /data/system/qsc_xp_off ] && return 0
	[ -f "$f" ] || return 0
	# 刚出 Doze：强制短间隔，交给 idle_secs 前面的 FORCE_EVAL
	if qsc_ps_xp_doze_active_fresh; then
		QSC_PS_IDLE_EFF=5
		QSC_PS_WAIT_FALLBACK=5
		return 0
	fi
	qsc_ps_xp_doze_read || return 0
	[ "$QSC_PS_XP_DOZE" = "idle" ] || return 0
	# 进 Doze 后文件可能很久不改；只要状态仍是 idle 就拉长（上限 6h 内写过）
	[ "${QSC_PS_XP_DOZE_AGE:-999999}" -le 21600 ] 2>/dev/null || return 0
	case "${QSC_PS_IDLE_EFF:-0}" in ""|*[!0-9]*) return 0 ;; esac
	# 至少 15 分钟；已有 DeepPark 更大则不缩小
	if [ "${QSC_PS_IDLE_EFF}" -lt 900 ] 2>/dev/null; then
		QSC_PS_IDLE_EFF=900
	fi
	return 0
}

# XP 管理器边沿待消费（非空队列）→ 可打断主服务长睡
qsc_ps_xp_viewer_pending() {
	type qsc_manager_viewer_xp_edge_pending >/dev/null 2>&1 &&
		qsc_manager_viewer_xp_edge_pending
}

# 事实边沿（亮灭屏/Doze）与可选广播；无 XP 时文件不新鲜 → 不打断
qsc_ps_xp_assist_fresh() {
	local now mt age f
	[ -f /data/system/qsc_xp_off ] && return 1
	now="$(date +%s 2>/dev/null || echo 0)"
	case "$now" in ""|*[!0-9]*) return 1 ;; esac
	for f in /data/system/qsc_xp_screen /data/system/qsc_xp_doze /data/system/qsc_xp_bcast; do
		[ -f "$f" ] || continue
		# 广播仍需显式开启（噪声）；screen/doze 为事实总线
		case "$f" in
			*/qsc_xp_bcast) [ -f /data/system/qsc_xp_want_bcast ] || continue ;;
		esac
		mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
		case "$mt" in ""|*[!0-9]*) continue ;; esac
		age=$((now - mt))
		if [ "$mt" -gt 0 ] 2>/dev/null && [ "$age" -ge 0 ] 2>/dev/null &&
			[ "$age" -le 20 ] 2>/dev/null; then
			return 0
		fi
	done
	return 1
}

# 简介开时：qscd 与 viewer 边沿竞速。
# 返回：0=viewer 打断或 native 成功；1=无法竞速（调用方走可打断短片，勿整段盲等）；其它=native 失败码
qsc_ps_wait_race_viewer() {
	local secs="$1" floor="${2:-3}" vf=/data/system/qsc_xp_viewer
	local qpid ipid rc=0
	case "$secs" in ""|*[!0-9]*) secs=30 ;; esac
	[ "$secs" -lt 1 ] 2>/dev/null && secs=1
	# CI / 非 Android：无 /data/system 则不竞速
	[ -d /data/system ] || return 1
	qsc_ps_xp_viewer_pending && return 0
	if ! command -v inotifywait >/dev/null 2>&1; then
		return 1
	fi
	# 占位，否则 consume 后文件消失，inotify 挂不上；0666 供 XP append
	if type qsc_xp_ensure_bus >/dev/null 2>&1; then
		qsc_xp_ensure_bus "$vf" || return 1
	elif [ ! -e "$vf" ]; then
		: >"$vf" 2>/dev/null || return 1
		chmod 0666 "$vf" 2>/dev/null || true
	else
		chmod 0666 "$vf" 2>/dev/null || true
	fi
	(
		qsc_ps_native_wait "$secs" "$floor"
	) &
	qpid=$!
	(
		inotifywait -qq -t "$secs" \
			-e modify,attrib,close_write,create,move \
			"$vf" 2>/dev/null || true
		# 边沿到：立刻打断 native，勿再 sleep 1 轮询
		kill "$qpid" 2>/dev/null || true
	) &
	ipid=$!
	wait "$qpid" 2>/dev/null
	rc=$?
	kill "$ipid" 2>/dev/null || true
	wait "$ipid" 2>/dev/null || true
	# inotify 先到会杀 native（非 0）；以 pending 为准
	if qsc_ps_xp_viewer_pending; then
		return 0
	fi
	# native 正常睡满
	[ "$rc" -eq 0 ] 2>/dev/null && return 0
	# 被 inotify 杀掉但无 pending：当作竞速失败交还调用方，勿伪装成成功
	return "$rc"
}

# qscd 不可用时的睡眠：武装 XP / 简介边沿 / 插拔·亮灭屏·Doze 事实均可短片打断
# 有 XP：靠边沿（qsc_xp_plug）；无 XP 驻停：分段查插电。qscd 挂死时封顶，避免继承 DeepPark 3600。
qsc_ps_fallback_sleep() {
	local secs="${1:-3}" left chunk=3 _xp=0 _park=0
	case "$secs" in ""|*[!0-9]*) secs=3 ;; esac
	case "${QSC_PS_TIER:-}" in
		deep_park) _park=1 ;;
	esac
	case "${QSC_PS_MODE:-}" in
		deep|screen_off) _park=1 ;;
	esac
	[ "${QSC_PS_PARK_ACTIVE:-0}" = "1" ] && _park=1
	# 无 qscd：有 XP 仍可靠文件醒，允许稍长；无 XP 封顶 180s
	type qsc_fg_xp_injected >/dev/null 2>&1 && qsc_fg_xp_injected && _xp=1
	if [ "$_park" = "1" ] && [ "$_xp" != "1" ] && [ "$secs" -gt 180 ] 2>/dev/null; then
		secs=180
	elif [ "$_park" = "1" ] && [ "$_xp" = "1" ] && [ "$secs" -gt 900 ] 2>/dev/null; then
		# 有 XP 但 qscd 挂了：边沿文件可醒；封顶 15 分钟防 XP 偶发漏写
		secs=900
	fi
	if qsc_ps_xp_viewer_pending; then
		return 0
	fi
	if [ -f /data/system/qsc_xp_off ]; then
		# 软关 XP：驻停仍分段查插电
		if [ "$_park" = "1" ] && [ "$secs" -gt 60 ] 2>/dev/null; then
			left=$secs
			while [ "$left" -gt 0 ] 2>/dev/null; do
				chunk=90
				[ "$left" -lt "$chunk" ] 2>/dev/null && chunk=$left
				sleep "$chunk"
				left=$((left - chunk))
				type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged && return 0
			done
			return 0
		fi
		sleep "$secs"
		return 0
	fi
	# 简介边沿：仅 pending/观看才短片；勿因「开了动态简介」整夜高频醒
	_desc_wake=0
	if type qsc_ps_xp_viewer_pending >/dev/null 2>&1 &&
		qsc_ps_xp_viewer_pending; then
		_desc_wake=1
	elif type qsc_desc_viewing_active >/dev/null 2>&1 &&
		qsc_desc_viewing_active; then
		_desc_wake=1
	fi
	# 无 XP 且非驻停：整段睡（日用靠 loop 间隔）
	if [ "$_xp" != "1" ] && [ "$_desc_wake" != "1" ] &&
		[ ! -f /data/system/qsc_xp_arm ] && [ "$_park" != "1" ]; then
		sleep "$secs"
		return 0
	fi
	if qsc_ps_xp_wake_fresh || qsc_ps_xp_plug_fresh ||
		qsc_ps_xp_assist_fresh || qsc_ps_xp_viewer_pending; then
		rm -f /data/system/qsc_xp_wake 2>/dev/null || true
		type qsc_ps_xp_consume_eval_edges >/dev/null 2>&1 &&
			qsc_ps_xp_consume_eval_edges || true
		return 0
	fi
	# 驻停无 XP：睡前查一次；有 XP 也查一次（文件漏写时的廉价兜底）
	if [ "$_park" = "1" ] &&
		type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged; then
		return 0
	fi
	left=$secs
	while [ "$left" -gt 0 ] 2>/dev/null; do
		chunk=30
		# 无 XP 驻停：90s 查一次；有 XP 用较长片，主要靠 plug 文件打断
		[ "$_park" = "1" ] && [ "$_xp" != "1" ] && chunk=90
		[ "$_park" = "1" ] && [ "$_xp" = "1" ] && chunk=180
		[ "$_desc_wake" = "1" ] && chunk=5
		[ -f /data/system/qsc_xp_arm ] && [ "$chunk" -gt 15 ] 2>/dev/null && chunk=15
		[ "$left" -lt "$chunk" ] 2>/dev/null && chunk=$left
		sleep "$chunk"
		left=$((left - chunk))
		if qsc_ps_xp_wake_fresh || qsc_ps_xp_plug_fresh ||
			qsc_ps_xp_assist_fresh || qsc_ps_xp_viewer_pending; then
			rm -f /data/system/qsc_xp_wake 2>/dev/null || true
			type qsc_ps_xp_consume_eval_edges >/dev/null 2>&1 &&
				qsc_ps_xp_consume_eval_edges || true
			return 0
		fi
		if [ "$_park" = "1" ] &&
			type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged; then
			qsc_dbg "fallback_sleep：驻停检测到插电，提前结束睡眠"
			return 0
		fi
	done
}

# 深度驻停中：过夜靠 qscd（已挂 plug+viewer）；勿再挂 shell inotify 竞速/短片睡
qsc_ps_wait_parked_screen_off() {
	type qsc_ps_screen_is_off >/dev/null 2>&1 || return 1
	qsc_ps_screen_is_off || return 1
	case "${QSC_PS_TIER:-}" in
		deep_park) return 0 ;;
	esac
	case "${QSC_PS_MODE:-}" in
		deep|screen_off) return 0 ;;
	esac
	[ "${QSC_PS_PARK_ACTIVE:-0}" = "1" ] && return 0
	[ "${QSC_PS_DESC_POLICY:-}" = "static" ] && return 0
	[ "${QSC_PS_DESC_FORCE_STATIC:-0}" = "1" ] && return 0
	[ "${QSC_PS_DEEP:-0}" = "1" ] && return 0
	return 1
}

# 是否与 viewer 竞速：仅 pending/观看/非驻停息屏时；驻停息屏纯事件睡。
# qscd 已支持 --wake-file 时不必再挂 shell inotify。
qsc_ps_wait_should_race_viewer() {
	type qsc_description_enabled >/dev/null 2>&1 || return 1
	qsc_description_enabled || return 1
	[ "${QSC_PS_PROFILE:-balanced}" = "aggressive" ] && return 1
	if type qsc_native_has >/dev/null 2>&1 && qsc_native_has wake-file; then
		return 1
	fi
	if type qsc_ps_xp_viewer_pending >/dev/null 2>&1 &&
		qsc_ps_xp_viewer_pending; then
		return 0
	fi
	if type qsc_desc_viewing_active >/dev/null 2>&1 &&
		qsc_desc_viewing_active; then
		return 0
	fi
	qsc_ps_wait_parked_screen_off && return 1
	return 0
}

qsc_ps_wait() {
	local secs="${1:-30}" floor fallback_secs
	local rc backoff now
	floor="${QSC_PS_WAIT_FLOOR:-3}"
	[ "$secs" -lt "$floor" ] 2>/dev/null && floor="$secs"
	fallback_secs="${QSC_PS_WAIT_FALLBACK:-${QSC_PS_LOOP:-3}}"
	case "$fallback_secs" in ""|*[!0-9]*) fallback_secs=3 ;;
	esac
	# 省电诊断：累加计划睡眠秒（实际可能被 uevent 提前叫醒）
	case "$secs" in
		""|*[!0-9]*) ;;
		*)
			QSC_PS_SLEEP_SEC_SUM=$((${QSC_PS_SLEEP_SEC_SUM:-0} + secs))
			QSC_PS_SLEEP_COUNT=$((${QSC_PS_SLEEP_COUNT:-0} + 1))
			;;
	esac
	# 睡前若已有 Doze active / 广播边沿，直接跳过长睡
	if type qsc_ps_xp_consume_eval_edges >/dev/null 2>&1 &&
		qsc_ps_xp_consume_eval_edges; then
		return 0
	fi
	if qsc_ps_native_ready; then
		_race=0
		_race_rc=1
		if qsc_ps_wait_should_race_viewer; then
			_race=1
		fi
		if [ "$_race" = "1" ]; then
			qsc_ps_wait_race_viewer "$secs" "$floor"
			_race_rc="$?"
		fi
		if [ "$_race" = "1" ] && [ "$_race_rc" -eq 0 ] 2>/dev/null; then
			if [ "$QSC_PS_WAIT_FAILURES" -gt 0 ] 2>/dev/null; then
				qsc_log info "事件等待器已恢复（${QSC_PS_NATIVE_MODE:-wait}）"
			fi
			QSC_PS_WAIT_HELPER_OK=1
			QSC_PS_WAIT_FAILURES=0
			QSC_PS_WAIT_NEXT_RETRY=0
			rm -f "$DATADIR/qscd_unusable" /data/system/qsc_xp_arm 2>/dev/null
			qsc_log_once_clear qscd
			type qsc_ps_xp_consume_eval_edges >/dev/null 2>&1 &&
				qsc_ps_xp_consume_eval_edges || true
			return 0
		fi
		# 无法竞速（无 inotify 等）：一律改走 native，勿盲 sleep 丢掉插拔与 enter
		if [ "$_race" = "1" ] && [ "$_race_rc" -eq 1 ] 2>/dev/null; then
			qsc_ps_native_wait "$secs" "$floor"
			rc="$?"
		elif [ "$_race" = "1" ] && [ "$_race_rc" -ne 1 ] 2>/dev/null; then
			rc="$_race_rc"
		else
			qsc_ps_native_wait "$secs" "$floor"
			rc="$?"
		fi
		if [ "$rc" -eq 0 ]; then
			if [ "$QSC_PS_WAIT_FAILURES" -gt 0 ] 2>/dev/null; then
				qsc_log info "事件等待器已恢复（${QSC_PS_NATIVE_MODE:-wait}）"
			fi
			QSC_PS_WAIT_HELPER_OK=1
			QSC_PS_WAIT_FAILURES=0
			QSC_PS_WAIT_NEXT_RETRY=0
			rm -f "$DATADIR/qscd_unusable" /data/system/qsc_xp_arm 2>/dev/null
			qsc_log_once_clear qscd
			type qsc_ps_xp_consume_eval_edges >/dev/null 2>&1 &&
				qsc_ps_xp_consume_eval_edges || true
			return 0
		fi
		QSC_PS_WAIT_HELPER_OK=0
		QSC_PS_WAIT_FAILURES=$((QSC_PS_WAIT_FAILURES + 1))
		backoff=30
		[ "$QSC_PS_WAIT_FAILURES" -gt 1 ] && backoff=60
		[ "$QSC_PS_WAIT_FAILURES" -gt 2 ] && backoff=300
		[ "$QSC_PS_WAIT_FAILURES" -gt 3 ] && backoff=900
		now="${QSC_PS_NOW:-0}"
		case "$now" in ""|*[!0-9]*) now=0 ;; esac
		QSC_PS_WAIT_NEXT_RETRY=$((now + backoff))
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H9" "native_failure_enter" "$rc:$backoff"
		# endregion
		qsc_ps_mark_native_failure "$rc"
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H9" "failure_marker_exit" "$?"
		# endregion
		qsc_log_once qscd warn "事件等待器不可用（${QSC_PS_NATIVE_MODE:-?} rc=${rc} reason=${QSC_PS_NATIVE_ERROR}），已退回定时轮询"
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H9" "failure_log_exit" "$?"
		# endregion
		qsc_ps_record_wake "守护不可用，已退回定时轮询"
		# region agent log
		type qsc_runtime_trace >/dev/null 2>&1 &&
			qsc_runtime_trace "H9" "failure_wake_exit" "$?"
		# endregion
		# 未插电失败回退：禁止掉进 loop=3 短睡；也禁止继承 DeepPark 3600s 盲睡
		if type qsc_ps_plugged >/dev/null 2>&1 && ! qsc_ps_plugged; then
			_floor="${QSC_PS_IDLE:-90}"
			case "$_floor" in ""|*[!0-9]*) _floor=90 ;; esac
			[ "$_floor" -lt 90 ] 2>/dev/null && _floor=90
			[ "$fallback_secs" -lt "$_floor" ] 2>/dev/null && fallback_secs="$_floor"
			# 首次失败也拉长，避免抖成 1Hz 级
			[ "$QSC_PS_WAIT_FAILURES" -le 1 ] 2>/dev/null &&
				[ "$fallback_secs" -lt 120 ] 2>/dev/null &&
				fallback_secs=120
			# 上限 180s：qscd 挂死后靠轮询发现插电，不能再睡一小时
			[ "$fallback_secs" -gt 180 ] 2>/dev/null && fallback_secs=180
		fi
	fi
	# region agent log
	type qsc_runtime_trace >/dev/null 2>&1 &&
		qsc_runtime_trace "H9" "fallback_sleep_enter" "$fallback_secs"
	# endregion
	qsc_ps_fallback_sleep "$fallback_secs"
	# region agent log
	type qsc_runtime_trace >/dev/null 2>&1 &&
		qsc_runtime_trace "H9" "fallback_sleep_exit" "$?"
	# endregion
}

# 本轮结束后应睡多久
# 参数: 电量 停充电量 是否插电(1/0) [温度 停充温度]
qsc_ps_next_sleep() {
	local level="$1" stop="$2" plugged="$3" temp="$4" temp_stop="$5" _pl _m
	if [ "${QSC_PS_ENABLE:-1}" != "1" ]; then
		QSC_PS_WAIT_FALLBACK="${QSC_PS_LOOP:-3}"
		echo "${QSC_PS_LOOP:-3}"
		return 0
	fi
	# 未插电优先 idle/DeepPark（即使残留 power_switch / 拔线迟滞）
	if [ "$plugged" != "1" ]; then
		qsc_ps_idle_secs
		echo "$QSC_PS_IDLE_EFF"
		return 0
	fi
	# 插电维持停充：按场景拉长（MCA 夜间也拉到约 90s）；持锁由 wakelock 策略单独决定
	if [ -f "$DATADIR/power_switch" ] && [ ! -f "$MODULE_OFF_FLAG" ]; then
		if type qsc_ps_maintain_secs >/dev/null 2>&1; then
			type qsc_ps_now >/dev/null 2>&1 && qsc_ps_now
			qsc_ps_maintain_secs
			_m="${QSC_PS_MAINTAIN_EFF:-${QSC_PS_MAINTAIN:-30}}"
		else
			_m="${QSC_PS_MAINTAIN:-30}"
			if [ -f "$DATADIR/wakelock_held" ]; then
				# 持锁通常意味着 handle_state 兜底；xm_power 主路径一般不持锁
				if type qsc_stop_route_is_xm_power >/dev/null 2>&1 && qsc_stop_route_is_xm_power; then
					_m=300
					[ "${QSC_PS_MAINTAIN:-0}" -gt 60 ] 2>/dev/null && _m="$QSC_PS_MAINTAIN"
				elif type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
					_m=90
					[ "${QSC_PS_MAINTAIN:-0}" -gt 45 ] 2>/dev/null && _m="$QSC_PS_MAINTAIN"
				else
					_m=300
					[ "${QSC_PS_MAINTAIN:-0}" -gt 60 ] 2>/dev/null && _m="$QSC_PS_MAINTAIN"
				fi
			fi
		fi
		QSC_PS_WAIT_FALLBACK="$_m"
		echo "$_m"
		return 0
	fi

	# 插电且接近电量阈值 → 短间隔，保证不冲过阈值
	case "$level$stop" in
		""|*[!0-9]*) echo "${QSC_PS_LOOP:-3}"; return 0 ;;
	esac
	if [ "$stop" -le 100 ] 2>/dev/null \
		&& [ "$((stop - level))" -le "${QSC_PS_NEAR:-3}" ] 2>/dev/null; then
		QSC_PS_WAIT_FALLBACK="${QSC_PS_LOOP:-3}"
		echo "${QSC_PS_LOOP:-3}"
		return 0
	fi

	# 温度上升比电量快，接近温控阈值时同样收紧间隔
	case "$temp$temp_stop" in
		""|*[!0-9]*) ;;
		*)
			if [ "$((temp_stop - temp))" -le 3 ] 2>/dev/null; then
				QSC_PS_WAIT_FALLBACK="${QSC_PS_LOOP:-3}"
				echo "${QSC_PS_LOOP:-3}"
				return 0
			fi
			;;
	esac

	# 插电但离阈值还远。守护支持 watch 时可以睡久些：这段的 uevent 由它
	# 自己按阈值过滤，跨阈值与插拔仍会立刻返回，间隔只是兜底上限。
	_pl="${QSC_PS_PLUGGED:-10}"
	if [ "${QSC_PS_PLUGGED_NATIVE:-0}" -gt "$_pl" ] 2>/dev/null \
		&& qsc_ps_native_ready && qsc_ps_watch_supported; then
		_pl="$QSC_PS_PLUGGED_NATIVE"
	fi
	QSC_PS_WAIT_FALLBACK="${QSC_PS_PLUGGED:-10}"
	echo "$_pl"
}
