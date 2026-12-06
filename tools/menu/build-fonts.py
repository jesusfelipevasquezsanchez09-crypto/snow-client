#!/usr/bin/env python3
"""
Genera las fuentes del menú del juego para que sea IGUAL que snow-client-menu.html:
  - Outfit (la letra del HTML)  -> assets/snow_cosmetics/font/outfit.ttf / outfit_bold.ttf
  - Font Awesome (los iconos)   -> assets/snow_cosmetics/font/icons.ttf  (cada icono en una letra privada U+E100...)
  - los .json de fuente de Minecraft (ui, ui_b, ui_s, ui_sb, ic1, ic2)
  - ui/Glyphs.java con el nombre de cada icono -> su letra, y qué icono lleva cada mod / emote / categoría (leído del HTML)

Uso:  python tools/menu/build-fonts.py [carpeta-con-Outfit-*.ttf] [carpeta-.icons/fontawesome]
Necesita:  pip install fonttools
  Outfit        https://fonts.google.com/specimen/Outfit  (SIL OFL)  -> Outfit-Regular.ttf y Outfit-Bold.ttf
  Font Awesome  los SVG de Font Awesome Free (carpetas solid/ y regular/); p.ej. los de mkdocs-material
                (.../material/templates/.icons/fontawesome) o @fortawesome/fontawesome-free/svgs
"""
import json, os, re, shutil, sys
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.svgLib.path import parse_path

HERE = os.path.dirname(os.path.abspath(__file__))
ADDON = os.path.normpath(os.path.join(HERE, '..', '..', 'snow-cosmetics-addon'))
FONT_DIR = os.path.join(ADDON, 'src/main/resources/assets/snow_cosmetics/font')
JAVA_DIR = os.path.join(ADDON, 'src/main/java/cc/snow/cosmetics/ui')
OUTFIT = sys.argv[1] if len(sys.argv) > 1 else '/mnt/skills/examples/canvas-design/canvas-fonts'
FA = sys.argv[2] if len(sys.argv) > 2 else '/usr/local/lib/python3.13/dist-packages/material/templates/.icons/fontawesome'

html = open(os.path.join(HERE, 'dist', 'snow-client-menu.html'), encoding='utf8').read()
DATA = json.loads(re.search(r'const DATA = (\{.*?\});\n', html, re.S).group(1))
MOD_ICON = {
    'cape-physics': 'wind',
    'lyrics': 'microphone-lines',
    'coordinates': 'location-dot',
    'boss-bar': 'dragon',
    'scoreboard': 'list-ol',
    'hide-effects': 'flask',
    'tab': 'users',
    'real-clock': 'clock',
    'day-counter': 'calendar-day',
    'memory-usage': 'memory',
    'tnt-timer': 'bomb',
    'auto-gg': 'handshake',
    'weather-changer': 'cloud-rain',
    'low-fire': 'fire-flame-simple',
    'toggle-sneak': 'person-walking',
    'waypoints': 'map-pin',
    'screenshot-tool': 'camera',
    'chat-tweaks': 'comments',
    'own-nametag': 'id-badge',
    'nametags': 'tag',
    'minimap': 'map',
    'item-counter': 'hashtag',
    'pearl-cooldown': 'circle-notch',
    'gapple-cooldown': 'apple-whole',
    'fog-remover': 'smog',
    'particle-control': 'burst',
    'gui-scale': 'up-right-and-down-left-from-center',
    'sound-mixer': 'sliders',
    'clear-water': 'water',
    'chunk-borders': 'border-all',
    'shield-tweaks': 'shield-halved',
}
mod_icon = {m['id']: MOD_ICON.get(m['id'], m['icon'][3:]) for m in DATA['mods']}
emote_icon = {e['id']: e['icon'][3:] for e in DATA['emotes']}
slot_icon = {s['id']: s['icon'][3:] for s in DATA['slots']}
static = ['cubes', 'shirt', 'gear', 'xmark', 'up-down-left-right', 'plus', 'trash', 'magnifying-glass', 'star', 'play', 'copy',
          'paste', 'rotate-left', 'person-running', 'check', 'lock', 'gem', 'box-open', 'circle-check', 'snowflake', 'chevron-down',
          'eye', 'user', 'heart', 'infinity', 'flag', 'feather', 'hat-wizard', 'sun', 'dragon', 'cube', 'server', 'bolt',
          'chevron-left', 'store', 'users', 'folder-open', 'language', 'universal-access', 'right-from-bracket', 'list',
          'chart-simple', 'triangle-exclamation', 'images', 'power-off', 'network-wired', 'globe']
names = sorted(set(mod_icon.values()) | set(emote_icon.values()) | set(slot_icon.values()) | set(static))

EXTRA = {'vector-square': ('M368 80h32v32H368V80zM352 32c-17.7 0-32 14.3-32 32H128c0-17.7-14.3-32-32-32H32C14.3 32 0 46.3 0 64v64c0 17.7 14.3 32 32 32V352c-17.7 0-32 14.3-32 32v64c0 17.7 14.3 32 32 32H96c17.7 0 32-14.3 32-32H320c0 17.7 14.3 32 32 32h64c17.7 0 32-14.3 32-32V384c0-17.7-14.3-32-32-32V160c17.7 0 32-14.3 32-32V64c0-17.7-14.3-32-32-32H352zM96 160c17.7 0 32-14.3 32-32H320c0 17.7 14.3 32 32 32V352c-17.7 0-32 14.3-32 32H128c0-17.7-14.3-32-32-32V160zM48 80H80v32H48V80zM368 400h32v32H368V400zM48 400H80v32H48V400z', 512)}


def svg(style, name):
    if name in EXTRA and not os.path.exists(os.path.join(FA, style, name + '.svg')):
        return EXTRA[name]
    s = open(os.path.join(FA, style, name + '.svg'), encoding='utf8').read()
    vb = [float(v) for v in re.search(r'viewBox="([^"]+)"', s).group(1).split()]
    d = ' '.join(re.findall(r'<path[^>]* d="([^"]+)"', s))
    return d, vb[2]


UPM, ASC, DESC = 512, 448, -64
glyphs, metrics, cmap, codes = {'.notdef': TTGlyphPen(None).glyph()}, {'.notdef': (UPM, 0)}, {}, {}
order = ['.notdef']
items = [(n, 'solid', n) for n in names] + [('star-regular', 'regular', 'star'), ('discord', 'brands', 'discord')]
for i, (key, style, fname) in enumerate(items):
    d, width = svg(style, fname)
    pen = TTGlyphPen(None)
    parse_path(d, TransformPen(Cu2QuPen(pen, max_err=1.0, reverse_direction=True), (1, 0, 0, -1, 0, ASC)))
    g = pen.glyph()
    gname = 'fa_' + key.replace('-', '_')
    glyphs[gname] = g
    metrics[gname] = (int(round(width)), 0)
    cmap[0xE100 + i] = gname
    codes[key] = 0xE100 + i
    order.append(gname)
fb = FontBuilder(UPM, isTTF=True)
fb.setupGlyphOrder(order)
fb.setupCharacterMap(cmap)
fb.setupGlyf(glyphs)
glyf = fb.font['glyf']
fb.setupHorizontalMetrics({k: (v[0], getattr(glyf[k], 'xMin', 0) if glyf[k].numberOfContours else 0) for k, v in metrics.items()})
fb.setupHorizontalHeader(ascent=ASC, descent=DESC)
fb.setupNameTable({'familyName': 'Snow Icons', 'styleName': 'Regular', 'uniqueFontIdentifier': 'SnowIcons-Regular', 'fullName': 'Snow Icons Regular', 'psName': 'SnowIcons-Regular', 'version': 'Version 1.0'})
fb.setupOS2(sTypoAscender=ASC, sTypoDescender=DESC, usWinAscent=ASC, usWinDescent=-DESC)
fb.setupPost()
os.makedirs(FONT_DIR, exist_ok=True)
fb.save(os.path.join(FONT_DIR, 'icons.ttf'))

shutil.copy(os.path.join(OUTFIT, 'Outfit-Regular.ttf'), os.path.join(FONT_DIR, 'outfit.ttf'))
shutil.copy(os.path.join(OUTFIT, 'Outfit-Bold.ttf'), os.path.join(FONT_DIR, 'outfit_bold.ttf'))
ofl = os.path.join(OUTFIT, 'Outfit-OFL.txt')
lic = 'Outfit (c) The Outfit Project Authors - SIL Open Font License 1.1 (https://openfontlicense.org)\nFont Awesome Free icons (c) Fonticons, Inc. - icons CC BY 4.0, font SIL OFL 1.1 (https://fontawesome.com/license/free)\n'
if os.path.exists(ofl): lic += '\n' + open(ofl, encoding='utf8').read()
open(os.path.join(FONT_DIR, 'LICENCIAS-FUENTES.txt'), 'w', encoding='utf8').write(lic)


def font_json(name, file, size):
    json.dump({'providers': [{'type': 'ttf', 'file': 'snow_cosmetics:' + file, 'shift': [0, 0], 'size': size, 'oversample': 8.0}]},
              open(os.path.join(FONT_DIR, name + '.json'), 'w'), indent=2)


font_json('ui', 'outfit.ttf', 9.0)
font_json('ui_b', 'outfit_bold.ttf', 9.0)
font_json('ui_s', 'outfit.ttf', 7.5)
font_json('ui_sb', 'outfit_bold.ttf', 7.5)
font_json('ic1', 'icons.ttf', 10.0)
font_json('ic2', 'icons.ttf', 22.0)

J = json.dumps
lines = ['package cc.snow.cosmetics.ui;', '', 'import java.util.HashMap;', 'import java.util.Map;', '',
         '/** GENERADO por tools/menu/build-fonts.py: no se edita a mano. Letra de cada icono de Font Awesome en assets/snow_cosmetics/font/icons.ttf y qué icono lleva cada cosa en el menú HTML. */',
         'public final class Glyphs {', '    private Glyphs() {', '    }', '',
         '    private static final Map<String, String> CHAR = new HashMap<>();',
         '    private static final Map<String, String> MOD = new HashMap<>();',
         '    private static final Map<String, String> EMOTE = new HashMap<>();',
         '    private static final Map<String, String> SLOT = new HashMap<>();', '', '    static {']
for k, c in codes.items(): lines.append('        CHAR.put(%s, "\\u%04X");' % (J(k), c))
for k, v in mod_icon.items(): lines.append('        MOD.put(%s, %s);' % (J(k), J(v)))
for k, v in emote_icon.items(): lines.append('        EMOTE.put(%s, %s);' % (J(k), J(v)))
for k, v in slot_icon.items(): lines.append('        SLOT.put(%s, %s);' % (J(k), J(v)))
lines += ['    }', '',
          '    /** La letra del icono (nombre de Font Awesome sin "fa-"), o null si no existe. */',
          '    public static String of(String name) {', '        return CHAR.get(name);', '    }', '',
          '    public static String mod(String id) {', '        return MOD.get(id);', '    }', '',
          '    public static String emote(String id) {', '        return EMOTE.get(id);', '    }', '',
          '    public static String slot(String id) {', '        return SLOT.get(id);', '    }', '}', '']
open(os.path.join(JAVA_DIR, 'Glyphs.java'), 'w', encoding='utf8').write('\n'.join(lines))
print('OK:', len(items), 'iconos;', 'fuentes en', FONT_DIR)
