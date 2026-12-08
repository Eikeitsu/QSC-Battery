<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { computed, onMounted, ref } from "vue";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { useConfigFormContext } from "@/composables";
import * as api from "@/shared/api";

const { store, onSwitch } = useConfigFormContext();
const compatHint = ref("");
/** 冷门项默认收起 */
const nicheOpen = ref<string[]>([]);
/** 重新打开曲线后提示一次：采样不会跟着自动打开，由用户决定 */
const chartJustEnabled = ref(false);

const samplingLabel = computed(() =>
  store.settings.chart_show === "0"
    ? t("webui.config.runtime.sampling_chart_off")
    : t("webui.config.runtime.sampling_hint"),
);

const samplingHint = computed(() => {
  if (store.settings.chart_show === "0") return "";
  if (!chartJustEnabled.value) return "";
  if (store.settings.history_enable === "1") return "";
  return t("webui.config.runtime.sampling_reenabled");
});

async function setChartShow(show: boolean) {
  store.settings.chart_show = show ? "1" : "0";
  // 关闭曲线时连采样一起停，避免"看不见还在写盘"；重新打开不自动开采样
  if (!show) store.settings.history_enable = "0";
  chartJustEnabled.value = show;
  await store.saveSettings();
}

const wirelessIgnore = computed(() => store.settings.wireless_policy === "ignore");

async function setWireless(ignore: boolean) {
  store.settings.wireless_policy = ignore ? "ignore" : "same";
  await store.saveSettings();
}

async function saveField() {
  await store.saveSettings();
}

onMounted(async () => {
  compatHint.value = await api.loadCompatHint();
});

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.config.runtime.title')"
    :hint="t('webui.config.runtime.hint')"
  />
  <ThemedCard>
    <van-cell
      v-if="compatHint"
      :title="t('webui.config.runtime.other_module')"
      :label="t('webui.config.runtime.compat_hint', { hint: compatHint })"
      is-link
      @click="onSwitch('compatibility_mode', true)"
    />
    <SwitchCell
      :title="t('webui.config.runtime.chart')"
      :label="t('webui.config.runtime.chart_hint')"
      :model-value="store.settings.chart_show !== '0'"
      @update:model-value="setChartShow"
    />
    <SwitchCell
      :title="t('webui.config.runtime.sampling')"
      :label="samplingLabel"
      :model-value="store.settings.history_enable === '1'"
      :disabled="store.settings.chart_show === '0'"
      @update:model-value="(v) => onSwitch('history_enable', v)"
    />
    <p v-if="samplingHint" class="warn">{{ samplingHint }}</p>
    <van-field
      v-if="store.settings.history_enable === '1'"
      v-model="store.settings.history_interval_sec"
      type="digit"
      :label="t('webui.config.runtime.interval')"
      placeholder="15–600"
      input-align="right"
      @change="saveField"
    />

    <van-collapse v-model="nicheOpen" accordion>
      <van-collapse-item name="niche" :title="t('webui.config.runtime.experimental')">
        <p class="warn">
          {{ t("webui.config.runtime.experimental_hint") }}
        </p>
        <van-field
          v-model="store.settings.switch_verify_sec"
          type="digit"
          :label="t('webui.config.runtime.verify_wait')"
          :placeholder="t('webui.config.runtime.seconds_0_5')"
          input-align="right"
          @change="saveField"
        />
        <SwitchCell
          :title="t('webui.config.runtime.blind_write')"
          :label="t('webui.config.runtime.blind_write_hint')"
          :model-value="store.settings.switch_batch_blind !== '0'"
          @update:model-value="(v) => onSwitch('switch_batch_blind', v)"
        />
        <SwitchCell
          :title="t('webui.config.runtime.hard_verify')"
          :label="t('webui.config.runtime.hard_verify_hint')"
          :model-value="store.settings.switch_hard_verify === '1'"
          @update:model-value="(v) => onSwitch('switch_hard_verify', v)"
        />
        <SwitchCell
          :title="t('webui.config.runtime.ignore_wireless')"
          :label="t('webui.config.runtime.ignore_wireless_hint')"
          :model-value="wirelessIgnore"
          @update:model-value="setWireless"
        />
        <SwitchCell
          :title="t('webui.config.runtime.app_stop')"
          :label="t('webui.config.runtime.app_stop_hint')"
          :model-value="store.settings.app_stop === '1'"
          @update:model-value="(v) => onSwitch('app_stop', v)"
        />
        <van-field
          v-if="store.settings.app_stop === '1'"
          v-model="store.settings.app_stop_list"
          rows="2"
          autosize
          type="textarea"
          :label="t('webui.config.runtime.packages')"
          :placeholder="t('webui.config.runtime.packages_hint')"
          @change="saveField"
        />
      </van-collapse-item>
    </van-collapse>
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

:deep(.van-collapse-item__content) {
  padding: 0;
}

:deep(.van-cell) {
  background: transparent;
}
</style>
