const fs = require('fs'), path = require('path'), cp = require('child_process');
const ROOT = path.join(__dirname, '..'), ADDON = path.join(ROOT, 'snow-fps-fake-addon'), OUT = path.join(ROOT, 'assets', 'snowfps');
const LOOM = '1.14-SNAPSHOT';

const GROUPS = {
  '1.19': { mcs: ['1.19', '1.19.1', '1.19.2', '1.19.3', '1.19.4'], target: '1.19.4', range: '>=1.19 <=1.19.4', java: 17 },
  '1.20': { mcs: ['1.20', '1.20.1', '1.20.2', '1.20.3', '1.20.4'], target: '1.20.4', range: '>=1.20 <=1.20.4', java: 17 },
  '1.20.5': { mcs: ['1.20.5', '1.20.6'], target: '1.20.6', range: '>=1.20.5 <=1.20.6', java: 21 },
  '1.21': { mcs: ['1.21', '1.21.1'], target: '1.21.1', range: '>=1.21 <=1.21.1', java: 21 },
  '1.21.2': { mcs: ['1.21.2', '1.21.3', '1.21.4'], target: '1.21.4', range: '>=1.21.2 <=1.21.4', java: 21 },
  '1.21.5': { mcs: ['1.21.5', '1.21.6', '1.21.7', '1.21.8'], target: '1.21.8', range: '>=1.21.5 <=1.21.8', java: 21 },
  '1.21.9': { mcs: ['1.21.9', '1.21.10'], target: '1.21.10', range: '>=1.21.9 <=1.21.10', java: 21, entries: true },
  '1.21.11': { mcs: ['1.21.11'], target: '1.21.11', range: '1.21.11', java: 21, entries: true }
};
const UA = { 'User-Agent': 'SnowClient-build/1.0' };
const jget = async u => { const r = await fetch(u, { headers: UA }); if (!r.ok) throw new Error('HTTP ' + r.status + ' ' + u); return r.json(); };

async function resolve(mc) {
  const yarn = (await jget('https://meta.fabricmc.net/v2/versions/yarn/' + mc))[0];
  if (!yarn) throw new Error('No hay Yarn para ' + mc);
  const loaders = await jget('https://meta.fabricmc.net/v2/versions/loader');
  const loader = (loaders.find(x => x.stable) || loaders[0]).version;
  const api = await jget('https://api.modrinth.com/v2/project/fabric-api/version?game_versions=' + encodeURIComponent(JSON.stringify([mc])) + '&loaders=' + encodeURIComponent(JSON.stringify(['fabric'])));
  if (!api.length) throw new Error('No hay Fabric API para ' + mc);
  return { yarn: yarn.version, loader, api: api[0].version_number };
}

async function build(g) {
  const G = GROUPS[g]; if (!G) throw new Error('Grupo desconocido: ' + g + ' (usa ' + Object.keys(GROUPS).join(', ') + ' o all)');
  console.log('\n=== Snow FPS Fake, grupo ' + g + ' (' + G.mcs.join(', ') + ') ===');
  const v = process.env.SNOW_PREPARE_ONLY ? { yarn: 'x', loader: 'x', api: 'x' } : await resolve(G.target);
  console.log('Minecraft ' + G.target + ' | Yarn ' + v.yarn + ' | Loader ' + v.loader + ' | Fabric API ' + v.api);
  const work = path.join(ADDON, 'build-variants', g);
  fs.rmSync(work, { recursive: true, force: true });
  fs.mkdirSync(work, { recursive: true });
  fs.cpSync(path.join(ADDON, 'src'), path.join(work, 'src'), { recursive: true });
  if (G.entries) {
    fs.rmSync(path.join(work, 'src', 'main', 'java', 'cc', 'snow', 'fpsfake', 'mixin', 'DebugHudMixin.java'), { force: true });
    fs.cpSync(path.join(ADDON, 'variants', 'entries', 'src'), path.join(work, 'src'), { recursive: true });
  }
  if (G.java < 21) { const mx = path.join(work, 'src', 'main', 'resources', 'snow_fps_fake.mixins.json'); fs.writeFileSync(mx, fs.readFileSync(mx, 'utf8').replace('JAVA_21', 'JAVA_' + G.java)); }
  const modJson = path.join(work, 'src', 'main', 'resources', 'fabric.mod.json');
  const mj = JSON.parse(fs.readFileSync(modJson.replace('${version}', ''), 'utf8').replace('"${mcVersion}"', JSON.stringify(G.range)));
  mj.depends.minecraft = G.range; mj.depends.java = '>=' + G.java;
  if (G.java < 21) mj.depends.fabricloader = '>=0.14.0';
  fs.writeFileSync(modJson, JSON.stringify(mj, null, 2));
  fs.writeFileSync(path.join(work, 'gradle.properties'), 'org.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=1g -Dfile.encoding=UTF-8\norg.gradle.daemon.performance.disable-logging=true\n');
  fs.writeFileSync(path.join(work, 'settings.gradle'), "pluginManagement { repositories { maven { url = 'https://maven.fabricmc.net/' }; gradlePluginPortal() } }\nrootProject.name = 'snow-fps-fake-" + g + "'\n");
  fs.writeFileSync(path.join(work, 'build.gradle'), `plugins { id 'fabric-loom' version '${LOOM}' }
version = '3.0.0'
group = 'cc.snow'
base { archivesName = 'snow-fps-fake-${g}' }
repositories { mavenCentral(); maven { url = 'https://maven.fabricmc.net/' } }
dependencies {
    minecraft 'com.mojang:minecraft:${G.target}'
    mappings 'net.fabricmc:yarn:${v.yarn}:v2'
    modImplementation 'net.fabricmc:fabric-loader:${v.loader}'
    modImplementation 'net.fabricmc.fabric-api:fabric-api:${v.api}'
}
tasks.withType(JavaCompile).configureEach { options.release = ${G.java || 21} }\nprocessResources { inputs.property 'version', project.version; filesMatching('fabric.mod.json') { expand 'version': project.version } }
`);
  if (process.env.SNOW_PREPARE_ONLY) { console.log('Preparado sin compilar: ' + work); return; }
  const r = cp.spawnSync((await require('./gradle').ensureGradle()) + ' build --no-daemon --console=plain', { cwd: work, stdio: 'inherit', shell: true });
  if (r.status !== 0) throw new Error('Gradle fallo en el grupo ' + g + ' (copia el log completo para corregirlo)');
  const jar = fs.readdirSync(path.join(work, 'build', 'libs')).find(f => f.endsWith('.jar') && !/-(sources|dev)\.jar$/.test(f));
  if (!jar) throw new Error('No se genero el jar del grupo ' + g);
  fs.mkdirSync(OUT, { recursive: true });
  fs.copyFileSync(path.join(work, 'build', 'libs', jar), path.join(OUT, 'snow-fps-fake-' + g + '.jar'));
  console.log('OK -> assets/snowfps/snow-fps-fake-' + g + '.jar');
}

(async () => {
  const arg = process.argv[2] || 'all';
  const list = arg === 'all' ? Object.keys(GROUPS) : [arg];
  const ok = [], bad = [];
  for (const g of list) { try { await build(g); ok.push(g); } catch (e) { console.error('\nERROR en ' + g + ': ' + e.message); bad.push(g); } }
  console.log('\nListos: ' + (ok.join(', ') || 'ninguno') + (bad.length ? ' | Fallaron: ' + bad.join(', ') : ''));
  process.exit(bad.length ? 1 : 0);
})();
