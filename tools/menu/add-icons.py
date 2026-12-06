#!/usr/bin/env python3
"""
Añade iconos de Font Awesome a la fuente de iconos del mod sin regenerarla entera (no hace falta tener Outfit).
Uso:  python tools/menu/add-icons.py <carpeta svgs de fontawesome-free> estilo/nombre [estilo/nombre ...]
      p.ej.  python tools/menu/add-icons.py C:/tmp/package/svgs solid/store solid/users brands/discord
Cada icono queda con su nombre (sin el estilo) en ui/Glyphs.java, igual que los de tools/menu/build-fonts.py.
Necesita:  pip install fonttools
"""
import os, re, sys
from fontTools.ttLib import TTFont
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.svgLib.path import parse_path

HERE = os.path.dirname(os.path.abspath(__file__))
ADDON = os.path.normpath(os.path.join(HERE, '..', '..', 'snow-cosmetics-addon'))
TTF = os.path.join(ADDON, 'src/main/resources/assets/snow_cosmetics/font/icons.ttf')
GLYPHS = os.path.join(ADDON, 'src/main/java/cc/snow/cosmetics/ui/Glyphs.java')
ASC = 448

svgs, wanted = sys.argv[1], sys.argv[2:]
font = TTFont(TTF)
java = open(GLYPHS, encoding='utf8').read()
have = dict(re.findall(r'CHAR\.put\("([a-z0-9-]+)", "\\u([0-9A-F]{4})"\);', java))
cmap = font.getBestCmap()
nxt = max(cmap) + 1
added = []
for item in wanted:
    style, name = item.split('/')
    if name in have:
        print('ya está:', name)
        continue
    s = open(os.path.join(svgs, style, name + '.svg'), encoding='utf8').read()
    width = float(re.search(r'viewBox="([^"]+)"', s).group(1).split()[2])
    d = ' '.join(re.findall(r'<path[^>]* d="([^"]+)"', s))
    pen = TTGlyphPen(None)
    parse_path(d, TransformPen(Cu2QuPen(pen, max_err=1.0, reverse_direction=True), (1, 0, 0, -1, 0, ASC)))
    g = pen.glyph()
    gname = 'fa_' + name.replace('-', '_')
    font['glyf'][gname] = g
    g.recalcBounds(font['glyf'])
    font['hmtx'][gname] = (int(round(width)), getattr(g, 'xMin', 0) if g.numberOfContours else 0)
    for t in font['cmap'].tables:
        if t.isUnicode():
            t.cmap[nxt] = gname
    added.append((name, nxt))
    nxt += 1
font.setGlyphOrder(font['glyf'].glyphOrder)
font.save(TTF)
if added:
    last = list(re.finditer(r'        CHAR\.put\([^\n]*\n', java))[-1]
    ins = ''.join('        CHAR.put("%s", "\\u%04X");\n' % (n, c) for n, c in added)
    java = java[:last.end()] + ins + java[last.end():]
    open(GLYPHS, 'w', encoding='utf8', newline='').write(java)
print('añadidos:', ', '.join('%s=U+%04X' % a for a in added) or 'ninguno')
