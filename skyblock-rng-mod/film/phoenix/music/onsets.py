import numpy as np, soundfile, sys
from engine import band
x, sr = soundfile.read("phoenix.wav", always_2d=True); m = x.mean(1)
for lo, hi, name in ((30, 200, "low"), (2500, 12000, "high")):
    y = band(m[:, None], lo, hi, 2)[:, 0] ** 2
    n = int(0.006 * sr); e = np.sqrt(np.convolve(y, np.ones(n) / n, "same"))
    out = []
    for t in (0.03, 1.0, 4.0, 8.5, 9.0, 11.0, 14.0, 14.5, 15.0, 18.5, 20.5, 22.5, 26.5):
        a, b = int((t - 0.06) * sr), int((t + 0.09) * sr)
        s = e[max(0, a):b]; before = e[max(0, a):int((t - 0.015) * sr)].max() if t > 0.05 else 1e-6
        k = np.argmax(s > before + 0.4 * (s.max() - before))
        out.append(f"{t:g}: {1000 * ((max(0, a) + k) / sr - t):+.0f} ms x{s.max() / (before + 1e-9):.1f}")
    print(name, " | ".join(out))
