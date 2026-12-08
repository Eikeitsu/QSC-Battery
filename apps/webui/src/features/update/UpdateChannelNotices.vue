<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import type { ChannelCheckResult, UpdateChannel } from "@/shared";

defineProps<{
  channel: UpdateChannel;
  result: ChannelCheckResult | null;
  busy: boolean;
  actionBusy: boolean;
}>();

const emit = defineEmits<{
  selectChannel: [id: UpdateChannel];
}>();

const { t } = useI18n();
</script>

<template>
  <div v-if="channel === 'prerelease'" class="notice soft">
    <p>{{ t("webui.update.notice.prerelease") }}</p>
  </div>

  <div
    v-if="
      result?.stableModuleNewer || result?.stableAppNewer || result?.stableDaemonNewer
    "
    class="notice"
  >
    <p>
      {{ t("webui.update.notice.stable_available") }}
      <template v-if="result.stableModuleNewer">
        · {{ t("webui.update.component.module") }} {{ result.stableModuleNewer.version }}
      </template>
      <template v-if="result.stableAppNewer">
        · APP {{ result.stableAppNewer.version }}
      </template>
      <template v-if="result.stableDaemonNewer">
        · {{ t("webui.update.component.daemon") }} {{ result.stableDaemonNewer.version }}
      </template>
    </p>
    <button
      type="button"
      class="notice-action"
      :disabled="busy || actionBusy"
      @click="emit('selectChannel', 'stable')"
    >
      {{ t("webui.update.action.switch_stable") }}
    </button>
  </div>

  <div
    v-if="result?.moduleCanSwitch || result?.appCanSwitch || result?.daemonCanSwitch"
    class="notice soft"
  >
    <p>
      {{ t("webui.update.notice.local_newer") }}
      <template v-if="result.moduleCanSwitch">
        · {{ t("webui.update.notice.module_can_switch") }}
      </template>
      <template v-if="result.appCanSwitch">
        · {{ t("webui.update.notice.app_can_switch") }}
      </template>
      <template v-if="result.daemonCanSwitch">
        · {{ t("webui.update.notice.daemon_can_switch") }}
      </template>
    </p>
  </div>
</template>

<style scoped lang="scss">
@use "./update-channel";
</style>
