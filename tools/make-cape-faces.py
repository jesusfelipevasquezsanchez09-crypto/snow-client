import glob
import os
import sys
from PIL import Image

FW, FH, PX, PY, PW, PH = 512, 256, 8, 8, 80, 128


def face_strip(src):
    im = Image.open(src)
    n = im.height // FH
    out = Image.new(im.mode, (PW, PH * n))
    if im.mode == 'P':
        out.putpalette(im.getpalette())
        if 'transparency' in im.info:
            out.info['transparency'] = im.info['transparency']
    for i in range(n):
        out.paste(im.crop((PX, PY + i * FH, PX + PW, PY + i * FH + PH)), (0, i * PH))
    dst = src[:-len('.png')] + '_face.png'
    out.save(dst, optimize=True, **({'transparency': im.info['transparency']} if 'transparency' in im.info else {}))
    return dst, n


if __name__ == '__main__':
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    files = sys.argv[1:] or sorted(glob.glob(os.path.join(root, 'src', 'cosmetics', 'capes', '*_anim.png')))
    for f in files:
        dst, n = face_strip(f)
        print('%s: %d fotogramas -> %s' % (os.path.basename(f), n, os.path.basename(dst)))
