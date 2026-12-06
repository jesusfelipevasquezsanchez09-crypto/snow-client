(function () {
  'use strict';
  if (window.bolt) return;
  var T = window.__TAURI_INTERNALS__;
  if (!T) return;
  var L = Object.create(null);

  function dispatch(ev) {
    var p = (ev && ev.payload) || {};
    var list = L[p.n];
    if (!list) return;
    list.slice().forEach(function (cb) { try { cb(p.d); } catch (e) { console.error(e); } });
  }
  T.invoke('plugin:event|listen', { event: 'bolt:event', target: { kind: 'Any' }, handler: T.transformCallback(dispatch) });

  function call(cmd, args) {
    return T.invoke('bolt_call', { cmd: String(cmd), args: args === undefined ? null : args })
      .catch(function (e) { throw new Error(typeof e === 'string' ? e : (e && e.message) || String(e)); });
  }
  function on(name, cb) {
    if (typeof cb !== 'function') return function () {};
    (L[name] = L[name] || []).push(cb);
    return function () { var a = L[name]; var i = a ? a.indexOf(cb) : -1; if (i >= 0) a.splice(i, 1); };
  }
  Object.defineProperty(window, 'bolt', { value: Object.freeze({ call: call, on: on }), writable: false, configurable: false });

  function region(el) {
    for (var n = el; n && n.nodeType === 1; n = n.parentElement) {
      var s = getComputedStyle(n), r = s.getPropertyValue('-webkit-app-region') || s.getPropertyValue('app-region');
      if (r === 'no-drag') return '';
      if (r === 'drag') return 'drag';
    }
    return '';
  }
  document.addEventListener('mousedown', function (e) {
    if (e.button !== 0 || region(e.target) !== 'drag') return;
    e.preventDefault();
    call('win', e.detail === 2 ? 'max' : 'drag').catch(function () {});
  }, true);

  var ext = function (u) { return /^https?:\/\//i.test(String(u || '')) && !/^https?:\/\/tauri\.localhost/i.test(String(u)); };
  window.open = function (u) { if (ext(u)) call('open:ext', { url: String(u) }).catch(function () {}); return null; };
  document.addEventListener('click', function (e) {
    var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
    if (!a) return;
    var href = a.getAttribute('href') || '';
    if (ext(href) && (a.target === '_blank' || !/^https?:\/\/tauri\.localhost/i.test(href))) { e.preventDefault(); call('open:ext', { url: a.href }).catch(function () {}); }
  }, true);
})();
