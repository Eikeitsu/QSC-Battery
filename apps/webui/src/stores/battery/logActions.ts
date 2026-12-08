import { closeToast, showSuccessToast, showToast } from "vant";
import { i18n } from "@/shared/i18n";
import { PATHS } from "@/shared";
import * as api from "@/shared/api";
import type { Ref } from "vue";

function shortExportPath(path: string): string {
  const m = path.match(/\/(Download\/[^/]+)$/);
  if (m) return m[1];
  const base = path.split("/").pop();
  return base || path;
}

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

export function createLogActions(
  logText: Ref<string>,
  logLines: Ref<number>,
  logSize: Ref<string>,
) {
  async function refreshLog(showTip = false): Promise<void> {
    const [logR, sizeR] = await Promise.all([
      api.exec(`tail -n 80 '${PATHS.LOG_FILE}' 2>/dev/null`),
      api.exec(`wc -c < '${PATHS.LOG_FILE}' 2>/dev/null`),
    ]);
    const text = logR.stdout.trim();
    logText.value = text || t("webui.store.log.empty_hint");
    logLines.value = text ? text.split("\n").filter(Boolean).length : 0;
    const sizeRaw = parseInt(sizeR.stdout.trim(), 10);
    if (Number.isNaN(sizeRaw)) logSize.value = "--";
    else if (sizeRaw < 1024) logSize.value = `${sizeRaw} B`;
    else if (sizeRaw < 1024 * 1024) logSize.value = `${(sizeRaw / 1024).toFixed(1)} KB`;
    else logSize.value = `${(sizeRaw / 1024 / 1024).toFixed(2)} MB`;
    if (!showTip) return;
    if (logR.errno === -2) showToast(t("webui.store.log.read_timeout"));
    else showSuccessToast(t("webui.store.log.refreshed"));
  }

  async function clearLog(): Promise<void> {
    await api.exec(`: > '${PATHS.LOG_FILE}'`);
    await refreshLog(false);
    showSuccessToast(t("webui.store.log.cleared"));
  }

  async function exportLogs(): Promise<boolean> {
    showToast({ message: t("webui.store.log.saving"), duration: 0 });
    try {
      const result = await api.exportLogsToSdcard();
      closeToast();
      if (!result.ok) {
        showToast(result.message);
        return false;
      }
      showToast({
        message: t("webui.store.log.saved", { path: shortExportPath(result.path) }),
        duration: 2200,
      });
      return true;
    } catch {
      closeToast();
      showToast(t("webui.store.log.save_failed"));
      return false;
    }
  }

  return { refreshLog, clearLog, exportLogs };
}
