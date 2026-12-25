"""The phoenix's wings and its cry. Both are put together out of real recordings that are in the public domain (CC0, see
recordings/README.md): heavy cloth swung like a wing, and the call of a red-tailed hawk, slowed down until it is huge."""
import os
import subprocess
import tempfile
from fractions import Fraction
import numpy as np
import soundfile
from scipy import signal
from engine import SR, band, bell, db, hall, shelf, wash

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "recordings")
PEAK, LONG = 0.30, 0.95          # every take of the wings: its loudest moment and its length, in seconds
LEAD = 0.26                      # a beat made here strikes so long after its start
FILES = {}


def recording(name):
    if name not in FILES:
        FILES[name] = soundfile.read(os.path.join(HERE, name + ".flac"), dtype="float64")[0]
    return FILES[name]


def slower(x, rate):
    """Played at another speed, as on a tape: slower is deeper and bigger."""
    f = Fraction(rate).limit_denominator(60)
    return signal.resample_poly(x, f.denominator, f.numerator)


def ends(x, rise, fall):
    x = x.copy(); a, b = int(rise * SR), int(fall * SR)
    x[:a] *= np.sin(np.linspace(0, np.pi / 2, a)) ** 2
    x[-b:] *= np.cos(np.linspace(0, np.pi / 2, b)) ** 2
    return x


def take(name, i, rate, before, after, rise=0.05, fall=0.16):
    """One take, cut around its loudest moment, as loud as any other."""
    x = recording(name); n = int(round(LONG * SR)); i %= len(x) // n
    x = slower(x[i * n:(i + 1) * n], rate); p = int(PEAK / rate * SR)
    a = max(0, p - int(before * SR)); b = min(len(x), p + int(after * SR))
    x = np.concatenate([np.zeros(max(0, int(before * SR) - p)), ends(x[a:b], rise, fall)])
    loud = band(x, 140, 6000, 1)
    m = int(0.10 * SR); q = int(before * SR)
    return x / (np.sqrt((loud[max(0, q - m // 2):q + m] ** 2).mean()) + 1e-9)


def add(into, x, at, gain=1.0, pan=0.0):
    i = int(round(at * SR)); n = min(len(x), len(into) - i)
    a = (pan + 1) * np.pi / 4
    into[i:i + n] += np.column_stack([x[:n] * np.cos(a), x[:n] * np.sin(a)]) * np.sqrt(2) * gain


def wing(i, near=1.0, back=1.0, big=1.0):
    """One beat of a wing as long as a house: the air gathers, the wing strikes (at LEAD), it folds and comes back up.
    No two beats are the same take. near: how much of the cloth's edge one hears, back: the way up, big: slower and deeper."""
    r = np.random.default_rng(900 + i)
    out = np.zeros((int(1.5 * SR), 2))
    speed = r.uniform(0.94, 1.06) / big
    # The stroke itself: the blow of the air.
    body = take("wing_strokes", (0, 3, 1, 4, 2, 5, 7, 6)[i % 8], 0.80 * speed, 0.20, 0.46, 0.08, 0.26)
    body = shelf(shelf(band(body, 48, None, 2), 130, -7.0, high=False), 900, 5.0)
    add(out, body, LEAD - 0.20, 1.0)
    # The skin and the feathers that hold it: one wing on either side.
    for side, k, late in ((-0.55, (2, 0, 3, 1, 5, 4)[i % 6], 0.0), (0.55, (3, 1, 0, 2, 4, 5)[i % 6], 0.011)):
        skin = take("wing_leather", k, 0.74 * speed, 0.25, 0.38, 0.17, 0.26)
        skin = shelf(band(skin, 170, 9000, 1), 1100, 6.0)
        add(out, skin, LEAD - 0.25 + late, 0.80 * (0.55 + 0.45 * near), side)
    # The weight behind it, felt more than heard.
    t = np.arange(int(0.6 * SR)) / SR
    push = np.sin(2 * np.pi * np.cumsum(43 + 30 * np.exp(-t / 0.07)) / SR) * np.minimum(1, t / 0.035) * np.exp(-t / 0.12)
    add(out, ends(push, 0.004, 0.2), LEAD - 0.035, 1.15 * big)
    # The way up: lighter, softer, brighter.
    up = take("wing_returns", i, 0.92 * speed, 0.15, 0.24, 0.13, 0.20)
    add(out, shelf(band(up, 260, 8000, 1), 1100, 6.0), LEAD + 0.36 * big - 0.15 + r.uniform(-0.012, 0.012), 0.30 * back, r.uniform(-0.3, 0.3))
    return out


def pitched(x, share):
    """The same sound at another pitch and as long as before."""
    a, b = tempfile.mktemp(suffix=".wav"), tempfile.mktemp(suffix=".wav")
    soundfile.write(a, x / np.abs(x).max() * 0.8, SR, subtype="FLOAT")
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", a, "-af", f"rubberband=pitch={share}:formant=shifted:transients=smooth", "-c:a", "pcm_f32le", b], check=True)
    y = soundfile.read(b)[0]; os.unlink(a); os.unlink(b)
    return y[:len(x)] if len(y) >= len(x) else np.pad(y, (0, len(x) - len(y)))


def even(x, much=0.55, long=0.05):
    """Holds a cry that would die away at once."""
    n = int(long * SR); e = np.sqrt(np.convolve(x ** 2, np.hanning(n) / np.hanning(n).sum(), "same"))
    return x / (e / e.max() + 0.03) ** much


def scream(rate=0.56):
    """The cry of the phoenix, dry: about one and a third seconds, from high up slowly falling."""
    n = int(0.90 * SR); hawk = recording("hawk")
    main = ends(even(slower(hawk[n:2 * n], rate)), 0.03, 0.30)
    other = ends(even(slower(hawk[2 * n:3 * n], rate * 0.985)), 0.05, 0.35)      # a second throat, a little beside the first
    far = ends(even(band(slower(recording("hawk_far"), rate * 1.18), 1100, None, 2)), 0.05, 0.4)
    deep = pitched(main, 0.5)
    level = lambda x: x / (np.sqrt((x ** 2).mean()) + 1e-9)
    out = np.zeros((int(1.75 * SR), 2))
    add(out, level(main), 0.02, 1.0)
    add(out, level(other), 0.035, 0.30, -0.5); add(out, level(far), 0.03, 0.22, 0.5)
    add(out, level(band(deep, 180, 2600, 1)), 0.02, 0.62)                                # an octave lower: the size of the bird
    out = np.tanh(out * 0.55) / 0.55
    out = shelf(bell(bell(out, 2900, -4.0, 0.9), 700, 2.0, 0.8), 5200, -5.0)             # full instead of shrill
    return out / np.abs(out).max()


def cry_in(room, x=None, dry=1.0, answer=0.34, echo=0.16, still=2.2):
    """The cry in a wide dark space: its hall and two far walls that throw it back. After `still` seconds it is silent."""
    x = scream() if x is None else x
    y = np.vstack([x, np.zeros((int(1.6 * SR), 2))])
    wet = band(wash(y, room), 260, 4200, 1)
    out = dry * y + answer * wet
    for late, much, side in ((0.33, 1.0, -0.6), (0.61, 0.55, 0.6)):
        d = int(late * SR); e = band(np.vstack([np.zeros((d, 2)), y])[:len(y)], 350, 2100, 1).mean(1)
        a = (side + 1) * np.pi / 4
        out += echo * much * np.column_stack([e * np.cos(a), e * np.sin(a)]) * np.sqrt(2)
    t = np.arange(len(out)) / SR
    return out * np.interp(t, [0, still - 0.75, still], [1, 1, 0])[:, None] ** 1.6
