<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import { useAppStore } from "@/stores";

const store = useAppStore();

const { t } = useI18n();
</script>

<template>
  <SectionHead :title="t('webui.home.details.title')" />
  <section class="card">
    <div class="mini-grid">
      <div class="mini">
        <div class="mv">{{ store.status.chargeLabel }}</div>
        <div class="ml">{{ t("webui.home.metric.charge_status") }}</div>
      </div>
      <div class="mini">
        <div class="mv">{{ store.status.voltage }}</div>
        <div class="ml">{{ t("webui.home.metric.voltage_v") }}</div>
      </div>
      <div class="mini">
        <div class="mv">{{ store.status.currentMa }}</div>
        <div class="ml">{{ t("webui.home.metric.current_ma") }}</div>
      </div>
      <div class="mini">
        <div class="mv">{{ store.status.version }}</div>
        <div class="ml">{{ t("webui.home.metric.version") }}</div>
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
