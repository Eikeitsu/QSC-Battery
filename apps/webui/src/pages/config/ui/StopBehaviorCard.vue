<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import ScheduleEditor from "@/shared/ui/ScheduleEditor.vue";
import { useConfigFormContext } from "@/composables";
import ConfigBlock from "./ConfigBlock.vue";

const { t } = useI18n();
const { store, onSwitch, saveNotifyQuietSchedule } = useConfigFormContext();
const notifyDetailOpen = ref<string[]>([]);
const lowBattOpen = ref<string[]>([]);

async function setLowBatt(
  key:
    | "low_batt_warn"
    | "low_batt_shutdown"
    | "low_batt_shutdown_delay_sec"
    | "low_batt_shutdown_min_uptime_sec"
    | "low_batt_temp_shutdown",
  raw: string,
) {
  store.settings[key] = raw;
  await store.saveSettings();
}

function applyLowBattSuggested() {
  store.settings.low_batt_warn = "15";
  store.settings.low_batt_shutdown = "5";
  store.settings.low_batt_temp_shutdown = "55";
  store.settings.low_batt_shutdown_delay_sec = "60";
  store.settings.low_batt_shutdown_min_uptime_sec = "900";
  void store.saveSettings();
}

const holdOptions = computed(() => [
  { name: t("webui.config.stop.off"), value: "0" },
  { name: t("webui.common.auto"), value: "auto" },
  { name: t("webui.config.stop.on"), value: "1" },
]);

const notifyOn = computed(() => store.settings.notify_charge_event === "1");

const kindSet = computed(() => {
  const raw = String(store.settings.notify_charge_kinds || "stop,resume,fail");
  return new Set(
    raw
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean),
  );
});

async function onHoldChange(v: string) {
  store.settings.stop_hold_wakelock = v;
  await store.saveSettings();
}

async function toggleKind(kind: "stop" | "resume" | "fail", on: boolean) {
  const next = new Set(kindSet.value);
  if (on) next.add(kind);
  else next.delete(kind);
  if (!next.size) {
    next.add(kind);
  }
  store.settings.notify_charge_kinds = ["stop", "resume", "fail"]
    .filter((k) => next.has(k))
    .join(",");
  await store.saveSettings();
}
</script>

<template>
  <SectionHead
    :title="t('webui.config.stop.title')"
    :hint="t('webui.config.stop.hint')"
  />
  <ThemedCard>
    <van-cell
      :title="t('webui.config.stop.hold')"
      :label="t('webui.config.stop.hold_label')"
    >
      <template #value>
        <van-radio-group
          :model-value="store.settings.stop_hold_wakelock"
          direction="horizontal"
          @update:model-value="onHoldChange"
        >
          <van-radio
            v-for="opt in holdOptions"
            :key="opt.value"
            :name="opt.value"
            icon-size="16px"
          >
            {{ opt.name }}
          </van-radio>
        </van-radio-group>
      </template>
    </van-cell>
    <SwitchCell
      :title="t('webui.config.stop.power_reset')"
      :label="t('webui.config.stop.power_reset_label')"
      :model-value="store.settings.power_reset === '1'"
      @update:model-value="(v) => onSwitch('power_reset', v)"
    />
    <SwitchCell
      :title="t('webui.config.stop.unplug_restore')"
      :label="t('webui.config.stop.unplug_restore_label')"
      :model-value="store.settings.unplug_restore !== '0'"
      @update:model-value="(v) => onSwitch('unplug_restore', v)"
    />
    <SwitchCell
      :title="t('webui.config.stop.compat')"
      :label="t('webui.config.stop.compat_label')"
      :model-value="store.settings.compatibility_mode === '1'"
      @update:model-value="(v) => onSwitch('compatibility_mode', v)"
    />
    <SwitchCell
      :title="t('webui.config.stop.notify')"
      :label="t('webui.config.stop.notify_label')"
      :model-value="notifyOn"
      @update:model-value="(v) => onSwitch('notify_charge_event', v)"
    />
    <SwitchCell
      :title="t('webui.config.stop.notify_power')"
      :label="t('webui.config.stop.notify_power_label')"
      :model-value="store.settings.notify_power_status === '1'"
      @update:model-value="(v) => onSwitch('notify_power_status', v)"
    />
    <van-collapse v-if="notifyOn" v-model="notifyDetailOpen" accordion>
      <van-collapse-item name="notify" :title="t('webui.config.stop.notify_detail')">
        <SwitchCell
          :title="t('webui.config.stop.notify_stop')"
          :model-value="kindSet.has('stop')"
          @update:model-value="(v) => toggleKind('stop', v)"
        />
        <SwitchCell
          :title="t('webui.config.stop.notify_resume')"
          :model-value="kindSet.has('resume')"
          @update:model-value="(v) => toggleKind('resume', v)"
        />
        <SwitchCell
          :title="t('webui.config.stop.notify_fail')"
          :label="t('webui.config.stop.notify_fail_label')"
          :model-value="kindSet.has('fail')"
          @update:model-value="(v) => toggleKind('fail', v)"
        />
        <ConfigBlock :label="t('webui.config.stop.quiet')">
          <p class="field-hint">{{ t("webui.config.stop.quiet_hint") }}</p>
          <ScheduleEditor
            v-model="store.notifyQuietSchedule"
            :add-title="t('webui.config.stop.quiet_add')"
            :edit-title="t('webui.config.stop.quiet_edit')"
            @change="saveNotifyQuietSchedule"
          />
        </ConfigBlock>
      </van-collapse-item>
    </van-collapse>
    <van-collapse v-model="lowBattOpen" accordion>
      <van-collapse-item name="lowbatt" :title="t('webui.config.stop.lowbatt')">
        <p class="field-hint">
          {{ t("webui.config.stop.lowbatt_hint") }}
        </p>
        <van-cell
          :title="t('webui.config.stop.lowbatt_fill')"
          is-link
          @click="applyLowBattSuggested"
        />
        <van-field
          :model-value="store.settings.low_batt_warn"
          type="digit"
          :label="t('webui.config.stop.lowbatt_warn')"
          :placeholder="t('webui.config.stop.lowbatt_warn_ph')"
          input-align="right"
          @update:model-value="(v) => (store.settings.low_batt_warn = String(v ?? '0'))"
          @change="setLowBatt('low_batt_warn', store.settings.low_batt_warn)"
        />
        <van-field
          :model-value="store.settings.low_batt_shutdown"
          type="digit"
          :label="t('webui.config.stop.lowbatt_shutdown')"
          :placeholder="t('webui.config.stop.lowbatt_shutdown_ph')"
          input-align="right"
          @update:model-value="
            (v) => (store.settings.low_batt_shutdown = String(v ?? '0'))
          "
          @change="setLowBatt('low_batt_shutdown', store.settings.low_batt_shutdown)"
        />
        <van-field
          :model-value="store.settings.low_batt_temp_shutdown"
          type="digit"
          :label="t('webui.config.stop.lowbatt_temp')"
          :placeholder="t('webui.config.stop.lowbatt_temp_ph')"
          input-align="right"
          @update:model-value="
            (v) => (store.settings.low_batt_temp_shutdown = String(v ?? '0'))
          "
          @change="
            setLowBatt('low_batt_temp_shutdown', store.settings.low_batt_temp_shutdown)
          "
        />
        <van-field
          :model-value="store.settings.low_batt_shutdown_delay_sec"
          type="digit"
          :label="t('webui.config.stop.lowbatt_delay')"
          :placeholder="t('webui.config.stop.lowbatt_delay_ph')"
          input-align="right"
          @update:model-value="
            (v) => (store.settings.low_batt_shutdown_delay_sec = String(v ?? '60'))
          "
          @change="
            setLowBatt(
              'low_batt_shutdown_delay_sec',
              store.settings.low_batt_shutdown_delay_sec,
            )
          "
        />
        <van-field
          :model-value="store.settings.low_batt_shutdown_min_uptime_sec"
          type="digit"
          :label="t('webui.config.stop.lowbatt_uptime')"
          :placeholder="t('webui.config.stop.lowbatt_uptime_ph')"
          input-align="right"
          @update:model-value="
            (v) => (store.settings.low_batt_shutdown_min_uptime_sec = String(v ?? '900'))
          "
          @change="
            setLowBatt(
              'low_batt_shutdown_min_uptime_sec',
              store.settings.low_batt_shutdown_min_uptime_sec,
            )
          "
        />
        <p class="field-hint">
          {{ t("webui.config.stop.lowbatt_footer") }}
        </p>
      </van-collapse-item>
    </van-collapse>
  </ThemedCard>
</template>

<style scoped lang="scss">
.field-hint {
  margin: 0 0 8px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.4;
  padding: 0 var(--qsc-cell-pad-x, 4px);
}

:deep(.van-collapse-item__content) {
  padding: 0;
}
</style>
