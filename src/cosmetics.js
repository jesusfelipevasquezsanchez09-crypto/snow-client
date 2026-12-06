(function () {
  const view = document.getElementById('v-cosmetics');
  if (!view) return;
  const q = (s, r) => (r || document).querySelector(s), qa = (s, r) => [...(r || document).querySelectorAll(s)];
  const E = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const lsGet = (k, d) => { try { const v = JSON.parse(localStorage.getItem(k)); return v == null ? d : v; } catch (e) { return d; } };
  const lsSet = (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {} };
  const say = m => { try { toast(m); } catch (e) {} };

  const CATS = [
    { id: 'cape', name: 'Capas' }, { id: 'wings', name: 'Alas' }, { id: 'hat', name: 'Sombreros' },
    { id: 'aura', name: 'Auras' }, { id: 'pet', name: 'Mascotas' }
  ];
  const CIC = {
    cape: '<path d="M7 3h10l2 18-7-3-7 3z"/>',
    wings: '<path d="M12 8C9 4 4 4 2 7c3 0 5 2 5 5-2 0-3 2-3 4 3 0 6-2 8-6M12 8c3-4 8-4 10-1-3 0-5 2-5 5 2 0 3 2 3 4-3 0-6-2-8-6"/>',
    hat: '<path d="M3 17h18M6 17V9a6 4 0 0 1 12 0v8M9 13h6"/>',
    aura: '<circle cx="12" cy="12" r="3"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M5.6 18.4 7 17M17 7l1.4-1.4"/>',
    pet: '<circle cx="7" cy="9" r="1.6"/><circle cx="12" cy="6.5" r="1.6"/><circle cx="17" cy="9" r="1.6"/><path d="M8 16c0-2.5 1.800-4 4-4s4 1.500 4 4-1.800 3-4 3-4-.5-4-3z"/>'
  };
  const cic = id => `<svg viewBox="0 0 24 24">${CIC[id] || ''}</svg>`;
  const RAR = { common: ['Común', '#9aa0a6'], rare: ['Raro', '#4da3ff'], epic: ['Épico', '#b074ff'], legendary: ['Legendario', '#ffb23d'], custom: ['Propia', '#58d68d'] };
  const CATALOG = [
    { id: 'cape_snow_client', cat: 'cape', name: 'Snow Client', rar: 'legendary', pat: 'img', png: 'cosmetics/capes/snow_client.png', anim: true },
    { id: 'cape_emblema_snow', cat: 'cape', name: 'Capa Emblema Snow', rar: 'legendary', pat: 'img', png: 'cosmetics/capes/snow_emblem.png', set: 'snow', anim: true, strip: 'cosmetics/capes/emblema_anim.png', fps: 12 },
    { id: 'wings_dragon_lunar', cat: 'wings', name: 'Alas de Dragón', rar: 'legendary', pat: 'wings', lib: 'dragonwings', anim: true },
    { id: 'wings_angel', cat: 'wings', name: 'Alas de Ángel', rar: 'legendary', pat: 'wings', lib: 'angelwings', anim: true },
    { id: 'wings_negras', cat: 'wings', name: 'Alas Negras', rar: 'legendary', pat: 'wings', lib: 'blackwings', anim: true },
    { id: 'wings_snow', cat: 'wings', name: 'Alas Snow', rar: 'legendary', pat: 'wings', lib: 'snowwings', anim: true, set: 'snow' },
    { id: 'hat_cinta_snow', cat: 'hat', name: 'Cinta Snow', rar: 'legendary', pat: 'wings', lib: 'bandana', anim: true, set: 'snow' },
    { id: 'pet_dragon_azul', cat: 'pet', name: 'Dragón Azul', rar: 'legendary', pat: 'dragon', lib: 'dragon', anim: true },
    { id: 'pet_pinguino', cat: 'pet', name: 'Pingüino Emperador', rar: 'legendary', pat: 'dragon', lib: 'pet_pinguino', anim: true },
    { id: 'pet_zorro', cat: 'pet', name: 'Zorro Ártico', rar: 'legendary', pat: 'dragon', lib: 'pet_zorro', anim: true },
    { id: 'pet_buho', cat: 'pet', name: 'Búho Nival', rar: 'legendary', pat: 'dragon', lib: 'pet_buho', anim: true }
  ];
  for (const t of window.SnowThemes || []) CATALOG.push(
    Object.assign({ id: 'cape_' + t.id, cat: 'cape', name: 'Capa ' + t.name, rar: 'legendary', pat: 'img', png: 'cosmetics/capes/' + t.id + '_emblem.png', set: t.id },
      t.capeAnim ? { anim: true, strip: 'cosmetics/capes/' + t.id + '_anim.png', fps: t.capeAnim } : {}),
    { id: 'wings_' + t.id, cat: 'wings', name: 'Alas ' + t.name, rar: 'legendary', pat: 'wings', lib: 'w_' + t.id, anim: true, set: t.id },
    { id: 'hat_cinta_' + t.id, cat: 'hat', name: 'Cinta ' + t.name, rar: 'legendary', pat: 'wings', lib: 'b_' + t.id, anim: true, set: t.id });
  const BYID = Object.fromEntries(CATALOG.map(i => [i.id, i]));

  const ST = Object.assign({ enabled: true, equipped: {}, custom: [], fav: [] }, lsGet('cosm', {}));
  ST.equipped = ST.equipped || {}; ST.custom = ST.custom || []; ST.fav = ST.fav || [];
  const RETIRED = { wings_noche_azul: 'wings_negras' };
  for (const k in ST.equipped) if (RETIRED[ST.equipped[k]]) ST.equipped[k] = RETIRED[ST.equipped[k]];
  ST.fav = [...new Set(ST.fav.map(id => RETIRED[id] || id))];
  let cat = 'cape', rar = 'all', text = '', onlyFav = false, bgMode = lsGet('cosm_bg', 'studio');
  const icon = () => '';
  const customItems = () => ST.custom.map(c => ({ id: c.id, cat: 'cape', name: c.name, rar: 'custom', pat: 'img', png: c.png }));
  const all = () => CATALOG.concat(customItems());
  const find = id => BYID[id] || customItems().find(i => i.id === id) || null;
  const notify = () => { try { window.dispatchEvent(new Event('snow-cosm')); } catch (e) {} };
  const PETKEY = 'snow.petpose';
  const petPoseGet = () => { try { const p = localStorage.getItem(PETKEY); return window.Dragon3D && Dragon3D.POSES.some(x => x[0] === p) ? p : 'fly'; } catch (e) { return 'fly'; } };
  let petPoseV = petPoseGet();
  const LIBS = () => ({ dragon: window.Dragon3D, wings: window.Wings3D, dragonwings: window.WingsDragon3D, angelwings: window.WingsAngel3D, blackwings: window.WingsBlack3D, snowwings: window.WingsSnow3D, bandana: window.Bandana3D, ...themeLibs(), ...petLibs() });
  function petLibs() { const o = {}; for (const [k, L] of Object.entries(window.Pet3D || {})) o['pet_' + k] = L; return o; }
  const petLib = id => { const i = find(id); return i && i.cat === 'pet' ? LIBS()[i.lib] || window.Dragon3D : null; };
  function themeLibs() {
    const o = {};
    for (const t of window.SnowThemes || []) { o['w_' + t.id] = (window.WingsTheme || {})[t.id]; o['b_' + t.id] = (window.BandanaTheme || {})[t.id]; }
    return o;
  }
  const LIBOF = k => LIBS()[k] || window.Wings3D;
  const wingLib = id => { const i = find(id); return i ? LIBS()[i.lib] || window.Wings3D : null; };
  const CAPE_GAP = 1.1;
  const hatLib = id => { const i = find(id); return i ? LIBS()[i.lib] || null : null; };
  window.SnowCosm = { petLib: id => petLib(id), find: id => find(id), state: ST, catalog: () => CATALOG, persist: () => persist(), wingLib, hatLib, CAPE_GAP, libOf: k => LIBS()[k] };
  const isOwned = id => !window.SnowShop || SnowShop.owned(id);
  let saveT = null;
  window.addEventListener('snow-shop-change', () => persist());
  setTimeout(() => persist(), 3000);
  function persist() {
    lsSet('cosm', { enabled: ST.enabled, equipped: ST.equipped, custom: ST.custom, fav: ST.fav });
    notify();
    clearTimeout(saveT);
    saveT = setTimeout(() => { try { api('cosmetics:save', { enabled: ST.enabled, equipped: ST.equipped, custom: ST.custom, petPose: petPoseV, owned: CATALOG.filter(i => i.rar !== 'custom' && isOwned(i.id)).map(i => i.id) }).catch(() => {}); } catch (e) {} }, 250);
  }

  const GL = { gl: null, prog: null, loc: {}, meshes: {}, skinTex: null, capeTex: {}, yaw: 3.14, auto: true, drag: false, lastX: 0, t0: performance.now(), ok: true };
  let SKIN = null, skinKey = '';
  const m4 = {
    mul(a, b) { const o = new Float32Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) { let v = 0; for (let k = 0; k < 4; k++) v += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = v; } return o; },
    id() { return new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]); },
    tr(x, y, z) { const o = m4.id(); o[12] = x; o[13] = y; o[14] = z; return o; },
    rx(a) { const o = m4.id(), c = Math.cos(a), s = Math.sin(a); o[5] = c; o[6] = s; o[9] = -s; o[10] = c; return o; },
    ry(a) { const o = m4.id(), c = Math.cos(a), s = Math.sin(a); o[0] = c; o[2] = -s; o[8] = s; o[10] = c; return o; },
    rz(a) { const o = m4.id(), c = Math.cos(a), s = Math.sin(a); o[0] = c; o[1] = s; o[4] = -s; o[5] = c; return o; },
    sc(x, y, z) { const o = m4.id(); o[0] = x; o[5] = y; o[10] = z; return o; },
    persp(fov, asp, n, f) { const t = 1 / Math.tan(fov / 2), o = new Float32Array(16); o[0] = t / asp; o[5] = t; o[10] = (f + n) / (n - f); o[11] = -1; o[14] = 2 * f * n / (n - f); return o; }
  };
  function addBox(out, cx, cy, cz, w, h, d, u, v, TW, TH, inf) {
    const hx = w / 2 + inf, hy = h / 2 + inf, hz = d / 2 + inf, X = cx, Y = cy, Z = cz;
    const faces = [
      { c: [[-hx, hy, hz], [hx, hy, hz], [hx, -hy, hz], [-hx, -hy, hz]], r: [u + d, v + d, w, h], l: .92 },
      { c: [[hx, hy, -hz], [-hx, hy, -hz], [-hx, -hy, -hz], [hx, -hy, -hz]], r: [u + 2 * d + w, v + d, w, h], l: .92 },
      { c: [[-hx, hy, -hz], [-hx, hy, hz], [-hx, -hy, hz], [-hx, -hy, -hz]], r: [u, v + d, d, h], l: .72 },
      { c: [[hx, hy, hz], [hx, hy, -hz], [hx, -hy, -hz], [hx, -hy, hz]], r: [u + d + w, v + d, d, h], l: .72 },
      { c: [[-hx, hy, -hz], [hx, hy, -hz], [hx, hy, hz], [-hx, hy, hz]], r: [u + d, v, w, d], l: 1 },
      { c: [[-hx, -hy, hz], [hx, -hy, hz], [hx, -hy, -hz], [-hx, -hy, -hz]], r: [u + d + w, v, w, d], l: .55 }
    ];
    for (const f of faces) {
      const [x0, y0, fw, fh] = f.r, u0 = x0 / TW, u1 = (x0 + fw) / TW, v0 = y0 / TH, v1 = (y0 + fh) / TH;
      const uv = [[u0, v0], [u1, v0], [u1, v1], [u0, v1]];
      for (const i of [0, 3, 2, 0, 2, 1]) out.push(f.c[i][0] + X, f.c[i][1] + Y, f.c[i][2] + Z, uv[i][0], uv[i][1], f.l);
    }
  }
  function mesh(name, arr) {
    const gl = GL.gl, M = GL.meshes[name] || (GL.meshes[name] = { buf: gl.createBuffer(), n: 0 });
    gl.bindBuffer(gl.ARRAY_BUFFER, M.buf); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(arr), gl.STATIC_DRAW); M.n = arr.length / 6;
  }
  function buildPlayer() {
    const slim = !!(SKIN && SKIN.slim), aw = slim ? 3 : 4, ax = slim ? 5.5 : 6, old = SKIN && SKIN.img.naturalHeight === 32;
    const base = [], over = [];
    addBox(base, 0, 10, 0, 8, 8, 8, 0, 0, 64, 64, 0); addBox(over, 0, 10, 0, 8, 8, 8, 32, 0, 64, 64, .5);
    addBox(base, 0, 0, 0, 8, 12, 4, 16, 16, 64, 64, 0); addBox(over, 0, 0, 0, 8, 12, 4, 16, 32, 64, 64, .25);
    addBox(base, -ax, 0, 0, aw, 12, 4, 40, 16, 64, 64, 0); addBox(over, -ax, 0, 0, aw, 12, 4, 40, 32, 64, 64, .25);
    addBox(base, ax, 0, 0, aw, 12, 4, old ? 40 : 32, old ? 16 : 48, 64, 64, 0); if (!old) addBox(over, ax, 0, 0, aw, 12, 4, 48, 48, 64, 64, .25);
    addBox(base, -2, -12, 0, 4, 12, 4, 0, 16, 64, 64, 0); addBox(over, -2, -12, 0, 4, 12, 4, 0, 32, 64, 64, .25);
    addBox(base, 2, -12, 0, 4, 12, 4, old ? 0 : 16, old ? 16 : 48, 64, 64, 0); if (!old) addBox(over, 2, -12, 0, 4, 12, 4, 0, 48, 64, 64, .25);
    mesh('base', base); mesh('over', over);
    const cape = []; addBox(cape, 0, 0, 0, 10, 16, 1, 0, 0, 64, 32, 0); mesh('cape', cape);
  }
  function defaultSkin() {
    const c = document.createElement('canvas'); c.width = c.height = 64; const g = c.getContext('2d'), R = (x, y, w, h, col) => { g.fillStyle = col; g.fillRect(x, y, w, h); };
    R(0, 0, 32, 16, '#c98f6b'); R(8, 0, 8, 8, '#4a2f1d'); R(0, 8, 32, 3, '#4a2f1d'); R(24, 8, 8, 8, '#4a2f1d'); R(8, 8, 8, 2, '#4a2f1d');
    R(9, 12, 2, 1, '#ffffff'); R(13, 12, 2, 1, '#ffffff'); R(10, 12, 1, 1, '#2b2b66'); R(13, 12, 1, 1, '#2b2b66'); R(11, 14, 2, 1, '#8a5a40');
    R(16, 16, 24, 16, '#2f9d98'); R(40, 16, 16, 16, '#c98f6b'); R(0, 16, 16, 16, '#2f3a73'); R(32, 48, 16, 16, '#c98f6b'); R(16, 48, 16, 16, '#2f3a73');
    R(40, 16, 16, 4, '#2f9d98'); R(32, 48, 16, 4, '#2f9d98');
    return c;
  }
  function tex(src, linear) {
    const gl = GL.gl, t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, src);
    const f = linear ? gl.LINEAR : gl.NEAREST;
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, f); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, f);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    return t;
  }
  function setSkinTex() { if (!GL.gl) return; GL.skinTex = tex(SKIN && SKIN.img.naturalWidth ? SKIN.img : defaultSkin(), false); buildPlayer(); }
  async function capeImage(it) {
    if (GL.capeTex[it.id]) return;
    GL.capeTex[it.id] = 'loading';
    const A = window.SnowCapeAnim && SnowCapeAnim.of(it);
    if (A) {
      const cv = document.createElement('canvas'); cv.width = A.W; cv.height = A.H;
      GL.animCv = GL.animCv || {}; GL.animCv[it.id] = cv; A.draw(cv.getContext('2d'), 0);
      GL.capeTex[it.id] = tex(cv, true); return;
    }
    let src = it.png;
    if (!/^data:/.test(src)) { try { const r = await api('cosmetics:asset', { path: src }); if (r && r.data) src = r.data; } catch (e) {} }
    const im = new Image(); im.onload = () => { if (GL.gl) GL.capeTex[it.id] = tex(im, true); }; im.onerror = () => { delete GL.capeTex[it.id]; }; im.src = src;
  }
  function initGL() {
    const c = q('#cs-cv'); if (!c) return;
    let gl = null; try { gl = c.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: false }); } catch (e) {}
    if (!gl) { GL.ok = false; c.replaceWith(Object.assign(document.createElement('p'), { className: 'cs-empty', textContent: 'Tu equipo no admite WebGL: no se puede mostrar la vista previa.' })); return; }
    GL.gl = gl;
    const sh = (t, src) => { const s = gl.createShader(t); gl.shaderSource(s, src); gl.compileShader(s); return s; };
    const p = gl.createProgram();
    gl.attachShader(p, sh(gl.VERTEX_SHADER, 'attribute vec3 p;attribute vec2 t;attribute float l;uniform mat4 m;varying vec2 v;varying float k;void main(){v=t;k=l;gl_Position=m*vec4(p,1.);}'));
    gl.attachShader(p, sh(gl.FRAGMENT_SHADER, 'precision mediump float;uniform sampler2D s;varying vec2 v;varying float k;void main(){vec4 c=texture2D(s,v);if(c.a<.5)discard;gl_FragColor=vec4(c.rgb*k,1.);}'));
    gl.linkProgram(p); gl.useProgram(p); GL.prog = p;
    GL.loc = { p: gl.getAttribLocation(p, 'p'), t: gl.getAttribLocation(p, 't'), l: gl.getAttribLocation(p, 'l'), m: gl.getUniformLocation(p, 'm') };
    gl.enable(gl.DEPTH_TEST); gl.clearColor(0, 0, 0, 0);
    setSkinTex();
    c.onpointerdown = e => { GL.drag = true; GL.lastX = e.clientX; c.setPointerCapture(e.pointerId); };
    c.onpointermove = e => { if (GL.drag) { GL.yaw += (e.clientX - GL.lastX) * 0.012; GL.lastX = e.clientX; } };
    c.onpointerup = c.onpointercancel = () => { GL.drag = false; };
  }
  function draw(name, tx, mvp) {
    const gl = GL.gl, M = GL.meshes[name]; if (!M || !tx) return;
    gl.bindTexture(gl.TEXTURE_2D, tx); gl.bindBuffer(gl.ARRAY_BUFFER, M.buf);
    gl.enableVertexAttribArray(GL.loc.p); gl.vertexAttribPointer(GL.loc.p, 3, gl.FLOAT, false, 24, 0);
    gl.enableVertexAttribArray(GL.loc.t); gl.vertexAttribPointer(GL.loc.t, 2, gl.FLOAT, false, 24, 12);
    gl.enableVertexAttribArray(GL.loc.l); gl.vertexAttribPointer(GL.loc.l, 1, gl.FLOAT, false, 24, 20);
    gl.uniformMatrix4fv(GL.loc.m, false, mvp); gl.drawArrays(gl.TRIANGLES, 0, M.n);
  }
  function thumb3d(t) {
    if (!window.SnowThumb3D || t - (GL.thumbT || -1) < 1 / 30) return; GL.thumbT = t;
    const by = {};
    qa('.cs-w3d-slot').forEach(s => { const k = s.dataset.k || 'wings'; (by[k] = by[k] || []).push(s); });
    for (const k in by) if (!SnowThumb3D.draw(by[k], k, LIBOF(k), t, 'cs-wingimg')) by[k].forEach(s => { if (!s.firstChild) s.textContent = (LIBOF(k) || {}).isPet ? 'Mascota 3D' : 'Alas 3D'; });
  }
  let animLast = 0, animCv = null;
  function animCards(t) {
    thumb3d(t);
    if (!window.SnowCapeAnim || t - animLast < 1 / 30) return; animLast = t;
    const els = qa('.cs-anim'); if (!els.length) return;
    animCv = animCv || new Map();
    const done = new Set();
    els.forEach(el => {
      const card = el.closest('[data-id]'), A = SnowCapeAnim.of(card && find(card.dataset.id)); if (!A) return;
      if (A.face) { A.face(el.getContext('2d'), t); return; }
      let cv = animCv.get(A);
      if (!cv) { cv = document.createElement('canvas'); cv.width = A.W; cv.height = A.H; animCv.set(A, cv); }
      if (!done.has(A)) { A.draw(cv.getContext('2d'), t); done.add(A); }
      const g = el.getContext('2d'); g.clearRect(0, 0, 80, 128); g.drawImage(cv, A.PX, A.PY, A.PW, A.PH, 0, 0, 80, 128);
    });
  }
  function render() {
    const c = q('#cs-cv'); if (!GL.gl || !c) return;
    const gl = GL.gl, dpr = Math.min(window.devicePixelRatio || 1, 2), W = c.clientWidth, H = c.clientHeight;
    if (!W || !H) return;
    if (c.width !== Math.round(W * dpr) || c.height !== Math.round(H * dpr)) { c.width = Math.round(W * dpr); c.height = Math.round(H * dpr); }
    gl.viewport(0, 0, c.width, c.height); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    const t = (performance.now() - GL.t0) / 1000;
    if (GL.auto && !GL.drag) GL.yaw += 0.008;
    const proj = m4.persp(0.52, c.width / c.height, 10, 300);
    const view = m4.mul(m4.tr(0, 2, -78), m4.mul(m4.rx(0.12), m4.ry(GL.yaw)));
    const vp = m4.mul(proj, view);
    draw('base', GL.skinTex, vp); draw('over', GL.skinTex, vp);
    animCards(t);
    const it = find(ST.equipped.cape);
    if (it) {
      if (!GL.capeTex[it.id]) capeImage(it);
      const ct = GL.capeTex[it.id];
      if (it.anim && ct && ct !== 'loading' && GL.animCv && GL.animCv[it.id]) {
        const cv = GL.animCv[it.id]; SnowCapeAnim.of(it).draw(cv.getContext('2d'), t);
        gl.bindTexture(gl.TEXTURE_2D, ct); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, cv);
      }
      if (ct && ct !== 'loading') {
        const ang = 0.13 + Math.sin(t * 1.6) * 0.025;
        const model = m4.mul(m4.tr(0, 6, -2), m4.mul(m4.rx(ang), m4.mul(m4.tr(0, -8, -0.5), m4.ry(Math.PI))));
        draw('cape', ct, m4.mul(vp, model));
      }
    }
    wingsPass(t, vp, view);
    hatPass(t, vp, view);
    petPass(t, vp, view);
  }
  function hatPass(t, vp, view) {
    const L = hatLib(ST.equipped.hat); if (!L) return;
    const H = m4.tr(0, 6, 0);
    try { if (GL.hatLib !== L) { GL.hat = L.create(GL.gl); GL.hatLib = L; } GL.hat.draw(m4.mul(vp, H), m4.mul(view, H), t); } catch (e) { GL.hat = null; ST.equipped.hat = null; say('Tu equipo no puede mostrar el sombrero 3D'); }
  }
  function petPass(t, vp, view) {
    const L = petLib(ST.equipped.pet); if (!L) return;
    try { if (GL.petLib !== L) { GL.pet3d = L.create(GL.gl); GL.petLib = L; GL.petT = t; } if (GL.petLast !== petPoseV) { GL.petLast = petPoseV; GL.petT = t; }
      GL.pet3d.draw(vp, view, t, { x: -13, y: -2, z: 3, heading: .25, scale: .72 * (1 - .32 * Math.exp(-(t - GL.petT) * 6)), pose: petPoseV, ground: -18, face: GL.yaw }); } catch (e) { GL.pet3d = null; ST.equipped.pet = null; say('Tu equipo no puede mostrar la mascota 3D'); }
  }
  function wingsPass(t, vp, view) {
    const wi = find(ST.equipped.wings), L = wi && wingLib(wi.id); if (!wi || !L) return;
    const off = find(ST.equipped.cape) ? m4.tr(0, 0, -CAPE_GAP) : null;
    try { if (GL.w3dLib !== L) { GL.w3d = L.create(GL.gl); GL.w3dLib = L; } GL.w3d.draw(off ? m4.mul(vp, off) : vp, off ? m4.mul(view, off) : view, t); } catch (e) { GL.w3d = null; ST.equipped.wings = null; say('Tu equipo no puede mostrar las alas 3D'); }
  }
  let raf = 0;
  function loop() { raf = 0; if (!view.classList.contains('on') || window.SNOW_PAUSE) return; render(); raf = -1; setTimeout(() => { raf = requestAnimationFrame(loop); }, GL.drag ? 11 : 28); }
  function start() { if (!raf) raf = requestAnimationFrame(loop); }
  addEventListener('snow-resume', start);

  const BG = { studio: 'radial-gradient(circle at 50% 35%,#2a2f38,#0b0d10)', day: 'linear-gradient(#5aa7e8 0%,#9fd3ff 62%,#8f8f8f 62%,#6a6a6a 100%)', night: 'linear-gradient(#070a1c 0%,#1a2150 62%,#26262b 62%,#17171b 100%)' };
  function shell() {
    view.innerHTML = `
<div class="cs-head">
 <div class="cs-title"><i class="cs-badge"><svg viewBox="0 0 24 24"><path d="m12 3 2.100 5.400L20 10l-4.500 3.700L17 20l-5-3.200L7 20l1.500-6.300L4 10l5.900-1.600z"/></svg></i>
  <div><h2>Cosméticos</h2><p id="cs-sum">Personaliza tu personaje</p></div></div>
 <div class="cs-cats" id="cs-cats">${CATS.map(c => `<button class="cs-tab${c.id === cat ? ' on' : ''}" data-c="${c.id}">${cic(c.id)}<span>${c.name}</span><em data-n="${c.id}"></em></button>`).join('')}</div>
</div>
<div class="cs-tb">
 <label class="cs-search"><svg viewBox="0 0 24 24"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.500-3.500"/></svg><input id="cs-q" placeholder="Buscar cosmético…" autocomplete="off"></label>
 <select class="inp" id="cs-r"><option value="all">Todas las rarezas</option>${Object.keys(RAR).map(k => `<option value="${k}">${RAR[k][0]}</option>`).join('')}</select>
 <button class="cs-chip" id="cs-fav">★ Favoritos</button>
 <span class="cs-sp"></span>
 <button class="gold" id="cs-up" style="display:none"><i class="ic"><svg viewBox="0 0 24 24"><path d="M12 16V4M7 9l5-5 5 5M4 20h16"/></svg></i>Importar capa</button><input type="file" id="cs-upf" accept="image/png" hidden>
 <button class="cs-chip cs-shop" id="cs-goshop"><svg viewBox="0 0 24 24"><path d="M5 8h14l-1 12H6zM9 8V6a3 3 0 0 1 6 0v2"/></svg>Tienda</button>
</div>
<div class="cs-l"><div class="cs-g" id="cs-g"></div>
 <aside class="cs-p">
  <div class="cs-ph"><b>Vista previa</b><div class="cs-pc"><button class="cs-chip" id="cs-turn">↻ Girar</button><select class="inp" id="cs-bg"><option value="studio">Estudio</option><option value="day">Día</option><option value="night">Noche</option></select></div></div>
  <div class="cs-pv" id="cs-pv"><canvas id="cs-cv"></canvas><i class="cs-floor"></i></div>
  <div class="cs-eqh"><b>Equipado</b><button class="cs-link" id="cs-clr">Quitar todo</button></div>
  <div class="cs-eq" id="cs-eq"></div>
  <div class="cs-pet" id="cs-petrow" hidden><label for="cs-petpose">Pose de la mascota</label><select class="inp" id="cs-petpose"></select></div>
  <label class="cs-sw"><input type="checkbox" id="cs-on"><i></i><span>Mostrar mis cosméticos en el juego</span></label>
  <p class="cs-note">Se ven al instante en tu personaje del launcher y dentro de Minecraft con el mod de Snow Client.</p>
 </aside></div>`;
    q('#cs-bg').value = bgMode; q('#cs-pv').style.background = BG[bgMode] || BG.studio; q('#cs-on').checked = ST.enabled;
    wire();
  }
  function list() {
    return all().filter(i => i.cat === cat && (rar === 'all' || i.rar === rar) && (!onlyFav || ST.fav.includes(i.id)) && (!text || i.name.toLowerCase().includes(text)));
  }
  function grid() {
    const g = q('#cs-g'), L = list();
    q('#cs-up').style.display = 'none';
    if (!L.length) { g.innerHTML = '<p class="cs-empty">Aún no hay cosméticos disponibles.</p>'; return; }
    const none = `<div class="cs-c cs-c0 ${!ST.equipped[cat] ? 'sel' : ''}" data-id=""><div class="im"><span class="cs-none">${cic(cat)}</span></div><div class="si"><b>Ninguno</b><small>${!ST.equipped[cat] ? 'Sin equipar' : 'Quitar'}</small></div></div>`;
    g.innerHTML = none + L.map(i => {
      const on = ST.equipped[cat] === i.id, fav = ST.fav.includes(i.id);
      const own = isOwned(i.id), r = RAR[i.rar] || RAR.common;
      const media = i.pat === 'img' || i.pat === 'wings' || i.pat === 'dragon' ? (i.pat === 'wings' || i.pat === 'dragon' ? `<div class="cs-w3d-slot" data-k="${i.lib || i.pat}"></div>` : i.anim ? `<canvas class="cs-capeimg cs-anim" width="80" height="128"></canvas>` : `<div class="cs-capeimg" style="background-image:url('${E(i.png)}')"></div>`) : `<img alt="" src="${icon(i)}">`;
      const tag = on ? '<span class="cs-tag eq">✓ Equipado</span>' : own ? '<span class="cs-tag own">Tuyo</span>' : '<span class="cs-tag lock">🔒 Tienda</span>';
      return `<div class="cs-c ${on ? 'sel' : ''} ${own ? '' : 'locked'}" style="--rc:${r[1]}" data-id="${E(i.id)}"><button class="cs-star ${fav ? 'on' : ''}" data-f="${E(i.id)}" aria-label="Favorito">${fav ? '★' : '☆'}</button>${i.rar === 'custom' ? `<button class="cs-del" data-d="${E(i.id)}" aria-label="Eliminar">×</button>` : ''}<div class="im">${media}</div><div class="si"><b>${E(i.name)}</b><div class="cs-meta"><span class="cs-rar">${r[0]}</span>${tag}</div></div></div>`;
    }).join('');
    qa('.cs-c', g).forEach(el => el.onclick = e => {
      const f = e.target.closest('[data-f]'), d = e.target.closest('[data-d]');
      if (f) { const id = f.dataset.f; ST.fav = ST.fav.includes(id) ? ST.fav.filter(x => x !== id) : ST.fav.concat(id); persist(); grid(); return; }
      if (d) { removeCustom(d.dataset.d); return; }
      const id = el.dataset.id;
      if (id && !isOwned(id)) { say('Compra este cosmético en la Tienda con Snow Coins'); window.go('shop'); return; }
      ST.equipped[cat] = id || null; persist(); grid(); eq();
      if (id) say(find(id).name + ' equipado');
    });
  }
  function petRow() {
    const r = q('#cs-petrow'), s = q('#cs-petpose'), PL = petLib(ST.equipped.pet) || window.Dragon3D; if (!r || !s || !PL) return;
    const opts = PL.POSES.map(([k, n]) => `<option value="${k}">${n}</option>`).join('');
    if (s.dataset.lib !== (PL.id || 'dragon')) { s.innerHTML = opts; s.dataset.lib = PL.id || 'dragon'; }
    r.hidden = !ST.equipped.pet; petPoseV = petPoseGet(); s.value = petPoseV;
    s.onchange = () => { petPoseV = s.value; try { localStorage.setItem(PETKEY, petPoseV); } catch (e) {} persist(); };
  }
  window.addEventListener('snow-cosm', () => { petPoseV = petPoseGet(); const s = q('#cs-petpose'); if (s) s.value = petPoseV; });
  function eq() {
    petRow();
    q('#cs-eq').innerHTML = CATS.map(c => { const it = find(ST.equipped[c.id]), r = it && (RAR[it.rar] || RAR.common); return `<div class="cs-row ${it ? 'on' : ''}" style="${r ? '--rc:' + r[1] : ''}"><i>${cic(c.id)}</i><span>${c.name}</span><b>${it ? E(it.name) : 'Nada'}</b>${it ? `<button class="cs-x" data-x="${c.id}" aria-label="Quitar">×</button>` : ''}</div>`; }).join('');
    summary();
    qa('.cs-x', q('#cs-eq')).forEach(b => b.onclick = () => { ST.equipped[b.dataset.x] = null; persist(); grid(); eq(); });
  }
  function summary() {
    const items = all(), owned = items.filter(i => isOwned(i.id)), eqN = CATS.filter(c => find(ST.equipped[c.id])).length;
    const el = q('#cs-sum'); if (el) el.textContent = `${eqN} de ${CATS.length} equipados · tienes ${owned.length} de ${items.length}`;
    qa('#cs-cats em').forEach(e => { const c = e.dataset.n; e.textContent = owned.filter(i => i.cat === c).length + '/' + items.filter(i => i.cat === c).length; });
  }
  function removeCustom(id) {
    ST.custom = ST.custom.filter(c => c.id !== id); delete GL.capeTex[id];
    for (const k of Object.keys(ST.equipped)) if (ST.equipped[k] === id) ST.equipped[k] = null;
    persist(); grid(); eq();
  }
  function wire() {
    qa('#cs-cats .cs-tab').forEach(p => p.onclick = () => { cat = p.dataset.c; qa('#cs-cats .cs-tab').forEach(x => x.classList.toggle('on', x === p)); grid(); });
    q('#cs-goshop').onclick = () => window.go && window.go('shop');
    q('#cs-q').oninput = e => { text = e.target.value.trim().toLowerCase(); grid(); };
    q('#cs-r').onchange = e => { rar = e.target.value; grid(); };
    q('#cs-fav').onclick = e => { onlyFav = !onlyFav; e.currentTarget.classList.toggle('on', onlyFav); grid(); };
    q('#cs-turn').onclick = e => { GL.auto = !GL.auto; e.currentTarget.classList.toggle('on', GL.auto); };
    q('#cs-bg').onchange = e => { bgMode = e.target.value; lsSet('cosm_bg', bgMode); q('#cs-pv').style.background = BG[bgMode]; };
    q('#cs-on').onchange = e => { ST.enabled = e.target.checked; persist(); };
    q('#cs-clr').onclick = () => { ST.equipped = {}; persist(); grid(); eq(); say('Cosméticos quitados'); };
    q('#cs-up').onclick = () => q('#cs-upf').click();
    q('#cs-upf').onchange = e => {
      const f = e.target.files[0]; e.target.value = ''; if (!f) return;
      if (f.size > 400000) return say('La imagen es demasiado grande (máx. 400 KB)');
      const r = new FileReader();
      r.onload = () => {
        const im = new Image();
        im.onload = () => {
          if (im.naturalWidth % 64 || im.naturalWidth / 64 !== im.naturalHeight / 32) return say('Usa una capa de Minecraft de 64×32 (o múltiplo)');
          const id = 'custom_' + Date.now().toString(36);
          ST.custom.push({ id, name: f.name.replace(/\.png$/i, '').slice(0, 24) || 'Capa propia', png: r.result });
          ST.equipped.cape = id; persist(); cat = 'cape';
          qa('#cs-cats .pill').forEach(x => x.classList.toggle('on', x.dataset.c === 'cape')); grid(); eq(); say('Capa importada y equipada');
        };
        im.onerror = () => say('No se pudo leer la imagen'); im.src = r.result;
      };
      r.readAsDataURL(f);
    };
  }

  async function loadSkin() {
    let acc = null;
    try { const a = await api('acc:list'); acc = a && a.list.find(x => x.uuid === a.cur); } catch (e) {}
    if (!acc) { if (SKIN) { SKIN = null; skinKey = ''; setSkinTex(); } return; }
    if (skinKey === acc.uuid && SKIN) return;
    skinKey = acc.uuid;
    let src = '', slim = false;
    try { const r = await api('cosmetics:skin', { uuid: acc.uuid }); if (r && r.png) { src = r.png; slim = !!r.slim; } } catch (e) {}
    if (!src) src = 'https://mc-heads.net/skin/' + encodeURIComponent(acc.name);
    const img = new Image(); img.crossOrigin = 'anonymous';
    img.onload = () => { SKIN = { img, slim }; setSkinTex(); };
    img.onerror = () => { skinKey = ''; };
    img.src = src;
  }

  function pull() {
    try {
      api('cosmetics:get').then(s => {
        if (!s || !s.equipped || !('cape' in s.equipped)) return;
        ST.equipped = Object.assign({}, s.equipped); ST.enabled = s.enabled !== false;
        lsSet('cosm', { enabled: ST.enabled, equipped: ST.equipped, custom: ST.custom, fav: ST.fav });
        const c = q('#cs-on'); if (c) c.checked = ST.enabled;
        if (s.petPose) { try { localStorage.setItem(PETKEY, s.petPose); } catch (e) {} }
        grid(); eq(); notify();
      }).catch(() => {});
    } catch (e) {}
  }

  try { CR.cosmetics = ['Cosméticos', 'Capas, alas, sombreros, auras y mascotas']; } catch (e) {}
  const prevGo = window.go;
  if (typeof prevGo === 'function') {
    window.go = function (v) {
      prevGo(v);
      if (v === 'cosmetics') { if (!GL.gl && GL.ok !== false) initGL(); q('#cols').classList.add('wide'); pull(); grid(); eq(); loadSkin(); start(); }
    };
    try { go = window.go; } catch (e) {}
  }
  qa('.tabs button[data-v="cosmetics"]').forEach(b => { b.title = 'Cosméticos'; b.onclick = () => window.go('cosmetics'); });

  shell(); q('#cs-turn').classList.add('on'); grid(); eq(); loadSkin(); notify();
  try {
    api('cosmetics:get').then(s => {
      if (s && s.equipped && !Object.values(ST.equipped).some(Boolean) && Object.values(s.equipped).some(Boolean)) { ST.equipped = s.equipped; ST.enabled = s.enabled !== false; q('#cs-on').checked = ST.enabled; lsSet('cosm', { enabled: ST.enabled, equipped: ST.equipped, custom: ST.custom, fav: ST.fav }); if (s.petPose) { try { localStorage.setItem(PETKEY, s.petPose); } catch (e) {} } grid(); eq(); notify(); }
    }).catch(() => {});
  } catch (e) {}
})();
