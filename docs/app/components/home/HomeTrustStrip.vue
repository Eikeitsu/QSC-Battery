<script setup lang="ts">
import type { HomeTheme, HomeTrustItem } from "../../data/home";

defineProps<{
  items: HomeTrustItem[];
  theme: HomeTheme;
}>();
</script>

<template>
  <section class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
    <div class="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
      <div
        v-for="item in items"
        :key="item.code"
        class="qsc-home-card p-4 sm:p-5 flex flex-col justify-between gap-3"
      >
        <div class="flex items-center justify-between gap-2">
          <div
            class="size-9 flex items-center justify-center shrink-0"
            :class="
              theme === 'telemetry'
                ? 'rounded-md bg-teal-500/10 text-teal-600 dark:text-teal-300 border border-teal-500/20'
                : theme === 'kawaii'
                  ? 'rounded-2xl bg-pink-400/15 text-emerald-600 dark:text-emerald-300'
                  : 'rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
            "
          >
            <UIcon :name="item.icon" class="size-4.5" />
          </div>
          <span
            v-if="theme === 'telemetry'"
            class="qsc-home-mono-tag text-[11px] text-muted"
          >
            {{ item.code }}
          </span>
        </div>

        <div>
          <div class="text-xl sm:text-2xl font-bold tracking-tight text-highlighted">
            {{ item.value }}
          </div>
          <div class="mt-0.5 text-sm font-medium text-highlighted/90">
            {{ item.label }}
          </div>
          <div class="mt-1 text-xs text-muted leading-relaxed">
            {{ item.sub }}
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
