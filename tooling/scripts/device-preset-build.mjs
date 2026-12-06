#!/usr/bin/env node
/**
 * 机型预设生成 / 审核发布（P1）。
 *
 * 1) 生成候选（默认，draft，不下发）：
 *    node tooling/scripts/device-preset-build.mjs
 *    → device-db/presets/candidates.json
 *    从 reports 的 active 节点（本次停充实际生效）按机型聚合。
 *
 * 2) 人工实测确认后升为 reviewed 并写入下发源：
 *    node tooling/scripts/device-preset-build.mjs --promote <candidate_id> --switch-test-ok
 *    → docs/public/device-presets.json（review_status=reviewed）
 *    未带 --switch-test-ok 拒绝执行，避免未经实测的节点被下发。
 *
 * 之后用 tooling/scripts/device-preset-sync-kv.mjs 同步到 KV（P2）。
 */
import { createHash } from "node:crypto";
import {
  existsSync,
  mkdirSync,
  readFileSync,
  readdirSync,
  statSync,
  writeFileSync,
} from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const devicesRoot = join(root, "device-db", "devices");
const candidatesPath = join(root, "device-db", "presets", "candidates.json");
const publishedPath = join(root, "docs", "public", "device-presets.json");

const args = process.argv.slice(2);
const promoteIdx = args.indexOf("--promote");
const promoteId = promoteIdx >= 0 ? args[promoteIdx + 1] : null;
const switchTestOk = args.includes("--switch-test-ok");

function walk(dir, out = []) {
  if (!existsSync(dir)) return out;
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    if (statSync(p).isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

function shortHash(s) {
  return createHash("sha256").update(String(s)).digest("hex").slice(0, 8);
}

function sanitizeId(s) {
  return String(s)
    .replace(/[^A-Za-z0-9._-]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 64);
}

function minMax(values) {
  const vs = values.filter(Boolean).sort();
  return vs.length ? { min: vs[0], max: vs[vs.length - 1] } : null;
}

function buildCandidates() {
  const groups = new Map();
  for (const f of walk(devicesRoot)) {
    const norm = f.replace(/\\/g, "/");
    if (!norm.includes("/reports/") || !norm.endsWith(".json")) continue;
    const body = JSON.parse(readFileSync(f, "utf8"));
    const act = body.active;
    if (!act?.path) continue;
    const model = body.identity?.model;
    if (!model) continue;
    const key = `${model}|${act.path}|${act.start ?? ""}|${act.stop ?? ""}`;
    const g = groups.get(key) || {
      model,
      brand: body.identity?.brand || body.identity?.manufacturer || "",
      device: body.identity?.device || "",
      marketname: body.identity?.marketname || "",
      active: act,
      samples: 0,
      module_versions: [],
      fingerprints: new Set(),
    };
    g.samples += 1;
    g.module_versions.push(body.module_version || "");
    if (body.identity?.fp_short) g.fingerprints.add(body.identity.fp_short);
    groups.set(key, g);
  }

  const candidates = [];
  for (const g of groups.values()) {
    const sig = `${g.active.path}|${g.active.start ?? ""}|${g.active.stop ?? ""}`;
    const id = sanitizeId(`auto.${g.model}.${shortHash(sig)}`);
    const mv = minMax(g.module_versions);
    candidates.push({
      id,
      name: `${g.brand || "?"} ${g.marketname || g.model} 充电节点（自动候选）`,
      matches: [g.model],
      note: `自动生成：${g.samples} 份样本，active=${g.active.path}`,
      revision: 1,
      review_status: "draft",
      ...(mv ? { module_version_min: mv.min, module_version_max: mv.max } : {}),
      sample_count: g.samples,
      profile: {
        preferred_switch: g.active.path,
        preferred_start: String(g.active.start ?? ""),
        preferred_stop: String(g.active.stop ?? ""),
        reassert: "0",
      },
    });
  }
  candidates.sort((a, b) => b.sample_count - a.sample_count || a.id.localeCompare(b.id));
  return candidates;
}

function readJson(p, fallback) {
  return existsSync(p) ? JSON.parse(readFileSync(p, "utf8")) : fallback;
}

function writeJson(p, obj) {
  mkdirSync(dirname(p), { recursive: true });
  writeFileSync(p, `${JSON.stringify(obj, null, 2)}\n`);
}

const deprecateIdx = args.indexOf("--deprecate");
const deprecateId = deprecateIdx >= 0 ? args[deprecateIdx + 1] : null;
const replacedIdx = args.indexOf("--replaced-by");
const replacedBy = replacedIdx >= 0 ? args[replacedIdx + 1] : null;

if (deprecateId) {
  // P4：过时预设标记 deprecated，并指向替代 id（replaced_by）；revision 递增
  const catalog = readJson(publishedPath, { version: 2, updated_at: "", presets: [] });
  const target = catalog.presets.find((p) => p.id === deprecateId);
  if (!target) {
    console.error(`[device-preset-build] 找不到已发布预设 ${deprecateId}`);
    process.exit(1);
  }
  if (
    replacedBy &&
    !catalog.presets.some((p) => p.id === replacedBy && p.review_status === "reviewed")
  ) {
    console.error(
      `[device-preset-build] replaced-by ${replacedBy} 必须是已 reviewed 的预设`,
    );
    process.exit(1);
  }
  target.review_status = "deprecated";
  target.revision = (target.revision || 1) + 1;
  if (replacedBy) target.replaced_by = replacedBy;
  catalog.updated_at = new Date().toISOString().slice(0, 10);
  writeJson(publishedPath, catalog);
  console.log(
    `[device-preset-build] deprecated ${deprecateId}${replacedBy ? ` -> ${replacedBy}` : ""}`,
  );
} else if (promoteId) {
  if (!switchTestOk) {
    console.error("[device-preset-build] 拒绝升级：需人工实测开关后带 --switch-test-ok");
    process.exit(1);
  }
  const candidates = readJson(candidatesPath, { presets: [] }).presets || [];
  const cand = candidates.find((c) => c.id === promoteId);
  if (!cand) {
    console.error(`[device-preset-build] 找不到候选 ${promoteId}，先运行生成步骤`);
    process.exit(1);
  }
  const catalog = readJson(publishedPath, { version: 2, updated_at: "", presets: [] });
  const prev = catalog.presets.find((p) => p.id === promoteId);
  const today = new Date().toISOString().slice(0, 10);
  const reviewed = {
    ...cand,
    name: cand.name.replace("（自动候选）", "（已审核）"),
    review_status: "reviewed",
    switch_test_ok: true,
    revision: prev ? (prev.revision || 1) + 1 : 1,
  };
  catalog.presets = catalog.presets.filter((p) => p.id !== promoteId);
  catalog.presets.push(reviewed);
  catalog.updated_at = today;
  catalog.version = Math.max(2, Number(catalog.version || 1));
  writeJson(publishedPath, catalog);
  console.log(
    `[device-preset-build] promoted ${promoteId} -> docs/public/device-presets.json (reviewed)`,
  );
} else {
  const presets = buildCandidates();
  writeJson(candidatesPath, {
    version: 1,
    generated_at: new Date().toISOString().slice(0, 10),
    note: "draft 候选，不下发；审核后用 --promote 写入 docs/public/device-presets.json",
    presets,
  });
  console.log(
    `[device-preset-build] wrote ${presets.length} candidate(s) -> device-db/presets/candidates.json`,
  );
}
