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

const needWebui = ref(true);
const daemonPref = ref<"both" | "rust" | "c" | "sh">("both");

const recommendation = computed(() => {
  if (!needWebui.value) {
    return {
      variant: "lite",
      file: "QSC-Battery_v*-lite.zip",
      badge: isEn.value ? "Smallest" : "极简体积",
      title: isEn.value ? "Lite Variant (No WebUI)" : "lite 变体（无 WebUI）",
      desc: isEn.value
        ? "Contains only the core shell engine without WebUI or native daemons. Best if you manage settings via Companion App or config files."
        : "仅保留核心 Shell 引擎，不含 WebUI 与原生守护，体积最小。适合只用伴侣 APP 或直接改配置文件的用户。",
    };
  }
  if (daemonPref.value === "both") {
    return {
      variant: "full",
      file: "QSC-Battery_v*-full.zip",
      badge: isEn.value ? "Recommended" : "最推荐 · 开箱即用",
      title: isEn.value
        ? "Full Variant (Rust + C + WebUI)"
        : "full 变体（双守护 + WebUI）",
      desc: isEn.value
        ? "Includes WebUI plus both Rust and C qscd daemons. Automatically picks the best daemon for your device with zero extra downloads."
        : "内置 WebUI 以及 Rust + C 双版本 qscd 守护，安装时自动择优启用，无需联网补下二进制，绝大多数用户首选。",
    };
  }
  if (daemonPref.value === "rust") {
    return {
      variant: "rust",
      file: "QSC-Battery_v*-rust.zip",
      badge: isEn.value ? "Modern" : "现代首选",
      title: isEn.value
        ? "Rust Variant (Rust qscd + WebUI)"
        : "rust 变体（Rust 守护 + WebUI）",
      desc: isEn.value
        ? "Includes WebUI and the Rust qscd daemon with threshold event filtering and read-only snapshot diagnostics."
        : "内置 WebUI 与 Rust 版 qscd 守护，支持阈值事件过滤与只读快照诊断，兼顾体积与完整能力。",
    };
  }
  if (daemonPref.value === "c") {
    return {
      variant: "c",
      file: "QSC-Battery_v*-c.zip",
      badge: isEn.value ? "Lightweight" : "轻量原生",
      title: isEn.value ? "C Variant (C qscd + WebUI)" : "c 变体（C 守护 + WebUI）",
      desc: isEn.value
        ? "Includes WebUI and the tiny static C qscd daemon for minimal storage footprint."
        : "内置 WebUI 与极小体积的静态编译 C 版 qscd 守护，适合在意包体大小的设备。",
    };
  }
  return {
    variant: "sh",
    file: "QSC-Battery_v*-sh.zip",
    badge: isEn.value ? "Pure Shell" : "纯脚本",
    title: isEn.value ? "Shell Variant (Shell + WebUI)" : "sh 变体（纯 Shell + WebUI）",
    desc: isEn.value
      ? "Includes WebUI without native binaries; runs purely on shell polling (you can still fetch qscd later in WebUI)."
      : "内置 WebUI，不含原生守护二进制，纯 Shell 轮询运行（后续仍可在 WebUI 内按需在线下载 qscd）。",
  };
});
</script>

<template>
  <div
    class="my-6 rounded-2xl border border-emerald-500/25 bg-emerald-50/40 dark:bg-emerald-950/20 p-5"
  >
    <div class="flex items-center gap-2 mb-4">
      <UIcon name="i-lucide-package-check" class="size-5 text-emerald-500" />
      <span class="font-semibold text-highlighted">
        {{ isEn ? "Interactive Variant Picker" : "交互式选包助手：我该下载哪个变体？" }}
      </span>
    </div>

    <div class="grid grid-cols-1 md:grid-cols-2 gap-4 mb-4">
      <div>
        <p class="text-xs font-medium text-muted mb-2">
          {{ isEn ? "1. Do you need in-manager WebUI?" : "1. 是否需要管理器内 WebUI？" }}
        </p>
        <div class="flex gap-2">
          <UButton
            size="sm"
            :color="needWebui ? 'primary' : 'neutral'"
            :variant="needWebui ? 'solid' : 'outline'"
            @click="needWebui = true"
          >
            {{ isEn ? "Yes, keep WebUI" : "需要 WebUI" }}
          </UButton>
          <UButton
            size="sm"
            :color="!needWebui ? 'primary' : 'neutral'"
            :variant="!needWebui ? 'solid' : 'outline'"
            @click="needWebui = false"
          >
            {{ isEn ? "No (App / Config only)" : "不需要（只用 APP / 配置）" }}
          </UButton>
        </div>
      </div>

      <div v-if="needWebui">
        <p class="text-xs font-medium text-muted mb-2">
          {{ isEn ? "2. Preferred qscd daemon?" : "2. 守护进程偏好？" }}
        </p>
        <div class="flex flex-wrap gap-2">
          <UButton
            v-for="opt in [
              { id: 'both', zh: '不确定 / 全都要', en: 'Auto / Both' },
              { id: 'rust', zh: 'Rust 版', en: 'Rust' },
              { id: 'c', zh: 'C 轻量版', en: 'C' },
              { id: 'sh', zh: '纯 Shell', en: 'Shell' },
            ]"
            :key="opt.id"
            size="sm"
            :color="daemonPref === opt.id ? 'primary' : 'neutral'"
            :variant="daemonPref === opt.id ? 'solid' : 'outline'"
            @click="daemonPref = opt.id as 'both' | 'rust' | 'c' | 'sh'"
          >
            {{ isEn ? opt.en : opt.zh }}
          </UButton>
        </div>
      </div>
    </div>

    <div
      class="rounded-xl bg-white/90 dark:bg-stone-900/90 border border-default p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
    >
      <div>
        <div class="flex items-center gap-2 mb-1">
          <strong class="text-highlighted">{{ recommendation.title }}</strong>
          <UBadge color="primary" variant="subtle" size="sm">
            {{ recommendation.badge }}
          </UBadge>
        </div>
        <p class="text-xs font-mono text-emerald-600 dark:text-emerald-400 mb-1.5">
          {{ recommendation.file }}
        </p>
        <p class="text-sm text-muted leading-relaxed">
          {{ recommendation.desc }}
        </p>
      </div>

      <UButton
        to="https://github.com/Eikeitsu/QSC-Battery/releases/latest"
        target="_blank"
        icon="i-lucide-download"
        color="primary"
        class="shrink-0"
      >
        {{ isEn ? "Go to Releases" : "前往下载" }}
      </UButton>
    </div>
  </div>
</template>
