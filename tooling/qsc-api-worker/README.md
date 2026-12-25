# QSC API Worker

| kind            | 行为                                                                                          |
| --------------- | --------------------------------------------------------------------------------------------- |
| `device-adapt`  | 即时开 GitHub Issue（同机型 / `dedupe_key` 排重）                                             |
| `device-report` | 入 **KV 队列**（同 `dedupe_key` 覆盖）；满阈值或定时/手动冲刷 → **草稿 PR** 写入 `device-db/` |

## 生产 URL（优先级）

1. `https://qsc.angelxyj.dpdns.org/v1/report`
2. `https://qsc.angelxyj.ds5.net/v1/report`
3. `https://qsc-api.xuxiaomo.workers.dev/v1/report`

| 方法 | 路径         | 说明                                                                        |
| ---- | ------------ | --------------------------------------------------------------------------- |
| GET  | `/health`    | 健康检查                                                                    |
| POST | `/v1/report` | 上报                                                                        |
| GET  | `/v1/queue`  | 查队列（需 `FLUSH_SECRET`）                                                 |
| POST | `/v1/flush`  | 手动冲刷开草稿 PR（需 `FLUSH_SECRET`；默认强制，`?force=0` 则仅满阈值才冲） |

## 批量草稿 PR 规则

- **数量**：队列 ≥ `BATCH_THRESHOLD`（默认 **10**）时，入队后异步冲刷
- **时间**：Cron **每天 00:00 UTC**（北京时间 08:00）强制冲刷（有积压就开/更新 PR）
- **手动**：`POST /v1/flush` + `Authorization: Bearer <FLUSH_SECRET>`
- **分支**：固定 `bot/device-db-inbox`（有则追加 commit，无则新建 **draft** PR）
- **去重**：
  1. 入队：同 `dedupe_key` 覆盖
  2. 对照 `main` 与 bot 分支上的 `device-db/index.json`，已存在则出队不写文件
  3. `device-adapt` 另按 device/model 拒重开 Issue

## 一次性配置

```bash
cd tooling/qsc-api-worker
npm install
npx wrangler login

# 1) KV
npx wrangler kv namespace create qsc-api-store
# 把输出的 id 填进 wrangler.toml → [[kv_namespaces]].id

# 2) Secrets
npx wrangler secret put GITHUB_TOKEN
# Token 权限说明：
# - 仓库（本仓）：Issues + Contents + Pull requests（开 Issue / 草稿 PR）
# - Gist（可选，仅诊断超 ~48KB 才用）：Account permissions → Gists → Read and write
#   · 或 Classic PAT 勾选 gist；Issue API 不能挂附件，超限时用 secret Gist 放全文
npx wrangler secret put FLUSH_SECRET
# 自拟一串随机口令，仅你冲刷/查队列用

# 3) 部署
npm run deploy
```

可选：`wrangler.toml` `[vars]` 里改 `BATCH_THRESHOLD` / `DEVICE_DB_BRANCH` / `GITHUB_REPO`。

### 手动冲刷示例

```bash
curl -sS -X POST "https://qsc.angelxyj.dpdns.org/v1/flush" \
  -H "Authorization: Bearer $FLUSH_SECRET"

curl -sS "https://qsc.angelxyj.dpdns.org/v1/queue" \
  -H "Authorization: Bearer $FLUSH_SECRET"
```

## Cloudflare 控制台关联本仓库

| 项                  | 值                                                                                           |
| ------------------- | -------------------------------------------------------------------------------------------- |
| Root directory      | `tooling/qsc-api-worker`                                                                     |
| Deploy command      | `npx wrangler deploy`                                                                        |
| 非生产分支构建      | 关闭（仅 `main` 触发 `npx wrangler deploy`）                                                 |
| 预览环境            | 关闭：Branch control 取消 Enable Preview Builds；`wrangler.toml` 已设 `preview_urls = false` |
| Build watch paths   | `tooling/qsc-api-worker/*`                                                                   |
| Variables / Secrets | `GITHUB_TOKEN`、`FLUSH_SECRET`                                                               |
| KV                  | 显示名 `qsc-api-store`；绑定名 `STORE`                                                       |
| Triggers → Cron     | `0 0 * * *`（与 wrangler.toml 一致）                                                         |
