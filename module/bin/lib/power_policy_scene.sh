#!/system/bin/sh
# 分级省电：默认值 / 场景探测 / 驻停档位标签（由 power_policy.sh 加载）


QSC_PS_PROFILE=balanced
QSC_PS_SCREEN_OFF_SAVER=1
QSC_PS_NIGHT_SAVER=1
QSC_PS_DEEP_ENABLE=1
QSC_PS_DEEP_AFTER=600
QSC_PS_DEEP_IDLE=3600
QSC_PS_DEEP_FULL_GAP=7200
QSC_PS_HB_SEC=600
QSC_PS_SCREEN_DUMPSYS=0
# 连续息屏满此秒数才进深度驻停浅档（防亮灭闪动）；内部 MODE 仍可用 screen_off
QSC_PS_SCREEN_OFF_ENTER=90
# 驻停不足此秒数退出时不写 INFO 总结（仍结束段）
QSC_PS_PARK_MIN_SUMMARY=180
# DeferProbe：驻停 lean 醒跳过亮度的次数（每 max+1 次全量一次）
QSC_PS_DEFER_MAX_DEEP=2
QSC_PS_DEFER_MAX_DAY=4

# 运行态（qsc_ps_policy_refresh / SleepPlan 填写）
QSC_PS_MODE=active
QSC_PS_MODE_WAS=
QSC_PS_SCREEN_OFF=0
QSC_PS_NIGHT=0
QSC_PS_DEEP=0
QSC_PS_DESC_FORCE_STATIC=0
QSC_PS_SCREEN_OFF_SINCE=0
QSC_PS_SCREEN_CACHE_AT=0
QSC_PS_SCREEN_CACHE_VAL=0
QSC_PS_MAINTAIN_EFF=30
# SleepPlan
QSC_PS_TIER=active
QSC_PS_WAKE_MASK=plug
QSC_PS_LEAN_OK=0
QSC_PS_DESC_POLICY=ondemand
QSC_PS_PROBE_SCREEN=1
QSC_PS_DEFER_N=0
QSC_PS_EXIT_HITS=0

# 深度/日用驻停段（重合合成一段，退出才总结）
QSC_PS_PARK_ACTIVE=0
QSC_PS_PARK_LABEL=
QSC_PS_PARK_SINCE=0
QSC_PS_PARK_WAKES0=0
QSC_PS_PARK_LOOPS0=0
QSC_PS_PARK_SKIPS0=0
QSC_PS_PARK_FULL0=0
QSC_PS_PARK_SLEEP_SUM0=0
QSC_PS_PARK_SLEEP_N0=0
QSC_PS_PARK_DESC_W0=0
QSC_PS_PARK_LAST_SUMMARY=

qsc_ps_apply_profile_defaults() {
	case "${QSC_PS_PROFILE:-balanced}" in
		aggressive)
			[ "${QSC_PS_IDLE_NATIVE_SET:-0}" = "1" ] || QSC_PS_IDLE_NATIVE=3600
			[ "${QSC_PS_HB_SET:-0}" = "1" ] || QSC_PS_HB_SEC=1800
			[ "${QSC_PS_DEEP_IDLE_SET:-0}" = "1" ] || QSC_PS_DEEP_IDLE=7200
			QSC_PS_DESC_FORCE_STATIC=1
			;;
		custom)
			QSC_PS_DESC_FORCE_STATIC=0
			;;
		balanced|*)
			[ "${QSC_PS_IDLE_NATIVE_SET:-0}" = "1" ] || QSC_PS_IDLE_NATIVE=1800
			[ "${QSC_PS_HB_SET:-0}" = "1" ] || QSC_PS_HB_SEC=600
			QSC_PS_DESC_FORCE_STATIC=0
			;;
	esac
	# FULL_MAX_GAP / deep_full_gap_sec：未插电已不再强制满轮；仅兼容旧诊断字段
}

# 廉价息屏探测；失败视为亮屏。优先读 XP 亮灭屏边沿（opt-in）；否则 sysfs，缓存 60s。
qsc_ps_screen_is_off() {
	local now="${QSC_PS_NOW:-0}" p v f line state mt age
	if [ "$now" -gt 0 ] 2>/dev/null &&
		[ "$now" = "${QSC_PS_SCREEN_CACHE_AT:-}" ]; then
		[ "${QSC_PS_SCREEN_CACHE_VAL:-0}" = "1" ]
		return $?
	fi
	# XP 亮灭屏事实：注入后始终写 screen；新鲜则优先于 sysfs（无 XP / 过期回退）
	if [ ! -f /data/system/qsc_xp_off ] &&
		[ -f /data/system/qsc_xp_screen ] &&
		{ ! type qsc_fg_xp_injected >/dev/null 2>&1 || qsc_fg_xp_injected; }; then
		f=/data/system/qsc_xp_screen
		mt="$(stat -c %Y "$f" 2>/dev/null || echo 0)"
		case "$mt:$now" in *[!0-9:]*) ;;
		*)
			age=$((now - mt))
			# 息屏可稍久信；亮屏边沿后 30s 内仍优先 XP，避免 sysfs 滞后误杀 enter
			if [ "$mt" -gt 0 ] 2>/dev/null && [ "$age" -ge 0 ] 2>/dev/null &&
				[ "$age" -le 30 ] 2>/dev/null; then
				IFS= read -r line <"$f" 2>/dev/null || line=
				state="$(printf '%s' "$line" | awk -F'\t' 'NF{print $NF; exit}' | tr -d ' \r\n')"
				case "$state" in
					off)
						QSC_PS_SCREEN_CACHE_VAL=1
						QSC_PS_SCREEN_CACHE_AT="$now"
						return 0
						;;
					on)
						QSC_PS_SCREEN_CACHE_VAL=0
						QSC_PS_SCREEN_CACHE_AT="$now"
						return 1
						;;
				esac
			fi
			;;
		esac
	fi
	# sysfs 缓存不宜过长：亮屏后若仍沿用息屏结果，会把 XP enter 误判丢掉
	if [ "$now" -gt 0 ] 2>/dev/null &&
		[ "$((now - ${QSC_PS_SCREEN_CACHE_AT:-0}))" -lt 8 ] 2>/dev/null; then
		[ "${QSC_PS_SCREEN_CACHE_VAL:-0}" = "1" ]
		return $?
	fi

	QSC_PS_SCREEN_CACHE_VAL=0
	for p in /sys/class/backlight/*/brightness \
		/sys/class/leds/lcd-backlight/brightness \
		/sys/devices/virtual/graphics/fb0/blank; do
		[ -r "$p" ] || continue
		IFS= read -r v <"$p" 2>/dev/null || continue
		v="$(printf '%s' "$v" | tr -d ' \r\n')"
		case "$v" in
			""|*[!0-9]*) continue ;;
		esac
		case "$p" in
			*/blank)
				[ "$v" != "0" ] && QSC_PS_SCREEN_CACHE_VAL=1
				;;
			*)
				[ "$v" = "0" ] && QSC_PS_SCREEN_CACHE_VAL=1
				;;
		esac
		break
	done

	if [ "${QSC_PS_SCREEN_CACHE_VAL:-0}" != "1" ] &&
		[ "${QSC_PS_SCREEN_DUMPSYS:-0}" = "1" ] &&
		command -v dumpsys >/dev/null 2>&1; then
		if dumpsys power 2>/dev/null | grep -Eq 'mHoldingDisplaySuspendBlocker=false|Display Power: state=OFF|state=OFF'; then
			QSC_PS_SCREEN_CACHE_VAL=1
		fi
	fi

	QSC_PS_SCREEN_CACHE_AT="$now"
	[ "${QSC_PS_SCREEN_CACHE_VAL:-0}" = "1" ]
}

qsc_ps_night_active() {
	local range start end line
	[ "${QSC_PS_NIGHT_SAVER:-0}" = "1" ] || return 1
	[ -f "${POWER_CONF:-}" ] || return 1
	while IFS= read -r line || [ -n "$line" ]; do
		range="$(printf '%s' "$line" | sed 's/^night_schedule=//;s/^\[//;s/\]$//' | tr -d ' \r\n')"
		[ -n "$range" ] || continue
		case "$range" in
			*-*-*) continue ;;
			*-*)
				start="${range%%-*}"
				end="${range#*-}"
				type qsc_time_in_range >/dev/null 2>&1 &&
					qsc_time_in_range "$start" "$end" && return 0
				;;
		esac
	done <<EOF
$(grep '^night_schedule=' "$POWER_CONF" 2>/dev/null)
EOF
	return 1
}

# 刷新息屏/夜间/深睡标记（插电停充路径也会用到，不可因 plugged 跳过）
qsc_ps_policy_scene() {
	local now="${QSC_PS_NOW:-0}" screen_off=0 night=0 deep=0

	QSC_PS_SCREEN_OFF=0
	QSC_PS_NIGHT=0
	QSC_PS_DEEP=0

	if [ "${QSC_PS_SCREEN_OFF_SAVER:-0}" = "1" ] && qsc_ps_screen_is_off; then
		screen_off=1
		QSC_PS_SCREEN_OFF=1
		if [ "${QSC_PS_SCREEN_OFF_SINCE:-0}" -le 0 ] 2>/dev/null; then
			QSC_PS_SCREEN_OFF_SINCE="$now"
		fi
	else
		QSC_PS_SCREEN_OFF_SINCE=0
	fi

	if qsc_ps_night_active; then
		night=1
		QSC_PS_NIGHT=1
	fi

	if [ "$night" = "1" ]; then
		deep=1
	elif [ "${QSC_PS_DEEP_ENABLE:-0}" = "1" ] && [ "$screen_off" = "1" ] &&
		[ "$now" -gt 0 ] 2>/dev/null &&
		[ "${QSC_PS_SCREEN_OFF_SINCE:-0}" -gt 0 ] 2>/dev/null &&
		[ "$((now - QSC_PS_SCREEN_OFF_SINCE))" -ge "${QSC_PS_DEEP_AFTER:-600}" ] 2>/dev/null; then
		deep=1
	fi
	[ "$deep" = "1" ] && QSC_PS_DEEP=1
	return 0
}

# 停充维持有效间隔：息屏/夜间/深睡可拉长；MCA 也拉但更短（仍要防 OEM 改回）
# 结果写入 QSC_PS_MAINTAIN_EFF
# 停充维持有效间隔。可选参数 lean：叠加 lean 稳态下限（原 service_loop_lean 内抬限）
# 第二参数 resume：调用方会把恢复电量交给 qscd（maintain-resume），巡检只剩兜底
qsc_ps_maintain_secs() {
	local base="${QSC_PS_MAINTAIN:-30}" _mca=0 lean="${1:-}" resume="${2:-}"
	base="$(qsc_clamp_int "$base" 3 600 30)"
	QSC_PS_MAINTAIN_EFF="$base"

	type qsc_ps_policy_scene >/dev/null 2>&1 && qsc_ps_policy_scene
	# xm_power 主路径：不当「勤重申 MCA」；handle_state 兜底才走短间隔
	if type qsc_ps_route_kind_refresh >/dev/null 2>&1; then
		qsc_ps_route_kind_refresh
		case "${QSC_PS_ROUTE_KIND:-}" in
			mca_handle) _mca=1 ;;
			*) _mca=0 ;;
		esac
	elif type qsc_stop_route_is_xm_power >/dev/null 2>&1 && qsc_stop_route_is_xm_power; then
		_mca=0
	elif type qsc_device_is_mca >/dev/null 2>&1 && qsc_device_is_mca; then
		_mca=1
	fi

	if [ "${QSC_PS_DEEP:-0}" = "1" ] || [ "${QSC_PS_NIGHT:-0}" = "1" ]; then
		if [ "$_mca" = "1" ]; then
			# handle_state：夜间也要重申，但 30s 一轮整夜会拖垮待机；折中 90s
			QSC_PS_MAINTAIN_EFF=90
			[ "$base" -gt 90 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF="$base"
			QSC_PS_MAINTAIN_EFF="$(qsc_clamp_int "$QSC_PS_MAINTAIN_EFF" 45 180 90)"
		else
			# xm_power / 普通节点：夜间可更疏
			QSC_PS_MAINTAIN_EFF=300
			[ "$base" -gt 300 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF="$base"
			QSC_PS_MAINTAIN_EFF="$(qsc_clamp_int "$QSC_PS_MAINTAIN_EFF" 60 600 300)"
		fi
	elif [ "${QSC_PS_SCREEN_OFF:-0}" = "1" ]; then
		if [ "$_mca" = "1" ]; then
			QSC_PS_MAINTAIN_EFF=60
			[ "$base" -gt 60 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF="$base"
			QSC_PS_MAINTAIN_EFF="$(qsc_clamp_int "$QSC_PS_MAINTAIN_EFF" 30 120 60)"
		else
			QSC_PS_MAINTAIN_EFF=180
			[ "$base" -gt 180 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF="$base"
			QSC_PS_MAINTAIN_EFF="$(qsc_clamp_int "$QSC_PS_MAINTAIN_EFF" 60 600 180)"
		fi
	fi
	# 亮屏日用：保持配置 base（偏勤）

	# lean 稳态下限：亮屏默认 30s 过勤；MCA handle ≥60s，其余 ≥90s（用户更大配置不缩短）
	if [ "$lean" = "lean" ]; then
		if [ "$_mca" = "1" ]; then
			[ "$QSC_PS_MAINTAIN_EFF" -lt 60 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF=60
		else
			[ "$QSC_PS_MAINTAIN_EFF" -lt 90 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF=90
		fi
	fi
	# 拉长前的值：qscd 失效时兜底睡眠用它，不能沿用拉长后的 1800s
	QSC_PS_MAINTAIN_BASE_EFF="$QSC_PS_MAINTAIN_EFF"
	# 恢复电量/温度与节点被改回而复充，都由 qscd 即时叫醒；MCA 仍需定期重申 handle_state。
	# qscd 当前不可用时不拉长
	if [ "$lean" = "lean" ] && [ "$resume" = "resume" ] && [ "$_mca" != "1" ] &&
		type qsc_native_has >/dev/null 2>&1 && qsc_native_has maintain-resume &&
		type qsc_ps_native_ready >/dev/null 2>&1 && qsc_ps_native_ready; then
		if [ "${QSC_PS_DEEP:-0}" = "1" ] || [ "${QSC_PS_NIGHT:-0}" = "1" ] ||
			[ "${QSC_PS_SCREEN_OFF:-0}" = "1" ]; then
			[ "$QSC_PS_MAINTAIN_EFF" -lt 1800 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF=1800
		else
			[ "$QSC_PS_MAINTAIN_EFF" -lt 600 ] 2>/dev/null && QSC_PS_MAINTAIN_EFF=600
		fi
	fi
	return 0
}

# auto 持锁是否应在此刻持有：仅息屏（或探测失败偏安全？→ 亮屏释放更利 Doze 日用）
# 深睡回充风险主要在息屏；亮屏时释放，让系统可 idle。
# 返回 0=应该持锁
qsc_ps_wakelock_screen_wants_hold() {
	type qsc_ps_policy_scene >/dev/null 2>&1 && qsc_ps_policy_scene
	# 息屏或夜间：持锁
	[ "${QSC_PS_SCREEN_OFF:-0}" = "1" ] && return 0
	[ "${QSC_PS_NIGHT:-0}" = "1" ] && return 0
	# 亮屏：不持锁
	return 1
}

# 当前是否处于「省电驻停」场景（深度驻停浅/满档、夜间；重合算一段）
qsc_ps_park_tier() {
	# 输出: deep|night|screen_off|（空=非驻停）；screen_off=深度驻停浅档
	case "${QSC_PS_MODE:-}" in
		deep)
			if [ "${QSC_PS_NIGHT:-0}" = "1" ]; then
				printf '%s' "night"
			else
				printf '%s' "deep"
			fi
			return 0
			;;
		screen_off)
			printf '%s' "screen_off"
			return 0
			;;
		maintain)
			if [ "${QSC_PS_NIGHT:-0}" = "1" ]; then
				printf '%s' "night"
				return 0
			fi
			if [ "${QSC_PS_DEEP:-0}" = "1" ]; then
				printf '%s' "deep"
				return 0
			fi
			if [ "${QSC_PS_SCREEN_OFF:-0}" = "1" ]; then
				printf '%s' "screen_off"
				return 0
			fi
			;;
	esac
	printf ''
	return 1
}

qsc_ps_park_label_zh() {
	case "$1" in
		night) printf '%s' "夜间驻停" ;;
		deep) printf '%s' "深度驻停" ;;
		screen_off) printf '%s' "深度驻停(浅)" ;;
		*) printf '%s' "${1:-驻停}" ;;
	esac
}
