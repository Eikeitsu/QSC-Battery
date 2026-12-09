import type { AppEntry } from "@/shared/types";
import { pm, spawnExec } from "./ksu";

interface PackageInfo {
  packageName?: string;
  package?: string;
  appLabel?: string;
  name?: string;
  appName?: string;
  label?: string;
  error?: string;
}

/** KernelSU WebUI 图标协议，与管理器约定一致 */
export function appIconUrl(packageName: string): string {
  return `ksu://icon/${packageName}`;
}

function pickLabel(info?: PackageInfo | null): string {
  if (!info || info.error) return "";
  const label = info.appLabel || info.appName || info.label || info.name || "";
  return String(label).trim();
}

function pickPkg(info: PackageInfo): string {
  return String(info.packageName || info.package || "").trim();
}

/** 用 packageName 建索引，避免 infos 顺序/缺项导致名称为包名 */
function labelMapFromInfos(infos: PackageInfo[] | null | undefined): Map<string, string> {
  const map = new Map<string, string>();
  if (!Array.isArray(infos)) return map;
  for (const info of infos) {
    const pkg = pickPkg(info);
    const label = pickLabel(info);
    if (pkg && label && label !== pkg && !map.has(pkg)) map.set(pkg, label);
  }
  return map;
}

/** 按需 dumpsys 解析缺标签的包（非阻塞 spawnExec，避免全量 dumpsys 堵死 WebUI 桥） */
async function labelsFromDumpsys(pkgs: string[]): Promise<Map<string, string>> {
  const map = new Map<string, string>();
  const capped = pkgs.filter(Boolean).slice(0, 40);
  if (!capped.length) return map;
  try {
    const quoted = capped.map((p) => `'${p.replace(/'/g, "")}'`).join(" ");
    const result = await spawnExec(
      `for p in ${quoted}; do ` +
        `echo "__PKG__$p"; ` +
        `dumpsys package "$p" 2>/dev/null | grep -m1 'applicationLabel=' || true; ` +
        `done`,
      30_000,
    );
    let pkg = "";
    for (const raw of result.stdout.split(/\r?\n/)) {
      const line = raw.trim();
      if (line.startsWith("__PKG__")) {
        pkg = line.slice("__PKG__".length);
        continue;
      }
      if (!pkg) continue;
      const li = line.indexOf("applicationLabel=");
      if (li < 0) continue;
      const label = line.slice(li + "applicationLabel=".length).trim();
      if (label) map.set(pkg, label);
      pkg = "";
    }
  } catch {
    /* ignore */
  }
  return map;
}

function toEntries(pkgs: string[], labels: Map<string, string>): AppEntry[] {
  return pkgs.map((pkg) => ({
    package: pkg,
    name: labels.get(pkg) || pkg,
    iconUrl: appIconUrl(pkg),
  }));
}

export async function listInstalledApps(): Promise<AppEntry[]> {
  let pkgs: string[] = [];

  try {
    pkgs = await pm.listPackages("user");
  } catch {
    pkgs = [];
  }

  if (!Array.isArray(pkgs) || !pkgs.length) {
    const result = await spawnExec(
      `pm list packages -3 2>/dev/null | sed 's/^package://' | sort`,
      20_000,
    );
    pkgs = result.stdout
      .split(/\r?\n/)
      .map((s) => s.trim())
      .filter(Boolean);
  }

  pkgs = [...new Set(pkgs.filter(Boolean))];
  if (!pkgs.length) return [];

  let labels = new Map<string, string>();
  try {
    // 分批，避免单次桥接 JSON 过大
    const chunk = 80;
    const infos: PackageInfo[] = [];
    for (let i = 0; i < pkgs.length; i += chunk) {
      const part = pkgs.slice(i, i + chunk);
      try {
        const parsed = await pm.getPackagesInfo(part);
        if (Array.isArray(parsed)) infos.push(...parsed);
      } catch {
        /* continue */
      }
    }
    labels = labelMapFromInfos(infos);
  } catch {
    /* fall through */
  }

  const missing = pkgs.filter((p) => !labels.has(p));
  if (missing.length) {
    const fromDump = await labelsFromDumpsys(missing);
    for (const [pkg, label] of fromDump) labels.set(pkg, label);
  }

  return toEntries(pkgs, labels);
}
