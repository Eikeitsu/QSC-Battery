<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import PresetValue from "@/shared/ui/PresetValue.vue";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { TEMP_START_PRESETS, TEMP_STOP_PRESETS } from "@/shared";
import { useConfigFormContext } from "@/composables";
import ConfigBlock from "./ConfigBlock.vue";

const { store, setTemp, onSwitch } = useConfigFormContext();

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.config.temp.title')"
    :hint="t('webui.config.temp.hint')"
  />
  <ThemedCard>
    <SwitchCell
      :title="t('webui.config.temp.switch')"
      :label="store.tempPlan"
      :model-value="store.settings.temperature_switch !== '0'"
      @update:model-value="(v) => onSwitch('temperature_switch', v)"
    />
    <Transition name="cfg-reveal">
      <ConfigBlock
        v-if="store.settings.temperature_switch !== '0'"
        :label="t('webui.config.temp.stop')"
      >
        <PresetValue
          :options="TEMP_STOP_PRESETS"
          :model-value="store.settings.temperature_switch_stop"
          :label="t('webui.config.temp.stop_c')"
          :min-display="25"
          :max-display="70"
          @update:model-value="(id) => setTemp('temperature_switch_stop', id)"
        />
        <div class="block-label">{{ t("webui.config.temp.resume") }}</div>
        <PresetValue
          :options="TEMP_START_PRESETS"
          :model-value="store.settings.temperature_switch_start"
          :label="t('webui.config.temp.resume_c')"
          :min-display="25"
          :max-display="70"
          @update:model-value="(id) => setTemp('temperature_switch_start', id)"
        />
      </ConfigBlock>
    </Transition>
  </ThemedCard>
</template>

<style scoped lang="scss">
.block-label {
  font-size: 13px;
  color: var(--qsc-text-2);
  margin: 6px 0 2px;
}
</style>
