# 伴侣 APP

桌面名称为 **充电控制**（包名 `com.qsc.battery`，需 Android 8.0+），是一款原生界面管理客户端。

- **不挂后台保活**：APP 只负责查看状态、修改配置、检查更新和外观设置，真正执行停充的始终是 Magisk/KSU 模块。
- **可独立打开**：没刷模块时也能打开体验主题、检查更新并下载模块包；刷入模块并授予 Root 权限后即可读写全部策略。

## 安装方式

1. 刷入非 lite 版模块 zip 时，默认安装会自动安装内嵌的伴侣 APP（自定义安装时可手动选择）。
2. 也可以直接从 [GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases) 下载 `QSC-Battery_v<版本>.apk` 单独安装。
3. 首次打开后，按引导授予 **Root 权限**（必需，用于读写模块）和 **通知权限**（可选）。

::: tip
正式版使用固定签名；如果你之前装过测试 debug 包，升级前需先卸载旧包。
:::

## 主要功能

| 页面 / 入口 | 说明                                                                                 |
| ----------- | ------------------------------------------------------------------------------------ |
| 首页        | 查看实时充电状态、一键切换模块总开关、快速进入常用策略                               |
| 策略        | 配置电量停充、温度停充；进阶页包含省电策略、无线、通知、App 停充、充电调速与事件守护 |
| 动态        | 查看运行日志与充电事件，支持一键**导出日志 zip** 用于反馈排障                        |
| 我的        | 主题与动态图标、检查更新、配置档、排障工具、LSPosed 面板与权限状态                   |
| 快捷磁贴    | 下拉通知栏快速开关「充电控制」与「充满再停」，详见 [快捷磁贴](/guide/tiles)          |

### 外观与动态桌面图标

- 支持浅色、深色、纯黑 AMOLED 与系统动态取色，可自定义种子色。
- **动态桌面图标**（默认关闭）：按电量约每 10% 变化一档，充电时带闪电标识，提供默认与环形两套样式。只在打开 APP 或插拔电时刷新，不增加日常耗电。

### 独立检查更新

伴侣 APP 支持分别检查 **模块**、**APP 自身** 和 **事件守护（qscd）** 的更新，三条通道互不干扰，单独更新 APP 不会误触发 Magisk 模块更新提示。

## LSPosed 增强（可选，非必需）

**不装 LSPosed 也能完整使用所有停充功能。**

如果你手机本身装了 LSPosed，可以勾选本模块并勾选作用域 **系统框架（`system`）**（在 APP「我的 → LSPosed / XP」可一键请求作用域），重启后可获得两项体验提升：

1. **管理器简介刷新更快**：打开 Magisk / KernelSU 等管理器时，能更快看到实时电量。
2. **辅助事件唤醒**：在未安装事件守护或守护降级时，帮助模块更及时地感知插拔电、亮灭屏和前台应用变化。

::: info 注意
作用域只需勾选 **系统框架（`system`）**，仅勾「Android 系统（`android`）」不够。LSPosed 部分只传递状态信号，**不直接写任何充电节点**。
:::

---

## 进阶 / 开发者参考

- **更新清单**：
  - 模块：[update.json](https://eikeitsu.github.io/QSC-Battery/update.json)
  - 伴侣 APP：[app-update.json](https://eikeitsu.github.io/QSC-Battery/app-update.json)
  - 事件守护：[qscd/manifest.json](https://eikeitsu.github.io/QSC-Battery/qscd/manifest.json)
- **LSPosed 状态自检**：APP「我的 → LSPosed / XP」面板会显示服务连接、作用域与注入三层状态及总线快照；排查日志可开启 LSPosed 详细日志后执行 `adb logcat -s QscXp`，或在机上运行 `sh /data/adb/modules/QSC_Battery/bin/xp_bus_check.sh`。
- **源码构建**：详见仓库 [`apps/android/README.md`](https://github.com/Eikeitsu/QSC-Battery/blob/main/apps/android/README.md)。
