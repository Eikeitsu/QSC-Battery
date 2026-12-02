import { PATHS } from "@/shared/config/paths";
import { exec } from "./ksu";

export type DeviceReportKind = "device-report" | "device-adapt";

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
  const resp = (
    await exec(`cat '${PATHS.DATADIR}/device_report_last_response' 2>/dev/null`, 3_000)
  ).stdout.trim();
  if (rc === 0) {
    if (kind === "device-adapt") {
      const commented = /"action"\s*:\s*"commented"/.test(resp);
      return {
        ok: true,
        message: commented
          ? "已追加到既有适配 Issue（机器人无法在线聊，材料写在评论里）"
          : "已提交（已创建 GitHub Issue）",
      };
    }
    return { ok: true, message: "已入队（将批量开草稿 PR 入库）" };
  }
  if (rc === 2) {
    return {
      ok: false,
      message: "设备无 curl/wget，已写入 pending，请稍后重试或用 APP 提交",
    };
  }
  if (rc === 3) {
    return { ok: false, message: "请先插电完成测开关并写出 preferred，再提交适配" };
  }
  const err = (
    await exec(`cat '${PATHS.DATADIR}/device_report_last_error' 2>/dev/null`, 3_000)
  ).stdout.trim();
  if (/duplicate|409/.test(`${err}\n${resp}`)) {
    return { ok: false, message: "资料库已有相同记录（排重）" };
  }
  return {
    ok: false,
    message: err || resp || `提交失败 (rc=${rc})`,
  };
}
