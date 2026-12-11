<script setup lang="ts">
import { useHomePreferences } from "../../composables/useHomePreferences";
import { HOME_CONTENT, type HomeLang } from "../../data/home";
import HomeBentoGrid from "../home/HomeBentoGrid.vue";
import HomeCompareSection from "../home/HomeCompareSection.vue";
import HomeControlDock from "../home/HomeControlDock.vue";
import HomeQuickSteps from "../home/HomeQuickSteps.vue";
import HomeTrustStrip from "../home/HomeTrustStrip.vue";
import BrandMark from "./BrandMark.vue";
import ChargePolicyDemo from "./ChargePolicyDemo.vue";
import HeroBackground from "./HeroBackground.vue";
import StarsBg from "./StarsBg.vue";
import WebuiShowcase from "./WebuiShowcase.vue";

const props = withDefaults(
  defineProps<{
    lang?: HomeLang;
  }>(),
  {
    lang: "zh",
  },
);

const { theme, mode, setTheme, setMode } = useHomePreferences();
const copy = computed(() => HOME_CONTENT[props.lang] ?? HOME_CONTENT.zh);
</script>

<template>
  <div
    class="qsc-home relative w-full overflow-x-clip"
    :data-home-theme="theme"
    :data-home-mode="mode"
  >
    <!-- Hero Section -->
    <section
      class="qsc-home-hero-surface relative border-b border-stone-200/70 dark:border-stone-800/80"
    >
      <div class="qsc-home-pattern pointer-events-none absolute inset-0"></div>
      <HeroBackground />

      <div
        class="relative mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 pt-10 pb-12 sm:pt-14 sm:pb-16 lg:pt-20 lg:pb-20"
      >
        <div class="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-center">
          <!-- Hero Left Copy -->
          <div class="lg:col-span-6 space-y-6">
            <div class="flex flex-wrap items-center gap-2.5">
              <BrandMark kind="hero" :label="copy.hero.badge" />
              <span
                v-if="theme === 'kawaii'"
                class="qsc-home-pill px-3 py-1 text-xs font-medium"
              >
                {{ copy.hero.kawaiiNote }}
              </span>
            </div>

            <h1
              class="text-4xl sm:text-5xl lg:text-6xl font-extrabold tracking-tight text-highlighted leading-[1.12]"
            >
              <span>{{ copy.hero.titlePrefix }}</span>
              <span class="text-primary">{{ copy.hero.titleHighlight }}</span>
              <span>{{ copy.hero.titleSuffix }}</span>
            </h1>

            <p class="text-base sm:text-lg text-muted leading-relaxed max-w-xl">
              {{ copy.hero.description }}
            </p>

            <div class="flex flex-wrap items-center gap-3 pt-1">
              <UButton
                :to="copy.hero.primaryCta.to"
                size="xl"
                trailing-icon="i-lucide-arrow-right"
              >
                {{ copy.hero.primaryCta.label }}
              </UButton>
              <UButton
                :to="copy.hero.secondaryCta.to"
                color="neutral"
                variant="outline"
                size="xl"
              >
                {{ copy.hero.secondaryCta.label }}
              </UButton>
              <UButton
                icon="i-simple-icons-github"
                color="neutral"
                variant="ghost"
                size="xl"
                to="https://github.com/Eikeitsu/QSC-Battery"
                target="_blank"
              >
                {{ copy.hero.githubLabel }}
              </UButton>
            </div>

            <div class="flex flex-wrap items-center gap-2 pt-2">
              <span
                v-for="chip in copy.hero.chips"
                :key="chip"
                class="inline-flex items-center gap-1.5 px-3 py-1 text-xs font-medium qsc-home-pill"
                :class="theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
              >
                <UIcon name="i-lucide-check" class="size-3.5 shrink-0" />
                <span>{{ chip }}</span>
              </span>
            </div>
          </div>

          <!-- Hero Right Live Simulator -->
          <div class="lg:col-span-6">
            <ChargePolicyDemo :lang="props.lang" :theme="theme" />
          </div>
        </div>

        <!-- Theme & Rhythm Switcher Dock -->
        <div class="mt-10 sm:mt-12">
          <HomeControlDock
            :theme="theme"
            :mode="mode"
            :copy="copy.dock"
            @update:theme="setTheme"
            @update:mode="setMode"
          />
        </div>
      </div>
    </section>

    <!-- Main Content Flow -->
    <div class="relative py-12 sm:py-16 lg:py-20 space-y-16 sm:space-y-24">
      <div class="qsc-home-pattern pointer-events-none absolute inset-0 opacity-50"></div>

      <div class="relative">
        <HomeTrustStrip :items="copy.trust" :theme="theme" />
      </div>

      <div class="relative">
        <HomeBentoGrid :copy="copy.bento" :theme="theme" />
      </div>

      <Transition name="qsc-section-fade">
        <div v-if="mode === 'full'" class="relative">
          <HomeCompareSection :copy="copy.compare" :theme="theme" />
        </div>
      </Transition>

      <section class="relative mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div class="max-w-2xl mb-8 sm:mb-10">
          <div
            class="inline-flex items-center gap-2 px-3 py-1 text-xs font-semibold tracking-wider qsc-home-pill mb-3"
            :class="theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
          >
            <span>{{ copy.webui.eyebrow }}</span>
          </div>
          <h2 class="text-2xl sm:text-4xl font-bold tracking-tight text-highlighted">
            {{ copy.webui.title }}
          </h2>
          <p class="mt-3 text-base sm:text-lg text-muted leading-relaxed">
            {{ copy.webui.description }}
          </p>
        </div>
        <WebuiShowcase :lang="props.lang" :theme="theme" />
      </section>

      <Transition name="qsc-section-fade">
        <div v-if="mode === 'full'" class="relative">
          <HomeQuickSteps :copy="copy.steps" :theme="theme" />
        </div>
      </Transition>

      <!-- Final CTA Banner -->
      <section class="relative mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div
          class="qsc-home-card relative overflow-hidden px-6 py-10 sm:px-12 sm:py-14 text-center"
        >
          <StarsBg />
          <div class="relative max-w-2xl mx-auto">
            <div
              class="inline-flex items-center gap-2 px-3 py-1 text-xs font-semibold tracking-wider qsc-home-pill mb-4"
              :class="theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
            >
              <span>{{ copy.cta.eyebrow }}</span>
            </div>
            <h2 class="text-2xl sm:text-4xl font-bold tracking-tight text-highlighted">
              {{ copy.cta.title }}
            </h2>
            <p class="mt-3 text-base sm:text-lg text-muted leading-relaxed">
              {{ copy.cta.description }}
            </p>
            <div class="mt-7 flex flex-wrap items-center justify-center gap-3">
              <UButton
                :to="copy.cta.primary.to"
                size="xl"
                trailing-icon="i-lucide-arrow-right"
              >
                {{ copy.cta.primary.label }}
              </UButton>
              <UButton
                :to="copy.cta.secondary.to"
                size="xl"
                color="neutral"
                variant="subtle"
                icon="i-lucide-circle-help"
              >
                {{ copy.cta.secondary.label }}
              </UButton>
            </div>
            <BrandMark kind="sticker" />
          </div>
        </div>
      </section>
    </div>
  </div>
</template>
