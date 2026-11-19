"""make_title.py GT1.mp4 ASSETS: GT1's title screen assets from the Japanese-release recording (GqmWeQg4jXY).

The game blinks the entry under its cursor while the others stay lit; after Enter the others dim. So the frames
after Enter (194.2-205 s) give a plate with Quick Arcade, Replay Theater and Option dim (Gran Turismo lit, taken
dim from its blink frames before 194 s), and the frames 190.75-194.05 s give each entry lit.
Writes title_plate.webp (1280x720) and title_qa/rt/gt/op.png (each entry lit, at the rectangles below).
"""
import sys, cv2, numpy as np
from PIL import Image
V, A = sys.argv[1:3]
R = {'qa': (300, 515, 635, 562), 'rt': (683, 518, 985, 556), 'gt': (410, 566, 675, 610), 'op': (712, 568, 890, 608)}
cap = cv2.VideoCapture(V); fps = cap.get(5)
def frames(t0, t1):
    cap.set(cv2.CAP_PROP_POS_MSEC, t0 * 1000); out = []
    for i in range(int((t1 - t0) * fps)):
        ok, f = cap.read(); out.append(cv2.cvtColor(f, cv2.COLOR_BGR2RGB).astype(float))
    return out
def level(f, k):
    x0, y0, x1, y1 = R[k]; return f[y0:y1, x0:x1].max(axis=2).mean()
early = frames(190.75, 194.05); late = frames(194.2, 205.0)
plate = np.median(late, axis=0)
x0, y0, x1, y1 = R['gt']
plate[y0:y1, x0:x1] = np.median([f for f in early if level(f, 'gt') < 80], axis=0)[y0:y1, x0:x1]
Image.fromarray(np.clip(plate, 0, 255).astype(np.uint8)).save(A + '/title_plate.webp', quality=92)
for k in R:
    lit = [f for f in early if level(f, k) > 100]; x0, y0, x1, y1 = R[k]
    Image.fromarray(np.clip(np.median(lit, axis=0)[y0:y1, x0:x1], 0, 255).astype(np.uint8)).save('%s/title_%s.png' % (A, k))
