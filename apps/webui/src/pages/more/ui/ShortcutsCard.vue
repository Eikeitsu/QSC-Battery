<script setup lang="ts">
import { ref } from "vue";
import { useI18n } from "@/shared/i18n";
import { showSuccessToast, showToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { PATHS } from "@/shared";

const { t } = useI18n();
const openScript = `${PATHS.MODDIR}/打开充电控制.sh`;
const closeScript = `${PATHS.MODDIR}/关闭充电控制.sh`;
const open = ref<string[]>([]);

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    showSuccessToast(t("webui.more.shortcuts.copied"));
  } catch {
    showToast(t("webui.more.shortcuts.copy_failed"));
  }
}
</script>

<template>
  <SectionHead
    :title="t('webui.more.shortcuts.title')"
    :hint="t('webui.more.shortcuts.hint')"
  />
  <ThemedCard>
    <van-collapse v-model="open" accordion>
      <van-collapse-item name="paths" :title="t('webui.more.shortcuts.paths')">
        <van-cell
          :title="t('webui.more.shortcuts.open')"
          :label="openScript"
          is-link
          @click="copy(openScript)"
        />
        <van-cell
          :title="t('webui.more.shortcuts.close')"
          :label="closeScript"
          is-link
          @click="copy(closeScript)"
        />
        <p class="hint">
          {{ t("webui.more.shortcuts.note") }}
        </p>
      </van-collapse-item>
    </van-collapse>
  </ThemedCard>
</template>

<style scoped lang="scss">
.hint {
  margin: 0;
  padding: 10px var(--qsc-cell-pad-x, 16px) 14px;
  font-size: 12px;
  color: var(--qsc-text-3);
  line-height: 1.45;
}

:deep(.van-collapse-item__content) {
  padding: 0;
}
</style>
