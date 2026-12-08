#!/system/bin/sh
# Lightweight flat-JSON localization for Magisk/Android shell contexts.

qsc_i18n_normalize_locale() {
	local raw
	raw="$(printf '%s' "${1:-}" | tr '_' '-' | tr '[:upper:]' '[:lower:]')"
	raw="${raw%%.*}"
	raw="${raw%%@*}"
	case "$raw" in
		zh*) printf '%s\n' "zh-CN" ;;
		en*) printf '%s\n' "en-US" ;;
		*) printf '%s\n' "zh-CN" ;;
	esac
}

qsc_i18n_detect_system() {
	local raw language country
	raw="$(getprop persist.sys.locale 2>/dev/null | tr -d ' \r\n')"
	[ -n "$raw" ] || raw="$(getprop ro.product.locale 2>/dev/null | tr -d ' \r\n')"
	if [ -z "$raw" ]; then
		language="$(getprop persist.sys.language 2>/dev/null | tr -d ' \r\n')"
		country="$(getprop persist.sys.country 2>/dev/null | tr -d ' \r\n')"
		raw="$language"
		[ -n "$country" ] && raw="${raw}${raw:+-}${country}"
	fi
	qsc_i18n_normalize_locale "$raw"
}

qsc_i18n_preferred() {
	local locale="" file line root
	if [ -n "${QSC_I18N_PREFERRED_CACHE:-}" ]; then
		qsc_i18n_normalize_locale "$QSC_I18N_PREFERRED_CACHE"
		return 0
	fi
	root="${QSC_I18N_MODULE_ROOT:-${MODDIR:-${MODPATH:-}}}"
	for file in \
		"${POWER_CONF:-}" "${CONF:-}" \
		"${DATADIR:-}/power.conf" "${DATADIR:-}/config.conf" \
		"${CONFDIR:-}/power.conf" "${CONFDIR:-}/config.conf" \
		"$root/config/power.conf" "$root/config/config.conf"; do
		[ -n "$file" ] && [ -f "$file" ] || continue
		line="$(sed -n 's/^[[:space:]]*ui_locale[[:space:]]*=[[:space:]]*//p' "$file" 2>/dev/null | head -n 1 | tr -d ' \r')"
		[ -n "$line" ] || continue
		locale="${line%%#*}"
		locale="$(printf '%s' "$locale" | tr -d ' \r\n')"
		[ -n "$locale" ] && break
	done
	case "$(printf '%s' "$locale" | tr '[:upper:]' '[:lower:]')" in
		""|system) qsc_i18n_detect_system ;;
		*) qsc_i18n_normalize_locale "$locale" ;;
	esac
}

qsc_i18n_paths() {
	local root
	root="${QSC_I18N_MODULE_ROOT:-${MODDIR:-${MODPATH:-}}}"
	[ -n "${DATADIR:-}" ] && printf '%s\n' "$DATADIR/i18n"
	[ -n "$root" ] && printf '%s\n' "$root/i18n"
}

qsc_i18n_get_raw() {
	local locale="$1" key="$2" root file
	root="${QSC_I18N_MODULE_ROOT:-${MODDIR:-${MODPATH:-}}}"
	for file in "${DATADIR:-}/i18n/$locale.json" "$root/i18n/$locale.json"; do
		[ -f "$file" ] || continue
		awk -v wanted="$key" '
			function decode_value(s,    i, c, esc, out) {
				out = ""; esc = 0
				for (i = 1; i <= length(s); i++) {
					c = substr(s, i, 1)
					if (esc) {
						if (c == "n") out = out "\n"
						else if (c == "r") out = out "\r"
						else if (c == "t") out = out "\t"
						else if (c == "b") out = out sprintf("%c", 8)
						else if (c == "f") out = out sprintf("%c", 12)
						else if (c == "\"" || c == "\\" || c == "/") out = out c
						else out = out "\\" c
						esc = 0
					} else if (c == "\\") {
						esc = 1
					} else if (c == "\"") {
						value = out
						return 1
					} else {
						out = out c
					}
				}
				return 0
			}
			{
				line = $0
				sub(/^[[:space:]]*"/, "", line)
				pos = index(line, "\":")
				if (!pos || substr(line, 1, pos - 1) != wanted) next
				rest = substr(line, pos + 2)
				sub(/^[[:space:]]*"/, "", rest)
				if (decode_value(rest)) {
					print value
					found = 1
					exit
				}
			}
			END { if (!found) exit 1 }
		' "$file" && return 0
	done
	return 1
}

qsc_i18n_replace() {
	local name="$1" replacement="$2" needle rest prefix out
	needle="{$name}"
	rest="$QSC_I18N_TEXT"
	out=""
	while :; do
		case "$rest" in
			*"$needle"*)
				prefix=${rest%%"$needle"*}
				rest=${rest#*"$needle"}
				out="${out}${prefix}${replacement}"
				;;
			*) break ;;
		esac
	done
	QSC_I18N_TEXT="${out}${rest}"
}

qsc_t() {
	local key="$1" locale text arg name value index
	shift
	if [ -z "${QSC_I18N_PREFERRED_CACHE:-}" ]; then
		QSC_I18N_PREFERRED_CACHE="$(qsc_i18n_preferred)"
	fi
	locale="$QSC_I18N_PREFERRED_CACHE"
	if ! text="$(qsc_i18n_get_raw "$locale" "$key")"; then
		if [ "$locale" != "zh-CN" ]; then
			text="$(qsc_i18n_get_raw "zh-CN" "$key" 2>/dev/null)" || text="$key"
		else
			text="$key"
		fi
	fi
	index=0
	for arg in "$@"; do
		case "$arg" in
			*=*) name="${arg%%=*}"; value="${arg#*=}" ;;
			*) index=$((index + 1)); name="$index"; value="$arg" ;;
		esac
		QSC_I18N_TEXT="$text"
		qsc_i18n_replace "$name" "$value"
		text="$QSC_I18N_TEXT"
	done
	printf '%s\n' "$text"
}

qsc_ti() {
	QSC_I18N_MODULE_ROOT="${MODPATH:-${MODDIR:-}}" qsc_t "$@"
}
