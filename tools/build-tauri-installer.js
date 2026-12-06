const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..');
const os = require('os');
const cargo = path.join(os.homedir(), '.cargo', 'bin', 'cargo.exe');
const run = (cmd, args, cwd) => execFileSync(cmd, args, { cwd, stdio: 'inherit', env: Object.assign({}, process.env, { ELECTRON_RUN_AS_NODE: '' }) });
const step = (n, msg) => console.log(`\n[${n}/6] ${msg}`);

step(1, 'Sincronizando la versión');
const version = require(path.join(ROOT, 'package.json')).version;
for (const f of ['src-tauri/Cargo.toml', 'installer-tauri/Cargo.toml']) {
  const p = path.join(ROOT, f);
  fs.writeFileSync(p, fs.readFileSync(p, 'utf8').replace(/^version = ".*"$/m, `version = "${version}"`));
}
for (const f of ['src-tauri/tauri.conf.json', 'installer-tauri/tauri.conf.json']) {
  const p = path.join(ROOT, f), j = JSON.parse(fs.readFileSync(p, 'utf8'));
  j.version = version;
  fs.writeFileSync(p, JSON.stringify(j, null, 2) + '\n');
}
fs.copyFileSync(path.join(ROOT, 'src', 'terms.js'), path.join(ROOT, 'installer', 'ui', 'terms.js'));
console.log('Versión ' + version);

step(2, 'Compilando el launcher (release)');
run(cargo, ['build', '--release', '--bin', 'snow-client'], path.join(ROOT, 'src-tauri'));

step(3, 'Preparando el paquete');
const stage = path.join(ROOT, 'installer-tauri', 'target', 'payload');
fs.rmSync(stage, { recursive: true, force: true });
fs.mkdirSync(stage, { recursive: true });
fs.copyFileSync(path.join(ROOT, 'src-tauri', 'target', 'release', 'snow-client.exe'), path.join(stage, 'Snow Client.exe'));
fs.copyFileSync(path.join(ROOT, 'app-config.json'), path.join(stage, 'app-config.json'));
fs.copyFileSync(path.join(ROOT, 'icon.png'), path.join(stage, 'icon.png'));
fs.cpSync(path.join(ROOT, 'assets'), path.join(stage, 'assets'), { recursive: true });
const zip = path.join(ROOT, 'installer-tauri', 'target', 'payload.zip');
fs.rmSync(zip, { force: true });
run(path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'tar.exe'), ['-a', '-c', '-f', zip, '-C', stage, '.'], ROOT);
console.log('Paquete: ' + (fs.statSync(zip).size / 1048576).toFixed(1) + ' MB');

step(4, 'Compilando el instalador (release)');
run(cargo, ['build', '--release'], path.join(ROOT, 'installer-tauri'));

step(5, 'Uniendo instalador y paquete');
const dist = path.join(ROOT, 'installer', 'dist');
fs.mkdirSync(dist, { recursive: true });
const out = path.join(dist, 'SnowClient-Setup.exe');
const exe = fs.readFileSync(path.join(ROOT, 'installer-tauri', 'target', 'release', 'snow-client-setup.exe'));
const pay = fs.readFileSync(zip);
const tail = Buffer.alloc(16);
tail.writeBigUInt64LE(BigInt(pay.length), 0);
tail.write('SNOWPAY1', 8, 'latin1');
fs.writeFileSync(out, Buffer.concat([exe, pay, tail]));
console.log(out + ' (' + (fs.statSync(out).size / 1048576).toFixed(1) + ' MB)');

step(6, 'Firmando');
const key = path.join(os.homedir(), '.snow-client-signing', 'update-key.secret');
if (process.argv.includes('--no-sign')) console.log('Sin firmar (--no-sign).');
else if (!fs.existsSync(key)) console.log('AVISO: no está la clave ' + key + '. El instalador no se podrá usar como actualización automática.');
else run(cargo, ['run', '--release', '-q', '--bin', 'snow-sign', '--', 'sign', key, out], path.join(ROOT, 'src-tauri'));
console.log('\nLISTO: installer\\dist\\SnowClient-Setup.exe');
