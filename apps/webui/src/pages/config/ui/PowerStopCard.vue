<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { computed, watch } from "vue";
import { showToast } from "vant";
import ChipGroup from "@/shared/ui/ChipGroup.vue";
import PresetValue from "@/shared/ui/PresetValue.vue";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import ScheduleEditor from "@/shared/ui/ScheduleEditor.vue";
import { POWER_START_PRESETS, POWER_STOP_PRESETS } from "@/shared";
import { useConfigFormContext } from "@/composables";
import ConfigBlock from "./ConfigBlock.vue";

const { t } = useI18n();
const { store, setPower, onSwitch, savePowerStopSchedule } = useConfigFormContext();

const stopIsFull = computed(() => String(store.settings.power_stop) === "100");
const chargeFullOn = computed(
  () => store.settings.charge_full === "1" && stopIsFull.value,
);

const modeChipOptions = [
  { id: "auto", l: t("webui.common.auto") },
  { id: "current", l: t("webui.home.metric.current") },
  { id: "time", l: t("webui.common.time") },
];

const modeHint = computed(() => {
  switch (store.settings.charge_full_mode) {
    case "time":
      return t("webui.config.power.full_mode_time");
    case "current":
      return t("webui.config.power.full_mode_current");
    default:
      return t("webui.config.power.full_mode_auto");
  }
});

async function setPowerStop(id: string | number) {
  await setPower("power_stop", String(id));
  if (String(id) !== "100" && store.settings.charge_full === "1") {
    store.settings.charge_full = "0";
    await store.saveSettings();
    showToast(t("webui.config.power.full_disabled"));
  }
}

async function onChargeFull(on: boolean) {
  if (on && !stopIsFull.value) {
    showToast(t("webui.config.power.full_requires_100"));
    return;
  }
  await onSwitch("charge_full", on);
}

async function onModeChange(v: string | number) {
  const mode = String(v);
  store.settings.charge_full_mode =
    mode === "time" || mode === "current" || mode === "auto" ? mode : "auto";
  await store.saveSettings();
}

watch(stopIsFull, async (ok) => {
  if (!ok && store.settings.charge_full === "1") {
    store.settings.charge_full = "0";
    await store.saveSettings();
  }
});
</script>

<template>
  <SectionHead
    :title="t('webui.config.power.title')"
    :hint="t('webui.config.power.hint')"
  />
  <ThemedCard>
    <ConfigBlock :label="t('webui.config.power.stop_plan', { plan: store.powerPlan })">
      <PresetValue
        :options="POWER_STOP_PRESETS"
        :model-value="store.settings.power_stop"
        :label="t('webui.config.power.stop_percent')"
        :placeholder="t('webui.config.power.stop_placeholder')"
        :min-display="1"
        :max-display="110"
        @update:model-value="setPowerStop"
      />
      <div class="block-label">{{ t("webui.config.power.resume") }}</div>
      <PresetValue
        :options="POWER_START_PRESETS"
        :model-value="store.settings.power_start"
        :label="t('webui.config.power.resume_percent')"
        :placeholder="t('webui.config.power.resume_placeholder')"
        :min-display="1"
        :max-display="100"
        @update:model-value="(id) => setPower('power_start', id)"
      />
      <van-field
        v-model="store.settings.power_stop_time"
        type="digit"
        :label="t('webui.config.power.delay_seconds')"
        placeholder="1–120"
        input-align="right"
        :disabled="chargeFullOn"
        @change="store.saveSettings()"
      />
      <p v-if="chargeFullOn" class="field-hint">
        {{ t("webui.config.power.delay_disabled") }}
      </p>
    </ConfigBlock>
    <ConfigBlock :label="t('webui.config.power.schedule')">
      <p class="field-hint">{{ t("webui.config.power.schedule_hint") }}</p>
      <ScheduleEditor
        v-model="store.powerStopSchedule"
        :add-title="t('webui.config.power.schedule_add')"
        :edit-title="t('webui.config.power.schedule_edit')"
        @change="savePowerStopSchedule"
      />
    </ConfigBlock>
    <SwitchCell
      :title="t('webui.config.power.full_stop')"
      :label="
        stopIsFull
          ? t('webui.config.power.full_hint_enabled')
          : t('webui.config.power.full_hint_disabled')
      "
      :model-value="chargeFullOn"
      :disabled="!stopIsFull"
      @update:model-value="onChargeFull"
    />
    <template v-if="chargeFullOn">
      <div class="trickle-block">
        <div class="trickle-title">{{ t("webui.config.power.trickle_mode") }}</div>
        <p class="field-hint">{{ modeHint }}</p>
        <ChipGroup
          :options="modeChipOptions"
          :model-value="store.settings.charge_full_mode || 'auto'"
          @update:model-value="onModeChange"
        />
      </div>
    </template>
  </ThemedCard>
</template>

<style scoped lang="scss">
.block-label {
  font-size: 13px;
  color: var(--qsc-text-2);
  margin: 6px 0 2px;
}

.field-hint {
  margin: 0 0 8px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.4;
  padding: 0 var(--qsc-cell-pad-x, 4px);
}

.trickle-block {
  padding: 4px var(--qsc-cell-pad-x, 16px) 4px;
}

.trickle-title {
  font-size: 15px;
  font-weight: 500;
  color: var(--qsc-text);
  margin-bottom: 2px;
}
</style>
