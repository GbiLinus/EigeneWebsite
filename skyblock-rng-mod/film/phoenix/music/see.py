"""Shows a piece of music: spectrum over time, loudness, notes, balance of the bands."""
import sys
import numpy as np, soundfile
from PIL import Image, ImageDraw, ImageFont
from scipy import signal
path, out = sys.argv[1], sys.argv[2]
x, sr = soundfile.read(path, always_2d=True)
m = x.mean(1); dur = len(m) / sr
W = 1900
F = ImageFont.load_default(15)
marks = [(0, "Funke"), (2, "Tiefe"), (4, "Bild"), (7, "Glut"), (7.5, "Sog"), (8.5, "auf"), (9, "Ring"), (11, "frisst"), (13, "Kollaps"), (14, ""), (14.5, ""), (15, "Nova"), (16.5, ""), (18.5, "Flügel"), (20.5, "Drop"), (22.5, ""), (24.5, ""), (26.5, "weg"), (28.5, "Ende")]
# 1. spectrum with a musical scale: one row for every quarter tone from A0
hop = int(dur * sr / W)
freqs = 27.5 * 2 ** (np.arange(0, 9.2 * 24) / 24)
spec = np.zeros((len(freqs), W))
for lo, hi, n in ((0, 120, 16384), (120, 500, 8192), (500, 2000, 4096), (2000, 20000, 2048)):
    pos = np.clip((np.arange(W) + 0.5) * hop, 0, len(m) - 1).astype(int)
    pad = np.pad(m, n)
    win = np.hanning(n)
    fr = np.stack([pad[p + n - n // 2:p + n - n // 2 + n] * win for p in pos])
    s = np.abs(np.fft.rfft(fr, axis=1)) / win.sum() * 2
    fb = np.fft.rfftfreq(n, 1 / sr)
    for i, f in enumerate(freqs):
        if lo <= f < hi:
            spec[i] = s[:, max(0, int(round(f * n / sr)) - (1 if f > 3000 else 0)):int(round(f * n / sr)) + 2].max(1)
d = 20 * np.log10(spec + 1e-7) + 4.0 * np.log2(freqs / 1000)[:, None] * 0.9
v = np.clip((d + 86) / 66, 0, 1)
cm = np.array([[0, 0, 0], [40, 6, 40], [150, 24, 30], [240, 100, 20], [255, 205, 80], [255, 255, 235]], float)
k = v * 5; i = np.minimum(k.astype(int), 4); g = (k - i)[..., None]
im = (cm[i] * (1 - g) + cm[i + 1] * g).astype(np.uint8)[::-1].repeat(3, 0)
# 2. loudness over 0.1 s, left and right
L = 160
curve = np.zeros((L, W, 3), np.uint8) + 12
n = int(0.1 * sr)
e = np.sqrt(np.convolve((x ** 2).mean(1), np.ones(n) / n, "same"))[np.clip((np.arange(W) + 0.5) * hop, 0, len(m) - 1).astype(int)]
pk = np.array([np.abs(x[int(a * hop):int((a + 1) * hop)]).max() if hop else 0 for a in range(W)])
for w in range(W):
    for val, c in ((pk[w], (110, 60, 30)), (e[w], (255, 170, 60))):
        h = int(np.clip((20 * np.log10(val + 1e-6) + 60) / 60, 0, 1) * (L - 1))
        curve[L - 1 - h:, w] = c
page = Image.fromarray(np.vstack([im, curve]))
dr = ImageDraw.Draw(page)
for t, name in marks:
    a = int(t / dur * W)
    dr.line([(a, 0), (a, page.height)], fill=(120, 200, 255)); dr.text((a + 3, 2), f"{t:g} {name}", fill=(190, 230, 255), font=F)
for o in range(1, 9):
    y = int((1 - np.log2(440 * 2 ** (o - 4 - 9 / 12) / 27.5) / 9.2) * im.shape[0])
    dr.text((2, y - 8), f"C{o}", fill=(160, 160, 160), font=F); dr.line([(24, y), (W, y)], fill=(60, 60, 60))
page.save(out)
# loudness as the ear weighs it, over time
from score import moment_
lo = moment_(x, 0.4)
print("LUFS", " ".join(f"{t:g}:{lo[min(len(lo) - 1, int(t * sr))]:.0f}" for t in (0.2, 1.2, 2.2, 2.75, 3.15, 3.4, 3.7, 4.2, 5, 6, 6.8, 7.3, 7.8, 8.2, 8.47, 8.7, 9.2, 9.7, 10.3, 10.8, 11.2, 11.7, 12.3, 12.8, 13.3, 13.7, 13.9, 14.1, 14.3, 14.6, 14.8, 14.95, 15.2, 15.7, 16.3, 17, 17.7, 18.3, 18.7, 19.5, 20.7, 22, 23, 25, 26.3, 26.7, 27.5, 28.5, 29.5, 30.5)))
# 3. bands
for a, b, name in ((0, 7, "Flug"), (7, 13, "Singularität"), (13.9, 14.98, "Stille"), (15, 18.5, "Nova"), (18.5, 26.5, "Wiedergeburt"), (26.5, 30, "Ende")):
    s = m[int(a * sr):int(b * sr)]
    f, p = signal.welch(s, sr, nperseg=8192)
    row = []
    for lo, hi in ((20, 60), (60, 120), (120, 250), (250, 500), (500, 1000), (1000, 2000), (2000, 4000), (4000, 8000), (8000, 16000)):
        row.append(10 * np.log10(p[(f >= lo) & (f < hi)].sum() * (f[1] - f[0]) + 1e-12))
    c = np.corrcoef(x[int(a * sr):int(b * sr)].T)[0, 1]
    print(f"{name:13s}", " ".join(f"{v:6.1f}" for v in row), f"  L/R {c:.2f}")
print(" " * 13, "  <60    120    250    500     1k     2k     4k     8k    16k")
# 4. notes: which of the twelve are loud in every step of a second
names = "C C# D Eb E F F# G Ab A Bb B".split()
for a in [4, 5, 6, 6.5, 9.2, 10, 11, 12, 15.1, 16.6, 17.6, 18.5, 20.5, 21.5, 22.5, 24.5, 25.5, 26.6]:
    s = m[int((a + 0.05) * sr):int((a + 0.5) * sr)] * np.hanning(int((a + 0.5) * sr) - int((a + 0.05) * sr))
    sp = np.abs(np.fft.rfft(s, 1 << 17)) ** 2; fr = np.fft.rfftfreq(1 << 17, 1 / sr)
    ch = np.zeros(12)
    sel = (fr > 60) & (fr < 1500)
    np.add.at(ch, np.round(12 * np.log2(fr[sel] / 440) + 69).astype(int) % 12, sp[sel])
    ch = 10 * np.log10(ch / ch.max() + 1e-9)
    print(f"{a:5.1f}", " ".join(f"{names[j]}{ch[j]:.0f}" for j in np.argsort(-ch)[:6]), end=" | ")
print()
