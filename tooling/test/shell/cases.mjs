/**
 * 停充决策层的行为用例。
 *
 * 每条用例把假的 sysfs 电池节点、假的停充开关节点和一份 config.conf 摆好，
 * 跑一次真正的 bin/qsc_switch.sh，然后断言「有没有停充、写了什么值、状态标记
 * 与简介对不对」。这里只覆盖判定，不碰机型探测与电流控制。
 *
 * 尚未覆盖：按 App 停充的「命中」判定本身。用例里靠列表写 sh 让 ps 必然命中，
 * 但这依赖宿主机进程表，不适合用来测更细的匹配规则。
 *
 * 字段说明
 *   sysfs   假 /sys/class/power_supply 下的文件，键是相对路径
 *   config  追加到 config.conf 末尾的覆盖项（后出现的键生效）
 *   data    预置的 data/ 标记文件，值为文件内容
 *   dumpsys 可选：假 `dumpsys battery` 的输出；省略时不注入该命令
 *   script  可选：改跑本目录下的检查脚本（默认跑 bin/qsc_switch.sh）
 *   node    注入的停充开关节点：initial=初值，stop/start=写入值，
 *           missing=不创建该文件（用来构造写入失败）
 *   expect  断言；node 省略时不检查节点值；dataEquals 比对 data/ 文件内容
 */

// 电池温度 sysfs 是 0.1°C 单位；300 = 30.0°C
const COOL = "300";

// 时段停充的用例要相对「现在」造窗口，否则换个时间跑就飘了
const NOW = new Date();
const hhmm = (offsetMin) => {
  const d = new Date(NOW.getTime() + offsetMin * 60_000);
  const p = (n) => String(n).padStart(2, "0");
  return `${p(d.getHours())}:${p(d.getMinutes())}`;
};
// 跨零点的窗口由 qsc_time_in_range 处理，这里不用特殊照顾
const SCHEDULE_NOW_INSIDE = `${hhmm(-30)}-${hhmm(30)}`;
const SCHEDULE_NOW_OUTSIDE = `${hhmm(120)}-${hhmm(180)}`;

// 通用：不发通知、不等停充校验、缩短首次停充延时，让用例跑得快些
const FAST = {
  notify_charge_event: "0",
  switch_verify_sec: "0",
  power_stop_time: "1",
  history_enable: "0",
  app_stop: "0",
};

export const cases = [
  {
    name: "插电充电中且电量到阈值 → 停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "1",
      files: { power_switch: true, battery_switch: true },
      descIncludes: "已停充",
    },
  },

  {
    // 2026.08.25 的回归：当时要求 status 必须是 2/5 才评估停充，
    // 而 MCA 机型插电充电时 battery/status 也报 Not charging，停充分支一次都进不去
    name: "MCA 机型插电但 status=Not charging → 仍应停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "1",
      files: { power_switch: true },
      descIncludes: "已停充",
    },
  },

  {
    // K90U：MCA 接管后 online 常为 0，靠 present / VBUS 识别仍插线；
    // 不能再单信孤立的 Not charging（未插电待机也会报，会造成假插电）。
    name: "MCA status=Not charging 且无 online → 仍应执行停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/present": "1",
      "usb/voltage_now": "5000000",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "1",
      files: { power_switch: true },
      descIncludes: "已停充",
    },
  },

  {
    // 仅 sticky present、无 VBUS/类型 → 未插电；不得因电量高误停充
    name: "孤立 present=1 无旁证 → 不判插电也不停充",
    sysfs: {
      "battery/capacity": "95",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "0",
      "usb/present": "1",
      "usb/voltage_now": "0",
      "usb/type": "Unknown",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { power_switch: false },
      descIncludes: "未充电",
    },
  },

  {
    // Pixel 7a 未插电：usb/type 恒 USB，voltage_now≈25000 噪声；旧 mV 上限会假插电
    name: "Pixel 未插电噪声 VBUS=25000 + sticky type=USB → 不停充",
    sysfs: {
      "battery/capacity": "95",
      "battery/status": "Discharging",
      "battery/temp": COOL,
      "battery/current_now": "-800000",
      "usb/online": "0",
      "usb/present": "0",
      "usb/voltage_now": "25000",
      "usb/type": "USB",
      "usb/usb_type": "[Unknown] SDP CDP DCP",
      "main-charger/online": "0",
      "main-charger/present": "0",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { power_switch: false },
      descIncludes: "未充电",
    },
  },

  {
    // K90U 未插电噪声 VBUS≈18000µV + present=0：不得当 18V 假插电
    name: "未插电 VBUS=18000 无端口 → 不停充",
    sysfs: {
      "battery/capacity": "95",
      "battery/status": "Discharging",
      "battery/temp": COOL,
      "battery/current_now": "-500000",
      "usb/online": "0",
      "usb/present": "0",
      "usb/voltage_now": "18000",
      "usb/type": "Unknown",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { power_switch: false },
      descIncludes: "未充电",
    },
  },

  {
    // Pixel 7a 插电：usb + main-charger + tcpm 同步 online；dumpsys 常报 AC powered
    name: "Pixel 插电 main-charger/online=1 → 应停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "600000",
      "usb/online": "1",
      "usb/present": "1",
      "usb/voltage_now": "4600000",
      "usb/type": "USB",
      "usb/usb_type": "Unknown SDP CDP [DCP]",
      "main-charger/online": "1",
      "main-charger/present": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "1",
      files: { power_switch: true },
      descIncludes: "已停充",
    },
  },

  {
    name: "电量低于阈值 → 不停充",
    sysfs: {
      "battery/capacity": "70",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "1500000",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { power_switch: false },
      descIncludes: "充电中",
    },
  },

  {
    name: "温度到停充阈值 → 停充并标记温控",
    sysfs: {
      "battery/capacity": "50",
      "battery/status": "Charging",
      "battery/temp": "620",
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "110",
      power_start: "105",
      temperature_switch: "1",
      temperature_switch_stop: "60",
      temperature_switch_start: "50",
    },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "1",
      files: { power_switch: true, temp_switch: true },
      descIncludes: "已停充",
      logIncludes: "raw=620 div=10 src=battery/temp",
    },
  },

  ...[
    {
      // #59：0.1°C 节点低于 10°C，旧逻辑把 97 当成 97°C
      name: "温度单位：0.1°C 节点 raw=97 → 9°C 不停充",
      node: "battery/temp",
      raw: "97",
      ref: "97",
      data: { temp_div_battery: "10" },
      snap: "50|9|2|battery",
    },
    {
      name: "温度单位：与 dumpsys 有偏差也能校准",
      node: "battery/temp",
      raw: "254",
      ref: "286",
      data: { temp_div_battery: "10" },
      snap: "50|25|2|battery",
    },
    {
      name: "温度单位：整数摄氏度节点 raw=30 → 30°C",
      node: "battery/temp",
      raw: "30",
      ref: "300",
      data: { temp_div_battery: "1" },
      snap: "50|30|2|battery",
    },
    {
      name: "温度单位：bms 节点单独校准",
      node: "bms/temp",
      raw: "800",
      ref: "80",
      data: { temp_div_bms: "100" },
      snap: "50|8|2|battery",
    },
    {
      name: "温度单位：未校准时 raw=97 按 0.1°C",
      node: "battery/temp",
      raw: "97",
      snap: "50|9|2|battery",
    },
  ].map((c) => ({
    name: c.name,
    sysfs: {
      "battery/capacity": "50",
      "battery/status": "Charging",
      [c.node]: c.raw,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "110",
      power_start: "105",
      temperature_switch: "1",
      temperature_switch_stop: "60",
      temperature_switch_start: "50",
    },
    node: { initial: "0", stop: "1", start: "0" },
    ...(c.ref && {
      dumpsys: `Current Battery Service state:\n  temperature: ${c.ref}\n`,
    }),
    expect: {
      node: "0",
      files: { power_switch: false, temp_switch: false },
      dataEquals: { ...c.data, battery_snapshot: c.snap },
    },
  })),

  {
    // 已存的除数不再询问参照；整数摄氏度设备的真实高温照常停充
    name: "温度单位：沿用已记住的整数摄氏度除数",
    sysfs: {
      "battery/capacity": "50",
      "battery/status": "Charging",
      "battery/temp": "62",
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "110",
      power_start: "105",
      temperature_switch: "1",
      temperature_switch_stop: "60",
      temperature_switch_start: "50",
    },
    node: { initial: "0", stop: "1", start: "0" },
    data: { temp_div_battery: "1\n" },
    expect: {
      node: "1",
      files: { power_switch: true, temp_switch: true },
      logIncludes: "raw=62 div=1 src=battery/temp",
    },
  },

  {
    name: "温度单位校准与过温复检",
    script: "temp-guard.sh",
    sysfs: { "battery/temp": COOL },
    node: { initial: "0", stop: "1", start: "0" },
    dumpsys: "",
    expect: { files: { temp_guard_ok: true } },
  },

  {
    // 本次修的回归：拔线时电量仍高于恢复阈值，原先 power_switch 会一直留着，
    // 简介卡在「已停充」、主循环按维持间隔空转、再插上还可能停不了充
    name: "停充后拔掉充电器 → 还原节点并清除停充状态",
    sysfs: {
      "battery/capacity": "80",
      "battery/status": "Discharging",
      "battery/temp": COOL,
      "battery/current_now": "-400000",
      "usb/online": "0",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    // unplug_streak=1：拔线判定要连续两轮成立才动手，这里补上前一轮
    data: { power_switch: "", battery_switch: "", unplug_streak: "1" },
    // 停充成功后模块会记下生效的条目，恢复时优先照它回写
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false, battery_switch: false, unplug_streak: false },
      descIncludes: "未充电",
      logIncludes: "已拔出充电器",
    },
  },

  {
    // 曾经的严重回归：停充手段里的端口 suspend / 电流墙会把 online 打成 0、
    // status 也变成非充电，和拔线一模一样，于是刚停充就被误判拔线还原，
    // 到 100% 反复启停。这里断言首轮只累计防抖计数、绝不动节点
    name: "停充后疑似拔线的第一轮 → 只计数不还原",
    sysfs: {
      "battery/capacity": "100",
      "battery/status": "Discharging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "0",
    },
    config: { ...FAST, power_stop: "100", power_start: "95", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "" },
    activeSwitch: true,
    expect: {
      node: "1",
      files: { power_switch: true, unplug_streak: true },
    },
  },

  {
    // status=Not charging 不再单信「线还在」；冷却期内或 present+VBUS 才维持。
    // 真实 MCA 停充常见：Not charging + present + VBUS，online=0
    name: "停充后 status=Not charging 且 online=0 → 不判定拔线",
    sysfs: {
      "battery/capacity": "100",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "0",
      "usb/present": "1",
      "usb/voltage_now": "5000000",
    },
    config: { ...FAST, power_stop: "100", power_start: "95", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "", unplug_streak: "1" },
    activeSwitch: true,
    expect: {
      node: "1",
      files: { power_switch: true, unplug_streak: false },
    },
  },

  {
    // 线还插着时 present 通常仍为 1；需 VBUS/类型旁证（孤立 present 在 K90U 会粘住）
    name: "停充后 usb/present=1 → 不判定拔线",
    sysfs: {
      "battery/capacity": "100",
      "battery/status": "Discharging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "0",
      "usb/present": "1",
      "usb/voltage_now": "5000000",
    },
    config: { ...FAST, power_stop: "100", power_start: "95", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "", unplug_streak: "1" },
    activeSwitch: true,
    expect: {
      node: "1",
      files: { power_switch: true, unplug_streak: false },
    },
  },

  {
    // K90U：未插电也常 sticky present=1 + Not charging + 无 VBUS → 不得假插电，
    // 也不该挡住拔线清理（若此前误停充留下 power_switch）
    name: "K90U 孤立 present=1 无 VBUS → 视为未插电并清理停充",
    sysfs: {
      "battery/capacity": "90",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "0",
      "usb/present": "1",
      "usb/voltage_now": "0",
      "usb/type": "Unknown",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "", unplug_streak: "1" },
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false },
      descIncludes: "未充电",
    },
  },

  {
    name: "电量降到恢复阈值以下 → 恢复充电",
    sysfs: {
      "battery/capacity": "70",
      // 停充中的机型 status 常报 Not charging，恢复判定不能依赖它
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "" },
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false, battery_switch: false },
      // 插电但 status=Not charging → 简介写「供电中」（非「充电中」）
      descIncludes: "供电中",
    },
  },

  {
    name: "时段停充：当前在时段内 → 停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "80",
      power_start: "75",
      temperature_switch: "0",
      power_stop_schedule: SCHEDULE_NOW_INSIDE,
    },
    node: { initial: "0", stop: "1", start: "0" },
    expect: { node: "1", files: { power_switch: true }, descIncludes: "已停充" },
  },

  {
    name: "时段停充：当前在时段外 → 不停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "80",
      power_start: "75",
      temperature_switch: "0",
      power_stop_schedule: SCHEDULE_NOW_OUTSIDE,
    },
    node: { initial: "0", stop: "1", start: "0" },
    expect: { node: "0", files: { power_switch: false }, descIncludes: "充电中" },
  },

  {
    name: "wireless_policy=ignore 且无线供电 → 不触发停充",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "0",
      "wireless/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "80",
      power_start: "75",
      temperature_switch: "0",
      wireless_policy: "ignore",
    },
    node: { initial: "0", stop: "1", start: "0" },
    expect: { node: "0", files: { power_switch: false } },
  },

  {
    // switch_batch_blind=1（默认）：常规列表盲写成功即认，不做电流硬回滚。
    // 大电流瞬时读数不能再把有效节点判成「无效」并回滚（会误伤 K60U 等）。
    // 电流墙校验仅保留在末位兜底路径。
    name: "全量盲写：写入成功即认停充（瞬时大电流不回滚）",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "1500000",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "80",
      power_start: "75",
      temperature_switch: "0",
      switch_batch_blind: "1",
    },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "1",
      files: { power_switch: true, stop_fail_hint: false, no_node_logged: false },
      descIncludes: "已停充",
    },
  },

  {
    name: "总开关关闭 → 不停充",
    sysfs: {
      "battery/capacity": "95",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    data: { module_off: "" },
    expect: {
      node: "0",
      files: { power_switch: false },
      descIncludes: "已关闭",
    },
  },

  {
    // 曾经的严重 bug：停充生效时去关模块，恢复流程被 module_off 门禁跳过，
    // 节点永远停在停充值上，手机再也充不进电
    name: "停充中关掉总开关 → 先还原节点再罢工",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { module_off: "", power_switch: "", battery_switch: "" },
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false, battery_switch: false, resume_fail_hint: false },
      descIncludes: "已关闭",
      logIncludes: "模块已关闭，还原充电节点",
    },
  },

  {
    // #51：拔线保留停充时节点一直停着，再插电系统看不到充电器；
    // 未插电跌到恢复点就得在满轮里提前解除
    name: "拔线保留停充、未插电跌到恢复点 → 提前解除停充",
    sysfs: {
      "battery/capacity": "88",
      "battery/status": "Discharging",
      "battery/temp": COOL,
      "battery/current_now": "300000",
    },
    config: {
      ...FAST,
      power_stop: "98",
      power_start: "90",
      temperature_switch: "0",
      unplug_restore: "0",
    },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "" },
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false, battery_switch: false },
    },
  },

  {
    name: "关掉总开关但还原失败 → 保留标记并在简介里报警",
    sysfs: {
      "battery/capacity": "85",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    // 节点文件不存在 → 写入被 [ -f ] 跳过 → start_ok 恒为 0
    node: { initial: "1", stop: "1", start: "0", missing: true },
    data: { module_off: "", power_switch: "" },
    expect: {
      files: { power_switch: true, resume_fail_hint: true },
      // 这条必须盖过「已关闭」，否则用户永远看不到真正的原因
      descIncludes: "恢复充电失败",
    },
  },

  {
    name: "电量低于安全线 → 忽略温控停充强制恢复",
    sysfs: {
      "battery/capacity": "15",
      "battery/status": "Not charging",
      // 45°C，仍高于温控恢复线 40°C，正常逻辑不会恢复
      "battery/temp": "450",
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "80",
      power_start: "75",
      temperature_switch: "1",
      temperature_switch_stop: "45",
      temperature_switch_start: "40",
    },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", temp_switch: "" },
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false, temp_switch: false },
      logIncludes: "已低于安全线",
    },
  },

  {
    name: "电量低于安全线 → 忽略按 App 停充强制恢复",
    sysfs: {
      "battery/capacity": "15",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      power_stop: "80",
      power_start: "75",
      temperature_switch: "0",
      app_stop: "1",
      // 宿主机上必然有 sh 进程，等于让 App 命中判定恒为真
      app_stop_list: "sh",
    },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", app_stop_flag: "" },
    activeSwitch: true,
    expect: {
      node: "0",
      files: { power_switch: false, app_stop_flag: false },
      logIncludes: "已低于安全线",
    },
  },

  {
    // 安全线只放行温控与 App 两个 latch，不能推翻用户自己设的电量阈值
    name: "安全线不越权：电量停充阈值由用户设定时仍维持停充",
    sysfs: {
      "battery/capacity": "15",
      "battery/status": "Not charging",
      "battery/temp": COOL,
      "battery/current_now": "0",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "20", power_start: "10", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    data: { power_switch: "", battery_switch: "" },
    activeSwitch: true,
    expect: {
      node: "1",
      files: { power_switch: true },
      descIncludes: "已停充",
    },
  },

  {
    // 节点停在停充值但标记已丢失：没有任何常规流程会管它
    name: "残留停充节点（无标记）→ 插电满轮回收",
    sysfs: {
      "battery/capacity": "50",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "500000",
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "80", power_start: "75", temperature_switch: "0" },
    node: { initial: "1", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { power_switch: false, ".orphan_checked_at": true },
      logIncludes: "发现残留停充节点",
    },
  },

  {
    name: "历史采样 → 先写 pending，达到批量后再落盘",
    sysfs: {
      "battery/capacity": "60",
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": "500000",
      "usb/online": "1",
    },
    config: {
      ...FAST,
      history_enable: "1",
      history_interval_sec: "15",
      power_stop: "80",
      power_start: "75",
      temperature_switch: "0",
    },
    data: { history_last_ts: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { "charge_history.csv.pending": true, history_last_ts: true },
    },
  },

  // 近阈值阶梯：离停充越近间隔越短；最后 1% 只在真在充时才 3 秒
  ...[
    { level: "82", current: "2000000", sleep: "30", note: "差 3%" },
    { level: "83", current: "2000000", sleep: "15", note: "差 2%" },
    { level: "84", current: "2000000", sleep: "3", note: "差 1% 且在充" },
    { level: "84", current: "0", sleep: "15", note: "差 1% 但没在充" },
  ].map(({ level, current, sleep, note }) => ({
    name: `近阈值阶梯：${note} → 下一轮 ${sleep}s`,
    sysfs: {
      "battery/capacity": level,
      "battery/status": "Charging",
      "battery/temp": COOL,
      "battery/current_now": current,
      "usb/online": "1",
    },
    config: { ...FAST, power_stop: "85", power_start: "80", temperature_switch: "0" },
    node: { initial: "0", stop: "1", start: "0" },
    expect: {
      node: "0",
      files: { power_switch: false },
      dataEquals: { loop_sleep: sleep },
    },
  })),
];
