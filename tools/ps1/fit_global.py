import sys, cv2, numpy as np
from scipy.optimize import minimize
cap = cv2.VideoCapture(sys.argv[1])
def frame(n):
    cap.set(cv2.CAP_PROP_POS_FRAMES, n); ok, f = cap.read(); return cv2.cvtColor(f, cv2.COLOR_BGR2RGB).astype(np.float32)
x0, x1, y0, y1 = 370, 660, 140, 460
base = np.median(np.stack([frame(n) for n in (92, 93, 94)]), axis=0)[y0:y1, x0:x1]
F = list(range(95, 123)); imgs = [frame(n)[y0:y1, x0:x1] for n in F]
fin = frame(121)
RED = fin[279, 550].copy(); GOLD = fin[279, 636].copy()
Y, X = np.mgrid[y0:y1, x0:x1].astype(np.float32)
def tri(px, py, e, q, r):
    def side(ax, ay, bx, by): return (bx - ax) * (Y - ay) - (by - ay) * (X - ax)
    s1, s2, s3 = side(px, py, e, q), side(e, q, e, r), side(e, r, px, py)
    return ((s1 <= 0) & (s2 <= 0) & (s3 <= 0)) | ((s1 >= 0) & (s2 >= 0) & (s3 >= 0))
def render(v, a):
    px, py, e, q, r = v; m = tri(px, py, e, q, r)
    k = np.clip((X - px) / max(e - px, 1), 0, 1)[..., None]; col = RED * (1 - k) + GOLD * k
    out = base.copy(); out[m] = out[m] * (1 - a) + col[m] * a; return out
def params(p, n):
    v0, v1 = p[0:5], p[5:10]; fa, fb, a0, a1 = p[10], p[11], p[12], p[13]
    u = np.clip((n - fa) / (fb - fa), 0, 1)
    a = np.clip((n - a0) / max(a1 - a0, 0.1), 0, 1)
    return v0 + (v1 - v0) * u, a
def total(p):
    return sum(np.abs(render(*params(p, n)) - im).mean() for n, im in zip(F, imgs)) / len(F)
p0 = np.array([452, 318, 600, 192, 560, 543.5, 279, 640, 199.5, 360, 99, 121, 94.5, 100], dtype=float)
r = minimize(total, p0, method='Powell', options={'xtol': 0.05, 'ftol': 1e-4, 'maxiter': 20000})
p = r.x; print('mean err %.3f' % r.fun)
print('start tip (%.1f, %.1f) edge x %.1f top %.1f bottom %.1f' % tuple(p[0:5]))
print('end   tip (%.1f, %.1f) edge x %.1f top %.1f bottom %.1f' % tuple(p[5:10]))
print('moves frames %.2f -> %.2f   opacity frames %.2f -> %.2f' % tuple(p[10:14]))
print('per frame', ' '.join('%d:%.2f' % (n, np.abs(render(*params(p, n)) - im).mean()) for n, im in zip(F, imgs)))
np.save(sys.argv[2], p)
