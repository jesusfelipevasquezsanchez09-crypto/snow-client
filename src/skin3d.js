(function (root) {
  'use strict';
  const C = root.SnowCore, M = C.M;
  const VS = 'attribute vec3 p;attribute vec2 t;attribute float l;uniform mat4 m;varying vec2 v;varying float k;void main(){v=t;k=l;gl_Position=m*vec4(p,1.);}';
  const FS = 'precision mediump float;uniform sampler2D s;varying vec2 v;varying float k;void main(){vec4 c=texture2D(s,v);if(c.a<.5)discard;gl_FragColor=vec4(c.rgb*k,1.);}';

  function setup(gl) {
    const sh = (type, src) => { const o = gl.createShader(type); gl.shaderSource(o, src); gl.compileShader(o); return o; };
    const pr = gl.createProgram();
    gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS)); gl.linkProgram(pr);
    return { pr, p: gl.getAttribLocation(pr, 'p'), t: gl.getAttribLocation(pr, 't'), l: gl.getAttribLocation(pr, 'l'), m: gl.getUniformLocation(pr, 'm'), meshes: {} };
  }

  function meshes(gl, G, slim, old) {
    const key = (slim ? 's' : 'c') + (old ? 'o' : '');
    if (G.meshes[key]) return G.meshes[key];
    const b = C.buildBody(slim, old), out = {};
    for (const k in b) {
      const buf = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(b[k]), gl.STATIC_DRAW);
      out[k] = { buf, n: b[k].length / 6 };
    }
    return (G.meshes[key] = out);
  }

  function texture(gl, img) {
    const tx = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, tx);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    return tx;
  }

  const load = src => new Promise((ok, bad) => { const i = new Image(); i.onload = () => ok(i); i.onerror = () => bad(new Error('No se pudo leer la skin')); i.src = src; });

  function draw(gl, G, ms, tx, w, h, yaw, t, slim, dist) {
    gl.viewport(0, 0, w, h); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST); gl.useProgram(G.pr); gl.bindTexture(gl.TEXTURE_2D, tx);
    const aw = slim ? 3 : 4, sw = Math.sin(t * 1.6) * .05, br = Math.sin(t * 2) * .15;
    const proj = M.persp(.62, w / h, 10, 400), view = M.mul(M.tr(0, -16 + br * .2, -(dist || 62)), M.mul(M.rx(.12), M.ry(yaw)));
    const vp = M.mul(proj, view);
    const P = (name, mat) => {
      for (const k of [name, name + 'O']) {
        const m = ms[k]; if (!m || !m.n) continue;
        gl.bindBuffer(gl.ARRAY_BUFFER, m.buf);
        gl.enableVertexAttribArray(G.p); gl.vertexAttribPointer(G.p, 3, gl.FLOAT, false, 24, 0);
        gl.enableVertexAttribArray(G.t); gl.vertexAttribPointer(G.t, 2, gl.FLOAT, false, 24, 12);
        gl.enableVertexAttribArray(G.l); gl.vertexAttribPointer(G.l, 1, gl.FLOAT, false, 24, 20);
        gl.uniformMatrix4fv(G.m, false, M.mul(vp, mat)); gl.drawArrays(gl.TRIANGLES, 0, m.n);
      }
    };
    P('body', M.tr(0, 18, 0));
    P('head', M.mul(M.tr(0, 24, 0), M.rx(Math.sin(t * .7) * .04)));
    P('rArm', M.mul(M.tr(-(4 + aw / 2), 22, 0), M.mul(M.rz(-.07 - sw), M.rx(sw))));
    P('lArm', M.mul(M.tr(4 + aw / 2, 22, 0), M.mul(M.rz(.07 + sw), M.rx(-sw))));
    P('rLeg', M.tr(-2, 12, 0));
    P('lLeg', M.tr(2, 12, 0));
  }

  function viewer(canvas) {
    const gl = canvas.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: false });
    if (!gl) return null;
    const G = setup(gl);
    const S = { tx: null, ms: null, slim: false, yaw: .5, drag: false, lx: 0, auto: true, raf: 0, t0: performance.now() };
    canvas.onpointerdown = e => { S.drag = true; S.auto = false; S.lx = e.clientX; canvas.setPointerCapture(e.pointerId); };
    canvas.onpointermove = e => { if (S.drag) { S.yaw += (e.clientX - S.lx) * .012; S.lx = e.clientX; } };
    canvas.onpointerup = canvas.onpointercancel = () => { S.drag = false; };
    function frame(now) {
      S.raf = 0;
      if (!canvas.isConnected) return;
      if (document.hidden || root.SNOW_PAUSE || !canvas.offsetParent) { S.raf = -1; setTimeout(() => { S.raf = requestAnimationFrame(frame); }, 500); return; }
      const dpr = Math.min(root.devicePixelRatio || 1, 2), w = Math.round(canvas.clientWidth * dpr), h = Math.round(canvas.clientHeight * dpr);
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      if (S.auto) S.yaw += .004;
      if (S.tx && w && h) draw(gl, G, S.ms, S.tx, w, h, S.yaw, (now - S.t0) / 1000, S.slim, 70);
      S.raf = requestAnimationFrame(frame);
    }
    return {
      async set(src, slim) {
        const img = await load(src);
        S.tx = texture(gl, img); S.slim = !!slim; S.ms = meshes(gl, G, S.slim, img.height === 32);
        if (!S.raf) S.raf = requestAnimationFrame(frame);
      }
    };
  }

  let TG = null;
  const CACHE = new Map();
  async function thumb(src, slim) {
    const k = (slim ? 's:' : 'c:') + src;
    if (CACHE.has(k)) return CACHE.get(k);
    const job = (async () => {
      if (!TG) {
        const cv = document.createElement('canvas'); cv.width = 260; cv.height = 340;
        const gl = cv.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: false, preserveDrawingBuffer: true });
        if (!gl) throw new Error('Sin WebGL');
        TG = { cv, gl, G: setup(gl) };
      }
      const img = await load(src), { gl, G, cv } = TG;
      const tx = texture(gl, img);
      draw(gl, G, meshes(gl, G, !!slim, img.height === 32), tx, cv.width, cv.height, .42, 0, !!slim, 54);
      const url = cv.toDataURL('image/png');
      gl.deleteTexture(tx);
      return url;
    })();
    CACHE.set(k, job);
    try { return await job; } catch (e) { CACHE.delete(k); throw e; }
  }

  root.SnowSkin3D = { viewer, thumb };
})(window);
