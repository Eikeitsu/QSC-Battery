/**
 * Shared helpers: merge/split flat locale JSON ↔ per-prefix fragments, and
 * per-end scope selection.
 *
 * Edit source: i18n/locales/{locale}/*.json
 * Generated:   i18n/locales/{locale}.json  (flat; catalog + full remote pack)
 * Scope map:   i18n/scopes.json            (key head → fragment, scope → fragments)
 */
import {
  existsSync,
  mkdirSync,
  readdirSync,
  readFileSync,
  unlinkSync,
  writeFileSync,
} from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const i18nRoot = resolve(dirname(fileURLToPath(import.meta.url)), "../../i18n");

/** @type {{ fragments: Record<string, string[]>, scopes: Record<string, string[]> }} */
export const scopeConfig = JSON.parse(
  readFileSync(join(i18nRoot, "scopes.json"), "utf8"),
);

/** Key head (first dot segment) → fragment name. */
const headToFragment = new Map();
for (const [fragment, heads] of Object.entries(scopeConfig.fragments)) {
  for (const head of heads) headToFragment.set(head, fragment);
}

/** Scope names that ship as per-end packs (webui / android / module). */
export const SCOPE_NAMES = Object.keys(scopeConfig.scopes);

/**
 * Key head list for a scope (shared + own fragments), e.g. `module` → ["app", "action", …].
 * @param {string} scope
 * @returns {string[]}
 */
export function scopeHeads(scope) {
  const fragments = scopeConfig.scopes[scope];
  if (!fragments) throw new Error(`unknown i18n scope: ${scope}`);
  return fragments.flatMap((fragment) => scopeConfig.fragments[fragment] ?? []);
}

/** @param {string} key */
export function fragmentName(key) {
  const head = String(key).split(".")[0] || "misc";
  return headToFragment.get(head) ?? "misc";
}

/**
 * Keep only keys that belong to a scope.
 * @param {Record<string, string>} messages
 * @param {string} scope
 * @returns {Record<string, string>}
 */
export function pickScope(messages, scope) {
  const heads = new Set(scopeHeads(scope));
  return sortMessages(
    Object.fromEntries(
      Object.entries(messages).filter(([key]) => heads.has(String(key).split(".")[0])),
    ),
  );
}

/** @param {Record<string, string>} messages */
export function sortMessages(messages) {
  return Object.fromEntries(
    Object.keys(messages)
      .sort()
      .map((k) => [k, messages[k]]),
  );
}

/**
 * @param {string} localesRoot
 * @param {string} locale
 * @returns {Record<string, string> | null} null if fragment dir missing
 */
export function readLocaleFragments(localesRoot, locale) {
  const dir = join(localesRoot, locale);
  if (!existsSync(dir)) return null;
  const merged = {};
  for (const name of readdirSync(dir).sort()) {
    if (!name.endsWith(".json")) continue;
    const path = join(dir, name);
    const part = JSON.parse(readFileSync(path, "utf8"));
    if (!part || typeof part !== "object" || Array.isArray(part)) {
      throw new Error(`invalid fragment ${locale}/${name}`);
    }
    for (const [key, value] of Object.entries(part)) {
      if (Object.hasOwn(merged, key)) {
        throw new Error(`duplicate key ${key} while merging ${locale}/${name}`);
      }
      merged[key] = value;
    }
  }
  return sortMessages(merged);
}

/**
 * Serialize a flat locale map exactly as written to disk (sorted, 2-space JSON, trailing newline).
 * @param {Record<string, string>} messages
 */
export function serializeMessages(messages) {
  return `${JSON.stringify(sortMessages(messages), null, 2)}\n`;
}

/**
 * Write sorted flat locale JSON; returns UTF-8 text with trailing newline.
 * @param {string} flatPath
 * @param {Record<string, string>} messages
 */
export function writeFlatLocale(flatPath, messages) {
  const text = serializeMessages(messages);
  writeFileSync(flatPath, text, "utf8");
  return text;
}

/**
 * Split one flat map into fragment files under locales/{locale}/.
 * @param {string} localesRoot
 * @param {string} locale
 * @param {Record<string, string>} flat
 */
export function writeLocaleFragments(localesRoot, locale, flat) {
  /** @type {Record<string, Record<string, string>>} */
  const buckets = {};
  for (const [key, value] of Object.entries(flat)) {
    const name = fragmentName(key);
    buckets[name] ??= {};
    buckets[name][key] = value;
  }
  const dir = join(localesRoot, locale);
  mkdirSync(dir, { recursive: true });
  const keep = new Set(Object.keys(buckets).map((n) => `${n}.json`));
  for (const name of readdirSync(dir)) {
    if (name.endsWith(".json") && !keep.has(name)) {
      unlinkSync(join(dir, name));
    }
  }
  for (const [name, messages] of Object.entries(buckets)) {
    writeFileSync(join(dir, `${name}.json`), serializeMessages(messages), "utf8");
  }
  return Object.fromEntries(
    Object.entries(buckets).map(([name, messages]) => [
      name,
      Object.keys(messages).length,
    ]),
  );
}
