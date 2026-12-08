#!/system/bin/sh
# 模块简介动态文案
# 格式：[大状态 | 子状态] 括号外说明
# emoji 后无空格；方括号内 | 两侧加空格；子状态分隔统一用 ●（两侧加空格）

DESC_INTRO="$(qsc_t status.desc_intro)"
# 关闭动态简介时的专用固定文案（不用「启动中」等动态默认句）
DESC_STATIC="$(qsc_t status.desc_static)"

# description_enable：1=动态简介（默认）；0=写入 DESC_STATIC 固定文案，停 worker，少写盘。
# 键在 power.conf（旧机可能仍在 config.conf）。
qsc_description_enabled() {
	local v f
	v="${description_enable:-${QSCV_description_enable:-}}"
	if [ -z "$v" ] && [ -n "${CONFDIR:-}" ]; then
		for f in "$CONFDIR/power.conf" "$CONFDIR/config.conf"; do
			[ -f "$f" ] || continue
			v="$(sed -n 's/^description_enable=//p' "$f" 2>/dev/null | head -n1 | tr -d ' \r')"
			[ -n "$v" ] && break
		done
	fi
	case "$v" in
		0) return 1 ;;
		*) return 0 ;;
	esac
}

# modules_update / payload 都已不在时，「请重启完成更新」是误报：
# Magisk 可能已在开机时换包，或热更新 commit 已清掉暂存，只剩 sticky 标记。
# 有真实待应用更新源时返回 1，保留标准重启流程文案。
qsc_hot_clear_false_fallback() {
	local modid
	[ -f "$DATADIR/hot_update_fallback_reboot" ] || return 1
	modid="$(sed -n 's/^id=//p' "$MODDIR/module.prop" 2>/dev/null | head -n1 | tr -d ' \r')"
	[ -n "$modid" ] || modid="QSC_Battery"
	if [ -f "/data/adb/modules_update/$modid/module.prop" ] ||
		[ -f "/data/adb/qsc/hot_update/payload/$modid/module.prop" ]; then
		return 1
	fi
	if type qsc_hot_clear_stuck_markers >/dev/null 2>&1; then
		qsc_hot_clear_stuck_markers "无待应用更新包，清除热更新误报" info
	else
		rm -f "$MODDIR/update" "$MODDIR/remove" \
			"$DATADIR/hot_update_fallback_reboot" \
			"$DATADIR/hot_update_at" \
			"$DATADIR/hot_update_fin_tries" 2>/dev/null
		rm -rf "/data/adb/qsc/hot_update/transactions/$modid" \
			"/data/adb/qsc/hot_update/payload/$modid" 2>/dev/null
		rmdir /data/adb/qsc/hot_update/transactions \
			/data/adb/qsc/hot_update/payload \
			/data/adb/qsc/hot_update 2>/dev/null
	fi
	return 0
}

qsc_description_restore_static() {
	# 热更新失败后的「请重启」文案要留住。息屏、离开管理器都会走这里，
	# 不拦住的话开机不久就会被默认简介盖掉，标记却还在。
	# 但无 modules_update/payload 时是误报，先清掉再写静态简介。
	if [ -f "$DATADIR/hot_update_fallback_reboot" ]; then
		qsc_hot_clear_false_fallback || return 0
	fi
	# 只改 description=，不动 version 等其它字段
	type qsc_write_module_description >/dev/null 2>&1 || return 0
	qsc_write_module_description "$(qsc_t app.name)" "" "${DESC_STATIC:-$DESC_INTRO}"
	# 文件已是静态文案，必须清掉内存指纹，否则下次刷新会因「电量未变」跳过写入，
	# 管理器前台仍一直显示静态简介。
	QSC_PS_DESC_SIG=""
	QSC_PS_DESC_STATE_SIG=""
	QSC_PS_DESC_TS=0
}

# $1=大状态  $2=括号内子状态（可空）  $3=括号外说明（必填，可空则回退 DESC_INTRO）
# 结果写入 QSC_DESC 而不是 echo：本函数每轮都会被调用，命令替换会白 fork 一次
qsc_format_module_description() {
	local major="$1"
	local inner="$2"
	local outer="$3"

	if [ -n "$inner" ]; then
		QSC_DESC="[${major} | ${inner}]"
	else
		QSC_DESC="[${major}]"
	fi
	[ -n "$outer" ] || outer="$DESC_INTRO"
	QSC_DESC="${QSC_DESC} ${outer}"
}

qsc_description_lock_acquire() {
	local lock="$DATADIR/.description.lock"
	local owner i
	i=0
	while ! mkdir "$lock" 2>/dev/null; do
		owner="$(cat "$lock/pid" 2>/dev/null | tr -d ' \r\n')"
		case "$owner" in
			""|*[!0-9]*) rm -rf "$lock" 2>/dev/null ;;
			*) kill -0 "$owner" 2>/dev/null || rm -rf "$lock" 2>/dev/null ;;
		esac
		i=$((i + 1))
		[ "$i" -ge 5 ] && return 1
		sleep 1
	done
	printf '%s\n' "$$" >"$lock/pid" 2>/dev/null || {
		rm -rf "$lock" 2>/dev/null
		return 1
	}
	return 0
}

qsc_description_lock_release() {
	local lock="$DATADIR/.description.lock" owner
	owner="$(cat "$lock/pid" 2>/dev/null | tr -d ' \r\n')"
	[ "$owner" = "$$" ] && rm -rf "$lock" 2>/dev/null
}

qsc_write_module_description() {
	local major="$1"
	local inner="$2"
	local outer="$3"
	local prop desc old tmp line found

	prop="$MODDIR/module.prop"
	[ -f "$prop" ] || return 0
	qsc_format_module_description "$major" "$inner" "$outer"
	desc="$QSC_DESC"
	qsc_description_lock_acquire || return 1
	# 取旧值用内建遍历：文案绝大多数时候没变，不值得为一次比对 fork grep+sed
	old=""
	while IFS= read -r line || [ -n "$line" ]; do
		case "$line" in
			description=*) old="${line#description=}"; break ;;
		esac
	done <"$prop"
	if [ "$old" = "$desc" ]; then
		qsc_description_lock_release
		return 0
	fi

	tmp="$prop.tmp.$$"
	found=0
	if ! : >"$tmp"; then
		rm -f "$tmp" 2>/dev/null
		qsc_description_lock_release
		return 1
	fi
	while IFS= read -r line || [ -n "$line" ]; do
		case "$line" in
			description=*)
				if [ "$found" = "0" ]; then
					printf '%s\n' "description=$desc" >>"$tmp" || {
						rm -f "$tmp" 2>/dev/null
						qsc_description_lock_release
						return 1
					}
					found=1
				fi
				;;
			*)
				printf '%s\n' "$line" >>"$tmp" || {
					rm -f "$tmp" 2>/dev/null
					qsc_description_lock_release
					return 1
				}
				;;
		esac
	done <"$prop"
	if [ "$found" = "0" ]; then
		printf '%s\n' "description=$desc" >>"$tmp" || {
			rm -f "$tmp" 2>/dev/null
			qsc_description_lock_release
			return 1
		}
	fi
	if ! mv -f "$tmp" "$prop" 2>/dev/null; then
		rm -f "$tmp" 2>/dev/null
		qsc_description_lock_release
		return 1
	fi
	if ! chmod 0644 "$prop" 2>/dev/null; then
		qsc_description_lock_release
		return 1
	fi
	qsc_description_lock_release
	return 0
}

# 根据运行标志刷新简介。依赖 qsc_switch 已算出的变量（可缺省）。
# 可选环境：module_off battery_level temperature battery_powered
#           full_log current_mode_tag（或读 data/current_mode_tag）
qsc_refresh_module_description() {
	local level temp major inner outer
	local cur_tag cur_mode stop_bits

	# 无待应用更新源时清掉 sticky 误报，否则总开关关闭也一直显示「热更新未完成」
	type qsc_hot_clear_false_fallback >/dev/null 2>&1 &&
		qsc_hot_clear_false_fallback || true

	if ! qsc_description_enabled; then
		qsc_description_restore_static
		return 0
	fi

	level="${battery_level:-}"
	temp="${temperature:-}"

	# 仍有真实更新包时，热更新兜底文案优先于「已关闭」
	if [ -f "$DATADIR/hot_update_fallback_reboot" ]; then
		qsc_write_module_description "$(qsc_t status.title.hot_update_incomplete)" \
			"$(qsc_t status.inner.restart_to_update)" "$(qsc_t status.outer.hot_update)"
		return 0
	fi

	# 还原失败排在最前面：此时充电节点仍停在停充值上，手机充不进电，
	# 是所有状态里最紧急的一个。尤其不能被下面「已关闭」那条提前 return 掉——
	# 关模块时还原失败恰恰是最容易让人找不到原因的情形。
	if [ -f "$DATADIR/resume_fail_hint" ]; then
		qsc_write_module_description "$(qsc_t status.title.error)" \
			"$(qsc_t status.inner.resume_failed)" "$(qsc_t status.outer.resume_failed)"
		return 0
	fi

	if [ -f "$MODDIR/disable" ] || [ "${module_off:-0}" = "1" ] || [ -f "$MODULE_OFF_FLAG" ]; then
		qsc_write_module_description "$(qsc_t status.title.closed)" \
			"$(qsc_t status.inner.module_not_running)" "$(qsc_t status.outer.disabled)"
		return 0
	fi

	if [ ! -f "$BINDIR/qsc_switch.sh" ]; then
		qsc_write_module_description "$(qsc_t status.title.error)" \
			"$(qsc_t status.inner.core_missing)" "$(qsc_t status.outer.reinstall)"
		return 0
	fi

	if [ ! -f "$LIST_SWITCH" ] && [ ! -f "$BINDIR/list_switch.sh" ]; then
		qsc_write_module_description "$(qsc_t status.title.error)" \
			"$(qsc_t status.inner.list_missing)" "$(qsc_t status.outer.reinstall)"
		return 0
	fi

	if [ -f "$DATADIR/no_battery_logged" ] && [ -z "$level" ]; then
		qsc_write_module_description "$(qsc_t status.title.error)" \
			"$(qsc_t status.inner.read_level_failed)" "$(qsc_t status.outer.read_failed)"
		return 0
	fi

	if [ -f "$DATADIR/no_temp_logged" ] && [ -z "$temp" ]; then
		qsc_write_module_description "$(qsc_t status.title.error)" \
			"$(qsc_t status.inner.read_temp_failed)" "$(qsc_t status.outer.read_failed)"
		return 0
	fi

	if [ -f "$DATADIR/no_node_logged" ] && [ ! -f "$DATADIR/power_switch" ]; then
		qsc_write_module_description "$(qsc_t status.title.error)" \
			"$(qsc_t status.inner.stop_node_invalid)" "$(qsc_t status.outer.stop_node_invalid)"
		return 0
	fi

	if [ -f "$DATADIR/stop_fail_hint" ] && [ ! -f "$DATADIR/power_switch" ]; then
		qsc_write_module_description "$(qsc_t status.title.tip)" \
			"$(qsc_t status.inner.stop_uncertain)" "$(qsc_t status.outer.stop_uncertain)"
		return 0
	fi

	# 已停充：区分原因
	if [ -f "$DATADIR/power_switch" ]; then
		stop_bits=""
		[ -f "$DATADIR/battery_switch" ] && stop_bits="$(qsc_t status.inner.battery)"
		if [ -f "$DATADIR/temp_switch" ]; then
			if [ -n "$stop_bits" ]; then
				stop_bits="${stop_bits}+$(qsc_t status.inner.temperature)"
			else
				stop_bits="$(qsc_t status.inner.temperature)"
			fi
		fi
		[ -z "$stop_bits" ] && stop_bits="$(qsc_t status.inner.stop_pending)"

		if [ -n "$level" ] && [ -n "$temp" ]; then
			inner="${stop_bits} ● ${level}% ● ${temp}°C"
		elif [ -n "$level" ]; then
			inner="${stop_bits} ● ${level}%"
		else
			inner="$stop_bits"
		fi

		outer="$(qsc_t status.outer.stopped)"
		if [ -f "$DATADIR/battery_switch" ] && [ -n "$power_start" ]; then
			outer="$(qsc_t status.outer.level_resume "resume_level=$power_start")"
		fi
		if [ -f "$DATADIR/temp_switch" ] && [ -n "$temperature_switch_start" ]; then
			if [ -f "$DATADIR/battery_switch" ]; then
				outer="$(qsc_t status.outer.level_temp_resume "resume_level=$power_start" "resume_temperature=$temperature_switch_start")"
			else
				outer="$(qsc_t status.outer.temp_resume "resume_temperature=$temperature_switch_start")"
			fi
		fi
		qsc_write_module_description "$(qsc_t status.title.stopped)" "$inner" "$outer"
		return 0
	fi

	# 充满再停等待中
	if [ "${full_log:-0}" = "1" ]; then
		inner="$(qsc_t status.inner.battery_100)"
		[ -n "$temp" ] && inner="${inner} ● ${temp}°C"
		qsc_write_module_description "$(qsc_t status.title.full_then_stop)" "$inner" \
			"$(qsc_t status.outer.full_wait)"
		return 0
	fi

	# 未插电
	if [ -z "${battery_powered:-}" ]; then
		if [ -n "$level" ] && [ -n "$temp" ]; then
			inner="${level}% ● ${temp}°C"
		elif [ -n "$level" ]; then
			inner="${level}%"
		else
			inner="$(qsc_t status.inner.wait_plug)"
		fi
		qsc_write_module_description "$(qsc_t status.title.not_charging)" "$inner" \
			"$(qsc_t status.outer.not_charging)"
		return 0
	fi

	# 充电/供电中：按真实 status 区分，避免 MCA「插电 Not charging」也写「充电中」
	cur_tag="$(cat "$DATADIR/current_mode_tag" 2>/dev/null)"
	[ -z "$cur_tag" ] && cur_tag="${current_mode_tag:-}"
	cur_mode="${cur_tag%%:*}"

	if [ -n "$level" ] && [ -n "$temp" ]; then
		inner="${level}% ● ${temp}°C"
	elif [ -n "$level" ]; then
		inner="${level}%"
	else
		inner="$(qsc_t status.inner.powering)"
	fi

	# tr 已去掉空白：用 Notcharging 等形式匹配，勿再写 "Not charging"（SC2221/2222）
	_st="$(printf '%s' "${battery_status:-${QSC_BATTERY_STATUS:-}}" | tr -d ' \r\n')"
	_major="$(qsc_t status.title.charging)"
	case "$_st" in
		4|Notcharging|not_charging|NotCharging) _major="$(qsc_t status.title.powering)" ;;
		5|Full|full) _major="$(qsc_t status.title.full)" ;;
		3|Discharging|discharging) _major="$(qsc_t status.title.plugged)" ;;
		2|Charging|charging) _major="$(qsc_t status.title.charging)" ;;
	esac

	case "$cur_mode" in
		模拟旁路)
			qsc_write_module_description "$(qsc_t status.title.simulated_bypass)" "$inner" \
				"$(qsc_t status.outer.simulated_bypass)"
			;;
		节点旁路)
			qsc_write_module_description "$(qsc_t status.title.node_bypass)" "$inner" \
				"$(qsc_t status.outer.node_bypass)"
			;;
		高温保护)
			qsc_write_module_description "$(qsc_t status.title.temp_protection)" "$inner" \
				"$(qsc_t status.outer.temp_protection)"
			;;
		慢充)
			qsc_write_module_description "$(qsc_t status.title.slow_charging)" "$inner" \
				"$(qsc_t status.outer.slow_charge)"
			;;
		旁路回补)
			qsc_write_module_description "$(qsc_t status.title.bypass_refill)" "$inner" \
				"$(qsc_t status.outer.bypass_refill)"
			;;
		游戏限流)
			qsc_write_module_description "$(qsc_t status.title.game_limit)" "$inner" \
				"$(qsc_t status.outer.game_limit)"
			;;
		一限温控)
			qsc_write_module_description "$(qsc_t status.title.temp_limit_1)" "$inner" \
				"$(qsc_t status.outer.temp_limit_1)"
			;;
		二限温控)
			qsc_write_module_description "$(qsc_t status.title.temp_limit_2)" "$inner" \
				"$(qsc_t status.outer.temp_limit_2)"
			;;
		默认限流)
			qsc_write_module_description "$_major" "$inner" \
				"$(qsc_t status.outer.current_default)"
			;;
		*)
			outer="$(qsc_t status.outer.default)"
			if [ -n "$power_stop" ] && [ "$power_stop" -le 100 ] 2>/dev/null; then
				outer="$(qsc_t status.outer.level_will_stop "stop_level=$power_stop")"
				if [ "${temperature_switch:-0}" = "1" ] && [ -n "$temperature_switch_stop" ]; then
					outer="$(qsc_t status.outer.level_or_temp_will_stop "stop_level=$power_stop" "stop_temperature=$temperature_switch_stop")"
				fi
			elif [ "${temperature_switch:-0}" = "1" ] && [ -n "$temperature_switch_stop" ]; then
				outer="$(qsc_t status.outer.temp_will_stop "stop_temperature=$temperature_switch_stop")"
			fi
			qsc_write_module_description "$_major" "$inner" "$outer"
			;;
	esac
}
