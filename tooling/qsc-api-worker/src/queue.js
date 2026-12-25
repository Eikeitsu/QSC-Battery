// 队列以 `r:<dedupe_key>` 键本身为准，用 list 枚举，不再维护单个 meta 索引键：
// KV 最终一致，多地并发上报对同一个 meta 读改写会互相覆盖，导致报告已写入却永远不被冲刷。
const PREFIX = "r:";

export async function listQueueKeys(kv) {
  const keys = [];
  let cursor;
  do {
    const page = await kv.list({ prefix: PREFIX, cursor });
    for (const k of page.keys) keys.push(k.name.slice(PREFIX.length));
    cursor = page.list_complete ? undefined : page.cursor;
  } while (cursor);
  return keys;
}

export async function loadMeta(kv) {
  const keys = await listQueueKeys(kv);
  const updatedAt = await kv.get("meta:updated_at");
  return { keys, updated_at: updatedAt || null };
}

export async function enqueueReport(kv, body) {
  const key = String(body.dedupe_key);
  const existed = (await kv.get(`${PREFIX}${key}`)) !== null;
  await kv.put(`${PREFIX}${key}`, JSON.stringify(body));
  await kv.put("meta:updated_at", new Date().toISOString());
  const keys = await listQueueKeys(kv);
  const queueSize = keys.includes(key) ? keys.length : keys.length + 1;
  return { queue_size: queueSize, updated: existed };
}

export async function loadQueuedReports(kv) {
  const keys = await listQueueKeys(kv);
  const reports = [];
  for (const k of keys) {
    const raw = await kv.get(`${PREFIX}${k}`);
    if (!raw) continue;
    try {
      reports.push(JSON.parse(raw));
    } catch {
      /* skip corrupt */
    }
  }
  return { keys, reports };
}

export async function removeKeys(kv, keysToRemove) {
  for (const k of new Set(keysToRemove)) {
    await kv.delete(`${PREFIX}${k}`);
  }
}
