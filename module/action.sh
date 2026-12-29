#!/system/bin/sh
# Action：开头一轮音量二选一；超时默认刷新状态。
#   音量上 / 超时 → 短状态刷新
#   音量下       → 再选：音量上诊断 / 音量下测开关（须插电）
# Magisk / 官方 KSU / APatch 通常可跑完；SukiSU 约 10s 总时长，故测开关走快速模式。
# 改阈值 / 软开关 → WebUI。

MODDIR=${0%/*}
[ -f "$MODDIR/bin/lib/i18n.sh" ] && . "$MODDIR/bin/lib/i18n.sh"

if type qsc_t >/dev/null 2>&1; then
	qsc_t action.banner
else
	echo "======== Charge control · Action ========"
fi

if [ ! -f "$MODDIR/bin/common.sh" ]; then
	if type qsc_t >/dev/null 2>&1; then
		qsc_t action.error_common_missing
	else
		echo "[Error] bin/common.sh is missing; reinstall the module"
	fi
	exit 1
fi

. "$MODDIR/bin/common.sh"
mkdir -p "$DATADIR" 2>/dev/null

if [ ! -f "$LIBDIR/keys.sh" ]; then
	qsc_t action.error_keys_missing
	exit 1
fi
# shellcheck disable=SC1090
. "$LIBDIR/keys.sh"

qsc_t action.prompt_up
qsc_t action.prompt_down
qsc_t action.prompt_timeout_refresh

qsc_volume_choice 5
_vol_rc=$?

# Action「测开关」必须确认线真在：只认 online / UCSI / VBUS / 类型 / MCA 适配器 / 非放电大电流。
# 不用 qsc_ps_plugged 软路径（MCA 粘 present + Not charging 会在未插电时误报已插电）。
# K90U 未插电：usb present/online=0，但 battery |I| 仍可达 150mA+ 且 Discharging——电流项已否决放电。
qsc_action_is_plugged() {
	local o
	for o in /sys/class/power_supply/usb/online \
		/sys/class/power_supply/qc_usb/online \
		/sys/class/power_supply/wireless/online \
		/sys/class/power_supply/ac/online \
		/sys/class/power_supply/battery/charger_online; do
		[ -e "$o" ] || continue
		[ "$(cat "$o" 2>/dev/null | tr -d ' \r\n')" = "1" ] && return 0
	done
	for o in /sys/class/power_supply/ucsi*/online \
		/sys/class/power_supply/ucsi-source-psy*/online; do
		[ -e "$o" ] || continue
		[ "$(cat "$o" 2>/dev/null | tr -d ' \r\n')" = "1" ] && return 0
	done
	if type qsc_ps_vbus_live >/dev/null 2>&1 && qsc_ps_vbus_live; then
		return 0
	fi
	if type qsc_ps_type_live >/dev/null 2>&1 && qsc_ps_type_live; then
		return 0
	fi
	if type qsc_ps_mca_adapter_live >/dev/null 2>&1 && qsc_ps_mca_adapter_live; then
		return 0
	fi
	# 仅非 Discharging 的大电流（已在 qsc_ps_charging_current_live 内否决放电）
	if type qsc_ps_charging_current_live >/dev/null 2>&1 && qsc_ps_charging_current_live; then
		return 0
	fi
	return 1
}

qsc_action_refresh() {
	qsc_t action.header_status

	chmod 0755 "$BINDIR"/*.sh 2>/dev/null
	[ -d "$BINDIR/lib" ] && chmod 0755 "$BINDIR/lib"/*.sh 2>/dev/null
	[ -f "$CONF" ] && chmod 0644 "$CONF" 2>/dev/null
	[ -f "$CURRENT_CONF" ] && chmod 0644 "$CURRENT_CONF" 2>/dev/null
	if [ -d "$MODDIR/webroot" ]; then
		chmod 0755 "$MODDIR/webroot" "$MODDIR/webroot"/js "$MODDIR/webroot"/css 2>/dev/null
		chmod 0644 "$MODDIR/webroot"/*.* "$MODDIR/webroot"/js/* "$MODDIR/webroot"/css/* 2>/dev/null
	fi

	_ver=$(grep '^version=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2-)
	[ -n "$_ver" ] && qsc_t action.version "version=$_ver"

	if [ ! -f "$BINDIR/qsc_switch.sh" ]; then
		qsc_t action.module_script_missing
	elif [ -f "$MODDIR/disable" ]; then
		qsc_t action.module_disabled
	elif [ -f "$MODULE_OFF_FLAG" ]; then
		qsc_t action.module_soft_off
	else
		qsc_t action.module_enabled
	fi

	_cap=""
	_temp_c=""
	_batt_st=""
	if type qsc_battery_snapshot_read >/dev/null 2>&1 && qsc_battery_snapshot_read; then
		_cap="$QSC_BATTERY_LEVEL"
		_temp_raw="$QSC_BATTERY_TEMP"
		case "$QSC_BATTERY_STATUS" in
			2) _batt_st=Charging ;;
			3) _batt_st=Discharging ;;
			4) _batt_st="Not charging" ;;
			5) _batt_st=Full ;;
			*) _batt_st="$QSC_BATTERY_STATUS" ;;
		esac
		case "$_temp_raw" in
			""|*[!0-9-]*) _temp_c="" ;;
			*)
				# snapshot 温度多为十分之一度整数；>200 视为需 /10
				if [ "$_temp_raw" -gt 200 ] 2>/dev/null; then
					_temp_c=$((_temp_raw / 10))
				else
					_temp_c="$_temp_raw"
				fi
				;;
		esac
	else
		_cap=$(cat /sys/class/power_supply/battery/capacity 2>/dev/null | tr -d ' \r\n')
		_temp_raw=$(cat /sys/class/power_supply/battery/temp 2>/dev/null | tr -d ' \r\n')
		_batt_st=$(cat /sys/class/power_supply/battery/status 2>/dev/null | tr -d ' \r\n')
		case "$_temp_raw" in
			""|*[!0-9-]*) _temp_c="" ;;
			*)
				if type qsc_normalize_temperature >/dev/null 2>&1; then
					_temp_c="$(qsc_normalize_temperature "$_temp_raw" battery/temp 2>/dev/null)" || _temp_c=""
				else
					_temp_c=$((_temp_raw / 10))
				fi
				;;
		esac
	fi
	_curr=$(cat /sys/class/power_supply/battery/current_now 2>/dev/null | tr -d ' \r\n')

	_live=""
	[ -n "$_cap" ] && _live="$(qsc_t status.inner.battery) ${_cap}%"
	[ -n "$_temp_c" ] && _live="${_live}${_live:+ · }${_temp_c}°C"
	[ -n "$_batt_st" ] && _live="${_live}${_live:+ · }${_batt_st}"
	[ -n "$_live" ] && qsc_t action.battery "battery=$_live"
	if qsc_action_is_plugged; then
		qsc_t action.power_connected
	fi
	if [ -n "$_curr" ]; then
		case "$_curr" in
			*[!0-9-]*) ;;
			*) qsc_t action.current "current=$((_curr / 1000))" ;;
		esac
	fi

	qsc_battery_info_echo

	if [ -f "$DATADIR/power_switch" ]; then
		_why=""
		[ -f "$DATADIR/battery_switch" ] && _why="$(qsc_t status.inner.battery)"
		if [ -f "$DATADIR/temp_switch" ]; then
			[ -n "$_why" ] && _why="${_why}+$(qsc_t status.inner.temperature)" || _why="$(qsc_t status.inner.temperature)"
		fi
		if [ -n "$_why" ]; then
			qsc_t action.stop_state_yes_reason "reason=$_why"
		else
			qsc_t action.stop_state_yes
		fi
	elif [ -f "$MODULE_OFF_FLAG" ] || [ -f "$MODDIR/disable" ]; then
		qsc_t action.stop_state_na
	else
		qsc_t action.stop_state_no
	fi
	[ -f "$DATADIR/no_node_logged" ] && qsc_t action.warning_no_node
	[ -f "$DATADIR/stop_fail_hint" ] && qsc_t action.warning_stop_maybe_failed
	[ -f "$MODDIR/webroot/index.html" ] || qsc_t action.webui_missing

	_conf_get() {
		local v
		v="$(sed -n "s/^$1=//p" "$CONF" 2>/dev/null | head -n1 | tr -d ' \r')"
		[ -n "$v" ] && { echo "$v"; return 0; }
		[ -n "${POWER_CONF:-}" ] && [ -f "$POWER_CONF" ] &&
			sed -n "s/^$1=//p" "$POWER_CONF" 2>/dev/null | head -n1 | tr -d ' \r'
	}
	if [ -f "$CONF" ] || [ -f "${POWER_CONF:-}" ]; then
		_ps=$(_conf_get power_stop)
		_pt=$(_conf_get power_start)
		_ts=$(_conf_get temperature_switch)
		_tst=$(_conf_get temperature_switch_stop)
		_tsr=$(_conf_get temperature_switch_start)
		_cm=$(_conf_get compatibility_mode)
		qsc_t action.stop_resume "stop=${_ps:-?}" "resume=${_pt:-?}"
		if [ "$_ts" = "1" ]; then
			qsc_t action.temp_stop "stop=${_tst:-?}" "resume=${_tsr:-?}"
		fi
		[ "$_cm" = "1" ] && qsc_t action.compatibility_on
	else
		qsc_t action.config_missing
	fi

	if [ -f "$CURRENT_CONF" ]; then
		_cc=$(qsc_jsonc_get "$CURRENT_CONF" current_control 2>/dev/null)
		if [ "$_cc" = "1" ]; then
			qsc_t action.current_control_on
		else
			qsc_t action.current_control_off
		fi
	fi

	if [ -f "$DEVICE_PROFILE" ]; then
		_mca=$(qsc_profile_get mca 2>/dev/null)
		_pref=$(qsc_profile_get preferred_switch 2>/dev/null)
		[ -n "$_mca" ] && echo "MCA: $_mca"
		if [ -n "$_pref" ]; then
			qsc_t action.preferred_switch "switch=${_pref##*/}"
		else
			qsc_t action.preferred_switch_untested
		fi
	else
		qsc_t action.profile_missing
	fi

	battery_level="$_cap"
	temperature="$_temp_c"
	[ -f "$MODULE_OFF_FLAG" ] || [ -f "$MODDIR/disable" ] && module_off=1
	command -v qsc_refresh_module_description >/dev/null 2>&1 && \
		qsc_refresh_module_description >/dev/null 2>&1

	qsc_t action.header_info
	qsc_t action.help_log "log_file=$LOG_FILE"
	qsc_t action.help_diagnose "diagnose_script=$BINDIR/diagnose.sh"
	[ -f "$BINDIR/xp_bus_check.sh" ] && qsc_t action.help_xp_bus "xp_bus_script=$BINDIR/xp_bus_check.sh"
	[ -f "$BINDIR/test_switch.sh" ] && qsc_t action.help_full_test "test_script=$BINDIR/test_switch.sh"
	[ -f "$BINDIR/detect_device.sh" ] && qsc_t action.help_redetect "detect_script=$BINDIR/detect_device.sh"
	qsc_t action.help_upgrade
	qsc_t action.help_daily
}

qsc_action_diagnose() {
	qsc_t action.header_diagnose
	if [ ! -f "$BINDIR/diagnose.sh" ]; then
		qsc_t action.diagnose_missing
		return 1
	fi
	chmod 0755 "$BINDIR/diagnose.sh" 2>/dev/null
	qsc_t action.diagnose_generating
	_mca_rt=$(cat /sys/devices/platform/soc/soc:mca_business_charger/real_type 2>/dev/null | tr -d ' \r\n')
	_mca_pm=$(cat /sys/devices/platform/soc/soc:mca_business_charger/power_max 2>/dev/null | tr -d ' \r\n')
	qsc_t action.reference \
		"status=$(cat /sys/class/power_supply/battery/status 2>/dev/null | tr -d ' \r\n')" \
		"present=$(cat /sys/class/power_supply/usb/present 2>/dev/null | tr -d ' \r\n')" \
		"online=$(cat /sys/class/power_supply/usb/online 2>/dev/null | tr -d ' \r\n')" \
		"type=$(cat /sys/class/power_supply/usb/real_type 2>/dev/null | tr -d ' \r\n')" \
		"mca_type=${_mca_rt:-?}" "power_max=${_mca_pm:-?}"
	sh "$BINDIR/diagnose.sh"
	_diag_rc=$?
	if [ "$_diag_rc" -eq 0 ] 2>/dev/null; then
		qsc_t action.diagnose_done
	fi
	return "$_diag_rc"
}

qsc_action_test_switch() {
	qsc_t action.header_switch_test
	if ! qsc_action_is_plugged; then
		qsc_t action.switch_test_not_plugged
		qsc_t action.switch_test_plug_hint
		return 1
	fi
	if [ ! -f "$BINDIR/test_switch.sh" ]; then
		qsc_t action.switch_test_missing
		return 1
	fi
	chmod 0755 "$BINDIR/test_switch.sh" 2>/dev/null
	# Action 快速模式后台跑，避免管理器超时杀进程
	qsc_t action.switch_test_fast
	qsc_t action.switch_test_paths "status_file=$DATADIR/switch_test_status" "log_file=$DATADIR/switch_test.log"
	qsc_t action.full_test "test_script=$BINDIR/test_switch.sh"
	QSC_TEST_MAX=12 sh "$BINDIR/test_switch_bg.sh"
	sleep 1
	[ -f "$DATADIR/switch_test_status" ] && qsc_t action.switch_test_current \
		"status=$(cat "$DATADIR/switch_test_status" 2>/dev/null)"
	return 0
}

# 音量下二级：上=诊断，下=测开关；超时默认诊断（只读）
qsc_action_tools_menu() {
	qsc_t action.header_tools
	qsc_t action.tools_up
	qsc_t action.tools_down
	qsc_t action.tools_timeout
	qsc_volume_choice 5
	case $? in
		1)
			qsc_t action.selected_switch_test
			qsc_action_test_switch
			;;
		0)
			qsc_t action.selected_diagnose
			qsc_action_diagnose
			;;
		*)
			qsc_t action.timeout_diagnose
			qsc_action_diagnose
			;;
	esac
}

case "$_vol_rc" in
	1)
		qsc_t action.selected_tools
		qsc_action_tools_menu
		;;
	0)
		qsc_t action.selected_refresh
		qsc_action_refresh
		;;
	*)
		qsc_t action.timeout_refresh
		qsc_action_refresh
		;;
esac

qsc_t action.end
