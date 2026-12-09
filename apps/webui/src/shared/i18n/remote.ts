import { exec, hasBridge } from "@/shared/api/ksu";
import {
  I18N_API_URLS,
  I18N_CATALOG_URL,
  i18nLocaleDocumentUrls,
} from "@/shared/config/links";
import { PATHS } from "@/shared/config/paths";
import scopeConfig from "@i18n/scopes.json";
import type { UiLocale } from "./locale";

const CATALOG_CACHE_KEY = "qsc_i18n_catalog";
const META_CACHE_KEY = "qsc_i18n_meta";
const LOCALE_CACHE_PREFIX = "qsc_i18n_locale_";
const REFRESH_INTERVAL_MS = 24 * 60 * 60 * 1000;
/** 单次 HTTP 超时；总预算另限，避免多 URL 串行拖很久 */
const HTTP_TIMEOUT_MS = 8_000;
const SHELL_TIMEOUT_MS = 10_000;
/** 整次远程刷新总预算（含 Worker→Pages→raw→jsDelivr 回退） */
const FETCH_BUDGET_MS = 18_000;

export type FlatMessages = Record<string, string>;

/** shared + module key heads（与 i18n/scopes.json、LocaleRepository.kt 一致）；模块 shell 只读这部分 */
const MODULE_KEY_HEADS: ReadonlySet<string> = new Set(
  scopeConfig.scopes.module.flatMap(
    (fragment) => (scopeConfig.fragments as Record<string, string[]>)[fragment] ?? [],
  ),
);

function moduleScopeMessages(messages: FlatMessages): FlatMessages {
  return Object.fromEntries(
    Object.entries(messages).filter(([key]) =>
      MODULE_KEY_HEADS.has(key.split(".")[0] ?? ""),
    ),
  );
}

interface CatalogLocale {
  revision?: number;
  content_fnv?: string | null;
  file?: string;
}

interface I18nCatalog {
  schema_version?: number;
  version?: number;
  updated_at?: string | null;
  fallback_locale?: string | null;
  locales: Partial<Record<UiLocale, CatalogLocale>>;
}

export interface I18nCacheMeta {
  fetched_at?: string;
  locale?: UiLocale;
  catalog_url?: string;
  locale_url?: string;
}

export interface RemoteI18nResult {
  locale: UiLocale;
  messages: FlatMessages;
  catalog: I18nCatalog;
  catalogUrl: string;
  localeUrl: string;
}

function readLocalStorage(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

function writeLocalStorage(key: string, value: string): void {
  try {
    localStorage.setItem(key, value);
  } catch {
    /* cache writes are best effort */
  }
}

function parseCatalog(value: unknown): I18nCatalog | null {
  if (!value || typeof value !== "object") return null;
  const source = value as Record<string, unknown>;
  if (!source.locales || typeof source.locales !== "object") return null;
  return source as unknown as I18nCatalog;
}

function parseMessages(value: unknown): FlatMessages | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const source = value as Record<string, unknown>;
  const candidate =
    source.messages && typeof source.messages === "object"
      ? (source.messages as Record<string, unknown>)
      : source;
  const messages: FlatMessages = {};
  for (const [key, message] of Object.entries(candidate)) {
    if (typeof message !== "string") return null;
    messages[key] = message;
  }
  return Object.keys(messages).length ? messages : null;
}

function remainingBudget(deadline: number): number {
  return Math.max(0, deadline - Date.now());
}

async function fetchTextViaHttp(url: string, deadline: number): Promise<string | null> {
  const budget = remainingBudget(deadline);
  if (budget < 200) return null;
  try {
    const controller = new AbortController();
    const timer = window.setTimeout(
      () => controller.abort(),
      Math.min(HTTP_TIMEOUT_MS, budget),
    );
    const response = await fetch(url, {
      method: "GET",
      cache: "no-store",
      signal: controller.signal,
      headers: { accept: "application/json" },
    });
    window.clearTimeout(timer);
    if (!response.ok) return null;
    return await response.text();
  } catch {
    return null;
  }
}

async function fetchTextViaShell(url: string, deadline: number): Promise<string | null> {
  if (!hasBridge()) return null;
  const budget = remainingBudget(deadline);
  if (budget < 200) return null;
  const result = await exec(
    `(curl -fsSL --max-time 8 '${url}' 2>/dev/null || wget -qO- -T 8 '${url}' 2>/dev/null)`,
    Math.min(SHELL_TIMEOUT_MS, budget),
    "low",
  );
  const text = result.stdout.trim();
  return result.errno === 0 && text ? text : null;
}

async function fetchJson(url: string, deadline: number): Promise<unknown | null> {
  const text =
    (await fetchTextViaHttp(url, deadline)) ?? (await fetchTextViaShell(url, deadline));
  if (!text) return null;
  try {
    return JSON.parse(text) as unknown;
  } catch {
    return null;
  }
}

async function fetchCatalog(deadline: number): Promise<{
  catalog: I18nCatalog;
  url: string;
}> {
  const urls = [...I18N_API_URLS.map((base) => `${base}/catalog`), I18N_CATALOG_URL];
  for (const url of urls) {
    if (remainingBudget(deadline) < 200) break;
    const catalog = parseCatalog(await fetchJson(url, deadline));
    if (catalog) return { catalog, url };
  }
  throw new Error("i18n_catalog_fetch_failed");
}

function localeFile(catalog: I18nCatalog, locale: UiLocale): string {
  const configured = catalog.locales[locale]?.file;
  const file = String(configured || `${locale}.json`)
    .replace(/\\/g, "/")
    .split("/")
    .pop();
  return file && /^[A-Za-z0-9._-]+\.json$/.test(file) ? file : `${locale}.json`;
}

async function fetchLocale(
  catalog: I18nCatalog,
  locale: UiLocale,
  deadline: number,
): Promise<{ messages: FlatMessages; url: string }> {
  const urls = [
    ...I18N_API_URLS.map((base) => `${base}/${locale}`),
    ...i18nLocaleDocumentUrls(localeFile(catalog, locale)),
  ];
  for (const url of urls) {
    if (remainingBudget(deadline) < 200) break;
    const value = await fetchJson(url, deadline);
    const messages = parseMessages(value);
    if (messages) return { messages, url };
  }
  throw new Error("i18n_locale_fetch_failed");
}

function encodeBase64(value: string): string {
  const bytes = new TextEncoder().encode(value);
  let binary = "";
  bytes.forEach((byte) => {
    binary += String.fromCharCode(byte);
  });
  return btoa(binary);
}

async function writeDeviceCache(
  catalog: I18nCatalog,
  locale: UiLocale,
  messages: FlatMessages,
): Promise<void> {
  if (!hasBridge()) return;
  const dir = `${PATHS.DATADIR}/i18n`;
  const catalogBase64 = encodeBase64(`${JSON.stringify(catalog, null, 2)}\n`);
  // 设备侧只写模块需要的键（shell qsc_t 读取），完整包仍保存在 localStorage 供 WebUI 使用
  const localeBase64 = encodeBase64(
    `${JSON.stringify(moduleScopeMessages(messages), null, 2)}\n`,
  );
  await exec(
    `mkdir -p '${dir}' 2>/dev/null; ` +
      `echo '${catalogBase64}' | base64 -d > '${dir}/catalog.json' 2>/dev/null && ` +
      `echo '${localeBase64}' | base64 -d > '${dir}/${locale}.json' 2>/dev/null`,
    12_000,
    "low",
  );
}

export function readCachedLocaleMessages(locale: UiLocale): FlatMessages {
  const raw = readLocalStorage(`${LOCALE_CACHE_PREFIX}${locale}`);
  if (!raw) return {};
  try {
    return parseMessages(JSON.parse(raw) as unknown) ?? {};
  } catch {
    return {};
  }
}

export function readI18nCacheMeta(): I18nCacheMeta {
  const raw = readLocalStorage(META_CACHE_KEY);
  if (!raw) return {};
  try {
    return JSON.parse(raw) as I18nCacheMeta;
  } catch {
    return {};
  }
}

export function shouldSoftRefreshI18n(now = Date.now()): boolean {
  const fetchedAt = Date.parse(readI18nCacheMeta().fetched_at || "");
  return !Number.isFinite(fetchedAt) || now - fetchedAt >= REFRESH_INTERVAL_MS;
}

export async function fetchAndCacheRemoteI18n(
  locale: UiLocale,
  options?: { budgetMs?: number },
): Promise<RemoteI18nResult> {
  const deadline = Date.now() + (options?.budgetMs ?? FETCH_BUDGET_MS);
  const { catalog, url: catalogUrl } = await fetchCatalog(deadline);
  const { messages, url: localeUrl } = await fetchLocale(catalog, locale, deadline);
  const meta: I18nCacheMeta = {
    fetched_at: new Date().toISOString(),
    locale,
    catalog_url: catalogUrl,
    locale_url: localeUrl,
  };
  writeLocalStorage(CATALOG_CACHE_KEY, JSON.stringify(catalog));
  writeLocalStorage(`${LOCALE_CACHE_PREFIX}${locale}`, JSON.stringify(messages));
  writeLocalStorage(META_CACHE_KEY, JSON.stringify(meta));
  // 设备落盘失败不影响 UI；给剩余预算，超时则跳过
  if (remainingBudget(deadline) >= 500) {
    await writeDeviceCache(catalog, locale, messages).catch(() => undefined);
  }
  return { locale, messages, catalog, catalogUrl, localeUrl };
}
