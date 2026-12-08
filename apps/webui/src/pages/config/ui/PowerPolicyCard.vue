<script setup lang="ts">
import { computed } from "vue";
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import ScheduleEditor from "@/shared/ui/ScheduleEditor.vue";
import ConfigBlock from "./ConfigBlock.vue";
import { useConfigFormContext } from "@/composables";

const { t } = useI18n();
const { store, onSwitch, saveNightSchedule } = useConfigFormContext();

async function persist() {
  await store.saveSettings(false);
}

async function onNightSaver(on: boolean) {
  await onSwitch("night_saver", on);
  if (on && !store.nightSchedule.length) {
    store.nightSchedule = ["23:00-07:00"];
    await saveNightSchedule(false);
  }
}

const profile = computed({
  get: () => store.settings.power_profile || "balanced",
  set: (v: string) => {
    store.settings.power_profile = v;
    if (v === "aggressive") {
      store.settings.loop_interval_idle_native_sec = "3600";
      store.settings.deep_idle_sec = "7200";
      store.settings.heartbeat_sec = "1800";
    } else if (v === "balanced") {
      store.settings.loop_interval_idle_native_sec = "1800";
      store.settings.deep_idle_sec = "3600";
      store.settings.heartbeat_sec = "600";
    }
    void persist();
  },
});

const customOpen = computed(() => store.settings.power_profile === "custom");
</script>

<template>
  <SectionHead
    :title="t('webui.config.policy.title')"
    :hint="t('webui.config.policy.hint')"
  />
  <ThemedCard>
    <SwitchCell
      :title="t('webui.config.policy.saver')"
      :label="t('webui.config.policy.saver_label')"
      :model-value="store.settings.power_saver !== '0'"
      @update:model-value="(v) => onSwitch('power_saver', v)"
    />

    <div class="profile-row">
      <span class="label">{{ t("webui.config.policy.profile") }}</span>
      <van-radio-group v-model="profile" direction="horizontal">
        <van-radio name="balanced">{{ t("webui.config.policy.balanced") }}</van-radio>
        <van-radio name="aggressive">{{ t("webui.config.policy.aggressive") }}</van-radio>
        <van-radio name="custom">{{ t("webui.config.policy.custom") }}</van-radio>
      </van-radio-group>
    </div>
    <p class="hint">
      {{ t("webui.config.policy.profile_hint") }}
    </p>

    <SwitchCell
      :title="t('webui.config.policy.screen_off')"
      :label="t('webui.config.policy.screen_off_label')"
      :model-value="store.settings.screen_off_saver !== '0'"
      @update:model-value="(v) => onSwitch('screen_off_saver', v)"
    />
    <SwitchCell
      :title="t('webui.config.policy.night')"
      :label="t('webui.config.policy.night_label')"
      :model-value="store.settings.night_saver === '1'"
      @update:model-value="onNightSaver"
    />
    <template v-if="store.settings.night_saver === '1'">
      <ConfigBlock
        :label="t('webui.config.policy.night_schedule')"
        :hint="t('webui.config.policy.night_schedule_hint')"
      >
        <ScheduleEditor
          v-model="store.nightSchedule"
          :add-title="t('webui.config.policy.night_add')"
          :edit-title="t('webui.config.policy.night_edit')"
          @change="saveNightSchedule"
        />
      </ConfigBlock>
    </template>
    <SwitchCell
      :title="t('webui.config.policy.deep')"
      :label="t('webui.config.policy.deep_label')"
      :model-value="store.settings.deep_idle_enable !== '0'"
      @update:model-value="(v) => onSwitch('deep_idle_enable', v)"
    />
    <SwitchCell
      :title="t('webui.config.policy.description')"
      :label="t('webui.config.policy.description_label')"
      :model-value="store.settings.description_enable !== '0'"
      @update:model-value="(v) => onSwitch('description_enable', v)"
    />

    <template v-if="customOpen || store.settings.deep_idle_enable !== '0'">
      <van-field
        v-model="store.settings.deep_after_sec"
        type="digit"
        :label="t('webui.config.policy.deep_after')"
        :placeholder="t('webui.config.policy.deep_after_ph')"
        input-align="right"
        @change="persist"
      />
      <van-field
        v-model="store.settings.deep_idle_sec"
        type="digit"
        :label="t('webui.config.policy.deep_idle')"
        placeholder="60–14400"
        input-align="right"
        @change="persist"
      />
      <van-field
        v-model="store.settings.heartbeat_sec"
        type="digit"
        :label="t('webui.config.policy.heartbeat')"
        placeholder="60–3600"
        input-align="right"
        @change="persist"
      />
    </template>

    <van-collapse v-if="customOpen" :model-value="['custom']">
      <van-collapse-item name="custom" :title="t('webui.config.policy.custom_intervals')">
        <van-field
          v-model="store.settings.loop_interval_idle_sec"
          type="digit"
          :label="t('webui.config.policy.idle_sec')"
          input-align="right"
          @change="persist"
        />
        <van-field
          v-model="store.settings.loop_interval_idle_native_sec"
          type="digit"
          :label="t('webui.config.policy.idle_native')"
          input-align="right"
          @change="persist"
        />
        <van-field
          v-model="store.settings.loop_interval_plugged_sec"
          type="digit"
          :label="t('webui.config.policy.plugged_sec')"
          input-align="right"
          @change="persist"
        />
        <van-field
          v-model="store.settings.loop_interval_plugged_native_sec"
          type="digit"
          :label="t('webui.config.policy.plugged_native')"
          input-align="right"
          @change="persist"
        />
        <van-field
          v-model="store.settings.loop_interval_sec"
          type="digit"
          :label="t('webui.config.policy.near_sec')"
          input-align="right"
          @change="persist"
        />
        <van-field
          v-model="store.settings.loop_interval_maintain_sec"
          type="digit"
          :label="t('webui.config.policy.maintain')"
          :placeholder="t('webui.config.policy.maintain_ph')"
          input-align="right"
          @change="persist"
        />
        <van-field
          v-model="store.settings.loop_interval_near_window"
          type="digit"
          :label="t('webui.config.policy.near_window')"
          input-align="right"
          @change="persist"
        />
      </van-collapse-item>
    </van-collapse>

    <p class="hint">
      {{ t("webui.config.policy.footer") }}
    </p>
  </ThemedCard>
</template>

<style scoped>
.profile-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
}

.profile-row .label {
  font-size: 14px;
  color: var(--van-text-color);
}

.hint {
  margin: 0 16px 12px;
  font-size: 12px;
  color: var(--van-text-color-2);
  line-height: 1.45;
}
</style>
