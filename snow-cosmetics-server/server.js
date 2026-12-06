const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const PORT = +process.env.PORT || 8787;
const DATA_FILE = process.env.DATA_FILE || path.join(__dirname, 'data.json');
const SLOTS = ['cape', 'wings', 'hat', 'aura', 'pet'];
const THEMES = ['galaxia', 'nebulosa', 'nieve', 'negro', 'cosmos', 'fuego', 'aurora', 'oceano', 'oro'];
const KNOWN = { cape: ['cape_snow_client', 'cape_emblema_snow'], wings: ['wings_dragon_lunar', 'wings_angel', 'wings_negras', 'wings_snow'], hat: ['hat_cinta_snow'], aura: [], pet: ['pet_dragon_azul'] };
for (const t of THEMES) { KNOWN.cape.push('cape_' + t); KNOWN.wings.push('wings_' + t); KNOWN.hat.push('hat_cinta_' + t); }
const POSES = ['fly', 'stand', 'sit', 'sleep', 'fire', 'play'];
const EMOTE_IDS = ['wave', 'salute', 'bow', 'clap', 'dance', 'floss', 'dab', 'spin', 'flex', 'cheer', 'sit', 'sleep', 'point', 'facepalm', 'love', 'rage'];
const EMOTES = new Map();
setInterval(() => { const n = Date.now(); for (const [k, v] of EMOTES) if (n - v.at > 60000) EMOTES.delete(k); }, 30000);
const MAX_BODY = 200 * 1024, MAX_CAPE = 64 * 1024;

let DB = {};
try { DB = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8')); } catch (e) { DB = {}; }
let dirty = false;
setInterval(() => { if (!dirty) return; dirty = false; try { fs.writeFileSync(DATA_FILE + '.tmp', JSON.stringify(DB)); fs.renameSync(DATA_FILE + '.tmp', DATA_FILE); } catch (e) { console.error('No se pudo guardar:', e.message); } }, 5000);

const hits = new Map();
const limited = (ip, max) => { const n = Date.now(), h = hits.get(ip) || { t: n, c: 0 }; if (n - h.t > 60000) { h.t = n; h.c = 0; } h.c++; hits.set(ip, h); return h.c > max; };
setInterval(() => { const n = Date.now(); for (const [k, v] of hits) if (n - v.t > 120000) hits.delete(k); }, 60000);

const tokCache = new Map();
async function whoIs(token) {
  const k = crypto.createHash('sha256').update(token).digest('hex'), c = tokCache.get(k);
  if (c && Date.now() - c.t < 300000) return c.p;
  const r = await fetch('https://api.minecraftservices.com/minecraft/profile', { headers: { Authorization: 'Bearer ' + token }, signal: AbortSignal.timeout(8000) });
  if (!r.ok) throw new Error('Token de Minecraft no válido');
  const j = await r.json();
  if (!j || !/^[0-9a-f]{32}$/i.test(j.id || '')) throw new Error('Perfil no válido');
  if (!/^\w{1,16}$/.test(j.name || '')) throw new Error('Perfil no válido');
  const p = { id: j.id.toLowerCase(), name: j.name };
  tokCache.set(k, { t: Date.now(), p });
  if (tokCache.size > 5000) tokCache.clear();
  return p;
}

function validPng(b64) {
  if (typeof b64 !== 'string' || !/^[A-Za-z0-9+/=]+$/.test(b64)) return null;
  const b = Buffer.from(b64, 'base64');
  if (b.length < 33 || b.length > MAX_CAPE || b.readUInt32BE(0) !== 0x89504e47) return null;
  const w = b.readUInt32BE(16), h = b.readUInt32BE(20);
  const ok = (w === 64 && h === 32) || (w === 22 && h === 17) || (w === 128 && h === 64);
  return ok ? b64 : null;
}
function clean(body) {
  const eq = {};
  for (const s of SLOTS) {
    const v = body && body.equipped ? body.equipped[s] : null;
    eq[s] = typeof v === 'string' && (KNOWN[s].includes(v) || (s === 'cape' && /^[\w.\-]{1,64}$/.test(v))) ? v : null;
  }
  const out = { enabled: !(body && body.enabled === false), equipped: eq, petPose: POSES.includes(body && body.petPose) ? body.petPose : 'fly', t: Date.now() };
  if (eq.cape && !KNOWN.cape.includes(eq.cape)) {
    const png = validPng(body.customCape);
    if (png) out.customCape = png; else eq.cape = null;
  }
  return out;
}

const send = (res, code, obj) => { const s = JSON.stringify(obj); res.writeHead(code, { 'Content-Type': 'application/json', 'Access-Control-Allow-Origin': '*', 'Cache-Control': 'no-store' }); res.end(s); };
const readBody = req => new Promise((ok, no) => { let n = 0; const ch = []; req.on('data', d => { n += d.length; if (n > MAX_BODY) { no(new Error('Cuerpo demasiado grande')); req.destroy(); } else ch.push(d); }); req.on('end', () => { try { ok(JSON.parse(Buffer.concat(ch).toString('utf8') || '{}')); } catch (e) { no(new Error('JSON no válido')); } }); req.on('error', no); });

http.createServer(async (req, res) => {
  const ip = (req.headers['x-forwarded-for'] || req.socket.remoteAddress || '').split(',')[0].trim();
  try {
    const u = new URL(req.url, 'http://x');
    if (req.method === 'OPTIONS') { res.writeHead(204, { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'Authorization, Content-Type', 'Access-Control-Allow-Methods': 'GET, POST' }); return res.end(); }
    if (u.pathname === '/api/health') return send(res, 200, { ok: true, players: Object.keys(DB).length });
    if (u.pathname === '/api/players' && req.method === 'GET') {
      if (limited(ip, 240)) return send(res, 429, { error: 'Demasiadas peticiones' });
      const names = (u.searchParams.get('names') || '').split(',').map(x => x.trim().toLowerCase()).filter(x => /^\w{1,16}$/.test(x)).slice(0, 60);
      const out = {};
      for (const n of names) if (DB[n]) { const { secretHash, verified, name, ...pub } = DB[n]; out[n] = pub; }
      return send(res, 200, out);
    }
    if (u.pathname === '/api/emotes' && req.method === 'GET') {
      if (limited(ip, 600)) return send(res, 429, { error: 'Demasiadas peticiones' });
      const names = (u.searchParams.get('names') || '').split(',').map(x => x.trim().toLowerCase()).filter(x => /^\w{1,16}$/.test(x)).slice(0, 60);
      const out = {}, n = Date.now();
      for (const k of names) { const e = EMOTES.get(k); if (e && n - e.at < 60000) out[k] = { id: e.id, age: n - e.at }; }
      return send(res, 200, out);
    }
    if (u.pathname === '/api/emote' && req.method === 'POST') {
      if (limited(ip, 90)) return send(res, 429, { error: 'Demasiadas peticiones' });
      const body = await readBody(req);
      const m = /^Bearer (.+)$/.exec(req.headers.authorization || '');
      let key = null;
      if (m) { try { key = (await whoIs(m[1])).name.toLowerCase(); } catch (e) { key = null; } }
      if (!key) {
        const name = String(body.name || '').toLowerCase(), rec = DB[name];
        if (!rec || !rec.secretHash || rec.secretHash !== crypto.createHash('sha256').update(String(body.secret || '')).digest('hex')) return send(res, 403, { error: 'No autorizado' });
        key = name;
      }
      if (body.id == null) EMOTES.delete(key);
      else if (EMOTE_IDS.includes(body.id)) EMOTES.set(key, { id: body.id, at: Date.now() });
      else return send(res, 400, { error: 'Emote no válido' });
      return send(res, 200, { ok: true });
    }
    if (u.pathname === '/api/equip' && req.method === 'POST') {
      if (limited(ip, 30)) return send(res, 429, { error: 'Demasiadas peticiones' });
      const body = await readBody(req);
      const m = /^Bearer (.+)$/.exec(req.headers.authorization || '');
      let who = null;
      if (m) { try { who = await whoIs(m[1]); } catch (e) { who = null; } }
      let rec = clean(body);
      if (who) {
        rec.name = who.name; rec.verified = true;
        DB[who.name.toLowerCase()] = rec;
      } else {
        const name = String(body.name || ''), secret = String(body.secret || '');
        if (!/^\w{1,16}$/.test(name)) return send(res, 400, { error: 'Nombre no válido' });
        if (secret.length < 16 || secret.length > 128) return send(res, 401, { error: 'Falta iniciar sesión' });
        const key = name.toLowerCase(), old = DB[key], h = crypto.createHash('sha256').update(secret).digest('hex');
        if (old && old.verified) return send(res, 403, { error: 'Ese nombre pertenece a una cuenta premium' });
        if (old && old.secretHash && old.secretHash !== h) return send(res, 403, { error: 'Ese nombre ya lo usa otro jugador' });
        rec.name = name; rec.verified = false; rec.secretHash = h;
        DB[key] = rec;
      }
      dirty = true;
      return send(res, 200, { ok: true });
    }
    send(res, 404, { error: 'No encontrado' });
  } catch (e) { send(res, 400, { error: e.message || 'Error' }); }
}).listen(PORT, () => console.log('Snow Cosmetics server en el puerto ' + PORT));
