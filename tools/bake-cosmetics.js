'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const OUT = path.join(ROOT, 'snow-cosmetics-addon', 'src', 'main', 'resources', 'assets', 'snow_cosmetics');
fs.mkdirSync(path.join(OUT, 'models'), { recursive: true });

class W {
  constructor() { this.c = []; }
  b(v) { const x = Buffer.alloc(1); x.writeUInt8(v); this.c.push(x); }
  s(v) { const x = Buffer.alloc(2); x.writeUInt16BE(v); this.c.push(x); }
  i(v) { const x = Buffer.alloc(4); x.writeInt32BE(v); this.c.push(x); }
  f(v) { const x = Buffer.alloc(4); x.writeFloatBE(v); this.c.push(x); }
  fa(a) { const x = Buffer.alloc(a.length * 4); for (let k = 0; k < a.length; k++) x.writeFloatBE(a[k], k * 4); this.c.push(x); }
  u(str) { const t = Buffer.from(str, 'utf8'); this.s(t.length); this.c.push(t); }
  out() { return Buffer.concat(this.c); }
}

function quadify(data, stride) {
  const q = [];
  for (let i = 0; i + 6 * stride <= data.length; i += 6 * stride) {
    for (const k of [0, 1, 2, 5]) for (let j = 0; j < stride; j++) q.push(data[i + k * stride + j]);
  }
  return Float32Array.from(q);
}

// Quita las caras que quedan enteras dentro de otra caja de la misma malla (pico dentro de la cabeza,
// base de una caja apoyada en otra…). Las mallas son cajas convexas de 6 caras seguidas y cada malla
// se mueve rígida, así que esas caras no se ven nunca. Si la malla no son solo cajas, no se toca.
// Las caras que coinciden con una cara de la otra caja mirando al mismo lado se dejan (se verían).
const PRUNE = { quads: 0, kept: 0 };
function prune(q, stride) {
  const QV = 4 * stride, BV = 6 * QV;
  if (q.length % BV) return q;
  const P = i => [q[i], q[i + 1], q[i + 2]];
  const boxes = [];
  for (let b = 0; b < q.length; b += BV) {
    const pts = [];
    for (let i = 0; i < 24; i++) pts.push(P(b + i * stride));
    const c = [0, 1, 2].map(k => pts.reduce((a, p) => a + p[k], 0) / 24);
    const planes = [];
    for (let f = 0; f < 6; f++) {
      const [a, bb, cc, d] = [0, 1, 2, 3].map(k => pts[f * 4 + k]);
      const u = [cc[0] - a[0], cc[1] - a[1], cc[2] - a[2]], v = [d[0] - bb[0], d[1] - bb[1], d[2] - bb[2]];
      let n = [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]];
      const l = Math.hypot(n[0], n[1], n[2]);
      if (l < 1e-9) return q;
      n = n.map(x => x / l);
      const o = (a[0] + bb[0] + cc[0] + d[0]) / 4, o1 = (a[1] + bb[1] + cc[1] + d[1]) / 4, o2 = (a[2] + bb[2] + cc[2] + d[2]) / 4;
      if (n[0] * (c[0] - o) + n[1] * (c[1] - o1) + n[2] * (c[2] - o2) > 0) n = n.map(x => -x);
      for (const p of [a, bb, cc, d]) if (Math.abs(n[0] * (p[0] - o) + n[1] * (p[1] - o1) + n[2] * (p[2] - o2)) > 1e-4) return q;
      planes.push({ n, o: [o, o1, o2] });
    }
    boxes.push(planes);
  }
  const E = 1e-4, out = [];
  for (let b = 0; b < boxes.length; b++) {
    for (let f = 0; f < 6; f++) {
      const base = b * BV + f * QV, pts = [0, 1, 2, 3].map(k => P(base + k * stride)), nq = boxes[b][f].n;
      let hidden = false;
      for (let o = 0; o < boxes.length && !hidden; o++) {
        if (o === b) continue;
        hidden = boxes[o].every(({ n, o: p }) => {
          const ds = pts.map(x => n[0] * (x[0] - p[0]) + n[1] * (x[1] - p[1]) + n[2] * (x[2] - p[2]));
          if (ds.some(d => d > E)) return false;
          return !ds.every(d => d > -E) || n[0] * nq[0] + n[1] * nq[1] + n[2] * nq[2] < -.999;
        });
      }
      PRUNE.quads++;
      if (hidden) continue;
      PRUNE.kept++;
      for (let k = 0; k < QV; k++) out.push(q[base + k]);
    }
  }
  return Float32Array.from(out);
}

require(path.join(ROOT, 'src', 'wings3d.js'));
require(path.join(ROOT, 'src', 'themes.js'));

require(path.join(ROOT, 'src', 'wings-dragon3d.js'));
{
  const B = globalThis.WingsDragon3D._bake, m4 = globalThis.Wings3D.m4;
  const PERIOD = globalThis.WingsDragon3D.PERIOD, FLAP_AMP = 0.3, N = 90;
  const parts = B.parts().map(p => Object.assign({}, p, { q: quadify(p.v, 8) }));
  const w = new W();
  w.i(0x534e5747); w.i(parts.length); w.i(N); w.f(PERIOD);
  for (const p of parts) { w.b(p.kind); w.f(p.gph); w.i(p.q.length / 8); w.fa(p.q); }
  const root = B.rootFor(1);
  for (let n = 0; n < N; n++) {
    const F = B.frames(PERIOD * n / N, FLAP_AMP);
    for (const p of parts) w.fa(m4.mul(root, B.partMatrix(p, F)));
  }
  fs.writeFileSync(path.join(OUT, 'models', 'wings_dragon.bin'), w.out());
  console.log('alas de dragón: ' + parts.length + ' piezas, ' + N + ' fotogramas');
}

require(path.join(ROOT, 'src', 'wings-angel3d.js'));
{
  const B = globalThis.WingsAngel3D._bake, m4 = globalThis.Wings3D.m4;
  const PERIOD = globalThis.WingsAngel3D.PERIOD, FLAP_AMP = 0.3, N = 90;
  const parts = B.parts().map(p => Object.assign({}, p, { q: quadify(p.v, 8) }));
  const w = new W();
  w.i(0x534e5747); w.i(parts.length); w.i(N); w.f(PERIOD);
  for (const p of parts) { w.b(p.kind); w.f(p.gph); w.i(p.q.length / 8); w.fa(p.q); }
  const root = B.rootFor(1);
  for (let n = 0; n < N; n++) {
    const F = B.frames(PERIOD * n / N, FLAP_AMP);
    for (const p of parts) w.fa(m4.mul(root, B.partMatrix(p, F)));
  }
  fs.writeFileSync(path.join(OUT, 'models', 'wings_angel.bin'), w.out());
  console.log('alas de ángel: ' + parts.length + ' piezas, ' + N + ' fotogramas');
}

require(path.join(ROOT, 'src', 'wings-black3d.js'));
{
  const B = globalThis.WingsBlack3D._bake, m4 = globalThis.Wings3D.m4;
  const PERIOD = globalThis.WingsBlack3D.PERIOD, FLAP_AMP = 0.3, N = 90;
  for (const lod of [false, true]) {
    const parts = B.parts(lod).map(p => Object.assign({}, p, { q: quadify(p.v, 8) }));
    const w = new W();
    w.i(0x534e5747); w.i(parts.length); w.i(N); w.f(PERIOD);
    for (const p of parts) { w.b(p.kind); w.f(p.gph); w.i(p.q.length / 8); w.fa(p.q); }
    const root = B.rootFor(1);
    for (let n = 0; n < N; n++) {
      const F = B.frames(PERIOD * n / N, FLAP_AMP);
      for (const p of parts) w.fa(m4.mul(root, B.partMatrix(p, F)));
    }
    fs.writeFileSync(path.join(OUT, 'models', lod ? 'wings_black_lod.bin' : 'wings_black.bin'), w.out());
    console.log('alas negras' + (lod ? ' (lejos)' : '') + ': ' + parts.length + ' piezas, ' + parts[0].q.length / 8 + ' vértices, ' + N + ' fotogramas');
  }
}

require(path.join(ROOT, 'src', 'bandana3d.js'));
const THEMES = globalThis.SnowThemes;
const jobs = [[globalThis.WingsSnow3D, 'wings_snow.bin', true], [globalThis.Bandana3D, 'bandana.bin', false], [globalThis.WingsTheme[THEMES[0].id], 'wings_tex.bin', true],
  [globalThis.WingsSnow3D, 'wings_snow_lod.bin', true, true], [globalThis.WingsTheme[THEMES[0].id], 'wings_tex_lod.bin', true, true]]
  .concat(THEMES.map(t => [globalThis.BandanaTheme[t.id], 'bandana_' + t.id + '.bin', false]));
for (const t of THEMES) {
  fs.copyFileSync(path.join(ROOT, 'src', 'cosmetics', 'textures', t.id + '.png'), path.join(OUT, 'textures', t.id + '.png'));
  fs.copyFileSync(path.join(ROOT, 'src', 'cosmetics', 'capes', t.id + '_emblem.png'), path.join(OUT, 'textures', 'cape', t.id + '_emblem.png'));
}
for (const [L, file, sym, lod] of jobs) {
  const B = L._bake, m4 = globalThis.Wings3D.m4, PERIOD = L.PERIOD, N = 90;
  const parts = B.parts(lod).map(p => Object.assign({}, p, { q: quadify(p.v, 8) }));
  const w = new W();
  w.i(0x534e5747); w.i(parts.length); w.i(N); w.f(PERIOD);
  for (const p of parts) { w.b(p.kind); w.f(p.gph); w.i(p.q.length / 8); w.fa(p.q); }
  const root = B.rootFor(1);
  for (let n = 0; n < N; n++) {
    const F = B.frames(PERIOD * n / N, 0.3);
    for (const p of parts) w.fa(sym ? m4.mul(root, B.partMatrix(p, F)) : B.partMatrix(p, F));
  }
  fs.writeFileSync(path.join(OUT, 'models', file), w.out());
  console.log(file + ': ' + parts.length + ' piezas, ' + parts.reduce((a, p) => a + p.q.length / 8, 0) + ' vértices, ' + N + ' fotogramas');
}

require(path.join(ROOT, 'src', 'dragon3d.js'));
{
  const D = globalThis.Dragon3D, PERIOD = D.PERIOD, N = 90;
  const names = Object.keys(D._data);
  const w = new W();
  w.i(0x534e4452); w.i(names.length);
  for (const n of names) { const v = prune(quadify(D._data[n], 7), 7); w.u(n); w.i(v.length / 7); w.fa(v); }
  w.i(D.POSES.length);
  let maxE = 0;
  for (const [id] of D.POSES) {
    w.u(id); w.f(PERIOD); w.i(N);
    for (let n = 0; n < N; n++) {
      const P = D._pose(PERIOD * n / N, { pose: id, ground: 0, y: 16, scale: 1, heading: 0, face: 0 });
      maxE = Math.max(maxE, P.length);
      w.s(P.length);
      for (const [name, M] of P) { w.s(names.indexOf(name)); w.fa(M); }
    }
  }
  fs.writeFileSync(path.join(OUT, 'models', 'dragon.bin'), w.out());
  console.log('dragón: ' + names.length + ' mallas, ' + D.POSES.length + ' poses, máx. ' + maxE + ' piezas por fotograma');
}

require(path.join(ROOT, 'src', 'pets3d.js'));
for (const [id, P] of Object.entries(globalThis.Pet3D)) {
  const N = 90, names = Object.keys(P._data), w = new W();
  w.i(0x534e5032); w.i(P.PAL.length);
  for (const c of P.PAL) { w.f(c[0]); w.f(c[1]); w.f(c[2]); w.f(c[3]); }
  w.i(names.length);
  for (const n of names) { const v = prune(quadify(P._data[n], 7), 7); w.u(n); w.i(v.length / 7); w.fa(v); }
  w.i(P.POSES.length);
  let maxE = 0;
  for (const [pose] of P.POSES) {
    w.u(pose); w.f(P.PERIOD); w.i(N);
    for (let n = 0; n < N; n++) {
      const F = P._pose(P.PERIOD * n / N, { pose, ground: 0, y: 16, scale: 1, heading: 0, face: 0 });
      maxE = Math.max(maxE, F.length);
      w.s(F.length);
      for (const [name, M] of F) { w.s(names.indexOf(name)); w.fa(M); }
    }
  }
  fs.writeFileSync(path.join(OUT, 'models', 'pet_' + id + '.bin'), w.out());
  console.log('mascota ' + id + ': ' + names.length + ' mallas, ' + P.POSES.length + ' poses, máx. ' + maxE + ' piezas');
}

try {
  const { createCanvas } = require('canvas');
  globalThis.document = { createElement: () => createCanvas(1, 1) };
  require(path.join(ROOT, 'src', 'cape-s-anim.js'));
  const S = globalThis.SnowCapeS, N = 48, TW = 256, TH = 128;
  const dir = path.join(OUT, 'textures', 'cape', 'anim');
  fs.rmSync(dir, { recursive: true, force: true }); fs.mkdirSync(dir, { recursive: true });
  const big = createCanvas(S.W, S.H), bg = big.getContext('2d');
  const small = createCanvas(TW, TH), sg = small.getContext('2d');
  sg.imageSmoothingEnabled = false;
  for (let n = 0; n < N; n++) {
    S.draw(bg, S.LOOP * n / N);
    sg.clearRect(0, 0, TW, TH); sg.drawImage(big, 0, 0, TW, TH);
    fs.writeFileSync(path.join(dir, String(n).padStart(2, '0') + '.png'), small.toBuffer('image/png'));
  }
  fs.writeFileSync(path.join(dir, 'anim.json'), JSON.stringify({ frames: N, fps: N / S.LOOP }));
  const still = path.join(ROOT, 'src', 'cosmetics', 'capes', 'snow_client.png');
  if (fs.existsSync(still)) { fs.mkdirSync(path.join(OUT, 'textures', 'cape'), { recursive: true }); fs.copyFileSync(still, path.join(OUT, 'textures', 'cape', 'snow_client.png')); }
  console.log('capa animada: ' + N + ' fotogramas de ' + TW + 'x' + TH);
} catch (e) {
  console.log('capa animada OMITIDA (instala el paquete con: npm i canvas): ' + e.message);
}
