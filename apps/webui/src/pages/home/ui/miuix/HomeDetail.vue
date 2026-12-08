<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { useAppStore } from "@/stores";

const store = useAppStore();

const { t } = useI18n();
</script>

<template>
  <section class="miuix-card miuix-detail">
    <div class="miuix-detail__row">
      <span>{{ t("webui.home.metric.voltage") }}</span>
      <b>{{ store.status.voltage }} V</b>
    </div>
    <div class="miuix-detail__row">
      <span>{{ t("webui.home.metric.charging") }}</span>
      <b>{{ store.status.chargeLabel }}</b>
    </div>
    <div class="miuix-detail__row">
      <span>{{ t("webui.home.metric.current") }}</span>
      <b>{{ store.status.currentMa }} mA</b>
    </div>
    <div class="miuix-detail__row">
      <span>{{ t("webui.home.metric.version") }}</span>
      <b>{{ store.status.version }}</b>
    </div>
  </section>
</template>

<style scoped lang="scss">
.miuix-detail {
  padding: 4px 0;
}

.miuix-detail__row {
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
