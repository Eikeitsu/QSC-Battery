<script setup lang="ts">
const { locale, locales, switchLocalePath } = useDocusI18n();

const currentLabel = computed(() => {
  if (locale.value.toLowerCase().startsWith("zh")) return "中文";
  if (locale.value.toLowerCase().startsWith("en")) return "EN";
  return locales.find((item) => item.code === locale.value)?.name || locale.value;
});
</script>

<template>
  <UPopover :content="{ align: 'end' }">
    <UButton
      color="neutral"
      variant="ghost"
      size="sm"
      icon="i-lucide-languages"
      :aria-label="currentLabel"
    >
      <span class="hidden sm:inline text-xs font-medium">
        {{ currentLabel }}
      </span>
    </UButton>

    <template #content>
      <ul class="flex flex-col p-1 min-w-32">
        <li v-for="localeItem in locales" :key="localeItem.code">
          <ULink
            class="flex items-center justify-between rounded-md py-1.5 px-2.5 gap-3 text-sm hover:bg-elevated transition-colors"
            :class="
              localeItem.code === locale ? 'text-primary font-semibold' : 'text-default'
            "
            :to="switchLocalePath(localeItem.code) as string"
            :aria-label="localeItem.name"
          >
            <span>{{ localeItem.name }}</span>
            <UIcon
              v-if="localeItem.code === locale"
              name="i-lucide-check"
              class="size-4 text-primary"
            />
          </ULink>
        </li>
      </ul>
    </template>
  </UPopover>
</template>
