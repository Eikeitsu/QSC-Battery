#!/usr/bin/env node
/**
 * Markdown 格式化入口，兼容 Nuxt Content / Docus 的 MDC 组件语法。
 *
 * Prettier 不认识 MDC 组件块（`::u-page-hero`、`::warning`、`:::u-button` 等），
 * 会把闭合标记合并进前一行文本，导致页面解析错乱。本脚本把文件切成两类段落：
 * - MDC 组件块：原样保留，不做任何改写；
 * - 普通 Markdown 段：交给 Prettier（markdown 解析器）格式化。
 *
 * 用法：
 *   node tooling/scripts/format-md.mjs [--check] [files...]
 * 不传文件时处理 docs/content 下全部 .md；传文件时（lint-staged）处理这些文件。
 */
import { readdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { format, resolveConfig } from "prettier";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");

// 容器开始：`::name` / `:::name`；闭合：`::` / `:::`；单行组件：`:name{...}`
const MDC_OPEN = /^:{2,}[A-Za-z][\w-]*/;
const MDC_CLOSE = /^:{2,}\s*$/;
const MDC_INLINE = /^:[A-Za-z][\w-]*(\{.*\})?\s*$/;
const FENCE = /^\s*(```|~~~)/;

function splitSegments(text) {
  const segments = [];
  let md = [];
  let mdc = null;
  let depth = 0;
  let inFence = false;

  const flushMd = () => {
    if (md.length > 0) segments.push({ type: "md", lines: md });
    md = [];
  };

  for (const line of text.split("\n")) {
    if (mdc === null) {
      if (FENCE.test(line)) {
        inFence = !inFence;
        md.push(line);
        continue;
      }
      if (!inFence && (MDC_OPEN.test(line) || MDC_INLINE.test(line))) {
        flushMd();
        mdc = [line];
        depth = MDC_OPEN.test(line) ? 1 : 0;
        if (depth === 0) {
          segments.push({ type: "mdc", lines: mdc });
          mdc = null;
        }
        continue;
      }
      md.push(line);
      continue;
    }

    mdc.push(line);
    if (MDC_OPEN.test(line)) depth += 1;
    else if (MDC_CLOSE.test(line)) depth -= 1;
    if (depth <= 0) {
      segments.push({ type: "mdc", lines: mdc });
      mdc = null;
    }
  }

  if (mdc !== null) segments.push({ type: "mdc", lines: mdc });
  flushMd();
  return segments;
}

async function formatDocument(text, config) {
  const parts = [];
  for (const segment of splitSegments(text)) {
    const body = segment.lines.join("\n");
    if (segment.type === "mdc") {
      parts.push(body);
      continue;
    }
    if (body.trim() === "") continue;
    const formatted = await format(body, { ...config, parser: "markdown" });
    parts.push(formatted.replace(/\n+$/, ""));
  }
  return `${parts.join("\n\n")}\n`;
}

function walkMarkdown(dir) {
  const files = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) files.push(...walkMarkdown(path));
    else if (entry.name.endsWith(".md")) files.push(path);
  }
  return files;
}

async function main() {
  const args = process.argv.slice(2);
  const check = args.includes("--check");
  const inputs = args.filter((arg) => !arg.startsWith("--"));
  const files =
    inputs.length > 0
      ? inputs.map((file) => resolve(root, file))
      : walkMarkdown(join(root, "docs/content"));

  let dirty = 0;
  for (const file of files) {
    const source = readFileSync(file, "utf8").replace(/\r\n/g, "\n");
    const config = (await resolveConfig(file)) ?? {};
    const output = await formatDocument(source, config);
    if (output === source) continue;

    const rel = relative(root, file).replaceAll("\\", "/");
    if (check) {
      console.error(`未格式化: ${rel}`);
      dirty += 1;
    } else {
      writeFileSync(file, output, "utf8");
      console.log(`已格式化: ${rel}`);
    }
  }

  if (check && dirty > 0) {
    console.error(`共 ${dirty} 个文件需要格式化，运行 npm run format 修复。`);
    process.exit(1);
  }
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
