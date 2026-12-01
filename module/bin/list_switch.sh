#!/system/bin/sh
. "${0%/*}/common.sh"

# 扫描常见停充节点
# 先写临时文件，非空再替换正式列表，避免扫描失败清空旧结果
_QSC_LIST_SWITCH_FINAL="$LIST_SWITCH"
LIST_SWITCH="$DATADIR/.list_switch_build"
rm -f "$LIST_SWITCH"
# suspend / disable 类：停充写 1，恢复写 0
# 排除策略类：night_charging / cool_mode / batt_protect（非供电开关，易与系统互抢）
# 排除 usb/qc_usb 等输入口 input_suspend（改由末位兜底）
# 机型 ABI：charge_control_limit 是电流档位不是开关；handle_stop_charging 是内核处理节点，反复写会闪充停
find /sys/*/* -type f \( \
	-iname "*input_suspend" -o -iname "*battery_input_suspend" -o \
	-iname "*disable*_charge*" -o -iname "*charge*_disable*" -o \
	-iname "*disable*_charging*" -o -iname "*stop_charge*" -o \
	-iname "*stop_charging*" -o -iname "*stop_handle_charge" -o \
	-iname "*batt_slate_mode" -o -iname "*store_mode" -o \
	-iname "*force_disable_charging" -o \
	-iname "*op_disable_charge" -o -iname "*charge_disable" -o \
	-iname "*charging_suspend*" -o -iname "*charger_limit_en" -o \
	-iname "*force_charger_suspend" -o -iname "*force_usb_suspend" -o \
	-iname "*bypass_charger" \
	\) 2>/dev/null \
	| egrep -i -v 'limit_max|float|step|reverse|/battery_|bq2597x|/cpu/|firmware|charge_control_limit|handle_stop_charging|/power_supply/usb/|/power_supply/qc_usb/|/power_supply/dc/|/power_supply/wireless/|/power_supply/pc_port/|night_charging|cool_mode|batt_protect|smart_charging|adapter_cc_mode|step_charging|restrict_chg|restricted_charging' \
	| sed -n 's/$/,start=0,stop=1/g;p' >"$LIST_SWITCH"

# enable 类：停充写 0，恢复写 1
# 排除 charge_turbo_enable（快充协商，写 0 易不可逆；荣耀 Win 实测）
find /sys/*/* -type f \( \
	-iname "*charging_enable*" -o -iname "*enable*_charge*" -o \
	-iname "*charge*_enable*" -o -iname "*enable*_charging*" -o \
	-iname "*charger_control" -o -iname "*ChargerEnable" -o \
	-iname "*chg_enable" -o -iname "mi_charge_enable" \
	\) 2>/dev/null \
	| egrep -i -v 'limit|prohibit|prevent|disable|stop|restrict|reverse|max|float|step|/battery_|bq2597x|/cpu/|firmware|charge_turbo' \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"

# enable 名但语义为禁止类
find /sys/*/* -type f \( \
	-iname "*charging_enable*" -o -iname "*enable*_charge*" -o \
	-iname "*charge*_enable*" -o -iname "*enable*_charging*" \
	\) 2>/dev/null \
	| egrep -i 'prohibit|prevent|disable|stop|restrict' \
	| egrep -i -v 'limit|max|float|step|reverse|/battery_|bq2597x|/cpu/|firmware' \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"

# power_supply 常规开关（不含 charge_control_limit，极性因机而异）
find /sys/class/power_supply/*/ -maxdepth 1 -type f \( \
	-iname "*charging_enabled" -o -iname "*battery_charging_enabled" -o \
	-iname "*charge_enabled" -o -iname "*charge_disable" -o \
	-iname "*disable_charging" -o -iname "*charging_disable" -o \
	-iname "*stop_charging" -o -iname "*op_disable_charge" \
	\) 2>/dev/null | while read -r f; do
	case "$f" in
		*disable*|*stop_charging)
			echo "${f},start=0,stop=1"
			;;
		*)
			echo "${f},start=1,stop=0"
			;;
	esac
done >>"$LIST_SWITCH"

# qcom-battery：enable 与 suspend 极性分开（勿统一写成 start=1）
find /sys/class/qcom-battery/ -maxdepth 1 -type f \( \
	-iname "*charging_enabled" -o -iname "*charge_enabled" -o \
	-iname "*battery_charging_enabled" \
	\) 2>/dev/null | sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
find /sys/class/qcom-battery/ -maxdepth 1 -type f \( \
	-iname "*input_suspend" -o -iname "*charge_disable" -o \
	-iname "*disable_charging" -o \
	-iname "*charging_suspend*" \
	\) 2>/dev/null | sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"

# ASUS / 华为 / LGE / MTK / Google / Nubia / OPLUS
find /sys/class/asuslib/ -maxdepth 1 -type f \( \
	-iname "charger_limit_en" -o -iname "charging_suspend_en" \
	\) 2>/dev/null | sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/class/battchg_ext/ -maxdepth 1 -type f \( \
	-iname "*charge_disable*" -o -iname "*input_suspend*" \
	\) 2>/dev/null | sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/class/hw_power/charger/charge_data/ -maxdepth 1 -type f -iname "enable_charger" 2>/dev/null \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/huawei_charger/ -maxdepth 1 -type f -iname "enable_charger" 2>/dev/null \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/lge-unified-nodes/ -maxdepth 1 -type f \( \
	-iname "charging_enable" -o -iname "charging_completed" \
	\) 2>/dev/null | while read -r f; do
	case "$f" in
		*completed) echo "${f},start=0,stop=1" ;;
		*) echo "${f},start=1,stop=0" ;;
	esac
done >>"$LIST_SWITCH"
find /sys/devices/platform/mt-battery/ -maxdepth 1 -type f -iname "disable_charger" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/ -maxdepth 4 -type f \( \
	-iname "charge_disable" -o -iname "bypass_charger" -o \
	-iname "force_charger_suspend" -o -iname "force_usb_suspend" \
	\) 2>/dev/null | sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/ -maxdepth 6 -type f \( \
	-iname "*charging_enable*" -o -iname "chg_enable" -o -iname "ChargerEnable" \
	\) \( -path "*oplus*" -o -path "*lge*" -o -path "*battery*" \) 2>/dev/null \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
# 机型 ABI：OPlus ColorOS 常见挂在 class 或 devices/virtual 两套路径
find /sys/class/oplus_chg/ -maxdepth 3 -type f -iname "*charging_enable*" 2>/dev/null \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
find /sys/devices/virtual/oplus_chg/ -maxdepth 3 -type f -iname "*charging_enable*" 2>/dev/null \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
# 机型 ABI：内核 power_supply charge_behaviour（auto / inhibit-charge）
find /sys/class/power_supply/*/ -maxdepth 1 -type f -iname "charge_behaviour" 2>/dev/null \
	| sed -n 's/$/,start=auto,stop=inhibit-charge/g;p' >>"$LIST_SWITCH"
# 荣耀 / QCOM pmic-glink：charge_control_end_threshold（写 N%=停充点，0=关闭；立即停充用 1）
find /sys/class/power_supply/*/ -maxdepth 1 -type f -iname "charge_control_end_threshold" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
# 荣耀 / 华为 MagicOS：hw_power 虚拟接口（enable_charger 族）
find /sys/devices/virtual/hw_power/interface/ -maxdepth 1 -type f \( \
	-iname "enable_charger" -o -iname "ldo_enable_charger" -o \
	-iname "charge_enable_hz" \
	\) 2>/dev/null | sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
# charge_turbo_enable 偏快充协商，不作首选扫描（可手写 power_switch）
find /sys/kernel/nubia_charge/ -maxdepth 1 -type f -iname "charger_bypass" 2>/dev/null \
	| sed -n 's/$/,start=off,stop=on/g;p' >>"$LIST_SWITCH"
find /sys/kernel/debug/google_charger/ -maxdepth 1 -type f \( \
	-iname "chg_suspend" -o -iname "input_suspend" \
	\) 2>/dev/null | sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/kernel/debug/google_charger/ -maxdepth 1 -type f -iname "chg_mode" 2>/dev/null \
	| sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"
# Pixel / Tensor：platform/google,charger（非 soc:google,charger）
find /sys/devices/platform/google,charger/ -maxdepth 1 -type f -iname "charge_disable" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/google,charger/ -maxdepth 1 -type f -iname "charge_stop_level" 2>/dev/null \
	| sed -n 's/$/,start=100,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/ -maxdepth 3 -type d -name 'google,charger' 2>/dev/null \
	| while IFS= read -r _gcd; do
		[ -f "$_gcd/charge_disable" ] && echo "$_gcd/charge_disable,start=0,stop=1"
		[ -f "$_gcd/charge_stop_level" ] && echo "$_gcd/charge_stop_level,start=100,stop=1"
	done >>"$LIST_SWITCH" 2>/dev/null

# MCA / 骁龙商务充（小米17: mca_business_charger；K90: mca_charger）
find /sys/devices/platform/soc/ -maxdepth 5 -type f -name "handle_state" -path "*mca_business*" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/soc/ -maxdepth 5 -type f -name "handle_state" -path "*mca*" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/soc/ -maxdepth 5 -type f -name "handle_state" -path "*charg*" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/ -maxdepth 6 -type f -name "handle_state" \( -path "*mca*" -o -path "*charg*" \) 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/soc/ -maxdepth 5 -type f -name "stop_handle_charge" -path "*mca*" 2>/dev/null \
	| sed -n 's/$/,start=0,stop=1/g;p' >>"$LIST_SWITCH"
find /sys/devices/platform/soc/ -maxdepth 5 -type f \( \
	-iname "force_charging" -o -iname "enable_charging" -o -iname "charge_control" \
	\) -path "*mca*" 2>/dev/null | sed -n 's/$/,start=1,stop=0/g;p' >>"$LIST_SWITCH"

# 电流墙 / 端口 suspend / charge_type 不入主列表（运行时作末位兜底，见 charge.sh）

# charging_state：enabled / disabled（ACC）
find /sys/devices/ -maxdepth 6 -type f -iname "charging_state" 2>/dev/null \
	| sed -n 's/$/,start=enabled,stop=disabled/g;p' >>"$LIST_SWITCH"

# list_charge_current：收集 *restrict*_cur* 作限流补充节点（排除 usb）
: >"${LIST_CHARGE_CURRENT:-$DATADIR/list_charge_current}"
find /sys/ -name '*restrict*_cur*' 2>/dev/null \
	| egrep -i -v 'usb' \
	| sort -u >"${LIST_CHARGE_CURRENT:-$DATADIR/list_charge_current}"

# 电流节点探测（充电时才有可信读数；未在充则保留旧列表）
if [ -f "${0%/*}/list_current.sh" ]; then
	chmod 0755 "${0%/*}/list_current.sh" 2>/dev/null
	"${0%/*}/list_current.sh" >/dev/null 2>&1 || true
fi

# 硬编码兜底：常见路径 + MCA（运行时存在才写）；电流墙/端口 suspend 见 charge.sh 末位兜底
cat >>"$LIST_SWITCH" << 'EOF'
/sys/class/power_supply/battery/charging_enabled,start=1,stop=0
/sys/class/power_supply/battery/battery_charging_enabled,start=1,stop=0
/sys/class/power_supply/battery/batt_charging_enabled,start=1,stop=0
/sys/class/power_supply/battery/charge_charger_state,start=1,stop=0
/sys/class/power_supply/battery/connect_disable,start=0,stop=1
/sys/class/power_supply/battery/batt_slate_mode,start=0,stop=1
/sys/class/power_supply/battery/store_mode,start=0,stop=1
/sys/class/power_supply/battery/input_suspend,start=0,stop=1
/sys/class/power_supply/battery/battery_input_suspend,start=0,stop=1
/sys/class/power_supply/battery/charge_disable,start=0,stop=1
/sys/class/power_supply/battery/disable_charging,start=0,stop=1
/sys/class/power_supply/battery/stop_charging,start=0,stop=1
/sys/class/power_supply/battery/charge_enabled,start=1,stop=0
/sys/class/power_supply/battery/op_disable_charge,start=0,stop=1
/sys/class/power_supply/battery/device/Charging_Enable,start=1,stop=0
/sys/class/power_supply/battery/ChargerEnable,start=1,stop=0
/sys/class/power_supply/battery/force_disable_charging,start=0,stop=1
/sys/class/power_supply/battery/charge_control_enabled,start=1,stop=0
/sys/class/power_supply/battery/mi_charge_enable,start=1,stop=0
/sys/class/power_supply/charger/charge_disable,start=0,stop=1
/sys/class/power_supply/bms/charge_disable,start=0,stop=1
/sys/class/power_supply/bms/charging_enabled,start=1,stop=0
/sys/class/power_supply/bms/charge_enabled,start=1,stop=0
/sys/class/power_supply/mi_chg/charge_disable,start=0,stop=1
/sys/class/power_supply/mi_chg/charging_enabled,start=1,stop=0
/sys/class/power_supply/idt/pin_enabled,start=1,stop=0
/sys/class/qcom-battery/charging_enabled,start=1,stop=0
/sys/class/qcom-battery/charge_disable,start=0,stop=1
/sys/class/qcom-battery/input_suspend,start=0,stop=1
/sys/class/qcom-battery/battery_charging_enabled,start=1,stop=0
/sys/class/qcom-battery/charging_suspend_battery,start=0,stop=1
/sys/class/asuslib/charger_limit_en,start=0,stop=1
/sys/class/asuslib/charging_suspend_en,start=0,stop=1
/sys/class/hw_power/charger/charge_data/enable_charger,start=1,stop=0
/sys/devices/platform/huawei_charger/enable_charger,start=1,stop=0
/sys/devices/platform/lge-unified-nodes/charging_enable,start=1,stop=0
/sys/devices/platform/lge-unified-nodes/charging_completed,start=0,stop=1
/sys/devices/platform/mt-battery/disable_charger,start=0,stop=1
/sys/devices/platform/battery/ChargerEnable,start=1,stop=0
/sys/devices/platform/soc/soc:google,charger/charge_disable,start=0,stop=1
/sys/devices/platform/google,charger/charge_disable,start=0,stop=1
/sys/devices/platform/google,charger/charge_stop_level,start=100,stop=1
/sys/devices/platform/charger/bypass_charger,start=0,stop=1
/sys/class/power_supply/bk_battery/charge_control_end_threshold,start=0,stop=1
/sys/class/power_supply/battery/charge_control_end_threshold,start=0,stop=1
/sys/devices/virtual/hw_power/interface/enable_charger,start=1,stop=0
/sys/devices/virtual/hw_power/interface/ldo_enable_charger,start=1,stop=0
/sys/devices/virtual/hw_power/interface/charge_enable_hz,start=1,stop=0
/sys/devices/platform/soc/soc:qcom,pmic_glink/soc:qcom,pmic_glink:qcom,battery_charger/force_charger_suspend,start=0,stop=1
/sys/devices/platform/soc/soc:pmic-glink/soc:pmic-glink:battery-charger/force_charger_suspend,start=0,stop=1
/sys/class/power_supply/battery/charge_behaviour,start=auto,stop=inhibit-charge
/sys/class/oplus_chg/battery/mmi_charging_enable,start=1,stop=0
/sys/devices/virtual/oplus_chg/battery/mmi_charging_enable,start=1,stop=0
/sys/kernel/debug/google_charger/chg_suspend,start=0,stop=1
/sys/kernel/debug/google_charger/input_suspend,start=0,stop=1
/sys/kernel/debug/google_charger/chg_mode,start=1,stop=0
/sys/kernel/nubia_charge/charger_bypass,start=off,stop=on
/sys/module/qpnp_adaptive_charge/parameters/blocking,start=0,stop=1
/sys/class/power_supply/ac/device/power_supply/usb/power_switch,start=1,stop=0
/proc/driver/charger_limit_enable,start=0,stop=1
/proc/driver/charger_limit,start=100,stop=1
/proc/mtk_battery_cmd/current_cmd,start=0_0,stop=0_1
/proc/mtk_battery_cmd/en_power_path,start=1,stop=0
/sys/devices/platform/soc/soc:mca_business_charger/handle_state,start=0,stop=1
/sys/devices/platform/soc/soc:mca_charger/handle_state,start=0,stop=1
/sys/devices/platform/soc/soc@0:mca_business_charger/handle_state,start=0,stop=1
/sys/devices/platform/soc/soc@0:mca_charger/handle_state,start=0,stop=1
/sys/devices/platform/soc/mca_business_charger/handle_state,start=0,stop=1
/sys/devices/platform/soc/mca_charger/handle_state,start=0,stop=1
/sys/class/power_supply/mca-charger/handle_state,start=0,stop=1
/sys/class/power_supply/mca_charger/handle_state,start=0,stop=1
/sys/devices/platform/soc/soc:mca_business_charger/stop_handle_charge,start=0,stop=1
/sys/devices/platform/soc/soc:mca_charger/stop_handle_charge,start=0,stop=1
EOF

if [ -f "$LIST_SWITCH" ]; then
	sort -u "$LIST_SWITCH" -o "$LIST_SWITCH"
fi
if [ -s "$LIST_SWITCH" ]; then
	mv -f "$LIST_SWITCH" "$_QSC_LIST_SWITCH_FINAL"
	n="$(wc -l <"$_QSC_LIST_SWITCH_FINAL" | tr -d ' ')"
	echo "[QSC] list_switch.sh 执行完毕，已生成节点列表: $_QSC_LIST_SWITCH_FINAL" >&2
	qsc_log debug "开关扫描完成，$n 条节点"
else
	rm -f "$LIST_SWITCH"
	echo "[QSC] list_switch.sh 扫描结果为空，保留原列表: $_QSC_LIST_SWITCH_FINAL" >&2
	if [ -s "$_QSC_LIST_SWITCH_FINAL" ]; then
		qsc_log warn "开关扫描结果为空，已保留旧列表"
	else
		qsc_log error "开关扫描结果为空且无旧列表"
	fi
fi
# ##
