<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    lang?: "zh" | "en";
  }>(),
  {
    lang: "zh",
  },
);

const level = ref(72);
const temp = ref(34);
const stopAt = ref(80);
const resumeAt = ref(75);
const maxTemp = ref(42);
const bypass = ref(false);

const isEn = computed(() => props.lang === "en");

const status = computed(() => {
  if (temp.value >= maxTemp.value) {
    return {
      code: "thermal",
      color: "text-amber-600 dark:text-amber-400",
      badge: "warning" as const,
      bar: "from-amber-400 to-orange-500",
      label: isEn.value ? "Thermal Pause" : "过热停充保护",
      detail: isEn.value
        ? `Battery reached ${temp.value}°C (≥ ${maxTemp.value}°C). Charging paused until cooled down.`
        : `电池温度达到 ${temp.value}°C（≥ ${maxTemp.value}°C），已自动暂停充电，降温后恢复。`,
    };
  }
  if (bypass.value && level.value >= resumeAt.value) {
    return {
      code: "bypass",
      color: "text-sky-600 dark:text-sky-400",
      badge: "info" as const,
      bar: "from-sky-400 to-cyan-500",
      label: isEn.value ? "Bypass Active" : "旁路供电中",
      detail: isEn.value
        ? "Power feeds the system directly without cycling the battery — ideal for gaming."
        : "电源直接给主板供电，电池近零充放电，适合边玩边充减少发热。",
    };
  }
  if (level.value >= stopAt.value) {
    return {
      code: "stopped",
      color: "text-emerald-600 dark:text-emerald-400",
      badge: "success" as const,
      bar: "from-emerald-400 to-teal-500",
      label: isEn.value ? "Stopped at Target" : "已达上限停充",
      detail: isEn.value
        ? `Reached ${stopAt.value}% target. Charging will resume once level drops below ${resumeAt.value}%.`
        : `电量已达 ${stopAt.value}% 停充阈值，电量回落至 ${resumeAt.value}% 以下时自动恢复充电。`,
    };
  }
  return {
    code: "charging",
    color: "text-emerald-600 dark:text-emerald-400",
    badge: "primary" as const,
    bar: "from-emerald-400 to-green-500",
    label: isEn.value ? "Charging Normally" : "正常充电中",
    detail: isEn.value
      ? `Charging toward ${stopAt.value}% target while keeping battery temperature under ${maxTemp.value}°C.`
      : `正在向 ${stopAt.value}% 目标充电，同时持续监控电池温度（上限 ${maxTemp.value}°C）。`,
  };
});
</script>

<template>
  <div
    class="rounded-2xl border border-emerald-500/20 bg-gradient-to-br from-emerald-50/80 via-white to-stone-50 dark:from-emerald-950/30 dark:via-stone-900 dark:to-stone-950 p-6 shadow-lg"
  >
    <div class="flex flex-wrap items-center justify-between gap-3 mb-5">
      <div class="flex items-center gap-2.5">
        <UIcon name="i-lucide-battery-charging" class="size-5 text-emerald-500" />
        <span class="font-semibold text-base text-highlighted">
          {{ isEn ? "Live Charge Policy Simulator" : "充电策略实时体验" }}
        </span>
      </div>
      <UBadge :color="status.badge" variant="subtle" size="md">
        {{ status.label }}
      </UBadge>
    </div>

    <div class="mb-5">
      <div class="flex items-end justify-between mb-2">
        <span class="text-3xl font-bold tabular-nums text-highlighted">{{ level }}%</span>
        <span class="text-sm text-muted tabular-nums"
          >{{ temp }}°C ·
          {{
            isEn
              ? `Stop ${stopAt}% / Resume ${resumeAt}%`
              : `停充 ${stopAt}% / 恢复 ${resumeAt}%`
          }}</span
        >
      </div>
      <div
        class="h-4 w-full rounded-full bg-stone-200/80 dark:bg-stone-800 overflow-hidden p-0.5"
      >
        <div
          class="h-full rounded-full bg-gradient-to-r transition-all duration-300"
          :class="status.bar"
          :style="{ width: `${level}%` }"
        ></div>
      </div>
      <p class="mt-3 text-sm text-muted leading-relaxed">
        {{ status.detail }}
      </p>
    </div>

    <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-4 border-t border-default">
      <label class="flex flex-col gap-1.5 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{ isEn ? "Battery Level" : "模拟当前电量" }}</span>
          <strong class="text-highlighted tabular-nums">{{ level }}%</strong>
        </span>
        <input
          v-model.number="level"
          type="range"
          min="10"
          max="100"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>

      <label class="flex flex-col gap-1.5 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{ isEn ? "Battery Temp" : "模拟电池温度" }}</span>
          <strong class="text-highlighted tabular-nums">{{ temp }}°C</strong>
        </span>
        <input
          v-model.number="temp"
          type="range"
          min="24"
          max="48"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>
    </div>

    <div
      class="mt-4 flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-default"
    >
      <label
        class="inline-flex items-center gap-2 text-sm text-muted cursor-pointer select-none"
      >
        <input
          v-model="bypass"
          type="checkbox"
          class="accent-emerald-500 size-4 rounded cursor-pointer"
        />
        <span>{{
          isEn ? "Enable Bypass Charging (Game Mode)" : "开启旁路供电（边玩边充）"
        }}</span>
      </label>

      <div class="flex items-center gap-2">
        <UButton
          size="xs"
          color="neutral"
          variant="soft"
          @click="
            level = 82;
            temp = 34;
            bypass = false;
          "
        >
          {{ isEn ? "80% Stop" : "满电停充" }}
        </UButton>
        <UButton
          size="xs"
          color="neutral"
          variant="soft"
          @click="
            level = 65;
            temp = 44;
            bypass = false;
          "
        >
          {{ isEn ? "Overheat" : "高温保护" }}
        </UButton>
        <UButton
          size="xs"
          color="neutral"
          variant="soft"
          @click="
            level = 78;
            temp = 36;
            bypass = true;
          "
        >
          {{ isEn ? "Bypass" : "旁路模式" }}
        </UButton>
      </div>
    </div>
  </div>
</template>
