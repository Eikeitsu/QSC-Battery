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
      dot: "bg-amber-500",
      badge: "warning" as const,
      bar: "from-amber-400 to-orange-500",
      powerW: "0.0",
      currentMa: "0",
      voltageV: (3.85 + level.value * 0.0045).toFixed(2),
      label: isEn.value ? "Thermal Pause" : "过热停充保护",
      detail: isEn.value
        ? `Battery reached ${temp.value}°C (≥ ${maxTemp.value}°C). Charging paused until cooled down.`
        : `电池温度达到 ${temp.value}°C（≥ ${maxTemp.value}°C），已自动暂停充电，降温后恢复。`,
    };
  }
  if (bypass.value && level.value >= resumeAt.value) {
    return {
      code: "bypass",
      dot: "bg-sky-500",
      badge: "info" as const,
      bar: "from-sky-400 to-cyan-500",
      powerW: "16.4",
      currentMa: "0",
      voltageV: (3.92 + level.value * 0.0038).toFixed(2),
      label: isEn.value ? "Bypass Active" : "旁路供电中",
      detail: isEn.value
        ? "Power feeds the system directly without cycling the battery — ideal for gaming."
        : "电源直接给主板供电，电池近零充放电，适合边玩边充减少发热。",
    };
  }
  if (level.value >= stopAt.value) {
    return {
      code: "stopped",
      dot: "bg-emerald-500",
      badge: "success" as const,
      bar: "from-emerald-400 to-teal-500",
      powerW: "0.0",
      currentMa: "0",
      voltageV: (3.9 + level.value * 0.0042).toFixed(2),
      label: isEn.value ? "Stopped at Target" : "已达上限停充",
      detail: isEn.value
        ? `Reached ${stopAt.value}% target. Charging will resume once level drops below ${resumeAt.value}%.`
        : `电量已达 ${stopAt.value}% 停充阈值，电量回落至 ${resumeAt.value}% 以下时自动恢复充电。`,
    };
  }
  const thermalScale = temp.value >= 39 ? 0.55 : temp.value >= 36 ? 0.8 : 1;
  const ma = Math.round(3200 * thermalScale);
  const v = 3.82 + level.value * 0.0048;
  return {
    code: "charging",
    dot: "bg-emerald-500",
    badge: "primary" as const,
    bar: "from-emerald-400 to-green-500",
    powerW: ((ma * v) / 1000).toFixed(1),
    currentMa: `+${ma}`,
    voltageV: v.toFixed(2),
    label: isEn.value ? "Charging Normally" : "正常充电中",
    detail: isEn.value
      ? `Charging toward ${stopAt.value}% target while keeping battery temperature under ${maxTemp.value}°C.`
      : `正在向 ${stopAt.value}% 目标充电，同时持续监控电池温度（上限 ${maxTemp.value}°C）。`,
  };
});
</script>

<template>
  <div class="qsc-home-card p-5 sm:p-6">
    <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div class="flex items-center gap-2.5">
        <span class="relative flex size-2.5">
          <span
            class="absolute inline-flex h-full w-full rounded-full opacity-75 animate-ping"
            :class="status.dot"
          ></span>
          <span
            class="relative inline-flex rounded-full size-2.5"
            :class="status.dot"
          ></span>
        </span>
        <span
          class="font-semibold text-sm sm:text-base text-highlighted"
          :class="props.theme === 'telemetry' ? 'qsc-home-mono-tag uppercase' : ''"
        >
          {{
            props.theme === "telemetry"
              ? isEn
                ? "CH-01 // LIVE SIMULATOR"
                : "CH-01 // 实时策略遥测"
              : isEn
                ? "Live Charge Policy Simulator"
                : "充电策略实时体验"
          }}
        </span>
      </div>
      <UBadge :color="status.badge" variant="subtle" size="md">
        {{ status.label }}
      </UBadge>
    </div>

    <div class="mb-4">
      <div class="flex items-baseline justify-between gap-2 mb-2.5">
        <div class="flex items-baseline gap-2">
          <span class="text-4xl font-bold tracking-tight tabular-nums text-highlighted">
            {{ level }}%
          </span>
          <span class="text-sm font-medium text-muted tabular-nums"> {{ temp }}°C </span>
        </div>
        <span
          class="text-xs text-muted tabular-nums"
          :class="props.theme === 'telemetry' ? 'qsc-home-mono-tag' : ''"
        >
          {{
            isEn
              ? `Stop ${stopAt}% / Resume ${resumeAt}%`
              : `停充 ${stopAt}% / 恢复 ${resumeAt}%`
          }}
        </span>
      </div>

      <!-- Progress bar with target marker -->
      <div
        class="relative h-4 w-full bg-stone-200/80 dark:bg-stone-800 overflow-hidden p-0.5"
        :class="props.theme === 'telemetry' ? 'rounded-sm' : 'rounded-full'"
      >
        <div
          class="h-full bg-gradient-to-r transition-all duration-300"
          :class="[
            status.bar,
            props.theme === 'telemetry' ? 'rounded-[2px]' : 'rounded-full',
          ]"
          :style="{ width: `${level}%` }"
        ></div>
        <div
          class="absolute top-0 bottom-0 w-0.5 bg-stone-900/50 dark:bg-white/70"
          :style="{ left: `${stopAt}%` }"
          :title="isEn ? `Stop threshold ${stopAt}%` : `停充阈值 ${stopAt}%`"
        ></div>
      </div>

      <!-- Simulated live telemetry readout -->
      <div class="mt-3.5 grid grid-cols-3 gap-2">
        <div
          class="rounded-xl px-3 py-2 bg-stone-100/80 dark:bg-stone-900/80 border border-stone-200/70 dark:border-stone-800"
        >
          <div class="text-[11px] text-muted">
            {{ isEn ? "Power" : "输入功率" }}
          </div>
          <div class="text-sm font-semibold tabular-nums text-highlighted mt-0.5">
            {{ status.powerW }} W
          </div>
        </div>
        <div
          class="rounded-xl px-3 py-2 bg-stone-100/80 dark:bg-stone-900/80 border border-stone-200/70 dark:border-stone-800"
        >
          <div class="text-[11px] text-muted">
            {{ isEn ? "Battery Current" : "电池电流" }}
          </div>
          <div class="text-sm font-semibold tabular-nums text-highlighted mt-0.5">
            {{ status.currentMa }} mA
          </div>
        </div>
        <div
          class="rounded-xl px-3 py-2 bg-stone-100/80 dark:bg-stone-900/80 border border-stone-200/70 dark:border-stone-800"
        >
          <div class="text-[11px] text-muted">
            {{ isEn ? "Voltage" : "电芯电压" }}
          </div>
          <div class="text-sm font-semibold tabular-nums text-highlighted mt-0.5">
            {{ status.voltageV }} V
          </div>
        </div>
      </div>

      <p class="mt-3 text-sm text-muted leading-relaxed">
        {{ status.detail }}
      </p>
    </div>

    <div
      class="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-4 border-t border-stone-200/80 dark:border-stone-800"
    >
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
      class="mt-4 flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-stone-200/80 dark:border-stone-800"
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
          isEn ? "Bypass Charging (Game Mode)" : "开启旁路供电（边玩边充）"
        }}</span>
      </label>

      <div class="flex flex-wrap items-center gap-1.5">
        <UButton
          size="xs"
          color="neutral"
          variant="soft"
          @click="
            level = 60;
            temp = 33;
            bypass = false;
          "
        >
          {{ isEn ? "Normal" : "正常充电" }}
        </UButton>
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
