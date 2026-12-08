#!/usr/bin/env node
/**
 * lint-staged 入口：无论命中几个 i18n 文件，只同步一次镜像并校验。
 * 生成物需一并暂存，否则只改了根目录 i18n 就会漂移。
 */
import { execSync } from "node:child_process";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const opts = { cwd: root, stdio: "inherit" };

execSync("node tooling/scripts/sync-i18n-public.mjs", opts);
execSync("node tooling/scripts/check-i18n.mjs", opts);
execSync(
  "git add i18n/catalog.json i18n/locales docs/public/i18n module/i18n apps/android/src/main/assets/i18n",
  opts,
);
