const fs = require('fs'), path = require('path'), cp = require('child_process');
const VERSION = '9.2.1';
const DIR = path.join(__dirname, '.gradle-dist');
const isWin = process.platform === 'win32';

function sysVersion() {
  try {
    const r = cp.spawnSync('gradle --version', { shell: true, encoding: 'utf8' });
    const m = /Gradle\s+(\d+)\.(\d+)/.exec(r.stdout || '');
    return m ? [+m[1], +m[2]] : null;
  } catch (_) { return null; }
}

let stopped = false;
function stopOld(cmd) {
  if (stopped) return; stopped = true;
  try { cp.spawnSync(cmd + ' --stop', { shell: true, stdio: 'ignore', timeout: 60000 }); } catch (_) {}
}

async function ensureGradle(version = VERSION) {
  const c = await resolveGradle(version); stopOld(c); return c;
}

async function resolveGradle(VERSION) {
  if (process.env.SNOW_GRADLE && VERSION === '9.2.1') return process.env.SNOW_GRADLE;
  const v = sysVersion();
  const want = VERSION.split('.').map(Number);
  if (v && (v[0] > want[0] || (v[0] === want[0] && v[1] >= want[1]))) return 'gradle';
  const home = path.join(DIR, 'gradle-' + VERSION);
  const bin = path.join(home, 'bin', isWin ? 'gradle.bat' : 'gradle');
  if (fs.existsSync(bin)) return '"' + bin + '"';
  console.log('Tu Gradle' + (v ? ' (' + v.join('.') + ')' : '') + ' es demasiado viejo para Loom 1.14: descargando Gradle ' + VERSION + ' (una sola vez, ~130 MB)...');
  fs.mkdirSync(DIR, { recursive: true });
  const zip = path.join(DIR, 'gradle-' + VERSION + '-bin.zip');
  const res = await fetch('https://services.gradle.org/distributions/gradle-' + VERSION + '-bin.zip');
  if (!res.ok) throw new Error('No se pudo descargar Gradle (' + res.status + '). Instala Gradle 9.2+ a mano o define SNOW_GRADLE con la ruta de gradle.bat');
  fs.writeFileSync(zip, Buffer.from(await res.arrayBuffer()));
  const winTar = path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'tar.exe');
  const x = isWin ? cp.spawnSync(fs.existsSync(winTar) ? winTar : 'tar', ['-xf', zip, '-C', DIR]) : cp.spawnSync('unzip', ['-q', '-o', zip, '-d', DIR]);
  if (x.status !== 0 || !fs.existsSync(bin)) throw new Error('No se pudo descomprimir Gradle en ' + DIR);
  try { fs.unlinkSync(zip); } catch (_) {}
  console.log('Gradle ' + VERSION + ' listo.');
  return '"' + bin + '"';
}
module.exports = { ensureGradle };
