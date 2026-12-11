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

type ActionId = "status" | "full" | "pause" | "resume" | "set_stop" | "reload";
const action = ref<ActionId>("status");
const stopValue = ref(80);
const copied = ref(false);

const actions = computed(() => [
  { id: "status" as const, zh: "查看状态", en: "Check Status" },
  { id: "full" as const, zh: "临时充满 100%", en: "Charge to 100%" },
  { id: "pause" as const, zh: "暂停模块", en: "Pause Module" },
  { id: "resume" as const, zh: "恢复模块", en: "Resume Module" },
  { id: "set_stop" as const, zh: "修改停充电量", en: "Set Stop Level" },
  { id: "reload" as const, zh: "重载配置", en: "Reload Config" },
]);

const command = computed(() => {
  const base = 'su -c "/data/adb/modules/QSC_Battery/bin/qsc-cli';
  switch (action.value) {
    case "status":
      return `${base} status"`;
    case "full":
      return `${base} set power_stop=100 charge_full=1 && /data/adb/modules/QSC_Battery/bin/qsc-cli reload"`;
    case "pause":
      return `${base} set module_off=1"`;
    case "resume":
      return `${base} set module_off=0"`;
    case "set_stop":
      return `${base} set power_stop=${stopValue.value}"`;
    case "reload":
      return `${base} reload"`;
  }
});

async function copyCmd() {
  try {
    await navigator.clipboard.writeText(command.value);
    copied.value = true;
    setTimeout(() => {
      copied.value = false;
    }, 1800);
  } catch {
    // ignore
  }
}
</script>

<template>
  <div
    class="my-6 rounded-2xl border border-emerald-500/25 bg-emerald-50/35 dark:bg-emerald-950/20 p-5"
  >
    <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
      <div class="flex items-center gap-2">
        <UIcon name="i-lucide-terminal" class="size-5 text-emerald-500" />
        <span class="font-semibold text-highlighted">
          {{ isEn ? "CLI Command Builder" : "CLI 命令生成器" }}
        </span>
      </div>
      <UButton
        size="xs"
        color="primary"
        :variant="copied ? 'solid' : 'soft'"
        :icon="copied ? 'i-lucide-check' : 'i-lucide-copy'"
        @click="copyCmd"
      >
        {{ copied ? (isEn ? "Copied" : "已复制") : isEn ? "Copy Command" : "复制命令" }}
      </UButton>
    </div>

    <div class="flex flex-wrap gap-2 mb-4">
      <UButton
        v-for="item in actions"
        :key="item.id"
        size="sm"
        :color="action === item.id ? 'primary' : 'neutral'"
        :variant="action === item.id ? 'solid' : 'outline'"
        @click="action = item.id"
      >
        {{ isEn ? item.en : item.zh }}
      </UButton>
    </div>

    <div v-if="action === 'set_stop'" class="mb-4 max-w-xs">
      <label class="flex flex-col gap-1 text-sm">
        <span class="flex justify-between text-muted">
          <span>{{ isEn ? "Target Stop Level" : "目标停充电量" }}</span>
          <strong class="text-highlighted tabular-nums">{{ stopValue }}%</strong>
        </span>
        <input
          v-model.number="stopValue"
          type="range"
          min="50"
          max="100"
          class="accent-emerald-500 cursor-pointer"
        />
      </label>
    </div>

    <pre
      class="rounded-xl bg-stone-900 text-emerald-300 text-xs sm:text-sm p-4 overflow-x-auto"
    ><code>{{ command }}</code></pre>
  </div>
</template>
