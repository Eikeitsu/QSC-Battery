#!/usr/bin/env node
/**
 * 热更新安全契约测试。
 *
 * 这组门禁不依赖 Android 或 POSIX shell，专门防止以后重构时误删：
 * 1. 外部完整副本；
 * 2. 复制后的关键文件校验；
 * 3. 失败且暂存目录完整时保留标准重启更新；没有完整暂存时不能留下 update；
 * 4. 成功与卸载时的临时资源清理。
 */
import {
  cpSync,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { tmpdir } from "node:os";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");
const modules = [
  {
    name: "QSC-Battery",
    hot: join(root, "module/bin/lib/hot_update.sh"),
    hotinstall: join(root, "module/hotinstall.sh"),
    service: join(root, "module/service.sh"),
    uninstall: join(root, "module/uninstall.sh"),
    descriptionWorker: join(root, "module/bin/description_worker.sh"),
    package: join(root, "tooling/scripts/package-module.mjs"),
    payload: "/data/adb/qsc/hot_update/payload",
    transaction: "/data/adb/qsc/hot_update/transactions",
    verifier: "/data/adb/qsc/hot_update/verify.sh",
    lock: "/data/adb/qsc/hot_update/lock",
    worker: "/data/adb/qsc/hot_update/worker.sh",
    staged: "/data/adb/modules_update/QSC_Battery",
  },
];

function read(path) {
  return readFileSync(path, "utf8");
}

/**
 * Magisk 入口可能是薄包装；契约检查需要连同同域 source 片段一起看。
 * 不展开 common.sh（避免拉入整库打乱 requireOrder）。
 */
function readShellBundle(entryPath) {
  const seen = new Set();
  const chunks = [];
  const walk = (path) => {
    const abs = resolve(path);
    if (seen.has(abs) || !existsSync(abs)) return;
    seen.add(abs);
    const text = readFileSync(abs, "utf8");
    chunks.push(text);
    const libdir = join(root, "module/bin/lib");
    const moddir = join(root, "module");
    for (const line of text.split("\n")) {
      const m = line.match(
        /^\s*\.\s+"(\$LIBDIR|\$MODDIR\/bin\/lib|\$MODPATH\/install)\/([^"]+)"/,
      );
      if (!m) continue;
      const [, prefix, rel] = m;
      if (rel.includes("common.sh")) continue;
      let next;
      if (prefix === "$LIBDIR" || prefix === "$MODDIR/bin/lib") next = join(libdir, rel);
      else if (prefix === "$MODPATH/install") next = join(moddir, "install", rel);
      else continue;
      walk(next);
    }
  };
  walk(entryPath);
  return chunks.join("\n");
}

const hotSource = readShellBundle(modules[0].hot);

function requireText(text, pattern, label) {
  if (!text.includes(pattern)) {
    throw new Error(`${label}: missing ${JSON.stringify(pattern)}`);
  }
}

function requireOrder(text, first, second, label) {
  if (text.indexOf(first) >= text.indexOf(second)) {
    throw new Error(`${label}: ${first} must precede ${second}`);
  }
}

// 成功路径必须等校验器确认后才清 update。失败分支只有在没有完整
// modules_update 时才能删，否则管理器开关会一直不可点。
function assertUpdateClearedOnlyWithoutStaging(hotinstall, name) {
  const marker = 'rm -f "$MODDIR/update"';
  let from = 0;
  let clears = 0;
  while (from < hotinstall.length) {
    const at = hotinstall.indexOf(marker, from);
    if (at < 0) break;
    clears += 1;
    const window = hotinstall.slice(Math.max(0, at - 480), at);
    if (!window.includes("[ -f /data/adb/modules_update/QSC_Battery/module.prop ]")) {
      throw new Error(`${name} hotinstall clears update without a staging check`);
    }
    const branch = window.lastIndexOf("else");
    const stagingIf = window.lastIndexOf("module.prop");
    if (branch < 0 || branch < stagingIf) {
      throw new Error(`${name} hotinstall clears update while a staging package exists`);
    }
    from = at + marker.length;
  }
  if (clears < 1) {
    throw new Error(`${name} hotinstall never drops a stuck update marker`);
  }
}

function simulateHotUpdateContract() {
  const root = mkdtempSync(join(tmpdir(), "qsc-release-contract-"));
  const oldDir = join(root, "modules/QSC-Battery");
  const pendingDir = join(root, "modules_update/QSC-Battery");
  const payloadDir = join(root, "payload/QSC-Battery");
  const required = ["module.prop", "service.sh", "bin/common.sh", "hotinstall.sh"];
  const writeTree = (dir, files) => {
    for (const [rel, text] of Object.entries(files)) {
      const path = join(dir, rel);
      mkdirSync(dirname(path), { recursive: true });
      writeFileSync(path, text);
    }
  };
  try {
    writeTree(oldDir, Object.fromEntries(required.map((file) => [file, "old"])));
    writeTree(payloadDir, Object.fromEntries(required.map((file) => [file, "new"])));
    writeFileSync(join(oldDir, "update"), "");
    cpSync(payloadDir, pendingDir, { recursive: true });
    cpSync(payloadDir, oldDir, { recursive: true, force: true });
    if (required.some((file) => readFileSync(join(oldDir, file), "utf8") !== "new")) {
      throw new Error("successful install did not replace every required file");
    }
    rmSync(pendingDir, { recursive: true, force: true });
    rmSync(join(oldDir, "update"), { force: true });
    rmSync(payloadDir, { recursive: true, force: true });
    if (
      existsSync(pendingDir) ||
      existsSync(join(oldDir, "update")) ||
      existsSync(payloadDir)
    ) {
      throw new Error("successful install left temporary release state");
    }

    writeTree(oldDir, Object.fromEntries(required.map((file) => [file, "old"])));
    writeTree(payloadDir, { "module.prop": "new" });
    writeFileSync(join(oldDir, "update"), "");
    if (required.some((file) => !existsSync(join(payloadDir, file)))) {
      if (!existsSync(join(oldDir, "update")))
        throw new Error("failed install lost update marker");
      if (readFileSync(join(oldDir, "module.prop"), "utf8") !== "old") {
        throw new Error("failed install modified active module");
      }
    }
  } finally {
    rmSync(root, { recursive: true, force: true });
  }
}

for (const mod of modules) {
  const hot = readShellBundle(mod.hot);
  const hotinstall = read(mod.hotinstall);
  const service = readShellBundle(mod.service);
  const uninstall = read(mod.uninstall);
  const descriptionWorker = read(mod.descriptionWorker);
  const packageSource = read(mod.package);

  requireText(
    hotinstall,
    'setsid sh "$MODDIR/service.sh"',
    `${mod.name} detached service`,
  );
  requireText(
    hotinstall,
    'nohup sh "$MODDIR/service.sh"',
    `${mod.name} fallback service`,
  );
  requireText(
    hotinstall,
    "hot_update_start_verifier",
    `${mod.name} service takeover verifier launch`,
  );
  assertUpdateClearedOnlyWithoutStaging(hotinstall, mod.name);
  requireText(hot, mod.payload, `${mod.name} external payload`);
  requireText(hot, "hot_update_transaction_write", `${mod.name} transaction prepare`);
  requireText(hot, mod.transaction, `${mod.name} transaction directory`);
  requireText(hot, "hot_update_start_verifier", `${mod.name} takeover verifier`);
  requireText(hot, "QSC_HOT_VERIFY_SCRIPT", `${mod.name} detached verifier`);
  requireText(hot, `LOCK="/data/adb/qsc/hot_update/lock"`, `${mod.name} lock`);
  requireText(hot, `echo "$$" >"$LOCK/pid"`, `${mod.name} lock owner`);
  requireText(hot, "hu_verify_file", `${mod.name} post-copy verification`);
  requireText(hot, "保留标准更新标记", `${mod.name} failure fallback`);
  requireText(hot, "fallback", `${mod.name} fallback transaction state`);
  requireText(
    hot,
    'rm -rf /data/adb/qsc/hot_update/payload/"$MODID"',
    `${mod.name} payload cleanup`,
  );
  requireText(hot, mod.worker, `${mod.name} worker cleanup`);
  const commitAt = hot.indexOf("hu_txn_state commit");
  const successClear = hot.indexOf('rm -f "$OLD/update"', commitAt);
  if (commitAt < 0 || successClear < commitAt) {
    throw new Error(`${mod.name} commit before marker cleanup`);
  }

  requireText(
    uninstall,
    "/data/adb/qsc/hot_update",
    `${mod.name} uninstall payload cleanup`,
  );
  requireText(
    uninstall,
    "/data/adb/qsc/runtime/diagnostics",
    `${mod.name} uninstall lock cleanup`,
  );
  requireText(
    uninstall,
    "rmdir /data/adb/qsc",
    `${mod.name} empty external root cleanup`,
  );
  requireText(uninstall, mod.worker, `${mod.name} uninstall worker cleanup`);
  requireText(
    uninstall,
    "description_worker.pid",
    `${mod.name} uninstall description worker`,
  );
  requireText(
    uninstall,
    ".description_worker.lock",
    `${mod.name} uninstall description lock`,
  );
  requireText(uninstall, mod.staged, `${mod.name} uninstall staged cleanup`);
  requireText(service, mod.lock, `${mod.name} service stale-lock cleanup`);
  requireText(service, "QSC_SCAN_LOCK", `${mod.name} scan lock`);
  requireText(service, "QSC_SCAN_STATE", `${mod.name} scan state`);
  requireText(service, "failed:$rc", `${mod.name} scan failure state`);
  // DeepPark v2：不再拉常驻 heartbeat 子进程；改为 lean/满轮节流写盘
  requireText(service, "service_heartbeat", `${mod.name} service heartbeat`);
  requireText(service, "qsc_service_heartbeat", `${mod.name} throttled heartbeat`);
  requireText(
    service,
    "service_heartbeat_pid",
    `${mod.name} legacy heartbeat pid cleanup`,
  );
  requireText(service, "service_metrics", `${mod.name} service metrics`);
  requireText(service, "diagnostic_on", `${mod.name} optional diagnostic sampling`);
  requireText(service, "history_pending", `${mod.name} history pending metric`);
  requireText(
    service,
    'sh "$BINDIR/description_worker.sh"',
    `${mod.name} standalone description worker`,
  );
  requireText(
    service,
    "qsc_stop_description_worker",
    `${mod.name} description worker restart guard`,
  );
  requireOrder(
    service,
    "qsc_start_description_worker",
    "qsc_detect_compat_modules",
    `${mod.name} worker starts before slow initialization`,
  );
  requireText(
    hotinstall,
    "qsc_hot_stop_description_worker",
    `${mod.name} hot update worker stop`,
  );
  requireText(hotinstall, "description_worker.pid", `${mod.name} hot update worker pid`);
  requireText(
    descriptionWorker,
    "description_worker.pid",
    `${mod.name} worker pid ownership`,
  );
  requireText(
    descriptionWorker,
    ".description_worker.lock",
    `${mod.name} worker lock ownership`,
  );
  requireText(descriptionWorker, "worker_cleanup", `${mod.name} worker cleanup trap`);
  requireText(
    descriptionWorker,
    'kill -0 "$PARENT_PID"',
    `${mod.name} worker parent liveness check`,
  );
  requireText(
    descriptionWorker,
    "description_worker.state",
    `${mod.name} worker refresh state`,
  );
  requireText(
    descriptionWorker,
    "worker_service_ready",
    `${mod.name} worker service heartbeat gate`,
  );
  requireText(packageSource, '"description_worker.sh"', `${mod.name} worker packaging`);
}

const update = JSON.parse(read(join(root, "docs/public/update.json")));
const manifest = JSON.parse(read(join(root, "docs/public/qscd/manifest.json")));
// 模块 zip / 守护可分开发版：version 不必相同，各自驱动 update.json 与 qscd/manifest
if (!update.version || !manifest.version) {
  throw new Error("update.json / qscd manifest missing version");
}
for (const key of ["qscd-c-arm", "qscd-c-arm64", "qscd-rust-arm", "qscd-rust-arm64"]) {
  if (!/^[0-9a-f]{64}$/.test(manifest[key] || "")) {
    throw new Error(`manifest.json: invalid sha256 for ${key}`);
  }
}

const defaults = read(join(root, "apps/webui/src/shared/config/defaults.ts"));
const configTemplate = read(join(root, "module/config/config.conf"));
const powerTemplate = read(join(root, "module/config/power.conf"));
const notifyTemplate = read(join(root, "module/config/notify.conf"));
const customize = readShellBundle(join(root, "module/customize.sh"));
const qscdFetch = read(join(root, "module/bin/qscd_fetch.sh"));
const qscdSource = [
  "native/qscd-rust/src/main.rs",
  "native/qscd-rust/src/common.rs",
  "native/qscd-rust/src/watch.rs",
  "native/qscd-rust/src/plugged.rs",
  "native/qscd-rust/src/diagnose.rs",
]
  .map((rel) => read(join(root, rel)))
  .join("\n");
const qscdCSource = read(join(root, "native/qscd-c/qscd.c"));
const powerSaver = readShellBundle(join(root, "module/bin/lib/power_saver.sh"));
const utilSh = read(join(root, "module/bin/lib/util.sh"));
const status = read(join(root, "module/bin/lib/status.sh"));
const serviceSource = readShellBundle(join(root, "module/service.sh"));
const daemonApi = read(join(root, "apps/webui/src/shared/api/daemon.ts"));
const daemonCard = read(join(root, "apps/webui/src/pages/config/ui/DaemonCard.vue"));
const batterySnapshotApi = read(
  join(root, "apps/webui/src/shared/api/batterySnapshot.ts"),
);
const historyApi = read(join(root, "apps/webui/src/shared/api/history.ts"));
const chart = read(join(root, "apps/webui/src/pages/home/ui/HomeChargeChart.vue"));
const chargeHistoryStore = read(join(root, "apps/webui/src/stores/chargeHistory.ts"));
const indexSource = read(join(root, "apps/webui/index.html"));
const appSource = read(join(root, "apps/webui/src/app/App.vue"));
const appShell = read(join(root, "apps/webui/src/layouts/AppShell.vue"));
const appShellComposable = read(
  join(root, "apps/webui/src/layouts/composables/useAppShell.ts"),
);
const baseStyles = read(join(root, "apps/webui/src/styles/base.scss"));
const appDock = read(join(root, "apps/webui/src/layouts/ui/AppDock.vue"));
const routes = read(join(root, "apps/webui/src/router/routes.ts"));
const routeLoaders = read(join(root, "apps/webui/src/router/loaders.ts"));
const batteryStore = [
  "apps/webui/src/stores/battery.ts",
  "apps/webui/src/stores/battery/plans.ts",
  "apps/webui/src/stores/battery/statusRefresh.ts",
  "apps/webui/src/stores/battery/statusPolling.ts",
  "apps/webui/src/stores/battery/configActions.ts",
  "apps/webui/src/stores/battery/bundleActions.ts",
  "apps/webui/src/stores/battery/logActions.ts",
]
  .map((rel) => read(join(root, rel)))
  .join("\n");
const themeStore = read(join(root, "apps/webui/src/stores/theme.ts"));
const chromeStyles = read(join(root, "apps/webui/src/styles/chrome.scss"));
const lazyComponent = read(join(root, "apps/webui/src/shared/lib/lazyComponent.ts"));
const statusBundle = read(join(root, "apps/webui/src/shared/api/statusBundle.ts"));
const homePage = read(join(root, "apps/webui/src/pages/home/HomePage.vue"));
const configPage = read(join(root, "apps/webui/src/pages/config/ConfigPage.vue"));
const logPage = read(join(root, "apps/webui/src/pages/log/LogPage.vue"));
const morePage = read(join(root, "apps/webui/src/pages/more/MorePage.vue"));
const homeTips = read(join(root, "apps/webui/src/pages/home/ui/HomeTips.vue"));
const installGuide = read(join(root, "docs/content/zh-cn/1.guide/1.install.md"));
const webuiGuide = read(join(root, "docs/content/zh-cn/2.interfaces/1.webui.md"));
const configGuide = read(join(root, "docs/content/zh-cn/3.reference/1.config.md"));
const keysBlock = defaults.match(/CONFIG_KEYS:[\s\S]*?\n\] as const;/)?.[0] || "";
const configKeys = [...keysBlock.matchAll(/^\s+"([^"]+)",$/gm)].map((match) => match[1]);
// 键已拆到 config.conf / power.conf / notify.conf；任一模版有默认值，或 customize 迁移提到即可
const confTemplates = [
  ["config.conf", configTemplate],
  ["power.conf", powerTemplate],
  ["notify.conf", notifyTemplate],
];
for (const key of configKeys) {
  const hit = confTemplates.find(([, body]) => new RegExp(`^#?${key}=`, "m").test(body));
  const migrated = customize.includes(key);
  if (!hit && !migrated) {
    throw new Error(`config templates: missing default key ${key}`);
  }
}
const storeMigration = read(join(root, "apps/webui/src/stores/battery/configActions.ts"));
requireText(
  storeMigration,
  "settings[key] = values[key] || DEFAULTS[key]",
  "config migration fallback",
);
requireText(qscdFetch, "qscd.new.$$", "native temporary candidate");
requireText(qscdFetch, 'mv -f "$_candidate" "$BINDIR/qscd"', "native atomic replacement");
requireText(qscdFetch, 'rm -rf "$TMPDIR"', "native temporary cleanup");
requireText(qscdFetch, "qscd_progress", "native download progress");
requireText(qscdFetch, "qscd_valid_version", "native version validation");
requireText(
  qscdFetch,
  "qscd_version_compare",
  "component-wise native version comparison",
);
requireText(qscdFetch, "manifest_invalid_sha256", "remote hash validation");
requireText(qscdFetch, "cmd_check", "remote native version check");
requireText(qscdFetch, "native_version", "local native version record");
requireText(qscdFetch, "remote_version", "remote native version output");
requireText(customize, "data/native_version", "upgrade native version preservation");
requireText(customize, "qscd_try_candidate", "candidate version recording");
const history = read(join(root, "module/bin/lib/history.sh"));
requireText(history, "QSC_HISTORY_BATCH", "batched history sampling");
requireText(history, "QSC_HISTORY_BUFFER", "history pending buffer");
requireText(history, "qsc_history_flush_pending", "history pending flush");
requireText(serviceSource, "qsc_history_flush_pending", "unplugged history flush");
requireText(status, "if ! mv -f", "description atomic write result");
requireText(status, "qsc_description_lock_acquire", "description cross-process lock");
requireText(status, ".description.lock", "description lock path");
requireText(
  readShellBundle(modules[0].hot),
  "qsc_description_lock_acquire",
  "hot update description lock",
);
requireText(powerSaver, 'QSC_PS_DESC_SIG=""', "description write retry");
requireText(powerSaver, "qsc_battery_snapshot_read", "status snapshot fallback");
requireText(historyApi, ".pending", "WebUI pending history read");
requireText(chart, "setInterval", "WebUI chart refresh timer");
requireText(chart, 't("webui.home.chart.summary"', "WebUI live chart summary");
requireText(chart, 't("webui.home.chart.loading_curve")', "WebUI chart loading state");
requireText(chart, "useChargeHistoryStore", "WebUI chart history store");
requireText(chart, "refreshAll", "WebUI chart manual refresh");
requireText(chargeHistoryStore, "mergeHistory", "WebUI unified history merge");
requireText(chargeHistoryStore, 'source: "merged"', "WebUI merged chart mode");
requireText(
  chargeHistoryStore,
  "loadSystemBatteryHistory",
  "WebUI system history source",
);
requireText(chart, "buildSmoothPath", "WebUI smooth chart path");
requireText(chart, "chartNow", "WebUI moving time axis");
requireText(chart, "onDeactivated", "WebUI inactive chart pause");
requireText(chart, "chartActive", "WebUI chart active lifecycle state");
requireText(historyApi, "RESET:TIME", "system history reset anchor");
requireText(historyApi, "count < 1200", "system history bounded tail");
requireText(appShell, "<Suspense", "WebUI async page fallback");
requireText(appShell, "app-main-loading", "WebUI non-blocking data state");
requireText(
  appShell,
  ':aria-busy="store.initializing || routeLoading"',
  "WebUI non-blocking data state",
);
requireText(
  appShell,
  't("webui.common.reading_device")',
  "WebUI device information loading text",
);
requireText(appShell, "position: fixed", "WebUI out-of-flow route loading");
requireText(appShell, "<KeepAlive", "WebUI loaded page cache");
if (appShell.includes("route-loading-page") || appShell.includes("display: none")) {
  throw new Error("WebUI route loading must not hide or cover the scroll content");
}
requireText(appSource, "<RouterView", "WebUI shell renders before data hydration");
if (appSource.includes("router.isReady") || appSource.includes("app-start-loading")) {
  throw new Error("WebUI startup must not wait for the whole route tree");
}
requireText(indexSource, "app-loading", "WebUI static startup loading state");
requireText(routes, "component: AppShell", "WebUI eager interactive shell");
requireText(routeLoaders, "preloadTab", "WebUI route chunk preloading");
requireText(routeLoaders, 'import("@/pages/home/HomePage.vue")', "WebUI lazy home route");
if (/<Transition/.test(appShell)) {
  throw new Error("WebUI route transition must not animate heavy pages");
}
requireText(appShell, "routeLoading", "WebUI immediate navigation feedback");
requireText(appShellComposable, "pendingTab", "WebUI single pending navigation state");
requireText(appShellComposable, "navigationId", "WebUI latest navigation wins");
requireText(appShellComposable, "navigateTo", "WebUI latest navigation task");
requireText(appShellComposable, "saveScrollPosition", "WebUI navigation scroll save");
requireText(
  appShellComposable,
  "restoreScrollPosition",
  "WebUI navigation scroll restore",
);
requireText(appShellComposable, "NAVIGATION_TIMEOUT_MS", "WebUI route timeout");
requireText(appShellComposable, "withTimeout", "WebUI route timeout cleanup");
requireText(
  appShellComposable,
  "void preloadTab(next).catch",
  "WebUI non-blocking route preloading",
);
requireOrder(
  appShellComposable,
  "void preloadTab(next).catch",
  "void navigateTo(next, requestId)",
  "WebUI click starts navigation immediately",
);
requireText(homePage, "home-refresh__body", "WebUI pull refresh content motion");
requireText(homePage, "event.cancelable", "WebUI conditional refresh gesture capture");
if (homePage.includes("van-pull-refresh")) {
  throw new Error("WebUI home must not use global PullRefresh");
}
if (logPage.includes("van-pull-refresh")) {
  throw new Error("WebUI log must use explicit refresh only");
}
requireText(chargeHistoryStore, "loadingFast", "WebUI chart fast-path loading state");
requireText(chargeHistoryStore, "deactivate", "WebUI chart abort on tab leave");
if (chart.includes("app.status.updatedAt")) {
  throw new Error("WebUI chart must not reload on every status tick");
}
if (baseStyles.includes("content-visibility")) {
  throw new Error("WebUI scroll path must not use content-visibility");
}
requireText(appDock, ':model-value="tab"', "WebUI dock controlled by shell state");
requireText(
  batteryStore,
  "const initializing = ref(false)",
  "WebUI bootstrap loading state",
);
requireText(batteryStore, "setInteractiveTab", "WebUI tab-aware status polling");
requireText(batteryStore, "visibilitychange", "WebUI background polling pause");
requireText(batteryStore, "refreshInFlight", "WebUI refresh single flight");
requireText(batteryStore, "loadStatusBundle", "WebUI combined status bridge request");
requireText(statusBundle, "parseStatusBundle", "WebUI combined status parser");
requireText(batteryStore, "duration: 1200", "WebUI bounded refresh toast");
requireText(batteryStore, "loadConfigValues(CONFIG_KEYS)", "batched config loading");
if (
  themeStore.includes('"touchend"') ||
  themeStore.includes('vv.addEventListener("scroll"')
) {
  throw new Error("WebUI theme must not resync in high-frequency touch/viewport events");
}
requireText(chromeStyles, ".app-main", "WebUI unique scroll owner");
requireText(powerSaver, "QSC_PS_WAIT_FAILURES", "native wait failure backoff");
requireText(powerSaver, "reason=%s", "native wait failure reason");
requireText(powerSaver, "QSC_PS_WAIT_NEXT_RETRY", "native wait retry deadline");
requireText(powerSaver, "QSC_PS_WAIT_FALLBACK", "native wait fallback interval");
requireText(powerSaver, "native_wait_reason", "native wait reason trace");
requireText(serviceSource, '>>"$DATADIR/debug.log"', "persistent debug log");
requireText(serviceSource, "qsc_boot_cleanup_logs", "boot log cleanup hook");
requireText(utilSh, "qsc_trim_file_bytes", "byte-capped debug log helper");
requireText(utilSh, "qsc_boot_cleanup_logs", "boot cleanup helper in util");
requireText(serviceSource, "service_start", "service start trace");
requireText(serviceSource, "qscd_unusable", "native wait failure state");
requireText(serviceSource, '"level":"%s"', "debug log severity");
requireText(serviceSource, '"category":"%s"', "debug log category");
requireText(serviceSource, "qscd 等待结果及错误原因", "Chinese debug explanation");
requireText(lazyComponent, "suspensible: false", "WebUI non-blocking async components");
requireText(lazyComponent, "BlockSkeleton", "WebUI lightweight async placeholder");
requireText(lazyComponent, "delay: 150", "WebUI async loading delay");
for (const [page, name] of [
  [homePage, "home"],
  [configPage, "config"],
  [logPage, "log"],
  [morePage, "more"],
]) {
  requireText(page, "lazyComponent", `WebUI ${name} component splitting`);
}
requireText(homeTips, "variant", "WebUI theme-neutral home tips");
requireText(homePage, "HomeTips", "WebUI lazy home tips");
requireText(serviceSource, "switch_enter", "bounded decision round start");
requireText(serviceSource, "switch_exit", "bounded decision round result");
requireText(serviceSource, "qsc_ps_native_exec 45", "bounded decision round timeout");
requireText(
  serviceSource,
  "post_switch_description",
  "post-decision description refresh",
);
requireText(
  serviceSource,
  "description_worker.sh",
  "independent description refresh worker",
);
requireText(
  serviceSource,
  "description_worker.pid",
  "description worker lifecycle marker",
);
requireText(powerSaver, "description_file", "description write verification");
requireText(powerSaver, "fallback_sleep_exit", "native failure fallback completion");
requireText(serviceSource, "status.hot_update_progress_outer", "hot update live status");
requireText(
  serviceSource,
  'qsc_ps_refresh_desc "${QSC_PS_NOW:-0}"',
  "hot update early status refresh",
);
requireText(serviceSource, "service_pid", "service takeover PID marker");
requireText(serviceSource, "service_start.state", "service startup transaction state");
requireText(
  serviceSource,
  "/data/adb/qsc/hot_update/transactions/QSC_Battery/state",
  "hot update transaction gate",
);
requireText(hotSource, "hot_update_transaction_write", "hot update transaction record");
requireText(hotSource, "hu_fallback", "hot update reboot fallback");
requireText(hotSource, "hot_update_fallback_reboot", "hot update fallback marker");
requireText(hotSource, "hot_update_migrate_legacy_paths", "legacy hidden path migration");
requireText(
  serviceSource,
  "hot_update_migrate_legacy_paths",
  "service legacy path migration",
);
requireText(
  hotSource,
  "/data/adb/qsc/runtime/diagnostics",
  "external diagnostics directory",
);
requireText(
  hotSource,
  'QSC_RUNTIME_DIAGNOSTICS_DIR="$QSC_ADB_DIR/runtime/diagnostics"',
  "flat diagnostics directory",
);
requireText(hotSource, "tail -c 131072", "bounded external diagnostics log");
requireText(hotSource, "hot_update_move_legacy_path", "safe legacy path mover");
requireText(hotSource, '[ -e "$_new_path" ] && return 1', "legacy conflict fallback");
requireText(hotSource, "hot_update_stop_legacy_worker", "owned legacy worker stop");
requireText(
  hotSource,
  '[ "$_legacy_found" -eq 1 ] || return 0',
  "lazy hot update workspace",
);
requireText(
  serviceSource,
  "qsc_t status.outer.hot_update_migration_failed",
  "service migration fallback",
);
requireText(
  read(modules[0].hotinstall),
  "qsc_t status.outer.hot_update_migration_failed",
  "hotinstall migration fallback",
);
requireText(daemonApi, "snapshotFailure", "WebUI snapshot failure status");
requireText(daemonApi, "waitFailure", "WebUI native wait failure status");
requireText(daemonApi, "waitFailureTime", "WebUI native wait failure time");
requireText(
  daemonCard,
  't("webui.config.daemon.wait_retry"',
  "WebUI native wait recovery hint",
);
requireText(daemonCard, "updateDaemon", "WebUI remote repair action");
requireText(batterySnapshotApi, "MODDIR='${PATHS.MODDIR}'", "WebUI snapshot module path");
requireText(installGuide, "Rust 版额外提供阈值事件过滤", "install guide Rust capability");
requireText(webuiGuide, "只读快照与诊断", "WebUI guide snapshot capability");
requireText(webuiGuide, "升级继承", "WebUI guide inherited source");
requireText(configGuide, "native_version", "config guide native version");
if (installGuide.includes("两套实现功能、命令行、行为完全一致")) {
  throw new Error("install guide still claims Rust and C are behaviorally identical");
}
if (webuiGuide.includes("不写任何充电节点、不做阈值判定")) {
  throw new Error("WebUI guide still claims qscd never performs threshold filtering");
}
requireText(qscdSource, "struct BatterySnapshot", "Rust snapshot layer");
requireText(qscdSource, "snapshot_source=", "Rust snapshot diagnostics");
requireText(qscdSource, "snapshot_failure=", "Rust snapshot failure diagnostics");
requireText(qscdSource, "libc::poll", "Rust bounded netlink wait");
requireText(qscdSource, "libc::MSG_DONTWAIT", "Rust non-blocking netlink receive");
requireText(qscdSource, "reason=netlink_open", "Rust netlink failure reason");
requireText(qscdSource, "wake=timeout", "Rust wake diagnostics");
requireText(qscdCSource, "wake=event", "C wake diagnostics");
requireText(qscdCSource, "reason=netlink_open", "C netlink failure reason");
requireText(powerSaver, "qsc_ps_log_startup", "native startup log");
requireText(powerSaver, "wake=", "native wake token parsing");
requireText(powerSaver, "qscd ${msg}", "native wake log line");
requireText(serviceSource, "qsc_ps_log_startup", "service native startup log");
simulateHotUpdateContract();

console.log(
  `[test:hot-update] ${modules.length} module contracts and release metadata passed`,
);
