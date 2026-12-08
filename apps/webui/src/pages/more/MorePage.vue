<script setup lang="ts">
import { computed } from "vue";
import { useThemePackClass } from "@/composables";
import { useI18n } from "@/shared/i18n";
import { lazyComponent } from "@/shared/lib/lazyComponent";
import HubNavCard from "@/shared/ui/HubNavCard.vue";
import { SubRouteName } from "@/shared";

const AppearanceCard = lazyComponent(() => import("./ui/AppearanceCard.vue"));
const ProfilesCard = lazyComponent(() => import("./ui/ProfilesCard.vue"));
const UpdateChannelCard = lazyComponent(() => import("./ui/UpdateChannelCard.vue"));

const { t } = useI18n();
const { packClass } = useThemePackClass();

const navItems = computed(() => [
  {
    name: SubRouteName.MoreDevice,
    title: t("webui.more.hub.device.title"),
    label: t("webui.more.hub.device.label"),
  },
  {
    name: SubRouteName.MoreTools,
    title: t("webui.more.hub.tools.title"),
    label: t("webui.more.hub.tools.label"),
  },
  {
    name: SubRouteName.MoreAbout,
    title: t("webui.more.about.title"),
    label: t("webui.more.hub.about.label"),
  },
]);
</script>

<template>
  <div class="page" :class="packClass">
    <AppearanceCard />
    <UpdateChannelCard />
    <ProfilesCard />
    <HubNavCard
      :title="t('webui.more.hub.title')"
      :hint="t('webui.more.hub.hint')"
      :items="navItems"
    />
  </div>
</template>
