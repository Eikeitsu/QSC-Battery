import {
  exec as ksuExec,
  io,
  isKsuWebui,
  pm,
  spawn as ksuSpawn,
  toast as ksuToast,
} from "kernelsu-alt";
import type { ExecResult } from "@/shared/types";

export { io, pm, ksuToast as nativeToast };

const EXEC_TIMEOUT = 8000;

export type ExecPriority = "high" | "low";

interface QueuedExec {
  cmd: string;
  timeoutMs: number;
  priority: ExecPriority;
  resolve: (result: ExecResult) => void;
}

let pumpRunning = false;
let pumpScheduled = false;
const queue: QueuedExec[] = [];

export function hasBridge(): boolean {
  return isKsuWebui() && typeof ksu?.exec === "function";
}

/** 供单元测试重置队列状态 */
export function resetExecQueueForTests(): void {
  queue.length = 0;
  pumpRunning = false;
  pumpScheduled = false;
}

/** 队列中是否还有待执行的 high 任务（含正在跑的那条由 pumpRunning 体现） */
export function hasPendingHighExec(): boolean {
  return queue.some((task) => task.priority === "high");
}

function runExecOnce(cmd: string, timeoutMs: number): Promise<ExecResult> {
  return new Promise((resolve) => {
    let settled = false;
    const finish = (result: ExecResult) => {
      if (settled) return;
      settled = true;
      resolve(result);
    };

    if (!hasBridge()) {
      finish({ errno: -1, stdout: "", stderr: "no_ksu_bridge" });
      return;
    }

    const timer = setTimeout(() => {
      finish({ errno: -2, stdout: "", stderr: "timeout" });
    }, timeoutMs);

    ksuExec(cmd)
      .then((res) => {
        clearTimeout(timer);
        finish({
          errno: typeof res.errno === "number" ? res.errno : 0,
          stdout: res.stdout == null ? "" : String(res.stdout),
          stderr: res.stderr == null ? "" : String(res.stderr),
        });
      })
      .catch((error: unknown) => {
        clearTimeout(timer);
        finish({ errno: -1, stdout: "", stderr: String(error) });
      });
  });
}

/**
 * 非阻塞执行长耗时 shell 命令（底层使用 kernelsu-alt 的 spawn，不冻结 WebUI 界面）。
 * 不支持 spawn 的旧运行时自动降级到 exec。
 */
export function spawnExec(cmd: string, timeoutMs = 60_000): Promise<ExecResult> {
  if (!hasBridge()) {
    return Promise.resolve({ errno: -1, stdout: "", stderr: "no_ksu_bridge" });
  }
  const rawKsu = (globalThis as unknown as { ksu?: { spawn?: unknown } }).ksu;
  if (typeof rawKsu?.spawn !== "function") {
    return exec(cmd, timeoutMs, "low");
  }

  return new Promise((resolve) => {
    let settled = false;
    let stdout = "";
    let stderr = "";
    const finish = (result: ExecResult) => {
      if (settled) return;
      settled = true;
      resolve(result);
    };

    const timer = setTimeout(() => {
      finish({ errno: -2, stdout, stderr: stderr || "timeout" });
    }, timeoutMs);

    try {
      const child = ksuSpawn("sh", ["-c", cmd]);
      child.stdout.on("data", (chunk: string) => {
        stdout += chunk;
      });
      child.stderr.on("data", (chunk: string) => {
        stderr += chunk;
      });
      child.on("exit", (code: number) => {
        clearTimeout(timer);
        finish({ errno: typeof code === "number" ? code : 0, stdout, stderr });
      });
      child.on("error", (err: Error) => {
        clearTimeout(timer);
        finish({ errno: -1, stdout, stderr: stderr || String(err) });
      });
    } catch (error) {
      clearTimeout(timer);
      finish({ errno: -1, stdout, stderr: String(error) });
    }
  });
}

function pickNextTask(): QueuedExec | null {
  const highIdx = queue.findIndex((task) => task.priority === "high");
  if (highIdx >= 0) return queue.splice(highIdx, 1)[0] ?? null;
  if (queue.length > 0) return queue.shift() ?? null;
  return null;
}

async function pumpExecQueue(): Promise<void> {
  if (pumpRunning) return;
  pumpRunning = true;
  try {
    while (queue.length > 0) {
      const task = pickNextTask();
      if (!task) break;
      const result = await runExecOnce(task.cmd, task.timeoutMs);
      task.resolve(result);
    }
  } finally {
    pumpRunning = false;
    if (queue.length > 0) schedulePumpExec();
  }
}

function schedulePumpExec(): void {
  if (pumpScheduled || pumpRunning) return;
  pumpScheduled = true;
  queueMicrotask(() => {
    pumpScheduled = false;
    void pumpExecQueue();
  });
}

export function exec(
  cmd: string,
  timeoutMs = EXEC_TIMEOUT,
  priority: ExecPriority = "high",
): Promise<ExecResult> {
  return new Promise((resolve) => {
    queue.push({ cmd, timeoutMs, priority, resolve });
    schedulePumpExec();
  });
}

export function openUrl(url: string): Promise<ExecResult> {
  return exec(`am start -a android.intent.action.VIEW -d '${url}' >/dev/null 2>&1`);
}

export function openWxPay(url: string): Promise<ExecResult> {
  const safe = String(url || "").replace(/'/g, "");
  return exec(
    `am start -n com.tencent.mm/.plugin.webview.ui.tools.WebViewUI -d '${safe}' >/dev/null 2>&1`,
  );
}
