<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { onMounted, ref } from "vue";
import { showConfirmDialog, showToast, showSuccessToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import * as api from "@/shared/api";

const testing = ref(false);
const debugOn = ref(false);
const debugBusy = ref(false);

async function refreshDebug() {
  debugOn.value = await api.isDebugOn();
}

async function onDebugToggle(v: boolean) {
  debugBusy.value = true;
  try {
    const ok = await api.setDebugOn(v);
    if (ok) {
      debugOn.value = v;
      showToast(
        v
          ? t("webui.config.switch_tools.debug_on")
          : t("webui.config.switch_tools.debug_off"),
      );
    } else {
      showToast(t("webui.common.switch_failed"));
      await refreshDebug();
    }
  } finally {
    debugBusy.value = false;
  }
}

async function onClearCache() {
  try {
    await showConfirmDialog({
      title: t("webui.config.switch_tools.clear_title"),
      message: t("webui.config.switch_tools.clear_message"),
    });
  } catch {
    return;
  }
  if (await api.clearSwitchCache())
    showSuccessToast(t("webui.config.switch_tools.cleared_restart"));
  else showToast(t("webui.common.clear_failed"));
}

async function onTestSwitch(full: boolean) {
  try {
    await showConfirmDialog({
      title: full
        ? t("webui.config.switch_tools.full_test")
        : t("webui.config.switch_tools.quick_test"),
      message: full
        ? t("webui.config.switch_tools.full_message")
        : t("webui.config.switch_tools.quick_message"),
    });
  } catch {
    return;
  }
  testing.value = true;
  showToast(t("webui.config.switch_tools.started"));
  try {
    const r = await api.runTestSwitch(full);
    if (!r.ok && !/started|already/.test(r.output)) {
      showToast(t("webui.config.switch_tools.start_failed"));
      return;
    }
    const { status, summary } = await api.waitSwitchTestDone(full ? 300_000 : 120_000);
    const msg = (summary || status || "").slice(0, 900);
    try {
      await showConfirmDialog({
        title: /^done/.test(status)
          ? t("webui.config.switch_tools.done")
          : t("webui.config.switch_tools.status"),
        message: msg || status || t("webui.config.switch_tools.no_output"),
        confirmButtonText: t("webui.common.got_it"),
        showCancelButton: false,
      });
    } catch {
      /* closed */
    }
  } finally {
    testing.value = false;
  }
}

onMounted(() => {
  void refreshDebug();
});

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.config.switch_tools.title')"
    :hint="t('webui.config.switch_tools.hint')"
  />
  <ThemedCard>
    <SwitchCell
      :title="t('webui.config.switch_tools.debug')"
      :label="t('webui.config.switch_tools.debug_hint')"
      :model-value="debugOn"
      :disabled="debugBusy"
      @update:model-value="onDebugToggle"
    />
    <van-cell
      :title="t('webui.config.switch_tools.quick_test')"
      :label="t('webui.config.switch_tools.quick_label')"
      is-link
      :disabled="testing"
      @click="onTestSwitch(false)"
    />
    <van-cell
      :title="t('webui.config.switch_tools.full_test')"
      :label="t('webui.config.switch_tools.full_label')"
      is-link
      :disabled="testing"
      @click="onTestSwitch(true)"
    />
    <van-cell
      :title="t('webui.config.switch_tools.clear_cell')"
      :label="t('webui.config.switch_tools.clear_label')"
      is-link
      @click="onClearCache"
    />
  </ThemedCard>
</template>
