"""Builds assets/nxe/bg/dash.webp, the NXE dashboard's backdrop, from a 1280x720 console capture.

The source frame is the "Select Source" screen, which shows the default theme's sky, horizon, floor and
Xbox orb with nothing in front; its title and button legend are painted out by blending, column by
column, between the rows just above and below each. Usage: make_nxe_bg.py <frame.png> <out.webp>
"""
import sys

from PIL import Image, ImageFilter

# (left, top, right, bottom) of each overlay to paint out, in 1280x720 pixels
PATCHES = [(88, 46, 312, 92), (92, 632, 292, 672)]


def paint_out(im, box):
    l, t, r, b = box
    px = im.load()
    for x in range(l, r):
        above, below = px[x, t - 1], px[x, b]
        for y in range(t, b):
            u = (y - t + 1) / (b - t + 1)
            px[x, y] = tuple(round(a + (c - a) * u) for a, c in zip(above, below))
    # the source's noise makes each column a little different; soften the seams between them
    pad = 6
    region = (l - pad, t, r + pad, b)
    im.paste(im.crop(region).filter(ImageFilter.GaussianBlur(4)).crop((pad, 0, pad + r - l, b - t)), (l, t))


def main(src, out):
    im = Image.open(src).convert("RGB")
    if im.size != (1280, 720):
        im = im.resize((1280, 720), Image.LANCZOS)
    for box in PATCHES:
        paint_out(im, box)
    im.save(out, "WEBP", quality=90, method=6)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
