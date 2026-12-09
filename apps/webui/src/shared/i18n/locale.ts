import { setConf } from "@/shared/api/config";
import { hasBridge } from "@/shared/api/ksu";

export const UI_LOCALE_STORAGE_KEY = "qsc_ui_locale";

export type UiLocale = "zh-CN" | "en-US";
export type UiLocalePreference = "system" | UiLocale;

export function normalizeLocale(value: unknown): UiLocale {
  const locale = String(value || "")
    .trim()
    .replace(/_/g, "-")
    .toLowerCase();
  // 仅中文系统走中文包，其余（含空值）统一回退 en-US
  return locale.startsWith("zh") ? "zh-CN" : "en-US";
}

export function detectBrowserLocale(): UiLocale {
  if (typeof navigator === "undefined") return "en-US";
  const locales = navigator.languages?.length
    ? navigator.languages
    : [navigator.language];
  return normalizeLocale(locales.find(Boolean));
}

export function getStoredUiLocale(): UiLocalePreference {
  if (typeof localStorage === "undefined") return "system";
  try {
    const stored = localStorage.getItem(UI_LOCALE_STORAGE_KEY);
    if (stored === "system" || stored === "zh-CN" || stored === "en-US") {
      return stored;
    }
  } catch {
    /* localStorage may be unavailable in restricted WebViews */
  }
  return "system";
}

export function resolveUiLocale(preference = getStoredUiLocale()): UiLocale {
  return preference === "system" ? detectBrowserLocale() : preference;
}

export async function setStoredUiLocale(preference: UiLocalePreference): Promise<void> {
  try {
    localStorage.setItem(UI_LOCALE_STORAGE_KEY, preference);
  } catch {
    /* keep the in-memory locale usable */
  }
  if (hasBridge()) {
    await setConf("ui_locale", preference);
  }
}
