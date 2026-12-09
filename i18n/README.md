# i18n

## 编辑约定

- **源文件（按前缀拆分）**：`locales/{locale}/*.json`
  - `webui.json` / `android.json` / `module.json` / `shared.json`
- **生成物（扁平，发布用）**：`locales/{locale}.json` + 各端镜像

改文案请改分片，然后执行：

```bash
npm run sync:i18n
npm run check:i18n
```

`sync:i18n` 会合并分片 → 写回扁平 JSON → 更新 `catalog.json` 的 `content_fnv` → 全量包发布到 `docs/public/i18n`（远程源）→ 按端生成 `i18n/scoped/{webui,android,module}/`，其中 module 与 Android 分别复制到 `module/i18n`、`apps/android/.../assets/i18n`。

## 按端分发

`scopes.json` 按键的第一段前缀决定分片归属，再由 `scopes` 组合成每端的包：

| 端         | 包含分片         | 去向                                           |
| ---------- | ---------------- | ---------------------------------------------- |
| WebUI      | shared + webui   | 构建期从 `i18n/scoped/webui` 导入（不进仓库）  |
| Android    | shared + android | 打进 APK `assets/i18n`                         |
| 模块 shell | shared + module  | `module/i18n`；设备侧 `data/i18n` 也只写这部分 |

远程全量包（`docs/public/i18n`）保留全部键，WebUI 与 APP 在线刷新仍拉全量；模块设备侧只缓存 shared + module，避免 `qsc_t` 每次 grep 大文件。

`check:i18n` 会校验：zh-CN / en-US 键一致；`{var}` 占位符双向一致；各端源码里出现的键必须在该端包内（拼接前缀如 `log.badge_${x}` 按整族检查）；`scopes.json` 与 Kotlin 侧 `MODULE_KEY_HEADS` 一致。新增键请落在已有前缀里，否则 sync 会报错。

首次从旧扁平文件拆分可用 `npm run split:i18n`（维护用）。

## 双通道说明

| 通道                                       | 用途                                                      |
| ------------------------------------------ | --------------------------------------------------------- |
| 本目录 JSON                                | WebUI / 伴侣 APP 界面 / 模块 shell（`qsc_t`）/ 远程语言包 |
| `apps/android/.../res/values*/strings.xml` | Manifest 标签、快捷设置磁贴系统名、XP 描述等系统资源      |

不要把 `strings.xml` 整表迁进 JSON；两边各自维护，命名保持可读即可。
