import sys, numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.optimize import minimize
import os
F = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../app/src/main/assets/ps1/fonts/')
FONTS = {'adv-b': F + 'texgyreadventor-bold.otf', 'adv-r': F + 'texgyreadventor-regular.otf', 'adv-bi': F + 'texgyreadventor-bolditalic.otf'}
def ink(img):
    a = np.asarray(img.convert('L'), dtype=float); return a
def render(text, font, size, sx, stroke, w, h, dx, dy):
    F = ImageFont.truetype(font, max(4, int(round(size))))
    tw = int(F.getlength(text)) + 20
    t = Image.new('L', (tw, h), 0); ImageDraw.Draw(t).text((10, dy), text, font=F, fill=255, stroke_width=int(round(stroke)), stroke_fill=255)
    t = t.resize((max(1, int(tw * sx)), h), Image.BILINEAR)
    out = Image.new('L', (w, h), 0); out.paste(t, (int(round(dx)) - int(10 * sx), 0)); return np.asarray(out, dtype=float) / 255
def fit(img, box, text, light):
    ref = ink(img.crop(box)); ref = (ref - ref.min()) / (ref.max() - ref.min() + 1e-6)
    if not light: ref = 1 - ref
    h, w = ref.shape; best = None
    for fname, font in FONTS.items():
        for stroke in (0, 1, 2):
            def err(p):
                size, sx, dx, dy = p
                return np.abs(render(text, font, size, sx, stroke, w, h, dx, dy) - ref).mean()
            ys = np.nonzero(ref.max(axis=1) > 0.5)[0]; capH = ys.max() - ys.min()
            p0 = [capH / 0.74, 1.0, 0, ys.min() - capH * 0.24]
            r = minimize(err, p0, method='Nelder-Mead', options={'xatol': 0.1, 'fatol': 1e-4, 'maxiter': 600})
            if best is None or r.fun < best[0]: best = (r.fun, fname, stroke, r.x)
    return best
img = Image.open(sys.argv[1]).convert('RGB')
box = tuple(int(v) for v in sys.argv[2].split(',')); text = sys.argv[3]; light = sys.argv[4] == 'light'
b = fit(img, box, text, light)
print('%-12s err %.3f  font %-6s stroke %d  size %.1f  xscale %.3f' % (text, b[0], b[1], b[2], b[3][0], b[3][1]))
