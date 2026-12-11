<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    kind?: "hero" | "sticker";
    label?: string;
  }>(),
  {
    kind: "hero",
    label: "",
  },
);

const baseURL = useRuntimeConfig().app.baseURL || "/";
const withBase = (p: string) => `${baseURL.replace(/\/$/, "")}${p}`;
</script>

<template>
  <div v-if="props.kind === 'hero'" class="inline-flex items-center gap-3 mb-2">
    <img
      :src="withBase('/icon-mark-light.png')"
      alt="QSC-Battery"
      class="w-12 h-12 rounded-xl shadow-md dark:hidden"
    />
    <img
      :src="withBase('/icon-mark.png')"
      alt="QSC-Battery"
      class="w-12 h-12 rounded-xl shadow-md hidden dark:block"
    />
    <span v-if="props.label" class="text-sm font-medium text-primary">
      {{ props.label }}
    </span>
  </div>
  <div v-else class="flex justify-center mt-6">
    <img
      :src="withBase('/brand/qsc-battery-kawaii-logo.svg')"
      alt="QSC-Battery Sticker"
      class="h-28 w-auto drop-shadow-md"
    />
  </div>
</template>
