import numpy as np, subprocess, os, wave, tempfile
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SR = 44100
rng = np.random.default_rng(3)
def t(d): return np.arange(int(SR * d)) / SR
def tone(f, d, decay, amp=1.0, delay=0.0, total=None):
    n = int(SR * (total if total else d + delay)); out = np.zeros(n)
    x = t(d); s = np.sin(2*np.pi*f*x) + 0.35*np.sin(2*np.pi*f*2.76*x) * np.exp(-x*decay*1.8) + 0.15*np.sin(2*np.pi*f*5.4*x) * np.exp(-x*decay*3)
    env = np.exp(-x*decay) * np.minimum(1, x/0.002)
    seg = s*env*amp; i = int(SR*delay); out[i:i+len(seg)] += seg[:n-i]; return out
def mix(*a):
    n = max(len(x) for x in a); o = np.zeros(n)
    for x in a: o[:len(x)] += x
    return o
def echo(x, taps=((0.11,.35),(0.23,.2),(0.37,.1))):
    o = np.concatenate([x, np.zeros(int(SR*(max(d for d, _ in taps) + 0.05)))])
    for d, g in taps:
        i = int(SR*d); o[i:i+len(x)] += x*g
    return o
def save(name, x, vol, folders):
    x = x / (np.max(np.abs(x)) + 1e-9) * vol
    x = np.concatenate([x, np.zeros(200)])
    x[-400:] *= np.linspace(1, 0, 400)
    pcm = (x*32767).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f: tmp = f.name
    with wave.open(tmp, 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    for fo in folders:
        os.makedirs(fo, exist_ok=True)
        subprocess.run(['ffmpeg','-y','-loglevel','error','-i',tmp,'-c:a','libvorbis','-q:a','4',f'{fo}/{name}.ogg'], check=True)
    os.unlink(tmp)
PACK = ROOT + '/assets/menupack/sounds'
MOD = ROOT + '/snow-menu-anim-addon/src/main/resources/assets/snow_menu_anim/sounds'
click_noise = rng.standard_normal(int(SR*0.012)) * np.exp(-t(0.012)*350) * 0.25
click = mix(tone(2349, .16, 38, 1.0), tone(3520, .12, 55, .55), np.concatenate([click_noise, np.zeros(10)]))
save('click', click, 0.85, [PACK])
save('hover', mix(tone(4186, .05, 90, 1.0), tone(6272, .04, 120, .3)), 0.35, [MOD])
save('toast_in', echo(mix(tone(1568,.5,7,.8), tone(1976,.5,7,.8,.09), tone(2637,.7,6,1.0,.18))), 0.8, [PACK])
save('toast_out', echo(mix(tone(2349,.4,8,.8), tone(1568,.6,7,.9,.1))), 0.7, [PACK])
notes = [(1047,0),(1319,.12),(1568,.24),(2093,.36),(2637,.50)]
save('welcome', echo(mix(*[tone(f,1.1,3.2,.7,d) for f,d in notes], tone(523,1.4,2.5,.35)), taps=((0.18,.4),(0.37,.25),(0.6,.12))), 0.7, [MOD])
print('ok')
