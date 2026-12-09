import type { App } from "vue";
import { createI18n, useI18n as useVueI18n } from "vue-i18n";
import zhCN from "@i18n/scoped/webui/zh-CN.json";
import enUS from "@i18n/scoped/webui/en-US.json";
import { bindAppNameResolver } from "@/shared/config/app";
import {
  getStoredUiLocale,
  resolveUiLocale,
  setStoredUiLocale,
  type UiLocale,
  type UiLocalePreference,
} from "./locale";
import {
  fetchAndCacheRemoteI18n,
  readCachedLocaleMessages,
  shouldSoftRefreshI18n,
  type FlatMessages,
} from "./remote";

interface NestedMessages {
  [key: string]: string | NestedMessages;
}

const BUILTIN_MESSAGES: Record<UiLocale, FlatMessages> = {
  "zh-CN": zhCN,
  "en-US": enUS,
};

function expandMessages(flat: FlatMessages): NestedMessages {
  const root: NestedMessages = {};
  for (const [path, message] of Object.entries(flat)) {
    const parts = path.split(".").filter(Boolean);
    if (
      !parts.length ||
      parts.some((part) => ["__proto__", "prototype", "constructor"].includes(part))
    ) {
      continue;
    }
    let node = root;
    parts.forEach((part, index) => {
      if (index === parts.length - 1) {
        node[part] = message;
        return;
      }
      const current = node[part];
      if (!current || typeof current === "string") node[part] = {};
      node = node[part] as NestedMessages;
    });
  }
  return root;
}

function messagesFor(locale: UiLocale): NestedMessages {
  return expandMessages({
    ...BUILTIN_MESSAGES[locale],
    ...readCachedLocaleMessages(locale),
  });
}

const initialLocale = resolveUiLocale();
if (typeof document !== "undefined") {
  document.documentElement.lang = initialLocale;
}

export const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: initialLocale,
  fallbackLocale: "zh-CN",
  messages: {
    "zh-CN": messagesFor("zh-CN"),
    "en-US": messagesFor("en-US"),
  },
});

bindAppNameResolver(() => i18n.global.t("app.name") as string);

export function setupI18n(app: App): void {
  app.use(i18n);
}

export function useI18n() {
  return useVueI18n({ useScope: "global" });
}

export async function setUiLocale(preference: UiLocalePreference): Promise<UiLocale> {
  const locale = resolveUiLocale(preference);
  i18n.global.setLocaleMessage(locale, messagesFor(locale));
  i18n.global.locale.value = locale;
  document.documentElement.lang = locale;
  await setStoredUiLocale(preference);
  return locale;
}

export async function refreshRemoteI18n(
  locale = resolveUiLocale(getStoredUiLocale()),
): Promise<void> {
  const result = await fetchAndCacheRemoteI18n(locale);
  i18n.global.setLocaleMessage(
    locale,
    expandMessages({
      ...BUILTIN_MESSAGES[locale],
      ...result.messages,
    }),
  );
}

export async function softRefreshRemoteI18n(): Promise<void> {
  if (!shouldSoftRefreshI18n()) return;
  // 后台软刷新：失败静默；总预算由 remote 层限制，不阻塞启动
  await refreshRemoteI18n();
}

export {
  detectBrowserLocale,
  getStoredUiLocale,
  normalizeLocale,
  resolveUiLocale,
  setStoredUiLocale,
  type UiLocale,
  type UiLocalePreference,
} from "./locale";
