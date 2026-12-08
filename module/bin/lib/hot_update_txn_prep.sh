#!/system/bin/sh
# hot_update: path/digest/txn prep（由 hot_update_txn.sh 加载）

QSC_ADB_DIR="/data/adb/qsc"
QSC_HOT_UPDATE_DIR="$QSC_ADB_DIR/hot_update"
QSC_HOT_PAYLOAD_DIR="$QSC_HOT_UPDATE_DIR/payload"
QSC_HOT_TXN_DIR="$QSC_HOT_UPDATE_DIR/transactions"
QSC_HOT_VERIFY_SCRIPT="$QSC_HOT_UPDATE_DIR/verify.sh"
QSC_HOT_WORKER_SCRIPT="$QSC_HOT_UPDATE_DIR/worker.sh"
QSC_HOT_LOCK_DIR="$QSC_HOT_UPDATE_DIR/lock"
QSC_RUNTIME_DIAGNOSTICS_DIR="$QSC_ADB_DIR/runtime/diagnostics"

hot_update_move_legacy_path() {
	_legacy_path="$1"
	_new_path="$2"
	[ -e "$_legacy_path" ] || return 0
	# 目标已存在时报告冲突，不删除任何一边，交给标准重启流程恢复。
	[ -e "$_new_path" ] && return 1
	mv -f "$_legacy_path" "$_new_path" 2>/dev/null
}

hot_update_stop_legacy_worker() {
	_lock_path="$1"
	_legacy_pid="$(cat "$_lock_path/pid" 2>/dev/null | tr -d ' \r\n')"
	case "$_legacy_pid" in
		""|*[!0-9]*) return 0 ;;
	esac
	kill "$_legacy_pid" 2>/dev/null || true
	_i=0
	while kill -0 "$_legacy_pid" 2>/dev/null && [ "$_i" -lt 5 ]; do
		sleep 1
		_i=$((_i + 1))
	done
	kill -9 "$_legacy_pid" 2>/dev/null || true
}

hot_update_migrate_legacy_paths() {
	# 仅在发现旧状态时迁移；正常服务启动不创建 hot_update 工作区。
	_legacy_found=0
	for _legacy_path in \
		"/data/adb/.qsc_hot_update_payload" \
		"/data/adb/.qsc_hot_update_txn" \
		"/data/adb/.qsc_hot_update_verify.sh" \
		"/data/adb/.qsc_hot_update.sh" \
		"/data/adb/.QSC_Battery.hot_update.lock"
	do
		[ -e "$_legacy_path" ] && _legacy_found=1
	done
	[ "$_legacy_found" -eq 1 ] || return 0
	for _legacy_pair in \
		"/data/adb/.qsc_hot_update_payload:$QSC_HOT_PAYLOAD_DIR" \
		"/data/adb/.qsc_hot_update_txn:$QSC_HOT_TXN_DIR" \
		"/data/adb/.qsc_hot_update_verify.sh:$QSC_HOT_VERIFY_SCRIPT" \
		"/data/adb/.qsc_hot_update.sh:$QSC_HOT_WORKER_SCRIPT" \
		"/data/adb/.QSC_Battery.hot_update.lock:$QSC_HOT_LOCK_DIR"
	do
		_legacy_source="${_legacy_pair%%:*}"
		_legacy_target="${_legacy_pair#*:}"
		[ -e "$_legacy_source" ] && [ -e "$_legacy_target" ] && return 1
	done
	hot_update_stop_legacy_worker "/data/adb/.QSC_Battery.hot_update.lock"
	mkdir -p "$QSC_HOT_UPDATE_DIR" 2>/dev/null || return 1
	hot_update_move_legacy_path \
		"/data/adb/.qsc_hot_update_payload" "$QSC_HOT_PAYLOAD_DIR" || return 1
	hot_update_move_legacy_path \
		"/data/adb/.qsc_hot_update_txn" "$QSC_HOT_TXN_DIR" || return 1
	hot_update_move_legacy_path \
		"/data/adb/.qsc_hot_update_verify.sh" "$QSC_HOT_VERIFY_SCRIPT" || return 1
	hot_update_move_legacy_path \
		"/data/adb/.qsc_hot_update.sh" "$QSC_HOT_WORKER_SCRIPT" || return 1
	hot_update_move_legacy_path \
		"/data/adb/.QSC_Battery.hot_update.lock" "$QSC_HOT_LOCK_DIR" || return 1
}

hot_update_modid() {
	_prop="${1:-$MODPATH/module.prop}"
	if command -v grep_prop >/dev/null 2>&1; then
		grep_prop id "$_prop" 2>/dev/null && return 0
	fi
	sed -n 's/^id=//p' "$_prop" 2>/dev/null | head -n1 | tr -d '\r'
}

# stdout: digest；目录不存在输出 missing
hot_update_tree_digest() {
	_root="$1"
	if [ ! -e "$_root" ]; then
		echo "missing"
		return 0
	fi
	if [ -f "$_root" ]; then
		cksum "$_root" 2>/dev/null | awk '{print $1":"$2}'
		return 0
	fi
	(
		cd "$_root" 2>/dev/null || exit 0
		find . -type f 2>/dev/null | sort | while IFS= read -r _f; do
			[ -n "$_f" ] || continue
			_sum=$(cksum "$_f" 2>/dev/null | awk '{print $1":"$2}')
			echo "$_f $_sum"
		done
	) | cksum | awk '{print $1":"$2}'
}

hot_update_path_changed() {
	_old_root="$1"
	_new_root="$2"
	_rel="$3"
	_o="$_old_root/$_rel"
	_n="$_new_root/$_rel"
	[ "$(hot_update_tree_digest "$_o")" = "$(hot_update_tree_digest "$_n")" ] && return 1
	return 0
}

hot_update_needs_reboot() {
	_old_root="$1"
	_new_root="$2"
	shift 2
	for _rel in "$@"; do
		[ -n "$_rel" ] || continue
		if hot_update_path_changed "$_old_root" "$_new_root" "$_rel"; then
			return 0
		fi
	done
	return 1
}

# 把旧模块中的用户数据并入新包
# 用法: hot_update_preserve_paths <old> <new> rel1 rel2 ...
# 按 build-web 生成的清单删掉 webroot 里已废弃的 hash 资源（增量合并 / 旧包残留）
hot_update_prune_webroot() {
	_root="$1/webroot"
	_list="$_root/.qsc-files"
	[ -d "$_root" ] || return 0
	[ -f "$_list" ] || return 0
	(
		cd "$_root" 2>/dev/null || exit 0
		find . -type f ! -path './.qsc-files' 2>/dev/null | while IFS= read -r _f; do
			[ -n "$_f" ] || continue
			_rel="${_f#./}"
			grep -Fxq "$_rel" "$_list" 2>/dev/null && continue
			rm -f "$_rel" 2>/dev/null
		done
		find . -depth -type d -empty 2>/dev/null | while IFS= read -r _d; do
			[ -n "$_d" ] && [ "$_d" != "." ] && rmdir "$_d" 2>/dev/null
		done
	) || true
}

hot_update_preserve_paths() {
	_old_root="$1"
	_new_root="$2"
	shift 2
	[ -d "$_old_root" ] && [ -d "$_new_root" ] || return 0
	for _rel in "$@"; do
		[ -n "$_rel" ] || continue
		_src="$_old_root/$_rel"
		_dst="$_new_root/$_rel"
		[ -e "$_src" ] || continue
		if [ -d "$_src" ]; then
			mkdir -p "$_dst"
			(
				cd "$_src" 2>/dev/null || exit 0
				find . -type f 2>/dev/null
			) | while IFS= read -r _f; do
				[ -n "$_f" ] || continue
				[ -e "$_dst/$_f" ] && continue
				mkdir -p "$_dst/$(dirname "$_f")"
				cp -f "$_src/$_f" "$_dst/$_f" 2>/dev/null || true
			done
		elif [ -f "$_src" ]; then
			[ -e "$_dst" ] && continue
			mkdir -p "$(dirname "$_dst")"
			cp -f "$_src" "$_dst" 2>/dev/null || true
		fi
	done
}

# 热更新时把安装包里的「等待开机」占位简介换成过渡文案
# 可选环境：HOT_UPDATE_DESC
hot_update_write_desc() {
	_prop="$MODPATH/module.prop"
	[ -n "$HOT_UPDATE_DESC" ] || return 0
	[ -f "$_prop" ] || return 0
	type qsc_description_lock_acquire >/dev/null 2>&1 &&
		qsc_description_lock_acquire || return 1
	_tmp="$_prop.tmp.$$"
	awk -F= -v desc="$HOT_UPDATE_DESC" '
		BEGIN { done=0 }
		$1 == "description" { print "description=" desc; done=1; next }
		{ print }
		END { if (!done) print "description=" desc }
	' "$_prop" >"$_tmp" && mv -f "$_tmp" "$_prop"
	_rc="$?"
	if [ "$_rc" -eq 0 ]; then
		chmod 0644 "$_prop" 2>/dev/null || _rc="$?"
	fi
	[ "$_rc" -eq 0 ] || rm -f "$_tmp" 2>/dev/null
	type qsc_description_lock_release >/dev/null 2>&1 &&
		qsc_description_lock_release
	return "$_rc"
}

hot_update_transaction_write() {
	_txn_modid="$1"
	_txn_state="$2"
	_txn_source_version="$3"
	_txn_target_version="$4"
	_txn_payload="${5:-}"
	_txn_base="$QSC_HOT_TXN_DIR"
	_txn_dir="$_txn_base/$_txn_modid"
	_txn_now="$(date +%s 2>/dev/null)"
	case "$_txn_now" in ""|*[!0-9]*) _txn_now=0 ;; esac
	[ -n "$_txn_modid" ] && [ -n "$_txn_state" ] || return 1
	mkdir -p "$_txn_base" "$_txn_dir" "$QSC_RUNTIME_DIAGNOSTICS_DIR" \
		2>/dev/null || return 1
	_txn_id="$_txn_modid.$_txn_now.$$"
	{
		printf 'id=%s\n' "$_txn_id"
		printf 'state=%s\n' "$_txn_state"
		printf 'source_version=%s\n' "$_txn_source_version"
		printf 'target_version=%s\n' "$_txn_target_version"
		printf 'payload=%s\n' "$_txn_payload"
		printf 'updated_at=%s\n' "$_txn_now"
	} >"$_txn_dir/state.tmp.$$" 2>/dev/null &&
		mv -f "$_txn_dir/state.tmp.$$" "$_txn_dir/state" 2>/dev/null
}

# 把完整的新模块先保存到管理器不会清理的目录。
# 这样即使安装器随后删除 modules_update，也不会丢失待热切换的内容。
hot_update_snapshot_payload() {
	_snapshot_src="$1"
	_snapshot_id="$2"
	_snapshot_base="$QSC_HOT_PAYLOAD_DIR"
	_snapshot_tmp="$_snapshot_base/.${_snapshot_id}.tmp.$$"
	_snapshot_dst="$_snapshot_base/$_snapshot_id"
	HOT_UPDATE_PAYLOAD=""
	[ -d "$_snapshot_src" ] || return 1
	mkdir -p "$_snapshot_base" 2>/dev/null || return 1
	rm -rf "$_snapshot_tmp" 2>/dev/null
	mkdir -p "$_snapshot_tmp" 2>/dev/null || return 1
	_snapshot_err="$(cp -rfp "$_snapshot_src"/. "$_snapshot_tmp"/ 2>&1)"
	_snapshot_rc=$?
	if [ "$_snapshot_rc" -ne 0 ]; then
		rm -rf "$_snapshot_tmp" 2>/dev/null
		ui_print "$(qsc_ti hot_update.snapshot_save_failed \
			"result=$_snapshot_rc" "error=${_snapshot_err:-$(qsc_ti hot_update.no_output)}")"
		return 1
	fi
	for _snapshot_file in module.prop service.sh bin/common.sh hotinstall.sh; do
		if [ ! -f "$_snapshot_tmp/$_snapshot_file" ]; then
			rm -rf "$_snapshot_tmp" 2>/dev/null
			ui_print "$(qsc_ti hot_update.snapshot_missing_file "file=$_snapshot_file")"
			return 1
		fi
		_snapshot_sum="$(cksum "$_snapshot_tmp/$_snapshot_file" 2>/dev/null | awk '{print $1":"$2}')"
		if [ -z "$_snapshot_sum" ]; then
			rm -rf "$_snapshot_tmp" 2>/dev/null
			ui_print "$(qsc_ti hot_update.snapshot_verify_failed)"
			return 1
		fi
	done
	rm -rf "$_snapshot_dst" 2>/dev/null
	if ! mv -f "$_snapshot_tmp" "$_snapshot_dst" 2>/dev/null; then
		rm -rf "$_snapshot_tmp" 2>/dev/null
		ui_print "$(qsc_ti hot_update.snapshot_commit_failed)"
		return 1
	fi
	HOT_UPDATE_PAYLOAD="$_snapshot_dst"
	return 0
}
