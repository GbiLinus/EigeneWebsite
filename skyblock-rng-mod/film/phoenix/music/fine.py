"""How loud the finished music is, twenty times a second, in windows of a tenth of a second: short enough to show the silence."""
import json, numpy as np, soundfile as sf
from score import ear
x, sr = sf.read("phoenix.wav")
p = (ear(x) ** 2).sum(1)
n = int(0.1 * sr); w = np.hanning(n); w /= w.sum()
p = np.convolve(p, w, "same")
step = sr // 20
out = [round(float(-0.691 + 10 * np.log10(p[i] + 1e-9)), 1) for i in range(0, 31 * sr, step)]
json.dump(out, open("fine.json", "w"))
print(x.shape, len(out), "silence 13.75-14.1", out[275:283], "14.2-15.0", out[284:301], "max", max(out))
