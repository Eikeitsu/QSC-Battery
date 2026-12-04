/**
 * QSC device-db Worker
 *
 * POST /v1/report
 *   device-adapt  → 开 Issue（label: auto）；同机型已有则评论追加（含人工 Issue）
 *   device-report → 入 KV 队列（同 dedupe_key 覆盖）；满 BATCH_THRESHOLD 或 Cron/手动冲刷 → 草稿 PR
 *
 * POST /v1/flush          Authorization: Bearer FLUSH_SECRET
 * GET  /v1/queue          同上
 * GET  /health
 *
 * Secrets: GITHUB_TOKEN, FLUSH_SECRET
 * Bindings: QUEUE (KV)
 * Vars: GITHUB_REPO, BATCH_THRESHOLD, DEVICE_DB_BRANCH, GITHUB_BASE
 */

const PATH_OK = /^\/(sys|proc)\//;
const UA = "qsc-device-db-worker";

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "access-control-allow-origin": "*",
      "access-control-allow-methods": "GET, POST, OPTIONS",
      "access-control-allow-headers": "content-type, authorization",
    },
  });
}

function bad(msg, status = 400) {
  return json({ ok: false, error: msg }, status);
}

function corsOk() {
  return json({ ok: true });
}

function sanitize(s) {
  return (
    String(s || "")
      .replace(/[^A-Za-z0-9._-]+/g, "_")
      .replace(/^_+|_+$/g, "")
      .slice(0, 64) || "unknown"
  );
}

function shortHash(s) {
  // FNV-1a 32-bit → hex（Worker 无 node:crypto；足够做文件名短摘要）
  let h = 0x811c9dc5;
  const str = String(s || "");
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 0x01000193);
  }
  return (h >>> 0).toString(16).padStart(8, "0");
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
  for (const [label, path] of [
    ["preferred.path", body.preferred && body.preferred.path],
    ["active.path", body.active && body.active.path],
  ]) {
    if (!path) continue;
    if (typeof path !== "string" || !PATH_OK.test(path) || path.includes("..")) {
      return `${label} not allowed`;
    }
  }
  if (Array.isArray(body.candidates)) {
    if (body.candidates.length > 40) return "too many candidates";
    for (const c of body.candidates) {
      if (typeof c !== "string") return "candidate path not allowed";
      if (!c) continue;
      // 允许 "path" 或 list_switch 全条目 "path,start=…,stop=…"
      const pathOnly = c.split(",")[0];
      if (!PATH_OK.test(pathOnly) || pathOnly.includes("..")) {
        return "candidate path not allowed";
      }
    }
  }
  // 适配：preferred 最佳；无 preferred 的求助单必须有诊断（list_switch 仅附件）
  if (body.kind === "device-adapt") {
    const pref = body.preferred && body.preferred.path;
    const hasDiag =
      typeof body.diagnose_excerpt === "string" &&
      body.diagnose_excerpt.trim().length > 0;
    if (!pref && !hasDiag) {
      return "device-adapt without preferred requires diagnose_excerpt";
    }
  }
  return null;
}

function ghHeaders(token, extra = {}) {
  return {
    accept: "application/vnd.github+json",
    authorization: `Bearer ${token}`,
    "user-agent": UA,
    "x-github-api-version": "2022-11-28",
    ...extra,
  };
}

async function ghSearch(repo, token, query) {
  const q = encodeURIComponent(query);
  const res = await fetch(`https://api.github.com/search/issues?q=${q}&per_page=5`, {
    headers: ghHeaders(token),
  });
  if (!res.ok) return { total: 0, items: [] };
  const data = await res.json();
  return { total: Number(data.total_count || 0), items: data.items || [] };
}

/** 找已有**未关闭**适配 Issue：dedupe → device/model/市场名；命中则评论追加。已关闭不追加，改开新单。 */
async function findExistingAdaptIssue(repo, token, body) {
  const id = body.identity || {};
  const key = String(body.dedupe_key || "");
  const deviceSafe = String(id.device || "")
    .replace(/[^\w.-]/g, " ")
    .trim();
  const modelSafe = String(id.model || "")
    .replace(/[^\w.-]/g, " ")
    .trim();
  const marketSafe = String(id.marketname || "")
    .replace(/"/g, "")
    .trim();
  // 只搜 open：已关闭视为结案，新材料应新开 Issue
  const queries = [];
  if (key) {
    queries.push(`repo:${repo} is:issue is:open in:body dedupe_key=${key}`);
    queries.push(`repo:${repo} is:issue is:open in:title ${key}`);
  }
  if (marketSafe) {
    queries.push(
      `repo:${repo} is:issue is:open label:device-adapt in:title "${marketSafe}"`,
    );
  }
  if (deviceSafe && modelSafe) {
    const codes = `${deviceSafe}/${modelSafe}`;
    queries.push(
      `repo:${repo} is:issue is:open label:device-adapt in:title "${codes}"`,
      `repo:${repo} is:issue is:open in:title "[device-adapt] ${codes}"`,
      `repo:${repo} is:issue is:open in:title "[device-adapt] ${marketSafe || codes}"`,
    );
  }
  for (const q of queries) {
    const r = await ghSearch(repo, token, q);
    if (r.total > 0) {
      const hit = r.items.find((it) => it && it.state === "open") || r.items[0] || {};
      if (hit.number && hit.state !== "closed") {
        return { number: hit.number, html_url: hit.html_url || null };
      }
    }
  }
  return null;
}

/** Issue/评论里的 JSON：去掉诊断正文/附件字段，避免重复撑爆 */
function bodyJsonForIssue(body) {
  if (!body || typeof body !== "object") return body;
  const rest = { ...body };
  delete rest.diagnose_excerpt;
  delete rest.diagnose_file;
  delete rest.diagnose_file_b64;
  delete rest.diagnose_gist_url;
  // 测开关日志已在正文单独区块，结构化数据里去掉避免重复撑爆
  if (rest.switch_test && typeof rest.switch_test === "object") {
    const st = { ...rest.switch_test };
    delete st.log_excerpt;
    rest.switch_test = st;
  }
  return rest;
}

const DIAG_FILE_MAX = 512 * 1024;
/** 与模块 INLINE_MAX 对齐：未超限则全文进 Issue，不建 Gist（少一次 GitHub 请求，也少一个 gist 域名） */
const DIAG_INLINE_MAX = 48000;

/** 仅在诊断超限时使用；GitHub Issue API 不能直接挂附件 */
async function createDiagnoseGist(token, body, content) {
  const text = String(content || "");
  if (!text.trim()) return null;
  const clipped = text.length > DIAG_FILE_MAX ? text.slice(0, DIAG_FILE_MAX) : text;
  const id = body.identity || {};
  const stamp = String(body.reported_at || new Date().toISOString())
    .replace(/[:.]/g, "-")
    .slice(0, 19);
  const fname = `qsc_diagnose_${id.device || "device"}_${stamp}.txt`;
  const desc =
    `QSC diagnose ${id.marketname || id.device || ""} ${String(body.dedupe_key || "").slice(0, 12)}`.trim();
  const res = await fetch("https://api.github.com/gists", {
    method: "POST",
    headers: ghHeaders(token, { "content-type": "application/json" }),
    body: JSON.stringify({
      description: desc.slice(0, 200),
      public: false,
      files: { [fname]: { content: clipped } },
    }),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    console.log("gist create failed", res.status, data.message || "");
    return null;
  }
  return data.html_url || null;
}

function resolveDiagnoseFull(body, diagnoseFile) {
  if (typeof diagnoseFile === "string" && diagnoseFile.trim()) return diagnoseFile;
  if (typeof body.diagnose_file === "string" && body.diagnose_file.trim()) {
    return body.diagnose_file;
  }
  if (typeof body.diagnose_file_b64 === "string" && body.diagnose_file_b64.trim()) {
    try {
      return atob(body.diagnose_file_b64.replace(/\s/g, ""));
    } catch {
      return "";
    }
  }
  return "";
}

/**
 * 优先 Issue 正文内联诊断（更快）；仅当原文超出 INLINE_MAX / 已截断时才建 Gist。
 */
async function attachDiagnoseIfAny(token, body, diagnoseFile) {
  const excerpt = typeof body.diagnose_excerpt === "string" ? body.diagnose_excerpt : "";
  const bytes = Number(body.diagnose_bytes) || 0;
  const flaggedTrunc = body.diagnose_truncated === true;
  const full = resolveDiagnoseFull(body, diagnoseFile);
  const needGist =
    flaggedTrunc ||
    (full && full.length > DIAG_INLINE_MAX) ||
    (bytes > 0 && bytes > DIAG_INLINE_MAX);

  if (!needGist) {
    // 未截断：正文摘要即全文
    return {
      ...body,
      diagnose_truncated: false,
      diagnose_excerpt: excerpt || full || undefined,
    };
  }

  if (!full.trim()) {
    // 超限但没收到原文件：保留摘要并标记截断
    return { ...body, diagnose_truncated: true };
  }

  const url = await createDiagnoseGist(token, body, full);
  return {
    ...body,
    diagnose_truncated: true,
    diagnose_excerpt: excerpt || full.slice(0, DIAG_INLINE_MAX),
    diagnose_gist_url: url || undefined,
  };
}

async function parseReportRequest(request) {
  const ct = request.headers.get("content-type") || "";
  if (ct.includes("multipart/form-data")) {
    const form = await request.formData();
    const meta = form.get("meta");
    if (meta == null) throw new Error("multipart missing meta");
    const raw = typeof meta === "string" ? meta : await meta.text();
    const body = JSON.parse(raw);
    let diagnoseFile = null;
    const file = form.get("diagnose");
    if (file != null) {
      if (typeof file === "string") {
        diagnoseFile = file;
      } else if (typeof file.text === "function") {
        diagnoseFile = await file.text();
      }
      if (diagnoseFile && diagnoseFile.length > DIAG_FILE_MAX) {
        diagnoseFile = diagnoseFile.slice(0, DIAG_FILE_MAX);
      }
    }
    return { body, diagnoseFile };
  }
  const body = await request.json();
  return { body, diagnoseFile: null };
}

/** 可读短标题：市场名优先，附 device/model；无 preferred 标「需人工」 */
function issueTitle(body) {
  const id = body.identity || {};
  const kind = body.kind === "device-adapt" ? "device-adapt" : "device-report";
  const market = String(id.marketname || "").trim();
  const device = String(id.device || "").trim();
  const model = String(id.model || "").trim();
  const codes = [device, model].filter(Boolean).join("/");
  const noPref = kind === "device-adapt" && !(body.preferred && body.preferred.path);
  let title;
  if (market && codes) title = `[${kind}] ${market} (${codes})`;
  else if (market) title = `[${kind}] ${market}`;
  else title = `[${kind}] ${codes || "unknown"}`;
  if (noPref) title += " · 需人工";
  if (title.length > 90) title = `${title.slice(0, 87)}...`;
  return title;
}

function issueMarkdown(body) {
  const id = body.identity || {};
  const pref = body.preferred || {};
  const active = body.active || {};
  const lines = [
    "<!-- qsc-device-db auto -->",
    `<!-- dedupe_key=${body.dedupe_key} device=${id.device} model=${id.model} kind=${body.kind} -->`,
    "",
    "## 机型",
    "",
    `| 项 | 值 |`,
    `| --- | --- |`,
    `| 市场名 | ${id.marketname || "—"} |`,
    `| device / model | \`${id.device || "?"}\` / \`${id.model || "?"}\` |`,
    `| 品牌 | ${id.brand || id.manufacturer || "—"} |`,
    `| SoC / platform | ${id.soc || "—"} / ${id.platform || id.board || "—"} |`,
    `| 系统 | Android ${id.release || "?"} · SDK ${id.sdk || "?"} · \`${id.incremental || id.display_id || ""}\` |`,
    "",
    "## 停充节点",
    "",
  ];
  if (pref.path) {
    lines.push(
      `- **preferred**：\`${pref.path}\` · start=\`${pref.start ?? ""}\` · stop=\`${pref.stop ?? ""}\``,
    );
  } else {
    lines.push(
      "- **preferred**：（无）",
      "",
      "> ⚠️ 测开关未写出可用节点（或本机无可用停充节点）。请结合诊断摘要人工排查；候选列表仅供参考。",
    );
  }
  if (Array.isArray(body.candidates) && body.candidates.length) {
    lines.push("", "### 候选节点（list_switch）", "");
    for (const c of body.candidates.slice(0, 20)) {
      lines.push(`- \`${c}\``);
    }
  }
  if (active.path) {
    lines.push(
      `- **active（实际生效）**：\`${active.path}\` · start=\`${active.start ?? ""}\` · stop=\`${active.stop ?? ""}\``,
    );
  }
  if (body.switch_test && typeof body.switch_test === "object") {
    const st = body.switch_test;
    const bits = [];
    if (st.path) bits.push(`\`${st.path}\``);
    if (typeof st.ok === "boolean") bits.push(`ok=${st.ok}`);
    if (st.result) bits.push(`result=\`${st.result}\``);
    if (st.status) bits.push(`status=\`${st.status}\``);
    if (bits.length) {
      lines.push(`- **测开关**：${bits.join(" · ")}`);
    }
  }
  if (body.module_version) {
    lines.push("", `模块版本：\`${body.module_version}\``);
  }
  if (body.switch_test && body.switch_test.log_excerpt) {
    lines.push(
      "",
      "## 测开关日志",
      "",
      "```text",
      String(body.switch_test.log_excerpt),
      "```",
    );
  }
  if (body.diagnose_gist_url) {
    lines.push(
      "",
      "## 诊断原文件",
      "",
      `- 完整附件（超限，Gist）：${body.diagnose_gist_url}`,
    );
  }
  if (body.diagnose_excerpt) {
    const diag = String(body.diagnose_excerpt);
    const title =
      body.diagnose_truncated || body.diagnose_gist_url
        ? "## 诊断摘要（已截断）"
        : "## 诊断";
    lines.push("", title, "", "```text", diag, "```");
    if (body.diagnose_truncated && !body.diagnose_gist_url) {
      lines.push(
        "",
        "> 诊断原文已截断，完整文件未成功附上；可请用户提供 `/sdcard/qsc_diagnose.txt`。",
      );
    }
  } else if (!body.diagnose_gist_url) {
    lines.push("", "## 诊断", "", "_（无）_");
  }
  lines.push(
    "",
    "## 结构化数据",
    "",
    "```json",
    JSON.stringify(bodyJsonForIssue(body), null, 2),
    "```",
  );
  return lines.join("\n");
}

function commentMarkdown(body) {
  const id = body.identity || {};
  const pref = body.preferred || {};
  const active = body.active || {};
  const lines = [
    "<!-- qsc-device-db auto-comment -->",
    `<!-- dedupe_key=${body.dedupe_key} device=${id.device} model=${id.model} kind=${body.kind} -->`,
    "",
    "> 机器人无法在 Issue 里跟人对话；同机型新材料追加于此，便于人工与自动汇合。",
    "",
    `**时间**：${body.reported_at || "—"}`,
    `**市场名**：${id.marketname || "—"} · \`${id.device || "?"}\` / \`${id.model || "?"}\``,
  ];
  if (pref.path) {
    lines.push(
      `**preferred**：\`${pref.path}\` · start=\`${pref.start ?? ""}\` · stop=\`${pref.stop ?? ""}\``,
    );
  }
  if (active.path) {
    lines.push(
      `**active**：\`${active.path}\` · start=\`${active.start ?? ""}\` · stop=\`${active.stop ?? ""}\``,
    );
  }
  if (body.diagnose_gist_url) {
    lines.push(`**诊断原文件（超限）**：${body.diagnose_gist_url}`);
  }
  if (body.diagnose_excerpt) {
    const sum =
      body.diagnose_truncated || body.diagnose_gist_url ? "诊断摘要（已截断）" : "诊断";
    lines.push("", `<details><summary>${sum}</summary>`, "", "```text");
    lines.push(String(body.diagnose_excerpt));
    lines.push("```", "", "</details>");
  }
  lines.push("", "<details><summary>结构化数据</summary>", "", "```json");
  lines.push(JSON.stringify(bodyJsonForIssue(body), null, 2));
  lines.push("```", "", "</details>");
  return lines.join("\n");
}

async function commentOnIssue(repo, token, number, body) {
  const md = commentMarkdown(body);
  const res = await fetch(
    `https://api.github.com/repos/${repo}/issues/${number}/comments`,
    {
      method: "POST",
      headers: ghHeaders(token, { "content-type": "application/json" }),
      body: JSON.stringify({ body: md }),
    },
  );
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.message || `github comment ${res.status}`);
  return data;
}

async function createIssue(repo, token, body) {
  const title = issueTitle(body);
  // auto：机器人开的；human 模板自带 human。撞车时评论进既有单（含人工单）
  const labels = ["device-adapt", "auto"];
  const md = issueMarkdown(body);
  const headers = ghHeaders(token, { "content-type": "application/json" });
  let res = await fetch(`https://api.github.com/repos/${repo}/issues`, {
    method: "POST",
    headers,
    body: JSON.stringify({ title, body: md, labels }),
  });
  let data = await res.json().catch(() => ({}));
  if (!res.ok && /label/i.test(String(data.message || ""))) {
    res = await fetch(`https://api.github.com/repos/${repo}/issues`, {
      method: "POST",
      headers,
      body: JSON.stringify({ title, body: md, labels: ["device-adapt"] }),
    });
    data = await res.json().catch(() => ({}));
    if (!res.ok && /label/i.test(String(data.message || ""))) {
      res = await fetch(`https://api.github.com/repos/${repo}/issues`, {
        method: "POST",
        headers,
        body: JSON.stringify({ title, body: md }),
      });
      data = await res.json().catch(() => ({}));
    }
  }
  if (!res.ok) throw new Error(data.message || `github ${res.status}`);
  return data;
}

/* ---------------- KV queue ---------------- */

async function loadMeta(kv) {
  const raw = await kv.get("meta");
  if (!raw) return { keys: [], updated_at: null };
  try {
    const m = JSON.parse(raw);
    return {
      keys: Array.isArray(m.keys) ? m.keys : [],
      updated_at: m.updated_at || null,
    };
  } catch {
    return { keys: [], updated_at: null };
  }
}

async function saveMeta(kv, meta) {
  await kv.put(
    "meta",
    JSON.stringify({
      keys: meta.keys,
      updated_at: new Date().toISOString(),
      count: meta.keys.length,
    }),
  );
}

async function enqueueReport(kv, body) {
  const key = String(body.dedupe_key);
  const meta = await loadMeta(kv);
  const existed = meta.keys.includes(key);
  await kv.put(`r:${key}`, JSON.stringify(body));
  if (!existed) meta.keys.push(key);
  await saveMeta(kv, meta);
  return { queue_size: meta.keys.length, updated: existed };
}

async function loadQueuedReports(kv) {
  const meta = await loadMeta(kv);
  const reports = [];
  for (const k of meta.keys) {
    const raw = await kv.get(`r:${k}`);
    if (!raw) continue;
    try {
      reports.push(JSON.parse(raw));
    } catch {
      /* skip corrupt */
    }
  }
  return { meta, reports };
}

async function removeKeys(kv, keysToRemove) {
  const set = new Set(keysToRemove);
  const meta = await loadMeta(kv);
  for (const k of set) {
    await kv.delete(`r:${k}`);
  }
  meta.keys = meta.keys.filter((k) => !set.has(k));
  await saveMeta(kv, meta);
  return meta.keys.length;
}

/* ---------------- GitHub repo / draft PR ---------------- */

async function ghJson(url, token, init = {}) {
  const res = await fetch(url, {
    ...init,
    headers: ghHeaders(token, {
      "content-type": "application/json",
      ...(init.headers || {}),
    }),
  });
  const data = await res.json().catch(() => ({}));
  return { res, data };
}

async function getFileText(repo, token, path, ref) {
  const url = `https://api.github.com/repos/${repo}/contents/${path}?ref=${encodeURIComponent(ref)}`;
  const { res, data } = await ghJson(url, token);
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(data.message || `get ${path} ${res.status}`);
  if (data.encoding === "base64" && data.content) {
    return atob(String(data.content).replace(/\n/g, ""));
  }
  return null;
}

async function loadIndexFromRepo(repo, token, ref) {
  const text = await getFileText(repo, token, "device-db/index.json", ref);
  if (!text) return { version: 1, updated_at: "", entries: [] };
  try {
    const idx = JSON.parse(text);
    if (!Array.isArray(idx.entries)) idx.entries = [];
    return idx;
  } catch {
    return { version: 1, updated_at: "", entries: [] };
  }
}

function reportRelPaths(body) {
  const id = body.identity || {};
  const brand = sanitize(id.brand || id.manufacturer || "Unknown");
  const device = sanitize(id.device);
  const model = sanitize(id.model);
  const day = String(body.reported_at || new Date().toISOString()).slice(0, 10);
  const fp = sanitize(id.fp_short || shortHash(id.fingerprint || ""));
  const fileName = `${day}_${fp}_${shortHash(body.dedupe_key)}.json`;
  const reportRel = `device-db/devices/${brand}/${device}/${model}/reports/${fileName}`;
  const metaRel = `device-db/devices/${brand}/${device}/${model}/meta.json`;
  return { brand, device, model, reportRel, metaRel, fileName };
}

function buildMeta(body, prevMeta) {
  const { brand, device, model } = reportRelPaths(body);
  const prevCount =
    prevMeta && typeof prevMeta.sample_count === "number" ? prevMeta.sample_count : 0;
  return {
    brand,
    device,
    model,
    marketname: (body.identity && body.identity.marketname) || "",
    last_seen: body.reported_at || new Date().toISOString(),
    last_dedupe_key: body.dedupe_key,
    preferred: body.preferred || null,
    active: body.active || null,
    sample_count: prevCount + 1,
  };
}

async function ensureDraftPr(repo, token, base, branch) {
  const q = encodeURIComponent(
    `repo:${repo} is:pr is:open head:${repo.split("/")[0]}:${branch}`,
  );
  const search = await fetch(`https://api.github.com/search/issues?q=${q}&per_page=1`, {
    headers: ghHeaders(token),
  });
  if (search.ok) {
    const data = await search.json();
    if (Number(data.total_count || 0) > 0 && data.items && data.items[0]) {
      return {
        number: data.items[0].number,
        html_url: data.items[0].html_url,
        created: false,
      };
    }
  }
  // fallback pulls API
  const { res, data } = await ghJson(
    `https://api.github.com/repos/${repo}/pulls?state=open&head=${encodeURIComponent(
      `${repo.split("/")[0]}:${branch}`,
    )}&base=${encodeURIComponent(base)}`,
    token,
  );
  if (res.ok && Array.isArray(data) && data.length > 0) {
    return { number: data[0].number, html_url: data[0].html_url, created: false };
  }
  const created = await ghJson(`https://api.github.com/repos/${repo}/pulls`, token, {
    method: "POST",
    body: JSON.stringify({
      title: "[device-db-batch] 自动机型资料入库",
      head: branch,
      base,
      draft: true,
      body: [
        "<!-- qsc-device-db batch -->",
        "由 Cloudflare Worker 批量写入 `device-db/` 的**草稿 PR**。",
        "",
        "- 来源：知情同意后的 `device-report` 队列",
        "- 已按 `dedupe_key` 与仓库 `index.json` 排重",
        "- 请维护者审阅后 Merge；不合适直接 Close",
        "",
        "手动冲刷：`POST /v1/flush`（需 `FLUSH_SECRET`）",
      ].join("\n"),
    }),
  });
  if (!created.res.ok) {
    throw new Error(created.data.message || `create pull ${created.res.status}`);
  }
  return {
    number: created.data.number,
    html_url: created.data.html_url,
    created: true,
  };
}

/**
 * 将 reports 合入仓库 device-db，提交到固定 bot 分支并确保 draft PR 存在。
 * @returns {{ flushed: number, skipped: number, pr?: object, branch: string }}
 */
async function commitReportsAsDraftPr(env, reports) {
  const token = env.GITHUB_TOKEN;
  const repo = env.GITHUB_REPO || "Eikeitsu/QSC-Battery";
  const base = env.GITHUB_BASE || "main";
  const branch = env.DEVICE_DB_BRANCH || "bot/device-db-inbox";

  if (!reports.length) {
    return { flushed: 0, skipped: 0, branch };
  }

  const baseRef = await ghJson(
    `https://api.github.com/repos/${repo}/git/ref/heads/${encodeURIComponent(base)}`,
    token,
  );
  if (!baseRef.res.ok) {
    throw new Error(baseRef.data.message || `base ref ${baseRef.res.status}`);
  }
  const baseSha = baseRef.data.object.sha;
  const baseCommit = await ghJson(
    `https://api.github.com/repos/${repo}/git/commits/${baseSha}`,
    token,
  );
  if (!baseCommit.res.ok) {
    throw new Error(baseCommit.data.message || "base commit");
  }
  let parentSha = baseSha;
  let baseTree = baseCommit.data.tree.sha;

  // 若 bot 分支已存在，以该分支为父提交（在未合并草稿上追加）
  const branchRef = await ghJson(
    `https://api.github.com/repos/${repo}/git/ref/heads/${encodeURIComponent(branch)}`,
    token,
  );
  if (branchRef.res.ok) {
    parentSha = branchRef.data.object.sha;
    const brCommit = await ghJson(
      `https://api.github.com/repos/${repo}/git/commits/${parentSha}`,
      token,
    );
    if (brCommit.res.ok) baseTree = brCommit.data.tree.sha;
  }

  // 排重：main index ∪ bot 分支 index
  const mainIndex = await loadIndexFromRepo(repo, token, base);
  const branchIndex = branchRef.res.ok
    ? await loadIndexFromRepo(repo, token, branch)
    : { entries: [] };
  const known = new Set([
    ...mainIndex.entries.map((e) => e.dedupe_key),
    ...branchIndex.entries.map((e) => e.dedupe_key),
  ]);

  const index = {
    version: 1,
    updated_at: new Date().toISOString().slice(0, 10),
    entries: [...mainIndex.entries],
  };
  // 合并 branch 上已有、main 没有的条目
  for (const e of branchIndex.entries || []) {
    if (!index.entries.some((x) => x.dedupe_key === e.dedupe_key)) {
      index.entries.push(e);
    }
  }

  const treeInputs = [];
  const acceptedKeys = [];
  let skipped = 0;
  let written = 0;
  const metaCache = new Map(); // metaRel → object

  for (const body of reports) {
    const key = String(body.dedupe_key);
    if (known.has(key)) {
      skipped++;
      acceptedKeys.push(key); // 已在库中：出队即可
      continue;
    }
    const { brand, device, model, reportRel, metaRel, fileName } = reportRelPaths(body);

    let prevMeta = metaCache.get(metaRel);
    if (prevMeta === undefined) {
      const fromBranch = branchRef.res.ok
        ? await getFileText(repo, token, metaRel, branch)
        : null;
      const fromMain = fromBranch ? null : await getFileText(repo, token, metaRel, base);
      const raw = fromBranch || fromMain;
      if (raw) {
        try {
          prevMeta = JSON.parse(raw);
        } catch {
          prevMeta = null;
        }
      } else {
        prevMeta = null;
      }
    }
    const meta = buildMeta(body, prevMeta);
    metaCache.set(metaRel, meta);

    const indexEntryPath = `devices/${brand}/${device}/${model}/reports/${fileName}`;

    treeInputs.push({
      path: reportRel,
      mode: "100644",
      type: "blob",
      content: `${JSON.stringify(body, null, 2)}\n`,
    });

    index.entries.push({
      dedupe_key: key,
      kind: body.kind || "device-report",
      brand,
      device,
      model,
      path: indexEntryPath,
      updated_at: meta.last_seen,
    });
    known.add(key);
    acceptedKeys.push(key);
    written++;
  }

  if (!written) {
    return { flushed: 0, skipped, branch, acceptedKeys };
  }

  for (const [metaRel, meta] of metaCache.entries()) {
    treeInputs.push({
      path: metaRel,
      mode: "100644",
      type: "blob",
      content: `${JSON.stringify(meta, null, 2)}\n`,
    });
  }

  treeInputs.push({
    path: "device-db/index.json",
    mode: "100644",
    type: "blob",
    content: `${JSON.stringify(index, null, 2)}\n`,
  });

  const treeRes = await ghJson(`https://api.github.com/repos/${repo}/git/trees`, token, {
    method: "POST",
    body: JSON.stringify({ base_tree: baseTree, tree: treeInputs }),
  });
  if (!treeRes.res.ok) {
    throw new Error(treeRes.data.message || `tree ${treeRes.res.status}`);
  }

  const commitRes = await ghJson(
    `https://api.github.com/repos/${repo}/git/commits`,
    token,
    {
      method: "POST",
      body: JSON.stringify({
        message: `chore(device-db): batch ingest ${treeInputs.length - 1} file(s)`,
        tree: treeRes.data.sha,
        parents: [parentSha],
      }),
    },
  );
  if (!commitRes.res.ok) {
    throw new Error(commitRes.data.message || `commit ${commitRes.res.status}`);
  }

  if (branchRef.res.ok) {
    const upd = await ghJson(
      `https://api.github.com/repos/${repo}/git/refs/heads/${encodeURIComponent(branch)}`,
      token,
      {
        method: "PATCH",
        body: JSON.stringify({ sha: commitRes.data.sha, force: false }),
      },
    );
    if (!upd.res.ok) throw new Error(upd.data.message || `update ref ${upd.res.status}`);
  } else {
    const cre = await ghJson(`https://api.github.com/repos/${repo}/git/refs`, token, {
      method: "POST",
      body: JSON.stringify({
        ref: `refs/heads/${branch}`,
        sha: commitRes.data.sha,
      }),
    });
    if (!cre.res.ok) throw new Error(cre.data.message || `create ref ${cre.res.status}`);
  }

  const pr = await ensureDraftPr(repo, token, base, branch);
  return {
    flushed: written,
    skipped,
    branch,
    pr,
    acceptedKeys,
    commit: commitRes.data.sha,
  };
}

async function flushQueue(env, { force = false } = {}) {
  const kv = env.QUEUE;
  if (!kv) throw new Error("QUEUE KV not bound");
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

function authorizeFlush(request, env) {
  const secret = env.FLUSH_SECRET;
  if (!secret) return false;
  const h = request.headers.get("authorization") || "";
  if (h === `Bearer ${secret}`) return true;
  if (request.headers.get("x-flush-secret") === secret) return true;
  return false;
}

/* ---------------- HTTP / Cron ---------------- */

async function handleReport(request, env, ctx) {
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
  if (!env.QUEUE) return bad("QUEUE KV not bound", 500);

  const base = env.GITHUB_BASE || "main";
  const index = await loadIndexFromRepo(repo, token, base);
  if (index.entries.some((e) => e.dedupe_key === body.dedupe_key)) {
    return json({ ok: false, error: "duplicate", dedupe_key: body.dedupe_key }, 409);
  }

  const q = await enqueueReport(env.QUEUE, body);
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
      });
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
        // 手动默认强制冲刷（无视阈值）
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
    // 周 Cron：有积压就冲刷（force）
    ctx.waitUntil(
      flushQueue(env, { force: true }).catch((e) => {
        console.error("cron-flush", e);
      }),
    );
  },
};
