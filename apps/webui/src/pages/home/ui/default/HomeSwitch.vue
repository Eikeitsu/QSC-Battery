<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import { useAppStore } from "@/stores";

const store = useAppStore();

const { t } = useI18n();
</script>

<template>
  <section class="card switch-card">
    <SwitchCell
      :title="t('webui.home.module_switch')"
      :label="t('webui.home.module_switch_hint')"
      :model-value="store.status.moduleOn"
      @update:model-value="store.toggleModule"
    />
  </section>
</template>

<style scoped lang="scss">
.switch-card {
  margin-top: 12px;
}
</style>
