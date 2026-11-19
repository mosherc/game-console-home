import sys, cv2, numpy as np
from scipy.optimize import minimize
cap = cv2.VideoCapture(sys.argv[1])
fr = []
for n in range(140, 260, 3):
    cap.set(cv2.CAP_PROP_POS_FRAMES, n); ok, f = cap.read(); fr.append(cv2.cvtColor(f, cv2.COLOR_BGR2RGB).astype(np.float32))
ref = np.mean(fr, axis=0)
x0, x1, y0, y1 = 370, 910, 140, 575
SS = 4
Ys, Xs = np.mgrid[y0 * SS:y1 * SS, x0 * SS:x1 * SS].astype(np.float32)
Ys = (Ys + 0.5) / SS; Xs = (Xs + 0.5) / SS
def lerp_ramp(k, ramp):
    k = np.clip(k, 0, 1) * (len(ramp) - 1); i = np.minimum(k.astype(int), len(ramp) - 2); f = (k - i)[..., None]
    return ramp[i] * (1 - f) + ramp[i + 1] * f
def inside(pts):
    (ax, ay), (bx, by), (cx, cy) = pts
    def s(px, py, qx, qy): return (qx - px) * (Ys - py) - (qy - py) * (Xs - px)
    a, b, c = s(ax, ay, bx, by), s(bx, by, cx, cy), s(cx, cy, ax, ay)
    return ((a <= 0) & (b <= 0) & (c <= 0)) | ((a >= 0) & (b >= 0) & (c >= 0))
sys.path.insert(0, sys.argv[2])
D = np.array(eval(open(sys.argv[3]).read().split('DIAMOND = ')[1].split(';')[0].replace('f', '').replace('{', '[').replace('}', ']')))
def ramp_of(name):
    txt = open(sys.argv[3]).read().split(name + ' = {')[1].split('};')[0]
    return np.array([[int(v) for v in c.split('(')[1].split(')')[0].split(',')] for c in txt.split('Color.rgb')[1:]], dtype=np.float32)
DR, TR = ramp_of('DIAMOND_RAMP'), ramp_of('TRIANGLE_RAMP')
T, R, B, L = D[0:2], D[2:4], D[4:6], D[6:8]; MX = (T[0] + B[0]) / 2
def render(p):
    img = np.full(Ys.shape + (3,), 180, np.float32)
    m = inside([T, B, L]); img[m] = lerp_ramp((Xs[m] - L[0]) / (MX - L[0]), DR)
    m = inside([T, R, B]); img[m] = lerp_ramp((R[0] - Xs[m]) / (R[0] - MX), DR)
    tx, ty, e, q, r, tx2, ty2, e2, q2, r2 = p
    m = inside([(tx, ty), (e, q), (e, r)]); img[m] = lerp_ramp((Xs[m] - tx) / (e - tx), TR)
    m = inside([(tx2, ty2), (e2, q2), (e2, r2)]); img[m] = lerp_ramp((tx2 - Xs[m]) / (tx2 - e2), TR)
    return img.reshape(y1 - y0, SS, x1 - x0, SS, 3).mean(axis=(1, 3))
def err(p): return np.abs(render(p) - ref[y0:y1, x0:x1]).mean()
g = np.load(sys.argv[4]); tx, ty, e, q, r = g[5:10]; cx, cy = MX, (L[1] + R[1]) / 2
p0 = np.array([tx, ty, e, q, r, 2 * cx - tx, 2 * cy - ty, 2 * cx - e, 2 * cy - q, 2 * cy - r])
print('start err %.3f' % err(p0))
res = minimize(err, p0, method='Powell', options={'xtol': 0.02, 'ftol': 1e-5, 'maxiter': 6000})
print('fit err %.3f' % res.fun); p = res.x
print('upper-left  tip (%.2f, %.2f) edge %.2f top %.2f bottom %.2f' % tuple(p[:5]))
print('lower-right tip (%.2f, %.2f) edge %.2f top %.2f bottom %.2f' % tuple(p[5:]))
print('mirror check: tip %.2f,%.2f edge %.2f top %.2f bottom %.2f' % (2 * cx - p[5] - p[0], 2 * cy - p[6] - p[1], 2 * cx - p[7] - p[2], 2 * cy - p[9] - p[3], 2 * cy - p[8] - p[4]))
np.save(sys.argv[5], p)
