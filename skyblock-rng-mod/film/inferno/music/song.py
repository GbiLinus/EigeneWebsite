"""The music of the film, written for it: D minor as long as the dice roll (F minor for the second one), with a hint of the Dies
irae, the chant of the last judgement from the 13th century, and D major when they burst. Before every blow there is a breath
of silence. Nothing is louder than what is seen. song.py writes music_<film>.npz; mix.py adds the noises. Which film: see
cues.py. Until the first number lies they all sound the same, so nobody can hear what comes."""
import os
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cues                                                              # first, so the players work with the times of this film
import sounds
import numpy as np
import engine
import music
import score
from cues import *
from engine import FR, MS, SR, bell, db, midi, shelf
from music import AH, BASSES, CELESTA, CELLI, FAST, HARP, HORN, OOH, PLUCKED, SECONDS, SLOW, TIMPANI, TREMOLO, TROMBONE, TUBA, VIOLAS, VIOLINS, Score, at_, cymbal, lay, split, tie
from noises import loudest
engine.CACHE = os.path.join(HERE, "cache"); os.makedirs(engine.CACHE, exist_ok=True)

TRUMPET, ORGAN = 56, 19
BEAT = (LEAVE - BURST) / 6               # after the burst: two bars of three, and the third begins where the film goes back into the game
bar = lambda n, beat=0.0: BURST + (n - 1) * 3 * BEAT + beat * BEAT
UP = (0, 3, 0)                           # the second die is a minor third higher


def moved(names, up):
    return [midi(n) + up for n in (split(names) if isinstance(names, str) else names)]


def blow(s, name, at, low, high, long, level, force=112, up=0):
    """Everyone at once: the low brass and the strings."""
    low, high = moved(low, up), moved(high, up)
    for bank, preset, font, notes, less, pan in ((0, TROMBONE, MS, low, 0.0, 0.3), (0, TUBA, MS, low[:1], 0.5, 0.42), (0, HORN, MS, high, 1.5, -0.3), (CELLI, FAST, MS, low, 2.0, 0.3), (BASSES, FAST, MS, low[:1], 1.0, 0.4),
                                                  (VIOLAS, FAST, MS, high, 3.0, 0.1)):
        lay(s.part(name, bank, preset, level - less, pan, [(at - 0.05, 1.0), (at + 0.10, 0.9), (at + long, 0.35), (at + long + 0.1, 0.0)], font, 0.03, 0.5, 1.0, human=0.003), at, long, notes, force)


def approach(s, die):
    """Over the lava hardly anything, and it comes closer."""
    hit, up = STRIKES[die], UP[die]; first = 0.02 if die == 0 else CALL + 0.02
    near = [(0.0, 0), (0.35, 0.30), (0.70, 0.62), (0.84, 1.0), (0.95, 0.7), (1.12, 0.0)] if die == 0 else [(CALL, 0.25), (hit - 0.2, 0.6), (hit - 0.01, 1.0), (hit + 0.10, 0.7), (hit + 0.27, 0.0)]
    for name, bank, preset, font, notes, level, pan in (("deep", BASSES, SLOW, MS, "D2", -26.0, 0.4), ("deep", CELLI, SLOW, MS, "D2 A2", -27.0, 0.3), ("deep", 0, OOH, MS, "D3 A3", -29.0, -0.2), ("deep", VIOLAS, TREMOLO, MS, "D3 Eb3", -31.0, 0.1)):
        lay(s.part(name, bank, preset, level, pan, near, font, 0.1, 0.7, 1.3), first, hit + 0.20 - first, moved(notes, up), 78)


def strike(s, die, long=0.42, level=-19.5):
    """It strikes."""
    at, up = STRIKES[die], UP[die]; deep = 2 ** (up / 12)
    blow(s, "strike", at, "D2 A2 D3", "F3 A3 D4", long, level, up=up)
    s.sound(score.drums([(at, 46.2 * deep, 0.8, 1.0), (at, 69.3 * deep, 0.5, 0.7)], 0.006, 3, 9), -18.5, 0.0, 0.45, high=1800, long=0.2)
    s.part("timpani", 0, TIMPANI, -22.0, -0.12, None, MS, 0.0, 0.5, human=0.002).note(at, 0.8, midi("D2") + up, 112)
    s.part("crash", 128, 48, -27.0, 0.1, [(at - 0.05, 1.0), (at + 0.6, 0.6), (at + 1.2, 0.0)], MS, 0.0, 0.5, human=0.0).note(at, 1.3, 57, 100)


def chant(s, die):
    """It rolls, and time stands nearly still: four notes of the Dies irae, and high above them the strings shimmer until it falls."""
    at, edge, falls, up = STRIKES[die], STANDS[die], FALLS[die], UP[die]
    step = (edge - at - 0.42) / 3.3; notes_ = [(at + 0.42 + step * i, step if i < 3 else 1.3 * step, *n) for i, n in enumerate((("F", "D"), ("E", "C#"), ("F", "D"), ("D", "Bb")))]
    first = notes_[0][0]; loud = [(first - 0.06, 0.0), (first + 0.04, 0.7), (first + 2 * step, 0.8), (first + 3 * step, 1.0), (edge + 0.22, 0.0)]
    for name, bank, preset, font, octave, level, pan, lead, line in (("chant", 0, TROMBONE, MS, 3, -24.0, 0.3, 0.05, 2), ("chant", 0, HORN, FR, 3, -25.0, -0.3, 0.05, 2), ("chant", 0, AH, MS, 3, -26.0, -0.1, 0.10, 2), ("chant", CELLI, FAST, MS, 2, -25.0, 0.3, 0.05, 2),
                                                                     ("chant", 0, TUBA, MS, 2, -26.5, 0.4, 0.05, 3), ("chant", 0, OOH, FR, 4, -28.0, 0.2, 0.10, 2)):
        p = s.part(name, bank, preset, level, pan, loud, font, lead, 0.75, 1.2, high=3000)
        for t, long, *notes in notes_:
            n = notes[line - 2]; p.note(t, long + 0.03, midi(n + str(octave - (1 if n == "Bb" else 0))) + up, 88)
    a, b, c, d = at + 0.25, edge, edge + 0.42, edge + 0.75
    shimmer = [(a - 0.05, 0.0), (a + 0.25, 0.5), (edge - 0.3, 0.6), (edge, 0.75), (edge + 0.42, 0.60), (edge + 0.8, 0.82), (falls - 0.12, 1.0)]
    for bank, pan, steps in ((VIOLINS, -0.4, ("A5 D6", "Bb5 D6", "B5 Eb6", "C#6 E6")), (SECONDS, -0.15, ("D5 F5", "D5 G5", "Eb5 Ab5", "E5 Bb5"))):
        p = s.part("shimmer", bank, TREMOLO, -27.5, pan, shimmer, MS, 0.04, 0.6, 1.4)
        for t, until, notes in zip((a, b, c, d), (b, c, d, falls), steps):
            lay(p, t, until - t + 0.03, moved(notes, up), 78)


def edge(s, die):
    """On the edge: a heart that beats faster and faster, and everything climbs. Then a breath before it falls."""
    first, falls, up = STANDS[die], FALLS[die], UP[die]
    at, step, beats = first + 0.06, 0.24, []
    while at < falls - 0.16:
        beats.append(round(at, 3)); at += step; step *= 0.86
    ladder = split("A1 A1 Bb1 Bb1 B1 B1 C2 C#2 C#2 C#2")
    for name, bank, preset, more, level, pan in (("heart", CELLI, PLUCKED, 12, -24.5, 0.3), ("heart", BASSES, PLUCKED, 0, -25.0, 0.4), ("heart", 0, TIMPANI, 12, -26.0, -0.1), ("heart", VIOLAS, PLUCKED, 24, -28.0, 0.1)):
        p = s.part(name, bank, preset, level, pan, None, MS, 0.0, 0.5, human=0.002)
        for i, t in enumerate(beats):
            p.note(t, 0.2, midi(ladder[min(i, len(ladder) - 1)]) + more + up, 58 + 6 * i)
    a, b, c = first + 0.04, first + 0.42, first + 0.75; lengths = (b - a + 0.03, c - b + 0.03, falls - c)
    climb = [(a + 0.02, 0.0), (a + 0.30, 0.25), (c, 0.6), (falls - 0.11, 1.0)]
    for name, bank, preset, font, level, pan, steps in (("climb", 0, AH, MS, -25.0, -0.2, ("D3 A3 Bb3", "Eb3 Bb3 C4", "E3 Bb3 C#4")), ("climb", 0, AH, FR, -26.5, 0.2, ("D4 F4", "Eb4 Gb4", "E4 G4")), ("climb", VIOLAS, TREMOLO, MS, -27.0, 0.1, ("D4 A4", "Eb4 Bb4", "E4 C#5")),
                                                        ("climb", 0, HORN, MS, -27.5, -0.3, (None, "Eb3 Bb3", "E3 C#4"))):
        p = s.part(name, bank, preset, level, pan, climb, font, 0.08, 0.7, 1.3)
        for t, long, notes in zip((a, b, c), lengths, steps):
            if notes:
                lay(p, t, long, moved(notes, up), 84)
    s.sound(at_(cymbal(0.95, 1.6), falls - 0.10 - 0.95), -27.0, 0.0, 0.3)
    s.cut(falls - 0.10, 0.04)
    s.starts[s.scene] = (falls - 0.004, 0.012)


def slap(s, die, level=-21.0):
    """It falls, and lies."""
    at, up = FALLS[die], UP[die]
    blow(s, "slap", at, "D2 D3", "D3 A3 D4", 0.10, level, 108, up)
    s.sound(score.drums([(at, 49.0, 0.5, 0.8), (at, 73.4, 0.3, 0.6)], 0.006, 4, 9), -20.5, 0.0, 0.4, high=1800, long=0.2)


def waiting(s):
    """A six lies there. A high note hangs in the air, and below it something climbs, step by step: does another one come?"""
    a = ASK if SIZE < 3 else ASK + 0.50; until = CALL or 4.64
    loud = [(a - 0.05, 0.0), (a + 0.12, 0.30), (a + 0.42, 0.62), (a + 0.80, 1.0), (a + 0.92, 0.5), (a + 1.02, 0.0)]
    for name, bank, preset, font, level, pan, steps in (("ask", VIOLINS, TREMOLO, MS, -27.5, -0.35, ("A5", "A5", "A5")), ("ask", SECONDS, TREMOLO, MS, -28.0, -0.15, ("D5", "Eb5", "E5")), ("ask", VIOLAS, TREMOLO, MS, -27.5, 0.1, ("F4", "Gb4", "G4")),
                                                        ("ask", CELLI, SLOW, MS, -26.5, 0.3, ("A2 D3", "A2 Eb3", "A2 E3")), ("ask", 0, OOH, FR, -28.0, 0.2, ("D4 F4", "Eb4 Gb4", "E4 G4")), ("ask", BASSES, SLOW, MS, -26.5, 0.4, ("A1", "A1", "A1"))):
        p = s.part(name, bank, preset, level, pan, loud, font, 0.08, 0.7, 1.4)
        for i, notes in enumerate(steps):
            lay(p, a + 0.31 * i, 0.35 if i < 2 else 0.42, notes, 80)
    p = s.part("heart", 0, TIMPANI, -28.5, -0.1, None, MS, 0.0, 0.5, human=0.002)
    for i in range(6):
        t = a + 0.155 * i
        if t < until - 0.05:
            p.note(t, 0.1, "A1", 52 + 5 * i)
    if CALL:
        s.cut(CALL, 0.05); s.starts[s.scene] = (CALL + 0.02, 0.02)


def seventh(s):
    """A seventh eye: the devil in music, D and A flat."""
    for name, bank, preset, font, notes, level, pan in (("devil", 0, TROMBONE, MS, "D2 Ab2 D3", -20.0, 0.3), ("devil", 0, TUBA, MS, "D2", -21.0, 0.42), ("devil", 0, HORN, MS, "F3 Ab3 B3", -22.0, -0.3), ("devil", CELLI, TREMOLO, MS, "Ab2 D3", -23.0, 0.3), ("devil", 0, AH, MS, "D3 F3 Ab3", -22.5, -0.2),
                                                        ("devil", 0, AH, FR, "B3 D4 F4", -24.0, 0.2), ("devil", 0, ORGAN, MS, "D2 Ab2 D3 F3", -25.0, 0.0), ("devil", SECONDS, TREMOLO, MS, "F4 Ab4 B4", -25.0, -0.15)):
        lay(s.part(name, bank, preset, level, pan, [(ASK - 0.02, 1.0), (ASK + 0.25, 0.75), (ASK + 0.62, 0.0)], font, 0.03, 0.6, 1.2, human=0.003), ASK, 0.60, notes, 108)
    s.sound(score.drums([(ASK, 41.2, 1.0, 1.0), (ASK, 61.7, 0.5, 0.7)], 0.006, 5, 9), -18.5, 0.0, 0.45, high=1800, long=0.2)


def third(s):
    """The last one: everyone rushes down with it, and up again."""
    hit, first = STRIKES[2], FALLS[1] + 0.12
    loud = [(first, 0.0), (first + 0.15, 0.4), (hit - 0.03, 1.0), (hit + 0.1, 0.55), (LIES, 0.9)]
    for name, bank, preset, font, notes, level, pan in (("rush", VIOLAS, TREMOLO, MS, "D4 Ab4", -25.0, 0.1), ("rush", CELLI, TREMOLO, MS, "D3 Ab3", -24.5, 0.3), ("rush", 0, AH, MS, "D4 F4 Ab4", -25.0, -0.2), ("rush", BASSES, TREMOLO, MS, "D2", -24.0, 0.4)):
        lay(s.part(name, bank, preset, level, pan, loud, font, 0.08, 0.6, 1.3), first, LIES - first, notes, 88)
    down = split("D7 B6 Ab6 F6 D6 B5 Ab5 F5 D5 B4 Ab4 F4")
    for bank, more, pan in ((VIOLINS, 0, -0.35), (SECONDS, -12, -0.15)):
        p = s.part("run", bank, FAST, -25.5, pan, None, MS, 0.03, 0.4, 1.2, human=0.002)
        for i, n in enumerate(down):
            p.note(hit - 0.03 - 0.034 * (len(down) - i), 0.05, midi(n) + more, 90)
    blow(s, "strike", hit, "D2 Ab2 D3", "F3 Ab3 B3", 0.22, -19.5)
    blow(s, "slap", LIES, "D2 D3", "F3 Ab3 D4", 0.09, -20.5, 108)
    s.sound(score.drums([(hit, 46.2, 0.7, 1.0), (hit, 69.3, 0.4, 0.7), (LIES, 49.0, 0.4, 0.8)], 0.006, 6, 9), -18.5, 0.0, 0.4, high=1800, long=0.2)


def number(s):
    """The number is there, and the dice crack."""
    long = BURST - 0.04 - NUMBER; rising = [(NUMBER - 0.06, 0.9), (NUMBER + 0.04, 1.0), (NUMBER + 0.27, 0.55), (CRACK + 0.18 * long, 0.72), (BURST - 0.07, 1.0)]
    less = (-2.5, -1.0, 0.0, 1.0)[SIZE]
    players = [("number", 0, TROMBONE, MS, "A2 E3 A3", -22.0, 0.3, 0.03), ("number", 0, TUBA, MS, "A1", -22.5, 0.42, 0.03), ("number", 0, HORN, MS, "A3 C#4 E4", -23.0, -0.3, 0.03), ("number", BASSES, FAST, MS, "A1", -23.0, 0.4, 0.05), ("number", CELLI, FAST, MS, "A2 E3", -24.0, 0.3, 0.05),
               ("number", VIOLAS, TREMOLO, MS, "C#4 E4", -25.0, 0.1, 0.04), ("number", SECONDS, TREMOLO, MS, "G4 Bb4", -25.5, -0.15, 0.04)]
    if SIZE:
        players += [("number", 0, AH, MS, "A3 C#4 E4", -25.0, -0.2, 0.08)]
    if SIZE > 1:
        players += [("number", 0, TRUMPET, MS, "E4 A4", -25.0, -0.05, 0.03), ("number", 0, AH, FR, "G4 A4", -26.0, 0.2, 0.08)]
    if SIZE > 2:
        players += [("number", 0, ORGAN, MS, "A1 A2 E3 A3 C#4 G4", -24.0, 0.0, 0.03)]
    for name, bank, preset, font, notes, level, pan, lead in players:
        lay(s.part(name, bank, preset, level + less, pan, rising, font, lead, 0.5, 1.2, human=0.004), NUMBER, long, notes, 100)
    hits = [(NUMBER, 46.2, 0.8, 1.0), (NUMBER, 69.3, 0.5, 0.7)]
    if SIZE > 2:                                                         # three sevens, three blows
        for i, late in enumerate((0.16, 0.32)):
            blow(s, "seven", NUMBER + late, "A1 A2 E3", "A3 C#4 G4", 0.10, -20.5)
            hits += [(NUMBER + late, 46.2, 0.5, 0.85 + 0.15 * i)]
    s.sound(score.drums(hits, 0.006, 4, 9), -19.0 + less, 0.0, 0.4, high=1800, long=0.2)
    p = s.part("roll", 0, TIMPANI, -23.5 + less, -0.12, [(NUMBER - 0.02, 1.0), (NUMBER + 0.12, 0.35), (CRACK, 0.5), (BURST - 0.07, 1.0)], MS, 0.0, 0.5, human=0.002)
    p.note(NUMBER, 0.15, "A1", 110)
    rolls = int((BURST - 0.08 - NUMBER - 0.10) / 0.045)
    for i in range(rolls):
        p.note(NUMBER + 0.10 + 0.045 * i, 0.06, "A1", 54 + 45 * i / rolls)
    run = split("A3 Bb3 C#4 D4 E4 F4 G4 A4 Bb4 C#5 D5 E5 F5 G5 A5 Bb5"); step = (BURST - 0.06 - CRACK) / len(run)
    for bank, up, level, pan in ((VIOLINS, 0, -25.0, -0.35), (SECONDS, 0, -26.0, -0.15), (VIOLAS, 0, -27.0, 0.1)):
        p = s.part("run", bank, FAST, level + less, pan, [(CRACK, 0.5), (BURST - 0.07, 1.0)], MS, 0.03, 0.4, 1.2, human=0.002)
        for i, n in enumerate(run):
            p.note(CRACK + step * i, step * 1.7, midi(n) + up, 84 + 2 * i)
    s.sound(at_(cymbal(0.75, 1.5), BURST - 0.06 - 0.75), -24.0 + 2 * less, 0.0, 0.3)
    s.cut(BURST - 0.06, 0.03)
    s.starts[s.scene] = (BURST - 0.004, 0.012)


def bursts(s):
    """They burst: D major. The smaller the drop, the fewer play."""
    great = [(BURST - 0.1, 1.0), (BURST + 0.4, 0.85), (bar(1, 2.5), 0.70), (bar(2), 0.92), (bar(2, 1.4), 0.82), (bar(3) - 0.2, 0.9), (bar(3), 1.0), (bar(3) + 0.4, 0.75), (bar(3) + 0.8, 0.42), (bar(3) + 1.3, 0.14), (LENGTH - 0.1, 0.0)]
    harmony = [(bar(1), 3 * BEAT, "D"), (bar(2), 2 * BEAT, "Bb"), (bar(2, 2), BEAT, "C"), (bar(3), END + 1.3 - bar(3), "Home")]
    seats = {"bass": {"D": "D2", "Bb": "Bb1", "C": "C2", "Home": "D2"}, "tenor": {"D": "A2 D3", "Bb": "F2 Bb2", "C": "G2 C3", "Home": "A2 D3"}, "alto": {"D": "F#3 A3 D4", "Bb": "D3 F3 Bb3", "C": "E3 G3 C4", "Home": "F#3 A3 D4"},
             "high": {"D": "F#4 A4", "Bb": "F4 Bb4", "C": "G4 C5", "Home": "A4 D5"}, "top": {"D": "A4 D5", "Bb": "Bb4 D5", "C": "C5 E5", "Home": "D5 F#5"}}
    for name, bank, preset, font, voice, level, pan, lead in (("floor", BASSES, FAST, MS, "bass", -21.0, 0.4, 0.06), ("floor", CELLI, FAST, MS, "tenor", -22.0, 0.3, 0.06), ("warm", VIOLAS, FAST, MS, "alto", -23.5, 0.1, 0.06), ("warm", SECONDS, FAST, MS, "high", -24.0, -0.2, 0.06),
                                                              ("warm", 0, SLOW, FR, "top", -25.0, -0.35, 0.10), ("blaze", VIOLINS, TREMOLO, MS, "top", -25.5, -0.35, 0.05)):
        tie(s.part(name, bank, preset, level, pan, great, font, lead, 0.5, 1.2), harmony, seats[voice], 100)
    for preset, font, voice, level, pan, high in ((TROMBONE, MS, "tenor", -22.5, 0.35, 3200), (TUBA, MS, "bass", -23.0, 0.45, 2200), (HORN, FR, "alto", -24.0, -0.3, 3200), (TRUMPET, MS, "high", -26.0, 0.05, 5200), (ORGAN, MS, "bass", -23.5, 0.0, 2600))[:(1, 3, 4, 5)[SIZE]]:
        tie(s.part("brass", 0, preset, level, pan, great, font, 0.04, 0.5, 1.0, high=high), harmony, seats[voice], 100)
    for preset, font, pan, less in ((AH, MS, -0.2, 0.0), (AH, FR, 0.2, 1.5))[:SIZE]:
        tie(s.part("choir", 0, preset, -22.5 - less, pan, great, font, 0.10, 0.75, 1.5, low=150), harmony, {c: seats["alto"][c] + " " + seats["high"][c] for c in seats["alto"]}, 92)
    # The song of the drop: up, step by step, until it is home.
    song = [(1, 0, 1, "D5"), (1, 1, .5, "E5"), (1, 1.5, .5, "F#5"), (1, 2, 1, "A5"), (2, 0, 1, "Bb5"), (2, 1, .5, "F5"), (2, 1.5, .5, "Bb5"), (2, 2, 1, "C6"), (3, 0, (END + 1.3 - bar(3)) / BEAT, "D6")]
    sing = [(BURST - 0.1, 0.95), (BURST + 0.5, 0.85), (bar(2), 1.0), (bar(3) - 0.3, 0.95), (bar(3), 1.0), (bar(3) + 0.4, 0.72), (bar(3) + 0.8, 0.40), (bar(3) + 1.3, 0.14), (LENGTH - 0.1, 0.0)]
    for name, bank, preset, font, up, level, pan, lead, high in (("horns", 0, HORN, MS, -12, -20.0, -0.28, 0.05, 4200), ("horns", 0, HORN, FR, -12, -22.0, 0.0, 0.05, 4200), ("trumpets", 0, TRUMPET, MS, -12, -23.0, 0.12, 0.04, 6500),
                                                                ("violins", VIOLINS, FAST, MS, 0, -21.5, -0.35, 0.07, None), ("violins", 0, FAST, FR, 0, -24.0, -0.2, 0.08, None), ("celli", CELLI, FAST, MS, -24, -24.0, 0.3, 0.07, None)):
        if name == "trumpets" and SIZE < 2:
            continue
        p = s.part(name, bank, preset, level, pan, sing, font, lead, 0.55, 1.2, high=high)
        for b, beat, long, n in song:
            p.note(bar(b, beat), long * BEAT + 0.05, midi(n) + up, 104 if long >= 1 else 96)
    harp = s.part("harp", 0, HARP, -27.0, 0.35, None, MS, 0.0, 0.65, human=0.004)
    for i, n in enumerate(split("D2 A2 D3 F#3 A3 D4 F#4 A4 D5 F#5 A5 D6")):
        harp.note(BURST + 0.014 * i, 1.6, n, 92)
    small = s.part("celesta", 0, CELESTA, -30.0, -0.35, None, MS, 0.0, 0.75, human=0.004)
    for i, n in enumerate(split("D6 A5 F#5 D6 A6 F#6 D6 A5 F#6 D6 A5 F#5")):
        small.note(BURST + 0.20 + 0.085 * i, 0.8, n, 84 - 2 * i)
    for i, n in enumerate(split("D7 A6 F#6 D6 A6 D7")):
        small.note(bar(3) + 0.11 * i, 0.9, n, 78 - 4 * i)
    if SIZE > 2:                                                         # an octave higher, above everyone
        p = s.part("violins", VIOLINS, FAST, -25.0, -0.35, sing, MS, 0.07, 0.6, 1.4)
        for b, beat, long, n in song:
            p.note(bar(b, beat), long * BEAT + 0.05, midi(n) + 12, 100)
    p = s.part("bells", 0, 14, -28.0, 0.25, None, MS, 0.0, 0.7, human=0.002)
    for at, notes, force in ((BURST, "D4 A4", 96), (bar(2), "Bb4", 74), (bar(3), "D4 D5", 84)):
        lay(p, at, 2.0, notes, force)
    crash = s.part("crash", 128, 48, (-28.0, -25.0, -23.0, -22.0)[SIZE], 0.0, None, MS, 0.0, 0.5, human=0.0)
    crash.note(BURST, 2.0, 57, (88, 104, 118, 122)[SIZE])
    if SIZE > 1:
        crash.note(bar(3), 2.0, 49, 92)
    hits = [(BURST, 46.2, 0.9, 1.0), (BURST, 73.4, 0.5, 0.8)]
    for b, beat, much in ((1, 1.5, 0.45), (1, 2, 0.5), (1, 2.5, 0.55), (2, 0, 0.9), (2, 1, 0.5), (2, 1.5, 0.5), (2, 2, 0.75), (2, 2.5, 0.6), (2, 2.75, 0.65), (3, 0, 1.0)):
        hits.append((bar(b, beat), 55.0 if much < 0.7 else 46.2, 0.5, much))
    s.sound(score.drums(hits, 0.006, 3, 9), -18.5, 0.0, 0.4, high=1900, long=0.2)
    p = s.part("timpani", 0, TIMPANI, -22.0, -0.12, None, MS, 0.0, 0.5, human=0.002)
    for at, n, force in ((BURST, "D2", 116), (bar(2), "Bb1", 92), (bar(2, 2), "C2", 92), (bar(2, 2.5), "C2", 84), (bar(3), "D2", 104)):
        p.note(at, 0.5, n, force)


def write():
    s = Score()
    for die in range(min(2, DICE)):
        approach(s, die); strike(s, die); chant(s, die); edge(s, die); slap(s, die)
        if die == 0 and SIZE:
            if SIZE == 3:
                seventh(s)
            waiting(s)
    if DICE > 2:
        third(s)
    number(s); bursts(s)
    return s


def hand():
    """How loud the music is meant to be from moment to moment (second, LUFS, measured from, to). Where the noises tell the story it
    stays below them."""
    out = [(0.3, -38, 0, .25), (0.62, -30, 0, .2)]
    for die in range(min(2, DICE)):
        at, first, falls = STRIKES[die], STANDS[die], FALLS[die]
        if die:
            out += [(at - 0.42, -33, 0, .15), (at - 0.16, -26, 0, .12)]
        out += [(at + .01, -17, 0, .3), (at + .42, -25, 0, .18), (at + .62, -23, 0, .18), (at + .85, -22.5, 0, .2), (first - .05, -21.5, 0, .2), (first + .22, -25, 0, .2), (first + .55, -22.5, 0, .2), (first + .82, -20, 0, .15), (falls - .22, -17.5, 0, .1), (falls + .01, -18, 0, .12)]
        if die == 0 and SIZE:
            if SIZE == 3:
                out += [(falls + .25, -27, 0, .15), (ASK, -16.5, 0, .2), (ASK + .40, -24, 0, .15), (ASK + .62, -25, 0, .15), (ASK + .78, -23, 0, .1)]
            else:
                out += [(falls + .25, -27, 0, .15), (ASK + .05, -29, 0, .2), (ASK + .35, -26, 0, .15)]
                if SIZE == 1:
                    out += [(ASK + .62, -23, 0, .15), (ASK + .80, -22, 0, .1), (ASK + .95, -30, 0, .1)]
    if DICE > 2:
        out += [(FALLS[1] + .2, -25, 0, .15), (STRIKES[2] - .15, -20, 0, .12), (STRIKES[2] + .01, -16, 0, .2), (LIES - .12, -20, 0, .1)]
    less, late = (-4.0, -2.0, 0.0, 1.0)[SIZE], BURST - CRACK
    out += [(NUMBER + .02, -15 + less * .7, 0, .2), (max(NUMBER + .24, CRACK - .07), -18.5 + less * .7, 0, .15), (CRACK + .30 * late, -17.5 + less * .7, 0, .12), (BURST - .18, -15.5 + less * .7, 0, .1)]
    out += [(BURST + .02, -12.5 + less, .02, .4), (BURST + .5, -15 + less, 0, .4), (BURST + 1.0, -16.5 + less, 0, .3), (bar(2) + .02, -15 + less, 0, .4), (bar(2, 1.4), -16 + less, 0, .4), (bar(3) - .2, -16 + less, 0, .18), (bar(3) + .02, -14.5 + less, 0, .3),
            (bar(3) + .4, -18 + less, 0, .3), (bar(3) + .8, -24, 0, .3), (bar(3) + 1.3, -31, 0, .3), (bar(3) + 1.6, -40, 0, .2)]
    return out


if __name__ == "__main__":
    x = write().play()
    x = shelf(bell(x, 380, -1.5, 0.8), 4500, 1.0)
    x, moved = score.ride(x, hand(), 12.0)
    print("the hand on the fader:", " ".join(f"{t:g}:{g:+.0f}" for t, g in moved))
    np.savez(os.path.join(HERE, "music_" + COURSE + ".npz"), music=x.astype(np.float32))
    print(COURSE, "music: peak %.1f dB, loudest %.1f" % (20 * np.log10(np.abs(x).max()), loudest(x, 0.4)))
    if "wav" in sys.argv:
        import soundfile
        soundfile.write(os.path.join(HERE, "music_" + COURSE + ".wav"), np.clip(x, -1, 1), SR, subtype="PCM_16")
