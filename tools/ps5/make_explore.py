#!/usr/bin/env python3
"""make_explore.py: the Explore page's backdrop (assets/ps5/art/explore/bg.jpg), drawn to match the 2024 console.

Dark navy with soft diagonal light, halftone dot clusters, faint PlayStation shapes and thin curved lines, all
placed where the console has them (sampled from the TNeff9qO1xM Explore frames). Procedural rather than traced:
the reference frames have widgets and a facecam over most of it.

Needs Pillow, numpy.
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1920, 1080
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'app', 'src', 'main', 'assets', 'ps5', 'art', 'explore')
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)


def glow(cx, cy, rx, ry, angle=0.0):
    """A soft elliptical falloff, 1 at the centre."""
    c, s = np.cos(angle), np.sin(angle)
    u = ((xx - cx) * c + (yy - cy) * s) / rx
    v = (-(xx - cx) * s + (yy - cy) * c) / ry
    return np.exp(-(u * u + v * v))


def mask(draw_fn, blur):
    im = Image.new('L', (W, H), 0)
    draw_fn(ImageDraw.Draw(im))
    if blur:
        im = im.filter(ImageFilter.GaussianBlur(blur))
    return np.asarray(im, np.float32) / 255


def dots(cx, cy, size, pitch=28, radius=7, angle=0.785):
    """A diamond of halftone dots that thins out towards its edges."""
    def fn(d):
        c, s = np.cos(angle), np.sin(angle)
        n = int(size / pitch)
        for i in range(-n, n + 1):
            for j in range(-n, n + 1):
                fall = 1 - (abs(i) + abs(j)) / (n * 1.2)
                if fall <= 0:
                    continue
                x = cx + (i * c - j * s) * pitch
                y = cy + (i * s + j * c) * pitch
                r = radius * (0.55 + 0.45 * fall)
                d.ellipse((x - r, y - r, x + r, y + r), fill=int(255 * fall))
    return mask(fn, 1.2)


def lines(points_list, width, blur):
    def fn(d):
        for pts in points_list:
            d.line(pts, fill=255, width=width, joint='curve')
    return mask(fn, blur)


def arc(cx, cy, r, a0, a1, steps=60):
    t = np.linspace(np.radians(a0), np.radians(a1), steps)
    return [(float(cx + r * np.cos(a)), float(cy + r * np.sin(a))) for a in t]


# base: navy, darkest at the left and bottom, teal lifting the top right
base = np.zeros((H, W, 3), np.float32)
base[:] = (6, 12, 20)
base += glow(1500, 60, 700, 300)[..., None] * np.array([17, 30, 38])
base += glow(1900, 400, 420, 520)[..., None] * np.array([6, 18, 24])
base += glow(1100, 40, 420, 160)[..., None] * np.array([12, 14, 18])
base *= (1 - 0.45 * np.clip((yy - 700) / 380, 0, 1))[..., None]

# soft diagonal light, lower left to upper right
streaks = (glow(260, 300, 420, 46, -0.9) * 1.0 + glow(470, 560, 520, 30, -0.9) * 0.55
           + glow(1250, 820, 700, 40, -0.9) * 0.35 + glow(1700, 200, 500, 60, -0.9) * 0.45)
base += streaks[..., None] * np.array([15, 21, 26])

# thin parallel rules running up behind the triangle
rules = lines([[(560 + k * 62, 760), (760 + k * 62, 360)] for k in range(5)], 2, 0.8)
rules *= np.clip(1 - np.abs(yy - 560) / 260, 0, 1)
base += rules[..., None] * np.array([26, 32, 40])

# halftone clusters
for cx, cy, size, k in ((560, 250, 150, 1.0), (1060, 130, 150, 0.8), (1430, 310, 130, 0.9),
                        (1000, 960, 120, 0.8), (240, 1000, 110, 0.5)):
    base += dots(cx, cy, size)[..., None] * np.array([22, 26, 32]) * k

# PlayStation shapes: a soft triangle, a faint cross, a ring and a dot
tri = mask(lambda d: d.polygon([(822, 250), (860, 322), (784, 322)], fill=255), 5)
base += tri[..., None] * np.array([52, 54, 62]) + glow(822, 295, 70, 60)[..., None] * np.array([8, 9, 11])
cross = lines([[(1150, 270), (1205, 325)], [(1205, 270), (1150, 325)]], 10, 4)
base += cross[..., None] * np.array([10, 12, 16])
ring = lines([arc(1585, 300, 34, 0, 360)], 3, 1.5) + mask(lambda d: d.ellipse((1572, 287, 1598, 313), fill=255), 6)
base += ring[..., None] * np.array([9, 18, 24])

# thin curves on the right
curves = lines([arc(1490, 120, 140, 100, 200), arc(1330, 260, 260, -30, 70), arc(1820, 520, 260, 170, 250)], 2, 1)
base += curves[..., None] * np.array([9, 15, 20])

# grain against banding
base += np.random.default_rng(5).normal(0, 0.9, base.shape)
im = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8))
os.makedirs(OUT, exist_ok=True)
im.save(os.path.join(OUT, 'bg.jpg'), quality=92, subsampling=0)
print('bg.jpg', im.size)
