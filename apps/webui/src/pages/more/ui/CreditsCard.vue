<script setup lang="ts">
import { computed } from "vue";
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { CREDITS } from "@/shared";
import { useAboutActions } from "../composables/useAboutActions";

const { t } = useI18n();
const { open } = useAboutActions();

const items = computed(() =>
  CREDITS.map((item) => ({
    ...item,
    role: t(item.roleKey),
  })),
);
</script>

<template>
  <SectionHead :title="t('webui.more.credits.title')" />
  <ThemedCard>
    <van-cell
      v-for="item in items"
      :key="item.url"
      :title="item.name"
      :label="item.role"
      is-link
      @click="open(item.url)"
    />
  </ThemedCard>
</template>
