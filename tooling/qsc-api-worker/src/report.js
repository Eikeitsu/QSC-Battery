import { bad, json } from "./http.js";
import { validate, parseReportRequest } from "./validate.js";
import { attachDiagnoseIfAny } from "./diagnose.js";
import {
  findExistingAdaptIssue,
  commentOnIssue,
  createIssue,
  loadIndexFromRepo,
} from "./github.js";
import { enqueueReport } from "./queue.js";
import { flushQueue } from "./flush.js";

export async function handleReport(request, env, ctx) {
  const token = env.GITHUB_TOKEN;
  const repo = env.GITHUB_REPO || "Eikeitsu/QSC-Battery";
  if (!token) return bad("server misconfigured", 500);

  let body;
  let diagnoseFile = null;
  try {
    ({ body, diagnoseFile } = await parseReportRequest(request));
  } catch {
    return bad("invalid json");
  }
  const err = validate(body);
  if (err) return bad(err);

  // —— 适配：同机型已有 Issue（人工或机器人）→ 评论追加；否则新开 ——
  if (body.kind === "device-adapt") {
    body = await attachDiagnoseIfAny(token, body, diagnoseFile);
    const existing = await findExistingAdaptIssue(repo, token, body);
    if (existing && existing.number) {
      await commentOnIssue(repo, token, existing.number, body);
      const html =
        existing.html_url || `https://github.com/${repo}/issues/${existing.number}`;
      return json({
        ok: true,
        channel: "issue",
        action: "commented",
        number: existing.number,
        html_url: html,
        diagnose_gist_url: body.diagnose_gist_url || null,
        dedupe_key: body.dedupe_key,
      });
    }
    const issue = await createIssue(repo, token, body);
    return json({
      ok: true,
      channel: "issue",
      action: "created",
      number: issue.number,
      html_url: issue.html_url,
      diagnose_gist_url: body.diagnose_gist_url || null,
      dedupe_key: body.dedupe_key,
    });
  }

  // —— 自动资料：入队，满阈值可冲刷 ——
  if (!env.STORE) return bad("STORE KV not bound", 500);

  const base = env.GITHUB_BASE || "main";
  const index = await loadIndexFromRepo(repo, token, base);
  if (index.entries.some((e) => e.dedupe_key === body.dedupe_key)) {
    return json({ ok: false, error: "duplicate", dedupe_key: body.dedupe_key }, 409);
  }

  const q = await enqueueReport(env.STORE, body);
  const threshold = Math.max(1, parseInt(String(env.BATCH_THRESHOLD || "25"), 10) || 25);
  let flushResult = null;
  if (q.queue_size >= threshold) {
    const run = flushQueue(env, { force: true });
    if (ctx && typeof ctx.waitUntil === "function") {
      ctx.waitUntil(
        run.catch((e) => {
          console.error("auto-flush", e);
        }),
      );
      flushResult = { scheduled: true };
    } else {
      flushResult = await run;
    }
  }

  return json({
    ok: true,
    channel: "queue",
    queued: true,
    updated: q.updated,
    queue_size: q.queue_size,
    threshold,
    dedupe_key: body.dedupe_key,
    flush: flushResult,
  });
}
