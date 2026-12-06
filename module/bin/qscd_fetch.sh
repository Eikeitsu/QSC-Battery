#!/system/bin/sh
# 事件唤醒守护（bin/qscd）的下载 / 切换 / 卸载，供 WebUI 调用。
#
# 用法
#   qscd_fetch.sh status              打印当前状态（KEY=VALUE 行）
#   qscd_fetch.sh check [rust|c]      校验远程版本、哈希与本地二进制
#   qscd_fetch.sh install <rust|c>    从 Pages 下载指定实现并替换当前守护
#   qscd_fetch.sh use <rust|c>        改用模块自带的该实现（不联网）
#   qscd_fetch.sh remove              删除守护并把 native_daemon 置 0
#
# 设计要点：
# - 二进制要以 root 执行，所以必须校验 sha256；校验或自检失败一律回滚，
#   绝不留下一个"能执行但来源不明"的文件。
# - 全程只动 bin/qscd 与 data/native_*，不碰任何充电节点。
# - 输出统一 KEY=VALUE，方便 WebUI 直接解析，避免依赖退出码之外的文案。

MODDIR="${MODDIR:-$(cd "${0%/*}/.." && pwd)}"
. "$MODDIR/bin/common.sh"

PAGES_BASE="${QSCD_PAGES_BASE:-https://eikeitsu.github.io/QSC-Battery}"
MANIFEST_URL="${QSCD_MANIFEST_URL:-$PAGES_BASE/qscd/manifest.json}"
TMPDIR="$DATADIR/.qscd_tmp"
PROGRESS_FILE="$DATADIR/qscd_download_progress"

out() { echo "$1=$2"; }

qscd_progress() {
	mkdir -p "$DATADIR" 2>/dev/null
	_percent="$1"
	_stage="$2"
	printf 'percent=%s\nstage=%s\n' "$_percent" "$_stage" \
		>"$PROGRESS_FILE.tmp.$$" 2>/dev/null &&
		mv -f "$PROGRESS_FILE.tmp.$$" "$PROGRESS_FILE" 2>/dev/null
}

fail() {
	rm -rf "$TMPDIR" 2>/dev/null
	qscd_progress 0 failed
	out ok 0
	out error "$1"
	exit 1
}

# 本机 ABI → 二进制后缀
qscd_arch_suffix() {
	case "$(getprop ro.product.cpu.abi 2>/dev/null)" in
		arm64*) echo "arm64" ;;
		armeabi*) echo "arm" ;;
		*) echo "" ;;
	esac
}

# 下载到标准输出以外的文件；curl 优先，其次 busybox wget
# 对 raw.githubusercontent.com / 本项目 Pages 自动再试通道直链（jsDelivr @main/docs/public）
qscd_download() {
	_url="$1"
	_dest="$2"
	rm -f "$_dest" 2>/dev/null
	_try_one() {
		_u="$1"
		[ -n "$_u" ] || return 1
		if command -v curl >/dev/null 2>&1; then
			curl -fsSL --connect-timeout 15 --max-time 120 \
				-A "QSC-Battery-qscd_fetch" \
				-o "$_dest" "$_u" 2>/dev/null \
				&& [ -s "$_dest" ] && return 0
		fi
		if command -v wget >/dev/null 2>&1; then
			wget -q -U "QSC-Battery-qscd_fetch" -O "$_dest" "$_u" 2>/dev/null \
				&& [ -s "$_dest" ] && return 0
		fi
		if command -v busybox >/dev/null 2>&1; then
			busybox wget -q -O "$_dest" "$_u" 2>/dev/null \
				&& [ -s "$_dest" ] && return 0
		fi
		rm -f "$_dest" 2>/dev/null
		return 1
	}
	_try_one "$_url" && return 0
	_alt="$(qscd_channel_mirror_url "$_url")"
	if [ -n "$_alt" ] && [ "$_alt" != "$_url" ]; then
		_try_one "$_alt" && return 0
	fi
	rm -f "$_dest" 2>/dev/null
	return 1
}

# 更新通道镜像：raw → jsDelivr；Pages → jsDelivr @main/docs/public（不依赖 Pages 站点）
qscd_channel_mirror_url() {
	_u="$1"
	case "$_u" in
		https://raw.githubusercontent.com/*)
			_rest="${_u#https://raw.githubusercontent.com/}"
			_owner="${_rest%%/*}"
			_rest="${_rest#*/}"
			_repo="${_rest%%/*}"
			_rest="${_rest#*/}"
			_branch="${_rest%%/*}"
			_path="${_rest#*/}"
			[ -n "$_owner" ] && [ -n "$_repo" ] && [ -n "$_branch" ] && [ -n "$_path" ] || {
				echo ""
				return 0
			}
			echo "https://cdn.jsdelivr.net/gh/${_owner}/${_repo}@${_branch}/${_path}"
			;;
		https://eikeitsu.github.io/QSC-Battery/* | https://eikeitsu.github.io/QSC-Battery)
			_path="${_u#https://eikeitsu.github.io/QSC-Battery}"
			_path="${_path#/}"
			echo "https://cdn.jsdelivr.net/gh/Eikeitsu/QSC-Battery@main/docs/public/${_path}"
			;;
		*)
			echo ""
			;;
	esac
}

# 兼容旧名
qscd_jsdelivr_url() {
	qscd_channel_mirror_url "$1"
}


qscd_sha256() {
	if command -v sha256sum >/dev/null 2>&1; then
		sha256sum "$1" 2>/dev/null | awk '{print $1}'
		return 0
	fi
	if command -v busybox >/dev/null 2>&1; then
		busybox sha256sum "$1" 2>/dev/null | awk '{print $1}'
		return 0
	fi
	echo ""
}

# 从 manifest.json 里取某个键；manifest 是扁平结构，够用且不必引入 json 解析
qscd_manifest_get() {
	[ -f "$TMPDIR/manifest.json" ] || return 1
	tr ',{}' '\n' <"$TMPDIR/manifest.json" 2>/dev/null \
		| grep -F "\"$1\"" | head -1 \
		| sed 's/.*:[[:space:]]*"\{0,1\}//; s/"[[:space:]]*$//' \
		| tr -d ' \t\r\n"'
}

qscd_conf_set() {
	_k="$1"
	_v="$2"
	[ -f "$CONF" ] || return 0
	if type qsc_conf_set_key_atomic >/dev/null 2>&1; then
		qsc_conf_set_key_atomic "$CONF" "$_k" "$_v"
		return $?
	fi
	# 无 common 时兜底：awk 原子写，避免 sed -i
	_tmp="${CONF}.set.$$"
	awk -v k="$_k" -v v="$_v" '
		BEGIN { done=0 }
		{ if (!done && index($0, k "=") == 1) { print k "=" v; done=1 } else print }
		END { if (!done) print k "=" v }
	' "$CONF" >"$_tmp" && mv -f "$_tmp" "$CONF" || rm -f "$_tmp"
}

qscd_module_version() {
	sed -n 's/^version=//p' "$MODDIR/module.prop" 2>/dev/null |
		head -n1 | tr -d ' \r\n'
}

qscd_version_key() {
	printf '%s' "$1" | tr -cd '0-9'
}

qscd_version_compare() {
	awk -F'[.]' -v left="$1" -v right="$2" '
		BEGIN {
			na = split(left, a, "[.]"); nb = split(right, b, "[.]")
			n = (na > nb ? na : nb)
			for (i = 1; i <= n; i++) {
				x = (a[i] == "" ? 0 : a[i]) + 0
				y = (b[i] == "" ? 0 : b[i]) + 0
				if (x < y) { print -1; exit }
				if (x > y) { print 1; exit }
			}
			print 0
		}'
}

qscd_valid_version() {
	# 与模块/APP 一致：2026.09.13[.N] / ….pre / ….ci.N
	_v="$1"
	[ -n "$_v" ] || return 1
	printf '%s' "$_v" | grep -Eq '^[0-9]+(\.[0-9]+)+(\.pre|\.ci\.[0-9]+)?$'
}

# 换过守护后必须重拉 service.sh：主循环把"等待器不可用"缓存在内存里，
# 且旧进程仍指向被替换掉的 inode。
# 安装期（QSCD_NO_RESTART=1）例外：那时装的是 modules_update 里的副本，
# 服务还没起来，重启只会误杀上一版的进程。
qscd_restart_service() {
	[ "${QSCD_NO_RESTART:-0}" = "1" ] && return 0
	pkill -f "$MODDIR/service.sh" 2>/dev/null
	# TERM 要等旧服务的前台子进程（qscd wait/sleep）返回才生效；不等就拉新的会被单实例挡掉，
	# 旧的随后退出 → 一个服务都不剩
	_k=0
	while pgrep -f "$MODDIR/service.sh" >/dev/null 2>&1 && [ "$_k" -lt 3 ]; do
		sleep 1
		_k=$((_k + 1))
	done
	pkill -9 -f "$MODDIR/service.sh" 2>/dev/null
	# 旧服务的子进程（如 qscd watch）继承了 flock FD：删锁文件让新服务拿新 inode
	rm -f "$DATADIR/service.lock" "$DATADIR/service_pid" 2>/dev/null
	rm -rf "$DATADIR/service.lock.d" 2>/dev/null
	[ -f "$MODDIR/service.sh" ] || return 0
	# 与开机一致用管理器 busybox ash；直接执行会走 shebang 的 /system/bin/sh（mksh）
	for _bb in /data/adb/magisk/busybox /data/adb/ksu/bin/busybox /data/adb/ap/bin/busybox; do
		if [ -x "$_bb" ]; then
			(ASH_STANDALONE=1 nohup "$_bb" setsid "$_bb" sh "$MODDIR/service.sh" \
				</dev/null >/dev/null 2>&1 &) 2>/dev/null
			return 0
		fi
	done
	(nohup sh "$MODDIR/service.sh" </dev/null >/dev/null 2>&1 &) 2>/dev/null
}

# 装好后必须能过 probe，否则说明本机建不起 netlink 套接字，留着也没用
qscd_activate() {
	_src="$1"
	_impl="$2"
	_from="$3"
	_version="$4"
	_candidate="$BINDIR/.qscd.new.$$"

	[ -s "$_src" ] || return 1
	rm -f "$BINDIR"/.qscd.new.* 2>/dev/null
	rm -f "$_candidate" 2>/dev/null
	cp -f "$_src" "$_candidate" 2>/dev/null || {
		rm -f "$_candidate" 2>/dev/null
		return 1
	}
	chmod 0755 "$_candidate" 2>/dev/null
	chown 0:0 "$_candidate" 2>/dev/null
	if ! "$_candidate" probe >/dev/null 2>&1; then
		rm -f "$_candidate" 2>/dev/null
		return 1
	fi
	if ! mv -f "$_candidate" "$BINDIR/qscd" 2>/dev/null; then
		rm -f "$_candidate" 2>/dev/null
		return 1
	fi
	# 换了二进制，之前那个「不可用」与「支持哪些子命令」的判定都作废
	rm -f "$DATADIR/qscd_unusable" "$DATADIR/qscd_features" 2>/dev/null
	echo "$_impl" >"$DATADIR/native_impl_used" 2>/dev/null
	echo "$_from" >"$DATADIR/native_src" 2>/dev/null
	echo "$_version" >"$DATADIR/native_version" 2>/dev/null
	_code="${QSCD_REMOTE_VERSION_CODE:-}"
	[ -n "$_code" ] && echo "$_code" >"$DATADIR/native_version_code" 2>/dev/null
	# 分侧版本：Rust / C 各自一份，便于单独判断可更新
	case "$_impl" in
		c)
			echo "$_version" >"$DATADIR/native_version_c" 2>/dev/null
			[ -n "$_code" ] && echo "$_code" >"$DATADIR/native_version_code_c" 2>/dev/null
			;;
		*)
			echo "$_version" >"$DATADIR/native_version_rust" 2>/dev/null
			[ -n "$_code" ] && echo "$_code" >"$DATADIR/native_version_code_rust" 2>/dev/null
			;;
	esac
	qscd_conf_set native_impl "$_impl"
	qscd_conf_set native_daemon 1
	case "$_impl" in
		c) _impl_label="C" ;;
		*) _impl_label="Rust" ;;
	esac
	qsc_log info "事件等待器已切换为 ${_impl_label} 版（来源：${_from:-unknown}）"
	qscd_restart_service
	return 0
}

# 清单里按实现取 version / versionCode；旧清单回退顶栏字段
qscd_remote_version_for() {
	_impl="$1"
	_v=""
	case "$_impl" in
		c) _v="$(qscd_manifest_get cVersion)" ;;
		*) _v="$(qscd_manifest_get rustVersion)" ;;
	esac
	[ -n "$_v" ] || _v="$(qscd_manifest_get version)"
	printf '%s' "$_v"
}

qscd_remote_code_for() {
	_impl="$1"
	_c=""
	case "$_impl" in
		c) _c="$(qscd_manifest_get cVersionCode)" ;;
		*) _c="$(qscd_manifest_get rustVersionCode)" ;;
	esac
	[ -n "$_c" ] || _c="$(qscd_manifest_get versionCode)"
	printf '%s' "$_c" | tr -cd '0-9'
}

qscd_local_code_for() {
	_impl="$1"
	_c=""
	case "$_impl" in
		c) _c="$(cat "$DATADIR/native_version_code_c" 2>/dev/null | tr -cd '0-9')" ;;
		*) _c="$(cat "$DATADIR/native_version_code_rust" 2>/dev/null | tr -cd '0-9')" ;;
	esac
	# 旧安装只有总码：仅当当前正在用该实现时才回退
	if [ -z "$_c" ]; then
		_used="$(cat "$DATADIR/native_impl_used" 2>/dev/null | tr -d ' \r\n' | tr 'A-Z' 'a-z')"
		[ "$_used" = "$_impl" ] &&
			_c="$(cat "$DATADIR/native_version_code" 2>/dev/null | tr -cd '0-9')"
	fi
	printf '%s' "$_c"
}

qscd_local_version_for() {
	_impl="$1"
	_v=""
	case "$_impl" in
		c) _v="$(cat "$DATADIR/native_version_c" 2>/dev/null | tr -d ' \r\n')" ;;
		*) _v="$(cat "$DATADIR/native_version_rust" 2>/dev/null | tr -d ' \r\n')" ;;
	esac
	if [ -z "$_v" ]; then
		_used="$(cat "$DATADIR/native_impl_used" 2>/dev/null | tr -d ' \r\n' | tr 'A-Z' 'a-z')"
		[ "$_used" = "$_impl" ] &&
			_v="$(cat "$DATADIR/native_version" 2>/dev/null | tr -d ' \r\n')"
	fi
	printf '%s' "$_v"
}

cmd_status() {
	_suffix="$(qscd_arch_suffix)"
	out ok 1
	out arch "${_suffix:-unsupported}"
	if [ -x "$BINDIR/qscd" ]; then
		out installed 1
	else
		out installed 0
	fi
	_impl="$(cat "$DATADIR/native_impl_used" 2>/dev/null |
		tr -d ' \r\n' | tr 'A-Z' 'a-z')"
	if [ "$_impl" != "rust" ] && [ "$_impl" != "c" ]; then
		_impl="$(sed -n 's/^native_impl=//p' "$CONF" 2>/dev/null |
			head -n1 | tr -d ' \r\n' | tr 'A-Z' 'a-z')"
	fi
	case "$_impl" in rust|c) ;; *) _impl="" ;; esac
	out impl "$_impl"
	out local_version "$(cat "$DATADIR/native_version" 2>/dev/null | tr -d ' \r\n')"
	out local_version_code "$(cat "$DATADIR/native_version_code" 2>/dev/null | tr -d ' \r\n')"
	out local_version_rust "$(cat "$DATADIR/native_version_rust" 2>/dev/null | tr -d ' \r\n')"
	out local_version_code_rust "$(cat "$DATADIR/native_version_code_rust" 2>/dev/null | tr -d ' \r\n')"
	out local_version_c "$(cat "$DATADIR/native_version_c" 2>/dev/null | tr -d ' \r\n')"
	out local_version_code_c "$(cat "$DATADIR/native_version_code_c" 2>/dev/null | tr -d ' \r\n')"
	out src "$(cat "$DATADIR/native_src" 2>/dev/null | tr -d ' \r\n')"
	# 模块自带的候选（sh 版一个都没有）
	_bundled=""
	[ -f "$BINDIR/qscd-${_suffix}" ] && _bundled="rust"
	if [ -f "$BINDIR/qscdc-${_suffix}" ]; then
		if [ -n "$_bundled" ]; then
			_bundled="rust,c"
		else
			_bundled="c"
		fi
	fi
	out bundled "$_bundled"
	if [ -x "$BINDIR/qscd" ] && "$BINDIR/qscd" probe >/dev/null 2>&1; then
		out probe 1
	else
		out probe 0
	fi
	_selftest_out=""
	_selftest_ok=0
	_features=""
	if [ -x "$BINDIR/qscd" ]; then
		_selftest_out="$("$BINDIR/qscd" selftest 2>/dev/null)"
		[ "$?" -eq 0 ] && _selftest_ok=1
		_features="$("$BINDIR/qscd" features 2>/dev/null | tr -d '\r\n')"
	fi
	out selftest "$_selftest_ok"
	out selftest_netlink "$(printf '%s\n' "$_selftest_out" | sed -n 's/^netlink=//p')"
	out selftest_sysfs "$(printf '%s\n' "$_selftest_out" | sed -n 's/^sysfs=//p')"
	out snapshot_source "$(printf '%s\n' "$_selftest_out" | sed -n 's/^snapshot_source=//p')"
	out snapshot_level "$(printf '%s\n' "$_selftest_out" | sed -n 's/^snapshot_level=//p')"
	out snapshot_temp "$(printf '%s\n' "$_selftest_out" | sed -n 's/^snapshot_temp=//p')"
	out snapshot_failure "$(printf '%s\n' "$_selftest_out" | sed -n 's/^snapshot_failure=//p')"
	out features "$_features"
	out last_wake "$(cat "$DATADIR/qscd_last_wake_reason" 2>/dev/null | tr -d '\r\n')"
	out wait_failure "$(awk -F= '$1 == "reason" { print $2; exit }' "$DATADIR/qscd_unusable" 2>/dev/null)"
	out wait_failure_mode "$(awk -F= '$1 == "mode" { print $2; exit }' "$DATADIR/qscd_unusable" 2>/dev/null)"
	out wait_failure_rc "$(awk -F= '$1 == "rc" { print $2; exit }' "$DATADIR/qscd_unusable" 2>/dev/null)"
	out wait_failure_at "$(awk -F= '$1 == "at" { print $2; exit }' "$DATADIR/qscd_unusable" 2>/dev/null)"
	out wait_failure_time "$(awk -F= '$1 == "time" { print $2; exit }' "$DATADIR/qscd_unusable" 2>/dev/null)"
}

cmd_install() {
	_impl="$1"
	case "$_impl" in
		rust | c) ;;
		*) fail "bad_impl" ;;
	esac
	_suffix="$(qscd_arch_suffix)"
	[ -n "$_suffix" ] || fail "unsupported_arch"

	qscd_progress 5 prepare
	mkdir -p "$TMPDIR" 2>/dev/null
	rm -f "$TMPDIR/manifest.json" "$TMPDIR/qscd" 2>/dev/null

	qscd_progress 15 manifest
	if [ -f "$MANIFEST_URL" ]; then
		cp -f "$MANIFEST_URL" "$TMPDIR/manifest.json" 2>/dev/null \
			|| fail "manifest_download_failed"
		[ -s "$TMPDIR/manifest.json" ] || fail "manifest_download_failed"
	else
		qscd_download "$MANIFEST_URL" "$TMPDIR/manifest.json" || fail "manifest_download_failed"
	fi

	_name="qscd-${_impl}-${_suffix}"
	_want="$(qscd_manifest_get "$_name" | tr 'A-F' 'a-f')"
	[ -n "$_want" ] || fail "manifest_no_entry"
	_remote_version="$(qscd_remote_version_for "$_impl")"
	qscd_valid_version "$_remote_version" || fail "manifest_invalid_version"
	_remote_code="$(qscd_remote_code_for "$_impl")"
	export QSCD_REMOTE_VERSION_CODE="$_remote_code"
	_sha_len="$(printf '%s' "$_want" | wc -c | tr -d ' ')"
	case "$_want" in *[!0-9a-fA-F]*) fail "manifest_invalid_sha256" ;; esac
	[ "$_sha_len" = "64" ] || fail "manifest_invalid_sha256"

	qscd_progress 35 binary
	_bin_url="$(qscd_manifest_get "${_name}Url")"
	if [ -z "$_bin_url" ]; then
		_base="$(qscd_manifest_get baseUrl)"
		if [ -n "$_base" ]; then
			_bin_url="${_base%/}/$_name"
		else
			_bin_url="$PAGES_BASE/qscd/$_name"
		fi
	fi
	# 更新通道可预下载到本地，避开设备 curl 打不开通道 CDN 的情况
	if [ -n "${QSCD_LOCAL_BIN:-}" ] && [ -f "$QSCD_LOCAL_BIN" ]; then
		cp -f "$QSCD_LOCAL_BIN" "$TMPDIR/qscd" 2>/dev/null || fail "download_failed"
		[ -s "$TMPDIR/qscd" ] || fail "download_failed"
	else
		qscd_download "$_bin_url" "$TMPDIR/qscd" || fail "download_failed"
	fi

	qscd_progress 65 verify
	_got="$(qscd_sha256 "$TMPDIR/qscd")"
	[ -n "$_got" ] || fail "no_sha256_tool"
	if [ "$_got" != "$_want" ]; then
		rm -f "$TMPDIR/qscd" 2>/dev/null
		fail "sha256_mismatch"
	fi

	qscd_progress 82 activate
	if ! qscd_activate "$TMPDIR/qscd" "$_impl" download "$_remote_version"; then
		rm -rf "$TMPDIR" 2>/dev/null
		fail "probe_failed"
	fi
	rm -rf "$TMPDIR" 2>/dev/null
	qscd_progress 100 "done"
	out ok 1
	out impl "$_impl"
	out src download
	out version "$_remote_version"
	out version_code "$_remote_code"
}

cmd_use() {
	_impl="$1"
	_suffix="$(qscd_arch_suffix)"
	[ -n "$_suffix" ] || fail "unsupported_arch"
	case "$_impl" in
		rust) _src="$BINDIR/qscd-${_suffix}" ;;
		c) _src="$BINDIR/qscdc-${_suffix}" ;;
		*) fail "bad_impl" ;;
	esac
	[ -f "$_src" ] || fail "not_bundled"
	qscd_progress 35 activate
	_local_version="$(qscd_module_version)"
	qscd_valid_version "$_local_version" || _local_version=""
	qscd_activate "$_src" "$_impl" bundled "$_local_version" || fail "probe_failed"
	qscd_progress 100 "done"
	out ok 1
	out impl "$_impl"
	out src bundled
}

cmd_remove() {
	rm -f "$BINDIR/qscd" "$DATADIR/native_impl_used" "$DATADIR/native_src" \
		"$DATADIR/native_version" "$DATADIR/native_version_code" \
		"$DATADIR/native_version_rust" "$DATADIR/native_version_code_rust" \
		"$DATADIR/native_version_c" "$DATADIR/native_version_code_c" 2>/dev/null
	rm -f "$PROGRESS_FILE" 2>/dev/null
	qscd_conf_set native_daemon 0
	qscd_restart_service
	out ok 1
	out installed 0
}

cmd_check() {
	_impl="$1"
	[ -n "$_impl" ] || _impl="$(cat "$DATADIR/native_impl_used" 2>/dev/null |
		tr -d ' \r\n' | tr 'A-Z' 'a-z')"
	case "$_impl" in rust|c) ;; *) fail "bad_impl" ;; esac
	_suffix="$(qscd_arch_suffix)"
	[ -n "$_suffix" ] || fail "unsupported_arch"
	qscd_progress 10 manifest
	mkdir -p "$TMPDIR" 2>/dev/null
	rm -f "$TMPDIR/manifest.json" 2>/dev/null
	if [ -f "$MANIFEST_URL" ]; then
		cp -f "$MANIFEST_URL" "$TMPDIR/manifest.json" 2>/dev/null \
			|| fail "manifest_download_failed"
		[ -s "$TMPDIR/manifest.json" ] || fail "manifest_download_failed"
	else
		qscd_download "$MANIFEST_URL" "$TMPDIR/manifest.json" || fail "manifest_download_failed"
	fi
	_remote_version="$(qscd_remote_version_for "$_impl")"
	qscd_valid_version "$_remote_version" || fail "manifest_invalid_version"
	_remote_code="$(qscd_remote_code_for "$_impl")"
	_name="qscd-${_impl}-${_suffix}"
	_remote_hash="$(qscd_manifest_get "$_name" | tr 'A-F' 'a-f')"
	[ -n "$_remote_hash" ] || fail "manifest_no_entry"
	_hash_len="$(printf '%s' "$_remote_hash" | wc -c | tr -d ' ')"
	case "$_remote_hash" in *[!0-9a-f]*) fail "manifest_invalid_sha256" ;; esac
	[ "$_hash_len" = "64" ] || fail "manifest_invalid_sha256"
	_local_version="$(qscd_local_version_for "$_impl")"
	_local_code="$(qscd_local_code_for "$_impl")"
	_local_hash=""
	_used="$(cat "$DATADIR/native_impl_used" 2>/dev/null | tr -d ' \r\n' | tr 'A-Z' 'a-z')"
	# 仅当前正在运行的实现才有可比对的 bin/qscd 哈希
	if [ "$_used" = "$_impl" ] && [ -f "$BINDIR/qscd" ]; then
		_local_hash="$(qscd_sha256 "$BINDIR/qscd")"
	fi
	_hash_match=0
	[ -n "$_local_hash" ] && [ "$_local_hash" = "$_remote_hash" ] && _hash_match=1
	_state=unknown
	_update=0
	if [ -n "$_remote_code" ] && [ -n "$_local_code" ]; then
		if [ "$_remote_code" -gt "$_local_code" ] 2>/dev/null; then
			_state=update
			_update=1
		elif [ "$_remote_code" -eq "$_local_code" ] 2>/dev/null; then
			_state=same
		else
			_state=local_newer
		fi
	elif qscd_valid_version "$_local_version"; then
		case "$(qscd_version_compare "$_remote_version" "$_local_version")" in
			0) _state=same ;;
			1) _state=update; _update=1 ;;
			-1) _state=local_newer ;;
		esac
	fi
	# 版本号相同但文件被替换/损坏时也必须允许重新下载修复
	if [ "$_used" = "$_impl" ] && [ -f "$BINDIR/qscd" ] && [ "$_hash_match" != "1" ]; then
		_update=1
	fi
	rm -rf "$TMPDIR" 2>/dev/null
	qscd_progress 100 "done"
	out ok 1
	out impl "$_impl"
	out local_version "$_local_version"
	out local_version_code "$_local_code"
	out remote_version "$_remote_version"
	out remote_version_code "$_remote_code"
	out version_state "$_state"
	out update_available "$_update"
	out hash_match "$_hash_match"
}

case "$1" in
	status) cmd_status ;;
	check) cmd_check "$2" ;;
	install) cmd_install "$2" ;;
	use) cmd_use "$2" ;;
	remove) cmd_remove ;;
	*)
		out ok 0
		out error "usage"
		exit 1
		;;
esac
