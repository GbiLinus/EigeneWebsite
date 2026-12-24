"""The phoenix's own music, written for the new film: 120 beats a minute, D minor that turns into D major.
One theme goes through all of it. In the flight the horns play it in minor; after the explosion it comes back in major.
Three pieces, started with their pictures: flight (0 s), singularity (7 s), rebirth (15 s)."""
import os
import sys
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))        # film.py lies one folder up
from engine import *

LENGTH = 32.0
N = int(LENGTH * SR)
R = np.random.default_rng(11)
T = np.arange(N) / SR


def env(points):
    ts, vs = zip(*points)
    return np.interp(T, ts, vs)


def loud(part, points):
    """points: (time, loudness 0..1 as a share of the amplitude)."""
    return part.swell([(t, np.sqrt(max(0, v))) for t, v in points])


# ----- Short bows: cut out of long notes, so that every stroke bites -----
SLICES = {}


def bow(bank, preset, font, pitch):
    k = (bank, preset, font, pitch)
    if k not in SLICES:
        x = play(Part(bank, preset, font, human=0).note(0.05, 1.5, pitch, 118), 2.0)
        x = x / (np.sqrt((x[int(0.3 * SR):int(1.2 * SR)] ** 2).mean()) + 1e-9)
        SLICES[k] = (x, band(x, None, 2300, 1))
    return SLICES[k]


def strokes(desk, events, long=0.085, bite=0.5):
    """events: (time, pitch, force 0..1). Four different strokes take turns."""
    out = np.zeros((N, 2))
    L = int(0.36 * SR)
    t = np.arange(L) / SR
    scratch = band(R.normal(size=(6, L)).T, 1800, 7000, 1).T * np.exp(-t / 0.006)
    for i, (at, pitch, force) in enumerate(sorted(events)):
        bright, dark = bow(*desk, pitch)
        o = int((0.16 + 0.19 * (i % 5) + 0.013 * R.uniform()) * SR)
        s = bright[o:o + L] * force + dark[o:o + L] * (1 - force) * 0.9
        shape = np.minimum(1, t / 0.004) * (0.75 * np.exp(-np.maximum(0, t - 0.03) / long) + 0.25 * np.exp(-t / (long * 2.6)))
        shape *= np.clip((0.36 - t) / 0.05, 0, 1)
        s = s * shape[:, None] + bite * force * scratch[i % 6][:, None] * 0.9
        put(out, s, at + R.normal(0, 0.004), force ** 1.25)
    return out


# ----- Tones made from scratch -----
def tone(f, long, kind="sine", phase=0.0):
    """f: number or array of Hz."""
    n = int(long * SR)
    f = np.broadcast_to(np.asarray(f, float), (n,))
    p = 2 * np.pi * np.cumsum(f) / SR + phase
    if kind == "sine":
        return np.sin(p)
    # A saw without mirrored overtones: as many partials as fit.
    out = np.zeros(n)
    top = min(60, int(SR * 0.42 / max(20, f.max())))
    for k in range(1, top + 1):
        out += np.sin(k * p) / k
    return out * 0.6


def noise(long, low=None, high=None, seed=0, order=2):
    x = np.random.default_rng(seed).normal(size=(int(long * SR), 2))
    return band(x, low, high, order) if low or high else x


def boom(f0=95.0, f1=30.0, fall=0.10, ring=1.1, click=0.5, drive=1.6, seed=1):
    long = ring * 3.2
    t = np.arange(int(long * SR)) / SR
    f = f1 + (f0 - f1) * np.exp(-t / fall)
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / ring) * np.minimum(1, t / 0.002)
    body = np.tanh(body * drive) / np.tanh(drive)
    hit = noise(long, 60, 2600, seed, 1) * np.exp(-t / 0.018)[:, None]
    return np.column_stack([body, body]) + click * hit


def crash(long=2.6, low=900, seed=5, bright=1.0):
    """A cymbal: hundreds of partials that do not belong together, and air."""
    r = np.random.default_rng(seed)
    n = int(long * SR); t = np.arange(n) / SR
    out = np.zeros((n, 2))
    for k in range(150):
        f = np.exp(r.uniform(np.log(low * 0.45), np.log(13500)))
        a = r.uniform(0.2, 1.0) * (0.5 if f < 1500 else 1.0)
        d = long * 0.30 * (4200 / (f + 3200)) * r.uniform(0.7, 1.3)
        s = a * np.sin(2 * np.pi * f * t + r.uniform(0, 6.28)) * np.exp(-t / d)
        p = r.uniform(0.2, 0.8)
        out[:, 0] += s * (1 - p); out[:, 1] += s * p
    out /= np.abs(out).max()
    air = noise(long, 2800, 15000, seed + 1, 1) * np.exp(-t / (long * 0.17))[:, None]
    air /= np.abs(air).max()
    return (0.5 * out + 0.75 * bright * air) * np.minimum(1, t / 0.0015)[:, None]


def tamtam(long=5.0, seed=9):
    r = np.random.default_rng(seed)
    n = int(long * SR); t = np.arange(n) / SR
    out = np.zeros((n, 2))
    fs = [73.4, 110.0, 146.8, 220.0] + list(np.exp(r.uniform(np.log(300), np.log(7500), 120)))
    for k, f in enumerate(fs):
        rise = 0.015 + 0.45 * min(1, f / 2600) * r.uniform(0.5, 1.2)      # the highs bloom late
        w = 0.8 if k < 4 else r.uniform(0.15, 0.6) * (700 / (f + 700)) ** 0.5
        s = w * np.sin(2 * np.pi * f * t + r.uniform(0, 6.28)) * (1 - np.exp(-t / rise)) * np.exp(-t / (long * 0.33 * (500 / (f + 420)) ** 0.35))
        p = r.uniform(0.25, 0.75)
        out[:, 0] += s * (1 - p); out[:, 1] += s * p
    return out / np.abs(out).max()


def drum(f=73.4, long=0.55, hard=1.0, seed=1, stick=1.0):
    """A big skin drum: the five first ways a skin swings, the stick, the wood."""
    r = np.random.default_rng(seed)
    n = int(long * 4.5 * SR); t = np.arange(n) / SR
    bend = 1 + 0.30 * hard * np.exp(-t / 0.018)
    ph = 2 * np.pi * np.cumsum(f * bend) / SR
    x = sum(a * np.sin(k * ph + r.uniform(0, 1.5)) * np.exp(-t / (long * d)) for k, a, d in ((1, 1.0, 1.0), (1.594, 0.55, 0.42), (2.136, 0.38, 0.30), (2.653, 0.22, 0.22), (3.156, 0.16, 0.16), (4.06, 0.10, 0.10)))
    x = np.tanh(x * (0.9 + 0.8 * hard)) * np.minimum(1, t / 0.0012)
    skin = band(r.normal(size=(n, 2)), 90, 900, 1) * np.exp(-t / 0.045)[:, None] * 0.75
    tip = band(r.normal(size=(n, 2)), 1500, 8000, 1) * np.exp(-t / 0.0055)[:, None] * 1.25 * stick * hard ** 1.3
    wood = (np.sin(2 * np.pi * 1130 * t) + 0.6 * np.sin(2 * np.pi * 1790 * t)) * np.exp(-t / 0.011) * 0.30 * stick * hard
    q = r.uniform(0.38, 0.62)
    return np.column_stack([x * (1 - q) * 2, x * q * 2]) * 0.8 + skin * hard + tip + wood[:, None]


def drums(events, spread=0.011, men=3, seed=5):
    """events: (time, Hz, length, force). Every stroke by several players who are never quite together."""
    r = np.random.default_rng(seed)
    out = np.zeros((N, 2)); made = {}
    for at, f, long, force in events:
        for m in range(men):
            hard = round(min(1.0, force * (0.88 + 0.12 * m / max(1, men - 1))) * 8) / 8
            k = (f, long, hard, m, int(r.integers(0, 2)))
            if k not in made:
                d = drum(f * (1 + 0.006 * (m - 1)), long, max(0.12, hard), 31 * m + k[4] * 7 + int(f), 1.0)
                made[k] = seat(d, (m - (men - 1) / 2) * 0.55, 1.0)
            put(out, made[k], at + (0 if m == 0 else abs(r.normal(0, spread))), (force ** 1.5) / men ** 0.7)
    return out


def air_(x, much=0.10):
    """Gives overtones back to sounds that have lost them."""
    h = band(x, 2200, 7500, 2)
    e = np.sqrt((h ** 2).mean()) + 1e-9
    h = np.tanh(h / e * 0.5) * e * 2
    return x + band(np.abs(h) - np.abs(h).mean(0) + 0.5 * h, 5200, None, 2) * much * 6


def ear(x):
    """How the ear weighs it (the K curve of the loudness norm)."""
    return band(shelf(x, 1680, 4.0), 38, None, 2)


def moment_(x, long=0.3):
    n = int(long * SR)
    e = (ear(x) ** 2).sum(1)
    e = np.concatenate([[0], np.cumsum(e)])
    i = np.arange(len(x))
    a, b = np.clip(i - n // 2, 0, len(x)), np.clip(i + n // 2, 0, len(x))
    return -0.691 + 10 * np.log10((e[b] - e[a]) / n + 1e-10)


def ride(x, anchors, reach=11.0):
    """The hand on the fader: at every anchor (time, loudness, from, to) the moment gets as loud as it is meant to be."""
    e = np.concatenate([[0], np.cumsum((ear(x) ** 2).sum(1))])
    ts, gs = [], []
    for t, want, a, b in anchors:
        if a is None:                       # let go: only so much more or less than before
            ts.append(t); gs.append(gs[-1] + want)
            continue
        i, j = int((t + a) * SR), int((t + b) * SR)
        i, j = max(0, i), min(len(x), j)
        have = -0.691 + 10 * np.log10((e[j] - e[i]) / max(1, j - i) + 1e-10)
        ts.append(t); gs.append(float(np.clip(want - have, -reach, reach)))
    g = np.interp(np.arange(len(x)) / SR, ts, gs)
    return x * db(g)[:, None], list(zip(ts, [round(v, 1) for v in gs]))


def whoosh(rise, fall, low, high, seed=1, pan=(-0.6, 0.6), power=2.2):
    """Air that rushes past; its loudest moment is rise seconds after its start."""
    long = rise + fall
    n = int(long * SR); t = np.arange(n) / SR
    shape = np.where(t < rise, np.clip(t / rise, 0, 1) ** power, np.clip(1 - (t - rise) / fall, 0, 1) ** 1.7)
    x = noise(long, None, None, seed)
    out = np.zeros((n, 2))
    # Three bands that open one after the other.
    for f, w in ((low, 1.0), (np.sqrt(low * high), 0.8), (high, 0.6)):
        out += band(x, f * 0.6, f * 1.6, 2) * (shape ** (0.8 + f / high * 1.6))[:, None] * w
    p = np.interp(t, [0, long], pan)
    a = (p + 1) * np.pi / 4
    m = out.mean(1)
    out = 0.35 * out + 0.65 * np.column_stack([m * np.cos(a), m * np.sin(a)]) * np.sqrt(2)
    return out / np.abs(out).max()


def wingbeat(seed=1, hard=1.0, up=1.0):
    """One beat of a great wing; the stroke is at its hardest 0.11 s after the start. Air that is pressed away (most of it
    between 90 and 700 Hz), the weight behind it, the flutter of the feathers, and the lighter way up."""
    r = np.random.default_rng(seed)
    n = int(1.15 * SR); t = np.arange(n) / SR
    u = t / (0.11 * r.uniform(0.92, 1.08))
    down = (u * np.exp(1 - u)) ** 1.35
    back = np.exp(-((t - 0.49) / 0.075) ** 2)
    air = r.normal(size=(n, 2)) * 0.55 + r.normal(size=(n, 1)) * 0.85
    flutter = band(r.normal(size=(n, 1)), 22, 48, 1)[:, 0]; flutter = 1 + 0.42 * np.clip(flutter / flutter.std(), -1.8, 1.8)
    out = np.zeros((n, 2))
    for f, a_, b_ in ((62, -11, -30), (120, -1, -21), (215, 0, -14), (380, -0.5, -10), (680, -3, -9), (1200, -7, -10), (2200, -11.5, -13), (4200, -16, -17), (8200, -21, -22)):
        x = band(air, f * 0.72, f * 1.39, 2); x /= np.sqrt((x ** 2).mean())
        tight = 1 + 0.16 * np.log2(f / 120)         # the high parts are heard only while the wing is fast
        shape = db(a_) * hard ** (0.15 * max(0, np.log2(f / 120))) * down ** tight + db(b_) * up * back
        out += x * (shape * (flutter if f > 250 else 1.0))[:, None]
    sink = 52 + 74 * np.exp(-t / 0.055)
    weight = np.sin(2 * np.pi * np.cumsum(sink) / SR) * down ** 1.2
    out += 0.52 * weight[:, None]
    return out * np.minimum(1, t / 0.004)[:, None] * np.clip((1.15 - t) / 0.2, 0, 1)[:, None] / np.abs(out).max()


def heart(hard=1.0):
    out = np.zeros((int(1.1 * SR), 2))
    put(out, boom(74, 41, 0.035, 0.13, 0.10, 1.2, 21), 0.0, 1.0 * hard)
    put(out, boom(64, 37, 0.035, 0.15, 0.06, 1.2, 22), 0.19, 0.62 * hard)
    return out


def braam(notes, long=1.9, seed=3, bite=1.0):
    """The big dark horn of the cinema: many saws, a throat that opens and closes, distortion."""
    r = np.random.default_rng(seed)
    total = long + 1.4
    n = int(total * SR); t = np.arange(n) / SR
    sag = 1 - 0.012 * np.clip((t - long * 0.6) / (total - long * 0.6), 0, 1) ** 2
    out = np.zeros((n, 2))
    for p, w in notes:
        f = 440 * 2 ** ((midi(p) - 69) / 12)
        for k in range(5):
            cents = r.normal(0, 7)
            s = tone(f * 2 ** (cents / 1200) * sag * (1 + 0.0012 * np.sin(2 * np.pi * r.uniform(3, 6) * t + r.uniform(0, 6))), total, "saw", r.uniform(0, 6.28)) * w
            q = 0.5 + 0.42 * (k - 2) / 2
            out[:, 0] += s * (1 - q); out[:, 1] += s * q
    out /= np.abs(out).max()
    cut = [(0, 0.0), (0.05, 1.0), (0.35, 0.72), (long * 0.7, 0.42), (total, 0.0)]
    o = np.interp(t, *zip(*cut))[:, None]
    dark, mid_, high = band(out, None, 260, 2), band(out, 200, 1100, 1), band(out, 900, 4200, 1)
    x = dark * 1.1 + mid_ * (0.25 + 1.1 * o) + high * 1.2 * bite * o ** 1.6
    x = np.tanh(x * 2.4)
    x = bell(x, 420, 3.5, 1.2); x = bell(x, 1250, 3.0 * bite, 1.6)
    shape = np.interp(t, [0, 0.022, 0.25, long, total], [0, 1, 0.86, 0.55, 0]) ** 1.2
    return x * shape[:, None] / np.abs(x).max()


def riser(long, seed=8, low=220.0, up=2.0):
    n = int(long * SR); t = np.arange(n) / SR; u = t / long
    x = noise(long, None, None, seed)
    out = np.zeros((n, 2))
    for i, f in enumerate((400, 900, 2000, 4300, 8200)):
        out += band(x, f * 0.7, f * 1.4, 2) * (np.exp(-((u - (i + 0.8) / 5.2) / 0.28) ** 2) * (1.0 - 0.10 * i))[:, None]
    out /= np.abs(out).max()
    tones = np.zeros(n)
    for k, d in enumerate((0.0, 0.07, -0.06, 7.03, 12.0)):
        tones += tone(low * 2 ** (d / 12) * 2 ** (up * u ** 1.5), long, "saw", k) * (0.8 if k < 3 else 0.4)
    tones = band(tones[:, None], 200, 3000, 1)[:, 0]
    tones /= np.abs(tones).max()
    beat = 0.72 + 0.28 * np.sin(2 * np.pi * np.cumsum(4 + 14 * u ** 2) / SR)
    return (0.75 * out + 0.45 * np.column_stack([tones, tones]) * beat[:, None]) * (u ** 2.1)[:, None]


def cry(long=1.0, high=1.0, seed=4):
    """The call of the phoenix: a bird of prey, but bigger than any."""
    r = np.random.default_rng(seed)
    n = int((long + 0.25) * SR); t = np.arange(n) / SR
    f = np.interp(t, [0, 0.05, 0.13, 0.45 * long, long, long + 0.25], [1250, 1980, 2240, 1960, 1500, 1180]) * high
    f = f * (1 + 0.012 * np.sin(2 * np.pi * (6.5 * t + 2 * t * t)) + 0.004 * band(r.normal(size=(n, 1)), None, 60, 1)[:, 0] * 20)
    p = 2 * np.pi * np.cumsum(f) / SR
    rough = 0.70 + 0.30 * np.sin(2 * np.pi * np.cumsum(76 + 18 * np.sin(5 * t)) / SR)
    x = np.zeros(n)
    for k, a in ((0.5, 0.42), (1, 1.0), (1.5, 0.18), (2, 0.62), (3, 0.36), (4, 0.16), (5, 0.08)):
        x += a * np.sin(k * p + r.uniform(0, 6.28))
    breath = band(r.normal(size=(n, 1)), 1800, 5200, 1)[:, 0]
    x = np.tanh(x * 0.9) * rough + 0.55 * breath * (0.5 + 0.5 * rough)
    shape = np.interp(t, [0, 0.03, 0.12, 0.5 * long, long, long + 0.25], [0, 0.8, 1.0, 0.78, 0.35, 0.0])
    x = x * shape
    return np.column_stack([x, np.roll(x, int(0.0004 * SR))]) / np.abs(x).max()


def bell_run(notes, start, step, out, force=1.0):
    """Little lights: clear bells made of four partials."""
    for i, p in enumerate(notes):
        f = 440 * 2 ** ((midi(p) - 69) / 12)
        t = np.arange(int(1.8 * SR)) / SR
        s = sum(a * np.sin(2 * np.pi * f * k * t) * np.exp(-t / d) for k, a, d in ((1, 1.0, 0.55), (2.0, 0.35, 0.35), (3.01, 0.22, 0.16), (5.4, 0.12, 0.06)))
        q = 0.5 + 0.35 * np.sin(i * 2.4)
        put(out, np.column_stack([s * (1 - q), s * q]) * 1.4 * np.minimum(1, t / 0.001)[:, None], start + i * step, force * (0.75 + 0.25 * ((i % 4) == 0)))


# ----- The harmony -----
CHORDS = [(4.0, 5.0, "D", "m"), (5.0, 6.0, "Bb", "M"), (6.0, 6.5, "F", "M"), (6.5, 7.0, "C", "M"),
          (18.5, 20.5, "D", "M"), (20.5, 21.5, "F", "M"), (21.5, 22.5, "C", "M"), (22.5, 24.5, "G", "M"), (24.5, 25.5, "A", "4"), (25.5, 26.5, "A", "M")]
ROOT3 = {"D": 50, "Bb": 46, "F": 53, "C": 48, "G": 55, "A": 57}      # around the third octave
THIRD = {"m": 3, "M": 4, "4": 5}


def chord_at(t):
    for a, b, n, k in CHORDS:
        if a - 1e-6 <= t < b - 1e-6:
            return n, k
    return "D", "m"


THEME_MINOR = [(4.0, 0.75, "A3"), (4.75, 0.25, "D4"), (5.0, 0.75, "F4"), (5.75, 0.25, "E4"), (6.0, 0.5, "A4"), (6.5, 0.46, "G4")]
THEME_MAJOR = [(18.5, 0.75, "A3"), (19.25, 0.25, "D4"), (19.5, 0.75, "F#4"), (20.25, 0.25, "E4"), (20.5, 1.0, "A4"), (21.5, 0.75, "G4"), (22.25, 0.25, "E4"),
               (22.5, 0.75, "D4"), (23.25, 0.25, "G4"), (23.5, 0.75, "B4"), (24.25, 0.25, "A4"), (24.5, 1.0, "D5"), (25.5, 0.75, "C#5"), (26.25, 0.25, "E5"), (26.5, 1.7, "D5")]
CHOIR = [(4.0, 1.0, "D3 A3 D4 F4 A4"), (5.0, 1.0, "D3 Bb3 D4 F4 Bb4"), (6.0, 0.5, "F3 A3 C4 F4 C5"), (6.5, 0.45, "E3 G3 C4 E4 C5"),
         (18.5, 2.0, "D3 A3 D4 F#4 A4 D5"), (20.5, 1.0, "F3 A3 C4 F4 A4 C5"), (21.5, 1.0, "E3 G3 C4 E4 G4 C5"), (22.5, 2.0, "D3 G3 B3 D4 G4 B4"), (24.5, 1.0, "E3 A3 D4 E4 A4 D5"),
         (25.5, 1.0, "E3 A3 C#4 E4 A4 C#5"), (26.5, 1.8, "D3 A3 D4 F#4 A4 D5 F#5")]
LOWBRASS = [(4.0, 1.0, "D2 A2 D3"), (5.0, 1.0, "Bb1 F2 D3"), (6.0, 0.5, "F2 C3 A3"), (6.5, 0.45, "C2 G2 E3"),
            (18.5, 2.0, "D2 A2 D3 F#3"), (20.5, 1.0, "F2 C3 F3 A3"), (21.5, 1.0, "C2 G2 C3 E3"), (22.5, 2.0, "G2 D3 G3 B3"), (24.5, 1.0, "A2 E3 A3 D4"), (25.5, 1.0, "A2 E3 A3 C#4"), (26.5, 1.6, "D2 A2 D3 F#3 A3")]
BASS = [(4.0, 1.0, "D2"), (5.0, 1.0, "Bb1"), (6.0, 0.5, "F2"), (6.5, 0.45, "C2"),
        (15.0, 1.5, "Bb1"), (16.5, 2.0, "C2"), (18.5, 2.0, "D2"), (20.5, 1.0, "F2"), (21.5, 1.0, "C2"), (22.5, 2.0, "G2"), (24.5, 2.0, "A1"), (26.5, 1.8, "D2")]
split = lambda s: s.split()
