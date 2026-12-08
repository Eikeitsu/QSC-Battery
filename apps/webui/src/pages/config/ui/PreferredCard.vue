<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { useI18n } from "@/shared/i18n";
import { showConfirmDialog, showSuccessToast, showToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import * as api from "@/shared/api";
import { looksLikePolicySwitch } from "@/shared/lib/policySwitch";

const { t } = useI18n();
const loading = ref(false);
const form = reactive({
  path: "",
  start: "",
  stop: "",
  reassert: true,
  mcaPath: "",
});

async function reload() {
  loading.value = true;
  try {
    const p = await api.loadDeviceProfileExport();
    form.path = p?.preferred_switch || "";
    form.start = p?.preferred_start || "";
    form.stop = p?.preferred_stop || "";
    form.reassert = p?.reassert !== "0";
    form.mcaPath = p?.mca_path || "";
  } finally {
    loading.value = false;
  }
}

async function onSave() {
  if (!form.path.trim()) {
    showToast(t("webui.config.preferred.path_required"));
    return;
  }
  if (looksLikePolicySwitch(form.path)) {
    try {
      await showConfirmDialog({
        title: t("webui.config.preferred.policy_title"),
        message: t("webui.config.preferred.policy_message"),
      });
    } catch {
      return;
    }
  }
  const ok = await api.savePreferredSwitch({
    path: form.path,
    start: form.start || "1",
    stop: form.stop || "0",
    reassert: form.reassert,
  });
  if (ok) {
    showSuccessToast(t("webui.config.preferred.saved"));
    await reload();
  } else showToast(t("webui.config.preferred.save_failed"));
}

async function onClear() {
  try {
    await showConfirmDialog({
      title: t("webui.config.preferred.clear_title"),
      message: t("webui.config.preferred.clear_message"),
    });
  } catch {
    return;
  }
  if (await api.clearPreferredSwitch()) {
    showSuccessToast(t("webui.config.preferred.cleared"));
    await reload();
  } else showToast(t("webui.common.clear_failed"));
}

onMounted(() => {
  void reload();
});
</script>

<template>
  <SectionHead
    :title="t('webui.config.preferred.title')"
    :hint="t('webui.config.preferred.hint')"
  />
  <ThemedCard>
    <van-field
      v-model="form.path"
      :label="t('webui.config.preferred.path')"
      placeholder="/sys/.../node"
      input-align="right"
      :disabled="loading"
    />
    <van-field
      v-model="form.start"
      :label="t('webui.config.preferred.start')"
      :placeholder="t('webui.config.preferred.start_ph')"
      input-align="right"
    />
    <van-field
      v-model="form.stop"
      :label="t('webui.config.preferred.stop')"
      :placeholder="t('webui.config.preferred.stop_ph')"
      input-align="right"
    />
    <SwitchCell
      :title="t('webui.config.preferred.reassert')"
      :label="t('webui.config.preferred.reassert_label')"
      :model-value="form.reassert"
      @update:model-value="(v) => (form.reassert = v)"
    />
    <p v-if="form.mcaPath" class="hint">
      {{ t("webui.config.preferred.mca", { path: form.mcaPath }) }}
    </p>
    <div class="actions">
      <van-button
        size="small"
        type="primary"
        block
        round
        :loading="loading"
        @click="onSave"
      >
        {{ t("webui.config.preferred.save") }}
      </van-button>
      <van-button size="small" plain block round :disabled="loading" @click="onClear">
        {{ t("webui.config.preferred.clear") }}
      </van-button>
    </div>
  </ThemedCard>
</template>

<style scoped lang="scss">
.hint {
  margin: 4px var(--qsc-cell-pad-x, 16px) 8px;
  font-size: 12px;
  color: var(--qsc-text-3);
  word-break: break-all;
  line-height: 1.4;
}

.actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 8px var(--qsc-cell-pad-x, 16px) 14px;
}
</style>
