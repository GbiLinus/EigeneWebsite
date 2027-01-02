"""Noises and music as one, with the loudness of a film: quiet where it is quiet, loud where it hits. mix.py writes the sound
of the mod for one of the films (see cues.py), or the file whose name is given (.wav or .ogg)."""
import os
import subprocess
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import sounds
import numpy as np
import soundfile
from engine import SR, band, db, limit, loudness, squeeze
from cues import COURSE, LENGTH
from noises import T, loudest
SOUND = os.path.join(HERE, "..", "..", "..", "src", "main", "resources", "assets", "rngdropfx", "sounds", "inferno_" + COURSE + ".ogg")
CEILING = -1.2
NOISES, MUSIC = 0.0, 0.0        # decibels


def together():
    a, b = np.load(os.path.join(HERE, "noises_" + COURSE + ".npz")), np.load(os.path.join(HERE, "music_" + COURSE + ".npz"))["music"].astype(float)
    noises = sum(a[k].astype(float) for k in a.files)
    x = noises * db(NOISES) + b * db(MUSIC)
    x = band(x, 28, None, 2)
    x = squeeze(x, -7.0, 2.0, 0.020, 0.15, 8.0)
    over = 20 * np.log10(np.abs(x).max()) - CEILING
    x = limit(x, CEILING, 0.003, 0.07)
    n = int(LENGTH * SR)
    x = x[:n] * np.clip((LENGTH - T[:n]) / 0.9, 0, 1)[:, None] * np.clip(T[:n] / 0.02, 0, 1)[:, None]
    print(COURSE, "noises %.1f, music %.1f, over the ceiling by %.1f dB" % (loudest(noises, 0.4), loudest(b, 0.4), over))
    return x


if __name__ == "__main__":
    x = together(); to = sys.argv[1] if len(sys.argv) > 1 else SOUND
    print("all: %.1f LUFS, range %.1f, peak %.1f" % loudness(x))
    if to.endswith(".wav"):
        soundfile.write(to, x, SR, subtype="PCM_24")
    else:
        raw = os.path.join(HERE, "film_" + COURSE + ".wav"); soundfile.write(raw, x, SR, subtype="PCM_24")
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", raw, "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "6", to], check=True)
        print(os.path.getsize(to) // 1024, "kB")
