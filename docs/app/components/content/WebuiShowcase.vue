<script setup lang="ts">
import type { HomeTheme } from "../../data/home";

const props = withDefaults(
  defineProps<{
    lang?: "zh" | "en";
    theme?: HomeTheme;
  }>(),
  {
    lang: "zh",
    theme: "organic",
  },
);

const isEn = computed(() => props.lang === "en");
const baseURL = useRuntimeConfig().app.baseURL || "/";
const withBase = (p: string) => `${baseURL.replace(/\/$/, "")}${p}`;

const tabs = computed(() => [
  {
    id: "overview",
    code: "VIEW // 01",
    label: isEn.value ? "Overview & Curves" : "概览与充电曲线",
    short: isEn.value ? "Overview" : "概览",
    icon: "i-lucide-activity",
    src: withBase("/screenshots/webui-overview.png"),
    caption: isEn.value
      ? "Real-time battery level, temperature, charging state, and smooth charge history curve."
      : "实时电量、电池温度、充放电状态与平滑历史充电曲线一目了然。",
  },
  {
    id: "config",
    code: "VIEW // 02",
    label: isEn.value ? "Policy Configuration" : "可视化策略配置",
    short: isEn.value ? "Config" : "配置",
    icon: "i-lucide-sliders-horizontal",
    src: withBase("/screenshots/webui-config.png"),
    caption: isEn.value
      ? "Adjust stop/resume thresholds, overheat protection, bypass charging, and qscd status."
      : "直观调整停充/恢复阈值、高温保护、旁路供电与 qscd 守护状态。",
  },
  {
    id: "log",
    code: "VIEW // 03",
    label: isEn.value ? "Runtime Diagnostics" : "运行日志与诊断",
    short: isEn.value ? "Logs" : "日志",
    icon: "i-lucide-scroll-text",
    src: withBase("/screenshots/webui-log.png"),
    caption: isEn.value
      ? "Inspect charging decisions, wake reasons, and export diagnostics in one tap."
      : "随时查看充放电决策、唤醒原因与守护诊断日志，排障更省心。",
  },
  {
    id: "more",
    code: "VIEW // 04",
    label: isEn.value ? "Tools & Languages" : "多语言与维护工具",
    short: isEn.value ? "More" : "更多",
    icon: "i-lucide-grid-2x2",
    src: withBase("/screenshots/webui-more.png"),
    caption: isEn.value
      ? "Switch UI language, update remote language packs, and access module maintenance tools."
      : "切换界面语言、在线刷新语言包以及模块维护与常用快捷入口。",
  },
]);

const activeId = ref("overview");
const activeTab = computed(
  () => tabs.value.find((t) => t.id === activeId.value) ?? tabs.value[0]!,
);
</script>

<template>
  <div class="qsc-home-card p-4 sm:p-6 lg:p-8">
    <!-- Mobile compact tab strip -->
    <div class="flex lg:hidden flex-wrap justify-center gap-1.5 mb-5">
      <UButton
        v-for="tab in tabs"
        :key="tab.id"
        :icon="tab.icon"
        size="sm"
        :color="activeId === tab.id ? 'primary' : 'neutral'"
        :variant="activeId === tab.id ? 'solid' : 'ghost'"
        @click="activeId = tab.id"
      >
        {{ tab.short }}
      </UButton>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-12 gap-6 lg:gap-10 items-center">
      <!-- Desktop feature list selector -->
      <div class="hidden lg:flex lg:col-span-5 flex-col gap-3">
        <button
          v-for="tab in tabs"
          :key="tab.id"
          type="button"
          class="text-left p-4 transition-all border cursor-pointer"
          :class="[
            props.theme === 'telemetry' ? 'rounded-lg' : 'rounded-2xl',
            activeId === tab.id
              ? 'bg-emerald-500/10 border-emerald-500/45 shadow-sm'
              : 'bg-transparent border-stone-200/70 dark:border-stone-800 hover:border-emerald-500/30 hover:bg-stone-100/60 dark:hover:bg-stone-800/40',
          ]"
          @click="activeId = tab.id"
        >
          <div class="flex items-center justify-between gap-2">
            <div class="flex items-center gap-2.5">
              <div
                class="size-8 rounded-lg flex items-center justify-center shrink-0"
                :class="
                  activeId === tab.id
                    ? 'bg-emerald-600 text-white dark:bg-emerald-500 dark:text-stone-950'
                    : 'bg-stone-200/70 dark:bg-stone-800 text-muted'
                "
              >
                <UIcon :name="tab.icon" class="size-4" />
              </div>
              <span class="font-semibold text-base text-highlighted">
                {{ tab.label }}
              </span>
            </div>
            <span
              v-if="props.theme === 'telemetry'"
              class="qsc-home-mono-tag text-[11px] text-muted"
            >
              {{ tab.code }}
            </span>
          </div>
          <p class="mt-2 text-sm text-muted leading-relaxed pl-10">
            {{ tab.caption }}
          </p>
        </button>
      </div>

      <!-- Phone hardware bezel stage -->
      <div class="lg:col-span-7 flex flex-col items-center">
        <div class="relative w-full max-w-[300px] sm:max-w-[320px]">
          <div
            class="absolute -inset-4 rounded-[2.75rem] blur-2xl opacity-35 pointer-events-none"
            :class="
              props.theme === 'telemetry'
                ? 'bg-gradient-to-tr from-teal-500/50 via-cyan-500/30 to-emerald-400/40'
                : props.theme === 'kawaii'
                  ? 'bg-gradient-to-tr from-emerald-300/60 via-pink-300/40 to-amber-200/50'
                  : 'bg-gradient-to-tr from-emerald-500/45 via-teal-400/25 to-emerald-200/40'
            "
          ></div>

          <div
            class="relative rounded-[2.4rem] p-2.5 shadow-2xl border"
            :class="
              props.theme === 'telemetry'
                ? 'bg-slate-950 border-teal-500/40'
                : 'bg-stone-900 dark:bg-stone-950 border-stone-700/80'
            "
          >
            <!-- Top bezel speaker / camera pill -->
            <div class="flex justify-center pb-2 pt-0.5">
              <div class="h-1.5 w-14 rounded-full bg-stone-700/90"></div>
            </div>

            <div
              class="overflow-hidden rounded-[1.85rem] bg-white dark:bg-stone-950 aspect-[9/19.5]"
            >
              <img
                :src="activeTab.src"
                :alt="activeTab.label"
                class="w-full h-full object-cover object-top block"
                loading="lazy"
                decoding="async"
              />
            </div>

            <!-- Bottom home indicator -->
            <div class="flex justify-center pt-2 pb-0.5">
              <div class="h-1 w-24 rounded-full bg-stone-600/80"></div>
            </div>
          </div>
        </div>

        <p class="mt-4 lg:hidden text-sm text-muted text-center max-w-md">
          {{ activeTab.caption }}
        </p>
      </div>
    </div>
  </div>
</template>
