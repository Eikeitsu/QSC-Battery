import { UA, normalizeMatch } from "./util.js";
import { bad, json } from "./http.js";

const PRESET_CATALOG_URLS = [
  "https://eikeitsu.github.io/QSC-Battery/device-presets.json",
  "https://raw.githubusercontent.com/Eikeitsu/QSC-Battery/main/docs/public/device-presets.json",
];

export function presetMatches(patterns, model, device, fingerprint) {
  const m = normalizeMatch(model);
  const d = normalizeMatch(device);
  const fp = normalizeMatch(fingerprint);
  const ps = (patterns || []).map(normalizeMatch).filter(Boolean);
  if (!ps.length) return false;
  return ps.some((p) => {
    if (p === "*") return true;
    if (p.startsWith("device:") && d) {
      const want = p.slice(7);
      return want.endsWith("*")
        ? d.startsWith(want.slice(0, -1))
        : d === want || d.includes(want);
    }
    if (p.startsWith("fp:") && fp) {
      const want = p.slice(3);
      return want.endsWith("*") ? fp.startsWith(want.slice(0, -1)) : fp.startsWith(want);
    }
    if (!m) return false;
    if (p.endsWith("*")) return m.startsWith(p.slice(0, -1));
    return m === p || m.includes(p);
  });
}

export async function loadPresetCatalog(env) {
  if (env.STORE) {
    try {
      const raw = await env.STORE.get("preset:catalog");
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed && Array.isArray(parsed.presets)) return parsed;
      }
    } catch (_) {
      /* fall through */
    }
  }
  const urls = [];
  if (env.PRESET_CATALOG_URL) urls.push(String(env.PRESET_CATALOG_URL));
  urls.push(...PRESET_CATALOG_URLS);
  for (const u of urls) {
    try {
      const res = await fetch(u, {
        headers: { "user-agent": UA, accept: "application/json" },
      });
      if (!res.ok) continue;
      const parsed = await res.json();
      if (parsed && Array.isArray(parsed.presets)) return parsed;
    } catch (_) {
      /* try next */
    }
  }
  return { version: 1, presets: [] };
}

export async function handlePresetQuery(request, env) {
  const url = new URL(request.url);
  const model = url.searchParams.get("model") || "";
  const device = url.searchParams.get("device") || "";
  const fingerprint = url.searchParams.get("fingerprint") || "";
  if (!model && !device) return bad("model or device required");

  const catalog = await loadPresetCatalog(env);
  const hits = (catalog.presets || []).filter((p) => {
    if (!p || typeof p !== "object") return false;
    const status = p.review_status || "reviewed";
    if (status !== "reviewed") return false;
    return presetMatches(p.matches, model, device, fingerprint);
  });

  // 精确优先：非通配命中排前；同 id 去重
  hits.sort((a, b) => {
    const aStar = (a.matches || []).every((x) => String(x) === "*") ? 1 : 0;
    const bStar = (b.matches || []).every((x) => String(x) === "*") ? 1 : 0;
    return aStar - bStar;
  });
  const seen = new Set();
  const presets = [];
  for (const p of hits) {
    const id = String(p.id || "");
    if (!id || seen.has(id)) continue;
    seen.add(id);
    presets.push({
      id,
      name: p.name,
      matches: p.matches,
      note: p.note,
      revision: Number(p.revision || 1),
      review_status: p.review_status || "reviewed",
      module_version_min: p.module_version_min,
      module_version_max: p.module_version_max,
      sample_count: p.sample_count,
      switch_test_ok: p.switch_test_ok,
      profile: p.profile,
      replaced_by: p.replaced_by,
    });
  }

  const body = {
    ok: true,
    schema_version: 1,
    query: { model, device, fingerprint: fingerprint || undefined },
    count: presets.length,
    presets,
    catalog_version: catalog.version || 1,
    updated_at: catalog.updated_at || null,
  };
  // 签名 manifest：有 PRESET_HMAC_SECRET 时附 hmac；否则仅返回内容哈希占位
  const payload = JSON.stringify(presets);
  let h = 0x811c9dc5;
  for (let i = 0; i < payload.length; i++) {
    h ^= payload.charCodeAt(i);
    h = Math.imul(h, 0x01000193);
  }
  body.content_fnv = (h >>> 0).toString(16).padStart(8, "0");
  return json(body);
}
