import { exec, io, spawnExec } from "./ksu";

function bytesToBase64(slice: Uint8Array): string {
  const parts: string[] = [];
  const step = 0x8000;
  for (let i = 0; i < slice.length; i += step) {
    parts.push(
      String.fromCharCode(...slice.subarray(i, Math.min(i + step, slice.length))),
    );
  }
  return btoa(parts.join(""));
}

/**
 * 将二进制数据写入 root 文件系统目标路径。
 * 优先使用 kernelsu-alt 的 io.FileOutputStream（1 MiB base64 分片，避免 shell bridge 过载）；
 * 不支持 io API 的旧运行时自动降级到非阻塞 spawnExec。
 */
export async function writeBinaryFile(dest: string, data: ArrayBuffer): Promise<boolean> {
  const bytes = new Uint8Array(data);
  const dir = dest.replace(/\/[^/]+$/, "");

  if (io.support) {
    try {
      const dirFile = io.File(dir);
      if (!dirFile.exists()) dirFile.mkdirs();
      const stream = io.FileOutputStream();
      const id = stream.open(dest, false);
      if (id) {
        let ioOk = true;
        try {
          const ioChunk = 1024 * 1024;
          for (let i = 0; i < bytes.length; i += ioChunk) {
            const slice = bytes.subarray(i, Math.min(i + ioChunk, bytes.length));
            if (!stream.write(id, bytesToBase64(slice))) {
              ioOk = false;
              break;
            }
          }
          if (ioOk) stream.flush(id);
        } finally {
          stream.close(id);
        }
        if (ioOk && io.File(dest).length() > 0) return true;
      }
    } catch {
      /* fall back to shell writer */
    }
  }

  const init = await spawnExec(`mkdir -p '${dir}' && : > '${dest}' && echo ok`, 10_000);
  if (!(init.stdout || "").includes("ok")) return false;
  const chunk = 18 * 1024;
  for (let i = 0; i < bytes.length; i += chunk) {
    const slice = bytes.subarray(i, Math.min(i + chunk, bytes.length));
    const b64 = bytesToBase64(slice);
    const r = await spawnExec(`echo '${b64}' | base64 -d >> '${dest}'`, 60_000);
    if (r.errno === -1) return false;
  }
  const check = await exec(`[ -s '${dest}' ] && echo ok`, 5_000);
  return (check.stdout || "").includes("ok");
}
