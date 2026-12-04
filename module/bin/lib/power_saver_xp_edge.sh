#!/system/bin/sh
# 省电：XP 边沿 / 竞速辅助（由 power_saver_idle.sh 加载）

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
