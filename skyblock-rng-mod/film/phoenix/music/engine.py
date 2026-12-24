"""Plays lists of notes through free General MIDI sound banks, puts every group into its place in a hall, and mixes them
with tones made from scratch. Everything here is worked out from numbers: no recording of any piece is used."""
import hashlib
import os
import subprocess
import tempfile
from concurrent.futures import ThreadPoolExecutor
import mido
import numpy as np
import soundfile
from scipy import signal

SR = 48000
MS = "/usr/share/sounds/sf2/MuseScore_General_Full.sf2"
FR = "/usr/share/sounds/sf2/FluidR3_GM.sf2"
HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = HERE + "/cache"
os.makedirs(CACHE, exist_ok=True)
TICKS = 9600        # ticks per second: tempo 120, 4800 per quarter


class Part:
    """One group of players: a sound, its notes and how loud it swells."""

    def __init__(self, bank, preset, font=MS, name="", human=0.006, seed=1, tune=0.0, other=0):
        """other: plays the notes of other keys and bends them back, so that two groups from one bank are not the same people."""
        self.bank, self.preset, self.font, self.name, self.human, self.tune, self.other = bank, preset, font, name, human, tune, other
        self.notes, self.cc, self.bend = [], [], []
        self.r = np.random.default_rng(seed)

    def note(self, at, long, pitch, force=90):
        """pitch: number or name, or a list of them."""
        for p in pitch if isinstance(pitch, (list, tuple)) else [pitch]:
            p = midi(p) if isinstance(p, str) else p
            self.notes.append((at, long, p, force))
        return self

    def swell(self, points, control=11, step=0.02):
        """points: (time, 0..1) pairs, joined by lines."""
        ts, vs = zip(*points)
        for t in np.arange(ts[0], ts[-1] + step / 2, step):
            self.cc.append((t, control, int(np.clip(round(127 * np.interp(t, ts, vs)), 0, 127))))
        return self

    def glide(self, points, step=0.01):
        """points: (time, semitones)."""
        ts, vs = zip(*points)
        for t in np.arange(ts[0], ts[-1] + step / 2, step):
            self.bend.append((t, float(np.interp(t, ts, vs))))
        return self


NAMES = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def midi(name):
    n = NAMES[name[0]]
    i = 1
    while name[i] in "#b":
        n += 1 if name[i] == "#" else -1
        i += 1
    return n + 12 * (int(name[i:]) + 1)


def play(part, seconds, gain=0.5):
    """The sound of one part as an array [samples, 2]."""
    r = np.random.default_rng(7)
    events = []
    drum = part.bank == 128
    ch = 9 if drum else 0
    for at, long, p, force in part.notes:
        a = max(0.0, at + (r.normal(0, part.human) if part.human else 0))
        v = int(np.clip(round(force + r.normal(0, 3)), 1, 127))
        events.append((a, 2, mido.Message("note_on", channel=ch, note=int(p) + part.other, velocity=v)))
        events.append((max(a + 0.02, at + long), 1, mido.Message("note_off", channel=ch, note=int(p) + part.other, velocity=64)))
    for t, c, v in part.cc:
        events.append((max(0, t), 0, mido.Message("control_change", channel=ch, control=c, value=v)))
    for t, s in part.bend or ([(0.0, 0.0)] if part.other else []):
        events.append((max(0, t), 0, mido.Message("pitchwheel", channel=ch, pitch=int(np.clip((s - part.other) / 12 * 8191, -8192, 8191)))))
    events.sort(key=lambda e: (e[0], e[1]))
    f = mido.MidiFile(ticks_per_beat=4800)
    track = mido.MidiTrack()
    f.tracks.append(track)
    track.append(mido.MetaMessage("set_tempo", tempo=500000))
    if not drum:
        track.append(mido.Message("control_change", channel=ch, control=0, value=part.bank))
    track.append(mido.Message("program_change", channel=ch, program=part.preset))
    # The wheel reaches one octave.
    for c, v in ((101, 0), (100, 0), (6, 12), (38, 0)):
        track.append(mido.Message("control_change", channel=ch, control=c, value=v))
    if part.tune:
        for c, v in ((101, 0), (100, 1), (6, int(64 + np.clip(part.tune, -99, 99) / 100 * 63)), (38, 0)):
            track.append(mido.Message("control_change", channel=ch, control=c, value=v))
    now = 0
    for t, _, m in events:
        k = int(round(t * TICKS))
        m.time = max(0, k - now)
        now = max(now, k)
        track.append(m)
    end = mido.MetaMessage("end_of_track")
    end.time = max(0, int(seconds * TICKS) - now)
    track.append(end)
    path = tempfile.mktemp(suffix=".mid")
    f.save(path)
    key = hashlib.sha1(open(path, "rb").read() + f"{part.font}{seconds}{gain}{SR}".encode()).hexdigest()
    out = f"{CACHE}/{key}.wav"
    if not os.path.exists(out):
        subprocess.run(["fluidsynth", "-ni", "-q", "-g", str(gain), "-R", "0", "-C", "0", "-r", str(SR), "-O", "float", "-T", "wav",
                        "-o", "synth.dynamic-sample-loading=1", "-o", "synth.midi-bank-select=mma" if part.bank > 127 and not drum else "synth.midi-bank-select=gs",
                        "-o", "synth.polyphony=512", "-F", out + ".tmp.wav", part.font, path], check=True, capture_output=True)
        os.rename(out + ".tmp.wav", out)
    os.unlink(path)
    x, sr = soundfile.read(out, dtype="float64", always_2d=True)
    n = int(seconds * SR)
    y = np.zeros((n, 2))
    m = min(n, len(x))
    y[:m] = x[:m, :2] if x.shape[1] > 1 else np.repeat(x[:m], 2, 1)
    return y


def play_all(parts, seconds):
    with ThreadPoolExecutor(4) as pool:
        return list(pool.map(lambda p: play(p, seconds), parts))


# ----- Tools of the desk -----
def db(x): return 10 ** (x / 20)


def band(x, low=None, high=None, order=2):
    if low and high:
        s = signal.butter(order, [low, min(high, SR * 0.49)], "band", fs=SR, output="sos")
    elif low:
        s = signal.butter(order, low, "high", fs=SR, output="sos")
    else:
        s = signal.butter(order, min(high, SR * 0.49), "low", fs=SR, output="sos")
    return signal.sosfilt(s, x, axis=0)


def shelf(x, f, gain, high=True):
    """A shelf after the well known cook book: lifts or lowers everything above (or below) a frequency."""
    a = 10 ** (gain / 40); w = 2 * np.pi * f / SR; c, s = np.cos(w), np.sin(w); al = s / 2 * np.sqrt(2)
    k = 2 * np.sqrt(a) * al
    if high:
        b = [a * ((a + 1) + (a - 1) * c + k), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - k)]
        d = [(a + 1) - (a - 1) * c + k, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - k]
    else:
        b = [a * ((a + 1) - (a - 1) * c + k), 2 * a * ((a - 1) - (a + 1) * c), a * ((a + 1) - (a - 1) * c - k)]
        d = [(a + 1) + (a - 1) * c + k, -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - k]
    return signal.lfilter(np.array(b) / d[0], np.array(d) / d[0], x, axis=0)


def bell(x, f, gain, q=1.0):
    a = 10 ** (gain / 40); w = 2 * np.pi * f / SR; al = np.sin(w) / (2 * q); c = np.cos(w)
    b = np.array([1 + al * a, -2 * c, 1 - al * a]); d = np.array([1 + al / a, -2 * c, 1 - al / a])
    return signal.lfilter(b / d[0], d / d[0], x, axis=0)


def seat(x, pan=0.0, wide=1.0, delay=True):
    """Puts a group at its place: pan -1 left … 1 right, by loudness and a hair of time."""
    m, s = x.mean(1), (x[:, 0] - x[:, 1]) / 2 * wide
    l, r = m + s, m - s
    a = (pan + 1) * np.pi / 4
    l, r = l * np.cos(a) * np.sqrt(2), r * np.sin(a) * np.sqrt(2)
    if delay and abs(pan) > 0.02:
        d = int(abs(pan) * 0.0006 * SR)
        if pan > 0:
            l = np.concatenate([np.zeros(d), l[:len(l) - d]]) if d else l
        else:
            r = np.concatenate([np.zeros(d), r[:len(r) - d]]) if d else r
    return np.column_stack([l, r])


def hall(long=2.7, dark=0.45, seed=3, before=0.022, size=1.0):
    """The answer of a big hall to one clap: a few early echoes, then a dense tail whose highs die first."""
    r = np.random.default_rng(seed)
    n = int((long * 1.35 + before) * SR)
    t = np.arange(n) / SR
    out = np.zeros((n, 2))
    for f0, f1, k in ((20, 180, 1.12), (180, 700, 1.0), (700, 2200, 0.86), (2200, 5500, 0.62 - 0.2 * dark), (5500, 14000, 0.40 - 0.2 * dark)):
        noise = r.normal(size=(n, 2))
        noise = band(noise, f0, f1, 2)
        weight = {20: 0.85, 180: 1.0, 700: 0.92, 2200: 0.62, 5500: 0.30}[f0]
        out += weight * noise * np.exp(-6.91 * np.maximum(0, t) / (long * k))[:, None]
    rise = np.clip(t / 0.055, 0, 1) ** 1.4
    out *= rise[:, None]
    out /= np.sqrt((out ** 2).sum(0)).mean()
    early = np.zeros((n, 2))
    for i in range(22):
        at = 0.009 + 0.082 * size * r.uniform(0, 1) ** 0.8
        early[int(at * SR), r.integers(0, 2)] += r.choice([-1, 1]) * 0.24 * np.exp(-at * 16)
    early = band(early, 120, 6500, 1)
    out = 0.95 * out + early
    pre = int(before * SR)
    return np.vstack([np.zeros((pre, 2)), out])[:n]


def wash(x, room):
    n = len(x)
    y = signal.oaconvolve(x, room, axes=0)[:n]
    return y


def squeeze(x, threshold=-18.0, ratio=2.5, attack=0.012, release=0.18, knee=8.0):
    """A gentle compressor that hears both sides at once."""
    level = np.abs(x).max(1)
    a, b = np.exp(-1 / (attack * SR)), np.exp(-1 / (release * SR))
    # Level follower in blocks of 32 samples: plenty for music, and quick.
    k = 32
    m = len(level) // k + 1
    blocks = np.pad(level, (0, m * k - len(level))).reshape(m, k).max(1)
    env = np.empty(m)
    e = 0.0
    a, b = a ** k, b ** k
    for i, v in enumerate(blocks):
        e = a * e + (1 - a) * v if v > e else b * e + (1 - b) * v
        env[i] = e
    env = np.interp(np.arange(len(level)), np.arange(m) * k + k / 2, env)
    d = 20 * np.log10(np.maximum(env, 1e-6)) - threshold
    over = np.where(d <= -knee / 2, 0, np.where(d >= knee / 2, d, (d + knee / 2) ** 2 / (2 * knee)))
    return x * db(-over * (1 - 1 / ratio))[:, None]


def limit(x, ceiling=-1.2, look=0.004, release=0.09):
    """Holds every peak under the ceiling, looking a little ahead; hears between the samples as well."""
    c = db(ceiling)
    up = signal.resample_poly(x, 4, 1, axis=0)
    peak = np.abs(up).max(1)
    peak = peak[:len(x) * 4].reshape(-1, 4).max(1)
    need = np.minimum(1.0, c / np.maximum(peak, 1e-9))
    n = int(look * SR)
    from scipy.ndimage import minimum_filter1d, uniform_filter1d
    low = minimum_filter1d(need, 2 * n + 1)
    k = np.exp(-1 / (release * SR))
    # Release: rises slowly back to one.
    g = low.copy()
    step = 16
    m = len(g) // step
    v = 1.0
    env = np.empty(m + 1)
    kk = k ** step
    for i in range(m + 1):
        s = g[i * step:(i + 1) * step]
        q = s.min() if len(s) else 1.0
        v = q if q < v else kk * v + (1 - kk) * q
        env[i] = v
    g = np.minimum(low, np.interp(np.arange(len(g)), np.arange(m + 1) * step + step / 2, env))
    g = uniform_filter1d(minimum_filter1d(g, n), n)
    return x * g[:, None]


def warm(x, drive=1.0):
    """Tape: loud things get rounder and a little thicker."""
    return np.tanh(x * drive) / np.tanh(drive) if drive > 0 else x


def put(into, x, at, gain=1.0):
    i = int(round(at * SR))
    j = max(0, -i)
    i = max(0, i)
    n = min(len(into) - i, len(x) - j)
    if n > 0:
        into[i:i + n] += x[j:j + n] * gain


def loudness(x):
    """Integrated loudness, short highest loudness and true peak, measured by ffmpeg."""
    path = tempfile.mktemp(suffix=".wav")
    soundfile.write(path, x, SR, subtype="FLOAT")
    e = subprocess.run(["ffmpeg", "-nostats", "-i", path, "-af", "ebur128=peak=true", "-f", "null", "-"], capture_output=True, text=True).stderr
    os.unlink(path)
    tail = e[e.rfind("Summary:"):]
    pick = lambda key: float(tail[tail.index(key) + len(key):].split()[0])
    return pick("I:"), pick("LRA:"), pick("Peak:")
