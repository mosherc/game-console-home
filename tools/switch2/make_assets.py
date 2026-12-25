#!/usr/bin/env python3
"""make_assets.py [REFS]: the Switch 2 theme's typeface and logo lettering, from fetch_refs.sh's references.

The typeface is Murecho at the weights that match the console's, cut to Latin. The lettering is the startup video's,
as white with the red taken out. Needs fontTools, Pillow and ffmpeg (FFMPEG).
"""
import os, subprocess, sys, tempfile
from fontTools import subset, ttLib
from fontTools.varLib import instancer
from PIL import Image

REFS = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser("~/Desktop/xmb-refs/switch2")
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/assets/switch2")
LATIN = [*range(0x20, 0x250), *range(0x2010, 0x2028), 0x2026, 0x2030, 0x2039, 0x203A, 0x20AC, 0x2122, 0x2212]

for name, weight in (("murecho", 350), ("murecho_medium", 520)):
    font = instancer.instantiateVariableFont(ttLib.TTFont(f"{REFS}/fonts/Murecho.ttf"), {"wght": weight})
    options = subset.Options()
    options.layout_features = ["kern", "liga", "mark", "ccmp"]
    cut = subset.Subsetter(options)
    cut.populate(unicodes=LATIN)
    cut.subset(font)
    font.save(f"{OUT}/fonts/{name}.ttf")

with tempfile.TemporaryDirectory() as tmp:
    frame = f"{tmp}/logo.png"
    subprocess.run([os.environ.get("FFMPEG", "ffmpeg"), "-nostdin", "-v", "error", "-ss", "4", "-i",
                    f"{REFS}/video/3yUNwN9-geM.mp4", "-frames:v", "1", frame], check=True)
    green = Image.open(frame).convert("RGB").getchannel("G")
    low, high = green.getpixel((100, 100)) + 6, 246
    mask = green.point(lambda v: max(0, min(255, round((v - low) * 255 / (high - low)))))
    # where Boot.java draws them
    for name, box in (("two", (1004, 248, 1276, 596)), ("wordmark", (658, 644, 1286, 832))):
        part = Image.new("LA", (box[2] - box[0], box[3] - box[1]), 255)
        part.putalpha(mask.crop(box))
        part.save(f"{OUT}/{name}.png", optimize=True)
