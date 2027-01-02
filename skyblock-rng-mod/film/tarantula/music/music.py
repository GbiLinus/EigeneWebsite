"""The music of the film, written for it: C flat major, very far away, while the cocoon is still closed, and G flat major when
it bursts. Every step in which the wrapping tears is a plucked note, each higher than the one before, and the song of the drop
goes on climbing from there. Nothing is louder than what is seen. music.py writes music.npz; mix.py adds the noises."""
import os
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.append(os.path.join(HERE, "..", "..", "phoenix", "music"))        # the players and the desk of the Phoenix film
import numpy as np
import engine
engine.CACHE = os.path.join(HERE, "cache"); os.makedirs(engine.CACHE, exist_ok=True)
from engine import FR, MS, SR, Part, band, bell, db, hall, midi, play_all, put, seat, shelf, wash
import score
from cues import *
from noises import N, T, bent, loudest, take

VIOLINS, SECONDS, VIOLAS, CELLI, BASSES = 20, 25, 30, 40, 50
FAST, SLOW, TREMOLO, PLUCKED = 48, 49, 44, 45
HORN, TROMBONE, TUBA, TIMPANI, HARP, CELESTA, AH, OOH = 60, 57, 58, 47, 46, 8, 52, 53
BEAT = 1.6 / 3                        # after the burst: a slow three, and the third bar begins where the light fades
bar = lambda n, beat=0.0: BURST + (n - 1) * 3 * BEAT + beat * BEAT
split = lambda s: s.split()


class Score:
    """The parts of one scene after the other. Where a scene ends, everything of it can be cut off."""

    def __init__(self):
        self.parts, self.sounds, self.cuts, self.starts, self.scene = [], [], {}, {}, 0

    def part(self, name, bank, preset, level, pan=0.0, swell=None, font=MS, lead=0.06, send=0.5, wide=1.1, low=None, high=None, other=0, human=0.010, tune=0.0):
        """level: how loud its loudest 0.4 seconds are (LUFS). swell: (second, share of the amplitude). lead: a bow or a
        breath needs a moment to speak, so it begins that much earlier."""
        p = Part(bank, preset, font, name, human, 100 + len(self.parts), tune, other)
        if swell:
            score.loud(p, swell); p.cc.insert(0, (0.0, 11, p.cc[0][2]))
        self.parts.append((p, self.scene, dict(level=level, pan=pan, lead=lead, send=send, wide=wide, low=low, high=high)))
        return p

    def sound(self, x, level, pan=0.0, send=0.5, wide=1.0, low=None, high=None, long=0.4):
        self.sounds.append((x, self.scene, dict(level=level, pan=pan, lead=0.0, send=send, wide=wide, low=low, high=high, long=long)))

    def cut(self, at, fall=0.05, rest=0.0):
        self.cuts[self.scene] = (at, fall, rest); self.scene += 1

    def play(self):
        room = hall(2.4, 0.4, 3); dry = [np.zeros((N, 2)) for _ in range(self.scene + 1)]; wet = [np.zeros((N, 2)) for _ in dry]
        played = play_all([p for p, _, _ in self.parts], N / SR)
        for x, scene, a in [(x, s, a) for x, (_, s, a) in zip(played, self.parts)] + self.sounds:
            x = np.vstack([x, np.zeros((max(0, N - len(x)), 2))])[:N]
            if a["lead"]:
                d = int(a["lead"] * SR); x = np.vstack([x[d:], np.zeros((d, 2))])
            if a["low"] or a["high"]:
                x = band(x, a["low"], a["high"], 1)
            x = seat(x * db(a["level"] - loudest(x, a.get("long", 0.4))), a["pan"], a["wide"])
            dry[scene] += x; wet[scene] += band(x, 170, None, 1) * a["send"]
        out = np.zeros((N, 2))
        for scene, (a, b) in enumerate(zip(dry, wet)):
            y = a + wash(shelf(b, 5000, 1.5), room) * 0.9
            if scene in self.starts:                                     # nobody comes in too early
                at, rise = self.starts[scene]; y *= np.interp(T, [at - rise, at], [0.0, 1.0])[:, None]
            if scene in self.cuts:
                at, fall, rest = self.cuts[scene]; y *= np.interp(T, [at, at + fall], [1.0, rest])[:, None]
            out += y
        return out


def lay(part, at, long, names, force=84):
    return part.note(at, long, split(names) if isinstance(names, str) else names, force)


def tie(part, chords, voicing, force=84, over=0.05):
    """One group through several chords, (second, length, chord): whoever has the same note in the next one holds it."""
    held = {}
    for at, long, c in chords:
        now = {midi(n) for n in split(voicing[c])}
        for p in [p for p in held if p not in now]:
            a, b = held.pop(p); part.note(a, b - a + over, p, force)
        for p in now:
            held[p] = (held[p][0] if p in held else at, at + long)
    for p, (a, b) in held.items():
        part.note(a, b - a + over, p, force)
    return part


def cymbal(long, power=1.0):
    """A real cymbal, stroked with a bow, swelling up to its end."""
    x = take("cymbal", 0, 1.0, 0.0, 6.6); peak = 3.4
    y = bent(x, [(0, 1.0), (long, 1.0)], long) if long <= peak else x
    x = np.interp(np.linspace(peak - long, peak, int(long * SR)), np.arange(len(x)) / SR, x)
    x *= np.linspace(0, 1, len(x)) ** power
    return np.column_stack([x, np.concatenate([np.zeros(300), x[:-300]])])


def at_(x, start):
    out = np.zeros((N, 2)); put(out, x, start); return out


def write():
    s = Score()
    # ----- The cocoon: what is in there? C flat major, very far away -----
    share = [(0.0, 0), (0.5, 0.30), (1.1, 0.42), (1.7, 0.60), (2.2, 0.75), (2.62, 1.0)]
    chords = [(0.10, 1.60, "Cb"), (1.70, 0.48, "Db"), (2.17, 0.50, "Dbs")]
    named = lambda at: [c for t, _, c in chords if t <= at + 0.01][-1]
    voices_ = {"bass": {"Cb": "Cb2", "Db": "Db2", "Dbs": "Db2"}, "tenor": {"Cb": "Gb2 Cb3", "Db": "Ab2 Db3", "Dbs": "Ab2 Db3"}, "alto": {"Cb": "Eb3 Bb3", "Db": "F3 Ab3", "Dbs": "Gb3 Ab3"},
               "high": {"Cb": "Db4 Eb4 Gb4", "Db": "Db4 F4 Ab4", "Dbs": "Db4 Gb4 Ab4"}, "top": {"Cb": "Bb4 Db5", "Db": "Ab4 Db5", "Dbs": "Ab4 Eb5"}}
    for name, bank, preset, font, voice, level, pan, sound in (("floor", BASSES, SLOW, MS, "bass", -25.0, 0.4, 0.1), ("floor", CELLI, SLOW, MS, "tenor", -25.0, 0.3, 0.1), ("silk", VIOLAS, SLOW, MS, "alto", -27.0, 0.1, 0.1),
                                                               ("silk", SECONDS, SLOW, MS, "high", -28.0, -0.2, 0.1), ("silk", 0, SLOW, FR, "top", -29.0, -0.35, 0.1)):
        tie(s.part(name, bank, preset, level, pan, share, font, sound, 0.55, 1.2), chords, voices_[voice], 80)
    for preset, font, pan, less, points in ((OOH, MS, -0.2, 0.0, [(0.0, 0), (0.6, 0.6), (1.2, 0.9), (1.9, 1.0), (2.62, 0.7)]), (AH, MS, 0.2, 3.0, [(0.9, 0), (1.5, 0.25), (2.2, 0.6), (2.62, 1.0)]), (AH, FR, 0.0, 1.0, [(1.1, 0), (1.8, 0.25), (2.2, 0.55), (2.62, 1.0)])):
        tie(s.part("choir", 0, preset, -28.0 + less, pan, points, font, 0.12, 0.8, 1.5, low=150), chords, {c: voices_["alto"][c] + " " + voices_["high"][c] for c in ("Cb", "Db", "Dbs")}, 78)
    # Little lights with every beat of the heart.
    harp = s.part("harp", 0, HARP, -31.0, -0.25, None, MS, 0.0, 0.8, human=0.003); small = s.part("celesta", 0, CELESTA, -34.0, 0.3, None, MS, 0.0, 0.9, human=0.003)
    for i, at in enumerate(hearts()):
        lay(harp, at, 1.2, {"Cb": "Cb4 Gb4", "Db": "Db4 Ab4", "Dbs": "Db4 Ab4"}[named(at)], 52 + 5 * i)
        lay(small, at + 0.15 * (0.88 ** i), 0.8, split("Bb5 Gb5 Db6 Bb5 Ab5 Db6 Eb6")[i % 7:i % 7 + 1], 50 + 6 * i)
    # Every step in which the wrapping tears: one more note of a ladder.
    for bank, preset, up, level, pan in ((VIOLAS, PLUCKED, 0, -25.5, 0.15), (VIOLINS, PLUCKED, 12, -27.0, -0.3), (0, CELESTA, 24, -31.0, 0.3), (CELLI, PLUCKED, -12, -26.0, 0.3)):
        p = s.part("ladder", bank, preset, level, pan, None, MS, 0.0, 0.7, human=0.002)
        for i, (at, n) in enumerate(zip(TEARS, split("Gb3 Bb3 Db4 F4 Ab4"))):
            p.note(at, 0.6, midi(n) + up, 78 + 9 * i)
    for i, n in enumerate(split("Db3 Ab3 Db4 Eb4 Gb4 Ab4 Db5 Eb5 Gb5 Ab5 Db6 Eb6 Gb6 Ab6")):
        harp.note(BURST - 0.50 + 0.029 * i, 0.7, n, 60 + 3 * i)
    p = s.part("kicks", 0, TIMPANI, -27.0, -0.1, None, MS, 0.0, 0.5, human=0.002)
    for at, _, hard in KICKS:
        p.note(at, 0.3, "Cb2" if named(at) == "Cb" else "Db2", 30 + 330 * (hard - 0.05))
    for bank, pan, notes in ((VIOLINS, -0.4, "Gb5 Bb5"), (SECONDS, -0.15, "Db5 Eb5")):
        p = s.part("tremble", bank, TREMOLO, -29.0, pan, [(0.8, 0), (1.7, 0.3), (2.3, 0.7), (2.62, 1.0)], MS, 0.04, 0.5, 1.4)
        lay(p, 0.85, 0.86, notes, 76); lay(p, 1.70, 0.95, {"Gb5 Bb5": "Ab5 Db6", "Db5 Eb5": "F5 Ab5"}[notes], 80)
    s.sound(at_(cymbal(1.5, 1.4), BURST - 0.08 - 1.5), -26.0, 0.0, 0.3)
    s.cut(BURST - 0.085, 0.04)                                           # the breath before the great chord
    s.starts[s.scene] = (BURST - 0.005, 0.015)

    # ----- It bursts: G flat major, and there it comes home again -----
    great = [(2.6, 1.0), (3.1, 0.78), (3.7, 0.62), (4.2, 0.64), (4.32, 0.80), (5.2, 0.76), (5.88, 0.80), (6.2, 0.62), (6.7, 0.34), (7.2, 0.14), (7.9, 0.03), (8.3, 0.0)]
    harmony = [(bar(1), 3 * BEAT, "Gb"), (bar(2), 2 * BEAT, "Cb"), (bar(2, 2), BEAT, "Db"), (bar(3), 2.4, "Home")]
    seats = {"bass": {"Gb": "Gb2", "Cb": "Cb2", "Db": "Db2", "Home": "Gb2"}, "tenor": {"Gb": "Db3 Gb3", "Cb": "Gb2 Cb3", "Db": "Ab2 Db3", "Home": "Db3 Gb3"}, "alto": {"Gb": "Bb3 Db4", "Cb": "Eb3 Bb3 Db4", "Db": "F3 Ab3 Db4", "Home": "Gb3 Bb3 Db4"},
             "high": {"Gb": "Gb4 Bb4", "Cb": "Eb4 Gb4", "Db": "F4 Ab4", "Home": "Gb4 Bb4"}, "top": {"Gb": "Db5 Gb5", "Cb": "Bb4 Db5", "Db": "Ab4 Db5", "Home": "Bb4 Db5"}}
    for name, bank, preset, font, voice, level, pan, lead in (("floor", BASSES, SLOW, MS, "bass", -22.0, 0.4, 0.10), ("floor", CELLI, SLOW, MS, "tenor", -22.5, 0.3, 0.10), ("warm", VIOLAS, SLOW, MS, "alto", -24.0, 0.1, 0.10),
                                                              ("warm", SECONDS, SLOW, MS, "high", -25.0, -0.2, 0.10), ("warm", 0, SLOW, FR, "top", -26.0, -0.35, 0.10), ("burst", CELLI, FAST, MS, "tenor", -24.0, 0.3, 0.05), ("burst", VIOLAS, FAST, MS, "alto", -25.0, 0.1, 0.05)):
        tie(s.part(name, bank, preset, level, pan, great, font, lead, 0.5, 1.2), harmony, seats[voice], 92)
    for preset, font, pan, less in ((AH, MS, -0.2, 0.0), (AH, FR, 0.2, 1.5), (OOH, MS, 0.0, 1.0)):
        tie(s.part("choir", 0, preset, -24.5 - less, pan, great, font, 0.12, 0.75, 1.5, low=150), harmony, {c: seats["alto"][c] + " " + seats["high"][c] for c in seats["alto"]}, 84)
    for preset, font, voice, level, pan in ((TROMBONE, MS, "tenor", -25.5, 0.35), (TUBA, MS, "bass", -25.0, 0.45), (HORN, FR, "alto", -26.0, -0.3)):
        tie(s.part("brass", 0, preset, level, pan, great, font, 0.05, 0.5, 1.0, high=2200), harmony, seats[voice], 80)
    # The song of the drop: it climbs from the first bar to the third.
    song = [(1, 0, 1, "Bb4"), (1, 1, .5, "Ab4"), (1, 1.5, .5, "Bb4"), (1, 2, 1, "Db5"), (2, 0, 1, "Eb5"), (2, 1, 1, "Gb5"), (2, 2, 1, "F5"), (3, 0, 3.2, "Gb5")]
    sing = [(2.6, 0.90), (3.2, 0.66), (3.7, 0.74), (4.3, 0.92), (4.9, 1.0), (5.4, 0.9), (5.95, 0.95), (6.4, 0.6), (6.9, 0.30), (7.4, 0.12), (8.2, 0.0)]
    for name, bank, preset, font, up, level, pan, lead, high in (("horns", 0, HORN, MS, -12, -21.5, -0.28, 0.06, 3800), ("horns", 0, HORN, FR, -12, -23.5, 0.0, 0.05, 3800), ("violins", VIOLINS, FAST, MS, 0, -21.5, -0.35, 0.08, None),
                                                                ("violins", 0, FAST, FR, 0, -23.5, -0.2, 0.09, None), ("violins high", VIOLINS, SLOW, MS, 12, -28.0, -0.35, 0.11, None), ("celli", CELLI, FAST, MS, -12, -24.0, 0.3, 0.08, None)):
        p = s.part(name, bank, preset, level, pan, sing, font, lead, 0.55, 1.2, high=high)
        for b, beat, long, n in song:
            p.note(bar(b, beat), long * BEAT + 0.07, midi(n) + up, 94 if long >= 1 else 84)
    # Harp, bells and a tree of little bells: the light that falls out of the silk.
    flow = {"Gb": "Gb2 Db3 Bb3 Db4 Gb4 Bb4", "Cb": "Cb3 Gb3 Db4 Eb4 Bb4 Db5", "Db": "Db3 Ab3 Db4 F4 Ab4 Db5", "Home": "Gb2 Db3 Gb3 Bb3 Db4 Gb4"}
    harp = s.part("harp", 0, HARP, -26.0, 0.35, None, MS, 0.0, 0.65, human=0.004)
    for i, n in enumerate(split("Gb2 Db3 Gb3 Bb3 Db4 Gb4 Bb4 Db5 Gb5 Bb5 Db6 Gb6")):
        harp.note(BURST - 0.004 + 0.016 * i, 1.8, n, 92)
    for i in range(2, 15):
        at = bar(1) + i * BEAT / 2; c = [h for h in harmony if h[0] <= at + 0.01][-1][2]
        harp.note(at, 1.1, split(flow[c])[i % 6], 72 - 3.0 * max(0, i - 11) - (6 if i % 2 else 0))
    small = s.part("celesta", 0, CELESTA, -30.0, -0.35, None, MS, 0.0, 0.75, human=0.004)
    for i, n in enumerate(split("Gb6 Db6 Bb5 Gb6 Db7 Bb6 Gb6 Db6 Bb6 Gb6 Db6 Bb5")):
        small.note(BURST + 0.09 + 0.085 * i + 0.004 * i * i, 0.8, n, 86 - 3 * i)
    for i, (at, n) in enumerate(((bar(2), "Bb6"), (bar(2, 0.5), "Gb6"), (bar(2, 1), "Db7"), (bar(3), "Gb6"), (bar(3, 0.5), "Bb6"))):
        small.note(at, 1.0, n, 70 - 3 * i)
    s.part("bell tree", 128, 48, -30.0, 0.2, [(2.6, 1.0), (4.1, 0.8), (5.3, 0.0)], MS, 0.0, 0.6, human=0.0).note(BURST - 0.62, 3.0, 84, 84)        # its loudest moment is late
    p = s.part("bells", 0, 14, -30.0, 0.25, None, MS, 0.0, 0.7, human=0.002)
    p.note(BURST, 2.4, "Gb4", 88); p.note(BURST, 2.4, "Db5", 70); p.note(bar(2), 2.0, "Cb5", 58)
    s.part("crash", 128, 48, -25.0, 0.0, None, MS, 0.0, 0.5, human=0.0).note(BURST, 2.0, 57, 112)
    s.sound(score.drums([(BURST, 46.2, 0.7, 1.0), (BURST, 69.3, 0.5, 0.8), (bar(2), 61.7, 0.6, 0.42), (bar(3), 46.2, 0.6, 0.34)], 0.006, 3, 9), -20.5, 0.0, 0.4, high=1600, long=0.2)
    p = s.part("timpani", 0, TIMPANI, -23.0, -0.12, None, MS, 0.0, 0.5, human=0.002)
    p.note(BURST, 0.8, "Gb2", 108); p.note(bar(3), 0.8, "Gb2", 62)
    for i in range(12):
        p.note(bar(2) - 0.60 + 0.05 * i, 0.1, "Cb2", 22 + 3.2 * i)
    p.note(bar(2), 0.8, "Cb2", 76)
    return s


# How loud the music is meant to be from moment to moment (second, LUFS, measured from, to). Where the noises tell the story it stays below them.
HAND = [(0.4, -36, 0, .3), (0.9, -30.5, 0, .3), (1.4, -26.5, 0, .3), (1.9, -23, 0, .25), (2.3, -20, 0, .2), (2.55, -18, -.1, .05), (2.67, -13.0, .03, .4), (3.2, -16, 0, .4), (3.8, -17.5, 0, .5),
        (4.35, -17, 0, .5), (4.9, -16.5, 0, .5), (5.5, -16.5, 0, .4), (5.95, -17, 0, .4), (6.4, -21, 0, .3), (6.9, -27, 0, .3), (7.4, -34, 0, .3), (7.9, -42, 0, .3)]


if __name__ == "__main__":
    x = write().play()
    x = shelf(bell(x, 380, -1.5, 0.8), 4500, 1.0)
    x, moved = score.ride(x, HAND, 12.0)
    print("the hand on the fader:", " ".join(f"{t:g}:{g:+.0f}" for t, g in moved))
    np.savez(os.path.join(HERE, "music.npz"), music=x.astype(np.float32))
    print("music: peak %.1f dB, loudest %.1f" % (20 * np.log10(np.abs(x).max()), loudest(x, 0.4)))
    if "wav" in sys.argv:
        import soundfile
        soundfile.write(os.path.join(HERE, "music.wav"), np.clip(x, -1, 1), SR, subtype="PCM_16")
