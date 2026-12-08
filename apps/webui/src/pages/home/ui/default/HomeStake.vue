<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import { useBatteryInfo } from "@/composables";
import { useAppStore } from "@/stores";

const store = useAppStore();
const { healthText, designMahText, fullMahText, sohText } = useBatteryInfo();

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.home.battery.value_title')"
    :hint="t('webui.home.battery.value_hint')"
  />
  <section class="card stake-card">
    <div class="mini-grid">
      <div class="mini">
        <div class="mv">{{ healthText }}</div>
        <div class="ml">{{ t("webui.home.battery.health") }}</div>
      </div>
      <div class="mini">
        <div class="mv">{{ sohText }}</div>
        <div class="ml">{{ t("webui.home.battery.remaining_health") }}</div>
      </div>
      <div class="mini">
        <div class="mv">{{ fullMahText }}</div>
        <div class="ml">{{ t("webui.home.battery.full_capacity_short") }}</div>
      </div>
      <div class="mini">
        <div class="mv">{{ designMahText }}</div>
        <div class="ml">{{ t("webui.home.battery.factory_capacity") }}</div>
      </div>
      <div class="mini mini--wide">
        <div class="mv">{{ store.status.cycleCount }}</div>
        <div class="ml">{{ t("webui.home.battery.cycles") }}</div>
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
.mini-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  padding: 16px;
}

.stake-card .mini--wide {
  grid-column: 1 / -1;
}

.mini .mv {
  font-size: 18px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.mini .ml {
  font-size: 11px;
  color: var(--qsc-text-3);
  margin-top: 2px;
}
</style>
