# 配置说明

日常使用推荐直接在 **WebUI** 或 **伴侣 APP** 中修改设置，改完后自动保存并生效，一般不需要手改文件。

如果你更习惯命令行或直接编辑配置文件，下面按文件整理了常用配置项。所有路径均位于 `/data/adb/modules/QSC_Battery/` 下。

## 配置文件一览

| 文件                  | 用途                                         |
| --------------------- | -------------------------------------------- |
| `config/config.conf`  | 电量停充、温度停充、无线、App 停充、曲线等   |
| `config/power.conf`   | 省电档位、休眠策略、事件守护、动态简介、语言 |
| `config/notify.conf`  | 充电通知、勿扰时段、常显功耗、低电防护       |
| `config/current.json` | 充电调速 / 电流控制（仅安装该组件时存在）    |
| `data/device.profile` | 自动探测的本机节点档案（一般无需手改）       |

### 模块总开关（软关闭）

不想让模块工作时无需卸载，可通过以下任意方式暂停（写入 `data/module_off`）：

- WebUI 概览页 / 伴侣 APP 首页的总开关
- 伴侣 APP 快捷设置磁贴
- 命令行 `/data/adb/qsc/bin/qsc off`（或 `on` / `toggle`）
- 模块目录下的快捷脚本 `关闭充电控制.sh` / `打开充电控制.sh`

---

## `config.conf`（停充与常用行为）

### 电量停充

| 配置项                | 默认值   | 说明                                             |
| --------------------- | -------- | ------------------------------------------------ |
| `power_stop`          | `100`    | 停充电量（%）；填 `110` 表示关闭电量停充         |
| `power_start`         | `95`     | 恢复充电电量（%），必须小于 `power_stop`         |
| `power_stop_time`     | `3`      | 达标后延时多少秒再停充（开启充满再停时不生效）   |
| `charge_full`         | `0`      | `1` = 充满再停（仅 `power_stop=100` 时生效）     |
| `power_reset`         | `0`      | `1` = 自动拔插（解决个别机型首次插线不触发快充） |
| `power_stop_schedule` | （注释） | 定时段停充，支持多行 `HH:MM-HH:MM`，留空为全天   |
| `power_switch`        | （注释） | 自定义供电开关节点，优先级高于自动探测           |

::: tip
澎湃 OS / 部分红米等机型建议 `power_stop` 与 `power_start` 间隔 **≥ 10%**，避免电量小幅波动导致频繁停复充。
:::

### 温度停充

| 配置项                     | 默认值 | 说明              |
| -------------------------- | ------ | ----------------- |
| `temperature_switch`       | `1`    | 温度停充总开关    |
| `temperature_switch_stop`  | `60`   | 停充温度阈值（℃） |
| `temperature_switch_start` | `50`   | 恢复温度阈值（℃） |

### 其它行为

| 配置项                 | 默认值   | 说明                                                    |
| ---------------------- | -------- | ------------------------------------------------------- |
| `unplug_restore`       | `1`      | 拔线恢复充电：`1` = 拔线后立刻恢复可充；`0` = 保留停充  |
| `compatibility_mode`   | `0`      | `1` = 兼容模式（跳过本模块电流控制，只留电量/温度停充） |
| `charge_full_mode`     | `auto`   | 充满再停的涓流判定方式：`auto` / `current` / `time`     |
| `wireless_policy`      | `same`   | 无线充电策略：`same`（同有线）/ `ignore`（无线不触发）  |
| `app_stop`             | `0`      | `1` = 开启按 App 停充                                   |
| `app_stop_list`        | （注释） | 触发停充的应用包名，多个用逗号分隔                      |
| `history_enable`       | `1`      | `1` = 插电时采样充放电曲线（未插电不采样）              |
| `history_interval_sec` | `60`     | 曲线采样间隔（秒）                                      |

---

## `power.conf`（省电）

入口：WebUI「策略 → 省电策略」或伴侣 APP「策略 → 进阶 → 省电策略」。

未插电时模块按以下节奏自动休眠：

1. **日常休眠**：拔线后立刻切到轻量模式，由事件守护等待插拔。
2. **深度休眠（浅档）**：连续息屏满 `screen_off_enter_sec`（默认 90 秒）后进入，进一步减少唤醒。
3. **深度休眠（满档）**：再连续息屏满 `deep_after_sec`（默认 10 分钟）后进入，兜底间隔拉长到小时级（默认 1 小时，强力档 2 小时），且**不会因亮屏看通知而退出**。
4. **夜间省电**（默认开启）：命中夜间时段直接进深度休眠满档。

| 配置项                          | 默认值        | 说明                                                     |
| ------------------------------- | ------------- | -------------------------------------------------------- |
| `power_saver`                   | `1`           | 省电总开关                                               |
| `power_profile`                 | `balanced`    | 档位：`balanced`（均衡）/ `aggressive`（强力）/ `custom` |
| `screen_off_saver`              | `1`           | 息屏省电开关                                             |
| `screen_off_enter_sec`          | `90`          | 连续息屏多久进入深度休眠浅档（秒）                       |
| `night_saver`                   | `1`           | 夜间省电开关                                             |
| `night_schedule`                | `23:00-07:00` | 夜间时段，支持跨天，可多行                               |
| `deep_idle_enable`              | `1`           | 深度休眠满档开关                                         |
| `deep_after_sec`                | `600`         | 息屏多久后进入深度休眠满档（秒）                         |
| `deep_idle_sec`                 | `3600`        | 深度休眠满档兜底秒数（均衡约 1h，强力约 2h）             |
| `native_daemon` / `native_impl` | `1` / `rust`  | 事件守护开关与实现（推荐 `rust`，`c` 为轻量兜底）        |
| `description_enable`            | `1`           | 模块管理器动态简介开关（默认按需刷新，不费电）           |
| `ui_locale`                     | `system`      | 界面语言：`system` / `zh-CN` / `en-US`                   |

---

## `notify.conf`（通知）

| 配置项                             | 默认值             | 说明                                               |
| ---------------------------------- | ------------------ | -------------------------------------------------- |
| `notify_charge_event`              | `0`                | 停充 / 恢复 / 失败通知开关                         |
| `notify_charge_kinds`              | `stop,resume,fail` | 通知类型                                           |
| `notify_quiet_schedule`            | （注释）           | 通知勿扰时段（失败类仍会通知）                     |
| `notify_power_status`              | `0`                | 常显功耗通知（会增加耗电，默认关闭）               |
| `low_batt_warn`                    | `0`                | 低电提醒电量（`0` = 关，建议 `15`）                |
| `low_batt_shutdown`                | `0`                | 低电自动关机电量（`0` = 关，建议 `5`，须低于提醒） |
| `low_batt_shutdown_delay_sec`      | `60`               | 关机倒计时（秒），倒计时内插电可取消               |
| `low_batt_shutdown_min_uptime_sec` | `900`              | 开机满多少秒后才允许低电关机（默认 15 分钟）       |
| `low_batt_temp_shutdown`           | `0`                | 过温自动关机温度 ℃（`0` = 关，建议 `55`）          |

---

## `current.json`（充电调速 / 电流控制）

仅在安装时勾选「电流控制」组件后存在，推荐通过 WebUI 或 APP 的「充电调速」页面修改。

| 常用字段                   | 默认值 | 说明                                                     |
| -------------------------- | ------ | -------------------------------------------------------- |
| `current_control`          | `0`    | 电流控制总开关                                           |
| `bypass_enable`            | `0`    | 旁路供电开关                                             |
| `bypass_mode`              | `sim`  | 旁路模式：`sim`（模拟）/ `auto`（硬件）/ `oplus`（一加） |
| `usb_slow_block_enable`    | `0`    | 禁止 USB / 低速充电开关                                  |
| `usb_slow_block_min_level` | `10`   | 低于该电量时不拦截慢充口                                 |

---

## 进阶 / 开发者参考

- **底层开关校验参数**（`config.conf`）：`switch_verify_sec`（默认 `1`）、`switch_batch_blind`（默认 `1`，全量盲写）、`switch_hard_verify`（默认 `0`，事后电流硬复核）、`charge_full_wait_sec`（默认 `600`，UI 不暴露）。
- **省电微调参数**（`power.conf`）：`heartbeat_sec`（默认 `600`，心跳写盘最小节流间隔）、`loop_interval_idle_sec`（默认 `90`，无守护时未插电间隔）、`loop_interval_idle_native_sec`（默认 `1800`，日常休眠兜底）、`desc_viewer_pkgs`（逗号追加自定义管理器包名）；守护实际版本记录在只读状态文件 `data/native_version`。
- **配置热重载**：模块按文件 mtime 感知手改配置；WebUI / APP 保存后会触发 `data/conf_reload_req` 立即重载。
- **英文文档**：见 [English docs](/en/)。
