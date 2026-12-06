(function (root) {
  const W = 240, H = 150;
  let cv = null, gl = null, failed = false;
  const inst = new Map();
  const bad = new Set();

  function ctx() {
    if (gl || failed) return gl;
    try {
      cv = document.createElement('canvas'); cv.width = W; cv.height = H;
      gl = cv.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: false, preserveDrawingBuffer: true });
      if (!gl) throw new Error('sin WebGL');
      gl.enable(gl.DEPTH_TEST); gl.clearColor(0, 0, 0, 0);
      cv.addEventListener('webglcontextlost', e => { e.preventDefault(); inst.clear(); });
      cv.addEventListener('webglcontextrestored', () => { gl.enable(gl.DEPTH_TEST); gl.clearColor(0, 0, 0, 0); });
    } catch (e) { failed = true; gl = null; }
    return gl;
  }

  function draw(els, kind, LIB, t, cls) {
    const g = ctx(); if (!g || !LIB || bad.has(LIB) || !els.length) return false;
    let w = inst.get(LIB);
    if (!w) { try { w = LIB.create(g); inst.set(LIB, w); } catch (e) { bad.add(LIB); return false; } }
    const M = LIB.m4;
    g.viewport(0, 0, W, H); g.clear(g.COLOR_BUFFER_BIT | g.DEPTH_BUFFER_BIT);
    if (LIB.isPet) {
      const view = M.mul(M.tr(0, 1, -46), M.mul(M.rx(.22), M.ry(-.75 + .35 * Math.sin(t / 3 * Math.PI * 2))));
      const o = LIB.thumb || {};
      w.draw(M.mul(M.persp(.52, W / H, 8, 300), view), view, t, { x: 0, y: 0, z: 0, heading: 0, scale: o.scale || 1.05, pose: o.pose, ground: o.ground });
    } else {
      const view = LIB.thumbView ? LIB.thumbView(t) : M.mul(M.tr(0, -8, -76), M.mul(M.rx(.1), M.ry(Math.PI + .45 * Math.sin(t / 3 * Math.PI * 2))));
      w.draw(M.mul(M.persp(.52, W / H, 10, 300), view), view, t);
    }
    for (const el of els) {
      let out = el.querySelector('canvas.' + cls);
      if (!out) { out = document.createElement('canvas'); out.width = W; out.height = H; out.className = cls; el.appendChild(out); }
      const c2 = out.getContext('2d'); c2.clearRect(0, 0, W, H); c2.drawImage(cv, 0, 0);
    }
    return true;
  }

  root.SnowThumb3D = { draw };
})(window);
