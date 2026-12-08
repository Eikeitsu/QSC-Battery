import { computed, ref, watch } from "vue";
import { showConfirmDialog, showToast } from "vant";
import { i18n } from "@/shared/i18n";
import { useThemePackClass } from "@/composables";
import {
  STORAGE_KEYS,
  filterLogEntries,
  filterLogSessions,
  groupLogSessions,
  isLogLevel,
  LogLevel,
  parseLogText,
  readStorage,
  writeStorage,
} from "@/shared";
import { useAppStore } from "@/stores";
import { clearChargeEvents } from "@/shared/api/events";
import { useChargeEvents } from "./useChargeEvents";

export type LogPageTab = "runtime" | "events";

/** 空字符串 = 全部；未缓存时默认 Info */
function readLevelFilter(): string {
  const raw = readStorage(STORAGE_KEYS.logLevelFilter);
  if (raw === null) return LogLevel.Info;
  if (raw === "") return "";
  return isLogLevel(raw) ? raw : LogLevel.Info;
}

function readViewMode(): "flat" | "session" {
  return readStorage(STORAGE_KEYS.logViewMode) === "session" ? "session" : "flat";
}

function readLogTab(): LogPageTab {
  return readStorage(STORAGE_KEYS.logPageTab) === "events" ? "events" : "runtime";
}

export function useLogPage() {
  const t = (key: string, params?: Record<string, unknown>) =>
    (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;
  const store = useAppStore();
  const { theme, packClass } = useThemePackClass();
  const levelFilter = ref(readLevelFilter());
  const viewMode = ref<"flat" | "session">(readViewMode());
  const logTab = ref<LogPageTab>(readLogTab());
  const { eventsNewestFirst, loadingEvents, eventSummary, refreshEvents } =
    useChargeEvents(80);

  const logEntries = computed(() => parseLogText(store.logText));
  // 平铺：按等级滤行。会话：先全量分组，再组内滤行；不匹配的停充/恢复边界作弱化上下文。
  const visibleLogLines = computed(() =>
    filterLogEntries(logEntries.value, levelFilter.value),
  );
  const logSessions = computed(() =>
    filterLogSessions(groupLogSessions(logEntries.value), levelFilter.value),
  );
  const filterActive = computed(
    () => Boolean(levelFilter.value) && logEntries.value.length > 0,
  );

  watch(levelFilter, (v) => writeStorage(STORAGE_KEYS.logLevelFilter, v));
  watch(viewMode, (v) => writeStorage(STORAGE_KEYS.logViewMode, v));
  watch(logTab, (v) => writeStorage(STORAGE_KEYS.logPageTab, v));

  async function doRefresh(showTip: boolean) {
    if (logTab.value === "events") {
      await refreshEvents();
      return;
    }
    await store.refreshLog(showTip);
  }

  async function onButtonRefresh() {
    await doRefresh(true);
  }

  async function onClear() {
    if (logTab.value === "events") {
      try {
        await showConfirmDialog({
          title: t("webui.log.clear_events_title"),
          message: t("webui.log.clear_events_message"),
        });
      } catch {
        return;
      }
      await clearChargeEvents();
      await refreshEvents();
      return;
    }
    try {
      await showConfirmDialog({
        title: t("webui.log.clear_title"),
        message: t("webui.log.clear_message"),
      });
    } catch {
      return;
    }
    await store.clearLog();
    theme.restoreChromeInsets?.();
  }

  const exporting = ref(false);

  async function onExport() {
    if (exporting.value) {
      showToast(t("webui.log.saving"));
      return;
    }
    exporting.value = true;
    try {
      await store.exportLogs();
    } finally {
      exporting.value = false;
    }
  }

  return {
    store,
    theme,
    packClass,
    levelFilter,
    viewMode,
    logTab,
    eventsNewestFirst,
    loadingEvents,
    eventSummary,
    visibleLogLines,
    logSessions,
    filterActive,
    exporting,
    onButtonRefresh,
    onClear,
    onExport,
    refreshEvents,
  };
}
