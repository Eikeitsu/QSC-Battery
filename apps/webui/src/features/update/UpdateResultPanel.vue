<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import * as api from "@/shared/api";
import { versionLine, type ChannelCheckResult } from "@/shared";

defineProps<{
  result: ChannelCheckResult;
  daemonTitle: string;
  actionBusy: "" | "module" | "app" | "daemon";
  actionError: string;
}>();

const emit = defineEmits<{
  updateModule: [];
  updateApp: [];
  updateDaemon: [];
}>();

const { t } = useI18n();
</script>

<template>
  <div class="result">
    <div class="item">
      <div class="item-top">
        <span class="name">{{ t("webui.update.component.module") }}</span>
        <span
          class="chip"
          :data-tone="
            !result.module
              ? 'warn'
              : result.moduleHasUpdate || result.moduleCanSwitch
                ? 'update'
                : 'ok'
          "
        >
          {{
            !result.module
              ? t("webui.update.status.no_data")
              : result.moduleHasUpdate
                ? t("webui.update.status.update_available")
                : result.moduleCanSwitch
                  ? t("webui.update.status.switch_available")
                  : t("webui.update.status.latest")
          }}
        </span>
        <button
          v-if="result.module?.changelog"
          type="button"
          class="link"
          @click="api.openUrl(result.module.changelog!)"
        >
          {{ t("webui.update.status.notes") }}
        </button>
        <button
          v-if="
            result.module?.zipUrl && (result.moduleHasUpdate || result.moduleCanSwitch)
          "
          type="button"
          class="action"
          :disabled="!!actionBusy"
          :aria-busy="actionBusy === 'module'"
          @click="emit('updateModule')"
        >
          <span
            v-if="actionBusy === 'module'"
            class="action-spin"
            aria-hidden="true"
          ></span>
          <span>{{
            result.moduleCanSwitch && !result.moduleHasUpdate
              ? t("webui.update.action.switch")
              : t("webui.update.action.update")
          }}</span>
        </button>
      </div>
      <p class="ver">
        {{ versionLine(result.moduleLocalVersion, result.module?.version) }}
      </p>
    </div>

    <div class="item">
      <div class="item-top">
        <span class="name">APP</span>
        <span
          class="chip"
          :data-tone="
            !result.app
              ? 'warn'
              : result.appHasUpdate || result.appCanSwitch
                ? 'update'
                : 'ok'
          "
        >
          {{
            !result.app
              ? t("webui.update.status.no_data")
              : result.appMissing
                ? t("webui.update.status.not_installed")
                : result.appHasUpdate
                  ? t("webui.update.status.update_available")
                  : result.appCanSwitch
                    ? t("webui.update.status.switch_available")
                    : t("webui.update.status.latest")
          }}
        </span>
        <button
          v-if="result.app?.changelog"
          type="button"
          class="link"
          @click="api.openUrl(result.app.changelog!)"
        >
          {{ t("webui.update.status.notes") }}
        </button>
        <button
          v-if="result.app?.apkUrl && (result.appHasUpdate || result.appCanSwitch)"
          type="button"
          class="action"
          :disabled="!!actionBusy"
          :aria-busy="actionBusy === 'app'"
          @click="emit('updateApp')"
        >
          <span v-if="actionBusy === 'app'" class="action-spin" aria-hidden="true"></span>
          <span>{{
            result.appMissing
              ? t("webui.update.action.install")
              : result.appCanSwitch && !result.appHasUpdate
                ? t("webui.update.action.switch")
                : t("webui.update.action.update")
          }}</span>
        </button>
      </div>
      <p class="ver">
        {{
          versionLine(
            result.appMissing ? "" : result.appLocalVersion,
            result.app?.version,
          )
        }}
      </p>
    </div>

    <div class="item">
      <div class="item-top">
        <span class="name">{{ daemonTitle }}</span>
        <span
          class="chip"
          :data-tone="
            !result.daemon
              ? 'warn'
              : result.daemonHasUpdate || result.daemonCanSwitch
                ? 'update'
                : 'ok'
          "
        >
          {{
            !result.daemon
              ? t("webui.update.status.no_data")
              : result.daemonMissing
                ? t("webui.update.status.not_installed")
                : result.daemonHasUpdate
                  ? t("webui.update.status.update_available")
                  : result.daemonCanSwitch
                    ? t("webui.update.status.switch_available")
                    : t("webui.update.status.latest")
          }}
        </span>
        <button
          v-if="result.daemonHasUpdate || result.daemonCanSwitch"
          type="button"
          class="action"
          :disabled="!!actionBusy"
          :aria-busy="actionBusy === 'daemon'"
          @click="emit('updateDaemon')"
        >
          <span
            v-if="actionBusy === 'daemon'"
            class="action-spin"
            aria-hidden="true"
          ></span>
          <span>{{
            result.daemonMissing
              ? t("webui.update.action.install")
              : result.daemonCanSwitch && !result.daemonHasUpdate
                ? t("webui.update.action.switch")
                : t("webui.update.action.update")
          }}</span>
        </button>
      </div>
      <p class="ver">
        {{ versionLine(result.daemonLocalVersion, result.daemon?.version) }}
      </p>
      <p v-if="actionError" class="row-err">{{ actionError }}</p>
    </div>

    <p v-if="result.error" class="err">{{ result.error }}</p>
  </div>
</template>

<style scoped lang="scss">
@use "./update-channel";
</style>
