export async function loadMeta(kv) {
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

export async function saveMeta(kv, meta) {
  await kv.put(
    "meta",
    JSON.stringify({
      keys: meta.keys,
      updated_at: new Date().toISOString(),
      count: meta.keys.length,
    }),
  );
}

export async function enqueueReport(kv, body) {
  const key = String(body.dedupe_key);
  const meta = await loadMeta(kv);
  const existed = meta.keys.includes(key);
  await kv.put(`r:${key}`, JSON.stringify(body));
  if (!existed) meta.keys.push(key);
  await saveMeta(kv, meta);
  return { queue_size: meta.keys.length, updated: existed };
}

export async function loadQueuedReports(kv) {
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

export async function removeKeys(kv, keysToRemove) {
  const set = new Set(keysToRemove);
  const meta = await loadMeta(kv);
  for (const k of set) {
    await kv.delete(`r:${k}`);
  }
  meta.keys = meta.keys.filter((k) => !set.has(k));
  await saveMeta(kv, meta);
  return meta.keys.length;
}
