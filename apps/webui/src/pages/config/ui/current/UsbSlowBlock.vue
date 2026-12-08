<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { showToast } from "vant";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import { useConfigFormContext } from "@/composables";
import { LIMITS } from "@/shared";

const { t } = useI18n();
const { store, onCurrentSwitch } = useConfigFormContext();

const usbSlowOn = () => !!Number(store.current.usb_slow_block_enable);

async function onMinLevel() {
  const n = Number(store.current.usb_slow_block_min_level);
  const next = Math.min(
    LIMITS.usbSlowMinLevelMax,
    Math.max(LIMITS.usbSlowMinLevelMin, Number.isFinite(n) ? Math.round(n) : 10),
  );
  if (next !== n) {
    showToast(
      t("webui.config.current.usb.min_clamped", {
        min: LIMITS.usbSlowMinLevelMin,
        max: LIMITS.usbSlowMinLevelMax,
      }),
    );
  }
  store.current.usb_slow_block_min_level = next;
  await store.saveCurrent();
}
</script>

<template>
  <SwitchCell
    :title="t('webui.config.current.usb.title')"
    :label="t('webui.config.current.usb.label')"
    :model-value="usbSlowOn()"
    @update:model-value="(v) => onCurrentSwitch('usb_slow_block_enable', v)"
  />
  <Transition name="cfg-reveal">
    <div v-if="usbSlowOn()" class="reveal-block">
      <van-field
        v-model.number="store.current.usb_slow_block_min_level"
        type="digit"
        :label="t('webui.config.current.usb.min_level')"
        :placeholder="`${LIMITS.usbSlowMinLevelMin}–${LIMITS.usbSlowMinLevelMax}`"
        input-align="right"
        @change="onMinLevel"
      />
      <p class="field-hint">
        {{ t("webui.config.current.usb.min_hint") }}
      </p>
    </div>
  </Transition>
</template>

<style scoped lang="scss">
.reveal-block {
  overflow: hidden;
}

.field-hint {
  margin: 4px 0 8px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.4;
}
</style>
