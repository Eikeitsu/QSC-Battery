<script setup lang="ts">
import type { HomeContent, HomeTheme } from "../../data/home";

defineProps<{
  copy: HomeContent["steps"];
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

    <div class="grid grid-cols-1 md:grid-cols-3 gap-4 sm:gap-5">
      <div
        v-for="item in copy.items"
        :key="item.step"
        class="qsc-home-card qsc-home-card-interactive p-5 sm:p-6 flex flex-col justify-between gap-5"
      >
        <div>
          <div class="flex items-center justify-between gap-2 mb-4">
            <span
              class="qsc-home-mono-tag text-2xl font-bold text-emerald-600/80 dark:text-emerald-400/80"
            >
              {{ item.step }}
            </span>
            <div
              class="size-10 flex items-center justify-center"
              :class="
                theme === 'telemetry'
                  ? 'rounded-md bg-teal-500/12 text-teal-600 dark:text-teal-300 border border-teal-500/20'
                  : 'rounded-xl bg-emerald-500/12 text-emerald-600 dark:text-emerald-400'
              "
            >
              <UIcon :name="item.icon" class="size-5" />
            </div>
          </div>

          <h3 class="text-lg font-bold text-highlighted">
            {{ item.title }}
          </h3>
          <p class="mt-2 text-sm text-muted leading-relaxed">
            {{ item.description }}
          </p>
        </div>

        <div>
          <UButton
            :to="item.to"
            size="sm"
            color="neutral"
            variant="soft"
            trailing-icon="i-lucide-arrow-right"
          >
            {{ item.action }}
          </UButton>
        </div>
      </div>
    </div>
  </section>
</template>
