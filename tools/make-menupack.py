from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops
import numpy as np, random, math, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = ROOT + '/assets/menupack'
FN = ROOT + '/tools/fonts/'
for d in ('title/background', 'sprites/widget', 'sprites/tab', 'sprites/scroll'):
    os.makedirs(f'{OUT}/{d}', exist_ok=True)
random.seed(7)
rng = np.random.default_rng(7)

WHITE = (240, 250, 255)
ICE = (143, 211, 245)
ICE2 = (90, 167, 232)
DEEP = (5, 12, 26)

def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))

S = 512
WD = S * 4
HZ = 0.63
TOP = (4, 9, 22)
GROUND_END = (20, 44, 72)

xs = np.arange(WD)
def periodic(freqs, seed):
    r = np.random.default_rng(seed)
    out = np.zeros(WD)
    for f, a in freqs:
        out += a * np.sin(2 * math.pi * f * xs / WD + r.uniform(0, 6.28))
    return out

yy = np.linspace(0, 1, S)[:, None]
sky = np.zeros((S, WD, 3))
stops = [(0.0, TOP), (0.35, (8, 22, 46)), (0.55, (20, 62, 98)), (HZ, (46, 112, 148)), (1.0, (46, 112, 148))]
for ch in range(3):
    col = np.interp(yy[:, 0], [s[0] for s in stops], [s[1][ch] for s in stops])
    sky[:, :, ch] = col[:, None]

au = np.zeros((S, WD, 3))
for k, (cy, amp, hue, seed) in enumerate([(0.26, 0.06, (110, 245, 215), 1), (0.34, 0.05, (120, 190, 255), 2), (0.20, 0.04, (170, 150, 255), 3), (0.30, 0.07, (90, 255, 190), 4)]):
    yc = cy + periodic([(1, amp), (2, amp * .6), (5, amp * .25)], seed)
    ray = 0.55 + 0.45 * np.sin(2 * math.pi * 61 * xs / WD + periodic([(3, 1)], seed + 9) * 3) * np.sin(2 * math.pi * 23 * xs / WD)
    inten = np.clip(0.5 + 0.5 * periodic([(2, 0.6), (3, 0.5), (7, 0.25)], seed + 20), 0, 1) ** 1.3
    d = (yy - yc[None, :])
    prof = np.where(d < 0, np.exp(-(d / 0.035) ** 2), np.exp(-(d / 0.12) ** 2))
    a = prof * ray[None, :] * inten[None, :] * 0.55
    for ch in range(3):
        au[:, :, ch] += a * hue[ch]
sky = np.clip(sky + au * 0.85, 0, 255)

img = Image.fromarray(sky.astype('uint8'), 'RGB')

glow = Image.new('RGB', (WD, S), (0, 0, 0))
gd = ImageDraw.Draw(glow)
mx, my = 760, int(S * 0.2)
for r in range(190, 0, -3):
    v = int(82 * (1 - r / 190) ** 2.4)
    gd.ellipse((mx - r, my - r, mx + r, my + r), fill=(int(v * 0.7), int(v * 0.9), v))
img = ImageChops.add(img, glow)
ImageDraw.Draw(img).ellipse((mx - 17, my - 17, mx + 17, my + 17), fill=(236, 246, 255))
ImageDraw.Draw(img).ellipse((mx - 6, my - 11, mx + 3, my - 3), fill=(205, 225, 245))

d = ImageDraw.Draw(img, 'RGBA')
def wrapdraw(fn, x, *a):
    fn(x, *a)
    fn(x - WD, *a)
    fn(x + WD, *a)
for _ in range(330):
    x = random.randrange(WD); y = random.randrange(0, int(S * 0.52))
    b = random.randrange(70, 220)
    wrapdraw(lambda xx, yy_, bb: d.point((xx, yy_), fill=(225, 240, 255, bb)), x, y, b)
for _ in range(16):
    x = random.randrange(WD); y = random.randrange(8, int(S * 0.42)); L = random.choice([4, 5, 6, 8])
    def star(xx, yy_, L):
        d.line((xx - L, yy_, xx + L, yy_), fill=(235, 247, 255, 200))
        d.line((xx, yy_ - L, xx, yy_ + L), fill=(235, 247, 255, 200))
        d.point((xx, yy_), fill=(255, 255, 255, 255))
        for o in (1, 2):
            d.point((xx - o, yy_ - o), fill=(200, 230, 255, 70)); d.point((xx + o, yy_ - o), fill=(200, 230, 255, 70))
            d.point((xx - o, yy_ + o), fill=(200, 230, 255, 70)); d.point((xx + o, yy_ + o), fill=(200, 230, 255, 70))
    wrapdraw(star, x, y, L)

def ridge(base, freqs, seed):
    return (base + periodic(freqs, seed)) * S
def mist(layer, y_base, strength, seed, col=(120, 178, 214)):
    arr = np.array(layer).astype(float)
    n = np.clip(0.55 + periodic([(3, .35), (7, .25), (13, .15)], seed), 0.1, 1.0)
    for x in range(WD):
        for y in range(int(y_base) - 40, int(y_base) + 60):
            if 0 <= y < S:
                k = math.exp(-((y - y_base - 8) / 22.0) ** 2) * strength * n[x]
                arr[y, x] = arr[y, x] * (1 - k) + np.array(col) * k
    return Image.fromarray(arr.astype('uint8'), 'RGB')
def mountains(layer, base, freqs, seed, top_col, bot_col, rim):
    h = ridge(base, freqs, seed)
    arr = np.array(layer).astype(float)
    for x in range(WD):
        y0 = int(h[x])
        for y in range(max(0, y0), S):
            t = min(1.0, (y - y0) / 110.0)
            c = lerp(top_col, bot_col, t)
            arr[y, x] = c
        if 0 <= y0 < S:
            for k in range(3):
                if y0 + k < S:
                    a = (1 - k / 3) * rim
                    arr[y0 + k, x] = lerp(arr[y0 + k, x], (190, 225, 250), a)
    return Image.fromarray(arr.astype('uint8'), 'RGB')
img = mountains(img, 0.47, [(3, .045), (7, .028), (13, .014), (29, .006)], 11, (52, 92, 128), (24, 56, 90), .55)
img = mist(img, 0.50 * S, 0.30, 31)
img = mountains(img, 0.555, [(2, .035), (5, .022), (11, .012), (23, .006)], 23, (26, 58, 92), (12, 30, 54), .35)

img = mist(img, 0.60 * S, 0.34, 47, (96, 150, 190))
arr = np.array(img).astype(float)
dune = (HZ + periodic([(2, .006), (6, .004), (15, .002)], 5)) * S
for x in range(WD):
    y0 = int(dune[x])
    for y in range(y0, S):
        t = (y - y0) / (S - y0)
        arr[y, x] = lerp((74, 130, 168), GROUND_END, min(1, t * 1.4))
    arr[y0, x] = lerp(arr[y0, x], (200, 232, 252), .55)
img = Image.fromarray(arr.astype('uint8'), 'RGB')

d = ImageDraw.Draw(img, 'RGBA')
def pine(x, base_y, h, dark, snow):
    w = h * 0.34
    tiers = 4
    for t in range(tiers):
        top_y = base_y - h + t * h * 0.22
        bot_y = base_y - h * 0.18 - (tiers - 1 - t) * h * 0.15 + h * 0.15
        ww = w * (0.45 + 0.55 * (t + 1) / tiers)
        pts = [(x, top_y), (x + ww, bot_y), (x - ww, bot_y)]
        for off in (0, -WD, WD):
            d.polygon([(px + off, py) for px, py in pts], fill=dark + (255,))
            d.polygon([(x + off, top_y), (x + off + ww * .55, top_y + (bot_y - top_y) * .55), (x + off + ww * .1, top_y + (bot_y - top_y) * .5)], fill=snow + (95,))
    for off in (0, -WD, WD):
        d.rectangle((x + off - 1, base_y - h * 0.2, x + off + 1, base_y), fill=dark + (255,))
for row, (n, hmin, hmax, dark, yoff) in enumerate([(88, 24, 46, (10, 26, 46), 0.0), (46, 46, 84, (5, 14, 28), 0.075)]):
    for i in range(n):
        x = (i + random.random() * .8) * WD / n
        h = random.uniform(hmin, hmax)
        yb = dune[int(x) % WD] + 5 + yoff * S + random.uniform(-3, 6)
        pine(x, yb, h, dark, (170, 210, 235))

def cabin(cx_, gy):
    d = ImageDraw.Draw(img, 'RGBA')
    wdt, hgt = 44, 22
    x0, y0 = cx_ - wdt // 2, gy - hgt
    d.rectangle((x0, y0, x0 + wdt, gy), fill=(14, 22, 38, 255))
    d.polygon([(x0 - 6, y0 + 1), (cx_, y0 - 20), (x0 + wdt + 6, y0 + 1)], fill=(10, 16, 30, 255))
    d.polygon([(x0 - 6, y0 + 1), (cx_, y0 - 20), (cx_ + 4, y0 - 17), (x0 - 1, y0 + 1)], fill=(200, 226, 245, 255))
    d.polygon([(cx_ - 2, y0 - 18), (x0 + wdt + 6, y0 + 1), (x0 + wdt + 1, y0 + 1), (cx_ + 3, y0 - 14)], fill=(150, 190, 220, 255))
    d.rectangle((x0 + wdt - 10, y0 - 22, x0 + wdt - 5, y0 - 8), fill=(12, 18, 32, 255))
    d.rectangle((x0 + wdt - 11, y0 - 24, x0 + wdt - 4, y0 - 22), fill=(200, 226, 245, 255))
    d.rectangle((x0 + 7, y0 + 6, x0 + 15, y0 + 14), fill=(255, 190, 100, 255)); d.line((x0 + 11, y0 + 6, x0 + 11, y0 + 14), fill=(120, 70, 30, 255))
    d.rectangle((x0 + 28, y0 + 6, x0 + 36, y0 + 14), fill=(255, 205, 120, 255)); d.line((x0 + 32, y0 + 6, x0 + 32, y0 + 14), fill=(120, 70, 30, 255))
    d.rectangle((x0 + 19, y0 + 8, x0 + 24, gy), fill=(70, 44, 26, 255))
    glow_ = Image.new('RGB', (WD, S), (0, 0, 0)); gd_ = ImageDraw.Draw(glow_)
    for (gx_, gy_) in ((x0 + 11, y0 + 10), (x0 + 32, y0 + 10)):
        for r in range(34, 0, -2):
            v = int(120 * (1 - r / 34) ** 2); gd_.ellipse((gx_ - r, gy_ - r, gx_ + r, gy_ + r), fill=(v, int(v * .62), int(v * .25)))
    for r in range(70, 0, -3):
        v = int(46 * (1 - r / 70) ** 2); gd_.ellipse((cx_ - r * 1.6, gy + 2 - r * .35, cx_ + r * 1.6, gy + 2 + r * .35), fill=(v, int(v * .66), int(v * .3)))
    return glow_, (cx_, y0 - 24)
cab_glow, (smx, smy) = cabin(1500, int(dune[1500]) + 6)
img = ImageChops.add(img, cab_glow)
d = ImageDraw.Draw(img, 'RGBA')
for i in range(7):
    rr = 3 + i * 1.6; yy_ = smy - i * 7
    d.ellipse((smx + 20 + i * 2.2 - rr, yy_ - rr, smx + 20 + i * 2.2 + rr, yy_ + rr), fill=(190, 210, 228, int(70 * (1 - i / 7))))
arr = np.array(img).astype(float)
for _ in range(900):
    x = random.randrange(WD); y = random.randrange(int(HZ * S) + 14, S - 4)
    k = random.random() ** 3 * (0.4 + 0.6 * (y - HZ * S) / (S * (1 - HZ)))
    arr[y, x] = np.minimum(255, arr[y, x] + np.array([190, 225, 255]) * k * 0.9)
img = Image.fromarray(arr.astype('uint8'), 'RGB')

d = ImageDraw.Draw(img, 'RGBA')
for _ in range(220):
    x = random.randrange(WD); y = random.randrange(S)
    r = random.choice([0, 0, 1])
    wrapdraw(lambda xx, yy_, rr: d.ellipse((xx - rr, yy_ - rr, xx + rr, yy_ + rr), fill=(235, 246, 255, random.randrange(40, 130))), x, y, r)

arr = np.array(img).astype(float) * 0.92
img = Image.fromarray(np.clip(arr, 0, 255).astype('uint8'), 'RGB')
for i in range(4):
    img.crop((i * S, 0, (i + 1) * S, S)).save(f'{OUT}/title/background/panorama_{i}.png')
top_col = tuple(int(v) for v in np.array(img)[0, :, :].mean(0))
bot_col = tuple(int(v) for v in np.array(img)[S - 1, :, :].mean(0))
t = Image.new('RGB', (S, S), top_col); td = ImageDraw.Draw(t, 'RGBA')
for _ in range(120):
    td.point((random.randrange(S), random.randrange(S)), fill=(225, 240, 255, random.randrange(70, 220)))
t.save(f'{OUT}/title/background/panorama_4.png')
Image.new('RGB', (S, S), bot_col).save(f'{OUT}/title/background/panorama_5.png')
print('panorama', top_col, bot_col)

ov = Image.new('RGBA', (16, 128))
op = ov.load()
for y in range(128):
    t_ = y / 127
    if t_ < .45:
        a = int(120 * (1 - t_ / .45) ** 1.6); c = (2, 8, 20)
    elif t_ > .6:
        a = int(70 * ((t_ - .6) / .4) ** 1.8); c = (60, 140, 200)
    else:
        a = 0; c = (0, 0, 0)
    for x in range(16): op[x, y] = c + (a,)
ov.save(f'{OUT}/title/background/panorama_overlay.png')

def facet_tile(base, line, alpha, sparkle, opaque=True, seed=0):
    r = random.Random(seed)
    im = Image.new('RGBA', (16, 16)); p = im.load()
    for y in range(16):
        for x in range(16):
            v = r.randint(-2, 2)
            c = tuple(max(0, min(255, b + v)) for b in base)
            on = ((x + y) % 16 == 0) or ((x - y) % 16 == 0)
            if on:
                c = tuple(min(255, int(c[i] + (line[i] - c[i]) * 0.22)) for i in range(3))
            p[x, y] = c + (alpha,)
    for (x, y) in sparkle:
        p[x, y] = (200, 232, 255, min(255, alpha + 20))
    return im
facet_tile((9, 22, 40), (60, 120, 170), 255, [], seed=1).save(f'{OUT}/options_background.png')
facet_tile((9, 22, 40), (60, 120, 170), 255, [], seed=2).save(f'{OUT}/menu_background.png')
facet_tile((6, 16, 30), (70, 140, 200), 228, [], seed=3).save(f'{OUT}/menu_list_background.png')
facet_tile((6, 16, 30), (70, 140, 200), 180, [], seed=4).save(f'{OUT}/inworld_menu_list_background.png')

def separator(top_first):
    im = Image.new('RGBA', (32, 2)); p = im.load()
    for x in range(32):
        k = max(0.0, 1 - abs(x - 15.5) / 10.0)
        hi = lerp(ICE2, WHITE, k)
        lo = lerp((14, 36, 62), ICE, k * .55)
        a, b = (hi, lo) if top_first else (lo, hi)
        p[x, 0] = tuple(int(v) for v in a) + (255,)
        p[x, 1] = tuple(int(v) for v in b) + (255,)
    return im
separator(True).save(f'{OUT}/header_separator.png')
separator(False).save(f'{OUT}/footer_separator.png')

def cut_poly(W, H, C):
    return [(C, 0), (W - 1, 0), (W - 1, H - 1 - C), (W - 1 - C, H - 1), (0, H - 1), (0, C)]
def panel(W, H, top, bot, border, C=3, inner=None, glow=None):
    poly = cut_poly(W, H, C)
    mask = Image.new('L', (W, H), 0); ImageDraw.Draw(mask).polygon(poly, fill=255)
    fill = Image.new('RGBA', (W, H)); fp = fill.load()
    for y in range(H):
        t = y / max(1, H - 1); c = tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3)) + (255,)
        for x in range(W): fp[x, y] = c
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); im.paste(fill, (0, 0), mask)
    dr = ImageDraw.Draw(im)
    if inner:
        dr.line([(C + 1, 1), (W - 2, 1)], fill=inner + (255,))
        dim = tuple(int(v * .55 + b * .45) for v, b in zip(inner, top))
        dr.line([(1, C + 1), (1, H - 3)], fill=dim + (255,))
        dark = tuple(int(v * .55) for v in bot)
        dr.line([(2, H - 2), (W - 2 - C, H - 2)], fill=dark + (255,))
    dr.line(poly + [poly[0]], fill=border + (255,), width=1)
    if glow:
        dr.point((C - 1, 1), fill=glow + (255,)); dr.point((W - 2 - C, H - 2), fill=glow + (255,))
    return im
panel(200, 20, (24, 58, 94), (10, 28, 50), ICE, inner=(70, 120, 165)).save(f'{OUT}/sprites/widget/button.png')
panel(200, 20, (84, 160, 214), (44, 104, 160), WHITE, inner=(170, 220, 250), glow=WHITE).save(f'{OUT}/sprites/widget/button_highlighted.png')
panel(200, 20, (12, 26, 44), (8, 18, 32), (48, 78, 110)).save(f'{OUT}/sprites/widget/button_disabled.png')
def field(border, bg=(4, 11, 22)):
    im = Image.new('RGBA', (200, 20), bg + (255,)); d_ = ImageDraw.Draw(im)
    d_.rectangle((0, 0, 199, 19), outline=border + (255,))
    d_.line([(1, 1), (198, 1)], fill=(0, 0, 0, 120))
    return im
field((70, 120, 165)).save(f'{OUT}/sprites/widget/text_field.png')
field(WHITE, (6, 16, 32)).save(f'{OUT}/sprites/widget/text_field_highlighted.png')
panel(200, 20, (6, 16, 30), (4, 11, 22), (70, 120, 165)).save(f'{OUT}/sprites/widget/slider.png')
panel(200, 20, (10, 24, 44), (6, 16, 30), ICE).save(f'{OUT}/sprites/widget/slider_highlighted.png')
panel(8, 20, (130, 200, 240), (60, 130, 190), WHITE, C=2, inner=WHITE).save(f'{OUT}/sprites/widget/slider_handle.png')
panel(8, 20, (230, 246, 255), (130, 200, 240), WHITE, C=2, inner=WHITE).save(f'{OUT}/sprites/widget/slider_handle_highlighted.png')
sb = Image.new('RGBA', (6, 32), (4, 10, 20, 150)); ImageDraw.Draw(sb).rectangle((0, 0, 5, 31), outline=(60, 110, 150, 200))
sb.save(f'{OUT}/sprites/widget/scroller_background.png')
sc = Image.new('RGBA', (6, 32), ICE + (255,)); sd = ImageDraw.Draw(sc)
for y in range(32): sd.line([(0, y), (5, y)], fill=tuple(int(v) for v in lerp((190, 232, 252), ICE2, y / 31)) + (255,))
sd.rectangle((0, 0, 5, 31), outline=WHITE + (255,)); sd.point((0, 0), fill=(0, 0, 0, 0)); sd.point((5, 31), fill=(0, 0, 0, 0))
sc.save(f'{OUT}/sprites/widget/scroller.png')
def tab(sel, hi):
    base = (30, 76, 120) if sel else (10, 24, 42)
    im = Image.new('RGBA', (130, 24), base + (255,)); d_ = ImageDraw.Draw(im)
    col = WHITE if hi else (ICE if sel else (60, 105, 145))
    d_.line([(0, 0), (129, 0)], fill=col + (255,)); d_.line([(0, 0), (0, 23)], fill=col + (255,)); d_.line([(129, 0), (129, 23)], fill=col + (255,))
    if sel: d_.line([(1, 1), (128, 1)], fill=(110, 170, 215, 255))
    return im
tab(True, False).save(f'{OUT}/sprites/tab/tab_selected.png')
tab(True, True).save(f'{OUT}/sprites/tab/tab_selected_highlighted.png')
tab(False, False).save(f'{OUT}/sprites/tab/tab_unselected.png')
tab(False, True).save(f'{OUT}/sprites/tab/tab_unselected_highlighted.png')

src = Image.open(ROOT + '/tools/logo-snow.png').convert('RGBA')
arr = np.array(src).astype(float)
if arr[..., 3].min() > 250:
    m = arr[..., :3].max(axis=2); al = np.clip(m * 4, 0, 255)
    arr = np.dstack([np.clip(arr[..., :3] / np.maximum(al / 255, 1e-3)[..., None], 0, 255), al])
src = Image.fromarray(arr.astype('uint8'), 'RGBA')
src = src.crop(src.split()[3].point(lambda v: 255 if v > 20 else 0).getbbox())

def tint_vertical(im, top, bot):
    a = np.array(im).astype(float)
    h = a.shape[0]
    for y in range(h):
        c = lerp(top, bot, y / max(1, h - 1))
        a[y, :, 0], a[y, :, 1], a[y, :, 2] = c
    return Image.fromarray(a.astype('uint8'), 'RGBA')
def with_alpha(color_im, alpha_src):
    out = color_im.copy(); out.putalpha(alpha_src.split()[3]); return out

K = 4
W, H = 256 * K, 64 * K
band = 44 * K
sc_ = band / src.height
em = src.resize((max(1, int(src.width * sc_)), band), Image.LANCZOS)
em_col = with_alpha(tint_vertical(em, (255, 255, 255), (130, 205, 245)), em)
f_big = ImageFont.truetype(FN + 'rajdhani-latin-700-normal.woff', 30 * K)
f_small = ImageFont.truetype(FN + 'rajdhani-latin-700-normal.woff', 11 * K)
def spaced(draw, xy, text, font, fill, spacing):
    x, y = xy
    for ch in text:
        draw.text((x, y), ch, font=font, fill=fill)
        x += draw.textlength(ch, font=font) + spacing
    return x
tmp = ImageDraw.Draw(Image.new('RGBA', (10, 10)))
def text_w(text, font, spacing):
    return sum(tmp.textlength(c, font=font) + spacing for c in text) - spacing
w_snow = text_w('SNOW', f_big, 3 * K)
w_cli = text_w('C L I E N T', f_small, 2 * K)
gap = 7 * K
group_w = em.width + gap + max(w_snow, w_cli)
gx = int((W - group_w) // 2)
logo = Image.new('RGBA', (W, H), (0, 0, 0, 0))
halo = Image.new('RGBA', (W, H), (0, 0, 0, 0)); hd = ImageDraw.Draw(halo)
hd.ellipse((gx - 10 * K, 2 * K, int(gx + group_w + 10 * K), band - 2 * K), fill=ICE + (46,))
logo.alpha_composite(halo.filter(ImageFilter.GaussianBlur(9 * K)))
logo.alpha_composite(em_col, (gx, 0))
tx = int(gx + em.width + gap)
txt = Image.new('RGBA', (W, H), (0, 0, 0, 0)); td_ = ImageDraw.Draw(txt)
spaced(td_, (tx, -4 * K), 'SNOW', f_big, (255, 255, 255, 255), 3 * K)
bbox = txt.getbbox()
grad = tint_vertical(Image.new('RGBA', (W, H)), (255, 255, 255), (125, 200, 245))
ga = np.array(grad);
for y in range(H):
    t = min(1, max(0, (y - bbox[1]) / max(1, bbox[3] - bbox[1])))
    c = lerp((255, 255, 255), (120, 198, 244), t); ga[y, :, 0], ga[y, :, 1], ga[y, :, 2] = c
snow_txt = with_alpha(Image.fromarray(ga.astype('uint8'), 'RGBA'), txt)
sh = Image.new('RGBA', (W, H), (0, 0, 0, 0)); sh.paste((0, 20, 50, 190), (0, 0), txt.split()[3].filter(ImageFilter.GaussianBlur(2 * K)))
logo.alpha_composite(sh, (K, K)); logo.alpha_composite(snow_txt)
ty = int(bbox[3] + 3 * K)
cd = ImageDraw.Draw(logo)
spaced(cd, (tx + 1 * K, ty), 'C L I E N T', f_small, ICE + (255,), 2 * K)
logo.save(f'{OUT}/title/minecraft.png')
Image.new('RGBA', (128, 14), (0, 0, 0, 0)).save(f'{OUT}/title/edition.png')
lg = logo.resize((256, 44 * 1), Image.LANCZOS) if False else logo.crop((0, 0, W, band)).resize((256 * K, 44 * K), Image.LANCZOS)
lg = lg.crop((1 * K, 0, 255 * K, 44 * K))
leg = Image.new('RGBA', (256 * K, 256 * K), (0, 0, 0, 0))
leg.alpha_composite(lg.crop((0, 0, 155 * K, 44 * K)), (0, 0))
leg.alpha_composite(lg.crop((155 * K, 0, 254 * K, 44 * K)), (0, 45 * K))
leg.save(f'{OUT}/title/minecraft_legacy.png')
print('logo', logo.size, 'grupo', group_w / K, 'px de 256')

pk = Image.new('RGBA', (128, 128), (6, 16, 32, 255))
pd = ImageDraw.Draw(pk)
for y in range(128):
    c = lerp((8, 22, 44), (24, 70, 112), y / 127); pd.line([(0, y), (127, y)], fill=tuple(int(v) for v in c) + (255,))
e2 = src.resize((int(src.width * 104 / src.height), 104), Image.LANCZOS)
pk.alpha_composite(with_alpha(tint_vertical(e2, (255, 255, 255), (130, 205, 245)), e2), ((128 - e2.width) // 2, 12))
pk.save(f'{OUT}/pack.png')

e3 = src.resize((int(src.width * 120 / src.height), 120), Image.LANCZOS)
emb = Image.new('RGBA', (128, 128), (0, 0, 0, 0))
emb.alpha_composite(with_alpha(tint_vertical(e3, (255, 255, 255), (150, 215, 248)), e3), ((128 - e3.width) // 2, 4))
tex_dir = ROOT + '/snow-menu-anim-addon/src/main/resources/assets/snow_menu_anim/textures/gui'
os.makedirs(tex_dir, exist_ok=True)
emb.save(tex_dir + '/emblem.png')
print('ok')
