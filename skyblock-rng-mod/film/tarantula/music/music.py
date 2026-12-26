"""The music of the film, written for it: E flat minor while the spider is alive, and G flat major when the cocoon bursts.

The eyes in the dark are plucked notes that climb by sighing half steps, ever faster; when the eyes of the spider go out, the
same notes fall. What she creeps to is the smallest step there is, E flat and E. Nothing is louder than what is seen: before
the blow the players stop dead, so that one hears the blade alone. music.py writes music.npz; mix.py adds the noises."""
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
from noises import N, T, bent, ends, loudest, recording, shaped, take

VIOLINS, SECONDS, VIOLAS, CELLI, BASSES = 20, 25, 30, 40, 50
FAST, SLOW, TREMOLO, PLUCKED = 48, 49, 44, 45
HORN, TROMBONE, TUBA, TIMPANI, HARP, CELESTA, AH, OOH = 60, 57, 58, 47, 46, 8, 52, 53
BEAT = 1.85 / 3                       # after the burst: a slow three, one bar 1.85 seconds
bar = lambda n, beat=0.0: BURST + (n - 1) * 1.85 + beat * BEAT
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
    # ----- In the dark -----
    for bank, note, level, pan in ((BASSES, "Eb2", -40.0, 0.35), (CELLI, "Bb2", -43.0, 0.25)):
        s.part("ground", bank, SLOW, level, pan, [(0.3, 0), (1.4, 0.35), (2.5, 0.8), (2.95, 1.0), (3.3, 0.4)], lead=0.1).note(0.3, 2.9, note, 60)
    # One plucked note for every pair of eyes: they climb, and each second one sighs back by the smallest step.
    climb = split("Eb3 Bb3 Gb4 F4 Cb5 Bb4 Eb5 D5 Gb5 F5 Cb6 Bb5 Eb6 D6 Gb6 F6")
    for side in (-1, 1):
        harp = s.part("harp", 0, HARP, -35.0, 0.55 * side, lead=0.0, send=0.8, human=0.003)
        small = s.part("celesta", 0, CELESTA, -40.0, 0.60 * side, lead=0.0, send=0.9, human=0.003)
        for i, ((_, (at, angle, _), _, _), n) in enumerate(zip(BROOD, climb)):
            if angle * side > 0:
                harp.note(at, 1.6, n, 58 + 1.4 * i)
                if i > 1:
                    small.note(at + 0.004, 0.9, midi(n) + 12, 50 + 1.6 * i)
    for bank, notes, pan in ((VIOLINS, "D6 Eb6", -0.4), (SECONDS, "A5 Bb5", -0.1)):
        lay(s.part("shiver", bank, TREMOLO, -34.0, pan, [(1.7, 0), (2.2, 0.25), (2.7, 0.8), (2.88, 1.0), (2.93, 0)], wide=1.4), 1.7, 1.2, notes, 70)
    # ----- Something creeps over the hole: E flat, E, E flat … -----
    steps = ((2.98, 0.26, "Eb2"), (3.27, 0.22, "E2"), (3.52, 0.25, "Eb2"), (3.80, 0.23, "E2"), (4.06, 0.33, "F2"))
    grow = [(2.9, 0.45), (3.5, 0.6), (4.1, 0.9), (4.38, 1.0)]
    for name, bank, preset, font, up, level, pan, high in (("creep", BASSES, FAST, MS, 0, -29.0, 0.4, None), ("creep", CELLI, FAST, MS, 0, -29.0, 0.25, None), ("creep", 0, 70, MS, 0, -32.0, -0.1, 1800), ("creep", 0, TROMBONE, FR, 0, -33.0, 0.3, 900)):
        p = s.part(name, bank, preset, level, pan, grow, font, 0.07, high=high)
        for at, long, n in steps:
            p.note(at, long, midi(n) + up, 92)
    for bank, notes, pan, font in ((VIOLAS, "C4 Db4", 0.1, MS), (SECONDS, "D4 Eb4", -0.2, MS), (0, "E4 F4", -0.4, FR)):
        p = lay(s.part("cluster", bank, TREMOLO, -32.0, pan, [(3.1, 0), (3.6, 0.2), (4.1, 0.6), (4.38, 1.0)], font, wide=1.4), 3.05, 1.5, notes, 90)
        p.glide([(3.05, 0.0), (3.5, 0.6), (4.0, 3.0), (4.38, 7.0)])
    s.sound(at_(cymbal(1.75, 1.2), DESCENT - 1.75), -27.0, 0.0, 0.3)
    s.cut(DESCENT - 0.01, 0.05)

    # ----- She drops, and hangs there -----
    p = lay(s.part("fall", 0, TREMOLO, -33.0, 0.0, [(4.52, 0.2), (4.7, 0.7), (5.06, 1.0), (5.12, 0)], FR, 0.03, 0.5, 1.5), 4.5, 0.62, "Eb6 E6 A5 Bb5", 84)
    p.glide([(4.5, 0.0), (4.6, -0.5), (4.85, -5.0), (5.12, -12.0)])
    sting = [(5.05, 1.0), (5.2, 0.8), (5.5, 0.34), (5.8, 0.30), (6.0, 0.55), (6.5, 1.0), (6.62, 0.0)]
    for bank, preset, font, notes, level, pan in ((BASSES, FAST, MS, "Eb2 A2", -22.0, 0.4), (CELLI, FAST, MS, "Eb2 A2 E3", -23.0, 0.25), (0, TROMBONE, MS, "Eb2 A2", -25.0, 0.35), (0, TUBA, MS, "Eb2", -24.0, 0.45), (0, HORN, FR, "E3 A3", -28.0, -0.3)):
        lay(s.part("sting", bank, preset, level, pan, sting, font, 0.05, high=1800 if preset in (TROMBONE, TUBA, HORN) else None), CAUGHT, 1.45, notes, 108)
    p = s.part("timpani", 0, TIMPANI, -22.0, -0.1, None, lead=0.0, human=0.002); p.note(CAUGHT, 0.6, "Eb2", 112)
    for i, at in enumerate(EYES):                                        # her eyes: four low dyads that rise
        lay(s.part("eyes", 0, HORN, -28.0, -0.3, None, MS, 0.03, high=2600), at, 0.30, ("Eb3 E3", "Gb3 G3", "A3 Bb3", "C4 Db4")[i], 96)
        lay(s.part("eyes", CELLI, PLUCKED, -27.0, 0.2, None, MS, 0.0), at, 0.4, ("Eb2 E3", "Gb2 G3", "A2 Bb3", "C3 Db4")[i], 104)
    for bank, notes, pan, font in ((VIOLINS, "A5 Bb5 Cb6", -0.4, MS), (SECONDS, "E5 F5 Gb5", -0.15, MS), (0, "C5 Db5 D5", 0.15, FR), (VIOLAS, "A4 Bb4", 0.2, MS)):
        p = lay(s.part("scream", bank, TREMOLO, -24.0, pan, [(5.82, 0.0), (5.95, 0.5), (6.3, 0.9), (6.55, 1.0), (6.66, 0.0)], font, 0.04, wide=1.4), 5.84, 0.80, notes, 112)
        p.glide([(5.84, -1.0), (6.05, 0.5), (6.6, 3.0)])
    run = split("Eb3 F3 Gb3 Ab3 Bb3 Cb4 D4 Eb4 F4 Gb4 A4 Bb4"); quick = []
    for i, n in enumerate(run):                                          # the leap: everybody runs upwards
        quick.append((6.66 + i * 0.031, midi(n), 0.45 + 0.05 * i))
    s.sound(score.strokes((VIOLINS, FAST, MS), [(t, p + 12, f) for t, p, f in quick], 0.05, 0.4), -23.0, -0.3, 0.4)
    s.sound(score.strokes((VIOLAS, FAST, MS), quick, 0.05, 0.4), -24.0, 0.15, 0.4)
    p = lay(s.part("rip", 0, HORN, -24.5, -0.3, [(6.62, 0.2), (6.95, 1.0), (7.04, 1.0)], MS, 0.03), 6.66, 0.4, "Eb4 Bb3", 110)
    p.glide([(6.6, -9.0), (6.75, -7.0), (6.98, 0.0)])
    s.cut(CLOSE - 0.03, 0.04)

    # ----- The blow -----
    blow = [(7.2, 1.0), (7.42, 0.85), (7.66, 0.42), (8.0, 0.12), (8.3, 0.0)]
    for bank, preset, font, notes, level, pan in ((BASSES, FAST, MS, "Eb2", -20.5, 0.4), (CELLI, FAST, MS, "Eb2 Bb2", -21.0, 0.25), (VIOLAS, FAST, MS, "Gb3 Bb3 Eb4", -23.0, 0.1), (VIOLINS, FAST, MS, "Bb4 Eb5 Gb5", -23.5, -0.35),
                                                  (0, TROMBONE, MS, "Eb2 Bb2 Gb3", -21.0, 0.35), (0, TUBA, MS, "Eb2", -21.5, 0.45), (0, HORN, MS, "Eb3 Gb3 Bb3", -22.5, -0.3), (0, 56, FR, "Bb3 Eb4", -27.0, 0.1)):
        p = lay(s.part("blow", bank, preset, level, pan, blow, font, 0.05 if bank else 0.025, high=2600 if bank == 0 else None), HIT, 0.95, notes, 116)
        p.glide([(HIT, 0.0), (HIT + 0.12, 0.0), (8.2, -1.0)])            # it sags, as if someone held the tape
    s.sound(score.drums([(HIT, 38.9, 0.55, 1.0), (HIT, 58.3, 0.45, 0.9)], 0.004, 3, 5), -20.0, 0.0, 0.35, high=1800, long=0.2)
    s.part("crash", 128, 48, -27.0, 0.1, None, MS, 0.0, human=0.0).note(HIT, 1.0, 57, 104)

    # ----- She dies: the notes of the beginning fall, one for every pair of eyes that goes out -----
    for name, preset, up, level, pan in (("harp", HARP, 0, -31.0, 0.3), ("celesta", CELESTA, 12, -38.0, 0.35), ("harp low", HARP, -12, -34.0, 0.25)):
        p = s.part(name, 0, preset, level, pan, None, MS, 0.0, 0.8, human=0.002)
        for at, n in zip(BLIND, split("Bb4 Ab4 Gb4 F4")):
            p.note(at, 1.4, midi(n) + up, 74)
    for bank, notes, level, pan in ((CELLI, "Eb3", -36.0, 0.25), (BASSES, "Eb2", -36.0, 0.4), (VIOLAS, "A3", -39.0, 0.1)):
        lay(s.part("dying", bank, SLOW, level, pan, [(8.2, 0), (8.7, 0.6), (9.0, 1.0), (9.13, 1.0), (9.17, 0)], lead=0.1), 8.25, 0.95, notes, 66)
    p = s.part("snap", VIOLAS, PLUCKED, -25.0, 0.2, None, lead=0.0, human=0.002); p.note(SNAP, 0.3, ["A3", "Eb4"], 118)
    p = lay(s.part("down", 0, TREMOLO, -33.0, 0.15, [(9.17, 0.3), (9.5, 1.0), (9.60, 1.0), (9.64, 0)], FR, 0.03, 0.4, 1.4), 9.17, 0.46, "Eb5 E5 A4", 84)
    p.glide([(9.17, 0.0), (9.3, -2.0), (9.62, -12.0)])
    land = [(9.55, 1.0), (9.75, 0.7), (10.0, 0.3), (10.5, 0.06), (10.9, 0)]
    for bank, preset, font, notes, level, pan in ((BASSES, FAST, MS, "Eb2 E2", -22.0, 0.4), (CELLI, FAST, MS, "Eb2", -23.0, 0.25), (0, TROMBONE, MS, "Eb2 Bb2", -24.0, 0.35), (0, TUBA, MS, "Eb2", -23.0, 0.45)):
        lay(s.part("impact", bank, preset, level, pan, land, font, 0.04, high=1500 if bank == 0 else None), FALLEN, 1.0, notes, 112)
    p = s.part("piano", 0, 0, -25.0, 0.0, None, MS, 0.0, 0.6, high=2400, human=0.0); p.note(FALLEN, 1.4, ["Eb1", "Bb1", "E2"], 100)
    s.sound(score.drums([(FALLEN, 38.9, 0.6, 1.0), (FALLEN + 0.30, 38.9, 0.4, 0.35)], 0.005, 3, 7), -21.0, 0.0, 0.35, high=1200, long=0.2)

    # ----- The cocoon: what is in there? C flat major, very far away -----
    far = [(10.0, 0), (10.6, 0.35), (11.35, 0.55), (12.2, 0.8), (12.7, 1.0), (13.12, 1.35)]
    share = [(t, v / 1.35) for t, v in far]
    chords = [(10.2, 2.05, "Cb"), (12.2, 0.50, "Db"), (12.67, 0.50, "Dbs")]
    voices_ = {"bass": {"Cb": "Cb2", "Db": "Db2", "Dbs": "Db2"}, "tenor": {"Cb": "Gb2 Cb3", "Db": "Ab2 Db3", "Dbs": "Ab2 Db3"}, "alto": {"Cb": "Eb3 Bb3", "Db": "F3 Ab3", "Dbs": "Gb3 Ab3"},
               "high": {"Cb": "Db4 Eb4 Gb4", "Db": "Db4 F4 Ab4", "Dbs": "Db4 Gb4 Ab4"}, "top": {"Cb": "Bb4 Db5", "Db": "Ab4 Db5", "Dbs": "Ab4 Eb5"}}
    for name, bank, preset, font, voice, level, pan, sound in (("floor", BASSES, SLOW, MS, "bass", -25.0, 0.4, 0.1), ("floor", CELLI, SLOW, MS, "tenor", -25.0, 0.3, 0.1), ("silk", VIOLAS, SLOW, MS, "alto", -27.0, 0.1, 0.1),
                                                               ("silk", SECONDS, SLOW, MS, "high", -28.0, -0.2, 0.1), ("silk", 0, SLOW, FR, "top", -29.0, -0.35, 0.1)):
        tie(s.part(name, bank, preset, level, pan, share, font, sound, 0.55, 1.2), chords, voices_[voice], 80)
    for preset, font, pan, less, points in ((OOH, MS, -0.2, 0.0, [(10.2, 0), (10.8, 0.6), (11.6, 0.9), (12.4, 1.0), (13.12, 0.7)]), (AH, MS, 0.2, 3.0, [(11.3, 0), (12.0, 0.25), (12.7, 0.6), (13.12, 1.0)]), (AH, FR, 0.0, 1.0, [(11.6, 0), (12.3, 0.25), (12.7, 0.55), (13.12, 1.0)])):
        tie(s.part("choir", 0, preset, -28.0 + less, pan, points, font, 0.12, 0.8, 1.5, low=150), chords, {c: voices_["alto"][c] + " " + voices_["high"][c] for c in ("Cb", "Db", "Dbs")}, 78)
    # Little lights with every beat of the heart.
    harp = s.part("harp", 0, HARP, -31.0, -0.25, None, MS, 0.0, 0.8, human=0.003); small = s.part("celesta", 0, CELESTA, -34.0, 0.3, None, MS, 0.0, 0.9, human=0.003)
    for i, at in enumerate(hearts()):
        c = "Cb" if at < 12.2 else "Db" if at < 12.67 else "Dbs"
        lay(harp, at, 1.2, {"Cb": "Cb4 Gb4", "Db": "Db4 Ab4", "Dbs": "Db4 Ab4"}[c], 52 + 5 * i)
        lay(small, at + BEAT / 4 * (0.88 ** i), 0.8, split("Bb5 Gb5 Db6 Bb5 Ab5 Db6 Eb6")[i % 7:i % 7 + 1], 50 + 6 * i)
    for i, n in enumerate(split("Db3 Ab3 Db4 Eb4 Gb4 Ab4 Db5 Eb5 Gb5 Ab5 Db6 Eb6 Gb6 Ab6")):
        harp.note(12.70 + 0.030 * i, 0.7, n, 60 + 3 * i)
    p = s.part("kicks", 0, TIMPANI, -27.0, -0.1, None, MS, 0.0, 0.5, human=0.002)
    for at, _, hard in KICKS:
        p.note(at, 0.3, "Cb2" if at < 12.2 else "Db2", 30 + 330 * (hard - 0.05))
    for bank, pan, notes in ((VIOLINS, -0.4, "Gb5 Bb5"), (SECONDS, -0.15, "Db5 Eb5")):
        p = s.part("tremble", bank, TREMOLO, -29.0, pan, [(11.3, 0), (12.2, 0.3), (12.8, 0.7), (13.12, 1.0)], MS, 0.04, 0.5, 1.4)
        lay(p, 11.35, 0.86, notes, 76); lay(p, 12.2, 0.95, {"Gb5 Bb5": "Ab5 Db6", "Db5 Eb5": "F5 Ab5"}[notes], 80)
    s.sound(at_(cymbal(1.5, 1.4), 13.12 - 1.5), -26.0, 0.0, 0.3)
    s.cut(BURST - 0.105, 0.04)                                           # the breath before the great chord
    s.starts[s.scene] = (BURST - 0.005, 0.015)

    # ----- It bursts: G flat major -----
    great = [(13.1, 1.0), (13.6, 0.78), (14.4, 0.60), (15.0, 0.62), (15.1, 0.78), (16.2, 0.74), (16.85, 0.78), (16.95, 0.70), (17.5, 0.48), (18.0, 0.24), (18.6, 0.08), (19.2, 0.0)]
    harmony = [(bar(1), 3 * BEAT, "Gb"), (bar(2), 2 * BEAT, "Cb"), (bar(2, 2), BEAT, "Db"), (bar(3), 2.4, "Ebm")]
    seats = {"bass": {"Gb": "Gb2", "Cb": "Cb2", "Db": "Db2", "Ebm": "Eb2"}, "tenor": {"Gb": "Db3 Gb3", "Cb": "Gb2 Cb3", "Db": "Ab2 Db3", "Ebm": "Bb2 Eb3"}, "alto": {"Gb": "Bb3 Db4", "Cb": "Eb3 Bb3 Db4", "Db": "F3 Ab3 Db4", "Ebm": "Gb3 Bb3 Eb4"},
             "high": {"Gb": "Gb4 Bb4", "Cb": "Eb4 Gb4", "Db": "F4 Ab4", "Ebm": "Eb4 Gb4"}, "top": {"Gb": "Db5 Gb5", "Cb": "Bb4 Db5", "Db": "Ab4 Db5", "Ebm": "Bb4 Eb5"}}
    for name, bank, preset, font, voice, level, pan, lead in (("floor", BASSES, SLOW, MS, "bass", -22.0, 0.4, 0.10), ("floor", CELLI, SLOW, MS, "tenor", -22.5, 0.3, 0.10), ("warm", VIOLAS, SLOW, MS, "alto", -24.0, 0.1, 0.10),
                                                              ("warm", SECONDS, SLOW, MS, "high", -25.0, -0.2, 0.10), ("warm", 0, SLOW, FR, "top", -26.0, -0.35, 0.10), ("burst", CELLI, FAST, MS, "tenor", -24.0, 0.3, 0.05), ("burst", VIOLAS, FAST, MS, "alto", -25.0, 0.1, 0.05)):
        tie(s.part(name, bank, preset, level, pan, great, font, lead, 0.5, 1.2), harmony, seats[voice], 92)
    for preset, font, pan, less in ((AH, MS, -0.2, 0.0), (AH, FR, 0.2, 1.5), (OOH, MS, 0.0, 1.0)):
        tie(s.part("choir", 0, preset, -24.5 - less, pan, great, font, 0.12, 0.75, 1.5, low=150), harmony, {c: seats["alto"][c] + " " + seats["high"][c] for c in seats["alto"]}, 84)
    for preset, font, voice, level, pan in ((TROMBONE, MS, "tenor", -25.5, 0.35), (TUBA, MS, "bass", -25.0, 0.45), (HORN, FR, "alto", -26.0, -0.3)):
        tie(s.part("brass", 0, preset, level, pan, great, font, 0.05, 0.5, 1.0, high=2200), harmony, seats[voice], 80)
    # The song of the drop: it climbs from the first bar to the third.
    song = [(1, 0, 1, "Bb4"), (1, 1, .5, "Ab4"), (1, 1.5, .5, "Bb4"), (1, 2, 1, "Db5"), (2, 0, 1, "Eb5"), (2, 1, 1, "Gb5"), (2, 2, 1, "F5"), (3, 0, 1.5, "Gb5"), (3, 1.5, .5, "F5"), (3, 2, 1.6, "Eb5")]
    sing = [(13.1, 0.90), (13.8, 0.66), (14.4, 0.74), (15.05, 0.90), (15.7, 1.0), (16.3, 0.9), (16.9, 0.95), (17.6, 0.6), (18.1, 0.35), (18.7, 0.10), (19.2, 0.0)]
    for name, bank, preset, font, up, level, pan, lead, high in (("horns", 0, HORN, MS, -12, -21.5, -0.28, 0.06, 3800), ("horns", 0, HORN, FR, -12, -23.5, 0.0, 0.05, 3800), ("violins", VIOLINS, FAST, MS, 0, -21.5, -0.35, 0.08, None),
                                                                ("violins", 0, FAST, FR, 0, -23.5, -0.2, 0.09, None), ("violins high", VIOLINS, SLOW, MS, 12, -28.0, -0.35, 0.11, None), ("celli", CELLI, FAST, MS, -12, -24.0, 0.3, 0.08, None)):
        p = s.part(name, bank, preset, level, pan, sing, font, lead, 0.55, 1.2, high=high)
        for b, beat, long, n in song:
            p.note(bar(b, beat), long * BEAT + 0.07, midi(n) + up, 94 if long >= 1 else 84)
    # Harp, bells and a tree of little bells: the light that falls out of the silk.
    flow = {"Gb": "Gb2 Db3 Bb3 Db4 Gb4 Bb4", "Cb": "Cb3 Gb3 Db4 Eb4 Bb4 Db5", "Db": "Db3 Ab3 Db4 F4 Ab4 Db5", "Ebm": "Eb3 Bb3 Eb4 Gb4 Bb4 Eb5"}
    harp = s.part("harp", 0, HARP, -26.0, 0.35, None, MS, 0.0, 0.65, human=0.004)
    for i, n in enumerate(split("Gb2 Db3 Gb3 Bb3 Db4 Gb4 Bb4 Db5 Gb5 Bb5 Db6 Gb6")):
        harp.note(BURST - 0.004 + 0.016 * i, 1.8, n, 92)
    for i in range(2, 15):
        at = bar(1) + i * BEAT / 2; c = [h for h in harmony if h[0] <= at + 0.01][-1][2]
        harp.note(at, 1.1, split(flow[c])[i % 6], 72 - 2.0 * max(0, i - 11) - (6 if i % 2 else 0))
    small = s.part("celesta", 0, CELESTA, -30.0, -0.35, None, MS, 0.0, 0.75, human=0.004)
    for i, n in enumerate(split("Gb6 Db6 Bb5 Gb6 Db7 Bb6 Gb6 Db6 Bb6 Gb6 Db6 Bb5")):
        small.note(BURST + 0.09 + 0.085 * i + 0.004 * i * i, 0.8, n, 86 - 3 * i)
    for i, (at, n) in enumerate(((bar(2), "Bb6"), (bar(2, 0.5), "Gb6"), (bar(2, 1), "Db7"), (bar(3), "Gb6"), (bar(3, 0.5), "Eb6"))):
        small.note(at, 1.0, n, 70 - 3 * i)
    s.part("bell tree", 128, 48, -30.0, 0.2, [(13.1, 1.0), (14.6, 0.8), (15.8, 0.0)], MS, 0.0, 0.6, human=0.0).note(BURST - 0.62, 3.0, 84, 84)        # its loudest moment is late
    p = s.part("bells", 0, 14, -30.0, 0.25, None, MS, 0.0, 0.7, human=0.002)
    p.note(BURST, 2.4, "Gb4", 88); p.note(BURST, 2.4, "Db5", 70); p.note(bar(2), 2.0, "Cb5", 58)
    s.part("crash", 128, 48, -25.0, 0.0, None, MS, 0.0, 0.5, human=0.0).note(BURST, 2.0, 57, 112)
    s.sound(score.drums([(BURST, 46.2, 0.7, 1.0), (BURST, 69.3, 0.5, 0.8), (bar(2), 61.7, 0.6, 0.42), (bar(3), 38.9, 0.6, 0.34)], 0.006, 3, 9), -20.5, 0.0, 0.4, high=1600, long=0.2)
    p = s.part("timpani", 0, TIMPANI, -23.0, -0.12, None, MS, 0.0, 0.5, human=0.002)
    p.note(BURST, 0.8, "Gb2", 108); p.note(bar(3), 0.8, "Eb2", 62)
    for i in range(12):
        p.note(bar(2) - 0.60 + 0.05 * i, 0.1, "Cb2", 22 + 3.2 * i)
    p.note(bar(2), 0.8, "Cb2", 76)

    # ----- The light fades, and they are back -----
    for bank, notes, pan in ((VIOLINS, "D6 Eb6", -0.4), (SECONDS, "A5 Bb5", -0.1)):
        lay(s.part("shiver", bank, TREMOLO, -39.0, pan, [(17.8, 0), (18.4, 0.6), (18.9, 1.0), (19.18, 0.9), (19.24, 0)], wide=1.4), 17.8, 1.42, notes, 66)
    for side in (-1, 1):
        harp = s.part("harp", 0, HARP, -36.0, 0.5 * side, lead=0.0, send=0.8, human=0.003)
        for i, ((_, _, _, (at, angle, _)), n) in enumerate(sorted(zip(BROOD, climb), key=lambda e: e[0][3][0])):
            if angle * side > 0 and i % 2 == 0:
                harp.note(at, 1.2, climb[4 + i // 2], 56)
    for bank, preset, font, level, pan in ((BASSES, FAST, MS, -32.0, 0.4), (CELLI, FAST, MS, -33.0, 0.25), (0, 70, MS, -36.0, -0.1)):
        p = s.part("creep", bank, preset, level, pan, [(18.2, 0.4), (18.7, 0.8), (19.2, 1.0), (19.6, 0.6), (20.3, 0.0)], font, 0.07, 0.6)
        p.note(18.50, 0.36, "Eb2", 78); p.note(18.84, 0.36, "E2", 84); p.note(END, 1.0, "Eb2", 88)
    s.sound(score.drums([(END, 38.9, 0.7, 0.8)], 0.005, 3, 11), -27.0, 0.0, 0.5, high=700, long=0.2)
    s.part("piano", 0, 0, -31.0, 0.0, None, MS, 0.0, 0.7, high=1800, human=0.0).note(END, 1.6, ["Eb1", "Eb2"], 80)
    return s


# How loud the music is meant to be from moment to moment (second, LUFS, measured from, to). Where the noises tell the story it stays below them.
HAND = [(0.75, -41, 0, .4), (1.6, -37, 0, .4), (2.3, -34, 0, .3), (2.8, -31, -.1, .08), (3.0, -33, 0, .25), (3.6, -30, 0, .3), (4.3, -25, -.2, .05), (4.6, -35, 0, .3), (5.05, -21, .05, .3), (5.4, -25, 0, .3), (5.8, -26, -.2, .05), (6.0, -22, 0, .2),
        (6.4, -19, 0, .2), (6.7, -21, 0, .1), (6.95, -19, -.1, .05), (7.25, -16.5, .05, .35), (7.7, -22, 0, .2), (8.1, -31, 0, .15), (8.35, -30, 0, .3), (8.75, -33, 0, .3), (9.1, -33, -.2, 0), (9.2, -28, 0, .2), (9.5, -29, 0, .1), (9.6, -17.5, .02, .3),
        (10.0, -28, 0, .2), (10.5, -35, 0, .3), (11.0, -33, 0, .3), (11.5, -29, 0, .3), (12.2, -26, 0, .3), (12.7, -22.5, 0, .25), (13.04, -19.5, -.1, .05), (13.17, -13.0, .03, .4), (13.7, -16, 0, .4), (14.4, -18, 0, .5), (15.0, -17.5, 0, .5),
        (15.6, -16.5, 0, .5), (16.4, -16.5, 0, .4), (16.95, -16.5, 0, .4), (17.5, -20, 0, .3), (17.9, -25, 0, .3), (18.3, -31, 0, .3), (18.8, -32, 0, .3), (19.15, -28, .05, .4), (19.7, -34, 0, .4), (20.3, -42, 0, .4)]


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
