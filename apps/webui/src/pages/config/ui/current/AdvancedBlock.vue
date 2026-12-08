<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "@/shared/i18n";
import CodeEditorPopup from "@/shared/ui/CodeEditorPopup.vue";
import { LIMITS } from "@/shared";
import { useConfigFormContext } from "@/composables";
import ConfigBlock from "../ConfigBlock.vue";

const { t } = useI18n();
const { store } = useConfigFormContext();
const pathEditorOpen = ref(false);

const pathText = computed({
  get: () => (store.current.battery_current || []).map(String).join("\n"),
  set: (v: string) => {
    store.current.battery_current = String(v || "")
      .split(/\r?\n/)
      .map((l) => l.trim())
      .filter(Boolean);
  },
});

async function saveAdvanced() {
  await store.saveCurrent();
}

async function onPathsConfirm(text: string) {
  pathText.value = text;
  await saveAdvanced();
}
</script>

<template>
  <ConfigBlock nested :label="t('webui.config.current.advanced.label')">
    <van-field
      v-model.number="store.current.current_reaffirm_sec"
      type="digit"
      :label="t('webui.config.current.advanced.reaffirm')"
      :placeholder="
        t('webui.config.current.advanced.reaffirm_placeholder', {
          max: LIMITS.reaffirmSecMax,
        })
      "
      input-align="right"
      @change="saveAdvanced"
    />
    <van-field
      v-model.number="store.current.current_drift_ua"
      type="digit"
      :label="t('webui.config.current.advanced.drift')"
      :placeholder="t('webui.config.current.advanced.drift_placeholder')"
      input-align="right"
      @change="saveAdvanced"
    />
    <van-field
      v-model.number="store.current.current_step_ua"
      type="digit"
      :label="t('webui.config.current.advanced.step')"
      :placeholder="t('webui.config.current.advanced.step_placeholder')"
      input-align="right"
      @change="saveAdvanced"
    />
    <van-cell
      :title="t('webui.config.current.advanced.paths')"
      :label="
        t('webui.config.current.advanced.paths_count', {
          n: (store.current.battery_current || []).length,
        })
      "
      is-link
      @click="pathEditorOpen = true"
    />
  </ConfigBlock>

  <CodeEditorPopup
    v-model:show="pathEditorOpen"
    :title="t('webui.config.current.advanced.paths')"
    :hint="t('webui.config.current.advanced.paths_hint')"
    :text="pathText"
    @confirm="onPathsConfirm"
  />
</template>
