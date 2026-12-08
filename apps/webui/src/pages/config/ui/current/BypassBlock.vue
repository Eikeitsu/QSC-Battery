<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import ChipGroup from "@/shared/ui/ChipGroup.vue";
import PresetValue from "@/shared/ui/PresetValue.vue";
import ScheduleEditor from "@/shared/ui/ScheduleEditor.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import { BYPASS_MODE_PRESETS, BYPASS_TEMP_PRESETS, LEVEL_PRESETS } from "@/shared";
import { useConfigFormContext } from "@/composables";

const { t } = useI18n();
const {
  store,
  bypassOn,
  onCurrentSwitch,
  onBypass,
  setCurrentLevel,
  saveSchedule,
  onSafetyTemp,
} = useConfigFormContext();
</script>

<template>
  <SwitchCell
    :title="t('webui.config.current.bypass.title')"
    :label="t('webui.config.current.bypass.label')"
    :model-value="bypassOn"
    @update:model-value="(v) => onCurrentSwitch('bypass_enable', v)"
  />
  <Transition name="cfg-reveal">
    <div v-if="bypassOn" class="reveal-block">
      <div class="block-label">{{ t("webui.config.current.bypass.mode") }}</div>
      <ChipGroup
        :options="BYPASS_MODE_PRESETS"
        :model-value="store.current.bypass_mode"
        @update:model-value="onBypass"
      />
      <p class="field-hint">
        {{ t("webui.config.current.bypass.mode_hint") }}
      </p>
      <div class="block-label">{{ t("webui.config.current.bypass.level_block") }}</div>
      <PresetValue
        :options="LEVEL_PRESETS"
        :model-value="store.current.battery_stop"
        as-number
        :label="t('webui.config.current.bypass.level')"
        :min-display="1"
        :max-display="110"
        @update:model-value="(id) => setCurrentLevel('battery_stop', id)"
      />
      <div class="block-label">{{ t("webui.config.current.bypass.temp_block") }}</div>
      <PresetValue
        :options="BYPASS_TEMP_PRESETS"
        :model-value="store.current.bypass_temp"
        as-number
        :label="t('webui.config.current.bypass.temp')"
        :min-display="1"
        :max-display="110"
        @update:model-value="(id) => setCurrentLevel('bypass_temp', id)"
      />
      <div class="block-label">{{ t("webui.config.current.bypass.schedule") }}</div>
      <ScheduleEditor
        v-model="store.current.bypass_schedule"
        :add-title="t('webui.config.current.bypass.schedule_add')"
        :edit-title="t('webui.config.current.bypass.schedule_edit')"
        @change="saveSchedule"
      />
      <p class="field-hint">
        {{ t("webui.config.current.bypass.schedule_hint") }}
      </p>
      <van-field
        v-model.number="store.current.safety_temp_max"
        type="digit"
        :label="t('webui.config.current.bypass.safety_temp')"
        placeholder="40–55"
        input-align="right"
        @change="onSafetyTemp"
      />
    </div>
  </Transition>
</template>

<style scoped lang="scss">
.reveal-block {
  overflow: hidden;
}

.block-label {
  font-size: 13px;
  color: var(--qsc-text-2);
  margin: 6px 0 2px;
}

.field-hint {
  margin: 4px 0 8px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.4;
}
</style>
