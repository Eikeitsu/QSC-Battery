import { APP } from "@/shared/config/app";
import { PATHS } from "@/shared/config/paths";
import { i18n } from "@/shared/i18n";
import { spawnExec } from "./ksu";

export type LogExportResult =
  { ok: true; path: string; kind: "tar" | "dir" } | { ok: false; message: string };

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

const EXPORT_ERR_KEYS: Record<string, string> = {
  cannot_create_download: "webui.log.export.err.cannot_create_download",
  cannot_create_dir: "webui.log.export.err.cannot_create_dir",
  no_files: "webui.log.export.err.no_files",
};

function exportErrMessage(code: string): string {
  const key = EXPORT_ERR_KEYS[code];
  if (key) return t(key);
  return code;
}

/**
 * 收集排障材料到 /sdcard/Download。
 * 优先打成 .tar.gz（tar 打包 + gzip 压缩）；失败则保留文件夹。
 */
export async function exportLogsToSdcard(): Promise<LogExportResult> {
  const script = `
MODDIR='${PATHS.MODDIR}'
DATADIR='${PATHS.DATADIR}'
STAMP="$(date +%Y%m%d_%H%M%S 2>/dev/null || echo unknown)"
OUT_DIR=/sdcard/Download
[ -d "$OUT_DIR" ] || OUT_DIR=/sdcard
mkdir -p "$OUT_DIR" 2>/dev/null || { echo 'ERR=cannot_create_download'; exit 1; }
NAME="QSC-Battery_logs_$STAMP"
ST="$OUT_DIR/$NAME"
rm -rf "$ST" 2>/dev/null
mkdir -p "$ST" 2>/dev/null || { echo 'ERR=cannot_create_dir'; exit 1; }

if [ -f '${PATHS.LOG_FILE}' ]; then
  tail -c 4194304 '${PATHS.LOG_FILE}' >"$ST/log.log" 2>/dev/null || true
fi
[ -f '${PATHS.CHARGE_EVENTS}' ] && cp -f '${PATHS.CHARGE_EVENTS}' "$ST/charge_events.log" 2>/dev/null || true
if [ -f '${PATHS.CHARGE_HISTORY}' ]; then
  tail -n 800 '${PATHS.CHARGE_HISTORY}' >"$ST/charge_history.csv" 2>/dev/null || true
fi
{
  for p in /data/system/qsc_xp.log /data/local/tmp/qsc_xp.log /cache/qsc_xp.log "$DATADIR/xp.log"; do
    [ -f "$p" ] && { echo "===== $p ====="; cat "$p"; echo; }
  done
} >"$ST/xp.log" 2>/dev/null || true

[ -f "$MODDIR/module.prop" ] && cp -f "$MODDIR/module.prop" "$ST/module.prop" 2>/dev/null || true
[ -f '${PATHS.CONF}' ] && cp -f '${PATHS.CONF}' "$ST/config.conf" 2>/dev/null || true
[ -f '${PATHS.POWER_CONF}' ] && cp -f '${PATHS.POWER_CONF}' "$ST/power.conf" 2>/dev/null || true
[ -f '${PATHS.NOTIFY_CONF}' ] && cp -f '${PATHS.NOTIFY_CONF}' "$ST/notify.conf" 2>/dev/null || true
[ -f '${PATHS.CURRENT_CONF}' ] && cp -f '${PATHS.CURRENT_CONF}' "$ST/current.json" 2>/dev/null || true

for f in service_start.log service_diag service_power_stats \\
  qscd_features qscd_unusable qscd_last_wake_reason resume_fail_hint \\
  power_switch active_switch debug_on hot_update_charge_dirty; do
  [ -e "$DATADIR/$f" ] && cp -af "$DATADIR/$f" "$ST/$f" 2>/dev/null || true
done
HU=/data/adb/qsc/runtime/diagnostics/hot_update.log
[ -f "$HU" ] && cp -f "$HU" "$ST/hot_update.log" 2>/dev/null || true
[ -f /sdcard/qsc_diagnose.txt ] && cp -f /sdcard/qsc_diagnose.txt "$ST/qsc_diagnose.txt" 2>/dev/null || true

{
  echo "QSC-Battery bugreport"
  echo "exported_at=$STAMP"
  echo "source=webui"
  echo "module_id=${APP.moduleId}"
  echo "---"
  if [ -f "$MODDIR/bin/lib/device_identity.sh" ]; then
    . "$MODDIR/bin/lib/device_identity.sh" 2>/dev/null || true
    if type qsc_device_identity_print_kv >/dev/null 2>&1; then
      qsc_device_identity_print_kv
    else
      echo "model=$(getprop ro.product.model 2>/dev/null)"
      echo "device=$(getprop ro.product.device 2>/dev/null)"
      echo "fingerprint=$(getprop ro.build.fingerprint 2>/dev/null)"
      echo "sdk=$(getprop ro.build.version.sdk 2>/dev/null)"
      echo "release=$(getprop ro.build.version.release 2>/dev/null)"
    fi
  else
    echo "model=$(getprop ro.product.model 2>/dev/null)"
    echo "device=$(getprop ro.product.device 2>/dev/null)"
    echo "fingerprint=$(getprop ro.build.fingerprint 2>/dev/null)"
    echo "sdk=$(getprop ro.build.version.sdk 2>/dev/null)"
    echo "release=$(getprop ro.build.version.release 2>/dev/null)"
  fi
  echo "magisk=$(magisk -v 2>/dev/null || true)"
  [ -f "$DATADIR/power_switch" ] && echo power_switch=1 || echo power_switch=0
  [ -f '${PATHS.DEBUG_ON}' ] && echo debug_on=1 || echo debug_on=0
  [ -f '${PATHS.MODULE_OFF_FLAG}' ] && echo module_off=1 || echo module_off=0
  [ -f /data/system/qsc_xp_alive ] && echo xp_alive=1 || echo xp_alive=0
} >"$ST/meta.txt" 2>/dev/null

chmod -R a+r "$ST" 2>/dev/null || true
n="$(find "$ST" -type f 2>/dev/null | wc -l | tr -d ' ')"
case "$n" in ""|0) echo 'ERR=no_files'; exit 1 ;; esac

TAR="$OUT_DIR/$NAME.tar.gz"
rm -f "$TAR" 2>/dev/null
if command -v tar >/dev/null 2>&1; then
  (cd "$OUT_DIR" && tar -czf "$NAME.tar.gz" "$NAME") 2>/dev/null && [ -s "$TAR" ] && {
    rm -rf "$ST" 2>/dev/null
    echo "OK=tar:$TAR"
    exit 0
  }
fi
echo "OK=dir:$ST"
`.trim();

  const r = await spawnExec(script, 60_000);
  const out = `${r.stdout || ""}\n${r.stderr || ""}`;
  const err = out.match(/ERR=([^\n\r]+)/);
  if (err) return { ok: false, message: exportErrMessage(err[1].trim()) };
  const ok = out.match(/OK=(tar|dir):([^\n\r]+)/);
  if (!ok) {
    if (r.errno === -2) return { ok: false, message: t("webui.log.export.timeout") };
    return {
      ok: false,
      message:
        r.errno !== 0
          ? t("webui.log.export.failed_rc", { code: r.errno })
          : t("webui.log.export.failed_empty"),
    };
  }
  return {
    ok: true,
    kind: ok[1] === "dir" ? "dir" : "tar",
    path: ok[2].trim(),
  };
}
