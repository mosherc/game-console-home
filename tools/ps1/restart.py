import sys, subprocess, numpy as np, glob
from scipy.signal import fftconvolve
FF = sys.argv[1]
def pcm(p, sr):
    raw = subprocess.run([FF, '-v', 'error', '-i', p, '-ac', '1', '-ar', str(sr), '-f', 's16le', '-'], capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.int16).astype(np.float64) / 32768
def search(x, ref, lo, sr):
    """Normalised cross-correlation of ref against x from lo onwards; returns (time of best match, ncc)."""
    n = len(ref); r0 = ref - ref.mean(); hay = x[lo:]
    c = fftconvolve(hay, r0[::-1], 'valid')
    e = np.sqrt(np.maximum(fftconvolve(hay * hay, np.ones(n), 'valid') - fftconvolve(hay, np.ones(n), 'valid') ** 2 / n, 1e-12)) * np.sqrt((r0 ** 2).sum())
    r = c / e; k = int(np.argmax(r)); return (lo + k) / sr, float(r[k])
for p in sorted(glob.glob(sys.argv[2] + '/*.flac')):
    sr = 8000; x = pcm(p, sr); best = None
    for a in (0.5, 2.0, 5.0, 10.0):
        ref = x[int(a * sr):int((a + 3) * sr)]
        t, c = search(x, ref, int((a + 6) * sr), sr)
        if best is None or c > best[2]: best = (a, t - a, c)
    print('%s|%.3f|%.3f|%.3f|%.1f' % (p, best[0], best[1], best[2], len(x) / sr))
