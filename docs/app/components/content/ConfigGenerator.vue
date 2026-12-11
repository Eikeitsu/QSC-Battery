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

const powerStop = ref(80);
const powerStart = ref(75);
const tempStop = ref(42);
const tempStart = ref(38);
const wirelessSeparate = ref(false);
const wirelessStop = ref(80);
const powerReset = ref(false);
const bypassMode = ref(false);
const copied = ref(false);

const configSnippet = computed(() => {
  const lines = [
    "# QSC-Battery config.conf",
    `power_stop=${powerStop.value}`,
    `power_start=${powerStart.value}`,
    `temp_stop=${tempStop.value}`,
    `temp_start=${tempStart.value}`,
    `power_reset=${powerReset.value ? 1 : 0}`,
    `bypass_charging=${bypassMode.value ? 1 : 0}`,
  ];
  if (wirelessSeparate.value) {
    lines.push(`wireless_stop=${wirelessStop.value}`);
  }
  return lines.join("\n");
});

async function copyConfig() {
  try {
    await navigator.clipboard.writeText(configSnippet.value);
    copied.value = true;
    setTimeout(() => {
      copied.value = false;
    }, 1800);
  } catch {
    // ignore clipboard errors in restricted contexts
  }
}
</script>

<template>
  <div
    class="my-6 rounded-2xl border border-emerald-500/25 bg-emerald-50/35 dark:bg-emerald-950/20 p-5"
  >
    <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
      <div class="flex items-center gap-2">
        <UIcon name="i-lucide-sliders-horizontal" class="size-5 text-emerald-500" />
        <span class="font-semibold text-highlighted">
          {{
            isEn ? "Interactive config.conf Generator" : "交互式配置生成器（config.conf）"
          }}
        </span>
      </div>
      <UButton
        size="xs"
        color="primary"
        :variant="copied ? 'solid' : 'soft'"
        :icon="copied ? 'i-lucide-check' : 'i-lucide-copy'"
        @click="copyConfig"
      >
        {{ copied ? (isEn ? "Copied" : "已复制") : isEn ? "Copy Snippet" : "复制配置" }}
      </UButton>
    </div>

    <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 mb-4">
      <label class="flex flex-col gap-1 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{ isEn ? "Stop Level (power_stop)" : "停充电量（power_stop）" }}</span>
          <strong class="text-highlighted tabular-nums">{{ powerStop }}%</strong>
        </span>
        <input
          v-model.number="powerStop"
          type="range"
          min="50"
          max="100"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>

      <label class="flex flex-col gap-1 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{
            isEn ? "Resume Level (power_start)" : "恢复电量（power_start）"
          }}</span>
          <strong class="text-highlighted tabular-nums">{{ powerStart }}%</strong>
        </span>
        <input
          v-model.number="powerStart"
          type="range"
          min="40"
          :max="Math.max(40, powerStop - 1)"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>

      <label class="flex flex-col gap-1 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{ isEn ? "Overheat Stop (temp_stop)" : "过热停充（temp_stop）" }}</span>
          <strong class="text-highlighted tabular-nums">{{ tempStop }}°C</strong>
        </span>
        <input
          v-model.number="tempStop"
          type="range"
          min="35"
          max="50"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>

      <label class="flex flex-col gap-1 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{ isEn ? "Temp Resume (temp_start)" : "降温恢复（temp_start）" }}</span>
          <strong class="text-highlighted tabular-nums">{{ tempStart }}°C</strong>
        </span>
        <input
          v-model.number="tempStart"
          type="range"
          min="30"
          :max="Math.max(30, tempStop - 1)"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>
    </div>

    <div class="flex flex-wrap gap-4 mb-4 text-sm text-muted">
      <label class="inline-flex items-center gap-2 cursor-pointer select-none">
        <input
          v-model="powerReset"
          type="checkbox"
          class="accent-emerald-500 size-4 cursor-pointer"
        />
        <span>{{
          isEn
            ? "Auto replug on plug-in (power_reset)"
            : "首次插线自动拔插（power_reset）"
        }}</span>
      </label>
      <label class="inline-flex items-center gap-2 cursor-pointer select-none">
        <input
          v-model="bypassMode"
          type="checkbox"
          class="accent-emerald-500 size-4 cursor-pointer"
        />
        <span>{{ isEn ? "Bypass charging" : "旁路供电" }}</span>
      </label>
      <label class="inline-flex items-center gap-2 cursor-pointer select-none">
        <input
          v-model="wirelessSeparate"
          type="checkbox"
          class="accent-emerald-500 size-4 cursor-pointer"
        />
        <span>{{ isEn ? "Separate wireless stop" : "无线充电独立停充" }}</span>
      </label>
    </div>

    <pre
      class="rounded-xl bg-stone-900 text-emerald-300 text-xs sm:text-sm p-4 overflow-x-auto leading-relaxed"
    ><code>{{ configSnippet }}</code></pre>
  </div>
</template>
