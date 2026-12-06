(function (root) {
  const strips = {};
  const IDLE_MS = 10000;

  function loader(src) {
    const L = { im: null, ok: false, used: 0, load() {
      L.used = performance.now();
      if (L.im) return;
      const im = L.im = new Image();
      im.onload = () => { if (L.im === im) L.ok = true; };
      const B = root.bolt && root.bolt.call;
      if (B) root.bolt.call('cosmetics:asset', { path: src }).then(r => { im.src = (r && r.data) || src; }).catch(() => { im.src = src; });
      else im.src = src;
    }, free() { if (L.im) { L.im.src = ''; L.im = null; L.ok = false; } } };
    return L;
  }

  function strip(src, fps) {
    if (strips[src]) return strips[src];
    const full = loader(src), face = loader(src.replace(/\.png$/, '_face.png'));
    const frame = (im, h, t) => Math.floor(t * fps) % Math.max(1, Math.floor(im.height / h));
    const S = strips[src] = {
      W: 512, H: 256, PX: 8, PY: 8, PW: 80, PH: 128,
      get ok() { return full.ok; },
      draw(g, t) {
        full.load(); if (!full.ok) return;
        g.clearRect(0, 0, 512, 256); g.drawImage(full.im, 0, frame(full.im, 256, t) * 256, 512, 256, 0, 0, 512, 256);
      },
      face(g, t) {
        face.load(); if (!face.ok) return;
        g.clearRect(0, 0, 80, 128); g.drawImage(face.im, 0, frame(face.im, 128, t) * 128, 80, 128, 0, 0, 80, 128);
      },
      sweep(now) { for (const L of [full, face]) if (L.im && now - L.used > IDLE_MS) L.free(); }
    };
    return S;
  }

  setInterval(() => { const now = performance.now(); for (const k in strips) strips[k].sweep(now); }, 5000);

  root.SnowCapeAnim = { of: it => !it ? null : it.strip ? strip(it.strip, it.fps || 12) : it.anim ? root.SnowCapeS || null : null };
})(window);
