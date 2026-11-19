import sys, cv2, numpy as np
src = sys.argv[1]
cap = cv2.VideoCapture(src); fps = cap.get(cv2.CAP_PROP_FPS)
rows = []; i = 0
while True:
    ok, f = cap.read()
    if not ok: break
    f = cv2.resize(f, (320, 240)).astype(int); b, g, r = f[..., 0], f[..., 1], f[..., 2]
    L = (0.3*r + 0.59*g + 0.11*b)
    white = (L > 200).mean()
    orange = ((r > 200) & (g > 60) & (g < 210) & (b < 90)).mean()
    blue = ((b > 90) & (r < 60) & (g < 90)).mean()
    red = ((r > 170) & (g < 60) & (b < 60)).mean()
    rows.append((i / fps, L.mean(), white, orange, blue, red)); i += 1
prev = None
for t, m, w, o, bl, rd in rows:
    key = (round(m / 4), round(w * 25), round(o * 200), round(bl * 400), round(rd * 200))
    if key != prev:
        print('%6.3f  L%6.1f  white%5.2f  orange%6.4f  blue%6.4f  red%6.4f' % (t, m, w, o, bl, rd))
        prev = key
print('fps', fps, 'frames', len(rows))
