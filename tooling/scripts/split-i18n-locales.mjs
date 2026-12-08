#!/usr/bin/env node
/**
 * One-shot / maintenance: split flat i18n/locales/{locale}.json into
 * i18n/locales/{locale}/*.json fragments by key prefix.
 *
 * After editing fragments, run: npm run sync:i18n
 */
import { existsSync, readFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { writeLocaleFragments } from "./i18n-locale-files.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const localesRoot = join(root, "i18n", "locales");

for (const locale of ["zh-CN", "en-US"]) {
  const flatPath = join(localesRoot, `${locale}.json`);
  if (!existsSync(flatPath)) {
    console.error(`missing ${flatPath}`);
    process.exit(1);
  }
  const flat = JSON.parse(readFileSync(flatPath, "utf8"));
  const counts = writeLocaleFragments(localesRoot, locale, flat);
  for (const [name, n] of Object.entries(counts).sort()) {
    console.log(`[split] ${locale}/${name}.json keys=${n}`);
  }
}
console.log(
  "[split] done — edit fragments under i18n/locales/{locale}/ then npm run sync:i18n",
);
