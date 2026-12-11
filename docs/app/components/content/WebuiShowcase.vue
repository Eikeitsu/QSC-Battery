<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    lang?: "zh" | "en";
  }>(),
  {
    lang: "zh",
  },
);

const isEn = computed(() => props.lang === "en");
const baseURL = useRuntimeConfig().app.baseURL || "/";
const withBase = (p: string) => `${baseURL.replace(/\/$/, "")}${p}`;

const tabs = computed(() => [
  {
    id: "overview",
    label: isEn.value ? "Overview" : "概览与曲线",
    icon: "i-lucide-activity",
    src: withBase("/screenshots/webui-overview.png"),
    caption: isEn.value
      ? "Real-time battery level, temperature, charging state, and smooth charge history curve."
      : "实时电量、电池温度、充放电状态与平滑历史充电曲线一目了然。",
  },
  {
    id: "config",
    label: isEn.value ? "Configuration" : "策略配置",
    icon: "i-lucide-sliders-horizontal",
    src: withBase("/screenshots/webui-config.png"),
    caption: isEn.value
      ? "Adjust stop/resume thresholds, overheat protection, bypass charging, and qscd status."
      : "直观调整停充/恢复阈值、高温保护、旁路供电与 qscd 守护状态。",
  },
  {
    id: "log",
    label: isEn.value ? "Logs" : "运行日志",
    icon: "i-lucide-scroll-text",
    src: withBase("/screenshots/webui-log.png"),
    caption: isEn.value
      ? "Inspect charging decisions, wake reasons, and export diagnostics in one tap."
      : "随时查看充放电决策、唤醒原因与守护诊断日志，排障更省心。",
  },
  {
    id: "more",
    label: isEn.value ? "More" : "更多工具",
    icon: "i-lucide-grid-2x2",
    src: withBase("/screenshots/webui-more.png"),
    caption: isEn.value
      ? "Switch UI language, update remote language packs, and access module maintenance tools."
      : "切换界面语言、在线刷新语言包以及模块维护与常用快捷入口。",
  },
]);

const activeId = ref("overview");
const activeTab = computed(
  () => tabs.value.find((t) => t.id === activeId.value) || tabs.value[0],
);
</script>

<template>
  <div
    class="rounded-2xl border border-default bg-stone-50/80 dark:bg-stone-900/70 p-4 sm:p-6"
  >
    <div class="flex flex-wrap justify-center gap-2 mb-5">
      <UButton
        v-for="tab in tabs"
        :key="tab.id"
        :icon="tab.icon"
        size="sm"
        :color="activeId === tab.id ? 'primary' : 'neutral'"
        :variant="activeId === tab.id ? 'solid' : 'ghost'"
        @click="activeId = tab.id"
      >
        {{ tab.label }}
      </UButton>
    </div>

    <div class="flex flex-col items-center">
      <div
        class="overflow-hidden rounded-2xl border border-default shadow-xl bg-white dark:bg-stone-950 max-w-xs sm:max-w-sm"
      >
        <img
          :src="activeTab.src"
          :alt="activeTab.label"
          class="w-full h-auto block"
          loading="lazy"
        />
      </div>
      <p class="mt-4 text-sm text-muted text-center max-w-lg">
        {{ activeTab.caption }}
      </p>
    </div>
  </div>
</template>
