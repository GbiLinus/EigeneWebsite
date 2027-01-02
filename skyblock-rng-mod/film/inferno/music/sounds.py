"""What one hears of the dice, the stone and the fire. All of it is put together out of real recordings that are in the public
domain (CC0, see recordings/README.md). The desk, and some of the recordings, are those of the Tarantula film. sounds.py
writes noises.npz; mix.py adds the music."""
import json
import os
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cues                                                              # first, so the desk works with the times of this film
sys.path.append(os.path.join(HERE, "..", "..", "tarantula", "music"))
import numpy as np
import soundfile
import noises
from cues import *
from engine import SR, band, db, shelf
from noises import N, T, Desk, loudest, shaped, start, sub, take, top

OWN = json.load(open(os.path.join(HERE, "recordings", "stretches.json")))
noises.PARTS.update(OWN)
for name in OWN:
    noises.FILES[name] = soundfile.read(os.path.join(HERE, "recordings", name + ".ogg"), dtype="float64", always_2d=True)[0]


def bed(name, much, low, high, turn=3.1):
    """A recording as a ground that goes on all the time, a little different in each ear. much: (second, LUFS) pairs."""
    x = noises.recording(name).mean(1); n = len(x); k = int(0.8 * SR); step = n - k
    def loop(first):
        out = np.zeros(N + 2 * n); at = -int(first * SR); w = np.ones(n)
        w[:k] = np.sin(np.linspace(0, np.pi / 2, k)); w[-k:] = np.cos(np.linspace(0, np.pi / 2, k))
        while at < N:
            i = max(0, at); out[i:at + n] += (x * w)[i - at:]; at += step
        return out[:N]
    y = band(np.column_stack([loop(0.4), loop(0.4 + turn)]), low, high, 1)
    m = y.mean(1, keepdims=True); y = 0.7 * m + 0.6 * (y - m)
    return y * db(-loudest(y, 1.0)) * db(np.interp(T, *zip(*much)))[:, None]


def film():
    d = Desk()
    # Silence over the lava; then something burning falls out of the sky, and a second one.
    for at, hit, side, parts in ((0.30, STRIKE, -34, (3, 0)), (0.50, STRIKE_SECOND, 32, (4, 1))):
        d.put(shaped(band(take("torch", parts[0], 0.62, fall=0.1), 70, 7000, 1), [(0, 0.0), (0.35, 0.5), (0.9, 1.0), (1.4, 0.4)]), hit - 0.06, -25.0, side, 9, 0.80)
        d.put(band(take("torch", parts[1], 0.80, fall=0.1), 90, 9000, 1), hit - 0.10, -24.0, side * 0.8, 6, top)
    d.cut(STRIKE_SECOND + 0.25, 0.25, 0.0)

    # They strike: the stone, the weight of it, and what flies off.
    for at, side, hard, k in ((STRIKE, -26, 0.0, 0), (STRIKE_SECOND, 26, -1.5, 1)):
        d.put(sub(105, 40, 0.08, 0.34), at, -18.5 + hard, side * 0.3, 2)
        d.put(band(take("cannon", 0, 0.72 + 0.06 * k, 0.0, 1.3, fall=0.7), 38, 2400, 1), at, -18.5 + hard, side * 0.5, 5, start, wide=0.007)
        d.put(take("rock", 2 * k, 0.66, fall=0.25), at, -17.0 + hard, side, 3, start)
        d.put(take("block", k, 0.60, fall=0.1), at, -18.0 + hard, side, 3, start)
        d.put(band(take("crash", 0, 0.80 + 0.08 * k, fall=0.3), 250, None, 1), at + 0.01, -23.0 + hard, side * 1.4, 4, start)
        d.put(shaped(band(take("flame", 0, 0.70), 60, 5000, 1), [(0, 1.0), (0.8, 0.8), (1.6, 0.25), (2.6, 0)]), at + 0.02, -24.0 + hard, side, 4)
    # Time slows down, and the splinters tinkle over the floor.
    d.put(shaped(band(take("stairs", 3, 0.62, fall=0.4), 300, 9000, 1), [(0, 0), (0.15, 0.7), (1.2, 1.0), (2.2, 0.3), (3.0, 0)]), 1.12, -31.0, 18, 6, wide=0.011)
    d.put(shaped(band(take("stairs", 2, 0.70, fall=0.3), 300, 9000, 1), [(0, 0), (0.1, 0.8), (1.2, 0.5), (1.7, 0)]), 0.98, -31.0, -26, 6)
    # They roll: every touch of the floor is another knock of stone on stone.
    for i, (at, side, hard) in enumerate(BOUNCES):
        much = 20 * np.log10(hard)
        d.put(band(take("brick", i % 4, 0.58 + 0.05 * (i % 3), fall=0.15), 90, 9000, 1), at, -18.5 + much, side, 3.0, start)
        d.put(band(take("thumps", i % 3, 0.55 + 0.05 * (i % 2), fall=0.2), 45, 900, 1), at, -18.5 + much, side * 0.6, 3.0, start)
        if hard > 0.45:
            d.put(sub(90, 48, 0.05, 0.16), at, -23.0 + much, side * 0.3, 2)
    for at, side, k in ((1.46, -30, 2), (1.58, 26, 0)):                  # the fire on them, as they pass
        d.put(band(take("torch", k, 0.55, fall=0.15), 90, 6000, 1), at + 0.25, -28.5, side, 4, top)
    d.cut(None)

    # One stands on its edge: stone grinds on stone, and one waits.
    grind = band(take("slabs", 0, 0.52, 0.3, 2.2), 70, 620, 3)                 # without the whistling in it
    d.put(shaped(grind, [(0, 0), (0.10, 0.55), (0.35, 0.15), (0.62, 0.45), (0.85, 0.20), (1.05, 0.55), (1.24, 0.9), (1.30, 0)]), EDGE + 0.02, -28.0, 6, 2.5)
    for i, at in enumerate((2.50, 2.585, 2.665, 2.74, 2.82, 2.90, 2.985, 3.07)):       # it trembles
        d.put(band(take("brick", (i * 3 + 1) % 4, 0.95 + 0.03 * (i % 3), fall=0.06), 300, 9000, 1), at, -33.5 + 0.4 * (i % 3), 8 - 2 * (i % 4), 2.5, start)
    for i, (at, much) in enumerate(((2.55, -28.0), (2.68, -32.0), (2.98, -26.5), (3.11, -31.0))):                 # the heart of whoever is watching
        d.put(band(take("heart", 0, 0.82, 0.0, 0.19, 0.004, 0.05) if i % 2 == 0 else take("heart", 0, 0.80, 0.26, 0.45, 0.004, 0.06), 42, 420, 1), at, much, 0, 2.5)
    d.cut(SLAP - 0.10, 0.05, 0.0, SLAP - 0.015)                          # one breath of nothing

    # It falls.
    d.put(sub(110, 44, 0.06, 0.28), SLAP, -17.5, 4, 2)
    d.put(take("block", 2, 0.56, fall=0.1), SLAP, -16.5, 8, 2.5, start)
    d.put(take("rock", 1, 0.60, fall=0.25), SLAP, -17.0, 4, 2.5, start)
    d.put(band(take("thumps", 2, 0.50, fall=0.3), 42, 900, 1), SLAP, -17.0, 0, 2.5, start)
    d.put(band(take("stairs", 1, 0.80, fall=0.1), 300, None, 1), SLAP + 0.10, -29.0, 20, 3)
    d.put(shaped(band(take("flame", 0, 0.9), 70, 6000, 1), [(0, 1.0), (0.6, 0.6), (1.4, 0)]), SLAP + 0.03, -24.0, 0, 4, wide=0.009)
    # Both of them crack, faster and faster.
    for i, (at, side, hard) in enumerate(CRACKS):
        much = 20 * np.log10(hard)
        d.put(take("rock", (0, 2, 1, 0, 2)[i], 1.05 + 0.06 * i, 0.0, 0.34, fall=0.15), at, -20.5 + much, side, 2.5, start)
        d.put(band(take("smash", 0, 1.10 + 0.06 * i, 0.0, 0.40, fall=0.2), 250, None, 1), at, -22.5 + much, -side, 2.5)
    swell = take("roar", 0, 0.80, 2.0, 2.9, rise=0.002, fall=0.02)
    d.put(shaped(band(swell, 60, 5000, 1), [(0, 0), (0.25, 0.15), (0.50, 0.6), (0.60, 1.0), (0.64, 0)]), BURST - 0.66, -22.0, 0, 3, wide=0.010)
    d.cut(BURST - 0.055, 0.03, 0.05, BURST - 0.012)

    # They burst, and the arena catches fire.
    d.put(sub(100, 36, 0.11, 0.46), BURST, -16.0, 0, 2)
    d.put(shaped(band(take("cannon", 0, 0.62, fall=1.0), 34, 5000, 1), [(0, 1), (0.8, 0.7), (2.2, 0.25), (4.0, 0.0)]), BURST, -15.5, 0, 5, start, wide=0.008)
    d.put(shaped(take("cracker", 0, 0.70, fall=0.8), [(0, 1), (0.6, 0.6), (2.0, 0.2), (3.4, 0)]), BURST, -17.0, 0, 6, start, wide=0.012)
    d.put(shaped(take("debris", 0, 0.78), [(0, 1), (0.5, 0.55), (1.5, 0.22), (3.2, 0)]), BURST - 0.01, -18.0, -6, 3, wide=0.010)
    d.put(take("smash", 0, 0.70, fall=0.5), BURST, -18.0, 12, 3)
    d.put(shaped(band(take("ignite", 0, 0.60), 45, 6000, 1), [(0, 1), (0.6, 0.8), (1.4, 0.35), (3.0, 0)]), BURST + 0.10, -18.5, 0, 4, top, 0.011)
    for late, side, k, much in ((0.34, -48, 3, -26.0), (0.47, 46, 4, -26.5), (0.60, -26, 0, -28.0), (0.72, 28, 2, -28.5)):       # the bowls catch fire, one after the other
        d.put(band(take("torch", k, 0.62, fall=0.15), 70, 7000, 1), BURST + late, much, side, 8, top)
    for late, k, side, much in ((0.55, 0, -30, -30.0), (0.95, 2, 26, -31.5), (1.40, 1, -16, -34.0)):
        d.put(band(take("stairs", k, 0.85, fall=0.3), 350, None, 1), BURST + late, much, side, 6)
    d.done()

    quiet = [(0, -60), (0.15, -40), (0.8, -37), (1.0, -45), (2.3, -41), (3.38, -38), (3.45, -70), (3.55, -44), (4.40, -42), (4.45, -70), (4.6, -46), (5.5, -38), (6.8, -38), (7.5, -44), (8.8, -75), (30, -75)]
    d.stems["lava"] = bed("lava", quiet, 45, 1400)
    fire = [(0, -75), (0.9, -75), (1.1, -38), (2.3, -36), (3.38, -33), (3.45, -70), (3.55, -32), (4.40, -28), (4.45, -70), (4.52, -40), (4.9, -24.5), (5.6, -28), (6.9, -30), (7.5, -38), (8.7, -75), (30, -75)]
    d.stems["roar"] = bed("roar", fire, 60, 4200, 3.7)
    spark = [(0, -70), (0.2, -41), (0.8, -41), (1.0, -50), (2.2, -36), (3.38, -34), (3.45, -70), (3.55, -38), (4.40, -36), (4.45, -70), (4.9, -38), (5.5, -33), (6.9, -33), (7.6, -40), (8.8, -75), (30, -75)]
    d.stems["crackle"] = bed("crackle", spark, 260, 9000, 4.3)
    return d.stems


if __name__ == "__main__":
    stems = film(); x = sum(stems.values())
    np.savez(os.path.join(HERE, "noises.npz"), **{k: v.astype(np.float32) for k, v in stems.items()})
    print("noises: peak %.1f dB, " % (20 * np.log10(np.abs(x).max())), " ".join("%s %.1f" % (k, loudest(v, 0.4)) for k, v in stems.items()))
    if "wav" in sys.argv:
        soundfile.write(os.path.join(HERE, "noises.wav"), np.clip(x, -1, 1), SR, subtype="PCM_16")
