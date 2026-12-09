#!/usr/bin/env node
import { existsSync, readFileSync } from "node:fs";
import { basename, dirname, isAbsolute, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { fnv1aHex32 } from "./i18n-fnv.mjs";
import { readLocaleFragments } from "./i18n-locale-files.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const i18nRoot = resolve(root, "i18n");
const localesRoot = resolve(i18nRoot, "locales");
const catalogPath = resolve(i18nRoot, "catalog.json");
const mirrorRoots = [
  resolve(root, "docs/public/i18n"),
  resolve(root, "module/i18n"),
  resolve(root, "apps/android/src/main/assets/i18n"),
];
const requiredLocales = ["zh-CN", "en-US"];
let failed = 0;

function fail(message) {
  console.error(`[check-i18n] ${message}`);
  failed++;
}

function readJson(path, label) {
  try {
    return JSON.parse(readFileSync(path, "utf8"));
  } catch (error) {
    fail(`${label}: ${error.message}`);
    return null;
  }
}

function localePath(file) {
  if (typeof file !== "string" || !file) return null;
  const path = resolve(i18nRoot, file);
  const rel = relative(i18nRoot, path);
  if (
    isAbsolute(rel) ||
    rel === ".." ||
    rel.startsWith(`..\\`) ||
    rel.startsWith("../")
  ) {
    return null;
  }
  return path;
}

if (!existsSync(catalogPath)) {
  fail("missing i18n/catalog.json");
}

const catalog = existsSync(catalogPath) ? readJson(catalogPath, "catalog.json") : null;
const messagesByLocale = new Map();

if (catalog) {
  if (catalog.schema_version !== 1) fail("catalog.schema_version must be 1");
  if (!Number.isInteger(catalog.version) || catalog.version < 1)
    fail("catalog.version must be a positive integer");
  if (
    typeof catalog.updated_at !== "string" ||
    !catalog.updated_at ||
    Number.isNaN(Date.parse(catalog.updated_at))
  )
    fail("catalog.updated_at must be a date-time string");
  if (typeof catalog.fallback_locale !== "string" || !catalog.fallback_locale)
    fail("catalog.fallback_locale must be non-empty");
  if (
    !catalog.locales ||
    typeof catalog.locales !== "object" ||
    Array.isArray(catalog.locales)
  ) {
    fail("catalog.locales must be an object");
  } else {
    if (!catalog.locales[catalog.fallback_locale])
      fail("catalog.fallback_locale must name a catalog locale");

    for (const locale of requiredLocales) {
      if (!catalog.locales[locale]) fail(`catalog is missing locale ${locale}`);
    }

    for (const [locale, entry] of Object.entries(catalog.locales)) {
      if (!entry || typeof entry !== "object" || Array.isArray(entry)) {
        fail(`catalog locale ${locale} must be an object`);
        continue;
      }
      if (!Number.isInteger(entry.revision) || entry.revision < 1)
        fail(`${locale}.revision must be a positive integer`);
      if (!/^[0-9a-f]{8}$/.test(entry.content_fnv || ""))
        fail(`${locale}.content_fnv must be 8 lowercase hex characters`);

      const path = localePath(entry.file);
      if (!path) {
        fail(`${locale}.file must stay within i18n/`);
        continue;
      }
      if (!existsSync(path)) {
        fail(`${locale}.file does not exist: ${entry.file}`);
        continue;
      }

      const bytes = readFileSync(path);
      const actualHash = fnv1aHex32(bytes);
      if (actualHash !== entry.content_fnv) {
        fail(
          `${locale}.content_fnv mismatch: catalog=${entry.content_fnv} actual=${actualHash}`,
        );
      }

      const messages = readJson(path, entry.file);
      if (!messages) continue;
      if (
        typeof messages !== "object" ||
        messages === null ||
        Array.isArray(messages) ||
        Object.keys(messages).length === 0
      ) {
        fail(`${entry.file} must be a non-empty flat object`);
        continue;
      }
      for (const [key, value] of Object.entries(messages)) {
        if (!key) fail(`${entry.file} contains an empty key`);
        if (typeof value !== "string") fail(`${entry.file}:${key} must be a string`);
        else if (!value.trim()) fail(`${entry.file}:${key} must not be empty`);
      }
      messagesByLocale.set(locale, messages);
    }
  }
}

const zh = messagesByLocale.get("zh-CN");
const en = messagesByLocale.get("en-US");
if (zh && en) {
  for (const key of Object.keys(zh)) {
    if (!Object.hasOwn(en, key)) fail(`en-US is missing zh-CN key: ${key}`);
  }
  for (const key of Object.keys(en)) {
    if (!Object.hasOwn(zh, key)) fail(`zh-CN is missing en-US key: ${key}`);
  }
}

// Fragment dirs (when present) must match flat locale files.
if (catalog?.locales && typeof catalog.locales === "object") {
  for (const locale of Object.keys(catalog.locales)) {
    const fragments = readLocaleFragments(localesRoot, locale);
    if (!fragments) continue;
    const flat = messagesByLocale.get(locale);
    if (!flat) continue;
    const fragKeys = Object.keys(fragments);
    const flatKeys = Object.keys(flat);
    if (fragKeys.length !== flatKeys.length) {
      fail(
        `${locale}: fragment key count ${fragKeys.length} != flat ${flatKeys.length} — run npm run sync:i18n`,
      );
      continue;
    }
    for (const key of flatKeys) {
      if (!Object.hasOwn(fragments, key)) {
        fail(`${locale}: flat key missing from fragments: ${key}`);
      } else if (fragments[key] !== flat[key]) {
        fail(`${locale}: fragment drift for ${key} — run npm run sync:i18n`);
      }
    }
  }
}

// Published mirrors must match root i18n/ (docs/public + module + Android assets).
if (catalog && catalog.locales && typeof catalog.locales === "object") {
  for (const mirrorRoot of mirrorRoots) {
    const mirrorCatalogPath = resolve(mirrorRoot, "catalog.json");
    if (!existsSync(mirrorCatalogPath)) {
      fail(`missing published catalog: ${relative(root, mirrorCatalogPath)}`);
      continue;
    }
    const mirrorCatalog = readJson(mirrorCatalogPath, relative(root, mirrorCatalogPath));
    if (!mirrorCatalog?.locales) continue;

    for (const [locale, entry] of Object.entries(catalog.locales)) {
      const sourcePath = localePath(entry.file);
      if (!sourcePath || !existsSync(sourcePath)) continue;
      const publishedName = basename(String(entry.file || `${locale}.json`));
      const mirrorLocalePath = resolve(mirrorRoot, publishedName);
      if (!existsSync(mirrorLocalePath)) {
        fail(`missing published locale: ${relative(root, mirrorLocalePath)}`);
        continue;
      }
      const sourceBytes = readFileSync(sourcePath);
      const mirrorBytes = readFileSync(mirrorLocalePath);
      if (!sourceBytes.equals(mirrorBytes)) {
        fail(`stale mirror ${relative(root, mirrorLocalePath)} — run npm run sync:i18n`);
      }
      const mirrorEntry = mirrorCatalog.locales[locale];
      if (!mirrorEntry || typeof mirrorEntry !== "object") {
        fail(`${relative(root, mirrorCatalogPath)} missing locale ${locale}`);
        continue;
      }
      if (mirrorEntry.content_fnv !== entry.content_fnv) {
        fail(
          `${relative(root, mirrorCatalogPath)} ${locale}.content_fnv drift — run npm run sync:i18n`,
        );
      }
      if (basename(String(mirrorEntry.file || "")) !== publishedName) {
        fail(
          `${relative(root, mirrorCatalogPath)} ${locale}.file should be ${publishedName}`,
        );
      }
    }
  }
}

if (failed) {
  console.error(`[check-i18n] failed (${failed})`);
  process.exit(1);
}

console.log(
  `[check-i18n] ok locales=${messagesByLocale.size} keys=${Object.keys(zh || {}).length} mirrors=${mirrorRoots.length}`,
);
