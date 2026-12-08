<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { UPDATE_CHANNELS, UPDATE_CHANNEL_LABEL, type UpdateChannel } from "@/shared";

defineProps<{
  channel: UpdateChannel;
  preferCdn: boolean;
  busy: boolean;
  actionBusy: boolean;
  hint: string;
  tech: string;
  showTech: boolean;
}>();

const emit = defineEmits<{
  selectChannel: [id: UpdateChannel];
  check: [silent: boolean];
  preferCdn: [on: boolean];
  toggleTech: [];
}>();

const { t } = useI18n();
</script>

<template>
  <div class="toolbar">
    <div class="seg" role="tablist" :aria-label="t('webui.update.channel.aria')">
      <button
        v-for="id in UPDATE_CHANNELS"
        :key="id"
        type="button"
        class="seg-item"
        :class="{ on: channel === id }"
        role="tab"
        :aria-selected="channel === id"
        :disabled="busy || actionBusy"
        @click="emit('selectChannel', id)"
      >
        {{ t(UPDATE_CHANNEL_LABEL[id]) }}
      </button>
    </div>
    <button
      type="button"
      class="refresh"
      :disabled="busy || actionBusy"
      :aria-label="t('webui.common.refresh')"
      @click="emit('check', false)"
    >
      {{ busy ? "…" : t("webui.common.refresh") }}
    </button>
  </div>

  <div v-if="channel === 'ci'" class="cdn-row">
    <div class="cdn-text">
      <p class="cdn-title">{{ t("webui.update.channel.use_cdn") }}</p>
      <p class="cdn-desc">
        {{ t("webui.update.channel.cdn_hint") }}
      </p>
    </div>
    <van-switch
      :model-value="preferCdn"
      :disabled="busy || actionBusy"
      size="20px"
      @update:model-value="emit('preferCdn', $event)"
    />
  </div>

  <div class="meta">
    <p class="hint">{{ hint }}</p>
    <button type="button" class="tech-toggle" @click="emit('toggleTech')">
      {{ showTech ? t("webui.common.collapse") : t("webui.update.channel.learn_more") }}
    </button>
  </div>
  <p v-if="showTech" class="tech">{{ tech }}</p>
</template>

<style scoped lang="scss">
@use "./update-channel";
</style>
