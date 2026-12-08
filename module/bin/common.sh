#!/system/bin/sh
# 公共入口：路径初始化 + 按功能加载 lib/*
# 其它脚本统一：. "$MODDIR/bin/common.sh" 或 . "${0%/*}/common.sh"

qsc_resolve_moddir() {
	local script="${1:-$0}"
	local base="${script%/*}"
	case "$base" in
		*/bin) echo "${base%/*}" ;;
		*/bin/lib) echo "${base%/bin/lib}" ;;
		*) echo "$base" ;;
	esac
}

qsc_init_paths() {
	MODDIR="${MODDIR:-$(qsc_resolve_moddir "$1")}"
	BINDIR="$MODDIR/bin"
	LIBDIR="$BINDIR/lib"
	CONFDIR="$MODDIR/config"
	DATADIR="$MODDIR/data"
	ASSETDIR="$MODDIR/assets"
	CONF="$CONFDIR/config.conf"
	POWER_CONF="$CONFDIR/power.conf"
	NOTIFY_CONF="$CONFDIR/notify.conf"
	CURRENT_CONF="$CONFDIR/current.json"
	LIST_SWITCH="$DATADIR/list_switch"
	LIST_CHARGE_CURRENT="$DATADIR/list_charge_current"
	CH_CURR_CTRL_FILES="$DATADIR/ch_curr_ctrl_files"
	CH_CURR_WORKING="$DATADIR/ch_curr_working"
	LOG_FILE="$DATADIR/log.log"
	MODULE_OFF_FLAG="$DATADIR/module_off"
	DEVICE_PROFILE="$DATADIR/device.profile"
	# 电池输入节点的根。QSC_SYSFS_ROOT 只由测试台设置，为空时展开结果与
	# 写死绝对路径逐字节相同，线上行为不变。停充候选节点列表不走这个前缀：
	# 那些路径在测试机上本就不存在，会被 [ -f ] 跳过，测试用 list_switch
	# 与 device.profile 显式指定假节点。
	PSDIR="${QSC_SYSFS_ROOT:-}/sys/class/power_supply"
}

qsc_init_paths "$0"

# 防止重复 source
if [ -n "$QSC_LIBS_LOADED" ]; then
	return 0 2>/dev/null || exit 0
fi
QSC_LIBS_LOADED=1

# Let the missing-library error use the catalog when a partial installation
# still contains the localization helper.
[ -f "$LIBDIR/i18n.sh" ] && . "$LIBDIR/i18n.sh"
if [ ! -d "$LIBDIR" ]; then
	if type qsc_t >/dev/null 2>&1; then
		qsc_t common.lib_missing >&2
	else
		echo "[QSC] 缺少 bin/lib，请重新安装模块" >&2
	fi
	return 1 2>/dev/null || exit 1
fi

. "$LIBDIR/util.sh"
[ -f "$LIBDIR/i18n.sh" ] && . "$LIBDIR/i18n.sh"
if type qsc_i18n_preferred >/dev/null 2>&1; then
	QSC_I18N_PREFERRED_CACHE="${QSC_I18N_PREFERRED_CACHE:-$(qsc_i18n_preferred)}"
	export QSC_I18N_PREFERRED_CACHE
fi
# keys.sh 由 customize / action 按需 . 引入，不在此加载
[ -f "$LIBDIR/device_identity.sh" ] && . "$LIBDIR/device_identity.sh"
[ -f "$LIBDIR/device_report.sh" ] && . "$LIBDIR/device_report.sh"
. "$LIBDIR/battery_info.sh"
. "$LIBDIR/profile.sh"
. "$LIBDIR/charge.sh"
. "$LIBDIR/status.sh"
. "$LIBDIR/jsonc.sh"
. "$LIBDIR/history.sh"
[ -f "$LIBDIR/fg_bus.sh" ] && . "$LIBDIR/fg_bus.sh"
[ -f "$LIBDIR/manager_viewers.sh" ] && . "$LIBDIR/manager_viewers.sh"
[ -f "$LIBDIR/conf_migrate.sh" ] && . "$LIBDIR/conf_migrate.sh"
[ -f "$LIBDIR/event_log.sh" ] && . "$LIBDIR/event_log.sh"
[ -f "$LIBDIR/health.sh" ] && . "$LIBDIR/health.sh"
[ -f "$LIBDIR/power_saver.sh" ] && . "$LIBDIR/power_saver.sh"
[ -f "$LIBDIR/battery_snapshot.sh" ] && . "$LIBDIR/battery_snapshot.sh"
# 电流控制为可选组件，安装时未选择则无此文件
[ -f "$LIBDIR/current.sh" ] && . "$LIBDIR/current.sh"

# 升级兼容：旧键从 config.conf 迁到 power.conf / notify.conf（幂等）
# migrate 内会先 heal 含 NUL 的 conf（Magisk+sed -i 偶发）
type qsc_conf_migrate_split >/dev/null 2>&1 && qsc_conf_migrate_split
