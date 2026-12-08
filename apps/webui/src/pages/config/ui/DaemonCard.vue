<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from "vue";
import { useI18n } from "@/shared/i18n";
import { showConfirmDialog, showToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { useConfigFormContext } from "@/composables";
import * as api from "@/shared/api";
import type { DaemonImpl } from "@/shared/api";

const { t } = useI18n();
const { store, onSwitch } = useConfigFormContext();

const status = ref<api.DaemonStatus | null>(null);
const busy = ref("");
const progress = ref<api.DaemonDownloadProgress>({ percent: 0, stage: "" });
const updateStatus = ref<api.DaemonUpdateStatus | null>(null);
const updateError = ref("");
let progressTimer: ReturnType<typeof setInterval> | null = null;

const installed = computed(() => status.value?.installed === true);
const archOk = computed(
  () => !!status.value && status.value.arch !== "" && status.value.arch !== "unsupported",
);
/** 没有二进制就不允许打开开关：开了也没效果，反而让人误以为在省电 */
const switchDisabled = computed(() => !installed.value || busy.value !== "");
const switchOn = computed(() => installed.value && store.settings.native_daemon !== "0");
const actionBusy = computed(() => busy.value === "rust" || busy.value === "c");
const checkBusy = computed(() => busy.value === "check");

const updateLabel = computed(() => {
  if (checkBusy.value) return t("webui.config.daemon.checking");
  if (updateStatus.value?.versionState === "update")
    return t("webui.config.daemon.has_update");
  if (updateStatus.value?.updateAvailable) return t("webui.config.daemon.repairable");
  if (updateStatus.value?.versionState === "same" && updateStatus.value.hashMatch)
    return t("webui.config.daemon.latest");
  if (updateStatus.value?.versionState === "same" && !updateStatus.value.hashMatch)
    return t("webui.config.daemon.hash_bad");
  if (updateError.value) return t("webui.config.daemon.check_failed");
  return t("webui.config.daemon.check_update");
});

const updateHint = computed(() => {
  const checked = updateStatus.value;
  if (checked?.updateAvailable) {
    const action =
      checked.versionState === "update"
        ? t("webui.config.daemon.click_download_update")
        : checked.hashMatch
          ? t("webui.config.daemon.click_download")
          : t("webui.config.daemon.click_redownload");
    return t("webui.config.daemon.versions", {
      action,
      local: checked.localVersion || t("webui.config.daemon.unknown"),
      remote: checked.remoteVersion,
    });
  }
  if (checked?.versionState === "same" && !checked.hashMatch) {
    return t("webui.config.daemon.hash_mismatch", { remote: checked.remoteVersion });
  }
  if (checked?.versionState === "same") {
    return t("webui.config.daemon.hash_ok", { remote: checked.remoteVersion });
  }
  if (checked?.versionState === "local_newer") {
    return t("webui.config.daemon.local_remote", {
      local: checked.localVersion,
      remote: checked.remoteVersion,
    });
  }
  if (checked?.remoteVersion) {
    return t("webui.config.daemon.remote_local_unknown", {
      remote: checked.remoteVersion,
    });
  }
  return updateError.value || t("webui.config.daemon.click_check");
});

const progressStageLabel = computed(() => {
  const labels: Record<string, string> = {
    prepare: t("webui.config.daemon.stage.prepare"),
    manifest: t("webui.config.daemon.stage.manifest"),
    binary: t("webui.config.daemon.stage.binary"),
    verify: t("webui.config.daemon.stage.verify"),
    activate: t("webui.config.daemon.stage.activate"),
    done: t("webui.config.daemon.stage.done"),
    failed: t("webui.config.daemon.stage.failed"),
  };
  return labels[progress.value.stage] || t("webui.config.daemon.stage.busy");
});

const implLabel = computed(() => {
  const impl = status.value?.impl;
  if (impl === "rust") return "Rust";
  if (impl === "c") return "C";
  return "";
});

const srcLabel = computed(() => {
  const src = status.value?.src;
  if (src === "bundled") return t("webui.config.daemon.src.bundled");
  if (src === "download") return t("webui.config.daemon.src.download");
  if (src === "inherited") return t("webui.config.daemon.src.inherited");
  return "";
});

const diagnosticsLabel = computed(() => {
  if (!status.value?.installed) return t("webui.config.daemon.not_installed");
  const checks = [
    t("webui.config.daemon.netlink", {
      status:
        status.value.selftestNetlink || status.value.probeOk
          ? t("webui.config.daemon.netlink_ok")
          : t("webui.config.daemon.netlink_fail"),
    }),
    t("webui.config.daemon.sysfs", {
      status: status.value.selftestSysfs
        ? t("webui.config.daemon.sysfs_ok")
        : t("webui.config.daemon.sysfs_unknown"),
    }),
  ];
  if (status.value.features.length > 0) {
    checks.push(
      t("webui.config.daemon.features", { list: status.value.features.join("、") }),
    );
  } else if (status.value.impl === "c") {
    checks.push(t("webui.config.daemon.basic_wake"));
  }
  if (status.value.snapshotFailure && status.value.snapshotFailure !== "none") {
    checks.push(
      t("webui.config.daemon.snapshot", { value: status.value.snapshotFailure }),
    );
  }
  if (status.value.lastWakeReason) {
    checks.push(
      t("webui.config.daemon.last_wait", { value: status.value.lastWakeReason }),
    );
  }
  if (status.value.waitFailure) {
    const mode = status.value.waitFailureMode ? ` · ${status.value.waitFailureMode}` : "";
    const rc = status.value.waitFailureRc ? ` · rc ${status.value.waitFailureRc}` : "";
    const time = status.value.waitFailureTime ? ` · ${status.value.waitFailureTime}` : "";
    checks.push(
      t("webui.config.daemon.wait_retry", {
        value: `${status.value.waitFailure}${mode}${rc}${time}`,
      }),
    );
  }
  return checks.join(" · ");
});

const stateLabel = computed(() => {
  if (!status.value) return t("webui.config.daemon.reading");
  if (!archOk.value) return t("webui.config.daemon.arch_unsupported");
  if (!installed.value) return t("webui.config.daemon.not_installed_hint");
  const parts = [
    implLabel.value
      ? t("webui.config.daemon.impl_edition", { impl: implLabel.value })
      : t("webui.config.daemon.installed"),
  ];
  if (srcLabel.value) parts.push(srcLabel.value);
  parts.push(
    status.value.probeOk
      ? status.value.selftestOk
        ? t("webui.config.daemon.selftest_rust")
        : t("webui.config.daemon.selftest_ok")
      : t("webui.config.daemon.selftest_fail"),
  );
  // C 版已冻结，装了它就用不到阈值过滤与原生进程检测，这里明确讲出来，
  // 免得对着「插电间隔·有守护」等设置项纳闷为什么没效果
  if (status.value.impl === "c") parts.push(t("webui.config.daemon.c_limits"));
  return parts.join(" · ");
});

const switchLabel = computed(() => {
  if (!archOk.value) return t("webui.config.daemon.arch_no_file");
  if (!installed.value) return t("webui.config.daemon.need_download");
  return t("webui.config.daemon.switch_hint");
});

function implRowLabel(impl: DaemonImpl) {
  const bits: string[] = [];
  if (status.value?.bundled.includes(impl))
    bits.push(t("webui.config.daemon.src.bundled"));
  if (status.value?.impl === impl) {
    const source = srcLabel.value ? ` · ${srcLabel.value}` : "";
    bits.push(
      t("webui.config.daemon.using_version", {
        source,
        version: status.value.localVersion || t("webui.config.daemon.unknown"),
      }),
    );
  }
  bits.push(
    impl === "rust"
      ? t("webui.config.daemon.rust_reco")
      : t("webui.config.daemon.c_reco"),
  );
  return bits.join(" · ");
}

function pickValue(impl: DaemonImpl) {
  if (busy.value === impl) return t("webui.config.daemon.processing");
  if (status.value?.impl === impl) return t("webui.config.daemon.in_use");
  return t("webui.config.daemon.pick");
}

async function reload() {
  status.value = await api.loadDaemonStatus();
}

async function reloadProgress() {
  progress.value = await api.loadDaemonDownloadProgress();
}

async function checkUpdate(silent = false) {
  if (busy.value || !status.value?.impl) return;
  busy.value = "check";
  updateError.value = "";
  try {
    const result = await api.checkDaemonUpdate(status.value.impl);
    updateStatus.value = result.value;
    updateError.value = result.value ? "" : api.daemonErrorText(result.error);
    if (!silent && result.value) {
      showToast(
        result.value.updateAvailable
          ? t("webui.config.daemon.toast_update")
          : t("webui.config.daemon.toast_latest"),
      );
    } else if (!silent && !result.value) {
      showToast(updateError.value);
    }
  } finally {
    busy.value = "";
  }
}

async function updateDaemon() {
  if (busy.value || !status.value?.impl) return;
  if (!updateStatus.value?.updateAvailable) {
    await checkUpdate();
    if (!updateStatus.value?.updateAvailable || !status.value?.impl) return;
  }
  const impl = status.value.impl;
  busy.value = impl;
  startProgress();
  try {
    const result = await api.installDaemon(impl);
    if (!result.ok) {
      showToast(api.daemonErrorText(result.error));
      return;
    }
    store.settings.native_impl = impl;
    store.settings.native_daemon = "1";
    updateStatus.value = null;
    showToast(t("webui.config.daemon.toast_enabled"));
  } finally {
    stopProgress();
    busy.value = "";
    await reload();
  }
}

function startProgress() {
  if (progressTimer) clearInterval(progressTimer);
  progress.value = { percent: 0, stage: "prepare" };
  void reloadProgress();
  progressTimer = setInterval(() => {
    void reloadProgress();
  }, 500);
}

function stopProgress() {
  if (progressTimer) clearInterval(progressTimer);
  progressTimer = null;
}

/** 自带就直接用，避免没必要的联网；否则下载 */
async function pick(impl: DaemonImpl) {
  if (busy.value) return;
  if (status.value?.impl === impl && installed.value) {
    showToast(
      t("webui.config.daemon.toast_using", { impl: impl === "rust" ? "Rust" : "C" }),
    );
    return;
  }
  const bundled = status.value?.bundled.includes(impl) === true;
  busy.value = impl;
  startProgress();
  try {
    const result = bundled
      ? await api.useBundledDaemon(impl)
      : await api.installDaemon(impl);
    if (!result.ok) {
      showToast(api.daemonErrorText(result.error));
      return;
    }
    store.settings.native_impl = impl;
    store.settings.native_daemon = "1";
    showToast(
      bundled
        ? t("webui.config.daemon.toast_switched")
        : t("webui.config.daemon.toast_enabled"),
    );
  } finally {
    stopProgress();
    busy.value = "";
    await reload();
  }
}

async function onRemove() {
  if (busy.value) return;
  try {
    await showConfirmDialog({
      title: t("webui.config.daemon.remove_title"),
      message: t("webui.config.daemon.remove_message"),
    });
  } catch {
    return;
  }
  busy.value = "remove";
  try {
    const result = await api.removeDaemon();
    if (!result.ok) {
      showToast(api.daemonErrorText(result.error));
      return;
    }
    store.settings.native_daemon = "0";
    showToast(t("webui.config.daemon.removed"));
  } finally {
    busy.value = "";
    await reload();
  }
}

onMounted(async () => {
  await reload();
  void checkUpdate(true);
});
onUnmounted(stopProgress);
</script>

<template>
  <SectionHead :title="t('webui.config.daemon.title')" :hint="stateLabel" />
  <ThemedCard>
    <SwitchCell
      :title="t('webui.config.daemon.enable')"
      :label="switchLabel"
      :model-value="switchOn"
      :disabled="switchDisabled"
      @update:model-value="(v) => onSwitch('native_daemon', v)"
    />

    <template v-if="archOk">
      <div v-if="actionBusy" class="daemon-progress" role="status" aria-live="polite">
        <div class="daemon-progress__head">
          <span>{{ progressStageLabel }}</span>
          <span>{{ progress.percent }}%</span>
        </div>
        <div class="daemon-progress__track">
          <span :style="{ width: `${progress.percent}%` }"></span>
        </div>
        <div class="daemon-progress__hint">
          {{ t("webui.config.daemon.progress_hint") }}
        </div>
      </div>
      <van-cell
        :title="t('webui.config.daemon.rust')"
        :label="implRowLabel('rust')"
        is-link
        :value="pickValue('rust')"
        @click="pick('rust')"
      />
      <van-cell
        :title="t('webui.config.daemon.c')"
        :label="implRowLabel('c')"
        is-link
        :value="pickValue('c')"
        @click="pick('c')"
      />
      <van-cell
        v-if="installed"
        :title="t('webui.config.daemon.remote')"
        :label="updateHint"
        :value="updateLabel"
        is-link
        @click="updateStatus?.updateAvailable ? updateDaemon() : checkUpdate()"
      />
      <van-cell
        v-if="installed"
        :title="t('webui.config.daemon.selftest')"
        :label="diagnosticsLabel"
      />
      <van-cell
        v-if="installed"
        :title="t('webui.config.daemon.remove')"
        :label="t('webui.config.daemon.remove_label')"
        :value="
          busy === 'remove'
            ? t('webui.config.daemon.processing')
            : t('webui.config.daemon.delete')
        "
        is-link
        @click="onRemove"
      />
      <p class="warn">
        {{ t("webui.config.daemon.warn_swap") }}
      </p>
      <p class="warn">
        {{ t("webui.config.daemon.warn_diff") }}
      </p>
    </template>
    <p v-else class="warn">
      {{ t("webui.config.daemon.warn_arch") }}
    </p>
  </ThemedCard>
</template>

<style scoped lang="scss">
.warn {
  margin: 0;
  padding: 8px var(--qsc-cell-pad-x, 16px) 12px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.45;
}

.daemon-progress {
  padding: 12px var(--qsc-cell-pad-x, 16px) 14px;
  color: var(--qsc-text-2);
  font-size: 12px;
}

.daemon-progress__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 7px;
}

.daemon-progress__track {
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: color-mix(in srgb, var(--qsc-text) 12%, transparent);
}

.daemon-progress__track span {
  display: block;
  height: 100%;
  min-width: 2px;
  border-radius: inherit;
  background: var(--qsc-primary);
  transition: width 240ms ease;
}

.daemon-progress__hint {
  margin-top: 6px;
  color: var(--qsc-text-3);
}

:deep(.van-cell) {
  background: transparent;
}
</style>
