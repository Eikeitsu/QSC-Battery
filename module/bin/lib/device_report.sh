#!/system/bin/sh
# 机型资料上报：组 JSON → POST Worker（开 GitHub Issue）
# 同意文件：data/device_report_consent=1
# 成功标记：data/device_report_sent（version + dedupe_key）

QSC_DEVICE_REPORT_URL_DEFAULT="https://qsc-device-db.eikeitsu.workers.dev/v1/report"

qsc_device_report_url() {
	if [ -n "${QSC_DEVICE_REPORT_URL:-}" ]; then
		printf '%s' "$QSC_DEVICE_REPORT_URL"
		return 0
	fi
	if [ -f "$DATADIR/device_report_url" ]; then
		tr -d '\r\n' <"$DATADIR/device_report_url"
		return 0
	fi
	printf '%s' "$QSC_DEVICE_REPORT_URL_DEFAULT"
}

qsc_device_report_consented() {
	[ -f "$DATADIR/device_report_consent" ] || return 1
	grep -q '^1' "$DATADIR/device_report_consent" 2>/dev/null
}

qsc_device_report_set_consent() {
	local v="${1:-0}"
	mkdir -p "$DATADIR" 2>/dev/null
	echo "$v" >"$DATADIR/device_report_consent" 2>/dev/null
}

# 简单 JSON 字符串转义
qsc_json_escape() {
	printf '%s' "$1" | sed 's/\\/\\\\/g;s/"/\\"/g;s/	/\\t/g' | tr -d '\r\n'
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

qsc_device_report_build_json() {
	local kind="${1:-device-report}"
	local dedupe market model device brand manu release sdk display incr fp fps board plat soc
	local pref_path pref_start pref_stop pref_re path_json=""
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
	# 候选路径：list_switch 前 20 行仅路径
	if [ -f "$LIST_SWITCH" ]; then
		path_json="$(
			awk -F, 'NF{print $1}' "$LIST_SWITCH" 2>/dev/null | head -n 20 | while read -r p; do
				[ -n "$p" ] || continue
				printf '"%s",' "$(qsc_json_escape "$p")"
			done | sed 's/,$//'
		)"
	fi
	printf '{'
	printf '"schema_version":1,'
	printf '"kind":"%s",' "$(qsc_json_escape "$kind")"
	printf '"dedupe_key":"%s",' "$(qsc_json_escape "$dedupe")"
	printf '"reported_at":"%s",' "$(date -u +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date +%F_%T)"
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
	printf '"candidates":[%s]' "${path_json}"
	printf '}'
	echo
}

qsc_device_report_post() {
	local kind="${1:-device-report}" body url rc
	type qsc_device_report_build_json >/dev/null 2>&1 || return 1
	body="$(qsc_device_report_build_json "$kind")" || return 1
	url="$(qsc_device_report_url)"
	[ -n "$url" ] || return 1
	# 无 curl/wget 则落盘待 WebUI/APP 代发
	mkdir -p "$DATADIR" 2>/dev/null
	printf '%s\n' "$body" >"$DATADIR/device_report_pending.json"
	if command -v curl >/dev/null 2>&1; then
		curl -fsS -X POST -H 'Content-Type: application/json' \
			--data-binary @"$DATADIR/device_report_pending.json" \
			"$url" >"$DATADIR/device_report_last_response" 2>"$DATADIR/device_report_last_error"
		rc=$?
	elif command -v wget >/dev/null 2>&1; then
		wget -qO "$DATADIR/device_report_last_response" \
			--header='Content-Type: application/json' \
			--post-file="$DATADIR/device_report_pending.json" \
			"$url" 2>"$DATADIR/device_report_last_error"
		rc=$?
	else
		return 2
	fi
	[ "$rc" -eq 0 ] || return "$rc"
	_dedupe="$(qsc_device_report_dedupe_key "$kind")"
	{
		echo "kind=$kind"
		echo "dedupe_key=$_dedupe"
		echo "at=$(date +%s 2>/dev/null)"
		echo "version=$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2)"
	} >"$DATADIR/device_report_sent"
	rm -f "$DATADIR/device_report_pending.json" 2>/dev/null
	return 0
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
