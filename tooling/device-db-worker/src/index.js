/**
 * POST /v1/report  body: QSCDeviceReport JSON
 * Secrets: GITHUB_TOKEN
 * Vars: GITHUB_REPO
 */

const PATH_OK = /^\/(sys|proc)\//;

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "access-control-allow-origin": "*",
      "access-control-allow-methods": "POST, OPTIONS",
      "access-control-allow-headers": "content-type",
    },
  });
}

function bad(msg, status = 400) {
  return json({ ok: false, error: msg }, status);
}

function validate(body) {
  if (!body || typeof body !== "object") return "invalid body";
  if (body.schema_version !== 1) return "schema_version must be 1";
  if (body.kind !== "device-report" && body.kind !== "device-adapt") {
    return "kind must be device-report|device-adapt";
  }
  if (!body.dedupe_key || String(body.dedupe_key).length < 8) {
    return "dedupe_key required";
  }
  const id = body.identity;
  if (!id || !id.model || !id.device) return "identity.model/device required";
  const path = body.preferred && body.preferred.path;
  if (path) {
    if (typeof path !== "string" || !PATH_OK.test(path) || path.includes("..")) {
      return "preferred.path not allowed";
    }
  }
  if (Array.isArray(body.candidates)) {
    if (body.candidates.length > 40) return "too many candidates";
    for (const c of body.candidates) {
      if (typeof c !== "string" || (c && !PATH_OK.test(c))) {
        return "candidate path not allowed";
      }
    }
  }
  return null;
}

async function issueExists(repo, token, dedupeKey) {
  const q = encodeURIComponent(`repo:${repo} is:issue in:title ${dedupeKey}`);
  const res = await fetch(`https://api.github.com/search/issues?q=${q}&per_page=1`, {
    headers: {
      accept: "application/vnd.github+json",
      authorization: `Bearer ${token}`,
      "user-agent": "qsc-device-db-worker",
    },
  });
  if (!res.ok) return false;
  const data = await res.json();
  return Number(data.total_count || 0) > 0;
}

async function createIssue(repo, token, body) {
  const id = body.identity || {};
  const title = `[${body.kind}] ${id.device}/${id.model} dedupe_key=${body.dedupe_key}`;
  const labels = body.kind === "device-adapt" ? ["device-adapt"] : ["device-report"];
  const md = [
    "<!-- qsc-device-db auto -->",
    "```json",
    JSON.stringify(body, null, 2),
    "```",
  ].join("\n");
  const headers = {
    accept: "application/vnd.github+json",
    authorization: `Bearer ${token}`,
    "content-type": "application/json",
    "user-agent": "qsc-device-db-worker",
  };
  let res = await fetch(`https://api.github.com/repos/${repo}/issues`, {
    method: "POST",
    headers,
    body: JSON.stringify({ title, body: md, labels }),
  });
  let data = await res.json().catch(() => ({}));
  // 仓库尚未建 label 时降级为无 label
  if (!res.ok && /label/i.test(String(data.message || ""))) {
    res = await fetch(`https://api.github.com/repos/${repo}/issues`, {
      method: "POST",
      headers,
      body: JSON.stringify({ title, body: md }),
    });
    data = await res.json().catch(() => ({}));
  }
  if (!res.ok) {
    throw new Error(data.message || `github ${res.status}`);
  }
  return data;
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return json({ ok: true });
    }
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "qsc-device-db" });
    }
    if (request.method !== "POST" || url.pathname !== "/v1/report") {
      return bad("not found", 404);
    }
    const token = env.GITHUB_TOKEN;
    const repo = env.GITHUB_REPO || "Eikeitsu/QSC-Battery";
    if (!token) return bad("server misconfigured", 500);

    let body;
    try {
      body = await request.json();
    } catch {
      return bad("invalid json");
    }
    const err = validate(body);
    if (err) return bad(err);

    try {
      if (await issueExists(repo, token, String(body.dedupe_key))) {
        return json({ ok: false, error: "duplicate", dedupe_key: body.dedupe_key }, 409);
      }
      const issue = await createIssue(repo, token, body);
      return json({
        ok: true,
        number: issue.number,
        html_url: issue.html_url,
        dedupe_key: body.dedupe_key,
      });
    } catch (e) {
      return bad(String(e && e.message ? e.message : e), 502);
    }
  },
};
