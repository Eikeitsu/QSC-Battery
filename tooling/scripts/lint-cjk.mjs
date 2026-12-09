#!/usr/bin/env node
/**
 * 中英文 / 数字之间的空格（AutoCorrect，仅空格规则，配置见仓库根 `.autocorrectrc`）。
 *
 * 用法：
 *   node tooling/scripts/lint-cjk.mjs              # 检查全部 *.md
 *   node tooling/scripts/lint-cjk.mjs --fix        # 原地修正
 *   node tooling/scripts/lint-cjk.mjs --fix a.md   # 只处理指定文件（lint-staged 用）
 *
 * 忽略范围与 markdownlint-cli2 保持一致（生成的 docs/public/changelog.md 除外于此）。
 */
import { spawnSync } from "node:child_process";
import { readdirSync, statSync } from "node:fs";
import { join, relative, resolve, sep } from "node:path";
import { fileURLToPath } from "node:url";

const root = fileURLToPath(new URL("../..", import.meta.url));
const IGNORED_DIRS = new Set(["node_modules", ".git", ".build", "archives"]);
const IGNORED_FILES = new Set(["docs/public/changelog.md"]);
const IGNORED_PREFIXES = ["docs/.vitepress/dist/"];

const args = process.argv.slice(2);
const fix = args.includes("--fix");
const explicit = args.filter((a) => !a.startsWith("--"));

function toPosix(p) {
  return p.split(sep).join("/");
}

/** 相对仓库根的 POSIX 路径（兼容 lint-staged 传入的绝对路径） */
function fromRoot(p) {
  return toPosix(relative(root, resolve(p)));
}

function isIgnored(rel) {
  return (
    IGNORED_FILES.has(rel) || IGNORED_PREFIXES.some((prefix) => rel.startsWith(prefix))
  );
}

function walk(dir, out = []) {
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    const st = statSync(p);
    if (st.isDirectory()) {
      if (!IGNORED_DIRS.has(name)) walk(p, out);
    } else if (name.endsWith(".md")) {
      out.push(toPosix(relative(root, p)));
    }
  }
  return out;
}

const candidates = explicit.length ? explicit.map(fromRoot) : walk(root);
const files = candidates.filter((f) => f.endsWith(".md") && !isIgnored(f));

if (!files.length) {
  console.log("[lint:cjk] no markdown files");
  process.exit(0);
}

const r = spawnSync(
  "npx",
  ["--no-install", "autocorrect", fix ? "--fix" : "--lint", ...files],
  { cwd: root, stdio: "inherit", shell: process.platform === "win32" },
);
process.exit(r.status ?? 1);
