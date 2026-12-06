#!/usr/bin/env python3
"""refcmp.py ref.mp4 out.jpg t1=ours1.png [t2=ours2.png ...] [--box x0,y0,x1,y1] [--gain g]

Each reference moment (seconds) beside our snapshot of it, one pair per row, with the mean brightness of each and
their mean difference, for checking the theme against the console. Both are compared at 1920 x 1080; --box
crops to a region, --gain brightens both sheets (for the boot's dark stages). Needs ffmpeg (or FFMPEG) and Pillow.
"""
import os, subprocess, sys, tempfile
import numpy as np
from PIL import Image, ImageDraw

FFMPEG = os.environ.get('FFMPEG', 'ffmpeg')


def frame(video, t):
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, 'f.png')
        subprocess.run([FFMPEG, '-hide_banner', '-loglevel', 'error', '-y', '-ss', str(t), '-i', video,
                        '-frames:v', '1', p], check=True)
        return Image.open(p).convert('RGB').resize((1920, 1080)).copy()


def main():
    args = sys.argv[1:]
    box, gain = None, 1.0
    if '--box' in args:
        i = args.index('--box'); box = tuple(int(v) for v in args[i + 1].split(',')); del args[i:i + 2]
    if '--gain' in args:
        i = args.index('--gain'); gain = float(args[i + 1]); del args[i:i + 2]
    video, out, pairs = args[0], args[1], [a.split('=', 1) for a in args[2:]]
    rows = []
    for t, ours in pairs:
        a, b = frame(video, float(t)), Image.open(ours).convert('RGB').resize((1920, 1080))
        if box:
            a, b = a.crop(box), b.crop(box)
        x, y = np.asarray(a, dtype=float), np.asarray(b, dtype=float)
        print('%6s  ref mean %s  ours mean %s  diff %.1f' % (t, x.mean((0, 1)).round(1), y.mean((0, 1)).round(1), np.abs(x - y).mean()))
        rows.append((t, a, b))
    w = 960 if not box else min(960, rows[0][1].width)
    h = round(rows[0][1].height * w / rows[0][1].width)
    sheet = Image.new('RGB', (w * 2, h * len(rows)))
    for k, (t, a, b) in enumerate(rows):
        for j, im in enumerate((a, b)):
            im = im.resize((w, h))
            if gain != 1:
                im = Image.fromarray(np.clip(np.asarray(im, dtype=float) * gain, 0, 255).astype(np.uint8))
            sheet.paste(im, (j * w, k * h))
            ImageDraw.Draw(sheet).text((j * w + 6, k * h + 4), ('ref ' if j == 0 else 'ours ') + t, fill=(255, 255, 0))
    sheet.save(out, quality=88)


if __name__ == '__main__':
    main()
