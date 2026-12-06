import math
import os
import random

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LOGO = Image.open(os.path.join(ROOT, 'src', 'img', '496abdf7b4.png')).convert('RGBA')

BASE = (22, 92, 196)
DARK = (14, 58, 140)
NIGHT = (16, 44, 112)
WHITE = (244, 248, 255)


def house(w, h, roof):
    return [(0, roof), (w / 2, 0), (w, roof), (w, h), (0, h)]


def sparkle(d, cx, cy, r, col):
    k = r * .28
    d.polygon([(cx, cy - r), (cx + k, cy - k), (cx + r, cy), (cx + k, cy + k), (cx, cy + r), (cx - k, cy + k), (cx - r, cy), (cx - k, cy - k)], fill=col)


def bold_logo(px, color=WHITE, fat=5):
    big = LOGO.resize((768, 768), Image.LANCZOS).split()[3].point(lambda v: 255 if v > 40 else 0)
    big = big.filter(ImageFilter.MaxFilter(fat))
    out = Image.new('L', (big.width + 2, big.height + 2), 0)
    out.paste(big, (1, 1))
    ImageDraw.floodfill(out, (0, 0), 128)
    solid = out.point(lambda v: 0 if v == 128 else 255).crop((1, 1, big.width + 1, big.height + 1))
    im = Image.new('RGBA', solid.size, color + (0,))
    im.putalpha(solid)
    return im.resize((px, px), Image.LANCZOS)


def emblem(size, stars=True, inner=NIGHT, color=WHITE):
    """Emblema de `size` px de ancho: casita blanca abierta abajo, cielo con estrellas, la S de Snow y 3 líneas de base."""
    S = 4
    w = size * S
    h = int(w * 1.12)
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    fx0, fx1, top, roof, bot = w * .08, w * .92, 0, w * .3, h * .8
    lw = w * .075
    outer = [(fx0, roof), (w / 2, top), (fx1, roof), (fx1, bot), (fx0, bot)]
    d.polygon(outer, fill=color + (255,))
    k = lw / math.cos(math.atan2(roof - top, w / 2 - fx0))
    d.polygon([(fx0 + lw, roof + lw * .45), (w / 2, top + k), (fx1 - lw, roof + lw * .45), (fx1 - lw, bot), (fx0 + lw, bot)], fill=(inner + (255,)) if inner else (0, 0, 0, 0))
    if stars:
        rnd = random.Random(7)
        for sx, sy, r in [(.3, .36, .045), (.66, .33, .035), (.74, .5, .05), (.24, .56, .03), (.62, .63, .03), (.38, .27, .025), (.8, .66, .025)]:
            sparkle(d, sx * w, sy * h, r * w, color + (255,))
    lg = bold_logo(int(w * .66), color)
    im.alpha_composite(lg, (int(w * .17), int(h * .2)))
    ly = h * .8
    for i, (a, b) in enumerate([(0, 1), (.04, .96), (.1, .9)]):
        y = ly + i * w * .075
        d.rectangle([a * w, y, b * w, y + w * .042], fill=color + (255,))
    return im.resize((size, int(size * 1.12)), Image.LANCZOS)


def cape(logo=True):
    K = 8
    im = Image.new('RGBA', (64 * K, 32 * K), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    rnd = random.Random(3)

    def fill(x0, y0, x1, y1, col):
        X0, Y0, X1, Y1 = x0 * K, y0 * K, x1 * K - 1, y1 * K - 1
        d.rectangle([X0, Y0, X1, Y1], fill=col + (255,))
        for _ in range(int((x1 - x0) * (y1 - y0) * 3)):
            x = rnd.uniform(X0, X1)
            y = rnd.uniform(Y0, Y1)
            c = tuple(max(0, min(255, v + rnd.randint(-9, 9))) for v in col)
            d.rectangle([x, y, min(X1, x + K * rnd.uniform(.5, 1.5)), min(Y1, y + K * .5)], fill=c + (255,))

    fill(1, 1, 11, 17, BASE)
    fill(12, 1, 22, 17, DARK)
    fill(0, 1, 1, 17, DARK)
    fill(11, 1, 12, 17, DARK)
    fill(1, 0, 11, 1, DARK)
    fill(11, 0, 21, 1, DARK)
    if logo:
        im.alpha_composite(cape_logo(WHITE), LOGO_AT)
    return im


def galaxy(w, h, seed=1, grain=4, density=1):
    """Fondo galáctico: nebulosa índigo/granate, vetas doradas, puntos cian y azules y estrellas."""
    import numpy as np
    rng = np.random.default_rng(seed)

    def fbm(oct=6, base=4):
        out = np.zeros((h, w))
        amp, tot = 1.0, 0.0
        for o in range(oct):
            f = base * 2 ** o
            g = rng.random((f + 1, f + 1))
            img = Image.fromarray((g * 255).astype('uint8')).resize((w, h), Image.BICUBIC)
            out += np.asarray(img, dtype=float) / 255 * amp
            tot += amp
            amp *= .55
        return out / tot

    blue, red, dark = fbm(base=grain), fbm(base=max(2, grain - 1)), fbm(base=grain + 1)
    c = lambda *v: np.array(v, dtype=float).reshape(1, 1, 3)
    st = lambda x, a, b: np.clip((x - a) / (b - a), 0, 1)[..., None]
    col = c(30, 16, 62) * (1 - st(blue, .35, .65)) + c(28, 40, 96) * st(blue, .35, .65)
    col = col * (1 - .7 * st(dark, .45, .7)) + c(20, 8, 38) * .7 * st(dark, .45, .7)
    col = col * (1 - st(red, .5, .72)) + c(78, 16, 46) * st(red, .5, .72)
    col = col + c(120, 40, 10) * st(red, .68, .82) * .55
    img = Image.fromarray(np.clip(col, 0, 255).astype('uint8'), 'RGB').convert('RGBA')

    glow = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    rnd = random.Random(seed)
    s = w / 512
    for _ in range(int(14 * s * h / 512 * 2 * density)):
        cx, cy, r = rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(20, 70) * s
        a0 = rnd.uniform(0, 360)
        gd.arc([cx - r, cy - r * .6, cx + r, cy + r * .6], a0, a0 + rnd.uniform(25, 70), fill=(255, 150, 50, 200), width=max(1, int(2 * s)))
    for _ in range(int(150 * s * h / 512 * 2 * density)):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h)
        r = rnd.choice([.8, 1, 1, 1.3, 1.6, 2.2]) * s
        col_ = rnd.choice([(60, 210, 240)] * 5 + [(70, 130, 255)] * 3 + [(40, 170, 255)] * 2 + [(255, 160, 50), (220, 70, 200)])
        gd.ellipse([x - r, y - r, x + r, y + r], fill=col_ + (rnd.randint(150, 255),))
    halo = glow.filter(ImageFilter.GaussianBlur(3 * s))
    img = Image.alpha_composite(img, halo)
    img = Image.alpha_composite(img, glow)
    sd = ImageDraw.Draw(img)
    for _ in range(int(260 * s * h / 512 * 2 * density)):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h)
        v = rnd.randint(170, 255)
        sd.point((x, y), fill=(v, v, v, 255))
    return img


def fbm_np(w, h, rng, base=4, octaves=6):
    import numpy as np
    out = np.zeros((h, w))
    amp, tot = 1.0, 0.0
    for o in range(octaves):
        f = base * 2 ** o
        g = rng.random((f + 1, f + 1))
        img = Image.fromarray((g * 255).astype('uint8')).resize((w, h), Image.BICUBIC)
        out += np.asarray(img, dtype=float) / 255 * amp
        tot += amp
        amp *= .55
    return out / tot


def dots(img, seed, n, palette, sizes, glow=3):
    """Puntos con halo (estrellas de colores) sobre la imagen."""
    w, h = img.size
    s = w / 512
    layer = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(layer)
    rnd = random.Random(seed)
    for _ in range(n):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h)
        r = rnd.choice(sizes) * s
        gd.ellipse([x - r, y - r, x + r, y + r], fill=rnd.choice(palette) + (rnd.randint(170, 255),))
    img = Image.alpha_composite(img, layer.filter(ImageFilter.GaussianBlur(glow * s)))
    return Image.alpha_composite(img, layer)


def nebulosa(w, h, seed=11, grain=4, density=1):
    """Nebulosa violeta intensa con nubes magenta y nubes naranja-rojizas suaves."""
    import numpy as np
    rng = np.random.default_rng(seed)
    base, pink, warm, wx, wy = (fbm_np(w, h, rng, grain) for _ in range(5))
    yy, xx = np.mgrid[0:h, 0:w]
    k = .12 * w
    sx = np.clip(xx + (wx - .5) * k, 0, w - 1).astype(int)
    sy = np.clip(yy + (wy - .5) * k, 0, h - 1).astype(int)
    pink, warm = pink[sy, sx], warm[sy, sx]
    c = lambda *v: np.array(v, dtype=float).reshape(1, 1, 3)
    st = lambda x, lo, hi: np.clip((x - lo) / (hi - lo), 0, 1)[..., None]
    col = c(52, 26, 196) * (1 - st(base, .3, .7)) + c(100, 40, 236) * st(base, .3, .7)
    col = col * (1 - .85 * st(pink, .5, .72)) + c(190, 44, 200) * .85 * st(pink, .5, .72)
    col = col * (1 - .9 * st(warm, .56, .74)) + c(232, 70, 84) * .9 * st(warm, .56, .74)
    col = col + c(255, 150, 60) * st(warm, .7, .82) * .6
    img = Image.fromarray(np.clip(col, 0, 255).astype('uint8'), 'RGB').convert('RGBA')
    return dots(img, seed, int(260 * w * h / 512 / 512 * density), [(255, 255, 255)] * 5 + [(120, 220, 255), (255, 150, 220), (255, 200, 110)], [.5, .7, .9, 1.1, 1.5], 2)


def nieve(w, h, seed=13, grain=4, density=1):
    """Blanco nieve con sombras grises muy suaves."""
    import numpy as np
    rng = np.random.default_rng(seed)
    n = fbm_np(w, h, rng, grain)
    col = 246 - 20 * np.clip((n - .35) / .4, 0, 1)
    rgb = np.stack([col - 2, col - 1, col + 2], -1)
    return Image.fromarray(np.clip(rgb, 0, 255).astype('uint8'), 'RGB').convert('RGBA')


def cosmos(w, h, seed=17, grain=4, density=1):
    """Espacio casi negro con nebulosa morada tenue y muchas estrellas de colores."""
    import numpy as np
    rng = np.random.default_rng(seed)
    a, b = fbm_np(w, h, rng, grain), fbm_np(w, h, rng, grain + 1)
    c = lambda *v: np.array(v, dtype=float).reshape(1, 1, 3)
    st = lambda x, lo, hi: np.clip((x - lo) / (hi - lo), 0, 1)[..., None]
    col = c(10, 8, 26) + c(70, 26, 130) * st(a, .5, .8) * .9 + c(120, 70, 230) * st(a * b, .3, .5) * .5
    img = Image.fromarray(np.clip(col, 0, 255).astype('uint8'), 'RGB').convert('RGBA')
    pal = [(255, 255, 255)] * 5 + [(140, 220, 255), (255, 140, 230), (255, 230, 130), (180, 140, 255)]
    img = dots(img, seed, int(700 * w * h / 512 / 512 * density), pal, [.4, .5, .7, .9], 1.5)
    return dots(img, seed + 1, int(12 * w * h / 512 / 512), [(220, 190, 255), (255, 255, 255)], [2, 2.6], 6)


def emblem_glow(top, bottom, glow):
    """Logo con degradado vertical y halo (variante cosmos)."""
    em = cape_logo(WHITE)
    size = em.width
    a = em.split()[3]
    grad = Image.new('RGBA', em.size)
    gd = ImageDraw.Draw(grad)
    for y in range(em.height):
        t = y / max(1, em.height - 1)
        gd.line([(0, y), (em.width, y)], fill=tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,))
    grad.putalpha(a)
    halo = Image.new('RGBA', em.size, glow + (0,))
    halo.putalpha(a.filter(ImageFilter.GaussianBlur(size / 26)).point(lambda v: int(v * .85)))
    out = Image.new('RGBA', em.size, (0, 0, 0, 0))
    out.alpha_composite(halo)
    out.alpha_composite(grad)
    return out


def negro(w, h, seed=19, grain=4, density=1):
    """Negro liso: casi negro con una variación mínima para que no parezca un agujero."""
    import numpy as np
    rng = np.random.default_rng(seed)
    n = fbm_np(w, h, rng, grain)
    col = 17 + 6 * np.clip((n - .3) / .4, 0, 1)
    rgb = np.stack([col, col, col + 3], -1)
    return Image.fromarray(np.clip(rgb, 0, 255).astype('uint8'), 'RGB').convert('RGBA')


def aurora_cape(w, h):
    """Fondo de la capa Aurora a la escala de la capa: cielo de noche, cortina verde con rayos y banda violeta."""
    import numpy as np
    K = w / 64
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    u, v = xx / K * 8, (yy / K - 1) * 8
    rng = np.random.default_rng(23)
    jit = fbm_np(w, h, rng, 6)
    col = np.stack([6 + 4 * v / 128, 14 + 14 * v / 128, 34 + 18 * v / 128], -1)
    glow = np.zeros_like(col)
    for base, amp, ph, tint, k in [(36, 9, 1.0, (40, 235, 165), 1.0), (96, 6, 2.3, (125, 85, 255), .5)]:
        c = base + amp * np.sin(u * .075 + ph) + 3 * np.sin(u * .23 + ph * 2)
        d = v - c
        ribbon = np.exp(-(d / 2.6) ** 2)
        rays = (.12 + .88 * np.sin(u * .85 + jit * 9) ** 4) * np.exp(-np.maximum(d, 0) / 10) * (d > 0)
        top = np.exp(-np.maximum(-d, 0) / 5) * (d <= 0) * .5
        glow += (ribbon * 1.1 + rays * .85 + top) [..., None] * np.array(tint) * k
    img = Image.fromarray(np.clip(col + glow * .9, 0, 255).astype('uint8'), 'RGB').convert('RGBA')
    light = Image.fromarray(np.clip(glow * .6, 0, 255).astype('uint8'), 'RGB').filter(ImageFilter.GaussianBlur(2 * K / 8))
    img = Image.fromarray(np.clip(np.asarray(img.convert('RGB'), float) + np.asarray(light, float), 0, 255).astype('uint8')).convert('RGBA')
    d = ImageDraw.Draw(img)
    rnd = random.Random(29)
    for _ in range(int(w * h / 900)):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h * .35)
        b = rnd.randint(170, 255)
        d.point((x, y), fill=(b, b, b, 255))
    return img


def logo_shadow(em):
    """Sombra suave detrás del logo para que se lea sobre fondos claros."""
    a = em.split()[3].filter(ImageFilter.GaussianBlur(em.width / 22)).point(lambda x: int(min(255, x * 1.4)))
    sh = Image.new('RGBA', em.size, (4, 10, 22, 0))
    sh.putalpha(a.point(lambda x: int(x * .75)))
    out = Image.new('RGBA', em.size, (0, 0, 0, 0))
    out.alpha_composite(sh)
    out.alpha_composite(em)
    return out


_temas_mod = None


def tema_fondo(name):
    """Fondo de un tema hecho en tools/make-textures-temas.py."""
    def fn(w, h, grain=4, density=1):
        global _temas_mod
        if _temas_mod is None:
            import importlib.util
            spec = importlib.util.spec_from_file_location('temas_tex', os.path.join(ROOT, 'tools', 'make-textures-temas.py'))
            _temas_mod = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(_temas_mod)
        return getattr(_temas_mod, name)(w, h, grain=grain).convert('RGBA')
    return fn


THEMES = {
    'galaxia': (lambda w, h, grain=4, density=1: galaxy(w, h, seed=9 if w == h else 5, grain=grain, density=density), WHITE),
    'nebulosa': (nebulosa, (8, 6, 14)),
    'nieve': (nieve, (14, 14, 18)),
    'fuego': (tema_fondo('fuego'), WHITE),
    'aurora': (tema_fondo('aurora'), WHITE, {'cape': aurora_cape, 'shadow': True}),
    'oceano': (tema_fondo('oceano'), WHITE),
    'oro': (tema_fondo('oro'), WHITE),
    'negro': (negro, WHITE),
    'cosmos': (cosmos, lambda: emblem_glow((196, 150, 255), (96, 34, 196), (150, 70, 255))),
}


def cape_logo(color, fat=11):
    """La S de Snow gordita, sola, a la medida de la cara exterior de la capa (unidades de 8 px)."""
    return bold_logo(int(9.6 * 8), color, fat)


LOGO_AT = (int(1.2 * 8), int(3.4 * 8))


def theme_cape(tid, logo=True):
    fn, em_col, *rest = THEMES[tid]
    extra = rest[0] if rest else {}
    K = 8
    im = extra['cape'](64 * K, 32 * K) if 'cape' in extra else fn(64 * K, 32 * K, grain=14, density=3.5)
    cut = Image.new('RGBA', im.size, (0, 0, 0, 0))
    for x0, y0, x1, y1 in [(1, 1, 11, 17), (12, 1, 22, 17), (0, 1, 1, 17), (11, 1, 12, 17), (1, 0, 11, 1), (11, 0, 21, 1)]:
        cut.paste(im.crop((x0 * K, y0 * K, x1 * K, y1 * K)), (x0 * K, y0 * K))
    if not logo:
        return cut
    em = em_col() if callable(em_col) else cape_logo(em_col)
    if extra.get('shadow'):
        em = logo_shadow(em)
    cut.alpha_composite(em, LOGO_AT)
    return cut


def theme_texture(tid):
    """Textura 512x512 de alas y cinta; arriba a la izquierda 4x4 blanco para los adornos de color del mod."""
    img = THEMES[tid][0](512, 512).convert('RGB')
    if tid == 'nieve':
        d = ImageDraw.Draw(img)
        d.rectangle([0, 22, 511, 27], fill=(70, 210, 235))
        d.rectangle([0, 36, 511, 41], fill=(235, 70, 90))
    ImageDraw.Draw(img).rectangle([0, 0, 3, 3], fill=(255, 255, 255))
    return img


def mask(n):
    """Máscara n x n del emblema (1 = blanco) para dibujarlo con geometría en la cinta y en el juego."""
    em = bold_logo(n * 8, WHITE, 9)
    em = em.resize((n, int(round(n * 1.12))), Image.LANCZOS)
    rows = []
    for y in range(em.height):
        r = ''
        for x in range(n):
            px = em.getpixel((x, y))
            if px[3] < 110:
                r += '.'
            elif sum(px[:3]) > 520:
                r += 'W'
            else:
                r += 'N'
        rows.append(r)
    return rows


if __name__ == '__main__':
    out = os.path.join(ROOT, 'src', 'cosmetics', 'capes', 'snow_emblem.png')
    cape().save(out)
    print('capa:', out)
    os.makedirs(os.path.join(ROOT, 'src', 'cosmetics', 'textures'), exist_ok=True)
    for tid in THEMES:
        theme_cape(tid).save(os.path.join(ROOT, 'src', 'cosmetics', 'capes', tid + '_emblem.png'))
        theme_texture(tid).save(os.path.join(ROOT, 'src', 'cosmetics', 'textures', tid + '.png'))
        print('tema:', tid)
    for r in mask(18):
        print("'" + r + "',")
