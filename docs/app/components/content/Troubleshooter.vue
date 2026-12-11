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

const cases = computed(() => [
  {
    id: "no-stop",
    label: isEn.value ? "Does not stop at threshold" : "达到阈值后没有停充",
    cause: isEn.value
      ? "Either the charging control node was not matched for your kernel, or the module is paused / another charging module conflicts."
      : "通常是当前内核的充电控制节点未匹配、模块处于暂停状态，或同时启用了其它充电控制/温控模块冲突。",
    steps: isEn.value
      ? [
          "Open WebUI → Overview and confirm the module status is Running (not Paused).",
          "Check WebUI → Logs to see which sysfs charging switch node was detected.",
          "Disable any other battery/charging Magisk modules and reboot once.",
        ]
      : [
          "打开 WebUI → 概览页，确认模块处于「运行中」且未开启临时充满或暂停。",
          "查看 WebUI → 日志页，确认是否成功探测到可用的充电控制节点。",
          "排查是否同时安装了其它充电控制 / 温控类模块，关闭冲突模块后重启测试。",
        ],
  },
  {
    id: "fast-charge",
    label: isEn.value
      ? "First plug-in does not trigger fast charge"
      : "首次插线不触发闪充",
    cause: isEn.value
      ? "Some OEM fast-charge handshakes get interrupted if the charging node is toggled during initial negotiation."
      : "部分机型在首次插线握手闪充协议时，若模块初始化介入容易导致降回普通充电。",
    steps: isEn.value
      ? [
          'Enable "Auto replug" (power_reset) in WebUI or Companion App.',
          "It simulates one brief unplug/replug after connecting so the charger re-negotiates fast charging automatically.",
        ]
      : [
          "在 WebUI 或伴侣 APP 中开启「自动拔插（power_reset）」。",
          "每次插线后模块会自动模拟一次断连再重连，让充电器重新握手触发闪充。",
        ],
  },
  {
    id: "webui-old",
    label: isEn.value
      ? "WebUI shows old labels or fails to load"
      : "WebUI 显示旧文案或打不开",
    cause: isEn.value
      ? "Cached remote language pack in WebView localStorage, or manager does not support WebUI."
      : "通常是 WebView 本地缓存了旧版远程语言包，或当前 Root 管理器未内置 WebUI 支持。",
    steps: isEn.value
      ? [
          "Open WebUI → More → Refresh language pack (or clear manager WebView cache).",
          "If using Magisk, install WebUI-X or MMRL, or use the standalone Companion App instead.",
        ]
      : [
          "进入 WebUI → 更多 → 点击刷新远程语言包（或清除管理器 WebView 缓存）。",
          "Magisk 用户请搭配 WebUI-X / MMRL 打开，或直接使用独立伴侣 APP。",
        ],
  },
  {
    id: "idle-drain",
    label: isEn.value ? "Higher standby drain than expected" : "待机耗电偏高",
    cause: isEn.value
      ? "qscd native daemon is not active and the module fell back to frequent shell polling."
      : "可能是 qscd 原生守护未生效，模块回退到了纯 Shell 轮询模式。",
    steps: isEn.value
      ? [
          "Check WebUI → Config → Daemon card to verify Rust or C qscd is active.",
          "If running the sh/lite variant, switch to the full variant or download qscd online in WebUI.",
        ]
      : [
          "在 WebUI → 配置 → 守护卡片中确认 Rust 或 C 版 qscd 是否正常运行。",
          "如果刷的是 sh / lite 变体，建议改刷 full 变体或在 WebUI 内在线修复下载 qscd。",
        ],
  },
]);

const activeId = ref("no-stop");
const activeCase = computed(
  () => cases.value.find((c) => c.id === activeId.value) || cases.value[0],
);
</script>

<template>
  <div
    class="my-6 rounded-2xl border border-emerald-500/25 bg-emerald-50/35 dark:bg-emerald-950/20 p-5"
  >
    <div class="flex items-center gap-2 mb-4">
      <UIcon name="i-lucide-stethoscope" class="size-5 text-emerald-500" />
      <span class="font-semibold text-highlighted">
        {{ isEn ? "Interactive Troubleshooter" : "交互式排障向导" }}
      </span>
    </div>

    <div class="flex flex-wrap gap-2 mb-4">
      <UButton
        v-for="item in cases"
        :key="item.id"
        size="sm"
        :color="activeId === item.id ? 'primary' : 'neutral'"
        :variant="activeId === item.id ? 'solid' : 'outline'"
        @click="activeId = item.id"
      >
        {{ item.label }}
      </UButton>
    </div>

    <div
      class="rounded-xl bg-white/90 dark:bg-stone-900/90 border border-default p-4 space-y-3"
    >
      <div>
        <span
          class="text-xs font-semibold uppercase tracking-wider text-emerald-600 dark:text-emerald-400"
        >
          {{ isEn ? "Likely Cause" : "常见原因" }}
        </span>
        <p class="mt-1 text-sm text-highlighted">
          {{ activeCase.cause }}
        </p>
      </div>
      <div>
        <span
          class="text-xs font-semibold uppercase tracking-wider text-emerald-600 dark:text-emerald-400"
        >
          {{ isEn ? "Recommended Steps" : "排查步骤" }}
        </span>
        <ol class="mt-1 list-decimal list-inside space-y-1 text-sm text-muted">
          <li v-for="(step, idx) in activeCase.steps" :key="idx">
            {{ step }}
          </li>
        </ol>
      </div>
    </div>
  </div>
</template>
