(function (root) {
  const TAU = Math.PI * 2, LOOP = 6, PERIOD = 3;

  const m4 = {
    id() { return new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]); },
    mul(a, b) { const o = new Float32Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) { let v = 0; for (let k = 0; k < 4; k++) v += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = v; } return o; },
    tr(x, y, z) { const o = m4.id(); o[12] = x; o[13] = y; o[14] = z; return o; },
    sc(x, y, z) { const o = m4.id(); o[0] = x; o[5] = y; o[10] = z; return o; },
    rx(a) { const o = m4.id(), c = Math.cos(a), s = Math.sin(a); o[5] = c; o[6] = s; o[9] = -s; o[10] = c; return o; },
    ry(a) { const o = m4.id(), c = Math.cos(a), s = Math.sin(a); o[0] = c; o[2] = -s; o[8] = s; o[10] = c; return o; },
    rz(a) { const o = m4.id(), c = Math.cos(a), s = Math.sin(a); o[0] = c; o[1] = s; o[4] = -s; o[5] = c; return o; },
    persp(fov, asp, n, f) { const t = 1 / Math.tan(fov / 2), o = new Float32Array(16); o[0] = t / asp; o[5] = t; o[10] = (f + n) / (n - f); o[11] = -1; o[14] = 2 * f * n / (n - f); return o; }
  };

  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const norm = v => { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0] / l, v[1] / l, v[2] / l]; };

  function featherData(L, W, curl, S, C) {
    S = S || 14; C = C || 10; const out = [];
    const P = (s, t) => {
      s = Math.min(1, Math.max(0, s));
      const w = W * Math.pow(Math.max(0, 1 - Math.pow(s, 2.6)), .55) * (1 - .3 * s);
      const ridge = .55 * (1 - Math.abs(t)) * (.95 - .45 * s) * Math.min(1, W / 3.4);
      return [L * s, t * w / 2, ridge + .1 * t * t + curl * L * s * s * .16];
    };
    const N = (s, t) => {
      const e = .02, et = .09, a = P(s + e, t), b = P(s - e, t), c = P(s, t + et), d = P(s, t - et);
      return norm(cross([a[0] - b[0], a[1] - b[1], a[2] - b[2]], [c[0] - d[0], c[1] - d[1], c[2] - d[2]]));
    };
    const V = (s, t) => { const p = P(s, t), n = N(s, t); return [p[0], p[1], p[2], n[0], n[1], n[2], s, t]; };
    for (let i = 0; i < S; i++) for (let j = 0; j < C; j++) {
      const s0 = i / S, s1 = (i + 1) / S, t0 = -1 + 2 * j / C, t1 = -1 + 2 * (j + 1) / C;
      const q = [V(s0, t0), V(s1, t0), V(s1, t1), V(s0, t1)];
      for (const k of [0, 1, 2, 0, 2, 3]) out.push(...q[k]);
    }
    return new Float32Array(out);
  }
  function boneData(len, r0, r1, R, A) {
    R = R || 5; A = A || 10; const out = [];
    const V = (i, a) => { const x = len * i / R, r = r0 + (r1 - r0) * i / R, ca = Math.cos(a), sa = Math.sin(a); return [x, r * ca, r * sa, 0, ca, sa, .3, .5]; };
    for (let i = 0; i < R; i++) for (let j = 0; j < A; j++) {
      const a0 = j / A * TAU, a1 = (j + 1) / A * TAU, q = [V(i, a0), V(i + 1, a0), V(i + 1, a1), V(i, a1)];
      for (const k of [0, 1, 2, 0, 2, 3]) out.push(...q[k]);
    }
    return new Float32Array(out);
  }

  const BONES = [{ len: 7, r0: .62, r1: .5, rest: 55 }, { len: 9.5, r0: .5, r1: .4, rest: 25 }, { len: 9, r0: .4, r1: .28, rest: 8 }];
  const FEATHERS = [];
  const add = (bone, n, u0, u1, a0, a1, L0, L1, W, z, curl) => {
    for (let j = 0; j < n; j++) { const f = n > 1 ? j / (n - 1) : 0; FEATHERS.push({ bone, u: u0 + (u1 - u0) * f, abs: (a0 + (a1 - a0) * f) * Math.PI / 180, L: L0 + (L1 - L0) * Math.sin(Math.PI * Math.min(1, f * 1.05)) * 0 + (L1 - L0) * f, W, z, curl, idx: FEATHERS.length }); }
  };
  add(0, 5, .15, 1, -92, -78, 7, 8, 3.0, -.9, .6);
  add(1, 6, .1, 1, -74, -50, 6.5, 8.5, 3.0, -.85, .6);
  add(2, 6, .1, 1, -48, -12, 7.5, 6, 2.8, -.8, .5);
  add(0, 5, .2, 1, -95, -80, 10, 12.5, 4.0, -.45, .8);
  add(1, 6, .12, 1, -78, -52, 14, 17.5, 3.8, -.4, .8);
  add(2, 7, .05, 1, -52, -6, 21, 11, 3.6, -.05, .6);

  function skeleton(t, flapAmp) {
    const ph = TAU * t / PERIOD, mats = [];
    const ang = BONES.map((b, i) => b.rest * Math.PI / 180 + flapAmp * Math.sin(ph - .55 * i) * (.42 + .3 * i) + .05 * Math.sin(ph * 2 - i));
    let M = m4.rz(ang[0]); mats.push(M);
    for (let i = 1; i < BONES.length; i++) { M = m4.mul(M, m4.mul(m4.tr(BONES[i - 1].len, 0, 0), m4.rz(ang[i] - ang[i - 1]))); mats.push(M); }
    return { mats, ang, ph };
  }
  function featherMatrix(f, sk) {
    const b = BONES[f.bone], rel = f.abs - b.rest * Math.PI / 180;
    const flutter = .085 * Math.sin(sk.ph * 2 - f.idx * .42 - f.bone * .6);
    return m4.mul(sk.mats[f.bone], m4.mul(m4.tr(f.u * b.len, 0, f.z), m4.rz(rel + flutter)));
  }
  const rootFor = side => m4.mul(m4.sc(side, 1, 1), m4.mul(m4.tr(1.4, 3.5, -2.5), m4.mul(m4.ry(.5), m4.mul(m4.rz(.08), m4.sc(.78, .78, .78)))));

  const VS = 'attribute vec3 p;attribute vec3 n;attribute vec2 uv;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec3 vp;varying vec2 vuv;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vp=(mv*vec4(p,1.)).xyz;vuv=uv;gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec3 vp;varying vec2 vuv;uniform float t;uniform float gph;uniform float isBone;' +
    'void main(){' +
    ' vec3 V=normalize(-vp);vec3 N=normalize(vn);if(dot(N,V)<0.)N=-N;' +
    ' vec3 L=normalize(vec3(.45,.65,.7));vec3 H=normalize(L+V);' +
    ' float nl=max(dot(N,L),0.);' +
    ' float barb=.5+.5*sin(vuv.x*95.-abs(vuv.y)*26.);' +
    ' vec3 base=mix(vec3(.010,.013,.030),vec3(.018,.040,.130),vuv.x*.7);' +
    ' base*=.78+.22*barb;' +
    ' vec3 col=base*(.55+1.5*nl);' +
    ' float sp=pow(max(dot(N,H),0.),38.)*(.45+.55*barb);' +
    ' col+=vec3(.42,.68,1.)*sp*.7;' +
    ' float rim=pow(1.-max(dot(N,V),0.),2.4);' +
    ' col+=vec3(.06,.34,1.)*rim*.8;' +
    ' float wave=.5+.5*sin(6.2832*(t/' + PERIOD.toFixed(1) + '-vuv.x*.35-gph));' +
    ' float ra=1.-smoothstep(0.,.16,abs(vuv.y));' +
    ' float ed=smoothstep(.78,1.,abs(vuv.y));' +
    ' float tp=smoothstep(.8,1.,vuv.x);' +
    ' float em=(ra*1.05+ed*.5+tp*.8)*(1.-isBone)*(.5+.65*wave);' +
    ' col+=vec3(.12,.55,1.)*em+vec3(.4,.8,1.)*em*em*.35;' +
    ' gl_FragColor=vec4(col,1.);}';

  function compile(gl) {
    const sh = (ty, src) => { const s = gl.createShader(ty); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
    const pr = gl.createProgram(); gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS));
    gl.bindAttribLocation(pr, 0, 'p'); gl.bindAttribLocation(pr, 1, 'n'); gl.bindAttribLocation(pr, 2, 'uv'); gl.linkProgram(pr);
    if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(pr));
    return pr;
  }

  function create(gl) {
    const prog = compile(gl);
    const U = { mvp: gl.getUniformLocation(prog, 'mvp'), mv: gl.getUniformLocation(prog, 'mv'), t: gl.getUniformLocation(prog, 't'), gph: gl.getUniformLocation(prog, 'gph'), bone: gl.getUniformLocation(prog, 'isBone') };
    const buf = d => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, d, gl.STATIC_DRAW); return { b, n: d.length / 8 }; };
    const bones = BONES.map(b => buf(boneData(b.len + .6, b.r0, b.r1)));
    const feathers = FEATHERS.map(f => buf(featherData(f.L, f.W * 1.45, f.curl)));
    const drawMesh = (m, model, vp, view) => {
      gl.bindBuffer(gl.ARRAY_BUFFER, m.b);
      gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 32, 0);
      gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 32, 12);
      gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 2, gl.FLOAT, false, 32, 24);
      gl.uniformMatrix4fv(U.mvp, false, m4.mul(vp, model)); gl.uniformMatrix4fv(U.mv, false, m4.mul(view, model));
      gl.drawArrays(gl.TRIANGLES, 0, m.n);
    };
    return {
      draw(vp, view, t, flapAmp) {
        const prev = gl.getParameter(gl.CURRENT_PROGRAM);
        gl.useProgram(prog); gl.uniform1f(U.t, t);
        const sk = skeleton(t, flapAmp == null ? .3 : flapAmp);
        for (const side of [1, -1]) {
          const root = rootFor(side);
          gl.uniform1f(U.bone, 1); gl.uniform1f(U.gph, 0);
          bones.forEach((m, i) => drawMesh(m, m4.mul(root, sk.mats[i]), vp, view));
          gl.uniform1f(U.bone, 0);
          FEATHERS.forEach((f, i) => { gl.uniform1f(U.gph, (f.idx % 9) / 9 * .5 + f.bone * .08); drawMesh(feathers[i], m4.mul(root, featherMatrix(f, sk)), vp, view); });
        }
        gl.useProgram(prev);
      }
    };
  }

  function exportOBJ() {
    const sk = skeleton(0, 0), lines = ['# Alas Noche Azul (un ala; la otra es su espejo en X)'];
    let vi = 1;
    const put = (name, data, M) => {
      lines.push('o ' + name);
      for (let i = 0; i < data.length; i += 8) {
        const x = data[i], y = data[i + 1], z = data[i + 2];
        lines.push('v ' + [M[0] * x + M[4] * y + M[8] * z + M[12], M[1] * x + M[5] * y + M[9] * z + M[13], M[2] * x + M[6] * y + M[10] * z + M[14]].map(v => v.toFixed(4)).join(' '));
      }
      for (let i = 0; i < data.length; i += 8) lines.push('vn ' + [M[0] * data[i + 3] + M[4] * data[i + 4] + M[8] * data[i + 5], M[1] * data[i + 3] + M[5] * data[i + 4] + M[9] * data[i + 5], M[2] * data[i + 3] + M[6] * data[i + 4] + M[10] * data[i + 5]].map(v => v.toFixed(4)).join(' '));
      for (let i = 0; i < data.length; i += 8) lines.push('vt ' + data[i + 6].toFixed(4) + ' ' + ((data[i + 7] + 1) / 2).toFixed(4));
      for (let i = 0; i < data.length / 8; i += 3) { const a = vi + i, b = a + 1, c = a + 2; lines.push(`f ${a}/${a}/${a} ${b}/${b}/${b} ${c}/${c}/${c}`); }
      vi += data.length / 8;
    };
    const root = rootFor(1);
    BONES.forEach((b, i) => put('hueso_' + i, boneData(b.len + .6, b.r0, b.r1), m4.mul(root, sk.mats[i])));
    FEATHERS.forEach(f => put('pluma_' + f.idx, featherData(f.L, f.W * 1.45, f.curl), m4.mul(root, featherMatrix(f, sk))));
    return lines.join('\n') + '\n';
  }

  root.Wings3D = { create, exportOBJ, m4, LOOP, PERIOD,
    _bake: { BONES, FEATHERS, skeleton, featherMatrix, rootFor, featherData, boneData } };
})(typeof window !== 'undefined' ? window : globalThis);
