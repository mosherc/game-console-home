#!/usr/bin/env python3
"""make_boot.py [REFS]: the PS5 boot's two traced pictures, from Sony's UI demo (REFS default ~/Desktop/xmb-refs/ps5).

- logo.png: the white PS logo as an alpha mask, cut from the 1 s frame at its 1080p size, so it lands pixel for pixel.
- room.png: the light-shaft room the boot ends in (8.5 to 10.1 s), from the 10.0 s frame with its floating dust
  filtered out (the dust is drawn live). Saved small: it is all soft light, and the theme scales it up.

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


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    logo()
    room()
