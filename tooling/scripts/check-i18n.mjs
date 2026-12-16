#!/usr/bin/env node
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { basename, dirname, isAbsolute, join, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { fnv1aHex32 } from "./i18n-fnv.mjs";
import {
  pickScope,
  readLocaleFragments,
  SCOPE_NAMES,
  scopeHeads,
  serializeMessages,
} from "./i18n-locale-files.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const i18nRoot = resolve(root, "i18n");
const localesRoot = resolve(i18nRoot, "locales");
const scopedRoot = resolve(i18nRoot, "scoped");
const catalogPath = resolve(i18nRoot, "catalog.json");
const fullMirrorRoot = resolve(root, "docs/public/i18n");
/** Scoped packs that are copied into a shipped end (scope → mirror dir). */
const scopeMirrors = {
  module: resolve(root, "module/i18n"),
  android: resolve(root, "apps/android/src/main/assets/i18n"),
};
/** Source roots whose literal i18n key references must be covered by their own scope. */
const consumers = [
  { scope: "webui", dirs: ["apps/webui/src"], exts: [".ts", ".tsx", ".vue"] },
  { scope: "android", dirs: ["apps/android/src/main/java"], exts: [".kt"] },
  { scope: "module", dirs: ["module"], exts: [".sh"], skip: ["module/i18n"] },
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
const publishedFileByLocale = new Map();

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
      publishedFileByLocale.set(locale, basename(entry.file));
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

// {var} placeholders must match between zh-CN and en-US (both directions).
const PLACEHOLDER = /\{([A-Za-z0-9_]+)\}/g;
function placeholdersOf(text) {
  return new Set([...String(text).matchAll(PLACEHOLDER)].map((match) => match[1]));
}
if (zh && en) {
  for (const key of Object.keys(zh)) {
    if (!Object.hasOwn(en, key)) continue;
    const zhVars = placeholdersOf(zh[key]);
    const enVars = placeholdersOf(en[key]);
    const missingInEn = [...zhVars].filter((name) => !enVars.has(name));
    const missingInZh = [...enVars].filter((name) => !zhVars.has(name));
    if (missingInEn.length || missingInZh.length) {
      fail(
        `placeholder mismatch ${key}: zh-CN={${[...zhVars].join(",")}} en-US={${[...enVars].join(",")}}`,
      );
    }
  }
}

// Leaf keys must not also be parents — WebUI expands flat keys into nested objects for
// vue-i18n, so `foo.bar` + `foo.bar.baz` makes `t('foo.bar')` return the raw key.
for (const locale of requiredLocales) {
  const flat = messagesByLocale.get(locale);
  if (!flat) continue;
  const keys = Object.keys(flat).sort();
  for (let i = 0; i < keys.length; i++) {
    const key = keys[i];
    const prefix = `${key}.`;
    for (let j = i + 1; j < keys.length; j++) {
      const child = keys[j];
      if (!child.startsWith(prefix)) break;
      fail(
        `${locale}: nest conflict — leaf "${key}" has child "${child}" (rename the leaf, e.g. ${key}_label)`,
      );
      break;
    }
  }
}

// Scoped packs (i18n/scoped) and shipped mirrors must equal the scope of the source.
if (catalog?.locales && typeof catalog.locales === "object") {
  for (const locale of messagesByLocale.keys()) {
    const flat = messagesByLocale.get(locale);
    const publishedName = publishedFileByLocale.get(locale);
    for (const scope of SCOPE_NAMES) {
      const expected = serializeMessages(pickScope(flat, scope));
      const scopedPath = resolve(scopedRoot, scope, publishedName);
      if (!existsSync(scopedPath)) {
        fail(`missing scoped pack ${relative(root, scopedPath)} — run npm run sync:i18n`);
        continue;
      }
      if (readFileSync(scopedPath, "utf8") !== expected) {
        fail(`stale scoped pack ${relative(root, scopedPath)} — run npm run sync:i18n`);
      }
      const mirror = scopeMirrors[scope];
      if (!mirror) continue;
      const mirrorPath = resolve(mirror, publishedName);
      if (!existsSync(mirrorPath)) {
        fail(
          `missing ${scope} pack: ${relative(root, mirrorPath)} — run npm run sync:i18n`,
        );
        continue;
      }
      if (readFileSync(mirrorPath, "utf8") !== expected) {
        fail(`stale ${scope} pack ${relative(root, mirrorPath)} — run npm run sync:i18n`);
      }
    }
    for (const mirror of Object.values(scopeMirrors)) {
      if (existsSync(resolve(mirror, "catalog.json"))) {
        fail(
          `${relative(root, mirror)}/catalog.json must not ship — run npm run sync:i18n`,
        );
      }
    }
  }
}

// Full remote pack: docs/public/i18n must carry catalog + byte-identical locale files.
if (catalog && catalog.locales && typeof catalog.locales === "object") {
  const mirrorCatalogPath = resolve(fullMirrorRoot, "catalog.json");
  if (!existsSync(mirrorCatalogPath)) {
    fail(`missing published catalog: ${relative(root, mirrorCatalogPath)}`);
  } else {
    const mirrorCatalog = readJson(mirrorCatalogPath, relative(root, mirrorCatalogPath));
    if (mirrorCatalog?.locales) {
      for (const [locale, entry] of Object.entries(catalog.locales)) {
        const sourcePath = localePath(entry.file);
        if (!sourcePath || !existsSync(sourcePath)) continue;
        const publishedName = basename(String(entry.file || `${locale}.json`));
        const mirrorLocalePath = resolve(fullMirrorRoot, publishedName);
        if (!existsSync(mirrorLocalePath)) {
          fail(`missing published locale: ${relative(root, mirrorLocalePath)}`);
          continue;
        }
        if (!readFileSync(sourcePath).equals(readFileSync(mirrorLocalePath))) {
          fail(
            `stale mirror ${relative(root, mirrorLocalePath)} — run npm run sync:i18n`,
          );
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
}

// Consumers must only reference keys that their own scope pack contains.
const referenceMessages = zh || en;
if (referenceMessages) {
  const allKeys = Object.keys(referenceMessages);
  // Dotted identifiers; lookbehind allows shell defaults like "${1:-hot_update.reason.failed}".
  const KEY_TOKEN = /(?<![\w.$])((?:[a-z][a-z0-9_]*\.)+[a-z0-9_]*)(?![\w.-])/g;
  // A token directly followed by one of these is spliced into a string: "log.badge_${x}", "webui.common." + x.
  const SPLICE_NEXT = new Set(["$", '"', "'", "`"]);

  function walk(dir, exts, skip) {
    const out = [];
    for (const entry of readdirSync(dir, { withFileTypes: true })) {
      if (entry.name === "node_modules" || entry.name.startsWith(".")) continue;
      const path = join(dir, entry.name);
      if (skip.includes(relative(root, path).replace(/\\/g, "/"))) continue;
      if (entry.isDirectory()) out.push(...walk(path, exts, skip));
      else if (exts.some((ext) => entry.name.endsWith(ext))) out.push(path);
    }
    return out;
  }

  for (const consumer of consumers) {
    const inScope = new Set(Object.keys(pickScope(referenceMessages, consumer.scope)));
    const scopeLabel = consumer.scope;
    for (const dir of consumer.dirs) {
      const absolute = resolve(root, dir);
      if (!existsSync(absolute)) {
        fail(`consumer dir missing: ${dir}`);
        continue;
      }
      for (const file of walk(absolute, consumer.exts, consumer.skip ?? [])) {
        const text = readFileSync(file, "utf8");
        /** @type {Set<string>} keys this file needs that the consumer pack lacks */
        const outside = new Set();
        for (const match of text.matchAll(KEY_TOKEN)) {
          const token = match[1];
          if (allKeys.includes(token)) {
            if (!inScope.has(token)) outside.add(token);
            continue;
          }
          // Spliced prefix: every key in that family may be produced, so the whole family must be in scope.
          // Prose such as "... and install." is not followed by a quote or $, so it never matches here.
          if (!SPLICE_NEXT.has(text[match.index + token.length] ?? "")) continue;
          for (const key of allKeys) {
            if (key.startsWith(token) && !inScope.has(key)) outside.add(key);
          }
        }
        if (outside.size) {
          const list = [...outside].sort();
          fail(
            `${relative(root, file)} needs ${list.length} key(s) outside the ${scopeLabel} pack: ${list.slice(0, 6).join(", ")}${list.length > 6 ? " …" : ""}`,
          );
        }
      }
    }
  }
}

// Kotlin mirrors i18n/scopes.json for DATADIR filtering; keep the two in sync.
const localeRepositoryPath = resolve(
  root,
  "apps/android/src/main/java/com/qsc/battery/data/i18n/LocaleRepository.kt",
);
if (existsSync(localeRepositoryPath)) {
  const source = readFileSync(localeRepositoryPath, "utf8");
  const match = source.match(/MODULE_KEY_HEADS\s*=\s*setOf\(([\s\S]*?)\)/);
  if (!match) {
    fail("LocaleRepository.kt must define MODULE_KEY_HEADS = setOf(...)");
  } else {
    const kotlinHeads = [...match[1].matchAll(/"([a-z0-9_]+)"/g)].map((m) => m[1]).sort();
    const expected = [...scopeHeads("module")].sort();
    if (kotlinHeads.join(",") !== expected.join(",")) {
      fail(
        `LocaleRepository.kt MODULE_KEY_HEADS (${kotlinHeads.join(",")}) must equal i18n/scopes.json module scope (${expected.join(",")})`,
      );
    }
  }
}

if (failed) {
  console.error(`[check-i18n] failed (${failed})`);
  process.exit(1);
}

console.log(
  `[check-i18n] ok locales=${messagesByLocale.size} keys=${Object.keys(zh || {}).length} scopes=webui,android,module`,
);
