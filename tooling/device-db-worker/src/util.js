export const PATH_OK = /^\/(sys|proc)\//;
export const UA = "qsc-device-db-worker";
export const DIAG_FILE_MAX = 512 * 1024;
/** 与模块 INLINE_MAX 对齐 */
export const DIAG_INLINE_MAX = 48000;

export function sanitize(s) {
  return (
    String(s || "")
      .replace(/[^A-Za-z0-9._-]+/g, "_")
      .replace(/^_+|_+$/g, "")
      .slice(0, 64) || "unknown"
  );
}

export function shortHash(s) {
  // FNV-1a 32-bit → hex（Worker 无 node:crypto；足够做文件名短摘要）
  let h = 0x811c9dc5;
  const str = String(s || "");
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 0x01000193);
  }
  return (h >>> 0).toString(16).padStart(8, "0");
}

export function normalizeMatch(s) {
  return String(s || "")
    .trim()
    .toLowerCase();
}
