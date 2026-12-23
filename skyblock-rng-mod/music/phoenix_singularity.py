"""The music of the long Phoenix film, written and played by this script: python3 phoenix_singularity.py out_dir

An original piece in D minor that ends in D major, for choir, strings, horns, bells and drums. No samples: every
instrument is worked out here from its partials. It comes in three pieces, because the film (fx/PhoenixRebirth) starts
each with its picture:

  phoenix_flight       the flight (0.7 to 4.7 s) and the hush, in which only a heartbeat is left
  phoenix_singularity  the birth (0 to 3.4 s), the feeding with the beams at 4.9 s, and the collapse from 7.0 s
  phoenix_rebirth      the explosion, the wings at 1.95 s and the theme from 4.3 s, when the pet appears
"""
import sys
import wave

import numpy as np

RATE = 44100
rng = np.random.default_rng(59)


def hz(note):
    return 440.0 * 2.0 ** ((note - 69) / 12)


def clock(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def band(x, low, high, soft=0.35):
    """Keeps what lies between two frequencies, with soft edges."""
    lf = np.log2(np.maximum(np.fft.rfftfreq(len(x), 1 / RATE), 1.0))
    gain = np.ones_like(lf)
    if low > 0:
        gain = gain / (1 + np.exp(-(lf - np.log2(low)) / soft * 4))
    if high < RATE / 2:
        gain = gain / (1 + np.exp((lf - np.log2(high)) / soft * 4))
    return np.fft.irfft(np.fft.rfft(x) * gain, len(x))


def noise(t):
    return rng.normal(size=len(t))


def ramp(t, start, end):
    """0 before start, 1 after end, smooth between."""
    u = np.clip((t - start) / max(1e-6, end - start), 0, 1)
    return u * u * (3 - 2 * u)


def swell(t, rise, length, fall):
    return ramp(t, 0, rise) * (1 - ramp(t, length, length + fall))


class Piece:
    def __init__(self, length):
        self.dry = np.zeros((int(length * RATE), 2))
        self.wet = np.zeros_like(self.dry)

    def put(self, sound, at, gain=1.0, pan=0.0, room=0.4):
        start = int(max(0.0, at) * RATE)
        sound = sound[:max(0, len(self.dry) - start)]
        angle = (pan + 1) * np.pi / 4
        both = np.stack([sound * np.cos(angle), sound * np.sin(angle)], axis=1) * gain * 1.414
        self.dry[start:start + len(sound)] += both
        self.wet[start:start + len(sound)] += both * room

    def save(self, path, peak, fade=0.5, hall=2.6):
        t = clock(hall)
        room = np.stack([band(noise(t), 160, 6500) * np.exp(-t / (hall / 4.5)) for _ in range(2)], axis=1)
        room[:int(0.018 * RATE)] *= 0.1
        room /= np.sqrt((room ** 2).sum(axis=0))
        size = len(self.wet) + len(room)
        echo = np.fft.irfft(np.fft.rfft(self.wet, size, axis=0) * np.fft.rfft(room, size, axis=0), size, axis=0)[:len(self.wet)]
        mix = self.dry + 0.55 * echo
        mix = np.stack([band(mix[:, c], 28, 17500, 0.3) for c in range(2)], axis=1)
        mix *= peak / np.sort(np.abs(mix).max(axis=1))[int(0.997 * len(mix))]
        mix = 0.92 * np.tanh(mix / 0.92)
        n = int(fade * RATE)
        mix[-n:] *= np.linspace(1, 0, n)[:, None] ** 1.5
        level = 20 * np.log10(np.sqrt((mix ** 2).mean()))
        print(f"{path}: {len(mix) / RATE:.2f} s, {level:.1f} dBFS RMS, peak {np.abs(mix).max():.2f}")
        with wave.open(path, "wb") as out:
            out.setnchannels(2)
            out.setsampwidth(2)
            out.setframerate(RATE)
            out.writeframes((mix * 32767).astype("<i2").tobytes())


# ----- The instruments -----

def strings(note, length, rise=0.4, fall=0.6, bright=1.0, tremble=0.0):
    """A section: seven players who are never quite in tune with each other."""
    t = clock(length + fall)
    x = np.zeros_like(t)
    f = hz(note)
    for _ in range(7):
        detune = 2 ** (rng.normal(0, 7) / 1200)
        vibrato = 1 + 0.0035 * np.sin(2 * np.pi * rng.uniform(4.8, 6.0) * t + rng.uniform(0, 6.28)) * ramp(t, 0.1, 0.5)
        phase = 2 * np.pi * np.cumsum(f * detune * vibrato) / RATE + rng.uniform(0, 6.28)
        for n in range(1, 19):
            if n * f > 9000:
                break
            x += np.sin(n * phase) / n ** (1.65 - 0.35 * bright) * np.exp(-n * f / (2600 + 3200 * bright))
    if tremble > 0:
        x *= 1 - tremble * (0.5 + 0.5 * np.sin(2 * np.pi * 13.0 * t))
    return x * swell(t, rise, length, fall) / 7


VOWELS = {"a": ((730, 90, 1.0), (1150, 110, 0.55), (2600, 170, 0.22), (3400, 220, 0.12)),
          "o": ((440, 80, 1.0), (820, 90, 0.45), (2500, 170, 0.10), (3300, 220, 0.06))}


def choir(note, length, rise=0.5, fall=0.9, vowel="a"):
    """Eight voices: the buzz of the cords, coloured by the mouth."""
    t = clock(length + fall)
    f = hz(note)
    x = np.zeros_like(t)
    for _ in range(8):
        detune = 2 ** (rng.normal(0, 9) / 1200)
        vibrato = 1 + 0.006 * np.sin(2 * np.pi * rng.uniform(4.6, 5.8) * t + rng.uniform(0, 6.28)) * ramp(t, 0.2, 0.7)
        phase = 2 * np.pi * np.cumsum(f * detune * vibrato) / RATE + rng.uniform(0, 6.28)
        for n in range(1, 34):
            h = n * f
            if h > 5200:
                break
            mouth = sum(loud * np.exp(-0.5 * ((h - centre) / (wide * 1.6)) ** 2) for centre, wide, loud in VOWELS[vowel])
            x += np.sin(n * phase) * (mouth + 0.03) / n ** 0.45
    breath = band(noise(t), 1800, 7000) * 0.05
    return (x / 8 + breath) * swell(t, rise, length, fall)


def horns(note, length, rise=0.09, fall=0.35, hard=1.0):
    """Four horns; the louder they blow, the brighter they get."""
    t = clock(length + fall)
    f = hz(note)
    loud = swell(t, rise, length, fall) * (1 - 0.25 * ramp(t, 0.15, 0.6) + 0.2 * ramp(t, 0.6, max(0.7, length)))
    x = np.zeros_like(t)
    for _ in range(4):
        detune = 2 ** (rng.normal(0, 5) / 1200)
        scoop = 1 - 0.018 * np.exp(-t / 0.04)
        phase = 2 * np.pi * np.cumsum(f * detune * scoop) / RATE + rng.uniform(0, 6.28)
        for n in range(1, 22):
            if n * f > 8000:
                break
            x += np.sin(n * phase) / n ** 0.75 * np.exp(-n * f / (500 + 1900 * hard * loud))
    return x * loud / 4


def boom(low=36.0, high=120.0, ring=0.9, hard=1.0):
    """The big drum of a film trailer."""
    t = clock(ring * 4)
    f = low + (high - low) * np.exp(-t / 0.05)
    x = np.sin(2 * np.pi * np.cumsum(f) / RATE) * np.exp(-t / ring)
    x += 0.5 * np.tanh(3 * np.sin(2 * np.pi * np.cumsum(f * 2) / RATE)) * np.exp(-t / (ring * 0.25))
    x += 0.8 * hard * band(noise(t), 60, 1800) * np.exp(-t / 0.05)
    x += 0.25 * hard * band(noise(t), 1500, 9000) * np.exp(-t / 0.018)
    return np.tanh(1.4 * x)


def timpani(note, hard=1.0):
    t = clock(1.6)
    f = hz(note)
    x = np.zeros_like(t)
    for ratio, loud, ring in ((1, 1, 0.55), (1.5, 0.6, 0.4), (1.99, 0.4, 0.3), (2.44, 0.25, 0.2)):
        x += loud * np.sin(2 * np.pi * f * ratio * t) * np.exp(-t / ring)
    return x + 0.6 * hard * band(noise(t), 80, 900) * np.exp(-t / 0.03)


def bell(note, ring=1.8):
    t = clock(ring * 2.2)
    f = hz(note)
    x = np.zeros_like(t)
    for ratio, loud, long in ((1, 1, 1), (2.0, 0.6, 0.7), (3.01, 0.35, 0.45), (4.17, 0.25, 0.3), (6.8, 0.12, 0.14)):
        x += loud * np.sin(2 * np.pi * f * ratio * t + ratio) * np.exp(-t / (ring * long * 0.5))
    return x * (1 - np.exp(-t / 0.001))


def cymbal(length, rise=0.0):
    """Struck when rise is 0, else rolled until it is loud."""
    t = clock(length)
    x = band(noise(t), 3200, 15000) + 0.4 * band(noise(t), 900, 4000)
    return x * (np.exp(-t / (length / 4)) if rise == 0 else (t / length) ** 2.6)


def wind(length, low, high, shape):
    """Rushing air whose pitch climbs from low to high."""
    t = clock(length)
    x = np.zeros_like(t)
    steps = 12
    for i in range(steps):
        u = i / (steps - 1)
        middle = low * (high / low) ** u
        weight = np.exp(-0.5 * ((t / length - u) * steps / 1.5) ** 2)
        x += band(noise(t), middle * 0.7, middle * 1.4) * weight / np.sqrt(middle / low)
    return x * shape(t / length)


def riser(length, low, high):
    """Voices that slide up and closer together until they are one."""
    t = clock(length)
    u = t / length
    x = np.zeros_like(t)
    for i in range(9):
        apart = (i - 4) * 1.4 * (1 - u) ** 1.2
        f = low * (high / low) ** (u ** 1.6) * 2 ** (apart / 12)
        phase = 2 * np.pi * np.cumsum(f) / RATE + i
        x += np.sin(phase) + 0.5 * np.sin(2 * phase) + 0.33 * np.sin(3 * phase) + 0.2 * np.sin(5 * phase)
    pulse = 1 - 0.55 * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(5 + 17 * u * u) / RATE))
    return x / 9 * (0.08 + 0.92 * u ** 2.2) * pulse


def heart(hard=1.0):
    t = clock(0.7)
    one = np.sin(2 * np.pi * np.cumsum(42 + 38 * np.exp(-t / 0.025)) / RATE) * np.exp(-t / 0.11)
    two = np.roll(one, int(0.21 * RATE)) * 0.7
    two[:int(0.21 * RATE)] = 0
    return np.tanh(1.8 * hard * (one + two))


# ----- The flight -----

def flight():
    p = Piece(7.2)
    p.put(strings(38, 4.6, 1.2, 1.2, 0.3), 0.0, 0.5, -0.2, 0.5)
    p.put(strings(45, 4.4, 1.6, 1.2, 0.3), 0.2, 0.36, 0.25, 0.5)
    # A figure in the high strings that hurries along with the wings (three beats of them are one bar).
    figures = (62, 65, 69, 74, 69, 65), (62, 65, 69, 74, 69, 65), (60, 64, 67, 72, 67, 64), (62, 65, 69, 77, 74, 69)
    for i in range(24):
        at = 0.7 + i / 6.0
        near = i / 23
        note = figures[i // 6][i % 6]
        p.put(strings(note, 0.10, 0.02, 0.10, 1.0), at, 0.30 + 0.45 * near, 0.5 - 1.0 * near, 0.5)
        if i % 3 == 0:
            p.put(timpani(38 if i % 6 == 0 else 45, 0.6), at, 0.10 + 0.45 * near ** 2, 0.0, 0.4)
    # The motif of the phoenix, first far away on one horn, then with all of them as it passes by.
    for at, note, length in ((1.0, 62, 0.5), (1.55, 69, 0.9), (2.5, 67, 0.3), (2.83, 69, 0.3), (3.16, 74, 1.25)):
        near = at / 3.2
        p.put(horns(note, length, 0.08, 0.4, 0.4 + 0.7 * near), at, 0.22 + 0.42 * near, 0.35 - 0.5 * near, 0.7)
        if at > 2.4:
            p.put(horns(note - 12, length, 0.08, 0.4, 1.0), at, 0.45, -0.3, 0.6)
    p.put(choir(74, 1.1, 0.5, 1.4), 3.1, 0.40, 0.2, 0.8)
    p.put(choir(65, 1.1, 0.5, 1.4), 3.1, 0.40, -0.2, 0.8)
    # It rushes past the lens.
    p.put(wind(2.4, 180, 1500, lambda u: np.exp(-((u - 0.72) / 0.17) ** 2)), 2.3, 0.75, 0.2, 0.4)
    p.put(boom(40, 110, 0.6, 0.6), 4.1, 0.55, 0.0, 0.5)
    # The hush: glass, far away, and a heart.
    for i, note in enumerate((86, 81, 77, 74)):
        p.put(bell(note, 1.6), 4.75 + 0.21 * i, 0.10, 0.5 - 0.33 * i, 1.2)
    p.put(heart(), 5.15, 0.75, 0.0, 0.2)
    return p


# ----- The singularity -----

def singularity():
    p = Piece(8.4)
    t = clock(8.0)
    # The deep voice of the hole: two tones that beat against each other, slower and slower, then faster.
    bend = 1 + 0.10 * ramp(t, 3.4, 7.0)
    drone = np.sin(2 * np.pi * np.cumsum(hz(26) * bend) / RATE) + 0.8 * np.sin(2 * np.pi * np.cumsum(hz(26) * 1.022 * bend) / RATE)
    growl = np.tanh(2.6 * drone) * 0.35
    p.put((drone * 0.6 + band(growl, 60, 900)) * ramp(t, 0.0, 1.0) * (1 - ramp(t, 7.0, 7.55)), 0.0, 0.62, 0.0, 0.25)
    p.put(boom(30, 90, 1.3, 0.7), 0.05, 0.85, 0.0, 0.6)
    # Voices that do not know where they belong.
    for i, (at, note, length) in enumerate(((0.3, 50, 3.0), (0.7, 57, 2.6), (1.2, 62, 2.2), (1.7, 63, 1.8), (2.2, 68, 1.4))):
        p.put(choir(note, length, 0.9, 0.7, "o"), at, 0.32, (-0.6, 0.6, -0.25, 0.3, 0.0)[i], 0.9)
    # Things fall in: scales that run down and past.
    for i in range(26):
        at = 0.9 + 5.9 * (i / 26) ** 0.8
        p.put(bell(98 - 3 * (i % 7) + rng.integers(0, 3), 0.5), at, 0.035 + 0.03 * i / 26, float(rng.uniform(-0.9, 0.9)), 1.0)
    # It feeds: a beat that doubles, chords that climb by halves.
    beat = [3.4, 3.9, 4.4, 4.9, 5.2, 5.5, 5.8, 6.0, 6.2, 6.4, 6.55, 6.7, 6.8, 6.9]
    for i, at in enumerate(beat):
        p.put(timpani(38, 1.0), at, 0.34 + 0.025 * i, 0.0, 0.35)
        if i % 2 == 0:
            p.put(boom(38, 100, 0.35, 0.8), at, 0.34 + 0.02 * i, 0.0, 0.3)
    for at, notes, length in ((3.4, (50, 57, 62), 0.75), (4.15, (51, 58, 63), 0.75), (4.9, (53, 60, 65, 69), 0.7), (5.6, (55, 61, 67, 70), 0.7),
                              (6.3, (56, 62, 68, 74), 0.72)):
        for k, note in enumerate(notes):
            p.put(horns(note, length, 0.05, 0.12, 1.0), at, 0.30, -0.5 + k * 0.33, 0.5)
            p.put(strings(note + 12, length, 0.05, 0.12, 1.0, 0.7), at, 0.30, 0.5 - k * 0.33, 0.5)
            if at > 4.8:
                p.put(choir(note + 12, length, 0.08, 0.15), at, 0.34, -0.3 + k * 0.2, 0.7)
    # The beams.
    p.put(boom(34, 150, 0.9, 1.2), 4.85, 1.0, 0.0, 0.6)
    p.put(cymbal(2.0), 4.85, 0.22, 0.2, 0.6)
    p.put(riser(3.6, 110, 880), 3.45, 0.42, 0.0, 0.5)
    p.put(wind(3.6, 250, 5200, lambda u: u ** 2.5), 3.45, 0.75, 0.0, 0.4)
    # Everything falls into one point: the sound is pulled in with it, then one high thread is left.
    t = clock(0.55)
    f = 1400 * np.exp(-t / 0.16) + 30
    p.put(np.sin(2 * np.pi * np.cumsum(f) / RATE) * (1 - ramp(t, 0.35, 0.55)), 7.02, 0.40, 0.0, 0.3)
    t = clock(0.9)
    thread = np.sin(2 * np.pi * hz(98) * t) + 0.4 * np.sin(2 * np.pi * hz(98) * 1.003 * t)
    p.put(thread * swell(t, 0.15, 0.75, 0.05), 7.3, 0.05, 0.0, 0.5)
    # Nothing but that thread may sound in the last moment.
    n = len(p.wet)
    gate = 1 - ramp(np.arange(n) / RATE, 7.0, 7.25)
    p.wet *= gate[:, None]
    return p


# ----- The rebirth -----

def rebirth():
    p = Piece(13.0)
    # The explosion.
    p.put(boom(26, 190, 1.9, 1.6), 0.0, 1.25, 0.0, 0.7)
    p.put(boom(44, 120, 0.8, 1.0), 0.33, 0.55, 0.3, 0.7)
    t = clock(3.6)
    roar = band(noise(t), 45, 700) * np.exp(-t / 0.75) + 0.35 * band(noise(t), 600, 5000) * np.exp(-t / 0.4)
    p.put(roar * (1 - np.exp(-t / 0.006)), 0.0, 0.85, -0.1, 0.5)
    p.put(cymbal(3.4), 0.0, 0.32, -0.3, 0.7)
    # Out of the smoke the fifth, and a roll that lifts the wings.
    p.put(strings(38, 2.9, 0.6, 0.5, 0.4), 0.9, 0.55, -0.2, 0.5)
    p.put(strings(57, 2.6, 0.8, 0.5, 0.6), 1.1, 0.34, 0.3, 0.6)
    p.put(choir(62, 2.2, 0.9, 0.5, "o"), 1.2, 0.36, -0.2, 0.9)
    p.put(choir(69, 1.9, 0.7, 0.5), 1.8, 0.42, 0.2, 0.9)
    p.put(boom(40, 120, 0.7, 0.8), 1.95, 0.70, 0.0, 0.5)
    for i, note in enumerate((62, 66, 69, 74, 78, 81, 86, 90)):
        p.put(strings(note, 0.16, 0.02, 0.35, 1.0), 1.95 + 0.075 * i, 0.30, -0.7 + 0.2 * i, 0.7)
        p.put(bell(note + 12, 0.9), 1.95 + 0.075 * i, 0.08, -0.7 + 0.2 * i, 1.0)
    for at, note, length in ((2.45, 62, 0.42), (2.95, 69, 0.42), (3.45, 67, 0.22), (3.72, 69, 0.22), (3.98, 71, 0.24)):
        p.put(horns(note, length, 0.05, 0.2, 1.0), at, 0.50, 0.2, 0.6)
        p.put(horns(note - 12, length, 0.05, 0.2, 1.0), at, 0.42, -0.3, 0.6)
        p.put(timpani(38 if note < 68 else 45), at, 0.40, 0.0, 0.4)
    p.put(cymbal(1.35, 1.0), 2.95, 0.34, 0.2, 0.5)
    # The theme in major. The pet is there.
    top = 4.3
    p.put(boom(34, 150, 1.1, 1.1), top, 0.95, 0.0, 0.6)
    p.put(cymbal(3.6), top, 0.34, 0.3, 0.7)
    chords = ((0.0, (38, 50, 57, 62, 66), 1.5), (1.5, (43, 55, 59, 62, 67), 1.5), (3.0, (45, 52, 57, 61, 69), 1.2), (4.2, (38, 50, 57, 62, 66), 3.0))
    for at, notes, length in chords:
        for k, note in enumerate(notes):
            p.put(strings(note, length, 0.08, 0.5 if at < 4 else 1.3, 0.8), top + at, 0.34 if k else 0.60, -0.6 + 0.3 * k, 0.5)
            if k > 1:
                p.put(choir(note, length, 0.12, 0.5 if at < 4 else 1.5), top + at, 0.34, 0.6 - 0.3 * k, 0.8)
        p.put(timpani(notes[0] if notes[0] > 40 else notes[0]), top + at, 0.65, 0.0, 0.4)
    for at, note, length in ((0.0, 74, 0.7), (0.75, 81, 0.7), (1.5, 79, 0.45), (2.0, 78, 0.22), (2.25, 79, 0.70), (3.0, 76, 0.55), (3.6, 73, 0.55),
                             (4.2, 74, 3.0)):
        p.put(horns(note - 12, length, 0.05, 0.3 if at < 4 else 1.0, 1.1), top + at, 0.62, 0.15, 0.6)
        p.put(strings(note, length, 0.06, 0.3 if at < 4 else 1.3, 1.0), top + at, 0.44, -0.25, 0.6)
        p.put(choir(note, length, 0.08, 0.3 if at < 4 else 1.5), top + at, 0.30, 0.0, 0.9)
    for i in range(28):
        at = i * 0.15
        note = (86, 90, 93, 98)[i % 4] if at < 1.5 else (86, 91, 95, 98)[i % 4] if at < 3 else (85, 88, 93, 97)[i % 4]
        p.put(bell(note, 0.7), top + at, 0.055, 0.8 * np.sin(i), 1.0)
    p.put(boom(34, 130, 1.0, 0.9), top + 4.2, 0.75, 0.0, 0.6)
    for i, note in enumerate((74, 78, 81, 86, 93)):
        p.put(bell(note, 2.2), top + 4.2 + 0.07 * i, 0.12, -0.6 + 0.3 * i, 1.0)
    return p


flight().save(sys.argv[1] + "/phoenix_flight.wav", 0.42, 1.0)
singularity().save(sys.argv[1] + "/phoenix_singularity.wav", 0.60, 0.3)
rebirth().save(sys.argv[1] + "/phoenix_rebirth.wav", 0.68, 1.6)
