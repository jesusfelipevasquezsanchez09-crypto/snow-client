const { app, BrowserWindow } = require('electron');
const path = require('path');
const fs = require('fs');

const ROOT = path.join(__dirname, '..');
const OUT = path.join(ROOT, 'snow-cosmetics-addon', 'src', 'main', 'resources', 'assets', 'snow_cosmetics', 'textures', 'thumb');
const W = 384, H = 240;
const SCRIPTS = ['wings3d.js', 'wings-dragon3d.js', 'wings-angel3d.js', 'themes.js', 'wings-black3d.js', 'bandana3d.js', 'dragon3d.js', 'pets3d.js'];

const PAGE = `<!doctype html><html><head><base href="file:///${path.join(ROOT, 'src').split(path.sep).join('/')}/"></head><body style="margin:0;background:transparent">
${SCRIPTS.map(s => `<script src="${path.join(ROOT, 'src', s).replace(/\\/g, '/')}"></script>`).join('\n')}
<script>
// 1) crea todos los modelos (así empiezan a cargar sus texturas); 2) renderAll los dibuja cuando ya cargaron
window.prepare = function () {
  const W = ${W}, H = ${H};
  const cv = document.createElement('canvas'); cv.width = W; cv.height = H;
  const gl = cv.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: false, preserveDrawingBuffer: true });
  gl.enable(gl.DEPTH_TEST); gl.clearColor(0, 0, 0, 0);
  window.__R = { cv, gl, inst: new Map() };
  const L = libsAndItems();
  for (const [, k] of L.items) { const LIB = L.libs[k]; if (LIB && !__R.inst.has(LIB)) try { __R.inst.set(LIB, LIB.create(gl)); } catch (e) {} }
  return __R.inst.size;
};
function libsAndItems() {
  const libs = { dragon: window.Dragon3D, dragonwings: window.WingsDragon3D, angelwings: window.WingsAngel3D, blackwings: window.WingsBlack3D, snowwings: window.WingsSnow3D, bandana: window.Bandana3D };
  for (const [k, L] of Object.entries(window.Pet3D || {})) libs['pet_' + k] = L;
  const items = [
    ['wings_dragon_lunar', 'dragonwings'], ['wings_angel', 'angelwings'], ['wings_negras', 'blackwings'], ['wings_snow', 'snowwings'],
    ['hat_cinta_snow', 'bandana'], ['pet_dragon_azul', 'dragon'], ['pet_pinguino', 'pet_pinguino'], ['pet_zorro', 'pet_zorro'], ['pet_buho', 'pet_buho']
  ];
  for (const t of window.SnowThemes || []) {
    libs['w_' + t.id] = (window.WingsTheme || {})[t.id]; libs['b_' + t.id] = (window.BandanaTheme || {})[t.id];
    items.push(['wings_' + t.id, 'w_' + t.id], ['hat_cinta_' + t.id, 'b_' + t.id]);
  }
  return { libs, items };
}
window.renderAll = function () {
  const W = ${W}, H = ${H}, { cv, gl, inst } = __R, { libs, items } = libsAndItems();
  const out = {}, fails = [];
  for (const [id, k] of items) {
    const LIB = libs[k];
    if (!LIB) { fails.push(id + ' (sin librería ' + k + ')'); continue; }
    try {
      let w = inst.get(LIB); if (!w) { w = LIB.create(gl); inst.set(LIB, w); }
      // misma cámara que src/thumb3d.js; alas y cintas de espaldas (t = 0), mascotas de tres cuartos
      const M = LIB.m4, t = LIB.isPet ? 0.75 : 0;
      gl.viewport(0, 0, W, H); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      if (LIB.isPet) {
        const view = M.mul(M.tr(0, 1, -46), M.mul(M.rx(.22), M.ry(-.75 + .35 * Math.sin(t / 3 * Math.PI * 2))));
        const o = LIB.thumb || {};
        w.draw(M.mul(M.persp(.52, W / H, 8, 300), view), view, t, { x: 0, y: 0, z: 0, heading: 0, scale: o.scale || 1.05, pose: o.pose, ground: o.ground });
      } else {
        const view = LIB.thumbView ? LIB.thumbView(t) : M.mul(M.tr(0, -8, -76), M.mul(M.rx(.1), M.ry(Math.PI + .45 * Math.sin(t / 3 * Math.PI * 2))));
        w.draw(M.mul(M.persp(.52, W / H, 10, 300), view), view, t);
      }
      out[id] = cv.toDataURL('image/png');
    } catch (e) { fails.push(id + ' (' + e.message + ')'); }
  }
  return { out, fails };
};
</script></body></html>`;

app.whenReady().then(async () => {
  const tmp = path.join(app.getPath('temp'), 'snow-thumbs.html');
  fs.writeFileSync(tmp, PAGE);
  const w = new BrowserWindow({ show: false, width: W, height: H, webPreferences: { offscreen: true } });
  await w.loadFile(tmp);
  const n = await w.webContents.executeJavaScript('prepare()');
  for (let i = 0; i < 6; i++) { await new Promise(r => setTimeout(r, 700)); await w.webContents.executeJavaScript('renderAll(), 0'); }
  console.log('modelos:', n);
  const { out, fails } = await w.webContents.executeJavaScript('renderAll()');
  fs.mkdirSync(OUT, { recursive: true });
  for (const [id, url] of Object.entries(out)) fs.writeFileSync(path.join(OUT, id + '.png'), Buffer.from(url.split(',')[1], 'base64'));
  console.log('miniaturas:', Object.keys(out).length, fails.length ? '| fallaron: ' + fails.join(', ') : '');
  app.quit();
});
