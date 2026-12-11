<script setup lang="ts">
import type { HomeContent, HomeTheme } from "../../data/home";

defineProps<{
  copy: HomeContent["compare"];
  theme: HomeTheme;
}>();
</script>

<template>
  <section class="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
    <div class="max-w-2xl mb-8 sm:mb-10">
      <div
        class="inline-flex items-center gap-2 px-3 py-1 text-xs font-semibold tracking-wider qsc-home-pill mb-3"
        :class="theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
      >
        <span>{{ copy.eyebrow }}</span>
      </div>
      <h2 class="text-2xl sm:text-4xl font-bold tracking-tight text-highlighted">
        {{ copy.title }}
      </h2>
      <p class="mt-3 text-base sm:text-lg text-muted leading-relaxed">
        {{ copy.description }}
      </p>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-3 gap-4 sm:gap-5">
      <div
        v-for="row in copy.rows"
        :key="row.topic"
        class="qsc-home-card p-5 sm:p-6 flex flex-col justify-between gap-4"
      >
        <div class="flex items-center justify-between gap-2">
          <h3 class="text-lg font-bold text-highlighted">
            {{ row.topic }}
          </h3>
          <span
            class="text-xs font-semibold px-2.5 py-0.5 qsc-home-pill"
            :class="theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
          >
            {{ row.metric }}
          </span>
        </div>

        <div class="space-y-3">
          <div
            class="rounded-xl p-3.5 bg-rose-500/6 border border-rose-500/15 dark:bg-rose-500/10"
          >
            <div
              class="flex items-center gap-1.5 text-xs font-semibold text-rose-600 dark:text-rose-400 mb-1"
            >
              <UIcon name="i-lucide-x-circle" class="size-3.5 shrink-0" />
              <span>{{ copy.beforeLabel }}</span>
            </div>
            <p class="text-sm text-muted leading-relaxed">
              {{ row.without }}
            </p>
          </div>

          <div
            class="rounded-xl p-3.5 bg-emerald-500/8 border border-emerald-500/20 dark:bg-emerald-500/12"
          >
            <div
              class="flex items-center gap-1.5 text-xs font-semibold text-emerald-700 dark:text-emerald-300 mb-1"
            >
              <UIcon name="i-lucide-check-circle-2" class="size-3.5 shrink-0" />
              <span>{{ copy.afterLabel }}</span>
            </div>
            <p class="text-sm text-highlighted/90 leading-relaxed">
              {{ row.withQsc }}
            </p>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
