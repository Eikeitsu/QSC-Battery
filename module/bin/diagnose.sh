#!/system/bin/sh
# QSC 诊断脚本 - 扫描充电控制节点，用于适配新机型
# 在终端执行: sh /data/adb/modules/QSC_Battery/bin/diagnose.sh
# 结果保存到 /sdcard/qsc_diagnose.txt

OUT="/sdcard/qsc_diagnose.txt"

# 机型 ABI：按 ls 权限位判断「文件模式可写」，不用 test -w（root 下常误报 yes）
qsc_diag_writable() {
  local f="$1" lsline
  lsline="$(ls -l "$f" 2>/dev/null)"
  case "$lsline" in
    -*w*) echo "yes" ;;
    *) echo "no" ;;
  esac
}

qsc_diag_line() {
  local f="$1" perm val w lsline
  [ -e "$f" ] || return 1
  perm="$(stat -c '%a' "$f" 2>/dev/null)"
  val="$(cat "$f" 2>/dev/null | tr '\n' ' ' | head -c 120)"
  w="$(qsc_diag_writable "$f")"
  lsline="$(ls -l "$f" 2>/dev/null)"
  echo "  $f = ${val:-?} | mode=${perm:-?} writable:$w | $lsline"
}

# 尽量加载身份库（独立执行 diagnose 时 MODDIR 可能未知）
_QSC_DIAG_BIN="${0%/*}"
[ -f "$_QSC_DIAG_BIN/lib/device_identity.sh" ] && . "$_QSC_DIAG_BIN/lib/device_identity.sh"

echo "========================================" > "$OUT"
echo "QSC 充电控制节点诊断报告 v4" >> "$OUT"
echo "时间: $(date +%F_%T)" >> "$OUT"
if type qsc_device_identity_print_header >/dev/null 2>&1; then
  qsc_device_identity_print_header >> "$OUT"
else
  echo "机型型号: $(getprop ro.product.model)" >> "$OUT"
  echo "机型代号: $(getprop ro.product.device)" >> "$OUT"
  echo "芯片: $(getprop ro.product.board) / $(getprop ro.board.platform)" >> "$OUT"
  echo "系统: $(getprop ro.build.version.release) incremental=$(getprop ro.build.version.incremental)" >> "$OUT"
  echo "内核: $(uname -r)" >> "$OUT"
  echo "SOC: $(getprop ro.soc.model)" >> "$OUT"
fi
echo "说明: writable 按文件模式位判定（非 test -w），root 下更接近真实可写性" >> "$OUT"
echo "========================================" >> "$OUT"

# 1. 扫描所有 power_supply 目录
echo "" >> "$OUT"
echo "[1] /sys/class/power_supply/ 下节点（含 mode / writable）:" >> "$OUT"
for ps in /sys/class/power_supply/*/; do
  if [ -d "$ps" ]; then
    echo "  --- $(basename $ps) ---" >> "$OUT"
    find "$ps" -maxdepth 1 -type f 2>/dev/null | while read f; do
      qsc_diag_line "$f" >> "$OUT"
    done
  fi
done

# 2. 扫描所有 handle_state 节点
echo "" >> "$OUT"
echo "[2] 全系统 handle_state 节点:" >> "$OUT"
find /sys/devices/platform/ /sys/class/xm_power/ /sys/class/power_supply/ -maxdepth 8 \( -type f -o -type l \) -name "handle_state" 2>/dev/null | while read f; do
  qsc_diag_line "$f" >> "$OUT"
done

# 3. 扫描 mca 相关所有文件
echo "" >> "$OUT"
echo "[3] /sys/devices/platform/soc/ 下 mca 充电相关所有文件:" >> "$OUT"
find /sys/devices/platform/soc/ -maxdepth 6 -path "*mca*charg*" -type f 2>/dev/null | while read f; do
  qsc_diag_line "$f" >> "$OUT"
done
find /sys/devices/platform/soc/ -maxdepth 6 -path "*mca*" -type f 2>/dev/null | while read f; do
  qsc_diag_line "$f" >> "$OUT"
done

# 3b. 机型 ABI：xm_power charge_interface
echo "" >> "$OUT"
echo "[3b] /sys/class/xm_power 充电接口:" >> "$OUT"
if [ -d /sys/class/xm_power ]; then
  for d in /sys/class/xm_power /sys/class/xm_power/charger /sys/class/xm_power/charger/charge_interface; do
    [ -d "$d" ] || continue
    echo "  --- $d ---" >> "$OUT"
    ls -la "$d/" 2>/dev/null | while IFS= read -r line; do
      echo "    $line" >> "$OUT"
    done
  done
  for f in \
    /sys/class/xm_power/charger/charge_interface/charge_enable \
    /sys/class/xm_power/charger/charge_interface/input_suspend \
    /sys/class/xm_power/charger/charge_interface/suspend_status
  do
    qsc_diag_line "$f" >> "$OUT" || true
  done
else
  echo "  （无 /sys/class/xm_power）" >> "$OUT"
fi

# 4. 扫描 charger 相关可写文件
echo "" >> "$OUT"
echo "[4] battery/charger 目录下疑似开关节点 (含 charge/charging/enable/disable/suspend/stop):" >> "$OUT"
find /sys/class/power_supply/ /sys/devices/platform/soc/ /sys/class/oplus_chg/ /sys/devices/virtual/oplus_chg/ /sys/class/xm_power/ -maxdepth 6 -type f \( \
  -iname "*charge_disable*" -o -iname "*charging_enabled*" -o -iname "*charge_enabled*" \
  -o -iname "*disable_charging*" -o -iname "*stop_charging*" -o -iname "*input_suspend*" \
  -o -iname "*batt_slate*" -o -iname "*store_mode*" -o -iname "*chg_suspend*" \
  -o -iname "*chg_mode*" -o -iname "*charger_limit*" -o -iname "*pin_enabled*" \
  -o -iname "*charge_control*" -o -iname "*force_charging*" -o -iname "*enable_charging*" \
  -o -iname "*battery_charging*" -o -iname "*charge_behaviour*" -o -iname "*mmi_charging*" \
  -o -iname "charge_enable" \
\) 2>/dev/null | while read f; do
  case "$f" in *handle_stop_charging*) continue ;; esac
  qsc_diag_line "$f" >> "$OUT"
done

# 5. 扫描所有 /sys/devices/platform/soc/ 下 charger/battery 目录文件
echo "" >> "$OUT"
echo "[5] /sys/devices/platform/soc/ 下所有 charger 相关目录的全部文件:" >> "$OUT"
for dir in $(find /sys/devices/platform/soc/ -maxdepth 5 -type d \( -iname "*charg*" -o -iname "*batter*" \) 2>/dev/null); do
  echo "  --- $dir ---" >> "$OUT"
  ls -la "$dir" 2>/dev/null | while read line; do
    echo "    $line" >> "$OUT"
  done
done

# 6. 当前充电状态
echo "" >> "$OUT"
echo "[6] 当前充电状态 (dumpsys battery):" >> "$OUT"
dumpsys battery >> "$OUT"

# 6b. cmd battery 状态
echo "" >> "$OUT"
echo "[6b] cmd battery 支持的命令:" >> "$OUT"
cmd battery 2>&1 | head -30 >> "$OUT"

# 6c. 所有 power_supply 的 current_now 和 voltage_now
echo "" >> "$OUT"
echo "[6c] 所有 power_supply 电流/电压/在线状态:" >> "$OUT"
for ps in /sys/class/power_supply/*/; do
  name=$(basename "$ps")
  online=$(cat "$ps/online" 2>/dev/null)
  current=$(cat "$ps/current_now" 2>/dev/null)
  voltage=$(cat "$ps/voltage_now" 2>/dev/null)
  type=$(cat "$ps/type" 2>/dev/null)
  echo "  $name: type=$type online=$online current=$current voltage=$voltage" >> "$OUT"
done

# 6d. 电流限制节点当前值
echo "" >> "$OUT"
echo "[6d] 电流限制节点当前值 (设0可停充):" >> "$OUT"
for node in \
  "/sys/class/power_supply/battery/constant_charge_current_max" \
  "/sys/class/power_supply/battery/current_max" \
  "/sys/class/power_supply/battery/input_current_max" \
  "/sys/class/power_supply/battery/charge_current" \
  "/sys/class/power_supply/battery/fast_charge_current_max" \
  "/sys/class/power_supply/battery/charge_type" \
; do
  if [ -f "$node" ]; then
    val=$(cat "$node" 2>/dev/null | tr '\n' ' ')
    echo "  $node = $val" >> "$OUT"
  fi
done

# 6e. 荣耀/华为 hw_power 接口目录（MagicOS 常挂 virtual + class）
echo "" >> "$OUT"
echo "[6e] /sys/devices/virtual/hw_power 与 /sys/class/hw_power 目录:" >> "$OUT"
for _hdir in \
  /sys/devices/virtual/hw_power \
  /sys/devices/virtual/hw_power/interface \
  /sys/class/hw_power \
  /sys/class/hw_power/charger \
  /sys/class/hw_power/charger/charge_data \
  /sys/class/hw_power/charger/direct_charger \
  /sys/class/hw_power/charger/direct_charger_sc \
  /sys/class/hw_power/charger/direct_charger_hsc
do
  if [ -d "$_hdir" ]; then
    echo "  --- $_hdir ---" >> "$OUT"
    ls -la "$_hdir/" 2>/dev/null | while IFS= read -r line; do
      echo "    $line" >> "$OUT"
    done
    find "$_hdir" -maxdepth 1 -type f 2>/dev/null | while read -r f; do
      qsc_diag_line "$f" >> "$OUT" || true
    done
  else
    echo "  （无 $_hdir）" >> "$OUT"
  fi
done

# 6f. qcom-battery class（restrict_cur / charging_enabled 等）
echo "" >> "$OUT"
echo "[6f] /sys/class/qcom-battery:" >> "$OUT"
if [ -d /sys/class/qcom-battery ]; then
  ls -la /sys/class/qcom-battery/ 2>/dev/null | while IFS= read -r line; do
    echo "    $line" >> "$OUT"
  done
  find /sys/class/qcom-battery/ -maxdepth 1 -type f 2>/dev/null | while read -r f; do
    qsc_diag_line "$f" >> "$OUT" || true
  done
else
  echo "  （无 /sys/class/qcom-battery）" >> "$OUT"
fi

# 7. 候选开关：只读列举 + 真实 mode 可写性（不实际写入，避免干扰充电）
echo "" >> "$OUT"
echo "[7] 候选停充节点（只读；writable 按文件模式位）:" >> "$OUT"
for node in \
  "/sys/class/power_supply/battery/charging_enabled" \
  "/sys/class/power_supply/battery/charge_disable" \
  "/sys/class/power_supply/battery/charge_enabled" \
  "/sys/class/power_supply/battery/disable_charging" \
  "/sys/class/power_supply/battery/input_suspend" \
  "/sys/class/power_supply/battery/batt_slate_mode" \
  "/sys/class/power_supply/battery/store_mode" \
  "/sys/class/power_supply/battery/charge_behaviour" \
  "/sys/class/power_supply/battery/charge_control_limit" \
  "/sys/class/power_supply/battery/charge_control_limit_max" \
  "/sys/class/power_supply/battery/charge_control_end_threshold" \
  "/sys/class/power_supply/battery/charge_control_start_threshold" \
  "/sys/class/power_supply/bk_battery/charge_control_end_threshold" \
  "/sys/class/power_supply/bk_battery/charge_control_start_threshold" \
  "/sys/class/power_supply/usb/input_current_limit" \
  "/sys/class/power_supply/USB/input_current_limit" \
  "/sys/devices/virtual/hw_power/interface/enable_charger" \
  "/sys/devices/virtual/hw_power/interface/ldo_enable_charger" \
  "/sys/devices/virtual/hw_power/interface/charge_enable_hz" \
  "/sys/devices/virtual/hw_power/interface/charge_turbo_enable" \
  "/sys/devices/virtual/hw_power/interface/iin_limit" \
  "/sys/devices/virtual/hw_power/interface/iin_thermal" \
  "/sys/class/hw_power/charger/charge_data/enable_charger" \
  "/sys/class/hw_power/interface/enable_charger" \
  "/sys/class/hw_power/interface/iin_limit" \
  "/sys/devices/platform/soc/soc:pmic-glink/soc:pmic-glink:battery-charger/force_charger_suspend" \
  "/sys/class/qcom-battery/restrict_cur" \
  "/sys/class/qcom-battery/restrict_chg" \
  "/sys/class/power_supply/bms/charging_enabled" \
  "/sys/class/power_supply/charger/charge_disable" \
  "/sys/class/qcom-battery/charging_enabled" \
  "/sys/class/qcom-battery/charge_disable" \
  "/sys/class/qcom-battery/input_suspend" \
  "/sys/class/qcom-battery/battery_charging_enabled" \
  "/sys/class/oplus_chg/battery/mmi_charging_enable" \
  "/sys/devices/virtual/oplus_chg/battery/mmi_charging_enable" \
  "/sys/class/xm_power/charger/charge_interface/charge_enable" \
  "/sys/class/xm_power/charger/charge_interface/input_suspend" \
  "/sys/kernel/debug/google_charger/chg_suspend" \
  "/sys/kernel/debug/google_charger/chg_mode" \
  "/sys/kernel/debug/google_charger/input_suspend" \
  "/sys/devices/platform/soc/soc:google,charger/charge_disable" \
  "/sys/devices/platform/google,charger/charge_disable" \
  "/sys/devices/platform/google,charger/charge_stop_level" \
  "/sys/devices/platform/google,charger/charge_start_level" \
  "/proc/driver/charger_limit_enable" \
; do
  qsc_diag_line "$node" >> "$OUT" || true
done
# Pixel / Tensor：罗列 google,charger 与 debugfs（若存在）
echo "" >> "$OUT"
echo "[7b] Pixel/Google charger 目录:" >> "$OUT"
for _gdir in \
  /sys/devices/platform/google,charger \
  /sys/devices/platform/soc/soc:google,charger \
  /sys/kernel/debug/google_charger
do
  if [ -d "$_gdir" ]; then
    echo "  --- $_gdir ---" >> "$OUT"
    ls -la "$_gdir" 2>/dev/null | while IFS= read -r _gl; do
      echo "    $_gl" >> "$OUT"
    done
    for _gf in "$_gdir"/*; do
      [ -e "$_gf" ] || continue
      [ -f "$_gf" ] || continue
      qsc_diag_line "$_gf" >> "$OUT" || true
    done
  else
    echo "  （无 $_gdir）" >> "$OUT"
  fi
done

# 8. 模块运行态摘要（首选开关 / 兼容模式 / 电流节点）
MODDIR_FALLBACK="/data/adb/modules/QSC_Battery"
if [ -f "${0%/*}/common.sh" ]; then
  . "${0%/*}/common.sh"
elif [ -f "$MODDIR_FALLBACK/bin/common.sh" ]; then
  . "$MODDIR_FALLBACK/bin/common.sh"
fi

echo "" >> "$OUT"
echo "[8] 模块运行态摘要:" >> "$OUT"
if [ -n "$DEVICE_PROFILE" ] && [ -f "$DEVICE_PROFILE" ]; then
  echo "  device.profile:" >> "$OUT"
  echo "    mca=$(qsc_profile_get mca 2>/dev/null)" >> "$OUT"
  echo "    mca_path=$(qsc_profile_get mca_path 2>/dev/null)" >> "$OUT"
  echo "    preferred_switch=$(qsc_profile_get preferred_switch 2>/dev/null)" >> "$OUT"
  echo "    preferred_start=$(qsc_profile_get preferred_start 2>/dev/null)" >> "$OUT"
  echo "    preferred_stop=$(qsc_profile_get preferred_stop 2>/dev/null)" >> "$OUT"
  echo "    preferred_tested_at=$(qsc_profile_get preferred_tested_at 2>/dev/null)" >> "$OUT"
  echo "    reassert=$(qsc_profile_get reassert 2>/dev/null)" >> "$OUT"
else
  echo "  device.profile: 不存在" >> "$OUT"
fi
if [ -n "$DATADIR" ] && [ -f "$DATADIR/switch_test_result" ]; then
  echo "  最近开关实测: $(cat "$DATADIR/switch_test_result" 2>/dev/null)" >> "$OUT"
else
  echo "  最近开关实测: 无（请插电后执行 bin/test_switch.sh）" >> "$OUT"
fi
if [ -n "$CONF" ] && [ -f "$CONF" ]; then
  echo "  compatibility_mode=$(grep '^compatibility_mode=' "$CONF" 2>/dev/null | sed 's/.*=//' | tr -d '\r')" >> "$OUT"
fi
# 充电状态判定：MCA 机型 battery/status 可能插电充电时也报 Not charging，
# 主循环靠 online 兜底判供电，这里把两边原始值都打出来便于对照
echo "  充电状态判定:" >> "$OUT"
echo "    battery/status = $(cat /sys/class/power_supply/battery/status 2>/dev/null | tr -d '\r\n')" >> "$OUT"
for node in /sys/class/power_supply/usb/online /sys/class/power_supply/qc_usb/online \
  /sys/class/power_supply/ac/online /sys/class/power_supply/dc/online \
  /sys/class/power_supply/wireless/online \
  /sys/class/power_supply/main-charger/online; do
  [ -f "$node" ] || continue
  echo "    $node = $(cat "$node" 2>/dev/null | tr -d ' \r\n')" >> "$OUT"
done
for node in /sys/class/power_supply/tcpm-source-psy-*/online \
  /sys/class/power_supply/ucsi-source-psy-*/online; do
  [ -e "$node" ] || continue
  echo "    $node = $(cat "$node" 2>/dev/null | tr -d ' \r\n')" >> "$OUT"
done
if [ -n "$DATADIR" ]; then
  echo "    data/power_switch(本模块停充中) = $([ -f "$DATADIR/power_switch" ] && echo yes || echo no)" >> "$OUT"
  echo "    data/active_switch = $(cat "$DATADIR/active_switch" 2>/dev/null | tr -d ' \r\n')" >> "$OUT"
fi
echo "  免重启热更新:" >> "$OUT"
echo "    modules_update 残留 = $([ -d /data/adb/modules_update/QSC_Battery ] && echo yes || echo no)" >> "$OUT"
echo "    模块目录 update 标记 = $([ -f /data/adb/modules/QSC_Battery/update ] && echo yes || echo no)" >> "$OUT"
HOT_UPDATE_LOG="/data/adb/qsc/runtime/diagnostics/hot_update.log"
if [ ! -f "$HOT_UPDATE_LOG" ] && [ -n "$DATADIR" ] && [ -f "$DATADIR/hot_update.log" ]; then
  HOT_UPDATE_LOG="$DATADIR/hot_update.log"
fi
if [ -f "$HOT_UPDATE_LOG" ]; then
  tail -n 5 "$HOT_UPDATE_LOG" 2>/dev/null | while IFS= read -r line; do
    echo "    $line" >> "$OUT"
  done
else
  echo "    hot_update.log: 无（未走过热更新，或作业未启动）" >> "$OUT"
fi
echo "  电流控制组件: $([ -f "$BINDIR/lib/current.sh" ] && echo 已安装 || echo 未安装)" >> "$OUT"
echo "  电流节点可写性:" >> "$OUT"
for node in \
  "/sys/class/power_supply/battery/fast_charge_current" \
  "/sys/class/power_supply/battery/current_max" \
  "/sys/class/power_supply/battery/constant_charge_current" \
  "/sys/class/power_supply/battery/constant_charge_current_max" \
; do
  if [ -f "$node" ]; then
    perm=$(stat -c '%a' "$node" 2>/dev/null)
    val=$(cat "$node" 2>/dev/null | tr -d ' \r\n' | head -c 32)
    echo "    $node [$perm] 读回=${val:-?}" >> "$OUT"
  fi
done
if [ -n "${LIST_CHARGE_CURRENT:-}" ] && [ -s "$LIST_CHARGE_CURRENT" ]; then
  echo "  restrict*_cur* 探测:" >> "$OUT"
  while IFS= read -r node || [ -n "$node" ]; do
    [ -n "$node" ] || continue
    perm=$(stat -c '%a' "$node" 2>/dev/null)
    val=$(cat "$node" 2>/dev/null | tr -d ' \r\n' | head -c 32)
    echo "    $node [$perm] 读回=${val:-?}" >> "$OUT"
  done <"$LIST_CHARGE_CURRENT"
else
  echo "  restrict*_cur* 探测: 无（可重启服务或跑 list_switch）" >> "$OUT"
fi
_ctrl="${CH_CURR_CTRL_FILES:-$DATADIR/ch_curr_ctrl_files}"
if [ -s "$_ctrl" ]; then
  echo "  电流节点探测 (path::scale::default):" >> "$OUT"
  while IFS= read -r line || [ -n "$line" ]; do
    [ -n "$line" ] || continue
    echo "    $line" >> "$OUT"
  done <"$_ctrl"
else
  echo "  电流节点探测: 无（请插电充电后自动探测，或手动执行 bin/list_current.sh）" >> "$OUT"
fi
_work="${CH_CURR_WORKING:-$DATADIR/ch_curr_working}"
if [ -s "$_work" ]; then
  echo "  本机有效电流节点(读回成功):" >> "$OUT"
  while IFS= read -r line || [ -n "$line" ]; do
    [ -n "$line" ] || continue
    echo "    $line" >> "$OUT"
  done <"$_work"
else
  echo "  本机有效电流节点: 尚无成功读回记录" >> "$OUT"
fi
if [ -f "$DATADIR/current_mode_tag" ]; then
  echo "  电流模式标记: $(cat "$DATADIR/current_mode_tag" 2>/dev/null)" >> "$OUT"
else
  echo "  电流模式标记: 无" >> "$OUT"
fi
if [ -f "$DATADIR/current_write_ts" ]; then
  echo "  最近电流写入时间戳: $(cat "$DATADIR/current_write_ts" 2>/dev/null)" >> "$OUT"
fi
if [ -n "$LIST_SWITCH" ] && [ -s "$LIST_SWITCH" ]; then
  echo "  list_switch 行数: $(wc -l <"$LIST_SWITCH" | tr -d ' ')" >> "$OUT"
else
  echo "  list_switch: 空或不存在（可执行 bin/list_switch.sh，或插电后跑 bin/test_switch.sh）" >> "$OUT"
fi

echo "" >> "$OUT"
echo "========================================" >> "$OUT"
echo "报告完成。请将此文件内容发给开发者。" >> "$OUT"
echo "文件位置: $OUT" >> "$OUT"
echo "若停充不稳，请插电后执行: sh $BINDIR/test_switch.sh" >> "$OUT"
echo "========================================" >> "$OUT"

echo "诊断完成！报告保存到: $OUT"
echo "请运行: cat $OUT"
