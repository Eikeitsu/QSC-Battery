<script setup lang="ts">
import type { HomeContent, HomeTheme } from "../../data/home";

defineProps<{
  copy: HomeContent["bento"];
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

    <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-12 gap-4 sm:gap-5">
      <ULink
        v-for="item in copy.items"
        :key="item.id"
        :to="item.to"
        class="group qsc-home-card qsc-home-card-interactive p-5 sm:p-6 flex flex-col justify-between text-left no-underline"
        :class="item.featured ? 'md:col-span-2 lg:col-span-6' : 'lg:col-span-3'"
      >
        <div>
          <div class="flex items-center justify-between gap-2 mb-4">
            <div
              class="size-10 flex items-center justify-center shrink-0"
              :class="
                theme === 'telemetry'
                  ? 'rounded-md bg-teal-500/12 text-teal-600 dark:text-teal-300 border border-teal-500/25'
                  : theme === 'kawaii'
                    ? 'rounded-2xl bg-emerald-400/20 text-emerald-700 dark:text-emerald-300'
                    : 'rounded-xl bg-emerald-500/12 text-emerald-600 dark:text-emerald-400'
              "
            >
              <UIcon :name="item.icon" class="size-5" />
            </div>

            <span
              class="text-xs font-medium px-2.5 py-0.5 qsc-home-pill"
              :class="theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
            >
              {{ theme === "telemetry" ? item.code : item.tag }}
            </span>
          </div>

          <h3
            class="font-bold text-highlighted group-hover:text-primary transition-colors"
            :class="item.featured ? 'text-xl sm:text-2xl' : 'text-lg'"
          >
            {{ item.title }}
          </h3>

          <p class="mt-2.5 text-sm text-muted leading-relaxed">
            {{ item.description }}
          </p>

          <!-- Featured mini visual: Stop/Resume hysteresis curve -->
          <div
            v-if="item.viz === 'stop-curve'"
            class="mt-5 rounded-xl border border-stone-200/80 dark:border-stone-800 bg-stone-50/80 dark:bg-stone-950/60 p-3.5"
          >
            <svg
              viewBox="0 0 320 76"
              fill="none"
              xmlns="http://www.w3.org/2000/svg"
              class="w-full h-16"
              aria-hidden="true"
            >
              <line
                x1="8"
                y1="18"
                x2="312"
                y2="18"
                stroke="currentColor"
                stroke-dasharray="4 4"
                class="text-emerald-500/50"
              />
              <line
                x1="8"
                y1="40"
                x2="312"
                y2="40"
                stroke="currentColor"
                stroke-dasharray="4 4"
                class="text-stone-400/50"
              />
              <path
                d="M12 64 L96 18 L156 18 L206 40 L262 18 L308 18"
                stroke="currentColor"
                stroke-width="2.5"
                stroke-linecap="round"
                stroke-linejoin="round"
                class="text-emerald-500"
              />
              <circle cx="96" cy="18" r="4" class="fill-emerald-500" />
              <circle cx="206" cy="40" r="4" class="fill-amber-500" />
              <text
                x="14"
                y="13"
                class="fill-emerald-600 dark:fill-emerald-400 text-[10px] font-mono"
              >
                STOP 80%
              </text>
              <text x="14" y="35" class="fill-stone-500 text-[10px] font-mono">
                RESUME 75%
              </text>
            </svg>
          </div>

          <!-- Featured mini visual: Bypass power flow -->
          <div
            v-else-if="item.viz === 'bypass-flow'"
            class="mt-5 rounded-xl border border-stone-200/80 dark:border-stone-800 bg-stone-50/80 dark:bg-stone-950/60 p-3.5"
          >
            <svg
              viewBox="0 0 320 76"
              fill="none"
              xmlns="http://www.w3.org/2000/svg"
              class="w-full h-16"
              aria-hidden="true"
            >
              <rect
                x="8"
                y="22"
                width="68"
                height="32"
                rx="8"
                class="fill-emerald-500/15 stroke-emerald-500/60"
                stroke-width="1.5"
              />
              <text
                x="42"
                y="42"
                text-anchor="middle"
                class="fill-emerald-700 dark:fill-emerald-300 text-[10px] font-mono"
              >
                USB-PD
              </text>

              <rect
                x="126"
                y="8"
                width="74"
                height="26"
                rx="7"
                class="fill-sky-500/15 stroke-sky-500/70"
                stroke-width="1.5"
              />
              <text
                x="163"
                y="25"
                text-anchor="middle"
                class="fill-sky-700 dark:fill-sky-300 text-[10px] font-mono"
              >
                BYPASS
              </text>

              <rect
                x="126"
                y="44"
                width="74"
                height="24"
                rx="7"
                class="fill-stone-400/10 stroke-stone-400/50"
                stroke-dasharray="3 3"
                stroke-width="1.2"
              />
              <text
                x="163"
                y="60"
                text-anchor="middle"
                class="fill-stone-500 text-[10px] font-mono"
              >
                CELL 0mA
              </text>

              <rect
                x="238"
                y="22"
                width="74"
                height="32"
                rx="8"
                class="fill-emerald-500/15 stroke-emerald-500/60"
                stroke-width="1.5"
              />
              <text
                x="275"
                y="42"
                text-anchor="middle"
                class="fill-emerald-700 dark:fill-emerald-300 text-[10px] font-mono"
              >
                SYSTEM
              </text>

              <path
                d="M76 34 C96 34 104 21 126 21"
                stroke="currentColor"
                stroke-width="2"
                class="text-sky-500"
              />
              <path
                d="M200 21 C220 21 224 34 238 34"
                stroke="currentColor"
                stroke-width="2"
                class="text-sky-500"
              />
            </svg>
          </div>

          <div
            v-if="item.highlights && item.highlights.length > 0"
            class="mt-4 flex flex-wrap gap-1.5"
          >
            <span
              v-for="chip in item.highlights"
              :key="chip"
              class="text-xs px-2.5 py-0.5 rounded-full bg-stone-100 dark:bg-stone-800/80 text-muted"
            >
              {{ chip }}
            </span>
          </div>
        </div>

        <div
          class="mt-5 pt-3 border-t border-stone-200/70 dark:border-stone-800/80 flex items-center justify-between text-xs font-medium text-primary"
        >
          <span>{{ copy.learnMore }}</span>
          <UIcon
            name="i-lucide-arrow-up-right"
            class="size-4 transition-transform group-hover:translate-x-0.5 group-hover:-translate-y-0.5"
          />
        </div>
      </ULink>
    </div>
  </section>
</template>
