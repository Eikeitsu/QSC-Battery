<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { useRouter } from "vue-router";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import { PATHS, SubRouteName } from "@/shared";

const router = useRouter();

function goSwitches() {
  void router.push({ name: SubRouteName.ConfigSwitches });
}

function goDevice() {
  void router.push({ name: SubRouteName.MoreDevice });
}

const { t } = useI18n();
</script>

<template>
  <SectionHead :title="t('webui.more.guide.title')" :hint="t('webui.more.guide.hint')" />
  <ThemedCard>
    <div class="guide">
      <p>
        {{ t("webui.more.guide.config_dir") }}
        <code>{{ PATHS.MODDIR }}/config/</code>
      </p>
      <p>
        {{ t("webui.more.guide.data_dir") }}
        <code>{{ PATHS.DATADIR }}</code>
      </p>
      <p>{{ t("webui.more.guide.overnight") }}</p>
      <p>
        {{ t("webui.more.guide.switch_problem") }}
        <button type="button" class="link" @click="goSwitches">
          {{ t("webui.more.guide.switch_link") }}
        </button>
        {{ t("webui.more.guide.community_prefix") }}
        <button type="button" class="link" @click="goDevice">
          {{ t("webui.routes.more_device") }}
        </button>
        。
      </p>
      <p>{{ t("webui.more.guide.docs") }}</p>
    </div>
  </ThemedCard>
</template>

<style scoped lang="scss">
.guide {
  padding: 14px var(--qsc-cell-pad-x, 16px);
  font-size: 13px;
  color: var(--qsc-text-2);
  line-height: 1.55;
}

.guide p {
  margin: 0 0 8px;
}

.guide p:last-child {
  margin-bottom: 0;
}

.guide code {
  font-size: 11px;
  word-break: break-all;
  color: var(--qsc-text);
}

.link {
  border: 0;
  padding: 0;
  background: transparent;
  color: var(--qsc-primary, var(--qsc-accent, #3b82f6));
  font: inherit;
  text-decoration: underline;
  text-underline-offset: 2px;
  cursor: pointer;
}
</style>
