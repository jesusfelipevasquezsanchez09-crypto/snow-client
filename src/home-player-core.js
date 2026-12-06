(function (root) {
  'use strict';

  const M = {
    id() { return [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; },
    mul(a, b) { const o = new Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) { let s = 0; for (let k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = s; } return o; },
    tr(x, y, z) { const o = M.id(); o[12] = x; o[13] = y; o[14] = z; return o; },
    rx(a) { const o = M.id(), c = Math.cos(a), s = Math.sin(a); o[5] = c; o[6] = s; o[9] = -s; o[10] = c; return o; },
    ry(a) { const o = M.id(), c = Math.cos(a), s = Math.sin(a); o[0] = c; o[2] = -s; o[8] = s; o[10] = c; return o; },
    rz(a) { const o = M.id(), c = Math.cos(a), s = Math.sin(a); o[0] = c; o[1] = s; o[4] = -s; o[5] = c; return o; },
    persp(f, asp, n, fa) { const t = 1 / Math.tan(f / 2), o = new Array(16).fill(0); o[0] = t / asp; o[5] = t; o[10] = (fa + n) / (n - fa); o[11] = -1; o[14] = 2 * fa * n / (n - fa); return o; },
    sc(k) { const o = M.id(); o[0] = o[5] = o[10] = k; return o; },
    segW(a, b) {
      const d = [b[0] - a[0], b[1] - a[1], b[2] - a[2]], L = Math.hypot(d[0], d[1], d[2]) || 1e-6, y = [d[0] / L, d[1] / L, d[2] / L];
      const h = Math.abs(y[0]) > .9 ? [0, 0, 1] : [1, 0, 0];
      let x = [y[1] * h[2] - y[2] * h[1], y[2] * h[0] - y[0] * h[2], y[0] * h[1] - y[1] * h[0]]; const xl = Math.hypot(x[0], x[1], x[2]) || 1; x = x.map(v => v / xl);
      const z = [x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]];
      const o = M.id(); o[0] = x[0]; o[1] = x[1]; o[2] = x[2]; o[4] = d[0]; o[5] = d[1]; o[6] = d[2]; o[8] = z[0]; o[9] = z[1]; o[10] = z[2]; o[12] = a[0]; o[13] = a[1]; o[14] = a[2]; return o;
    },
    seg(a, b) {
      const d = [b[0] - a[0], b[1] - a[1], b[2] - a[2]], L = Math.hypot(d[0], d[1], d[2]) || 1e-6, y = [d[0] / L, d[1] / L, d[2] / L];
      let z = [0, -y[2], y[1]]; const zl = Math.hypot(z[0], z[1], z[2]) || 1; z = [z[0] / zl, z[1] / zl, z[2] / zl];
      const o = M.id(); o[0] = 1; o[1] = 0; o[2] = 0; o[4] = d[0]; o[5] = d[1]; o[6] = d[2]; o[8] = z[0]; o[9] = z[1]; o[10] = z[2]; o[12] = a[0]; o[13] = a[1]; o[14] = a[2]; return o;
    }
  };
  const chain = (...m) => m.reduce((a, b) => M.mul(a, b));

  function addBox(out, cx, cy, cz, w, h, d, u, v, TH, inf) {
    const hx = w / 2 + inf, hy = h / 2 + inf, hz = d / 2 + inf, TW = 64;
    const faces = [
      { c: [[-hx, hy, hz], [hx, hy, hz], [hx, -hy, hz], [-hx, -hy, hz]], r: [u + d, v + d, w, h], l: .95 },
      { c: [[hx, hy, -hz], [-hx, hy, -hz], [-hx, -hy, -hz], [hx, -hy, -hz]], r: [u + 2 * d + w, v + d, w, h], l: .95 },
      { c: [[-hx, hy, -hz], [-hx, hy, hz], [-hx, -hy, hz], [-hx, -hy, -hz]], r: [u, v + d, d, h], l: .74 },
      { c: [[hx, hy, hz], [hx, hy, -hz], [hx, -hy, -hz], [hx, -hy, hz]], r: [u + d + w, v + d, d, h], l: .74 },
      { c: [[-hx, hy, -hz], [hx, hy, -hz], [hx, hy, hz], [-hx, hy, hz]], r: [u + d, v, w, d], l: 1 },
      { c: [[-hx, -hy, hz], [hx, -hy, hz], [hx, -hy, -hz], [-hx, -hy, -hz]], r: [u + d + w, v, w, d], l: .58 }
    ];
    for (const f of faces) {
      const [x0, y0, fw, fh] = f.r, u0 = x0 / TW, u1 = (x0 + fw) / TW, v0 = y0 / TH, v1 = (y0 + fh) / TH;
      const uv = [[u0, v0], [u1, v0], [u1, v1], [u0, v1]];
      for (const i of [0, 3, 2, 0, 2, 1]) out.push(f.c[i][0] + cx, f.c[i][1] + cy, f.c[i][2] + cz, uv[i][0], uv[i][1], f.l);
    }
  }

  function buildBody(slim, old) {
    const TH = old ? 32 : 64, aw = slim ? 3 : 4, m = {};
    const part = (name, cx, cy, cz, w, h, d, u, v, uo, vo, hasOver) => {
      const a = [], o = [];
      addBox(a, cx, cy, cz, w, h, d, u, v, TH, 0);
      if (hasOver) addBox(o, cx, cy, cz, w, h, d, uo, vo, TH, name === 'head' ? .5 : .25);
      m[name] = a; m[name + 'O'] = o;
    };
    part('head', 0, 4, 0, 8, 8, 8, 0, 0, 32, 0, true);
    part('body', 0, 0, 0, 8, 12, 4, 16, 16, 16, 32, !old);
    part('rArm', 0, -4, 0, aw, 12, 4, 40, 16, 40, 32, !old);
    part('lArm', 0, -4, 0, aw, 12, 4, old ? 40 : 32, old ? 16 : 48, 48, 48, !old);
    part('rLeg', 0, -6, 0, 4, 12, 4, 0, 16, 0, 32, !old);
    part('lLeg', 0, -6, 0, 4, 12, 4, old ? 0 : 16, old ? 16 : 48, 0, 48, !old);
    return m;
  }

  const PAL = {
    steelL: '#e6eef5', steel: '#b9c6d3', steelD: '#7f8fa0', wood: '#6b4423', woodD: '#4a2d15', gold: '#f2c94c', goldD: '#b8892a',
    bow: '#9a6a35', bowD: '#6f4a22', string: '#f4f4f4', shaft: '#c9a56a', flint: '#8d8d8d', feather: '#ffffff', featherR: '#d94b4b',
    dia: '#7ff3ea', diaD: '#24b5b0', diaL: '#d4fffb', leather: '#3b2a1a',
    bamboo: '#b08d57', bambooD: '#8a6a38', bobberR: '#e04646', bobberW: '#f2f2f2', magic: '#a66bff', magicL: '#efe4ff', magicD: '#6b3fd0',
    snow: '#ffffff', snowD: '#dcecf8', snowS: '#b4d2ea'
  };
  const PAL_KEYS = Object.keys(PAL), PI = {}; PAL_KEYS.forEach((k, i) => { PI[k] = i; });

  function addSolid(out, cx, cy, cz, w, h, d, col) {
    const i = PI[col], tu = ((i % 8) + .5) / 8, tv = (Math.floor(i / 8) + .5) / 8;
    const x0 = cx - w / 2, x1 = cx + w / 2, y0 = cy - h / 2, y1 = cy + h / 2, z0 = cz - d / 2, z1 = cz + d / 2;
    const face = (p, l) => { for (const k of [0, 1, 2, 0, 2, 3]) out.push(p[k][0], p[k][1], p[k][2], tu, tv, l); };
    face([[x1, y1, z1], [x0, y1, z1], [x0, y0, z1], [x1, y0, z1]], .92); face([[x0, y1, z0], [x1, y1, z0], [x1, y0, z0], [x0, y0, z0]], .65);
    face([[x1, y1, z0], [x1, y1, z1], [x1, y0, z1], [x1, y0, z0]], .78); face([[x0, y1, z1], [x0, y1, z0], [x0, y0, z0], [x0, y0, z1]], .78);
    face([[x0, y1, z0], [x0, y1, z1], [x1, y1, z1], [x1, y1, z0]], 1); face([[x0, y0, z1], [x0, y0, z0], [x1, y0, z0], [x1, y0, z1]], .5);
  }

  function buildItems() {
    const it = {}, mk = (n, fn) => { const a = []; fn((...r) => addSolid(a, ...r)); it[n] = a; };
    mk('sword', S => {
      S(0, 0, 0, 1, 4, 1, 'wood'); S(0, .9, 0, 1.2, .5, 1.2, 'woodD'); S(0, -.9, 0, 1.2, .5, 1.2, 'woodD');
      S(0, -2.4, 0, 1.9, .9, 1.9, 'gold'); S(0, 2.5, 0, 5.2, 1, 1.6, 'gold'); S(-2.5, 2.5, 0, .8, 1.5, 2, 'goldD'); S(2.5, 2.5, 0, .8, 1.5, 2, 'goldD');
      S(0, 8.6, 0, 1.8, 11, .7, 'dia'); S(0, 8.6, 0, .7, 10.6, .95, 'diaL'); S(-.85, 8.6, 0, .25, 11, .75, 'diaD'); S(.85, 8.6, 0, .25, 11, .75, 'diaD');
      S(0, 14.5, 0, 1.2, 1.3, .6, 'dia'); S(0, 15.4, 0, .6, .9, .5, 'dia');
    });
    mk('pickaxe', S => {
      S(0, 4, 0, 1.1, 16, 1.1, 'wood'); S(0, 0, 0, 1.3, .5, 1.3, 'woodD');
      S(0, 12.2, 0, 7.6, 1.9, 1.7, 'dia'); S(0, 12.2, 0, 7.4, .6, 1.95, 'diaL');
      S(-4.5, 11.4, 0, 1.9, 1.9, 1.5, 'dia'); S(4.5, 11.4, 0, 1.9, 1.9, 1.5, 'dia');
      S(-5.9, 10.4, 0, 1.4, 1.9, 1.2, 'diaD'); S(5.9, 10.4, 0, 1.4, 1.9, 1.2, 'diaD');
      S(-6.7, 9.4, 0, .8, 1.5, 1, 'diaD'); S(6.7, 9.4, 0, .8, 1.5, 1, 'diaD');
    });
    mk('bow', S => {
      for (let y = -9; y <= 9; y += 3) { const z = -Math.pow(y / 9, 2) * 4.2; S(0, y, z, 1.1, 3.4, 1.2, Math.abs(y) < 1 ? 'leather' : (Math.abs(y) > 6 ? 'bowD' : 'bow')); }
      S(0, 10.4, -4.5, .9, 1.3, 1.1, 'bowD'); S(0, -10.4, -4.5, .9, 1.3, 1.1, 'bowD');
    });
    mk('arrow', S => {
      S(0, 0, 7, .5, .5, 14, 'shaft'); S(0, 0, 14.6, 1.3, 1.3, 1.6, 'flint'); S(0, 0, 15.7, .7, .7, .8, 'flint');
      S(0, 0, 1.2, 1.9, .25, 2.2, 'feather'); S(0, 0, 1.2, .25, 1.9, 2.2, 'featherR'); S(0, 0, 3.2, 1.5, .25, 1.6, 'feather'); S(0, 0, 3.2, .25, 1.5, 1.6, 'featherR');
    });
    mk('staff', S => {
      S(0, 2, 0, 1.2, 16, 1.2, 'woodD'); S(0, -3, 0, 1.6, 1, 1.6, 'gold'); S(0, 4, 0, 1.6, 1, 1.6, 'gold'); S(0, 5.2, 0, 1.4, .6, 1.4, 'goldD');
      S(0, 9.4, 0, 3.9, .9, 1.6, 'gold'); S(-1.8, 10.8, 0, .9, 3.6, .9, 'gold'); S(1.8, 10.8, 0, .9, 3.6, .9, 'gold');
      S(0, 10.8, -1.8, .9, 3.6, .9, 'goldD'); S(0, 10.8, 1.8, .9, 3.6, .9, 'goldD');
    });
    mk('orb', S => { S(0, 0, 0, 3.6, 2.4, 2.4, 'magic'); S(0, 0, 0, 2.4, 3.6, 2.4, 'magicL'); S(0, 0, 0, 2.4, 2.4, 3.6, 'magic'); });
    mk('spark', S => { S(0, 0, 0, .8, .8, .8, 'magicL'); });
    mk('rod', S => {
      S(0, -1, 0, 1.4, 5, 1.4, 'leather'); S(0, .6, 1, .8, 1.2, 1.2, 'steel'); S(0, 11.5, 0, .7, 17, .7, 'bamboo'); S(0, 20.3, 0, .5, .9, .5, 'bambooD');
    });
    mk('bobber', S => { S(0, .5, 0, 1.5, 1.5, 1.5, 'bobberR'); S(0, -.7, 0, 1.5, 1, 1.5, 'bobberW'); });
    mk('snowball', S => { S(0, 0, 0, 3.4, 2.5, 2.5, 'snow'); S(0, 0, 0, 2.5, 3.4, 2.5, 'snowD'); S(0, 0, 0, 2.5, 2.5, 3.4, 'snow'); S(.5, -.7, .6, 2.2, 1.6, 2.2, 'snowS'); });
    mk('puff', S => { S(0, 0, 0, 1, 1, 1, 'snow'); });
    mk('snowpad', S => { S(0, -.5, 0, 52, .5, 60, 'snowS'); S(0, 0, 0, 48, 1, 56, 'snowD'); S(0, .5, 0, 42, .6, 50, 'snow'); });
    mk('seg', S => { S(0, .5, 0, .35, 1, .35, 'string'); });
    return it;
  }

  const clamp01 = x => Math.max(0, Math.min(1, x));
  const sm = (x, a, b) => { const k = clamp01((x - a) / (b - a)); return k * k * (3 - 2 * k); };
  const win = (x, a, b, c, d) => sm(x, a, b) * (1 - sm(x, c, d));
  const P = o => Object.assign({
    y: 0, root: [0, 0, 0], body: [0, 0, 0], head: [0, 0, 0], ra: [0, 0, 0], la: [0, 0, 0], rl: [0, 0, 0], ll: [0, 0, 0],
    cam: [0, 0], item: null, hand: 'r', roll: 0, ir: [0, 0, 0], pull: 0, arrow: 0, shot: 0, fx: 0, cast: 0, tm: 0, look: 1, puff: 0, sz: 1, pad: 0
  }, o);
  function lerpPose(a, b, k) {
    const o = {};
    for (const key in b) {
      const x = a[key], y = b[key];
      if (Array.isArray(y)) o[key] = y.map((v, i) => x[i] + (v - x[i]) * k);
      else if (typeof y === 'number') o[key] = x + (y - x) * k;
      else o[key] = k < .5 ? x : y;
    }
    return o;
  }
  const add = (p, o) => { for (const k in o) p[k] = Array.isArray(p[k]) ? p[k].map((v, i) => v + (o[k][i] || 0)) : p[k] + o[k]; return p; };
  const E = { io: k => k * k * (3 - 2 * k), in: k => k * k * k, out: k => 1 - Math.pow(1 - k, 3) };
  const F = (at, p, e) => ({ at, p: P(p), e: e || 'io' });
  function seq(t, period, frames) {
    const a = (t % period) / period, n = frames.length; let i = 0;
    for (let j = 0; j < n; j++) if (frames[j].at <= a) i = j;
    const A = frames[i], B = frames[(i + 1) % n], a1 = i + 1 < n ? B.at : 1;
    return lerpPose(A.p, B.p, E[B.e](clamp01((a - A.at) / (a1 - A.at))));
  }

  const PI_ = Math.PI;
  const FIGHT = { root: [0, -.5, 0], y: -3, rl: [-1, 0, -.12], ll: [.8, 0, .12], la: [.7, 0, .25], item: 'sword', look: .3 };

  const POSES = {
    default: t => {
      const b = Math.sin(t * 1.8), w = win(t % 12, 7, 7.5, 9.8, 10.4), l = Math.sin(t * .5);
      return P({ y: b * .15, head: [Math.sin(t * .37) * .04, l * .35 * (1 - w), .12 * w], body: [0, l * .05, 0],
        ra: [(-.25) * w + b * .04 * (1 - w), 0, (-.07 - b * .03) * (1 - w) + (-2.55 + Math.sin(t * 11) * .28) * w], la: [-b * .04, 0, .07 + b * .03] });
    },
    relaxing: t => {
      const b = Math.sin(t * 1.5), l = Math.sin(t * .55);
      return P({ root: [0, .5 + l * .05, 0], body: [0, -.1, .06 + b * .01], head: [.05 + b * .02, -.25 + l * .3, .08], ra: [.15, 0, -.18], la: [-.5, 0, .5 + b * .03],
        rl: [-.08, 0, -.04], ll: [.05, 0, .12], y: b * .1 });
    },
    crossed: t => {
      const b = Math.sin(t * 1.6), tap = Math.max(0, Math.sin(t * 6.5)) * .22, nod = Math.pow(Math.max(0, Math.sin(t * .9 + 1)), 6);
      return P({ ra: [-1.05, .95, 0], la: [-1.15, -.95, 0], head: [b * .03 + nod * .25, Math.sin(t * .4) * .3, 0], body: [0, Math.sin(t * .4) * .04, 0], ll: [-tap, 0, .04], y: b * .12 });
    },
    cheering: t => {
      const s = Math.sin(t * 5), j = Math.abs(s), air = Math.pow(j, .8);
      return P({ y: air * 2.2 - .6, body: [-.12 * air + .06, 0, 0], head: [-.28 * air, Math.sin(t * 2.5) * .25, 0],
        ra: [-.25 + (1 - air) * .35, 0, -2.6 - s * .22], la: [-.25 + (1 - air) * .35, 0, 2.6 - s * .22], rl: [-.2 * air, 0, -.14 - .12 * air], ll: [-.2 * air, 0, .14 + .12 * air] });
    },
    marching: t => {
      const s = Math.sin(t * 5), up = Math.abs(Math.cos(t * 5));
      return P({ root: [0, -.35, 0], y: up * .5, body: [.03, s * .1, 0], head: [0, -s * .1 + .35, 0], rl: [s * .95, 0, 0], ll: [-s * .95, 0, 0], ra: [-s * .95, 0, -.06], la: [s * .95, 0, .06] });
    },
    walking: t => {
      const s = Math.sin(t * 4.2), bob = Math.abs(Math.cos(t * 4.2)), l = Math.sin(t * .6);
      return P({ root: [0, -.55, 0], y: bob * .55, body: [.07, s * .12, 0], head: [.02, l * .3 + .45 - s * .08, 0], rl: [s * .75, 0, 0], ll: [-s * .75, 0, 0], ra: [-s * .65, 0, -.07], la: [s * .65, 0, .07] });
    },
    pointing: t => {
      const sw = Math.sin(t * .75), b = Math.sin(t * 1.6), jab = Math.pow(Math.max(0, Math.sin(t * 2.4)), 6) * .12;
      return P({ root: [0, -.35, 0], y: b * .08, body: [0, sw * .09, 0], head: [.02, .3 + sw * .5, 0], ra: [-1.5 + jab, .12 + sw * .55, 0], la: [.1, 0, .35], ll: [.1, 0, .06] });
    },
    crouching: t => {
      const b = Math.sin(t * 2), st = Math.sin(t * 3);
      return P({ root: [0, .65, 0], y: -4 + b * .12, body: [.42, 0, 0], head: [-.25, Math.sin(t * .8) * .55, 0], ra: [.3, 0, -.1], la: [.3, 0, .1], rl: [-.9 + st * .18, 0, 0], ll: [-.9 - st * .18, 0, 0] });
    },
    lunging: t => seq(t, 4.4, [
      F(0.00, { ...FIGHT, ra: [-1.25, .35, 0], head: [.12, .3, 0], body: [.05, 0, 0] }),
      F(0.10, { ...FIGHT, ra: [-1.35, .3, 0], head: [.22, .35, 0], body: [.05, 0, 0], ir: [0, .25, .1] }),
      F(0.22, { ...FIGHT, y: -2.2, ra: [-2.6, -.15, -.1], body: [-.12, .15, 0], head: [-.1, .2, 0], rl: [-.6, 0, -.1], ll: [.4, 0, .1] }),
      F(0.28, { ...FIGHT, y: -4.2, ra: [-.35, .05, 0], body: [.38, -.1, 0], head: [.3, .2, 0], rl: [-1.2, 0, -.12], ll: [.95, 0, .12] }, 'in'),
      F(0.38, { ...FIGHT, y: -4.2, ra: [-.45, .05, 0], body: [.36, -.1, 0], head: [.3, .2, 0], rl: [-1.2, 0, -.12], ll: [.95, 0, .12] }),
      F(0.48, { ...FIGHT, ra: [-1.5, -1.1, 0], body: [.03, -.55, 0], head: [0, -.4, 0], ir: [0, 0, .25] }),
      F(0.56, { ...FIGHT, ra: [-1.5, 1.3, 0], body: [.1, .6, 0], head: [.05, .55, 0], ir: [0, 0, -.25] }, 'in'),
      F(0.66, { ...FIGHT, ra: [-1.45, 1.2, 0], body: [.1, .55, 0], head: [.05, .55, 0], ir: [0, 0, -.2] }),
      F(0.76, { ...FIGHT, ra: [-1.2, -.3, 0], body: [0, -.3, 0], head: [0, 0, 0] }),
      F(0.84, { ...FIGHT, y: -4.4, ra: [-1.55, .05, 0], ir: [1.5, 0, 0], body: [.28, .2, 0], head: [.1, .15, 0], rl: [-1.25, 0, -.12], ll: [1, 0, .12] }, 'in'),
      F(0.94, { ...FIGHT, y: -4.4, ra: [-1.55, .05, 0], ir: [1.5, 0, 0], body: [.28, .2, 0], head: [.1, .15, 0], rl: [-1.25, 0, -.12], ll: [1, 0, .12] })
    ]),
    swordsman: t => seq(t, 10, [
      F(0.00, { root: [0, .25, 0], item: 'sword', ir: [1.57, 0, 0], ra: [.05, 0, -.1], la: [.05, 0, .1], head: [.2, -.25, 0] }),
      F(0.12, { root: [0, .25, 0], item: 'sword', ir: [.7, 0, 0], ra: [-.9, .45, -.1], la: [.05, 0, .1], head: [.12, -.4, .04], look: .2 }),
      F(0.22, { root: [0, .25, 0], item: 'sword', ir: [0, .3, .1], ra: [-1.25, .5, 0], la: [.05, 0, .1], head: [-.05, -.45, .05], look: .2 }),
      F(0.34, { root: [0, .25, 0], item: 'sword', ir: [0, PI_ * .9, .15], ra: [-1.3, .45, 0], la: [.05, 0, .1], head: [-.08, -.4, .05], look: .2 }),
      F(0.44, { root: [0, .25, 0], item: 'sword', ir: [0, PI_ * 2, -.1], ra: [-1.3, .4, 0], la: [.05, 0, .1], head: [-.05, -.2, 0], look: .3 }),
      F(0.52, { ...FIGHT, ir: [0, PI_ * 2, 0], ra: [-1.3, .25, 0], head: [.05, .25, 0], body: [.05, 0, 0] }),
      F(0.60, { ...FIGHT, y: -2.4, ir: [0, PI_ * 2, 0], ra: [-2.55, -.15, -.1], body: [-.12, .1, 0], head: [-.1, .2, 0], rl: [-.6, 0, -.1], ll: [.4, 0, .1] }),
      F(0.65, { ...FIGHT, y: -4.2, ir: [0, PI_ * 2, 0], ra: [-.4, .05, 0], body: [.36, -.05, 0], head: [.3, .2, 0], rl: [-1.2, 0, -.12], ll: [.95, 0, .12] }, 'in'),
      F(0.73, { ...FIGHT, y: -4.2, ir: [0, PI_ * 2, 0], ra: [-.45, .05, 0], body: [.34, -.05, 0], head: [.3, .2, 0], rl: [-1.2, 0, -.12], ll: [.95, 0, .12] }),
      F(0.82, { root: [0, 0, 0], item: 'sword', ir: [0, PI_ * 2, 0], ra: [-2.9, 0, -.35], la: [.05, 0, .35], body: [-.1, 0, 0], head: [-.35, 0, 0], y: .2, look: .3 }),
      F(0.92, { root: [0, 0, 0], item: 'sword', ir: [0, PI_ * 2, 0], ra: [-2.9, 0, -.35], la: [.05, 0, .35], body: [-.1, 0, 0], head: [-.35, 0, 0], y: .2, look: .3 })
    ]),
    mining: t => {
      const base = { root: [0, -.45, 0], y: -1.5, rl: [-.25, 0, -.12], ll: [.2, 0, .12], item: 'pickaxe', la: [-.6, 0, .3], look: .3 };
      return seq(t, 1.5, [
        F(0.00, { ...base, ra: [-2.55, 0, -.05], body: [-.18, 0, 0], head: [-.15, 0, 0] }),
        F(0.18, { ...base, ra: [-2.7, 0, -.05], body: [-.22, 0, 0], head: [-.18, 0, 0], y: -1 }),
        F(0.38, { ...base, y: -2.6, ra: [-.55, 0, 0], body: [.32, 0, 0], head: [.3, 0, 0], la: [-.3, 0, .25] }, 'in'),
        F(0.48, { ...base, y: -2.3, ra: [-.75, 0, 0], body: [.26, 0, 0], head: [.26, 0, 0], la: [-.4, 0, .25] }, 'out'),
        F(0.70, { ...base, ra: [-1.8, 0, -.05], body: [-.05, 0, 0], head: [.05, 0, 0] })
      ]);
    },
    archer: t => {
      const base = { root: [0, .3, 0], item: 'bow', hand: 'l', y: -.5, rl: [0, 0, -.2], ll: [0, 0, .2], look: .2 };
      const aim_ = { ...base, la: [0, .5, 1.62], roll: PI_ / 2, head: [0, 1.0, 0], body: [0, .15, 0], arrow: 1 };
      const draw = { ...aim_, ra: [-1.5, .55, 0], pull: 1 };
      const p = seq(t, 5.2, [
        F(0.00, { ...base, la: [.1, 0, .12], ir: [1.57, 0, 0], ra: [-.15, 0, -.1], head: [.1, .5, 0], body: [0, .1, 0] }),
        F(0.14, { ...aim_, ra: [-1.1, .3, 0], pull: 0 }),
        F(0.36, draw),
        F(0.60, draw),
        F(0.64, { ...draw, pull: 0, ra: [-1.3, .1, 0], body: [0, .1, 0] }, 'in'),
        F(0.72, { ...draw, pull: 0, ra: [-.9, -.3, -.25], shot: 1 }, 'out'),
        F(0.84, { ...base, la: [-.1, .3, 1.2], roll: PI_ / 2, ra: [-.5, 0, -.2], head: [0, .6, 0], pull: 0, arrow: 0, shot: 1 }),
        F(0.93, { ...base, la: [.1, 0, .12], ir: [1.57, 0, 0], ra: [-.15, 0, -.1], head: [.1, .5, 0], pull: 0, arrow: 0, shot: 0 })
      ]);
      const hold = win((t % 5.2) / 5.2, .38, .44, .58, .62);
      p.la[0] += Math.sin(t * 38) * .012 * hold; p.ra[1] += Math.sin(t * 31) * .012 * hold;
      return p;
    },
    running: t => {
      const w = t * 8.5, s = Math.sin(w), air = Math.abs(Math.sin(w + .3));
      return P({ root: [0, -.7, 0], y: air * 1.2 - .2, body: [.36, s * .18, 0], head: [-.3, .5 - s * .12, 0], rl: [s * 1.35, 0, -.03], ll: [-s * 1.35, 0, .03], ra: [-s * 1.15 - .35, 0, -.12], la: [s * 1.15 - .35, 0, .12] });
    },
    dance: t => {
      const beat = t * Math.PI * 4, bounce = Math.abs(Math.sin(beat / 2)), sw = Math.sin(t * Math.PI * 2), spin = sm(t % 8, 6.2, 7.4) * PI_ * 2;
      const p = seq(t, 4, [
        F(0.00, { ra: [-.25, 0, -2.7], la: [.15, 0, .55], head: [0, .15, .1], body: [0, .2, 0] }),
        F(0.25, { ra: [.15, 0, -.55], la: [-.25, 0, 2.7], head: [0, -.15, -.1], body: [0, -.2, 0] }),
        F(0.50, { ra: [-1.05, .3, -.45], la: [-1.05, -.3, .45], head: [.1, 0, 0], body: [.12, 0, 0] }),
        F(0.75, { ra: [-.2, 0, -2.7], la: [-.2, 0, 2.7], head: [-.15, 0, 0], body: [-.08, 0, 0] })
      ]);
      p.y = bounce * 1.1 - .5; p.root = [0, spin + sw * .15, sw * .05]; p.body[1] += sw * .2; p.head[2] += sw * .1; p.head[1] += Math.sin(beat) * .08;
      p.rl = [-.3 * Math.max(0, sw), 0, -.16]; p.ll = [-.3 * Math.max(0, -sw), 0, .16];
      return p;
    },
    mage: t => {
      const up = a => -a - PI_ / 2, base = { item: 'staff', look: .5, root: [0, .2, 0] };
      const p = seq(t, 7, [
        F(0.00, { ...base, ra: [-.12, 0, -.1], ir: [up(-.12), 0, 0], la: [.05, 0, .1], head: [0, .25, 0], fx: .1 }),
        F(0.14, { ...base, ra: [-.3, 0, -.15], ir: [up(-.3), 0, 0], la: [.05, 0, .12], head: [-.28, -.3, 0], fx: .3 }),
        F(0.28, { ...base, ra: [-1.2, .12, -.15], ir: [up(-1.2), 0, 0], la: [.2, 0, .5], head: [-.35, -.2, 0], fx: .6 }),
        F(0.40, { ...base, root: [0, .55, 0], ra: [-1.4, 0, -.3], ir: [up(-1.4), 0, 0], la: [-1.2, -.3, .6], head: [-.5, 0, 0], body: [-.12, 0, 0], y: .3, fx: 1.1 }),
        F(0.52, { ...base, root: [0, .6, 0], ra: [-1.57, 0, 0], ir: [1.0, 0, 0], la: [-1.5, -.2, .2], head: [.05, 0, 0], body: [.3, 0, 0], y: -.8, rl: [-.4, 0, -.1], ll: [.3, 0, .1], fx: 1.6 }, 'in'),
        F(0.64, { ...base, root: [0, .6, 0], ra: [-1.57, 0, 0], ir: [1.0, 0, 0], la: [-1.5, -.2, .2], head: [.05, 0, 0], body: [.28, 0, 0], y: -.8, rl: [-.4, 0, -.1], ll: [.3, 0, .1], fx: .9 }),
        F(0.82, { ...base, ra: [-.3, 0, -.15], ir: [up(-.3), 0, 0], la: [.05, 0, .12], head: [-.1, .2, 0], fx: .2 })
      ]);
      p.tm = t; return p;
    },
    fishing: t => {
      const base = { item: 'rod', root: [0, .4, 0], look: .3, rl: [-.12, 0, -.1], ll: [.1, 0, .1], la: [.15, 0, .2] };
      const p = seq(t, 9, [
        F(0.00, { ...base, ra: [-1.0, .2, 0], head: [.1, -.1, 0], cast: 0 }),
        F(0.14, { ...base, ra: [-2.0, .2, 0], body: [-.2, 0, 0], head: [-.2, -.1, 0], cast: 0 }),
        F(0.22, { ...base, ra: [-.85, .2, 0], body: [.15, 0, 0], head: [.1, -.1, 0], cast: 0 }, 'in'),
        F(0.40, { ...base, ra: [-.7, .2, 0], body: [.08, 0, 0], head: [.3, -.1, 0], cast: 1 }, 'out'),
        F(0.64, { ...base, ra: [-.75, .2, 0], body: [.06, 0, 0], head: [.32, -.1, 0], cast: 1 }),
        F(0.70, { ...base, ra: [-1.9, .2, 0], body: [-.25, 0, 0], head: [-.2, -.1, 0], cast: 1 }, 'in'),
        F(0.86, { ...base, ra: [-1.4, .2, 0], body: [-.1, 0, 0], head: [0, -.1, 0], cast: .15 }),
        F(0.95, { ...base, ra: [-1.0, .2, 0], head: [.1, -.1, 0], cast: 0 })
      ]);
      p.tm = t; return p;
    },
    boxing: t => {
      const base = { root: [0, -.5, 0], y: -1, rl: [-.4, 0, -.12], ll: [.35, 0, .12], look: .4 };
      const guard = { ...base, ra: [-1.4, .45, -.05], la: [-1.45, -.45, .05], head: [.1, 0, 0], body: [.08, 0, 0] };
      const p = seq(t, 3, [
        F(0.00, guard),
        F(0.12, { ...guard, y: -1.6 }),
        F(0.18, { ...guard, la: [-1.57, 0, .05], body: [.1, -.35, 0], head: [.1, -.15, 0] }, 'in'),
        F(0.26, guard),
        F(0.34, { ...guard, la: [-1.57, 0, .05], body: [.1, -.35, 0], head: [.1, -.15, 0] }, 'in'),
        F(0.42, guard),
        F(0.52, { ...guard, ra: [-1.57, 0, -.05], body: [.1, .5, 0], head: [.1, .2, 0], rl: [-.55, 0, -.12], ll: [.5, 0, .12] }, 'in'),
        F(0.62, guard),
        F(0.74, { ...guard, y: -3.2, body: [.45, 0, 0], head: [.25, 0, 0] }),
        F(0.88, guard)
      ]);
      p.y += Math.abs(Math.sin(t * 8)) * .45; return p;
    },
    reverence: t => seq(t, 7, [
      F(0.00, { root: [0, .15, 0], ra: [0, 0, -.07], la: [0, 0, .07] }),
      F(0.15, { root: [0, .15, 0], ra: [-1.3, .95, 0], la: [.5, 0, .12], head: [-.05, 0, 0] }),
      F(0.38, { root: [0, .6, 0], ra: [-1.3, .95, 0], la: [.55, 0, .12], body: [.9, 0, 0], head: [.12, 0, 0], y: -1.2 }),
      F(0.55, { root: [0, .6, 0], ra: [-1.3, .95, 0], la: [.55, 0, .12], body: [.9, 0, 0], head: [.12, 0, 0], y: -1.2 }),
      F(0.72, { root: [0, .15, 0], ra: [-1.3, .95, 0], la: [.5, 0, .12], head: [-.1, 0, 0] }),
      F(0.86, { root: [0, .15, 0], ra: [-.3, .1, -.8], la: [0, 0, .07], head: [-.05, .15, .08] })
    ]),
    facepalm: t => {
      const b = Math.sin(t * 1.4), sh = Math.sin(t * 2.2) * .2 * sm(t % 7, .8, 1.6) * (1 - sm(t % 7, 5.2, 6));
      return P({ y: -.4 + b * .1, body: [.12 + b * .02, 0, 0], head: [.28, sh, 0], ra: [-2.45 + b * .03, .35, 0], la: [.1, 0, .12], rl: [0, 0, -.06], ll: [0, 0, .06] });
    },
    wave: t => {
      const b = Math.sin(t * 2.4), w = Math.sin(t * 9.5), bounce = Math.abs(Math.sin(t * 2.4)), sw = Math.sin(t * 1.2);
      return P({ y: bounce * .4 - .1, root: [0, -.2 + sw * .06, b * .025], body: [-.03, sw * .09, b * .03], head: [-.05 + b * .03, .12 + sw * .14, .14 + b * .05],
        ra: [-.18, 0, -2.5 + w * .3 + b * .05], la: [.05 + b * .03, 0, .12], rl: [0, 0, -.08], ll: [0, 0, .08] });
    },
    shiver: t => {
      const gust = .65 + .35 * Math.sin(t * .9), stamp = Math.pow(Math.max(0, Math.sin(t * 5.2)), 2), br = Math.sin(t * 2.1);
      const p = P({ y: -.7 + br * .06, root: [0, .12 * Math.sin(t * .5), 0], body: [.22 + br * .03, 0, 0], head: [.3, Math.sin(t * .55) * .28, 0],
        ra: [-1.1, .98, 0], la: [-1.22, -.98, 0], rl: [-.14, 0, -.07], ll: [-.14 - stamp * .3, 0, .07], puff: 1, tm: t });
      p.add = { y: Math.sin(t * 47) * .07 * gust, body: [0, Math.sin(t * 41) * .035 * gust, Math.sin(t * 53 + 1) * .03 * gust], head: [0, 0, Math.sin(t * 44 + 2) * .04 * gust], ra: [Math.sin(t * 49) * .03 * gust, 0, 0], la: [Math.sin(t * 49 + 1) * .03 * gust, 0, 0] };
      return p;
    },
    snowball: t => {
      const stand = { root: [0, .15, 0], rl: [0, 0, -.08], ll: [0, 0, .08], item: 'snowball', sz: 0 };
      const crouch = { ...stand, y: -4.2, root: [0, .3, 0], body: [.5, 0, 0], head: [-.05, .1, 0], rl: [-1, 0, -.1], ll: [-.9, 0, .1] };
      const p = seq(t, 7.5, [
        F(0.00, { ...stand, item: null, ra: [.05, 0, -.1], la: [.05, 0, .1], head: [.1, .2, 0] }),
        F(0.10, { ...crouch, item: null, ra: [.95, 0, -.15], la: [.95, 0, .15] }),
        F(0.20, { ...crouch, ra: [.5, 0, -.1], la: [.55, 0, .1], sz: .5 }, 'out'),
        F(0.32, { ...stand, y: -.8, ra: [-1.15, .4, -.1], la: [-1.05, -.45, .2], head: [.38, 0, 0], body: [.12, 0, 0], sz: 1 }),
        F(0.43, { ...stand, y: -.6, root: [0, -.3, 0], ra: [-1.65, .25, 0], la: [-.5, 0, .45], head: [0, -.1, 0], body: [0, -.15, 0], sz: 1 }),
        F(0.55, { ...stand, y: -1.4, root: [0, .55, 0], ra: [-2.75, 0, -.3], la: [-.6, 0, .55], head: [-.15, -.2, 0], body: [-.28, .4, 0], rl: [.35, 0, -.1], ll: [-.55, 0, .1], sz: 1 }, 'io'),
        F(0.60, { ...stand, y: -1.6, root: [0, .35, 0], ra: [-1.2, 0, -.05], la: [-.3, 0, .6], head: [.1, -.1, 0], body: [.38, -.35, 0], rl: [.5, 0, -.1], ll: [-.9, 0, .1], sz: 1, shot: 0 }, 'in'),
        F(0.74, { ...stand, y: -1.2, root: [0, .3, 0], ra: [-.3, -.5, -.2], la: [-.3, 0, .6], head: [.05, -.1, 0], body: [.32, -.4, 0], rl: [.35, 0, -.1], ll: [-.8, 0, .1], sz: 1, shot: 1 }, 'out'),
        F(0.82, { ...stand, item: null, y: -.2, root: [0, .1, 0], ra: [-.5, -.2, -.4], la: [.05, 0, .12], head: [.05, .1, 0], body: [.08, 0, 0], shot: 1 }),
        F(0.90, { ...stand, item: null, y: 1.2, root: [0, 0, 0], ra: [-2.7, 0, -.35], la: [-2.7, 0, .35], head: [-.3, 0, 0], body: [-.1, 0, 0], shot: 1 }, 'out'),
        F(0.96, { ...stand, item: null, y: -.1, ra: [.05, 0, -.1], la: [.05, 0, .1], head: [.1, .2, 0], shot: 0 })
      ]);
      p.tm = t; return p;
    },
    skate: t => {
      const base = { root: [0, -.55, 0], look: .5 };
      const pushR = { ...base, y: -1.3, body: [.32, -.15, .02], head: [-.08, .5, 0], rl: [.95, 0, -.38], ll: [-.55, 0, .06], ra: [.55, 0, -.55], la: [-.75, 0, .5] };
      const glideR = { ...base, y: -.7, root: [0, -.5, .06], body: [.5, -.1, .05], head: [-.2, .45, 0], rl: [1.15, 0, -.12], ll: [.05, 0, .06], ra: [-.15, 0, -1.3], la: [-.15, 0, 1.3] };
      const pushL = { ...base, y: -1.3, body: [.32, .15, -.02], head: [-.08, .4, 0], ll: [.95, 0, .38], rl: [-.55, 0, -.06], la: [.55, 0, .55], ra: [-.75, 0, -.5] };
      const glideL = { ...base, y: -.7, root: [0, -.6, -.06], body: [.5, .1, -.05], head: [-.2, .55, 0], ll: [1.15, 0, .12], rl: [.05, 0, -.06], ra: [-.15, 0, -1.3], la: [-.15, 0, 1.3] };
      return seq(t, 4, [F(0, pushR), F(.2, glideR), F(.5, pushL), F(.7, glideL)]);
    },
    snowangel: t => {
      const stand = { ra: [.05, 0, -.1], la: [.05, 0, .1], head: [.05, .25, 0] };
      const lie = { cam: [0, 1.12], root: [-1.57, 0, 0], y: -15.6, pad: 1, head: [0, 0, 0] };
      const sweep = Math.sin(t * 3.2) * .5 + .5;
      const open = { ...lie, ra: [0, 0, -.2 - sweep * 2.7], la: [0, 0, .2 + sweep * 2.7], rl: [0, 0, -.06 - sweep * .5], ll: [0, 0, .06 + sweep * .5], head: [0, Math.sin(t * 1.3) * .12, 0] };
      const p = seq(t, 9, [
        F(0.00, { ...stand }),
        F(0.08, { ...stand, ra: [-.4, 0, -1.2], la: [-.4, 0, 1.2], head: [-.3, 0, 0], y: .5 }, 'out'),
        F(0.20, { ...lie, ra: [0, 0, -.25], la: [0, 0, .25], rl: [0, 0, -.06], ll: [0, 0, .06], y: -15.6 }, 'in'),
        F(0.26, { ...open }),
        F(0.80, { ...open }),
        F(0.86, { ...lie, ra: [0, 0, -.25], la: [0, 0, .25], rl: [0, 0, -.06], ll: [0, 0, .06], head: [0, 0, 0] }),
        F(0.95, { ...stand, y: 0 }, 'io')
      ]);
      if (p.pad > .01 && (t % 9) / 9 > .24 && (t % 9) / 9 < .82) { p.ra[2] = -.2 - sweep * 2.7; p.la[2] = .2 + sweep * 2.7; p.rl[2] = -.06 - sweep * .5; p.ll[2] = .06 + sweep * .5; }
      p.tm = t; return p;
    },
    isometric: t => {
      const b = Math.sin(t * 1.7), l = Math.sin(t * .5);
      return P({ cam: [.62, .5], y: b * .15, body: [0, l * .05, 0], head: [Math.sin(t * .4) * .05, l * .3, 0], ra: [b * .04, 0, -.08], la: [-b * .04, 0, .08] });
    }
  };

  const apply = (m, p) => [0, 1, 2].map(r => m[r] * p[0] + m[4 + r] * p[1] + m[8 + r] * p[2] + m[12 + r]);
  function invRigid(m) {
    const o = M.id(); for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) o[c * 4 + r] = m[r * 4 + c];
    for (let r = 0; r < 3; r++) o[12 + r] = -(o[r] * m[12] + o[4 + r] * m[13] + o[8 + r] * m[14]); return o;
  }
  function aim(a, b) {
    let z = [b[0] - a[0], b[1] - a[1], b[2] - a[2]]; const zl = Math.hypot(z[0], z[1], z[2]) || 1; z = z.map(v => v / zl);
    let x = [z[2], 0, -z[0]]; const xl = Math.hypot(x[0], x[1], x[2]) || 1; x = x.map(v => v / xl);
    const y = [z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0]];
    const o = M.id(); o[0] = x[0]; o[1] = x[1]; o[2] = x[2]; o[4] = y[0]; o[5] = y[1]; o[6] = y[2]; o[8] = z[0]; o[9] = z[1]; o[10] = z[2]; o[12] = a[0]; o[13] = a[1]; o[14] = a[2]; return o;
  }

  function rig(vp, pose, o) {
    const aw = o.aw, lk = pose.look == null ? 1 : pose.look, V = m => M.mul(vp, m);
    const rootM = chain(M.tr(0, pose.y, 0), M.ry(pose.root[1]), M.rx(pose.root[0]), M.rz(pose.root[2]));
    const bodyM = chain(rootM, M.tr(0, -6, 0), M.rx(pose.body[0]), M.ry(pose.body[1]), M.rz(pose.body[2]), M.tr(0, 6, 0));
    const sub = (px, py, pz, r) => chain(bodyM, M.tr(px, py, pz), M.ry(r[1]), M.rx(r[0]), M.rz(r[2]));
    const jt = (px, py, pz, r) => chain(rootM, M.tr(px, py, pz), M.ry(r[1]), M.rx(r[0]), M.rz(r[2]));
    const lookH = [pose.head[0] + (o.lookY || 0) * .35 * lk, pose.head[1] + (o.lookX || 0) * .6 * lk, pose.head[2]];
    const rA = sub(-aw, 4, 0, pose.ra), lA = sub(aw, 4, 0, pose.la);
    const headM = sub(0, 6, 0, lookH);
    const parts = [['head', headM], ['body', bodyM], ['rArm', rA], ['lArm', lA], ['rLeg', jt(-2, -6, 0, pose.rl)], ['lLeg', jt(2, -6, 0, pose.ll)]].map(([n, m]) => [n, V(m)]);
    const items = [];
    if (pose.item) {
      const hm = chain(pose.hand === 'l' ? lA : rA, M.tr(0, -8.5, 0), M.ry(pose.roll), M.rx(PI_ / 2), M.rx(pose.ir[0]), M.ry(pose.ir[1]), M.rz(pose.ir[2]));
      const flying = pose.item === 'snowball' && pose.shot > .001;
      if (!flying && !(pose.item === 'snowball' && pose.sz < .02)) items.push({ mesh: pose.item, mat: V(pose.item === 'snowball' ? chain(hm, M.tr(0, 0, 1.2), M.sc(.4 + .6 * pose.sz)) : hm) });
      if (flying && pose.shot < 1) {
        const s = pose.shot, a = [-6, 1.3, 8], b = [-2, 5, 70];
        const pos = [a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s + Math.sin(PI_ * s) * 11, a[2] + (b[2] - a[2]) * s];
        items.push({ mesh: 'snowball', mat: V(chain(rootM, M.tr(pos[0], pos[1], pos[2]), M.ry(s * 9), M.rx(s * 7), M.sc(1.1 - .2 * s))) });
      }
      if (pose.item === 'bow') {
        const rest = [0, 0, -4.5], hand = apply(invRigid(hm), apply(rA, [0, -8.5, 0]));
        const nock = rest.map((v, i) => v + (hand[i] - v) * pose.pull), tipA = [0, 10.4, -4.5], tipB = [0, -10.4, -4.5];
        items.push({ mesh: 'seg', mat: V(chain(hm, M.seg(tipA, nock))) }, { mesh: 'seg', mat: V(chain(hm, M.seg(nock, tipB))) });
        if (pose.arrow > .5 && pose.shot < .98) items.push({ mesh: 'arrow', mat: V(chain(hm, aim(nock, [0, 0, 12]), M.tr(0, 0, pose.shot * 90))) });
      }
      if (pose.item === 'staff') {
        const sc = 1 + pose.fx * .5 + Math.sin(pose.tm * 6) * .07;
        items.push({ mesh: 'orb', mat: V(chain(hm, M.tr(0, 11, 0), M.ry(pose.tm * 1.5), M.sc(sc))) });
        for (let i = 0; i < 6; i++) {
          const an = pose.tm * (2.5 + pose.fx * 7) + i * PI_ / 3, rr = 3.6 + pose.fx * 2.4;
          items.push({ mesh: 'spark', mat: V(chain(hm, M.tr(Math.cos(an) * rr, 11 + Math.sin(pose.tm * 2.2 + i * 1.7) * 1.6, Math.sin(an) * rr), M.sc(.7 + .6 * pose.fx))) });
        }
      }
      if (pose.item === 'rod') {
        const T = apply(hm, [0, 20.8, 0]), hang = [T[0], T[1] - 9, T[2]], land = apply(rootM, [-1.5, -17, 12]), c = pose.cast;
        const B = [hang[0] + (land[0] - hang[0]) * c, hang[1] + (land[1] - hang[1]) * c + Math.sin(PI_ * c) * 16 + Math.sin(pose.tm * 3.1) * .5 * c, hang[2] + (land[2] - hang[2]) * c];
        items.push({ mesh: 'seg', mat: V(M.segW(T, B)) }, { mesh: 'bobber', mat: V(M.tr(B[0], B[1] - .6, B[2])) });
      }
    }
    if (pose.puff > 0) {
      const mouth = apply(headM, [0, 1.6, 5.2]);
      for (let i = 0; i < 5; i++) {
        const ph = ((pose.tm * .6) + i / 5) % 1, sz = Math.sin(PI_ * ph) * (.5 + ph) * 1.25;
        if (sz > .05) items.push({ mesh: 'puff', mat: V(chain(M.tr(mouth[0] + 2 + ph * 9 + Math.sin(ph * 6 + i * 2.1) * .8, mouth[1] - .5 + ph * 5.5, mouth[2] + 3 + ph * 3), M.ry(ph * 3 + i), M.rx(ph * 2), M.sc(sz))) });
      }
    }
    if (pose.pad > .02) items.push({ mesh: 'snowpad', mat: V(chain(M.tr(0, -19.2, 0), M.sc(.28 + .44 * Math.min(1, pose.pad)))) });
    return { parts, items, body: V(bodyM), bodyM, headM };
  }

  const api = { M, chain, addBox, addSolid, buildBody, buildItems, PAL, PAL_KEYS, POSES, P, lerpPose, rig };
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  root.SnowCore = api;
})(typeof window !== 'undefined' ? window : globalThis);
