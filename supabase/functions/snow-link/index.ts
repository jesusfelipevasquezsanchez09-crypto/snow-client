import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const BASE = Deno.env.get("SUPABASE_URL")!;
const SERVICE = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const SECRET = Deno.env.get("LINK_SECRET") || "";
const env = (k: string) => Deno.env.get(k) || "";
const CB = (p: string) => BASE + "/functions/v1/snow-link/callback/" + p;
const NAMES: Record<string, string> = { discord: "Discord", youtube: "YouTube", twitter: "Twitter", tiktok: "TikTok", twitch: "Twitch" };
const CORS = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type", "Access-Control-Allow-Methods": "GET, POST, OPTIONS" };
const json = (c: number, o: unknown) => new Response(JSON.stringify(o), { status: c, headers: { ...CORS, "Content-Type": "application/json" } });

const enc = new TextEncoder();
const b64u = (b: ArrayBuffer | Uint8Array) => btoa(String.fromCharCode(...new Uint8Array(b))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
async function hmac(s: string) {
  const k = await crypto.subtle.importKey("raw", enc.encode(SECRET), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return b64u(await crypto.subtle.sign("HMAC", k, enc.encode(s)));
}
const sha = async (s: string) => b64u(await crypto.subtle.digest("SHA-256", enc.encode(s)));
async function makeState(player: string, provider: string) {
  const body = [player, provider, Date.now() + 10 * 60000, b64u(crypto.getRandomValues(new Uint8Array(12)))].join(".");
  return body + "." + await hmac(body);
}
async function readState(st: string) {
  const i = st.lastIndexOf(".");
  if (i < 0) return null;
  const body = st.slice(0, i);
  if (await hmac(body) !== st.slice(i + 1)) return null;
  const [player, provider, exp] = body.split(".");
  if (Date.now() > +exp) return null;
  return { player, provider, body };
}
const verifier = (state: string) => hmac("pkce:" + state);
async function rpc(fn: string, args: unknown) {
  const r = await fetch(BASE + "/rest/v1/rpc/" + fn, { method: "POST", headers: { apikey: SERVICE, Authorization: "Bearer " + SERVICE, "Content-Type": "application/json" }, body: JSON.stringify(args) });
  const j = await r.json().catch(() => null);
  if (!r.ok) throw new Error((j && j.message) || "Error del servidor");
  return j;
}
const form = (o: Record<string, string>) => new URLSearchParams(o).toString();
async function post(url: string, body: Record<string, string>, headers: Record<string, string> = {}) {
  const r = await fetch(url, { method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded", Accept: "application/json", ...headers }, body: form(body) });
  const j = await r.json().catch(() => ({}));
  if (!r.ok || !j.access_token) throw new Error("La plataforma rechazó el inicio de sesión");
  return j.access_token as string;
}
async function get(url: string, tok: string, headers: Record<string, string> = {}) {
  const r = await fetch(url, { headers: { Authorization: "Bearer " + tok, ...headers } });
  if (!r.ok) throw new Error("No se pudo leer tu perfil (" + r.status + ")");
  return await r.json();
}

type P = { id: string; secret: string; auth: (st: string) => Promise<string>; user: (code: string, st: string) => Promise<{ id: string; name: string }> };
const PROV: Record<string, () => P> = {
  discord: () => {
    const id = env("DISCORD_CLIENT_ID"), secret = env("DISCORD_CLIENT_SECRET");
    return {
      id, secret,
      auth: async (st) => "https://discord.com/oauth2/authorize?" + form({ response_type: "code", client_id: id, scope: "identify", redirect_uri: CB("discord"), state: st, prompt: "consent" }),
      user: async (code) => {
        const t = await post("https://discord.com/api/oauth2/token", { grant_type: "authorization_code", code, redirect_uri: CB("discord"), client_id: id, client_secret: secret });
        const u = await get("https://discord.com/api/users/@me", t);
        return { id: String(u.id), name: u.global_name ? `${u.global_name} (@${u.username})` : "@" + u.username };
      },
    };
  },
  twitch: () => {
    const id = env("TWITCH_CLIENT_ID"), secret = env("TWITCH_CLIENT_SECRET");
    return {
      id, secret,
      auth: async (st) => "https://id.twitch.tv/oauth2/authorize?" + form({ response_type: "code", client_id: id, redirect_uri: CB("twitch"), scope: "", state: st, force_verify: "true" }),
      user: async (code) => {
        const t = await post("https://id.twitch.tv/oauth2/token", { grant_type: "authorization_code", code, redirect_uri: CB("twitch"), client_id: id, client_secret: secret });
        const u = (await get("https://api.twitch.tv/helix/users", t, { "Client-Id": id })).data?.[0];
        if (!u) throw new Error("No se encontró tu cuenta de Twitch");
        return { id: String(u.id), name: u.display_name || u.login };
      },
    };
  },
  youtube: () => {
    const id = env("GOOGLE_CLIENT_ID"), secret = env("GOOGLE_CLIENT_SECRET");
    return {
      id, secret,
      auth: async (st) => "https://accounts.google.com/o/oauth2/v2/auth?" + form({ response_type: "code", client_id: id, redirect_uri: CB("youtube"), scope: "https://www.googleapis.com/auth/youtube.readonly", state: st, prompt: "select_account" }),
      user: async (code) => {
        const t = await post("https://oauth2.googleapis.com/token", { grant_type: "authorization_code", code, redirect_uri: CB("youtube"), client_id: id, client_secret: secret });
        const ch = (await get("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true", t)).items?.[0];
        if (!ch) throw new Error("Esa cuenta de Google no tiene canal de YouTube");
        return { id: String(ch.id), name: ch.snippet?.customUrl || ch.snippet?.title || "YouTube" };
      },
    };
  },
  twitter: () => {
    const id = env("X_CLIENT_ID"), secret = env("X_CLIENT_SECRET");
    return {
      id, secret,
      auth: async (st) => "https://x.com/i/oauth2/authorize?" + form({ response_type: "code", client_id: id, redirect_uri: CB("twitter"), scope: "users.read tweet.read", state: st, code_challenge: await sha(await verifier(st)), code_challenge_method: "S256" }),
      user: async (code, st) => {
        const t = await post("https://api.x.com/2/oauth2/token", { grant_type: "authorization_code", code, redirect_uri: CB("twitter"), code_verifier: await verifier(st), client_id: id },
          { Authorization: "Basic " + btoa(id + ":" + secret) });
        const u = (await get("https://api.x.com/2/users/me", t)).data;
        if (!u) throw new Error("No se encontró tu cuenta de Twitter");
        return { id: String(u.id), name: "@" + u.username };
      },
    };
  },
  tiktok: () => {
    const id = env("TIKTOK_CLIENT_KEY"), secret = env("TIKTOK_CLIENT_SECRET");
    return {
      id, secret,
      auth: async (st) => "https://www.tiktok.com/v2/auth/authorize/?" + form({ client_key: id, response_type: "code", scope: "user.info.basic", redirect_uri: CB("tiktok"), state: st }),
      user: async (code) => {
        const t = await post("https://open.tiktokapis.com/v2/oauth/token/", { grant_type: "authorization_code", code, redirect_uri: CB("tiktok"), client_key: id, client_secret: secret });
        const u = (await get("https://open.tiktokapis.com/v2/user/info/?fields=open_id,display_name", t)).data?.user;
        if (!u) throw new Error("No se encontró tu cuenta de TikTok");
        return { id: String(u.open_id), name: u.display_name || "TikTok" };
      },
    };
  },
};

const page = (ok: boolean, title: string, msg: string) => new Response(`<!doctype html><html lang="es"><head><meta charset="utf-8"><title>Snow Client</title>
<style>body{margin:0;height:100vh;display:grid;place-items:center;background:radial-gradient(120% 90% at 50% 120%,#0d2a47,#050d18 70%);color:#d6f1ff;font-family:'Segoe UI',system-ui,sans-serif}
.c{text-align:center;padding:40px 48px;border:1px solid #173451;border-radius:20px;background:rgba(7,20,38,.8);max-width:440px}
.i{width:64px;height:64px;border-radius:50%;margin:0 auto 18px;display:grid;place-items:center;font-size:32px;background:${ok ? "#9be8c4" : "#ff7a85"};color:#04101d;font-weight:800}
h1{font-size:22px;margin:0 0 8px}p{color:#8fb3d1;margin:0;line-height:1.5}small{display:block;margin-top:22px;color:#5d7f9c;font-size:11px;letter-spacing:.1em}</style></head>
<body><div class="c"><div class="i">${ok ? "✓" : "!"}</div><h1>${title}</h1><p>${msg}</p><small>SNOW CLIENT · SNOWMC NETWORK</small></div></body></html>`,
  { status: ok ? 200 : 400, headers: { "Content-Type": "text/html; charset=utf-8" } });
const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]!));

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
  const u = new URL(req.url), path = u.pathname.replace(/^.*\/snow-link/, "");
  try {
    if (path === "/providers") {
      const on = Object.keys(PROV).filter((k) => SECRET && PROV[k]().id && PROV[k]().secret);
      return json(200, { providers: on });
    }
    if (path === "/start" && req.method === "POST") {
      const b = await req.json().catch(() => ({}));
      const provider = String(b.provider || "");
      if (!PROV[provider]) return json(400, { error: "Plataforma no válida" });
      const p = PROV[provider]();
      if (!SECRET || !p.id || !p.secret) return json(503, { error: `Vincular ${NAMES[provider]} estará disponible próximamente` });
      const player = await rpc("snow_link_who", { p_key: String(b.key || "") });
      return json(200, { url: await p.auth(await makeState(player, provider)) });
    }
    const m = /^\/callback\/(\w+)$/.exec(path);
    if (m && req.method === "GET") {
      const provider = m[1], name = NAMES[provider] || "la cuenta";
      if (u.searchParams.get("error")) return page(false, "Vinculación cancelada", `No se vinculó tu cuenta de ${name}. Puedes cerrar esta pestaña e intentarlo de nuevo desde el launcher.`);
      const st = await readState(u.searchParams.get("state") || "");
      if (!st || st.provider !== provider || !PROV[provider]) return page(false, "Enlace caducado", "Vuelve a pulsar «Vincular cuenta» en Snow Client.");
      const who = await PROV[provider]().user(u.searchParams.get("code") || "", u.searchParams.get("state") || "");
      const r = await rpc("snow_link_set", { p_id: st.player, p_provider: provider, p_uid: who.id, p_name: who.name });
      const extra = r && r.reward > 0 ? ` ¡Ganaste <b>${r.reward} Snow Coins</b>!` : "";
      return page(true, `${name} vinculado`, `Tu cuenta <b>${esc(who.name)}</b> quedó vinculada a Snow Client.${extra}<br>Ya puedes cerrar esta pestaña y volver al launcher.`);
    }
    return json(404, { error: "No encontrado" });
  } catch (e) {
    const msg = e instanceof Error ? e.message : "Error";
    if (path.startsWith("/callback")) return page(false, "No se pudo vincular", esc(msg));
    return json(400, { error: msg });
  }
});
