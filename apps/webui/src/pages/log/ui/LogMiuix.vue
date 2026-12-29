<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import type { ChargeEvent } from "@/shared/api/events";
import type { LogEntry, LogSession } from "@/shared";
import { useAppStore } from "@/stores";
import type { LogPageTab } from "../composables/useLogPage";
import ChargeEventsPanel from "./ChargeEventsPanel.vue";
import LogFilter from "./LogFilter.vue";
import LogLines from "./LogLines.vue";
import LogSessions from "./LogSessions.vue";
import LogViewToggle from "./LogViewToggle.vue";

defineProps<{
  lines: LogEntry[];
  sessions: LogSession[];
  viewMode: "flat" | "session";
  levelFilter: string;
  filterActive: boolean;
  logTab: LogPageTab;
  events: ChargeEvent[];
  loadingEvents: boolean;
  eventSummary: string;
  exporting?: boolean;
}>();

defineEmits<{
  refresh: [];
  clear: [];
  export: [];
  "refresh-events": [];
  "update:levelFilter": [v: string];
  "update:viewMode": [v: "flat" | "session"];
  "update:logTab": [v: LogPageTab];
}>();

const { t } = useI18n();
const store = useAppStore();
</script>

<template>
  <div class="miuix-seg" role="tablist" :aria-label="t('webui.log.view_aria')">
    <button
      type="button"
      role="tab"
      class="seg-item"
      :class="{ active: logTab === 'runtime' }"
      :aria-selected="logTab === 'runtime'"
      @click="$emit('update:logTab', 'runtime')"
    >
      {{ t("webui.log.runtime") }}
    </button>
    <button
      type="button"
      role="tab"
      class="seg-item"
      :class="{ active: logTab === 'events' }"
      :aria-selected="logTab === 'events'"
      @click="$emit('update:logTab', 'events')"
    >
      {{ t("webui.log.events") }}
    </button>
  </div>

  <template v-if="logTab === 'runtime'">
    <div class="miuix-label">{{ t("webui.log.runtime") }}</div>
    <section class="miuix-card log-miuix-meta">
      <div class="miuix-pref-static">
        <span>{{ t("webui.log.recent_count") }}</span>
        <b>{{ store.logLines }}</b>
      </div>
      <div class="miuix-pref-static">
        <span>{{ t("webui.log.file_size") }}</span>
        <b>{{ store.logSize }}</b>
      </div>
      <div class="miuix-filter">
        <LogFilter
          :model-value="levelFilter"
          @update:model-value="$emit('update:levelFilter', $event)"
        />
      </div>
      <div class="miuix-view">
        <span class="miuix-view__label">{{ t("webui.log.content_view") }}</span>
        <LogViewToggle
          :model-value="viewMode"
          @update:model-value="$emit('update:viewMode', $event)"
        />
      </div>
      <div class="miuix-actions">
        <button type="button" class="miuix-btn" @click="$emit('refresh')">
          {{ t("webui.log.refresh") }}
        </button>
        <button type="button" class="miuix-btn danger" @click="$emit('clear')">
          {{ t("webui.log.clear") }}
        </button>
        <button
          type="button"
          class="miuix-btn"
          :disabled="exporting"
          @click="$emit('export')"
        >
          {{ exporting ? t("webui.log.exporting") : t("webui.log.export_action") }}
        </button>
      </div>
    </section>

    <div class="miuix-label">
      {{ viewMode === "session" ? t("webui.log.session") : t("webui.log.content") }}
    </div>
    <section
      class="miuix-card log-miuix-body"
      :class="{ session: viewMode === 'session' }"
    >
      <LogSessions
        v-if="viewMode === 'session'"
        :sessions="sessions"
        :filtered="filterActive"
      />
      <LogLines v-else :lines="lines" :filtered="filterActive" />
    </section>
  </template>

  <template v-else>
    <div class="miuix-label">
      {{ t("webui.log.events_title", { summary: eventSummary }) }}
    </div>
    <section class="miuix-card events-miuix">
      <div class="miuix-actions top">
        <button type="button" class="miuix-btn" @click="$emit('refresh-events')">
          {{ t("webui.log.refresh") }}
        </button>
        <button type="button" class="miuix-btn danger" @click="$emit('clear')">
          {{ t("webui.log.clear") }}
        </button>
        <button
          type="button"
          class="miuix-btn"
          :disabled="exporting"
          @click="$emit('export')"
        >
          {{ exporting ? t("webui.log.exporting") : t("webui.log.export_action") }}
        </button>
      </div>
      <div class="events-miuix__body">
        <ChargeEventsPanel
          :events="events"
          :loading="loadingEvents"
          :empty-hint="t('webui.log.empty_events_short')"
        />
      </div>
    </section>
  </template>
</template>

<style scoped lang="scss">
.miuix-seg {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0;
  margin: 4px 0 2px;
  border-radius: 10px;
  overflow: hidden;
  background: color-mix(in srgb, var(--qsc-text) 7%, transparent);
}

.seg-item {
  appearance: none;
  border: none;
  min-height: 44px;
  padding: 11px 8px;
  font-size: 14px;
  font-weight: 550;
  color: var(--qsc-text-2);
  background: transparent;

  &.active {
    color: var(--qsc-text);
    background: var(--qsc-surface, #fff);
  }
}

.miuix-label {
  margin: 14px 4px 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--qsc-text-2);
}

.log-miuix-meta {
  margin-bottom: 0;
}

.miuix-pref-static {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 13px var(--qsc-cell-pad-x, 16px);
  font-size: 15px;
  border-bottom: 1px solid var(--qsc-hairline);

  b {
    font-weight: 550;
    color: var(--qsc-text-2);
  }
}

.miuix-filter {
  padding: 10px var(--qsc-cell-pad-x, 16px) 8px;
  border-bottom: 1px solid var(--qsc-hairline);
}

.miuix-view {
  display: grid;
  grid-template-columns: auto 1fr;
  align-items: center;
  gap: 12px;
  padding: 10px var(--qsc-cell-pad-x, 16px);
  border-bottom: 1px solid var(--qsc-hairline);
}

.miuix-view__label {
  font-size: 15px;
  color: var(--qsc-text);
  white-space: nowrap;
}

.miuix-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding: 12px var(--qsc-cell-pad-x, 16px);

  &.top {
    border-bottom: 1px solid var(--qsc-hairline);
  }
}

.miuix-btn {
  flex: 1;
  height: 44px;
  min-height: 44px;
  border: none;
  border-radius: 10px;
  font-size: 14px;
  font-weight: 550;
  color: var(--qsc-primary);
  background: color-mix(in srgb, var(--qsc-primary) 12%, transparent);

  &.danger {
    color: var(--qsc-danger, #ee5a52);
    background: color-mix(in srgb, var(--qsc-danger, #ee5a52) 10%, transparent);
  }
}

.log-miuix-body {
  padding: 12px var(--qsc-cell-pad-x, 16px) 14px;
  min-height: 160px;

  &.session {
    background: transparent;
    box-shadow: none;
    padding-left: 0;
    padding-right: 0;
  }
}

.events-miuix__body {
  padding: 12px var(--qsc-cell-pad-x, 16px) 14px;
}
</style>
