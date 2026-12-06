// Cliente CDP mínimo para probar el launcher (WebView2 con --remote-debugging-port).
// uso: node cdp.js <puerto> eval "<expr>" | shot <archivo.png> | console <ms>
const [port, mode, arg] = process.argv.slice(2);
(async () => {
  const list = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
  const page = list.find(t => t.type === 'page' && /tauri\.localhost|index\.html/.test(t.url)) || list.find(t => t.type === 'page');
  if (!page) throw new Error('sin página');
  const ws = new WebSocket(page.webSocketDebuggerUrl);
  let id = 0; const wait = new Map(); const logs = [];
  ws.onmessage = m => {
    const d = JSON.parse(m.data);
    if (d.id && wait.has(d.id)) { wait.get(d.id)(d); wait.delete(d.id); }
    if (d.method === 'Runtime.consoleAPICalled') logs.push('[' + d.params.type + '] ' + d.params.args.map(a => a.value ?? a.description ?? '').join(' '));
    if (d.method === 'Runtime.exceptionThrown') logs.push('[exception] ' + (d.params.exceptionDetails.exception?.description || d.params.exceptionDetails.text));
    if (d.method === 'Log.entryAdded') logs.push('[log:' + d.params.entry.level + '] ' + d.params.entry.text + ' ' + (d.params.entry.url || ''));
  };
  await new Promise(r => ws.onopen = r);
  const send = (method, params = {}) => new Promise(r => { const i = ++id; wait.set(i, r); ws.send(JSON.stringify({ id: i, method, params })); });
  if (mode === 'eval') {
    const r = await send('Runtime.evaluate', { expression: arg, awaitPromise: true, returnByValue: true });
    console.log(JSON.stringify(r.result.exceptionDetails ? { error: r.result.exceptionDetails.exception?.description || r.result.exceptionDetails.text } : r.result.result.value, null, 1));
  } else if (mode === 'front') {
    console.log(JSON.stringify(await send('Page.bringToFront')));
  } else if (mode === 'shot') {
    const r = await send('Page.captureScreenshot', { format: 'png' });
    require('fs').writeFileSync(arg, Buffer.from(r.result.data, 'base64')); console.log('ok ' + arg);
  } else if (mode === 'reload') {
    await send('Runtime.enable'); await send('Log.enable'); await send('Page.enable');
    await send('Page.reload', { ignoreCache: true });
    await new Promise(r => setTimeout(r, +arg || 5000));
    console.log(logs.join(String.fromCharCode(10)) || '(sin mensajes)');
  } else if (mode === 'tour') {
    await send('Runtime.enable'); await send('Log.enable'); await send('Page.enable');
    await send('Page.reload', { ignoreCache: true });
    await new Promise(r => setTimeout(r, 6000));
    await send('Runtime.evaluate', { expression: arg, awaitPromise: true });
    await new Promise(r => setTimeout(r, 2000));
    console.log(logs.filter(l => !/lazily/.test(l)).join(String.fromCharCode(10)) || '(sin mensajes)');
  } else if (mode === 'console') {
    await send('Runtime.enable'); await send('Log.enable');
    await new Promise(r => setTimeout(r, +arg || 3000));
    console.log(logs.join('\n') || '(sin mensajes)');
  }
  ws.close();
})().catch(e => { console.error('CDP:', e.message); process.exit(1); });
