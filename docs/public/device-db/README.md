# QSC 机型资料库（device-db）

结构化存放社区/自动上报的机型身份与充电适配摘要，供后续远程匹配使用。  
**本期**：只收集与归档；模块尚未自动拉取应用。

## 目录

```text
device-db/
  README.md
  schema/
    report.schema.json
  index.json
  devices/
    {brand}/{device}/{model}/
      meta.json
      reports/
        {yyyy-mm-dd}_{fp12}_{shortHash}.json
```

- `brand` / `device` / `model`：来自 `ro.product.*`，经 sanitize（`[A-Za-z0-9._-]`）。
- `meta.json`：该机型当前主档（身份 + 可选已确认 preferred）。
- `reports/`：每次样本一份，不覆盖；禁止塞入完整 diagnose 原文。
- `index.json`：扁平索引，含 `dedupe_key`，入库与 Worker 排重共用。

## 排重

```text
# 含适配节点
dedupe_key = sha256(device|model|fp_short|preferred_switch|start|stop)

# 仅身份资料
dedupe_key = sha256(device|model|fp_short|identity)
```

同 `dedupe_key` 不得重复写入 `reports/`；可更新 `meta.json` 的 `last_seen`。

## 上报通道

用户/模块经 Cloudflare Worker 创建 GitHub Issue（`device-report` / `device-adapt`）。  
维护者审过后用 `tooling/scripts/device-db-ingest.mjs` 合入本目录（走 PR + CI）。
