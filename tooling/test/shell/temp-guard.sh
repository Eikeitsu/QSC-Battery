#!/bin/sh
# 温度换算与过温关机复检的行为检查。由 test-shell.mjs 在假环境里执行，
# 全部通过才写 data/temp_guard_ok。
# 使用前：PATH 上有假 dumpsys，输出取自 $QSC_SYSFS_ROOT/dumpsys.out

DATADIR="$MODDIR/data"
LOG_FILE="$DATADIR/log.log"
PSDIR="$QSC_SYSFS_ROOT/sys/class/power_supply"
. "$MODDIR/bin/lib/util.sh"
. "$MODDIR/bin/lib/low_batt_guard.sh"
REF="$QSC_SYSFS_ROOT/dumpsys.out"
NODE="$PSDIR/battery/temp"

fail() {
	echo "断言失败: $*" >&2
	exit 1
}
eq() { [ "$1" = "$2" ] || fail "$3: 期望 [$2] 实际 [$1]"; }
reset() { rm -f "$DATADIR"/temp_div_* "$DATADIR"/.temp_calib_*; }
setref() { printf 'Current Battery Service state:\n  temperature: %s\n  skin temperature: 999\n' "$1" >"$REF"; }
conv() { qsc_normalize_temperature "$1" "${2:-battery/temp}" || echo invalid; }

# 各档除数
for pair in 30:1 300:10 3000:100 30000:1000; do
	reset
	setref 300
	eq "$(conv "${pair%%:*}")" 30 "校准 $pair"
	eq "$(cat "$DATADIR/temp_div_battery")" "${pair#*:}" "除数 $pair"
done

# 定下后不再随读数大小改变，也不再重读参照
reset
setref 286
eq "$(conv 254)" 25 "容忍偏差"
setref 600
eq "$(conv 97)" 9 "低温沿用除数"
eq "$(conv -50)" -5 "零下沿用除数"

# 零下也能校准
reset
setref -100
eq "$(conv -10)" -10 "零下整数摄氏度"
eq "$(cat "$DATADIR/temp_div_battery")" 1 "零下除数"

# 接近 0°C 不下结论，退避期内不重试
reset
setref 20
eq "$(conv 20)" 2 "接近零度兜底"
[ ! -f "$DATADIR/temp_div_battery" ] || fail "接近零度不应落盘"
setref 300
eq "$(conv 30)" 3 "退避期内"
read -r _next _tries <"$DATADIR/.temp_calib_battery"
eq "$_tries" 1 "退避计数"
echo "0 1" >"$DATADIR/.temp_calib_battery"
eq "$(conv 30)" 30 "退避到期重试"

# 冻结的 dumpsys 不作参照
reset
printf '  (UPDATES STOPPED -- use '"'"'reset'"'"' to restart)\n  temperature: 300\n' >"$REF"
conv 30 >/dev/null
[ ! -f "$DATADIR/temp_div_battery" ] || fail "不应采信冻结数据"

# 重启复核失败保留旧值；旧值明显不对时重新校准
reset
echo 1 >"$DATADIR/temp_div_battery"
: >"$REF"
eq "$(conv 30)" 30 "复核失败沿用旧值"
reset
echo 1 >"$DATADIR/temp_div_battery"
echo done >"$DATADIR/.temp_calib_battery"
setref 300
eq "$(conv 300)" 30 "错存除数重新校准"

eq "$(conv 97 dumpsys)" 9 "dumpsys 固定 0.1°C"
eq "$(conv abc)" invalid "非法读数"
eq "$(conv ' 0254 ')" 25 "空白与前导零"
eq "$(qsc_dumpsys_temp "$(cat "$REF"; echo '  x temperature: 5')")" 300 "取标准行"

# ---- 过温关机 ----
SLEPT=0
qsc_t() { echo "$1"; }
qsc_notify_system() { :; }
svc() { echo "$QSC_LOW_BATT_TEMP_INFO" >"$DATADIR/shut"; }
sleep() {
	SLEPT=1
	[ -n "$COOL_TO" ] && echo "$COOL_TO" >"$NODE"
	return 0
}
QSCV_low_batt_temp_shutdown=55
QSCV_low_batt_shutdown_delay_sec=10

# 残留的旧高温不得触发
COOL_TO=""
temperature=97
echo 97 >"$NODE"
qsc_low_batt_guard
eq "$SLEPT" 0 "旧值不触发倒计时"

# 倒计时中降温（含零下）应取消
for COOL_TO in 400 -30; do
	SLEPT=0
	temperature=60
	echo 600 >"$NODE"
	qsc_low_batt_guard
	eq "$SLEPT" 1 "进入倒计时"
	[ ! -f "$DATADIR/shut" ] || fail "降温到 $COOL_TO 后不应关机"
done

# 持续高温照常关机，日志带原值
COOL_TO=""
echo 600 >"$NODE"
qsc_low_batt_guard
[ -f "$DATADIR/shut" ] || fail "持续高温应关机"
grep -q "raw=600 div=10 src=battery/temp" "$DATADIR/log.log" || fail "关机日志缺原值"

: >"$DATADIR/temp_guard_ok"
