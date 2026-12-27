"""What one hears of the cave and the cocoon. All of it is put together out of real recordings that are in the public domain
(CC0, see recordings/README.md): the cocoon tears like a bed sheet, and its ribbons fly like a shirt in the wind. Even the
room is a real one: the answer of a grotto to a clap. noises.py writes noises.npz; mix.py adds the music."""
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
    much = [(0, -60), (0.25, -46), (1.0, -45), (2.5, -46), (2.64, -52), (2.7, -62), (4.2, -52), (6.0, -46), (7.0, -47), (8.3, -75), (30, -75)]
    return y * db(np.interp(T, *zip(*much)))[:, None]


# ----- The film -----
def film():
    d = Desk()

    # A drop of water, and something hangs there. Its thread creaks.
    d.put(take("drop_high"), 0.12, -35.0, 24, 13)
    d.put(shaped(band(take("rope", 0, 0.70, 0.2, 1.5), 180, 3600, 1), [(0, 0), (0.4, 1.0), (1.0, 0.5), (1.8, 0)]), 0.20, -33.0, 1, 5)
    beats = hearts()
    for i, at in enumerate(beats):
        u = i / (len(beats) - 1); near = 4.5 - 2.0 * u
        # The recording beats about every 0.56 seconds; each beat here is another one of it.
        k = (0.02, 0.555, 1.105, 1.665, 2.21, 2.77)[i % 6]
        d.put(band(take("heart", 0, 0.88, max(0.0, k - 0.02), k + 0.17, 0.004, 0.05), 45, 480, 1), at - 0.02, -27.0 + 5.0 * u, 0, near)
        d.put(band(take("heart", 0, 0.84, k + 0.24, k + 0.41, 0.004, 0.06), 45, 420, 1), at + 0.15, -31.5 + 5.0 * u, 0, near)
    for i, (at, side, hard) in enumerate(KICKS):                         # it kicks, wrapped in silk
        d.put(band(take("thumps", i % 3, 0.62 + 0.04 * (i % 4), fall=0.2), 45, 520, 2), at, -26.0 + 70 * (hard - 0.10), 16 * side, 3.2, start)
        d.put(band(take("shirt", (2, 4, 0)[i % 3], 0.80, fall=0.2), 140, 5200, 1), at + 0.02, -29.0 + 60 * (hard - 0.10), 16 * side, 3.2, top)
        d.put(band(take("leather", (3, 1, 2)[i % 3], 0.75, 0.2, 0.5), 200, 5200, 1), at + 0.05, -32.0 + 45 * (hard - 0.10), 10 * side, 3.2)
    # The wrapping falls apart, faster and faster: in every step two bands tear at nearly the same time and whip away.
    tears = ((("rips", 10, 0.86), ("flannel", 4, 0.92)), (("rips", 12, 0.90), ("flannel", 1, 0.96)), (("rips", 5, 0.95), ("flannel", 9, 1.0)), (("rips", 14, 1.0), ("rips", 6, 1.05)), (("rips", 15, 1.02), ("flannel", 4, 1.1)))
    for i, (at, pair) in enumerate(zip(TEARS, tears)):
        side = (-16, 20, -10, 24, -4)[i]
        for n, (name, k, rate) in enumerate(pair):
            d.put(take(name, k, rate, rise=0.001, fall=0.05), at - 0.01 + 0.035 * n, -22.5 + 0.6 * i - 2.5 * n, side * (1 - 2 * n), 3.0)
        d.put(band(take("whip", i % 2, 0.95 + 0.05 * i, fall=0.2), 300, 7000, 1), at + 0.02, -28.5 + 0.5 * i, side, 3.5, start)
        d.put(band(take("swings", 3, 0.95 + 0.05 * i), 200, None, 1), at + 0.13, -27.5 + 0.5 * i, -side * 1.6, 3.0, top)
        d.put(band(take("shirt", (0, 3, 1, 4, 2)[i], 1.10, fall=0.15), 350, None, 1), at + 0.24, -32.0, side * 2.0, 4.0, 0.1)
    d.put(shaped(band(take("rope", 0, 1.25, 2.3, 4.1), 260, None, 1), [(0, 0), (0.7, 0.5), (1.3, 1.0), (1.42, 0)]), 1.27, -30.0, 0, 3.5, wide=0.009)
    d.cut(BURST - 0.085, 0.03, 0.03, BURST - 0.018)                      # one breath of nothing

    # It bursts.
    d.put(sub(100, 43, 0.10, 0.32), BURST, -19.0, 0, 2)
    d.put(shaped(take("rips", 0, 0.82, 0.0, 1.2), [(0, 1), (0.30, 0.7), (0.8, 0.25), (1.3, 0)]), BURST - 0.01, -16.5, -5, 3, wide=0.010)
    for k, rate, side, late in ((13, 0.74, -30, 0.0), (15, 0.70, 30, 0.012), (8, 0.62, 0, 0.004), (9, 0.80, -16, 0.05), (11, 0.80, 18, 0.07)):
        d.put(take("rips", k, rate, rise=0.001, fall=0.1), BURST - 0.005 + late, -18.5, side, 3)
    d.put(band(take("whip", 0, 0.60, fall=0.4), 150, 6000, 1), BURST, -19.5, 0, 4, start, wide=0.008)
    d.put(band(take("body", 1, 0.55), None, 700, 1), BURST, -18.0, 0, 3, start)
    d.put(band(take("swings", 1, 0.36, fall=0.5), 50, 3200, 1), BURST + 0.10, -21.0, 0, 3, top, 0.012)
    # The ribbons flutter away and come down, and little stones with them.
    for i, late in enumerate((0.24, 0.38, 0.57, 0.75, 1.00, 1.22, 1.51)):
        side = (-34, 28, -12, 40, -44, 14, -24)[i]
        d.put(band(take("shirt", (0, 2, 4, 3, 1, 0, 2)[i], 1.15, fall=0.15), 350, None, 1), BURST + late, -31.0 - 0.9 * i, side, 5, 0.1)
    for late, i, much, side in ((1.05, 0, -35, -20), (1.60, 1, -36, 26)):
        d.put(band(take("gravel", i, 1.12, fall=0.2), 400, None, 1), BURST + late, much, side, 5)
    d.put(take("drop_low", rate=0.90), 6.70, -37.0, 26, 15)
    d.stems["wind"] = wind(); d.done()
    return d.stems


if __name__ == "__main__":
    stems = film(); x = sum(stems.values())
    np.savez(os.path.join(HERE, "noises.npz"), **{k: v.astype(np.float32) for k, v in stems.items()})
    print("noises: peak %.1f dB, " % (20 * np.log10(np.abs(x).max())), " ".join("%s %.1f" % (k, loudest(v, 0.4)) for k, v in stems.items()))
    if "wav" in sys.argv:
        soundfile.write(os.path.join(HERE, "noises.wav"), np.clip(x, -1, 1), SR, subtype="PCM_16")
