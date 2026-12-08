#!/usr/bin/env node
/**
 * 把 docs/public/i18n 发布文件同步到 Worker KV。
 *
 * 默认 dry-run，只校验并打印摘要：
 *   node tooling/scripts/i18n-sync-kv.mjs
 *
 * 真正写入（需 Cloudflare API Token，仅 KV 写权限，勿写入仓库）：
 *   CF_ACCOUNT_ID=... CF_KV_NAMESPACE_ID=... CF_API_TOKEN=... \
 *   node tooling/scripts/i18n-sync-kv.mjs --apply
 *
 * KV：控制台显示名规范为 qsc-api-store；binding 为 STORE（见 wrangler.toml id）。
 */
import { existsSync, readFileSync } from "node:fs";
import { dirname, isAbsolute, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const i18nRoot = resolve(root, "docs", "public", "i18n");
const catalogPath = resolve(i18nRoot, "catalog.json");
const apply = process.argv.includes("--apply");
const localeIdRe = /^[A-Za-z]{2}(-[A-Za-z0-9]+)?$/;

if (!existsSync(catalogPath)) {
  console.error("[i18n-sync-kv] missing docs/public/i18n/catalog.json");
  process.exit(1);
}

const catalogRaw = readFileSync(catalogPath, "utf8");
const catalog = JSON.parse(catalogRaw);
if (
  !catalog ||
  typeof catalog !== "object" ||
  !catalog.locales ||
  typeof catalog.locales !== "object" ||
  Array.isArray(catalog.locales)
) {
  console.error("[i18n-sync-kv] catalog has no locales map");
  process.exit(1);
}

const writes = [{ key: "i18n:catalog", value: catalogRaw }];
let messageCount = 0;
for (const [locale, entry] of Object.entries(catalog.locales)) {
  if (!localeIdRe.test(locale) || !entry || typeof entry !== "object") {
    console.error(`[i18n-sync-kv] invalid locale entry: ${locale}`);
    process.exit(1);
  }

  const file = String(entry.file || `${locale}.json`);
  const localePath = resolve(i18nRoot, file);
  const rel = relative(i18nRoot, localePath);
  if (
    isAbsolute(rel) ||
    rel === ".." ||
    rel.startsWith(`..\\`) ||
    rel.startsWith("../")
  ) {
    console.error(`[i18n-sync-kv] ${locale}.file escapes i18n/: ${file}`);
    process.exit(1);
  }
  if (!existsSync(localePath)) {
    console.error(`[i18n-sync-kv] missing locale file: ${file}`);
    process.exit(1);
  }

  const raw = readFileSync(localePath, "utf8");
  const messages = JSON.parse(raw);
  if (
    !messages ||
    typeof messages !== "object" ||
    Array.isArray(messages) ||
    Object.values(messages).some((message) => typeof message !== "string")
  ) {
    console.error(`[i18n-sync-kv] ${file} is not a flat string map`);
    process.exit(1);
  }

  messageCount += Object.keys(messages).length;
  writes.push({ key: `i18n:locale:${locale}`, value: raw });
}

console.log(
  `[i18n-sync-kv] locales=${writes.length - 1} messages=${messageCount} version=${catalog.version} updated_at=${catalog.updated_at}`,
);

if (!apply) {
  console.log("[i18n-sync-kv] dry-run：加 --apply 并设置 CF_* 环境变量后写入 KV");
  process.exit(0);
}

const { CF_ACCOUNT_ID, CF_KV_NAMESPACE_ID, CF_API_TOKEN } = process.env;
if (!CF_ACCOUNT_ID || !CF_KV_NAMESPACE_ID || !CF_API_TOKEN) {
  console.error("[i18n-sync-kv] 缺少 CF_ACCOUNT_ID / CF_KV_NAMESPACE_ID / CF_API_TOKEN");
  process.exit(1);
}

for (const { key, value } of writes) {
  const url = `https://api.cloudflare.com/client/v4/accounts/${CF_ACCOUNT_ID}/storage/kv/namespaces/${CF_KV_NAMESPACE_ID}/values/${encodeURIComponent(key)}`;
  const res = await fetch(url, {
    method: "PUT",
    headers: {
      authorization: `Bearer ${CF_API_TOKEN}`,
      "content-type": "application/json",
    },
    body: value,
  });
  if (!res.ok) {
    console.error(
      `[i18n-sync-kv] PUT ${key} failed ${res.status}: ${(await res.text()).slice(0, 300)}`,
    );
    process.exit(1);
  }
  console.log(`[i18n-sync-kv] wrote KV ${key}`);
}
