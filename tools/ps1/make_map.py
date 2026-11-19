"""make_map.py GT1.mp4 ASSETS: the Gran Turismo mode city map from the recording (GqmWeQg4jXY).

The median of frames from every visit to the map removes the moving pointer. The ten dealers' badges and labels
are inpainted (letters, their outline and shadow, and the solid badges), since the theme redraws them as the TV's
app makers; Aston Martin's badge is kept as map_badge.png to redraw. Writes map_plate.webp and map_badge.png.
"""
import sys, cv2, numpy as np
from PIL import Image
V, A = sys.argv[1:3]
cap = cv2.VideoCapture(V); fps = cap.get(5)
spans = [(207.2, 209.9), (218.0, 221.5), (242.0, 245.0), (338.0, 341.0), (382.0, 385.0), (402.0, 405.0), (466.0, 469.0),
         (510.0, 513.0), (522.0, 525.0), (555.5, 558.5), (588, 596.4)]
fs = []
for a, b in spans:
    cap.set(cv2.CAP_PROP_POS_MSEC, a * 1000)
    for i in range(int((b - a) * fps)):
        ok, f = cap.read()
        if ok and abs(f.mean() - 47) < 4 and i % 3 == 0: fs.append(f)
p = np.median(np.stack(fs), axis=0).astype(np.uint8)
badges = [(246, 72, 66, 54), (573, 47, 64, 55), (904, 64, 65, 54), (732, 162, 64, 54), (336, 205, 63, 54), (960, 214, 66, 54),
          (388, 362, 64, 54), (885, 345, 63, 53), (394, 539, 66, 55), (782, 580, 63, 54)]
labels = [(135, 142, 290, 20), (512, 117, 186, 21), (904, 134, 70, 20), (688, 233, 140, 20), (302, 271, 134, 21), (892, 284, 207, 21),
          (355, 431, 134, 21), (849, 415, 136, 21), (348, 608, 145, 21), (710, 650, 211, 20)]
# the badge to redraw: Aston Martin's, its corners rounded off
x, y, w, h = badges[0]
crop = cv2.cvtColor(p[y - 1:y + h + 1, x - 1:x + w + 1], cv2.COLOR_BGR2RGBA)
r = 8; hh, ww = crop.shape[:2]; m2 = np.zeros((hh, ww), np.uint8)
cv2.rectangle(m2, (r, 0), (ww - 1 - r, hh - 1), 255, -1); cv2.rectangle(m2, (0, r), (ww - 1, hh - 1 - r), 255, -1)
for cx, cy in ((r, r), (ww - 1 - r, r), (r, hh - 1 - r), (ww - 1 - r, hh - 1 - r)): cv2.circle(m2, (cx, cy), r, 255, -1)
crop[..., 3] = m2
Image.fromarray(crop).save(A + '/map_badge.png')
a = p.astype(int); mn = a.min(axis=2); mx = a.max(axis=2)
light = ((mn > 120) & (mx - mn < 25)).astype(np.uint8); dark = (mx < 40).astype(np.uint8)
hole = np.zeros(p.shape[:2], np.uint8)
for x, y, w, h in labels:
    box = np.zeros_like(hole); cv2.rectangle(box, (x - 6, y - 6), (x + w + 8, y + h + 8), 1, -1)
    l = light * box
    g = cv2.dilate(l, np.ones((9, 9), np.uint8)) | (dark & cv2.dilate(l, np.ones((15, 15), np.uint8)))
    hole |= cv2.dilate(g, np.ones((3, 3), np.uint8)) * 255
for x, y, w, h in badges: cv2.rectangle(hole, (x - 3, y - 3), (x + w + 3, y + h + 3), 255, -1)
clean = cv2.inpaint(p, hole, 4, cv2.INPAINT_NS)
Image.fromarray(cv2.cvtColor(clean, cv2.COLOR_BGR2RGB)).save(A + '/map_plate.webp', quality=92)
