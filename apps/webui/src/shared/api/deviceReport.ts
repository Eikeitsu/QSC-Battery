import { PATHS } from "@/shared/config/paths";
import { i18n } from "@/shared/i18n";
import { exec, spawnExec } from "./ksu";

export type DeviceReportKind = "device-report" | "device-adapt";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

/** 本地 diagnose；与网络 POST 分超时 */
const DIAGNOSE_TIMEOUT_MS = 90_000;
/** 组包 + 上传；shell 内另有 curl connect/max-time */
const NETWORK_TIMEOUT_MS = 60_000;

export async function readDeviceReportConsent(): Promise<boolean> {
  const r = await exec(`cat '${PATHS.DATADIR}/device_report_consent' 2>/dev/null`, 5_000);
  const v = (r.stdout || "").trim();
  // 无标记文件 = 默认同意；显式 0 才关闭
  return !v || /^1\b/.test(v);
}

export async function setDeviceReportConsent(on: boolean): Promise<boolean> {
  const v = on ? "1" : "0";
  const r = await exec(
    `mkdir -p '${PATHS.DATADIR}' 2>/dev/null; echo ${v} > '${PATHS.DATADIR}/device_report_consent'`,
    5_000,
  );
  return r.errno === 0;
}

function shellPrelude(): string {
  return [`MODDIR='${PATHS.MODDIR}'`, `. "$MODDIR/bin/common.sh" || exit 1`].join("; ");
}

async function hasDiagnoseFile(): Promise<boolean> {
  const r = await exec(`[ -s /sdcard/qsc_diagnose.txt ] && echo 1 || echo 0`, 5_000);
  return /(?:^|\n)1\b/.test((r.stdout || "").trim());
}

async function ensureDiagnose(): Promise<boolean> {
  const script = `${shellPrelude()}; qsc_device_report_ensure_diagnose; echo RC:$?`;
  const r = await spawnExec(script, DIAGNOSE_TIMEOUT_MS);
  const out = `${r.stdout || ""}\n${r.stderr || ""}`;
  const m = out.match(/RC:(\d+)/);
  return m ? Number(m[1]) === 0 : false;
}

/** 经模块 shell 组包并 POST（shell 内 org→net→dev 回退）；无网时返回错误文案 */
export async function submitDeviceReport(
  kind: DeviceReportKind,
): Promise<{ ok: boolean; message: string }> {
  // 适配：缺诊断时先单独跑 diagnose（本地超时），再 POST（网络超时）
  if (kind === "device-adapt" && !(await hasDiagnoseFile())) {
    const okDiag = await ensureDiagnose();
    if (!okDiag) {
      return {
        ok: false,
        message: t("webui.device_report.diagnose_failed"),
      };
    }
  }

  const script = [
    shellPrelude(),
    kind === "device-adapt"
      ? `qsc_device_report_post device-adapt; echo RC:$?`
      : `qsc_device_report_post device-report; echo RC:$?`,
  ].join("; ");
  const r = await spawnExec(script, NETWORK_TIMEOUT_MS);
  const out = `${r.stdout || ""}\n${r.stderr || ""}`;
  const m = out.match(/RC:(\d+)/);
  const rc = m ? Number(m[1]) : r.errno;
  const resp = (
    await exec(`cat '${PATHS.DATADIR}/device_report_last_response' 2>/dev/null`, 3_000)
  ).stdout.trim();
  if (rc === 0) {
    if (kind === "device-adapt") {
      const commented = /"action"\s*:\s*"commented"/.test(resp);
      return {
        ok: true,
        message: commented
          ? t("webui.device_report.commented")
          : t("webui.device_report.issue_created"),
      };
    }
    return { ok: true, message: t("webui.device_report.reported") };
  }
  if (rc === 2) {
    return {
      ok: false,
      message: t("webui.device_report.no_downloader"),
    };
  }
  if (rc === 3) {
    return {
      ok: false,
      message: t("webui.device_report.diagnose_required"),
    };
  }
  const err = (
    await exec(`cat '${PATHS.DATADIR}/device_report_last_error' 2>/dev/null`, 3_000)
  ).stdout.trim();
  if (/duplicate|409/.test(`${err}\n${resp}`)) {
    return { ok: false, message: t("webui.device_report.duplicate") };
  }
  return {
    ok: false,
    message: err || resp || t("webui.device_report.submit_failed", { code: rc }),
  };
}
