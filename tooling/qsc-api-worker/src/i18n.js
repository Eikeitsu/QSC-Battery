import { UA } from "./util.js";
import { bad, json } from "./http.js";

export const I18N_CATALOG_URLS = [
  "https://eikeitsu.github.io/QSC-Battery/i18n/catalog.json",
  "https://raw.githubusercontent.com/Eikeitsu/QSC-Battery/main/docs/public/i18n/catalog.json",
];

const I18N_LOCALE_BASE_URLS = [
  "https://eikeitsu.github.io/QSC-Battery/i18n",
  "https://raw.githubusercontent.com/Eikeitsu/QSC-Battery/main/docs/public/i18n",
];
const LOCALE_ID_RE = /^[A-Za-z]{2}(-[A-Za-z0-9]+)?$/;

function normalizeLocaleId(value) {
  const locale = String(value || "").trim();
  return LOCALE_ID_RE.test(locale) ? locale : "";
}

function isObject(value) {
  return Boolean(value) && typeof value === "object" && !Array.isArray(value);
}

function normalizeCatalog(value) {
  if (!isObject(value) || !isObject(value.locales)) return null;
  return value;
}

function normalizeMessages(value) {
  const source = isObject(value) && isObject(value.messages) ? value.messages : value;
  if (!isObject(source)) return null;
  const messages = {};
  for (const [key, message] of Object.entries(source)) {
    if (typeof message !== "string") return null;
    messages[key] = message;
  }
  return messages;
}

function localeFile(catalog, locale) {
  const configured = catalog.locales?.[locale]?.file;
  const file = typeof configured === "string" ? configured : `${locale}.json`;
  const parts = file.replace(/\\/g, "/").split("/");
  if (!parts.length || parts.some((part) => !part || part === "." || part === "..")) {
    return `${locale}.json`;
  }
  return parts.map((part) => encodeURIComponent(part)).join("/");
}

async function fetchJson(url) {
  const res = await fetch(url, {
    headers: { "user-agent": UA, accept: "application/json" },
  });
  if (!res.ok) return null;
  return res.json();
}

export async function loadI18nCatalog(env) {
  if (env.STORE) {
    try {
      const raw = await env.STORE.get("i18n:catalog");
      if (raw) {
        const catalog = normalizeCatalog(JSON.parse(raw));
        if (catalog) return catalog;
      }
    } catch (_) {
      /* fall through */
    }
  }

  const urls = [];
  if (env.I18N_CATALOG_URL) urls.push(String(env.I18N_CATALOG_URL));
  urls.push(...I18N_CATALOG_URLS);
  for (const url of urls) {
    try {
      const catalog = normalizeCatalog(await fetchJson(url));
      if (catalog) return catalog;
    } catch (_) {
      /* try next */
    }
  }

  return {
    schema_version: 1,
    version: 1,
    updated_at: null,
    fallback_locale: "zh-CN",
    locales: {},
  };
}

export async function loadI18nLocale(env, locale) {
  const normalizedLocale = normalizeLocaleId(locale);
  if (!normalizedLocale) return null;

  const catalog = await loadI18nCatalog(env);
  const metadata = isObject(catalog.locales[normalizedLocale])
    ? catalog.locales[normalizedLocale]
    : {};

  if (env.STORE) {
    try {
      const raw = await env.STORE.get(`i18n:locale:${normalizedLocale}`);
      if (raw) {
        const parsed = JSON.parse(raw);
        const messages = normalizeMessages(parsed);
        if (messages) {
          return {
            locale: normalizedLocale,
            revision: Number(metadata.revision ?? parsed.revision ?? 0),
            content_fnv: metadata.content_fnv ?? parsed.content_fnv ?? null,
            messages,
          };
        }
      }
    } catch (_) {
      /* fall through */
    }
  }

  const file = localeFile(catalog, normalizedLocale);
  for (const baseUrl of I18N_LOCALE_BASE_URLS) {
    try {
      const messages = normalizeMessages(await fetchJson(`${baseUrl}/${file}`));
      if (messages) {
        return {
          locale: normalizedLocale,
          revision: Number(metadata.revision || 0),
          content_fnv: metadata.content_fnv || null,
          messages,
        };
      }
    } catch (_) {
      /* try next */
    }
  }
  return null;
}

export async function handleI18nCatalog(request, env) {
  if (request.method !== "GET") return bad("method not allowed", 405);
  const catalog = await loadI18nCatalog(env);
  const locales = {};
  for (const [locale, entry] of Object.entries(catalog.locales)) {
    if (normalizeLocaleId(locale) !== locale || !isObject(entry)) continue;
    locales[locale] = {
      revision: Number(entry.revision || 0),
      content_fnv: entry.content_fnv || null,
      file: entry.file || `${locale}.json`,
    };
  }
  return json({
    ok: true,
    schema_version: Number(catalog.schema_version || 1),
    version: Number(catalog.version || 1),
    updated_at: catalog.updated_at || null,
    fallback_locale: catalog.fallback_locale || null,
    locales,
  });
}

export async function handleI18nLocale(request, env, locale) {
  if (request.method !== "GET") return bad("method not allowed", 405);
  const normalizedLocale = normalizeLocaleId(locale);
  if (!normalizedLocale) return bad("invalid locale");

  const loaded = await loadI18nLocale(env, normalizedLocale);
  if (!loaded) return bad("i18n locale not found", 404);

  const url = new URL(request.url);
  const requestedRevision = url.searchParams.get("rev");
  if (
    requestedRevision !== null &&
    /^\d+$/.test(requestedRevision) &&
    Number(requestedRevision) === loaded.revision
  ) {
    return json({
      ok: true,
      not_modified: true,
      locale: normalizedLocale,
      revision: loaded.revision,
    });
  }

  return json({
    ok: true,
    schema_version: 1,
    locale: normalizedLocale,
    revision: loaded.revision,
    content_fnv: loaded.content_fnv,
    messages: loaded.messages,
  });
}
