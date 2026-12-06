#!/usr/bin/env node
/** CI：校验 device-db index 与 dedupe_key 无重复、路径合法 */
import { existsSync, readFileSync, readdirSync, statSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const dbRoot = join(root, "device-db");
const indexPath = join(dbRoot, "index.json");
const PATH_OK = /^\/(sys|proc)\//;

if (!existsSync(indexPath)) {
  console.error("[check-device-db] missing index.json");
  process.exit(1);
}

const index = JSON.parse(readFileSync(indexPath, "utf8"));
const keys = new Set();
let failed = 0;

for (const e of index.entries || []) {
  if (!e.dedupe_key) {
    console.error("[check-device-db] entry missing dedupe_key", e);
    failed++;
    continue;
  }
  if (keys.has(e.dedupe_key)) {
    console.error(`[check-device-db] duplicate dedupe_key ${e.dedupe_key}`);
    failed++;
  }
  keys.add(e.dedupe_key);
  if (e.path) {
    const abs = join(dbRoot, e.path);
    if (!existsSync(abs)) {
      console.error(`[check-device-db] missing file ${e.path}`);
      failed++;
    } else {
      const body = JSON.parse(readFileSync(abs, "utf8"));
      const p = body.preferred?.path;
      if (p && (!PATH_OK.test(p) || p.includes(".."))) {
        console.error(`[check-device-db] bad path in ${e.path}: ${p}`);
        failed++;
      }
      const ap = body.active?.path;
      if (ap && (!PATH_OK.test(ap) || ap.includes(".."))) {
        console.error(`[check-device-db] bad active.path in ${e.path}: ${ap}`);
        failed++;
      }
    }
  }
}

function walkReports(dir) {
  if (!existsSync(dir)) return;
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    if (statSync(p).isDirectory()) walkReports(p);
    else if (name.endsWith(".json") && dir.replace(/\\/g, "/").includes("/reports")) {
      const body = JSON.parse(readFileSync(p, "utf8"));
      if (body.dedupe_key && !keys.has(body.dedupe_key)) {
        console.error(`[check-device-db] report not in index: ${p}`);
        failed++;
      }
      for (const msg of validateReport(body)) {
        console.error(`[check-device-db] ${msg}: ${p}`);
        failed++;
      }
    }
  }
}

/** 与 device-db/schema/report.schema.json 的必填/枚举做轻量校验（无外部依赖） */
function validateReport(body) {
  const errs = [];
  if (body.schema_version !== 1) errs.push("schema_version must be 1");
  if (!["device-report", "device-adapt"].includes(body.kind)) errs.push("bad kind");
  if (!body.dedupe_key || body.dedupe_key.length < 8) errs.push("bad dedupe_key");
  if (!body.reported_at) errs.push("missing reported_at");
  if (!body.identity?.model || !body.identity?.device)
    errs.push("identity.model/device required");
  return errs;
}

walkReports(join(dbRoot, "devices"));

// 已发布预设（若存在）：必填字段、枚举、id 唯一
const presetsPath = join(root, "docs", "public", "device-presets.json");
if (existsSync(presetsPath)) {
  const catalog = JSON.parse(readFileSync(presetsPath, "utf8"));
  const ids = new Set();
  for (const p of catalog.presets || []) {
    const where = `device-presets.json preset ${p.id ?? "?"}`;
    for (const k of ["id", "name", "matches", "profile", "revision", "review_status"]) {
      if (p[k] === undefined || p[k] === null || p[k] === "") {
        console.error(`[check-device-db] ${where} missing ${k}`);
        failed++;
      }
    }
    if (!["draft", "reviewed", "deprecated"].includes(p.review_status)) {
      console.error(`[check-device-db] ${where} bad review_status`);
      failed++;
    }
    if (ids.has(p.id)) {
      console.error(`[check-device-db] ${where} duplicate id`);
      failed++;
    }
    ids.add(p.id);
  }
}

if (failed) {
  console.error(`[check-device-db] failed (${failed})`);
  process.exit(1);
}
console.log(`[check-device-db] ok entries=${keys.size}`);
