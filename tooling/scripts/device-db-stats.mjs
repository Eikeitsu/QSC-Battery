#!/usr/bin/env node
/**
 * 机型库样本统计（只读）。
 * 用法: node tooling/scripts/device-db-stats.mjs [--json]
 *
 * 按 meta.json 汇总每个机型：样本数、最近上报、preferred/active 是否存在、
 * 以及 reports 中出现过的 active 节点（用于 P1 生成预设）。
 */
import { existsSync, readFileSync, readdirSync, statSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const devicesRoot = join(root, "device-db", "devices");
const asJson = process.argv.includes("--json");

function walk(dir, out = []) {
  if (!existsSync(dir)) return out;
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    if (statSync(p).isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

const files = walk(devicesRoot);
const models = new Map();

for (const f of files) {
  const norm = f.replace(/\\/g, "/");
  if (norm.endsWith("/meta.json")) {
    const meta = JSON.parse(readFileSync(f, "utf8"));
    const key = norm.slice(0, -"/meta.json".length);
    const row = models.get(key) || { dir: key, reports: 0, active_paths: {} };
    Object.assign(row, {
      brand: meta.brand,
      device: meta.device,
      model: meta.model,
      marketname: meta.marketname || "",
      last_seen: meta.last_seen || "",
      sample_count: meta.sample_count || 0,
      has_preferred: Boolean(meta.preferred?.path),
      has_active: Boolean(meta.active?.path),
    });
    models.set(key, row);
  } else if (norm.includes("/reports/") && norm.endsWith(".json")) {
    const key = norm.slice(0, norm.indexOf("/reports/"));
    const row = models.get(key) || { dir: key, reports: 0, active_paths: {} };
    row.reports += 1;
    const body = JSON.parse(readFileSync(f, "utf8"));
    const ap = body.active?.path;
    if (ap) {
      const sig = `${ap} start=${body.active.start ?? ""} stop=${body.active.stop ?? ""}`;
      row.active_paths[sig] = (row.active_paths[sig] || 0) + 1;
    }
    models.set(key, row);
  }
}

const rows = [...models.values()].sort((a, b) => (b.reports || 0) - (a.reports || 0));
const totals = {
  models: rows.length,
  reports: rows.reduce((s, r) => s + r.reports, 0),
  with_active: rows.filter((r) => r.has_active || Object.keys(r.active_paths).length)
    .length,
  with_preferred: rows.filter((r) => r.has_preferred).length,
};

if (asJson) {
  console.log(JSON.stringify({ totals, models: rows }, null, 2));
} else {
  console.log(
    `models=${totals.models} reports=${totals.reports} with_active=${totals.with_active} with_preferred=${totals.with_preferred}`,
  );
  for (const r of rows) {
    const active = Object.entries(r.active_paths)
      .map(([sig, n]) => `${sig} (x${n})`)
      .join("; ");
    console.log(
      `- ${r.brand ?? "?"}/${r.device ?? "?"}/${r.model ?? "?"} reports=${r.reports} meta_samples=${r.sample_count} last_seen=${r.last_seen || "-"} preferred=${r.has_preferred ? "yes" : "no"} active=${active || (r.has_active ? "meta" : "-")}`,
    );
  }
}
