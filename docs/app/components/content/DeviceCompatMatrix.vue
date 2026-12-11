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

const brands = computed(() => [
  {
    id: "xiaomi",
    name: isEn.value ? "Xiaomi / Redmi / POCO" : "小米 / 红米 / POCO",
    stopSupport: isEn.value ? "Excellent" : "适配完善",
    replug: isEn.value ? "Optional" : "按需开启",
    bypass: isEn.value ? "Supported on most Snapdragon models" : "主流骁龙机型支持良好",
    tips: isEn.value
      ? "Works well out of the box. If first plug-in drops from Mi Turbo Charge to normal speed, enable Auto Replug (power_reset)."
      : "开箱适配度高。若遇到首次插线未触发小米快充/澎湃秒充，开启「自动拔插（power_reset）」即可解决。",
  },
  {
    id: "oneplus",
    name: isEn.value ? "OnePlus / OPPO / realme" : "一加 / OPPO / 真我",
    stopSupport: isEn.value ? "Excellent" : "适配完善",
    replug: isEn.value ? "Recommended for SuperVOOC" : "SuperVOOC 建议留意",
    bypass: isEn.value ? "Supported on newer kernels" : "新内核机型支持较好",
    tips: isEn.value
      ? "SuperVOOC uses dual-cell / proprietary handshake. Avoid aggressive current limiting unless tested on your specific model."
      : "SuperVOOC 采用私有握手协议，日常停充非常稳定；进阶电流控制建议先实测再长期开启。",
  },
  {
    id: "vivo",
    name: isEn.value ? "vivo / iQOO" : "vivo / iQOO",
    stopSupport: isEn.value ? "Good" : "适配良好",
    replug: isEn.value ? "Optional" : "按需开启",
    bypass: isEn.value ? "Model-dependent" : "视具体机型内核而定",
    tips: isEn.value
      ? "Some FlashCharge models expose custom sysfs nodes. Check WebUI logs if stop threshold does not trigger immediately."
      : "部分 FlashCharge 机型节点命名较特殊，若停充未生效可查看 WebUI 日志确认节点匹配情况。",
  },
  {
    id: "samsung",
    name: isEn.value ? "Samsung Galaxy" : "三星 Galaxy",
    stopSupport: isEn.value ? "Good" : "适配良好",
    replug: isEn.value ? "Usually not needed" : "一般无需开启",
    bypass: isEn.value
      ? "Supported via PD / Game Booster"
      : "支持（与系统自带暂停 PD 充电互补）",
    tips: isEn.value
      ? 'Disable Samsung built-in "Protect Battery (80%)" if you want QSC-Battery to manage custom thresholds cleanly.'
      : "建议关闭系统自带的「电池保护（80% 上限）」，避免与模块自定义阈值互相干扰。",
  },
  {
    id: "pixel",
    name: isEn.value ? "Google Pixel / AOSP" : "Google Pixel / 类原生",
    stopSupport: isEn.value ? "Excellent" : "适配完善",
    replug: isEn.value ? "Not needed" : "无需开启",
    bypass: isEn.value ? "Supported on Pixel 6+" : "Pixel 6 及以上支持良好",
    tips: isEn.value
      ? "Standard Linux power_supply interface. Both Rust and C qscd daemons work cleanly with minimal idle drain."
      : "标准 Linux power_supply 接口，Rust / C 版 qscd 守护运行非常稳定，待机耗电接近原生。",
  },
]);

const activeId = ref("xiaomi");
const activeBrand = computed(
  () => brands.value.find((b) => b.id === activeId.value) || brands.value[0],
);
</script>

<template>
  <div
    class="my-6 rounded-2xl border border-emerald-500/25 bg-emerald-50/35 dark:bg-emerald-950/20 p-5"
  >
    <div class="flex items-center gap-2 mb-4">
      <UIcon name="i-lucide-smartphone" class="size-5 text-emerald-500" />
      <span class="font-semibold text-highlighted">
        {{ isEn ? "Brand Compatibility Quick Lookup" : "品牌机型适配速查" }}
      </span>
    </div>

    <div class="flex flex-wrap gap-2 mb-4">
      <UButton
        v-for="brand in brands"
        :key="brand.id"
        size="sm"
        :color="activeId === brand.id ? 'primary' : 'neutral'"
        :variant="activeId === brand.id ? 'solid' : 'outline'"
        @click="activeId = brand.id"
      >
        {{ brand.name }}
      </UButton>
    </div>

    <div
      class="rounded-xl bg-white/90 dark:bg-stone-900/90 border border-default p-4 space-y-3"
    >
      <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm">
        <div class="rounded-lg bg-stone-50 dark:bg-stone-800/60 p-3">
          <div class="text-xs text-muted mb-0.5">
            {{ isEn ? "Stop / Resume" : "停充 / 恢复" }}
          </div>
          <div class="font-medium text-emerald-600 dark:text-emerald-400">
            {{ activeBrand.stopSupport }}
          </div>
        </div>
        <div class="rounded-lg bg-stone-50 dark:bg-stone-800/60 p-3">
          <div class="text-xs text-muted mb-0.5">
            {{ isEn ? "Auto Replug" : "自动拔插" }}
          </div>
          <div class="font-medium text-highlighted">
            {{ activeBrand.replug }}
          </div>
        </div>
        <div class="rounded-lg bg-stone-50 dark:bg-stone-800/60 p-3">
          <div class="text-xs text-muted mb-0.5">
            {{ isEn ? "Bypass Charging" : "旁路供电" }}
          </div>
          <div class="font-medium text-highlighted">
            {{ activeBrand.bypass }}
          </div>
        </div>
      </div>

      <p class="text-sm text-muted leading-relaxed">
        {{ activeBrand.tips }}
      </p>
    </div>
  </div>
</template>
