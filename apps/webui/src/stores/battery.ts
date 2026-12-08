import { reactive, ref } from "vue";
import { defineStore } from "pinia";
import { showToast } from "vant";
import { i18n } from "@/shared/i18n";
import {
  CURRENT_DEFAULTS,
  DEFAULTS,
  BadgeType,
  type CurrentConfig,
  type Settings,
  type StatusState,
} from "@/shared";
import * as api from "@/shared/api";
import { createBundleActions } from "./battery/bundleActions";
import { createConfigActions } from "./battery/configActions";
import { createLogActions } from "./battery/logActions";
import { createBatteryPlans } from "./battery/plans";
import { createStatusPolling } from "./battery/statusPolling";
import { createStatusRefresh } from "./battery/statusRefresh";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

export const useAppStore = defineStore("app", () => {
  const settings = reactive<Settings>({ ...DEFAULTS });
  const current = reactive<CurrentConfig>({ ...CURRENT_DEFAULTS });
  /** 自定义供电开关：每行「路径 start=X stop=Y」 */
  const powerSwitches = ref<string[]>([]);
  /** 电量停充时段 HH:MM-HH:MM，空=全天 */
  const powerStopSchedule = ref<string[]>([]);
  /** 通知勿扰时段 */
  const notifyQuietSchedule = ref<string[]>([]);
  /** 夜间省电时段 */
  const nightSchedule = ref<string[]>([]);
  const currentFeature = ref(false);
  const bridgeOk = ref(false);
  const deviceName = ref(t("webui.store.status.loading_device"));
  const status = reactive<StatusState>({
    level: "--",
    temp: "--",
    badge: t("webui.store.status.loading_badge"),
    badgeType: BadgeType.Default,
    desc: t("webui.store.status.default_desc"),
    chargeLabel: "--",
    voltage: "--",
    currentMa: "--",
    version: "--",
    updatedAt: "--",
    moduleOn: true,
    health: "--",
    soh: "--",
    designMah: "--",
    fullMah: "--",
    cycleCount: "--",
  });
  const logText = ref(t("webui.store.status.empty_log"));
  const logLines = ref(0);
  const logSize = ref("--");
  const initializing = ref(false);
  const hydrating = ref(false);
  const ready = ref(false);

  const lastStatusAtMs = ref(0);
  const statusCtx = { bridgeOk, deviceName, status, lastStatusAtMs };
  const { refreshStatus } = createStatusRefresh(statusCtx);

  const polling = createStatusPolling({ ready, refreshStatus, lastStatusAtMs });
  const { bindVisibilityListener, setInteractiveTab, startStatusPolling } = polling;

  const config = createConfigActions({
    settings,
    current,
    powerSwitches,
    powerStopSchedule,
    notifyQuietSchedule,
    nightSchedule,
    currentFeature,
    deviceName,
    status,
    refreshStatus,
  });

  const bundle = createBundleActions({
    settings,
    current,
    powerSwitches,
    powerStopSchedule,
    currentFeature,
    saveSettings: config.saveSettings,
    refreshStatus,
  });

  const { refreshLog, clearLog, exportLogs } = createLogActions(
    logText,
    logLines,
    logSize,
  );

  const plans = createBatteryPlans(settings, current, currentFeature);

  async function init(): Promise<void> {
    if (initializing.value || ready.value) return;
    initializing.value = true;
    bindVisibilityListener();
    if (!api.hasBridge()) {
      bridgeOk.value = false;
      deviceName.value = t("webui.store.status.no_bridge");
      status.badge = t("webui.store.status.no_shell");
      status.badgeType = BadgeType.Danger;
      showToast(t("webui.store.status.open_manager"));
      initializing.value = false;
      ready.value = true;
      return;
    }
    try {
      // 先完成首页和策略页需要的核心数据，日志与可选电流配置后台加载。
      await Promise.allSettled([
        config.loadDeviceInfo(),
        config.loadConfig(),
        refreshStatus(),
      ]);
      hydrating.value = true;
      void Promise.allSettled([config.loadCurrentConfig(), refreshLog()]).finally(() => {
        hydrating.value = false;
      });
    } finally {
      initializing.value = false;
      ready.value = true;
      startStatusPolling();
    }
  }

  return {
    settings,
    current,
    powerSwitches,
    powerStopSchedule,
    notifyQuietSchedule,
    nightSchedule,
    currentFeature,
    bridgeOk,
    deviceName,
    status,
    logText,
    logLines,
    logSize,
    initializing,
    hydrating,
    ready,
    ...plans,
    init,
    ...config,
    ...bundle,
    setInteractiveTab,
    refreshStatus,
    refreshLog,
    clearLog,
    exportLogs,
  };
});
