(() => {
  const $ = s => document.querySelector(s);
  const player = $('#snow-player'), cv = $('#snow-player-canvas'), status = $('#snow-player-status'), select = $('#snow-pose');
  if (!player || !cv || !select) return;
  const KEY = 'snow.pose';
  try { const p = localStorage.getItem(KEY); if (p && [...select.options].some(o => o.value === p)) select.value = p; } catch (_) {}

  const C = window.SnowCore;
  if (!C) { console.warn('SnowCore no cargó'); return; }
  const { M, chain } = C;

  const CS = { enabled: true, equipped: {}, custom: [] };
  const CAPES = { cape_snow_client: { cat: 'cape', png: 'cosmetics/capes/snow_client.png', anim: true } };
  const PET_KEY = 'snow.petpose';
  let petPose = 'fly';
  const petSel = $('#snow-pet-pose'), petLab = $('#snow-pet-label');
  const petLibOf = id => (window.SnowCosm && SnowCosm.petLib ? SnowCosm.petLib(id) : null) || window.Dragon3D;
  function petOptions(L) {
    if (!petSel || !L || petSel.dataset.lib === (L.id || 'dragon')) return;
    petSel.innerHTML = L.POSES.map(([k, n]) => '<option value="' + k + '">' + n + '</option>').join('');
    petSel.dataset.lib = L.id || 'dragon';
  }
  petOptions(window.Dragon3D);
  function loadCos() {
    let v = null; try { v = JSON.parse(localStorage.getItem('cosm')); } catch (_) {}
    if (v && typeof v === 'object') { CS.enabled = v.enabled !== false; CS.equipped = v.equipped || {}; CS.custom = v.custom || []; }
    try { const p = localStorage.getItem(PET_KEY); if (p && window.Dragon3D && Dragon3D.POSES.some(x => x[0] === p)) petPose = p; } catch (_) {}
    if (CS.equipped.pet) petOptions(petLibOf(CS.equipped.pet));
    const pet = !!(CS.enabled && CS.equipped.pet && window.Dragon3D && !G.petFail), wings = !!(CS.enabled && CS.equipped.wings && window.Wings3D && !G.wingFail);
    player.classList.toggle('wide', pet || wings);
    if (petSel && petLab) { petSel.hidden = petLab.hidden = !pet; petSel.value = petPose; }
  }
  if (petSel) petSel.addEventListener('change', () => {
    petPose = petSel.value; try { localStorage.setItem(PET_KEY, petPose); } catch (_) {}
    window.dispatchEvent(new Event('snow-cosm'));
  });
  window.addEventListener('snow-cosm', () => loadCos());

  const G = { gl: null, prog: null, loc: {}, buf: {}, tex: null, ok: true, capeTex: {} };
  loadCos();
  let SKIN = null;
  let builtFor = null;

  function defaultSkin() {
    const c = document.createElement('canvas'); c.width = c.height = 64; const g = c.getContext('2d'), R = (x, y, w, h, col) => { g.fillStyle = col; g.fillRect(x, y, w, h); };
    R(0,0,32,16,'#c98f6b'); R(8,0,8,8,'#4a2f1d'); R(0,8,32,3,'#4a2f1d'); R(24,8,8,8,'#4a2f1d'); R(8,8,8,2,'#4a2f1d');
    R(9,12,2,1,'#fff'); R(13,12,2,1,'#fff'); R(10,12,1,1,'#2b2b66'); R(13,12,1,1,'#2b2b66'); R(11,14,2,1,'#8a5a40');
    R(16,16,24,16,'#2f9d98'); R(40,16,16,16,'#c98f6b'); R(0,16,16,16,'#2f3a73'); R(32,48,16,16,'#c98f6b'); R(16,48,16,16,'#2f3a73');
    R(40,16,16,4,'#2f9d98'); R(32,48,16,4,'#2f9d98');
    return c;
  }
  function initGL() {
    let gl = null; try { gl = cv.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: false }); } catch (_) {}
    if (!gl) { G.ok = false; return false; }
    G.gl = gl;
    const sh = (t, s) => { const x = gl.createShader(t); gl.shaderSource(x, s); gl.compileShader(x); return x; };
    const p = gl.createProgram();
    gl.attachShader(p, sh(gl.VERTEX_SHADER, 'attribute vec3 p;attribute vec2 t;attribute float l;uniform mat4 m;varying vec2 v;varying float k;void main(){v=t;k=l;gl_Position=m*vec4(p,1.);}'));
    gl.attachShader(p, sh(gl.FRAGMENT_SHADER, 'precision mediump float;uniform sampler2D s;varying vec2 v;varying float k;void main(){vec4 c=texture2D(s,v);if(c.a<.5)discard;gl_FragColor=vec4(c.rgb*k,1.);}'));
    gl.linkProgram(p); gl.useProgram(p); G.prog = p;
    G.loc = { p: gl.getAttribLocation(p, 'p'), t: gl.getAttribLocation(p, 't'), l: gl.getAttribLocation(p, 'l'), m: gl.getUniformLocation(p, 'm') };
    gl.enable(gl.DEPTH_TEST); gl.clearColor(0, 0, 0, 0);
    const items = C.buildItems(); for (const n in items) upload(n, items[n]);
    const cp = []; C.addBox(cp, 0, 0, 0, 10, 16, 1, 0, 0, 32, 0); upload('cape', cp);
    const ac = document.createElement('canvas'); ac.width = ac.height = 8; const ag = ac.getContext('2d');
    C.PAL_KEYS.forEach((k, i) => { ag.fillStyle = C.PAL[k]; ag.fillRect(i % 8, Math.floor(i / 8), 1, 1); });
    G.itemTex = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, G.itemTex);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, ac);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    return true;
  }
  function upload(name, arr) {
    const gl = G.gl, b = G.buf[name] || (G.buf[name] = { b: gl.createBuffer(), n: 0 });
    gl.bindBuffer(gl.ARRAY_BUFFER, b.b); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(arr), gl.STATIC_DRAW); b.n = arr.length / 6;
  }
  function buildPlayer() {
    const gl = G.gl; if (!gl || !SKIN) return;
    const meshes = C.buildBody(!!SKIN.slim, SKIN.img.height === 32);
    for (const n in meshes) upload(n, meshes[n]);
    if (G.tex) gl.deleteTexture(G.tex);
    G.tex = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, G.tex);
    gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, SKIN.img);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    builtFor = SKIN;
  }
  function drawMesh(name, mvp) {
    const gl = G.gl, b = G.buf[name]; if (!b || !b.n) return;
    gl.bindBuffer(gl.ARRAY_BUFFER, b.b);
    gl.enableVertexAttribArray(G.loc.p); gl.vertexAttribPointer(G.loc.p, 3, gl.FLOAT, false, 24, 0);
    gl.enableVertexAttribArray(G.loc.t); gl.vertexAttribPointer(G.loc.t, 2, gl.FLOAT, false, 24, 12);
    gl.enableVertexAttribArray(G.loc.l); gl.vertexAttribPointer(G.loc.l, 1, gl.FLOAT, false, 24, 20);
    gl.uniformMatrix4fv(G.loc.m, false, mvp); gl.drawArrays(gl.TRIANGLES, 0, b.n);
  }

  const callApi = (cmd, args) => window.bolt && window.bolt.call ? window.bolt.call(cmd, args) : Promise.reject(new Error('sin puente'));
  function capeItem() {
    const id = CS.enabled && CS.equipped.cape; if (!id) return null;
    const c = CS.custom.find(x => x.id === id); if (c) return { id, png: c.png };
    const f = window.SnowCosm && SnowCosm.find(id); if (f && f.cat === 'cape') return f;
    return CAPES[id] ? Object.assign({ id }, CAPES[id]) : null;
  }
  function mkTex(src) {
    const gl = G.gl, t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, src);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    return t;
  }
  function capeTex(it, t) {
    const gl = G.gl; let e = G.capeTex[it.id];
    if (!e) {
      e = G.capeTex[it.id] = { tex: null, ok: false };
      const A = window.SnowCapeAnim && SnowCapeAnim.of(it);
      if (A) {
        const c = document.createElement('canvas'); c.width = A.W; c.height = A.H; A.draw(c.getContext('2d'), 0);
        e.cv = c; e.anim = A; e.tex = mkTex(c); e.ok = true;
      } else {
        (async () => {
          let src = it.png;
          if (!/^data:/.test(src)) { try { const r = await callApi('cosmetics:asset', { path: src }); if (r && r.data) src = r.data; } catch (_) {} }
          const im = new Image(); im.onload = () => { e.tex = mkTex(im); e.ok = true; }; im.onerror = () => { e.failed = true; }; im.src = src;
        })();
      }
    }
    if (e.ok && e.cv && t - (e.last == null ? -1 : e.last) > 1 / 30) { e.last = t; e.anim.draw(e.cv.getContext('2d'), t); gl.bindTexture(gl.TEXTURE_2D, e.tex); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, e.cv); }
    return e.ok ? e.tex : null;
  }
  function drawCosmetics(gl, vp, cam, r, t) {
    const it = capeItem();
    if (it) {
      const tx = capeTex(it, t);
      if (tx) {
        gl.bindTexture(gl.TEXTURE_2D, tx);
        const ang = .13 + Math.sin(t * 1.6) * .025;
        drawMesh('cape', M.mul(vp, chain(r.bodyM, M.tr(0, 6, -2), M.rx(ang), M.tr(0, -8, -.5), M.ry(Math.PI))));
      }
    }
    const HL = CS.enabled && CS.equipped.hat && window.SnowCosm && SnowCosm.hatLib && SnowCosm.hatLib(CS.equipped.hat);
    if (HL && r.headM && !G.hatFail) {
      try { if (G.hatLib !== HL) { G.hat = HL.create(gl); G.hatLib = HL; } G.hat.draw(M.mul(vp, r.headM), M.mul(cam, r.headM), t); }
      catch (_) { G.hatFail = true; G.hat = null; }
    }
    const WL = CS.equipped.wings && (window.SnowCosm && SnowCosm.wingLib ? SnowCosm.wingLib(CS.equipped.wings) : window.Wings3D);
    if (CS.enabled && CS.equipped.wings && WL && !G.wingFail) {
      const wm = it ? M.mul(r.bodyM, M.tr(0, 0, -(SnowCosm.CAPE_GAP || 1.1))) : r.bodyM;
      try { if (G.w3dLib !== WL) { G.w3d = WL.create(gl); G.w3dLib = WL; } G.w3d.draw(M.mul(vp, wm), M.mul(cam, wm), t); }
      catch (_) { G.wingFail = true; G.w3d = null; loadCos(); }
    }
    if (CS.enabled && CS.equipped.pet && window.Dragon3D && !G.petFail) {
      try {
        const PL = petLibOf(CS.equipped.pet);
        if (G.petLib !== PL) { G.pet = PL.create(gl); G.petLib = PL; G.petT = t; }
        if (G.petLast !== petPose) { G.petLast = petPose; G.petT = t; }
        const pop = 1 - .32 * Math.exp(-(t - G.petT) * 6);
        G.pet.draw(vp, cam, t, { x: 18, y: -2, z: 3, heading: -.9, scale: .85 * pop, pose: petPose, ground: -18, face: S.yaw + S.off });
      } catch (_) { G.petFail = true; G.pet = null; loadCos(); }
    }
  }

  const POSES = C.POSES, lerpPose = C.lerpPose;

  const SPR = { root: [15, .8], body: [17, .68], head: [12, .58], ra: [19, .6], la: [19, .6], rl: [23, .78], ll: [23, .78], y: [22, .5] };
  const life = (pose, dt, t) => {
    const st = S.sp || (S.sp = {}), out = Object.assign({}, pose), steps = Math.max(1, Math.ceil(dt / .008)), h = dt / steps;
    for (const k in SPR) {
      const w = SPR[k][0], z = SPR[k][1], tgt = k === 'y' ? [pose.y] : pose[k];
      let q = st[k]; if (!q) q = st[k] = { x: tgt.slice(), v: tgt.map(() => 0) };
      if (k === 'root') { const d = tgt[1] - q.x[1]; if (Math.abs(d) > Math.PI) q.x[1] += Math.PI * 2 * Math.round(d / (Math.PI * 2)); }
      for (let n = 0; n < steps; n++) for (let i = 0; i < tgt.length; i++) { const a = w * w * (tgt[i] - q.x[i]) - 2 * z * w * q.v[i]; q.v[i] += a * h; q.x[i] += q.v[i] * h; }
      out[k] = k === 'y' ? q.x[0] : q.x.slice();
    }
    const br = Math.sin(t * 1.9), sw = Math.sin(t * .7);
    out.body[0] += br * .008; out.head[0] -= br * .011; out.ra[2] -= br * .012; out.la[2] += br * .012; out.root[2] += sw * .006;
    const ad = pose.add;
    if (ad) for (const k in ad) { if (k === 'y') out.y += ad.y; else out[k] = out[k].map((v, i) => v + (ad[k][i] || 0)); }
    return out;
  };

  const S = { yaw: 0, yawT: 0, pitch: 0, pitchT: 0, drag: false, lx: 0, off: 0, lookX: 0, lookY: 0, lx2: 0, ly2: 0, cur: null, mix: 1, prev: null, t0: performance.now() };
  let curKey = select.value, fromPose = null;

  const hit = $('#snow-player-hit') || cv;
  hit.addEventListener('pointerdown', e => { S.drag = true; S.lx = e.clientX; try { hit.setPointerCapture(e.pointerId); } catch (_) {} });
  hit.addEventListener('pointermove', e => { if (S.drag) { S.off += (e.clientX - S.lx) * .013; S.lx = e.clientX; } });
  const endDrag = () => { S.drag = false; };
  hit.addEventListener('pointerup', endDrag); hit.addEventListener('pointercancel', endDrag);
  hit.addEventListener('dblclick', () => { S.off = 0; });
  const hero = player.closest('.hero') || document;
  hero.addEventListener('mousemove', e => {
    const r = player.getBoundingClientRect();
    S.lookX = Math.max(-1, Math.min(1, (e.clientX - (r.left + r.width / 2)) / 420));
    S.lookY = Math.max(-1, Math.min(1, (e.clientY - (r.top + r.height * .25)) / 320));
  });
  hero.addEventListener('mouseleave', () => { S.lookX = 0; S.lookY = 0; });

  select.addEventListener('change', () => {
    try { localStorage.setItem(KEY, select.value); } catch (_) {}
    fromPose = S.last || null; S.mix = 0; curKey = select.value; S.off = 0;
  });

const tagEl = document.createElement('div'); tagEl.id = 'snow-nametag'; tagEl.hidden = true;
  const tagTx = document.createElement('span'); tagEl.appendChild(tagTx); player.appendChild(tagEl);
  function setTag(name) { tagTx.textContent = name || ''; tagEl.hidden = !name; }
  const mulV = (m, x, y, z) => [0, 1, 2, 3].map(r => m[r] * x + m[4 + r] * y + m[8 + r] * z + m[12 + r]);
  let tagOff = null, tagFont = '';
  const measureTag = () => { const pr = player.getBoundingClientRect(), cr = cv.getBoundingClientRect(); tagOff = [cr.left - pr.left, cr.top - pr.top]; };
  if (window.ResizeObserver) { const ro = new ResizeObserver(() => { tagOff = null; }); ro.observe(player); ro.observe(cv); }
  window.addEventListener('resize', () => { tagOff = null; });
  function placeTag(bodyMat, W, H) {
    if (tagEl.hidden) return;
    const p = mulV(bodyMat, 0, 18, 0);
    if (!(p[3] > 0)) { tagEl.style.visibility = 'hidden'; return; }
    if (!tagOff) measureTag();
    const x = (p[0] / p[3] * .5 + .5) * W + tagOff[0], y = (1 - (p[1] / p[3] * .5 + .5)) * H + tagOff[1];
    tagEl.style.visibility = 'visible';
    const fs = Math.max(10, Math.min(17, H * .042)) + 'px';
    if (fs !== tagFont) tagEl.style.fontSize = tagFont = fs;
    tagEl.style.transform = 'translate(' + x.toFixed(1) + 'px,' + y.toFixed(1) + 'px) translate(-50%,-100%)';
  }

  let raf = 0, lastDraw = 0;
  const view = $('#v-play');
  function frame(now) {
    raf = 0;
    if (!G.ok) return;
    if (document.hidden || window.SNOW_PAUSE || (view && !view.classList.contains('on'))) { raf = -1; setTimeout(() => { raf = requestAnimationFrame(frame); }, 500); return; }
    if (now - lastDraw < 30) { raf = requestAnimationFrame(frame); return; }
    lastDraw = now;
    const gl = G.gl, dpr = Math.min(window.devicePixelRatio || 1, 2), W = cv.clientWidth, H = cv.clientHeight;
    if (W && H) {
      if (cv.width !== Math.round(W * dpr) || cv.height !== Math.round(H * dpr)) { cv.width = Math.round(W * dpr); cv.height = Math.round(H * dpr); }
      if (SKIN && builtFor !== SKIN) buildPlayer();
      if (G.tex) {
        const nowMs = performance.now(), t = (nowMs - S.t0) / 1000, dt = Math.min(.05, Math.max(.001, (nowMs - (S.tp || nowMs)) / 1000)); S.tp = nowMs;
        let pose = (POSES[curKey] || POSES.default)(t);
        if (fromPose && S.mix < 1) { S.mix = Math.min(1, S.mix + dt / .55); const k = S.mix * S.mix * (3 - 2 * S.mix); pose = lerpPose(fromPose, pose, k); }
        S.last = pose;
        pose = life(pose, dt, t);
        S.yaw += (pose.cam[0] - S.yaw) * .08;
        S.pitch += (pose.cam[1] - S.pitch) * .08;
        S.lx2 += (S.lookX - S.lx2) * .1; S.ly2 += (S.lookY - S.ly2) * .1;

        gl.viewport(0, 0, cv.width, cv.height); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
        gl.bindTexture(gl.TEXTURE_2D, G.tex);
        const aw = SKIN && SKIN.slim ? 5.5 : 6, fov = .5, tn = Math.tan(fov / 2), asp = cv.width / cv.height;
        const dist = Math.max(42 / (2 * tn), 25 / (2 * tn * asp));
        const proj = M.persp(fov, asp, 10, 400);
        const cam = chain(M.tr(0, -1, -dist), M.rx(S.pitch), M.ry(S.yaw + S.off));
        const vp = M.mul(proj, cam);
        const r = C.rig(vp, pose, { aw, lookX: S.lx2, lookY: S.ly2 });
        for (const [n, m] of r.parts) drawMesh(n, m);
        for (const [n, m] of r.parts) drawMesh(n + 'O', m);
        if (r.items.length) { gl.bindTexture(gl.TEXTURE_2D, G.itemTex); for (const it of r.items) drawMesh(it.mesh, it.mat); }
        drawCosmetics(gl, vp, cam, r, t);
        placeTag(r.body, cv.clientWidth, cv.clientHeight);
      }
    }
    raf = -1; setTimeout(() => { raf = requestAnimationFrame(frame); }, 28);
  }

  const call = (cmd, args) => window.bolt && window.bolt.call(cmd, args);
  function loadImage(src) { return new Promise((res, rej) => { const im = new Image(); im.onload = () => res(im); im.onerror = rej; im.src = src; }); }
  let skinJob = 0, retryT = 0, shownFor = '';
  async function updateSkin() {
    const job = ++skinJob; clearTimeout(retryT);
    let acc = null;
    try { const a = await call('acc:list'); acc = a && Array.isArray(a.list) ? a.list.find(x => x.uuid === a.cur) : null; } catch (_) {}
    if (job !== skinJob) return;
    if (!acc) { setTag(''); status.textContent = 'Inicia sesión para ver tu skin'; SKIN = { img: defaultSkin(), slim: false }; shownFor = ''; player.classList.remove('loading'); return; }
    status.textContent = acc.name || 'Tu personaje';
    setTag(acc.name || '');
    if (shownFor === acc.uuid && SKIN) return;
    if (shownFor !== acc.uuid) { SKIN = null; player.classList.add('loading'); }
    let tries = arguments[0] && arguments[0].__tries || 0;
    try {
      const r = await call('cosmetics:skin', { uuid: acc.uuid, name: acc.name });
      if (job !== skinJob) return;
      if (r && r.png) { SKIN = { img: await loadImage(r.png), slim: !!r.slim }; shownFor = acc.uuid; player.classList.remove('loading'); return; }
    } catch (_) {}
    if (job !== skinJob) return;
    retryT = setTimeout(() => updateSkin({ __tries: tries + 1 }), Math.min(4000 * (tries + 1), 30000));
  }

  SKIN = null;
  player.classList.add('loading');
  updateSkin();
  if (window.bolt && window.bolt.on) { window.bolt.on('account-changed', () => updateSkin()); window.bolt.on('accounts:changed', () => updateSkin()); }
  window.__snowPlayer = { S, POSES };
  const startGL = () => {
    if (!initGL()) { cv.style.display = 'none'; status.textContent = 'Tu equipo no admite WebGL'; return; }
    player.classList.add('ready');
    raf = requestAnimationFrame(frame);
  };
  requestAnimationFrame(() => setTimeout(startGL, 0));
})();
