"""The music of the Tiki film, written and played by this script: python3 tiki_lagoon.py out.wav

An original piece in D minor at 100 beats a minute, for marimba, upright bass, log drums, congas, a big
drum, shaker, conch and bamboo flute. No samples: every instrument is worked out here from its partials.

Its form follows the film (fx/TikiAnimation): the lagoon (0 to 2.4 s) with the conch when the tower breaks
through the water, two bars of climbing (one row of the tower is half a bar), the build-up of the finale
from 7.2 s, and the theme on the flute from 9.0 s, when the Dye appears. The big drum plays where
fx/TikiBeat says, because the picture pulses with it.
"""
import sys
import wave

import numpy as np

RATE = 44100
BEAT = 0.6
STEP = BEAT / 4
CLIMB = 2.4
FINALE = 7.2
THEME = 9.0
BAR = 4 * BEAT
THEME_BARS = 12
END = THEME + THEME_BARS * BAR
LENGTH = END + 3.0
rng = np.random.default_rng(26)

dry = np.zeros((int(LENGTH * RATE), 2))
wet = np.zeros_like(dry)


def hz(note):
    """The frequency of a MIDI note."""
    return 440.0 * 2.0 ** ((note - 69) / 12)


def clock(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def band(x, low, high, soft=0.35):
    """Keeps what lies between two frequencies, with soft edges."""
    n = len(x)
    f = np.fft.rfftfreq(n, 1 / RATE)
    lf = np.log2(np.maximum(f, 1.0))
    gain = 1 / (1 + np.exp(-(lf - np.log2(max(low, 1.0))) / soft * 4)) if low > 0 else np.ones_like(f)
    if high < RATE / 2:
        gain = gain / (1 + np.exp((lf - np.log2(high)) / soft * 4))
    return np.fft.irfft(np.fft.rfft(x) * gain, n)


def put(sound, at, gain=1.0, pan=0.0, room=0.25):
    """Lays a sound into the mix: pan from -1 (left) to 1 (right), room is how much of it the reverb gets."""
    start = int(max(0.0, at) * RATE)
    sound = sound[:len(dry) - start]
    angle = (pan + 1) * np.pi / 4
    both = np.stack([sound * np.cos(angle), sound * np.sin(angle)], axis=1) * gain * 1.414
    dry[start:start + len(sound)] += both
    wet[start:start + len(sound)] += both * room


def human(amount=0.006):
    return float(rng.normal(0.0, amount))


# ----- The instruments -----

def fade(x, seconds=0.004):
    n = int(seconds * RATE)
    x[-n:] *= np.linspace(1, 0, n)
    return x


def marimba(note, hard=0.5):
    f = hz(note)
    t = clock(1.5 if note < 60 else 1.0)
    ring = 0.52 * (220.0 / f) ** 0.55
    x = np.sin(2 * np.pi * f * t) * np.exp(-t / ring)
    x += 0.30 * hard * np.sin(2 * np.pi * 3.98 * f * t + 0.3) * np.exp(-t / (ring * 0.16))
    x += 0.13 * hard * np.sin(2 * np.pi * 9.9 * f * t) * np.exp(-t / (ring * 0.05))
    knock = band(rng.normal(size=len(t)), 300, 2600) * np.exp(-t / 0.006)
    x = x + 0.35 * hard * knock
    x *= 1 - np.exp(-t / 0.0012)
    return fade(x)


def bass(note, length=0.5):
    f = hz(note)
    t = clock(length + 0.12)
    x = np.zeros_like(t)
    slide = 1 + 0.012 * np.exp(-t / 0.03)
    phase = 2 * np.pi * np.cumsum(f * slide) / RATE
    for n in range(1, 13):
        pluck = abs(np.sin(np.pi * n * 0.28)) / n ** 1.15
        x += pluck * np.sin(n * phase) * np.exp(-t * (1.6 + 0.9 * n))
    x += 0.12 * band(rng.normal(size=len(t)), 500, 2500) * np.exp(-t / 0.008)
    x *= 1 - np.exp(-t / 0.004)
    x *= np.where(t < length, 1.0, np.exp(-(t - length) / 0.03))
    return fade(x)


def log_drum(f, hard=0.7):
    """A slit drum: a hollow log with two tongues."""
    t = clock(0.5)
    x = np.zeros_like(t)
    for ratio, loud, ring in ((1, 1, 0.13), (1.51, 0.35, 0.08), (2.74, 0.30 * hard, 0.045), (5.2, 0.14 * hard, 0.02)):
        x += loud * np.sin(2 * np.pi * f * ratio * t * (1 + 0.02 * np.exp(-t / 0.01))) * np.exp(-t / ring)
    x += 0.5 * hard * band(rng.normal(size=len(t)), 700, 4200) * np.exp(-t / 0.004)
    return fade(x)


def big_drum(hard=1.0):
    t = clock(1.1)
    f = 58 + 62 * np.exp(-t / 0.035)
    x = np.sin(2 * np.pi * np.cumsum(f) / RATE) * np.exp(-t / 0.30)
    x += 0.35 * np.sin(2 * np.pi * np.cumsum(f * 1.59) / RATE) * np.exp(-t / 0.13)
    x += 0.9 * hard * band(rng.normal(size=len(t)), 90, 1100) * np.exp(-t / 0.022)
    return fade(np.tanh(1.5 * x) / 1.2)


def conga(f, slap=0.0):
    t = clock(0.45)
    pitch = f * (1 + 0.10 * np.exp(-t / 0.012))
    x = np.sin(2 * np.pi * np.cumsum(pitch) / RATE) * np.exp(-t / (0.16 - 0.11 * slap))
    x += 0.4 * np.sin(2 * np.pi * np.cumsum(pitch * 1.6) / RATE) * np.exp(-t / 0.05)
    x += (0.25 + 1.1 * slap) * band(rng.normal(size=len(t)), 900, 5200) * np.exp(-t / (0.007 + 0.012 * slap))
    return fade(x)


def shaker(loud):
    t = clock(0.13)
    shape = np.exp(-((t - 0.018) / 0.010) ** 2) * 0.5 + np.exp(-((t - 0.052) / 0.017) ** 2)
    return loud * band(rng.normal(size=len(t)), 4200, 11000) * shape


def flute(note, length, before=None):
    """A bamboo flute: a breathy tone that slides in from the note before and starts to tremble."""
    f = hz(note)
    t = clock(length + 0.10)
    bend = 0.0 if before is None else (before - note) * np.exp(-t / 0.022)
    if before is None:
        bend = -0.6 * np.exp(-t / 0.035)
    tremble = 0.22 * np.clip((t - 0.22) / 0.35, 0, 1) * np.sin(2 * np.pi * 5.3 * t)
    phase = 2 * np.pi * np.cumsum(f * 2.0 ** ((bend + tremble) / 12)) / RATE
    swell = 1 - np.exp(-t / 0.035)
    body = swell * (0.90 + 0.10 * np.sin(2 * np.pi * 5.3 * t + 0.7) * np.clip((t - 0.2) / 0.3, 0, 1))
    x = np.sin(phase) + 0.26 * np.sin(2 * phase + 0.4) + 0.13 * np.sin(3 * phase) + 0.03 * np.sin(4 * phase)
    breath = band(rng.normal(size=len(t)), f * 0.9, f * 3.5)
    chiff = band(rng.normal(size=len(t)), 1200, 6000) * np.exp(-t / 0.03)
    x = body * (x + 0.20 * breath) + 0.20 * chiff
    x *= np.where(t < length, 1.0, np.exp(-(t - length) / 0.028))
    return fade(x)


def conch(note, length, loud=1.0):
    """A blown conch shell: a rough tone that rises into its pitch and opens up."""
    f = hz(note)
    t = clock(length + 0.5)
    env = np.clip(t / 0.16, 0, 1) ** 1.4 * np.where(t < length, 1.0, np.exp(-(t - length) / 0.13))
    out = np.zeros_like(t)
    for detune in (-0.06, 0.0, 0.07):
        bend = detune - 2.6 * np.exp(-t / 0.10) + 0.12 * np.sin(2 * np.pi * 4.6 * t) * np.clip(t - 0.3, 0, 1)
        phase = 2 * np.pi * np.cumsum(f * 2.0 ** (bend / 12)) / RATE
        for n in range(1, 15):
            out += np.sin(n * phase + n * detune * 9) / n * env ** (0.8 + 0.22 * n) * np.exp(-n / 7.0)
    out += 0.35 * env * band(rng.normal(size=len(t)), 250, 1500)
    return fade(loud * out / 2.6)


def shout(note, loud=1.0, length=0.17):
    """A few men who shout "ho!": rough voices through the resonances of an open o."""
    t = clock(length + 0.22)
    total = np.zeros_like(t)
    env = np.clip(t / 0.014, 0, 1) * np.where(t < length, 1.0, np.exp(-(t - length) / 0.045))
    for voice in range(7):
        late = int(abs(rng.normal(0, 0.010)) * RATE)
        f = hz(note + rng.choice([0, 0, -12, 7, 0])) * 2 ** (rng.normal(0, 0.18) / 12)
        drop = 1.12 - 0.20 * np.clip(t / length, 0, 1.4)
        phase = np.cumsum(f * drop * (1 + 0.012 * rng.normal(size=len(t)).cumsum() / 200)) / RATE
        saw = 2 * (phase % 1) - 1
        x = (saw + 0.35 * rng.normal(size=len(t))) * env
        total += np.roll(x, late)
    voice = 1.0 * band(total, 380, 640, 0.25) + 0.8 * band(total, 760, 1050, 0.25) + 0.22 * band(total, 2300, 2900, 0.25)
    return fade(loud * voice / 3.2)


def swell(length):
    """A rush of air that grows until it breaks off: into the theme."""
    t = clock(length)
    x = rng.normal(size=len(t))
    low, high = band(x, 200, 900), band(x, 1500, 7000)
    u = t / length
    return fade((low * (1 - u) + high * u) * u ** 2.6, 0.012)


# ----- The piece -----

# The big drum over two bars, in sixteenths; the same as KICKS in fx/TikiBeat.
KICKS = [0, 6, 8, 14, 16, 22, 26, 28]
CONGAS = "s.oO..s.o.oO..oO"
LOGS = [(0, 98), (3, 147), (5, 98), (8, 131), (11, 147), (13, 98), (14, 131)]

# One chord a bar: Dm, B flat, G minor, A.
CHORDS = {
    "Dm": (38, [62, 65, 69, 74, 77]),
    "Bb": (34, [62, 65, 70, 74, 77]),
    "Gm": (43, [62, 67, 70, 74, 79]),
    "A": (45, [61, 64, 69, 73, 76]),
    "C": (36, [60, 64, 67, 72, 76]),
}
# The marimba's figure: which note of the chord on which sixteenth.
FIGURE = [(0, 0), (2, 2), (3, 3), (5, 1), (6, 2), (8, 4), (10, 3), (11, 2), (13, 1), (14, 3)]
BASS = [(0, 0, 0.42), (3, 0, 0.2), (6, 7, 0.36), (10, 12, 0.18), (11, 7, 0.18), (14, 0, 0.24)]


def drums(at, bar, steps=16, loud=1.0, kick=True):
    for i in range(steps):
        when = at + i * STEP
        accent = 1.0 if i % 4 == 2 else 0.62 if i % 2 == 0 else 0.40
        put(shaker(accent), when + human(0.003), 0.16 * loud, 0.35, 0.10)
        hit = CONGAS[i]
        if hit != ".":
            f, slap, pan = {"s": (330, 1.0, -0.30), "o": (235, 0.0, -0.38), "O": (176, 0.0, -0.22)}[hit]
            put(conga(f, slap), when + human(), 0.30 * loud * (0.85 + 0.3 * rng.random()), pan, 0.22)
    for i, f in LOGS:
        if i < steps:
            put(log_drum(f * 1.5), at + i * STEP + human(), 0.36 * loud * (1.0 if i % 8 == 0 else 0.75), 0.42, 0.25)
    if kick:
        for i in KICKS:
            if bar % 2 * 16 <= i < bar % 2 * 16 + steps:
                put(big_drum(), at + (i % 16) * STEP, 0.62 * loud, 0.0, 0.16)


def harmony(at, chord, steps=16, loud=1.0, high=False):
    root, notes = CHORDS[chord]
    for i, n in FIGURE:
        if i < steps:
            note = notes[n]
            put(marimba(note, 0.45 + 0.35 * (i % 8 == 0)), at + i * STEP + human(), 0.27 * loud * (1.15 if i % 8 == 0 else 0.9), -0.28, 0.25)
            if high and i % 4 != 1:
                put(marimba(note + 12, 0.7), at + i * STEP + human(), 0.10 * loud, 0.30, 0.35)
    for i, up, length in BASS:
        if i < steps:
            put(bass(root + up if root + up < 52 else root + up - 12, length), at + i * STEP + human(0.004), 0.50 * loud, 0.03, 0.06)


# The lagoon: drops on the marimba, drums from far away, the conch when the tower breaks through.
for i, note in ((0, 74), (2, 69), (3, 77), (5, 74), (6, 81), (8, 69), (10, 74), (11, 77), (12, 81), (13, 86)):
    put(marimba(note, 0.5), i * STEP + human(), 0.12 + 0.012 * i, -0.4 + 0.06 * i, 0.6)
for i in range(16):
    put(shaker(0.5 + 0.03 * i), i * STEP, 0.05 + 0.007 * i, 0.35, 0.2)
for i, f in ((0, 98), (3, 147), (6, 98), (7, 131)):
    put(log_drum(f * 1.5, 0.4), i * STEP, 0.22, 0.42, 0.6)
put(big_drum(), 1.2, 0.75, 0.0, 0.45)
put(conch(50, 0.95), 1.2, 0.44, -0.10, 0.5)
put(conch(57, 0.85), 1.27, 0.22, 0.25, 0.5)
for i in range(6):
    put(big_drum(0.8), 1.2 + (3 + i * 0.83) * STEP, 0.16 + 0.07 * i, 0.12 * (-1) ** i, 0.3)

# Climbing: two bars, one row of the tower every half bar, a shout on each row's verdict.
for bar, chord in enumerate(("Dm", "Bb")):
    at = CLIMB + bar * BAR
    drums(at, bar)
    harmony(at, chord, high=bar == 1)
for row in range(4):
    at = CLIMB + row * 2 * BEAT
    put(shout(50 + [0, 0, 3, 5][row]), at + 6 * STEP, 0.42 + 0.05 * row, 0.10 * (-1) ** row, 0.45)
    for k in range(2 + (row > 1)):
        put(marimba(86 + [0, 0, 3, 5][row] - 12 * (k % 2), 0.9), at + 6 * STEP + k * STEP / 2, 0.11, 0.35, 0.5)

# The finale: the drums roll, the conch calls, everything rises.
for i in range(12):
    at = FINALE + i * STEP
    put(shaker(0.6 + 0.04 * i), at, 0.17, 0.35, 0.15)
    note = [57, 61, 64, 67, 69, 73, 76, 79, 81, 85, 88, 91][i]
    put(marimba(note, 0.8), at, 0.24, -0.35 + 0.06 * i, 0.4)
    put(marimba(note + 4 if i % 4 else note, 0.8), at + STEP / 2, 0.15, 0.35 - 0.05 * i, 0.4)
for i in range(24):
    at = FINALE + i * STEP / 2
    put(conga(176 if i % 3 else 235, 0.3 * (i % 3 == 0)), at, 0.12 + 0.012 * i, -0.3, 0.3)
    if i % 2 == 0 or i > 15:
        put(big_drum(0.9), at, 0.20 + 0.014 * i, 0.0, 0.25)
put(bass(45, 0.5), FINALE, 0.55, 0.0, 0.1)
put(bass(45, 0.5), FINALE + 4 * STEP, 0.55, 0.0, 0.1)
put(bass(45, 0.5), FINALE + 8 * STEP, 0.60, 0.0, 0.1)
put(conch(57, 1.55), FINALE + 0.1, 0.30, -0.15, 0.5)
put(conch(64, 1.45), FINALE + 0.2, 0.16, 0.25, 0.5)
put(swell(1.75), FINALE + 0.05, 0.11, 0.0, 0.3)

# The theme, on the flute: (sixteenth in the four bars, note, how many sixteenths).
TUNE = [
    (0, 81, 5), (6, 79, 2), (8, 77, 3), (11, 79, 1), (12, 81, 4),
    (16, 82, 3), (19, 81, 1), (20, 77, 4), (24, 74, 6), (30, 76, 2),
    (32, 77, 3), (35, 76, 1), (36, 74, 2), (38, 70, 2), (40, 74, 5), (46, 76, 2),
    (48, 73, 6), (54, 76, 2), (56, 81, 3), (59, 79, 1), (60, 76, 4),
]
# The second time it climbs higher and comes to rest on the D.
ANSWER = [
    (0, 86, 5), (6, 84, 2), (8, 81, 3), (11, 84, 1), (12, 86, 4),
    (16, 82, 3), (19, 84, 1), (20, 82, 2), (22, 81, 2), (24, 77, 6), (30, 79, 2),
    (32, 79, 3), (35, 77, 1), (36, 76, 2), (38, 74, 2), (40, 70, 4), (44, 74, 4),
    (48, 76, 3), (51, 77, 1), (52, 76, 2), (54, 73, 2), (56, 74, 8),
]
put(big_drum(1.2), THEME, 0.80, 0.0, 0.5)
put(shout(50, 1.2, 0.26), THEME, 0.55, 0.0, 0.5)
put(conch(50, 1.1), THEME, 0.24, 0.0, 0.5)
for four in range(THEME_BARS // 4):
    for bar, chord in enumerate(("Dm", "Bb", "Gm", "A")):
        at = THEME + (four * 4 + bar) * BAR
        last = four * 4 + bar == THEME_BARS - 1
        drums(at, bar, 8 if last else 16)
        harmony(at, chord, 8 if last else 16, high=True)
        if bar % 2 == 1 and not last:
            put(shout(50), at + 12 * STEP, 0.34, 0.1, 0.5)
            put(shout(50), at + 14 * STEP, 0.40, -0.1, 0.5)
    before = None
    for i, note, steps in (TUNE, ANSWER, ANSWER)[four]:
        at = THEME + four * 4 * BAR + i * STEP
        length = steps * STEP * 0.96
        put(flute(note, length, before), at + human(0.004), 0.25, 0.08, 0.42)
        if four > 0:
            # The marimba joins in an octave lower.
            put(marimba(note - 12, 0.6), at, 0.16, -0.1, 0.35)
        before = note
put(big_drum(1.2), END, 0.8, 0.0, 0.6)
put(shout(50, 1.2, 0.25), END, 0.5, 0.0, 0.6)
for note in (50, 57, 62, 65, 69, 74):
    put(marimba(note, 0.6), END + (note - 50) * 0.002, 0.22, (note - 62) * 0.03, 0.5)
put(bass(38, 0.9), END, 0.5, 0.0, 0.1)

# ----- The room and the mix -----

t = clock(1.6)
room = np.stack([band(rng.normal(size=len(t)), 180, 5200) * np.exp(-t / 0.30) for _ in range(2)], axis=1)
room[:int(0.012 * RATE)] *= 0.1
room /= np.sqrt((room ** 2).sum(axis=0))
size = len(wet) + len(room)
echo = np.fft.irfft(np.fft.rfft(wet, size, axis=0) * np.fft.rfft(room, size, axis=0), size, axis=0)[:len(wet)]
mix = dry + 0.34 * echo
mix = np.stack([band(mix[:, c], 32, 17000, 0.3) for c in range(2)], axis=1)

# A little less boom, more of the wood and the breath.
f = np.maximum(np.fft.rfftfreq(len(mix), 1 / RATE), 1.0)
tilt = 10 ** ((-3.0 / (1 + (f / 150) ** 2) + 5.0 / (1 + (2400 / f) ** 2)) / 20)
mix = np.fft.irfft(np.fft.rfft(mix, axis=0) * tilt[:, None], len(mix), axis=0)

# Loud passages are held back a little, then the peaks are rounded off.
window = int(0.09 * RATE)
power = np.convolve((mix ** 2).mean(axis=1), np.hanning(window) / np.hanning(window).sum(), "same")
level = np.sqrt(power + 1e-9)
mix *= np.minimum(1.0, (0.24 / level) ** 0.2)[:, None]
mix *= 0.40 / np.sort(np.abs(mix).max(axis=1))[int(0.995 * len(mix))]
mix = np.tanh(mix * 1.25) / 1.25
mix[-int(0.5 * RATE):] *= np.linspace(1, 0, int(0.5 * RATE))[:, None]

with wave.open(sys.argv[1], "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(RATE)
    out.writeframes((mix * 32767).astype("<i2").tobytes())
