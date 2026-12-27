#!/usr/bin/env python3
"""make_assets.py [REFS]: the Wii theme's typefaces, from fetch_refs.sh's references, cut to Latin. Needs fontTools."""
import os, shutil, sys
from fontTools import subset, ttLib

REFS = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser("~/Desktop/xmb-refs/wii")
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/assets/wii/fonts")
LATIN = [*range(0x20, 0x250), *range(0x2010, 0x2028), 0x2026, 0x2030, 0x2039, 0x203A, 0x20AC, 0x2122, 0x2212]

for src, name in (("zen/ZenKakuGothicNew-Medium", "zen"), ("zen/ZenKakuGothicNew-Bold", "zen_bold"),
                  ("mincho/ShipporiMincho-Regular", "mincho")):
    font = ttLib.TTFont(f"{REFS}/fonts/{src}.ttf")
    options = subset.Options()
    options.layout_features = ["kern", "liga", "mark", "ccmp"]
    cut = subset.Subsetter(options)
    cut.populate(unicodes=LATIN)
    cut.subset(font)
    font.save(f"{OUT}/{name}.ttf")
for family in ("zen", "mincho"):
    shutil.copy(f"{REFS}/fonts/{family}/OFL.txt", f"{OUT}/OFL-{family}.txt")
