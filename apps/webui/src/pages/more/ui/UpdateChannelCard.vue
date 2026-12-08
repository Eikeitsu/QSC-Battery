<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import UpdateActionProgress from "@/features/update/UpdateActionProgress.vue";
import UpdateChannelNotices from "@/features/update/UpdateChannelNotices.vue";
import UpdateChannelToolbar from "@/features/update/UpdateChannelToolbar.vue";
import UpdateResultPanel from "@/features/update/UpdateResultPanel.vue";
import { useUpdateChannelCard } from "@/features/update/useUpdateChannelCard";

const {
  channel,
  preferCdn,
  busy,
  actionBusy,
  result,
  showTech,
  actionError,
  hint,
  tech,
  daemonTitle,
  actionBusyLabelText,
  progressPct,
  selectChannel,
  onPreferCdn,
  check,
  updateModule,
  updateApp,
  updateDaemon,
} = useUpdateChannelCard();

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.update.channel.title')"
    :hint="t('webui.update.channel.hint')"
  />
  <ThemedCard>
    <div class="channel-wrap">
      <UpdateChannelToolbar
        :channel="channel"
        :prefer-cdn="preferCdn"
        :busy="busy"
        :action-busy="!!actionBusy"
        :hint="hint"
        :tech="tech"
        :show-tech="showTech"
        @select-channel="selectChannel"
        @check="check"
        @prefer-cdn="onPreferCdn"
        @toggle-tech="showTech = !showTech"
      />

      <UpdateChannelNotices
        :channel="channel"
        :result="result"
        :busy="busy"
        :action-busy="!!actionBusy"
        @select-channel="selectChannel"
      />

      <div v-if="busy && !result" class="loading" role="status">
        <span class="loading-spin" aria-hidden="true"></span>
        <span>{{ t("webui.update.channel.checking") }}</span>
      </div>

      <UpdateActionProgress
        v-if="actionBusy"
        :label="actionBusyLabelText"
        :progress-pct="progressPct"
      />

      <UpdateResultPanel
        v-if="result"
        :result="result"
        :daemon-title="daemonTitle"
        :action-busy="actionBusy"
        :action-error="actionError"
        @update-module="updateModule"
        @update-app="updateApp"
        @update-daemon="updateDaemon"
      />
    </div>
  </ThemedCard>
</template>

<style scoped lang="scss">
@use "@/features/update/update-channel";
</style>
