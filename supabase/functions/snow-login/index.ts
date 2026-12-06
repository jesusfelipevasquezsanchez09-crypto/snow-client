import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const URL_ = Deno.env.get("SUPABASE_URL")!;
const SERVICE = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (code: number, o: unknown) =>
  new Response(JSON.stringify(o), { status: code, headers: { ...CORS, "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
  if (req.method !== "POST") return json(405, { error: "Método no permitido" });
  let body: { mcToken?: string };
  try { body = await req.json(); } catch { return json(400, { error: "JSON no válido" }); }
  const tok = String(body.mcToken || "");
  if (tok.length < 20 || tok.length > 4096) return json(400, { error: "Falta el token de Minecraft" });

  let prof: { id?: string; name?: string };
  try {
    const r = await fetch("https://api.minecraftservices.com/minecraft/profile", {
      headers: { Authorization: "Bearer " + tok },
      signal: AbortSignal.timeout(8000),
    });
    if (!r.ok) return json(401, { error: "Tu sesión de Minecraft caducó, vuelve a iniciar sesión" });
    prof = await r.json();
  } catch {
    return json(502, { error: "No se pudo comprobar tu cuenta con Mojang" });
  }
  const id = String(prof.id || "").toLowerCase(), name = String(prof.name || "");
  if (!/^[0-9a-f]{32}$/.test(id) || !/^\w{1,16}$/.test(name)) return json(401, { error: "Perfil de Minecraft no válido" });

  const r = await fetch(URL_ + "/rest/v1/rpc/snow_login", {
    method: "POST",
    headers: { apikey: SERVICE, Authorization: "Bearer " + SERVICE, "Content-Type": "application/json" },
    body: JSON.stringify({ p_id: id, p_name: name }),
  });
  if (!r.ok) return json(500, { error: "No se pudo iniciar sesión en Snow (" + r.status + ")" });
  const key = await r.json();
  if (Math.random() < 0.05) {
    fetch(URL_ + "/rest/v1/rpc/snow_cleanup", {
      method: "POST",
      headers: { apikey: SERVICE, Authorization: "Bearer " + SERVICE, "Content-Type": "application/json" },
      body: "{}",
    }).catch(() => {});
  }
  return json(200, { key, id, name });
});
