(function (root) {
  const W = 512, H = 256, LOOP = 6;
  const PX = 8, PY = 8, PW = 80, PH = 128;
  const GW = 40, GH = 64, SC = 2;
  const TAU = Math.PI * 2, N = GW * GH;
  const hash = (x, y) => { let h = (x * 374761393 + y * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177 | 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };

  const RAMP = ['#02050f', '#06112e', '#0a1f5c', '#103896', '#1c60d6', '#48a2f4', '#8dcdff', '#d2eeff', '#ffffff']
    .map(h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)]);

  let ST = null, low = null, lowG = null, img = null;
  const edgeY = x => 63 - 17 * Math.abs(x - 19.5) / 19.5 - [0, 3, 1, 5, 2, 0, 4][x % 7] * .9;
  const TOPLEN = [16, 15, 17, 14, 11, 9, 10, 6, 4, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0];

  function init() {
    const inside = new Uint8Array(N), dist = new Float32Array(N), top = new Float32Array(N).fill(-1);
    for (let y = 0; y < GH; y++) for (let x = 0; x < GW; x++) {
      const i = y * GW + x, xm = Math.min(x, GW - 1 - x), be = edgeY(x);
      inside[i] = y <= be ? 1 : 0;
      dist[i] = Math.min(xm + .5, (be - y) * .75 + .4);
      const L = TOPLEN[xm];
      if (y < L) top[i] = .5 + .5 * (1 - y / L);
    }
    const c = document.createElement('canvas'); c.width = GW; c.height = GH;
    const g = c.getContext('2d'); g.lineJoin = 'miter'; g.miterLimit = 6; g.lineCap = 'butt'; g.strokeStyle = '#fff'; g.lineWidth = 5.4;
    g.beginPath(); g.moveTo(31, 24.5); g.lineTo(14.5, 24); g.lineTo(10, 30); g.lineTo(29.5, 37); g.lineTo(25.5, 44.5); g.lineTo(9, 43); g.stroke();
    const d = g.getImageData(0, 0, GW, GH).data, sm = new Uint8Array(N);
    for (let i = 0; i < N; i++) sm[i] = d[i * 4 + 3] > 110 ? 1 : 0;
    const at = (x, y) => (x < 0 || y < 0 || x >= GW || y >= GH) ? 0 : sm[y * GW + x];
    const sGlow = new Float32Array(N), sEdge = new Int8Array(N);
    for (let y = 0; y < GH; y++) for (let x = 0; x < GW; x++) {
      const i = y * GW + x;
      if (sm[i]) { sEdge[i] = !at(x - 1, y) || !at(x, y - 1) ? 1 : (!at(x + 1, y) || !at(x, y + 1) ? -1 : 0); continue; }
      let best = 9; for (let dy = -3; dy <= 3; dy++) for (let dx = -3; dx <= 3; dx++) if (at(x + dx, y + dy)) best = Math.min(best, Math.hypot(dx, dy));
      sGlow[i] = best <= 3.2 ? 1 - best / 3.6 : 0;
    }
    const fir = [];
    const addFir = (cx, y0, h, dir) => {
      for (let r = 0; r < h; r++) { const y = y0 + r * dir; fir.push([cx, y, r / h], [cx - 1, y, r / h]); }
      for (let r = 3; r < h; r += 3) { const len = 1 + Math.floor(r / 3.2), y = y0 + r * dir; for (let j = 1; j <= len; j++) { fir.push([cx - 1 - j, y - j * dir, r / h], [cx + j, y - j * dir, r / h]); } }
    };
    addFir(20, 9, 15, 1); addFir(20, 57, 10, -1);
    const shards = [];
    [[30, 5], [45, 5]].forEach(([y0, len]) => { for (let i = 0; i < len; i++) { const sp = Math.floor((len - i) / 2.2); for (let j = -sp; j <= sp; j++) { shards.push([i + 1, y0 + j, 1 - i / len], [GW - 2 - i, y0 + j, 1 - i / len]); } } });
    const SPARK = [[9, 21, 0], [31, 21, .25], [6, 36, .5], [34, 36, .75], [11, 50, .15], [29, 50, .6], [20, 5, .4], [14, 14, .9], [26, 14, .1], [15, 55, .3], [25, 55, .8], [8, 28, .55], [32, 28, .05]];
    const FLK = Array.from({ length: 12 }, (_, j) => ({ x: Math.floor(hash(j, 3) * GW), y: Math.floor(hash(j, 9) * GH), sp: 1 + (j % 2), sw: 1 + (j % 3) }));
    low = document.createElement('canvas'); low.width = GW; low.height = GH; lowG = low.getContext('2d'); img = lowG.createImageData(GW, GH);
    ST = { inside, dist, top, sm, sGlow, sEdge, fir, shards, SPARK, FLK };
  }

  function draw(ctx, t) {
    if (!ST) init();
    t = ((t % LOOP) + LOOP) % LOOP; const k = t / LOOP;
    const { inside, dist, top, sm, sGlow, sEdge, fir, shards, SPARK, FLK } = ST;
    const V = new Float32Array(N);
    const pulse = .5 + .5 * Math.sin(k * TAU);

    for (let y = 0; y < GH; y++) for (let x = 0; x < GW; x++) {
      const i = y * GW + x;
      if (!inside[i]) { V[i] = -1; continue; }
      const R = 7 + Math.max(0, y - 36) * .42;
      let g = Math.max(0, 1 - dist[i] / R); g *= g;
      const wave = Math.sin(TAU * (k - (x + y) / 42));
      const cx = (x - 19.5) / 19.5, cy = (y - 33) / 33;
      let v = .05 + .035 * Math.max(0, 1 - Math.hypot(cx, cy)) + g * (.74 + .16 * wave);
      v += (hash(x, y) - .5) * .12 * Math.min(1, g * 3);
      if (top[i] >= 0) v = Math.max(v, top[i] + .08 * wave - (hash(x, y) > .9 ? .12 : 0));
      V[i] = v;
    }
    const sweep = k * 125 - 30;
    for (let i = 0; i < N; i++) {
      if (V[i] < 0) continue;
      const x = i % GW, y = (i / GW) | 0;
      if (sm[i]) {
        const tt = ((x - 12) / 18 + (y - 25) / 18) / 2;
        let v = .98 - .5 * tt + (((x + y * 2) % 7) < 2 ? .1 : 0);
        if (sEdge[i] === 1) v = 1; else if (sEdge[i] === -1) v = .52;
        v += .5 * Math.max(0, 1 - Math.abs(x + y - sweep) / 5);
        v += .06 * Math.sin(TAU * (k + hash(x, y)));
        V[i] = Math.min(1, v);
      } else if (sGlow[i] > 0) V[i] = Math.max(V[i], sGlow[i] * (.45 + .3 * pulse));
    }
    const put = (x, y, v) => { if (x < 0 || y < 0 || x >= GW || y >= GH) return; const i = y * GW + x; if (V[i] >= 0 && !sm[i]) V[i] = Math.max(V[i], v); };
    fir.forEach(([x, y, r]) => put(x, y, .8 + .2 * Math.max(0, Math.sin(TAU * (k * 2 - r * 1.2)))));
    shards.forEach(([x, y, r]) => put(x, y, .55 + .35 * r + .1 * Math.sin(TAU * (k - r))));
    SPARK.forEach(([x, y, ph]) => {
      const a = (Math.sin(TAU * (k * 2 + ph)) + 1) / 2;
      if (a > .15) put(x, y, 1);
      if (a > .4) { put(x - 1, y, .9); put(x + 1, y, .9); put(x, y - 1, .9); put(x, y + 1, .9); }
      if (a > .75) { put(x - 2, y, .8); put(x + 2, y, .8); put(x, y - 2, .8); put(x, y + 2, .8); }
    });
    FLK.forEach(f => put((f.x + Math.round(Math.sin(TAU * (k * f.sp + f.x / 9)) * f.sw) + GW) % GW, (f.y + Math.floor(k * GH * f.sp)) % GH, .85));

    const d = img.data;
    for (let i = 0; i < N; i++) {
      const v = V[i], o = i * 4;
      if (v < 0) { d[o + 3] = 0; continue; }
      const c = RAMP[Math.max(0, Math.min(8, Math.round(v * 8)))];
      d[o] = c[0]; d[o + 1] = c[1]; d[o + 2] = c[2]; d[o + 3] = 255;
    }
    lowG.putImageData(img, 0, 0);

    ctx.save(); ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.clearRect(0, 0, W, H);
    const bg = ctx.createLinearGradient(0, 0, 0, H * .54); bg.addColorStop(0, '#0a1f5c'); bg.addColorStop(1, '#030a22');
    ctx.fillStyle = bg; ctx.fillRect(0, 0, W, H);
    ctx.clearRect(PX, PY, PW, PH);
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(low, PX, PY, GW * SC, GH * SC);
    ctx.restore();
  }

  root.SnowCapeS = { W, H, PX, PY, PW, PH, LOOP, draw };
})(typeof window !== 'undefined' ? window : globalThis);
