#!/system/bin/sh
# 机型身份字段：诊断头 / meta / 资料库上报共用

qsc_prop() {
	getprop "$1" 2>/dev/null | tr -d '\r'
}

# 市场名：多厂商兜底
qsc_device_marketname() {
	local v
	for v in \
		"$(qsc_prop ro.product.marketname)" \
		"$(qsc_prop ro.product.odm.marketname)" \
		"$(qsc_prop ro.vendor.product.marketname)" \
		"$(qsc_prop ro.oppo.market.name)" \
		"$(qsc_prop ro.vendor.oplus.market.name)"
	do
		[ -n "$v" ] && { printf '%s' "$v"; return 0; }
	done
	printf '%s' "$(qsc_prop ro.product.model)"
}

# 打印人类可读诊断头（无尾部分隔线）
qsc_device_identity_print_header() {
	local market model device brand manu release sdk display incr fp board plat soc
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
	board="$(qsc_prop ro.product.board)"
	plat="$(qsc_prop ro.board.platform)"
	soc="$(qsc_prop ro.soc.model)"
	# fingerprint 过长时截断展示（完整值留给 key=value meta）
	case "$fp" in
		????????????????????????????????????????*)
			fp="$(printf '%s' "$fp" | cut -c1-96)…"
			;;
	esac
	echo "机型名称: ${market:-?}"
	echo "机型型号: ${model:-?}"
	echo "机型代号: ${device:-?}"
	echo "品牌/厂商: ${brand:-?}/${manu:-?}"
	echo "系统: Android ${release:-?} (SDK ${sdk:-?}) display=${display:-?} incremental=${incr:-?}"
	echo "指纹: ${fp:-?}"
	echo "芯片: ${board:-?} / ${plat:-?}"
	echo "SOC: ${soc:-?}"
	echo "内核: $(uname -r 2>/dev/null)"
	_mi="$(qsc_prop ro.mi.os.version.incremental)"
	[ -z "$_mi" ] && _mi="$(qsc_prop ro.mi.os.version)"
	[ -n "$_mi" ] && echo "HyperOS/MIUI: $_mi"
}

# key=value 块（bugreport meta / 上报）
qsc_device_identity_print_kv() {
	echo "marketname=$(qsc_device_marketname)"
	echo "model=$(qsc_prop ro.product.model)"
	echo "device=$(qsc_prop ro.product.device)"
	echo "brand=$(qsc_prop ro.product.brand)"
	echo "manufacturer=$(qsc_prop ro.product.manufacturer)"
	echo "release=$(qsc_prop ro.build.version.release)"
	echo "sdk=$(qsc_prop ro.build.version.sdk)"
	echo "display_id=$(qsc_prop ro.build.display.id)"
	echo "incremental=$(qsc_prop ro.build.version.incremental)"
	echo "fingerprint=$(qsc_prop ro.build.fingerprint)"
	echo "board=$(qsc_prop ro.product.board)"
	echo "platform=$(qsc_prop ro.board.platform)"
	echo "soc=$(qsc_prop ro.soc.model)"
}

# 目录/文件名安全片段
qsc_device_sanitize_id() {
	printf '%s' "$1" | tr -c 'A-Za-z0-9._-' '_' | cut -c1-64
}

# fingerprint 短摘要（12 hex 风格：取 sha 不可用时用截断）
qsc_device_fp_short() {
	local fp
	fp="$(qsc_prop ro.build.fingerprint)"
	if command -v sha256sum >/dev/null 2>&1 && [ -n "$fp" ]; then
		printf '%s' "$fp" | sha256sum 2>/dev/null | awk '{print substr($1,1,12)}'
		return 0
	fi
	printf '%s' "$fp" | tr -c 'A-Za-z0-9' '' | cut -c1-12
}

# ROM 名 + 版本（仅用于展示与人工区分，不参与 dedupe_key）；按常见系统属性推断，取不到则为空
qsc_device_rom_label() {
	local v disp
	v="$(qsc_prop ro.mi.os.version.name | sed 's/^OS//')"
	if [ -n "$v" ]; then printf 'HyperOS %s' "$v"; return 0; fi
	v="$(qsc_prop ro.mi.os.version.incremental | sed 's/^OS//')"
	if [ -n "$v" ]; then printf 'HyperOS %s' "$v"; return 0; fi
	v="$(qsc_prop ro.miui.ui.version.name)"
	if [ -n "$v" ]; then printf 'MIUI %s' "$v"; return 0; fi
	# vivo / iQOO：ro.vivo.os.name 在 OriginOS 上也可能是 Funtouch，显示名以 display.id 为准
	v="$(qsc_prop ro.vivo.os.build.display.id)"
	if [ -n "$v" ]; then printf '%s' "$v"; return 0; fi
	v="$(qsc_prop ro.oxygen.version)"
	if [ -n "$v" ]; then printf 'OxygenOS %s' "$v"; return 0; fi
	v="$(qsc_prop ro.build.version.oplusrom | sed 's/^V//')"
	if [ -n "$v" ]; then printf 'ColorOS %s' "$v"; return 0; fi
	v="$(qsc_prop ro.build.version.opporom | sed 's/^V//')"
	if [ -n "$v" ]; then printf 'ColorOS %s' "$v"; return 0; fi
	# Samsung One UI：ro.build.version.oneui = 主*10000+次*100+补丁（70000=7.0，60101=6.1.1）；
	# 无该属性的旧机型用 ro.build.version.sep - 90000（KnoxPatch / oneCompleter 同款解法）
	v="$(qsc_prop ro.build.version.oneui)"
	if [ -z "$v" ]; then
		disp="$(qsc_prop ro.build.version.sep)"
		case "$disp" in
			""|*[!0-9]*) ;;
			*) [ "$disp" -gt 90000 ] 2>/dev/null && v=$((disp - 90000)) ;;
		esac
	fi
	case "$v" in
		""|*[!0-9]*) ;;
		*)
			if [ "$v" -ge 10000 ] 2>/dev/null; then
				disp="$((v / 10000)).$((v % 10000 / 100))"
				[ $((v % 100)) -ne 0 ] && disp="$disp.$((v % 100))"
				printf 'One UI %s' "$disp"
				return 0
			fi
			;;
	esac
	# 荣耀 MagicOS：ro.build.version.magic 形如 MagicOS_9.0.0（荣耀 X9b 实测）；旧 MagicUI 为纯版本号
	v="$(qsc_prop ro.build.version.magic)"
	if [ -n "$v" ]; then
		case "$v" in
			MagicOS_*) printf 'MagicOS %s' "${v#MagicOS_}" ;;
			*) printf 'MagicUI %s' "$v" ;;
		esac
		return 0
	fi
	# RedMagicOS：display.id 形如 RedMagicOS9.0.13（issue #25 NX729J 实测）
	disp="$(qsc_prop ro.build.display.id)"
	case "$disp" in
		RedMagicOS*)
			printf '%s' "$disp"
			return 0
			;;
		*ZUI_*)
			# ZUI：display.id 含 ZUI_14.0.697；ro.external.version.code 为完整版本
			v="$(qsc_prop ro.external.version.code)"
			[ -z "$v" ] && v="$(qsc_prop ro.com.zui.version)"
			if [ -n "$v" ]; then printf 'ZUI %s' "$v"; else printf 'ZUI'; fi
			return 0
			;;
	esac
	v="$(qsc_prop ro.build.nubia.rom.name)"
	if [ -n "$v" ]; then
		printf '%s' "$v"
		disp="$(qsc_prop ro.build.nubia.rom.code)"
		[ -n "$disp" ] && printf ' %s' "$disp"
		return 0
	fi
	v="$(qsc_prop ro.build.version.emui)"
	if [ -n "$v" ]; then printf 'EMUI %s' "$v"; return 0; fi
	v="$(qsc_prop ro.lineage.version)"
	if [ -n "$v" ]; then printf 'LineageOS %s' "$v"; return 0; fi
	return 0
}
