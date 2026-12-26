"""Rough sound for the draft, made of numbers only: sound.py <out.wav>"""
import sys

import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, fftconvolve, sosfilt

from cocoon import BURST, CURL, DOWN, END, EYES, HANG, HIT, SNAPS, WATCH

SR = 48000
N = int((END + .1) * SR); mix = np.zeros((N, 2)); wet = np.zeros((N, 2)); r = np.random.default_rng(1)
def T(d): return np.arange(int(d * SR)) / SR
def noise(d): return r.normal(size=int(d * SR))
def band(x, lo, hi): return sosfilt(butter(2, [lo / (SR / 2), min(.99, hi / (SR / 2))], "band", output="sos"), x)
def low(x, f): return sosfilt(butter(2, f / (SR / 2), output="sos"), x)
def put(x, at, gain=1.0, pan=0.0, room=.25):
    i = int(at * SR); x = x[max(0, -i):]; i = max(0, i); x = x[:N - i] * gain; both = np.stack([x * np.sqrt((1 - pan) / 2), x * np.sqrt((1 + pan) / 2)], 1)
    mix[i:i + len(x)] += both; wet[i:i + len(x)] += both * room
def sweep(f): return np.sin(2 * np.pi * np.cumsum(f) / SR)

t = T(END); swell = np.interp(t, [0, 1.5, HIT, HIT + .1, HANG, BURST - .1, BURST, BURST + .3, END - .5, END], [0, .5, 1, .25, .4, 1.1, .2, .5, .4, 0])
put(sum(np.sin(2 * np.pi * f * t + np.sin(t * k)) for f, k in ((41.2, .7), (61.8, .5), (82.7, .9))) * .10 * swell + low(noise(END), 160) * .25 * swell, 0, .8)
put(band(noise(END), 300, 900) * .05 * swell * (1 + .6 * np.sin(t * 1.3)), 0, 1, 0, .6)
for p, on, s in WATCH:                                             # the eyes open
    d = T(.05); put((np.sin(2 * np.pi * (1500 + 900 * s) * d) + .6 * band(noise(.05), 2500, 7000)) * np.exp(-d * 110), on, .10, np.clip(p[0] / 8, -.9, .9), .9)
for a in np.arange(DOWN - .4, HIT, .043):                          # legs and mandibles
    d = T(.02); put(band(noise(.02), 1800, 6000) * np.exp(-d * 260), a + r.random() * .02, .16 * r.random(), r.uniform(-.7, .7), .5)
d = T(1.0); put(band(noise(1.0), 700, 2600) * np.interp(d, [0, .15, .55, 1], [0, 1, .5, 0]), DOWN - .1, .22, 0, .4); put(sweep(np.interp(d, [0, .5, 1], [95, 48, 40])) * np.interp(d, [0, .3, .5, 1], [0, .4, 1, 0]), DOWN - .1, .55)
d = T(.75); put(low(np.tanh(3 * sweep(170 + 60 * np.sin(2 * np.pi * 23 * d) - 90 * d) + noise(.75) * .9), 2200) * np.interp(d, [0, .08, .5, .75], [0, 1, .7, 0]), 2.85, .20, 0, .6)
d = T(.24); put(band(noise(.24), 1200, 7000) * np.interp(d, [0, .16, .24], [0, 1, 0]) ** 2, HIT - .16, .40, -.2)   # the blow
d = T(.9); put(sweep(38 + 120 * np.exp(-d * 22)) * np.exp(-d * 5), HIT, 1.0); put(noise(.9) * np.exp(-d * 28), HIT, .35); put(sum(np.sin(2 * np.pi * f * d) for f in (1870, 2690, 3940)) * np.exp(-d * 9), HIT, .045, .2, .9)
d = T(.7); put(sweep(1500 * np.exp(-d * 1.6) + 260 * np.sin(2 * np.pi * 31 * d)) * np.exp(-d * 4) + band(noise(.7), 900, 3000) * np.exp(-d * 6) * .5, HIT + .10, .12, 0, .9)
d = T(.6); put(sweep(32 + 70 * np.exp(-d * 25)) * np.exp(-d * 7) + low(noise(.6), 500) * np.exp(-d * 16) * .8, CURL + .80, .8, .25)
for k in range(12): d = T(.03); put(band(noise(.03), 500, 2500) * np.exp(-d * 140), CURL + .85 + .04 * k + r.random() * .03, .25 * .85 ** k, .3)
d = T(.8); put(band(noise(.8), 600, 2200) * np.interp(d, [0, .1, .4, .8], [0, 1, .4, 0]), HANG - .05, .20, 0, .4)     # the cocoon comes down
for a, f in ((HANG + .45, 210), (HANG + .95, 180)): d = T(.4); put(band(np.sign(sweep(f + 40 * np.sin(d * 9))) * (r.random(len(d)) < .5), 300, 1800) * np.interp(d, [0, .1, .4], [0, 1, 0]), a, .14, .1, .5)
beats = [HANG + .35]                                               # a heart that beats faster and faster
while beats[-1] < BURST - .25: beats.append(beats[-1] + np.interp(beats[-1], [HANG, BURST], [.95, .22]))
for a in beats:
    for g, v in ((0, 1), (.13, .6)): d = T(.22); put(sweep(44 + 34 * np.exp(-d * 30)) * np.exp(-d * 17), a + g, .70 * v * np.interp(a, [HANG, BURST], [.6, 1.1]))
for k, a in enumerate(SNAPS):                                      # threads snap
    d = T(.45); put(noise(.45) * np.exp(-d * 95), a, .40, (-1) ** k * .3); f = 520 * 1.19 ** k; put(sweep(f * (1 + .25 * np.exp(-d * 30))) * np.exp(-d * 13) + .4 * np.sin(2 * np.pi * f * 2.01 * d) * np.exp(-d * 20), a, .16, (-1) ** k * .3, .8)
d = T(1.6); put(band(noise(1.6), 400, 5000) * (d / 1.6) ** 3, BURST - 1.6, .28, 0, .4); put(sweep(np.linspace(110, 440, len(d))) * (d / 1.6) ** 3, BURST - 1.6, .12)
d = T(2.0); put(sweep(34 + 110 * np.exp(-d * 14)) * np.exp(-d * 2.6), BURST, 1.1); put(noise(2.0) * np.exp(-d * 9), BURST, .42, 0, .5)
for k in range(40): d = T(.02); put(band(noise(.02), 1500, 6000) * np.exp(-d * 200), BURST + .12 + 1.1 * r.random() ** 1.5, .16 * r.random(), r.uniform(-.8, .8), .4)
d = T(END - BURST); env = np.minimum(1, d / .25) * np.exp(-d * .55)
for f, p in ((146.8, 0), (220, -.4), (293.7, .4), (370, -.2), (440, .2), (587.3, 0)): put(sum(np.sin(2 * np.pi * f * k * (1 + .002 * np.sin(5 * d)) * d) / k ** 1.8 for k in (1, 2, 3, 4)) * env, BURST + .02, .055, p, .6)
for k, f in enumerate((587.3, 740, 880, 1174.7, 1480)): d = T(1.6); put((np.sin(2 * np.pi * f * d) + .35 * np.sin(2 * np.pi * f * 2.76 * d) * np.exp(-d * 6)) * np.exp(-d * 3.4), 8.9 + .09 * k, .11, -.5 + .25 * k, .9)

d = T(1.8); room = np.stack([low(r.normal(size=len(d)), 4200) * np.exp(-d * 3.6) for _ in (0, 1)], 1); room /= np.sqrt((room ** 2).sum(0))
mix += np.stack([fftconvolve(wet[:, k], room[:, k])[:N] for k in (0, 1)], 1) * .9
mix = np.tanh(mix / np.abs(mix).max() * 1.9); mix *= .89 / np.abs(mix).max()
mix[-int(.35 * SR):] *= np.linspace(1, 0, int(.35 * SR))[:, None]
wavfile.write(sys.argv[1], SR, (mix * 32767).astype(np.int16))
