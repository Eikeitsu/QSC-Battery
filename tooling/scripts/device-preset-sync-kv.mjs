#!/usr/bin/env node
/**
 * 把 docs/public/device-presets.json 同步到 Worker KV 键 preset:catalog（P2）。
 *
 * 默认 dry-run，只校验并打印摘要：
 *   node tooling/scripts/device-preset-sync-kv.mjs
 *
 * 真正写入（需 Cloudflare API Token，仅 KV 写权限，勿写入仓库）：
 *   CF_ACCOUNT_ID=... CF_KV_NAMESPACE_ID=... CF_API_TOKEN=... \
 *   node tooling/scripts/device-preset-sync-kv.mjs --apply
 *
 * KV：控制台显示名规范为 qsc-api-store；binding 为 STORE（见 wrangler.toml id）。
 */
import { existsSync, readFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const catalogPath = join(root, "docs", "public", "device-presets.json");
const apply = process.argv.includes("--apply");
const KEY = "preset:catalog";

if (!existsSync(catalogPath)) {
  console.error("[sync-kv] missing docs/public/device-presets.json");
  process.exit(1);
}

const raw = readFileSync(catalogPath, "utf8");
const catalog = JSON.parse(raw);
const presets = Array.isArray(catalog.presets) ? catalog.presets : [];
const reviewed = presets.filter((p) => p.review_status === "reviewed");
const errors = [];
for (const p of presets) {
  if (!p.id || !Array.isArray(p.matches) || !p.profile)
    errors.push(`bad preset ${p.id ?? "?"}`);
}
if (errors.length) {
  console.error(`[sync-kv] ${errors.join("; ")}`);
  process.exit(1);
}

console.log(
  `[sync-kv] presets=${presets.length} reviewed=${reviewed.length} version=${catalog.version} updated_at=${catalog.updated_at}`,
);

if (!apply) {
  console.log("[sync-kv] dry-run：加 --apply 并设置 CF_* 环境变量后写入 KV");
  process.exit(0);
}

const { CF_ACCOUNT_ID, CF_KV_NAMESPACE_ID, CF_API_TOKEN } = process.env;
if (!CF_ACCOUNT_ID || !CF_KV_NAMESPACE_ID || !CF_API_TOKEN) {
  console.error("[sync-kv] 缺少 CF_ACCOUNT_ID / CF_KV_NAMESPACE_ID / CF_API_TOKEN");
  process.exit(1);
}

const url = `https://api.cloudflare.com/client/v4/accounts/${CF_ACCOUNT_ID}/storage/kv/namespaces/${CF_KV_NAMESPACE_ID}/values/${encodeURIComponent(KEY)}`;
const res = await fetch(url, {
  method: "PUT",
  headers: {
    authorization: `Bearer ${CF_API_TOKEN}`,
    "content-type": "application/json",
  },
  body: JSON.stringify(catalog),
});
if (!res.ok) {
  console.error(
    `[sync-kv] PUT failed ${res.status}: ${(await res.text()).slice(0, 300)}`,
  );
  process.exit(1);
}
console.log(`[sync-kv] wrote KV ${KEY} (${reviewed.length} reviewed)`);
