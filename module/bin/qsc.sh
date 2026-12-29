#!/system/bin/sh
# QSC-Battery 统一 CLI
# 用法：
#   /data/adb/qsc/bin/qsc <命令> …
#   sh /data/adb/modules/QSC_Battery/bin/qsc.sh <命令> …

MODDIR="${MODDIR:-/data/adb/modules/QSC_Battery}"
BINDIR="$MODDIR/bin"

if [ -f "$BINDIR/common.sh" ]; then
	# shellcheck disable=SC1090
	. "$BINDIR/common.sh"
else
	echo "错误：找不到 common.sh（模块是否已安装？）" >&2
	exit 1
fi

# 允许 CLI 改写的单行配置键（与 apps/webui/APP 常用项对齐）
QSC_CLI_CONF_KEYS="power_stop power_start power_stop_time charge_full charge_full_mode charge_full_wait_sec power_reset unplug_restore compatibility_mode shut_down low_batt_warn low_batt_shutdown low_batt_shutdown_delay_sec low_batt_shutdown_min_uptime_sec low_batt_temp_shutdown loop_interval_maintain_sec switch_verify_sec switch_batch_blind switch_hard_verify wireless_policy app_stop app_stop_list history_enable history_interval_sec description_enable temperature_switch temperature_switch_stop temperature_switch_start notify_power_status notify_charge_event native_daemon native_impl"

qsc_cli_usage() {
	cat <<EOF
QSC-Battery CLI

用法: /data/adb/qsc/bin/qsc <命令> [参数]
      （等价于 sh $BINDIR/qsc.sh <命令>）

命令:
  status [--raw]   (st)       电池/模块状态
  on / off / toggle           软开关（data/module_off）
  config list|get|set         (cfg / conf) 配置读写
  log [行数]                  运行日志尾部（默认 40）
  events [行数]               充电事件尾部（默认 40）
  stats                       省电证据：service_power_stats / 驻停总结
  diagnose         (diag)     诊断 → /sdcard/qsc_diagnose.txt
  diagnostic on|off|status    开关 data/diagnostic_on（省电统计）
  debug on|off|status         开关 data/debug_on（详细排障日志，约 2s 生效）
  test-switch      (test)     开关可逆测试（需插电）
  detect                      重新探测设备档案
  daemon <子命令...>          转交 qscd_fetch（status|check|install|use|remove）
  version          (ver, -v)  模块版本
  help             (-h)       显示本帮助

入口: /data/adb/qsc/bin/qsc（不挂 system）

示例:
  /data/adb/qsc/bin/qsc st
  /data/adb/qsc/bin/qsc cfg set power_stop 80
  /data/adb/qsc/bin/qsc stats
  /data/adb/qsc/bin/qsc diagnostic on
  /data/adb/qsc/bin/qsc debug on
EOF
}

qsc_cli_suggest() {
	local bad="$1"
	case "$bad" in
		stat*|Sta*|STATUS) printf 'status' ;;
		st) printf 'status' ;;
		cfg*|conf*|CFG*) printf 'config' ;;
		diag*) printf 'diagnose' ;;
		test*) printf 'test-switch' ;;
		pow*|park*|metr*) printf 'stats' ;;
		ver*) printf 'version' ;;
		hel*|-\?) printf 'help' ;;
		*) printf 'help' ;;
	esac
}

qsc_cli_stats() {
	local f
	echo "=== 省电证据 ==="
	if [ -f "$DATADIR/park_last_summary" ]; then
		echo "最近驻停总结:"
		cat "$DATADIR/park_last_summary" 2>/dev/null
		echo
	else
		echo "最近驻停总结: （尚无；息屏/夜间/深睡退出后会出现）"
		echo
	fi
	f="$DATADIR/service_power_stats"
	if [ -f "$f" ]; then
		echo "service_power_stats:"
		cat "$f" 2>/dev/null
	else
		echo "service_power_stats: （无；请 qsc diagnostic on 后等待心跳）"
	fi
	if [ -f "$DATADIR/diagnostic_on" ]; then
		echo
		echo "诊断采样: 开（rm $DATADIR/diagnostic_on 可关）"
	else
		echo
		echo "诊断采样: 关（qsc diagnostic on 开启）"
	fi
	if [ -f "$DATADIR/service_metrics" ]; then
		echo
		echo "service_metrics:"
		cat "$DATADIR/service_metrics" 2>/dev/null
	fi
}

qsc_cli_diagnostic() {
	local sub="${1:-status}"
	mkdir -p "$DATADIR" 2>/dev/null
	case "$sub" in
		on|1|enable)
			: >"$DATADIR/diagnostic_on"
			echo "已开启 diagnostic_on（心跳写 service_power_stats；测完请 off）"
			;;
		off|0|disable)
			rm -f "$DATADIR/diagnostic_on"
			echo "已关闭 diagnostic_on"
			;;
		status|st|"")
			if [ -f "$DATADIR/diagnostic_on" ]; then
				echo "diagnostic_on: 开"
			else
				echo "diagnostic_on: 关"
			fi
			;;
		*)
			echo "用法: diagnostic on|off|status" >&2
			return 2
			;;
	esac
}

qsc_cli_debug() {
	local sub="${1:-status}"
	mkdir -p "$DATADIR" 2>/dev/null
	case "$sub" in
		on|1|enable)
			: >"$DATADIR/debug_on"
			# 清进程内缓存提示：下一轮热路径约 2s 内重读文件
			echo "已开启 debug_on（详细排障写入 log.log；约 2s 内生效；测完请 off）"
			;;
		off|0|disable)
			rm -f "$DATADIR/debug_on"
			echo "已关闭 debug_on"
			;;
		status|st|"")
			if [ -f "$DATADIR/debug_on" ]; then
				echo "debug_on: 开"
			else
				echo "debug_on: 关"
			fi
			;;
		*)
			echo "用法: debug on|off|status" >&2
			return 2
			;;
	esac
}

qsc_cli_version() {
	local ver code
	ver="$(grep '^version=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2-)"
	code="$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2-)"
	echo "QSC-Battery ${ver:-?} (versionCode ${code:-?})"
	echo "MODDIR=$MODDIR"
}

qsc_cli_is_on() {
	[ ! -f "$MODULE_OFF_FLAG" ] && [ ! -f "$MODDIR/disable" ]
}

qsc_cli_snap_kv() {
	# $1=key from snapshot print lines
	printf '%s\n' "$2" | sed -n "s/^$1=//p" | head -n1 | tr -d '\r'
}

qsc_cli_status_human() {
	local snap level temp st plugged off stopped ver curr volt
	if command -v qsc_battery_snapshot_print >/dev/null 2>&1; then
		snap="$(qsc_battery_snapshot_print 2>/dev/null)"
	else
		snap="$(
			echo "level=$(cat /sys/class/power_supply/battery/capacity 2>/dev/null)"
			echo "temp=$(qsc_normalize_temperature "$(cat /sys/class/power_supply/battery/temp 2>/dev/null)" battery/temp)"
			echo "status=$(cat /sys/class/power_supply/battery/status 2>/dev/null)"
			echo "powered=$(cat /sys/class/power_supply/battery/online 2>/dev/null)"
		)"
	fi
	level="$(qsc_cli_snap_kv level "$snap")"
	temp="$(qsc_cli_snap_kv temp "$snap")"
	st="$(qsc_cli_snap_kv status "$snap")"
	plugged="$(qsc_cli_snap_kv powered "$snap")"
	[ -z "$plugged" ] && plugged="$(qsc_cli_snap_kv plugged "$snap")"
	if [ -f "$MODULE_OFF_FLAG" ] || [ -f "$MODDIR/disable" ]; then off=1; else off=0; fi
	if [ -f "$DATADIR/power_switch" ]; then stopped=1; else stopped=0; fi
	ver="$(grep '^version=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2-)"
	curr="$(cat /sys/class/power_supply/battery/current_now 2>/dev/null | tr -d ' \r\n')"
	volt="$(cat /sys/class/power_supply/battery/voltage_now 2>/dev/null | tr -d ' \r\n')"

	echo "模块: ${ver:-?}  控制: $([ "$off" = "1" ] && echo 关 || echo 开)  停充标记: $([ "$stopped" = "1" ] && echo 是 || echo 否)"
	echo "电量: ${level:-?}%"
	echo "温度: ${temp:-?}"
	echo "状态: ${st:-?}  插电: ${plugged:-?}"
	echo "电流: ${curr:-?} uA  电压: ${volt:-?} uV"
	if [ -f "$CONF" ]; then
		echo "停充/恢复: $(grep '^power_stop=' "$CONF" 2>/dev/null | cut -d= -f2- | tr -d '\r')% → $(grep '^power_start=' "$CONF" 2>/dev/null | cut -d= -f2- | tr -d '\r')%"
	fi
}

qsc_cli_conf_is_allowed() {
	local key="$1" k
	for k in $QSC_CLI_CONF_KEYS; do
		[ "$k" = "$key" ] && return 0
	done
	return 1
}

# 通知/低电键落 notify.conf；省电部分键落 power.conf；其余主 conf
qsc_cli_conf_file_for() {
	local key="$1"
	case "$key" in
		notify_charge_event|notify_power_status|low_batt_warn|low_batt_shutdown|low_batt_shutdown_delay_sec|low_batt_shutdown_min_uptime_sec|low_batt_temp_shutdown)
			echo "${NOTIFY_CONF:-$CONFDIR/notify.conf}"
			;;
		native_daemon|native_impl|description_enable)
			echo "${POWER_CONF:-$CONFDIR/power.conf}"
			;;
		shut_down)
			# 旧键写入时落到 notify 的 low_batt_shutdown 语义文件
			echo "${NOTIFY_CONF:-$CONFDIR/notify.conf}"
			;;
		*)
			echo "$CONF"
			;;
	esac
}

qsc_cli_conf_get() {
	local key="$1" line file
	[ -n "$key" ] || {
		echo "用法: config get <键>" >&2
		return 2
	}
	file="$(qsc_cli_conf_file_for "$key")"
	[ -f "$file" ] || file="$CONF"
	[ -f "$file" ] || {
		echo "错误：无配置文件" >&2
		return 1
	}
	# shut_down 别名读 low_batt_shutdown
	if [ "$key" = "shut_down" ]; then
		line="$(grep '^low_batt_shutdown=' "$file" 2>/dev/null | head -n1)"
		[ -z "$line" ] && line="$(grep '^shut_down=' "$CONF" 2>/dev/null | head -n1)"
	else
		line="$(grep "^${key}=" "$file" 2>/dev/null | head -n1)"
		[ -z "$line" ] && [ "$file" != "$CONF" ] &&
			line="$(grep "^${key}=" "$CONF" 2>/dev/null | head -n1)"
	fi
	if [ -z "$line" ]; then
		echo "(未设置)"
		return 1
	fi
	echo "${line#*=}" | tr -d '\r'
}

qsc_cli_conf_set() {
	local key="$1" val="$2" tmp file write_key
	[ -n "$key" ] || {
		echo "用法: config set <键> <值>" >&2
		return 2
	}
	# 允许空字符串值以外：至少传入了第二个参数位置
	[ "$#" -ge 2 ] || {
		echo "用法: config set <键> <值>" >&2
		return 2
	}
	case "$val" in
		*=*)
			echo "错误：值不能含 '='" >&2
			return 2
			;;
	esac
	qsc_cli_conf_is_allowed "$key" || {
		echo "错误：不允许写入键 '$key'（见 config list）" >&2
		return 2
	}
	write_key="$key"
	[ "$key" = "shut_down" ] && write_key="low_batt_shutdown"
	file="$(qsc_cli_conf_file_for "$key")"
	mkdir -p "$(dirname "$file")" "$DATADIR" 2>/dev/null
	[ -f "$file" ] || printf '# QSC conf\n' >"$file" 2>/dev/null
	tmp="$DATADIR/.qsc_cli_conf.$$"
	awk -v k="$write_key" -v v="$val" '
		BEGIN { done=0 }
		{
			if (!done && $0 ~ ("^" k "=")) {
				print k "=" v
				done=1
			} else print
		}
		END { if (!done) print k "=" v }
	' "$file" >"$tmp" || {
		rm -f "$tmp"
		return 1
	}
	mv -f "$tmp" "$file" || {
		rm -f "$tmp"
		echo "错误：写入失败" >&2
		return 1
	}
	touch "$DATADIR/conf_reload_req" 2>/dev/null
	echo "已设置 $write_key=$val"
}

qsc_cli_conf_list() {
	local k cur file
	for k in $QSC_CLI_CONF_KEYS; do
		file="$(qsc_cli_conf_file_for "$k")"
		if [ "$k" = "shut_down" ]; then
			cur="$(grep '^low_batt_shutdown=' "$file" 2>/dev/null | head -n1 | cut -d= -f2- | tr -d '\r')"
		else
			cur="$(grep "^${k}=" "$file" 2>/dev/null | head -n1 | cut -d= -f2- | tr -d '\r')"
		fi
		[ -n "$cur" ] || cur="(未设置)"
		printf '%s=%s\n' "$k" "$cur"
	done
}

qsc_cli_tail() {
	local file="$1" n="${2:-40}"
	[ -f "$file" ] || {
		echo "(无文件: $file)" >&2
		return 1
	}
	case "$n" in
		""|*[!0-9]*) n=40 ;;
	esac
	tail -n "$n" "$file" 2>/dev/null || busybox tail -n "$n" "$file" 2>/dev/null
}

cmd="${1:-help}"
[ "$#" -gt 0 ] && shift

case "$cmd" in
	help|-h|--help) qsc_cli_usage ;;
	version|-v|--version|ver) qsc_cli_version ;;
	status|st)
		case "${1:-}" in
			--raw) sh "$BINDIR/qsc_status.sh" ;;
			*) qsc_cli_status_human ;;
		esac
		;;
	on)
		rm -f "$MODULE_OFF_FLAG"
		echo "已开启充电控制"
		;;
	off)
		mkdir -p "$DATADIR"
		: >"$MODULE_OFF_FLAG"
		echo "已关闭充电控制（软开关；模块仍安装）"
		;;
	toggle)
		if qsc_cli_is_on; then
			mkdir -p "$DATADIR"
			: >"$MODULE_OFF_FLAG"
			echo "已关闭充电控制"
		else
			rm -f "$MODULE_OFF_FLAG"
			echo "已开启充电控制"
		fi
		;;
	config|cfg|conf)
		sub="${1:-}"
		[ -n "$sub" ] && shift
		case "$sub" in
			list|ls) qsc_cli_conf_list ;;
			get) qsc_cli_conf_get "$1" ;;
			set) qsc_cli_conf_set "$1" "$2" ;;
			*)
				echo "用法: config list|get <键>|set <键> <值>（缩写 cfg/conf）" >&2
				exit 2
				;;
		esac
		;;
	log) qsc_cli_tail "$LOG_FILE" "${1:-40}" ;;
	events) qsc_cli_tail "$DATADIR/charge_events.log" "${1:-40}" ;;
	stats|power-stats|park)
		qsc_cli_stats
		;;
	diagnose|diag)
		[ -f "$BINDIR/diagnose.sh" ] || {
			echo "缺少 diagnose.sh" >&2
			exit 1
		}
		sh "$BINDIR/diagnose.sh"
		;;
	diagnostic|diagnostics)
		qsc_cli_diagnostic "${1:-status}"
		;;
	debug|dbg)
		qsc_cli_debug "${1:-status}"
		;;
	test-switch|test_switch|test)
		[ -f "$BINDIR/test_switch.sh" ] || {
			echo "缺少 test_switch.sh" >&2
			exit 1
		}
		sh "$BINDIR/test_switch.sh"
		;;
	detect)
		[ -f "$BINDIR/detect_device.sh" ] || {
			echo "缺少 detect_device.sh" >&2
			exit 1
		}
		sh "$BINDIR/detect_device.sh"
		;;
	daemon)
		[ -f "$BINDIR/qscd_fetch.sh" ] || {
			echo "缺少 qscd_fetch.sh" >&2
			exit 1
		}
		sh "$BINDIR/qscd_fetch.sh" "$@"
		;;
	*)
		_sug="$(qsc_cli_suggest "$cmd")"
		echo "未知命令: $cmd" >&2
		echo "你是不是想用: qsc ${_sug}" >&2
		echo "全部命令见: qsc help" >&2
		exit 2
		;;
esac
