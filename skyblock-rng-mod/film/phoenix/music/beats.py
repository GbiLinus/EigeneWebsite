"""Does one hear the wings beat? For every beat: how loud it is, how far it falls until the next, and when it is loudest."""
import numpy as np, soundfile
from score import ear
import film
x, sr = soundfile.read("phoenix.wav", always_2d=True)
p = (ear(x) ** 2).sum(1); n = int(0.06 * sr); p = np.convolve(p, np.ones(n) / n, "same"); l = -0.691 + 10 * np.log10(p + 1e-10)
print("before the first beat at most", round(l[:int(1.6 * sr)].max(), 1))
for a in film.BEATS + [film.WINGS]:
    s = l[int((a - 0.16) * sr):int((a + 0.30) * sr)]; k = s.argmax(); gap = l[int((a - 0.30) * sr):int((a - 0.10) * sr)].min()
    print(f"{a:5.2f}: {s.max():6.1f} at {(k / sr - 0.16) * 1000:+4.0f} ms, before it {gap:6.1f}, rises {s.max() - gap:4.1f} dB")
