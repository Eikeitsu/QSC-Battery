import { PATHS } from "@/shared/config/paths";
import { exec } from "./ksu";

export type DeviceReportKind = "device-report" | "device-adapt";

export async function readDeviceReportConsent(): Promise<boolean> {
  const r = await exec(`cat '${PATHS.DATADIR}/device_report_consent' 2>/dev/null`, 5_000);
  return /^1\b/.test((r.stdout || "").trim());
}

export async function setDeviceReportConsent(on: boolean): Promise<boolean> {
  const v = on ? "1" : "0";
  const r = await exec(
    `mkdir -p '${PATHS.DATADIR}' 2>/dev/null; echo ${v} > '${PATHS.DATADIR}/device_report_consent'`,
    5_000,
  );
  return r.errno === 0;
}

/** 经模块 shell 组包并 POST（shell 内 org→net→dev 回退）；无网时返回错误文案 */
export async function submitDeviceReport(
  kind: DeviceReportKind,
): Promise<{ ok: boolean; message: string }> {
  const script = [
    `MODDIR='${PATHS.MODDIR}'`,
    `. "$MODDIR/bin/common.sh" || exit 1`,
    kind === "device-adapt"
      ? `qsc_device_report_post device-adapt; echo RC:$?`
      : `qsc_device_report_post device-report; echo RC:$?`,
  ].join("; ");
  const r = await exec(script, 45_000);
  const out = `${r.stdout || ""}\n${r.stderr || ""}`;
  const m = out.match(/RC:(\d+)/);
  const rc = m ? Number(m[1]) : r.errno;
  if (rc === 0) {
    return {
      ok: true,
      message:
        kind === "device-adapt"
          ? "已提交（将创建 GitHub Issue）"
          : "已入队（将批量开草稿 PR 入库）",
    };
  }
  if (rc === 2) {
    return {
      ok: false,
      message: "设备无 curl/wget，已写入 pending，请稍后重试或用 APP 提交",
    };
  }
  const err = (
    await exec(`cat '${PATHS.DATADIR}/device_report_last_error' 2>/dev/null`, 3_000)
  ).stdout.trim();
  const resp = (
    await exec(`cat '${PATHS.DATADIR}/device_report_last_response' 2>/dev/null`, 3_000)
  ).stdout.trim();
  if (/duplicate_device/.test(`${err}\n${resp}`)) {
    return { ok: false, message: "该机型已有适配 Issue，请先搜索仓库 Issues 再补充评论" };
  }
  if (/duplicate|409/.test(`${err}\n${resp}`)) {
    return { ok: false, message: "资料库已有相同记录（排重）" };
  }
  return {
    ok: false,
    message: err || resp || `提交失败 (rc=${rc})`,
  };
}
