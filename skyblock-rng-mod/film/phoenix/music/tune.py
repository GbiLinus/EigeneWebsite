"""Is the theme what one hears? For every long note of the theme: the strongest pitches of the mix by harmonic sum."""
import numpy as np, soundfile
from score import THEME_MINOR, THEME_MAJOR
from engine import midi
x, sr = soundfile.read("phoenix.wav", always_2d=True); m = x.mean(1)
names = "C C# D Eb E F F# G Ab A Bb B".split()
hit = far = 0
for title, theme in (("minor", THEME_MINOR), ("major", THEME_MAJOR)):
    line = []
    for at, long, n in theme:
        if long < 0.2 or at > 28.0: continue
        a, b = int((at + 0.04) * sr), int((at + min(long, 0.9)) * sr)
        s = m[a:b] * np.hanning(b - a); N = 1 << 17
        S = np.abs(np.fft.rfft(s, N)); f = np.fft.rfftfreq(N, 1 / sr)
        sal = {}
        for p in range(52, 85):
            h = 440 * 2 ** ((p - 69) / 12)
            v = 0
            for k in range(1, 7):
                lo, hi = np.searchsorted(f, [h * k * 0.985, h * k * 1.015])
                v += (S[lo:hi].max() / (np.sqrt((S[np.searchsorted(f, h * k * 0.8):np.searchsorted(f, h * k * 1.25)] ** 2).mean()) + 1e-9)) * (0.8 ** (k - 1)) * np.log1p(S[lo:hi].max())
            sal[p] = v
        order = sorted(sal, key=lambda p: -sal[p])
        pc = [names[p % 12] for p in order[:3]]
        want = names[midi(n) % 12]
        ok = want in pc; hit += ok; far += 1
        line.append(f"{at:g}:{n}{'' if ok else '!'}({','.join(pc)})")
    print(title, " ".join(line))
print(hit, "of", far, "notes of the theme are among the three strongest pitches")
