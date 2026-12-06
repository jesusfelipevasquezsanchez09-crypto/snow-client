(function () {
  const T = window.SnowTerms, B = window.bolt;
  if (!T) return;
  const call = async (c, a) => { const r = await B.call(c, a); if (r && r.__err) throw new Error(r.__err); return r; };
  const css = document.createElement('style');
  css.textContent = `#tm{position:fixed;inset:0;z-index:99990;background:#030810e6;display:flex;align-items:center;justify-content:center;opacity:0;transition:opacity .2s}
#tm.on{opacity:1}#tm .c{width:min(720px,92vw);height:min(620px,88vh);background:#07111f;border:1px solid #2a3a52;border-radius:18px;display:flex;flex-direction:column;overflow:hidden;color:#dfe9f5}
#tm .hd{padding:18px 22px 10px;display:flex;align-items:center;gap:12px}#tm .hd b{font:800 20px var(--disp,inherit);flex:1}#tm .hd small{color:#8a9bb0;font-size:12px}
#tm .bd{flex:1;overflow:auto;padding:4px 22px 18px;font-size:13.5px;line-height:1.6}#tm .bd h2{display:none}#tm .bd h3{font-size:15px;margin:16px 0 6px;color:#fff}
#tm .bd p{margin:6px 0;color:#c4d2e2}#tm .bd ul{margin:6px 0 6px 20px;color:#c4d2e2}#tm .bd li{margin:3px 0}#tm .bd a{color:#7fd3ff}#tm .tm-d{color:#8a9bb0;font-size:12px}
#tm .ft{padding:14px 22px;border-top:1px solid #1d2b40;display:flex;align-items:center;gap:12px;flex-wrap:wrap}#tm .ft label{flex:1;display:flex;gap:9px;align-items:center;font-size:13px;cursor:pointer;min-width:240px}
#tm .ft input{width:17px;height:17px;accent-color:#55c8f5}#tm .ft button:disabled{opacity:.45;cursor:not-allowed}#tm .hint{color:#8a9bb0;font-size:11.5px;width:100%}
.ftc{margin-left:auto;display:flex;gap:14px;align-items:center}.ftc a{color:inherit;cursor:pointer;text-decoration:underline;text-underline-offset:2px}.ftc a:hover{color:#7fd3ff}`;
  document.head.appendChild(css);

  function open(must) {
    let d = document.getElementById('tm'); if (d) d.remove();
    d = document.createElement('div'); d.id = 'tm';
    d.innerHTML = `<div class="c" role="dialog" aria-modal="true" aria-label="Términos y condiciones"><div class="hd"><b>Términos y Condiciones</b><small>Snow Client · SnowMC Network</small></div>
<div class="bd" id="tm-bd">${T.HTML}</div><div class="ft">${must
      ? `<label><input type="checkbox" id="tm-ck" disabled>He leído y acepto los Términos y Condiciones de Uso</label><button class="abtn" id="tm-no">Salir</button><button class="gold" id="tm-ok" disabled>Aceptar y continuar</button><div class="hint" id="tm-h">Baja hasta el final para poder aceptar.</div>`
      : `<span style="flex:1;color:#8a9bb0;font-size:12px">Versión ${T.VERSION}</span><button class="gold" id="tm-x">Cerrar</button>`}</div></div>`;
    document.body.appendChild(d);
    requestAnimationFrame(() => d.classList.add('on'));
    d.querySelectorAll('[data-ext]').forEach(a => a.onclick = e => { e.preventDefault(); call('open:ext', { url: a.href }).catch(() => {}); });
    const close = () => { d.classList.remove('on'); setTimeout(() => d.remove(), 200); };
    if (!must) { d.querySelector('#tm-x').onclick = close; d.onclick = e => { if (e.target === d) close(); }; return; }
    const bd = d.querySelector('#tm-bd'), ck = d.querySelector('#tm-ck'), ok = d.querySelector('#tm-ok');
    const seen = () => { if (bd.scrollTop + bd.clientHeight >= bd.scrollHeight - 30) { ck.disabled = false; d.querySelector('#tm-h').textContent = 'Marca la casilla para continuar.'; } };
    bd.onscroll = seen; seen();
    ck.onchange = () => { ok.disabled = !ck.checked; };
    d.querySelector('#tm-no').onclick = () => call('app:quit').catch(() => window.close());
    ok.onclick = async () => { ok.disabled = true; try { await call('terms:accept', { version: T.VERSION }); } catch (e) {} close(); };
  }

  const ft = document.querySelector('footer');
  if (ft) {
    const s = document.createElement('span'); s.className = 'ftc';
    s.innerHTML = '<span>Desarrollado por <b>Santivyx</b></span><a id="ft-tm">Términos y condiciones</a>';
    ft.appendChild(s);
    s.querySelector('#ft-tm').onclick = () => open(false);
    const fl = document.getElementById('fl');
    if (fl && B) call('app:version').then(v => { fl.textContent = '· Versión ' + v; }).catch(() => {});
  }
  window.SnowTermsOpen = () => open(false);
  if (B) call('terms:get').then(v => { if (v !== T.VERSION) open(true); }).catch(() => open(true));
})();
