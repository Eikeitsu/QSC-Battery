# 命令行 CLI

如果你习惯用终端、ADB 或自动化脚本控制模块（例如安装 `-lite` 版不带 WebUI 时），可以直接使用内置的 `qsc` 命令。需要 Root 权限（`su` 或 `adb shell su -c ...`）。

```bash
/data/adb/qsc/bin/qsc help
/data/adb/qsc/bin/qsc status
```

## 常用命令

| 命令 / 简写                           | 作用                                           |
| ------------------------------------- | ---------------------------------------------- |
| `help` / `-h`                         | 查看全部可用命令                               |
| `status` / `st`                       | 查看当前电量、温度、停充与守护状态             |
| `on` / `off` / `toggle`               | 开启 / 暂停 / 切换模块总开关                   |
| `config` / `cfg` `list`\|`get`\|`set` | 查看或修改单行配置（`list` 可简写 `ls`）       |
| `log` [`行数`]                        | 查看最近运行日志                               |
| `events` [`行数`]                     | 查看最近充电事件                               |
| `diagnose` / `diag`                   | 生成机型诊断报告（`/sdcard/qsc_diagnose.txt`） |
| `test-switch` / `test`                | 测试本机停充开关（**需插着充电器**）           |
| `detect`                              | 重新探测设备充电节点档案                       |
| `daemon …`                            | 查看、启停或切换事件守护 `qscd`                |
| `version` / `ver`                     | 查看模块版本信息                               |

输错子命令时会自动提示相近命令。

## 常见用法示例

```bash
# 查看当前状态
/data/adb/qsc/bin/qsc st

# 修改停充与恢复电量
/data/adb/qsc/bin/qsc cfg set power_stop 80
/data/adb/qsc/bin/qsc cfg set power_start 70

# 临时关闭或恢复模块
/data/adb/qsc/bin/qsc off
/data/adb/qsc/bin/qsc on

# 生成诊断报告 / 插电测试停充开关
/data/adb/qsc/bin/qsc diag
/data/adb/qsc/bin/qsc test
```

::: tip
多行配置（如定时停充时段 `power_stop_schedule`）建议直接在 WebUI / APP 中编辑，或手动修改 `config.conf`。
:::

---

## 进阶 / 开发者参考

- **入口位置**：放在 `/data/adb/qsc/bin/qsc` 而非挂载到 `/system/bin`，避免额外暴露 Root 痕迹。
- **排障与省电统计命令**：
  - `status --raw`：输出原始状态字段
  - `stats` / `power-stats`：查看休眠总结与省电统计
  - `diagnostic on|off|status`：开关省电诊断统计（测完请关闭）
  - `debug on|off|status`：开关详细调试日志（排障完请关闭）
- **模块内底层脚本**（`/data/adb/modules/QSC_Battery/`）：`bin/qsc.sh`、`bin/diagnose.sh`、`bin/test_switch.sh`、`bin/detect_device.sh`、`bin/qscd_fetch.sh`、`打开充电控制.sh`、`关闭充电控制.sh`。
