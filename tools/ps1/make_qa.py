"""make_qa.py GT1.mp4 ASSETS: Quick Arcade's backdrop and header bands from the recording (GqmWeQg4jXY).

The menu (612-614.5 s) and the difficulty screen (619.6-621.4 s) show the same race photo under different
overlays: each pixel comes from whichever frame shows it bare, and the rest (where both cover it) is inpainted.
The top band and heading are the menu's own. Writes qa_menu_bg.webp, qa_head_machine.png, qa_head_course.png.
"""
import sys, cv2, numpy as np
from PIL import Image
V, A = sys.argv[1:3]
cap = cv2.VideoCapture(V); fps = cap.get(5)
def avg(t0, t1, rgb=False):
    cap.set(cv2.CAP_PROP_POS_MSEC, t0 * 1000); fs = []
    for i in range(int((t1 - t0) * fps)):
        ok, f = cap.read(); fs.append((cv2.cvtColor(f, cv2.COLOR_BGR2RGB) if rgb else f).astype(np.float32))
    return np.median(fs, axis=0)
menu = avg(612.0, 614.5); diff = avg(619.6, 621.4)
H, W = 720, 1280
hsv = cv2.cvtColor(menu.astype(np.uint8), cv2.COLOR_BGR2HSV)
g = (hsv[..., 2] > 140) & (hsv[..., 1] < 70); g[:, :330] = False; g[:, 960:] = False; g[:160] = False
rows = np.nonzero(g.sum(axis=1) > 6)[0]; groups = np.split(rows, np.nonzero(np.diff(rows) > 4)[0] + 1)
text = np.zeros((H, W), bool)
for gr in groups:
    cols = np.nonzero(g[gr[0]:gr[-1] + 1].any(axis=0))[0]
    text[gr[0] - 8:gr[-1] + 8, cols.min() - 8:cols.max() + 8] = True
squares = np.zeros((H, W), bool); squares[175:622, 240:302] = True
bars = np.zeros((H, W), bool); bars[258:542, 270:1024] = True
out = diff.copy(); m = bars & ~text & ~squares; out[m] = menu[m]
hole = (bars & (text | squares)).astype(np.uint8) * 255
a = cv2.inpaint(np.clip(out, 0, 255).astype(np.uint8), hole, 9, cv2.INPAINT_TELEA)
blur = cv2.GaussianBlur(a, (0, 0), 3); k = cv2.GaussianBlur(hole.astype(np.float32) / 255, (0, 0), 4)[..., None]
a = (a * (1 - k) + blur * k)
a[:150] = menu[:150]
Image.fromarray(cv2.cvtColor(np.clip(a, 0, 255).astype(np.uint8), cv2.COLOR_BGR2RGB)).save(A + '/qa_menu_bg.webp', quality=90)
for name, (t0, t1) in (('qa_head_machine', (639.0, 641.5)), ('qa_head_course', (674.0, 676.5))):
    Image.fromarray(np.clip(avg(t0, t1, True)[0:130, 78:1212], 0, 255).astype(np.uint8)).save('%s/%s.png' % (A, name))
