#!/usr/bin/env node
/**
 * Build and publish i18n packs.
 *
 * - Full merged pack (+ catalog.json, content_fnv) → docs/public/i18n (remote source, Worker KV).
 * - Per-end scoped packs → i18n/scoped/{scope}/{locale}.json (generated, gitignored):
 *     webui   = shared + webui   (imported by apps/webui via @i18n/scoped/webui/*)
 *     android = shared + android (copied to Android assets)
 *     module  = shared + module  (copied to module/i18n, shell qsc_t)
 */
import {
  copyFileSync,
  existsSync,
  mkdirSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { basename, dirname, isAbsolute, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { fnv1aHex32 } from "./i18n-fnv.mjs";
import {
  fragmentName,
  pickScope,
  readLocaleFragments,
  SCOPE_NAMES,
  serializeMessages,
  writeFlatLocale,
} from "./i18n-locale-files.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const i18nRoot = resolve(root, "i18n");
const localesRoot = resolve(i18nRoot, "locales");
const scopedRoot = resolve(i18nRoot, "scoped");
const catalogPath = resolve(i18nRoot, "catalog.json");
const fullPublishRoot = resolve(root, "docs/public/i18n");
/** Scoped packs copied as-is into a shipped end (scope → destination). */
const scopeMirrors = {
  module: resolve(root, "module/i18n"),
  android: resolve(root, "apps/android/src/main/assets/i18n"),
};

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

  const flat = JSON.parse(readFileSync(source, "utf8"));
  const orphans = Object.keys(flat).filter((key) => fragmentName(key) === "misc");
  if (orphans.length) {
    throw new Error(
      `${locale} has keys outside every scope (add their head to i18n/scopes.json): ${orphans.slice(0, 5).join(", ")}`,
    );
  }

  entry.content_fnv = fnv1aHex32(readFileSync(source));
  publishedCatalog.locales[locale].content_fnv = entry.content_fnv;
  publishedCatalog.locales[locale].file = publishedName;

  mkdirSync(fullPublishRoot, { recursive: true });
  copyFileSync(source, resolve(fullPublishRoot, publishedName));

  for (const scope of SCOPE_NAMES) {
    const scoped = pickScope(flat, scope);
    if (!Object.keys(scoped).length) {
      throw new Error(`${locale} scope ${scope} is empty`);
    }
    const scopedDir = resolve(scopedRoot, scope);
    mkdirSync(scopedDir, { recursive: true });
    writeFileSync(resolve(scopedDir, publishedName), serializeMessages(scoped), "utf8");
    const mirror = scopeMirrors[scope];
    if (mirror) {
      mkdirSync(mirror, { recursive: true });
      copyFileSync(resolve(scopedDir, publishedName), resolve(mirror, publishedName));
    }
  }
}

catalog.updated_at = new Date().toISOString();
publishedCatalog.updated_at = catalog.updated_at;
writeFileSync(catalogPath, `${JSON.stringify(catalog, null, 2)}\n`, "utf8");

mkdirSync(fullPublishRoot, { recursive: true });
writeFileSync(
  resolve(fullPublishRoot, "catalog.json"),
  `${JSON.stringify(publishedCatalog, null, 2)}\n`,
  "utf8",
);

// Scoped mirrors ship only locale packs; drop catalog.json left by older layouts.
for (const mirror of Object.values(scopeMirrors)) {
  rmSync(resolve(mirror, "catalog.json"), { force: true });
}

console.log(
  `[sync-i18n-public] synced ${Object.keys(catalog.locales).length} locales: full → docs/public/i18n; scoped → ${SCOPE_NAMES.join(", ")}`,
);
