(function (root) {
  const PERIOD = 2.4, TAU = Math.PI * 2;
  const m4 = root.Wings3D ? root.Wings3D.m4 : null;

  const PAL = [[.09, .36, .77], [.06, .25, .58], [.95, .97, 1], [.06, .17, .44], [.08, .32, .7]];
  const U = i => (i + .5) / 8;

  const EMBLEM = [
    '..................',
    '..................',
    '.............W....',
    '........W..WWW....',
    '.......WWWWWWW....',
    '......WWWWWWW.....',
    '.....WWW..WW......',
    '....WWW..WW.......',
    '....WW.W....W.....',
    '....WWWWW.........',
    '.....WWWWWW.......',
    '.....WWWWWWW......',
    '....WW..WWWWW.....',
    '.....W....WWW.....',
    '.......W...WW.....',
    '......WWWWWWW.....',
    '.....WWWWWW.......',
    '.....W............',
    '..................',
    '..................'
  ];

  const E = 4.6, Y0 = 4.3, Y1 = 6.2;
  const KX = 1.1, KY0 = 4.15, KY1 = 6.35, KZ = .5;
  const TW = .95, TL = 4.3, TT = .2;

  function mesh() {
    const out = [];
    const quad = (p, n, u, col) => {
      const d = col ? 1 + Math.round(col[0] * 255) * 65536 + Math.round(col[1] * 255) * 256 + Math.round(col[2] * 255) : 0;
      for (const k of [0, 1, 2, 0, 2, 3]) out.push(p[k][0], p[k][1], p[k][2], n[0], n[1], n[2], u, d);
    };
    function star(c, ax, ay, n, r) {
      const k = r * .3, P = (a, b) => [c[0] + ax[0] * a + ay[0] * b, c[1] + ax[1] * a + ay[1] * b, c[2] + ax[2] * a + ay[2] * b];
      const o = P(0, 0);
      for (const [a, b] of [[[0, r], [k, k]], [[k, k], [r, 0]], [[r, 0], [k, -k]], [[k, -k], [0, -r]], [[0, -r], [-k, -k]], [[-k, -k], [-r, 0]], [[-r, 0], [-k, k]], [[-k, k], [0, r]]]) {
        const p1 = P(a[0], a[1]), p2 = P(b[0], b[1]);
        quad([o, p1, p2, p2], n, U(2));
      }
    }
    return { out, quad, star };
  }

  function band(o) {
    const { out, quad, star } = mesh();
    const faces = [[[0, 0, 1], [-1, 0, 0], [0, 0, E]], [[0, 0, -1], [1, 0, 0], [0, 0, -E]], [[1, 0, 0], [0, 0, 1], [E, 0, 0]], [[-1, 0, 0], [0, 0, -1], [-E, 0, 0]]];
    for (const [n, a, c] of faces) {
      const P = (s, y) => [c[0] + a[0] * s, y, c[2] + a[2] * s];
      quad([P(-E, Y0), P(E, Y0), P(E, Y1), P(-E, Y1)], n, U(0));
      for (let i = 0, s = -E + .9; o.stars && s < E - .5; s += 1.45, i++) {
        if (n[2] === -1 && Math.abs(s) < KX + .5) continue;
        const y = i % 2 ? 5.75 : 4.8, d = .015;
        star([c[0] + a[0] * s + n[0] * d, y, c[2] + a[2] * s + n[2] * d], a, [0, 1, 0], n, .3);
      }
    }
    for (const [y, ny] of [[Y1, 1], [Y0, -1]]) {
      const r = 4.45;
      const ring = [[[-E, E], [E, E], [r, r], [-r, r]], [[E, E], [E, -E], [r, -r], [r, r]], [[E, -E], [-E, -E], [-r, -r], [r, -r]], [[-E, -E], [-E, E], [-r, r], [-r, -r]]];
      for (const q of ring) {
        const p = q.map(([x, z]) => [x, y, z]);
        quad(ny > 0 ? [p[0], p[3], p[2], p[1]] : p, [0, ny, 0], U(1));
      }
    }
    const z0 = -E, z1 = -E - KZ;
    const bx = (x0, y0, x1, y1, za, zb, u) => {
      quad([[x0, y0, zb], [x0, y1, zb], [x1, y1, zb], [x1, y0, zb]], [0, 0, -1], u);
      quad([[x0, y1, za], [x0, y1, zb], [x0, y0, zb], [x0, y0, za]], [-1, 0, 0], U(1));
      quad([[x1, y0, za], [x1, y0, zb], [x1, y1, zb], [x1, y1, za]], [1, 0, 0], U(1));
      quad([[x0, y1, za], [x1, y1, za], [x1, y1, zb], [x0, y1, zb]], [0, 1, 0], U(1));
      quad([[x0, y0, zb], [x1, y0, zb], [x1, y0, za], [x0, y0, za]], [0, -1, 0], U(1));
    };
    bx(-KX, KY0, KX, KY1, z0, z1, U(4));
    const n = EMBLEM[0].length, rows = EMBLEM.length, w = 1.85, cell = w / n, h = cell * rows, ex0 = -w / 2, ey1 = (KY0 + KY1) / 2 + h / 2, ez = z1 - .02;
    if (o.emblem || o.knot) EMBLEM.forEach((row, r) => {
      let c = 0;
      while (c < n) {
        const ch = row[c]; let e = c; while (e < n && row[e] === ch) e++;
        if (ch === 'W' || (ch === 'N' && o.emblem)) {
          const xa = -(ex0 + c * cell), xb = -(ex0 + e * cell), ya = ey1 - (r + 1) * cell, yb = ey1 - r * cell;
          quad([[xa, ya, ez], [xa, yb, ez], [xb, yb, ez], [xb, ya, ez]], [0, 0, -1], ch === 'W' ? U(2) : U(3), o.emblem ? null : o.knot);
        }
        c = e;
      }
    });
    return new Float32Array(out);
  }

  function tail(o) {
    const { out, quad, star } = mesh();
    const x0 = -TW / 2, x1 = TW / 2, y0 = -TL, y1 = 0, za = 0, zb = -TT;
    quad([[x0, y0, zb], [x0, y1, zb], [x1, y1, zb], [x1, y0, zb]], [0, 0, -1], U(0));
    quad([[x0, y0, za], [x1, y0, za], [x1, y1, za], [x0, y1, za]], [0, 0, 1], U(1));
    quad([[x0, y1, za], [x0, y1, zb], [x0, y0, zb], [x0, y0, za]], [-1, 0, 0], U(1));
    quad([[x1, y0, za], [x1, y0, zb], [x1, y1, zb], [x1, y1, za]], [1, 0, 0], U(1));
    quad([[x0, y0, zb], [x1, y0, zb], [x1, y0, za], [x0, y0, za]], [0, -1, 0], U(1));
    if (o.stars) for (const [x, y, r] of [[-.12, -1.1, .24], [.16, -2.3, .21], [-.1, -3.5, .23]]) star([x, y, zb - .015], [1, 0, 0], [0, 1, 0], [0, 0, -1], r);
    return new Float32Array(out);
  }


  function frames(t, amp) {
    const k = amp == null ? 1 : amp / .3, ph = TAU * t / PERIOD;
    const F = [m4.id()];
    for (const s of [1, -1]) {
      const sw = Math.sin(ph + (s > 0 ? 0 : 1.1)) * k;
      F.push(m4.mul(m4.tr(s * .5, KY0 + .3, -E - .2), m4.mul(m4.rz(s * (.24 + .03 * sw)), m4.rx(.03 + .04 * sw))));
    }
    return F;
  }
  const partMatrix = (p, F) => F[p.frame];
  const rootFor = () => m4.id();

  const VS = 'attribute vec3 p;attribute vec3 n;attribute vec2 uv;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec2 vuv;varying vec2 tuv;varying vec3 vdec;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vuv=uv;tuv=vec2((p.x+p.z)/20.+.5,(p.y+6.)/12.5);' +
    'float d=uv.y-1.;vdec=d>-.5?vec3(floor(d/65536.),mod(floor(d/256.),256.),mod(d,256.))/255.:vec3(-1.);gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec2 vuv;varying vec2 tuv;varying vec3 vdec;uniform vec3 pal[5];uniform sampler2D tex;uniform float useTex;' +
    'void main(){int i=int(vuv.x*8.);vec3 c=pal[0];for(int k=0;k<5;k++){if(k==i)c=pal[k];}' +
    ' float l=abs(dot(normalize(vn),normalize(vec3(.35,.78,.52))));' +
    ' if(vdec.x>-.5){gl_FragColor=vec4(vdec*(.85+.3*l),1.);return;}' +
    ' if(useTex>.5){gl_FragColor=vec4(texture2D(tex,tuv).rgb*(i==1?.7+.3*l:1.+.45*l),1.);return;}' +
    ' gl_FragColor=vec4(c*(.72+.4*l),1.);}';

  const creator = (buildParts, PAL, texPath) => function create(gl) {
    const sh = (ty, src) => { const s = gl.createShader(ty); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
    const prog = gl.createProgram(); gl.attachShader(prog, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(prog, sh(gl.FRAGMENT_SHADER, FS));
    gl.bindAttribLocation(prog, 0, 'p'); gl.bindAttribLocation(prog, 1, 'n'); gl.bindAttribLocation(prog, 2, 'uv'); gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));
    const Ul = { mvp: gl.getUniformLocation(prog, 'mvp'), mv: gl.getUniformLocation(prog, 'mv'), pal: gl.getUniformLocation(prog, 'pal'), tex: gl.getUniformLocation(prog, 'tex'), useTex: gl.getUniformLocation(prog, 'useTex') };
    const T = texPath && root.SnowTexLoad ? root.SnowTexLoad(gl, texPath) : null;
    const parts = buildParts().map(p => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, p.v, gl.STATIC_DRAW); return Object.assign({ b, n: p.v.length / 8 }, p); });
    const palFlat = new Float32Array(PAL.flat());
    return {
      draw(vp, view, t, amp) {
        const prev = gl.getParameter(gl.CURRENT_PROGRAM);
        gl.useProgram(prog); gl.uniform3fv(Ul.pal, palFlat);
        const on = !!(T && T.ok); gl.uniform1f(Ul.useTex, on ? 1 : 0);
        if (on) { gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, T.tex); gl.uniform1i(Ul.tex, 0); }
        const F = frames(t, amp);
        for (const p of parts) {
          const model = partMatrix(p, F);
          gl.bindBuffer(gl.ARRAY_BUFFER, p.b);
          gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 32, 0);
          gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 32, 12);
          gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 2, gl.FLOAT, false, 32, 24);
          gl.uniformMatrix4fv(Ul.mvp, false, m4.mul(vp, model)); gl.uniformMatrix4fv(Ul.mv, false, m4.mul(view, model));
          gl.drawArrays(gl.TRIANGLES, 0, p.n);
        }
        gl.useProgram(prev);
      }
    };
  };

  const thumbView = t => m4.mul(m4.tr(0, -3.5, -30), m4.mul(m4.rx(.3), m4.ry(Math.PI + .5 * Math.sin(t / 3 * TAU))));

  function make(o, P, tex) {
    const buildParts = () => [{ kind: 0, frame: 0, gph: 0, v: band(o) }, { kind: 0, frame: 1, gph: 0, v: tail(o) }, { kind: 0, frame: 2, gph: 0, v: tail(o) }];
    return { create: creator(buildParts, P, tex), m4, PERIOD, PAL: P, thumbView, head: true, _bake: { parts: buildParts, frames, partMatrix, rootFor } };
  }
  root.Bandana3D = make({ stars: true, emblem: true }, PAL);
  const PAL_TEX = [[.18, .1, .36], [.12, .07, .26], [.95, .97, 1], [.12, .07, .26], [.16, .09, .32]];
  root.BandanaTheme = {};
  for (const t of root.SnowThemes || []) root.BandanaTheme[t.id] = make({ knot: t.knot }, PAL_TEX, 'cosmetics/textures/' + t.id + '.png');
})(typeof window !== 'undefined' ? window : globalThis);
