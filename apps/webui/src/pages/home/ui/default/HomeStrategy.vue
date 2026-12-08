<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import { useStrategyRows } from "@/composables";

defineEmits<{
  openConfig: [];
}>();

const rows = useStrategyRows();

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.home.strategy.title')"
    :hint="t('webui.home.strategy.hint')"
  />
  <section class="card strategy" @click="$emit('openConfig')">
    <div v-for="row in rows" :key="row.id" class="strategy-row">
      <span class="k">{{ row.label }}</span>
      <span class="v">{{ row.value }}</span>
    </div>
    <div class="go">{{ t("webui.home.strategy.open") }}</div>
  </section>
</template>

<style scoped lang="scss">
.strategy {
  padding: 6px 4px 10px;
  cursor: pointer;

  &:active {
    transform: scale(0.985);
    background: var(--qsc-press);
  }
}

.strategy-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  font-size: 13px;
}

.strategy-row .k {
  color: var(--qsc-text-2);
  flex-shrink: 0;
}

.strategy-row .v {
  color: var(--qsc-text);
  text-align: right;
  font-weight: 550;
}

.go {
  padding: 4px 14px 6px;
  font-size: 12px;
  font-weight: 650;
  color: var(--qsc-primary);
}
</style>
