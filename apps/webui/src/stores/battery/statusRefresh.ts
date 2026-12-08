import { showSuccessToast, showToast } from "vant";
import { i18n } from "@/shared/i18n";
import { BinaryFlag, BadgeType, type StatusState } from "@/shared";
import * as api from "@/shared/api";
import type { Ref } from "vue";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

export type StatusRefreshCtx = {
  bridgeOk: Ref<boolean>;
  deviceName: Ref<string>;
  status: StatusState;
  lastStatusAtMs?: Ref<number>;
};

export async function refreshStatusInternal(
  ctx: StatusRefreshCtx,
  priority: api.ExecPriority = "high",
): Promise<boolean> {
  const { bridgeOk, deviceName, status } = ctx;

  if (!api.hasBridge()) {
    bridgeOk.value = false;
    deviceName.value = t("webui.store.status.no_bridge");
    status.badge = t("webui.store.status.open_manager_ksu");
    status.badgeType = BadgeType.Danger;
    return false;
  }

  const { value: bundle, result: statusResult } = await api.loadStatusBundle(priority);

  if (statusResult.errno === -2) {
    status.badge = t("webui.store.status.read_timeout_badge");
    status.badgeType = BadgeType.Warning;
    return false;
  }

  bridgeOk.value = true;
  const level = bundle.snapshot.level;
  const rawTemp = parseInt(bundle.snapshot.temp, 10);
  const tempC = Number.isNaN(rawTemp)
    ? null
    : rawTemp > 200
      ? Math.round(rawTemp / 10)
      : rawTemp;
  const moduleOff = bundle.moduleOff === BinaryFlag.On;
  const chargingStopped = bundle.chargingStopped === BinaryFlag.On;
  const chargeStatus =
    bundle.snapshot.status === "2"
      ? "Charging"
      : bundle.snapshot.status === "5"
        ? "Full"
        : bundle.snapshot.status === "3"
          ? "Discharging"
          : bundle.snapshot.status === "4"
            ? "Not charging"
            : bundle.snapshot.status;

  status.level = level || "--";
  status.temp = tempC !== null ? String(tempC) : "--";
  status.moduleOn = !moduleOff;

  const descRaw = bundle.description;
  const bracket = descRaw.match(/\[([^\]]+)\]/);
  const bracketBody = bracket ? bracket[1].trim() : "";
  const [majorPart, ...innerParts] = bracketBody ? bracketBody.split("|") : [""];
  const majorDesc = (majorPart || "").trim();
  const innerDesc = innerParts.join("|").trim();
  const restDesc = descRaw.replace(/\[[^\]]*\]\s*/, "").trim();
  const bits = [innerDesc, restDesc].filter(Boolean);
  if (bits.length) status.desc = bits.join(" · ");

  let badgeType: BadgeType = BadgeType.Primary;
  if (moduleOff) {
    status.badge = majorDesc || t("webui.store.status.module_off");
    badgeType = BadgeType.Danger;
  } else if (chargingStopped) {
    status.badge = majorDesc || t("webui.store.status.stopped_waiting");
    badgeType = BadgeType.Warning;
  } else if (bundle.failed === BinaryFlag.On) {
    status.badge = majorDesc || t("webui.store.status.stop_maybe_failed");
    badgeType = BadgeType.Warning;
    status.desc = t("webui.store.status.test_switch_hint");
  } else if (chargeStatus === "Charging" || chargeStatus === "Full") {
    status.badge = majorDesc || t("webui.store.status.charging");
    badgeType = BadgeType.Success;
  } else {
    status.badge = majorDesc || t("webui.store.status.not_charging");
    badgeType = BadgeType.Primary;
  }
  status.badgeType = badgeType;

  const statusMap: Record<string, string> = {
    Charging: t("webui.store.status.charging"),
    Full: t("webui.store.status.full"),
    Discharging: t("webui.store.status.not_charging"),
    "Not charging": t("webui.store.status.not_charging"),
    Unknown: t("webui.store.status.unknown"),
  };
  if (moduleOff) status.chargeLabel = t("webui.store.status.module_off_short");
  else if (chargingStopped) status.chargeLabel = t("webui.store.status.stopped_short");
  else status.chargeLabel = statusMap[chargeStatus] || chargeStatus || "--";

  const voltRaw = parseInt(bundle.voltage, 10);
  status.voltage = Number.isNaN(voltRaw)
    ? "--"
    : voltRaw > 100000
      ? (voltRaw / 1000000).toFixed(2)
      : (voltRaw / 1000).toFixed(2);

  // 内核 current_now 充电多为负；界面约定充电为正、放电为负（#3）
  const currRaw = parseInt(bundle.current, 10);
  if (Number.isNaN(currRaw)) {
    status.currentMa = "--";
  } else {
    const scaled = Math.abs(currRaw) > 10000 ? currRaw / 1000 : currRaw;
    status.currentMa = String(Math.round(-scaled));
  }

  status.version = bundle.version || "--";

  const battMap: Record<string, string> = {};
  for (const line of bundle.batteryInfo.split("\n")) {
    const i = line.indexOf("=");
    if (i <= 0) continue;
    battMap[line.slice(0, i).trim()] = line.slice(i + 1).trim();
  }
  status.health = battMap.health || "--";
  status.soh = battMap.soh || "--";
  status.designMah = battMap.design_mah || "--";
  status.fullMah = battMap.full_mah || "--";
  status.cycleCount = battMap.cycle_count || "--";

  const now = new Date();
  status.updatedAt = [
    String(now.getHours()).padStart(2, "0"),
    String(now.getMinutes()).padStart(2, "0"),
    String(now.getSeconds()).padStart(2, "0"),
  ].join(":");
  if (ctx.lastStatusAtMs) ctx.lastStatusAtMs.value = now.getTime();

  return true;
}

export function createStatusRefresh(ctx: StatusRefreshCtx) {
  let refreshInFlight: Promise<boolean> | null = null;
  let refreshTipPending = false;
  let refreshDirty = false;

  async function refreshStatus(showTip = false): Promise<void> {
    if (showTip) refreshTipPending = true;
    // 合并并发请求：打脏标；持有者补刷，避免叠桥或丢掉最新
    refreshDirty = true;
    while (refreshDirty || refreshInFlight) {
      if (refreshInFlight) {
        await refreshInFlight;
        if (!refreshDirty) return;
        continue;
      }
      if (!refreshDirty) return;
      refreshDirty = false;
      const priority = refreshTipPending ? "high" : "low";
      const request = refreshStatusInternal(ctx, priority);
      refreshInFlight = request;
      try {
        const ok = await request;
        if (refreshTipPending) {
          refreshTipPending = false;
          if (ok)
            showSuccessToast({
              message: t("webui.store.status.refreshed"),
              duration: 1200,
            });
          else showToast(t("webui.store.status.read_timeout"));
        }
      } catch {
        if (refreshTipPending) {
          refreshTipPending = false;
          showToast(t("webui.store.status.read_failed"));
        }
      } finally {
        if (refreshInFlight === request) refreshInFlight = null;
      }
    }
  }

  return { refreshStatus };
}
