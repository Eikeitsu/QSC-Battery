<script setup lang="ts">
import { RouterView } from "vue-router";
import { useAppShell } from "./composables/useAppShell";
import AppTopbar from "./ui/AppTopbar.vue";
import AppDock from "./ui/AppDock.vue";
import { useAppStore } from "@/stores";
import { useI18n } from "@/shared/i18n";

const {
  shellClass,
  theme,
  tab,
  isSubPage,
  pageTitle,
  refreshing,
  routeLoading,
  setTab,
  goBack,
  onRefreshHome,
} = useAppShell();
const store = useAppStore();
const { t } = useI18n();
</script>

<template>
  <div
    class="app-shell"
    :class="shellClass"
    :data-theme="theme.resolved"
    :data-pack="theme.themePack"
  >
    <AppTopbar :sub-page="isSubPage" :page-title="pageTitle" @back="goBack" />

    <main class="app-main" :aria-busy="store.initializing || routeLoading">
      <div
        v-if="store.initializing || routeLoading"
        class="app-main-loading"
        role="status"
      >
        <span class="app-main-loading__bar" aria-hidden="true"></span>
        <span>{{
          routeLoading ? t("webui.common.opening_page") : t("webui.common.reading_device")
        }}</span>
      </div>
      <div class="route-content">
        <Suspense timeout="0">
          <template #default>
            <RouterView v-slot="{ Component, route: viewRoute }">
              <KeepAlive :max="8">
                <component
                  :is="Component"
                  :key="String(viewRoute.name)"
                  :refreshing="viewRoute.name === 'home' ? refreshing : undefined"
                  @refresh="onRefreshHome()"
                />
              </KeepAlive>
            </RouterView>
          </template>
          <template #fallback>
            <div class="route-fallback" aria-hidden="true"></div>
          </template>
        </Suspense>
      </div>
    </main>

    <AppDock :tab="tab" @update:tab="setTab" />
  </div>
</template>

<style scoped lang="scss">
.shell-default .app-main {
  --qsc-topbar-h: 56px;

  padding-top: calc(56px + var(--qsc-inset-top, 0));
}

.shell-md3 .app-main {
  --qsc-topbar-h: 72px;

  padding-top: calc(72px + var(--qsc-inset-top, 0));
}

.shell-miuix .app-main {
  --qsc-topbar-h: 48px;

  padding-top: calc(48px + var(--qsc-inset-top, 0));
}

.route-content {
  min-height: calc(
    100dvh - var(--qsc-topbar-h, 56px) - var(--qsc-inset-top, 0) - var(--dock-pad, 72px)
  );
}

.route-fallback {
  min-height: 40vh;
}

.app-main-loading {
  position: fixed;
  top: calc(var(--qsc-topbar-h, 56px) + var(--qsc-inset-top, 0));
  left: 0;
  right: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 8px;
  height: 28px;
  padding: 0 16px;
  font-size: 12px;
  color: var(--qsc-text-2);
  background: color-mix(in srgb, var(--qsc-bg) 92%, transparent);
  pointer-events: none;
}

.app-main-loading__bar {
  width: 36px;
  height: 3px;
  overflow: hidden;
  border-radius: 999px;
  background: color-mix(in srgb, var(--qsc-primary) 20%, transparent);
}

.app-main-loading__bar::after {
  content: "";
  display: block;
  width: 45%;
  height: 100%;
  border-radius: inherit;
  background: var(--qsc-primary);
  animation: app-main-loading-progress 1s ease-in-out infinite;
}

@keyframes app-main-loading-progress {
  from {
    transform: translateX(-120%);
  }

  to {
    transform: translateX(240%);
  }
}
</style>
