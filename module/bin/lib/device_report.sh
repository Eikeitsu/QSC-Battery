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

# 读本机诊断全文摘要（有则附带；适配优先）
qsc_device_report_diagnose_excerpt() {
	local f="/sdcard/qsc_diagnose.txt"
	[ -f "$f" ] || return 1
	# 约 8KB / 200 行，避免 JSON 过大
	if head -c 1 "$f" >/dev/null 2>&1; then
		head -c 8000 "$f" 2>/dev/null
	else
		head -n 200 "$f" 2>/dev/null
	fi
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
	local dedupe market model device brand manu release sdk display incr fp fps board plat soc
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
	# 测开关结果（test_switch 写入）
	st_path=""
	st_ok=""
	if [ -f "$DATADIR/switch_test_result" ]; then
		_st="$(tr -d '\r' <"$DATADIR/switch_test_result" | head -n 1)"
		case "$_st" in
			ok\ path=*)
				st_ok=true
				st_path="${_st#ok path=}"
				;;
			none|*)
				st_ok=false
				;;
		esac
	fi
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
	if [ -n "$st_path" ]; then
		printf '"switch_test":{"ok":%s,"path":"%s"},' "${st_ok:-false}" "$(qsc_json_escape "$st_path")"
	fi
	printf '"candidates":[%s]' "${path_json}"
	# 诊断摘要：适配必尽量带；资料上报有文件也带
	_diag="$(qsc_device_report_diagnose_excerpt 2>/dev/null | qsc_json_escape_multiline)"
	if [ -n "$_diag" ]; then
		printf ',"diagnose_excerpt":"%s"' "$_diag"
	fi
	printf '}'
	echo
}

# POST 单个 URL；0=成功/409 已存在；非 0=失败
qsc_device_report_post_one() {
	local url="$1" code=0
	[ -n "$url" ] || return 1
	rm -f "$DATADIR/device_report_last_response" "$DATADIR/device_report_last_error" 2>/dev/null
	if command -v curl >/dev/null 2>&1; then
		code="$(
			curl -sS -o "$DATADIR/device_report_last_response" \
				-w '%{http_code}' \
				-X POST -H 'Content-Type: application/json' \
				--data-binary @"$DATADIR/device_report_pending.json" \
				"$url" 2>"$DATADIR/device_report_last_error"
		)" || code="000"
	elif command -v wget >/dev/null 2>&1; then
		# wget 难取状态码：成功写文件即认；失败看 stderr
		if wget -qO "$DATADIR/device_report_last_response" \
			--header='Content-Type: application/json' \
			--post-file="$DATADIR/device_report_pending.json" \
			"$url" 2>"$DATADIR/device_report_last_error"; then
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

qsc_device_report_post() {
	local kind="${1:-device-report}" body url rc=1 any=0
	type qsc_device_report_build_json >/dev/null 2>&1 || return 1
	mkdir -p "$DATADIR" 2>/dev/null
	# 适配提交必须已有 preferred（测开关成功写入）
	if [ "$kind" = "device-adapt" ]; then
		_pref="$(qsc_profile_get preferred_switch 2>/dev/null)"
		if [ -z "$_pref" ]; then
			printf 'device-adapt requires preferred_switch\n' >"$DATADIR/device_report_last_error" 2>/dev/null
			return 3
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

# 已同意且本 versionCode 未成功上报 → 尝试一次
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

# 停充正常后上报一次；成功写 device_report_stop_ok_sent，后续不再上报
qsc_device_report_maybe_stop_ok() {
	local path=""
	qsc_device_report_consented || return 0
	[ -f "$DATADIR/device_report_stop_ok_sent" ] && return 0
	qsc_device_report_stop_ok_ready || return 0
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
}

# 测开关已验证可逆有效：不等待插电电流态，直接记一次（仍需同意）
qsc_device_report_maybe_after_test() {
	qsc_device_report_consented || return 0
	[ -f "$DATADIR/device_report_stop_ok_sent" ] && return 0
	local pref
	pref="$(qsc_profile_get preferred_switch 2>/dev/null)"
	[ -n "$pref" ] || return 0
	if qsc_device_report_post "device-report" >/dev/null 2>&1; then
		{
			echo "at=$(date +%s 2>/dev/null)"
			echo "version=$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
			echo "path=$pref"
			echo "trigger=test_switch"
		} >"$DATADIR/device_report_stop_ok_sent"
	fi
}
