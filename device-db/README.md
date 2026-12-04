# QSC 机型资料库（device-db）

结构化存放社区/自动上报的机型身份与充电适配摘要，供维护者分析与后续整理。  
本目录在仓库根下，**不是** VitePress/`docs` 文档内容；`docs/public/` 留给远程下发配置。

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
- `meta.json`：该机型当前主档（身份 + 可选已确认 preferred / active）。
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

上报 JSON 里：

- `preferred`：测开关写入的首选
- `active`：本次停充实际生效节点（模块 `data/active_switch`）

## 上报通道

| kind            | 通道                                                                                                                              |
| --------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| `device-adapt`  | Worker **即时 Issue**；同 device/model 已有则 409                                                                                 |
| `device-report` | Worker **KV 队列** → 满 **25** 条 / **每周一** Cron / 手动 `POST /v1/flush` → **草稿 PR**（分支 `bot/device-db-inbox`）合入本目录 |

默认 URL 优先级：

1. `https://qsc.angelxyj.dpdns.org/v1/report`
2. `https://qsc.angelxyj.ds5.net/v1/report`
3. `https://qsc-device-db.xuxiaomo.workers.dev/v1/report`

维护者也可本地用 `tooling/scripts/device-db-ingest.mjs` 单条合入（走 PR + CI）。

**隐私**：模块侧默认同意上传，用户可在设置关闭（`device_report_consent=0`）；Serving 不改变此模型。

## 下发（Serving）

| 方法 | 路径                                     | 说明                                                                                                     |
| ---- | ---------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| GET  | `/v1/preset?model=&device=&fingerprint=` | 返回 `review_status=reviewed` 的预设；优先 KV `preset:catalog`，否则拉 `docs/public/device-presets.json` |

预设 schema：[`schema/preset.schema.json`](schema/preset.schema.json)。  
匹配键：`*`、model 包含/前缀、`device:…`、`fp:…`。通配命中排在精确之后。  
响应含 `content_fnv` 内容指纹；HMAC 签名可后续用 Worker Secret 加挂。

客户端流程（目标）：拉取 → 测开关确认 → 写入 `preferred_switch`；社区 JSON 粘贴仍保留作备份。
