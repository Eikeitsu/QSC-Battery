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
const temp = ref(36);

const stages = computed(() => [
  {
    id: "normal",
    min: 20,
    max: 37,
    current: "100%",
    color: "#10b981",
    badge: "success" as const,
    title: isEn.value ? "Full Speed" : "全速快充",
    desc: isEn.value
      ? "Temperature is cool. Charging runs at full speed with no throttling."
      : "电池温度凉爽，不限制电流，保持原厂快充速度。",
  },
  {
    id: "mild",
    min: 38,
    max: 40,
    current: "65%",
    color: "#eab308",
    badge: "warning" as const,
    title: isEn.value ? "Mild Limit" : "温和限流",
    desc: isEn.value
      ? "Reduces charging current moderately to slow down heat buildup."
      : "适当降低充电电流，减缓温升，兼顾充电速度与手感。",
  },
  {
    id: "heavy",
    min: 41,
    max: 42,
    current: "35%",
    color: "#f97316",
    badge: "warning" as const,
    title: isEn.value ? "Strong Limit" : "强力限流",
    desc: isEn.value
      ? "Caps current strongly to keep battery below thermal cutoff."
      : "大幅限制电流，尽量在不中断充电的前提下压低电池温度。",
  },
  {
    id: "stop",
    min: 43,
    max: 50,
    current: "0%",
    color: "#ef4444",
    badge: "error" as const,
    title: isEn.value ? "Thermal Stop" : "过热停充",
    desc: isEn.value
      ? "Charging pauses automatically until battery cools down below resume threshold."
      : "自动暂停充电保护电芯，待温度回落至恢复阈值以下后自动续充。",
  },
]);

const activeStage = computed(() => {
  return (
    stages.value.find((s) => temp.value >= s.min && temp.value <= s.max) ||
    stages.value[0]
  );
});

const markerX = computed(() => {
  const ratio = (temp.value - 20) / (50 - 20);
  return Math.round(24 + ratio * 352);
});

const markerY = computed(() => {
  if (temp.value <= 37) return 28;
  if (temp.value <= 40) return 62;
  if (temp.value <= 42) return 96;
  return 132;
});
</script>

<template>
  <div
    class="my-6 rounded-2xl border border-emerald-500/25 bg-emerald-50/35 dark:bg-emerald-950/20 p-5"
  >
    <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
      <div class="flex items-center gap-2">
        <UIcon name="i-lucide-thermometer" class="size-5 text-emerald-500" />
        <span class="font-semibold text-highlighted">
          {{ isEn ? "Thermal Current Stepping Visualizer" : "温度阶梯限流可视化演示" }}
        </span>
      </div>
      <UBadge :color="activeStage.badge" variant="subtle">
        {{ activeStage.title }} · {{ activeStage.current }}
      </UBadge>
    </div>

    <div
      class="rounded-xl bg-white/90 dark:bg-stone-900/90 border border-default p-4 mb-4"
    >
      <svg
        viewBox="0 0 400 156"
        class="w-full h-36 sm:h-40"
        role="img"
        :aria-label="isEn ? 'Thermal current stepping curve' : '温度阶梯限流曲线'"
      >
        <line
          x1="24"
          y1="28"
          x2="376"
          y2="28"
          stroke="currentColor"
          stroke-opacity="0.1"
          stroke-dasharray="4 4"
        />
        <line
          x1="24"
          y1="62"
          x2="376"
          y2="62"
          stroke="currentColor"
          stroke-opacity="0.1"
          stroke-dasharray="4 4"
        />
        <line
          x1="24"
          y1="96"
          x2="376"
          y2="96"
          stroke="currentColor"
          stroke-opacity="0.1"
          stroke-dasharray="4 4"
        />
        <line
          x1="24"
          y1="132"
          x2="376"
          y2="132"
          stroke="currentColor"
          stroke-opacity="0.15"
        />

        <path
          d="M 24 28 L 224 28 L 224 62 L 260 62 L 260 96 L 284 96 L 284 132 L 376 132"
          fill="none"
          stroke="#10b981"
          stroke-width="3"
          stroke-linecap="round"
          stroke-linejoin="round"
        />

        <circle
          :cx="markerX"
          :cy="markerY"
          r="7"
          :fill="activeStage.color"
          stroke="#ffffff"
          stroke-width="2.5"
        />

        <text x="24" y="149" font-size="10" fill="currentColor" opacity="0.6">20°C</text>
        <text x="212" y="149" font-size="10" fill="currentColor" opacity="0.6">38°C</text>
        <text x="272" y="149" font-size="10" fill="currentColor" opacity="0.6">43°C</text>
        <text x="352" y="149" font-size="10" fill="currentColor" opacity="0.6">50°C</text>
      </svg>

      <p class="mt-2 text-sm text-muted">
        {{ activeStage.desc }}
      </p>
    </div>

    <label class="flex flex-col gap-1.5 text-sm">
      <span class="flex justify-between text-muted">
        <span>{{
          isEn ? "Drag to simulate battery temperature" : "拖动滑块模拟电池温度"
        }}</span>
        <strong class="text-highlighted tabular-nums">{{ temp }}°C</strong>
      </span>
      <input
        v-model.number="temp"
        type="range"
        min="20"
        max="50"
        class="accent-emerald-500 cursor-pointer"
      />
    </label>
  </div>
</template>
