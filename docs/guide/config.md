# 配置说明

推荐用 **WebUI** 或 **伴侣 APP** 修改。也可用 `bin/qsc.sh config` / `/data/adb/qsc/bin/qsc cfg` 或直接编辑文件。

界面语言：`ui_locale=system|zh-CN|en-US`（与 WebUI / APP 语言设置同步）。英文使用说明见 [English docs](/en/)。

| 文件                  | 内容                                                    |
| --------------------- | ------------------------------------------------------- |
| `config/config.conf`  | 停充阈值、温度停充、无线、App 停充、历史/曲线等         |
| `config/power.conf`   | 省电档位、息屏/夜间/日用·深度休眠、循环间隔、守护、简介 |
| `config/notify.conf`  | 充电事件通知、勿扰时段、常显功耗通知                    |
| `config/current.json` | 电流控制（仅安装该组件时存在）                          |
| `data/device.profile` | 机型探测结果（MCA、preferred 等）                       |

`current.json` 在机上用 awk/sed 解析（不依赖 jq）。仓库源可带 `//` 注释，打包时剥成严格 JSON。

路径前缀：`/data/adb/modules/QSC_Battery/`。旧版把省电/通知挤在 `config.conf` 时，启动会**一次性迁到** `power.conf` / `notify.conf`。

## 模块软开关

| 方式                     | 说明                                  |
| ------------------------ | ------------------------------------- |
| WebUI / APP 总开关       | 关闭写入 `data/module_off`，逻辑暂停  |
| `qsc.sh on\|off\|toggle` | 同上                                  |
| 快捷脚本                 | `打开充电控制.sh` / `关闭充电控制.sh` |

---

## `config.conf` 常用项

### 电量停充

| 键                    | 默认     | 含义                                     |
| --------------------- | -------- | ---------------------------------------- |
| `power_stop`          | 100      | 停充电量；`110` = 关闭电量停充           |
| `power_start`         | 95       | 恢复电量（须小于停止值）                 |
| `power_stop_time`     | 3        | 触发停充前延时（秒）；充满再停开启时无效 |
| `charge_full`         | 0        | `1` = 充满再停                           |
| `power_reset`         | 0        | `1` = 自动拔插                           |
| `power_stop_schedule` | （注释） | 多行 `HH:MM-HH:MM`；留空=全天电量停充    |
| `power_switch`        | （注释） | 多行自定义供电开关，优先于自动扫描       |

::: tip
澎湃等机型建议停止与恢复电量间隔 **≥ 10%**。
:::

### 温度停充

| 键                         | 默认 | 含义           |
| -------------------------- | ---- | -------------- |
| `temperature_switch`       | 1    | 温度停充总开关 |
| `temperature_switch_stop`  | 60   | 停充温度 ℃     |
| `temperature_switch_start` | 50   | 恢复温度 ℃     |

### 行为

| 键                     | 默认     | 含义                                   |
| ---------------------- | -------- | -------------------------------------- |
| `compatibility_mode`   | 0        | `1` = 跳过本模块电流控制               |
| `unplug_restore`       | 1        | 拔线后是否立刻恢复充电（清除停充标记） |
| `charge_full_mode`     | auto     | `auto` / `current` / `time`            |
| `charge_full_wait_sec` | 600      | 时间支路等待秒数（UI 不暴露）          |
| `wireless_policy`      | same     | `same` / `ignore`                      |
| `app_stop`             | 0        | 按 App 停充                            |
| `app_stop_list`        | （注释） | 逗号分隔包名                           |
| `history_enable`       | 1        | 插电采样曲线                           |
| `history_interval_sec` | 60       | 采样间隔                               |
| `switch_verify_sec`    | 1        | 停充校验等待                           |
| `switch_batch_blind`   | 1        | 全量盲写停充节点                       |
| `switch_hard_verify`   | 0        | 事后电流硬复核（默认关）               |

---

## `power.conf`（省电）

入口：WebUI **策略 → 省电策略**；APP **进阶 → 省电策略**。

未插电为**事件驱动休眠**（qscd 阻塞在插拔 uevent），不是杀进程，也不是绝对「零耗电」。
主循环在确认未插电后进入 **lean**：再醒时几乎只 wait；简介/XP 管家仅在拔电首轮或配置变更时跑。
配置按文件 mtime 哨兵加载（未变不重读）；App/WebUI 保存会 bump `data/conf_reload_req`（手改 conf 靠 mtime 即可）。

**待机休眠模型**：进档可参考息屏与夜间；**退档与叫醒不跟亮屏**。深度休眠期间多数轮次不读亮度（DeferProbe）；离开深度档需超时后全量探测并经 ExitConfirm。打开管理器靠 viewer 门即时刷简介。未插电不再定时强制满轮 `qsc_switch`。

未插电时大致时间线（默认均衡档）：

1. **日常休眠**（亮屏或短息屏）：快路径 + qscd 长睡（兜底约 `loop_interval_idle_native_sec`，默认 1800s）
2. **连续息屏 ≥ `screen_off_enter_sec`（默认 90s）** → 深度休眠浅档（放大 idle、静态简介）
3. **再连续息屏 ≥ `deep_after_sec`（默认 600s）** → 深度休眠满档（兜底约 `deep_idle_sec`，默认 **3600s**；强力档约 **7200s**）
4. **开启夜间且命中时段** → 直接深度休眠满档（不要求先满 10 分钟息屏）

亮灭闪动：不足约 90s 不会进深度休眠浅档；过短休眠也不写 INFO 总结。**亮屏不会立刻退出深度休眠**。

| 键                              | 默认        | 含义                                                                                          |
| ------------------------------- | ----------- | --------------------------------------------------------------------------------------------- |
| `power_saver`                   | 1           | 省电总开关                                                                                    |
| `power_profile`                 | balanced    | `balanced` / `aggressive` / `custom`                                                          |
| `screen_off_saver`              | 1           | 深度休眠浅档（连续息屏后放大 idle）                                                           |
| `screen_off_enter_sec`          | 90          | 连续息屏多久才进深度休眠浅档；`0`=立刻                                                        |
| `night_saver`                   | 1           | 夜间省电（默认开）                                                                            |
| `night_schedule`                | 23:00-07:00 | 多行 `HH:MM-HH:MM`；**支持跨天**；`night_saver=0` 时不生效                                    |
| `deep_idle_enable`              | 1           | 深度休眠满档（息屏持续或夜间）                                                                |
| `deep_after_sec`                | 600         | 息屏多久后进深度休眠满档                                                                      |
| `deep_idle_sec`                 | 3600        | 深度休眠满档兜底秒数（小时级；插拔与打开管理器仍可即时醒）                                    |
| `deep_full_gap_sec`             | 7200        | **兼容占位**；未插电已不按此强制满轮                                                          |
| `heartbeat_sec`                 | 600         | 心跳写盘**最小间隔**（节流；不再后台闹钟写盘）                                                |
| `loop_interval_idle_sec`        | 90          | 无守护时未插电轻量间隔                                                                        |
| `loop_interval_idle_native_sec` | 1800        | 有 qscd 时日常休眠超时兜底                                                                    |
| `loop_interval_*`               | 见模板      | 自定义档可调；插电近阈值不受深度休眠放松                                                      |
| `native_daemon` / `native_impl` | 1 / rust    | 事件守护；**推荐 rust**（c 为轻量兜底）                                                       |
| `description_enable`            | 1           | 动态简介                                                                                      |
| `desc_viewer_pkgs`              | （空）      | 逗号追加管理器包名；Magisk←`requester`，KSU/SukiSU 随机包←`ksud debug package` / `libksud.so` |

动态简介默认**按需刷新**：仅当模块管理器在前台时勤刷电量；无人看列表时可不更新电量数字。打开管理器会立即对齐（含深度休眠：只挂管理器唤醒，**不挂亮灭屏**，过夜 Doze 仍省）。停充/复充/关模块等状态变化仍会写入。关 `description_enable` 则固定文案并停 worker。

守护实际版本写在 `data/native_version`（安装/下载时更新，只读状态，不是手改项）。

档位：`balanced` 默认；`aggressive` 拉长 idle/心跳并强制静态简介；`custom` 用手调秒数。

自查省电：`qsc diagnostic on` + `qsc stats`，或见 [FAQ](/guide/faq#standby)。

---

## `notify.conf`（通知）

| 键                                 | 默认             | 含义                                           |
| ---------------------------------- | ---------------- | ---------------------------------------------- |
| `notify_charge_event`              | 0                | 停充/恢复/失败通知                             |
| `notify_charge_kinds`              | stop,resume,fail | 种类                                           |
| `notify_quiet_schedule`            | （注释）         | 勿扰时段（失败仍通知）                         |
| `notify_power_status`              | 0                | 常显功耗通知（费电，默认关）                   |
| `low_batt_warn`                    | 0                | 低电提醒：`0`=关；建议启用 `15`                |
| `low_batt_shutdown`                | 0                | 自动关机：`0`=关；建议启用 `5`（须低于提醒）   |
| `low_batt_shutdown_delay_sec`      | 60               | 关机倒计时秒数                                 |
| `low_batt_shutdown_min_uptime_sec` | 900              | 低电关机前最少开机秒数（约 15 分钟；`0`=不限） |
| `low_batt_temp_shutdown`           | 0                | 过温关机：`0`=关；建议启用 `55`（插电也生效）  |

默认阈值均为关（`0`）；关闭时立刻返回、无额外开销。旧 `shut_down` 迁成 `low_batt_shutdown`。

---

## 充电调速（电流控制）

见 `config/current.json`（安装时可选）。WebUI「充电调速」、APP「进阶 → 充电调速」与 [功能介绍](/guide/features)。

常用字段：

| 键                         | 默认         | 说明                                                     |
| -------------------------- | ------------ | -------------------------------------------------------- |
| `current_control`          | `0`          | 总开关                                                   |
| `bypass_enable`            | `0`          | 旁路供电总开关                                           |
| `bypass_mode`              | `sim`        | `sim` / `auto` / `oplus`（非法回落 sim；**无 thermal**） |
| `usb_slow_block_enable`    | `0`          | 禁止 USB/低速充电                                        |
| `usb_slow_block_min_level` | `10`         | 低于此电量不拦截慢充口                                   |
| `battery_current`          | （内置列表） | 限流写入候选；含小米 `xm_power/.../wired_chg_curr*`      |

见 `config/current.json`（安装时可选）。字段说明见 WebUI「电流控制」与 [功能介绍](/guide/features)。
