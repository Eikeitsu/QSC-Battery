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

`sync:i18n` 会合并分片 → 写回扁平 JSON → 更新 `catalog.json` 的 `content_fnv` → 同步到 `docs/public/i18n`、`module/i18n`、Android assets。

首次从旧扁平文件拆分可用 `npm run split:i18n`（维护用）。

## 双通道说明

| 通道                                       | 用途                                                      |
| ------------------------------------------ | --------------------------------------------------------- |
| 本目录 JSON                                | WebUI / 伴侣 APP 界面 / 模块 shell（`qsc_t`）/ 远程语言包 |
| `apps/android/.../res/values*/strings.xml` | Manifest 标签、快捷设置磁贴系统名、XP 描述等系统资源      |

不要把 `strings.xml` 整表迁进 JSON；两边各自维护，命名保持可读即可。
