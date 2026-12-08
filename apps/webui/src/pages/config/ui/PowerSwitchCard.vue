<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "@/shared/i18n";
import { showConfirmDialog } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import CodeEditorPopup from "@/shared/ui/CodeEditorPopup.vue";
import { highlightPowerSwitch } from "@/shared";
import { looksLikePolicySwitch } from "@/shared/lib/policySwitch";
import { useConfigFormContext } from "@/composables";

const { t } = useI18n();
const { powerSwitchText, savePowerSwitches } = useConfigFormContext();
const editorOpen = ref(false);

const previewHtml = computed(() => highlightPowerSwitch(powerSwitchText.value));
const empty = computed(() => !String(powerSwitchText.value || "").trim());
const tapY = ref(0);
const policyWarn = computed(() =>
  String(powerSwitchText.value || "")
    .split(/\r?\n/)
    .some((l) => looksLikePolicySwitch(l)),
);

function onPreviewClick(e: MouseEvent) {
  if (Math.abs(e.clientY - tapY.value) > 8) return;
  editorOpen.value = true;
}

async function onConfirm(text: string) {
  const hasPolicy = String(text || "")
    .split(/\r?\n/)
    .some((l) => looksLikePolicySwitch(l));
  if (hasPolicy) {
    try {
      await showConfirmDialog({
        title: t("webui.config.power_switch.policy_title"),
        message: t("webui.config.power_switch.policy_message"),
      });
    } catch {
      return;
    }
  }
  powerSwitchText.value = text;
  await savePowerSwitches();
}
</script>

<template>
  <SectionHead
    :title="t('webui.config.power_switch.title')"
    :hint="t('webui.config.power_switch.hint')"
  />
  <ThemedCard>
    <div
      class="preview"
      role="button"
      tabindex="0"
      @pointerdown="tapY = $event.clientY"
      @click="onPreviewClick"
      @keydown.enter.prevent="editorOpen = true"
    >
      <!-- eslint-disable-next-line vue/no-v-html -->
      <pre v-if="!empty" class="preview-code qsc-code" v-html="previewHtml"></pre>
      <span v-else class="ph">/sys/.../node start=1 stop=0</span>
      <span class="preview-tag">{{ t("webui.config.power_switch.edit") }}</span>
    </div>
    <p class="field-hint pad-x">
      {{ t("webui.config.power_switch.format") }}
    </p>
    <p v-if="policyWarn" class="field-hint pad-x warn">
      {{ t("webui.config.power_switch.policy_warn") }}
    </p>
    <p class="field-hint pad-x warn">
      {{ t("webui.config.power_switch.upgrade_warn") }}
    </p>
  </ThemedCard>

  <CodeEditorPopup
    v-model:show="editorOpen"
    :title="t('webui.config.power_switch.title')"
    :hint="t('webui.config.power_switch.editor_hint')"
    :text="powerSwitchText"
    :highlight="highlightPowerSwitch"
    @confirm="onConfirm"
  />
</template>

<style scoped lang="scss">
.preview {
  position: relative;
  width: 100%;
  margin: 4px 0 0;
  padding: 10px 16px 28px;
  min-height: 7.5em;
  max-height: 7.5em;
  overflow-x: hidden;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
  color: var(--qsc-text);
  cursor: pointer;
  box-sizing: border-box;
}

.preview-code {
  margin: 0;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 13px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}

.ph {
  color: var(--qsc-text-3);
  font-size: 14px;
  line-height: 1.5;
}

.preview-tag {
  position: absolute;
  right: 12px;
  bottom: 6px;
  font-size: 11px;
  color: var(--qsc-primary);
  pointer-events: none;
}

.field-hint {
  margin: 4px 0 8px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.4;
}

.field-hint.warn {
  color: var(--van-warning-color, #ff976a);
}

.pad-x {
  padding: 0 var(--qsc-cell-pad-x, 16px) 12px;
}
</style>
