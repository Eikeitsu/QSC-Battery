<script setup lang="ts">
import { computed } from "vue";
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { ABOUT_NAV_LINKS } from "@/shared";
import { useAboutActions } from "../composables/useAboutActions";

const { t } = useI18n();
const { tipOpen, open, tipAuthor } = useAboutActions();
const base = import.meta.env.BASE_URL;

const navLinks = computed(() =>
  ABOUT_NAV_LINKS.map((item) => ({
    url: item.url,
    title: t(item.titleKey),
    label:
      "labelKey" in item && item.labelKey
        ? t(item.labelKey)
        : "label" in item
          ? item.label
          : "",
  })),
);
</script>

<template>
  <SectionHead
    :title="t('webui.more.about.links_title')"
    :hint="t('webui.more.about.links_hint')"
  />
  <ThemedCard>
    <van-cell
      v-for="item in navLinks"
      :key="item.url"
      :title="item.title"
      :label="item.label"
      is-link
      @click="open(item.url)"
    />
    <van-cell
      :title="t('webui.more.about.donate_wechat')"
      :label="t('webui.more.about.donate_wechat_label')"
      is-link
      @click="tipAuthor"
    />
    <van-cell
      :title="t('webui.more.about.tip')"
      :label="t('webui.more.about.tip_label')"
      is-link
      :arrow-direction="tipOpen ? 'up' : 'down'"
      @click="tipOpen = !tipOpen"
    />
    <div v-show="tipOpen" class="tip-box">
      <img
        class="tip-qr"
        :src="`${base}assets/tip.png`"
        :alt="t('webui.more.about.tip_alt')"
      />
    </div>
  </ThemedCard>
</template>

<style scoped lang="scss">
.tip-box {
  display: flex;
  justify-content: center;
  padding: 4px var(--qsc-cell-pad-x, 16px) 16px;
}

.tip-qr {
  width: min(220px, 70vw);
  height: auto;
  border-radius: 12px;
  background: var(--qsc-surface);
  box-shadow: 0 6px 18px rgba(15, 18, 22, 0.12);
  padding: 8px;
}
</style>
