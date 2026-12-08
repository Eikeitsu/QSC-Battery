import { loadMeta, loadQueuedReports, removeKeys } from "./queue.js";
import { commitReportsAsDraftPr } from "./github.js";

export async function flushQueue(env, { force = false } = {}) {
  const kv = env.STORE;
  if (!kv) throw new Error("STORE KV not bound");
  const threshold = Math.max(1, parseInt(String(env.BATCH_THRESHOLD || "25"), 10) || 25);
  const { reports } = await loadQueuedReports(kv);
  if (!reports.length) {
    return { ok: true, flushed: 0, skipped: 0, reason: "empty", queue_size: 0 };
  }
  if (!force && reports.length < threshold) {
    // Cron 仍冲刷：scheduled 调用时传 force=true；手动默认 force
    return {
      ok: true,
      flushed: 0,
      skipped: 0,
      reason: "below_threshold",
      queue_size: reports.length,
      threshold,
    };
  }

  const result = await commitReportsAsDraftPr(env, reports);
  if (result.acceptedKeys && result.acceptedKeys.length) {
    await removeKeys(kv, result.acceptedKeys);
  }
  const left = await loadMeta(kv);
  return {
    ok: true,
    flushed: result.flushed,
    skipped: result.skipped,
    queue_size: left.keys.length,
    branch: result.branch,
    pr: result.pr || null,
    commit: result.commit || null,
  };
}
