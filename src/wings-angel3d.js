(function (root) {
  const PERIOD = 3.2, D2R = Math.PI / 180;
  const m4 = root.Wings3D ? root.Wings3D.m4 : null;

  const SPRITE = [
    '......OOOO........',
    '....OOWWWWOO......',
    '...OWWWWWWWWO.....',
    '..OWWLLLLLWWWO....',
    '.OWLLLLLLLLLWWO...',
    'OWLLMMMMMMLLLWO...',
    'OWLMMMMMMMMMLLWO..',
    'OLMMDMMMMMMMMLWO..',
    'OLMDMMDMMMMMMMLWO.',
    'OMDMMDMMDMMMMMLWO.',
    'OMDMDMMDMMDMMMMLWO',
    '.OMDMDMMDMMDMMMLWO',
    '.OSMDMDMMDMMDMMMLO',
    '..OSMDMDMMDMMDMMLO',
    '...OSMDMDMMDMMDMLO',
    '....OSMDMDMMDMMMLO',
    '.....OOSMDMDMMDMLO',
    '.......OOSMDMMDMO.',
    '.........OOSMDMO..',
    '...........OOOO...'
  ];
  const CODES = 'OWLMDS';
  const PAL = [[.55, .58, .66], [.97, .97, .98], [.88, .89, .92], [.76, .78, .83], [.60, .63, .70], [.42, .47, .60]];
  const W = SPRITE[0].length, H = SPRITE.length, SPLIT = 8, ROOT_ROW = 6;

  function slab(x0, x1) {
    const out = [];
    const at = (c, r) => c >= 0 && c < W && r >= 0 && r < H && SPRITE[r][c] !== '.';
    const quad = (p, n, u) => { for (const k of [0, 1, 2, 0, 2, 3]) out.push(p[k][0], p[k][1], p[k][2], n[0], n[1], n[2], u, 0); };
    for (let r = 0; r < H; r++) for (let c = x0; c < x1; c++) {
      if (!at(c, r)) continue;
      const u = (CODES.indexOf(SPRITE[r][c]) + .5) / 8;
      const x = c - x0, y = ROOT_ROW - r, X = x + 1, Y = y - 1;
      quad([[x, Y, 0], [X, Y, 0], [X, y, 0], [x, y, 0]], [0, 0, -1], u);
      quad([[x, Y, 1], [x, y, 1], [X, y, 1], [X, Y, 1]], [0, 0, 1], u);
      if (!at(c, r - 1)) quad([[x, y, 0], [X, y, 0], [X, y, 1], [x, y, 1]], [0, 1, 0], u);
      if (!at(c, r + 1)) quad([[x, Y, 0], [x, Y, 1], [X, Y, 1], [X, Y, 0]], [0, -1, 0], u);
      if (!at(c - 1, r) && c !== x0) quad([[x, Y, 0], [x, y, 0], [x, y, 1], [x, Y, 1]], [-1, 0, 0], u);
      if (!at(c + 1, r) && c !== x1 - 1) quad([[X, Y, 0], [X, Y, 1], [X, y, 1], [X, y, 0]], [1, 0, 0], u);
    }
    return new Float32Array(out);
  }

  function buildParts() {
    return [{ kind: 0, frame: 0, gph: 0, v: slab(0, SPLIT) }, { kind: 0, frame: 1, gph: 0, v: slab(SPLIT, W) }];
  }

  function frames(t, amp) {
    const ph = Math.PI * 2 * t / PERIOD, k = amp / .3;
    const inner = m4.mul(m4.ry((-14 * Math.sin(ph) * k) * D2R), m4.rz((4 * Math.sin(ph - .4) * k) * D2R));
    const outer = m4.mul(inner, m4.mul(m4.tr(SPLIT, 0, 0), m4.ry((-10 * Math.sin(ph - .7) * k) * D2R)));
    return [inner, outer];
  }
  const partMatrix = (p, F) => F[p.frame];
  const rootFor = side => m4.mul(m4.sc(side, 1, 1), m4.mul(m4.tr(1.8, 4.4, -2.3), m4.mul(m4.ry(.7), m4.mul(m4.rz(.14), m4.sc(.85, .85, .85)))));

  const VS = 'attribute vec3 p;attribute vec3 n;attribute vec2 uv;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec2 vuv;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vuv=uv;gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec2 vuv;' +
    'uniform vec3 pal[6];' +
    'void main(){int i=int(vuv.x*8.);vec3 c=pal[0];' +
    ' for(int k=0;k<6;k++){if(k==i)c=pal[k];}' +
    ' vec3 N=normalize(vn);float l=abs(dot(N,normalize(vec3(.35,.78,.52))));' +
    ' gl_FragColor=vec4(c*(.72+.36*l),1.);}';

  function create(gl) {
    const sh = (ty, src) => { const s = gl.createShader(ty); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
    const prog = gl.createProgram(); gl.attachShader(prog, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(prog, sh(gl.FRAGMENT_SHADER, FS));
    gl.bindAttribLocation(prog, 0, 'p'); gl.bindAttribLocation(prog, 1, 'n'); gl.bindAttribLocation(prog, 2, 'uv'); gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));
    const U = { mvp: gl.getUniformLocation(prog, 'mvp'), mv: gl.getUniformLocation(prog, 'mv'), pal: gl.getUniformLocation(prog, 'pal') };
    const parts = buildParts().map(p => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, p.v, gl.STATIC_DRAW); return Object.assign({ b, n: p.v.length / 8 }, p); });
    const palFlat = new Float32Array(PAL.flat());
    return {
      draw(vp, view, t, flapAmp) {
        const prev = gl.getParameter(gl.CURRENT_PROGRAM);
        gl.useProgram(prog); gl.uniform3fv(U.pal, palFlat);
        const F = frames(t, flapAmp == null ? .3 : flapAmp);
        for (const side of [1, -1]) {
          const rt = rootFor(side);
          for (const p of parts) {
            const model = m4.mul(rt, partMatrix(p, F));
            gl.bindBuffer(gl.ARRAY_BUFFER, p.b);
            gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 32, 0);
            gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 32, 12);
            gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 2, gl.FLOAT, false, 32, 24);
            gl.uniformMatrix4fv(U.mvp, false, m4.mul(vp, model)); gl.uniformMatrix4fv(U.mv, false, m4.mul(view, model));
            gl.drawArrays(gl.TRIANGLES, 0, p.n);
          }
        }
        gl.useProgram(prev);
      }
    };
  }

  root.WingsAngel3D = { create, m4, PERIOD, PAL,
    _bake: { parts: buildParts, frames, partMatrix, rootFor } };
})(typeof window !== 'undefined' ? window : globalThis);
