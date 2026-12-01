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
    }
  }
}

walkReports(join(dbRoot, "devices"));

if (failed) {
  console.error(`[check-device-db] failed (${failed})`);
  process.exit(1);
}
console.log(`[check-device-db] ok entries=${keys.size}`);
