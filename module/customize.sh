#!/system/bin/sh

MODDIR="$MODPATH"
[ -f "$MODPATH/bin/lib/i18n.sh" ] && . "$MODPATH/bin/lib/i18n.sh"

ui_print "********************************"
ui_print " $(qsc_ti install.brand) "
ui_print " $(qsc_ti install.author_original) "
ui_print " $(qsc_ti install.maintainer) "
ui_print "********************************"


# 音量键：复用 bin/lib/keys.sh（Magisk 已解压到 MODPATH）

# install fragments（customize.sh 文件名冻结；helpers 需在 common 检查前提供 qsc_abort）
. "$MODPATH/install/helpers.sh"
. "$MODPATH/install/migrate.sh"
. "$MODPATH/install/qscd.sh"
. "$MODPATH/install/companion.sh"
. "$MODPATH/install/cli.sh"

if [ -f "$MODPATH/bin/common.sh" ]; then
	# shellcheck disable=SC1090
	. "$MODPATH/bin/common.sh"
else
	qsc_abort "$(qsc_ti install.abort_common_missing)"
fi
if [ -f "$LIBDIR/keys.sh" ]; then
	# shellcheck disable=SC1090
	. "$LIBDIR/keys.sh"
else
	qsc_abort "$(qsc_ti install.abort_keys_missing)"
fi

# APP CLI / 脚本刷入：/data/adb/qsc/install_auto 或环境变量 → 跳过音量键，走既有安全默认（等同自定义路径的自动答案，逻辑不变）
QSC_INSTALL_AUTO=0
INSTALL_MODE=""
if [ -f /data/adb/qsc/install_auto ] || [ "${QSC_NONINTERACTIVE:-}" = "1" ]; then
	QSC_INSTALL_AUTO=1
	INSTALL_MODE="auto"
	ui_print "$(qsc_ti install.auto_mode)"
fi

ui_print "--------------------------------"
if [ "$QSC_INSTALL_AUTO" = "1" ]; then
	ui_print " $(qsc_ti install.auto_confirmed)"
else
	ui_print " $(qsc_ti install.mode_prompt)"
	ui_print " $(qsc_ti install.mode_default)"
	ui_print " $(qsc_ti install.mode_custom)"
	ui_print " $(qsc_ti install.mode_timeout)"
	qsc_volume_choice
	case "$?" in
		1)
			INSTALL_MODE="custom"
			ui_print "$(qsc_ti install.selected_custom)"
			;;
		*)
			INSTALL_MODE="default"
			ui_print "$(qsc_ti install.default_selected)"
			;;
	esac
fi

KEEP_CONFIG=0
CURRENT_MODULE="/data/adb/modules/QSC_Battery"
CURRENT_CONF="$CURRENT_MODULE/config/config.conf"
CURRENT_JSON="$CURRENT_MODULE/config/current.json"
CONFIG_BACKUP="${TMPDIR:-/data/local/tmp}/qsc-config-backup.$$"
CURRENT_JSON_BACKUP="${TMPDIR:-/data/local/tmp}/qsc-current-json-backup.$$"
rm -f "$CONFIG_BACKUP" "$CURRENT_JSON_BACKUP"

# 切断线前旧版 → 清空后按全新安装（不保留旧 conf/data）
# APP / WebUI 无人值守与 Magisk 管理器走同一 customize，此处统一切断。
QSC_FORCE_CLEAN_INSTALL=0
if qsc_wipe_incompatible_module; then
	QSC_FORCE_CLEAN_INSTALL=1
	KEEP_CONFIG=0
	rm -f "$CONFIG_BACKUP" "$CURRENT_JSON_BACKUP"
	if [ "$QSC_INSTALL_AUTO" = "1" ]; then
		ui_print "$(qsc_ti install.auto_incompatible)"
	fi
fi

if [ "$QSC_FORCE_CLEAN_INSTALL" != "1" ] && [ -f "$CURRENT_CONF" ] && [ ! -L "$CURRENT_CONF" ]; then
	CONFIG_SIZE="$(wc -c <"$CURRENT_CONF" 2>/dev/null | tr -d ' ')"
	case "$CONFIG_SIZE" in ""|*[!0-9]*) CONFIG_SIZE=0 ;; esac
	if [ "$CONFIG_SIZE" -gt 0 -a "$CONFIG_SIZE" -le 65536 ]; then
		cp -f "$CURRENT_CONF" "$CONFIG_BACKUP" 2>/dev/null || qsc_abort "$(qsc_ti install.abort_config_backup)"
	else
		ui_print "$(qsc_ti install.old_config_abnormal)"
	fi
fi
if [ "$QSC_FORCE_CLEAN_INSTALL" != "1" ] && [ -f "$CURRENT_JSON" ] && [ ! -L "$CURRENT_JSON" ]; then
	cp -f "$CURRENT_JSON" "$CURRENT_JSON_BACKUP" 2>/dev/null || true
fi
if [ -f "$CONFIG_BACKUP" ]; then
	if [ "$QSC_INSTALL_AUTO" = "1" ]; then
		KEEP_CONFIG=1
		ui_print "$(qsc_ti install.auto_keep_config)"
	elif [ "$INSTALL_MODE" = "default" ]; then
		KEEP_CONFIG=1
		ui_print "$(qsc_ti install.default_keep_config)"
	else
		ui_print "--------------------------------"
		ui_print " $(qsc_ti install.old_detected)"
		ui_print " $(qsc_ti install.keep_config_up)"
		ui_print " $(qsc_ti install.keep_config_down)"
		ui_print " $(qsc_ti install.keep_config_timeout)"
		qsc_volume_choice
		case "$?" in
			0) KEEP_CONFIG=1; ui_print "$(qsc_ti install.keep_config)" ;;
			1) ui_print "$(qsc_ti install.new_config)" ;;
			*) KEEP_CONFIG=1; ui_print "$(qsc_ti install.timeout_keep_config)" ;;
		esac
	fi
fi

INSTALL_WEBUI=1
if [ ! -f "$MODPATH/webroot/index.html" ]; then
	INSTALL_WEBUI=0
	ui_print "--------------------------------"
	ui_print "$(qsc_ti install.lite_no_webui)"
elif [ "$QSC_INSTALL_AUTO" = "1" ]; then
	ui_print "$(qsc_ti install.auto_webui)"
elif [ "$INSTALL_MODE" = "default" ]; then
	ui_print "$(qsc_ti install.default_webui)"
else
	ui_print "--------------------------------"
	ui_print " $(qsc_ti install.webui_prompt)"
	ui_print " $(qsc_ti install.choice_install_up)"
	ui_print " $(qsc_ti install.choice_install_down)"
	ui_print " $(qsc_ti install.choice_install_timeout)"
	qsc_volume_choice
	case "$?" in
		0) ui_print "$(qsc_ti install.webui_will_install)" ;;
		1) INSTALL_WEBUI=0; ui_print "$(qsc_ti install.webui_will_skip)" ;;
		*) ui_print "$(qsc_ti install.webui_timeout_install)" ;;
	esac
fi

INSTALL_CURRENT=1
if [ "$QSC_INSTALL_AUTO" = "1" ]; then
	ui_print "$(qsc_ti install.auto_current)"
elif [ "$INSTALL_MODE" = "default" ]; then
	ui_print "$(qsc_ti install.default_current)"
else
	ui_print "--------------------------------"
	ui_print " $(qsc_ti install.current_prompt)"
	ui_print " $(qsc_ti install.choice_install_up)"
	ui_print " $(qsc_ti install.choice_install_down)"
	ui_print " $(qsc_ti install.choice_install_timeout)"
	qsc_volume_choice
	case "$?" in
		0) ui_print "$(qsc_ti install.current_will_install)" ;;
		1) INSTALL_CURRENT=0; ui_print "$(qsc_ti install.current_will_skip)" ;;
		*) ui_print "$(qsc_ti install.current_timeout_install)" ;;
	esac
fi

# 旧版模块 id；检测到则自动卸载，不再做文件迁移
# 完整版 QuantitativeStopCharging（QSC定量停充）
# 独立开关版 QuantitativeStopCharging_switch（QSC定量停充_独立开关版）
# 旧模块无 uninstall.sh，也不做充电节点兜底：安装后需重启，内核会复位 sysfs
OLD_MODULE_IDS="QuantitativeStopCharging QuantitativeStopCharging_switch"
OLD_FOUND=0
OLD_REMOVED_NAMES=""


ui_print "--------------------------------"
ui_print " $(qsc_ti install.old_scan)"
ui_print " $(qsc_ti install.old_module_names)"
for old_id in $OLD_MODULE_IDS; do
	qsc_uninstall_old_module "$old_id"
done

if [ "$OLD_FOUND" = "0" ]; then
	ui_print " $(qsc_ti install.no_old_module)"
else
	ui_print "--------------------------------"
	ui_print " $(qsc_ti install.old_id_changed)"
	ui_print " $(qsc_ti install.old_removed "names=$OLD_REMOVED_NAMES")"
	ui_print " $(qsc_ti install.old_config_not_migrated)"
fi

cp "$MODPATH/module.prop" "$MODPATH/t_module"
mkdir -p "$MODPATH/bin" "$MODPATH/config" "$MODPATH/data" "$MODPATH/webroot"
if [ "$KEEP_CONFIG" = "1" ]; then
	qsc_merge_config "$CONFIG_BACKUP" "$MODPATH/config/config.conf" || qsc_abort "$(qsc_ti install.abort_config_migrate)"
	qsc_merge_side_confs "$CONFIG_BACKUP" "$MODPATH"
	ui_print "$(qsc_ti install.config_migrated)"
fi
rm -f "$CONFIG_BACKUP"
if [ "$INSTALL_WEBUI" != "1" ]; then
	rm -rf "$MODPATH/webroot"
fi

if [ "$INSTALL_CURRENT" = "1" ]; then
	if [ "$KEEP_CONFIG" = "1" ] && [ -f "$CURRENT_JSON_BACKUP" ]; then
		cp -f "$CURRENT_JSON_BACKUP" "$MODPATH/config/current.json" 2>/dev/null && ui_print "$(qsc_ti install.current_kept)"
	fi
	ui_print "$(qsc_ti install.current_installed)"
else
	rm -f "$MODPATH/bin/lib/current.sh" "$MODPATH/bin/lib/current_limits.sh" \
		"$MODPATH/bin/lib/current_bypass.sh" "$MODPATH/bin/lib/current_apply.sh"
	rm -f "$MODPATH/config/current.json"
	ui_print "$(qsc_ti install.current_not_installed)"
fi
rm -f "$CURRENT_JSON_BACKUP"

ui_print "--------------------------------"
ui_print " $(qsc_ti install.detect_nodes)"
detect_summary="$(qsc_detect_and_write_profile)"
ui_print " $detect_summary"
ui_print " $(qsc_ti install.profile_written)"

# 更新时保留运行数据（list / 历史 / 关闭标记等）；命名切断后旧目录已空，自然跳过
if [ "$QSC_FORCE_CLEAN_INSTALL" != "1" ] && [ -f "$LIBDIR/hot_update.sh" ]; then
	# shellcheck disable=SC1090
	. "$LIBDIR/hot_update.sh"
	hot_update_preserve_paths "$CURRENT_MODULE" "$MODPATH" \
		data/list_switch data/list_charge_current data/ch_curr_ctrl_files \
		data/device.profile data/charge_history.csv data/module_off \
		data/compat_hint data/native_src data/native_version
	# WebUI 下载来的守护要留住：本包（如主包）可能一个二进制都不带，
	# 冲掉就等于把用户装好的守护弄没了。自带同实现时下面会用自带的覆盖。
	hot_update_preserve_paths "$CURRENT_MODULE" "$MODPATH" bin/qscd
fi

# 事件唤醒守护：包里可能自带 Rust 版（qscd-*）、C 版（qscdc-*）、两套或一套都没有
# （主包）。按 ABI 取候选并逐个现场自检，第一个通过的装成 bin/qscd。
# 顺序由 config/power.conf 的 native_impl 决定（rust 默认 / c / off）。
# 本包不带可用候选时，沿用上一版里 WebUI 下载好的守护；两者都没有也不影响
# 功能——service.sh 会退回定时轮询。

# 本包没带守护时，问一次是否现在联网下载。
# 下载失败（超时 / 无网 / 校验不过）一律只提示，绝不阻断安装：
# 模块不装守护也能正常停充，用户随时可以在 WebUI 里再试。
qscd_offer_download() {
	_pref="$1"
	if [ "$QSC_INSTALL_AUTO" = "1" ]; then
		ui_print "$(qsc_ti install.auto_skip_daemon)"
		return 0
	fi
	# 默认安装只装包内已有组件，不联网；自定义才询问
	if [ "$INSTALL_MODE" = "default" ]; then
		ui_print "$(qsc_ti install.default_skip_daemon)"
		return 0
	fi
	ui_print "--------------------------------"
	ui_print " $(qsc_ti install.daemon_download)"
	ui_print " $(qsc_ti install.daemon_download_now)"
	ui_print " $(qsc_ti install.daemon_skip)"
	ui_print " $(qsc_ti install.daemon_download_timeout)"
	qsc_volume_choice
	case "$?" in
		0) ;;
		1)
			ui_print "$(qsc_ti install.daemon_skipped)"
			return 0
			;;
		*)
			ui_print "$(qsc_ti install.daemon_timeout_skipped)"
			return 0
			;;
	esac

	# 只在明确选 c 时先试 C 版，其余按默认的 Rust
	case "$_pref" in
		c) _dl_impl="c"; _dl_name="C" ;;
		*) _dl_impl="rust"; _dl_name="Rust" ;;
	esac

	ui_print "--------------------------------"
	ui_print " $(qsc_ti install.daemon_choose)"
	ui_print " $(qsc_ti install.daemon_rust)"
	ui_print " $(qsc_ti install.daemon_c)"
	ui_print " $(qsc_ti install.daemon_choose_timeout "implementation=$_dl_name")"
	qsc_volume_choice
	case "$?" in
		0) _dl_impl="rust"; _dl_name="Rust" ;;
		1) _dl_impl="c"; _dl_name="C" ;;
		*) ;;
	esac

	ui_print "$(qsc_ti install.daemon_downloading "implementation=$_dl_name")"
	if [ ! -f "$MODPATH/bin/qscd_fetch.sh" ]; then
		ui_print "$(qsc_ti install.daemon_missing_script)"
		return 0
	fi

	# 独立进程 + 安装期不重启服务；无论成败都不让它影响安装流程
	_dl_out="$(MODDIR="$MODPATH" QSCD_NO_RESTART=1 \
		sh "$MODPATH/bin/qscd_fetch.sh" install "$_dl_impl" 2>/dev/null)"
	if echo "$_dl_out" | grep -q '^ok=1'; then
		ui_print "$(qsc_ti install.daemon_success "implementation=$_dl_name")"
		return 0
	fi

	_dl_err="$(echo "$_dl_out" | sed -n 's/^error=//p' | head -1)"
	case "$_dl_err" in
		manifest_download_failed | download_failed)
			ui_print "$(qsc_ti install.daemon_download_failed)" ;;
		sha256_mismatch) ui_print "$(qsc_ti install.daemon_sha_failed)" ;;
		no_sha256_tool) ui_print "$(qsc_ti install.daemon_no_sha256)" ;;
		probe_failed) ui_print "$(qsc_ti install.daemon_probe_failed)" ;;
		unsupported_arch) ui_print "$(qsc_ti install.daemon_unsupported_arch)" ;;
		*) ui_print "$(qsc_ti install.daemon_unknown_error "error=${_dl_err:-unknown}")" ;;
	esac
	ui_print "$(qsc_ti install.daemon_download_retry)"
	return 0
}
install_qscd

# 可选：安装伴侣 APP（优先模块内嵌 APK；在线下载逻辑保留但已注释）
# APP_UPDATE_JSON="${QSC_APP_UPDATE_URL:-https://eikeitsu.github.io/QSC-Battery/app-update.json}"
#
# qsc_http_get() {
# 	# $1=url $2=dest
# 	_url="$1"
# 	_dest="$2"
# 	if command -v curl >/dev/null 2>&1; then
# 		curl -fsSL --connect-timeout 15 --max-time 180 -o "$_dest" "$_url" 2>/dev/null \
# 			&& [ -s "$_dest" ] && return 0
# 	fi
# 	if command -v wget >/dev/null 2>&1; then
# 		wget -q -O "$_dest" "$_url" 2>/dev/null && [ -s "$_dest" ] && return 0
# 	fi
# 	if command -v busybox >/dev/null 2>&1; then
# 		busybox wget -q -O "$_dest" "$_url" 2>/dev/null && [ -s "$_dest" ] && return 0
# 	fi
# 	return 1
# }

install_companion_app

# 外部 CLI：仅装到 /data/adb/qsc/bin/qsc（不挂 system，避免暴露 Magisk）
install_qsc_cli

ui_print "--------------------------------"
ui_print " $(qsc_ti install.structure_title) "
ui_print "  $(qsc_ti install.structure_bin) "
ui_print "  $(qsc_ti install.structure_config) "
ui_print "  $(qsc_ti install.structure_data) "
[ "$INSTALL_WEBUI" = "1" ] && ui_print "  $(qsc_ti install.structure_webroot) "
ui_print "--------------------------------"
if [ "$INSTALL_WEBUI" = "1" ]; then
	ui_print " $(qsc_ti install.webui_open) "
else
	ui_print " $(qsc_ti install.webui_skipped) "
fi
ui_print " $(qsc_ti install.config_path) "
[ "$INSTALL_CURRENT" = "1" ] && ui_print " $(qsc_ti install.current_config) "
ui_print " $(qsc_ti install.log_path) "
ui_print " $(qsc_ti install.action_help) "
ui_print "--------------------------------"

set_perm_recursive "$MODPATH/bin" root root 0755 0755
set_perm_recursive "$MODPATH/config" root root 0755 0644
set_perm_recursive "$MODPATH/data" root root 0755 0777
[ -d "$MODPATH/assets" ] && set_perm_recursive "$MODPATH/assets" root root 0755 0644
[ -d "$MODPATH/i18n" ] && set_perm_recursive "$MODPATH/i18n" root root 0755 0644
[ -d "$MODPATH/webroot" ] && set_perm_recursive "$MODPATH/webroot" root root 0755 0644
set_perm "$MODPATH/service.sh" root root 0755
set_perm "$MODPATH/uninstall.sh" root root 0755
set_perm "$MODPATH/action.sh" root root 0755
set_perm "$MODPATH/hotinstall.sh" root root 0755
[ -f "$MODPATH/bin/qscd" ] && set_perm "$MODPATH/bin/qscd" root root 0755
[ -f "$MODPATH/bin/qscd_fetch.sh" ] && set_perm "$MODPATH/bin/qscd_fetch.sh" root root 0755
[ -f "$MODPATH/bin/qsc_status.sh" ] && set_perm "$MODPATH/bin/qsc_status.sh" root root 0755
[ -f "$MODPATH/bin/qsc" ] && set_perm "$MODPATH/bin/qsc" root root 0755
[ -f /data/adb/qsc/bin/qsc ] && set_perm /data/adb/qsc/bin/qsc root root 0755

# 非首次：本模块无 system/sepolicy 等开机挂载，更新默认可免重启
if [ "$INSTALL_WEBUI" = "1" ] && [ -f "$LIBDIR/hot_update.sh" ]; then
	# shellcheck disable=SC1090
	. "$LIBDIR/hot_update.sh"
	type hot_update_prune_webroot >/dev/null 2>&1 &&
		hot_update_prune_webroot "$MODPATH"
fi

ui_print "--------------------------------"
if [ "$QSC_FORCE_CLEAN_INSTALL" = "1" ]; then
	ui_print " $(qsc_ti install.clean_done)"
elif [ -f "$LIBDIR/hot_update.sh" ]; then
	HOT_UPDATE_DESC="$(qsc_ti install.hot_update_description)"
	# 无「必须重启」路径 → 空参数列表；仅首次/禁用时会要求重启
	if hot_update_try QSC_Battery; then
		ui_print " $(qsc_ti install.hot_update_restart) "
	fi
else
	ui_print " $(qsc_ti install.done_reboot) "
fi
rm -f /data/adb/qsc/install_auto 2>/dev/null
# 最后再清：zip 仍含 customize/install/apk，模块目录运行期不需要
qsc_strip_install_ephemeral "$MODPATH"
ui_print "********************************"
