export function json(data, status = 200) {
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

export function bad(msg, status = 400) {
  return json({ ok: false, error: msg }, status);
}

export function corsOk() {
  return json({ ok: true });
}

export function authorizeFlush(request, env) {
  const secret = env.FLUSH_SECRET;
  if (!secret) return false;
  const h = request.headers.get("authorization") || "";
  if (h === `Bearer ${secret}`) return true;
  if (request.headers.get("x-flush-secret") === secret) return true;
  return false;
}
