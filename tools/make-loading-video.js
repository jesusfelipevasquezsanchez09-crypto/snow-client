const fs = require('fs');
const path = require('path');
const os = require('os');
const { execFileSync } = require('child_process');

const [video, wArg, qArg] = process.argv.slice(2);
if (!video || !fs.existsSync(video)) { console.error('Uso: node tools/make-loading-video.js <video.mp4> [ancho] [calidad]'); process.exit(1); }
const W = +(wArg || 640), Q = +(qArg || 5);
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'snow-loading-'));
const probe = execFileSync('ffprobe', ['-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=width,height,r_frame_rate', '-of', 'csv=p=0', video]).toString().trim().split(',');
const [num, den] = probe[2].split('/').map(Number);
const fps = Math.round(num / (den || 1));
const H = Math.round(W * (+probe[1]) / (+probe[0]) / 2) * 2;
execFileSync('ffmpeg', ['-v', 'error', '-i', video, '-vf', `scale=${W}:${H}:flags=lanczos`, '-q:v', String(Q), path.join(tmp, 'f%04d.jpg')]);
const frames = fs.readdirSync(tmp).filter(f => f.endsWith('.jpg')).sort().map(f => fs.readFileSync(path.join(tmp, f)));
const head = Buffer.alloc(4 + 16 + frames.length * 4);
head.write('SNLV', 0, 'ascii');
head.writeInt32BE(W, 4); head.writeInt32BE(H, 8); head.writeInt32BE(fps, 12); head.writeInt32BE(frames.length, 16);
frames.forEach((b, i) => head.writeInt32BE(b.length, 20 + i * 4));
const out = path.join(__dirname, '..', 'assets', 'loading', 'snow-loading.bin');
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, Buffer.concat([head, ...frames]));
fs.rmSync(tmp, { recursive: true, force: true });
console.log(`${frames.length} fotogramas ${W}x${H} a ${fps} fps -> ${path.relative(process.cwd(), out)} (${(fs.statSync(out).size / 1048576).toFixed(1)} MB)`);
