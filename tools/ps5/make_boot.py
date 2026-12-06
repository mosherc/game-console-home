#!/usr/bin/env python3
"""make_boot.py [REFS]: the PS5 boot's two traced pictures, from Sony's UI demo (REFS default ~/Desktop/xmb-refs/ps5).

- logo.png: the white PS logo as an alpha mask, cut from the 1 s frame at its 1080p size, so it lands pixel for pixel.
- room.png: the light-shaft room the boot ends in (8.5 to 10.1 s), from the 10.0 s frame with its floating dust
  filtered out (the dust is drawn live). Saved small: it is all soft light, and the theme scales it up.
- rest.jpg: the rest-mode screen's picture (the room with the console standing at the right), from the 79.0 s
  frame with its text painted out (the theme sets it again). Full size: the console's edges are sharp.

Needs ffmpeg on PATH (or FFMPEG set) and Pillow, numpy.
"""
import os, subprocess, sys, tempfile
import numpy as np
from PIL import Image, ImageFilter

REFS = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser('~/Desktop/xmb-refs/ps5')
VIDEO = os.path.join(REFS, 'video', 'YjIvXM763hc.mp4')
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'app', 'src', 'main', 'assets', 'ps5', 'boot')
FFMPEG = os.environ.get('FFMPEG', 'ffmpeg')


def frame(t):
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, 'f.png')
        subprocess.run([FFMPEG, '-hide_banner', '-loglevel', 'error', '-y', '-ss', str(t), '-i', VIDEO,
                        '-frames:v', '1', p], check=True)
        return Image.open(p).convert('RGB').copy()


def logo():
    g = np.asarray(frame(1.0).convert('L')).astype(np.float32)
    ys, xs = np.where(g > 8)
    x0, y0, x1, y1 = xs.min() - 2, ys.min() - 2, xs.max() + 3, ys.max() + 3
    a = np.clip((g[y0:y1, x0:x1] - 2) / 253 * 255, 0, 255).astype(np.uint8)
    im = Image.new('RGBA', a.shape[::-1], (255, 255, 255, 0))
    im.putalpha(Image.fromarray(a))
    im.save(os.path.join(OUT, 'logo.png'), optimize=True)
    print('logo.png', im.size, 'at', (x0, y0))


def room():
    im = frame(10.0)
    # the dust is small and bright: a median removes it, leaving the light; then shrink (it is all soft)
    im = im.filter(ImageFilter.MedianFilter(9)).filter(ImageFilter.MedianFilter(9))
    im = im.resize((480, 270), Image.LANCZOS).filter(ImageFilter.GaussianBlur(1.2))
    im.save(os.path.join(OUT, 'room.png'), optimize=True)
    print('room.png', im.size)


# the rest screen's two blocks of text, (left, top, right, bottom)
REST_TEXT = (205, 405, 945, 690)


def soften(x, radius):
    """A gaussian blur of a float image (one or three channels), kept as floats."""
    if x.ndim == 3:
        return np.stack([soften(x[..., i], radius) for i in range(x.shape[-1])], -1)
    return np.asarray(Image.fromarray(x.clip(0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius)), np.float32)


def rest():
    a = np.asarray(frame(79.0)).astype(np.float32)
    l, t, r, b = REST_TEXT
    region = a[t:b, l:r]
    # the letters are what stands well above the softly lit ground around them
    text = (region.mean(-1) - soften(region, 20).mean(-1)) > 10
    letters = np.asarray(Image.fromarray((text * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(9)), np.float32) / 255
    keep = 1 - letters
    # fill them from what's around, weighted to the pixels that aren't letters (normalised convolution)
    filled = soften(region * keep[..., None], 10) / np.maximum(soften(keep * 255, 10) / 255, 1e-3)[..., None]
    a[t:b, l:r] = region * keep[..., None] + filled * letters[..., None]
    im = Image.fromarray(a.clip(0, 255).astype(np.uint8))
    im.save(os.path.join(OUT, 'rest.jpg'), quality=90, optimize=True)
    print('rest.jpg', im.size)


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    logo()
    room()
    rest()
