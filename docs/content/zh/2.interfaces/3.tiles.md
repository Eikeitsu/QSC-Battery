# 快捷磁贴

安装 **伴侣 APP**（并授予 Root、已刷入模块）后，你可以把常用开关直接放到手机下拉通知栏的「快捷设置」里，不用每次打开 APP 或管理器。

磁贴**不常驻后台**，只在下拉状态栏看到它或点击它时才读取状态与执行操作，平时不耗电。

## 如何添加磁贴

1. 安装 [伴侣 APP](/interfaces/app) 并授予 Root 权限。
2. 从屏幕顶部下拉打开快捷设置面板，点击右上角（或底部）的 **编辑 / 铅笔图标**。
3. 在未添加的磁贴中找到 **充电控制** 或 **充满再停**，拖到常用区域并保存。

::: tip
如果磁贴显示不可用（灰色），请先打开一次伴侣 APP 确认 Root 授权正常且模块已安装启用。
:::

## 自带的两个磁贴

### 1. 充电控制（总开关）

- **作用**：一键暂停或恢复整个充电控制模块（等同于首页总开关）。
- **适用场景**：临时需要不受任何限制地充电，或者想快速停用模块而不用去管理器里关闭重启。
- **状态显示**：点亮表示运行中，熄灭表示已暂停。

### 2. 充满再停

- **作用**：一键开关「充满再停」功能。
- **行为说明**：
  - **点击开启**：会自动将停充电量设为 `100%` 并开启「充满再停」，让手机充到真正满电（涓流结束）后再停充。
  - **点击关闭**：关闭「充满再停」开关。
- **适用场景**：平时设了 80% 停充，某天出门前想临时充满 100%，下拉点一下即可，不用进策略页改来改去。

---

## 用 CLI 自己制作更多磁贴

如果你还想要其它一键操作（比如一键切 80% / 100% 档位、一键开关温度停充、一键切强力省电），可以借助支持 **自定义快捷设置磁贴 + 执行 Root 命令** 的第三方工具（例如 **Tasker**、**MacroDroid**、**Quick Settings**、**Scene** 等），直接调用模块自带的命令行 `/data/adb/qsc/bin/qsc`。

### 常用磁贴命令示例

在第三方工具中新建一个自定义磁贴，动作选择「以 Root 权限运行 Shell 命令」，填入对应命令即可：

#### 1. 一键切换 80% / 100% 停充档位

```sh
cur=$(/data/adb/qsc/bin/qsc cfg get power_stop)
if [ "$cur" = "80" ]; then
  /data/adb/qsc/bin/qsc cfg set power_stop 100
  /data/adb/qsc/bin/qsc cfg set power_start 90
else
  /data/adb/qsc/bin/qsc cfg set power_stop 80
  /data/adb/qsc/bin/qsc cfg set power_start 70
fi
```

#### 2. 一键开关温度停充

```sh
cur=$(/data/adb/qsc/bin/qsc cfg get temperature_switch)
if [ "$cur" = "1" ]; then
  /data/adb/qsc/bin/qsc cfg set temperature_switch 0
else
  /data/adb/qsc/bin/qsc cfg set temperature_switch 1
fi
```

#### 3. 一键切换均衡 / 强力省电档位

```sh
cur=$(/data/adb/qsc/bin/qsc cfg get power_profile)
if [ "$cur" = "aggressive" ]; then
  /data/adb/qsc/bin/qsc cfg set power_profile balanced
else
  /data/adb/qsc/bin/qsc cfg set power_profile aggressive
fi
```

#### 4. 一键切换模块总开关（不装伴侣 APP 时也可用）

```sh
/data/adb/qsc/bin/qsc toggle
```

更多可用命令和配置键名，见 [命令行 CLI](/interfaces/cli) 与 [配置说明](/reference/config)。
