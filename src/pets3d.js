(function (root) {
  const TAU = Math.PI * 2;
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
  function zeta(o, g) {
    box(o, 0, 1.6, 2, 0, 3, 3, .6, .6, g); box(o, .75, .9, 1.7, 0, .9, .9, .6, .6, g); box(o, 0, .1, 1.1, 0, .9, .9, .6, .6, g);
    box(o, -.75, -.7, .3, 0, .9, .9, .6, .6, g); box(o, 0, -2, -1.2, 0, 3, 3, .6, .6, g);
  }
  const bump = (x, a, b) => x > a && x < b ? Math.sin(Math.PI * (x - a) / (b - a)) : 0;
  const frac = x => ((x % 1) + 1) % 1;

  function zzz(P, t, PERIOD, op, ox, gy, oz, S, h) {
    for (let i = 0; i < 3; i++) {
      const s = frac(t / PERIOD + i / 3), k = S * (.35 + .6 * s) * Math.min(1, (1 - s) * 4);
      P.push(['zeta', chain(m4.tr(ox + 3 * S + s * 4 * S + i * .5, gy + h * S + s * 11 * S, oz + 2 * S), m4.ry(-(op.face || 0)), m4.rz(-.12 + .1 * Math.sin(t * 2 + i)), m4.sc(k, k, k))]);
    }
  }
  function flakes(P, base, t, n, rate, spread, dir) {
    for (let i = 0; i < n; i++) {
      const s = frac(t * rate + i / n), k = .5 * (1 - s) + .12;
      const sx = (((i * 29) % 7) / 7 - .45) * spread, sy = (((i * 41) % 5) / 5 - .5) * spread * .6;
      P.push(['flake', chain(base, m4.tr(sx + dir[0] * s, sy + dir[1] * s, dir[2] * s), m4.ry(s * 5 + i), m4.rx(s * 4), m4.sc(k, k, k))]);
    }
  }

  const PENGUIN = {
    id: 'pinguino', name: 'Pingüino Emperador', PERIOD: 2.4, thumb: { pose: 'stand', scale: 2.2, ground: -15 },
    POSES: [['fly', 'Deslizándose'], ['stand', 'Caminando'], ['sit', 'Sentado'], ['sleep', 'Dormido'], ['fire', 'Bailando'], ['play', 'Saltando']],
    PAL: [[.08, .1, .16, 0], [.95, .97, 1, 0], [1, .58, .14, 0], [1, .8, .3, 0], [.02, .02, .04, 0], [.25, .62, 1, 0], [.85, .97, 1, .8], [.7, .9, 1, .9], [1, 1, 1, .6], [.2, .27, .42, 0]],
    rim: [.3, .6, 1],
    build(box, done) {
      let o = [];
      box(o, 0, 0, 6.6, 0, 6, 4.6, 5, 4.2, 0); box(o, 0, .5, 3.3, 2.32, 4.6, 4, .45, .45, 1); box(o, 0, 3.3, 6, 2.15, 4, 3.1, .45, .45, 1); done('body', o); o = [];
      box(o, 0, 0, 4.2, 0, 4.8, 4.4, 4.4, 4, 0); box(o, 0, .3, 2.8, 1.95, 3.4, 3, .5, .5, 1);
      box(o, -.95, 1.9, 2.7, 2.25, .7, .7, .3, .3, 4); box(o, .95, 1.9, 2.7, 2.25, .7, .7, .3, .3, 4);
      box(o, -.8, 2.35, 2.6, 2.42, .25, .25, .1, .1, 8); box(o, 1.1, 2.35, 2.6, 2.42, .25, .25, .1, .1, 8);
      box(o, 0, 1, 1.9, 2.9, 1.3, .5, 1.6, .5, 2);
      box(o, -2.25, .6, 2.2, .6, .3, .3, 1.6, 1.6, 3); box(o, 2.25, .6, 2.2, .6, .3, .3, 1.6, 1.6, 3);
      done('head', o); o = [];
      box(o, 0, -.5, .7, 0, 5.2, 5.2, 4.8, 4.8, 5); done('scarf', o); o = [];
      box(o, 0, -3, 0, -.2, 1.2, 1.4, .5, .5, 5); box(o, 0, -3.5, -3, -.2, 1.6, 1.2, .5, .5, 7); done('scarfTail', o); o = [];
      box(o, 0, -3.8, 0, 0, .5, .7, 2.2, 1.6, 9); box(o, .05, -3.6, -3.1, 0, .55, .55, 1.9, 1.9, 1); done('flipper', o); o = [];
      box(o, 0, 0, .6, .7, 1.6, 1.4, 2.4, 2.2, 2); done('foot', o); o = [];
      box(o, -.95, 1.85, 2.75, 2.42, .85, .85, .2, .2, 0); box(o, .95, 1.85, 2.75, 2.42, .85, .85, .2, .2, 0); done('lid', o); o = [];
      zeta(o, 6); done('zeta', o); o = [];
      box(o, 0, -.5, .5, 0, 1, 1, 1, 1, 7); done('flake', o);
    },
    pose(t, op) {
      const S = op.scale || 1, sn = Math.sin, cs = Math.cos, PERIOD = this.PERIOD;
      const name = op.pose || 'stand', ph = TAU * t / PERIOD, lt = frac(t / PERIOD) * PERIOD;
      const ox = op.x || 0, oz = op.z || 0, gy = op.ground == null ? (op.y || 0) - 16 : op.ground, hd0 = op.heading || 0;
      const K = { x: ox, y: gy, z: oz, yaw: hd0, roll: 0, pitch: 0, sq: 1, head: [0, 0, 0], fl: [.15, .15], flr: [0, 0], ft: [0, 0], ftz: [0, 0], scarf: .2, zzz: false, slide: false, lids: false };
      if (name === 'stand') {
        const st = sn(ph * 2);
        Object.assign(K, { roll: .14 * st, y: gy + .25 * Math.abs(st) * S, head: [.05 * sn(ph), .35 * sn(ph * .5), -.1 * st], fl: [.25 + .1 * st, .25 - .1 * st], ft: [.5 * Math.max(0, st), .5 * Math.max(0, -st)], ftz: [.6 * st, -.6 * st], scarf: .25 + .1 * st });
      } else if (name === 'fly') {
        const go = sn(ph);
        Object.assign(K, { pitch: 1.45, y: gy + 2.6 * S, z: oz + 2.5 * go * S, yaw: hd0 + .15 * cs(ph), roll: .08 * sn(ph * 3), head: [-1.2, .2 * sn(ph * 2), 0], fl: [1.3, 1.3], flr: [.3, .3], ft: [-.2, -.2], scarf: 1.3, slide: true });
      } else if (name === 'sit') {
        Object.assign(K, { y: gy - .9 * S, pitch: -.18, sq: 1 + .015 * sn(ph * 2), head: [.08 * sn(ph), .45 * sn(ph * .5), .12 * sn(ph * .5 + 1)], fl: [.12, .12], ft: [-1.2, -1.2], ftz: [1.2, 1.2] });
      } else if (name === 'sleep') {
        Object.assign(K, { y: gy - .9 * S, pitch: .12, sq: 1 + .03 * sn(ph), head: [.55, 0, .25], fl: [.05, .05], ft: [-1.2, -1.2], ftz: [1.2, 1.2], zzz: true, lids: true, scarf: .1 });
      } else if (name === 'fire') {
        const b = sn(ph * 2);
        Object.assign(K, { y: gy + .6 * Math.abs(b) * S, yaw: hd0 + .6 * sn(ph), roll: .2 * b, head: [-.2, .4 * sn(ph * 2), .15 * b], fl: [1.6 + .5 * sn(ph * 4), 1.6 - .5 * sn(ph * 4)], flr: [.2, .2], ft: [.4 * Math.max(0, b), .4 * Math.max(0, -b)], scarf: .5 + .4 * Math.abs(b) });
      } else if (name === 'play') {
        const hop = Math.abs(sn(ph)), air = hop > .2;
        Object.assign(K, { y: gy + 4 * hop * S, sq: air ? 1.08 : .9, pitch: -.1 * hop, head: [-.25 * hop, .2 * sn(ph * 2), 0], fl: air ? [1.2 + .4 * sn(ph * 6), 1.2 - .4 * sn(ph * 6)] : [.3, .3], ft: air ? [.5, .5] : [0, 0], scarf: .3 + .6 * hop });
      }
      const base = chain(m4.tr(K.x, K.y, K.z), m4.ry(K.yaw), m4.rz(K.roll), m4.rx(K.pitch), m4.sc(S, S * K.sq, S));
      const P = [['body', base]];
      const neck = chain(base, m4.tr(0, 6.6, 0));
      P.push(['scarf', chain(neck, m4.tr(0, .1, 0))]);
      P.push(['scarfTail', chain(neck, m4.tr(1.4, .2, -2.3), m4.rx(-K.scarf), m4.rz(.15))]);
      const hd = chain(neck, m4.ry(K.head[1]), m4.rx(K.head[0]), m4.rz(K.head[2]));
      P.push(['head', hd]);
      if (K.lids) P.push(['lid', hd]);
      for (const s of [-1, 1]) P.push(['flipper', chain(base, m4.tr(s * 2.75, 5.6, 0), m4.rz(s * (K.fl[s < 0 ? 0 : 1] + .08)), m4.ry(s * K.flr[s < 0 ? 0 : 1]))]);
      for (const s of [-1, 1]) P.push(['foot', chain(base, m4.tr(s * 1.4, 0, K.ftz[s < 0 ? 0 : 1] * .4), m4.rx(-K.ft[s < 0 ? 0 : 1]))]);
      if (K.slide) flakes(P, chain(base, m4.tr(0, 2, -1)), t, 6, 1.5, 4, [0, -2, -9]);
      if (name === 'fire') flakes(P, chain(base, m4.tr(0, 8, 0)), t, 5, .7, 7, [0, 6, 0]);
      if (K.zzz) zzz(P, t, PERIOD, op, ox, gy, oz, S, 9);
      return P;
    }
  };

  const FOX = {
    id: 'zorro', name: 'Zorro Ártico', PERIOD: 2, thumb: { pose: 'stand', scale: 1.9, ground: -10 },
    POSES: [['fly', 'Corriendo'], ['stand', 'De pie'], ['sit', 'Sentado'], ['sleep', 'Enroscado'], ['fire', 'Aullando'], ['play', 'Cazando']],
    PAL: [[.95, .97, 1, 0], [.78, .86, .96, 0], [.06, .07, .1, 0], [1, .72, .8, 0], [.5, .95, 1, .9], [.88, .94, 1, 0], [.85, .97, 1, .8], [.7, .9, 1, .9]],
    rim: [.45, .75, 1],
    build(box, done) {
      let o = [];
      box(o, 0, -1.7, 1.7, 0, 3.6, 3.4, 6.4, 6.4, 0); box(o, 0, -1.9, -1.2, .4, 2.8, 2.8, 5.4, 5.4, 1); box(o, 0, -1.4, 1.6, 3.2, 3.4, 3, 1.2, 1, 5); done('body', o); o = [];
      box(o, 0, -1.6, 1.8, 0, 4, 3.8, 3.6, 3.4, 0); box(o, 0, -1.4, .2, 2.6, 2, 1.6, 2.2, 2, 1); box(o, 0, -.4, .3, 3.75, .7, .6, .3, .3, 2);
      box(o, -1.05, .2, .9, 1.75, .7, .7, .2, .2, 4); box(o, 1.05, .2, .9, 1.75, .7, .7, .2, .2, 4);
      box(o, -1.05, .25, .85, 1.83, .3, .3, .1, .1, 2); box(o, 1.05, .25, .85, 1.83, .3, .3, .1, .1, 2);
      done('head', o); o = [];
      box(o, 0, 0, 2.4, 0, 1.6, .2, 1, .2, 0); box(o, 0, .2, 1.8, .3, 1, .15, .3, .1, 3); done('ear', o); o = [];
      box(o, 0, -3.4, 0, 0, 1.1, 1, 1.1, 1, 0); box(o, 0, -3.8, -3.4, .15, 1.2, 1.2, 1.4, 1.4, 1); done('leg', o); o = [];
      box(o, 0, -1.5, 1.5, -1.4, 2.6, 2.6, 2.8, 2.8, 0); done('tail0', o); o = [];
      box(o, 0, -1.6, 1.6, -1.4, 2.9, 2.9, 2.8, 2.8, 5); done('tail1', o); o = [];
      box(o, 0, -1.3, 1.3, -1.2, 2.4, 2.1, 2.4, 2.4, 0); done('tail2', o); o = [];
      box(o, 0, -.9, .9, -.9, 1.7, .9, 1.8, 1.4, 5); done('tail3', o); o = [];
      zeta(o, 6); done('zeta', o); o = [];
      box(o, 0, -.5, .5, 0, 1, 1, 1, 1, 7); done('flake', o);
    },
    pose(t, op) {
      const S = op.scale || 1, sn = Math.sin, cs = Math.cos, PERIOD = this.PERIOD;
      const name = op.pose || 'stand', ph = TAU * t / PERIOD;
      const ox = op.x || 0, oz = op.z || 0, gy = op.ground == null ? (op.y || 0) - 16 : op.ground, hd0 = op.heading || 0;
      const L = 5.5;
      const K = { x: ox, y: gy + L * S, z: oz, yaw: hd0, roll: 0, pitch: 0, head: [0, 0, 0], ears: [0, 0], lf: [0, 0], lr: [0, 0], tail: [.5, 0, .25], curl: 0, zzz: false, dust: false, howl: false };
      const twitch = bump(frac(t / 3.1) * 3.1, 0, .25);
      if (name === 'stand') {
        Object.assign(K, { y: gy + L * S + .08 * sn(ph * 2), head: [.05 * sn(ph * .5), .4 * sn(ph * .5), .12 * sn(ph * .5)], ears: [.35 * twitch, -.2 * twitch], tail: [.45 + .05 * sn(ph), .35 * sn(ph), .2] });
      } else if (name === 'fly') {
        const g = ph * 2;
        Object.assign(K, { y: gy + L * S + .9 * Math.abs(sn(g)) * S, pitch: .1 * sn(g), z: oz + 1.5 * sn(ph) * S, head: [.15 - .1 * sn(g), 0, 0], ears: [-.5, -.5], lf: [.9 * sn(g), .9 * sn(g + .4)], lr: [-.9 * sn(g), -.9 * sn(g + .4)], tail: [.05, .15 * sn(g), .05], dust: true });
      } else if (name === 'sit') {
        Object.assign(K, { y: gy + (L - .6) * S, pitch: -.62, head: [.62 + .04 * sn(ph), .35 * sn(ph * .5), .15 * sn(ph * .5)], ears: [.3 * twitch, 0], lf: [.62, .62], lr: [-1.35, -1.35], tail: [1.25, .9, .2] });
      } else if (name === 'sleep') {
        Object.assign(K, { y: gy + 2 * S + .06 * sn(ph * .5) * S, yaw: hd0 + .3, roll: .1, head: [.35, .95, .3], ears: [-.4, -.4], lf: [-1.4, -1.4], lr: [1.4, 1.4], tail: [.35, 1.05, .1], curl: .55, zzz: true });
      } else if (name === 'fire') {
        const a = bump(frac(t / PERIOD) * PERIOD, .2, 1.8);
        Object.assign(K, { y: gy + (L - .6) * S, pitch: -.62, head: [.62 - 1.25 * a, .1 * sn(ph * 3) * a, 0], ears: [-.3 * a, -.3 * a], lf: [.62, .62], lr: [-1.35, -1.35], tail: [1.2, .8 + .2 * a, .2], howl: a > .3 });
      } else if (name === 'play') {
        const s = frac(t / PERIOD), arc = bump(s, .25, .85), crouch = bump(s, 0, .3) + bump(s, .85, 1);
        Object.assign(K, { y: gy + (L - 1.3 * crouch) * S + 5 * arc * S, pitch: .5 * arc - .25 * crouch + (arc > 0 ? -.3 * (1 - 2 * ((s - .25) / .6)) : 0), z: oz + 2 * arc * S, head: [.25 * arc - .15 * crouch, 0, 0], ears: [.2, .2], lf: [arc ? -.9 : .5 * crouch, arc ? -.9 : .5 * crouch], lr: [arc ? 1 : -.6 * crouch, arc ? 1 : -.6 * crouch], tail: [.3 + .4 * arc, .3 * sn(ph * 3), .2] });
      }
      const base = chain(m4.tr(K.x, K.y, K.z), m4.ry(K.yaw), m4.rz(K.roll), m4.rx(K.pitch), m4.sc(S, S, S));
      const P = [['body', base]];
      const hd = chain(base, m4.tr(0, 1.6, 3.6), m4.ry(K.head[1]), m4.rx(K.head[0]), m4.rz(K.head[2]), m4.tr(0, 1, 1.2));
      P.push(['head', hd]);
      for (const s of [-1, 1]) P.push(['ear', chain(hd, m4.tr(s * 1.25, 1.6, -.2), m4.rz(-s * .18), m4.rx(-.15 + K.ears[s < 0 ? 0 : 1]))]);
      for (const s of [-1, 1]) {
        P.push(['leg', chain(base, m4.tr(s * 1.3, -.8, 2.3), m4.rx(K.lf[s < 0 ? 0 : 1]))]);
        P.push(['leg', chain(base, m4.tr(s * 1.3, -.8, -2.4), m4.rx(K.lr[s < 0 ? 0 : 1]))]);
      }
      let tl = chain(base, m4.tr(0, .9, -3.2), m4.rx(K.tail[0]));
      for (let i = 0; i < 4; i++) {
        tl = chain(tl, m4.ry(K.tail[1] * (i === 0 ? .5 : .35) + K.curl + .18 * sn(ph - i * .8) * (name === 'sleep' ? .2 : 1)), m4.rx(-K.tail[2] * (i ? 1 : 0)));
        P.push(['tail' + i, tl]);
        tl = chain(tl, m4.tr(0, 0, -2.6));
      }
      if (K.dust) flakes(P, chain(m4.tr(K.x, gy + .6, K.z), m4.ry(K.yaw), m4.tr(0, 0, -4)), t, 5, 1.6, 3, [0, 1.5, -6]);
      if (K.howl) flakes(P, chain(hd, m4.tr(0, 2, 2)), t, 4, .9, 2, [0, 7, 3]);
      if (K.zzz) zzz(P, t, PERIOD, op, ox, gy, oz, S, 5);
      return P;
    }
  };

  const OWL = {
    id: 'buho', name: 'Búho Nival', PERIOD: 2.6, thumb: { pose: 'stand', scale: 2.1, ground: -16 },
    POSES: [['fly', 'Volando'], ['stand', 'Vigilando'], ['sit', 'Esponjado'], ['sleep', 'Dormido'], ['fire', 'Ululando'], ['play', 'Saltando']],
    PAL: [[.97, .98, 1, 0], [.2, .22, .3, 0], [.3, .3, .36, 0], [1, .82, .2, .9], [.03, .03, .05, 0], [.6, .62, .7, 0], [.85, .97, 1, .8], [.75, .92, 1, .9], [.9, .93, .99, 0]],
    rim: [.6, .8, 1],
    build(box, done) {
      let o = [];
      box(o, 0, 0, 6, 0, 5, 4.4, 4.4, 4, 0); box(o, 0, .3, 5.2, 2.15, 3.6, 3, .4, .4, 8);
      for (const [x, y] of [[-1.3, 1.4], [.9, 2.1], [-.3, 3.1], [1.4, 3.7], [-1.5, 4.3], [.4, 1.1]]) { box(o, x - .25, y, y + .3, 2.3, .55, .55, .15, .15, 1); box(o, x + .25, y, y + .3, 2.3, .55, .55, .15, .15, 1); box(o, x, y - .25, y + .05, 2.3, .5, .5, .15, .15, 1); }
      for (const [x, y] of [[-1, 2.6], [1, 4.6], [.2, 4.8]]) box(o, x, y, y + .3, -2.1, .6, .6, .15, .15, 1);
      done('body', o); o = [];
      box(o, 0, 0, 4, 0, 5, 4.8, 4.4, 4.2, 0); box(o, 0, .3, 3.2, 2.15, 4.2, 4, .3, .3, 8);
      box(o, -1.15, 1.5, 2.7, 2.35, 1.3, 1.3, .3, .3, 3); box(o, 1.15, 1.5, 2.7, 2.35, 1.3, 1.3, .3, .3, 3);
      box(o, -1.15, 1.8, 2.4, 2.5, .55, .55, .1, .1, 4); box(o, 1.15, 1.8, 2.4, 2.5, .55, .55, .1, .1, 4);
      box(o, 0, .6, 1.6, 2.5, .8, .3, .8, .3, 2);
      box(o, -1.9, 4, 4.9, -.2, .8, .3, .8, .3, 0); box(o, 1.9, 4, 4.9, -.2, .8, .3, .8, .3, 0);
      for (const s of [-1, 1]) box(o, s * 1.6, 3.6, 3.8, 1.2, .8, .8, .15, .15, 1);
      done('head', o); o = [];
      box(o, 0, -4.6, 0, -.3, .7, .5, 3.6, 3, 0); for (const [y, z] of [[-1.6, .6], [-2.6, -.5], [-3.6, .3]]) box(o, 0, y, y + .3, z, .78, .78, .7, .7, 1); box(o, 0, -4.6, -3.9, -.3, .74, .7, 3.6, 3.4, 8); done('wing', o); o = [];
      box(o, 0, -3, 0, 0, 2.4, 3, .5, .6, 0); box(o, 0, -2.4, -2.2, .1, 2.2, 2.2, .6, .6, 1); done('tailF', o); o = [];
      box(o, 0, 0, .6, .6, 1.4, 1.2, 1.8, 1.6, 5); done('foot', o); o = [];
      box(o, 0, 1.4, 2.8, 2.38, 1.4, 1.4, .3, .3, 0); done('lid', o); o = [];
      zeta(o, 6); done('zeta', o); o = [];
      box(o, 0, -.5, .5, 0, 1, 1, 1, 1, 7); done('flake', o);
    },
    pose(t, op) {
      const S = op.scale || 1, sn = Math.sin, cs = Math.cos, PERIOD = this.PERIOD;
      const name = op.pose || 'fly', ph = TAU * t / PERIOD, lt = frac(t / PERIOD) * PERIOD;
      const ox = op.x || 0, oz = op.z || 0, gy = op.ground == null ? (op.y || 0) - 16 : op.ground, hd0 = op.heading || 0;
      const blink = bump(frac(t / 3.7) * 3.7, 0, .18);
      const K = { x: ox, y: gy + 1.2 * S, z: oz, yaw: hd0, roll: 0, pitch: 0, puff: 1, head: [0, 0, 0], wing: [.08, .08], wingY: [0, 0], tail: .2, lids: blink > .5, zzz: false, feet: true, hoot: false };
      if (name === 'fly') {
        const w = TAU * t / .55;
        Object.assign(K, { y: (op.y || 0) - 1 + 1.4 * sn(ph) - .5 * sn(w), x: ox + 1.2 * sn(ph * .5), pitch: .25, roll: .1 * cs(ph), head: [-.2, .25 * sn(ph * .5), 0], wing: [1.15 + .9 * sn(w), 1.15 + .9 * sn(w)], wingY: [-.3, -.3], tail: .7, feet: true });
      } else if (name === 'stand') {
        const turn = sn(ph * .5);
        Object.assign(K, { y: gy + 1.2 * S + .05 * sn(ph * 2), head: [.05 * sn(ph), 1.5 * Math.sign(turn) * Math.pow(Math.abs(turn), 3), .1 * sn(ph)] });
      } else if (name === 'sit') {
        Object.assign(K, { y: gy + .9 * S, puff: 1.1 + .02 * sn(ph * 2), head: [.1, .25 * sn(ph * .5), .15], lids: blink > .5 || frac(t / 5) < .4 });
      } else if (name === 'sleep') {
        Object.assign(K, { y: gy + .9 * S, puff: 1.08 + .03 * sn(ph), head: [.35, .5, .1], lids: true, zzz: true });
      } else if (name === 'fire') {
        const h = bump(lt, .3, 1.1) + bump(lt, 1.4, 2.2);
        Object.assign(K, { y: gy + 1.2 * S, puff: 1 + .18 * h, head: [-.25 * h, 0, 0], wing: [.25 * h, .25 * h], tail: .2 + .3 * h, hoot: h > .4 });
      } else if (name === 'play') {
        const hop = Math.abs(sn(ph)), air = hop > .2;
        Object.assign(K, { y: gy + 1.2 * S + 4.5 * hop * S, head: [-.15 * hop, .3 * sn(ph * 2), 0], wing: air ? [1 + .6 * sn(ph * 8), 1 + .6 * sn(ph * 8)] : [.15, .15], tail: .35 + .3 * hop });
      }
      const base = chain(m4.tr(K.x, K.y, K.z), m4.ry(K.yaw), m4.rz(K.roll), m4.rx(K.pitch), m4.sc(S * K.puff, S, S * K.puff));
      const P = [['body', base]];
      const hd = chain(base, m4.tr(0, 6, 0), m4.ry(K.head[1]), m4.rx(K.head[0]), m4.rz(K.head[2]));
      P.push(['head', hd]);
      if (K.lids) P.push(['lid', chain(hd, m4.tr(-1.15, 0, 0))], ['lid', chain(hd, m4.tr(1.15, 0, 0))]);
      for (const s of [-1, 1]) P.push(['wing', chain(base, m4.tr(s * 2.45, 5.6, 0), m4.ry(s * K.wingY[s < 0 ? 0 : 1]), m4.rz(s * K.wing[s < 0 ? 0 : 1]))]);
      P.push(['tailF', chain(base, m4.tr(0, 1.4, -2.1), m4.rx(K.tail))]);
      if (K.feet) for (const s of [-1, 1]) P.push(['foot', chain(base, m4.tr(s * 1.1, -1.2, .3))]);
      if (K.hoot) flakes(P, chain(hd, m4.tr(0, 1, 3)), t, 4, 1.2, 2, [0, 2, 6]);
      if (name === 'fly') flakes(P, chain(base, m4.tr(0, 2, -2)), t, 4, 1.1, 5, [0, -6, -3]);
      if (K.zzz) zzz(P, t, PERIOD, op, ox, gy, oz, S, 11);
      return P;
    }
  };

  const VS = 'attribute vec3 p;attribute vec3 n;attribute vec4 c;uniform mat4 mvp;uniform mat4 mv;varying vec3 vn;varying vec3 vp;varying vec3 vl;varying vec4 vc;' +
    'void main(){vn=(mv*vec4(n,0.)).xyz;vp=(mv*vec4(p,1.)).xyz;vl=p;vc=c;gl_Position=mvp*vec4(p,1.);}';
  const FS = 'precision mediump float;varying vec3 vn;varying vec3 vp;varying vec3 vl;varying vec4 vc;uniform float t;uniform vec3 rimc;' +
    'void main(){vec3 V=normalize(-vp);vec3 N=normalize(vn);if(dot(N,V)<0.)N=-N;' +
    ' vec3 L=normalize(vec3(.4,.7,.6));float nl=max(dot(N,L),0.);' +
    ' vec3 px=floor(vl*1.5+vec3(.37,.41,.29));float pn=fract(sin(dot(px,vec3(12.9,78.2,37.7)))*43758.5);' +
    ' vec3 col=vc.rgb*(.5+.62*nl)*(.92+.16*pn);' +
    ' float rim=pow(1.-max(dot(N,V),0.),2.4);col+=rimc*rim*.22;' +
    ' col=mix(col,vc.rgb*(1.05+.1*sin(t*6.+vl.y)),vc.a);' +
    ' gl_FragColor=vec4(min(col,vec3(1.)),1.);}';

  function make(def) {
    const DATA = {};
    def.build(box, (name, o) => { DATA[name] = new Float32Array(o); });
    const pose = (t, op) => def.pose.call(def, t, op || {});
    function create(gl) {
      const sh = (ty, src) => { const s = gl.createShader(ty); gl.shaderSource(s, src); gl.compileShader(s); if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s)); return s; };
      const pr = gl.createProgram(); gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS));
      gl.bindAttribLocation(pr, 0, 'p'); gl.bindAttribLocation(pr, 1, 'n'); gl.bindAttribLocation(pr, 2, 'c'); gl.linkProgram(pr);
      if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(pr));
      const U = { mvp: gl.getUniformLocation(pr, 'mvp'), mv: gl.getUniformLocation(pr, 'mv'), t: gl.getUniformLocation(pr, 't'), rim: gl.getUniformLocation(pr, 'rimc') };
      const BUF = {};
      for (const k of Object.keys(DATA)) {
        const d = DATA[k], n = d.length / 7, v = new Float32Array(n * 10);
        for (let i = 0; i < n; i++) {
          const c = def.PAL[Math.round(d[i * 7 + 6])] || [1, 0, 1, 0];
          v.set(d.subarray(i * 7, i * 7 + 6), i * 10); v.set(c, i * 10 + 6);
        }
        const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, v, gl.STATIC_DRAW); BUF[k] = { b, n };
      }
      return {
        draw(vp, view, t, opts) {
          const prev = gl.getParameter(gl.CURRENT_PROGRAM);
          gl.useProgram(pr); gl.uniform1f(U.t, t); gl.uniform3fv(U.rim, def.rim);
          for (const [name, M] of pose(t, opts)) {
            const m = BUF[name]; if (!m) continue;
            gl.bindBuffer(gl.ARRAY_BUFFER, m.b);
            gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 40, 0);
            gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 40, 12);
            gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 4, gl.FLOAT, false, 40, 24);
            gl.uniformMatrix4fv(U.mvp, false, m4.mul(vp, M)); gl.uniformMatrix4fv(U.mv, false, m4.mul(view, M));
            gl.drawArrays(gl.TRIANGLES, 0, m.n);
          }
          gl.disableVertexAttribArray(2);
          gl.useProgram(prev);
        }
      };
    }
    return { id: def.id, name: def.name, thumb: def.thumb, create, m4, PERIOD: def.PERIOD, POSES: def.POSES, PAL: def.PAL, isPet: true, _pose: pose, _data: DATA };
  }

  root.Pet3D = { pinguino: make(PENGUIN), zorro: make(FOX), buho: make(OWL) };
  if (root.Dragon3D) root.Dragon3D.isPet = true;
})(typeof window !== 'undefined' ? window : globalThis);
