import { PATH_OK, DIAG_FILE_MAX } from "./util.js";

export function validate(body) {
  if (!body || typeof body !== "object") return "invalid body";
  if (body.schema_version !== 1) return "schema_version must be 1";
  if (body.kind !== "device-report" && body.kind !== "device-adapt") {
    return "kind must be device-report|device-adapt";
  }
  if (!body.dedupe_key || String(body.dedupe_key).length < 8) {
    return "dedupe_key required";
  }
  const id = body.identity;
  if (!id || !id.model || !id.device) return "identity.model/device required";
  for (const [label, path] of [
    ["preferred.path", body.preferred && body.preferred.path],
    ["active.path", body.active && body.active.path],
  ]) {
    if (!path) continue;
    if (typeof path !== "string" || !PATH_OK.test(path) || path.includes("..")) {
      return `${label} not allowed`;
    }
  }
  if (Array.isArray(body.candidates)) {
    if (body.candidates.length > 40) return "too many candidates";
    for (const c of body.candidates) {
      if (typeof c !== "string") return "candidate path not allowed";
      if (!c) continue;
      // 允许 "path" 或 list_switch 全条目 "path,start=…,stop=…"
      const pathOnly = c.split(",")[0];
      if (!PATH_OK.test(pathOnly) || pathOnly.includes("..")) {
        return "candidate path not allowed";
      }
    }
  }
  // 适配：preferred 最佳；无 preferred 的求助单必须有诊断（list_switch 仅附件）
  if (body.kind === "device-adapt") {
    const pref = body.preferred && body.preferred.path;
    const hasDiag =
      typeof body.diagnose_excerpt === "string" &&
      body.diagnose_excerpt.trim().length > 0;
    if (!pref && !hasDiag) {
      return "device-adapt without preferred requires diagnose_excerpt";
    }
  }
  return null;
}

export async function parseReportRequest(request) {
  const ct = request.headers.get("content-type") || "";
  if (ct.includes("multipart/form-data")) {
    const form = await request.formData();
    const meta = form.get("meta");
    if (meta == null) throw new Error("multipart missing meta");
    const raw = typeof meta === "string" ? meta : await meta.text();
    const body = JSON.parse(raw);
    let diagnoseFile = null;
    const file = form.get("diagnose");
    if (file != null) {
      if (typeof file === "string") {
        diagnoseFile = file;
      } else if (typeof file.text === "function") {
        diagnoseFile = await file.text();
      }
      if (diagnoseFile && diagnoseFile.length > DIAG_FILE_MAX) {
        diagnoseFile = diagnoseFile.slice(0, DIAG_FILE_MAX);
      }
    }
    return { body, diagnoseFile };
  }
  const body = await request.json();
  return { body, diagnoseFile: null };
}
