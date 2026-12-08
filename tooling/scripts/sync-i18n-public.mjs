#!/usr/bin/env node
import {
  copyFileSync,
  existsSync,
  mkdirSync,
  readFileSync,
  writeFileSync,
} from "node:fs";
import { basename, dirname, isAbsolute, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { fnv1aHex32 } from "./i18n-fnv.mjs";
import { readLocaleFragments, writeFlatLocale } from "./i18n-locale-files.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const i18nRoot = resolve(root, "i18n");
const localesRoot = resolve(i18nRoot, "locales");
const catalogPath = resolve(i18nRoot, "catalog.json");
const publishRoots = [
  resolve(root, "docs/public/i18n"),
  resolve(root, "module/i18n"),
  resolve(root, "apps/android/src/main/assets/i18n"),
];

const catalog = JSON.parse(readFileSync(catalogPath, "utf8"));
if (!catalog.locales || typeof catalog.locales !== "object") {
  throw new Error("i18n/catalog.json has no locales map");
}

// Rebuild flat locale files from fragments when present (source of truth for edits).
for (const locale of Object.keys(catalog.locales)) {
  const fragments = readLocaleFragments(localesRoot, locale);
  if (!fragments) continue;
  if (!Object.keys(fragments).length) {
    throw new Error(`no keys in i18n/locales/${locale}/ fragments`);
  }
  const flatPath = resolve(localesRoot, `${locale}.json`);
  writeFlatLocale(flatPath, fragments);
  console.log(
    `[sync-i18n-public] merged ${locale} fragments → locales/${locale}.json keys=${Object.keys(fragments).length}`,
  );
}

const publishedCatalog = structuredClone(catalog);
const publishedNames = new Set();

for (const [locale, entry] of Object.entries(catalog.locales)) {
  const source = resolve(i18nRoot, entry.file);
  const rel = relative(i18nRoot, source);
  if (
    isAbsolute(rel) ||
    rel === ".." ||
    rel.startsWith(`..\\`) ||
    rel.startsWith("../")
  ) {
    throw new Error(`${locale}.file escapes i18n/: ${entry.file}`);
  }
  if (!existsSync(source)) {
    throw new Error(`${locale}.file does not exist: ${entry.file}`);
  }

  const publishedName = basename(entry.file);
  if (publishedNames.has(publishedName)) {
    throw new Error(`duplicate published locale filename: ${publishedName}`);
  }
  publishedNames.add(publishedName);

  entry.content_fnv = fnv1aHex32(readFileSync(source));
  publishedCatalog.locales[locale].content_fnv = entry.content_fnv;
  publishedCatalog.locales[locale].file = publishedName;

  for (const destinationRoot of publishRoots) {
    mkdirSync(destinationRoot, { recursive: true });
    copyFileSync(source, resolve(destinationRoot, publishedName));
  }
}

catalog.updated_at = new Date().toISOString();
publishedCatalog.updated_at = catalog.updated_at;
writeFileSync(catalogPath, `${JSON.stringify(catalog, null, 2)}\n`, "utf8");

for (const destinationRoot of publishRoots) {
  mkdirSync(destinationRoot, { recursive: true });
  writeFileSync(
    resolve(destinationRoot, "catalog.json"),
    `${JSON.stringify(publishedCatalog, null, 2)}\n`,
    "utf8",
  );
}

console.log(
  `[sync-i18n-public] synced ${Object.keys(catalog.locales).length} locales to docs, module, and Android assets`,
);
