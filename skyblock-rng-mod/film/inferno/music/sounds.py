"""What one hears of the dice, the stone and the fire. All of it is put together out of real recordings that are in the public
domain (CC0, see recordings/README.md). The desk, and some of the recordings, are those of the Tarantula film. sounds.py
writes noises_<film>.npz; mix.py adds the music. Which film: see cues.py."""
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


def falling(d, die, side, parts, seen=0.0):
    """Something burning falls out of the sky. seen: nothing of it is heard before."""
    hit = STRIKES[die]; early = max(0.01, seen - hit + 0.86)
    rise = [(0, 0.0), (0.35, 0.5), (0.9, 1.0), (1.4, 0.4)] if not seen else [(0, 0.0), (early, 0.0), (early + 0.2, 0.6), (0.9, 1.0), (1.4, 0.4)]
    d.put(shaped(band(take("torch", parts[0], 0.62, fall=0.1), 70, 7000, 1), rise), hit - 0.06, -25.0, side, 9, 0.80)
    d.put(band(take("torch", parts[1], 0.80, fall=0.1), 90, 9000, 1), hit - 0.10, -24.0, side * 0.8, 6, top)


def strikes(d, at, side, hard, k):
    """It strikes: the stone, the weight of it, and what flies off. hard: louder or quieter, in decibels."""
    d.put(sub(105, 40, 0.08, 0.34), at, -18.5 + hard, side * 0.3, 2)
    d.put(band(take("cannon", 0, 0.72 + 0.06 * k, 0.0, 1.3, fall=0.7), 38, 2400, 1), at, -18.5 + hard, side * 0.5, 5, start, wide=0.007)
    d.put(take("rock", 2 * (k % 2), 0.66, fall=0.25), at, -17.0 + hard, side, 3, start)
    d.put(take("block", k % 2, 0.60, fall=0.1), at, -18.0 + hard, side, 3, start)
    d.put(band(take("crash", 0, 0.80 + 0.08 * k, fall=0.3), 250, None, 1), at + 0.01, -23.0 + hard, side * 1.4, 4, start)
    d.put(shaped(band(take("flame", 0, 0.70), 60, 5000, 1), [(0, 1.0), (0.8, 0.8), (1.6, 0.25), (2.6, 0)]), at + 0.02, -24.0 + hard, side, 4)


def rolls(d, die, side):
    """Every touch of the floor is another knock of stone on stone."""
    for i, at in enumerate(touches(die) + [STANDS[die]]):
        hard = (0.8, 0.5, 0.4)[i]; much = 20 * np.log10(hard); turn = side * (1.0 - 0.3 * i); i += die
        d.put(band(take("brick", i % 4, 0.58 + 0.05 * (i % 3), fall=0.15), 90, 9000, 1), at, -18.5 + much, turn, 3.0, start)
        d.put(band(take("thumps", i % 3, 0.55 + 0.05 * (i % 2), fall=0.2), 45, 900, 1), at, -18.5 + much, turn * 0.6, 3.0, start)
        if hard > 0.45:
            d.put(sub(90, 48, 0.05, 0.16), at, -23.0 + much, turn * 0.3, 2)


def beat(d, at, much, second=True):
    """The heart of whoever is watching."""
    d.put(band(take("heart", 0, 0.82, 0.0, 0.19, 0.004, 0.05), 42, 420, 1), at, much, 0, 2.5)
    if second:
        d.put(band(take("heart", 0, 0.80, 0.26, 0.45, 0.004, 0.06), 42, 420, 1), at + 0.13, much - 4.0, 0, 2.5)


def edge(d, die, side):
    """It stands on its edge: stone grinds on stone, and one waits. Then one breath of nothing."""
    at, falls = STANDS[die], FALLS[die]
    grind = band(take("slabs", 0, 0.52, 0.3, 2.2), 70, 620, 3)                 # without the whistling in it
    d.put(shaped(grind, [(0, 0), (0.10, 0.55), (0.35, 0.15), (0.60, 0.45), (0.80, 0.20), (0.98, 0.55), (1.16, 0.9), (1.20, 0)]), at + 0.02, -28.0, side, 2.5)
    for i, late in enumerate((0.25, 0.33, 0.41, 0.48, 0.56, 0.64, 0.72, 0.80)):       # it trembles
        d.put(band(take("brick", (i * 3 + 1) % 4, 0.95 + 0.03 * (i % 3), fall=0.06), 300, 9000, 1), at + late, -33.5 + 0.4 * (i % 3), side + 2 - 2 * (i % 4), 2.5, start)
    beat(d, at + 0.30, -28.0); beat(d, at + 0.72, -26.5)
    d.cut(falls - 0.10, 0.05, 0.0, falls - 0.015)


def falls(d, die, side, hard=0.0):
    """It falls flat."""
    at = FALLS[die]
    d.put(sub(110, 44, 0.06, 0.28), at, -17.5 + hard, side * 0.5, 2)
    d.put(take("block", 2, 0.56, fall=0.1), at, -16.5 + hard, side, 2.5, start)
    d.put(take("rock", 1, 0.60, fall=0.25), at, -17.0 + hard, side * 0.5, 2.5, start)
    d.put(band(take("thumps", 2, 0.50, fall=0.3), 42, 900, 1), at, -17.0 + hard, 0, 2.5, start)
    d.put(band(take("stairs", 1, 0.80, fall=0.1), 300, None, 1), at + 0.10, -29.0 + hard, side * 2, 3)
    d.put(shaped(band(take("flame", 0, 0.9), 70, 6000, 1), [(0, 1.0), (0.6, 0.6), (1.4, 0)]), at + 0.03, -24.0 + hard, 0, 4, wide=0.009)


def waiting(d):
    """A six lies there. The air draws in, as if something came: it does, or it lets go again."""
    first = ASK + (0.55 if SIZE == 3 else 0.02); until = CALL or 4.62
    swell = take("roar", 0, 0.62, 0.6, 2.9, rise=0.2, fall=0.1)
    # The same until the sky opens, so nobody can hear it before.
    w = [(0, 0), (0.15, 0.10), (0.45, 0.45), (0.85, 1.0), (1.00, 0.55), (1.20, 0.0)]
    d.put(shaped(band(swell, 60, 2600, 1), w), first, -27.5, 0, 6, wide=0.011)
    at, much = first - 0.02, -27.0
    while at < until - 0.10:
        beat(d, at, much); at += 0.46; much += 1.0
    if CALL:
        d.cut(CALL, 0.05, 0.0, CALL)


def seventh(d):
    """A seventh eye burns its way out of the die: the stone gives way, and the fire comes through."""
    d.put(sub(92, 33, 0.10, 0.55), ASK, -17.0, 0, 2)
    d.put(shaped(band(take("ignite", 0, 0.72), 45, 7000, 1), [(0, 1), (0.5, 0.7), (1.1, 0.25), (2.0, 0)]), ASK, -18.0, -6, 3, top, 0.010)
    d.put(take("rock", 2, 0.72, 0.0, 0.6, fall=0.3), ASK, -18.0, 6, 2.5, start)
    d.put(shaped(take("cracker", 0, 0.95, fall=0.5), [(0, 1), (0.4, 0.45), (1.2, 0)]), ASK + 0.01, -23.5, 14, 3, start, wide=0.010)
    d.put(band(take("smash", 0, 0.95, 0.0, 0.5, fall=0.25), 250, None, 1), ASK + 0.02, -23.0, -16, 3)


def third(d):
    """The last one does not wait: it comes down between the others, rolls over once and lies."""
    falling(d, 2, 0, (2, 1), FALLS[1] + 0.20)
    strikes(d, STRIKES[2], 0, 0.5, 2)
    rolls(d, 2, -10)
    falls(d, 2, 0, 1.0)


def bursts(d):
    """All of them crack, faster and faster. Then they burst, and the arena catches fire."""
    for i, (at, side, hard) in enumerate(CRACKS):
        much = 20 * np.log10(hard) + (-3.0, -1.0, 0.0, 1.0)[SIZE]
        d.put(take("rock", (0, 2, 1, 0, 2)[i], 1.05 + 0.06 * i, 0.0, 0.34, fall=0.15), at, -20.5 + much, side, 2.5, start)
        d.put(band(take("smash", 0, 1.10 + 0.06 * i, 0.0, 0.40, fall=0.2), 250, None, 1), at, -22.5 + much, -side, 2.5)
    swell = take("roar", 0, 0.80, 2.0, 2.9, rise=0.002, fall=0.02)
    d.put(shaped(band(swell, 60, 5000, 1), [(0, 0), (0.25, 0.15), (0.50, 0.6), (0.60, 1.0), (0.64, 0)]), BURST - 0.66, -22.0 + (-5.0, -2.0, 0.0, 1.0)[SIZE], 0, 3, wide=0.010)
    d.cut(BURST - 0.055, 0.03, 0.05, BURST - 0.012)

    less = (-5.0, -2.5, 0.0, 1.0)[SIZE]
    d.put(sub(100, 36, 0.11, 0.46), BURST, -16.0 + less, 0, 2)
    d.put(shaped(band(take("cannon", 0, 0.62, fall=1.0), 34, 5000, 1), [(0, 1), (0.8, 0.7), (2.2, 0.25), (4.0, 0.0)]), BURST, -15.5 + less, 0, 5, start, wide=0.008)
    if SIZE:
        d.put(shaped(take("cracker", 0, 0.70, fall=0.8), [(0, 1), (0.6, 0.6), (2.0, 0.2), (3.4, 0)]), BURST, -17.0 + less, 0, 6, start, wide=0.012)
    if SIZE == 3:                                                        # and once more, deeper
        d.put(shaped(band(take("cannon", 0, 0.48, fall=1.0), 30, 3000, 1), [(0, 1), (1.0, 0.7), (2.6, 0.25), (4.4, 0.0)]), BURST + 0.16, -17.0, 0, 7, start, wide=0.012)
    d.put(shaped(take("debris", 0, 0.78), [(0, 1), (0.5, 0.55), (1.5, 0.22), (3.2, 0)]), BURST - 0.01, -18.0 + less, -6, 3, wide=0.010)
    d.put(take("smash", 0, 0.70, fall=0.5), BURST, -18.0 + less * 0.5, 12, 3)
    d.put(shaped(band(take("ignite", 0, 0.60), 45, 6000, 1), [(0, 1), (0.6, 0.8), (1.4, 0.35), (3.0, 0)]), BURST + 0.10, -18.5 + less, 0, 4, top, 0.011)
    bowls = ((0.34, -48, 3, -26.0), (0.47, 46, 4, -26.5), (0.60, -26, 0, -28.0), (0.72, 28, 2, -28.5))
    for late, side, k, much in bowls[:(2, 3, 4, 4)[SIZE]]:                # the bowls catch fire, one after the other
        d.put(band(take("torch", k, 0.62, fall=0.15), 70, 7000, 1), BURST + late, much + less * 0.5, side, 8, top)
    for late, k, side, much in ((0.55, 0, -30, -30.0), (0.95, 2, 26, -31.5), (1.40, 1, -16, -34.0)):
        d.put(band(take("stairs", k, 0.85, fall=0.3), 350, None, 1), BURST + late, much, side, 6)
    d.done()


def film():
    d = Desk()
    # Silence over the lava; then something burning falls out of the sky.
    falling(d, 0, -34, (3, 0))
    d.cut(STRIKES[0] + 0.25, 0.25, 0.0)
    for die in range(min(2, DICE)):
        side = (-26, 26)[die]
        if die:
            falling(d, 1, 32, (4, 1), CALL)
            d.cut(STRIKES[1] + 0.25, 0.25, 0.0)
        strikes(d, STRIKES[die], side, 0.0, die)
        # Time slows down, and the splinters tinkle over the floor.
        d.put(shaped(band(take("stairs", 3, 0.62, fall=0.4), 300, 9000, 1), [(0, 0), (0.15, 0.7), (1.0, 1.0), (1.9, 0.3), (2.6, 0)]), STRIKES[die] + 0.16, -31.0, -side, 6, wide=0.011)
        rolls(d, die, side)
        d.put(band(take("torch", (2, 0)[die], 0.55, fall=0.15), 90, 6000, 1), STRIKES[die] + 0.84, -28.5, side, 4, top)      # the fire on it, as it passes
        edge(d, die, side * 0.25)
        falls(d, die, side * 0.3)
        if die == 0 and SIZE:
            if SIZE == 3:
                seventh(d)
            waiting(d)
    if DICE > 2:
        third(d)
    bursts(d)

    def line(rest, *more):
        """How loud a ground is: what every die does with it, and the end."""
        points = []
        for die in range(DICE):
            points += [(a, b) for a, b in rest(die)]
        points += list(more); points.sort(); return points + [(60, -75)]
    def holds(die, level, most, low):
        """After a strike it is low, then it grows until the breath before the fall."""
        if die == 2:
            return [(STRIKES[2], level)]
        return [(STRIKES[die] + 0.15, low), (STANDS[die] + 0.06, level), (FALLS[die] - 0.14, most), (FALLS[die] - 0.07, -70), (FALLS[die] + 0.03, low + 1)]
    wait = [(ASK, -41), (4.1, -38)] if SIZE else []
    d.stems["lava"] = bed("lava", line(lambda die: holds(die, -41, -38, -45), (0, -60), (0.15, -40), (0.8, -37), *wait, (BURST - 0.10, -42), (BURST - 0.05, -70), (BURST + 0.10, -46), (BURST + 1.0, -38), (LEAVE - 0.3, -38), (END - 0.1, -44), (END + 1.2, -75)), 45, 1400)
    less = (-5.0, -2.0, 0.0, 1.0)[SIZE]
    wait = [(ASK + 0.1, -36), (4.1, -34)] if SIZE else []
    d.stems["roar"] = bed("roar", line(lambda die: holds(die, -36, -33, -38), (0, -75), (0.9, -75), *wait, (BURST - 0.10, -28 + less), (BURST - 0.05, -70), (BURST + 0.02, -40), (BURST + 0.4, -24.5 + less), (BURST + 1.1, -28 + less), (LEAVE - 0.2, -30 + less), (END - 0.1, -38), (END + 1.1, -75)), 60, 4200, 3.7)
    wait = [(ASK + 0.1, -38), (4.1, -35)] if SIZE else []
    d.stems["crackle"] = bed("crackle", line(lambda die: holds(die, -36, -34, -46), (0, -70), (0.2, -41), (0.8, -41), *wait, (BURST - 0.10, -36), (BURST - 0.05, -70), (BURST + 0.4, -38), (BURST + 1.0, -33), (LEAVE - 0.2, -33), (END, -40), (END + 1.2, -75)), 260, 9000, 4.3)
    return d.stems


if __name__ == "__main__":
    stems = film(); x = sum(stems.values())
    np.savez(os.path.join(HERE, "noises_" + COURSE + ".npz"), **{k: v.astype(np.float32) for k, v in stems.items()})
    print(COURSE, "noises: peak %.1f dB, " % (20 * np.log10(np.abs(x).max())), " ".join("%s %.1f" % (k, loudest(v, 0.4)) for k, v in stems.items()))
    if "wav" in sys.argv:
        soundfile.write(os.path.join(HERE, "noises_" + COURSE + ".wav"), np.clip(x, -1, 1), SR, subtype="PCM_16")
