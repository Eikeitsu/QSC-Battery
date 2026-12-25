import { UA, sanitize, shortHash, DIAG_FILE_MAX } from "./util.js";
import { issueTitle, issueMarkdown, commentMarkdown } from "./markdown.js";

export function ghHeaders(token, extra = {}) {
  return {
    accept: "application/vnd.github+json",
    authorization: `Bearer ${token}`,
    "user-agent": UA,
    "x-github-api-version": "2022-11-28",
    ...extra,
  };
}

export async function ghSearch(repo, token, query) {
  const q = encodeURIComponent(query);
  const res = await fetch(`https://api.github.com/search/issues?q=${q}&per_page=5`, {
    headers: ghHeaders(token),
  });
  if (!res.ok) return { total: 0, items: [] };
  const data = await res.json();
  return { total: Number(data.total_count || 0), items: data.items || [] };
}

/** 找已有**未关闭**适配 Issue：dedupe → device/model/市场名；命中则评论追加。已关闭不追加，改开新单。 */
export async function findExistingAdaptIssue(repo, token, body) {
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

/** 仅在诊断超限时使用；GitHub Issue API 不能直接挂附件 */
export async function createDiagnoseGist(token, body, content) {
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

export async function commentOnIssue(repo, token, number, body) {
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

export async function createIssue(repo, token, body) {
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

export async function ghJson(url, token, init = {}) {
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

export async function getFileText(repo, token, path, ref) {
  const url = `https://api.github.com/repos/${repo}/contents/${path}?ref=${encodeURIComponent(ref)}`;
  const { res, data } = await ghJson(url, token);
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(data.message || `get ${path} ${res.status}`);
  if (data.encoding === "base64" && data.content) {
    return atob(String(data.content).replace(/\n/g, ""));
  }
  return null;
}

export async function loadIndexFromRepo(repo, token, ref) {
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

export function reportRelPaths(body) {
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

export function buildMeta(body, prevMeta) {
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

async function findOpenPr(repo, token, base, branch) {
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
  return null;
}

export async function ensureDraftPr(repo, token, base, branch) {
  const open = await findOpenPr(repo, token, base, branch);
  if (open) return open;
  const created = await ghJson(`https://api.github.com/repos/${repo}/pulls`, token, {
    method: "POST",
    body: JSON.stringify({
      title: "[device-db-batch] 自动机型资料入库",
      head: branch,
      base,
      draft: true,
      body: [
        "<!-- qsc-api batch -->",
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
export async function commitReportsAsDraftPr(env, reports) {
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

  // bot 分支已存在：有未合并的草稿 PR 才在其上追加；
  // PR 已合并/关闭而分支未删时，分支停在旧提交（squash 合并后更与 main 分叉），需从 main 重新开始
  const branchRef = await ghJson(
    `https://api.github.com/repos/${repo}/git/ref/heads/${encodeURIComponent(branch)}`,
    token,
  );
  const branchExists = branchRef.res.ok;
  const appendToBranch =
    branchExists && Boolean(await findOpenPr(repo, token, base, branch));
  if (appendToBranch) {
    parentSha = branchRef.data.object.sha;
    const brCommit = await ghJson(
      `https://api.github.com/repos/${repo}/git/commits/${parentSha}`,
      token,
    );
    if (brCommit.res.ok) baseTree = brCommit.data.tree.sha;
  }

  // 排重：main index ∪ bot 分支 index
  const mainIndex = await loadIndexFromRepo(repo, token, base);
  const branchIndex = appendToBranch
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
      const fromBranch = appendToBranch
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

  if (branchExists) {
    const upd = await ghJson(
      `https://api.github.com/repos/${repo}/git/refs/heads/${encodeURIComponent(branch)}`,
      token,
      {
        method: "PATCH",
        body: JSON.stringify({ sha: commitRes.data.sha, force: !appendToBranch }),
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
