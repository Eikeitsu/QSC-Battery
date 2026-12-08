/** WebUI：下载模块 zip → 无人值守 CLI 刷入（失败再打开管理器）。 */
import { exec } from "./ksu";
import { PATHS } from "@/shared/config/paths";
import { APP } from "@/shared/config/app";
import { i18n } from "@/shared/i18n";
import { toChannelAssetUrl } from "@/shared/lib/githubCdn";
import { silentUnlinkFile } from "./silentUnlink";

const t = (key: string, params?: Record<string, unknown>) =>
  (params ? i18n.global.t(key, params) : i18n.global.t(key)) as string;

export interface LocalModuleInfo {
  version: string;
  versionCode: number;
}

/** 与 APP ModulePaths.INSTALL_AUTO 一致：customize.sh 见此文件则跳过音量键 */
const INSTALL_AUTO = "/data/adb/qsc/install_auto";

/** 与 module/install/migrate.sh QSC_CLEAN_CUTOVER_CODE 对齐 */
export const CLEAN_CUTOVER_CODE = 2026091701;

/** 常见模块管理器包名（CLI 失败时兜底；与 module manager_viewers.sh 对齐）。 */
const MANAGER_PACKAGES = [
  "com.topjohnwu.magisk",
  "io.github.vvb2060.magisk",
  "io.github.huskydg.magisk",
  "com.rifsxd.ksunext",
  "me.weishu.kernelsu",
  "com.tiann.kernelsu",
  "com.sukisu.nova",
  "com.sukisu.ultra",
  "org.bakasu.bakasu",
  "com.resukisu.resukisu",
  "me.yuki.fina",
  "me.bmax.apatch",
  "me.garfieldhan.apatch.next",
  "me.yuki.aster",
  "me.yuki.folk",
  "com.dergoogler.mmrl",
  "com.dergoogler.mmrl.wx",
  "com.dergoogler.mmrl.ksuwebui",
  "io.github.a13e300.ksuwebui",
  "com.yujincheng1994.wx",
] as const;

const INSTALL_TIMEOUT_MS = 300_000;

const MODULES_UPDATE = `/data/adb/modules_update/${APP.moduleId}`;

function parseModulePropText(text: string): LocalModuleInfo | null {
  let version = "";
  let versionCode = 0;
  for (const line of text.split(/\r?\n/)) {
    const v = line.match(/^version=(.*)$/);
    if (v) version = (v[1] || "").trim();
    const c = line.match(/^versionCode=(.*)$/);
    if (c) versionCode = Number((c[1] || "").trim()) || 0;
  }
  if (!version && !versionCode) return null;
  return { version, versionCode };
}

export async function readLocalModule(): Promise<LocalModuleInfo | null> {
  // 强制完整重装后、重启前：新包常在 modules_update；同时读两处以取较高 versionCode。
  const r = await exec(
    [
      `A='${PATHS.MODDIR}/module.prop'`,
      `B='${MODULES_UPDATE}/module.prop'`,
      `out=''`,
      `for f in "$A" "$B"; do`,
      `  [ -f "$f" ] || continue`,
      `  t=$(grep -E '^(version|versionCode)=' "$f" 2>/dev/null || true)`,
      `  [ -n "$t" ] || continue`,
      `  c=$(printf '%s\\n' "$t" | sed -n 's/^versionCode=//p' | head -n1 | tr -d ' \\r')`,
      `  case "$c" in ''|*[!0-9]*) c=0 ;; esac`,
      `  printf 'CODE=%s\\n%s\\n--\\n' "$c" "$t"`,
      `done`,
    ].join("\n"),
    8_000,
  );
  const raw = r.stdout || "";
  if (!raw.trim()) return null;
  let best: LocalModuleInfo | null = null;
  for (const block of raw.split("--\n")) {
    const codeLine = block.match(/^CODE=(\d+)/m);
    const info = parseModulePropText(block);
    if (!info) continue;
    if (codeLine) info.versionCode = Number(codeLine[1]) || info.versionCode;
    if (!best || info.versionCode >= best.versionCode) best = info;
  }
  return best;
}

function shellQuote(s: string): string {
  return `'${String(s).replace(/'/g, `'\\''`)}'`;
}

async function writeBinaryFile(dest: string, data: ArrayBuffer): Promise<boolean> {
  const bytes = new Uint8Array(data);
  const dir = dest.replace(/\/[^/]+$/, "");
  const init = await exec(`mkdir -p '${dir}' && : > '${dest}' && echo ok`, 10_000);
  if (!(init.stdout || "").includes("ok")) return false;
  const chunk = 18 * 1024;
  for (let i = 0; i < bytes.length; i += chunk) {
    const slice = bytes.subarray(i, Math.min(i + chunk, bytes.length));
    let bin = "";
    for (let j = 0; j < slice.length; j++) bin += String.fromCharCode(slice[j]!);
    const b64 = btoa(bin);
    const r = await exec(`echo '${b64}' | base64 -d >> '${dest}'`, 60_000);
    if (r.errno === -1) return false;
  }
  const check = await exec(`[ -s '${dest}' ] && echo ok`, 5_000);
  return (check.stdout || "").includes("ok");
}

async function downloadZip(
  url: string,
  zip: string,
): Promise<{ ok: boolean; detail: string }> {
  const u = shellQuote(url);
  const z = shellQuote(zip);
  const dir = zip.replace(/\/[^/]+$/, "");

  try {
    const resp = await fetch(url, { headers: { "User-Agent": "QSC-Battery-WebUI" } });
    if (resp.ok) {
      const buf = await resp.arrayBuffer();
      if (buf.byteLength > 0 && (await writeBinaryFile(zip, buf))) {
        return { ok: true, detail: `webview bytes=${buf.byteLength}` };
      }
    }
  } catch {
    /* curl fallback */
  }

  const script = [
    `mkdir -p '${dir}'`,
    `rm -f ${z}`,
    `OK=0`,
    `(command -v curl >/dev/null && curl -fsSL --connect-timeout 15 --max-time 180 -o ${z} ${u} && OK=1) || true`,
    `[ "$OK" = 1 ] || (command -v wget >/dev/null && wget -q -O ${z} ${u} && OK=1) || true`,
    `[ "$OK" = 1 ] && [ -s ${z} ] || { echo error=download_failed; exit 0; }`,
    `echo downloaded=1`,
  ].join("\n");
  const r = await exec(script, 240_000);
  const out = `${r.stdout || ""}\n${r.stderr || ""}`.trim();
  if (/error=download_failed/.test(out) || !/downloaded=1/.test(out)) {
    return { ok: false, detail: out };
  }
  return { ok: true, detail: out };
}

async function enableUnattended(): Promise<void> {
  await exec(`mkdir -p /data/adb/qsc && touch '${INSTALL_AUTO}'`, 5_000);
}

async function clearUnattended(): Promise<void> {
  silentUnlinkFile(INSTALL_AUTO);
}

/** Root CLI 刷入；任一成功即返回。customize 已跑过则不再试下一个安装器，避免循环刷入。 */
async function installModuleCli(zip: string): Promise<{ ok: boolean; detail: string }> {
  const path = zip.replace(/'/g, "");
  const attempts = [
    `magisk --install-module '${path}'`,
    `ksud module install '${path}'`,
    `/data/adb/ksud module install '${path}'`,
    `nsenter --mount=/proc/1/ns/mnt -- /data/adb/ksud module install '${path}'`,
    `nsenter --mount=/proc/1/ns/mnt -- /data/adb/magisk/magisk --install-module '${path}'`,
    `/data/adb/ap/bin/apd module install '${path}'`,
    `nsenter --mount=/proc/1/ns/mnt -- /data/adb/ap/bin/apd module install '${path}'`,
  ];
  const logs: string[] = [];
  for (const cmd of attempts) {
    logs.push(`$ ${cmd}`);
    const r = await exec(cmd, INSTALL_TIMEOUT_MS);
    const out = `${r.stdout || ""}\n${r.stderr || ""}`.trim();
    if (out) logs.push(out);
    logs.push(`# exit=${r.errno}`);
    const customizeStarted = /充电控制 \(QSC-Battery\)/.test(out);
    const ok =
      r.errno === 0 ||
      /\bSuccess\b/i.test(out) ||
      /installed successfully/i.test(out) ||
      /强制完整重装完成|热更新将重启充电控制服务/.test(out);
    if (ok) {
      return { ok: true, detail: logs.join("\n") };
    }
    // 已进入本模块 customize：勿再换安装器重跑一遍
    if (customizeStarted) {
      return { ok: false, detail: logs.join("\n") };
    }
  }
  return { ok: false, detail: logs.join("\n") };
}

async function openZipInManager(zip: string): Promise<{ ok: boolean; detail: string }> {
  const z = shellQuote(zip);
  const pkgs = MANAGER_PACKAGES.map((p) => shellQuote(p)).join(" ");
  const script = [
    `chmod 0644 ${z} 2>/dev/null || true`,
    `URI="file://${zip}"`,
    `LAUNCHED=0`,
    `for pkg in ${pkgs}; do`,
    `  pm path "$pkg" >/dev/null 2>&1 || continue`,
    `  am start -a android.intent.action.VIEW -d "$URI" -t application/zip -p "$pkg" >/dev/null 2>&1 && LAUNCHED=1 && echo manager=$pkg && break`,
    `done`,
    `if [ "$LAUNCHED" != 1 ]; then`,
    `  am start -a android.intent.action.VIEW -d "$URI" -t application/zip >/dev/null 2>&1 && LAUNCHED=1`,
    `fi`,
    `[ "$LAUNCHED" = 1 ] && echo ok=1 || echo error=open_manager_failed`,
    `echo zip=${zip}`,
  ].join("\n");
  const r = await exec(script, 30_000);
  const out = `${r.stdout || ""}\n${r.stderr || ""}`.trim();
  return { ok: /\bok=1\b/.test(out), detail: out };
}

export type ModuleInstallMode = "cli" | "manager" | "";

/**
 * 下载 → 写 install_auto → CLI 无人值守刷入 → 清 flag。
 * CLI 失败再打开模块管理器。
 */
export async function downloadAndOpenModuleInstaller(zipUrl: string): Promise<{
  ok: boolean;
  error: string;
  detail: string;
  zipPath: string;
  mode: ModuleInstallMode;
}> {
  const url = toChannelAssetUrl(String(zipUrl || "").trim());
  if (!url) {
    return { ok: false, error: "no_url", detail: "", zipPath: "", mode: "" };
  }

  const dir = "/sdcard/Download";
  const zip = `${dir}/${APP.moduleId}-update.zip`;

  const dl = await downloadZip(url, zip);
  if (!dl.ok) {
    return {
      ok: false,
      error: "download_failed",
      detail: dl.detail,
      zipPath: "",
      mode: "",
    };
  }

  try {
    await enableUnattended();
    const cli = await installModuleCli(zip);
    if (cli.ok) {
      await clearUnattended();
      silentUnlinkFile(zip);
      return {
        ok: true,
        error: "",
        detail: `${dl.detail}\n${cli.detail}`,
        zipPath: zip,
        mode: "cli",
      };
    }

    const opened = await openZipInManager(zip);
    if (opened.ok) {
      // 管理器稍后才跑 customize：保留 install_auto，由 customize 结束时清理
      silentUnlinkFile(zip, 120);
      return {
        ok: true,
        error: "",
        detail: `${cli.detail}\n${opened.detail}`,
        zipPath: zip,
        mode: "manager",
      };
    }
    await clearUnattended();
    silentUnlinkFile(zip);
    return {
      ok: false,
      error: "install_failed",
      detail: `${cli.detail}\n${opened.detail}`,
      zipPath: zip,
      mode: "",
    };
  } catch (e) {
    await clearUnattended();
    throw e;
  }
}

export function moduleInstallErrorText(code: string): string {
  const map: Record<string, string> = {
    no_url: "webui.module_update.error.no_url",
    download_failed: "webui.module_update.error.download_failed",
    download_empty: "webui.module_update.error.download_empty",
    open_manager_failed: "webui.module_update.error.open_manager_failed",
    install_failed: "webui.module_update.error.install_failed",
    no_ksu_bridge: "webui.module_update.error.no_ksu_bridge",
  };
  const key = map[code];
  if (key) return t(key);
  return t("webui.module_update.error.generic", { code: code || "unknown" });
}
