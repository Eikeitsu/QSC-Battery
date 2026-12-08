/** 电池展示用文案 / 数值解析（三主题共用） */

import { i18n } from "@/shared/i18n";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

const HEALTH_KEYS: Record<string, string> = {
  Good: "webui.battery.health.good",
  Cold: "webui.battery.health.cold",
  Dead: "webui.battery.health.dead",
  Overheat: "webui.battery.health.overheat",
  "Over voltage": "webui.battery.health.over_voltage",
  OverVoltage: "webui.battery.health.over_voltage",
  "Unspecified failure": "webui.battery.health.unspecified_failure",
  UnspecifiedFailure: "webui.battery.health.unspecified_failure",
  Unknown: "webui.battery.health.unknown",
  Warm: "webui.battery.health.warm",
  Cool: "webui.battery.health.cool",
};

export function healthLabel(raw: string | undefined | null): string {
  const h = (raw || "").trim();
  if (!h || h === "--") return "--";
  const key = HEALTH_KEYS[h] || HEALTH_KEYS[h.replace(/_/g, " ")];
  return key ? t(key) : h;
}

export function parsePercent(raw: string | undefined | null): number | null {
  const n = Number(
    String(raw ?? "")
      .replace(/%/g, "")
      .trim(),
  );
  if (!Number.isFinite(n)) return null;
  return Math.max(0, Math.min(100, Math.round(n)));
}

export function formatMah(raw: string | undefined | null): string {
  const v = (raw || "").trim();
  if (!v || v === "--") return "--";
  return `${v} mAh`;
}

/** 满充相对设计容量的保留比例；缺数据返回 null */
export function capacityRetention(
  fullMah: string | undefined | null,
  designMah: string | undefined | null,
): number | null {
  const full = Number(String(fullMah ?? "").trim());
  const design = Number(String(designMah ?? "").trim());
  if (!Number.isFinite(full) || !Number.isFinite(design) || design <= 0) return null;
  return Math.max(0, Math.min(100, Math.round((full * 100) / design)));
}

export function isChargingLabel(chargeLabel: string | undefined | null): boolean {
  return (chargeLabel || "").trim() === t("webui.store.status.charging");
}
