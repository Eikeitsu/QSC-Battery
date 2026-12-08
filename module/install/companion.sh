#!/system/bin/sh
# companion APK
install_companion_app() {
	if [ "$QSC_INSTALL_AUTO" = "1" ]; then
		ui_print "$(qsc_ti install.companion_auto_skip)"
		return 0
	fi

	_bundled_apk=""
	for _cand in \
		"$MODPATH/apk/QSC-Battery.apk" \
		"$MODPATH/QSC-Battery.apk" \
		"$MODPATH/apk/app-release.apk"; do
		if [ -f "$_cand" ] && [ -s "$_cand" ]; then
			_bundled_apk="$_cand"
			break
		fi
	done

	# 默认安装：有内嵌 APK 则直接装，不问
	if [ "$INSTALL_MODE" = "default" ]; then
		if [ -z "$_bundled_apk" ]; then
			ui_print "$(qsc_ti install.companion_default_missing)"
			return 0
		fi
		ui_print "$(qsc_ti install.companion_default_installing)"
		if pm install -r "$_bundled_apk" >/dev/null 2>&1; then
			ui_print "$(qsc_ti install.companion_installed)"
		else
			ui_print "$(qsc_ti install.companion_install_failed)"
			ui_print "$(qsc_ti install.companion_install_hint)"
		fi
		return 0
	fi

	ui_print "--------------------------------"
	ui_print " $(qsc_ti install.companion_prompt)"
	ui_print " $(qsc_ti install.companion_up)"
	ui_print " $(qsc_ti install.companion_down)"
	ui_print " $(qsc_ti install.companion_timeout)"
	qsc_volume_choice
	case "$?" in
		0) ;;
		*)
			ui_print "$(qsc_ti install.companion_skipped)"
			ui_print "$(qsc_ti install.companion_release)"
			return 0
			;;
	esac

	if [ -n "$_bundled_apk" ]; then
		ui_print "$(qsc_ti install.companion_installing)"
		if pm install -r "$_bundled_apk" >/dev/null 2>&1; then
			ui_print "$(qsc_ti install.companion_installed)"
		else
			ui_print "$(qsc_ti install.companion_install_failed)"
			ui_print "$(qsc_ti install.companion_install_hint)"
		fi
		return 0
	fi

	ui_print "$(qsc_ti install.companion_bundled_missing)"
	ui_print "$(qsc_ti install.companion_repack_hint)"

	# --- 在线下载安装（已停用，保留备查）---
	# _tmp_json="/data/local/tmp/qsc-app-update.json"
	# _tmp_apk="/data/local/tmp/QSC-Battery.apk"
	# rm -f "$_tmp_json" "$_tmp_apk" 2>/dev/null
	# ui_print "- 正在获取 APP 更新信息..."
	# if ! qsc_http_get "$APP_UPDATE_JSON" "$_tmp_json"; then
	# 	ui_print "- 无法下载 app-update.json（网络不通或超时）"
	# 	ui_print "- 请稍后在浏览器打开发布页安装"
	# 	return 0
	# fi
	# _apk_url="$(sed -n 's/.*"apkUrl"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p' "$_tmp_json" | head -n1)"
	# if [ -z "$_apk_url" ]; then
	# 	ui_print "- 更新信息缺少 apkUrl，已跳过"
	# 	rm -f "$_tmp_json" 2>/dev/null
	# 	return 0
	# fi
	# ui_print "- 正在下载伴侣 APP..."
	# if ! qsc_http_get "$_apk_url" "$_tmp_apk"; then
	# 	ui_print "- APK 下载失败"
	# 	rm -f "$_tmp_json" 2>/dev/null
	# 	return 0
	# fi
	# ui_print "- 正在安装伴侣 APP..."
	# if pm install -r "$_tmp_apk" >/dev/null 2>&1; then
	# 	ui_print "$(qsc_ti install.companion_installed)"
	# else
	# 	ui_print "$(qsc_ti install.companion_install_failed)"
	# 	ui_print "- 文件保留: $_tmp_apk"
	# 	ui_print "- 可手动安装，或从发布页获取"
	# fi
	# rm -f "$_tmp_json" 2>/dev/null
}
