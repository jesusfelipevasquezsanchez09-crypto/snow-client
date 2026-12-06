(function () {
  const view = document.getElementById('v-shop');
  if (!view) return;
  const q = (s, r) => (r || document).querySelector(s), qa = (s, r) => [...(r || document).querySelectorAll(s)];
  const E = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const say = m => { try { toast(m); } catch (e) {} };
  const SV = { on: false, ready: false, cfg: null, err: '', nextAt: 0 };
  const KEY = 'snow.shop';
  const load = () => { try { const o = JSON.parse(localStorage.getItem(KEY)); if (o && typeof o === 'object') return o; } catch (e) {} return null; };
  const S = Object.assign({ coins: 0, owned: [], redeemed: [], init: false, lastClaim: '' }, load() || {});
  if (S.owned.includes('wings_noche_azul')) { S.owned = [...new Set(S.owned.map(id => id === 'wings_noche_azul' ? 'wings_negras' : id))]; try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) {} }
  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) {} try { window.dispatchEvent(new Event('snow-shop-change')); } catch (e) {} };

  const DEF = { cape: 300, wings: 500, hat: 250, aura: 400, pet: 800 };
  const GLYPH = {
    cape: '<path d="M7 3h10l2 4-3 14H8L5 7z"/><path d="M9 3v4h6V3"/>',
    wings: '<path d="M12 18C7 18 3 13 2 6c4 0 7 2 10 6 3-4 6-6 10-6-1 7-5 12-10 12z"/>',
    hat: '<path d="M3 17h18M6 17l1-9h10l1 9"/><path d="M5 20h14"/>',
    aura: '<circle cx="12" cy="12" r="4"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2"/>',
    pet: '<path d="M4 15c0-4 3-8 8-8 2 0 3 1 4 2l4-1-1 4c0 4-3 8-8 8-4 0-7-2-7-5z"/><circle cx="15" cy="11" r=".8"/>'
  };
  const COIN = '<svg class="sh-coin" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10"/><circle cx="12" cy="12" r="7.200" class="in"/><path d="M15.200 8.800c-.7-1.100-1.900-1.700-3.200-1.700-1.700 0-3 .9-3 2.300 0 3.300 6.200 1.800 6.200 5.100 0 1.400-1.300 2.400-3.200 2.400-1.400 0-2.700-.6-3.400-1.800" class="st"/></svg>';
  const RAR = { common: 'Común', rare: 'Raro', epic: 'Épico', legendary: 'Legendario' };
  const CATN = { cape: 'Capas', wings: 'Alas', hat: 'Sombreros', aura: 'Auras', pet: 'Mascotas' };
  let CFG = {}, cat = 'all';
  try { const c = JSON.parse(localStorage.getItem('remoteCfg')); CFG = (c && c.shop) || {}; } catch (e) {}

  const items = () => (window.SnowCosm && SnowCosm.catalog ? SnowCosm.catalog() : []).filter(i => i.rar !== 'custom');
  const price = i => {
    if (SV.cfg) { const p = (SV.cfg.prices || {})[i.id]; return p != null && Number.isFinite(+p) ? Math.max(0, Math.floor(+p)) : Math.floor((SV.cfg.catPrices || {})[i.cat] || SV.cfg.defaultPrice || 300); }
    const p = CFG.prices && CFG.prices[i.id]; return Number.isFinite(+p) && p !== '' && p != null ? Math.max(0, Math.floor(+p)) : (DEF[i.cat] || 300); };
  const owned = id => { const it = window.SnowCosm && SnowCosm.find(id); return !it || it.rar === 'custom' || S.owned.includes(id) || price(it) === 0; };

  function migrate() {
    if (S.init || !window.SnowCosm || !SV.ready || SV.on) return;
    Object.values(SnowCosm.state.equipped || {}).forEach(id => { if (id && !S.owned.includes(id)) S.owned.push(id); });
    S.init = true; save();
  }

  const RC = { common: '#9aa7b8', rare: '#4da3ff', epic: '#b074ff', legendary: '#ffb23d' };
  const RORD = { legendary: 0, epic: 1, rare: 2, common: 3 };
  const GIFT = '<svg viewBox="0 0 24 24"><rect x="3" y="8" width="18" height="13" rx="2"/><path d="M12 8v13M3 13h18M12 8c-2-4-6-4-6-1.500S10 8 12 8zm0 0c2-4 6-4 6-1.500S14 8 12 8z"/></svg>';
  const TAG = '<svg viewBox="0 0 24 24"><path d="M3 12V4a1 1 0 0 1 1-1h8l9 9-9 9z"/><circle cx="7.500" cy="7.500" r="1.300"/></svg>';
  const ALL = '<rect x="3" y="3" width="7" height="7" rx="1.500"/><rect x="14" y="3" width="7" height="7" rx="1.500"/><rect x="3" y="14" width="7" height="7" rx="1.500"/><rect x="14" y="14" width="7" height="7" rx="1.500"/>';
  const SRCH = '<svg viewBox="0 0 24 24"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.500-3.500"/></svg>';
  let sortBy = 'feat', hideOwned = false, query = '';

  function shell() {
    view.innerHTML = `<div class="panel sh">
<div class="sh-head"><div class="sh-ttl"><span class="sh-tic">${TAG}</span><div><h2>Tienda</h2><small id="sh-sum"></small></div></div>
<div class="sh-wal"><div class="sh-walc">${COIN}<div><small>Tus Snow Coins</small><b id="sh-n">0</b></div></div><button class="sh-buy soon" id="sh-buy" title="Próximamente disponible">+ Comprar<em class="sh-soon">Pronto</em></button></div></div>
<div class="sh-warn" id="sh-warn" hidden></div>
<div class="sh-row2"><div class="sh-card sh-daily"><span class="sh-cic gold">${GIFT}</span><div class="sh-dt"><b>Recompensa diaria</b><small id="sh-dd"></small></div><button class="gold" id="sh-claim"></button></div>
<div class="sh-card sh-redeem"><span class="sh-cic">${TAG}</span><div class="sh-dt"><b>Canjear código</b><small>Códigos de eventos y del Discord</small></div><div class="sh-rin"><input class="inp" id="sh-code" placeholder="CÓDIGO" maxlength="40" autocomplete="off" spellcheck="false"><button class="gold" id="sh-red">Canjear</button></div></div></div>
<div class="sh-feat" id="sh-feat" hidden></div>
<div class="sh-tb"><div class="sh-cats" id="sh-cats"></div><span class="sp1"></span>
<label class="sh-q">${SRCH}<input id="sh-qi" placeholder="Buscar…" autocomplete="off"></label>
<select class="inp sh-sort" id="sh-sort"><option value="feat">Destacados</option><option value="pa">Precio: menor</option><option value="pd">Precio: mayor</option><option value="rar">Rareza</option><option value="name">Nombre</option></select>
<button class="sh-chip" id="sh-hide"><i></i>Ocultar comprados</button></div>
<div class="sh-g" id="sh-g"></div>
<p class="sh-note">Las Snow Coins sirven para comprar cosméticos. Lo que compras queda tuyo para siempre y lo equipas desde Cosméticos.</p></div>`;
    q('#sh-red').onclick = redeem; q('#sh-claim').onclick = claim;
    q('#sh-code').onkeydown = e => { if (e.key === 'Enter') redeem(); };
    q('#sh-buy').onclick = payModal;
    q('#sh-qi').oninput = e => { query = e.target.value.trim(); grid(); };
    q('#sh-sort').onchange = e => { sortBy = e.target.value; grid(); };
    q('#sh-hide').onclick = () => { hideOwned = !hideOwned; q('#sh-hide').classList.toggle('on', hideOwned); grid(); };
  }

  const KIND = { wings: 'wings', pet: 'dragon' };
  const slot = i => {
    if (i.cat === 'cape') return i.anim ? `<canvas class="sh-cape" data-id="${E(i.id)}" width="80" height="128"></canvas>` : `<div class="cs-capeimg" style="background-image:url('${E(i.png)}')"></div>`;
    const k = i.lib || KIND[i.cat]; if (k) return `<div class="sh-slot" data-k="${k}"></div>`;
    return `<svg viewBox="0 0 24 24">${GLYPH[i.cat] || GLYPH.cape}</svg>`;
  };
  const t0 = performance.now();
  let thumbT = -1;
  function thumbs(t) {
    if (!window.SnowThumb3D || t - thumbT < 1 / 30) return; thumbT = t;
    const by = {};
    qa('.sh-slot').forEach(e => (by[e.dataset.k] = by[e.dataset.k] || []).push(e));
    for (const k in by) {
      const LIB = (window.SnowCosm && SnowCosm.libOf && SnowCosm.libOf(k)) || window.Wings3D;
      if (!SnowThumb3D.draw(by[k], k, LIB, t, 'sh-3d')) by[k].forEach(e => { if (!e.firstChild) e.textContent = k === 'dragon' ? 'Dragón 3D' : 'Alas 3D'; });
    }
  }
  let raf = 0, capeCv = null;
  function loop() {
    raf = 0; if (!view.classList.contains('on') || window.SNOW_PAUSE) return;
    const t = (performance.now() - t0) / 1000;
    try {
      thumbs(t);
      const caps = qa('.sh-cape');
      if (caps.length && window.SnowCapeAnim && window.SnowCosm) {
        capeCv = capeCv || new Map();
        const done = new Set();
        caps.forEach(el => {
          const A = SnowCapeAnim.of(SnowCosm.find(el.dataset.id)); if (!A) return;
          if (A.face) { A.face(el.getContext('2d'), t); return; }
          let cv = capeCv.get(A);
          if (!cv) { cv = document.createElement('canvas'); cv.width = A.W; cv.height = A.H; capeCv.set(A, cv); }
          if (!done.has(A)) { A.draw(cv.getContext('2d'), t); done.add(A); }
          const g = el.getContext('2d'); g.clearRect(0, 0, 80, 128); g.drawImage(cv, A.PX, A.PY, A.PW, A.PH, 0, 0, 80, 128);
        });
      }
    } catch (e) {}
    raf = -1; setTimeout(() => { raf = requestAnimationFrame(loop); }, 28);
  }
  const start = () => { if (!raf) raf = requestAnimationFrame(loop); };
  addEventListener('snow-resume', start);

  const norm = t => String(t || '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  function card(i) {
    const has = owned(i.id), p = price(i), can = S.coins >= p, rc = RC[i.rar] || RC.common;
    const pct = Math.max(4, Math.min(100, Math.round(S.coins / Math.max(1, p) * 100)));
    return `<div class="sh-c r-${E(i.rar)} ${has ? 'own' : can ? '' : 'poor'}" style="--rc:${rc}">
<div class="sh-im">${has ? '<span class="sh-tag">✓ Tuyo</span>' : ''}${slot(i)}</div>
<div class="sh-ci"><b>${E(i.name)}</b><small><span class="sh-rar">${RAR[i.rar] || ''}</span> · ${CATN[i.cat] || ''}</small></div>
<div class="sh-cf">${has ? `<button class="sh-btn eq" data-eq="${E(i.id)}">Equipar</button>`
      : `<span class="sh-p">${COIN}${p.toLocaleString('es')}</span>${can ? `<button class="sh-btn" data-buy="${E(i.id)}">Comprar</button>`
      : `<div class="sh-need" title="Te faltan ${(p - S.coins).toLocaleString('es')} Snow Coins"><i style="width:${pct}%"></i><span>Faltan ${(p - S.coins).toLocaleString('es')}</span></div>`}`}</div></div>`;
  }
  function featured() {
    const box = q('#sh-feat');
    const it = items().filter(i => !owned(i.id)).sort((a, b) => price(b) - price(a) || (RORD[a.rar] ?? 9) - (RORD[b.rar] ?? 9))[0];
    box.hidden = !it || cat !== 'all' || !!query || hideOwned;
    if (box.hidden) { box.innerHTML = ''; return; }
    const p = price(it), can = S.coins >= p;
    box.style.setProperty('--rc', RC[it.rar] || RC.common);
    box.innerHTML = `<div class="sh-fi"><span class="sh-fb">★ Destacado</span><h3>${E(it.name)}</h3>
<p><span class="sh-rar">${RAR[it.rar] || ''}</span> · ${CATN[it.cat] || ''}</p>
<div class="sh-fa"><span class="sh-p big">${COIN}${p.toLocaleString('es')}</span>${can ? `<button class="sh-btn big" data-buy="${E(it.id)}">Comprar ahora</button>` : `<span class="sh-fneed">Te faltan ${(p - S.coins).toLocaleString('es')} Snow Coins</span>`}</div></div>
<div class="sh-fim">${slot(it)}</div>`;
  }
  function grid() {
    const has = i => owned(i.id), nq = norm(query);
    let L = items().filter(i => (cat === 'all' || i.cat === cat) && (!hideOwned || !has(i)) && (!nq || norm(i.name).includes(nq) || norm(CATN[i.cat]).includes(nq)));
    const by = {
      feat: (a, b) => has(a) - has(b) || (RORD[a.rar] ?? 9) - (RORD[b.rar] ?? 9) || price(b) - price(a),
      pa: (a, b) => price(a) - price(b), pd: (a, b) => price(b) - price(a),
      rar: (a, b) => (RORD[a.rar] ?? 9) - (RORD[b.rar] ?? 9) || a.name.localeCompare(b.name, 'es'),
      name: (a, b) => a.name.localeCompare(b.name, 'es')
    };
    L = L.sort(by[sortBy] || by.feat);
    q('#sh-g').innerHTML = L.length ? L.map(card).join('') : `<p class="sh-empty">${items().length ? 'No hay cosméticos con ese filtro.' : 'Aún no hay cosméticos en la tienda.'}</p>`;
    featured();
    qa('[data-buy]', view).forEach(b => b.onclick = () => buy(b.dataset.buy));
    qa('[data-eq]', view).forEach(b => b.onclick = () => equip(b.dataset.eq));
  }
  function render() {
    migrate();
    q('#sh-n').textContent = S.coins.toLocaleString('es'); daily();
    { const w = q('#sh-warn'); w.hidden = !(SV.on && SV.err); w.textContent = SV.err || ''; }
    const all = items(), mine = all.filter(i => owned(i.id)).length;
    q('#sh-sum').textContent = all.length ? `Tienes ${mine} de ${all.length} cosméticos` : 'Compra cosméticos con Snow Coins';
    const cats = ['all'].concat([...new Set(all.map(i => i.cat))]);
    q('#sh-cats').innerHTML = cats.map(c => {
      const L = c === 'all' ? all : all.filter(i => i.cat === c), n = L.filter(i => owned(i.id)).length;
      return `<button class="sh-tab ${cat === c ? 'on' : ''}" data-c="${c}"><svg viewBox="0 0 24 24">${c === 'all' ? ALL : GLYPH[c] || GLYPH.cape}</svg>${c === 'all' ? 'Todo' : CATN[c] || c}<em>${n}/${L.length}</em></button>`;
    }).join('');
    qa('#sh-cats .sh-tab').forEach(p => p.onclick = () => { cat = p.dataset.c; render(); });
    grid();
  }

  const PAYDEF = [['PayPal', '#0070e0'], ['Tarjeta de crédito / débito', '#7a5af8'], ['Mercado Pago', '#00a8e8'], ['OXXO', '#e4002b'], ['Transferencia bancaria', '#2e9e6b'], ['Criptomonedas', '#f7931a']];
  const okU = u => /^https:\/\//i.test(u || '');
  function methods() {
    const cfg = Array.isArray(CFG.payments) ? CFG.payments : [];
    const out = PAYDEF.map(([name, color]) => { const c = cfg.find(m => String(m.name || '').trim().toLowerCase() === name.toLowerCase()); return { name, color, url: c && c.url, hidden: c && c.hidden }; });
    cfg.forEach(c => { if (c && c.name && !PAYDEF.some(d => d[0].toLowerCase() === String(c.name).trim().toLowerCase())) out.push({ name: String(c.name), color: '#8fa3b8', url: c.url }); });
    return out.filter(m => !m.hidden);
  }
  function payModal() {
    let d = q('#sh-pay'); if (d) d.remove();
    d = document.createElement('div'); d.id = 'sh-pay';
    const PM = [['Tarjeta de crédito o débito', '#55c8f5', 'Visa, Mastercard, American Express'], ['PayPal', '#0070e0', 'Con tu cuenta de PayPal'],
      ['Billeteras virtuales', '#00b1ea', 'Mercado Pago y otras billeteras'], ['Pago Fácil', '#f2c230', 'En efectivo, en cualquier sucursal'], ['Rapipago', '#e8463a', 'En efectivo, en cualquier sucursal']];
    d.innerHTML = `<div class="c"><h3>Comprar Snow Coins</h3><p class="sh-pn-big">${COIN}<b>Próximamente disponible</b></p><p>Muy pronto vas a poder comprar Snow Coins con estos métodos de pago:</p><div class="pml">${PM.map(([n, c, t]) => `<div class="pm off" style="--mc:${c}"><i></i><span>${n}<small>${t}</small></span><em>Próximamente</em></div>`).join('')}</div><p>Mientras tanto, consigue monedas gratis con la recompensa diaria y con los códigos que publicamos en el Discord.</p><button class="gold" id="sh-pay-x">Entendido</button></div>`;
    document.body.appendChild(d);
    d.onclick = e => { if (e.target === d) d.remove(); };
    q('#sh-pay-x', d).onclick = () => d.remove();
  }
  function payModalOld() {
    if (SV.on) return srvPayModal();
    const list = methods();
    if (!list.some(m => okU(m.url)) && okU(CFG.buyUrl)) { try { api('open:ext', { url: CFG.buyUrl }); } catch (e) {} return; }
    let d = q('#sh-pay'); if (d) d.remove();
    d = document.createElement('div'); d.id = 'sh-pay';
    d.innerHTML = `<div class="c"><h3>Comprar Snow Coins</h3><p>Elige tu método de pago</p><div class="pml">${list.map((m, i) => `<button class="pm ${okU(m.url) ? '' : 'off'}" data-i="${i}" style="--mc:${m.color}"><i></i><span>${E(m.name)}</span><em>${okU(m.url) ? 'Pagar ›' : 'Próximamente'}</em></button>`).join('')}</div><button class="abtn" id="sh-pay-x">Cerrar</button></div>`;
    document.body.appendChild(d);
    const close = () => d.remove();
    d.onclick = e => { if (e.target === d) close(); };
    q('#sh-pay-x', d).onclick = close;
    qa('.pm', d).forEach(b => b.onclick = () => {
      const m = list[+b.dataset.i];
      if (!okU(m.url)) { say(m.name + ' estará disponible pronto'); return; }
      try { api('open:ext', { url: m.url }); } catch (e) {} close();
    });
  }

  const today = () => { const d = new Date(); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };
  const dailyAmt = () => { const n = Math.floor(+CFG.daily); return Number.isFinite(n) && CFG.daily !== '' && CFG.daily != null && n >= 0 ? n : 10; };
  function daily() {
    const b = q('#sh-claim'), t = q('#sh-dd'); if (!b) return;
    const n = SV.on ? Math.floor((SV.cfg && SV.cfg.dailyCoins) || 0) : dailyAmt(), ready = SV.on ? (!SV.err && S.canClaim !== false && SV.ok) : S.lastClaim !== today();
    b.disabled = !ready; b.classList.toggle('dis', !ready);
    q('.sh-daily').classList.toggle('ready', ready);
    if (ready) { b.innerHTML = `${COIN}Reclamar ${n}`; t.textContent = 'Ya puedes reclamar tus Snow Coins de hoy'; }
    else {
      const d = new Date(), nx = new Date(d.getFullYear(), d.getMonth(), d.getDate() + 1), ms = SV.on ? Math.max(0, (SV.nextAt || +nx) - Date.now()) : nx - d;
      const h = Math.floor(ms / 3600000), m = Math.floor(ms % 3600000 / 60000), sc = Math.floor(ms % 60000 / 1000);
      b.textContent = SV.on && SV.err ? 'Inicia sesión' : '✓ Reclamada'; t.textContent = `Próxima en ${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(sc).padStart(2, '0')}`;
    }
    q('#sh-dd').dataset.n = n;
  }
  function claim() {
    if (SV.on) return srvDo('claim', 'POST', null, r => `+${r.gained} Snow Coins de la recompensa diaria`);
    if (S.lastClaim === today()) return;
    const n = dailyAmt(); if (n <= 0) { say('Hoy no hay recompensa'); return; }
    S.coins += n; S.lastClaim = today(); save(); render(); say(`+${n} Snow Coins de la recompensa diaria`);
  }
  setInterval(() => { if (view.classList.contains('on')) daily(); }, 1000);

  function askBuy(it, p) {
    return new Promise(done => {
      let d = q('#sh-cf'); if (d) d.remove();
      const n = v => v.toLocaleString('es');
      d = document.createElement('div'); d.id = 'sh-cf';
      d.innerHTML = `<div class="c" role="dialog" aria-modal="true" aria-label="Confirmar compra"><h3>Confirmar compra</h3>
<div class="sh-cf-it"><div class="im sh-im r-${E(it.rar)}">${slot(it)}</div>
<div class="sh-cf-n"><b>${E(it.name)}</b><small>${CATN[it.cat] || ''}<i class="r-${E(it.rar)}">${RAR[it.rar] || ''}</i></small></div></div>
<div class="sh-cf-t"><span>Precio</span><b>${COIN}${n(p)}</b><span>Tu saldo</span><b>${n(S.coins)}</b><span>Después de comprar</span><b class="aft">${n(S.coins - p)}</b></div>
<div class="sh-cf-b"><button class="abtn" data-x>Cancelar</button><button class="gold" data-ok>${COIN}Comprar</button></div></div>`;
      document.body.appendChild(d);
      requestAnimationFrame(() => d.classList.add('on'));
      const end = ok => { document.removeEventListener('keydown', key, true); d.classList.remove('on'); setTimeout(() => d.remove(), 160); done(ok); };
      const key = e => { if (e.key === 'Escape') { e.preventDefault(); end(false); } else if (e.key === 'Enter') { e.preventDefault(); end(!e.target.closest || !e.target.closest('[data-x]')); } };
      document.addEventListener('keydown', key, true);
      d.onclick = e => { if (e.target === d) end(false); };
      q('[data-x]', d).onclick = () => end(false);
      q('[data-ok]', d).onclick = () => end(true);
      q('[data-ok]', d).focus();
    });
  }
  async function buy(id) {
    const it = window.SnowCosm && SnowCosm.find(id); if (!it || owned(id)) return;
    const p = price(it);
    if (S.coins < p) { say('No tienes suficientes Snow Coins'); return; }
    if (!(await askBuy(it, p))) return;
    if (SV.on) return srvDo('buy', 'POST', { id }, () => `¡${it.name} comprado!`);
    if (owned(id) || S.coins < p) return;
    S.coins -= p; S.owned.push(id); save(); render(); say(`¡${it.name} comprado!`);
  }
  function equip(id) {
    const it = SnowCosm.find(id); if (!it) return;
    SnowCosm.state.equipped[it.cat] = id; SnowCosm.persist(); say(it.name + ' equipado'); window.go('cosmetics');
  }
  function redeem() {
    const inp = q('#sh-code'), code = inp.value.trim().toUpperCase(); if (!code) return;
    if (SV.on) { inp.value = ''; return srvDo('redeem', 'POST', { code }, r => `+${r.gained} Snow Coins`); }
    const list = Array.isArray(CFG.codes) ? CFG.codes : [];
    const hit = list.find(c => String(c.code || '').trim().toUpperCase() === code);
    if (!hit || !(+hit.coins > 0)) { say('Código no válido'); return; }
    if (S.redeemed.includes(code)) { say('Ya canjeaste este código'); return; }
    const n = Math.floor(+hit.coins);
    S.coins += n; S.redeemed.push(code); save(); inp.value = ''; render(); say(`+${n} Snow Coins`);
  }

  const apply = r => { S.coins = r.coins; S.owned = r.owned || []; S.canClaim = r.canClaim; SV.nextAt = r.nextClaimAt || 0; SV.ok = true; SV.err = ''; save(); };
  const errMsg = e => { const m = (e && e.message) || 'Error'; return /sesión|Microsoft/i.test(m) ? 'Inicia sesión con tu cuenta de Microsoft (arriba a la derecha) para usar la tienda.' : m; };
  async function refresh() {
    if (!SV.on) return;
    try { apply(await api('shop:call', { route: 'me' })); } catch (e) { SV.err = errMsg(e); }
    if (view.classList.contains('on')) render();
  }
  async function srvDo(route, method, body, okMsg) {
    try { const r = await api('shop:call', { route, method, body }); apply(r); say(okMsg(r)); } catch (e) { say(errMsg(e)); SV.err = /sesión/i.test(e.message || '') ? errMsg(e) : SV.err; }
    render();
  }
  function srvPayModal() {
    const pk = (SV.cfg && SV.cfg.packages) || [], cur = (SV.cfg && SV.cfg.currency) || 'USD';
    let d = q('#sh-pay'); if (d) d.remove();
    d = document.createElement('div'); d.id = 'sh-pay';
    d.innerHTML = `<div class="c"><h3>Comprar Snow Coins</h3><p>Elige un paquete y paga con PayPal. Las monedas llegan solas a tu cuenta.</p><div class="pml">${pk.length ? pk.map(k => `<button class="pm" data-k="${E(k.id)}" style="--mc:#0070e0"><i></i><span>${COIN} ${Number(k.coins).toLocaleString('es')} Snow Coins</span><em>$${E(k.price)} ${E(cur)}</em></button>`).join('') : '<p>Aún no hay paquetes disponibles.</p>'}</div><p class="sh-pn" id="sh-pn"></p><button class="abtn" id="sh-pay-x">Cerrar</button></div>`;
    document.body.appendChild(d);
    const close = () => d.remove(), pn = q('#sh-pn', d);
    d.onclick = e => { if (e.target === d) close(); };
    q('#sh-pay-x', d).onclick = close;
    qa('.pm', d).forEach(b => b.onclick = async () => {
      qa('.pm', d).forEach(x => x.disabled = true); pn.textContent = 'Creando pedido de PayPal…';
      try {
        const o = await api('shop:call', { route: 'order', method: 'POST', body: { pkg: b.dataset.k } });
        await api('open:ext', { url: o.url });
        pn.textContent = 'Completa el pago en tu navegador. Esta ventana se actualizará sola cuando llegue.';
        const before = S.coins; let tries = 0;
        const t = setInterval(async () => {
          if (!document.body.contains(d) || ++tries > 90) { clearInterval(t); return; }
          await refresh();
          if (S.coins > before) { clearInterval(t); say(`+${S.coins - before} Snow Coins. ¡Gracias por tu compra!`); close(); }
        }, 4000);
      } catch (e) { pn.textContent = errMsg(e); qa('.pm', d).forEach(x => x.disabled = false); }
    });
  }
  (async function boot() {
    try {
      const base = await api('shop:info');
      if (base) { SV.cfg = await api('shop:call', { route: 'shop' }); SV.on = true; SV.ok = false; }
    } catch (e) { SV.on = false; SV.cfg = null; }
    SV.ready = true;
    if (SV.on) { SV.err = 'Inicia sesión con tu cuenta de Microsoft (arriba a la derecha) para usar la tienda.'; refresh(); setInterval(() => { if (view.classList.contains('on')) refresh(); }, 60000); }
    if (view.classList.contains('on')) render();
  })();

  window.SnowShop = { owned, price, coins: () => S.coins };
  async function applyGrants() {
    if (SV.on) return;
    const gr = Array.isArray(CFG.grants) ? CFG.grants : [];
    if (!gr.length) return;
    let name = '';
    try { const a = await api('acc:list'); const c = ((a && a.list) || []).find(x => x.uuid === a.cur); name = c ? String(c.name) : ''; } catch (e) {}
    if (!name) return;
    if (!Array.isArray(S.grants)) S.grants = [];
    let n = 0;
    for (const g of gr) {
      const c = Math.floor(+g.coins);
      if (g && g.id && c > 0 && String(g.name || '').toLowerCase() === name.toLowerCase() && !S.grants.includes(g.id)) { S.grants.push(g.id); S.coins += c; n += c; }
    }
    if (n) { save(); if (view.classList.contains('on')) render(); say(`¡Recibiste ${n.toLocaleString('es')} Snow Coins de regalo!`); }
  }
  window.addEventListener('snow-remote', e => { CFG = (e.detail && e.detail.shop) || {}; if (view.classList.contains('on')) render(); applyGrants(); });
  setTimeout(applyGrants, 2500); setInterval(applyGrants, 30000);

  try { CR.shop = ['Tienda', 'Compra cosméticos con Snow Coins']; } catch (e) {}
  const prevGo = window.go;
  if (typeof prevGo === 'function') {
    window.go = function (v) { prevGo(v); if (v === 'shop') { render(); start(); refresh(); } };
    try { go = window.go; } catch (e) {}
  }
  qa('.tabs button[data-v="shop"]').forEach(b => { b.title = 'Tienda'; b.onclick = () => window.go('shop'); });
  shell();
})();
