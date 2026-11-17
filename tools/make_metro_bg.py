"""Builds Metro's dashboard background (assets/metro/bg/dash.webp, 1280 x 720) from a console capture
of the 2011 dashboard: the grey's falloff down a column clear of tiles and text, times its falloff across
a row clear of them, smoothed. Usage: python3 -I tools/make_metro_bg.py <gameslayout.jpg> <out.webp>"""
import sys
import numpy as np
from PIL import Image, ImageFilter

src = np.asarray(Image.open(sys.argv[1]).convert('L'), dtype=np.float32)
# down: the median over columns 1080..1140 (right of the tiles, left of the peeking next tab)
col = np.median(src[:, 1080:1141], axis=1)
col[:118] = np.interp(np.arange(118), [0, 30, 118], [16, 18, col[118]])   # under the gamertag and the letterbox
col[200:225] = np.linspace(col[199], col[225], 25)
# across: row 600 (below the tiles' floor shadow, above the legend), relative to its middle
row = np.median(src[595:606, :], axis=0)
row = np.convolve(row, np.ones(41) / 41, mode='same')
row[:20], row[-20:] = row[20], row[-21]
across = row / row[600:680].mean()
col = np.convolve(np.pad(col, 15, mode='edge'), np.ones(31) / 31, mode='valid')
img = np.clip(col[:, None] * across[None, :], 0, 255)
# a faint cool cast, as on the console (blue about 2 levels over red)
rgb = np.stack([img, img + 1.5, img + 2.5], axis=2)
out = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3))
noise = np.random.default_rng(1).normal(0, 0.9, (720, 1280, 1))
out = Image.fromarray(np.clip(np.asarray(out, np.float32) + noise, 0, 255).astype(np.uint8))
out.save(sys.argv[2], quality=92)
