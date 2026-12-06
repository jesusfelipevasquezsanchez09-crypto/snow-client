(function (root) {
  const PERIOD = 2, D2R = Math.PI / 180;
  const m4 = root.Wings3D ? root.Wings3D.m4 : null;

  const PAL_BLACK = [[.07, .07, .076], [.012, .012, .014], [.075, .075, .082], [.085, .085, .092], [.06, .06, .066]];
  const PAL_TEX = [[.14, .08, .3], [.16, .1, .34], [.16, .1, .34], [.12, .07, .28], [.1, .06, .24]];
  const PAL_SNOW = [[.06, .23, .55], [.08, .3, .66], [.08, .3, .66], [.07, .26, .6], [.05, .2, .5]];
  const U = i => (i + .5) / 8;

  const A = [-1.4, 0], F = [12.3, 0], E = [9.6, -5], D = [1.5, -11.2], C = [-2.6, -9.6], B = [-4.6, -4.6];
  const MID = [2, -5];
  const bez = (p, c, q, t) => [(1 - t) * (1 - t) * p[0] + 2 * (1 - t) * t * c[0] + t * t * q[0], (1 - t) * (1 - t) * p[1] + 2 * (1 - t) * t * c[1] + t * t * q[1]];
  function arc(p, q, sag, n, out) {
    const m = [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2], dx = MID[0] - m[0], dy = MID[1] - m[1], l = Math.hypot(dx, dy);
    const c = [m[0] + dx / l * sag * 2, m[1] + dy / l * sag * 2];
    for (let i = 0; i < n; i++) out.push(bez(p, c, q, i / n));
  }
  const outline = d => {
    const o = [A];
    arc(F, E, .7, 8 / d, o); arc(E, D, 1.6, 14 / d, o); arc(D, C, .9, 8 / d, o); arc(C, B, 1, 10 / d, o);
    o.push(B);
    return o;
  };
  const OUTLINE = outline(1), OUTLINE_LOD = outline(2);

  function inside(x, y) {
    let r = false;
    for (let i = 0, j = OUTLINE.length - 1; i < OUTLINE.length; j = i++) {
      const [xi, yi] = OUTLINE[i], [xj, yj] = OUTLINE[j];
      if ((yi > y) !== (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) r = !r;
    }
    return r;
  }

  const SW = 1.3, SH = .8, RX = .65, RY = .8, LW = .09, SEG = 8;

  // lod: versión ligera para jugadores lejanos (sin escamas, contorno y nervios con menos tramos, barras sin tapas).
  function build(scales, th, lod) {
    const out = [];
    const quad = (p, n, u) => { for (const k of [0, 1, 2, 0, 2, 3]) out.push(p[k][0], p[k][1], p[k][2], n[0], n[1], n[2], u, 0); };

    const ZM = .02, pts = (lod ? OUTLINE_LOD : OUTLINE).slice(), idx = pts.map((_, i) => i), tris = [];
    const area = (a, b, c) => (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    let s = 0; for (let i = 0; i < pts.length; i++) { const p = pts[i], q = pts[(i + 1) % pts.length]; s += p[0] * q[1] - q[0] * p[1]; }
    const ccw = s > 0;
    const inTri = (p, a, b, c) => { const d1 = area(a, b, p), d2 = area(b, c, p), d3 = area(c, a, p); return !((d1 < 0 || d2 < 0 || d3 < 0) && (d1 > 0 || d2 > 0 || d3 > 0)); };
    for (let guard = 0; idx.length > 3 && guard < 5000; guard++) {
      let cut = false;
      for (let i = 0; i < idx.length; i++) {
        const ia = idx[(i + idx.length - 1) % idx.length], ib = idx[i], ic = idx[(i + 1) % idx.length];
        const a = pts[ia], b = pts[ib], c = pts[ic], ar = area(a, b, c);
        if (ccw ? ar <= 1e-9 : ar >= -1e-9) continue;
        if (idx.some(k => k !== ia && k !== ib && k !== ic && inTri(pts[k], a, b, c))) continue;
        tris.push(ccw ? [a, b, c] : [a, c, b]); idx.splice(i, 1); cut = true; break;
      }
      if (!cut) break;
    }
    if (idx.length === 3) { const [a, b, c] = idx.map(k => pts[k]); tris.push(ccw ? [a, b, c] : [a, c, b]); }
    // Dos triángulos vecinos que forman un cuadrilátero convexo van en una sola cara (4 vértices en vez de 8).
    const faces = [], used = new Set();
    for (let i = 0; i < tris.length; i++) {
      if (used.has(i)) continue;
      let face = null;
      for (let e = 0; e < 3 && !face; e++) {
        const r = tris[i][e], p = tris[i][(e + 1) % 3], q = tris[i][(e + 2) % 3];
        for (let j = i + 1; j < tris.length && !face; j++) {
          if (used.has(j)) continue;
          for (let g = 0; g < 3; g++) {
            const d = tris[j][g], q2 = tris[j][(g + 1) % 3], p2 = tris[j][(g + 2) % 3];
            if (q2 !== q || p2 !== p) continue;
            const f = [r, p, d, q], cv = k => area(f[k], f[(k + 1) % 4], f[(k + 2) % 4]) > 1e-9;
            if (cv(0) && cv(1) && cv(2) && cv(3)) { face = f; used.add(j); }
            break;
          }
        }
      }
      faces.push(face || [tris[i][0], tris[i][1], tris[i][2], tris[i][2]]);
    }
    for (const [a, b, c, d] of faces) {
      quad([[a[0], a[1], ZM], [b[0], b[1], ZM], [c[0], c[1], ZM], [d[0], d[1], ZM]], [0, 0, 1], U(1));
      quad([[a[0], a[1], -ZM], [d[0], d[1], -ZM], [c[0], c[1], -ZM], [b[0], b[1], -ZM]], [0, 0, -1], U(1));
    }

    const ZS = .06;
    for (let j = 0; scales && !lod && j * SH < 12; j++) {
      const off = (j & 1) * SW / 2, cy = j * SH;
      for (let cx = off - 6 * SW; cx < 13.5; cx += SW) {
        for (let k = 0; k < SEG; k++) {
          const a0 = Math.PI * k / SEG, a1 = Math.PI * (k + 1) / SEG;
          const p0 = [cx + RX * Math.cos(a0), -(cy + RY * Math.sin(a0))], p1 = [cx + RX * Math.cos(a1), -(cy + RY * Math.sin(a1))];
          const mx = (p0[0] + p1[0]) / 2, my = (p0[1] + p1[1]) / 2;
          if (!inside(mx, my)) continue;
          const dx = p1[0] - p0[0], dy = p1[1] - p0[1], l = Math.hypot(dx, dy), nx = -dy / l * LW / 2, ny = dx / l * LW / 2;
          const q = [[p0[0] + nx, p0[1] + ny], [p1[0] + nx, p1[1] + ny], [p1[0] - nx, p1[1] - ny], [p0[0] - nx, p0[1] - ny]];
          quad(q.map(v => [v[0], v[1], ZS]), [0, 0, 1], U(2));
          quad([3, 2, 1, 0].map(i => [q[i][0], q[i][1], -ZS]), [0, 0, -1], U(2));
        }
      }
    }

    // caps: tapas de los extremos (0 = ninguna, 1 = inicio, 2 = final, 3 = las dos). Los tramos de un nervio no las necesitan entre sí.
    function bar(p, q, w, h, u, caps = 3) {
      const dx = q[0] - p[0], dy = q[1] - p[1], l = Math.hypot(dx, dy), tx = dx / l, ty = dy / l, nx = -ty * w / 2, ny = tx * w / 2;
      const c = [[p[0] + nx, p[1] + ny], [q[0] + nx, q[1] + ny], [q[0] - nx, q[1] - ny], [p[0] - nx, p[1] - ny]];
      const z0 = -h / 2, z1 = h / 2, v = (k, z) => [c[k][0], c[k][1], z];
      quad([v(0, z1), v(3, z1), v(2, z1), v(1, z1)], [0, 0, 1], u);
      quad([v(0, z0), v(1, z0), v(2, z0), v(3, z0)], [0, 0, -1], u);
      quad([v(0, z0), v(0, z1), v(1, z1), v(1, z0)], [-ty, tx, 0], u);
      quad([v(3, z0), v(2, z0), v(2, z1), v(3, z1)], [ty, -tx, 0], u);
      if (lod) return;
      if (caps & 1) quad([v(0, z0), v(3, z0), v(3, z1), v(0, z1)], [-tx, -ty, 0], u);
      if (caps & 2) quad([v(1, z0), v(1, z1), v(2, z1), v(2, z0)], [tx, ty, 0], u);
    }
    function rib(p, c, q, n) {
      let a = p;
      if (lod) n = 3;
      for (let i = 1; i <= n; i++) { const b = bez(p, c, q, i / n); bar(a, b, .34 * th, .3 * th, U(3), (i === 1 ? 1 : 0) | (i === n ? 2 : 0)); a = b; }
    }

    bar([-1.8, 0], F, .85 * th, .85 * th, U(0));
    bar([11.5, 0], [12.7, 0], 1.1 * th, 1.1 * th, U(0));
    bar([0, 0], D, .75 * th, .75 * th, U(0));
    rib([.9, -.9], [5.4, -1.9], E, 10);
    rib([-.6, -.9], [-2.5, -4.6], C, 10);
    bar([-.7 * th, 0], [.7 * th, 0], 1.4 * th, 1.4 * th, U(4));
    return new Float32Array(out);
  }


  const KEYS = [[-8, 70], [3, 66], [15, 63], [37, 66], [50, 70], [63, 76], [73, 82], [74, 88],
    [65, 90], [56, 90], [44, 90], [24, 90], [7, 88], [-7, 84], [-11, 78], [-12, 73]];
  const REST = [-8, 70];
  function pose(t) {
    const n = KEYS.length, f = ((t / PERIOD) % 1 + 1) % 1 * n, i = Math.floor(f), s = f - i;
    const k = j => KEYS[((i + j) % n + n) % n];
    return [0, 1].map(c => {
      const p0 = k(-1)[c], p1 = k(0)[c], p2 = k(1)[c], p3 = k(2)[c];
      return .5 * (2 * p1 + (-p0 + p2) * s + (2 * p0 - 5 * p1 + 4 * p2 - p3) * s * s + (-p0 + 3 * p1 - 3 * p2 + p3) * s * s * s);
    });
  }
  function frames(t, amp) {
    const k = Math.min(1, amp / .3), [th, ph] = pose(t);
    const a = REST[0] + (th - REST[0]) * k, b = REST[1] + (ph - REST[1]) * k;
    return [m4.mul(m4.rz(a * D2R), m4.rx(b * D2R))];
  }
  const partMatrix = (p, F) => F[p.frame];
  const rootFor = side => m4.mul(m4.sc(side, 1, 1), m4.tr(2, 5.3, side < 0 ? -2.56 : -2.5));

  const VS = 'attribute vec3 p;attribute vec3 n;attribute vec2 uv;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec3 vp;varying vec2 vuv;varying vec2 tuv;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vp=(mv*vec4(p,1.)).xyz;vuv=uv;tuv=vec2((p.x+5.)/19.,(.8-p.y)/13.);gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec3 vp;varying vec2 vuv;varying vec2 tuv;uniform vec3 pal[5];uniform sampler2D tex;uniform float useTex;' +
    'void main(){int i=int(vuv.x*8.);vec3 c=pal[0];for(int k=0;k<5;k++){if(k==i)c=pal[k];}' +
    ' vec3 N=normalize(vn);vec3 V=normalize(-vp);float l=abs(dot(N,normalize(vec3(.35,.78,.52))));' +
    ' if(useTex>.5){gl_FragColor=vec4(texture2D(tex,tuv).rgb*(i==1?1.+.45*l:.7+.3*l),1.);return;}' +
    ' float sp=pow(max(abs(dot(N,normalize(normalize(vec3(.35,.78,.52))+V))),0.),24.);' +
    ' gl_FragColor=vec4(c*(.7+.8*l)+vec3(.1)*sp*(i==1?0.:1.),1.);}';

  function loadTex(gl, rel) {
    const t = { tex: gl.createTexture(), ok: false }, im = new Image();
    im.onload = () => {
      gl.bindTexture(gl.TEXTURE_2D, t.tex); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, im);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.REPEAT); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.REPEAT);
      t.ok = true;
    };
    const B = typeof window !== 'undefined' && window.bolt && window.bolt.call;
    if (B) window.bolt.call('cosmetics:asset', { path: rel }).then(r => { im.src = (r && r.data) || rel; }).catch(() => { im.src = rel; });
    else im.src = rel;
    return t;
  }
  root.SnowTexLoad = loadTex;

  const creator = (buildParts, PAL, rootFor, texPath) => function create(gl) {
    const sh = (ty, src) => { const s = gl.createShader(ty); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
    const prog = gl.createProgram(); gl.attachShader(prog, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(prog, sh(gl.FRAGMENT_SHADER, FS));
    gl.bindAttribLocation(prog, 0, 'p'); gl.bindAttribLocation(prog, 1, 'n'); gl.bindAttribLocation(prog, 2, 'uv'); gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));
    const Ul = { mvp: gl.getUniformLocation(prog, 'mvp'), mv: gl.getUniformLocation(prog, 'mv'), pal: gl.getUniformLocation(prog, 'pal'), tex: gl.getUniformLocation(prog, 'tex'), useTex: gl.getUniformLocation(prog, 'useTex') };
    const T = texPath ? loadTex(gl, texPath) : null;
    const parts = buildParts().map(p => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, p.v, gl.STATIC_DRAW); return Object.assign({ b, n: p.v.length / 8 }, p); });
    const palFlat = new Float32Array(PAL.flat());
    return {
      draw(vp, view, t, flapAmp) {
        const prev = gl.getParameter(gl.CURRENT_PROGRAM);
        gl.useProgram(prog); gl.uniform3fv(Ul.pal, palFlat);
        const on = !!(T && T.ok); gl.uniform1f(Ul.useTex, on ? 1 : 0);
        if (on) { gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, T.tex); gl.uniform1i(Ul.tex, 0); }
        const F = frames(t, flapAmp == null ? .3 : flapAmp);
        for (const side of [1, -1]) {
          const rt = rootFor(side);
          for (const p of parts) {
            const model = m4.mul(rt, partMatrix(p, F));
            gl.bindBuffer(gl.ARRAY_BUFFER, p.b);
            gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 32, 0);
            gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 32, 12);
            gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 2, gl.FLOAT, false, 32, 24);
            gl.uniformMatrix4fv(Ul.mvp, false, m4.mul(vp, model)); gl.uniformMatrix4fv(Ul.mv, false, m4.mul(view, model));
            gl.drawArrays(gl.TRIANGLES, 0, p.n);
          }
        }
        gl.useProgram(prev);
      }
    };
  };

  const thumbView = t => m4.mul(m4.tr(0, -3, -46), m4.mul(m4.rx(.62), m4.ry(Math.PI + .35 * Math.sin(t / 3 * Math.PI * 2))));

  function make(scales, PAL, size, th, tex) {
    const buildParts = lod => [{ kind: 0, frame: 0, gph: 0, v: build(scales, th, lod) }];
    const rootK = side => m4.mul(rootFor(side), m4.sc(size, size, size));
    return { create: creator(buildParts, PAL, rootK, tex), m4, PERIOD, PAL, thumbView, _bake: { parts: buildParts, frames, partMatrix, rootFor: rootK } };
  }
  root.WingsBlack3D = make(true, PAL_BLACK, 1, 1);
  root.WingsSnow3D = make(false, PAL_SNOW, .72, .62);
  root.WingsTheme = {};
  for (const t of root.SnowThemes || []) root.WingsTheme[t.id] = make(false, PAL_TEX, .72, .62, 'cosmetics/textures/' + t.id + '.png');
})(typeof window !== 'undefined' ? window : globalThis);
