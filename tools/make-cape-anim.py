import importlib.util
import os
import shutil
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location('snow_set', os.path.join(ROOT, 'tools', 'make-snow-set.py'))
snow = importlib.util.module_from_spec(spec)
spec.loader.exec_module(snow)

K = 8
FACE = (1 * K, 1 * K, 11 * K, 17 * K)
CROP = (435, 0, 885, 720)


def frames(video, t0, t1, fps, tmp):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', str(t0), '-t', str(t1 - t0), '-i', video,
                    '-vf', 'fps=%d,crop=%d:%d:%d:%d' % (fps, CROP[2] - CROP[0], CROP[3] - CROP[1], CROP[0], CROP[1]),
                    os.path.join(tmp, 'f%03d.png')], check=True)
    return [Image.open(os.path.join(tmp, f)).convert('RGB') for f in sorted(os.listdir(tmp)) if f.endswith('.png')]


def key(img, mask):
    """El logo y su brillo como capa con transparencia: lo claro del video, solo cerca de la S."""
    a = np.asarray(img, float)
    lum = a @ np.array([.3, .59, .11])
    alpha = np.clip((lum - 95) / (235 - 95), 0, 1) ** 1.25 * mask
    rgb = np.clip(a + (255 - a) * .15, 0, 255)
    out = np.dstack([rgb, alpha * 255]).astype('uint8')
    return Image.fromarray(out, 'RGBA')


DARK = {'nebulosa': (8, 6, 14), 'nieve': (14, 14, 18)}
GRADIENT = {'cosmos': ((196, 150, 255), (96, 34, 196), (150, 70, 255))}


def small(im):
    """PNG de 256 colores: se ve igual y pesa unas 5 veces menos."""
    return im.quantize(256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.FLOYDSTEINBERG)


def colored(logo, still, color=None, grad=None):
    """Pinta la S del color del tema y le suma en blanco lo que brilla de más en este fotograma."""
    a = np.asarray(logo, float)[..., 3] / 255
    base_a = np.asarray(still, float)[..., 3] / 255
    h, w = a.shape
    if grad:
        top, bottom, _ = grad
        t = np.linspace(0, 1, h)[:, None, None]
        rgb = np.array(top, float) * (1 - t) + np.array(bottom, float) * t
        rgb = np.broadcast_to(rgb, (h, w, 3))
    else:
        rgb = np.broadcast_to(np.array(color, float), (h, w, 3))
    extra = np.clip((a - base_a) * 1.6, 0, 1)[..., None]
    out_rgb = rgb * (1 - extra) + 255 * extra
    out_a = np.clip(np.maximum(base_a, a * .9), 0, 1)
    return Image.fromarray(np.dstack([out_rgb, out_a * 255]).astype('uint8'), 'RGBA')


def main():
    video, which = sys.argv[1], sys.argv[2]
    t0 = float(sys.argv[3]) if len(sys.argv) > 3 else 2
    t1 = float(sys.argv[4]) if len(sys.argv) > 4 else 7
    fps = int(sys.argv[5]) if len(sys.argv) > 5 else 12
    tmp = tempfile.mkdtemp(prefix='snowcape')
    try:
        raw = frames(video, t0, t1, fps, tmp)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)
    fw, fh = FACE[2] - FACE[0], FACE[3] - FACE[1]
    raw = [f.resize((fw, fh), Image.LANCZOS) for f in raw]
    lum = np.min([np.asarray(f.convert('L'), float) for f in raw], axis=0)
    core = Image.fromarray(((lum > 170) * 255).astype('uint8')).filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(5))
    mask = np.asarray(core, float) / 255
    mask = np.clip(mask * 1.6, 0, 1)
    logos = [key(f, mask) for f in raw]
    n, fade = len(logos), max(1, fps // 2)
    loop = []
    for i in range(n - fade):
        im = logos[i]
        if i < fade:
            im = Image.blend(logos[n - fade + i], logos[i], (i + 1) / (fade + 1))
        loop.append(im)
    still = Image.fromarray(np.min([np.asarray(f) for f in loop], axis=0), 'RGBA')
    targets = list(snow.THEMES) + ['emblema'] if which == 'todas' else [which]
    for t in targets:
        write(t, loop, still, fps)


def write(theme, loop, still, fps):
    extra = snow.THEMES[theme][2] if theme in snow.THEMES and len(snow.THEMES[theme]) > 2 else {}
    base = snow.cape(logo=False) if theme == 'emblema' else snow.theme_cape(theme, logo=False)
    if theme in DARK or theme in GRADIENT:
        loop = [colored(l, still, DARK.get(theme), GRADIENT.get(theme)) for l in loop]
    if theme in GRADIENT:
        a = still.split()[3].filter(ImageFilter.GaussianBlur(4)).point(lambda v: int(v * .85))
        halo = Image.new('RGBA', still.size, GRADIENT[theme][2] + (0,))
        halo.putalpha(a)
        loop = [Image.alpha_composite(halo, l) for l in loop]
    if extra.get('shadow'):
        loop = [snow.logo_shadow(l) for l in loop]
    out_mod = os.path.join(ROOT, 'snow-cosmetics-addon', 'src', 'main', 'resources', 'assets', 'snow_cosmetics', 'textures', 'cape', 'anim_' + theme)
    shutil.rmtree(out_mod, ignore_errors=True)
    os.makedirs(out_mod)
    strip = Image.new('RGBA', (base.width, base.height * len(loop)), (0, 0, 0, 0))
    for i, lg in enumerate(loop):
        fr = base.copy()
        fr.alpha_composite(lg, (FACE[0], FACE[1]))
        small(fr.resize((base.width // 2, base.height // 2), Image.LANCZOS)).save(os.path.join(out_mod, '%02d.png' % i), optimize=True)
        strip.paste(fr, (0, i * base.height))
    small(strip).save(os.path.join(ROOT, 'src', 'cosmetics', 'capes', theme + '_anim.png'), optimize=True)
    spec = importlib.util.spec_from_file_location('faces', os.path.join(ROOT, 'tools', 'make-cape-faces.py'))
    faces = importlib.util.module_from_spec(spec); spec.loader.exec_module(faces)
    faces.face_strip(os.path.join(ROOT, 'src', 'cosmetics', 'capes', theme + '_anim.png'))
    print('%s: %d fotogramas a %d fps' % (theme, len(loop), fps))


if __name__ == '__main__':
    main()
