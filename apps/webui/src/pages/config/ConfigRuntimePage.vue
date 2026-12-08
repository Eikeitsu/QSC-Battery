<script setup lang="ts">
import { provideConfigForm, useThemePackClass } from "@/composables";
import { useI18n } from "@/shared/i18n";
import { lazyComponent } from "@/shared/lib/lazyComponent";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import ConfigBlock from "./ui/ConfigBlock.vue";

const AdvancedRuntimeCard = lazyComponent(() => import("./ui/AdvancedRuntimeCard.vue"));
const AdvancedBlock = lazyComponent(() => import("./ui/current/AdvancedBlock.vue"));

const { t } = useI18n();
const { packClass } = useThemePackClass();
const form = provideConfigForm();
</script>

<template>
  <div class="page" :class="packClass">
    <AdvancedRuntimeCard />
    <template v-if="form.store.currentFeature">
      <SectionHead
        :title="t('webui.config.runtime_title')"
        :hint="t('webui.config.runtime_hint')"
      />
      <ThemedCard>
        <ConfigBlock>
          <AdvancedBlock />
        </ConfigBlock>
      </ThemedCard>
    </template>
  </div>
</template>
