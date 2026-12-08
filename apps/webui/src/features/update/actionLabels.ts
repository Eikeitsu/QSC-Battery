import type * as api from "@/shared/api";
import { i18n } from "@/shared/i18n";

export function actionBusyLabel(
  actionBusy: "" | "module" | "app" | "daemon",
  progress: api.DaemonDownloadProgress,
): string {
  const t = i18n.global.t;
  if (actionBusy === "module") return t("webui.update.action.module");
  if (actionBusy === "app") return t("webui.update.action.app");
  if (actionBusy === "daemon") {
    const labels: Record<string, string> = {
      prepare: t("webui.update.action.prepare"),
      manifest: t("webui.update.action.manifest"),
      binary: t("webui.update.action.binary"),
      verify: t("webui.update.action.verify"),
      activate: t("webui.update.action.activate"),
      done: t("webui.update.action.done"),
    };
    const stage = progress.stage;
    if (stage === "failed") return t("webui.update.action.daemon");
    return labels[stage] || t("webui.update.action.daemon");
  }
  return "";
}
