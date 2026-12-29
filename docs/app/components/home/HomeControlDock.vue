<script setup lang="ts">
import type { HomeContent, HomeMode, HomeTheme } from "../../data/home";

defineProps<{
  theme: HomeTheme;
  mode: HomeMode;
  copy: HomeContent["dock"];
}>();

const emit = defineEmits<{
  "update:theme": [value: HomeTheme];
  "update:mode": [value: HomeMode];
}>();

const themeOrder: HomeTheme[] = ["organic", "telemetry", "kawaii"];
const modeOrder: HomeMode[] = ["full", "compact"];
</script>

<template>
  <div
    class="qsc-home-card mx-auto flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 px-3.5 py-2.5 sm:px-4"
  >
    <div
      role="radiogroup"
      :aria-label="copy.themeLabel"
      class="flex items-center gap-1.5 overflow-x-auto"
    >
      <span
        class="hidden md:inline-flex items-center text-xs font-medium text-muted pr-1.5 shrink-0"
        :class="theme === 'telemetry' ? 'qsc-home-mono-tag uppercase' : ''"
      >
        {{ copy.themeLabel }}
      </span>
      <button
        v-for="item in themeOrder"
        :key="item"
        type="button"
        role="radio"
        class="inline-flex min-h-11 items-center gap-1.5 px-3 py-2 text-xs sm:text-sm font-medium transition-all shrink-0 cursor-pointer"
        :class="[
          theme === 'telemetry' ? 'rounded-md' : 'rounded-full',
          theme === item
            ? 'bg-emerald-600 text-white shadow-sm dark:bg-emerald-500 dark:text-stone-950'
            : 'text-muted hover:text-highlighted hover:bg-stone-200/60 dark:hover:bg-stone-800/70',
        ]"
        :aria-checked="theme === item"
        @click="emit('update:theme', item)"
      >
        <UIcon :name="copy.themes[item].icon" class="size-3.5 shrink-0" />
        <span class="hidden sm:inline">{{ copy.themes[item].label }}</span>
        <span class="sm:hidden">{{ copy.themes[item].short }}</span>
      </button>
    </div>

    <div
      class="hidden sm:block h-5 w-px bg-stone-200 dark:bg-stone-700/80 shrink-0"
    ></div>

    <div
      role="radiogroup"
      :aria-label="copy.modeLabel"
      class="flex items-center justify-between sm:justify-end gap-1.5"
    >
      <span
        class="inline-flex md:inline-flex items-center text-xs font-medium text-muted pr-1 shrink-0"
        :class="theme === 'telemetry' ? 'qsc-home-mono-tag uppercase' : ''"
      >
        {{ copy.modeLabel }}
      </span>
      <div class="inline-flex items-center gap-1">
        <button
          v-for="item in modeOrder"
          :key="item"
          type="button"
          role="radio"
          class="inline-flex min-h-11 items-center gap-1.5 px-2.5 py-2 text-xs sm:text-sm font-medium transition-all shrink-0 cursor-pointer"
          :class="[
            theme === 'telemetry' ? 'rounded-md' : 'rounded-full',
            mode === item
              ? 'bg-stone-900 text-white dark:bg-stone-100 dark:text-stone-950 shadow-sm'
              : 'text-muted hover:text-highlighted hover:bg-stone-200/60 dark:hover:bg-stone-800/70',
          ]"
          :aria-checked="mode === item"
          @click="emit('update:mode', item)"
        >
          <UIcon :name="copy.modes[item].icon" class="size-3.5 shrink-0" />
          <span>{{ copy.modes[item].label }}</span>
          <span class="text-[11px] opacity-75 hidden md:inline">
            {{ copy.modes[item].badge }}
          </span>
        </button>
      </div>
    </div>
  </div>
</template>
