"""What one hears of the cave, the spider, the player and the cocoon. All of it is put together out of real recordings that are
in the public domain (CC0, see recordings/README.md): claws are fingernails on a table, the spider hisses with the voice of
a cockroach and screams with those of horses and a donkey, her legs break like nuts, and the cocoon tears like a bed sheet.
Even the room is a real one: the answer of a grotto to a clap. noises.py writes noises.npy; mix.py adds the music."""
import json
import os
import sys
from fractions import Fraction
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.append(os.path.join(HERE, "..", "..", "phoenix", "music"))        # the desk of the Phoenix film
import numpy as np
import soundfile
from scipy import signal
from engine import SR, band, bell, db, put, shelf
from cues import *

N = int((LENGTH + 3.0) * SR)
T = np.arange(N) / SR
PARTS = json.load(open(os.path.join(HERE, "recordings", "stretches.json")))
FILES = {}


# ----- Recordings -----
def recording(name):
    if name not in FILES:
        FILES[name] = soundfile.read(os.path.join(HERE, "recordings", name + ".ogg"), dtype="float64", always_2d=True)[0]
    return FILES[name]


def slower(x, rate):
    """Played at another speed, as on a tape: slower is deeper and bigger."""
    if rate == 1.0:
        return x
    f = Fraction(rate).limit_denominator(40)
    return signal.resample_poly(x, f.denominator, f.numerator)


def ends(x, rise=0.003, fall=0.02):
    x = x.copy(); a, b = max(1, int(rise * SR)), max(1, int(fall * SR))
    a, b = min(a, len(x)), min(b, len(x))
    x[:a] *= np.sin(np.linspace(0, np.pi / 2, a)) ** 2
    x[-b:] *= np.cos(np.linspace(0, np.pi / 2, b)) ** 2
    return x


def take(name, i=0, rate=1.0, a=0.0, b=None, rise=0.002, fall=0.02):
    """Stretch i of a recording at another speed; a and b: only this part of the stretch, in its own seconds."""
    at, long, _ = PARTS[name]["parts"][i]
    b = long if b is None else min(b, long)
    x = recording(name)[int((at + a) * SR):int((at + b) * SR)].mean(1)
    return ends(slower(x, rate), rise, fall)


def bent(x, speeds, long):
    """The same at a speed that changes on the way: speeds are (second, speed) pairs."""
    x = signal.resample_poly(x, 2, 1); t = np.arange(int(long * SR)) / SR
    way = np.cumsum(np.interp(t, *zip(*speeds))) * 2
    return np.interp(way, np.arange(len(x)), x, 0, 0)


def shaped(x, points):
    """Its loudness from moment to moment: (second, share of the amplitude) pairs."""
    return x * np.interp(np.arange(len(x)) / SR, *zip(*points))


def layers(*all_):
    """Several sounds as one: (sound, start in seconds, dB). Each is first made as loud as the others."""
    n = max(int(at * SR) + len(x) for x, at, _ in all_); out = np.zeros(n)
    for x, at, much in all_:
        i = int(at * SR); out[i:i + len(x)] += x * db(much - loudest(x) - 20.0)
    return out


def ear(x):
    """How the ear weighs it (the K curve of the loudness norm)."""
    return band(shelf(x, 1680, 4.0), 38, None, 2)


def loudest(x, long=0.1):
    """How loud its loudest tenth of a second is."""
    n = int(long * SR)
    y = ear(np.concatenate([x, np.zeros((n,) + x.shape[1:])])) ** 2
    c = np.concatenate([[0], np.cumsum(y if y.ndim == 1 else y.sum(1))])
    return -0.691 + 10 * np.log10((c[n:] - c[:-n]).max() / n + 1e-12)


def sub(f0=95.0, f1=42.0, fall=0.07, ring=0.30):
    """The weight behind a blow, felt more than heard: the only tone here that is not a recording."""
    t = np.arange(int(ring * 3.2 * SR)) / SR
    x = np.sin(2 * np.pi * np.cumsum(f1 + (f0 - f1) * np.exp(-t / fall)) / SR) * np.exp(-t / ring) * np.minimum(1, t / 0.004)
    return ends(np.tanh(1.4 * x), 0.001, 0.08)


def strength(x, long=0.03):
    n = int(long * SR)
    return np.sqrt(signal.oaconvolve(ear(x) ** 2, np.ones(n) / n, "same").clip(0))


def top(x):
    """The second at which a sound is at its loudest: the middle of a whoosh."""
    return strength(x, 0.06).argmax() / SR


def start(x):
    """The second at which a sound breaks loose: the first blow in it."""
    e = strength(x, 0.004)
    return np.argmax(e > 0.35 * e.max()) / SR


# ----- The room -----
def grotto(shorter=0.0):
    """The answer of a real cave to a clap, without the clap. shorter: how many dB it dies away faster in a second."""
    x = recording("cave").copy(); t = np.arange(len(x)) / SR
    x *= (np.clip((t - 0.010) / 0.006, 0, 1) * np.clip((3.5 - t) / 0.8, 0, 1) * db(-shorter * t))[:, None]
    # The clap was not equally loud at every pitch, which made the cave sound like a tube: that is taken out again.
    mids = 62.5 * 2 ** np.arange(0, 8.1, 0.5); f = np.fft.rfftfreq(len(x), 1 / SR); p = (np.abs(np.fft.rfft(x, axis=0)) ** 2).sum(1)
    have = np.array([10 * np.log10(p[(f >= m / 1.19) & (f < m * 1.19)].sum() + 1e-12) for m in mids])
    want = np.array([-16, -11, -8, -5.5, -4, -2.5, -1.5, -0.5, 0, 0, -0.5, -1.5, -3, -5.5, -9, -13, -18])
    move = np.clip(want - have - (want - have)[5:13].mean(), -14, 10)
    grid = np.concatenate([[0], np.geomspace(20, SR / 2, 200)])
    line = signal.firwin2(4097, grid, db(np.interp(np.log(np.maximum(grid, 15)), np.log(mids), move)), fs=SR)
    spectrum = np.fft.fft(line, 16384); quiet = np.fft.ifft(np.log(np.abs(spectrum) + 1e-7)).real        # the same colour without an echo ahead of it
    fold = np.zeros(16384); fold[0] = fold[8192] = 1; fold[1:8192] = 2
    x = signal.oaconvolve(x, np.fft.ifft(np.exp(np.fft.fft(quiet * fold))).real[:2048, None], axes=0)[:len(x)]
    return x / np.sqrt((x ** 2).sum(0)).mean()


class Desk:
    """Puts the sounds into the picture. What is near has little of the room, what is far has a lot of it."""

    def __init__(self):
        self.near, self.long, self.out = grotto(26.0), grotto(4.0), np.zeros((N, 2)); self.fresh()
        self.stems = {"dry": np.zeros((N, 2)), "room": np.zeros((N, 2))}

    def fresh(self, start=None):
        """A new scene. start: before this moment nothing of it is heard, not even the air a blow pushes ahead."""
        self.dry, self.close, self.far = (np.zeros((N, 2)) for _ in range(3)); self.start = start

    def put(self, x, at, loud, angle=0.0, far=4.0, mark=0.0, wide=0.0):
        """loud: how loud its loudest tenth of a second gets (LUFS). angle: left is less than 0. far: in blocks; the farther,
        the duller, and the more one hears of the room. mark: which second of the sound falls on `at`, or how to find it."""
        x = x * db(loud - loudest(x)); mark = mark(x) if callable(mark) else mark
        if far > 5.0:
            x = band(x, None, max(2600.0, 20000.0 * 5.0 / far), 1)
        if abs(angle) > 90.0:
            x = band(x, None, 5200.0, 1)
        side = float(np.clip(np.sin(np.radians(angle)) * 1.3, -0.92, 0.92)); a = (side + 1) * np.pi / 4
        y = np.column_stack([x * np.cos(a), x * np.sin(a)])
        if wide:                                                         # reaches both ears at slightly different times
            d = int(wide * SR); y[d:, 1] = y[:-d, 1].copy(); y[:d, 1] = 0.0
        put(self.dry, y, at - mark); y = 0.65 * y + 0.35 * y[:, ::-1]
        put(self.close, y, at - mark, 0.17 * (np.clip(far, 1.5, 8.0) / 4.0) ** 0.7)
        if far > 6.0:
            put(self.far, y, at - mark, 0.42 * min(1.0, (far - 6.0) / 10.0))

    def cut(self, at=None, fall=0.05, rest=0.0, start=None):
        """All that was put down so far dies away at this moment, with the room it is in."""
        if self.start is not None:
            for x in (self.dry, self.close, self.far):
                x *= np.interp(T, [self.start, self.start + 0.012], [0.0, 1.0])[:, None]
        room = signal.oaconvolve(self.close, self.near, axes=0)[:N] + signal.oaconvolve(self.far, self.long, axes=0)[:N]
        w = np.ones(N) if at is None else np.interp(T, [at, at + fall], [1.0, rest])
        for name, x in (("dry", self.dry), ("room", room)):
            self.stems[name] += x * w[:, None]
        self.fresh(start)

    def done(self):
        self.cut()
        return self.stems["dry"] + self.stems["room"]


# ----- What is there all the time -----
def wind():
    """The breath of the cave. Between the blows it is all one hears."""
    x = recording("wind").mean(1); n = len(x); k = int(1.5 * SR); step = n - k
    def loop(first):
        out = np.zeros(N + n); at = -first
        w = np.ones(n); w[:k] = np.sin(np.linspace(0, np.pi / 2, k)); w[-k:] = np.cos(np.linspace(0, np.pi / 2, k))
        while at < N:
            i = max(0, at); out[i:at + n] += (x * w)[i - at:]; at += step
        return out[:N]
    y = np.column_stack([loop(0), loop(int(4.7 * SR))]); m = y.mean(1, keepdims=True); y = 0.55 * m + 0.75 * (y - m) + 0.25 * y
    y = shelf(band(y, 45, 2600, 1), 180, -4.0, high=False)
    y *= db(-loudest(y, 1.0))
    much = [(0, -75), (0.7, -48), (2.4, -46), (2.9, -44), (3.7, -40), (4.36, -39), (4.44, -62), (4.6, -48), (5.0, -43), (6.5, -45), (7.04, -48), (7.10, -62), (7.7, -52), (8.4, -45),
            (9.55, -46), (9.8, -52), (10.5, -44), (12.8, -45), (13.12, -52), (13.2, -62), (15.0, -52), (17.4, -47), (18.2, -42), (19.0, -44), (20.4, -75), (30, -75)]
    return y * db(np.interp(T, *zip(*much)))[:, None]


def scuttle(seed, long, rate, name=None):
    """A few quick steps of a small one."""
    r = np.random.default_rng(400 + seed)
    name = name or ("claws", "chatter")[seed % 3 == 2]
    parts = PARTS[name]["parts"]; i = max(range(len(parts)), key=lambda k: parts[k][1] * (0.5 + r.uniform()))
    need = min(long * rate, parts[i][1]); a = r.uniform(0, parts[i][1] - need)
    return band(take(name, i, rate, a, a + need, 0.01, 0.06), 300 if name == "claws" else 900, None, 1)


# ----- The voice of the spider -----
def shriek(long=0.98):
    """Horses and a donkey scream, gulls whistle above them, an alligator growls below, and all of it hisses like a cockroach."""
    t = np.arange(int(long * SR)) / SR
    up = [(0.0, 0.78), (0.10, 1.05), (0.30, 1.22), (0.62, 1.30), (long, 0.92)]
    horses = bent(take("horses", 0, 1.0, 0.25, 2.1), [(a, 1.10 * v) for a, v in up], long)
    more = bent(take("horses", 1, 1.0, 0.2, 2.4), [(a, 1.42 * v) for a, v in up], long)
    donkey = bent(take("donkey", 0, 1.0, 0.12, 1.27), [(a, 1.02 * v) for a, v in up], long)
    gulls = bent(take("gulls", 0, 1.0, 0.3, 2.6), [(a, 1.25 * v) for a, v in up], long)
    roach = bent(take("roach", 0), [(0, 0.62), (0.4, 0.55), (long, 0.42)], long)
    growl = bent(take("alligator", 0, 1.0, 0.9, 4.7), [(0, 0.95), (0.5, 0.85), (long, 0.70)], long)
    y = layers((horses, 0, 0.0), (more, 0, -4.0), (donkey, 0, -1.5), (gulls, 0, -8.0), (roach, 0, -5.0), (growl, 0, -5.0))
    y = shelf(bell(band(y, 170, None, 2), 420, -3.5, 0.8), 1500, 3.5)
    y = np.tanh(1.6 * y / np.abs(y).max() * 1.5) / 1.6
    # A rough voice: it rattles thirty times a second.
    y *= 1.0 - 0.45 * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(33.0 - 9.0 * t) / SR)) * np.clip((t - 0.10) / 0.2, 0, 1)
    return shaped(y, [(0, 0), (0.035, 0.55), (0.13, 1.0), (0.66, 0.92), (0.80, 0.50), (long, 0.0)])


def pain(long=1.25):
    """The same voice, struck, while time stands almost still: it falls and breaks."""
    horses = bent(take("horses", 2, 1.0, 0.05, 1.75), [(0, 1.30), (0.10, 1.00), (0.35, 0.66), (long, 0.40)], long)
    donkey = bent(take("donkey", 0, 1.0, 0.15, 1.27), [(0, 1.15), (0.10, 0.86), (0.35, 0.58), (long, 0.34)], long)
    roach = bent(take("roach", 1), [(0, 0.60), (0.3, 0.40), (long, 0.28)], long)
    growl = bent(take("alligator", 1), [(0, 0.90), (0.4, 0.70), (long, 0.55)], long)
    y = layers((horses, 0, 0.0), (donkey, 0, -4.0), (roach, 0, -7.0), (growl, 0, -6.0))
    y = band(y, 130, 5200, 1)
    return shaped(np.tanh(2.0 * y / np.abs(y).max()) / 2.0, [(0, 0), (0.02, 0.7), (0.08, 1.0), (0.30, 0.70), (0.70, 0.28), (long, 0.0)])


# ----- The film -----
def film():
    d = Desk(); r = np.random.default_rng(12)

    # In the dark: a drop of water, and one pair of eyes after the other. First one hears the feet, then one sees the eyes.
    d.put(take("drop_high"), 0.26, -33.0, 24, 13)
    d.put(take("drop_low", rate=0.92), 1.02, -38.0, -38, 15)
    for i, (size, opened, _, _) in enumerate(BROOD):
        at, angle, far = opened
        d.put(scuttle(i, 0.30 + 0.16 * r.uniform(), 1.85 - 0.75 * size), at - 0.13, -35.0 - 0.25 * (far - 12.0) - 2.0 * (i > 8), angle, far)

    # Something big creeps over the hole above: slow, heavy claws, and what it treads loose falls down.
    for at, i, much in ((2.98, 0, -29), (3.27, 1, -28), (3.52, 2, -27), (3.80, 0, -26), (4.06, 1, -25.5)):
        d.put(band(take("thumps", i, 0.46, fall=0.3), None, 900, 2), at, much, 10 * (at - 3.7), 8)
        d.put(band(take("nuts", (0, 1, 8, 4, 6)[int((at - 2.9) * 4) % 5], 0.52, fall=0.1), 200, 4200, 1), at + 0.02, much - 5.0, 14 * (at - 3.6), 8)
    d.put(shaped(band(take("claws", 3, 0.44), 140, 3600, 1), [(0, 0.3), (0.5, 0.6), (1.35, 1.0), (1.5, 0)]), 2.94, -31.0, 6, 9)
    d.put(shaped(band(take("leather", 0, 0.5), 90, 2600, 1), [(0, 0), (0.6, 0.8), (1.0, 1), (1.12, 0)]), 3.30, -32.0, -4, 8)
    d.put(shaped(band(take("alligator", 1, 0.62), 70, 1800, 1), [(0, 0), (0.5, 1), (0.8, 0.9), (1.02, 0)]), 3.36, -29.5, 4, 9)
    for at, i, much, angle in ((3.36, 0, -34, -20), (3.90, 1, -32, 26), (4.16, 0, -33, -8)):
        d.put(band(take("gravel", i, 1.12, fall=0.2), 400, None, 1), at, much, angle, 4)
    d.cut(DESCENT, 0.07, 0.06)                                           # and then it is gone

    # She lets herself fall; her thread runs out behind her and catches her.
    d.put(shaped(band(take("strand", 0, 0.95), 700, None, 1), [(0, 0.4), (0.3, 0.8), (0.55, 1.0), (0.63, 0)]), 4.50, -26.0, 3, 9)
    d.put(band(take("swings", 1, 0.52, fall=0.3), 40, 3800, 1), CAUGHT - 0.05, -22.0, 3, 6, top, 0.008)
    d.put(sub(82, 42), CAUGHT, -24.0, 0, 2)
    d.put(band(take("thumps", 2, 0.42, fall=0.3), None, 1600, 1), CAUGHT, -17.0, 2, 6, start)
    d.put(take("twang", 1, 0.50), CAUGHT + 0.005, -21.5, 4, 8, start)
    d.put(band(take("whip", 0, 0.72, fall=0.3), 260, 7000, 1), CAUGHT, -21.0, 4, 8, start)
    d.put(take("nuts", 6, 0.62, fall=0.15), CAUGHT + 0.06, -23.0, -4, 7)
    d.put(band(take("claws", 0, 0.62, 0.45, 1.3, 0.01, 0.4), 180, 6500, 1), CAUGHT + 0.10, -27.0, 8, 7, wide=0.011)
    d.put(band(take("gravel", 2, 1.0, fall=0.3), 300, None, 1), CAUGHT + 0.12, -30.0, -14, 4)
    # She swings, and the thread creaks.
    d.put(shaped(band(take("wire", 0, 0.60, 0.0, 0.92), 160, 3400, 1), [(0, 0.5), (0.35, 1.0), (0.8, 0.5), (1.4, 0.0)]), CAUGHT + 0.20, -31.0, 5, 8)
    d.put(shaped(band(take("rope", 0, 0.78, 2.3, 3.6), 220, 4200, 1), [(0, 0), (0.3, 1.0), (1.2, 0.0)]), CAUGHT + 0.36, -33.0, 5, 8)
    for i, at in enumerate(EYES):                                        # the lids of her eyes
        d.put(band(take("leather", 3, 1.35 - 0.12 * i, 0.30 + 0.08 * i, 0.42 + 0.08 * i, 0.002, 0.03), 500, None, 1), at, -31.0, (-3, 9, 0, 6)[i], 7)
    d.put(take("celery", 0, 0.70, fall=0.05), 5.80, -26.0, 4, 6)
    d.put(shriek(), SHRIEK - 0.01, -14.5, 4, 6.0, wide=0.009)

    # Off the ground.
    d.put(band(take("leather", 2, 0.85), 150, None, 1), 6.70, -29.0, -12, 4)
    d.put(take("steps", 4, 0.86), LEAP, -21.0, -12, 4, start)
    d.put(take("slide", 0, 1.15, 0.0, 0.5, fall=0.2), LEAP, -28.0, -12, 4)
    d.put(take("shirt", 2, 0.80), LEAP + 0.12, -23.0, -8, 4, top)
    d.put(band(take("swings", 0, 0.66, fall=0.2), 60, None, 1), CLOSE - 0.04, -22.0, -4, 4, top)
    d.cut(CLOSE - 0.02, 0.07, 0.05)
    # Around the blow everything is slow: one hears only the blade, and the air it parts.
    d.put(band(take("swings", 2, 0.34, fall=0.4), 40, 900, 1), HIT - 0.05, -23.0, 0, 3, top, 0.010)
    d.put(ends(take("ring", 0, 0.92, 0.28, 0.62)[::-1], 0.25, 0.004), HIT, -27.0, 6, 3, lambda x: len(x) / SR)
    d.put(take("swing", 0, 0.62), HIT - 0.03, -19.5, 6, 3, top)
    # The blow.
    d.put(sub(120, 42, 0.06, 0.28), HIT, -20.0, 0, 2)
    d.put(take("lettuce", 0, 0.74), HIT, -13.5, 2, 3, start, 0.004)
    d.put(take("melons", 2, 0.80), HIT, -14.0, -3, 3, start)
    d.put(take("nuts", 9, 0.72), HIT, -18.0, 5, 3, start)
    d.put(take("squelch", 0, 0.78, 0.66, 1.1, 0.004, 0.2), HIT + 0.02, -20.0, 0, 3)
    d.put(take("blade", 0, 0.94, fall=1.0), HIT, -18.0, 7, 3, start, 0.006)
    d.put(pain(), HIT + 0.05, -18.5, 2, 6, wide=0.012)
    for at, i, much, angle in ((7.46, 3, -30, -22), (7.60, 4, -31, 24), (7.78, 2, -33, -6), (7.90, 7, -34, 12)):      # splinters rain down
        d.put(band(take("nuts", i, 1.25), 700, None, 1), at, much, angle, 5)

    # The player lands behind her.
    d.put(take("landings", 1, 0.92), LANDED, -20.0, -14, 3.2, start)
    d.put(take("slide", 0, 1.0, 0.12, 1.2, 0.02, 0.6), LANDED + 0.03, -28.5, -14, 3.2)
    d.put(take("shirt", 4, 0.9), LANDED + 0.12, -30.0, -14, 3.2, top)
    # Her eyes go out one after the other, each with a little less breath.
    for i, at in enumerate(BLIND):
        d.put(shaped(band(take("roach", 2, 0.62 - 0.07 * i, 0.0, 0.16), 300, 4200, 1), [(0, 0.2), (0.03, 1), (0.10, 0.5), (0.22, 0)]), at, -32.0 - 1.5 * i, (9, 13, 10, 12)[i], 6)
    # Dry and slow her legs curl up, one after the other.
    crack = (0, 5, 3, 7, 1, 4, 9, 6)
    for i, at in enumerate(LEGS):
        side = 11 + (-1) ** i * (4 + 2.2 * i)
        d.put(band(take("nuts", crack[i], 0.66 + 0.03 * (i % 3), fall=0.08), 160, 7000, 1), at + 0.02, -26.5 + 0.8 * (i % 3) - 0.35 * i, side, 5.5)
        d.put(band(take("nuts", crack[(i + 3) % 8], 0.86, fall=0.08), 260, 7000, 1), at + 0.30 + 0.03 * (i % 4), -31.0 - 0.4 * i, side, 5.5)
    d.put(shaped(band(take("leather", 0, 0.62), 120, 4000, 1), [(0, 0), (0.25, 1.0), (0.8, 0.5), (1.1, 0)]), 8.50, -29.5, 11, 5.5)
    d.put(band(take("celery", 1, 0.60), 200, 6000, 1), 8.62, -29.0, 7, 5.5)

    # The thread cannot hold her any longer.
    d.put(shaped(band(take("wire", 0, 0.86, 0.55, 1.12), 240, 4500, 1), [(0, 0.2), (0.4, 0.7), (0.62, 1.0), (0.66, 0)]), 8.52, -31.0, 11, 8)
    d.put(band(take("whip", 1, 1.10, fall=0.2), 300, None, 1), SNAP, -18.0, 11, 7, start)
    d.put(take("twang", 0, 0.78), SNAP, -20.0, 11, 7, start)
    d.put(band(take("strand", 0, 1.3), 900, None, 1), SNAP + 0.03, -28.0, 11, 8)
    d.put(band(take("swings", 3, 0.85), 300, None, 1), SNAP + 0.24, -28.0, 14, 8, top)
    d.put(band(take("swings", 1, 0.60, fall=0.05), 40, 2200, 1), FALLEN - 0.04, -24.0, 9, 5, top)
    # She falls on the stones, and dust and splinters settle.
    d.put(sub(95, 42, 0.08, 0.26), FALLEN, -19.0, 0, 2)
    d.put(take("body", 1, 0.66), FALLEN, -15.0, 7, 4, start, 0.007)
    d.put(band(take("thumps", 0, 0.40, fall=0.4), None, 1400, 1), FALLEN, -15.5, 7, 4, start)
    d.put(take("dirt", 0, 0.80, 0.03), FALLEN, -19.0, 5, 4, start)
    d.put(shaped(band(take("debris", 0, 0.80), 90, None, 1), [(0, 1), (0.2, 0.7), (0.5, 0.22), (1.2, 0.06), (2.6, 0)]), FALLEN + 0.01, -19.5, 3, 4.5, wide=0.013)
    d.put(band(take("nuts", 10, 0.62, 0.0, 0.7, 0.002, 0.4), 150, 6000, 1), FALLEN + 0.02, -21.5, 8, 4)
    d.put(band(take("thumps", 1, 0.52), None, 1500, 1), FALLEN + 0.30, -24.0, 6, 4)
    d.put(band(take("nuts", 7, 0.66), 150, 5000, 1), FALLEN + 0.31, -27.0, 8, 4)
    d.put(band(take("nuts", 2, 0.72), 200, 5000, 1), FALLEN + 0.45, -31.0, 5, 4)
    # The small ones run for it, on all sides, some of them close behind the camera.
    for i, (size, _, gone, _) in enumerate(BROOD):
        at, angle, far = gone
        for k in range(2):
            d.put(scuttle(20 + i * 2 + k, 0.40 + 0.2 * r.uniform(), 2.1 - 0.8 * size - 0.15 * k, "claws" if far < 9 else None), at - 0.05 + 0.24 * k,
                  -29.0 - 0.7 * (far - 5.0) - 7.0 * k - 10.0 * (at - 9.62), angle * (1.0 + 0.2 * k), far * (1.0 + 0.6 * k))

    # Silence, and on the rest of the thread something comes down.
    d.put(take("drop_deep", rate=0.90), 10.98, -37.0, -30, 13)
    d.put(shaped(band(take("rope", 0, 0.70, 0.2, 1.5), 180, 3600, 1), [(0, 0), (0.5, 1.0), (1.2, 0.6), (1.8, 0)]), 10.12, -32.0, 1, 6)
    d.put(shaped(band(take("leather", 0, 0.70), 140, 3000, 1), [(0, 0), (0.4, 0.8), (1.4, 0.5), (2.0, 0)]), 10.25, -35.0, 1, 5)
    beats = hearts()
    for i, at in enumerate(beats):
        u = i / (len(beats) - 1); near = 5.0 - 2.5 * u
        # The recording beats about every 0.56 seconds; each beat here is another one of it.
        k = (0.02, 0.555, 1.105, 1.665, 2.21, 2.77)[i % 6]
        d.put(band(take("heart", 0, 0.88, max(0.0, k - 0.02), k + 0.17, 0.004, 0.05), 45, 480, 1), at - 0.02, -27.5 + 6.0 * u, 0, near)
        d.put(band(take("heart", 0, 0.84, k + 0.24, k + 0.41, 0.004, 0.06), 45, 420, 1), at + 0.15, -32.0 + 6.0 * u, 0, near)
    for i, (at, side, hard) in enumerate(KICKS):                         # it kicks, wrapped in silk
        d.put(band(take("thumps", i % 3, 0.62 + 0.04 * (i % 4), fall=0.2), 45, 520, 2), at, -27.0 + 70 * (hard - 0.10), 16 * side, 3.2, start)
        d.put(band(take("shirt", (2, 4, 0)[i % 3], 0.80, fall=0.2), 140, 5200, 1), at + 0.02, -29.5 + 60 * (hard - 0.10), 16 * side, 3.2, top)
        d.put(band(take("leather", (3, 1, 2)[i % 3], 0.75, 0.2, 0.5), 200, 5200, 1), at + 0.05, -32.0 + 45 * (hard - 0.10), 10 * side, 3.2)
    # Its bands tear, faster and faster.
    tears = (("rips", 10, 0.92), ("flannel", 4, 0.98), ("rips", 12, 0.94), ("flannel", 1, 1.0), ("rips", 5, 1.0), ("rips", 14, 1.12), ("flannel", 9, 1.1), ("rips", 6, 1.05), ("rips", 15, 1.1))
    for i, (at, (name, k, rate)) in enumerate(zip(TEARS, tears)):
        side = (-14, 18, -6, 22, -20, 9, -26, 15, 0)[i]
        d.put(take(name, k, rate, rise=0.001, fall=0.05), at - 0.01, -24.0 + 0.30 * i, side, 3.2)
        d.put(band(take("swings", 3, 1.15 - 0.04 * i), 250, None, 1), at + 0.10, -30.0, side * 1.6, 3.2, top)
    d.put(shaped(band(take("rope", 0, 1.25, 2.3, 4.1), 260, None, 1), [(0, 0), (0.7, 0.5), (1.3, 1.0), (1.42, 0)]), 11.78, -29.0, 0, 3.5, wide=0.009)
    d.cut(BURST - 0.105, 0.03, 0.03, BURST - 0.018)                      # one breath of nothing

    # It bursts.
    d.put(sub(100, 43, 0.10, 0.32), BURST, -19.0, 0, 2)
    d.put(shaped(take("rips", 0, 0.82, 0.0, 1.2), [(0, 1), (0.30, 0.7), (0.8, 0.25), (1.3, 0)]), BURST - 0.01, -16.5, -5, 3, wide=0.010)
    for k, rate, side, late in ((13, 0.74, -30, 0.0), (15, 0.70, 30, 0.012), (8, 0.62, 0, 0.004), (9, 0.80, -16, 0.05), (11, 0.80, 18, 0.07)):
        d.put(take("rips", k, rate, rise=0.001, fall=0.1), BURST - 0.005 + late, -18.5, side, 3)
    d.put(band(take("whip", 0, 0.60, fall=0.4), 150, 6000, 1), BURST, -19.5, 0, 4, start, wide=0.008)
    d.put(band(take("body", 1, 0.55), None, 700, 1), BURST, -18.0, 0, 3, start)
    d.put(band(take("swings", 1, 0.36, fall=0.5), 50, 3200, 1), BURST + 0.10, -21.0, 0, 3, top, 0.012)
    # The ribbons flutter away and come down.
    for i, at in enumerate((13.44, 13.58, 13.77, 13.95, 14.20, 14.42, 14.71)):
        side = (-34, 28, -12, 40, -44, 14, -24)[i]
        d.put(band(take("shirt", (0, 2, 4, 3, 1, 0, 2)[i], 1.15, fall=0.15), 350, None, 1), at, -31.0 - 0.9 * i, side, 5, 0.1)
    for i, at in enumerate(STEPS):
        d.put(take("steps", (0, 2, 3)[i], 0.94), at, (-26.0, -27.0, -25.5)[i], -27 - 3 * i, 5.5, start)

    # The sword goes up.
    d.put(shaped(band(take("sheath", 0, 0.92, 0.30, 1.9), 500, None, 1), [(0, 0), (0.12, 0.6), (0.4, 1.0), (1.7, 0)]), 15.10, -30.0, -33, 6)
    d.put(ends(take("ring", 0, 1.0, 0.36, 2.3), 0.03, 1.2), 15.42, -32.0, -34, 6)
    d.put(band(take("leather", 1, 0.95), 200, None, 1), 15.02, -35.0, -33, 6)

    # The light fades, and they are back.
    for i, (size, _, _, back) in enumerate(BROOD):
        at, angle, far = back
        d.put(scuttle(60 + i, 0.26 + 0.14 * r.uniform(), 1.80 - 0.75 * size), at - 0.11, -40.5 - 0.3 * (far - 10.0), angle, far)
    d.put(take("steps", 1, 0.95), 18.26, -30.0, -34, 5.5, start)
    d.put(take("steps", 5, 0.95), 18.44, -29.0, -33, 5.5, start)
    d.put(band(take("leather", 3, 0.95), 200, None, 1), 18.22, -34.0, -33, 5.5)
    d.put(shaped(band(take("roach", 1, 0.36), 200, 3000, 1), [(0, 0), (0.5, 1.0), (0.9, 0.6), (1.6, 0)]), 18.62, -36.0, 8, 14)
    d.put(take("drop_low", rate=0.86), 19.42, -37.0, 26, 15)
    d.stems["wind"] = wind(); d.done()
    return d.stems


if __name__ == "__main__":
    stems = film(); x = sum(stems.values())
    np.savez(os.path.join(HERE, "noises.npz"), **{k: v.astype(np.float32) for k, v in stems.items()})
    print("noises: peak %.1f dB, " % (20 * np.log10(np.abs(x).max())), " ".join("%s %.1f" % (k, loudest(v, 0.4)) for k, v in stems.items()))
    if "wav" in sys.argv:
        soundfile.write(os.path.join(HERE, "noises.wav"), np.clip(x, -1, 1), SR, subtype="PCM_16")
