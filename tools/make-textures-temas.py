"""Texturas originales y deterministas. Ejecutar: python tools/make-textures-temas.py.

Solo requiere numpy y Pillow. La plantilla y el emblema se importan del
generador Snow existente; no se ejecuta su bloque principal.
"""
import importlib.util
from pathlib import Path
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[1]
sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location("snow_set", ROOT / "tools/make-snow-set.py")
snow = importlib.util.module_from_spec(spec)
spec.loader.exec_module(snow)
emblem = snow.emblem

PALETTES = {
    "fuego": [(48, 12, 22), (112, 24, 28), (241, 77, 12), (255, 187, 45)],
    "aurora": [(12, 23, 48), (22, 68, 91), (30, 196, 137), (92, 58, 155)],
    "oceano": [(9, 31, 67), (12, 88, 125), (23, 159, 173), (100, 213, 215)],
    "oro": [(65, 37, 13), (135, 84, 22), (202, 150, 47), (239, 196, 92)],
}


def fbm(w, h, rng, grain=4, octaves=5):
    result = np.zeros((h, w), dtype=float)
    total = 0
    for octave in range(octaves):
        frequency = grain * 2 ** octave
        grid = rng.integers(0, 256, (max(2, round(frequency * h / w)), frequency), dtype=np.uint8)
        noise = Image.fromarray(grid).resize((w, h), Image.Resampling.BICUBIC)
        weight = .52 ** octave
        result += np.asarray(noise) / 255 * weight
        total += weight
    return result / total


def mix(a, b, amount):
    t = np.clip(amount, 0, 1)[..., None]
    return np.asarray(a) * (1 - t) + np.asarray(b) * t


def field(w, h, seed, grain):
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[:h, :w] / w
    return rng, x, y, fbm(w, h, rng, grain)


def finish(col, glow, rng, grain, kind):
    h, w = col.shape[:2]
    base = Image.fromarray(np.uint8(np.clip(col, 0, 255)), "RGB")
    light = Image.fromarray(np.uint8(np.clip(glow, 0, 255)), "RGB")
    halo = np.asarray(light.filter(ImageFilter.GaussianBlur(max(.7, w / grain / 25))), dtype=float)
    result = Image.fromarray(np.uint8(np.clip(np.asarray(base, dtype=float) + halo * .65 + glow, 0, 255)))
    draw = ImageDraw.Draw(result)
    scale = w / 512 * 4 / grain
    count = int(w * h / 512 ** 2 * (grain / 4) ** 2 * 42)
    for _ in range(count):
        px, py = rng.uniform(0, w), rng.uniform(0, h)
        r = max(.55, rng.uniform(1, 2.7) * scale)
        if kind == "oceano":
            r *= 2.3
            draw.ellipse((px-r, py-r, px+r, py+r), outline=(82, 186, 201), width=max(1, round(scale)))
            draw.arc((px-r, py-r, px+r, py+r), 200, 285, fill=(163, 230, 229), width=max(1, round(scale)))
        elif kind == "fuego":
            draw.ellipse((px-r/2, py-r*1.7, px+r/2, py+r*1.7), fill=(255, 159, 40))
        else:
            color = (209, 235, 245) if kind == "aurora" else (255, 245, 214)
            draw.ellipse((px-r/2, py-r/2, px+r/2, py+r/2), fill=color)
            if rng.random() < .22:
                draw.line((px-r*2, py, px+r*2, py), fill=color, width=1)
                draw.line((px, py-r*2, px, py+r*2), fill=color, width=1)
    return result


def fuego(w, h, seed=101, grain=4):
    rng, x, y, n = field(w, h, seed, grain)
    xx, yy = x * grain + (n-.5)*.8, y * grain + (fbm(w,h,rng,grain)-.5)*.8
    first = np.full((h,w), 1e6)
    second = first.copy()
    for j in range(-1, int(np.ceil(h/w*grain))+2):
        for i in range(-1, grain+2):
            d = (xx-i-rng.uniform(.15,.85))**2 + (yy-j-rng.uniform(.15,.85))**2
            second = np.minimum(second, np.maximum(first, d))
            first = np.minimum(first, d)
    edge = np.sqrt(second) - np.sqrt(first)
    fissure = np.exp(-(edge/.052)**2)
    core = np.exp(-(edge/.015)**2)
    col = mix(PALETTES['fuego'][0], PALETTES['fuego'][1], n)
    col = mix(col, (195, 43, 9), np.exp(-(edge/.14)**2)*.75)
    glow = fissure[...,None]*np.array([65,65,9]) + core[...,None]*np.array([36,71,20])
    return finish(col, glow, rng, grain, 'fuego')


def aurora(w, h, seed=202, grain=4):
    rng, x, y, n = field(w,h,seed,grain)
    col = mix(PALETTES['aurora'][0], PALETTES['aurora'][1], n*.65)
    glow = np.zeros((h,w,3))
    k = grain / 4
    for j in range(3):
        center = (.19 + j*.33 + .12*np.sin(x*k*7+j*1.8) + .035*np.sin(x*k*19+j))
        distance = (y*k-center)
        ribbon = np.exp(-(distance/.045)**2)
        curtain = np.exp(-np.maximum(-distance,0)/.17) * (distance < 0)
        folds = .58 + .42*np.sin(x*k*94 + n*5)**2
        strength = (ribbon*.8+curtain*.35)*folds
        tint = np.array((14,145,87) if j != 1 else (60,35,108))
        glow += strength[...,None]*tint
    return finish(col,glow,rng,grain,'aurora')


def oceano(w, h, seed=303, grain=4):
    rng,x,y,n = field(w,h,seed,grain)
    depth = np.clip(.85-y/(h/w)*.8 + (n-.5)*.4,0,1)
    col = mix(PALETTES['oceano'][0], PALETTES['oceano'][2], depth)
    u = x*grain*2*np.pi + 1.5*np.sin(y*grain*5) + (n-.5)*2
    v = y*grain*2*np.pi + 1.4*np.sin(x*grain*4) + (n-.5)*2
    caustic = np.exp(-(np.sin(u)/.17)**2) + np.exp(-(np.sin(v)/.17)**2)
    glow = caustic[...,None]*np.array([20,45,43])*(.65+n[...,None]*.35)
    return finish(col,glow,rng,grain,'oceano')


def oro(w, h, seed=404, grain=4):
    rng,x,y,n = field(w,h,seed,grain)
    k = grain/4
    sweep = .5+.5*np.sin((x*.9+y*.55)*k*15 + (n-.5)*3)
    metal = np.clip(sweep*.75+n*.25,0,1)
    col = mix(PALETTES['oro'][1], PALETTES['oro'][3], metal)
    u = (x+y*.36)*k*28 + .8*np.sin(y*k*16)
    v = (x-y*.36)*k*28 + .8*np.sin(y*k*16)
    filigree = np.exp(-(np.sin(u)*np.sin(v)/.065)**2)
    col = mix(col, PALETTES['oro'][0], filigree*.7)
    vein = np.exp(-(np.sin((x+y*.18)*k*120+n*7)/.12)**2)
    col *= 1-vein[...,None]*.12
    glow = (np.maximum(sweep-.88,0)*1.5)[...,None]*np.array([22,16,6])
    return finish(col,glow,rng,grain,'oro')


def make_cape(theme, template_alpha):
    background = theme(512,256,grain=14).convert('RGBA')
    yy,xx = np.mgrid[:256,:512]
    shade = np.exp(-(((xx-48)/43)**4+((yy-74)/50)**4))*.28
    rgb = np.asarray(background).copy()
    rgb[:,:,:3] = (rgb[:,:,:3]*(1-shade[...,None])).astype(np.uint8)
    background = Image.fromarray(rgb)
    background.putalpha(template_alpha)
    background.alpha_composite(emblem(int(8.4*8), inner=None), (int(1.8*8),int(4.6*8)))
    return background


def main():
    textures = ROOT/'src/cosmetics/textures'
    capes = ROOT/'src/cosmetics/capes'
    previews = ROOT/'tools/textures'
    for folder in (textures,capes,previews):
        folder.mkdir(parents=True,exist_ok=True)
    template_alpha = snow.theme_cape('galaxia').getchannel('A')
    sheet = Image.new('RGB',(1120,900),(22,28,40))
    draw = ImageDraw.Draw(sheet)
    font = ImageFont.load_default(size=22)
    small = ImageFont.load_default(size=14)
    for index,theme in enumerate((fuego,aurora,oceano,oro)):
        name = theme.__name__
        texture = theme(512,512)
        cape = make_cape(theme,template_alpha)
        texture.save(textures/f'{name}.png')
        cape.save(capes/f'{name}_emblem.png')
        x,y = (index%2)*560,(index//2)*450
        draw.text((x+24,y+17), name.upper(),font=font,fill=(237,241,250))
        sheet.paste(texture.resize((288,288),Image.Resampling.LANCZOS),(x+24,y+60))
        outer = cape.crop((8,8,88,136)).resize((160,256),Image.Resampling.NEAREST)
        sheet.paste(outer,(x+352,y+60),outer)
        draw.text((x+24,y+360),'ALAS / CINTA',font=small,fill=(178,192,210))
        draw.text((x+352,y+330),'CAPA x2',font=small,fill=(178,192,210))
        reduced = texture.resize((19,19),Image.Resampling.BOX).resize((57,57),Image.Resampling.NEAREST)
        sheet.paste(reduced,(x+448,y+368))
        for p,color in enumerate(PALETTES[name]):
            draw.rectangle((x+24+p*68,y+394,x+81+p*68,y+414),fill=color)
        print(name, PALETTES[name])
    sheet.save(previews/'preview_temas.png')


if __name__ == '__main__':
    main()
