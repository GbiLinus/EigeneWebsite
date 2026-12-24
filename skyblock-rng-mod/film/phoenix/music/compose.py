"""One piece at a time: compose.py A | B | C writes raw_A.npy … ; finish.py joins them."""
import sys, time
from score import *
WHICH = sys.argv[1]
import film                       # where the bird is, so that its fire can be heard there

VC, VA, V2, V1, CB = (40, 48, MS), (30, 48, MS), (25, 48, MS), (20, 48, MS), (50, 48, MS)
ACC = [1, .48, .54, .92, .48, .54, .86, .56, 1, .48, .54, .92, .52, .58, .86, .64]
LOW3 = {"D": 50, "Bb": 46, "F": 53, "C": 48, "G": 43, "A": 45}
OFF = {"A": (0, 7), "B": (7, 15), "C": (15, 40)}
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
SW_A = [(3.9, 0.85), (4.2, 1.0), (6.4, 1.0), (6.95, 0.75), (7.05, 0.0)]
for name, bank, preset, font, shift, level, pan, seed, lead in (("horns", 0, 60, MS, 0, -16.5, -0.28, 1, 0.055), ("horns 2", 0, 60, FR, 0, -18.0, 0.05, 2, 0.045),
                                                               ("trombones", 0, 57, FR, -12, -21.0, 0.30, 3, 0.02), ("brass section", 8, 61, MS, 0, -20.5, 0.0, 4, 0.02)):
    p = loud(Part(bank, preset, font, name, 0.007, seed, (-1) ** seed * 4, {"horns 2": 2, "trombones": 1}.get(name, 0)), SW_A)
    for at, long, n in THEME_MINOR:
        p.note(at, long + 0.05, midi(n) + shift, 114 if long > 0.3 else 102)
    want("A", p, lead, level=level, pan=pan, send=0.42, wide=1.2, bus="brass")

SW_C = [(18.4, 1.0), (19.2, 0.88), (20.3, 0.92), (20.5, 1.0), (21.3, 0.88), (22.4, 0.92), (22.5, 0.95), (24.4, 1.0), (26.4, 1.0), (26.5, 1.0), (27.4, 0.75), (28.4, 0.0)]
for name, bank, preset, font, shift, level, pan, seed, lead, start in (("horns", 0, 60, MS, 0, -16.0, -0.28, 5, 0.055, 0), ("horns 2", 0, 60, FR, 0, -17.5, 0.0, 6, 0.045, 0), ("trombones", 0, 57, FR, -12, -21.0, 0.30, 7, 0.02, 0),
                                                                      ("trumpets", 0, 56, MS, 0, -19.0, 0.12, 8, 0.0, 20.4), ("trumpets 2", 0, 56, FR, 0, -20.5, -0.10, 9, 0.0, 22.4),
                                                                      ("brass section", 8, 61, MS, 0, -20.0, 0.0, 10, 0.02, 0), ("violins", 20, 48, MS, 12, -18.5, -0.35, 11, 0.07, 0), ("violins 2", 25, 48, MS, 12, -20.5, -0.15, 12, 0.05, 0),
                                                                      ("violins high", 0, 48, FR, 12, -20.5, -0.25, 13, 0.08, 0)):
    p = loud(Part(bank, preset, font, name, 0.007, seed, (-1) ** seed * 4, {"horns 2": 2, "trombones": 1, "trumpets 2": 1, "violins 2": 1}.get(name, 0)), SW_C)
    for at, long, n in THEME_MAJOR:
        if at >= start:
            p.note(at, long + 0.05, midi(n) + shift, 121 if long > 0.3 else 110)
    want("C", p, lead, level=level, pan=pan, send=0.40, wide=1.2, bus="strings" if "viol" in name else "brass")
p = loud(Part(0, 60, MS, "horns call", 0.006, 14), [(17.3, 0.45), (18.45, 1.0), (18.6, 0.0)])
for at, long, n in ((17.5, 0.5, "G3"), (18.0, 0.25, "C4"), (18.25, 0.25, "E4")):
    p.note(at, long + 0.03, n, 112); p.note(at, long + 0.03, midi(n) - 12, 105)
want("C", p, 0.05, level=-18.0, pan=-0.25, send=0.4, bus="brass")
p = Part(0, 56, MS, "fanfare", 0.005, 15)
for at, long, ns in ((18.5, 0.62, "F#4 A4 D5"), (19.25, 0.2, "F#4 A4 D5"), (19.5, 0.7, "A4 D5 F#5")):
    lay(p, [(at, long, ns)], 114, 0.0)
want("C", p, 0.0, level=-19.0, pan=0.18, send=0.42, bus="brass")
# Deep in the dark the theme once more, slow and far away.
p = loud(Part(0, 57, MS, "trombones far", 0.01, 16), [(9.3, 0.2), (9.8, 0.75), (11.0, 0.9), (11.3, 0.2)])
for at, long, n in ((9.5, 0.75, "A2"), (10.25, 0.25, "D3"), (10.5, 0.5, "F3")):
    p.note(at, long + 0.05, n, 74)
want("B", p, 0.03, level=-23.0, pan=0.25, send=0.7, high=1800, bus="brass")

# ================= Choir =================
for bank, preset, font, pan, less in ((0, 52, MS, -0.18, 0.0), (0, 52, FR, 0.20, -1.5)):
    p = loud(Part(bank, preset, font, "choir", 0.012, 72 + (font == FR), 0, 2 * (font == FR)), [(2.6, 0.0), (2.9, 0.30), (3.45, 0.90), (3.62, 0.25), (3.95, 0.45), (4.1, 0.85), (6.0, 1.0), (6.9, 0.8), (7.05, 0.0)])
    lay(p, [(2.7, 0.95, "D4 F4 A4 D5")], 84); lay(p, within(CHOIR, 4, 7), 98)
    want("A", p, 0.10, level=-19.5 + less, pan=pan, send=0.50, wide=1.5, bus="choir")
    p = loud(Part(bank, preset, font, "choir", 0.012, 30 + (font == FR), 0, 2 * (font == FR)), [(8.4, 0.0), (9.3, 0.40), (10.0, 0.34), (10.9, 0.55), (11.3, 0.42), (12.2, 0.62), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
    lay(p, [(8.9, 1.1, "D3 A3 D4 F4"), (10.0, 1.0, "D3 A3 D4 E4 A4"), (11.0, 1.0, "D3 F3 Bb3 D4 F4"), (12.0, 2.0, "C#3 G3 A3 C#4 E4 Bb4")], 94)
    want("B", p, 0.10, level=-18.5 + less, pan=pan, send=0.6, wide=1.5, bus="choir")
    p = loud(Part(bank, preset, font, "choir", 0.012, 40 + (font == FR), 0, 2 * (font == FR)), [(14.8, 1.0), (15.4, 0.95), (16.4, 0.42), (17.2, 0.40), (18.4, 0.95), (18.5, 1.0), (20.0, 0.85), (22.0, 0.88), (24.5, 0.95), (26.4, 1.0), (27.2, 0.85), (28.5, 0.0)])
    lay(p, [(15.0, 1.5, "Bb2 F3 Bb3 D4 F4 Bb4"), (16.5, 1.0, "C3 G3 C4 D4 G4"), (17.5, 1.0, "C3 G3 C4 E4 G4 C5")] + within(CHOIR, 18, 30), 110)
    want("C", p, 0.10, level=-17.5 + less, pan=pan, send=0.50, wide=1.5, bus="choir")
p = loud(Part(0, 53, MS, "voices", 0.012, 50), [(0.3, 0.0), (1.4, 0.8), (2.6, 1.0), (3.3, 0.0)])
lay(p, [(0.4, 2.6, "D4 A4")], 70)
want("A", p, 0.05, level=-28.0, pan=0.1, send=0.9, wide=1.5, bus="choir")
p = loud(Part(0, 53, MS, "voices", 0.012, 51), [(6.9, 0.7), (7.5, 0.8), (8.35, 0.25), (8.42, 0.0)])
lay(p, [(7.0, 1.4, "D4 E4 A4")], 72)
want("B", p, 0.05, level=-28.0, pan=-0.1, send=0.8, wide=1.5, bus="choir")

# ================= Low brass =================
for bank, preset, font, level, pan, seed, only in ((0, 57, MS, -18.0, 0.32, 60, None), (0, 57, FR, -19.0, 0.18, 61, None), (0, 58, MS, -17.5, 0.42, 62, (0,)), (0, 60, FR, -22.0, -0.32, 63, (-1, -2))):
    p = loud(Part(bank, preset, font, "low brass", 0.006, seed, 0, 1 if font == FR else 0), [(3.45, 0.10), (3.9, 0.9), (3.98, 0.4), (4.0, 1.0), (4.4, 0.82), (6.9, 0.9), (7.02, 0.0)])
    lay(p, [(3.5, 0.45, "D2 A2 D3")] if only is None else [], 90); lay(p, within(LOWBRASS, 4, 7), 106, only=only)
    want("A", p, 0.02, level=level, pan=pan, send=0.34, bus="brass")
    p = loud(Part(bank, preset, font, "low brass", 0.006, seed + 10, 0, 1 if font == FR else 0), [(8.9, 1.0), (9.3, 0.7), (10.4, 0.10), (10.98, 0.0), (11.0, 1.0), (11.3, 0.7), (12.0, 0.6), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
    lay(p, [(9.0, 1.5, "D2 A2 D3"), (11.0, 1.0, "Bb1 F2 D3"), (12.0, 2.0, "A1 G2 C#3 Bb3")], 118, only=only)
    want("B", p, 0.02, level=level, pan=pan, send=0.38, bus="brass")
    p = loud(Part(bank, preset, font, "low brass", 0.006, seed + 20, 0, 1 if font == FR else 0), [(14.9, 1.0), (15.3, 0.9), (16.3, 0.22), (17.0, 0.18), (18.4, 0.9), (18.5, 1.0), (19.2, 0.72), (20.4, 0.76), (20.5, 0.92), (22.4, 0.76), (22.5, 0.92), (24.4, 0.80), (26.4, 1.0), (26.5, 1.0), (27.3, 0.8), (28.2, 0.0)])
    lay(p, [(15.0, 1.5, "Bb1 F2 Bb2 D3"), (16.5, 2.0, "C2 G2 C3 E3")] + within(LOWBRASS, 18, 30), 118, only=only)
    want("C", p, 0.02, level=level, pan=pan, send=0.34, bus="brass")

# ================= Long strings =================
for bank, preset, font, level, pan, seed, pick_ in ((50, 49, MS, -18.0, 0.40, 80, "b"), (40, 49, MS, -20.0, 0.30, 81, "c"), (30, 49, MS, -23.5, 0.10, 82, "m"), (0, 49, FR, -23.0, -0.1, 83, "m"), (25, 49, MS, -23.0, -0.2, 84, "t")):
    use = {"b": (0,), "c": (0, 1), "m": (1, 2, 3), "t": (-1, -2)}[pick_]
    bus = "low" if pick_ in "bc" else "strings"
    p = loud(Part(bank, preset, font, "strings", 0.01, seed), [(0.0, 0.05), (1.0, 0.20), (2.0, 0.34), (2.85, 0.6), (3.0, 0.4), (3.5, 0.75), (3.95, 0.5), (4.0, 0.95), (6.9, 1.0), (7.05, 0.0)])
    if pick_ in "bc":
        p.note(0.1, 3.85, "D2" if pick_ == "b" else "A2", 80)
    lay(p, within(CHOIR if pick_ != "b" else BASS, 4, 7), 102, only=use)
    want("A", p, 0.07, level=level, pan=pan, send=0.36, wide=1.2, bus=bus)
    p = loud(Part(bank, preset, font, "strings", 0.01, seed + 10), [(8.8, 0.0), (9.5, 0.26), (10.9, 0.5), (12.0, 0.70), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
    lay(p, [(8.9, 1.1, "D3 A3 D4 F4"), (10.0, 1.0, "D3 A3 D4 E4"), (11.0, 1.0, "Bb2 F3 Bb3 D4"), (12.0, 2.0, "A2 G3 C#4 E4")] if pick_ != "b" else [(8.9, 2.1, "D2"), (11.0, 1.0, "Bb1"), (12.0, 2.0, "A1")], 98, only=use)
    want("B", p, 0.07, level=level, pan=pan, send=0.40, wide=1.2, bus=bus)
    p = loud(Part(bank, preset, font, "strings", 0.01, seed + 20), [(14.9, 1.0), (15.5, 0.9), (16.4, 0.30), (17.0, 0.36), (18.4, 1.0), (24.4, 0.92), (26.5, 1.0), (27.4, 0.8), (28.5, 0.0)])
    lay(p, ([(15.0, 1.5, "Bb2 F3 Bb3 D4 F4"), (16.5, 2.0, "C3 G3 C4 E4 G4")] + within(CHOIR, 18, 30)) if pick_ != "b" else within(BASS, 15, 30), 110, only=use)
    want("C", p, 0.07, level=level + 0.5, pan=pan, send=0.36, wide=1.2, bus=bus)

# Trembling strings: the dark at the start, the edge of the hole, the light at the end.
p = loud(Part(20, 44, MS, "tremolo", 0.01, 90), [(0.1, 0.0), (1.2, 0.26), (2.8, 0.6), (3.5, 1.0), (3.98, 0.7), (4.0, 0.8), (6.9, 0.9), (7.05, 0.0)])
p.note(0.2, 3.7, "A5", 76); p.note(1.6, 2.3, "D6", 76)
for at, long, n in ((4.0, 1.0, "A5"), (5.0, 1.0, "Bb5"), (6.0, 0.95, "C6")):
    p.note(at, long + 0.05, n, 102)
want("A", p, 0.05, level=-22.0, pan=-0.35, send=0.45, wide=1.4)
p = loud(Part(20, 44, MS, "tremolo", 0.01, 91), [(6.9, 0.5), (7.4, 0.55), (8.36, 0.12), (8.42, 0.0), (8.9, 0.0), (9.6, 0.3), (11.0, 0.5), (12.95, 1.0), (13.9, 1.0), (14.0, 0.0)])
p.note(7.0, 0.55, "A5", 82); p.note(7.0, 0.55, "E6", 82); p.note(9.0, 2.0, "E6", 82); p.note(9.6, 1.4, "F6", 82)
for i, n in enumerate(("D5", "E5", "F5", "G5", "A5", "Bb5", "C#6", "E6")):
    p.note(11.0 + i * 0.25, 0.28 if i < 7 else 1.3, n, 106); p.note(11.0 + i * 0.25, 0.28 if i < 7 else 1.3, midi(n) - 12, 102)
want("B", p, 0.05, level=-20.5, pan=-0.35, send=0.50, wide=1.4)
p = loud(Part(20, 44, MS, "tremolo", 0.01, 92), [(14.9, 1.0), (15.4, 0.9), (16.4, 0.25), (17.2, 0.45), (18.45, 1.0), (18.6, 0.6), (26.4, 0.7), (26.5, 1.0), (27.6, 0.6), (28.8, 0.0)])
for at, long, ns in ((15.0, 1.5, "D6 F5 Bb5"), (16.5, 2.0, "E5 G5 C6"), (18.5, 2.0, "D6 A5"), (20.5, 1.0, "C6 F6"), (21.5, 1.0, "C6 E6"), (22.5, 2.0, "B5 D6"), (24.5, 1.0, "D6 A5"), (25.5, 1.0, "C#6 E6"), (26.5, 2.0, "D6 F#6 A5")):
    lay(p, [(at, long, ns)], 106)
want("C", p, 0.05, level=-21.0, pan=-0.30, send=0.45, wide=1.5)
p = loud(Part(0, 48, FR, "fall", 0.0, 93), [(7.4, 0.0), (7.55, 0.55), (8.2, 0.9), (8.42, 0.0)])
p.note(7.45, 1.1, "A4", 86); p.note(7.45, 1.1, "Bb4", 86); p.note(7.45, 1.1, "E5", 82)
p.glide([(7.45, 0.0), (7.6, -0.4), (8.0, -3.6), (8.45, -12.0)])
want("B", p, 0.03, level=-22.0, pan=0.0, send=0.5, wide=1.5)

# Harp, celesta, bells where it glitters.
rise = ["Bb2 D3 F3 Bb3", "C3 E3 G3 C4", "E3 G3 C4 E4", "G3 C4 E4 G4", "C4 E4 G4 C5"]
steps = [midi(n) for g in rise for n in split(g)]
p = Part(0, 8, MS, "spark", 0.0, 119)
p.note(0.03, 1.4, "A5", 84); p.note(1.0, 1.4, "D6", 92); p.note(1.0, 1.4, "A5", 60)
want("A", p, 0.0, level=-27.0, pan=-0.1, send=1.0, bus="glitter")
p = Part(0, 46, MS, "harp", 0.004, 120)
for i, m in enumerate(steps):
    p.note(16.0 + i * 0.125, 0.8, m + 12, 60 + 50 * i / 19)
for i, n in enumerate(split("D3 F#3 A3 D4 F#4 A4 D5 F#5 A5 D6")):
    p.note(18.30 + i * 0.022, 1.2, n, 104); p.note(26.32 + i * 0.020, 1.6, n, 106)
for i, n in enumerate(split("F4 A4 C5 F5 A5 C6")):
    p.note(20.5 + i * 0.035, 1.2, n, 102)
want("C", p, 0.0, level=-22.5, pan=-0.45, send=0.5, bus="glitter")
p = Part(0, 8, MS, "celesta", 0.004, 121)
for i, m in enumerate(steps):
    p.note(16.0 + i * 0.125, 0.4, m + 24, 54 + 60 * i / 19)
want("C", p, 0.0, level=-25.5, pan=0.40, send=0.55, bus="glitter")
p = Part(0, 14, MS, "bells", 0.003, 122)
p.note(18.5, 2.0, "D4", 106); p.note(20.5, 1.0, "F4", 102); p.note(22.5, 2.0, "G4", 98); p.note(26.5, 3.0, "D4", 114); p.note(26.5, 3.0, "A4", 98)
want("C", p, 0.0, level=-24.0, pan=0.30, send=0.6, bus="glitter")

# ================= Drums out of the bank: skins, kettles, brass plates =================
big, small, deep, kettle, snare, plates = [], [], [], [], [], []
HZ = {"D": 73.4, "A": 55.0, "G": 98.0}
def groove(a, b, force=1.0):
    for i in range(int(round((b - a) / 0.125))):
        t, s = a + i * 0.125, i % 16
        if s in (0, 3, 6, 8, 11, 14):
            big.append((t, "D" if s in (0, 6, 8, 14) else "A", force * {0: 1.0, 3: .74, 6: .82, 8: .94, 11: .74, 14: .86}[s]))
        else:
            small.append((t, i % 3, force * (0.40 if s % 4 else 0.5)))
        if s in (0, 8):
            deep.append((t, 53, force * (1.0 if s == 0 else 0.8)))
def roll(where, a, b, pitch, f0, f1, every=0.0625, curve_=1.5):
    n = int(round((b - a) / every))
    for i in range(n):
        where.append((a + i * every, pitch, f0 + (f1 - f0) * (i / n) ** curve_))
big += [(2.0, "D", .55), (2.375, "A", .42), (2.75, "D", .66)]; deep += [(2.0, 53, .55), (2.75, 53, .5)]
roll(big, 3.5, 4.0, "A", .28, .95); roll(small, 3.5, 4.0, 0, .2, .75)
groove(4.0, 7.0, 0.95)
kettle += [(4.0, "D2", 1.0), (5.0, "Bb1", .85), (6.0, "F2", .85), (6.5, "C2", .85)]
big += [(9.0, "D", 1.0), (9.01, "A", .8), (11.0, "D", 1.0), (11.01, "A", .8)]; deep += [(9.0, 53, 1.0), (11.0, 53, 1.0)]
for i in range(4): big.append((11.25 + i * 0.25, "A" if i % 2 else "D", 0.42 + 0.08 * i))
for i in range(4): big.append((12.0 + i * 0.125, "A" if i % 2 else "D", 0.62 + 0.05 * i))
roll(big, 12.5, 13.4, "A", .55, 1.0); roll(small, 12.25, 13.4, 0, .35, .9); roll(kettle, 12.0, 13.4, "A2", .30, 1.0)
big += [(15.0, "D", 1.0), (15.0, "A", 1.0), (15.012, "D", 1.0), (15.5, "D", .60), (15.75, "A", .42), (16.0, "D", .48), (16.5, "D", .5)]; deep += [(15.0, 53, 1.0), (16.5, 53, .5)]
kettle += [(15.0, "Bb1", 1.0)]
for i in range(6): big.append((17.0 + i * 0.125, "D" if i % 2 == 0 else "A", 0.32 + 0.06 * i))
roll(big, 17.75, 18.5, "A", .45, 1.0); roll(small, 17.5, 18.5, 0, .25, .9); roll(kettle, 17.0, 18.5, "G2", .12, .95); roll(snare, 17.5, 18.5, 38, .12, .9, 0.0417)
groove(18.5, 26.5)
kettle += [(18.5, "D2", 1.0), (20.25, "A2", .7), (20.375, "A2", .75), (20.5, "F2", .95), (21.5, "C2", .9), (22.25, "D2", .7), (22.375, "D2", .75), (22.5, "G2", .95), (24.5, "A2", .95)]
roll(kettle, 25.5, 26.5, "A2", .30, 1.0); roll(snare, 25.0, 26.5, 38, .10, 1.0, 0.0417); roll(small, 25.75, 26.5, 0, .4, .95)
big += [(26.5, "D", 1.0), (26.5, "A", 1.0), (26.512, "D", .95)]; deep += [(26.5, 53, 1.0)]; kettle += [(26.5, "D2", 1.0), (26.52, "D3", .8)]
plates += [(4.0, 49, .8), (9.0, 57, .55), (15.0, 49, 1.0), (15.004, 57, 1.0), (18.5, 49, 1.0), (18.504, 57, .8), (20.5, 57, .6), (22.5, 49, .85), (24.5, 57, .7), (26.5, 49, 1.0), (26.504, 57, 1.0)]
for name, evs, bank, preset, font, level, pan, send, wide, tune in (("skins", [(t, {"D": 31, "A": 45}[k], f) for t, k, f in big], 0, 116, FR, -16.0, 0.0, 0.22, 1.0, 30), ("bass drum", deep, 8, 116, MS, -15.5, 0.0, 0.20, 1.0, 14),
                                                                   ("toms", [(t, (31, 45, 45)[k], f) for t, k, f in small], 0, 117, MS, -23.0, 0.25, 0.25, 1.0, -16), ("kettle", kettle, 0, 47, MS, -17.0, -0.15, 0.32, 1.0, 0),
                                                                   ("snare", snare, 128, 48, MS, -22.0, 0.1, 0.38, 1.0, 0), ("plates", [(t, k, f) for t, k, f in plates], 128, 0, MS, -22.5, 0.0, 0.25, 1.6, 0)):
    ev = within(evs)
    if ev:
        p = Part(bank, preset, font, name, 0.0035, 100, tune)
        for t, n, f in ev:
            p.note(t, {"snare": 0.06, "plates": 2.5}.get(name, 0.5), n, 26 + 101 * min(1, f))
        want(WHICH, p, 0.0, level=level, pan=pan, send=send, wide=wide, window=0.25, bus="drums", lift=(3500, 5.0) if name == "plates" else None)

for (part, lead, kw), x in zip(jobs, play_all([j[0] for j in jobs], LENGTH)):
    if lead:
        d = int(lead * SR)
        x = np.vstack([x[d:], np.zeros((d, 2))])
    desk.add(part.name, x, **kw)

# The big drums themselves: made here, tuned to D and A, played by five.
ev = [(t, HZ[k], 0.50 if k == "D" else 0.62, f) for t, k, f in within(big)]
if ev:
    desk.add("big drums", drums(ev, 0.009, 5, 5), -12.5, 0.0, 1.25, 0.20, window=0.2, bus="drums", delay=False)
ev = [(t, (146.8, 196.0, 220.0)[k], 0.16, f) for t, k, f in within(small)]
if ev:
    desk.add("small drums", drums(ev, 0.006, 3, 6), -21.0, 0.15, 1.6, 0.22, window=0.2, bus="drums", delay=False)

# ================= Short bows =================
celli, basses, violas, seconds_, firsts = [], [], [], [], []
for i in range(8):                                    # the first pulse, out of nothing
    f = 0.30 + 0.5 * i / 8
    celli.append((2.0 + i * 0.125, 50 + (0, 0, 7, 0, 3, 0, 7, 12)[i], f * ACC[i]))
    violas.append((2.0 + i * 0.125, 62 + (0, 0, 0, 7, 0, 0, 3, 7)[i], 0.75 * f * ACC[i]))
for i, n in enumerate(("D4", "E4", "F4", "G4", "A4", "Bb4", "C5", "C#5")):      # a run up to the hit
    firsts.append((3.5 + i * 0.0625, midi(n) + 12, 0.45 + 0.5 * i / 7)); seconds_.append((3.5 + i * 0.0625, midi(n), 0.45 + 0.5 * i / 7))
CHORDS += [(9.0, 11.0, "D", "m"), (11.0, 12.0, "Bb", "M"), (12.0, 13.4, "A", "M")]
def drive(a, b, force=lambda t: 1.0):
    for i in range(int(round((b - a) / 0.125))):
        t = a + i * 0.125
        n, k = chord_at(t)
        r, r3, th = LOW3[n], ROOT3[n], THIRD[k]
        s = i % 16; f = force(t) * ACC[s]
        celli.append((t, r + (0, 0, 0, 7, 0, 0, 12, 0, 0, 0, 0, 7, 0, 0, 12, 7)[s], f))
        if s % 2 == 0:
            basses.append((t, r - 12 if r - 12 >= 28 else r, f))
        violas.append((t, r3 + (0, 7, 12, 7, 12 + th, 12, 7, 12, 0, 7, 12, 7, 19, 12 + th, 12, 7)[s], 0.9 * f))
        seconds_.append((t, r3 + 12 + (0, 0, 7, 0, th, 0, 7, 0, 0, 0, 7, 0, 12, 7, th, 7)[s], 0.8 * f))
drive(4.0, 7.0)
for i in range(12):                                   # a clock beside the ring
    celli.append((9.5 + i * 0.125, 50 if i % 4 else 38, (0.22 + 0.2 * i / 12) * (1 if i % 2 == 0 else 0.6)))
drive(11.0, 13.4, lambda t: 0.45 + 0.55 * min(1, (t - 11) / 2))
for i, m in enumerate(steps):
    t = 16.0 + i * 0.125; f = 0.24 + 0.74 * (i / 19) ** 1.4
    violas.append((t, m, f)); seconds_.append((t, m + 12, 0.8 * f)); celli.append((t, m - 12, 0.75 * f))
for i, n in enumerate(("G4", "A4", "Bb4", "C5", "D5", "E5", "F#5", "G#5")):
    firsts.append((18.0 + i * 0.0625, midi(n) + 12, 0.5 + 0.45 * i / 7))
drive(18.5, 26.5)
for name, group, voice, pan, level, low in (("celli", celli, VC, 0.30, -18.0, 70), ("basses", basses, CB, 0.42, -18.5, 40), ("violas", violas, VA, 0.08, -19.5, 170), ("violins 2", seconds_, V2, -0.22, -20.5, 200), ("violins", firsts, V1, -0.38, -20.0, 250)):
    if within(group):
        desk.add("bows " + name, strokes(voice, within(group)), level, pan, 1.1, 0.22, low=low, lift=(3000, 3.5), bus="low" if name in ("celli", "basses") else "strings")


# ================= Bass from the machine =================
def low_line(notes, level):
    x = np.zeros((N, 2))
    for at, long, n, f in notes:
        hz = 440 * 2 ** ((midi(n) - 69) / 12)
        t = np.arange(int((long + 0.12) * SR)) / SR
        s = np.sin(2 * np.pi * hz * t) + 0.35 * np.sin(4 * np.pi * hz * t + 0.4) + 0.30 * np.tanh(2 * np.sin(2 * np.pi * hz * t))
        s *= np.minimum(1, t / 0.012) * np.clip((long + 0.12 - t) / 0.12, 0, 1) * (0.78 + 0.22 * np.exp(-t / 0.2))
        put(x, np.column_stack([s, s]) * f, at)
    desk.add("sub", x, level, 0, 0.0, 0.0, high=240, delay=False, bus="low")


def floor_(chords, level):
    """A thick floor of saws under the great chords."""
    x = np.zeros((N, 2))
    for at, long, names in chords:
        s = np.zeros((int((long + 0.15) * SR), 2)); t = np.arange(len(s)) / SR
        for i, n in enumerate(split(names)):
            hz = 440 * 2 ** ((midi(n) - 69) / 12)
            for c in (-9, -3, 4, 10):
                q = 0.5 + c / 24
                w = tone(hz * 2 ** (c / 1200), long + 0.15, "saw", c + i)
                s[:, 0] += w[:len(s)] * (1 - q); s[:, 1] += w[:len(s)] * q
        s *= (np.minimum(1, t / 0.02) * np.clip((long + 0.15 - t) / 0.15, 0, 1))[:, None]
        put(x, s, at)
    desk.add("saws", x, level, 0, 1.2, 0.2, high=1100, bus="low")


# ================= The machine room: what is seen =================
fx = np.zeros((N, 2))
if WHICH == "A":
    low_line([(0.0, 3.9, "D1", 0.22), (2.0, 1.9, "D1", 0.22)] + [(a, l, n, 0.9) for a, l, n in within(BASS)], -16.0)
    floor_(within(LOWBRASS, 4, 7), -24.0)
    put(fx, heart(0.8), 0.03, 0.60); put(fx, heart(0.9), 1.0, 0.72)
    put(fx, whoosh(0.62, 0.45, 160, 4800, 31, (-0.1, 0.9)), 3.90 - 0.62, 0.62)
    put(fx, whoosh(0.55, 0.75, 180, 4200, 32, (0.1, 1.0)), 6.42 - 0.55, 0.46)
    put(fx, boom(110, 36.7, 0.09, 0.7, 0.8, 1.8, 41), 4.0, 0.62)
    put(fx, crash(2.4, 900, 51), 4.0, 0.22)
    put(fx, crash(1.6, 1100, 52)[::-1][-int(0.8 * SR):], 3.2, 0.12)
    put(fx, cry(0.80, 1.0, 61), 6.10, 0.12)
    flame = noise(LENGTH, None, None, 71)
    flame = band(flame, 70, 620, 1) * 1.0 + band(flame, 1200, 6200, 1) * 0.30
    flick = np.abs(band(np.random.default_rng(72).normal(size=(N, 1)), None, 9, 1)[:, 0]); flick = 0.55 + 0.9 * flick / flick.max()
    near_, side_ = np.zeros(200 * int(LENGTH)), np.zeros(200 * int(LENGTH))
    for i in range(len(near_)):
        t = i / 200
        if 1.5 < t < 7.05:
            p = film.coming(t) if t < 4.0 else film.crossing(t)
            near_[i] = min(1.0, 1.9 / (0.6 + np.linalg.norm(p - film.camera(t)[0])) ** 1.25)
            side_[i] = np.clip((film.project(t, p)[0] - 0.5) * 1.5, -0.9, 0.9)
    g = np.interp(T, np.arange(len(near_)) / 200, near_); q = np.interp(T, np.arange(len(side_)) / 200, side_)
    g = band(g[:, None], None, 12, 1)[:, 0]; a_ = (q + 1) * np.pi / 4
    flame = flame / np.abs(flame).max() * (flick * g)[:, None]
    m_ = flame.mean(1)
    fx += 0.95 * np.column_stack([m_ * np.cos(a_), m_ * np.sin(a_)]) * 1.4
    desk.add("machine", fx, -14.0, 0, 1.0, 0.20, delay=False, bus="fx")
if WHICH == "B":
    low_line([(9.0, 1.8, "D1", 0.7), (11.0, 1.0, "Bb1", 0.8), (12.0, 1.4, "A1", 1.0)], -15.5)
    floor_([(12.0, 1.9, "A1 E2 A2 C#3 G3")], -23.0)
    bell_run(split("A5 F5 E5 D5 A5 E5 D5 C5"), 7.12, 0.16, fx, 0.06)
    put(fx, boom(70, 30, 0.12, 0.8, 0.15, 1.2, 42), 7.0, 0.30)
    put(fx, whoosh(0.88, 0.04, 120, 3400, 33, (-0.4, 0.4), 2.0), 7.52, 0.34)
    put(fx, boom(150, 24, 0.24, 1.3, 0.5, 2.0, 43), 8.5, 0.80)
    put(fx, tamtam(4.0, 91), 8.5, 0.20)
    put(fx, crash(1.4, 900, 53)[::-1][-int(0.46 * SR):], 8.54, 0.12)
    put(fx, braam([("D1", 1.0), ("D2", 0.9), ("A2", 0.5), ("D3", 0.45)], 1.35, 3), 9.0, 0.46)
    put(fx, boom(120, 36.7, 0.08, 0.6, 0.9, 1.8, 44), 9.0, 0.52)
    put(fx, crash(2.2, 700, 54), 9.0, 0.16)
    put(fx, braam([("Bb0", 0.9), ("Bb1", 1.0), ("F2", 0.6), ("D3", 0.4)], 0.95, 5), 11.0, 0.46)
    put(fx, boom(120, 29, 0.08, 0.6, 0.9, 1.8, 45), 11.0, 0.52)
    ring_ = band(noise(LENGTH, None, None, 73), 90, 900, 1); ring_ /= np.abs(ring_).max()
    turn_ = 0.6 + 0.4 * np.sin(2 * np.pi * np.cumsum(np.interp(T, [9, 11, 13], [1.6, 2.6, 7.0])) / SR)
    fx += ring_ * (turn_ * env([(8.9, 0), (9.6, 0.08), (11, 0.10), (12.9, 0.32), (13.05, 0.32), (13.5, 0)]))[:, None]
    put(fx, riser(2.42, 8, 220.0, 2.0), 11.0, 0.50)
    desk.add("machine", fx, -10.5, 0, 1.0, 0.16, delay=False, bus="fx")
if WHICH == "C":
    pulse = []
    for a, long, n in within(BASS, 18.5, 26.5):
        for k in range(int(round(long / 0.5))):
            pulse += [(a + k * 0.5, 0.36, n, 1.0), (a + k * 0.5 + 0.375, 0.10, n, 0.75)]
    low_line([(16.5, 2.0, "C2", 0.35)] + pulse + [(26.5, 1.9, "D1", 1.0)], -14.0)
    floor_([(15.0, 1.5, "Bb1 F2 Bb2 D3 F3")] + within(LOWBRASS, 18, 30), -22.5)
    x = fx
    put(x, boom(210, 25, 0.16, 1.7, 1.2, 2.4, 46), 15.0, 1.0)
    t = np.arange(int(4.5 * SR)) / SR
    blast = noise(4.5, None, None, 74)
    blast = band(blast, 30, 420, 1) * np.exp(-t / 0.9)[:, None] * 1.6 + band(blast, 400, 9000, 1) * (np.exp(-t / 0.10) * 1.0 + 0.16 * np.exp(-t / 0.6))[:, None]
    put(x, np.tanh(1.6 * blast / np.abs(blast).max() * 2.0), 15.0, 0.62)
    put(x, crash(3.4, 600, 55), 15.0, 0.50); put(x, crash(3.0, 850, 56)[:, ::-1], 15.01, 0.36); put(x, tamtam(6.0, 92), 15.0, 0.45)
    put(x, braam([("Bb0", 1.0), ("Bb1", 1.0), ("F2", 0.7), ("D3", 0.5)], 1.0, 7, 0.8), 15.0, 0.46)
    # Block by block: small stones that click into place, ever faster, ever higher.
    r = np.random.default_rng(81)
    grid = [midi(n) for n in split("C4 E4 G4 C5 D5 E5 G5 C6 D6 E6 G6 C7")]
    at = 16.05
    while at < 18.42:
        u_ = (at - 16.05) / 2.37
        f = 440 * 2 ** ((grid[int(np.clip(u_ * 8 + r.integers(0, 4), 0, 11))] - 69) / 12)
        t = np.arange(int(0.16 * SR)) / SR
        s = (np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 2.76 * t)) * np.exp(-t / 0.022) + 0.7 * r.normal(size=len(t)) * np.exp(-t / 0.0022)
        p_ = r.uniform(0.15, 0.85)
        put(x, np.column_stack([s * (1 - p_), s * p_]), at, (0.055 + 0.05 * u_) * r.uniform(0.6, 1.0))
        at += r.uniform(0.6, 1.4) * (0.135 - 0.100 * u_)
    put(x, riser(1.5, 9, 261.6, 1.0), 17.0, 0.38)
    put(x, crash(2.4, 900, 57)[::-1][-int(1.35 * SR):], 17.15, 0.30)
    put(x, boom(150, 36.7, 0.10, 0.85, 1.0, 2.0, 47), 18.5, 0.85); put(x, crash(3.0, 800, 58), 18.5, 0.42); put(x, whoosh(0.16, 0.9, 200, 6200, 35, (0, 0), 1.2), 18.34, 0.46)
    put(x, cry(1.05, 0.94, 62), 18.62, 0.12)
    bell_run(split("F5 A5 C6 F6 A6 C7 F7"), 20.5, 0.045, x, 0.12); bell_run(split("C6 G6 E6 C7"), 21.5, 0.125, x, 0.045)
    put(x, crash(2.0, 1200, 59), 20.5, 0.14); put(x, crash(2.6, 850, 60), 22.5, 0.26); bell_run(split("D6 G6 B6 D7"), 22.5, 0.0625, x, 0.06)
    put(x, crash(2.6, 900, 61)[::-1][-int(1.3 * SR):], 25.2, 0.30); put(x, riser(1.4, 10, 220.0, 1.0), 25.1, 0.25)
    put(x, boom(170, 36.7, 0.13, 1.3, 1.1, 2.2, 48), 26.5, 0.95); put(x, crash(3.6, 700, 62), 26.5, 0.44); put(x, tamtam(5.0, 93), 26.5, 0.24)
    put(x, whoosh(0.35, 1.0, 220, 7500, 36, (0, 0), 1.4), 26.35, 0.50)
    bell_run(split("D6 A6 F#6 D7 A6 D7"), 27.0, 0.23, x, 0.045)
    desk.add("machine", x, -8.5, 0, 1.0, 0.20, delay=False, bus="fx")

# ================= The busses =================
B = desk.bus
if "strings" in B:
    B["strings"] = air_(shelf(bell(B["strings"], 420, -2.0, 0.8), 3500, 2.5), 0.10)
if "brass" in B:
    B["brass"] = air_(bell(bell(B["brass"], 330, -2.5, 0.8), 2400, 2.5, 0.8), 0.07)
if "choir" in B:
    B["choir"] = air_(bell(shelf(band(B["choir"], 150, None, 1), 3000, 3.0), 450, -2.0, 0.8), 0.12)
if "drums" in B:
    # Hit together: the same drums once more, pressed hard, underneath.
    B["drums"] = B["drums"] + 0.45 * squeeze(B["drums"], -30, 6, 0.004, 0.12) * db(6)
dry = sum(B.values())
y = dry + wash(shelf(desk.wet, 5000, 2.0), HALL) * 0.95
np.save(f"raw_{WHICH}.npy", band(y, 24, None, 2).astype(np.float32))
print(WHICH, round(time.process_time()), "s ", " ".join(f"{k}:{10 * np.log10((v ** 2).mean() + 1e-12):.0f}" for k, v in B.items()))
