import { DIAG_INLINE_MAX } from "./util.js";
import { createDiagnoseGist } from "./github.js";

export function resolveDiagnoseFull(body, diagnoseFile) {
  if (typeof diagnoseFile === "string" && diagnoseFile.trim()) return diagnoseFile;
  if (typeof body.diagnose_file === "string" && body.diagnose_file.trim()) {
    return body.diagnose_file;
  }
  if (typeof body.diagnose_file_b64 === "string" && body.diagnose_file_b64.trim()) {
    try {
      return atob(body.diagnose_file_b64.replace(/\s/g, ""));
    } catch {
      return "";
    }
  }
  return "";
}

/**
 * 优先 Issue 正文内联诊断（更快）；仅当原文超出 INLINE_MAX / 已截断时才建 Gist。
 */
export async function attachDiagnoseIfAny(token, body, diagnoseFile) {
  const excerpt = typeof body.diagnose_excerpt === "string" ? body.diagnose_excerpt : "";
  const bytes = Number(body.diagnose_bytes) || 0;
  const flaggedTrunc = body.diagnose_truncated === true;
  const full = resolveDiagnoseFull(body, diagnoseFile);
  const needGist =
    flaggedTrunc ||
    (full && full.length > DIAG_INLINE_MAX) ||
    (bytes > 0 && bytes > DIAG_INLINE_MAX);

  if (!needGist) {
    // 未截断：正文摘要即全文
    return {
      ...body,
      diagnose_truncated: false,
      diagnose_excerpt: excerpt || full || undefined,
    };
  }

  if (!full.trim()) {
    // 超限但没收到原文件：保留摘要并标记截断
    return { ...body, diagnose_truncated: true };
  }

  const url = await createDiagnoseGist(token, body, full);
  return {
    ...body,
    diagnose_truncated: true,
    diagnose_excerpt: excerpt || full.slice(0, DIAG_INLINE_MAX),
    diagnose_gist_url: url || undefined,
  };
}
