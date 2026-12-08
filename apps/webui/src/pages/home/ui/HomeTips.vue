<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
withDefaults(
  defineProps<{
    variant?: "default" | "md3" | "miuix";
  }>(),
  {
    variant: "default",
  },
);

const { t } = useI18n();
</script>

<template>
  <section class="home-tips" :class="`home-tips--${variant}`">
    <p class="tip">
      <b>{{ t("webui.home.tips.overnight_title") }}</b>
      <span>{{ t("webui.home.tips.overnight_body") }}</span>
    </p>
    <p v-if="variant !== 'miuix'" class="tip">
      <b>{{ t("webui.home.tips.games_title") }}</b>
      <span>{{ t("webui.home.tips.games_body") }}</span>
    </p>
    <p v-else>{{ t("webui.home.tips.games_compact") }}</p>
  </section>
</template>

<style scoped lang="scss">
.home-tips {
  color: var(--qsc-text-2);

  p {
    margin: 0 0 8px;

    &:last-child {
      margin-bottom: 0;
    }
  }
}

/* flex 吃掉标签间空白，避免 title/body 紧贴（正文以冒号开头）与 prettier/eslint 打架 */
.tip {
  display: flex;
  flex-wrap: wrap;
}

.home-tips--default {
  margin-top: 14px;
  padding: 14px 16px;
  font-size: 13px;
  line-height: 1.55;
  background: var(--qsc-surface-2);
  border-radius: var(--qsc-card-radius, 14px);
}

.home-tips--md3 {
  padding: 14px 16px;
  font-size: 13px;
  line-height: 1.5;
  background: var(--qsc-surface);
  border-radius: var(--qsc-card-radius, 14px);
  border: 1px solid var(--qsc-hairline);
}

.home-tips--miuix {
  margin-top: 12px;
  padding: 12px 14px;
  font-size: 12px;
  line-height: 1.45;
  background: var(--qsc-surface);
  border-radius: var(--qsc-card-radius, 14px);
  border: 1px solid var(--qsc-hairline);

  p {
    margin-bottom: 0;
  }
}
</style>
