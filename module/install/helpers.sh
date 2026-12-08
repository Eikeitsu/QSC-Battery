#!/system/bin/sh
# install helpers
qsc_abort() {
	ui_print "! $1"
	rm -f /data/adb/qsc/install_auto 2>/dev/null
	if command -v abort >/dev/null 2>&1; then
		abort "$1"
	fi
	exit 1
}

# 安装期产物：zip 内需要，装完 / 热更新覆盖后从模块目录清掉（运行期不用）
qsc_strip_install_ephemeral() {
	_root="${1:-$MODPATH}"
	[ -n "$_root" ] && [ -d "$_root" ] || return 0
	rm -rf "$_root/apk" "$_root/install" "$_root/META-INF" 2>/dev/null || true
	rm -f "$_root/customize.sh" "$_root/QSC-Battery.apk" 2>/dev/null || true
}
# 安装期也走 awk→tmp→mv：Magisk 模块目录上 sed -i 偶发 NUL
qsc_install_conf_set() {
	local file="$1" key="$2" val="$3" tmp
	[ -n "$file" ] && [ -n "$key" ] || return 1
	[ -f "$file" ] || printf '# QSC conf\n' >"$file" 2>/dev/null
	tmp="${file}.set.$$"
	awk -v k="$key" -v v="$val" '
		BEGIN { done=0 }
		{ if (!done && index($0, k "=") == 1) { print k "=" v; done=1 } else print }
		END { if (!done) print k "=" v }
	' "$file" >"$tmp" || { rm -f "$tmp"; return 1; }
	mv -f "$tmp" "$file"
}

qsc_install_conf_delete_keys() {
	local file="$1" tmp
	[ -f "$file" ] || return 0
	shift
	[ "$#" -gt 0 ] || return 0
	tmp="${file}.rm.$$"
	awk -v keys="$*" '
		BEGIN {
			n = split(keys, a, " ")
			for (i = 1; i <= n; i++) if (a[i] != "") del[a[i]] = 1
		}
		{
			eq = index($0, "=")
			if (eq <= 1) { print; next }
			k = substr($0, 1, eq - 1)
			if (!(k in del)) print
		}
	' "$file" >"$tmp" || { rm -f "$tmp"; return 1; }
	mv -f "$tmp" "$file"
}

qsc_conf_value() {
	local file="$1"
	local key="$2"
	local count value
	count="$(grep -c "^${key}=" "$file" 2>/dev/null)"
	[ "$count" = "1" ] || return 1
	value="$(sed -n "s/^${key}=//p" "$file" | tr -d ' \r\n')"
	case "$value" in ""|*[!0-9]*) return 1 ;; esac
	echo "$value"
}

# 允许 0/1/auto 等简短标记（非纯数字）
qsc_conf_token() {
	local file="$1"
	local key="$2"
	local count value
	count="$(grep -c "^${key}=" "$file" 2>/dev/null)"
	[ "$count" = "1" ] || return 1
	value="$(sed -n "s/^${key}=//p" "$file" | tr -d ' \r\n')"
	case "$value" in
		""|*[!0-9A-Za-z._:-]*) return 1 ;;
	esac
	echo "$value"
}

qsc_merge_config() {
	local source="$1"
	local target="$2"
	local merged="${target}.merge.$$"
	local default_power_stop default_power_start default_power_stop_time
	local default_charge_full default_power_reset default_compatibility_mode
	local default_temperature_switch
	local default_temperature_stop default_temperature_start
	local power_stop power_start power_stop_time charge_full power_reset
	local compatibility_mode
	local temperature_switch temperature_stop temperature_start
	local value

	default_power_stop="$(qsc_conf_value "$target" power_stop)" || return 1
	default_power_start="$(qsc_conf_value "$target" power_start)" || return 1
	default_power_stop_time="$(qsc_conf_value "$target" power_stop_time)" || return 1
	default_charge_full="$(qsc_conf_value "$target" charge_full)" || return 1
	default_power_reset="$(qsc_conf_value "$target" power_reset)" || return 1
	default_compatibility_mode="$(qsc_conf_value "$target" compatibility_mode)" || default_compatibility_mode=0
	default_temperature_switch="$(qsc_conf_value "$target" temperature_switch)" || return 1
	default_temperature_stop="$(qsc_conf_value "$target" temperature_switch_stop)" || return 1
	default_temperature_start="$(qsc_conf_value "$target" temperature_switch_start)" || return 1

	power_stop="$default_power_stop"
	power_start="$default_power_start"
	power_stop_time="$default_power_stop_time"
	charge_full="$default_charge_full"
	power_reset="$default_power_reset"
	compatibility_mode="$default_compatibility_mode"
	temperature_switch="$default_temperature_switch"
	temperature_stop="$default_temperature_stop"
	temperature_start="$default_temperature_start"

	value="$(qsc_conf_value "$source" power_stop)" && [ "$value" -ge 1 -a "$value" -le 110 ] && power_stop="$value"
	value="$(qsc_conf_value "$source" power_start)" && [ "$value" -ge 0 -a "$value" -le 109 ] && power_start="$value"
	value="$(qsc_conf_value "$source" power_stop_time)" && [ "$value" -ge 1 -a "$value" -le 3600 ] && power_stop_time="$value"
	value="$(qsc_conf_value "$source" charge_full)" && [ "$value" -le 1 ] && charge_full="$value"
	value="$(qsc_conf_value "$source" power_reset)" && [ "$value" -le 1 ] && power_reset="$value"
	value="$(qsc_conf_value "$source" compatibility_mode)" && [ "$value" -le 1 ] && compatibility_mode="$value"
	value="$(qsc_conf_value "$source" temperature_switch)" && [ "$value" -le 1 ] && temperature_switch="$value"
	value="$(qsc_conf_value "$source" temperature_switch_stop)" && [ "$value" -le 100 ] && temperature_stop="$value"
	value="$(qsc_conf_value "$source" temperature_switch_start)" && [ "$value" -le 100 ] && temperature_start="$value"

	if [ "$power_stop" != "110" ] && [ "$power_stop" -le "$power_start" ]; then
		power_stop="$default_power_stop"
		power_start="$default_power_start"
		ui_print "$(qsc_ti install.merge_invalid_level)"
	fi
	if [ "$temperature_stop" -le "$temperature_start" ]; then
		temperature_stop="$default_temperature_stop"
		temperature_start="$default_temperature_start"
		ui_print "$(qsc_ti install.merge_invalid_temp)"
	fi

	cp -f "$target" "$merged" 2>/dev/null || return 1
	qsc_install_conf_set "$merged" power_stop "$power_stop" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" power_start "$power_start" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" power_stop_time "$power_stop_time" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" charge_full "$charge_full" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" power_reset "$power_reset" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" compatibility_mode "$compatibility_mode" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" temperature_switch "$temperature_switch" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" temperature_switch_stop "$temperature_stop" || { rm -f "$merged"; return 1; }
	qsc_install_conf_set "$merged" temperature_switch_start "$temperature_start" || { rm -f "$merged"; return 1; }

	# —— 保留更新策略 ——
	# 核心策略：从旧配置迁入（停充相关）；省电/通知键由 qsc_merge_side_confs 处理
	_core_migrated=0
	for _nk in wireless_policy history_enable history_interval_sec \
		app_stop app_stop_list chart_show \
		switch_batch_blind switch_hard_verify unplug_restore \
		charge_full_mode charge_full_wait_sec; do
		_nv="$(sed -n "s/^${_nk}=//p" "$source" 2>/dev/null | head -n1 | tr -d '\r')"
		[ -n "$_nv" ] || continue
		case "$_nk" in
			wireless_policy)
				case "$_nv" in same|ignore) ;; *) continue ;; esac
				;;
			history_enable|app_stop|chart_show|switch_batch_blind|switch_hard_verify|unplug_restore)
				case "$_nv" in 0|1) ;; *) continue ;; esac
				;;
			charge_full_mode)
				case "$_nv" in current|time|auto) ;; *) continue ;; esac
				;;
			charge_full_wait_sec)
				case "$_nv" in ""|*[!0-9]*) continue ;; esac
				[ "$_nv" -ge 60 ] 2>/dev/null && [ "$_nv" -le 3600 ] 2>/dev/null || continue
				;;
			history_interval_sec)
				case "$_nv" in ""|*[!0-9]*) continue ;; esac
				[ "$_nv" -ge 15 ] 2>/dev/null && [ "$_nv" -le 600 ] 2>/dev/null || continue
				;;
			app_stop_list)
				case "$_nv" in *[!A-Za-z0-9._,]* ) continue ;; esac
				;;
		esac
		qsc_install_conf_set "$merged" "$_nk" "$_nv"
		_core_migrated=$((_core_migrated + 1))
	done

	ui_print "$(qsc_ti install.merge_core_kept)"
	[ "$_core_migrated" -gt 0 ] && ui_print "$(qsc_ti install.merge_runtime_preferences "count=$_core_migrated")"

	# 迁移用户自定义供电开关与停充时段（多行）；跳过策略类节点以免闪充
	qsc_install_conf_delete_keys "$merged" \
		power_switch power_stop_schedule notify_quiet_schedule night_schedule \
		stop_hold_wakelock notify_charge_event notify_charge_kinds notify_power_status \
		low_batt_warn low_batt_shutdown low_batt_shutdown_delay_sec \
		low_batt_shutdown_min_uptime_sec low_batt_temp_shutdown shut_down
	if grep -q '^power_switch=' "$source" 2>/dev/null; then
		kept_ps=0
		skip_ps=0
		while IFS= read -r _ps_line || [ -n "$_ps_line" ]; do
			[ -n "$_ps_line" ] || continue
			case "$_ps_line" in
				*night_charging*|*cool_mode*|*batt_protect*|*smart_charging*|*adapter_cc_mode*|*step_charging*|*restrict_chg*|*restricted_charging*|*charge_control_*)
					skip_ps=$((skip_ps + 1))
					continue
					;;
			esac
			echo "$_ps_line" >>"$merged"
			kept_ps=$((kept_ps + 1))
		done <<EOF
$(grep '^power_switch=' "$source" 2>/dev/null)
EOF
		if [ "$kept_ps" -gt 0 ]; then
			ui_print "$(qsc_ti install.merge_power_switch_kept "count=$kept_ps")"
		fi
		if [ "$skip_ps" -gt 0 ]; then
			ui_print "$(qsc_ti install.merge_power_switch_skipped "count=$skip_ps")"
		fi
	fi
	if grep -q '^power_stop_schedule=' "$source" 2>/dev/null; then
		grep '^power_stop_schedule=' "$source" >>"$merged" 2>/dev/null
		ui_print "$(qsc_ti install.merge_schedule)"
	fi
	mv -f "$merged" "$target"
}

# 把旧 config.conf / 旧 side conf 中的省电与通知键写入新模板
qsc_merge_side_confs() {
	local source="$1" root="$2"
	local power="$root/config/power.conf"
	local notify="$root/config/notify.conf"
	local old_power="${source%.conf}.power.conf"
	local k v
	[ -f "$power" ] || return 0
	[ -f "$notify" ] || return 0
	[ -f "$source" ] || return 0

	# 持锁 / 简介 / 守护：从旧主 conf 或旧 power 迁入（不迁 loop 间隔，保留新版省电默认）
	for k in stop_hold_wakelock description_enable native_daemon native_impl; do
		v="$(sed -n "s/^${k}=//p" "$source" 2>/dev/null | head -n1 | tr -d ' \r\n')"
		[ -n "$v" ] || continue
		qsc_install_conf_set "$power" "$k" "$v"
	done

	for k in notify_charge_event notify_charge_kinds notify_power_status \
		low_batt_warn low_batt_shutdown low_batt_shutdown_delay_sec \
		low_batt_shutdown_min_uptime_sec low_batt_temp_shutdown; do
		v="$(sed -n "s/^${k}=//p" "$source" 2>/dev/null | head -n1 | tr -d ' \r\n')"
		[ -n "$v" ] || continue
		qsc_install_conf_set "$notify" "$k" "$v"
	done
	# 旧 shut_down → low_batt_shutdown
	_sd="$(sed -n 's/^shut_down=//p' "$source" 2>/dev/null | head -n1 | tr -d ' \r\n')"
	if [ -n "$_sd" ] && [ "$_sd" != "0" ]; then
		if grep -q '^low_batt_shutdown=' "$notify" 2>/dev/null; then
			_cur="$(sed -n 's/^low_batt_shutdown=//p' "$notify" 2>/dev/null | head -n1 | tr -d ' \r\n')"
			[ "$_cur" = "0" ] || [ -z "$_cur" ] &&
				qsc_install_conf_set "$notify" low_batt_shutdown "$_sd"
		else
			echo "low_batt_shutdown=${_sd}" >>"$notify"
		fi
	fi
	if grep -q '^notify_quiet_schedule=' "$source" 2>/dev/null; then
		qsc_install_conf_delete_keys "$notify" notify_quiet_schedule
		grep '^notify_quiet_schedule=' "$source" >>"$notify" 2>/dev/null
		ui_print "$(qsc_ti install.merge_quiet_schedule)"
	fi
	ui_print "$(qsc_ti install.merge_side_configs)"
}
