#!/usr/bin/env python3
"""Cut the main README's splash from the theme READMEs' screenshots: a diagonal slice of each, with slashes between.

  tools/screenshots/make_splash.py      # writes docs/splash.webp; needs Pillow
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
THEMES = ROOT / "app/src/main/java/com/oso/gameconsolehome/themes"
W, H = 2400, 800
LEAN = 260          # how far a slash leans over the picture's height
GAP = 14            # the slash between two slices
SCALE = 2           # drawn larger, then reduced, for smooth edges

# folder, screenshot, and the part of it to show: its centre across (0 to 1), and how far to zoom in
SLICES = [
    ("ps1", "title", 0.50, 1.0),
    ("ps2", "configuration", 0.36, 1.0),
    ("xmb", "home", 0.30, 1.0),
    ("ps4", "home", 0.24, 1.0),
    ("ps5", "home", 0.20, 1.0),
    ("blades", "live", 0.19, 1.0),
    ("nxe", "marketplace", 0.60, 1.0),
    ("metro", "home", 0.30, 1.0),
    ("gbc", "world", 0.50, 1.0),
    ("gba", "world", 0.50, 1.0),
    ("wii", "home", 0.33, 1.0),
    ("switch2", "home", 0.30, 1.0),
]


def main():
    w, h, lean, gap = (v * SCALE for v in (W, H, LEAN, GAP))
    splash = Image.new("RGB", (w, h), "white")
    # the first and last slices run on past the corners the slashes leave
    pitch = (w + gap - lean) / len(SLICES)
    for i, (folder, name, centre, zoom) in enumerate(SLICES):
        shot = Image.open(THEMES / folder / "screenshots" / f"{name}.webp").convert("RGB")
        sh = round(h * zoom)
        sw = round(shot.width * sh / shot.height)
        shot = shot.resize((sw, sh), Image.Resampling.LANCZOS)
        left, right = i * pitch, (i + 1) * pitch - gap
        top_left = left + lean if i else 0
        bottom_right = right if i < len(SLICES) - 1 else w
        mask = Image.new("L", (w, h))
        ImageDraw.Draw(mask).polygon([(top_left, 0), (right + lean, 0), (bottom_right, h), (left, h)], fill=255)
        lo, hi = (0 if not i else left), (w if i == len(SLICES) - 1 else right + lean)
        x = (lo + hi) / 2 - centre * sw
        x = max(hi - sw, min(lo, x))        # keep the slice covered by the picture
        layer = Image.new("RGB", (w, h))
        layer.paste(shot, (round(x), (h - sh) // 2))
        splash.paste(layer, mask=mask)
    out = ROOT / "docs/splash.webp"
    splash.resize((W, H), Image.Resampling.LANCZOS).save(out, quality=88, method=6)
    print(out.relative_to(ROOT), out.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
