"""One piece at a time: compose.py A | B | C | W writes raw_A.npy … ; finish.py joins them. W: the beats of the wings, by themselves.
Calm on purpose: no groove, no snare; the drums only underline, the strings carry."""
import os, sys, time
from score import *
WHICH = sys.argv[1]
import voices
import film                       # where the bird is, so that its fire can be heard there

VC, VA, V2, V1, CB = (40, 48, MS), (30, 48, MS), (25, 48, MS), (20, 48, MS), (50, 48, MS)
ACC = [1, .70, .78, .72, .88, .70, .78, .74]
LOW3 = {"D": 50, "Bb": 46, "F": 53, "C": 48, "G": 43, "A": 45}
OFF = {"A": (0, 7), "B": (7, 15), "C": (15, 40), "W": (50, 51)}
FROM, TO = OFF[WHICH]


class Desk:
    """Adds up the groups in busses: dry, and what they send into the hall."""

    def __init__(self):
        self.bus, self.wet, self.log = {}, np.zeros((N, 2)), []

    def add(self, name, x, level, pan=0.0, wide=1.0, send=0.30, low=None, high=None, lift=None, delay=True, window=0.4, bus="strings"):
        """level: how loud its loudest moment is, in dB (mean over the window)."""
        n = int(window * SR)
        if low or high:
            x = band(x, low, high, 1)
        if lift:
            x = shelf(x, *lift)
        e = np.sqrt(np.maximum(0, signal.oaconvolve((x ** 2).mean(1), np.ones(n) / n)[:N]).max())
        if e < 1e-7:
            return
        x = seat(x * (db(level) / e), pan, wide, delay)
        self.bus.setdefault(bus, np.zeros((N, 2)))
        self.bus[bus] += x
        self.wet += band(x, 170, None, 1) * send
        self.log.append((name, level, 20 * np.log10(np.abs(x).max())))


HALL = hall(2.3, 0.35, 3)
desk = Desk()
jobs = []
within = lambda seq, a=FROM, b=TO: [e for e in seq if a - 1e-6 <= e[0] < b - 1e-6]


def want(piece, part, lead, **kw):
    if piece == WHICH:
        jobs.append((part, lead, kw))


def lay(part, chords, force=88, over=0.05, only=None):
    for at, long, names in chords:
        ns = split(names)
        for p in ns if only is None else [ns[i] for i in only if -len(ns) <= i < len(ns)]:
            part.note(at, long + over, p, force)
    return part


# ================= The theme =================
# In the flight: two horns, soft, with the violas and a harp. No brass, nobody hurries.
SW_A = [(3.85, 0.55), (4.3, 0.85), (5.2, 0.95), (6.2, 1.0), (6.9, 0.8), (7.6, 0.35), (8.3, 0.0)]
for name, bank, preset, font, shift, level, pan, seed, lead in (("horns", 0, 60, MS, 0, -20.0, -0.28, 1, 0.06), ("horns 2", 0, 60, FR, 0, -22.0, 0.05, 2, 0.05),
                                                               ("violas", 30, 48, MS, 0, -22.0, 0.15, 3, 0.09), ("celli", 40, 48, MS, -12, -23.0, 0.32, 4, 0.09)):
    p = loud(Part(bank, preset, font, name, 0.012, seed, (-1) ** seed * 4, {"horns 2": 2}.get(name, 0)), SW_A)
    for at, long, n in THEME_MINOR:
        p.note(at, long + (0.10 if at < 6.4 else 0.75), midi(n) + shift, 74 if long > 0.3 else 66)
    want("A", p, lead, level=level, pan=pan, send=0.55, wide=1.2, high=3600 if "horn" in name else None, bus="brass" if "horn" in name else "strings")

# After the birth: the same in major, violins and horns together, wide and warm.
SW_C = [(18.3, 0.62), (19.2, 0.80), (20.3, 0.80), (20.6, 0.88), (21.4, 0.80), (22.4, 0.84), (22.6, 0.92), (24.4, 0.95), (26.4, 1.0), (27.0, 0.90), (27.8, 0.58), (28.6, 0.28), (29.7, 0.0)]
for name, bank, preset, font, shift, level, pan, seed, lead, start in (("horns", 0, 60, MS, 0, -18.5, -0.28, 5, 0.06, 0), ("horns 2", 0, 60, FR, 0, -20.5, 0.0, 6, 0.05, 0),
                                                                      ("violins", 20, 48, MS, 12, -18.0, -0.35, 11, 0.08, 0), ("violins 2", 25, 48, MS, 12, -20.0, -0.15, 12, 0.06, 0),
                                                                      ("violins high", 0, 48, FR, 12, -20.0, -0.25, 13, 0.09, 0), ("celli", 40, 48, MS, 0, -21.5, 0.30, 7, 0.08, 0),
                                                                      ("trumpets far", 0, 56, FR, 0, -27.0, 0.12, 8, 0.02, 24.4)):
    p = loud(Part(bank, preset, font, name, 0.010, seed, (-1) ** seed * 4, {"horns 2": 2, "violins 2": 1}.get(name, 0)), SW_C)
    for at, long, n in THEME_MAJOR:
        if at >= start:
            p.note(at, long + 0.08 if at < 26.4 else 3.1, midi(n) + shift, 92 if long > 0.3 else 82)
    want("C", p, lead, level=level, pan=pan, send=0.52, wide=1.25, high=4200 if "horn" in name or "trump" in name else None, bus="strings" if "viol" in name or "cell" in name else "brass")
p = loud(Part(0, 60, MS, "horn call", 0.010, 14), [(17.2, 0.25), (18.0, 0.7), (18.4, 0.8), (18.9, 0.0)])
for at, long, n in ((17.5, 0.5, "G3"), (18.0, 0.25, "C4"), (18.25, 0.30, "E4")):
    p.note(at, long + 0.05, n, 80)
want("C", p, 0.06, level=-22.5, pan=-0.25, send=0.6, high=3200, bus="brass")
# Deep in the dark the theme once more, slow and far away.
p = loud(Part(0, 60, MS, "horns far", 0.012, 16), [(9.3, 0.25), (9.9, 0.7), (10.9, 0.8), (11.5, 0.0)])
for at, long, n in ((9.5, 0.75, "A2"), (10.25, 0.25, "D3"), (10.5, 0.7, "F3")):
    p.note(at, long + 0.08, n, 66)
want("B", p, 0.05, level=-25.5, pan=-0.2, send=0.8, high=1700, bus="brass")

# ================= Choir =================
for bank, preset, font, pan, less in ((0, 53, MS, -0.18, 0.0), (0, 52, FR, 0.20, -4.0)):        # without a word, only breath
    p = loud(Part(bank, preset, font, "choir", 0.02, 72 + (font == FR), 0, 2 * (font == FR)), [(3.8, 0.0), (4.6, 0.45), (5.4, 0.75), (6.3, 1.0), (6.8, 0.8), (7.6, 0.25), (8.2, 0.0)])
    for at, long, names in within(CHOIR, 4, 7):
        lay(p, [(at, long + (0.7 if at > 6.4 else 0.12), names)], 62, 0.0)
    want("A", p, 0.12, level=-25.5 + less, pan=pan, send=0.65, wide=1.5, bus="choir")
for bank, preset, font, pan, less in ((0, 52, MS, -0.18, 0.0), (0, 53, MS, 0.20, 0.0)):
    p = loud(Part(bank, preset, font, "choir", 0.02, 30 + preset, 0, 0), [(8.4, 0.0), (9.5, 0.34), (10.4, 0.36), (11.4, 0.48), (12.3, 0.66), (12.95, 0.95), (13.9, 0.95), (14.0, 0.0)])
    lay(p, [(8.9, 1.15, "D3 A3 D4 F4"), (10.0, 1.05, "D3 A3 D4 E4 A4"), (11.0, 1.05, "D3 F3 Bb3 D4 F4"), (12.0, 2.0, "C#3 G3 A3 C#4 E4")], 70)
    want("B", p, 0.12, level=-22.0 + less, pan=pan, send=0.7, wide=1.5, bus="choir")
for bank, preset, font, pan, less in ((0, 52, MS, -0.18, 0.0), (0, 52, FR, 0.20, -2.0), (0, 53, MS, 0.0, -1.0)):
    p = loud(Part(bank, preset, font, "choir", 0.02, 40 + preset + (font == FR), 0, 2 * (font == FR)), [(14.8, 0.70), (15.5, 0.62), (16.4, 0.30), (17.3, 0.34), (18.3, 0.62), (18.7, 0.82), (20.0, 0.72), (22.0, 0.76), (24.5, 0.86), (26.3, 0.95), (26.8, 1.0), (27.6, 0.72), (28.6, 0.36), (29.8, 0.0)])
    lay(p, [(15.0, 1.55, "Bb2 F3 Bb3 D4 F4"), (16.5, 1.05, "C3 G3 C4 D4 G4"), (17.5, 1.05, "C3 G3 C4 E4 G4")] + [(a, l + 0.08 if a < 26.4 else 3.2, n) for a, l, n in within(CHOIR, 18, 30)], 84)
    want("C", p, 0.12, level=-20.5 + less, pan=pan, send=0.62, wide=1.5, bus="choir")
p = loud(Part(0, 53, MS, "voices", 0.012, 51), [(6.9, 0.3), (7.5, 0.8), (8.35, 0.25), (8.42, 0.0)])
lay(p, [(7.0, 1.4, "D4 E4 A4")], 60)
want("B", p, 0.05, level=-30.0, pan=-0.1, send=0.8, wide=1.5, bus="choir")

# ================= Low brass: a floor that swells, never a blow =================
for bank, preset, font, level, pan, seed, only in ((0, 57, MS, -24.5, 0.32, 60, None), (0, 58, MS, -23.5, 0.42, 62, (0,)), (0, 60, FR, -26.0, -0.32, 63, (-1, -2))):
    p = loud(Part(bank, preset, font, "low brass", 0.010, seed + 10, 0, 1 if font == FR else 0), [(8.95, 0.0), (9.25, 0.75), (9.7, 0.55), (10.6, 0.06), (10.95, 0.0), (11.25, 0.8), (11.8, 0.55), (12.3, 0.6), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
    lay(p, [(9.0, 1.5, "D2 A2 D3"), (11.0, 1.0, "Bb1 F2 D3"), (12.0, 2.0, "A1 G2 C#3 A3")], 78, only=only)
    want("B", p, 0.03, level=level, pan=pan, send=0.5, high=1500, bus="brass")
    p = loud(Part(bank, preset, font, "low brass", 0.010, seed + 20, 0, 1 if font == FR else 0), [(14.95, 0.7), (15.4, 0.62), (16.3, 0.12), (17.2, 0.10), (18.3, 0.5), (18.7, 0.72), (20.4, 0.62), (22.4, 0.68), (24.4, 0.76), (26.3, 0.92), (26.8, 1.0), (27.5, 0.7), (28.4, 0.3), (29.4, 0.0)])
    lay(p, [(15.0, 1.5, "Bb1 F2 Bb2 D3"), (16.5, 2.0, "C2 G2 C3 E3")] + [(a, l + 0.05 if a < 26.4 else 2.9, n) for a, l, n in within(LOWBRASS, 18, 30)], 82, only=only)
    want("C", p, 0.04, level=level + 0.5, pan=pan, send=0.5, high=1900, bus="brass")

# ================= Long strings =================
for bank, preset, font, level, pan, seed, pick_ in ((50, 49, MS, -20.0, 0.40, 80, "b"), (40, 49, MS, -21.0, 0.30, 81, "c"), (30, 49, MS, -23.0, 0.10, 82, "m"), (0, 49, FR, -23.0, -0.1, 83, "m"), (25, 49, MS, -23.5, -0.2, 84, "t")):
    use = {"b": (0,), "c": (0, 1), "m": (1, 2, 3), "t": (-1, -2)}[pick_]
    bus = "low" if pick_ in "bc" else "strings"
    # Out of the silence: one deep note under the second beat of the wings.
    p = loud(Part(bank, preset, font, "strings", 0.015, seed), [(2.9, 0.0), (3.5, 0.22), (4.0, 0.55), (5.0, 0.8), (6.3, 1.0), (6.9, 0.8), (7.7, 0.25), (8.3, 0.0)])
    if pick_ in "bc":
        p.note(2.95, 1.10, "D2" if pick_ == "b" else "A2", 64)
    lay(p, [(a, l + (0.8 if a > 6.4 else 0.1), n) for a, l, n in within(CHOIR if pick_ != "b" else BASS, 4, 7)], 74, 0.0, only=use)
    want("A", p, 0.10, level=level - 2.0, pan=pan, send=0.5, wide=1.2, bus=bus)
    p = loud(Part(bank, preset, font, "strings", 0.015, seed + 10), [(8.6, 0.0), (9.5, 0.40), (10.9, 0.5), (12.0, 0.68), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
    lay(p, [(8.7, 1.35, "D3 A3 D4 F4"), (10.0, 1.05, "D3 A3 D4 E4"), (11.0, 1.05, "Bb2 F3 Bb3 D4"), (12.0, 2.0, "A2 G3 C#4 E4")] if pick_ != "b" else [(8.7, 2.35, "D2"), (11.0, 1.05, "Bb1"), (12.0, 2.0, "A1")], 80, only=use)
    want("B", p, 0.09, level=level - 0.5, pan=pan, send=0.5, wide=1.2, bus=bus)
    p = loud(Part(bank, preset, font, "strings", 0.015, seed + 20), [(14.9, 0.80), (15.6, 0.70), (16.4, 0.36), (17.2, 0.42), (18.4, 0.85), (20.0, 0.80), (24.4, 0.90), (26.6, 1.0), (27.5, 0.72), (28.6, 0.34), (29.8, 0.0)])
    long_ = lambda seq: [(a, l + 0.06 if a < 26.4 else 3.2, n) for a, l, n in seq]
    lay(p, long_(([(15.0, 1.5, "Bb2 F3 Bb3 D4 F4"), (16.5, 2.0, "C3 G3 C4 E4 G4")] + within(CHOIR, 18, 30)) if pick_ != "b" else within(BASS, 15, 30)), 90, only=use)
    want("C", p, 0.09, level=level + 1.0, pan=pan, send=0.48, wide=1.25, bus=bus)

# Trembling strings, only a shimmer: the edge of the hole, the light at the end.
p = loud(Part(20, 44, MS, "tremolo", 0.01, 91), [(8.9, 0.0), (9.8, 0.35), (11.0, 0.5), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
p.note(9.0, 2.0, "E6", 66); p.note(9.6, 1.4, "F6", 66)
for i, n in enumerate(("D5", "F5", "A5", "C#6")):
    p.note(11.0 + i * 0.5, 0.54 if i < 3 else 1.5, n, 80); p.note(11.0 + i * 0.5, 0.54 if i < 3 else 1.5, midi(n) - 12, 76)
want("B", p, 0.05, level=-27.0, pan=-0.35, send=0.6, wide=1.4)
p = loud(Part(20, 44, MS, "tremolo", 0.01, 92), [(18.3, 0.0), (18.8, 0.6), (24.0, 0.7), (26.6, 1.0), (27.6, 0.6), (29.4, 0.0)])
for at, long, ns in ((18.5, 2.0, "D6 A5"), (20.5, 1.0, "C6 F6"), (21.5, 1.0, "C6 E6"), (22.5, 2.0, "B5 D6"), (24.5, 1.0, "D6 A5"), (25.5, 1.0, "C#6 E6"), (26.5, 2.9, "D6 F#6 A5")):
    lay(p, [(at, long, ns)], 72)
want("C", p, 0.05, level=-28.5, pan=-0.30, send=0.6, wide=1.5)
p = loud(Part(0, 48, FR, "fall", 0.0, 93), [(7.4, 0.0), (7.6, 0.5), (8.2, 0.9), (8.42, 0.0)])
p.note(7.45, 1.1, "A4", 70); p.note(7.45, 1.1, "Bb4", 70); p.note(7.45, 1.1, "E5", 66)
p.glide([(7.45, 0.0), (7.6, -0.4), (8.0, -3.6), (8.45, -12.0)])
want("B", p, 0.03, level=-28.0, pan=0.0, send=0.6, wide=1.5)

# Harp: in the flight six notes for every beat of the wings. Later harp, celesta and bells where it glitters.
figure = {("D", "m"): "D3 A3 D4 F4 A4 D5", ("Bb", "M"): "Bb2 F3 Bb3 D4 F4 Bb4", ("F", "M"): "F3 C4 F4 A4 C5 F5", ("C", "M"): "C3 G3 C4 E4 G4 C5"}
p = loud(Part(0, 46, MS, "harp", 0.006, 118), [(3.9, 0.55), (5.0, 0.8), (6.5, 1.0), (7.2, 1.0)])
for i in range(24):
    at = 4.0 + i * 0.125
    p.note(at, 0.9, split(figure[chord_at(at)])[(0, 2, 4, 5, 3, 1)[i % 6]], (64, 46, 50, 54, 48, 44)[i % 6])
want("A", p, 0.0, level=-25.5, pan=0.40, send=0.6, bus="glitter")
rise = ["Bb2 D3 F3 Bb3", "C3 E3 G3 C4", "E3 G3 C4 E4", "G3 C4 E4 G4", "C4 E4 G4 C5"]
steps = [midi(n) for g in rise for n in split(g)]
p = Part(0, 46, MS, "harp", 0.004, 120)
for i, m in enumerate(steps):
    p.note(16.0 + i * 0.125, 0.8, m + 12, 50 + 38 * i / 19)
for i, n in enumerate(split("D3 F#3 A3 D4 F#4 A4 D5 F#5 A5 D6")):
    p.note(18.28 + i * 0.024, 1.4, n, 80); p.note(26.28 + i * 0.024, 1.8, n, 84)
flow = {"D": "D3 A3 D4 F#4 A4 D5 A4 F#4", "F": "F3 C4 F4 A4 C5 F5 C5 A4", "C": "C3 G3 C4 E4 G4 C5 G4 E4", "G": "G2 D3 G3 B3 D4 G4 D4 B3", "A": "A2 E3 A3 C#4 E4 A4 E4 C#4", "A4": "A2 E3 A3 D4 E4 A4 E4 D4"}
for i in range(32):                                    # eighths all through the great theme
    at = 18.5 + i * 0.25; n, k = chord_at(at)
    if i > 1:
        p.note(at, 1.0, split(flow[n + ("4" if k == "4" else "")])[i % 8], 66 if i % 4 == 0 else 54)
want("C", p, 0.0, level=-24.0, pan=0.40, send=0.55, bus="glitter")
p = Part(0, 8, MS, "celesta", 0.004, 121)
for i, m in enumerate(steps):
    p.note(16.0 + i * 0.125, 0.4, m + 24, 44 + 40 * i / 19)
want("C", p, 0.0, level=-29.0, pan=-0.40, send=0.65, bus="glitter")
p = Part(0, 14, MS, "bells", 0.003, 122)
p.note(18.5, 2.0, "D4", 78); p.note(22.5, 2.0, "G4", 72); p.note(26.5, 3.0, "D4", 88); p.note(26.5, 3.0, "A4", 72)
want("C", p, 0.0, level=-29.0, pan=0.30, send=0.7, bus="glitter")

# ================= Drums: soft mallets, slow =================
big, kettle, plates = [], [], []
HZ = {"D": 73.4, "A": 55.0, "G": 98.0}
def roll(where, a, b, pitch, f0, f1, every=0.0625, curve_=1.5):
    n = int(round((b - a) / every))
    for i in range(n):
        where.append((a + i * every, pitch, f0 + (f1 - f0) * (i / n) ** curve_))
big += [(9.0, "D", .70), (11.0, "D", .72)]
roll(kettle, 11.5, 13.4, "A2", .10, .62)
big += [(15.0, "D", 1.0), (15.0, "A", .9), (16.5, "D", .34)]; kettle += [(15.0, "Bb1", .9)]
roll(kettle, 17.25, 18.5, "G2", .08, .55)
for i, f in enumerate((1.0, .46, .80, .50, .84, .46, .78, .56)):              # one stroke a second under the theme
    big.append((18.5 + i, "D" if i % 2 == 0 else "A", 0.86 * f))
kettle += [(18.5, "D2", .75), (20.5, "F2", .55), (21.5, "C2", .45), (22.5, "G2", .58), (24.5, "A2", .55)]
roll(kettle, 25.5, 26.5, "A2", .10, .62)
big += [(26.5, "D", 1.0), (26.5, "A", .8)]; kettle += [(26.5, "D2", .85)]
for name, evs, bank, preset, font, level, pan, send, wide, tune in (("bass drum", [(t, 53, f) for t, k, f in big if k == "D"], 8, 116, MS, -20.0, 0.0, 0.35, 1.0, 14), ("kettle", kettle, 0, 47, MS, -22.0, -0.15, 0.45, 1.0, 0)):
    ev = within(evs)
    if ev:
        p = Part(bank, preset, font, name, 0.0035, 100, tune)
        for t, n, f in ev:
            p.note(t, 0.5, n, 20 + 80 * min(1, f))
        want(WHICH, p, 0.0, level=level, pan=pan, send=send, wide=wide, window=0.25, high=2600, bus="drums")

for (part, lead, kw), x in zip(jobs, play_all([j[0] for j in jobs], LENGTH)):
    if lead:
        d = int(lead * SR)
        x = np.vstack([x[d:], np.zeros((d, 2))])
    desk.add(part.name, x, **kw)

# The big drums themselves: made here, tuned to D and A, struck with felt.
ev = [(t, HZ[k], 0.55 if k == "D" else 0.65, 0.62 * f) for t, k, f in within(big)]
if ev:
    desk.add("big drums", drums(ev, 0.006, 3, 5), -18.5, 0.0, 1.2, 0.35, window=0.2, high=1500, bus="drums", delay=False)

# ================= Short bows: plucked and light =================
celli, violas, seconds_ = [], [], []
for i in range(8):                                     # a clock beside the ring
    celli.append((9.0 + i * 0.25, 50 if i % 2 else 38, 0.34 + 0.02 * i))
for i in range(8):
    celli.append((11.0 + i * 0.25, (46, 53, 58, 53, 45, 52, 57, 52)[i], 0.50 + 0.035 * i)); violas.append((11.125 + i * 0.25, (58, 62, 65, 62, 57, 61, 64, 61)[i], 0.42 + 0.04 * i))
for i, m in enumerate(steps):
    t = 16.0 + i * 0.125; f = 0.26 + 0.44 * (i / 19) ** 1.3
    violas.append((t, m, f)); celli.append((t, m - 12, 0.75 * f))
for i in range(32):                                    # under the great theme: quiet eighths, softly bowed
    at = 18.5 + i * 0.25; n, k = chord_at(at); r, th = ROOT3[n], THIRD[k]; r = r - 12 if r > 53 else r
    violas.append((at, r + (0, 7, 12, 7, 12 + th, 7, 12, 7)[i % 8] + (12 if r < 48 else 0), 0.46 * ACC[i % 8])); seconds_.append((at + 0.125, r + 12 + (0, 7, th, 7, 0, 7, th, 7)[i % 8], 0.36 * ACC[(i + 3) % 8]))
for name, group, voice, pan, level, low in (("celli", celli, (40, 45, MS), 0.30, -25.0, 60), ("violas", violas, VA, 0.08, -27.0, 170), ("violins 2", seconds_, V2, -0.22, -28.5, 200)):
    if within(group):
        desk.add("bows " + name, strokes(voice, within(group), 0.14, 0.10), level, pan, 1.1, 0.5, low=low, high=5200, bus="low" if name == "celli" else "strings")


# ================= Bass from the machine =================
def low_line(notes, level):
    x = np.zeros((N, 2))
    for at, long, n, f in notes:
        hz = 440 * 2 ** ((midi(n) - 69) / 12)
        out_ = 0.3 if at < 26.4 else 1.4
        t = np.arange(int((long + out_) * SR)) / SR
        s = np.sin(2 * np.pi * hz * t) + 0.35 * np.sin(4 * np.pi * hz * t + 0.4) + 0.12 * np.sin(6 * np.pi * hz * t)
        s *= np.minimum(1, t / 0.10) * np.clip((long + out_ - t) / out_, 0, 1) ** (1 if at < 26.4 else 1.6)
        put(x, np.column_stack([s, s]) * f, at)
    desk.add("sub", x, level, 0, 0.0, 0.0, high=240, delay=False, bus="low")


# ================= The machine room: what is seen =================
fx = np.zeros((N, 2))
if WHICH == "A":
    low_line([(3.0, 1.0, "D1", 0.35)] + [(a, l, n, 0.8) for a, l, n in within(BASS)], -23.0)
if WHICH == "B":
    low_line([(9.0, 2.0, "D1", 0.7), (11.0, 1.0, "Bb1", 0.75), (12.0, 1.5, "A1", 1.0)], -21.0)
    bell_run(split("A5 F5 E5 D5 A5 E5 D5 C5"), 7.12, 0.16, fx, 0.045)
    put(fx, whoosh(0.88, 0.10, 120, 2400, 33, (-0.4, 0.4), 2.0), 7.50, 0.16)
    put(fx, boom(120, 27, 0.20, 1.2, 0.10, 1.3, 43), 8.5, 0.46)
    put(fx, tamtam(4.0, 91), 8.5, 0.13)
    put(fx, boom(95, 36.7, 0.08, 0.7, 0.06, 1.2, 44), 9.0, 0.24)
    put(fx, boom(95, 29, 0.08, 0.7, 0.06, 1.2, 45), 11.0, 0.24)
    ring_ = band(noise(LENGTH, None, None, 73), 90, 700, 1); ring_ /= np.abs(ring_).max()
    turn_ = 0.6 + 0.4 * np.sin(2 * np.pi * np.cumsum(np.interp(T, [9, 11, 13], [1.2, 1.9, 5.0])) / SR)
    fx += ring_ * (turn_ * env([(8.6, 0), (9.6, 0.09), (11, 0.10), (12.9, 0.26), (13.05, 0.26), (13.5, 0)]))[:, None]
    put(fx, band(riser(2.42, 8, 220.0, 2.0), None, 3200, 1), 11.0, 0.20)
    desk.add("machine", fx, -16.5, 0, 1.0, 0.28, delay=False, bus="fx")
if WHICH == "C":
    low_line([(15.0, 1.5, "Bb1", 0.7), (16.5, 2.0, "C2", 0.35)] + [(a, l if a < 26.4 else 1.5, n, 0.8) for a, l, n in within(BASS, 18.5, 30)], -20.5)
    x = fx
    # The explosion: deep and wide instead of hard.
    put(x, boom(150, 27, 0.20, 1.7, 0.25, 1.5, 46), 15.0, 1.0)
    t = np.arange(int(4.5 * SR)) / SR
    blast = noise(4.5, None, None, 74)
    blast = band(blast, 30, 380, 1) * np.exp(-t / 1.0)[:, None] * 1.6 + band(blast, 380, 5200, 1) * (np.exp(-t / 0.16) * 0.55 + 0.14 * np.exp(-t / 0.7))[:, None]
    put(x, blast * np.minimum(1, t / 0.012)[:, None] / np.abs(blast).max(), 15.0, 0.62)
    put(x, crash(3.6, 600, 55), 15.0, 0.13); put(x, tamtam(6.0, 92), 15.0, 0.34)
    # Block by block: small stones that click into place, ever faster, ever higher.
    r = np.random.default_rng(81)
    grid = [midi(n) for n in split("C4 E4 G4 C5 D5 E5 G5 C6 D6 E6 G6 C7")]
    at = 16.05
    while at < 18.42:
        u_ = (at - 16.05) / 2.37
        f = 440 * 2 ** ((grid[int(np.clip(u_ * 8 + r.integers(0, 4), 0, 11))] - 69) / 12)
        t = np.arange(int(0.16 * SR)) / SR
        s = (np.sin(2 * np.pi * f * t) + 0.4 * np.sin(2 * np.pi * f * 2.76 * t)) * np.exp(-t / 0.026) + 0.40 * r.normal(size=len(t)) * np.exp(-t / 0.0022)
        p_ = r.uniform(0.15, 0.85)
        put(x, np.column_stack([s * (1 - p_), s * p_]), at, (0.040 + 0.030 * u_) * r.uniform(0.6, 1.0))
        at += r.uniform(0.6, 1.4) * (0.135 - 0.085 * u_)
    put(x, band(riser(1.5, 9, 261.6, 1.0), None, 3600, 1), 17.0, 0.13)
    put(x, crash(2.4, 900, 57)[::-1][-int(1.35 * SR):], 17.15, 0.12)
    put(x, boom(110, 36.7, 0.10, 0.9, 0.10, 1.2, 47), 18.5, 0.44); put(x, crash(3.4, 800, 58), 18.5, 0.13)
    call = band(np.vstack([voices.scream(voices.JOY), np.zeros((SR, 2))]), 420, 4200, 1)
    put(x, 0.35 * call + wash(call, HALL) * 0.5, 18.62, 0.085)                # the same call as at the beginning, now in major, from far away
    bell_run(split("F5 A5 C6 F6"), 20.5, 0.07, x, 0.05); bell_run(split("D6 G6 B6 D7"), 22.5, 0.09, x, 0.035)
    put(x, crash(2.8, 850, 60), 22.5, 0.07); put(x, crash(2.6, 900, 61)[::-1][-int(1.3 * SR):], 25.2, 0.13)
    put(x, boom(110, 36.7, 0.13, 1.3, 0.10, 1.2, 48), 26.5, 0.50); put(x, crash(3.8, 700, 62), 26.5, 0.15); put(x, tamtam(5.0, 93), 26.5, 0.15)
    bell_run(split("D6 A6 F#6 D7 A6 D7"), 27.0, 0.23, x, 0.035)
    desk.add("machine", x, -14.5, 0, 1.0, 0.30, delay=False, bus="fx")

if WHICH == "W":
    # Every beat of the wings, from where the bird is: far away it is dull and full of hall, close by one hears the feathers.
    OPENAIR = hall(1.0, 0.6, 23, 0.03, 1.2)
    def heard(x, t0, where):
        """where(t) gives (distance, place on the picture 0..1)."""
        n = len(x); ts = np.linspace(0, n / SR, 24)
        far = np.array([where(t0 + q) for q in ts]); d = np.maximum(1.0, far[:, 0]); side = np.clip((far[:, 1] - 0.5) * 1.45, -0.88, 0.88)
        gain = np.interp(np.arange(n) / SR, ts, (4.5 / d) ** 1.75); a = (np.interp(np.arange(n) / SR, ts, side) + 1) * np.pi / 4
        x = band(x, None, float(np.clip(15000 * (4.5 / d[4]) ** 2.0, 1300, 18000)), 1)
        m, s = x.mean(1), (x[:, 0] - x[:, 1]) / 2
        near = np.column_stack([m * np.cos(a) + 0.5 * s, m * np.sin(a) - 0.5 * s]) * np.sqrt(2) * gain[:, None]
        return near, near * float(np.clip(0.14 * (d[3] / 4.5) ** 1.2, 0.14, 0.34))
    def passing(t):
        p = film.crossing(t); c = film.camera(min(t, 6.999))[0]
        x = film.project(min(t, 6.999), p)[0]
        return float(np.linalg.norm(p - c)), float(x)
    dry, wet = np.zeros((N, 2)), np.zeros((N, 2))
    beats = list(film.BEATS) + [film.BEATS[-1] + film.BEAT]
    LOUD = (-22.0, -19.5, -17.0, -15.5, -15.0, -16.0, -19.0, -27.0)      # two in the dark, five in the picture, one gone
    for i, b in enumerate(beats):
        a_, b_ = heard(voices.wing(i), b - voices.LEAD, passing)
        k = db(LOUD[i] - moment_(np.vstack([a_, np.zeros((SR, 2))]), 0.3).max()); a_, b_ = a_ * k, b_ * k
        put(dry, a_, b - voices.LEAD); put(wet, b_, b - voices.LEAD)
    # The fire around it, and once more the wings: when they open after the birth, and at the last stroke.
    flame = noise(LENGTH, None, None, 71)
    flame = band(flame, 80, 620, 1) + band(flame, 1200, 5200, 1) * 0.05
    flick = np.abs(band(np.random.default_rng(72).normal(size=(N, 1)), None, 9, 1)[:, 0]); flick = 0.55 + 0.9 * flick / flick.max()
    ts = np.arange(3.0, 8.3, 0.02); w = np.array([passing(t) for t in ts])
    g = np.interp(T, ts, (4.5 / np.maximum(1, w[:, 0])) ** 2.0, 0, 0) * env([(3.0, 0), (3.8, 1), (7.4, 1), (8.2, 0)]); a = (np.interp(T, ts, np.clip((w[:, 1] - 0.5) * 1.45, -0.88, 0.88)) + 1) * np.pi / 4
    m = flame.mean(1) / np.abs(flame).max() * flick * g
    fire = np.column_stack([m * np.cos(a), m * np.sin(a)]) * np.sqrt(2)
    for at, seed, much in ((film.WINGS, 9, -18.0), (film.LEAVE + 0.07, 12, -17.0)):
        x = voices.wing(seed, 1.0, 0.0, 1.12); at -= voices.LEAD; x = x * db(much - moment_(np.vstack([x, np.zeros((SR, 2))]), 0.3).max()); put(dry, x, at); put(wet, x, at, 0.35)
    fire *= db(-31.0 - moment_(fire, 0.4)[int(4.0 * SR):int(6.5 * SR)].max())
    for b in beats:
        fire *= (1 - 0.6 * np.interp(T, [b - 0.22, b - 0.05, b + 0.18, b + 0.40], [0, 1, 1, 0]))[:, None]      # the beat of the wings blows it down
    np.save("raw_W.npy", (dry + fire + wash(band(wet, 150, None, 1), OPENAIR) * 0.9).astype(np.float32))
    print("W", round(time.process_time()), "s ", beats)
    os._exit(0)

# ================= The busses =================
B = desk.bus
if "strings" in B:
    B["strings"] = air_(shelf(bell(B["strings"], 420, -2.0, 0.8), 3500, 2.0), 0.10)
if "brass" in B:
    B["brass"] = bell(B["brass"], 330, -2.0, 0.8)
if "choir" in B:
    B["choir"] = air_(bell(shelf(band(B["choir"], 150, None, 1), 3000, 1.5), 450, -1.5, 0.8), 0.06)
dry = sum(B.values())
y = dry + wash(shelf(desk.wet, 5000, 2.0), HALL) * 0.95
np.save(f"raw_{WHICH}.npy", band(y, 24, None, 2).astype(np.float32))
print(WHICH, round(time.process_time()), "s ", " ".join(f"{k}:{10 * np.log10((v ** 2).mean() + 1e-12):.0f}" for k, v in B.items()))
