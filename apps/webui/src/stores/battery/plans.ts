import { i18n } from "@/shared/i18n";
import { computed, type Ref } from "vue";
import { BinaryFlag, type CurrentConfig, type Settings } from "@/shared";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

export function createBatteryPlans(
  settings: Settings,
  current: CurrentConfig,
  currentFeature: Ref<boolean>,
) {
  const powerPlan = computed(() => {
    const stop = settings.power_stop;
    const start = settings.power_start;
    if (String(stop) === "110") return t("webui.store.plan.off");
    return t("webui.store.plan.power", { stop, start });
  });

  const tempPlan = computed(() => {
    if (settings.temperature_switch === BinaryFlag.Off) return t("webui.store.plan.off");
    return t("webui.store.plan.temp", {
      stop: settings.temperature_switch_stop,
      start: settings.temperature_switch_start,
    });
  });

  const currentPlan = computed(() => {
    if (!currentFeature.value) return "--";
    if (!Number(current.current_control)) return t("webui.store.plan.off");
    const parts = [t("webui.store.plan.on")];
    if (Number(current.bypass_enable)) {
      if (Number(current.battery_stop) <= 100)
        parts.push(t("webui.store.plan.bypass_level", { level: current.battery_stop }));
      if (Number(current.bypass_temp) <= 100)
        parts.push(t("webui.store.plan.bypass_temp", { temp: current.bypass_temp }));
      if ((current.bypass_schedule || []).length)
        parts.push(t("webui.store.plan.bypass_schedule"));
    }
    if (Number(current.slow_charge) <= 100)
      parts.push(t("webui.store.plan.slow", { level: current.slow_charge }));
    if (Number(current.usb_slow_block_enable))
      parts.push(t("webui.store.plan.usb", { level: current.usb_slow_block_min_level }));
    if (Number(current.temperature_current)) parts.push(t("webui.store.plan.temp_limit"));
    if (Number(current.app_limit)) parts.push(t("webui.store.plan.app_limit"));
    return parts.join(" · ");
  });

  const fullPlan = computed(() =>
    settings.charge_full === BinaryFlag.On
      ? t("webui.store.plan.on")
      : t("webui.store.plan.off"),
  );
  const resetPlan = computed(() =>
    settings.power_reset === BinaryFlag.On
      ? t("webui.store.plan.on")
      : t("webui.store.plan.off"),
  );
  const compatPlan = computed(() =>
    settings.compatibility_mode === BinaryFlag.On
      ? t("webui.store.plan.on")
      : t("webui.store.plan.off"),
  );

  return {
    powerPlan,
    tempPlan,
    currentPlan,
    fullPlan,
    resetPlan,
    compatPlan,
  };
}
