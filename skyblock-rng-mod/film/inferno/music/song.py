"""The music of the film, written for it: D minor as long as the dice roll, with a hint of the Dies irae, the chant of the
last judgement from the 13th century, and D major when they burst. Before every blow there is a breath of silence. Nothing
is louder than what is seen. song.py writes music.npz; mix.py adds the noises."""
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

TRUMPET = 56
BEAT = (LEAVE - BURST) / 6               # after the burst: two bars of three, and the third begins where the film goes back into the game
bar = lambda n, beat=0.0: BURST + (n - 1) * 3 * BEAT + beat * BEAT


def blow(s, name, at, low, high, long, level, force=112):
    """Everyone at once: the low brass, the strings and the drums."""
    for bank, preset, font, notes, less, pan in ((0, TROMBONE, MS, low, 0.0, 0.3), (0, TUBA, MS, low.split()[0], 0.5, 0.42), (0, HORN, MS, high, 1.5, -0.3), (CELLI, FAST, MS, low, 2.0, 0.3), (BASSES, FAST, MS, low.split()[0], 1.0, 0.4),
                                                  (VIOLAS, FAST, MS, high, 3.0, 0.1)):
        lay(s.part(name, bank, preset, level - less, pan, [(at - 0.05, 1.0), (at + 0.10, 0.9), (at + long, 0.35), (at + long + 0.1, 0.0)], font, 0.03, 0.5, 1.0, human=0.003), at, long, notes, force)


def write():
    s = Score()
    # ----- Over the lava: hardly anything, and it comes closer -----
    near = [(0.0, 0), (0.35, 0.30), (0.70, 0.62), (0.84, 1.0), (0.95, 0.7), (1.12, 0.0)]
    for name, bank, preset, font, notes, level, pan in (("deep", BASSES, SLOW, MS, "D2", -26.0, 0.4), ("deep", CELLI, SLOW, MS, "D2 A2", -27.0, 0.3), ("deep", 0, OOH, MS, "D3 A3", -29.0, -0.2), ("deep", VIOLAS, TREMOLO, MS, "D3 Eb3", -31.0, 0.1)):
        lay(s.part(name, bank, preset, level, pan, near, font, 0.1, 0.7, 1.3), 0.02, 1.05, notes, 78)

    # ----- They strike -----
    blow(s, "strike", STRIKE, "D2 A2 D3", "F3 A3 D4", 0.17, -20.0)
    blow(s, "second", STRIKE_SECOND, "Eb2 Bb2 Eb3", "Gb3 Bb3 Eb4", 0.42, -19.5)
    s.sound(score.drums([(STRIKE, 49.0, 0.6, 0.9), (STRIKE, 73.4, 0.4, 0.6), (STRIKE_SECOND, 46.2, 0.8, 1.0), (STRIKE_SECOND, 65.4, 0.5, 0.7)], 0.006, 3, 9), -18.5, 0.0, 0.45, high=1800, long=0.2)
    p = s.part("timpani", 0, TIMPANI, -22.0, -0.12, None, MS, 0.0, 0.5, human=0.002)
    p.note(STRIKE, 0.2, "D2", 104); p.note(STRIKE_SECOND, 0.8, "Eb2", 112)
    s.part("crash", 128, 48, -27.0, 0.1, [(0.8, 1.0), (1.5, 0.6), (2.2, 0.0)], MS, 0.0, 0.5, human=0.0).note(STRIKE_SECOND, 1.4, 57, 100)

    # ----- They roll, and time stands nearly still: four notes of the Dies irae -----
    chant = [(1.34, 0.24, "F", "D"), (1.58, 0.24, "E", "C#"), (1.82, 0.24, "F", "D"), (2.06, 0.34, "D", "Bb")]
    for name, bank, preset, font, octave, level, pan, lead, line in (("chant", 0, TROMBONE, MS, 3, -24.0, 0.3, 0.05, 2), ("chant", 0, HORN, FR, 3, -25.0, -0.3, 0.05, 2), ("chant", 0, AH, MS, 3, -26.0, -0.1, 0.10, 2), ("chant", CELLI, FAST, MS, 2, -25.0, 0.3, 0.05, 2),
                                                                     ("chant", 0, TUBA, MS, 2, -26.5, 0.4, 0.05, 3), ("chant", 0, OOH, FR, 4, -28.0, 0.2, 0.10, 2)):
        p = s.part(name, bank, preset, level, pan, [(1.28, 0.0), (1.38, 0.7), (1.8, 0.8), (2.1, 1.0), (2.45, 0.0)], font, lead, 0.75, 1.2, high=3000)
        for at, long, *notes in chant:
            n = notes[line - 2]; p.note(at, long + 0.03, n + str(octave - (1 if n == "Bb" else 0)), 88)
    shimmer = [(1.05, 0.0), (1.35, 0.5), (1.9, 0.6), (2.24, 0.75), (2.7, 0.60), (3.1, 0.82), (3.40, 1.0)]
    for bank, pan, steps in ((VIOLINS, -0.4, ((1.10, 1.14, "A5 D6"), (2.24, 0.45, "Bb5 D6"), (2.69, 0.35, "B5 Eb6"), (3.04, 0.45, "C#6 E6"))), (SECONDS, -0.15, ((1.10, 1.14, "D5 F5"), (2.24, 0.45, "D5 G5"), (2.69, 0.35, "Eb5 Ab5"), (3.04, 0.45, "E5 Bb5")))):
        p = s.part("shimmer", bank, TREMOLO, -27.5, pan, shimmer, MS, 0.04, 0.6, 1.4)
        for at, long, notes in steps:
            lay(p, at, long, notes, 78)

    # ----- On the edge: a heart that beats faster and faster, and everything climbs -----
    at, step, beats = EDGE + 0.06, 0.25, []
    while at < SLAP - 0.16:
        beats.append(round(at, 3)); at += step; step *= 0.865
    ladder = split("A1 A1 Bb1 Bb1 B1 B1 C2 C#2 C#2 C#2")
    for name, bank, preset, up, level, pan in (("heart", CELLI, PLUCKED, 12, -24.5, 0.3), ("heart", BASSES, PLUCKED, 0, -25.0, 0.4), ("heart", 0, TIMPANI, 12, -26.0, -0.1), ("heart", VIOLAS, PLUCKED, 24, -28.0, 0.1)):
        p = s.part(name, bank, preset, level, pan, None, MS, 0.0, 0.5, human=0.002)
        for i, t in enumerate(beats):
            p.note(t, 0.2, midi(ladder[min(i, len(ladder) - 1)]) + up, 58 + 6 * i)
    climb = [(2.30, 0.0), (2.6, 0.25), (3.0, 0.6), (3.41, 1.0)]
    for name, bank, preset, font, level, pan, steps in (("climb", 0, AH, MS, -25.0, -0.2, ((2.28, 0.42, "D3 A3 Bb3"), (2.69, 0.36, "Eb3 Bb3 C4"), (3.04, 0.46, "E3 Bb3 C#4"))), ("climb", 0, AH, FR, -26.5, 0.2, ((2.28, 0.42, "D4 F4"), (2.69, 0.36, "Eb4 Gb4"), (3.04, 0.46, "E4 G4"))),
                                                        ("climb", VIOLAS, TREMOLO, MS, -27.0, 0.1, ((2.28, 0.42, "D4 A4"), (2.69, 0.36, "Eb4 Bb4"), (3.04, 0.46, "E4 C#5"))), ("climb", 0, HORN, MS, -27.5, -0.3, ((2.69, 0.36, "Eb3 Bb3"), (3.04, 0.46, "E3 C#4")))):
        p = s.part(name, bank, preset, level, pan, climb, font, 0.08, 0.7, 1.3)
        for t, long, notes in steps:
            lay(p, t, long, notes, 84)
    s.sound(at_(cymbal(1.0, 1.6), SLAP - 0.10 - 1.0), -27.0, 0.0, 0.3)
    s.cut(SLAP - 0.10, 0.04)                                             # the breath before it falls
    s.starts[s.scene] = (SLAP - 0.004, 0.012)

    # ----- It falls, the number is there, and the dice crack -----
    blow(s, "slap", SLAP, "D2 D3", "D3 A3 D4", 0.10, -21.0, 108)
    s.sound(score.drums([(SLAP, 49.0, 0.5, 0.8), (SLAP, 73.4, 0.3, 0.6), (NUMBER, 46.2, 0.8, 1.0), (NUMBER, 69.3, 0.5, 0.7)], 0.006, 4, 9), -19.0, 0.0, 0.4, high=1800, long=0.2)
    rising = [(3.62, 0.9), (3.72, 1.0), (3.95, 0.55), (4.2, 0.72), (4.43, 1.0)]
    for name, bank, preset, font, notes, level, pan, lead in (("number", 0, TROMBONE, MS, "A2 E3 A3", -22.0, 0.3, 0.03), ("number", 0, TUBA, MS, "A1", -22.5, 0.42, 0.03), ("number", 0, HORN, MS, "A3 C#4 E4", -23.0, -0.3, 0.03), ("number", 0, TRUMPET, MS, "E4 A4", -25.0, -0.05, 0.03),
                                                              ("number", BASSES, FAST, MS, "A1", -23.0, 0.4, 0.05), ("number", CELLI, FAST, MS, "A2 E3", -24.0, 0.3, 0.05), ("number", VIOLAS, TREMOLO, MS, "C#4 E4", -25.0, 0.1, 0.04), ("number", SECONDS, TREMOLO, MS, "G4 Bb4", -25.5, -0.15, 0.04),
                                                              ("number", 0, AH, MS, "A3 C#4 E4", -25.0, -0.2, 0.08), ("number", 0, AH, FR, "G4 A4", -26.0, 0.2, 0.08)):
        lay(s.part(name, bank, preset, level, pan, rising, font, lead, 0.5, 1.2, human=0.004), NUMBER, 0.78, notes, 100)
    p = s.part("roll", 0, TIMPANI, -23.5, -0.12, [(3.66, 1.0), (3.8, 0.35), (4.1, 0.55), (4.43, 1.0)], MS, 0.0, 0.5, human=0.002)
    p.note(NUMBER, 0.15, "A1", 110)
    for i in range(15):
        p.note(NUMBER + 0.10 + 0.045 * i, 0.06, "A1", 54 + 3 * i)
    run = split("A3 Bb3 C#4 D4 E4 F4 G4 A4 Bb4 C#5 D5 E5 F5 G5 A5 Bb5")
    for bank, up, level, pan in ((VIOLINS, 12, -25.0, -0.35), (SECONDS, 0, -26.0, -0.15), (VIOLAS, 0, -27.0, 0.1)):
        p = s.part("run", bank, FAST, level, pan, [(4.0, 0.5), (4.43, 1.0)], MS, 0.03, 0.4, 1.2, human=0.002)
        for i, n in enumerate(run):
            p.note(CRACK + 0.0262 * i, 0.045, midi(n) + up - (12 if bank == VIOLINS else 0), 84 + 2 * i)
    s.sound(at_(cymbal(0.75, 1.5), BURST - 0.06 - 0.75), -24.0, 0.0, 0.3)
    s.cut(BURST - 0.06, 0.03)
    s.starts[s.scene] = (BURST - 0.004, 0.012)

    # ----- They burst: D major -----
    great = [(4.4, 1.0), (4.9, 0.85), (5.6, 0.70), (5.8, 0.92), (6.4, 0.82), (6.9, 0.9), (7.1, 1.0), (7.5, 0.75), (7.9, 0.42), (8.4, 0.14), (8.9, 0.0)]
    harmony = [(bar(1), 3 * BEAT, "D"), (bar(2), 2 * BEAT, "Bb"), (bar(2, 2), BEAT, "C"), (bar(3), 1.9, "Home")]
    seats = {"bass": {"D": "D2", "Bb": "Bb1", "C": "C2", "Home": "D2"}, "tenor": {"D": "A2 D3", "Bb": "F2 Bb2", "C": "G2 C3", "Home": "A2 D3"}, "alto": {"D": "F#3 A3 D4", "Bb": "D3 F3 Bb3", "C": "E3 G3 C4", "Home": "F#3 A3 D4"},
             "high": {"D": "F#4 A4", "Bb": "F4 Bb4", "C": "G4 C5", "Home": "A4 D5"}, "top": {"D": "A4 D5", "Bb": "Bb4 D5", "C": "C5 E5", "Home": "D5 F#5"}}
    for name, bank, preset, font, voice, level, pan, lead in (("floor", BASSES, FAST, MS, "bass", -21.0, 0.4, 0.06), ("floor", CELLI, FAST, MS, "tenor", -22.0, 0.3, 0.06), ("warm", VIOLAS, FAST, MS, "alto", -23.5, 0.1, 0.06), ("warm", SECONDS, FAST, MS, "high", -24.0, -0.2, 0.06),
                                                              ("warm", 0, SLOW, FR, "top", -25.0, -0.35, 0.10), ("blaze", VIOLINS, TREMOLO, MS, "top", -25.5, -0.35, 0.05)):
        tie(s.part(name, bank, preset, level, pan, great, font, lead, 0.5, 1.2), harmony, seats[voice], 100)
    for preset, font, voice, level, pan, high in ((TROMBONE, MS, "tenor", -22.5, 0.35, 3200), (TUBA, MS, "bass", -23.0, 0.45, 2200), (HORN, FR, "alto", -24.0, -0.3, 3200), (TRUMPET, MS, "high", -26.0, 0.05, 5200)):
        tie(s.part("brass", 0, preset, level, pan, great, font, 0.04, 0.5, 1.0, high=high), harmony, seats[voice], 100)
    for preset, font, pan, less in ((AH, MS, -0.2, 0.0), (AH, FR, 0.2, 1.5)):
        tie(s.part("choir", 0, preset, -22.5 - less, pan, great, font, 0.10, 0.75, 1.5, low=150), harmony, {c: seats["alto"][c] + " " + seats["high"][c] for c in seats["alto"]}, 92)
    # The song of the drop: up, step by step, until it is home.
    song = [(1, 0, 1, "D5"), (1, 1, .5, "E5"), (1, 1.5, .5, "F#5"), (1, 2, 1, "A5"), (2, 0, 1, "Bb5"), (2, 1, .5, "F5"), (2, 1.5, .5, "Bb5"), (2, 2, 1, "C6"), (3, 0, 3.6, "D6")]
    sing = [(4.4, 0.95), (5.0, 0.85), (5.8, 1.0), (6.8, 0.95), (7.1, 1.0), (7.5, 0.72), (7.9, 0.40), (8.4, 0.14), (8.9, 0.0)]
    for name, bank, preset, font, up, level, pan, lead, high in (("horns", 0, HORN, MS, -12, -20.0, -0.28, 0.05, 4200), ("horns", 0, HORN, FR, -12, -22.0, 0.0, 0.05, 4200), ("trumpets", 0, TRUMPET, MS, -12, -23.0, 0.12, 0.04, 6500),
                                                                ("violins", VIOLINS, FAST, MS, 0, -21.5, -0.35, 0.07, None), ("violins", 0, FAST, FR, 0, -24.0, -0.2, 0.08, None), ("celli", CELLI, FAST, MS, -24, -24.0, 0.3, 0.07, None)):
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
    p = s.part("bells", 0, 14, -28.0, 0.25, None, MS, 0.0, 0.7, human=0.002)
    for at, notes, force in ((BURST, "D4 A4", 96), (bar(2), "Bb4", 74), (bar(3), "D4 D5", 84)):
        lay(p, at, 2.0, notes, force)
    crash = s.part("crash", 128, 48, -23.0, 0.0, None, MS, 0.0, 0.5, human=0.0)
    crash.note(BURST, 2.0, 57, 118); crash.note(bar(3), 2.0, 49, 92)
    hits = [(BURST, 46.2, 0.9, 1.0), (BURST, 73.4, 0.5, 0.8)]
    for b, beat, much in ((1, 1.5, 0.45), (1, 2, 0.5), (1, 2.5, 0.55), (2, 0, 0.9), (2, 1, 0.5), (2, 1.5, 0.5), (2, 2, 0.75), (2, 2.5, 0.6), (2, 2.75, 0.65), (3, 0, 1.0)):
        hits.append((bar(b, beat), 55.0 if much < 0.7 else 46.2, 0.5, much))
    s.sound(score.drums(hits, 0.006, 3, 9), -18.5, 0.0, 0.4, high=1900, long=0.2)
    p = s.part("timpani", 0, TIMPANI, -22.0, -0.12, None, MS, 0.0, 0.5, human=0.002)
    for at, n, force in ((BURST, "D2", 116), (bar(2), "Bb1", 92), (bar(2, 2), "C2", 92), (bar(2, 2.5), "C2", 84), (bar(3), "D2", 104)):
        p.note(at, 0.5, n, force)
    return s


# How loud the music is meant to be from moment to moment (second, LUFS, measured from, to). Where the noises tell the story it stays below them.
HAND = [(0.3, -38, 0, .25), (0.62, -30, 0, .2), (0.86, -18, 0, .15), (1.03, -17, 0, .3), (1.35, -25, 0, .2), (1.6, -23, 0, .2), (1.85, -22.5, 0, .2), (2.1, -21.5, 0, .25), (2.45, -25, 0, .2), (2.8, -22.5, 0, .2), (3.1, -20, 0, .2), (3.3, -17.5, 0, .1),
        (3.53, -18, 0, .12), (3.70, -15, 0, .2), (3.95, -18.5, 0, .15), (4.15, -17.5, 0, .15), (4.32, -15.5, 0, .1), (4.52, -12.5, .02, .4), (5.0, -15, 0, .4), (5.5, -16.5, 0, .3), (5.82, -15, 0, .4), (6.4, -16, 0, .4), (6.9, -16, 0, .2), (7.12, -14.5, 0, .3),
        (7.5, -18, 0, .3), (7.9, -24, 0, .3), (8.4, -31, 0, .3), (8.7, -40, 0, .3)]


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
