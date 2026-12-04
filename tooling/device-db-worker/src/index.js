/**
 * QSC device-db Worker（入口）
 * 实现拆到同目录 util/http/validate/markdown/github/diagnose/queue/flush/report/preset
 */
import { json, bad, corsOk, authorizeFlush } from "./http.js";
import { loadMeta } from "./queue.js";
import { flushQueue } from "./flush.js";
import { handleReport } from "./report.js";
import { handlePresetQuery } from "./preset.js";

export default {
  async fetch(request, env, ctx) {
    if (request.method === "OPTIONS") return corsOk();
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return json({
        ok: true,
        service: "qsc-device-db",
        queue_bound: Boolean(env.QUEUE),
        batch_threshold: Number(env.BATCH_THRESHOLD || 25),
        preset_query: true,
      });
    }

    if (url.pathname === "/v1/preset" && request.method === "GET") {
      try {
        return await handlePresetQuery(request, env);
      } catch (e) {
        return bad(String(e && e.message ? e.message : e), 502);
      }
    }

    if (url.pathname === "/v1/queue" && request.method === "GET") {
      if (!authorizeFlush(request, env)) return bad("unauthorized", 401);
      if (!env.QUEUE) return bad("QUEUE KV not bound", 500);
      const meta = await loadMeta(env.QUEUE);
      return json({
        ok: true,
        queue_size: meta.keys.length,
        updated_at: meta.updated_at,
        keys: meta.keys,
        threshold: Number(env.BATCH_THRESHOLD || 25),
      });
    }

    if (url.pathname === "/v1/flush" && request.method === "POST") {
      if (!authorizeFlush(request, env)) return bad("unauthorized", 401);
      try {
        const force = url.searchParams.get("force") !== "0";
        const result = await flushQueue(env, { force });
        return json(result);
      } catch (e) {
        return bad(String(e && e.message ? e.message : e), 502);
      }
    }

    if (url.pathname === "/v1/report" && request.method === "POST") {
      try {
        return await handleReport(request, env, ctx);
      } catch (e) {
        return bad(String(e && e.message ? e.message : e), 502);
      }
    }

    return bad("not found", 404);
  },

  async scheduled(_event, env, ctx) {
    ctx.waitUntil(
      flushQueue(env, { force: true }).catch((e) => {
        console.error("cron-flush", e);
      }),
    );
  },
};
