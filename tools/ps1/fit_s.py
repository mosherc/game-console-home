import sys, cv2, numpy as np
from scipy.optimize import minimize
cap = cv2.VideoCapture(sys.argv[1])
def frame(n):
    cap.set(cv2.CAP_PROP_POS_FRAMES, n); ok, f = cap.read(); return cv2.cvtColor(f, cv2.COLOR_BGR2RGB).astype(float)
base = np.median(np.stack([frame(n) for n in (92, 93, 94)]), axis=0)
# diamond corners from the base frame: extreme points of the non-grey mask
m = (base[..., 0] - base[..., 2]) > 80; ys, xs = np.nonzero(m)
T = (xs[ys.argmin()], ys.min()); B = (xs[ys.argmax()], ys.max()); L = (xs.min(), ys[xs.argmin()]); R = (xs.max(), ys[xs.argmax()])
print('diamond T', T, 'L', L, 'B', B, 'R', R)
cy = (T[1] + B[1]) / 2; cx = (L[0] + R[0]) / 2; print('centre', cx, cy)
row = base[int(cy)]; print('colours: corner', row[L[0] + 3].round(), 'centre', row[int(cx)].round(), 'quarter', row[int((L[0] + cx) / 2)].round())
fin = frame(121)
# triangle colour model from the final frame along y = tip row
Y, X = np.mgrid[0:720, 0:1280]
x0, x1, y0, y1 = 370, 660, 140, 460
def render(p, img):
    px, py, e, q, r, a = p
    a = min(1, max(0, a))
    out = img.copy()
    # inside the triangle tip(px,py), (e,q), (e,r)
    def side(ax, ay, bx, by): return (bx - ax) * (Y[y0:y1, x0:x1] - ay) - (by - ay) * (X[y0:y1, x0:x1] - ax)
    s1, s2, s3 = side(px, py, e, q), side(e, q, e, r), side(e, r, px, py)
    inside = ((s1 <= 0) & (s2 <= 0) & (s3 <= 0)) | ((s1 >= 0) & (s2 >= 0) & (s3 >= 0))
    k = np.clip((X[y0:y1, x0:x1] - px) / max(e - px, 1), 0, 1)[..., None]
    col = RED * (1 - k) + GOLD * k
    sub = out[y0:y1, x0:x1]; sub[inside] = sub[inside] * (1 - a) + col[inside] * a; return out
# colours of the triangle: sample the final frame at its tip and along its edge
RED = fin[279, 550].copy(); GOLD = fin[279, 636].copy(); print('tri red', RED.round(), 'gold', GOLD.round())
def err(p, img):
    return np.abs(render(p, base)[y0:y1, x0:x1] - img[y0:y1, x0:x1]).mean()
prev = np.array([L[0] + 4.0, L[1], T[0], T[1] + 4.0, B[1] - 4.0, 0.1])
res = []
for n in range(95, 123):
    img = frame(n)
    best = None
    for start in (prev, prev + [8, -4, -4, 6, -6, 0.1]):
        r = minimize(err, start, args=(img,), method='Nelder-Mead', options={'xatol': 0.2, 'fatol': 0.01, 'maxiter': 1500})
        if best is None or r.fun < best.fun: best = r
    prev = best.x
    res.append((n, best.x, best.fun, err(np.array([0, 0, 0.5, 0, 0, 0]), img)))
    print(n, ' '.join('%7.1f' % v for v in best.x), ' err %.2f (no triangle %.2f)' % (best.fun, res[-1][3]))
np.save(sys.argv[2], np.array([[n, *p, e] for n, p, e, _ in res]))
