"""Builds assets/blades/guide/chrome.webp: the Blades Guide's silver blade in its default grey, in the
1280 x 720 space of the guide. The tab is cut from the Guide Home screenshot in the Xbox 360 Design Style
Guide (p. 52, rendered to styleguide/guide_grey.png), with the ring of light and gamertag painted out;
the body, cap and footer are rebuilt from tone profiles measured on the same screenshot.
Run: python3 tools/make_guide_chrome.py <guide_grey.png>"""
import os
import sys
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets', 'blades')
W, H = 600, 720
CAP_BOTTOM, FOOTER_TOP = 96, 571
# the screenshot to guide space: guide = 97 + (px / 2 - 88) * 0.795 across, 111 + (py / 2 - 137) * 0.795 down
K, OX, OY = 0.795 / 2, 97 - 88 * 0.795, 111 - 137 * 0.795

src = Image.open(sys.argv[1]).convert('RGB')
src = src.resize((round(src.width * K), round(src.height * K)), Image.LANCZOS)
ref = np.zeros((H, W, 3))
s = np.asarray(src).astype(float)
ox, oy = round(OX), round(OY)
h = min(H - oy, s.shape[0])
ref[oy:oy + h, ox:ox + min(W - ox, s.shape[1])] = s[:h, :W - ox]
ref[:oy] = ref[oy]
lum = ref @ [0.3, 0.59, 0.11]


def interp(y, pts):
    ys, vs = zip(*pts)
    return np.interp(y, ys, vs)


# the groove (darkest line between body and tab) and the outer edge, row by row
# the groove is followed from a row in the middle, a few px at a time, so nothing behind can pull it off
groove = np.zeros(H)
groove[300] = 488 + int(np.argmin(lum[300, 488:520]))
for order in (range(301, H), range(299, -1, -1)):
    for y in order:
        p = int(groove[y - 1] if order.step == 1 else groove[y + 1])
        groove[y] = p - 3 + int(np.argmin(lum[y, p - 3:p + 4]))
outer = np.zeros(H)
for y in range(H):
    g = int(groove[y])
    xs = [x for x in range(g + 18, min(W - 4, g + 70)) if lum[y, x:x + 4].max() < 70]
    outer[y] = xs[0] if xs else (outer[y - 1] if y else g + 40)
    # where the dashboard behind is lighter the search can run long; the edge never jumps more than 3 px
    if y and abs(outer[y] - outer[y - 1]) > 3:
        outer[y] = outer[y - 1] + np.sign(outer[y] - outer[y - 1]) * 3
ERASE = [(126, 176), (276, 402)]           # ring of light, gamertag
clean = np.ones(H, bool)
for a, b in ERASE:
    clean[a:b] = False
yy = np.arange(H)
for arr in (groove, outer):
    arr[~clean] = np.interp(yy[~clean], yy[clean], arr[clean])
    arr[:] = np.convolve(np.pad(arr, 3, mode='edge'), np.ones(7) / 7, 'valid')

# paint out the ring of light and the gamertag: each row's profile across the tab, measured from the
# groove, blended between the clean rows above and below
for a, b in ERASE:
    for y in range(a, b):
        t = (y - a + 1) / (b - a + 1)
        for d in range(2, int(outer[y] - groove[y]) - 3):
            va = ref[a - 1, int(groove[a - 1]) + d]
            vb = ref[b, int(groove[b]) + d]
            ref[y, int(groove[y]) + d] = va * (1 - t) + vb * t

out = np.zeros((H, W, 4))
body = interp(yy, [(96, 184), (130, 178), (180, 173), (300, 172), (480, 174), (530, 180), (570, 183)])
cap = interp(yy, [(0, 80), (12, 90), (21, 105), (31, 117), (40, 130), (50, 141), (56, 144), (63, 138),
                  (69, 132), (78, 125), (88, 115), (92, 100), (96, 70)])
foot = interp(yy, [(571, 63), (578, 79), (584, 86), (594, 96), (603, 104), (613, 112), (622, 121), (632, 127),
                   (641, 137), (651, 142), (660, 145), (670, 140), (689, 133), (708, 128), (720, 122)])
rng = np.random.default_rng(7)
brushed = np.repeat(rng.normal(0, 1.5, (H, W // 6 + 1)), 6, 1)[:, :W]
for y in range(H):
    v = cap[y] if y < CAP_BOTTOM else foot[y] if y >= FOOTER_TOP else body[y]
    if y in (CAP_BOTTOM, CAP_BOTTOM + 1):
        v *= 0.5 if y == CAP_BOTTOM else 0.78
    if y in (FOOTER_TOP - 1, FOOTER_TOP):
        v *= 0.7
    edge = int(outer[y])
    out[y, :edge, :3] = (v + brushed[y, :edge, None]) / 255
    out[y, :edge, 3] = 1
    # the screenshot from a little left of the groove (further left where the cap and footer turn into
    # the tab), feathered in over 10 px
    join = int(groove[y]) - 14
    if y < 132 or y >= 560:
        join = min(join, 478)
    for x in range(join, edge):
        f = min(1, (x - join) / 10)
        out[y, x, :3] = out[y, x, :3] * (1 - f) + ref[y, x] / 255 * f
    # a soft shadow beyond the rim
    for d in range(6):
        if edge + d < W:
            out[y, edge + d] = (0, 0, 0, 0.45 * (1 - d / 6))
img = Image.fromarray((np.clip(out, 0, 1) * 255).astype(np.uint8), 'RGBA')
os.makedirs(os.path.join(ROOT, 'guide'), exist_ok=True)
img.save(os.path.join(ROOT, 'guide', 'chrome.webp'), quality=92, method=6)
print('ok', img.size, 'groove', [int(groove[y]) for y in (150, 340)], 'outer', [int(outer[y]) for y in (150, 340)])
