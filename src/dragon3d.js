(function (root) {
  const TAU = Math.PI * 2, PERIOD = 3, FLAP = 1.5;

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
  const chain = (...ms) => ms.reduce((a, b) => m4.mul(a, b));

  const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  const norm = v => { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0] / l, v[1] / l, v[2] / l]; };
  function tri(out, a, b, c, g) {
    const n = norm(cross(sub(b, a), sub(c, a)));
    out.push(a[0], a[1], a[2], n[0], n[1], n[2], g, b[0], b[1], b[2], n[0], n[1], n[2], g, c[0], c[1], c[2], n[0], n[1], n[2], g);
  }
  function box(out, cx, y0, y1, cz, w0, w1, d0, d1, g) {
    const B = [[-w0 / 2, y0, -d0 / 2], [w0 / 2, y0, -d0 / 2], [w0 / 2, y0, d0 / 2], [-w0 / 2, y0, d0 / 2]].map(p => [p[0] + cx, p[1], p[2] + cz]);
    const T = [[-w1 / 2, y1, -d1 / 2], [w1 / 2, y1, -d1 / 2], [w1 / 2, y1, d1 / 2], [-w1 / 2, y1, d1 / 2]].map(p => [p[0] + cx, p[1], p[2] + cz]);
    const quad = (a, b, c, d) => { tri(out, a, b, c, g); tri(out, a, c, d, g); };
    for (let i = 0; i < 4; i++) { const j = (i + 1) % 4; quad(B[i], B[j], T[j], T[i]); }
    quad(T[0], T[1], T[2], T[3]); quad(B[3], B[2], B[1], B[0]);
  }

  const TAIL = [2.8, 2.4, 2.0, 1.6, 1.2], TL = 2.4;
  const DATA = {};
  (function build() {
    let o = [];
    const done = n => { DATA[n] = new Float32Array(o); o = []; };
    box(o, 0, -1.8, 1.8, 0, 4.4, 4.4, 7, 7, 0); box(o, 0, -2, -1.2, 0, 3.4, 3.4, 6.4, 6.4, .15);
    for (let i = 0; i < 6; i++) box(o, 0, 1.8, 2.8 - i * .1, 2.8 - i * 1.1, .9, .15, .9, .15, .7);
    done('body');
    box(o, 0, -1.3, 1.3, 1.2, 2.8, 2.8, 2.4, 2.4, 0); box(o, 0, -1.4, -.9, 1.2, 1.8, 1.8, 2.3, 2.3, .15); done('neck1');
    box(o, 0, -1.1, 1.1, 1.1, 2.4, 2.4, 2.2, 2.2, 0); box(o, 0, -1.2, -.8, 1.1, 1.6, 1.6, 2.1, 2.1, .15); done('neck2');
    box(o, 0, -1.4, 1.4, 1.6, 3.4, 3.4, 3.2, 3.2, 0); box(o, 0, -.8, .8, 4.3, 2.2, 2.2, 2.2, 2.2, 0);
    box(o, -.55, .8, 1.15, 5.2, .45, .45, .35, .35, .7); box(o, .55, .8, 1.15, 5.2, .45, .45, .35, .35, .7);
    box(o, 0, 1.4, 1.9, 2.5, 3.5, 3.5, 1.3, 1.3, .7);
    box(o, -1.75, .1, 1, 2.3, .3, .3, .9, .9, .55); box(o, 1.75, .1, 1, 2.3, .3, .3, .9, .9, .55);
    done('head');
    box(o, 0, -.7, .1, 2.4, 2.6, 2.6, 4.6, 4.6, .15); done('jaw');
    box(o, 0, 0, 2.6, 0, .9, .3, .9, .3, .4); done('horn');
    TAIL.forEach((h, i) => { box(o, 0, -h / 2, h / 2, -TL / 2, h, h, TL, TL, 0); box(o, 0, h / 2, h / 2 + .7, -TL / 2, .5, .1, .5, .1, .7); done('tail' + i); });
    box(o, 0, -.3, .3, -1.1, 2.4, 2.4, 2.2, 2.2, .7); done('tip');
    box(o, 2.4, -.4, .4, 0, 4.8, 4.8, .8, .8, .7); box(o, 2.4, -.15, .15, -2.2, 4.8, 4.8, 3.6, 3.6, .25); done('wingA');
    box(o, 2.2, -.35, .35, 0, 4.4, 4.4, .7, .7, .7); box(o, 2.2, -.15, .15, -2.8, 4.4, 4.4, 4.8, 4.8, .25);
    box(o, 1.3, -.3, .3, -2.8, .5, .5, 5.2, 5.2, .7); box(o, 3.5, -.3, .3, -2.4, .5, .5, 4.4, 4.4, .7); done('wingB');
    box(o, 0, -2.4, 0, 0, 1.4, 1.4, 1.6, 1.6, 0); box(o, 0, -3, -2.4, .5, 1.6, 1.6, 2.2, 2.2, .7); done('leg');
    box(o, 0, -.5, .5, 0, 1, 1, 1, 1, .9); done('cube');
    box(o, 1.78, -.1, 1.15, 2.3, .5, .5, 1.25, 1.25, 0); box(o, 1.8, .4, .62, 2.3, .5, .5, 1.3, 1.3, .7); done('lid');
    box(o, 0, 1.6, 2, 0, 3, 3, .6, .6, .95); box(o, .75, .9, 1.7, 0, .9, .9, .6, .6, .95); box(o, 0, .1, 1.1, 0, .9, .9, .6, .6, .95);
    box(o, -.75, -.7, .3, 0, .9, .9, .6, .6, .95); box(o, 0, -2, -1.2, 0, 3, 3, .6, .6, .95); done('zeta');
  })();

  const POSES = [['fly', 'Volando'], ['stand', 'De pie'], ['sit', 'Sentado'], ['sleep', 'Dormido'], ['fire', 'Lanzando fuego'], ['play', 'Jugando']];

  const bump = (x, a, b) => x > a && x < b ? Math.sin(Math.PI * (x - a) / (b - a)) : 0;
  function pose(t, op) {
    op = op || {};
    const name = op.pose || (op.fly === false ? 'stand' : 'fly'), S = op.scale || 1, sn = Math.sin, cs = Math.cos;
    const lt = ((t % PERIOD) + PERIOD) % PERIOD, w = TAU * t / FLAP, ph = TAU * t / PERIOD;
    const ox = op.x || 0, oy = op.y || 0, oz = op.z || 0, gy = op.ground == null ? oy - 16 : op.ground, hd0 = op.heading || 0;
    const fly = name === 'fly', br = fly ? bump(lt, .8, 2.0) : name === 'fire' ? bump(lt, .3, 2.3) : 0;
    const K = {
      x: ox, y: gy + 4.4 * S + .12 * sn(ph * 2), z: oz, yaw: hd0, bank: 0, pitch: 0, breath: .012 * sn(ph * 2),
      n1: [-.5 + .04 * sn(ph), 0], n2: [-.3 + .05 * sn(ph + 1), 0], hd: [.72 + .04 * sn(ph * 2), .3 * sn(ph), 0], jaw: .07,
      tAmp: .3, tCurl: 0, tRx: -.1, tTip: .3,
      sh: [-.22, 1.25], el: [-.1, 1.2], shS: 1, lf: [0, 0], lr: [0, 0], lfS: 1, lids: false, zzz: false, fireN: 7, spark: false
    };
    if (fly) {
      Object.assign(K, {
        x: ox + 1.3 * sn(ph), y: oy - .45 * sn(w) + .25 * sn(ph) + 1.3 * sn(ph * 2), z: oz + 3 * sn(ph + 1.2),
        yaw: hd0 + .12 * sn(ph), bank: .22 * cs(ph), pitch: -.1 + .08 * cs(w), breath: 0,
        n1: [-.22 + .06 * sn(ph) - .1 * br, 0], n2: [-.35 + .12 * sn(ph + 1) - .25 * br, 0], hd: [.65 + .08 * sn(ph * 2) - .1 * br, .28 * sn(ph), 0],
        tAmp: .45, tRx: .03, sh: [.1 + .85 * sn(w), .4], el: [.35 * sn(w - .8) - .1, .55],
        lf: [1.0 - .12 * sn(w), 1.0 - .12 * sn(w)], lr: [1.25 + .12 * sn(w), 1.25 + .12 * sn(w)], spark: true
      });
    } else if (name === 'sit') {
      Object.assign(K, {
        y: gy + 3.85 * S + .05 * sn(ph * 2), pitch: -.75, breath: .015 * sn(ph * 2),
        n1: [.3 + .03 * sn(ph), 0], n2: [-.05 + .04 * sn(ph + 1), 0], hd: [.35 + .05 * sn(ph * 2), .45 * sn(ph), 0],
        tAmp: .12, tRx: .13, tCurl: .12,
        sh: [-.25, 1.3], el: [-.1, 1.15], lf: [.75, .75], lfS: 1.45, lr: [-.82, -.82]
      });
    } else if (name === 'sleep') {
      const rise = .03 * sn(ph);
      Object.assign(K, {
        y: gy + 2.1 * S, yaw: hd0 + .5, breath: rise,
        n1: [.5, .95], n2: [.35, 1.05], hd: [.45, .35, .1], jaw: .02,
        tAmp: .03, tCurl: -.5, tRx: 0, tTip: -.3,
        sh: [-.5, 1.25], el: [-.2, 1.15], lf: [-1.35, -1.35], lr: [1.35, 1.35], lids: true, zzz: true
      });
    } else if (name === 'fire') {
      Object.assign(K, {
        y: gy + 4.4 * S + .12 * sn(ph * 2), pitch: -.28 * br, breath: .02 * sn(ph * 2),
        n1: [-.6 - .25 * br, 0], n2: [-.35 - .3 * br, 0], hd: [.7 - .35 * br, .12 * sn(ph) * (1 - br), 0], jaw: .07 + .55 * br,
        tAmp: .3, tRx: -.08 + .1 * br, sh: [-.2 + 1.05 * br, 1.25 - .85 * br], el: [-.1 + .25 * br, 1.2 - .65 * br], lr: [.1 * br, .1 * br], fireN: 14
      });
    } else if (name === 'play') {
      const hop = Math.abs(sn(w / 2)), air = hop > .15;
      Object.assign(K, {
        y: gy + 4.4 * S + 3.6 * hop * S, yaw: hd0 + .35 * sn(ph), bank: .1 * sn(w), pitch: -.12 * hop,
        n1: [-.4 + .1 * sn(w), 0], n2: [-.25, 0], hd: [.5 + .15 * sn(w), .35 * sn(w / 2), 0], jaw: .25,
        tAmp: .6, tRx: -.04, sh: [.35 + .45 * sn(w * 2), .55], el: [.25 * sn(w * 2 - .8) - .1, .55],
        lf: [air ? .8 : -.15, air ? .8 : -.15], lr: [air ? 1.1 : .15, air ? 1.1 : .15]
      });
    }
        const base = chain(m4.tr(K.x, K.y, K.z), m4.ry(K.yaw), m4.rz(K.bank), m4.rx(K.pitch), m4.sc(S, S * (1 + K.breath), S));
    const P = [['body', base]];
    const n1 = chain(base, m4.tr(0, .7, 3.3), m4.ry(K.n1[1]), m4.rx(K.n1[0])); P.push(['neck1', n1]);
    const n2 = chain(n1, m4.tr(0, 0, 2.4), m4.ry(K.n2[1]), m4.rx(K.n2[0])); P.push(['neck2', n2]);
    const hd = chain(n2, m4.tr(0, 0, 2.2), m4.ry(K.hd[1]), m4.rx(K.hd[0]), m4.rz(K.hd[2])); P.push(['head', hd]);
    P.push(['jaw', chain(hd, m4.tr(0, -1, .4), m4.rx(K.jaw))]);
    for (const s of [1, -1]) P.push(['horn', chain(hd, m4.tr(s * 1, 1.4, .5), m4.rx(-.8), m4.rz(-s * .12))]);
    if (K.lids) for (const s of [1, -1]) P.push(['lid', chain(hd, m4.sc(s, 1, 1))]);
    let tl = chain(base, m4.tr(0, .2, -3.4)), last = tl;
    for (let i = 0; i < 5; i++) {
      tl = chain(tl, m4.ry(K.tCurl + K.tAmp * sn(ph - i * .7) * (.55 + .2 * i)), m4.rx(K.tRx)); P.push(['tail' + i, tl]);
      last = chain(tl, m4.tr(0, 0, -TL)); tl = last;
    }
    P.push(['tip', chain(last, m4.ry(K.tTip * sn(ph - 3.6)))]);
    for (const s of [1, -1]) {
      const sh = chain(base, m4.tr(s * 1.8, 1.3, 1), m4.sc(s, 1, 1), m4.ry(K.sh[1]), m4.rz(K.sh[0]));
      P.push(['wingA', sh]);
      P.push(['wingB', chain(sh, m4.tr(4.8, 0, 0), m4.rz(K.el[0]), m4.ry(K.el[1]))]);
    }
    for (const s of [1, -1]) {
      P.push(['leg', chain(base, m4.tr(s * 1.7, -1.4, 2.4), m4.rx(K.lf[s > 0 ? 0 : 1]), m4.sc(1, K.lfS, 1))]);
      P.push(['leg', chain(base, m4.tr(s * 1.7, -1.4, -2.2), m4.rx(K.lr[s > 0 ? 0 : 1]))]);
    }
    for (let i = 0; i < K.fireN; i++) {
      const s = (lt - (name === 'fire' ? .55 : 1) - i * (name === 'fire' ? .05 : .06)) / (name === 'fire' ? 1.0 : .7); if (!br || s <= 0 || s >= 1) continue;
      const sp = ((i * 37) % 11) / 11 - .5, k = (1 - s) * 1.1 + .25;
      P.push(['cube', chain(hd, m4.tr(sp * 1.2 * s * 2, -.1 + (((i * 53) % 7) / 7 - .4) * s * 1.6 + s * .8, 5.4 + s * 9), m4.ry(s * 6 + i), m4.rx(s * 5), m4.sc(k, k, k))]);
    }
    if (K.spark) for (let i = 0; i < 6; i++) {
      const s = ((t / FLAP + i / 6) % 1 + 1) % 1, k = .55 * (1 - s) + .1;
      P.push(['cube', chain(base, m4.tr((((i * 29) % 7) / 7 - .45) * 2.6, 1 + (((i * 41) % 5) / 5 - .5) * 2.2, -11 - s * 9), m4.ry(s * 5 + i), m4.rx(s * 4), m4.sc(k, k, k))]);
    }
    if (K.zzz) for (let i = 0; i < 3; i++) {
      const s = ((t / PERIOD + i / 3) % 1 + 1) % 1, k = S * (.4 + .7 * s) * Math.min(1, (1 - s) * 4);
      P.push(['zeta', chain(m4.tr(ox + 4 * S + s * 5 * S + i * .6, gy + 8 * S + s * 13 * S, oz + 3 * S), m4.ry(-(op.face || 0)), m4.rz(-.12 + .1 * sn(ph * 2 + i)), m4.sc(k, k, k))]);
    }
    return P;
  }

  const VS = 'attribute vec3 p;attribute vec3 n;attribute float g;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec3 vp;varying vec3 vl;varying float vg;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vp=(mv*vec4(p,1.)).xyz;vl=p;vg=g;gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec3 vp;varying vec3 vl;varying float vg;uniform float t;' +
    'void main(){' +
    ' vec3 V=normalize(-vp);vec3 N=normalize(vn);if(dot(N,V)<0.)N=-N;' +
    ' vec3 L=normalize(vec3(.4,.7,.6));float nl=max(dot(N,L),0.);' +
    ' vec3 c=vec3(.10,.36,.90);' +
    ' c=mix(c,vec3(.62,.83,1.),step(.1,vg));' +
    ' c=mix(c,vec3(.20,.52,.96),step(.2,vg));' +
    ' c=mix(c,vec3(.97,.94,.82),step(.35,vg));' +
    ' c=mix(c,vec3(.55,1.,1.),step(.5,vg));' +
    ' c=mix(c,vec3(.03,.13,.52),step(.65,vg));' +
    ' c=mix(c,vec3(.55,.92,1.),step(.85,vg));' +
    ' c=mix(c,vec3(.82,.95,1.),step(.93,vg));' +
    ' vec3 px=floor(vl*1.5+vec3(.37,.41,.29));float pn=fract(sin(dot(px,vec3(12.9,78.2,37.7)))*43758.5);' +
    ' vec3 col=c*(.5+.62*nl)*(.9+.2*pn);' +
    ' float rim=pow(1.-max(dot(N,V),0.),2.4);col+=vec3(.2,.55,1.)*rim*.28;' +
    ' float eye=step(.5,vg)*(1.-step(.65,vg));col=mix(col,vec3(.75,1.,1.),eye);' +
    ' float fire=step(.85,vg)*(1.-step(.93,vg));col=mix(col,c*1.15+vec3(.1,.25,.35)*(.5+.5*sin(t*30.+vl.y*9.)),fire);' +
    ' col=mix(col,vec3(.85,.97,1.),step(.93,vg)*.75);' +
    ' gl_FragColor=vec4(min(col,vec3(1.)),1.);}';

  function compile(gl) {
    const sh = (ty, src) => { const s = gl.createShader(ty); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
    const pr = gl.createProgram(); gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS));
    gl.bindAttribLocation(pr, 0, 'p'); gl.bindAttribLocation(pr, 1, 'n'); gl.bindAttribLocation(pr, 2, 'g'); gl.linkProgram(pr);
    if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(pr));
    return pr;
  }

  function create(gl) {
    const prog = compile(gl);
    const U = { mvp: gl.getUniformLocation(prog, 'mvp'), mv: gl.getUniformLocation(prog, 'mv'), t: gl.getUniformLocation(prog, 't') };
    const BUF = {};
    for (const k of Object.keys(DATA)) { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, DATA[k], gl.STATIC_DRAW); BUF[k] = { b, n: DATA[k].length / 7 }; }
    return {
      draw(vp, view, t, opts) {
        const prev = gl.getParameter(gl.CURRENT_PROGRAM);
        gl.useProgram(prog); gl.uniform1f(U.t, t);
        for (const [name, M] of pose(t, opts)) {
          const m = BUF[name];
          gl.bindBuffer(gl.ARRAY_BUFFER, m.b);
          gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 28, 0);
          gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 28, 12);
          gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 1, gl.FLOAT, false, 28, 24);
          gl.uniformMatrix4fv(U.mvp, false, m4.mul(vp, M)); gl.uniformMatrix4fv(U.mv, false, m4.mul(view, M));
          gl.drawArrays(gl.TRIANGLES, 0, m.n);
        }
        gl.useProgram(prev);
      }
    };
  }

  function exportOBJ() {
    const lines = ['# Dragón Azul (mascota, pose en reposo; el aliento de fuego no se exporta)'];
    let vi = 1;
    pose(0.2, {}).filter(([n]) => n !== 'cube').forEach(([name, M], k) => {
      const d = DATA[name]; lines.push('o ' + name + '_' + k);
      for (let i = 0; i < d.length; i += 7) { const x = d[i], y = d[i + 1], z = d[i + 2]; lines.push('v ' + [M[0] * x + M[4] * y + M[8] * z + M[12], M[1] * x + M[5] * y + M[9] * z + M[13], M[2] * x + M[6] * y + M[10] * z + M[14]].map(v => v.toFixed(4)).join(' ')); }
      for (let i = 0; i < d.length; i += 7) { const x = d[i + 3], y = d[i + 4], z = d[i + 5]; lines.push('vn ' + [M[0] * x + M[4] * y + M[8] * z, M[1] * x + M[5] * y + M[9] * z, M[2] * x + M[6] * y + M[10] * z].map(v => v.toFixed(4)).join(' ')); }
      for (let i = 0; i < d.length / 7; i += 3) { const a = vi + i; lines.push(`f ${a}//${a} ${a + 1}//${a + 1} ${a + 2}//${a + 2}`); }
      vi += d.length / 7;
    });
    return lines.join('\n') + '\n';
  }

  root.Dragon3D = { create, exportOBJ, m4, PERIOD, POSES, _pose: pose, _data: DATA };
})(typeof window !== 'undefined' ? window : globalThis);
