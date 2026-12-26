"""Is it silent, does it cry, is it silent again, and does one hear the wings beat? For every beat: how loud it is, how far it falls until the next, and when it is loudest."""
import numpy as np, soundfile
from score import ear
import film
x, sr = soundfile.read("phoenix.wav", always_2d=True)
p = (ear(x) ** 2).sum(1); n = int(0.06 * sr); p = np.convolve(p, np.ones(n) / n, "same"); l = -0.691 + 10 * np.log10(p + 1e-10)
most = lambda a, b: round(l[int(a * sr):int(b * sr)].max(), 1)
first = film.shown(film.BEATS[0]); quiet = np.nonzero(l[int(film.CRY * sr):int(first * sr)] > -45)[0] / sr + film.CRY
end = quiet[np.nonzero(np.diff(quiet, append=99) > 0.2)[0][0]]; again = first if end == quiet[-1] else quiet[quiet > end][0]
print(f"before the cry at most {most(0, film.CRY - 0.05)}, the cry {most(film.CRY, end)} until {end:.2f} s, the pause {again - end:.2f} s long and at most {most(end + 0.1, again - 0.05)}")
for a in [film.shown(b) for b in film.BEATS + [film.WINGS]]:
    s = l[int((a - 0.16) * sr):int((a + 0.30) * sr)]; k = s.argmax(); gap = l[int((a - 0.30) * sr):int((a - 0.10) * sr)].min()
    print(f"{a:5.2f}: {s.max():6.1f} at {(k / sr - 0.16) * 1000:+4.0f} ms, before it {gap:6.1f}, rises {s.max() - gap:4.1f} dB")
