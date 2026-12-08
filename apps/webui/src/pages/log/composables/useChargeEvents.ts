import { computed, onMounted, ref } from "vue";
import type { ChargeEvent, ChargeEventType } from "@/shared/api/events";
import { loadChargeEvents } from "@/shared/api/events";
import { i18n } from "@/shared/i18n";

const tt = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

export function eventTypeLabel(type: ChargeEventType | string): string {
  const key = `webui.log.event.${type}`;
  const translated = tt(key);
  return translated === key ? String(type) : translated;
}

/** @deprecated use eventTypeLabel — Proxy keeps old call sites working */
export const EVENT_TYPE_LABELS: Record<ChargeEventType, string> = new Proxy(
  {} as Record<ChargeEventType, string>,
  {
    get: (_t, prop: string) => eventTypeLabel(prop as ChargeEventType),
  },
);

export function eventTone(t: ChargeEventType): string {
  switch (t) {
    case "CHARGE_STOP":
      return "warn";
    case "CHARGE_START":
      return "ok";
    case "UNPLUG":
      return "muted";
    case "WARNING":
    case "THERMAL":
      return "danger";
    default:
      return "soft";
  }
}

export function useChargeEvents(maxLines = 80) {
  const events = ref<ChargeEvent[]>([]);
  const loadingEvents = ref(false);

  const eventSummary = computed(() => {
    if (!events.value.length) return tt("webui.log.no_events");
    const last = events.value[events.value.length - 1]!;
    const typeLabel = eventTypeLabel(last.type);
    return tt("webui.log.events_summary", {
      count: events.value.length,
      time: last.timeText,
      type: typeLabel,
      extra: last.level != null ? ` ${last.level}%` : "",
    });
  });

  const eventsNewestFirst = computed(() => events.value.slice().reverse());

  async function refreshEvents() {
    loadingEvents.value = true;
    try {
      events.value = await loadChargeEvents(maxLines);
    } finally {
      loadingEvents.value = false;
    }
  }

  onMounted(() => {
    void refreshEvents();
  });

  return {
    events,
    eventsNewestFirst,
    loadingEvents,
    eventSummary,
    refreshEvents,
  };
}
