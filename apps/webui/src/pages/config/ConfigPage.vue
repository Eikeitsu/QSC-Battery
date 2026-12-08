<script setup lang="ts">
import { computed } from "vue";
import { provideConfigForm, useThemePackClass } from "@/composables";
import { useI18n } from "@/shared/i18n";
import { lazyComponent } from "@/shared/lib/lazyComponent";
import HubNavCard from "@/shared/ui/HubNavCard.vue";
import { SubRouteName } from "@/shared";

const PowerStopCard = lazyComponent(() => import("./ui/PowerStopCard.vue"));
const StopBehaviorCard = lazyComponent(() => import("./ui/StopBehaviorCard.vue"));
const TempStopCard = lazyComponent(() => import("./ui/TempStopCard.vue"));
const CurrentControlCard = lazyComponent(() => import("./ui/CurrentControlCard.vue"));

const { t } = useI18n();
const { packClass } = useThemePackClass();
provideConfigForm();

const navItems = computed(() => [
  {
    name: SubRouteName.ConfigPower,
    title: t("webui.config.hub.power.title"),
    label: t("webui.config.hub.power.label"),
  },
  {
    name: SubRouteName.ConfigSwitches,
    title: t("webui.config.hub.switches.title"),
    label: t("webui.config.hub.switches.label"),
  },
  {
    name: SubRouteName.ConfigRuntime,
    title: t("webui.config.hub.runtime.title"),
    label: t("webui.config.hub.runtime.label"),
  },
  {
    name: SubRouteName.ConfigDaemon,
    title: t("webui.config.hub.daemon.title"),
    label: t("webui.config.hub.daemon.label"),
  },
]);
</script>

<template>
  <div class="page" :class="packClass">
    <PowerStopCard />
    <TempStopCard />
    <StopBehaviorCard />
    <CurrentControlCard />
    <HubNavCard
      :title="t('webui.config.hub.title')"
      :hint="t('webui.config.hub.hint')"
      :items="navItems"
    />
  </div>
</template>
