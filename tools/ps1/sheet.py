import sys, cv2
from PIL import Image, ImageDraw
src, out, t0, t1, step, cols, w = sys.argv[1], sys.argv[2], float(sys.argv[3]), float(sys.argv[4]), float(sys.argv[5]), int(sys.argv[6]), int(sys.argv[7])
cap = cv2.VideoCapture(src)
print(cap.get(cv2.CAP_PROP_FPS), cap.get(3), cap.get(4), cap.get(cv2.CAP_PROP_FRAME_COUNT))
tiles = []
t = t0
while t <= t1:
    cap.set(cv2.CAP_PROP_POS_MSEC, t * 1000)
    ok, f = cap.read()
    if ok:
        im = Image.fromarray(cv2.cvtColor(f, cv2.COLOR_BGR2RGB))
        im = im.resize((w, round(w * im.height / im.width)))
        ImageDraw.Draw(im).text((4, 2), '%.2f' % t, fill=(255, 255, 0))
        tiles.append(im)
    t += step
h = tiles[0].height
rows = (len(tiles) + cols - 1) // cols
sheet = Image.new('RGB', (cols * w, rows * h))
for i, im in enumerate(tiles): sheet.paste(im, ((i % cols) * w, (i // cols) * h))
sheet.save(out)
