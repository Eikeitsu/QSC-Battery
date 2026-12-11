import { exec as ksuExec, io, isKsuWebui, pm, toast as ksuToast } from "kernelsu-alt";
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
 * 执行长耗时 shell 命令。
 * 注：APatch / FolkPatch / 部分 KSU 的 ksu.spawn 会把 args 直接空格拼接给 sh，
 * 传入含引号、换行或变量的脚本会被截断，因此统一走低优先级异步队列 exec。
 */
export function spawnExec(cmd: string, timeoutMs = 60_000): Promise<ExecResult> {
  return exec(cmd, timeoutMs, "low");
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
