(function () {
  const B = window.bolt; if (!B) return;
  const $ = (s, r) => (r || document).querySelector(s), $$ = (s, r) => [...(r || document).querySelectorAll(s)];
  const E = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const VARS = [['--bg', 'Fondo principal'], ['--s1', 'Superficie 1'], ['--s2', 'Superficie 2'], ['--s3', 'Superficie 3'], ['--line', 'Bordes'], ['--line2', 'Bordes 2'], ['--tx', 'Texto'], ['--mut', 'Texto secundario'], ['--dim', 'Texto tenue'], ['--ac', 'Color de acento'], ['--ac2', 'Acento 2'], ['--gold', 'Botones principales'], ['--ok', 'Correcto'], ['--bad', 'Error']];

  let admOpen = false, draft = {}, tab = 'colores', saved = {};
  const ORIG = new WeakMap(), LAST = new WeakMap();
  let TEXTS = {}, obs = null, tmr = null, cur = {};
  const walk = fn => {
    const w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, { acceptNode: n => { const p = n.parentElement; if (!p || /^(SCRIPT|STYLE|TEXTAREA|INPUT|OPTION)$/.test(p.tagName) || p.closest('#adm,#admpw,#rbanner,#rupd')) return NodeFilter.FILTER_REJECT; return n.nodeValue.trim() ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_SKIP; } });
    let n; while ((n = w.nextNode())) fn(n);
  };
  function applyTexts() {
    if (obs) obs.disconnect();
    walk(n => {
      if (!ORIG.has(n) || (LAST.has(n) && n.nodeValue !== LAST.get(n))) ORIG.set(n, n.nodeValue);
      const o = ORIG.get(n), k = o.trim(), v = TEXTS[k], want = (v != null && v !== '') ? o.replace(k, v) : o;
      if (n.nodeValue !== want) n.nodeValue = want;
      LAST.set(n, n.nodeValue);
    });
    watch();
  }
  function watch() { if (!obs) obs = new MutationObserver(() => { clearTimeout(tmr); tmr = setTimeout(applyTexts, 150); }); obs.observe(document.body, { childList: true, subtree: true, characterData: true }); }
  const okUrl = u => /^https:\/\//i.test(u || '');

  const SHIELD = '<svg viewBox="0 0 24 24"><path d="M12 2.5 4.5 5.500v5.500c0 5 3.200 8.600 7.500 10.500 4.300-1.900 7.500-5.500 7.500-10.500V5.500z" fill="currentColor"/><circle cx="12" cy="10" r="2.600" fill="#0008"/><path d="M7.600 16.200c.8-2.200 2.600-3.200 4.400-3.200s3.600 1 4.400 3.200c-1.200 1.200-2.700 2.200-4.400 2.900-1.700-.7-3.200-1.700-4.400-2.900z" fill="#0008"/></svg>';
  const DEF_RANKS = [
    { id: 'owner', name: 'Owner', color: '#ff3b3b', desc: 'Fundadores y dueños de Snow Client.', banner: '', icon: 'ranks/owner.png', members: [] },
    { id: 'developer', name: 'Developer', color: '#ffc61a', desc: 'Desarrollan y mantienen el cliente.', banner: '', icon: 'ranks/developer.png', members: [] },
    { id: 'manager', name: 'Manager', color: '#ff8a2a', desc: 'Gestionan el equipo y la comunidad.', banner: '', icon: 'ranks/manager.png', members: [] },
    { id: 'staff', name: 'Staff', color: '#3d9bff', desc: 'Moderación y soporte a los jugadores.', banner: '', icon: 'ranks/staff.png', members: [] },
    { id: 'disenador', name: 'Diseñador', color: '#1fc9a0', desc: 'Crean el diseño y el contenido visual.', banner: '', icon: 'ranks/disenador.png', members: [] },
    { id: 'partner', name: 'Partner', color: '#ff3d7a', desc: 'Creadores y socios oficiales de Snow Client.', banner: '', icon: 'ranks/partner.png', members: [] }
  ];
  const okColor = c => /^#[0-9a-f]{3,8}$/i.test(c || '');
  const ranksOf = c => (c && c.staff && Array.isArray(c.staff.ranks)) ? c.staff.ranks : DEF_RANKS;
  const imgOk = u => (okUrl(u) || /^ranks\/[\w-]+\.png$/.test(u || '')) ? String(u).replace(/"/g, '%22') : '';
  const RK = [
    ['Staff', [['owner', 'Dueño', '#ff3b3b'], ['manager', 'Manager', '#d11a1a'], ['admin', 'Admin', '#f23a3a'], ['srmod', 'Sr Mod', '#3f86c4'], ['mod', 'Moderador', '#3a9ae0'], ['srstaff', 'Sr. Staff', '#1f8c4f'], ['staff', 'Staff', '#2fce72']]],
    ['Medias', [['partner', 'Partner', '#c800ff'], ['famoso', 'Famoso', '#ffe500'], ['mediaplus', 'Media+', '#9fffff'], ['media', 'Media', '#0fa886']]],
    ['Compradores', [['snowplus', 'Snow+', '#ff9a1e'], ['comprador', 'Comprador', '#ff5fa2']]]
  ];
  const cleanName = n => String(n || '').replace(/[^\w]/g, '').slice(0, 16);
  function initStaffDom() {
    const tabs = $('.tabs'); if (!tabs || $('#v-staff')) return;
    const b = document.createElement('button'); b.dataset.v = 'staff'; b.title = 'Staff';
    b.innerHTML = '<svg viewBox="0 0 24 24"><path d="M12 3 5 6v5c0 4.500 3 8 7 10 4-2 7-5.500 7-10V6z"/><path d="m9 12 2 2 4-4"/></svg><span>Staff</span>';
    b.onclick = () => { try { CR.staff = ['Staff', 'El equipo y la comunidad de Snow Client']; } catch (e) {} window.go('staff'); };
    tabs.appendChild(b);
    try { CR.staff = ['Staff', 'El equipo y la comunidad de Snow Client']; } catch (e) {}
    const v = document.createElement('section'); v.className = 'view'; v.id = 'v-staff';
    v.innerHTML = '<div class="panel"><h2 class="t"><span class="hd">Staff</span></h2><div id="stf"></div></div>';
    const ev = $('#v-events'); (ev && ev.parentNode ? ev.parentNode : $('#cols')).appendChild(v);
  }
  function renderStaff(c) {
    const box = $('#stf'); if (!box) return;
    const data = (c && c.ranks && typeof c.ranks === 'object') ? c.ranks : {};
    box.innerHTML = RK.map(([cat, list]) => `<h3 class="stcat">${E(cat)}</h3>` + list.map(([id, name, col]) => {
      const mem = (Array.isArray(data[id]) ? data[id] : []).map(cleanName).filter(Boolean);
      const body = mem.map(n => `<div class="stm"><img src="https://mc-heads.net/avatar/${E(n)}/96" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.style.visibility='hidden'"><div><b>${E(n)}</b></div></div>`).join('') || '<div class="stempty">Todavía no hay nadie en este rango.</div>';
      return `<div class="str" style="--rc:${col}"><div class="stb"><div class="stbo"></div><div class="sth"><span class="sti"><img src="ranks/rank_${id}.png" alt=""></span><div><h3>${E(name)}</h3></div><em>${mem.length}</em></div></div><div class="stg">${body}</div></div>`;
    }).join('')).join('');
    applyTexts();
  }
  initStaffDom(); renderStaff(null);
  function applyConfig(c) {
    try { window.dispatchEvent(new CustomEvent('snow-remote', { detail: c })); } catch (e) {}
    cur = c = c || {};
    let st = $('#rcss'); if (!st) { st = document.createElement('style'); st.id = 'rcss'; document.head.appendChild(st); }
    const vars = Object.entries(c.vars || {}).filter(([k, v]) => /^--[\w-]+$/.test(k) && !/[;{}<>]/.test(v)).map(([k, v]) => `${k}:${v}`).join(';');
    let css = vars ? `:root{${vars}}` : '';
    if (okUrl(c.hero)) css += `.hero #hbg{background-image:url("${c.hero.replace(/"/g, '%22')}")!important;opacity:1!important}`;
    if (c.css) css += '\n' + String(c.css).replace(/<\/?style/gi, '');
    st.textContent = css;
    if (c.title) document.title = c.title;
    renderStaff(c);
    TEXTS = c.texts || {}; applyTexts();
    banner(c.banner);
  }
  function banner(b) {
    let el = $('#rbanner');
    const dismissed = b && localStorage.getItem('rb-' + b.id) === '1';
    if (!b || !b.text || dismissed) { if (el) el.remove(); return; }
    if (!el) { el = document.createElement('div'); el.id = 'rbanner'; document.body.appendChild(el); }
    el.className = b.level || ''; el.innerHTML = `<span>${E(b.text)}</span><button aria-label="Cerrar">×</button>`;
    $('button', el).onclick = () => { try { localStorage.setItem('rb-' + b.id, '1'); } catch (e) {} el.remove(); };
  }
  const newer = (a, b) => { const x = String(a).split('.').map(Number), y = String(b).split('.').map(Number); for (let i = 0; i < 3; i++) { if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0); } return false; };
  async function checkUpdate(c) {
    const u = c && c.update; if (!u || !u.version || $('#rupd')) return;
    let me = '0.0.0'; try { me = await B.call('app:version'); } catch (e) {}
    if (!newer(u.version, me)) return;
    const d = document.createElement('div'); d.id = 'rupd';
    d.innerHTML = `<div class="c"><div class="ru-hero"><span class="ru-glow"></span><img src="img/496abdf7b4.png" alt=""><span class="tag"><i></i>NUEVA VERSIÓN</span></div>
<div class="ru-body"><h3>Snow Client ${E(u.version)}</h3><div class="ru-ver"><span>${E(me)}</span><svg viewBox="0 0 24 24"><path d="M5 12h14M13 6l6 6-6 6"/></svg><b>${E(u.version)}</b></div>
<div class="ru-notes"><small>Novedades</small><p>${E(u.notes || 'Hay una nueva versión de Snow Client. Actualiza para seguir jugando.')}</p></div>
<div class="bar" hidden><i></i></div><p class="st" hidden></p>
<button class="ru-go" id="ru-go"><svg viewBox="0 0 24 24"><path d="M12 4v11M7 10l5 5 5-5M5 20h14"/></svg><span>Actualizar ahora</span></button>
<p class="ru-foot">Se instala sola y Snow Client se reinicia. Tus cuentas, instancias y ajustes se conservan.</p></div></div>`;
    document.body.appendChild(d);
    const go = $('#ru-go', d), bar = $('.bar', d), fill = $('.bar i', d), st = $('.st', d);
    const goTxt = t => { $('span', go).textContent = t; };
    const mb = n => (n / 1048576).toFixed(1) + ' MB';
    B.on('update:progress', ({ got, total }) => {
      const p = total ? Math.min(100, got / total * 100) : 0;
      fill.style.width = p + '%'; st.textContent = total ? `Descargando… ${p.toFixed(0)}% (${mb(got)} / ${mb(total)})` : `Descargando… ${mb(got)}`;
    });
    go.onclick = async () => {
      if (!okUrl(u.url)) { st.hidden = false; st.textContent = 'La actualización aún no tiene enlace de descarga. Inténtalo en unos minutos.'; return; }
      go.disabled = true; goTxt('Descargando…'); bar.hidden = false; st.hidden = false; st.classList.remove('err'); fill.style.width = '0%'; st.textContent = 'Descargando…';
      try {
        const file = await B.call('update:download', { url: u.url });
        goTxt('Instalando…'); st.textContent = 'Descarga lista. Se abrirá el instalador y Snow Client se reiniciará.';
        await B.call('update:install', { file });
      } catch (e) {
        st.classList.add('err'); st.textContent = (e && e.message) || 'Error al descargar'; go.disabled = false; goTxt('Reintentar'); bar.hidden = true;
      }
    };
  }
  let lastRev = 0;
  async function sync() {
    if (admOpen) return;
    try { const c = await B.call('remote:get'); if (c && c.rev !== lastRev) { lastRev = c.rev; try { localStorage.setItem('remoteCfg', JSON.stringify(c)); } catch (e) {} applyConfig(c); } if (c) checkUpdate(c); } catch (e) {}
  }
  try { const c = JSON.parse(localStorage.getItem('remoteCfg')); if (c) { lastRev = c.rev; applyConfig(c); } } catch (e) {}
  sync(); setInterval(sync, 5 * 60 * 1000);
  window.addEventListener('focus', () => sync());

    const toHex = v => { const c = document.createElement('canvas').getContext('2d'); c.fillStyle = '#000'; c.fillStyle = v; const x = c.fillStyle; return /^#[0-9a-f]{6}$/i.test(x) ? x : '#000000'; };
  const baseVars = (() => { const o = {}; return () => { if (!Object.keys(o).length) { const cs = getComputedStyle(document.documentElement); VARS.forEach(([k]) => o[k] = cs.getPropertyValue(k).trim()); } return o; }; })();

  document.addEventListener('keydown', e => {
    if (e.altKey && (e.code === 'Digit9' || e.code === 'Numpad9' || e.key === '9')) { e.preventDefault(); if (admOpen) return; askPw(); }
  }, true);

  function askPw() {
    if ($('#admpw')) return;
    const d = document.createElement('div'); d.id = 'admpw'; d.className = 'on';
    d.innerHTML = '<form><h3>Panel de administración</h3><input type="password" id="apw" placeholder="Contraseña" autocomplete="off"><div class="err" id="aerr"></div><div class="row"><button type="button" class="abtn" id="acn">Cancelar</button><button class="abtn pri" id="aok">Entrar</button></div></form>';
    document.body.appendChild(d); $('#apw').focus();
    $('#acn').onclick = () => d.remove();
    d.onkeydown = e => { if (e.key === 'Escape') d.remove(); };
    $('form', d).onsubmit = async ev => {
      ev.preventDefault(); $('#aok').disabled = true; $('#aerr').textContent = '';
      try { await B.call('admin:auth', { password: $('#apw').value }); d.remove(); openPanel(); }
      catch (e) { $('#aerr').textContent = e.message; $('#aok').disabled = false; $('#apw').select(); }
    };
  }

  async function openPanel() {
    admOpen = true;
    try { saved = (await B.call('admin:load')) || {}; } catch (e) { saved = {}; }
    draft = JSON.parse(JSON.stringify(saved)); draft.vars = draft.vars || {}; draft.texts = draft.texts || {};
    let el = $('#adm'); if (!el) { el = document.createElement('div'); el.id = 'adm'; document.body.appendChild(el); }
    el.classList.add('on'); render();
  }
  function close() { admOpen = false; const el = $('#adm'); if (el) el.classList.remove('on'); applyConfig(saved); }
  const live = () => applyConfig(draft);

  function render() {
    const el = $('#adm');
    const T = [['colores', 'Colores'], ['textos', 'Textos'], ['anuncio', 'Anuncio'], ['avanzado', 'Avanzado'], ['rangos', 'Rangos'], ['shop', 'Tienda'], ['update', 'Actualización'], ['publicar', 'Publicar']];
    el.innerHTML = `<div class="box"><header><h2>PANEL DE ADMINISTRACIÓN</h2><button class="abtn" id="a-x">Cerrar</button></header><div class="tabs2">${T.map(([k, n]) => `<button data-t="${k}" class="${tab === k ? 'on' : ''}">${n}</button>`).join('')}</div><div class="body" id="a-b"></div><div class="foot"><span>Los cambios se ven en vivo aquí. Solo llegan a los demás al pulsar «Publicar a todos».</span><button class="abtn bad" id="a-r">Restablecer diseño</button><button class="abtn pri" id="a-p">Publicar a todos</button></div></div>`;
    $('#a-x').onclick = close;
    $$('.tabs2 button', el).forEach(b => b.onclick = () => { tab = b.dataset.t; render(); });
    $('#a-r').onclick = () => { if (confirm('¿Quitar todos los cambios de diseño y textos?')) { draft = { vars: {}, texts: {}, update: draft.update, staff: draft.staff, ranks: draft.ranks, shop: draft.shop, banner: draft.banner }; live(); render(); } };
    $('#a-p').onclick = () => { tab = 'publicar'; render(); };
    ({ colores, textos, anuncio, avanzado, rangos: rangosTab, shop: shopTab, update: updateTab, publicar })[tab]($('#a-b'));
  }

  function colores(b) {
    const base = baseVars();
    b.innerHTML = '<div class="hint">Cambia los colores de todo el cliente. Se aplican al instante como vista previa.</div><div class="grid">' + VARS.map(([k, n]) => { const v = draft.vars[k] || base[k]; return `<div class="crow"><b>${n}<br><small style="color:#777;font-weight:500">${k}</small></b><input type="color" data-k="${k}" value="${toHex(v)}"><input type="text" data-kt="${k}" value="${E(v)}"></div>`; }).join('') + '</div>';
    const set = (k, v) => { if (v === base[k] || !v) delete draft.vars[k]; else draft.vars[k] = v; live(); };
    $$('input[type=color]', b).forEach(i => i.oninput = () => { set(i.dataset.k, i.value); $(`[data-kt="${i.dataset.k}"]`, b).value = i.value; });
    $$('input[data-kt]', b).forEach(i => i.onchange = () => { set(i.dataset.kt, i.value.trim()); const c = $(`[data-k="${i.dataset.kt}"]`, b); c.value = toHex(i.value); });
  }

function staffTab(b) {
    if (!draft.staff || !Array.isArray(draft.staff.ranks)) draft.staff = { ranks: JSON.parse(JSON.stringify(DEF_RANKS)) };
    const R = draft.staff.ranks;
    b.innerHTML = '<div class="hint">Edita los rangos del apartado Staff que ven todos los usuarios: nombre, color, descripción, banner (URL https de una imagen ancha), icono (URL https, opcional) y miembros. Las imágenes tienen que estar alojadas en internet (por ejemplo en tu repositorio de GitHub, Imgur o Discord).</div>' +
      R.map((r, i) => `<details class="srk" data-i="${i}"${i === (window.__sOpen || 0) ? ' open' : ''}><summary><span style="color:${okColor(r.color) ? r.color : '#fff'}">●</span> <b>${E(r.name)}</b> <small>(${(r.members || []).length})</small></summary>
        <div class="srb"><div class="trow"><div><label>Nombre</label><input type="text" data-f="name" value="${E(r.name)}"></div><div><label>Color</label><input type="color" data-f="color" value="${toHex(r.color)}" style="width:100%;height:36px"></div></div>
        <div><label>Descripción</label><textarea data-f="desc" style="min-height:64px;font-family:inherit">${E(r.desc || '')}</textarea></div>
        <div class="trow"><div><label>Banner (URL https)</label><input type="text" data-f="banner" value="${E(r.banner || '')}" placeholder="https://…/banner.png"></div><div><label>Icono del rango (URL https)</label><input type="text" data-f="icon" value="${E(r.icon || '')}" placeholder="vacío = escudo con el color"></div></div>
        <label>Miembros</label><div class="mlist">${(r.members || []).map((m, j) => `<div class="mrow" data-j="${j}"><input type="text" data-m="name" value="${E(m.name || '')}" placeholder="Usuario de Minecraft"><input type="text" data-m="note" value="${E(m.note || '')}" placeholder="Descripción / cargo"><input type="text" data-m="image" value="${E(m.image || '')}" placeholder="Imagen (opcional)"><button class="abtn bad" data-a="dm">✕</button></div>`).join('')}</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap"><button class="abtn" data-a="am">+ Añadir miembro</button><button class="abtn" data-a="up">↑ Subir rango</button><button class="abtn" data-a="dn">↓ Bajar rango</button><button class="abtn bad" data-a="dr">Eliminar rango</button></div></div></details>`).join('') +
      '<div style="display:flex;gap:8px"><button class="abtn pri" id="s-add">+ Nuevo rango</button><button class="abtn bad" id="s-rst">Restaurar rangos originales</button></div>';
    $$('.srk', b).forEach(d => {
      const i = +d.dataset.i, r = R[i];
      d.addEventListener('toggle', () => { if (d.open) window.__sOpen = i; });
      $$('[data-f]', d).forEach(inp => inp.oninput = () => { r[inp.dataset.f] = inp.value; live(); if (inp.dataset.f === 'name' || inp.dataset.f === 'color') { const sm = $('summary', d); sm.innerHTML = `<span style="color:${okColor(r.color) ? r.color : '#fff'}">●</span> <b>${E(r.name)}</b> <small>(${(r.members || []).length})</small>`; } });
      $$('.mrow', d).forEach(row => { const j = +row.dataset.j; $$('[data-m]', row).forEach(inp => inp.oninput = () => { r.members[j][inp.dataset.m] = inp.value; live(); }); $('[data-a=dm]', row).onclick = () => { r.members.splice(j, 1); window.__sOpen = i; live(); render(); }; });
      $$('[data-a]', d).forEach(btn => { const a = btn.dataset.a; if (a === 'dm') return; btn.onclick = () => {
        window.__sOpen = i;
        if (a === 'am') { (r.members = r.members || []).push({ name: '', note: '', image: '' }); }
        else if (a === 'up' && i > 0) { R.splice(i - 1, 0, R.splice(i, 1)[0]); window.__sOpen = i - 1; }
        else if (a === 'dn' && i < R.length - 1) { R.splice(i + 1, 0, R.splice(i, 1)[0]); window.__sOpen = i + 1; }
        else if (a === 'dr') { if (!confirm('¿Eliminar el rango ' + r.name + '?')) return; R.splice(i, 1); window.__sOpen = 0; }
        live(); render(); }; });
    });
    $('#s-add', b).onclick = () => { R.push({ id: 'r' + Date.now(), name: 'Nuevo rango', color: '#9b7bff', desc: '', banner: '', icon: '', members: [] }); window.__sOpen = R.length - 1; live(); render(); };
    $('#s-rst', b).onclick = () => { if (confirm('¿Volver a los 6 rangos originales (se pierden los miembros)?')) { delete draft.staff; live(); render(); } };
  }

  function rangosTab(b) {
    const ranks = draft.ranks = (draft.ranks && typeof draft.ranks === 'object') ? draft.ranks : {};
    const all = RK.flatMap(([, l]) => l);
    all.forEach(([id]) => { if (!Array.isArray(ranks[id])) ranks[id] = []; });
    const draw = () => {
      const dup = new Map(); all.forEach(([id]) => ranks[id].forEach(n => { const k = n.toLowerCase(); dup.set(k, (dup.get(k) || 0) + 1); }));
      b.innerHTML = '<div class="hint">Escribe el <b>nombre de Minecraft</b> de cada persona en su rango. Quien lleve un rango verá su logo delante del nombre en el <b>nametag</b> y en el <b>tab</b>, en cualquier servidor, para todos los que usen Snow Client (el mod de cosméticos). Si alguien está en dos rangos, vale el de más arriba. Tras añadir nombres pulsa <b>Publicar</b>; los clientes lo reciben en unos minutos.</div>' +
        RK.map(([cat, list]) => `<div class="rkc"><label>${E(cat)}</label>` + list.map(([id, name, col]) => `<div class="rkr" style="--rc:${col}"><div class="rkh"><img src="ranks/rank_${id}.png" alt=""><b>${E(name)}</b><small>(${ranks[id].length})</small></div><div class="rkm">${ranks[id].map((n, j) => `<span class="chip${dup.get(n.toLowerCase()) > 1 ? ' dup' : ''}">${E(n)}<button data-d="${id}:${j}" title="Quitar">×</button></span>`).join('')}</div><div class="rka"><input type="text" maxlength="16" placeholder="Usuario de Minecraft" data-i="${id}"><button class="abtn" data-a="${id}">+ Añadir</button></div></div>`).join('') + '</div>').join('');
      const add = id => { const inp = $(`[data-i="${id}"]`, b), n = cleanName(inp.value); if (!n) return; if (!ranks[id].some(x => x.toLowerCase() === n.toLowerCase())) ranks[id].push(n); live(); draw(); };
      $$('[data-a]', b).forEach(btn => btn.onclick = () => add(btn.dataset.a));
      $$('[data-i]', b).forEach(inp => inp.onkeydown = e => { if (e.key === 'Enter') { e.preventDefault(); add(inp.dataset.i); } });
      $$('[data-d]', b).forEach(btn => btn.onclick = () => { const [id, j] = btn.dataset.d.split(':'); ranks[id].splice(+j, 1); live(); draw(); });
    };
    draw();
  }

  function textos(b) {
    const seen = new Map();
    walk(n => { const o = (ORIG.get(n) || n.nodeValue).trim(); if (o.length >= 2 && o.length <= 200 && !/^[\d\s.,:%/-]+$/.test(o) && !seen.has(o)) seen.set(o, 1); });
    const all = [...seen.keys()];
    b.innerHTML = '<div class="hint">Aquí salen todos los textos que ahora mismo se ven en el cliente (cambia de pestaña en el launcher y vuelve a abrir el panel para ver los de otras secciones). Escribe el texto nuevo y se aplica en todas las apariciones. Para descripciones y títulos, edítalos aquí.</div><input type="text" id="t-q" placeholder="Buscar texto…"><div id="t-l" style="display:flex;flex-direction:column;gap:8px"></div>';
    const draw = () => {
      const q = $('#t-q', b).value.toLowerCase();
      $('#t-l', b).innerHTML = all.filter(o => !q || o.toLowerCase().includes(q) || (draft.texts[o] || '').toLowerCase().includes(q)).slice(0, 150).map((o, i) => `<div class="trow"><span title="${E(o)}">${E(o)}</span><input type="text" data-o="${E(o)}" value="${E(draft.texts[o] || o)}"></div>`).join('') || '<div class="hint">Sin resultados.</div>';
      $$('#t-l input', b).forEach(i => i.oninput = () => { const o = i.dataset.o; if (i.value === o || !i.value) delete draft.texts[o]; else draft.texts[o] = i.value; live(); });
    };
    $('#t-q', b).oninput = draw; draw();
  }

  function anuncio(b) {
    const x = draft.banner || {};
    b.innerHTML = `<div class="hint">Barra de aviso visible arriba en todos los clientes (cada usuario puede cerrarla).</div><div><label>Mensaje (vacío = sin anuncio)</label><input type="text" id="b-t" value="${E(x.text || '')}"></div><div><label>Tipo</label><select id="b-l"><option value="">Normal</option><option value="warn">Aviso</option><option value="bad">Importante</option></select></div>`;
    $('#b-l', b).value = x.level || '';
    const up = () => { const t = $('#b-t', b).value.trim(); if (!t) delete draft.banner; else draft.banner = { text: t, level: $('#b-l', b).value, id: (draft.banner && draft.banner.text === t ? draft.banner.id : Date.now()) }; live(); };
    $('#b-t', b).oninput = up; $('#b-l', b).onchange = up;
  }

  function avanzado(b) {
    b.innerHTML = `<div><label>Título de la ventana</label><input type="text" id="v-t" value="${E(draft.title || '')}" placeholder="Snow Client"></div><div><label>Imagen de fondo del inicio (URL https)</label><input type="text" id="v-h" value="${E(draft.hero || '')}" placeholder="https://…/fondo.jpg"></div><div><label>CSS personalizado (cambia cualquier detalle visual)</label><textarea id="v-c" spellcheck="false">${E(draft.css || '')}</textarea></div>`;
    const up = () => { draft.title = $('#v-t', b).value.trim(); draft.hero = $('#v-h', b).value.trim(); draft.css = $('#v-c', b).value; live(); };
    ['#v-t', '#v-h', '#v-c'].forEach(s => $(s, b).oninput = up);
  }

  function shopTab(b) {
    const sh = draft.shop = draft.shop || {}; sh.prices = sh.prices || {}; sh.codes = Array.isArray(sh.codes) ? sh.codes : [];
    sh.payments = Array.isArray(sh.payments) ? sh.payments : [];
    sh.grants = Array.isArray(sh.grants) ? sh.grants : [];
    const PAYN = ['PayPal', 'Tarjeta de crédito / débito', 'Mercado Pago', 'OXXO', 'Transferencia bancaria', 'Criptomonedas'], payOf = n => sh.payments.find(x => x.name === n) || {};
    const cat = (window.SnowCosm && SnowCosm.catalog()) || [];
    const draw = () => {
      b.innerHTML = `<div class="hint">Si el launcher usa el servidor de Snow Coins (<b>shopApi</b> en app-config.json), los paquetes, precios, códigos y la recompensa diaria se editan en <b>shop-config.json</b> del servidor y esta pestaña no aplica. Tienda de Snow Coins (modo local). Los jugadores canjean <b>códigos</b> para recibir monedas y con ellas compran cosméticos. Cada código se puede canjear una vez por jugador. Precio vacío = precio por defecto; 0 = gratis.</div>
<div><label>Métodos de pago (al pulsar «Comprar Snow Coins»; PayPal siempre sale primero). Pon el enlace https de pago de cada uno; sin enlace sale «Próximamente».</label>${PAYN.map((n, i) => { const m = payOf(n); return `<div class="crow"><b>${E(n)}</b><input type="text" data-pm="${i}" value="${E(m.url || '')}" placeholder="https://…"></div>`; }).join('')}</div>
<div><label>Recompensa diaria (Snow Coins por día, 10 por defecto)</label><input type="number" min="0" id="s-d" value="${E(sh.daily == null ? '' : sh.daily)}" placeholder="10"></div>
<div><label>Precios (Snow Coins)</label>${cat.filter(i => i.rar !== 'custom').map(i => `<div class="crow"><b>${E(i.name)}</b><input type="number" min="0" data-p="${E(i.id)}" value="${E(sh.prices[i.id] == null ? '' : sh.prices[i.id])}" placeholder="por defecto"></div>`).join('')}</div>
<div><label>Códigos de Snow Coins</label>${sh.codes.map((c, n) => `<div class="crow"><input type="text" data-cn="${n}" value="${E(c.code)}" placeholder="CÓDIGO"><input type="number" min="1" data-cc="${n}" value="${E(c.coins)}" placeholder="monedas"><button class="abtn" data-cd="${n}">×</button></div>`).join('')}<button class="abtn" id="s-add">+ Añadir código</button></div>
<div><label>Dar Snow Coins a un jugador (nombre de Minecraft). Se entregan una sola vez, la próxima vez que ese jugador abra Snow Client con esa cuenta, después de pulsar «Publicar a todos». No funciona con el servidor de la tienda en línea.</label>${sh.grants.map((g, n) => `<div class="crow"><input type="text" data-gn="${n}" value="${E(g.name)}" placeholder="Nombre de Minecraft" maxlength="16"><input type="number" min="1" data-gc="${n}" value="${E(g.coins)}" placeholder="monedas"><button class="abtn" data-gd="${n}">×</button></div>`).join('')}<button class="abtn" id="g-add">+ Dar monedas a un jugador</button></div>`;
      $$('[data-pm]', b).forEach(i => i.oninput = () => { const n = PAYN[+i.dataset.pm]; let m = sh.payments.find(x => x.name === n); if (!m) { m = { name: n }; sh.payments.push(m); } m.url = i.value.trim(); });
      $('#s-d', b).oninput = e => { if (e.target.value === '') delete sh.daily; else sh.daily = Math.max(0, Math.floor(+e.target.value)); };
      $$('[data-p]', b).forEach(i => i.oninput = () => { if (i.value === '') delete sh.prices[i.dataset.p]; else sh.prices[i.dataset.p] = Math.max(0, Math.floor(+i.value)); });
      $$('[data-cn]', b).forEach(i => i.oninput = () => { sh.codes[+i.dataset.cn].code = i.value.trim().toUpperCase(); });
      $$('[data-cc]', b).forEach(i => i.oninput = () => { sh.codes[+i.dataset.cc].coins = Math.max(0, Math.floor(+i.value)); });
      $$('[data-cd]', b).forEach(i => i.onclick = () => { sh.codes.splice(+i.dataset.cd, 1); draw(); });
      $('#s-add', b).onclick = () => { sh.codes.push({ code: '', coins: 100 }); draw(); };
      $$('[data-gn]', b).forEach(i => i.oninput = () => { sh.grants[+i.dataset.gn].name = i.value.trim().replace(/[^\w]/g, ''); });
      $$('[data-gc]', b).forEach(i => i.oninput = () => { sh.grants[+i.dataset.gc].coins = Math.max(0, Math.floor(+i.value)); });
      $$('[data-gd]', b).forEach(i => i.onclick = () => { sh.grants.splice(+i.dataset.gd, 1); draw(); });
      $('#g-add', b).onclick = () => { sh.grants.push({ id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), name: '', coins: 100 }); draw(); };
    };
    draw();
  }

  function updateTab(b) {
    const u = draft.update || {};
    b.innerHTML = `<div class="hint">Cuando publiques, los clientes con una versión menor verán la pantalla «NEW UPDATE» y no podrán jugar hasta pulsar Download, que descarga el instalador y lo abre. Sube el nuevo SnowClient-Setup.exe como Release en <b>github.com/santiivlog/snow-client-release</b> (con ese nombre de archivo) y deja el enlace de abajo: siempre apunta a la última Release.</div><div><label>Versión nueva (ej. 1.1.0)</label><input type="text" id="u-v" value="${E(u.version || '')}"></div><div><label>Enlace directo al instalador .exe (https)</label><input type="text" id="u-u" value="${E(u.url || 'https://github.com/santiivlog/snow-client-release/releases/latest/download/SnowClient-Setup.exe')}"></div><div><label>Novedades</label><textarea id="u-n">${E(u.notes || '')}</textarea></div>`;
    const up = () => { const v = $('#u-v', b).value.trim(); if (!v) delete draft.update; else draft.update = { version: v, url: $('#u-u', b).value.trim(), notes: $('#u-n', b).value }; };
    $$('input,textarea', b).forEach(i => i.oninput = up);
  }

  async function publicar(b) {
    let st = {}; try { st = await B.call('admin:status'); } catch (e) { b.innerHTML = '<div class="hint">' + E(e.message) + '</div>'; return; }
    if (st.supabase) {
      b.innerHTML = `<div class="hint">Los cambios se guardan en el servidor de Snow. Todos los launchers los leen al abrirse y cada 5 minutos, así que les llegan solos (anuncio, rangos, tienda, regalos de monedas y actualizaciones).</div>
    <div style="display:flex;gap:8px"><button class="abtn pri" id="p-go">Publicar a todos ahora</button></div><div class="hint" id="p-m"></div>`;
      const m = $('#p-m', b), say = (t, bad) => { m.style.color = bad ? '#ff7a85' : '#8fe3a1'; m.textContent = t; };
      $('#p-go', b).onclick = async () => { try { say('Publicando…'); await B.call('admin:publish', { config: draft }); saved = JSON.parse(JSON.stringify(draft)); say('¡Publicado! Los launchers lo recibirán en unos minutos.'); } catch (e) { say(e.message, true); } };
      return;
    }
    b.innerHTML = `<div class="hint">Los cambios se publican en un archivo de tu repositorio de GitHub (<b>${E(st.path)}</b>). Todos los clientes lo leen al abrirse y cada 5 minutos, así que la actualización les llega sola.</div>
    <div><label>Repositorio (usuario/repositorio)</label><input type="text" id="p-r" value="${E(st.repo)}" placeholder="jsfp09/snow-config"></div>
    <div><label>Token de GitHub ${st.hasToken ? '(ya guardado — déjalo vacío para conservarlo)' : '(necesario)'}</label><input type="password" id="p-t" placeholder="github_pat_…" autocomplete="off"></div>
    <div class="hint">Crea el token en GitHub → Settings → Developer settings → Fine-grained tokens, solo para ese repositorio, con permiso <b>Contents: Read and write</b>. Se guarda cifrado solo en este equipo y nunca viaja en el cliente de los demás.</div>
    <div class="hint">Los demás clientes leen: <b>${E(st.url || '(configura el repositorio)')}</b>. El repositorio debe ser público para que puedan leerlo.</div>
    <div style="display:flex;gap:8px"><button class="abtn" id="p-s">Guardar ajustes</button><button class="abtn pri" id="p-go">Publicar a todos ahora</button></div><div class="hint" id="p-m"></div>`;
    const msg = (t, bad) => { const m = $('#p-m', b); m.style.color = bad ? '#ff7a85' : '#8fe3a1'; m.textContent = t; };
    const save = async () => { await B.call('admin:repo', { repo: $('#p-r', b).value.trim(), branch: st.branch, path: st.path }); const t = $('#p-t', b).value.trim(); if (t) { await B.call('admin:token', { token: t }); $('#p-t', b).value = ''; } };
    $('#p-s', b).onclick = async () => { try { await save(); msg('Ajustes guardados'); } catch (e) { msg(e.message, true); } };
    $('#p-go', b).onclick = async () => { try { await save(); msg('Publicando…'); await B.call('admin:publish', { config: draft }); saved = JSON.parse(JSON.stringify(draft)); msg('¡Publicado! Los clientes lo recibirán en unos minutos.'); } catch (e) { msg(e.message, true); } };
  }
})();
