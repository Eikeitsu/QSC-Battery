#!/system/bin/sh
# 机型资料上报：组 JSON → POST Worker（开 GitHub Issue）
# 同意文件：data/device_report_consent=1
# 成功标记：data/device_report_sent（version + dedupe_key）
# 停充正常上报：data/device_report_stop_ok_sent（成功后不再上报）

# 默认三域名：org → net → workers.dev
QSC_DEVICE_REPORT_URL_ORG="https://qsc.angelxyj.dpdns.org/v1/report"
QSC_DEVICE_REPORT_URL_NET="https://qsc.angelxyj.ds5.net/v1/report"
QSC_DEVICE_REPORT_URL_DEV="https://qsc-device-db.xuxiaomo.workers.dev/v1/report"

# 输出待尝试的上报 URL（每行一个）
qsc_device_report_urls() {
	if [ -n "${QSC_DEVICE_REPORT_URL:-}" ]; then
		printf '%s\n' "$QSC_DEVICE_REPORT_URL"
		return 0
	fi
	if [ -f "$DATADIR/device_report_url" ]; then
		# 支持多行覆盖；忽略空行与 # 注释
		awk 'NF && $1 !~ /^#/ { gsub(/\r/,""); print }' "$DATADIR/device_report_url" 2>/dev/null
		return 0
	fi
	printf '%s\n' \
		"$QSC_DEVICE_REPORT_URL_ORG" \
		"$QSC_DEVICE_REPORT_URL_NET" \
		"$QSC_DEVICE_REPORT_URL_DEV"
}

# 兼容旧调用：返回第一个 URL
qsc_device_report_url() {
	qsc_device_report_urls | head -n 1
}

qsc_device_report_consented() {
	# 无标记文件 = 默认同意；显式写 0 才关闭
	[ -f "$DATADIR/device_report_consent" ] || return 0
	grep -q '^1' "$DATADIR/device_report_consent" 2>/dev/null
}

qsc_device_report_set_consent() {
	local v="${1:-0}"
	mkdir -p "$DATADIR" 2>/dev/null
	echo "$v" >"$DATADIR/device_report_consent" 2>/dev/null
}

# 简单 JSON 字符串转义（单行）
qsc_json_escape() {
	printf '%s' "$1" | sed 's/\\/\\\\/g;s/"/\\"/g;s/	/\\t/g' | tr -d '\r\n'
}

# 多行 → JSON 字符串（\\n）；空输入则无输出
qsc_json_escape_multiline() {
	sed 's/\\/\\\\/g;s/"/\\"/g;s/\t/\\t/g;s/\r$//' | awk 'BEGIN{ORS="\\n"} {print}' | sed 's/\\n$//'
}

# Issue 正文内联诊断上限（字节）；超出才 multipart + Worker 建 Gist
QSC_DEVICE_REPORT_DIAG_INLINE_MAX="${QSC_DEVICE_REPORT_DIAG_INLINE_MAX:-48000}"

# 读本机诊断摘要（有则附带）。超出 INLINE_MAX 则截断，并由 post 附带原文件
qsc_device_report_diagnose_excerpt() {
	local f="/sdcard/qsc_diagnose.txt"
	[ -f "$f" ] || return 1
	if head -c 1 "$f" >/dev/null 2>&1; then
		head -c "$QSC_DEVICE_REPORT_DIAG_INLINE_MAX" "$f" 2>/dev/null
	else
		head -n 1200 "$f" 2>/dev/null
	fi
}

# 无诊断或空文件时跑 diagnose.sh（仅本地；勿与网络 POST 共用超时）
# 由 APP/WebUI 在提交前单独调用；qsc_device_report_post 本身不再自动跑。
qsc_device_report_ensure_diagnose() {
	local f="/sdcard/qsc_diagnose.txt" diag=""
	if [ -f "$f" ] && [ -s "$f" ]; then
		return 0
	fi
	diag="${BINDIR:-$MODDIR/bin}/diagnose.sh"
	[ -f "$diag" ] || return 1
	chmod 0755 "$diag" 2>/dev/null
	sh "$diag" >/dev/null 2>&1 || true
	[ -f "$f" ] && [ -s "$f" ]
}

# 测开关日志摘要（有则附带）；过大截断
QSC_DEVICE_REPORT_SWITCH_LOG_MAX="${QSC_DEVICE_REPORT_SWITCH_LOG_MAX:-12000}"
qsc_device_report_switch_log_excerpt() {
	local f="$DATADIR/switch_test.log"
	[ -f "$f" ] && [ -s "$f" ] || return 1
	if head -c 1 "$f" >/dev/null 2>&1; then
		head -c "$QSC_DEVICE_REPORT_SWITCH_LOG_MAX" "$f" 2>/dev/null
	else
		head -n 400 "$f" 2>/dev/null
	fi
}

# 诊断文件字节数；无文件则空
qsc_device_report_diagnose_bytes() {
	local f="/sdcard/qsc_diagnose.txt" n
	[ -f "$f" ] || return 1
	n="$(wc -c <"$f" 2>/dev/null | tr -d ' \r\n')"
	case "$n" in ""|*[!0-9]*) return 1 ;; esac
	printf '%s' "$n"
}

qsc_device_report_dedupe_key() {
	local device model fp_short path start stop kind="$1"
	device="$(qsc_prop ro.product.device 2>/dev/null || getprop ro.product.device)"
	model="$(qsc_prop ro.product.model 2>/dev/null || getprop ro.product.model)"
	fp_short="$(qsc_device_fp_short 2>/dev/null)"
	path="$(qsc_profile_get preferred_switch 2>/dev/null)"
	start="$(qsc_profile_get preferred_start 2>/dev/null)"
	stop="$(qsc_profile_get preferred_stop 2>/dev/null)"
	if [ "$kind" = "device-adapt" ] && [ -n "$path" ]; then
		_raw="${device}|${model}|${fp_short}|${path}|${start}|${stop}"
	elif [ "$kind" != "device-adapt" ] && qsc_device_report_read_active 2>/dev/null &&
		[ -n "$QSC_REPORT_ACTIVE_PATH" ]; then
		# 有生效节点（停充已验证）：身份 + 生效节点各自一条，与开机仅身份的上报不冲突
		_raw="${device}|${model}|${fp_short}|active|${QSC_REPORT_ACTIVE_PATH}|${QSC_REPORT_ACTIVE_START}|${QSC_REPORT_ACTIVE_STOP}"
	else
		_raw="${device}|${model}|${fp_short}|identity"
	fi
	if command -v sha256sum >/dev/null 2>&1; then
		printf '%s' "$_raw" | sha256sum | awk '{print $1}'
	else
		printf '%s' "$_raw" | tr -c 'A-Za-z0-9' '_' | cut -c1-64
	fi
}

# 读 data/active_switch → 置 QSC_REPORT_ACTIVE_{PATH,START,STOP}；无则返回 1
qsc_device_report_read_active() {
	local entry
	QSC_REPORT_ACTIVE_PATH=
	QSC_REPORT_ACTIVE_START=
	QSC_REPORT_ACTIVE_STOP=
	[ -f "$DATADIR/active_switch" ] || return 1
	entry="$(cat "$DATADIR/active_switch" 2>/dev/null | tr -d ' \r\n')"
	[ -n "$entry" ] || return 1
	if type qsc_parse_normalized_switch_entry >/dev/null 2>&1 &&
		qsc_parse_normalized_switch_entry "$entry"; then
		QSC_REPORT_ACTIVE_PATH="$QSC_SW_ROUTE"
		QSC_REPORT_ACTIVE_START="$QSC_SW_START"
		QSC_REPORT_ACTIVE_STOP="$QSC_SW_STOP"
		[ -n "$QSC_REPORT_ACTIVE_PATH" ] || return 1
		return 0
	fi
	# 兜底：仅路径
	QSC_REPORT_ACTIVE_PATH="${entry%%,*}"
	[ -n "$QSC_REPORT_ACTIVE_PATH" ] || return 1
	return 0
}

qsc_device_report_build_json() {
	local kind="${1:-device-report}"
	local dedupe market model device brand manu release sdk display incr fp fps rom board plat soc
	local pref_path pref_start pref_stop pref_re path_json=""
	local act_path="" act_start="" act_stop=""
	type qsc_device_identity_print_kv >/dev/null 2>&1 || return 1
	dedupe="$(qsc_device_report_dedupe_key "$kind")"
	market="$(qsc_device_marketname)"
	model="$(qsc_prop ro.product.model)"
	device="$(qsc_prop ro.product.device)"
	brand="$(qsc_prop ro.product.brand)"
	manu="$(qsc_prop ro.product.manufacturer)"
	release="$(qsc_prop ro.build.version.release)"
	sdk="$(qsc_prop ro.build.version.sdk)"
	display="$(qsc_prop ro.build.display.id)"
	incr="$(qsc_prop ro.build.version.incremental)"
	fp="$(qsc_prop ro.build.fingerprint)"
	fps="$(qsc_device_fp_short)"
	rom="$(qsc_device_rom_label)"
	board="$(qsc_prop ro.product.board)"
	plat="$(qsc_prop ro.board.platform)"
	soc="$(qsc_prop ro.soc.model)"
	pref_path="$(qsc_profile_get preferred_switch 2>/dev/null)"
	pref_start="$(qsc_profile_get preferred_start 2>/dev/null)"
	pref_stop="$(qsc_profile_get preferred_stop 2>/dev/null)"
	pref_re="$(qsc_profile_get reassert 2>/dev/null)"
	if qsc_device_report_read_active; then
		act_path="$QSC_REPORT_ACTIVE_PATH"
		act_start="$QSC_REPORT_ACTIVE_START"
		act_stop="$QSC_REPORT_ACTIVE_STOP"
	fi
	# 候选：list_switch 全条目 path,start=,stop=（前 20），便于适配而非只有裸路径
	if [ -f "$LIST_SWITCH" ]; then
		path_json="$(
			awk 'NF{print}' "$LIST_SWITCH" 2>/dev/null | head -n 20 | while read -r line; do
				[ -n "$line" ] || continue
				printf '"%s",' "$(qsc_json_escape "$line")"
			done | sed 's/,$//'
		)"
	fi
	mod_ver="$(grep '^version=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2-)"
	[ -z "$mod_ver" ] && mod_ver="$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
	# 测开关结果 / 状态 / 日志（test_switch 写入；有则附带，不强求跑过）
	st_path=""
	st_ok=""
	st_result=""
	st_status=""
	st_log=""
	if [ -f "$DATADIR/switch_test_result" ]; then
		st_result="$(tr -d '\r' <"$DATADIR/switch_test_result" | head -n 1)"
		case "$st_result" in
			ok\ path=*)
				st_ok=true
				st_path="${st_result#ok path=}"
				;;
			*)
				st_ok=false
				;;
		esac
	fi
	if [ -f "$DATADIR/switch_test_status" ]; then
		st_status="$(tr -d '\r' <"$DATADIR/switch_test_status" | head -n 1)"
	fi
	st_log="$(qsc_device_report_switch_log_excerpt 2>/dev/null | qsc_json_escape_multiline)"
	printf '{'
	printf '"schema_version":1,'
	printf '"kind":"%s",' "$(qsc_json_escape "$kind")"
	printf '"dedupe_key":"%s",' "$(qsc_json_escape "$dedupe")"
	printf '"reported_at":"%s",' "$(date -u +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date +%F_%T)"
	if [ -n "$mod_ver" ]; then
		printf '"module_version":"%s",' "$(qsc_json_escape "$mod_ver")"
	fi
	printf '"identity":{'
	printf '"marketname":"%s",' "$(qsc_json_escape "$market")"
	printf '"model":"%s",' "$(qsc_json_escape "$model")"
	printf '"device":"%s",' "$(qsc_json_escape "$device")"
	printf '"brand":"%s",' "$(qsc_json_escape "$brand")"
	printf '"manufacturer":"%s",' "$(qsc_json_escape "$manu")"
	printf '"release":"%s",' "$(qsc_json_escape "$release")"
	printf '"sdk":"%s",' "$(qsc_json_escape "$sdk")"
	printf '"display_id":"%s",' "$(qsc_json_escape "$display")"
	printf '"incremental":"%s",' "$(qsc_json_escape "$incr")"
	printf '"fingerprint":"%s",' "$(qsc_json_escape "$fp")"
	printf '"fp_short":"%s",' "$(qsc_json_escape "$fps")"
	printf '"rom":"%s",' "$(qsc_json_escape "$rom")"
	printf '"board":"%s",' "$(qsc_json_escape "$board")"
	printf '"platform":"%s",' "$(qsc_json_escape "$plat")"
	printf '"soc":"%s"' "$(qsc_json_escape "$soc")"
	printf '},'
	if [ -n "$pref_path" ]; then
		printf '"preferred":{'
		printf '"path":"%s",' "$(qsc_json_escape "$pref_path")"
		printf '"start":"%s",' "$(qsc_json_escape "$pref_start")"
		printf '"stop":"%s",' "$(qsc_json_escape "$pref_stop")"
		printf '"reassert":"%s"' "$(qsc_json_escape "$pref_re")"
		printf '},'
	fi
	# 本次实际生效停充节点（power_stop 成功时写入的 active_switch）
	if [ -n "$act_path" ]; then
		printf '"active":{'
		printf '"path":"%s",' "$(qsc_json_escape "$act_path")"
		printf '"start":"%s",' "$(qsc_json_escape "$act_start")"
		printf '"stop":"%s"' "$(qsc_json_escape "$act_stop")"
		printf '},'
	fi
	if [ -n "$st_result" ] || [ -n "$st_status" ] || [ -n "$st_log" ]; then
		printf '"switch_test":{'
		printf '"ok":%s' "${st_ok:-false}"
		[ -n "$st_path" ] && printf ',"path":"%s"' "$(qsc_json_escape "$st_path")"
		[ -n "$st_result" ] && printf ',"result":"%s"' "$(qsc_json_escape "$st_result")"
		[ -n "$st_status" ] && printf ',"status":"%s"' "$(qsc_json_escape "$st_status")"
		[ -n "$st_log" ] && printf ',"log_excerpt":"%s"' "$st_log"
		printf '},'
	fi
	printf '"candidates":[%s]' "${path_json}"
	# 诊断：正文内联摘要；超限则 diagnose_truncated=true，由 curl multipart 附原文件
	_diag_bytes="$(qsc_device_report_diagnose_bytes 2>/dev/null || true)"
	_diag="$(qsc_device_report_diagnose_excerpt 2>/dev/null | qsc_json_escape_multiline)"
	_diag_trunc=false
	if [ -n "$_diag_bytes" ] && [ "$_diag_bytes" -gt "$QSC_DEVICE_REPORT_DIAG_INLINE_MAX" ] 2>/dev/null; then
		_diag_trunc=true
	fi
	if [ -n "$_diag" ]; then
		printf ',"diagnose_excerpt":"%s"' "$_diag"
	fi
	if [ -n "$_diag_bytes" ]; then
		printf ',"diagnose_bytes":%s,"diagnose_truncated":%s' "$_diag_bytes" "$_diag_trunc"
	fi
	printf '}'
	echo
}

# 单 URL 网络超时（只约束 curl/wget 本身；组 JSON / 读诊断等本地前置不受此限）
# 连接含 DNS+TLS，弱网/被干扰时宜留余量；整请求含上传 body。
# 三域名串行仍只在后台跑，不挡 Magisk 安装 UI / 主服务循环。
QSC_DEVICE_REPORT_CONNECT_TIMEOUT="${QSC_DEVICE_REPORT_CONNECT_TIMEOUT:-10}"
QSC_DEVICE_REPORT_MAX_TIME="${QSC_DEVICE_REPORT_MAX_TIME:-25}"
# 带完整诊断文件上传时略放宽（multipart）
QSC_DEVICE_REPORT_MAX_TIME_FILE="${QSC_DEVICE_REPORT_MAX_TIME_FILE:-45}"
QSC_DEVICE_REPORT_DIAG_FILE="${QSC_DEVICE_REPORT_DIAG_FILE:-/sdcard/qsc_diagnose.txt}"
# 原始诊断附件大小上限（字节）；超出则仍只带正文摘要
QSC_DEVICE_REPORT_DIAG_MAX_BYTES="${QSC_DEVICE_REPORT_DIAG_MAX_BYTES:-524288}"

# POST 单个 URL；0=成功/409 已存在；非 0=失败
# 有 curl 且诊断文件不太大时：multipart 附带原文件（Worker 转存为 Gist 链接）
qsc_device_report_post_one() {
	local url="$1" code=0
	local diag="$QSC_DEVICE_REPORT_DIAG_FILE"
	local max_t="$QSC_DEVICE_REPORT_MAX_TIME"
	local use_mp=0 diag_sz=0
	[ -n "$url" ] || return 1
	rm -f "$DATADIR/device_report_last_response" "$DATADIR/device_report_last_error" 2>/dev/null
	# 仅当诊断超出 Issue 内联上限时才 multipart 上传原文件（否则正文已是全文，更快）
	if [ -f "$diag" ]; then
		diag_sz="$(wc -c <"$diag" 2>/dev/null | tr -d ' \r\n')"
		case "$diag_sz" in
			""|*[!0-9]*) diag_sz=0 ;;
		esac
		if [ "$diag_sz" -gt "$QSC_DEVICE_REPORT_DIAG_INLINE_MAX" ] &&
			[ "$diag_sz" -le "$QSC_DEVICE_REPORT_DIAG_MAX_BYTES" ]; then
			use_mp=1
			max_t="$QSC_DEVICE_REPORT_MAX_TIME_FILE"
		fi
	fi
	if command -v curl >/dev/null 2>&1; then
		if [ "$use_mp" = "1" ]; then
			code="$(
				curl -sS -o "$DATADIR/device_report_last_response" \
					-w '%{http_code}' \
					--connect-timeout "$QSC_DEVICE_REPORT_CONNECT_TIMEOUT" \
					--max-time "$max_t" \
					-X POST \
					-F "meta=<${DATADIR}/device_report_pending.json;type=application/json" \
					-F "diagnose=@${diag};type=text/plain;filename=qsc_diagnose.txt" \
					"$url" 2>"$DATADIR/device_report_last_error"
			)" || code="000"
		else
			code="$(
				curl -sS -o "$DATADIR/device_report_last_response" \
					-w '%{http_code}' \
					--connect-timeout "$QSC_DEVICE_REPORT_CONNECT_TIMEOUT" \
					--max-time "$max_t" \
					-X POST -H 'Content-Type: application/json' \
					--data-binary @"$DATADIR/device_report_pending.json" \
					"$url" 2>"$DATADIR/device_report_last_error"
			)" || code="000"
		fi
	elif command -v wget >/dev/null 2>&1; then
		# wget 难取状态码：成功写文件即认；失败看 stderr
		_wget_ok=0
		if command -v timeout >/dev/null 2>&1; then
			timeout "$QSC_DEVICE_REPORT_MAX_TIME" wget -qO "$DATADIR/device_report_last_response" \
				--header='Content-Type: application/json' \
				--post-file="$DATADIR/device_report_pending.json" \
				-T "$QSC_DEVICE_REPORT_CONNECT_TIMEOUT" --tries=1 \
				"$url" 2>"$DATADIR/device_report_last_error" && _wget_ok=1
		else
			wget -qO "$DATADIR/device_report_last_response" \
				--header='Content-Type: application/json' \
				--post-file="$DATADIR/device_report_pending.json" \
				-T "$QSC_DEVICE_REPORT_CONNECT_TIMEOUT" --tries=1 \
				"$url" 2>"$DATADIR/device_report_last_error" && _wget_ok=1
		fi
		if [ "$_wget_ok" = "1" ]; then
			if grep -q '"ok"[[:space:]]*:[[:space:]]*true' "$DATADIR/device_report_last_response" 2>/dev/null; then
				code=200
			elif grep -qi 'duplicate' "$DATADIR/device_report_last_response" 2>/dev/null; then
				code=409
			else
				code=200
			fi
		else
			code=000
			if grep -qi 'duplicate\|409' "$DATADIR/device_report_last_error" 2>/dev/null \
				|| grep -qi 'duplicate\|409' "$DATADIR/device_report_last_response" 2>/dev/null; then
				code=409
			fi
		fi
	else
		return 2
	fi
	case "$code" in
		200|201|204) return 0 ;;
		409) return 0 ;; # 服务端排重：视为已送达
		*)
			printf 'http=%s url=%s\n' "$code" "$url" >>"$DATADIR/device_report_last_error" 2>/dev/null
			return 1
			;;
	esac
}

# 后台跑上报逻辑（不阻塞 Magisk 安装 UI / 主服务循环）
qsc_device_report_spawn() {
	local fn="$1"
	[ -n "$fn" ] || return 1
	[ -n "${MODDIR:-}" ] || return 1
	if command -v setsid >/dev/null 2>&1; then
		setsid sh -c '
			. "$1/bin/common.sh" 2>/dev/null || exit 0
			type "'"$fn"'" >/dev/null 2>&1 && '"$fn"'
		' _ "$MODDIR" </dev/null >/dev/null 2>&1 &
	else
		(
			. "$MODDIR/bin/common.sh" 2>/dev/null || exit 0
			type "$fn" >/dev/null 2>&1 && "$fn"
		) </dev/null >/dev/null 2>&1 &
	fi
}

qsc_device_report_post() {
	local kind="${1:-device-report}" body url rc=1 any=0
	type qsc_device_report_build_json >/dev/null 2>&1 || return 1
	mkdir -p "$DATADIR" 2>/dev/null
	# 适配：有 preferred 最佳（测开关建议但不强求）；无 preferred 的求助单必须有诊断。
	# list_switch 仅附件。本函数只做组包+网络 POST，不跑 diagnose（由调用方分步、分超时）。
	if [ "$kind" = "device-adapt" ]; then
		_pref="$(qsc_profile_get preferred_switch 2>/dev/null)"
		if [ -z "$_pref" ]; then
			if [ ! -f /sdcard/qsc_diagnose.txt ] || [ ! -s /sdcard/qsc_diagnose.txt ]; then
				printf 'device-adapt needs diagnose (/sdcard/qsc_diagnose.txt); run Action 音量下→上 or qsc_device_report_ensure_diagnose\n' \
					>"$DATADIR/device_report_last_error" 2>/dev/null
				return 3
			fi
		fi
	fi
	body="$(qsc_device_report_build_json "$kind")" || return 1
	printf '%s\n' "$body" >"$DATADIR/device_report_pending.json"
	if ! command -v curl >/dev/null 2>&1 && ! command -v wget >/dev/null 2>&1; then
		return 2
	fi
	while IFS= read -r url; do
		[ -n "$url" ] || continue
		any=1
		if qsc_device_report_post_one "$url"; then
			_dedupe="$(qsc_device_report_dedupe_key "$kind")"
			{
				echo "kind=$kind"
				echo "dedupe_key=$_dedupe"
				echo "at=$(date +%s 2>/dev/null)"
				echo "version=$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
				echo "url=$url"
			} >"$DATADIR/device_report_sent"
			rm -f "$DATADIR/device_report_pending.json" 2>/dev/null
			return 0
		fi
		rc=1
	done <<EOF
$(qsc_device_report_urls)
EOF
	[ "$any" = "1" ] || return 1
	return "$rc"
}

# 已同意且本 versionCode 未成功上报 → 尝试一次（调用方应放后台；失败静默）
# 机型资料（身份）不依赖停充是否有效，始终按 versionCode 上报；停充有效时另由 maybe_stop_ok / maybe_after_test 补报生效节点
qsc_device_report_maybe_auto() {
	local ver sent_ver
	qsc_device_report_consented || return 0
	ver="$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
	sent_ver="$(awk -F= '/^version=/{print $2; exit}' "$DATADIR/device_report_sent" 2>/dev/null)"
	[ -n "$ver" ] && [ "$ver" = "$sent_ver" ] && return 0
	qsc_device_report_post "device-report" >/dev/null 2>&1 || true
}

# 判定停充功能「正常」：
# - 插电 + power_switch + 电流态像已停住
# - 且能指出生效节点：优先 data/active_switch（本次实际写成功的节点），否则 preferred
qsc_device_report_stop_ok_ready() {
	local pref
	type qsc_ps_plugged >/dev/null 2>&1 || return 1
	qsc_ps_plugged || return 1
	[ -f "$DATADIR/power_switch" ] || return 1
	type qsc_charge_looks_stopped >/dev/null 2>&1 || return 1
	qsc_charge_looks_stopped || return 1
	if qsc_device_report_read_active; then
		[ -e "$QSC_REPORT_ACTIVE_PATH" ] || [ -f "$QSC_REPORT_ACTIVE_PATH" ] || return 1
		return 0
	fi
	pref="$(qsc_profile_get preferred_switch 2>/dev/null)"
	[ -n "$pref" ] || return 1
	[ -f "$pref" ] || [ -e "$pref" ] || return 1
	return 0
}

# 实际联网上报（供 spawn）；成功写 stop_ok_sent
qsc_device_report_do_stop_ok() {
	local path=""
	[ -f "$DATADIR/device_report_stop_ok_sent" ] && {
		rm -f "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
		return 0
	}
	if qsc_device_report_read_active; then
		path="$QSC_REPORT_ACTIVE_PATH"
	else
		path="$(qsc_profile_get preferred_switch 2>/dev/null)"
	fi
	if qsc_device_report_post "device-report" >/dev/null 2>&1; then
		{
			echo "at=$(date +%s 2>/dev/null)"
			echo "version=$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
			echo "path=$path"
			echo "trigger=stop_ok"
		} >"$DATADIR/device_report_stop_ok_sent"
	fi
	rm -f "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
}

# 停充正常后上报一次：本地判定同步，联网后台（不堵主循环）
qsc_device_report_maybe_stop_ok() {
	qsc_device_report_consented || return 0
	[ -f "$DATADIR/device_report_stop_ok_sent" ] && return 0
	[ -f "$DATADIR/device_report_stop_ok_pending" ] && return 0
	qsc_device_report_stop_ok_ready || return 0
	touch "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
	qsc_device_report_spawn qsc_device_report_do_stop_ok
}

qsc_device_report_do_after_test() {
	local pref
	[ -f "$DATADIR/device_report_stop_ok_sent" ] && {
		rm -f "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
		return 0
	}
	pref="$(qsc_profile_get preferred_switch 2>/dev/null)"
	[ -n "$pref" ] || {
		rm -f "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
		return 0
	}
	if qsc_device_report_post "device-report" >/dev/null 2>&1; then
		{
			echo "at=$(date +%s 2>/dev/null)"
			echo "version=$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
			echo "path=$pref"
			echo "trigger=test_switch"
		} >"$DATADIR/device_report_stop_ok_sent"
	fi
	rm -f "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
}

# 测开关已验证可逆有效：不等待插电电流态；联网后台
qsc_device_report_maybe_after_test() {
	local pref
	qsc_device_report_consented || return 0
	[ -f "$DATADIR/device_report_stop_ok_sent" ] && return 0
	[ -f "$DATADIR/device_report_stop_ok_pending" ] && return 0
	pref="$(qsc_profile_get preferred_switch 2>/dev/null)"
	[ -n "$pref" ] || return 0
	touch "$DATADIR/device_report_stop_ok_pending" 2>/dev/null
	qsc_device_report_spawn qsc_device_report_do_after_test
}
