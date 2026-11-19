"""refcmp.py ref.mp4 t ours.png out.png [x0 y0 x1 y1]: the reference at t beside ours, both 1280x720."""
import sys, cv2, numpy as np
from PIL import Image
ref, t, ours, out = sys.argv[1], float(sys.argv[2]), sys.argv[3], sys.argv[4]
box = tuple(int(v) for v in sys.argv[5:9]) if len(sys.argv) > 8 else None
cap = cv2.VideoCapture(ref); cap.set(cv2.CAP_PROP_POS_MSEC, t * 1000); ok, f = cap.read()
a = Image.fromarray(cv2.cvtColor(f, cv2.COLOR_BGR2RGB)).resize((1280, 720))
b = Image.open(ours).convert('RGB').resize((1280, 720))
if box: a, b = a.crop(box), b.crop(box)
def lum(im):
    x = np.asarray(im, dtype=float); L = 0.3 * x[..., 0] + 0.59 * x[..., 1] + 0.11 * x[..., 2]
    return round(L.mean(), 1), int(np.percentile(L, 99))
d = np.abs(np.asarray(a, dtype=float) - np.asarray(b, dtype=float)).mean()
print('ref', lum(a), 'ours', lum(b), 'mean abs diff %.1f' % d)
o = Image.new('RGB', (a.width * 2, a.height)); o.paste(a, (0, 0)); o.paste(b, (a.width, 0)); o.save(out)
