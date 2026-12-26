"""The set of the Tiki film: a lagoon in the bayou by night, mangroves and stilt torches, and the tower of masks that
comes up out of it. The tower stands on a picture of its own for the shot in which it rises; the four rows have a camera
each. Every row comes twice: by the light of the moon, and only what its own fires light, white, so the game can light it
in the colour of the masks' eyes.
"""
import sys

import tiki
from blocks import *

# The film's own measures, see TikiAnimation: a block with a mask, where the blocks stand, and the rows.
SIZE = 1.4
STEP = 1.75
FIRST = 1.15
ROW = 2.25
FRONT = 0.18
HALF = 4.1
TOP = FIRST + 4 * ROW
# The big head on top: the length of one of its pixels, and its middle.
HEAD_PIXEL = 0.165
HEAD = (0.0, TOP + 0.05 + 14 * HEAD_PIXEL, -1.35)
# Terracotta: sand, yellow, orange, red.
TERRACOTTA = ((0x5A4634, 0x9A8064, 0xC8AE8C), (0x6E4A14, 0xB9832A, 0xDDAE4C), (0x5E2A10, 0xA05426, 0xCB7A3C), (0x4E1810, 0x8F3A2A, 0xB95A44))


FEATHERS = ((0x14502A, 0x2F9E4A, 0x74D07A), (0x7A4E0C, 0xE0A82E, 0xFFE08A), (0x5A140C, 0xB8341F, 0xF07A50), (0x0E5450, 0x2AA698, 0x8AF0E0))


def at_row(row, yaw, pitch, center=(160.0, 92.0)):
    return Shot((0.0, FIRST + row * ROW + 0.80, 0.0), yaw, pitch, 34.0, center, 10.5, sharp=(0, 0, 0.1), stop=0.35)


ROWS = [at_row(0, -13, -3.0, (160.0, 98.0)), at_row(1, 12, -7.0), at_row(2, -11, -9.0), at_row(3, 9, -11.0, (160.0, 102.0))]
SHOTS = {
    # The lagoon from low over the water; the tower is a picture of its own.
    "wide": Shot((0.0, 6.6, 0.0), -9, -11.0, 9.2, (160.0, 101.0), 25.0),
}
for _i, _shot in enumerate(ROWS):
    SHOTS["row%d" % (_i + 1)] = _shot
    SHOTS["fire%d" % (_i + 1)] = _shot

MOON = np.array([0.30, 0.36, -1.0])
MOON = MOON / np.linalg.norm(MOON)
LAMPS = []
# The lamps of every row's own fires, by row; the rest of the light.
FIRES = [[], [], [], []]


def place(row, box):
    """The middle of a block in the tower."""
    return (box - 1.5) * STEP, FIRST + row * ROW + 0.06 + SIZE / 2, FRONT - SIZE * 0.375


def masks_material():
    picture, models = tiki.sheet()
    return skin("masks", picture[..., :3], 0.62, 0.35, spec=0.4, edge=0.02), models


def mask(b, mat, boxes, at, size, facing=0.0, group=None, flip=False):
    """A mask of the game's own boxes: size is the length of a pixel, facing turns it, 0 looks at the camera."""
    n = tiki.SHEET
    c, s = math.cos(facing + (math.pi if flip else 0)), math.sin(facing + (math.pi if flip else 0))

    def world(x, y, z):
        # The mask's left is the picture's right when it looks at the camera.
        x, y, z = x * size, -y * size, -z * size
        return at[0] + x * c + z * s, at[1] + y, at[2] - x * s + z * c
    for box in boxes:
        if group and box["group"] not in group:
            continue
        (x, y, z), (w, h, d), (u, v) = box["at"], box["size"], box["uv"]
        x1, y1, z1 = x + w, y + h, z + d
        faces = [((x, y1, z), (x1, y1, z), (x1, y, z), (x, y, z), u + d, v + d, w, h), ((x1, y1, z1), (x, y1, z1), (x, y, z1), (x1, y, z1), u + 2 * d + w, v + d, w, h),
                 ((x, y1, z1), (x, y1, z), (x, y, z), (x, y, z1), u, v + d, d, h), ((x1, y1, z), (x1, y1, z1), (x1, y, z1), (x1, y, z), u + d + w, v + d, d, h),
                 ((x, y, z), (x1, y, z), (x1, y, z1), (x, y, z1), u + d, v, w, d), ((x, y1, z1), (x1, y1, z1), (x1, y1, z), (x, y1, z), u + d + w, v, w, d)]
        for p0, p1, p2, p3, fu, fv, fw, fh in faces:
            uv = [(fu / n, 1 - (fv + fh) / n), ((fu + fw) / n, 1 - (fv + fh) / n), ((fu + fw) / n, 1 - fv / n), (fu / n, 1 - fv / n)]
            b.quad([world(*p0), world(*p1), world(*p2), world(*p3)], uv, mat, 1.0)



# ----- What it is built of -----

def frieze(seed, tones):
    """Carved terracotta, eight pixels high: triangles between two lines."""
    rng = RNG(seed)
    v = noise(rng) * 0.3
    art = ("########", "++++++++", "...##...", "..#++#..", ".#+  +#.", "#+    +#", "++++++++", "########")
    for y in range(16):
        for x in range(16):
            v[y, x] += {"#": -1.0, "+": 0.95, ".": -0.25, " ": 0.3}[art[y % 8][x % 8]]
    return tinted(v, *tones)


def leaves(seed, dark, mid, bright, holes=0.34):
    rng = RNG(seed)
    v = noise(rng, weights=(0.2, 0.4, 0.6))
    out = np.ones((16, 16, 4), np.float32)
    out[..., :3] = tinted(v, dark, mid, bright)
    out[..., 3] = rng.uniform(0, 1, (16, 16)) > holes
    return out


def vine(seed, tones, thick=0.5):
    rng = RNG(seed)
    out = np.zeros((16, 16, 4), np.float32)
    for x in rng.permutation(16)[:int(16 * thick)]:
        for y in range(16):
            if rng.uniform() < 0.8:
                px = (x + int(rng.integers(-1, 2))) % 16
                out[y, px, :3] = rgb(int(rng.choice(tones))) * rng.uniform(0.7, 1.15)
                out[y, px, 3] = 1
    return out


def thatch(seed):
    """Dry palm leaves that hang down in strips, torn at the end."""
    rng = RNG(seed)
    out = np.zeros((16, 16, 4), np.float32)
    for x in range(16):
        long = int(rng.integers(8, 17))
        tone = rgb(int(rng.choice((0x6E5426, 0x8E7034, 0x55401C, 0xA88A46, 0x4A5A28))))
        for y in range(long):
            out[y, x, :3] = tone * (1.05 - 0.45 * y / 16) * rng.uniform(0.85, 1.1)
            out[y, x, 3] = 1
    return out


def textures():
    reset()
    m = {
        "plank": skin("plank", planks(3, 0x24160C, 0x553820, 0x80582F), 0.6, spec=0.45),
        "plank2": skin("plank2", planks(9, 0x1A110A, 0x3E2A18, 0x5E4226), 0.6, spec=0.45),
        "log": skin("log", log(5, 0x24160C, 0x573A20, 0x86602F), 0.6, spec=0.45),
        "rings": skin("rings", rings(6, 0x3A2612, 0x86612F, 0xB78B4A), 0.75),
        "root": skin("root", log(15, 0x14110D, 0x2F271D, 0x4C4030), 0.7, spec=0.4),
        "stone": skin("stone", bricks(22, 0x1E2422, 0x46504A, 0x6E7A70, moss=0.30, cracks=2), 0.55, spec=0.5),
        "stone2": skin("stone2", cobble(24, 0x1C2220, 0x414B45, 0x66726A, moss=0.36), 0.55, 0.9, spec=0.5),
        "mud": skin("mud", speckled(33, 0x100D09, 0x241E15, 0x3A3122), 0.4, 0.9, spec=0.5),
        "grass": skin("grass", speckled(31, 0x14210F, 0x28401C, 0x44602A), 0.8, 0.9, edge=0),
        "gold": skin("gold", steel(41, 0x6E4A12, 0xB98A2C, 0xF0CC6A), 0.32, 0.4, metal=0.85),
        "bone": skin("bone", speckled(53, 0x8C8266, 0xC8BC98, 0xECE2C4, 0.6), 0.6, 0.3),
        "iron": skin("iron", steel(42, 0x14120F, 0x2C2824, 0x4A443C), 0.45, 0.3, metal=0.7),
        "coal": skin("coal", speckled(43, 0x060505, 0x15100D, 0x2C1A10), 0.9),
        "flame": skin("flame", np.full((16, 16, 3), rgb(0xFFB850), np.float32), 1.0, 0.0, glow=16.0, edge=0),
        "window": skin("window", planks(52, 0xB05008, 0xF09028, 0xFFD070), 0.4, 0.0, glow=1.6, edge=0),
        "thatch": [skin("thatch%d" % i, thatch(70 + i), 0.9, 0.0, edge=0) for i in range(3)],
        "roof": skin("roof", grain(77, 0x32260F, 0x5A4722, 0x806A36), 0.9, 0.8),
        "leaves": [skin("leaves%d" % i, leaves(80 + i, 0x0C1A0C, 0x1E3A1A, 0x3C6428), 0.7, 0.0, edge=0) for i in range(3)],
        "moss": [skin("moss%d" % i, vine(90 + i, (0x27381C, 0x3C5228, 0x55663A, 0x6A7450)), 0.95, 0.0, edge=0) for i in range(3)],
        "vine": [skin("vine%d" % i, vine(95 + i, (0x1E4A1C, 0x2F6E28, 0x4A8E34), 0.35), 0.8, 0.0, edge=0) for i in range(3)],
        "tuft": [skin("reed%d" % i, tuft(60 + i, (0x2A4A1E, 0x4A6A2C, 0x6E7A3A, 0x1E3418), 16, 9), 0.9, 0.0, edge=0) for i in range(4)],
        "lily": skin("lily", leaves(99, 0x143414, 0x2A5A24, 0x4A8A38, 0.06), 0.4, 0.3, edge=0),
        "gem": skin("gem", speckled(120, 0x0C5A54, 0x26A89A, 0x8CF0E0, 0.8), 0.15, 0.2, glow=0.25, spec=0.8),
        "feather": [skin("feather%d" % i, grain(130 + i, FEATHERS[i][0], FEATHERS[i][1], FEATHERS[i][2]), 0.7, 0.4) for i in range(4)],
        "frieze": [skin("frieze%d" % i, frieze(100 + i, TERRACOTTA[i]), 0.55, 0.9, spec=0.45) for i in range(4)],
        "clay": [skin("clay%d" % i, speckled(110 + i, *TERRACOTTA[i], 0.6), 0.6, 0.5, spec=0.4) for i in range(4)],
    }
    return m


def sheetlet(b, a, c, mat, shade=1.0, across=1.0):
    """A hanging picture between two upper corners: thatch, moss, vines. Down is c[3]."""
    (x0, y0, z0), (x1, y1, z1, drop) = a, c
    wide = math.hypot(x1 - x0, z1 - z0) * across
    b.quad([(x0, y0 - drop, z0), (x1, y1 - drop, z1), (x1, y1, z1), (x0, y0, z0)], [(0, 1 - drop * across), (wide, 1 - drop * across), (wide, 1), (0, 1)], mat, shade)


def hidden(obj):
    """Stands there for its shadow only."""
    obj.visible_camera = False
    obj.visible_glossy = False


def fire_lamp(row, position, energy, size=0.18):
    obj = lamp(position, energy, (1, 1, 1), size)
    FIRES[row].append(obj)
    return obj


# ----- The tower -----

def bowl(b, m, x, y, z, s=1.0):
    """A bowl for fire on a bracket."""
    b.box((x - 0.30 * s, y + 0.10 * s, z - 0.30 * s), (x + 0.30 * s, y + 0.30 * s, z + 0.30 * s), m["iron"], shade=1.0)
    b.box((x - 0.38 * s, y + 0.28 * s, z - 0.38 * s), (x + 0.38 * s, y + 0.38 * s, z + 0.38 * s), m["gold"], shade=1.0)
    b.box((x - 0.18 * s, y - 0.02 * s, z - 0.18 * s), (x + 0.18 * s, y + 0.12 * s, z + 0.18 * s), m["gold"], shade=0.8)
    b.box((x - 0.30 * s, y + 0.36 * s, z - 0.30 * s), (x + 0.30 * s, y + 0.42 * s, z + 0.30 * s), m["coal"], shade=1.0)


BOWL_X, BOWL_Z = HALF + 0.72, 0.30


def bowls(row):
    """Where the fire of a row burns."""
    return [(s * BOWL_X, FIRST + row * ROW + 0.78, BOWL_Z) for s in (-1, 1)]


def tower(m):
    rng = RNG(4)
    b = Builder(11)
    masks_, models = masks_material()
    # The foot: old stone in steps, half under water.
    b.box((-5.2, -3.5, -4.6), (5.2, 0.32, 0.95), m["stone2"])
    b.box((-4.75, 0.32, -4.4), (4.75, FIRST - 0.34, 0.55), m["stone"])
    for x in np.arange(-4.6, 4.6, 0.92):
        b.box((x + 0.08, 0.40, 0.50), (x + 0.84, FIRST - 0.44, 0.62), m["clay"][int(rng.integers(0, 4))])
    for row in range(4):
        y0 = FIRST + row * ROW
        # The floor: planks on beams whose ends look out.
        b.box((-HALF - 0.25, y0 - 0.16, -3.8), (HALF + 0.25, y0 + 0.06, 0.02), m["plank"], turn=None)
        b.box((-HALF - 0.45, y0 - 0.30, -3.9), (HALF + 0.45, y0 - 0.15, 0.10), m["log"], m["rings"])
        for x in np.arange(-HALF + 0.2, HALF, 0.86):
            b.box((x - 0.12, y0 - 0.15, 0.0), (x + 0.12, y0 + 0.05, 0.16), m["rings"])
        # A plate of gold with a stone in the middle of every roof.
        if row < 4:
            top = y0 + ROW
            b.box((-0.72, top - 0.66, 0.05), (0.72, top - 0.20, 0.15), m["gold"], shade=0.95)
            b.box((-0.52, top - 0.74, 0.08), (0.52, top - 0.12, 0.20), m["gold"], shade=1.1)
            b.box((-0.20, top - 0.60, 0.18), (0.20, top - 0.26, 0.27), m["gem"], shade=1.0)
            for s in (-1, 1):
                b.box((s * 0.40 - 0.07, top - 0.52, 0.18), (s * 0.40 + 0.07, top - 0.34, 0.24), m["clay"][3], shade=1.2)
        # The back wall of the shelf, darker planks, and what is behind it.
        b.box((-HALF, y0 + 0.06, -3.7), (HALF, y0 + ROW - 0.34, -1.30), m["plank2"])
        # Posts with gold bands.
        for s in (-1, 1):
            lo, hi = sorted((s * (HALF - 0.42), s * (HALF + 0.12)))
            b.box((lo, y0 + 0.06, -1.32), (hi, y0 + ROW - 0.14, 0.05), m["log"], shade=1.0)
            for y in (0.12, 1.38):
                b.box((lo - 0.05, y0 + y, -1.36), (hi + 0.05, y0 + y + 0.10, 0.11), m["gold"], shade=0.9)
            # Teeth of bone on the post.
            for y in (0.42, 0.72, 1.02):
                b.box((lo + 0.10, y0 + y, 0.05), (hi - 0.10, y0 + y + 0.16, 0.15), m["bone"])
        # The terracotta over the masks: lime, yellow, orange, red.
        b.box((-HALF - 0.12, y0 + 1.60, -1.4), (HALF + 0.12, y0 + ROW - 0.15, 0.06), m["frieze"][row], shift=(0, 0), shade=1.15)
        b.box((-HALF - 0.18, y0 + 1.52, -1.4), (HALF + 0.18, y0 + 1.60, 0.05), m["gold"], shade=0.75)
        # Palm leaves hang from both ends of every roof.
        for s in (-1, 1):
            x0, x1 = s * (HALF + 0.1), s * (HALF + 1.35)
            for layer in range(3):
                z = 0.05 - layer * 0.7
                lo, hi = sorted((x0, x1))
                b.box((lo, y0 + ROW - 0.30 - 0.03 * layer, z - 0.75), (hi, y0 + ROW - 0.22 - 0.03 * layer, z + 0.12), m["roof"])
                sheetlet(b, (lo, y0 + ROW - 0.26, z + 0.12), (hi, y0 + ROW - 0.26, z + 0.12, 0.55), m["thatch"][(row + layer) % 3])
            sheetlet(b, (x1, y0 + ROW - 0.26, 0.17), (x1, y0 + ROW - 0.26, -2.0, 0.55), m["thatch"][row % 3], 0.8)
        # Brackets with bowls of fire.
        for x, y, z in bowls(row):
            s = 1 if x > 0 else -1
            lo, hi = sorted((s * (HALF - 0.1), x))
            b.box((lo, y - 0.62, z - 0.55), (hi, y - 0.50, z - 0.35), m["log"])
            b.box((x - 0.09, y - 0.62, z - 0.54), (x + 0.09, y - 0.02, z - 0.36), m["log"])
            b.box((x - 0.09, y - 0.14, z - 0.54), (x + 0.09, y - 0.02, z + 0.1), m["log"])
            bowl(b, m, x, y - 0.40, z)
        # Vines and moss.
        for _ in range(9):
            x = rng.uniform(-HALF - 0.2, HALF)
            w, drop = rng.uniform(0.3, 0.8), rng.uniform(0.16, 0.42)
            sheetlet(b, (x, y0 - 0.16, 0.115), (min(x + w, HALF + 0.4), y0 - 0.16, 0.115, drop), m[str(rng.choice(["moss", "vine"]))][int(rng.integers(0, 3))])
        for s in (-1, 1):
            x = s * (HALF + 0.14)
            sheetlet(b, (x, y0 + ROW - 0.4, -0.2), (x, y0 + ROW - 0.4, -1.2, 1.5), m["vine"][row % 3])
    # The platform on top, with tusks at its corners.
    b.box((-HALF - 0.5, TOP - 0.34, -4.0), (HALF + 0.5, TOP - 0.10, 0.16), m["log"], m["rings"])
    b.box((-HALF - 0.3, TOP - 0.10, -3.9), (HALF + 0.3, TOP + 0.04, 0.10), m["plank"])
    for i, x in enumerate(np.arange(-HALF, HALF + 0.1, 0.63)):
        if abs(x) > 2.2:
            b.box((x - 0.16, TOP + 0.04, -0.12), (x + 0.16, TOP + 0.42 + 0.12 * (i % 2), 0.08), m["frieze"][3], shift=(0, 0))
    for s in (-1, 1):
        x, y, z = s * (HALF + 0.3), TOP - 0.2, 0.0
        for i, (w, h, out) in enumerate(((0.26, 0.55, 0.32), (0.23, 0.55, 0.26), (0.19, 0.5, 0.16), (0.14, 0.45, 0.04), (0.09, 0.4, -0.08))):
            x += s * out
            b.box((x - w, y, z - w), (x + w, y + h, z + w), m["bone"])
            y += h * 0.92
    # Fans of feathers and crossed spears at both sides of the rows.
    for s in (-1, 1):
        for level, tall in ((TOP - 0.1, 2.3), (FIRST + 2 * ROW - 0.1, 1.5)):
            for i in range(7):
                tilt = -s * (12 + i * 13)
                x, z = s * (HALF + 0.35), -0.75 - 0.05 * i
                long = tall * (1.0 - 0.07 * abs(i - 2))
                spin = turned((x, level, z), tilt, "z")
                b.box((x - 0.15, level, z), (x + 0.15, level + long, z + 0.05), m["feather"][(i + (level > 6)) % 4], turn=spin, shade=1.0)
                b.box((x - 0.05, level, z + 0.04), (x + 0.05, level + long * 0.86, z + 0.08), m["bone"], turn=spin, shade=0.9)
        for k, tilt in enumerate((-s * 24, -s * 38)):
            x, y, z = s * (HALF + 0.2), FIRST + 0.4 + k * 0.5, -1.5
            spin = turned((x, y, z), tilt, "z")
            b.box((x - 0.05, y, z - 0.05), (x + 0.05, y + 5.2, z + 0.05), m["log"], turn=spin)
            b.box((x - 0.13, y + 5.1, z - 0.04), (x + 0.13, y + 5.5, z + 0.04), m["bone"], turn=spin)
            b.box((x - 0.07, y + 5.5, z - 0.04), (x + 0.07, y + 5.8, z + 0.04), m["bone"], turn=spin)
    # A pole of old masks on each side, their eyes gone out.
    for s in (-1, 1):
        x, z = s * (HALF + 2.35), -0.9
        b.box((x - 0.35, -3.5, z - 0.35), (x + 0.35, 6.6, z + 0.35), m["log"])
        for i, name in enumerate(("tongue", "angry", "bird", "laughing") if s < 0 else ("laughing", "bird", "angry", "tongue")):
            mask(b, masks_, models[name], (x, 1.05 + i * 1.5, z), 1.42 / 16, -s * 0.22, group=("wood", "jaw"))
        b.box((x - 0.8, 6.25, z - 0.8), (x + 0.8, 6.42, z + 0.8), m["roof"])
        for a, c in (((x - 0.85, 6.42, z + 0.82), (x + 0.85, 6.42, z + 0.82, 0.5)), ((x - s * 0.85, 6.42, z + 0.82), (x - s * 0.85, 6.42, z - 0.8, 0.5))):
            sheetlet(b, a, c, m["thatch"][1])
    obj = b.object("Tower", index=1)
    # The blocks and the head belong to the film; here they only throw their shadows.
    b = Builder(12)
    for row in range(4):
        for box in range(4):
            x, y, z = place(row, box)
            h = SIZE / 2
            b.box((x - h, y - h, z - h * 0.75), (x + h, y + h, z + h * 0.75), m["plank"])
    hidden(b.object("Blocks"))
    b = Builder(13)
    mask(b, masks_, models["chief"], HEAD, HEAD_PIXEL)
    hidden(b.object("Head"))
    for row in range(4):
        for x, y, z in bowls(row):
            fire_lamp(row, (x * 0.97, y + 0.55, z + 0.45), 80, 0.22)
        # What the eyes of its masks throw back onto the wood.
        for box in range(4):
            x, y, z = place(row, box)
            fire_lamp(row, (x * 1.05, y + 0.15, z + 1.9), 34, 0.4)
    return obj


# ----- The lagoon -----

def water():
    mat = material("Water", Base_Color=(0.004, 0.016, 0.016), Roughness=0.045, Specular_IOR_Level=0.6)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    where = new("ShaderNodeNewGeometry")
    stretch = new("ShaderNodeMapping")
    stretch.inputs["Scale"].default_value = (0.55, 1.5, 1.0)
    link(where.outputs["Position"], stretch.inputs[0])
    waves = new("ShaderNodeTexNoise")
    waves.inputs["Scale"].default_value = 1.4
    waves.inputs["Detail"].default_value = 4
    link(stretch.outputs[0], waves.inputs["Vector"])
    bump = new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.16
    bump.inputs["Distance"].default_value = 0.10
    link(waves.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], tree.nodes["Principled BSDF"].inputs["Normal"])
    b = Builder(3)
    b.quad([(-80, 0, 30), (80, 0, 30), (80, 0, -90), (-80, 0, -90)], [(0, 0)] * 4, mat)
    b.object("Water")


def torch(b, m, x, z, tall=2.2, energy=70, floor=-1.0):
    """A torch on a pole in the water."""
    b.box((x - 0.09, floor, z - 0.09), (x + 0.09, tall, z + 0.09), m["log"])
    b.box((x - 0.17, tall - 0.1, z - 0.17), (x + 0.17, tall + 0.16, z + 0.17), m["iron"])
    b.box((x - 0.10, tall + 0.16, z - 0.10), (x + 0.10, tall + 0.44, z + 0.10), m["flame"], shade=1.0)
    lamp((x, tall + 0.5, z), energy, (1.0, 0.52, 0.18), 0.12)
    LAMPS.append(((x, tall + 0.32, z), 0.032, (1.0, 0.42, 0.12), 0.18))


def mangrove(b, m, x, z, tall, seed, crown=1.0):
    """A tree on stilts of roots, its crown full of moss."""
    rng = RNG(seed)
    w = 0.34 * tall / 7
    foot = 1.3 + 0.12 * tall
    lean = rng.normal(0, 0.05, 2)
    for i in range(7):
        a = TAU * i / 7 + rng.uniform(-0.3, 0.3)
        far = rng.uniform(1.0, 1.9) * tall / 7
        for k in range(6):
            f0, f1 = k / 6, (k + 1) / 6
            r0, r1 = far * (1 - f0 ** 2.2), far * (1 - f1 ** 2.2)
            px, pz = x + math.cos(a) * (r0 + r1) / 2, z + math.sin(a) * (r0 + r1) / 2
            s = 0.10 + 0.05 * f0
            b.box((px - s - 0.05, foot * f0 - 0.3, pz - s - 0.05), (px + s + 0.05, foot * f1 + 0.06, pz + s + 0.05), m["root"])
    steps = int(tall / 0.9)
    for i in range(steps):
        y = foot - 0.2 + i * 0.9
        cx, cz = x + lean[0] * i * 0.9, z + lean[1] * i * 0.9
        ww = w * (1.15 - 0.45 * i / steps)
        b.box((cx - ww, y, cz - ww), (cx + ww, y + 0.95, cz + ww), m["root"])
    top = foot + tall * 0.95
    cx, cz = x + lean[0] * tall, z + lean[1] * tall
    for i in range(int(16 * crown)):
        a, far = rng.uniform(0, TAU), (rng.uniform() ** 0.6) * 2.9 * tall / 7 * crown
        px, pz, py = cx + math.cos(a) * far, cz + math.sin(a) * far, top + rng.uniform(-1.1, 1.2) - 0.22 * far
        sx, sy, sz = rng.uniform(0.8, 1.6) * tall / 7, rng.uniform(0.4, 0.8), rng.uniform(0.8, 1.6) * tall / 7
        mat = m["leaves"][int(rng.integers(0, 3))]
        b.box((px - sx, py - sy, pz - sz), (px + sx, py + sy, pz + sz), mat)
        b.box((px - sx * 0.7, py - sy * 0.7, pz - sz * 0.7), (px + sx * 0.7, py + sy * 0.7, pz + sz * 0.7), mat, shade=0.5)
        for _ in range(3):
            qx, qz = px + rng.uniform(-sx, sx), pz + rng.uniform(-sz, sz)
            t, wide, drop = rng.uniform(0, math.pi), rng.uniform(0.3, 0.7), rng.uniform(0.6, 2.4)
            dx, dz = math.cos(t) * wide / 2, math.sin(t) * wide / 2
            sheetlet(b, (qx - dx, py - sy + 0.05, qz - dz), (qx + dx, py - sy + 0.05, qz + dz, drop), m["moss"][int(rng.integers(0, 3))], rng.uniform(0.6, 1.1))


def hut(b, m, x, z, seed, facing=1):
    """A fisher's hut on stilts with light in its window."""
    rng = RNG(seed)
    for dx in (-1.4, 1.4):
        for dz in (-1.2, 1.2):
            b.box((x + dx - 0.12, -1, z + dz - 0.12), (x + dx + 0.12, 1.7, z + dz + 0.12), m["log"])
    b.box((x - 2.1, 1.6, z - 1.6), (x + 2.1, 1.78, z + 2.2), m["plank"])
    b.box((x - 1.5, 1.78, z - 1.3), (x + 1.5, 3.6, z + 1.3), m["plank2"])
    b.box((x - 0.95, 2.35, z + 1.28), (x - 0.25, 3.05, z + 1.33), m["window"], shade=1.0)
    b.box((x + 0.35, 1.78, z + 1.28), (x + 1.0, 3.15, z + 1.33), m["window"], shade=0.55)
    for i in range(5):
        w = 2.2 - i * 0.42
        b.box((x - w, 3.55 + i * 0.36, z - w * 0.85), (x + w, 3.98 + i * 0.36, z + w * 0.85), m["roof"])
        sheetlet(b, (x - w, 3.62 + i * 0.36, z + w * 0.86), (x + w, 3.62 + i * 0.36, z + w * 0.86, 0.32), m["thatch"][i % 3])
    lamp((x - 0.2, 2.7, z + 2.0), 46, (1.0, 0.55, 0.20), 0.3)
    LAMPS.append(((x - 0.4, 2.7, z + 1.5), 0.030, (1.0, 0.42, 0.12), 0.4))


def lagoon(m):
    b = Builder(21)
    rng = RNG(22)
    # The far bank, and islands of mud.
    for i in range(-46, 46):
        for k in range(-40, -14):
            x, z = i + 0.5, k + 0.5
            edge = -20 - 5 * fbm(np.array([[x * 0.12, 0.0, 1.0]]), 31, 3)[0] + 0.0022 * x * x * 0
            if z < edge:
                h = round(min(2.4, (edge - z) * 0.16) * 4) / 4 + rng.choice([0, 0, 0.25])
                b.box((i, -1, k), (i + 1, h + 0.2, k + 1), m["mud"], m["grass"], shift=(0, 0))
    for x, z, r in ((-9.5, -5.0, 1.8), (10.5, -7.0, 2.1), (-15.0, -11.0, 2.6), (16.0, -13.5, 2.4)):
        for _ in range(int(16 * r)):
            a, far = rng.uniform(0, TAU), r * rng.uniform() ** 0.5
            px, pz, s = x + math.cos(a) * far, z + math.sin(a) * far, rng.uniform(0.3, 0.7)
            b.box((px - s, -0.6, pz - s), (px + s, 0.10 + 0.22 * (1 - far / r) + rng.uniform(0, 0.12), pz + s), m["mud"], m["grass"])
    b.object("Banks")
    b = Builder(23)
    for i, (x, z, tall, crown) in enumerate(((-9.5, -5.0, 7.6, 1.0), (10.8, -7.0, 8.4, 1.0), (-15.0, -11.5, 9.0, 1.1), (16.4, -14.0, 9.6, 1.1), (-21.0, -21.0, 9.5, 1.2),
                                              (-13.0, -24.0, 8.0, 1.2), (-5.0, -26.0, 8.6, 1.3), (4.0, -27.0, 7.6, 1.2), (12.0, -25.0, 9.0, 1.2), (23.0, -23.0, 10.0, 1.2),
                                              (31.0, -26.0, 10.0, 1.3), (-31.0, -26.0, 10.5, 1.3))):
        mangrove(b, m, x, z, tall, 200 + i, crown)
    b.object("Trees")
    b = Builder(24)
    hut(b, m, -19.0, -15.5, 1)
    hut(b, m, 21.5, -18.0, 2)
    for x, z, tall in ((-7.6, 2.6, 1.7), (8.0, 1.6, 1.9), (-12.5, -2.0, 2.0), (13.0, -3.6, 2.1), (-8.4, -9.5, 2.2), (9.0, -12.0, 2.2), (-3.5, -16.0, 2.0), (5.5, -18.0, 2.0)):
        torch(b, m, x, z, tall)
    # A plank path between the torches on the right.
    for i in range(9):
        z = -4.2 - i * 1.55
        b.box((12.0 + 0.4 * math.sin(i * 0.9), 0.42, z), (13.4 + 0.4 * math.sin(i * 0.9), 0.54, z + 1.4), m["plank"], turn=turned((12.7, 0.5, z), rng.uniform(-3, 3)))
        for dx in (0.05, 1.25):
            b.box((12.0 + dx + 0.4 * math.sin(i * 0.9), -1, z + 0.2), (12.12 + dx + 0.4 * math.sin(i * 0.9), 0.75, z + 0.32), m["log"])
    # Water lilies and reeds.
    for _ in range(150):
        x, z = rng.uniform(-17, 17), rng.uniform(-13, 8)
        if abs(x) < 7.5 and z < 2.6 or abs(x) < 2.2:
            continue
        s = rng.uniform(0.16, 0.42)
        t = turned((x, 0, z), rng.uniform(0, 90))
        b.box((x - s, 0.005, z - s), (x + s, 0.03, z + s), m["lily"], turn=t)
        if rng.uniform() < 0.16:
            b.box((x - 0.07, 0.03, z - 0.07), (x + 0.07, 0.15, z + 0.07), m["bone"], turn=t)
    for _ in range(420):
        side = rng.choice([-1, 1])
        x, z = side * rng.uniform(7.6, 19), rng.uniform(-13, 4)
        if fbm(np.array([[x * 0.35, 0.0, z * 0.35]]), 61, 2)[0] < 0.52:
            continue
        s, t = rng.uniform(0.6, 1.5), rng.uniform(0, math.pi)
        for q in (0, math.pi / 2):
            dx, dz = math.cos(t + q) * s * 0.4, math.sin(t + q) * s * 0.4
            b.quad([(x - dx, -0.05, z - dz), (x + dx, -0.05, z + dz), (x + dx, s, z + dz), (x - dx, s, z - dz)], [(0, 0), (1, 0), (1, 1), (0, 1)],
                   m["tuft"][int(rng.integers(0, 4))], rng.uniform(0.6, 1.1))
    b.object("Things")
    water()


def moonlight():
    from cinema import sun
    out = [sun(tuple(blend((0.55, 0.62, -0.62))), 2.0, (0.42, 0.78, 1.0), 1.0),
           light(tuple(blend((-9, 7, 12))), 1500, 7.0, (0.34, 0.62, 1.0), tuple(blend((0, 5.0, 0))))]
    background(0.05, (0.16, 0.46, 0.62))
    return out


def fires(lit, color=(1.0, 0.50, 0.17), gain=1.0):
    """Lights the bowls of these rows, or none."""
    for row, lamps in enumerate(FIRES):
        for obj in lamps:
            obj.hide_render = row not in lit
            obj.data.color = color
            obj.data["full"] = obj.data.get("full", obj.data.energy)
            obj.data.energy = obj.data["full"] * gain


def only_fires(on):
    """Puts out everything but the bowls, for the pictures that only hold their light."""
    from blocks import _materials
    own = {obj.name for lamps in FIRES for obj in lamps}
    for obj in bpy.context.scene.objects:
        if obj.type == "LIGHT" and obj.name not in own:
            obj.hide_render = on
    for name in ("flame", "window"):
        shader = _materials[name].node_tree.nodes["Principled BSDF"]
        shader.inputs["Emission Strength"].default_value = 0.0 if on else {"flame": 16.0, "window": 1.6}[name]
    background(0.0 if on else 0.05, (0.16, 0.46, 0.62))


def build(with_tower=True, with_lagoon=True):
    LAMPS.clear()
    for lamps in FIRES:
        lamps.clear()
    m = textures()
    if with_lagoon:
        lagoon(m)
    if with_tower:
        tower(m)
    moonlight()
    fires([])


# ----- Air and film -----

def sky(rays):
    """A big moon over the swamp, thin clouds, stars; teal at the edge of the world, violet above."""
    up = rays[..., 1]
    c = np.clip(rays @ MOON, -1, 1)
    angle = np.degrees(np.arccos(c))
    glow = np.exp(-angle / 6.0) * 0.8 + np.exp(-angle / 22.0) * 0.32
    f = np.clip(up * 1.7, 0, 1)[..., None]
    base = np.array([0.006, 0.026, 0.032]) * (1 - f) + np.array([0.012, 0.010, 0.036]) * f
    base = base + np.array([0.012, 0.062, 0.062]) * np.exp(-np.clip(up, 0, 1) * 6.0)[..., None]
    out = base + np.array([0.16, 0.34, 0.40]) * glow[..., None] * 0.5
    side = np.cross([0, 1, 0], MOON)
    side /= np.linalg.norm(side)
    over = np.cross(MOON, side)
    u, v = rays @ side / np.maximum(c, 1e-3), rays @ over / np.maximum(c, 1e-3)
    r = np.hypot(u, v) / math.tan(math.radians(4.6))
    face = np.clip((1 - r) * 40, 0, 1)
    seas = fbm(np.stack([u, v, np.zeros_like(u)], 2) * 24, 14)
    tone = (0.94 - 0.5 * np.clip((seas - 0.45) * 3.0, 0, 1)) * np.sqrt(np.clip(1.12 - r * r, 0, 1))
    q = rays / np.maximum(up + 0.16, 0.05)[..., None]
    p = np.stack([q[..., 0] * 0.8, q[..., 2] * 1.8, np.zeros_like(up)], 2)
    big = fbm(p * 0.8 + 5.0, 19, 6)
    cover = np.clip((big - 0.52) * 3.2, 0, 1) * np.clip(up * 9 + 0.2, 0, 1)
    thin = cover * (1 - cover) * 4
    cloud = np.array([0.010, 0.022, 0.034]) + np.array([0.30, 0.52, 0.60]) * (0.05 + 0.8 * glow)[..., None] * 0.6 + np.array([0.5, 0.75, 0.82]) * (thin * glow * 0.7)[..., None]
    out = out + np.array([1.15, 1.30, 1.22]) * (face * tone)[..., None]
    out = out * (1 - cover * (0.82 - 0.30 * face))[..., None] + cloud * cover[..., None]
    rng = RNG(6)
    h, w = up.shape
    n = int(w * h / 4200)
    ys, xs = rng.integers(0, h, n), rng.integers(0, w, n)
    out[ys, xs] += (rng.uniform(0.05, 1, n) ** 3 * 0.8 * (1 - cover[ys, xs]) * np.clip(up[ys, xs] * 4, 0, 1))[:, None]
    return out


# The colour of the damp air by night.
AIR = np.array([0.022, 0.046, 0.074])


def air(shot, rays, away):
    """The mist over the water, and what moon and torches light in it."""
    mist = fbm((shot.eye + rays * np.minimum(away, 26)[..., None]) * np.array([0.22, 0.8, 0.22]), 3, 4)
    low = haze(shot.eye, rays, away, 0.030, 1.1) * (0.35 + 0.95 * mist)
    high = haze(shot.eye, rays, away, 0.0085, 16.0)
    toward = np.clip(rays @ MOON, 0, 1) ** 8
    veil = np.clip(1 - (1 - low) * (1 - high), 0, 1)[..., None]
    light_ = AIR * (0.65 + 1.8 * toward)[..., None] * veil
    for position, strength, tint, reach in LAMPS:
        light_ = light_ + np.array(tint) * (halo(shot.eye, rays, away, position, reach) * strength)[..., None]
    return veil, light_


def finish(name):
    shot = SHOTS[name]
    picture, away, _ = kept("tiki", name)
    h, w = away.shape
    if name.startswith("fire"):
        # Only light: grey, added to the plate below it in any colour, with the glow of its bowls in the air.
        rays = shot.rays(h, w).astype(np.float32)
        near = 1 / soften(1 / np.clip(away, 0.5, 70), w / 900)
        light_ = picture[..., :3].mean(axis=2)
        for x, y, z in bowls(int(name[4:]) - 1):
            light_ = light_ + halo(shot.eye, rays, near, (x, y + 0.25, z), 0.22) * 0.030
        value = srgb(develop(light_ * 1.6))
        keep("tiki", name, np.repeat(value[..., None], 3, axis=2))
        return
    rays = shot.rays(h, w).astype(np.float32)
    covered = np.clip(picture[..., 3:4], 0, 1)
    near = soften(1 / np.clip(away, 0.5, 70), w / 900)
    front, back = (air(shot, rays, v) for v in (1 / near, np.full_like(away, 70.0)))
    out = picture[..., :3] * (1 - front[0]) + front[1] * covered + (defocus(sky(rays), shot.softness() * 0.5 * w / (STAGE[0] * REACH)) * (1 - back[0]) + back[1]) * (1 - covered)
    keep("tiki", name, srgb(develop(calm(lift(out, 0.020, (1.0, 0.85, 1.5)) * 1.7))))


def bake_tower(width, samples):
    """The tower alone, as the wide shot sees it: by moonlight, and what all its fires light."""
    fresh(64, 64, 16)
    bpy.context.scene.cycles.max_bounces = 5
    build(with_lagoon=False)
    shot = SHOTS["wide"]
    shot.install(width)
    bpy.context.scene.cycles.samples = samples
    clean("tower")
    clean("tower_fire")
    picture = render()
    # In front of it lies the air of the lagoon.
    alpha = np.clip(picture[..., 3:4], 0, 1)
    body = calm(picture[..., :3]) * 0.80 + AIR * 0.20 * alpha
    save("tower", 0, np.concatenate([srgb(develop(np.where(alpha > 1e-3, body / np.maximum(alpha, 1e-3), 0) * 1.7)) * alpha, alpha], axis=2))
    only_fires(True)
    fires(range(4), (1, 1, 1))
    picture = render()
    value = srgb(develop(picture[..., :3].mean(axis=2) * 1.6))
    # White, as strong as the light.
    save("tower_fire", 0, np.repeat(value[..., None], 4, axis=2))


def bake(quick=False, names=None, width=None, samples=None):
    names = names or list(SHOTS) + ["tower"]
    if "tower" in names:
        with timed("tower"):
            bake_tower(width or (640 if quick else 2048), samples or (24 if quick else 96))
    for tall in (False, True):
        wanted = [n for n in names if n != "tower" and (n != "wide") == tall]
        if not wanted:
            continue
        fresh(64, 64, 16)
        bpy.context.scene.cycles.max_bounces = 5
        build(with_tower=tall)
        for name in wanted:
            with timed("plate " + name):
                row = int(name[-1]) - 1 if tall else -1
                if name.startswith("fire"):
                    only_fires(True)
                    fires([row], (1, 1, 1))
                    shoot("tiki", name, SHOTS[name], width or (480 if quick else 1024), samples or (24 if quick else 96))
                else:
                    # The rows below burn already.
                    only_fires(False)
                    fires(range(row))
                    shoot("tiki", name, SHOTS[name], width or (640 if quick else 2048), samples or (24 if quick else 96))
                finish(name)


def preview(path, width=1400):
    """All masks side by side, to look at while carving."""
    fresh(64, 64, 24)
    reset()
    mat, models = masks_material()
    b = Builder(1)
    for i, name in enumerate(("angry", "laughing", "tongue", "bird")):
        mask(b, mat, models[name], ((i - 1.5) * 1.75 - 1.6, 0, 0), SIZE / 16, 0.35 - 0.1 * i)
    mask(b, mat, models["angry"], (3.4 - 9.6, 0, 0), SIZE / 16, 0.3, flip=True)
    mask(b, mat, models["chief"], (4.7, 0.2, 0), 0.115, -0.25)
    b.object()
    background(0.35, (0.5, 0.6, 1.0))
    light(tuple(blend((-6, 7, 8))), 1200, 3.0, (1, 0.9, 0.75), tuple(blend((0, 0, 0))))
    Shot((0, 0.25, 0), 0, 6, 21.0, (160, 90), 16.0).install(width)
    picture = render()
    Image.fromarray((srgb(develop(picture[..., :3])) * 255).astype(np.uint8)).save(path)


if __name__ == "__main__":
    if "--masks" in sys.argv:
        preview(sys.argv[-1])
    else:
        bake("--quick" in sys.argv, [a for a in sys.argv[1:] if not a.startswith("--")])
