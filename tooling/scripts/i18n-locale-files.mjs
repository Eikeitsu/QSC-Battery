/**
 * Shared helpers: merge/split flat locale JSON ↔ per-prefix fragments.
 *
 * Edit source: i18n/locales/{locale}/*.json
 * Generated:   i18n/locales/{locale}.json  (flat; catalog + publish target)
 */
import {
  existsSync,
  mkdirSync,
  readdirSync,
  readFileSync,
  unlinkSync,
  writeFileSync,
} from "node:fs";
import { join } from "node:path";

const MODULE_PREFIXES = new Set([
  "action",
  "install",
  "hot_update",
  "status",
  "notify",
  "log",
  "common",
  "low_batt",
]);

/** @param {string} key */
export function fragmentName(key) {
  const head = String(key).split(".")[0] || "misc";
  if (head === "webui") return "webui";
  if (head === "android") return "android";
  if (head === "app") return "shared";
  if (MODULE_PREFIXES.has(head)) return "module";
  return "misc";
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
 * Write sorted flat locale JSON; returns UTF-8 text with trailing newline.
 * @param {string} flatPath
 * @param {Record<string, string>} messages
 */
export function writeFlatLocale(flatPath, messages) {
  const sorted = sortMessages(messages);
  const text = `${JSON.stringify(sorted, null, 2)}\n`;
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
    writeFileSync(
      join(dir, `${name}.json`),
      `${JSON.stringify(sortMessages(messages), null, 2)}\n`,
      "utf8",
    );
  }
  return Object.fromEntries(
    Object.entries(buckets).map(([name, messages]) => [
      name,
      Object.keys(messages).length,
    ]),
  );
}
