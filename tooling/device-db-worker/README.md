# QSC device-db Worker

接收 APP/WebUI/模块的精简 JSON，校验后创建 GitHub Issue（`device-report` / `device-adapt`）。

## 部署

1. `npx wrangler secret put GITHUB_TOKEN`（fine-grained：本仓 `issues:write`）
2. 可选：`GITHUB_REPO=Eikeitsu/QSC-Battery`（默认见 `wrangler.toml`）
3. `npx wrangler deploy`
4. 把 Worker URL 写入模块 `data/device_report_url` 或改 `device_report.sh` 默认值 / WebUI `links.ts`

## 排重

请求带 `dedupe_key`。Worker 用 Issue search（标题含该 key）命中则返回 409。
