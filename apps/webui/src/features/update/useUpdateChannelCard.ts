import { computed, onMounted, onUnmounted, ref, watch } from "vue";
import { showConfirmDialog, showToast } from "vant";
import * as api from "@/shared/api";
import { i18n } from "@/shared/i18n";
import {
  STORAGE_KEYS,
  UPDATE_CHANNEL_HINT,
  UPDATE_CHANNEL_TECH,
  checkUpdateChannel,
  isPreferCdn,
  parseUpdateChannel,
  readStorage,
  setPreferCdn,
  writeStorage,
  type ChannelCheckResult,
  type UpdateChannel,
} from "@/shared";
import { actionBusyLabel } from "./actionLabels";
import { useDaemonProgress } from "./useDaemonProgress";

export function useUpdateChannelCard() {
  const t = i18n.global.t;
  const channel = ref<UpdateChannel>(
    parseUpdateChannel(readStorage(STORAGE_KEYS.updateChannel)),
  );
  const preferCdn = ref(isPreferCdn());
  const busy = ref(false);
  const actionBusy = ref<"module" | "app" | "daemon" | "">("");
  const result = ref<ChannelCheckResult | null>(null);
  const showTech = ref(false);
  const bootstrapped = ref(false);
  const actionError = ref("");

  const { progress, startProgress, stopProgress } = useDaemonProgress(actionBusy);

  const hint = computed(() => t(UPDATE_CHANNEL_HINT[channel.value]));
  const tech = computed(() => t(UPDATE_CHANNEL_TECH[channel.value]));
  const daemonTitle = computed(() => {
    const impl = result.value?.daemonImpl === "c" ? "C" : "Rust";
    return t("webui.update.daemon_title", { impl });
  });
  const actionBusyLabelText = computed(() =>
    actionBusyLabel(actionBusy.value, progress.value),
  );
  const progressPct = computed(() =>
    Math.max(0, Math.min(100, progress.value.percent || 0)),
  );

  async function selectChannel(next: UpdateChannel) {
    if (next === channel.value) return;
    if (next === "ci") {
      try {
        await showConfirmDialog({
          title: t("webui.update.confirm.ci_title"),
          message: t("webui.update.confirm.ci_message"),
        });
      } catch {
        return;
      }
    }
    channel.value = next;
    writeStorage(STORAGE_KEYS.updateChannel, next);
  }

  function onPreferCdn(on: boolean) {
    preferCdn.value = on;
    setPreferCdn(on);
    void check(true);
  }

  async function check(silent = false) {
    busy.value = true;
    actionError.value = "";
    try {
      const r = await checkUpdateChannel(channel.value);
      result.value = r;
      if (r.error) showToast(r.error);
      else if (!silent) {
        if (!r.module && !r.app && !r.daemon)
          showToast(t("webui.update.toast.no_remote"));
        else showToast(t("webui.update.toast.check_done"));
      }
    } catch (e) {
      showToast(e instanceof Error ? e.message : String(e));
    } finally {
      busy.value = false;
    }
  }

  async function updateModule() {
    const url = result.value?.module?.zipUrl;
    if (!url) {
      showToast(t("webui.update.toast.no_module_url"));
      return;
    }
    if (result.value?.moduleCanSwitch) {
      try {
        await showConfirmDialog({
          title: t("webui.update.confirm.module_title"),
          message: t("webui.update.confirm.module_message", {
            version: result.value.module?.version || t("webui.update.channel_version"),
          }),
        });
      } catch {
        return;
      }
    }
    const localCode = result.value?.moduleLocalCode ?? 0;
    if (localCode > 0 && localCode < api.CLEAN_CUTOVER_CODE) {
      try {
        await showConfirmDialog({
          title: t("webui.update.confirm.clean_title"),
          message: t("webui.update.confirm.clean_message"),
        });
      } catch {
        return;
      }
    }
    actionBusy.value = "module";
    actionError.value = "";
    startProgress({ percent: 20, stage: "binary" });
    try {
      const r = await api.downloadAndOpenModuleInstaller(url);
      if (r.ok) {
        progress.value = { percent: 100, stage: "done" };
        if (r.mode === "cli") {
          showToast(t("webui.update.toast.module_installed"));
          await check(true);
          setTimeout(() => {
            const href = window.location.href.split("#")[0] || window.location.href;
            window.location.replace(
              `${href}${href.includes("?") ? "&" : "?"}_r=${Date.now()}`,
            );
          }, 800);
        } else {
          showToast(t("webui.update.toast.cli_fallback"));
          await check(true);
        }
      } else {
        showToast(api.moduleInstallErrorText(r.error));
      }
    } catch (e) {
      showToast(e instanceof Error ? e.message : String(e));
    } finally {
      stopProgress();
      actionBusy.value = "";
    }
  }

  async function updateApp() {
    const url = result.value?.app?.apkUrl;
    if (!url) {
      showToast(t("webui.update.toast.no_app_url"));
      return;
    }
    if (result.value?.appCanSwitch) {
      try {
        await showConfirmDialog({
          title: t("webui.update.confirm.app_title"),
          message: t("webui.update.confirm.app_message", {
            version: result.value.app?.version || t("webui.update.channel_version"),
          }),
        });
      } catch {
        return;
      }
    }
    actionBusy.value = "app";
    actionError.value = "";
    startProgress({ percent: 25, stage: "binary" });
    try {
      const r = await api.downloadAndInstallApp(url);
      if (r.ok) {
        progress.value = { percent: 100, stage: "done" };
        showToast(
          r.mode === "pm"
            ? t("webui.update.toast.app_installed")
            : t("webui.update.toast.app_installer_opened"),
        );
        await check(true);
      } else {
        const msg = api.appInstallErrorText(r.error);
        actionError.value = msg;
        showToast(msg);
      }
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e);
      actionError.value = msg;
      showToast(msg);
    } finally {
      stopProgress();
      actionBusy.value = "";
    }
  }

  async function updateDaemon() {
    const d = result.value?.daemon;
    if (!d?.manifestUrl && !d?.baseUrl) {
      showToast(t("webui.update.toast.no_daemon_manifest"));
      return;
    }
    if (result.value?.daemonCanSwitch) {
      try {
        await showConfirmDialog({
          title: t("webui.update.confirm.daemon_title"),
          message: t("webui.update.confirm.daemon_message", {
            version: d.version || t("webui.update.channel_version"),
          }),
        });
      } catch {
        return;
      }
    }
    actionBusy.value = "daemon";
    actionError.value = "";
    await api.clearDaemonDownloadProgress().catch(() => undefined);
    startProgress({ percent: 5, stage: "prepare" });
    try {
      const st = await api.loadDaemonStatus().catch(() => null);
      const impl =
        st?.impl === "c" ? "c" : result.value?.daemonImpl === "c" ? "c" : "rust";
      const r = await api.installDaemon(impl, {
        manifestUrl: d.manifestUrl,
        pagesBase: d.baseUrl,
      });
      if (r.ok) {
        progress.value = { percent: 100, stage: "done" };
        showToast(
          r.version
            ? t("webui.update.toast.daemon_switched_version", { version: r.version })
            : t("webui.update.toast.daemon_switched"),
        );
        await check(true);
      } else {
        const msg = api.daemonErrorText(r.error);
        actionError.value = msg;
        showToast(msg);
      }
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e);
      actionError.value = msg;
      showToast(msg);
    } finally {
      stopProgress();
      actionBusy.value = "";
    }
  }

  onMounted(async () => {
    await check(true);
    bootstrapped.value = true;
  });

  onUnmounted(stopProgress);

  watch(channel, async () => {
    if (!bootstrapped.value) return;
    await check(true);
  });

  return {
    channel,
    preferCdn,
    busy,
    actionBusy,
    result,
    showTech,
    actionError,
    hint,
    tech,
    daemonTitle,
    actionBusyLabelText,
    progressPct,
    selectChannel,
    onPreferCdn,
    check,
    updateModule,
    updateApp,
    updateDaemon,
  };
}
