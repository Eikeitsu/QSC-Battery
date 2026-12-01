#!/usr/bin/env node
/**
 * 将一份 report JSON 合入 device-db/（排重）。
 * 用法: node tooling/scripts/device-db-ingest.mjs path/to/report.json
 * 或:   type report.json | node tooling/scripts/device-db-ingest.mjs -
 */
import { createHash } from "node:crypto";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { createInterface } from "node:readline";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const dbRoot = join(root, "device-db");
const indexPath = join(dbRoot, "index.json");

const PATH_OK = /^\/(sys|proc)\//;

function sanitize(s) {
  return (
    String(s || "")
      .replace(/[^A-Za-z0-9._-]+/g, "_")
      .replace(/^_+|_+$/g, "")
      .slice(0, 64) || "unknown"
  );
}

function shortHash(s) {
  return createHash("sha256").update(String(s)).digest("hex").slice(0, 10);
}

function loadIndex() {
  if (!existsSync(indexPath)) {
    return { version: 1, updated_at: "", entries: [] };
  }
  return JSON.parse(readFileSync(indexPath, "utf8"));
}

function validate(body) {
  if (!body || body.schema_version !== 1) throw new Error("schema_version");
  if (!body.dedupe_key) throw new Error("dedupe_key");
  if (!body.identity?.model || !body.identity?.device) {
    throw new Error("identity");
  }
  const p = body.preferred?.path;
  if (p && (!PATH_OK.test(p) || p.includes(".."))) {
    throw new Error("preferred.path");
  }
  const ap = body.active?.path;
  if (ap && (!PATH_OK.test(ap) || ap.includes(".."))) {
    throw new Error("active.path");
  }
}

async function readInput(arg) {
  if (arg === "-" || !arg) {
    const lines = [];
    const rl = createInterface({ input: process.stdin });
    for await (const line of rl) lines.push(line);
    return lines.join("\n");
  }
  return readFileSync(arg, "utf8");
}

const arg = process.argv[2];
const raw = await readInput(arg);
const body = JSON.parse(raw);
validate(body);

const index = loadIndex();
if (index.entries.some((e) => e.dedupe_key === body.dedupe_key)) {
  console.log(`[device-db-ingest] skip duplicate ${body.dedupe_key}`);
  process.exit(0);
}

const brand = sanitize(body.identity.brand || body.identity.manufacturer || "Unknown");
const device = sanitize(body.identity.device);
const model = sanitize(body.identity.model);
const dir = join(dbRoot, "devices", brand, device, model);
const reportsDir = join(dir, "reports");
mkdirSync(reportsDir, { recursive: true });

const day = String(body.reported_at || new Date().toISOString()).slice(0, 10);
const fp = sanitize(body.identity.fp_short || shortHash(body.identity.fingerprint || ""));
const fileName = `${day}_${fp}_${shortHash(body.dedupe_key)}.json`;
const reportPath = join(reportsDir, fileName);
writeFileSync(reportPath, `${JSON.stringify(body, null, 2)}\n`);

const metaPath = join(dir, "meta.json");
const meta = {
  brand,
  device,
  model,
  marketname: body.identity.marketname || "",
  last_seen: body.reported_at || new Date().toISOString(),
  last_dedupe_key: body.dedupe_key,
  preferred: body.preferred || null,
  active: body.active || null,
  sample_count: existsSync(metaPath)
    ? (JSON.parse(readFileSync(metaPath, "utf8")).sample_count || 0) + 1
    : 1,
};
writeFileSync(metaPath, `${JSON.stringify(meta, null, 2)}\n`);

const rel = `devices/${brand}/${device}/${model}/reports/${fileName}`.replace(/\\/g, "/");
index.entries.push({
  dedupe_key: body.dedupe_key,
  kind: body.kind,
  brand,
  device,
  model,
  path: rel,
  updated_at: meta.last_seen,
});
index.updated_at = new Date().toISOString().slice(0, 10);
index.version = 1;
writeFileSync(indexPath, `${JSON.stringify(index, null, 2)}\n`);

console.log(`[device-db-ingest] wrote ${rel}`);
