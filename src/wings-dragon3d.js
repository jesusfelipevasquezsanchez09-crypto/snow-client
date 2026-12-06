(function (root) {
  const TAU = Math.PI * 2, PERIOD = 2.6, D2R = Math.PI / 180;
  const m4 = root.Wings3D ? root.Wings3D.m4 : null;
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const norm = v => { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0] / l, v[1] / l, v[2] / l]; };

  const HUMERUS = 7, FOREARM = 10.5;
  const FINGERS = [
    { a: 20, len: 17 }, { a: -16, len: 21.5 }, { a: -52, len: 19.5 }, { a: -90, len: 15.5 }
  ];

  function tube(len, r0, r1, R, A) {
    R = R || 5; A = A || 8; const out = [];
    const V = (i, a) => { const x = len * i / R, r = r0 + (r1 - r0) * i / R, ca = Math.cos(a), sa = Math.sin(a); return [x, r * ca, r * sa, 0, ca, sa, i / R, .5]; };
    for (let i = 0; i < R; i++) for (let j = 0; j < A; j++) {
      const a0 = j / A * TAU, a1 = (j + 1) / A * TAU, q = [V(i, a0), V(i + 1, a0), V(i + 1, a1), V(i, a1)];
      for (const k of [0, 1, 2, 0, 2, 3]) out.push(...q[k]);
    }
    return new Float32Array(out);
  }

  function membrane(A, la, B, lb, bow, camber, S, C) {
    S = S || 12; C = C || 10; const out = [];
    const P = (s, t) => {
      const sc = s * (1 - bow * Math.sin(Math.PI * t));
      const x = (A[0] * la * (1 - t) + B[0] * lb * t) * sc, y = (A[1] * la * (1 - t) + B[1] * lb * t) * sc;
      return [x, y, camber * Math.sin(Math.PI * t) * (.25 + .75 * sc)];
    };
    const N = (s, t) => {
      const e = .01, a = P(Math.min(1, s + e), t), b = P(Math.max(0, s - e), t), c = P(s, Math.min(1, t + e)), d = P(s, Math.max(0, t - e));
      return norm(cross([a[0] - b[0], a[1] - b[1], a[2] - b[2]], [c[0] - d[0], c[1] - d[1], c[2] - d[2]]));
    };
    const V = (s, t) => { const p = P(s, t), n = N(Math.max(.02, s), t); return [p[0], p[1], p[2], n[0], n[1], n[2], s, t]; };
    for (let i = 0; i < S; i++) for (let j = 0; j < C; j++) {
      const s0 = i / S, s1 = (i + 1) / S, t0 = j / C, t1 = (j + 1) / C;
      const q = [V(s0, t0), V(s1, t0), V(s1, t1), V(s0, t1)];
      for (const k of [0, 1, 2, 0, 2, 3]) out.push(...q[k]);
    }
    return new Float32Array(out);
  }

  const dir = deg => [Math.cos(deg * D2R), Math.sin(deg * D2R)];

  function buildParts(lo) {
    const S = lo ? 7 : 12, C = lo ? 5 : 10, R = lo ? 3 : 5, A = lo ? 6 : 8;
    const parts = [];
    parts.push({ kind: 0, frame: 0, gph: 0, v: tube(HUMERUS + .4, .62, .5, R, A), local: null });
    parts.push({ kind: 0, frame: 1, gph: 0, v: tube(FOREARM + .3, .5, .4, R, A), local: { back: FOREARM } });
    FINGERS.forEach((f, i) => {
      parts.push({ kind: 0, frame: 2, gph: 0, v: tube(f.len, .36, .14, R, A), local: { rot: f.a } });
      parts.push({ kind: 0, frame: 2, gph: 0, v: tube(1.8, .2, .02, 2, A), local: { rot: f.a, at: f.len, bend: -28 } });
    });
    parts.push({ kind: 0, frame: 2, gph: 0, v: tube(2.2, .28, .02, 2, A), local: { rot: 70, at: 0, bend: -20 } });
    for (let i = 0; i < FINGERS.length - 1; i++) {
      const a = FINGERS[i], b = FINGERS[i + 1];
      parts.push({ kind: 1, frame: 2, gph: i * .18, v: membrane(dir(a.a), a.len, dir(b.a), b.len, .2, .9, S, C), local: null });
    }
    const last = FINGERS[FINGERS.length - 1];
    const toShoulder = restWristToShoulder();
    parts.push({ kind: 1, frame: 2, gph: .6, v: membrane(dir(last.a), last.len, toShoulder.d, toShoulder.l, .28, .7, S, C), local: null });
    return parts;
  }

  const ELBOW_REST = 22, SHOULDER_REST = 12;
  function restWristToShoulder() {
    const e = ELBOW_REST * D2R;
    const wx = HUMERUS + Math.cos(e) * FOREARM, wy = Math.sin(e) * FOREARM;
    const c = Math.cos(-e), s = Math.sin(-e), x = -wx * c - -wy * s, y = -wx * s + -wy * c;
    const l = Math.hypot(x, y) * .92;
    return { d: [x / Math.hypot(x, y), y / Math.hypot(x, y)], l };
  }

  function frames(t, amp) {
    const ph = TAU * t / PERIOD;
    const flap = Math.sin(ph), lag = Math.sin(ph - .7);
    const sh = m4.mul(m4.ry(-.12 * (1 - flap) * amp / .3), m4.rz((SHOULDER_REST + 26 * amp / .3 * flap) * D2R));
    const elbow = m4.mul(sh, m4.mul(m4.tr(HUMERUS, 0, 0), m4.rz((ELBOW_REST + 5 * lag * amp / .3) * D2R)));
    const wrist = m4.mul(elbow, m4.tr(FOREARM, 0, 0));
    return [sh, elbow, wrist];
  }

  function partMatrix(p, F) {
    let M = F[p.frame];
    if (p.local && p.local.back) M = F[1];
    if (p.local && p.local.rot != null) {
      M = m4.mul(M, m4.rz(p.local.rot * D2R));
      if (p.local.at) M = m4.mul(M, m4.tr(p.local.at, 0, 0));
      if (p.local.bend) M = m4.mul(M, m4.rz(p.local.bend * D2R));
    }
    return M;
  }
  const rootFor = side => m4.mul(m4.sc(side, 1, 1), m4.mul(m4.tr(1.3, 3.2, -2.4), m4.mul(m4.ry(.45), m4.mul(m4.rz(.05), m4.sc(.76, .76, .76)))));

  const VS = 'attribute vec3 p;attribute vec3 n;attribute vec2 uv;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec3 vp;varying vec2 vuv;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vp=(mv*vec4(p,1.)).xyz;vuv=uv;gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec3 vp;varying vec2 vuv;uniform float t;uniform float gph;uniform float isBone;' +
    'void main(){' +
    ' vec3 V=normalize(-vp);vec3 N=normalize(vn);float back=dot(N,V)<0.?1.:0.;if(back>.5)N=-N;' +
    ' vec3 L=normalize(vec3(.45,.65,.7));vec3 H=normalize(L+V);float nl=max(dot(N,L),0.);' +
    ' float rim=pow(1.-max(dot(N,V),0.),2.2);' +
    ' if(isBone>.5){' +
    '  vec3 c=vec3(.055,.045,.075)*(.6+1.3*nl)+vec3(.85,.75,1.)*pow(max(dot(N,H),0.),30.)*.35+vec3(.55,.2,1.)*rim*.55;' +
    '  gl_FragColor=vec4(c,1.);return;}' +
    ' float s=vuv.x,w=vuv.y;' +
    ' vec3 base=mix(vec3(.05,.012,.09),vec3(.20,.045,.34),s);' +
    ' vec3 col=base*(.55+1.1*nl)+vec3(.30,.06,.45)*(1.-nl)*.35;' +
    ' float vein=(1.-smoothstep(0.,.05,w))+(1.-smoothstep(0.,.05,1.-w))+(1.-smoothstep(0.,.018,abs(fract(w*3.)-.5)-.48))*.0;' +
    ' float veins=max(1.-smoothstep(0.,.022,abs(w-.5)),0.)*smoothstep(.15,.9,s)*.6;' +
    ' float edge=smoothstep(.86,1.,s);' +
    ' float wave=.5+.5*sin(6.2832*(t/' + PERIOD.toFixed(1) + '-s*.5-gph));' +
    ' float em=(vein*.55+veins+edge*.9)*(.45+.75*wave);' +
    ' col+=vec3(.62,.22,1.)*em+vec3(.9,.7,1.)*em*em*.3;' +
    ' col+=vec3(.45,.12,.85)*rim*.35;' +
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
    const parts = buildParts(false).map(p => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, p.v, gl.STATIC_DRAW); return Object.assign({ b, n: p.v.length / 8 }, p); });
    return {
      draw(vp, view, t, flapAmp) {
        const prev = gl.getParameter(gl.CURRENT_PROGRAM);
        gl.useProgram(prog); gl.uniform1f(U.t, t);
        const F = frames(t, flapAmp == null ? .3 : flapAmp);
        for (const side of [1, -1]) {
          const root = rootFor(side);
          for (const p of parts) {
            const model = m4.mul(root, partMatrix(p, F));
            gl.uniform1f(U.bone, p.kind === 0 ? 1 : 0); gl.uniform1f(U.gph, p.gph);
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

  root.WingsDragon3D = { create, m4, PERIOD,
    _bake: { parts: () => buildParts(true), frames, partMatrix, rootFor } };
})(typeof window !== 'undefined' ? window : globalThis);
