import sys, subprocess, numpy as np
FF, flac, raw, restart = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
NAMES = {'Arcade': 'gt_title', 'City': 'gt_city', 'Home': 'gt_home', 'Car Wash': 'gt_carwash', 'Race': 'gt_race',
         'Aston': 'gt_dealer_aston', 'Chevy': 'gt_dealer_chevy', 'Chrysler': 'gt_dealer_chrysler', 'Honda': 'gt_dealer_honda',
         'Mazda': 'gt_dealer_mazda', 'Mitsu': 'gt_dealer_mitsu', 'Nissan': 'gt_dealer_nissan', 'Subaru': 'gt_dealer_subaru',
         'Toyota': 'gt_dealer_toyota', 'TVR': 'gt_dealer_tvr'}
SR = 48000; XF = 1.5
def pcm(p):
    r = subprocess.run([FF, '-v', 'error', '-i', p, '-ac', '2', '-ar', str(SR), '-f', 's16le', '-'], capture_output=True).stdout
    return np.frombuffer(r, dtype=np.int16).astype(np.float64).reshape(-1, 2) / 32768
for line in open(restart):
    path, anchor, period, ncc, dur = line.strip().split('|')
    name = path.split('/')[-1][:-5]; x = pcm(path); period = float(period); ncc = float(ncc)
    if ncc >= 0.97:
        out = x[:int(round(period * SR))]; how = 'exact restart at %.3f s' % period
    else:
        e = len(x) - int(10 * SR) - int(XF * SR); f = int(XF * SR)
        out = x[:e].copy(); w = np.linspace(0, 1, f)[:, None]
        out[:f] = x[:f] * w + x[e:e + f] * (1 - w); how = 'blended loop, %.1f s' % (e / SR)
    pcm16 = (np.clip(out, -1, 1) * 32767).astype(np.int16).tobytes()
    dst = '%s/%s.m4a' % (raw, NAMES[name])
    subprocess.run([FF, '-v', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '2', '-i', '-', '-c:a', 'aac', '-b:a', '160k', dst], input=pcm16, check=True)
    # seam check: RMS of the last and first 50 ms
    n = int(0.05 * SR); db = lambda a: 20 * np.log10(np.sqrt((a * a).mean()) + 1e-9)
    print('%-9s -> %-20s %s  seam %.1f / %.1f dB' % (name, NAMES[name], how, db(out[-n:]), db(out[:n])))
