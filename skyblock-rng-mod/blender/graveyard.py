"""The set of the Revenant film: a scaffold with a guillotine on an old graveyard, a ruined chapel with light in its
windows, dead trees, a moon behind drifting clouds and mist on the ground. One picture for every camera of the film.
"""
import json
import sys

from PIL import Image

from blocks import *

# The film's own measures, see RevenantAnimation.
DECK = 1.0
POST = 5.4
BENCH = 1.45
NECK = BENCH + 0.125
HOLE = 0.27

SHOTS = {
    # The whole place, from low beside the path.
    "wide": Shot((0.35, 3.15, 0.0), -24, -7, 25.5, (160.0, 92.0), 11.5, sharp=(0, 2.4, 0.2), stop=0.11),
    # Up the posts to the blade.
    "up": Shot((0.05, 4.2, 0.1), -30, -33, 33.0, (160.0, 92.0), 6.2, sharp=(0, 4.4, 0.1), stop=0.05),
    # The lunette, close.
    "cut": Shot((0.05, 1.75, 0.3), -31, 9, 60.0, (160.0, 96.0), 6.5, sharp=(0, 1.6, 0.3), stop=0.075),
    # From the path in front of the steps.
    "low": Shot((0.15, 0.62, 3.0), -13, 5, 58.0, (160.0, 106.0), 6.0, sharp=(0.1, 0.4, 2.8), stop=0.10),
}

MOON = np.array([0.13, 0.33, -1.0])
MOON = MOON / np.linalg.norm(MOON)
LAMPS = []


def textures():
    reset()
    return {
        "plank": skin("plank", planks(3, 0x1E130B, 0x3E2918, 0x5E4229), 0.72, spec=0.35),
        "plank2": skin("plank2", planks(9, 0x2A1C10, 0x5A3F25, 0x7E5C38), 0.72, spec=0.35),
        "board": skin("board", grain(3, 0x24170E, 0x4A321E, 0x6E4E32), 0.62, spec=0.45),
        "board2": skin("board2", grain(8, 0x2C1E12, 0x5C4228, 0x82603C), 0.62, spec=0.45),
        "stock": skin("stock", planks(12, 0x2A1C10, 0x5A3F25, 0x7E5C38, False), 0.68, spec=0.4),
        "log": skin("log", log(5, 0x20150D, 0x46301D, 0x6A4C30), 0.7, spec=0.35),
        "rings": skin("rings", rings(6, 0x2B1C10, 0x5E4328, 0x86643F), 0.8),
        "dead": skin("dead", log(15, 0x191614, 0x35302C, 0x57504A), 0.95),
        "brick": skin("brick", bricks(21, 0x26282C, 0x55585E, 0x7E828A, cracks=1), 0.8),
        "mossy": skin("mossy", bricks(22, 0x26282C, 0x55585E, 0x7E828A, moss=0.32, cracks=2), 0.85),
        "crack": skin("crack", bricks(23, 0x222428, 0x4C4F55, 0x747880, cracks=5), 0.8),
        "cobble": skin("cobble", cobble(24, 0x1E2022, 0x4A4D50, 0x70747A, moss=0.18), 0.88, 0.9),
        "dark": skin("dark", bricks(25, 0x121216, 0x2A2A32, 0x44444E, cracks=2), 0.7),
        "slate": skin("slate", slates(26, 0x0E1016, 0x262A36, 0x424858), 0.45, spec=0.5),
        "grass": skin("grass", speckled(31, 0x1C2612, 0x36441F, 0x566030), 0.95, 0.9, edge=0),
        "grass2": skin("grass2", speckled(32, 0x2A2A14, 0x47472A, 0x6A663C), 0.95, 0.9, edge=0),
        "earth": skin("earth", speckled(33, 0x1C130C, 0x3E2C1C, 0x5C4530), 0.95, 0.9),
        "path": skin("path", cobble(34, 0x241C14, 0x4C4034, 0x72644F), 0.75, 0.9, spec=0.5),
        "iron": skin("iron", steel(41, 0x0C0D10, 0x1E2026, 0x3A3E48), 0.38, 0.3, metal=0.8),
        "amber": skin("amber", glass(51, 0xB04A08, 0xF08A20, 0xFFD070), 0.3, 0.0, glow=1.9, edge=0),
        "flame": skin("flame", np.full((16, 16, 3), rgb(0xFFB850), np.float32), 1.0, 0.0, glow=26.0, edge=0),
        "wax": skin("wax", speckled(52, 0xA89878, 0xD8C8A4, 0xF0E6CC, 0.4), 0.5, 0.0, edge=0),
        "tuft": [skin("tuft%d" % i, tuft(60 + i, (0x33401F, 0x55542E, 0x6E633C, 0x27301A)), 0.95, 0.0, edge=0) for i in range(4)],
        "bone": skin("bone", speckled(53, 0x7C7868, 0xB8B29C, 0xD8D4C0, 0.6), 0.8, 0.3),
    }


def height(x, z):
    """The lie of the land, in half blocks: flat around the scaffold and along the path, hills further out."""
    far = max(0.0, math.hypot(x * 0.95, z + 2) - 8.5)
    h = 0.18 * far + 0.9 * math.sin(x * 0.37 + 1.3) * math.cos(z * 0.31) * smooth(far / 6)
    if z < -9 and 2 < x < 19:
        h *= 0.25
    return max(0.0, round(h * 2) / 2)


def ground(b, m):
    rng = RNG(7)
    # The path comes from the camera to the steps and goes on, past the scaffold, to the chapel.
    def on_path(x, z):
        if z > 2.4:
            return abs(x - 0.25 * math.sin(z * 0.5)) < 1.25
        way = 3.4 + 5.0 * smooth((-z - 1) / 12)
        return z < -1.5 and abs(x - way) < 1.1
    for i in range(-34, 34):
        for k in range(-40, 12):
            x, z = i + 0.5, k + 0.5
            h = height(x, z)
            near = math.hypot(x, z) < 13
            # Close to the camera the ground is laid in quarters, each a little higher or lower.
            n = 2 if near else 1
            for a in range(n):
                for c in range(n):
                    x0, z0 = i + a / n, k + c / n
                    road = on_path(x0 + 0.5 / n, z0 + 0.5 / n)
                    pick = rng.uniform()
                    mat = m["path"] if road and pick < 0.9 else m["earth"] if pick < 0.13 else m["grass2"] if pick < 0.34 else m["grass"]
                    lift = rng.choice([0.0, 0.0, 0.03, 0.06]) if near else 0.0
                    if road:
                        lift = -0.04 + rng.uniform(0, 0.035)
                    b.box((x0, h - 1.2, z0), (x0 + 1 / n, h + lift, z0 + 1 / n), mat if near else mat,
                          shift=((x0 * 1.0) % 1, (z0 * 1.0) % 1), faces=("+y", "+z", "-x", "+x"))
    # Grass, thick at the foot of everything, none on the path.
    for _ in range(3400):
        r = 2.0 + 17 * rng.uniform() ** 0.8
        a = rng.uniform(0, TAU)
        x, z = math.cos(a) * r, math.sin(a) * r - 1.0
        if on_path(x, z) or (abs(x) < 2.3 and -3.0 < z < 2.5) or z > 7.5 or z < -26 or (z > 3.2 and abs(x) < 2.9):
            continue
        s = rng.uniform(0.35, 0.8)
        y = height(math.floor(x) + 0.5, math.floor(z) + 0.5)
        mat = m["tuft"][int(rng.integers(0, 4))]
        t = rng.uniform(0, math.pi)
        for q in (0, math.pi / 2):
            dx, dz = math.cos(t + q) * s * 0.5, math.sin(t + q) * s * 0.5
            b.quad([(x - dx, y, z - dz), (x + dx, y, z + dz), (x + dx, y + s, z + dz), (x - dx, y + s, z - dz)],
                   [(0, 0), (1, 0), (1, 1), (0, 1)], mat, rng.uniform(0.6, 1.2))


def candle(b, m, x, y, z, tall=0.16, energy=5.0):
    b.box((x - 0.035, y, z - 0.035), (x + 0.035, y + tall, z + 0.035), m["wax"], shade=1.0)
    b.box((x - 0.018, y + tall + 0.015, z - 0.018), (x + 0.018, y + tall + 0.085, z + 0.018), m["flame"], shade=1.0)
    lamp((x, y + tall + 0.12, z), energy, (1.0, 0.58, 0.22), 0.03)
    LAMPS.append(((x, y + tall + 0.06, z), 0.006, (1.0, 0.45, 0.14), 0.05))


def grave(b, m, x, z, tall, kind, lean=0.0, spin=0.0, candles=0):
    rng = RNG(int(abs(x * 100 + z * 7)))
    y = height(math.floor(x) + 0.5, math.floor(z) + 0.5)
    stone = m[("brick", "mossy", "cobble", "crack")[kind]]
    one, two = turned((x, y, z), lean, "z"), turned((x, y, z), spin, "y")
    turn = lambda p: two(one(p))
    w = (0.42, 0.40, 0.5, 0.36)[kind]
    b.box((x - w - 0.1, y - 0.2, z - 0.2), (x + w + 0.1, y + 0.14, z + 0.2), stone, turn=turn)
    if kind == 1:
        # A cross on a foot.
        b.box((x - 0.11, y + 0.14, z - 0.1), (x + 0.11, y + tall + 0.45, z + 0.1), stone, turn=turn)
        b.box((x - 0.4, y + tall - 0.12, z - 0.09), (x + 0.4, y + tall + 0.12, z + 0.09), stone, turn=turn)
    else:
        b.box((x - w, y + 0.14, z - 0.11), (x + w, y + tall, z + 0.11), stone, turn=turn)
        b.box((x - w + 0.12, y + tall, z - 0.11), (x + w - 0.12, y + tall + 0.12, z + 0.11), stone, turn=turn)
        # Its letters: two lines nobody can read any more.
        for line in range(2):
            b.box((x - w * 0.55, y + tall * 0.66 - line * 0.14, z + 0.108), (x + w * (0.5 - 0.3 * line), y + tall * 0.66 + 0.05 - line * 0.14, z + 0.114),
                  m["dark"], turn=turn)
    # The mound, sunk in places.
    for i in range(4):
        for k in range(8):
            h = 0.10 + 0.07 * math.sin((i + 0.5) / 4 * math.pi) + rng.uniform(-0.03, 0.03)
            b.box((x - 0.4 + i * 0.2, y - 0.1, z + 0.3 + k * 0.2), (x - 0.2 + i * 0.2, y + h, z + 0.5 + k * 0.2), m["earth"], turn=two)
    for i in range(candles):
        candle(b, m, x - 0.25 + 0.27 * i + rng.uniform(-0.05, 0.05), y + 0.05, z + 0.42 + rng.uniform(-0.08, 0.08), rng.uniform(0.10, 0.22))


def tree(b, m, x, z, tall, seed):
    """A dead tree of blocks that get thinner with every fork."""
    rng = RNG(seed)
    y = height(math.floor(x) + 0.5, math.floor(z) + 0.5) - 0.2

    def grow(p, direction, length, width, depth):
        n = max(3, int(length / (width * 1.6)))
        p = np.array(p, float)
        d = np.array(direction, float)
        for i in range(n):
            w = width * (1 - 0.4 * i / n) / 2
            q = p + d * length / n
            lo, hi = np.minimum(p, q) - w * np.array([1, 0.5, 1]), np.maximum(p, q) + w * np.array([1, 0.5, 1])
            b.box(tuple(lo), tuple(hi), m["dead"])
            # A branch leaves on the way, a little up from the last, on another side.
            if depth and i >= n * (0.4 if depth == 3 else 0.3) and i % max(1, n // 4) == 0:
                a = turn[0]
                turn[0] += 2.4 + rng.uniform(-0.5, 0.5)
                out = np.array([math.cos(a), rng.uniform(0.35, 0.95), math.sin(a)])
                grow(q, out / np.linalg.norm(out), length * rng.uniform(0.42, 0.62), width * 0.5, depth - 1)
            p = q
            d = d + rng.normal(0, 0.10, 3) + np.array([0, 0.06, 0])
            d /= np.linalg.norm(d)

    turn = [rng.uniform(0, TAU)]
    grow((x, y, z), (rng.uniform(-0.12, 0.12), 1, rng.uniform(-0.12, 0.12)), tall * 1.7, tall * 0.15, 3)
    for a in np.linspace(0, TAU, 5)[:-1]:
        b.box((x + math.cos(a) * 0.3 - 0.2, y, z + math.sin(a) * 0.3 - 0.2), (x + math.cos(a) * 0.3 + 0.2, y + 0.55, z + math.sin(a) * 0.3 + 0.2), m["dead"])


def fence(b, m, x0, x1, z, seed):
    rng = RNG(seed)
    x = x0
    while x < x1:
        y = height(math.floor(x) + 0.5, math.floor(z) + 0.5)
        if round(x - x0, 2) % 3 < 0.2:
            b.box((x - 0.2, y - 0.3, z - 0.2), (x + 0.2, y + 1.55, z + 0.2), m["brick"])
            b.box((x - 0.27, y + 1.55, z - 0.27), (x + 0.27, y + 1.72, z + 0.27), m["dark"])
        elif rng.uniform() > 0.10:
            lean = turned((x, y, z), rng.normal(0, 2.4), "z")
            b.box((x - 0.022, y, z - 0.022), (x + 0.022, y + 1.5, z + 0.022), m["iron"], turn=lean)
            b.box((x - 0.045, y + 1.38, z - 0.045), (x + 0.045, y + 1.46, z + 0.045), m["iron"], turn=lean)
        for rail in (0.35, 1.2):
            b.box((x - 0.1, y + rail, z - 0.018), (x + 0.12, y + rail + 0.045, z + 0.018), m["iron"])
        x += 0.2


def chapel(m):
    """Ten blocks wide, with a gable, a rose window, and beside it a tower that lost its top."""
    b = Builder(5)
    rng = RNG(12)
    ox, oz = 4, -28

    def wall(x, y, z):
        r = rng.uniform()
        return m["brick"] if r < 0.55 else m["mossy"] if r < 0.55 + 0.32 * max(0.2, 1 - y / 9) else m["crack"]
    depth, width, side = 13, 9, 6
    windows = set()
    front = oz + depth
    for z in range(oz, front):
        for x in range(width):
            for y in range(-1, side + 5):
                edge = x in (0, width - 1) or z in (oz, front - 1)
                roof = side + min(x, width - 1 - x)
                if y >= side and (y > roof or z not in (oz, front - 1)):
                    continue
                if not edge:
                    continue
                # The door, windows with pointed heads, the rose over the door, buttresses between.
                if z == front - 1:
                    if abs(x - 4) <= 1 and y < 3 or x == 4 and y == 3:
                        continue
                    if (abs(x - 4), abs(y - 6)) in ((0, 0), (1, 0), (0, 1)):
                        windows.add((x + ox, y, z))
                        continue
                    if x in (1, 7) and 2 <= y <= 4:
                        windows.add((x + ox, y, z))
                        continue
                elif x in (0, width - 1) and (z - oz) % 3 == 1 and 2 <= y <= 4:
                    windows.add((x + ox, y, z))
                    continue
                b.cell(x + ox, y, z, wall(x, y, z))
    for (x, y, z) in windows:
        b.box((x, y, z + 0.4), (x + 1, y + 1, z + 0.6), m["amber"], shade=rng.uniform(0.8, 1.15), shift=(0, 0))
    b.box((ox + 3, 0, front - 0.9), (ox + 6, 4, front - 0.8), m["amber"], shade=0.55, shift=(0, 0), faces=("+z",))
    # The door stands ajar.
    for i in range(3):
        b.box((ox + 3 + i * 0.5, 0, front - 0.45), (ox + 3.46 + i * 0.5, 3, front - 0.3), m["plank"])
    for z in range(oz, front + 1, 3):
        for x in (ox - 0.55, ox + width - 0.05):
            b.box((x, 0, z - 0.4), (x + 0.6, 4.6, z + 0.4), m["cobble"])
    # The roof in steps, with holes.
    for z in range(oz - 1, front + 1):
        for x in range(-1, width + 1):
            y = side + min(x, width - 1 - x) + 1
            if rng.uniform() < 0.05 and oz < z < front - 1:
                continue
            for half in (0, 0.5):
                left = x < width / 2
                x0 = ox + x + half
                rise = (half if left else 0.5 - half) if x != 4 else 0.5
                b.box((x0, y - 1 + rise, z), (x0 + 0.5, y - 0.4 + rise, z + 1), m["slate"], faces=FACES)
    b.box((ox + 4.4, side + 5.1, front - 0.2), (ox + 4.6, side + 6.8, front), m["iron"])
    b.box((ox + 4.0, side + 6.0, front - 0.2), (ox + 5.0, side + 6.2, front), m["iron"])
    # The tower.
    tx, tz, w = ox + width, front - 6, 5
    for y in range(-1, 19):
        for x in range(w):
            for z in range(w):
                if x not in (0, w - 1) and z not in (0, w - 1):
                    continue
                broken = 13.5 + 3.2 * math.sin(x * 1.1 + 0.4) - 1.0 * z + rng.uniform(-0.8, 0.8)
                if y > broken:
                    continue
                if z == w - 1 and x == 2 and y in (4, 5, 10, 11) or x == 0 and z == 2 and y in (10, 11):
                    if y < 6:
                        b.box((tx + x, y, tz + z + 0.4), (tx + x + 1, y + 1, tz + z + 0.6), m["amber"], shift=(0, 0))
                    continue
                b.cell(tx + x, y, tz + z, wall(x, y, z))
    for y in (7, 13):
        b.box((tx - 0.2, y, tz - 0.2), (tx + w + 0.2, y + 0.3, tz + w + 0.2), m["dark"]) if y < 9 else None
    # What fell off it.
    for _ in range(26):
        x, z, s = tx + rng.uniform(-2, w + 2), tz + w + rng.uniform(0, 3.2), rng.uniform(0.25, 0.7)
        y = height(math.floor(x) + 0.5, math.floor(z) + 0.5)
        b.box((x, y - 0.1, z), (x + s, y + s * 0.8, z + s), m["crack"], turn=turned((x, y, z), rng.uniform(0, 90)))
    b.object("Chapel")
    for z in (front - 3.0, front - 8.0):
        lamp((ox + 4.5, 3.2, z), 320, (1.0, 0.56, 0.2), 0.4)
    lamp((ox + 4.5, 1.7, front + 0.6), 90, (1.0, 0.56, 0.2), 0.5)
    lamp((tx + 2.5, 4.8, tz + 2.5), 60, (1.0, 0.56, 0.2), 0.3)
    LAMPS.append(((ox + 4.5, 5.0, front + 0.2), 0.10, (1.0, 0.42, 0.13), 1.6))
    LAMPS.append(((ox + 4.5, 1.8, front + 0.8), 0.06, (1.0, 0.42, 0.13), 1.0))
    LAMPS.append(((tx + 2.5, 5.0, front - 0.6), 0.03, (1.0, 0.42, 0.13), 0.8))


def scaffold(m):
    """The stage of the execution, plank by plank, on beams, with steps to the path."""
    b = Builder(6)
    rng = RNG(3)
    x = -2.3
    while x < 2.3 - 0.01:
        w = 0.23
        b.box((x + 0.006, DECK - 0.12, -3.0 + rng.uniform(-0.06, 0.06)), (x + w - 0.006, DECK + rng.uniform(-0.012, 0.012), 1.9 + rng.uniform(-0.05, 0.05)),
              m["board2"] if rng.uniform() < 0.4 else m["board"])
        x += w
    for x in (-2.2, 2.0):
        for z in (-2.9, -0.7, 1.6):
            b.box((x, -0.2, z), (x + 0.22, DECK - 0.12, z + 0.22), m["log"], m["rings"])
        b.box((x + 0.02, DECK - 0.32, -2.9), (x + 0.2, DECK - 0.12, 1.8), m["log"])
    b.box((-2.2, DECK - 0.34, 1.62), (2.2, DECK - 0.12, 1.8), m["log"])
    # Boards down to the ground, not all of them as long as they were.
    x = -2.05
    while x < 2.0:
        w = rng.uniform(0.17, 0.25)
        b.box((x + 0.008, rng.choice([-0.1, -0.1, 0.0, 0.12, 0.24]), 1.60), (x + w - 0.008, DECK - 0.2, 1.64 + rng.uniform(0, 0.03)), m["board2"] if rng.uniform() < 0.3 else m["board"])
        x += w
    # Steps, worn in the middle.
    for i in range(3):
        y = DECK - (i + 1) * 0.25
        for k in range(8):
            wear = 0.02 * math.sin((k + 0.5) / 8 * math.pi)
            b.box((-0.96 + k * 0.24, y - 0.09, 1.9 + i * 0.3), (-0.96 + k * 0.24 + 0.23, y - wear, 1.9 + i * 0.3 + 0.32), m["board2"] if k % 3 else m["board"])
        for x in (-1.04, 0.96):
            b.box((x, -0.1, 1.9 + i * 0.3), (x + 0.08, y - 0.02, 2.2 + i * 0.3), m["log"])
    # A basket nobody will need, and a bucket.
    for i in range(10):
        a, c = i / 10 * TAU, (i + 1) / 10 * TAU
        r = 0.3
        px, pz = -1.55, 1.05
        b.box((px + math.cos(a) * r - 0.07, DECK, pz + math.sin(a) * r - 0.07), (px + math.cos(a) * r + 0.07, DECK + 0.36, pz + math.sin(a) * r + 0.07), m["board2"])
    for x, z, tall in ((-1.12, 1.30, 0.26), (-1.02, 1.52, 0.15), (-0.88, 1.36, 0.20), (1.35, 1.38, 0.22), (1.52, 1.22, 0.13)):
        candle(b, m, x, DECK, z, tall, 9.0)
    lantern(b, m, 1.62, 0.02, 2.75, 30)
    b.object("Scaffold")


def lantern(b, m, x, y, z, energy):
    b.box((x - 0.15, y, z - 0.15), (x + 0.15, y + 0.06, z + 0.15), m["iron"], shade=1.0)
    b.box((x - 0.15, y + 0.40, z - 0.15), (x + 0.15, y + 0.48, z + 0.15), m["iron"], shade=1.0)
    b.box((x - 0.08, y + 0.48, z - 0.08), (x + 0.08, y + 0.54, z + 0.08), m["iron"], shade=1.0)
    for dx in (-0.14, 0.12):
        for dz in (-0.14, 0.12):
            b.box((x + dx, y + 0.06, z + dz), (x + dx + 0.02, y + 0.40, z + dz + 0.02), m["iron"])
    b.box((x - 0.06, y + 0.07, z - 0.06), (x + 0.06, y + 0.25, z + 0.06), m["flame"], shade=1.0)
    lamp((x, y + 0.24, z), energy, (1.0, 0.60, 0.24), 0.06)
    LAMPS.append(((x, y + 0.2, z), 0.018, (1.0, 0.45, 0.14), 0.09))


def guillotine(m):
    """The posts with their groove, the beam, the lunette and the bench. The blade and the rope belong to the film."""
    b = Builder(8)
    for s in (-1, 1):
        def x(a, c):
            return (min(s * a, s * c), max(s * a, s * c))
        for (a, c, z0, z1) in ((0.62, 0.90, -0.17, 0.02), (0.70, 0.90, 0.02, 0.10), (0.62, 0.90, 0.10, 0.16)):
            lo, hi = x(a, c)
            y = DECK
            while y < POST:
                top = min(POST, y + 1)
                b.box((lo, y, z0), (hi, top, z1), m["log"], m["rings"], shade=1.0, shift=(0, 0))
                y = top
        lo, hi = x(0.58, 0.94)
        for y in (DECK, 2.9, 5.0):
            b.box((lo, y, -0.2), (hi, y + 0.12, 0.19), m["iron"], shade=1.0)
        # A brace to the deck.
        for i in range(8):
            f = i / 8
            lo, hi = x(0.9 + 0.62 * (1 - f), 0.9 + 0.62 * (1 - f) + 0.16)
            b.box((lo - 0.05, DECK + 0.95 * f, -0.09), (hi + 0.05, DECK + 0.95 * f + 0.16, 0.09), m["log"])
        # A lantern on a hook.
        lo, hi = x(1.0, 1.30)
        mid = s * 1.18
        b.box((min(s * 0.9, s * 1.3), 5.05, -0.03), (max(s * 0.9, s * 1.3), 5.1, 0.03), m["iron"])
        b.box((mid - 0.012, 4.85, -0.012), (mid + 0.012, 5.05, 0.012), m["iron"])
        b.box((mid - 0.14, 4.78, -0.14), (mid + 0.14, 4.86, 0.14), m["iron"])
        b.box((mid - 0.14, 4.38, -0.14), (mid + 0.14, 4.43, 0.14), m["iron"])
        for dx in (-0.13, 0.11):
            for dz in (-0.13, 0.11):
                b.box((mid + dx, 4.43, dz), (mid + dx + 0.02, 4.78, dz + 0.02), m["iron"])
        b.box((mid - 0.06, 4.45, -0.06), (mid + 0.06, 4.62, 0.06), m["flame"], shade=1.0)
        lamp((mid, 4.6, 0.0), 46, (1.0, 0.60, 0.24), 0.07)
        LAMPS.append(((mid, 4.6, 0.0), 0.030, (1.0, 0.45, 0.14), 0.10))
    b.box((-1.12, POST, -0.24), (1.12, POST + 0.42, 0.24), m["log"], m["rings"])
    b.box((-0.98, POST + 0.42, -0.15), (0.98, POST + 0.52, 0.15), m["plank2"])
    # The lunette with a round hole, cut in steps.
    step = 0.055
    for i in range(int(round(1.24 / step))):
        x0 = -0.62 + i * step
        mid = x0 + step / 2
        r = math.sqrt(max(0.0, HOLE * HOLE - mid * mid)) if abs(mid) < HOLE else 0.0
        r = round(r / step) * step
        b.box((x0, DECK, -0.09), (x0 + step + 0.001, NECK - r, 0.09), m["stock"], shade=1.0, shift=((x0 + 1) % 1, 0))
        b.box((x0, NECK + r, -0.09), (x0 + step + 0.001, NECK + 0.62, 0.09), m["stock"], shade=0.94, shift=((x0 + 1) % 1, 0.25))
    for y in (DECK + 0.06, NECK + 0.5):
        b.box((-0.62, y, 0.085), (0.62, y + 0.06, 0.105), m["iron"], shade=1.0)
    # The cleat.
    b.box((0.90, 2.02, -0.02), (0.96, 2.18, 0.12), m["iron"], shade=1.0)
    b.object("Guillotine", index=1)
    b = Builder(9)
    b.box((-0.34, BENCH - 0.12, -2.6), (0.34, BENCH, -0.1), m["board2"])
    for z in (-2.5, -0.6):
        for x in (-0.3, 0.2):
            b.box((x, DECK, z), (x + 0.1, BENCH - 0.12, z + 0.1), m["log"])
    b.object("Bench")


def build():
    LAMPS.clear()
    m = textures()
    b = Builder(1)
    ground(b, m)
    b.object("Ground")
    b = Builder(2)
    for x, z, tall, kind, lean, spin, candles in (
            (-4.3, -2.9, 1.15, 1, 4, 8, 0), (-6.6, -1.2, 1.0, 0, -7, 14, 3), (-3.3, -6.2, 1.0, 3, 3, -6, 2), (-7.9, -5.2, 1.2, 1, -5, 10, 0),
            (5.4, -2.6, 1.0, 0, 6, -12, 3), (6.9, -5.4, 1.1, 1, -3, -6, 0), (8.6, -2.0, 0.9, 2, 5, -16, 0), (-5.6, -9.4, 1.1, 0, 0, 4, 2),
            (-9.8, -8.2, 1.0, 2, -4, 6, 0), (-1.2, -9.0, 1.2, 1, 3, 0, 0), (4.3, 2.0, 0.9, 3, -5, -24, 2), (-4.9, 2.2, 0.95, 0, 6, 20, 2),
            (-2.4, -12.5, 1.0, 0, -4, 0, 0), (-8.2, -13.0, 1.1, 1, 2, 5, 0), (-12.0, -4.0, 1.0, 0, 3, 14, 0), (10.8, -6.4, 1.0, 0, -5, -14, 0)):
        grave(b, m, x, z, tall, kind, lean, spin, candles)
    tree(b, m, -9.5, -7.0, 3.2, 4)
    tree(b, m, -14.5, -14.0, 4.4, 9)
    tree(b, m, 9.8, -9.5, 3.4, 21)
    tree(b, m, -5.0, -17.0, 3.6, 33)
    tree(b, m, 20.0, -16.0, 4.6, 40)
    fence(b, m, -22, 0.4, -15.0, 2)
    fence(b, m, 16, 27, -13.0, 3)
    b.object("Graves")
    chapel(m)
    scaffold(m)
    guillotine(m)
    # The moon stands behind it all, a little to the left; the sky gives the rest.
    from cinema import sun
    # Its light comes higher and from further left than it stands: lit for the film, not for the astronomer.
    sun(tuple(blend((-0.62, 0.62, -0.75))), 2.6, (0.50, 0.67, 1.0), 1.0)
    # A big soft lamp behind the camera's left shoulder, so black stays readable.
    light(tuple(blend((-9, 6, 8))), 780, 6.0, (0.42, 0.60, 1.0), tuple(blend((0, 2.0, 0))))
    background(0.055, (0.30, 0.46, 0.85))


def sky(shot, rays):
    """The moon behind clouds, their edges lit; everything as linear light."""
    up = rays[..., 1]
    c = np.clip(rays @ MOON, -1, 1)
    angle = np.degrees(np.arccos(c))
    glow = np.exp(-angle / 7.0) * 0.75 + np.exp(-angle / 24.0) * 0.30
    base = np.array([0.0065, 0.013, 0.027]) * (1.4 - 0.7 * np.clip(up * 1.6, 0, 1))[..., None]
    base = base + np.array([0.030, 0.052, 0.070])[None, None] * np.exp(-np.clip(up, 0, 1) * 5.5)[..., None]
    out = base + np.array([0.20, 0.30, 0.42]) * glow[..., None] * 0.55
    # The moon's face, 4.4 degrees across like in a long lens.
    side = np.cross([0, 1, 0], MOON)
    side /= np.linalg.norm(side)
    over = np.cross(MOON, side)
    u, v = rays @ side / np.maximum(c, 1e-3), rays @ over / np.maximum(c, 1e-3)
    r = np.hypot(u, v) / math.tan(math.radians(4.2))
    face = np.clip((1 - r) * 40, 0, 1)
    seas = fbm(np.stack([u, v, np.zeros_like(u)], 2) * 26, 4)
    dots = fbm(np.stack([u, v, np.ones_like(u)], 2) * 90, 8, 3)
    tone = 0.92 - 0.55 * np.clip((seas - 0.45) * 3.0, 0, 1) - 0.22 * np.clip((dots - 0.6) * 4, 0, 1)
    tone = tone * np.sqrt(np.clip(1.12 - r * r, 0, 1))
    # Clouds in long banks, seen from below.
    q = rays / np.maximum(up + 0.16, 0.05)[..., None]
    p = np.stack([q[..., 0] * 0.85, q[..., 2] * 1.7, np.zeros_like(up)], 2)
    big = fbm(p * 0.75 + 3.0, 14, 6)
    toward = fbm((p + np.array([MOON[0], MOON[2] * 2, 0]) * -0.10) * 0.75 + 3.0, 14, 6)
    cover = np.clip((big - 0.47) * 3.4, 0, 1) * np.clip(up * 9 + 0.25, 0, 1)
    thin = cover * (1 - cover) * 4
    lit = np.clip((toward - big) * 5 + 0.42, 0, 1.3)
    cloud = np.array([0.012, 0.020, 0.036]) + np.array([0.34, 0.48, 0.62]) * (lit * (0.055 + 1.0 * glow))[..., None] + np.array([0.55, 0.72, 0.86]) * (thin * glow * 0.75)[..., None]
    out = out + np.array([3.1, 3.3, 3.3]) * (face * tone)[..., None]
    out = out * (1 - cover * (0.86 - 0.30 * face))[..., None] + cloud * cover[..., None]
    rng = RNG(5)
    # Stars where no cloud is.
    h, w = up.shape
    n = int(w * h / 5200)
    ys, xs = rng.integers(0, h, n), rng.integers(0, w, n)
    out[ys, xs] += (rng.uniform(0.05, 1, n) ** 3 * 0.8 * (1 - cover[ys, xs]) * np.clip(up[ys, xs] * 4, 0, 1))[:, None]
    return out


def develop(x):
    """Film stock: a soft shoulder, so lamps do not burn out flat."""
    x = np.maximum(x, 0) * 1.0
    y = np.clip((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0, 1)
    return y


def shoot(name, width, samples):
    """Renders the set for one camera and keeps the light, the distances and the cut-out as they are."""
    shot = SHOTS[name]
    shot.install(width)
    bpy.context.scene.cycles.samples = samples
    picture = render()
    away, mask, _ = measure()
    os.makedirs(os.path.join(OUT, "plates"), exist_ok=True)
    np.savez(os.path.join(OUT, "plates", name + ".npz"), picture=picture.astype(np.float16), away=np.minimum(away, 6e4).astype(np.float16), mask=mask.astype(np.float16))


def finish(name):
    """Sky, mist and the glow of the lamps in it, then the film stock: a matter of seconds, to be tried often."""
    shot = SHOTS[name]
    with np.load(os.path.join(OUT, "plates", name + ".npz")) as kept:
        picture, away, mask = (kept[k].astype(np.float32) for k in ("picture", "away", "mask"))
    h, w = away.shape
    rays = shot.rays(h, w).astype(np.float32)
    covered = np.clip(picture[..., 3:4], 0, 1)
    out = picture[..., :3] + sky(shot, rays) * (1 - covered)
    air = np.minimum(away, 70.0)
    mist = fbm((shot.eye + rays * np.minimum(air, 16)[..., None]) * np.array([0.35, 0.9, 0.35]), 3, 4)
    low = haze(shot.eye, rays, air, 0.055, 0.9) * (0.35 + 0.95 * mist)
    high = haze(shot.eye, rays, air, 0.0075, 14.0)
    toward = np.clip(rays @ MOON, 0, 1) ** 8
    veil = np.clip(1 - (1 - low) * (1 - high), 0, 1)[..., None]
    out = out * (1 - veil) + np.array([0.028, 0.047, 0.066]) * (0.65 + 2.0 * toward)[..., None] * veil
    for position, strength, tint, reach in LAMPS:
        out = out + np.array(tint) * (halo(shot.eye, rays, air, position, reach) * strength)[..., None]
    out = srgb(develop(out * 1.5))
    folder = os.path.join(OUT, "plates")
    Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8)).save(os.path.join(folder, "revenant_%s.png" % name))
    Image.fromarray((np.clip(mask, 0, 1) * 255 + 0.5).astype(np.uint8)).save(os.path.join(folder, "revenant_%s_mask.png" % name))


def bake(quick=False, names=None, width=None, samples=None):
    fresh(64, 64, 16)
    bpy.context.scene.cycles.max_bounces = 5
    build()
    for name in names or SHOTS:
        with timed("plate " + name):
            shoot(name, width or (640 if quick else 2048), samples or (24 if quick else 160))
            finish(name)


if __name__ == "__main__":
    names = [a for a in sys.argv[1:] if not a.startswith("--")]
    bake("--quick" in sys.argv, names)
