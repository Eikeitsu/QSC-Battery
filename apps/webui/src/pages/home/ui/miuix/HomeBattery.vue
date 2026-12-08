<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { useBatteryInfo } from "@/composables";

const { store, healthText, designMahText, fullMahText, sohText } = useBatteryInfo();

const { t } = useI18n();
</script>

<template>
  <section class="miuix-card miuix-batt">
    <div class="miuix-batt__row">
      <span>{{ t("webui.home.battery.title") }}</span>
      <b>{{ healthText }}</b>
    </div>
    <div class="miuix-batt__row">
      <span>{{ t("webui.home.battery.estimated_health") }}</span>
      <b>{{ sohText }}</b>
    </div>
    <div class="miuix-batt__row">
      <span>{{ t("webui.home.battery.design_capacity") }}</span>
      <b>{{ designMahText }}</b>
    </div>
    <div class="miuix-batt__row">
      <span>{{ t("webui.home.battery.full_capacity") }}</span>
      <b>{{ fullMahText }}</b>
    </div>
    <div class="miuix-batt__row">
      <span>{{ t("webui.home.battery.cycle_count") }}</span>
      <b>{{ store.status.cycleCount }}</b>
    </div>
  </section>
</template>

<style scoped lang="scss">
.miuix-batt {
  padding: 4px 0;
}

.miuix-batt__row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 13px 14px;
  font-size: 15px;
  border-bottom: 1px solid var(--qsc-hairline);

  &:last-child {
    border-bottom: none;
  }

  span {
    color: var(--qsc-text);
    flex-shrink: 0;
  }

  b {
    font-weight: 550;
    color: var(--qsc-text-2);
    text-align: right;
    font-variant-numeric: tabular-nums;
    word-break: break-all;
  }
}
</style>
