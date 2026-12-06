import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const BASE = Deno.env.get("SUPABASE_URL")!;
const SERVICE = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const ANON = Deno.env.get("SUPABASE_ANON_KEY")!;
const EXT: Record<string, string> = { "image/png": "png", "image/jpeg": "jpg", "image/gif": "gif", "image/webp": "webp", "video/mp4": "mp4", "video/webm": "webm" };
const MAX = 50 * 1024 * 1024;
const CORS = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-snow-key", "Access-Control-Allow-Methods": "POST, OPTIONS" };
const json = (c: number, o: unknown) => new Response(JSON.stringify(o), { status: c, headers: { ...CORS, "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
  if (req.method !== "POST") return json(405, { error: "Método no permitido" });
  const type = (req.headers.get("content-type") || "").split(";")[0].trim().toLowerCase();
  const ext = EXT[type];
  if (!ext) return json(400, { error: "Formato no permitido (usa PNG, JPG, GIF, WEBP, MP4 o WEBM)" });
  if (+(req.headers.get("content-length") || 0) > MAX) return json(413, { error: "El archivo pesa más de 50 MB" });

  const can = await fetch(BASE + "/rest/v1/rpc/snow_news_can", {
    method: "POST", headers: { apikey: ANON, Authorization: "Bearer " + ANON, "Content-Type": "application/json" },
    body: JSON.stringify({ p_key: req.headers.get("x-snow-key") || "" }),
  });
  if (!can.ok || (await can.json()) !== true) return json(403, { error: "Solo Dueño, Manager o Admin pueden subir archivos" });

  const buf = new Uint8Array(await req.arrayBuffer());
  if (!buf.length || buf.length > MAX) return json(413, { error: "El archivo está vacío o pesa más de 50 MB" });
  const name = `${new Date().toISOString().slice(0, 10)}/${crypto.randomUUID()}.${ext}`;
  const up = await fetch(`${BASE}/storage/v1/object/news/${name}`, {
    method: "POST", headers: { apikey: SERVICE, Authorization: "Bearer " + SERVICE, "Content-Type": type, "x-upsert": "false", "cache-control": "31536000" },
    body: buf,
  });
  if (!up.ok) return json(500, { error: "No se pudo guardar el archivo (" + up.status + ")" });
  return json(200, { url: `${BASE}/storage/v1/object/public/news/${name}`, type: ext === "mp4" || ext === "webm" ? "video" : "image" });
});
