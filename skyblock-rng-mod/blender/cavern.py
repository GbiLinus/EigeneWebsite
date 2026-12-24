"""The set of the Scatha film: a hall of the hollows full of glowing crystals, seen out of an old mine tunnel, with wet
ground and a shaft of light through a hole in the roof. One picture for every camera of the film, and what flies through
it: the bullet, and the walls as they rush past it.
"""
import sys

from blocks import *

# The film's own measures, see ScathaAnimation: the marksman's eye, and where the head is when the last bullet comes.
EYE = (0.35, 1.62, 15.0)
HEAD = (-0.68, 0.98, -5.7)


def looking(eye, target, zoom, center, sharp=None, stop=0.0):
    """A Shot given by where the camera stands."""
    x, y, z = (e - t for e, t in zip(eye, target))
    d = math.sqrt(x * x + y * y + z * z)
    return Shot(target, round(math.degrees(math.atan2(x, z)), 3), round(math.degrees(math.asin(y / d)), 3), zoom, center, round(d, 4), sharp or target, stop)


SHOTS = {
    # On the ground of the hall, the Scatha comes out of the dark.
    "lair": looking((-1.35, 0.50, -7.4), (0.1, 1.15, -15.5), 45.0, (160.0, 100.0), (0, 0.5, -13.5), 0.32),
    # Through the scope, from the end of the tunnel.
    "scope": looking(EYE, (-0.07, 0.725, -11.0), 48.0, (160.0, 90.0), (0, 0.6, -10.5), 1.6),
    # Beside the bullet: everything far away, only lights.
    "flight": looking((3.3, 1.25, -3.2), (-3.2, 1.75, -9.4), 26.0, (160.0, 96.0), (2.15, 1.3, -4.3), 0.15),
    # Before the head.
    "head": looking((1.40, 0.70, -2.0), (-0.62, 1.02, -5.7), 56.0, (160.0, 102.0), HEAD, 0.20),
}

VIOLET, MAGENTA, CYAN, SAPPHIRE, AMBER = (0.42, 0.16, 1.0), (1.0, 0.14, 0.72), (0.08, 0.62, 1.0), (0.12, 0.42, 1.0), (1.0, 0.46, 0.08)
LAMPS = []


def textures():
    reset()
    return {
        "stone": skin("stone", speckled(3, 0x33363E, 0x50545E, 0x6E737E), 0.55, spec=0.5),
        "stone2": skin("stone2", speckled(7, 0x2C3038, 0x474C57, 0x656B78, 0.8), 0.5, spec=0.5),
        "hard": skin("hard", slates(11, 0x23262E, 0x3B404B, 0x5A6070), 0.45, spec=0.55),
        "tuff": skin("tuff", speckled(5, 0x2E3432, 0x4A514D, 0x68706A), 0.6, spec=0.45),
        "cobble": skin("cobble", cobble(24, 0x22242A, 0x474B54, 0x6A6F7A), 0.5, 0.9, spec=0.5),
        "gravel": skin("gravel", speckled(31, 0x2A2A30, 0x4C4A50, 0x747078, 1.2), 0.65, 0.9, spec=0.45),
        "log": skin("log", log(5, 0x20150D, 0x46301D, 0x6A4C30), 0.7, spec=0.35),
        "rings": skin("rings", rings(6, 0x2B1C10, 0x5E4328, 0x86643F), 0.8),
        "plank": skin("plank", planks(9, 0x2A1C10, 0x5A3F25, 0x7E5C38), 0.7, spec=0.35),
        "iron": skin("iron", steel(41, 0x1A1C22, 0x363A44, 0x646B78), 0.4, 0.3, metal=0.8),
        "flame": skin("flame", speckled(51, 0xFFB040, 0xFFD070, 0xFFF0B0), glow=9.0),
    }


# ----- The rock -----

def cavity(x, y, z):
    """Above 0 where there is air: the mine tunnel, the hall behind it, the narrow end the Scatha comes from."""
    hall = np.clip((-1.5 - z) / 5.0, 0, 1) * np.clip((z + 25.0) / 6.0, 0, 1)
    hall = hall * hall * (3 - 2 * hall)
    rough = fbm(np.stack([x * 0.42, y * 0.5, z * 0.42], -1), 5, 4) - 0.5
    fine = fbm(np.stack([x * 1.3, y * 1.3, z * 1.3], -1), 6, 2) - 0.5
    w = 2.55 + 3.6 * hall + 3.2 * rough * (0.25 + hall) + 0.9 * fine
    h = 3.5 + 4.3 * hall + 3.0 * rough * (0.2 + hall) + 0.8 * fine
    # A flat tunnel with a round roof.
    return 1 - np.maximum(np.abs(x) / w, 0) ** 2.6 - np.maximum(y / h, 0) ** 2.6


def rock(b, m):
    xs, ys, zs = np.arange(-10, 10), np.arange(0, 11), np.arange(-33, 18)
    gx, gy, gz = np.meshgrid(xs + 0.5, ys + 0.5, zs + 0.5, indexing="ij")
    open_ = cavity(gx, gy, gz) > 0
    # The hole in the roof.
    open_ |= (np.hypot(gx - 1.5, gz + 13.5) < 1.6) & (gy > 5)
    open_[:, :, 0] = False
    solid = np.pad(~open_, 1, constant_values=True)
    near = np.zeros_like(open_)
    for axis in range(3):
        for step in (-1, 1):
            near |= ~np.roll(solid, step, axis)[1:-1, 1:-1, 1:-1]
    kind = fbm(np.stack([gx * 0.35, gy * 0.35, gz * 0.35], -1), 12, 3)
    rng = RNG(8)
    names = ["hard", "stone2", "stone", "stone", "tuff", "cobble"]
    for i, j, k in zip(*np.nonzero(near & ~open_)):
        pick = int(np.clip((kind[i, j, k] + rng.uniform(-0.12, 0.12)) * 6, 0, 5))
        b.cell(int(xs[i]), int(ys[j]), int(zs[k]), m[names[pick]])
    for x in xs:
        for z in zs:
            f = float(fbm(np.array([[x * 0.4, 0.0, z * 0.4]]), 15, 3)[0]) + rng.uniform(-0.1, 0.1)
            b.cell(int(x), -1, int(z), m["gravel" if f > 0.56 else "stone2" if f > 0.44 else "cobble"])
    return open_


def rubble(b, m, open_):
    """Loose stones on the ground, spikes on the roof and below them."""
    rng = RNG(21)

    def air_(x, y, z):
        i, j, k = int(math.floor(x)) + 10, int(math.floor(y)), int(math.floor(z)) + 33
        return 0 <= i < 20 and 0 <= j < 11 and 0 <= k < 51 and open_[i, j, k]
    for _ in range(300):
        x, z = rng.uniform(-6, 6), rng.uniform(-24, 14)
        # Where it crawls the ground is worn.
        if abs(x - 1.05 * math.sin(0.55 * z + 0.7)) < 0.75 or not air_(x, 0.2, z) or z > 1:
            continue
        s = 0.05 + 0.16 * rng.uniform() ** 2.5
        b.box((x - s, -0.03, z - s), (x + s, s * rng.uniform(0.8, 1.7), z + s), m[str(rng.choice(["stone", "stone2", "cobble", "gravel"]))],
              turn=turned((x, 0, z), rng.uniform(0, 90)))
    for _ in range(170):
        x, z = rng.uniform(-6, 6), rng.uniform(-23, 13)
        column = [y for y in range(10) if air_(x, y + 0.5, z)]
        if not column or math.hypot(x - 1.5, z + 13.5) < 2.2 or z > -3 and abs(x) < 1.9:
            continue
        top, size = column[-1] + 1, rng.uniform(0.5, 1.15)
        if len(column) < 11 and column == list(range(column[0], column[-1] + 1)):
            spike(b, m, x, top, z, -size, rng)
            if rng.uniform() < 0.35 and abs(x - 1.05 * math.sin(0.55 * z + 0.7)) > 1.1 and column[0] == 0:
                spike(b, m, x, 0, z, size * 0.7, rng)


def spike(b, m, x, y, z, size, rng):
    mat = m[str(rng.choice(["tuff", "stone2", "hard"]))]
    spin = rng.uniform(0, 45)
    at = y
    for part, wide in ((0.30, 0.24), (0.28, 0.17), (0.24, 0.11), (0.18, 0.055)):
        w = wide * abs(size) * 1.1
        to = at + size * part * 1.5
        b.box((x - w, min(at, to), z - w), (x + w, max(at, to), z + w), mat, turn=turned((x, 0, z), spin))
        at = to


def water(z0, z1):
    """Puddles in steps of a pixel or two, black and smooth: they mirror the crystals."""
    mat = material("Water", Base_Color=(0.006, 0.008, 0.014), Roughness=0.035, Specular_IOR_Level=0.6)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    waves = new("ShaderNodeTexNoise")
    waves.inputs["Scale"].default_value = 3.0
    bump = new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.05
    bump.inputs["Distance"].default_value = 0.05
    link(waves.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], tree.nodes["Principled BSDF"].inputs["Normal"])
    step = 0.125
    b = Builder(3)
    xs, zs = np.arange(-6, 6, step), np.arange(z0, z1, step)
    gx, gz = np.meshgrid(xs, zs, indexing="ij")
    low = fbm(np.stack([gx * 0.55, gx * 0, gz * 0.55], -1), 44, 3)
    for i, k in zip(*np.nonzero(low > 0.555)):
        x, z = float(xs[i]), float(zs[k])
        b.quad([(x, 0.012, z), (x, 0.012, z + step), (x + step, 0.012, z + step), (x + step, 0.012, z)], [(0, 0)] * 4, mat)
    b.object("Water")


# ----- Crystals -----

def gem(name, color):
    """Clear stone with light in it: brighter where one looks into it, streaks along its length, smooth faces."""
    key = "gem " + name
    from blocks import _materials
    if key in _materials:
        return _materials[key]
    mat = material(key, Base_Color=tuple(0.55 * c + 0.03 for c in color), Roughness=0.10, Specular_IOR_Level=0.75, Coat_Weight=0.6, Coat_Roughness=0.04)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    shader = tree.nodes["Principled BSDF"]
    glow = new("ShaderNodeAttribute")
    glow.attribute_name = "shade"
    face = new("ShaderNodeLayerWeight")
    face.inputs[0].default_value = 0.35
    inner = new("ShaderNodeMapRange")
    inner.inputs[1].default_value, inner.inputs[2].default_value = 0.0, 1.0
    inner.inputs[3].default_value, inner.inputs[4].default_value = 1.0, 0.45
    link(face.outputs["Facing"], inner.inputs[0])
    where = new("ShaderNodeTexCoord")
    streaks = new("ShaderNodeTexNoise")
    streaks.inputs["Scale"].default_value = 5.0
    streaks.inputs["Detail"].default_value = 5
    streaks.inputs["Distortion"].default_value = 1.2
    link(where.outputs["Object"], streaks.inputs["Vector"])
    vein = new("ShaderNodeMapRange")
    vein.inputs[1].default_value, vein.inputs[2].default_value = 0.36, 0.68
    vein.inputs[3].default_value, vein.inputs[4].default_value = 0.72, 1.25
    link(streaks.outputs[0], vein.inputs[0])
    a, b_, c = (new("ShaderNodeMath") for _ in range(3))
    for node in (a, b_, c):
        node.operation = "MULTIPLY"
    link(glow.outputs["Fac"], a.inputs[0])
    link(inner.outputs[0], a.inputs[1])
    link(a.outputs[0], b_.inputs[0])
    link(vein.outputs[0], b_.inputs[1])
    link(b_.outputs[0], c.inputs[0])
    c.inputs[1].default_value = 0.62
    link(c.outputs[0], shader.inputs["Emission Strength"])
    # Its heart is nearly white.
    tint = new("ShaderNodeMix")
    tint.data_type = "RGBA"
    tint.inputs[6].default_value = (*color, 1)
    tint.inputs[7].default_value = (*(0.75 * v + 0.25 for v in color), 1)
    link(b_.outputs[0], tint.inputs[0])
    link(tint.outputs[2], shader.inputs["Emission Color"])
    _materials[key] = mat
    return mat


def crystal(b, base, way, length, radius, mat, rng):
    """Six sides and a tip that is not quite in the middle."""
    way = np.array(way, float) / np.linalg.norm(way)
    side = np.cross(way, (0.31, 0.2, 0.93) if abs(way[1]) > 0.8 else (0, 1, 0))
    side /= np.linalg.norm(side)
    over = np.cross(way, side)
    base = np.array(base, float)
    spin = rng.uniform(0, TAU)

    def ring(at, r):
        return [tuple(base + way * at + (side * math.cos(spin + TAU * i / 6) + over * math.sin(spin + TAU * i / 6)) * r * w) for i, w in enumerate(widths)]
    widths = rng.uniform(0.82, 1.15, 6)
    low, high = ring(-0.15 * length, radius * 0.86), ring(length * rng.uniform(0.66, 0.8), radius)
    tip = tuple(base + way * length + (side * rng.uniform(-0.35, 0.35) + over * rng.uniform(-0.35, 0.35)) * radius)
    for i in range(6):
        j = (i + 1) % 6
        b.quad([low[i], high[i], high[j], low[j]], [(0, 0)] * 4, mat)
        f = rng.uniform(0.30, 1.15)
        b.shades[-4:] = [1.5 * f, 0.55 * f, 0.55 * f, 1.5 * f]
        # The cap: quads with two corners in one place would confuse nobody but the shader; cut it in two.
        middle = tuple((np.array(high[i]) + np.array(high[j])) / 2)
        f = rng.uniform(0.35, 1.3)
        b.quad([high[i], tip, middle, middle], [(0, 0)] * 4, mat)
        b.shades[-4:] = [0.55 * f, 0.9 * f, 0.55 * f, 0.55 * f]
        b.quad([middle, tip, high[j], high[j]], [(0, 0)] * 4, mat)
        b.shades[-4:] = [0.55 * f, 0.9 * f, 0.55 * f, 0.55 * f]


def cluster(b, at, out, name, color, size, count, seed, energy=1.0):
    """Crystals that grow out of one spot, the biggest in the middle, and the light they give."""
    rng = RNG(seed)
    mat = gem(name, color)
    out = np.array(out, float) / np.linalg.norm(out)
    for i in range(count):
        f = i / max(1, count - 1)
        lean = rng.normal(size=3) * (0.10 + 0.50 * f)
        way = out + lean - out * (lean @ out)
        length = size * (1.0 - 0.72 * f ** 0.7) * rng.uniform(0.8, 1.15)
        spread = rng.normal(size=3) * size * 0.16 * (0.2 + f)
        spread -= out * (spread @ out)
        crystal(b, np.array(at) + spread, way, length, size * (0.15 - 0.07 * f) * rng.uniform(0.8, 1.2), mat, rng)
    where = np.array(at) + out * size * 0.75
    lamp(tuple(where), 60 * size * size * energy, tuple(0.8 * c + 0.05 for c in color), 0.35 * size)
    LAMPS.append((tuple(np.array(at) + out * size * 0.45), 0.0055 * size * energy, color, 0.22 * size))


CLUSTERS = [
    # The hall: violet on the left, cyan on the right, each with a neighbour's colour near it.
    ((-4.6, 0.0, -9.2), (0.55, 1, 0.25), "violet", VIOLET, 3.0, 11, 1.0), ((-5.0, 2.6, -13.0), (1, 0.35, 0.3), "violet", VIOLET, 2.1, 9, 1.0),
    ((4.9, 0.0, -11.4), (-0.5, 1, 0.2), "cyan", CYAN, 2.7, 11, 1.0), ((5.2, 2.9, -8.2), (-1, 0.1, 0.3), "cyan", CYAN, 1.7, 8, 1.0),
    ((-3.3, 6.0, -10.5), (0.35, -1, 0.1), "magenta", MAGENTA, 1.9, 8, 0.9), ((3.6, 0.0, -17.0), (-0.35, 1, 0.3), "magenta", MAGENTA, 2.0, 9, 0.9),
    ((-3.7, 0.0, -17.6), (0.4, 1, 0.3), "cyan", CYAN, 2.2, 10, 1.1), ((3.2, 5.4, -17.0), (-0.3, -1, 0.1), "violet", VIOLET, 2.0, 8, 0.8),
    # Far behind it.
    ((-1.9, 0.0, -24.4), (0.35, 1, 0.3), "magenta", MAGENTA, 2.6, 10, 1.2), ((2.3, 0.0, -25.2), (-0.35, 1, 0.3), "violet", VIOLET, 2.4, 9, 1.1),
    ((0.4, 4.2, -25.0), (0, -1, 0.3), "magenta", MAGENTA, 1.6, 7, 1.0),
    # Small ones along its way.
    ((-2.7, 0.0, -6.2), (0.3, 1, 0.1), "sapphire", SAPPHIRE, 0.7, 6, 1.2), ((2.5, 0.0, -14.2), (-0.2, 1, 0.1), "amber", AMBER, 0.65, 6, 1.6),
    ((-2.4, 0.0, -20.4), (0.1, 1, 0.2), "violet", VIOLET, 0.9, 6, 1.0), ((2.9, 0.0, -7.4), (-0.2, 1, 0.1), "violet", VIOLET, 0.8, 6, 1.0),
    # The mouth of the tunnel.
    ((2.6, 2.4, -0.8), (-1, 0.4, -0.2), "violet", VIOLET, 0.8, 6, 0.7), ((-2.7, 0.6, 1.6), (1, 0.5, 0.0), "cyan", CYAN, 0.6, 5, 0.7),
]


def timber(b, m, z, lantern=0):
    """A frame that holds the roof of the mine tunnel."""
    for s in (-1, 1):
        lo, hi = sorted((s * 2.0, s * 2.34))
        b.box((lo, 0, z - 0.17), (hi, 3.0, z + 0.17), m["log"], m["rings"], shade=1.0)
    b.box((-2.5, 3.0, z - 0.2), (2.5, 3.36, z + 0.2), m["log"], m["rings"], turn=turned((0, 3, z), 1.5, "z"))
    if lantern:
        x, y = lantern * 1.35, 2.35
        b.box((x - 0.012, y + 0.46, z - 0.012), (x + 0.012, 3.05, z + 0.012), m["iron"])
        hang(b, m, x, y, z)


def hang(b, m, x, y, z, energy=26):
    """A miner's lantern."""
    b.box((x - 0.14, y + 0.40, z - 0.14), (x + 0.14, y + 0.46, z + 0.14), m["iron"], shade=1.0)
    b.box((x - 0.14, y, z - 0.14), (x + 0.14, y + 0.05, z + 0.14), m["iron"], shade=1.0)
    for dx in (-0.13, 0.11):
        for dz in (-0.13, 0.11):
            b.box((x + dx, y + 0.05, z + dz), (x + dx + 0.02, y + 0.40, z + dz + 0.02), m["iron"])
    b.box((x - 0.05, y + 0.06, z - 0.05), (x + 0.05, y + 0.22, z + 0.05), m["flame"], shade=1.0)
    lamp((x, y + 0.24, z), energy, (1.0, 0.60, 0.24), 0.06)
    LAMPS.append(((x, y + 0.2, z), 0.012, (1.0, 0.45, 0.14), 0.09))


def build():
    LAMPS.clear()
    m = textures()
    b = Builder(1)
    open_ = rock(b, m)
    b.object("Rock")
    b = Builder(2)
    rubble(b, m, open_)
    timber(b, m, 6.0)
    timber(b, m, 0.6, 1)
    # What the miners left: a crate and a lamp that still burns.
    b.box((2.35, 0, -10.2), (3.05, 0.7, -9.5), m["plank"], turn=turned((2.7, 0, -9.8), 24))
    b.box((2.95, 0, -9.35), (3.4, 0.45, -8.9), m["plank"], turn=turned((3.2, 0, -9.1), -12))
    hang(b, m, 2.62, 0.7, -9.86, 12)
    b.object("Things")
    water(-25, 4)
    b = Builder(4)
    for i, (at, out, name, color, size, count, energy) in enumerate(CLUSTERS):
        cluster(b, at, out, name, color, size, count, 100 + i, energy)
    b.object("Crystals")
    # Daylight through the hole in the roof.
    data = bpy.data.lights.new("Shaft", "SPOT")
    data.energy = 5200
    data.color = (0.70, 0.86, 1.0)
    data.spot_size = math.radians(15)
    data.spot_blend = 0.5
    data.shadow_soft_size = 0.3
    obj = bpy.data.objects.new("Shaft", data)
    bpy.context.scene.collection.objects.link(obj)
    look(obj, tuple(blend(SHAFT[0])), tuple(blend(SHAFT[1])))
    background(0.012, (0.35, 0.45, 0.9))


SHAFT = ((2.1, 15.0, -14.2), (0.9, 0.0, -13.0))


def beam(eye, rays, away, steps=40):
    """The shaft of light in the dusty air: how much of it every pixel looks through."""
    a, b = np.array(SHAFT[0]), np.array(SHAFT[1])
    way = (b - a) / np.linalg.norm(b - a)
    total = np.zeros(away.shape, np.float32)
    # Only the piece of the way that can touch it.
    middle = rays @ (b + np.array([0, 3.5, 0]) - eye)
    span = 7.0
    for i in range(steps):
        t = middle + span * ((i + 0.5) / steps * 2 - 1)
        p = eye + rays * t[..., None]
        q = p - a
        along = q @ way
        off = np.linalg.norm(q - along[..., None] * way, axis=-1)
        radius = 0.10 * along
        inside = np.clip((radius - off) / (0.45 * radius), 0, 1) * (t < away) * (t > 0) * (p[..., 1] < 8.5)
        total += inside * (0.45 + 0.9 * fbm(p * np.array([0.8, 0.25, 0.8]), 51, 3)) * (2 * span / steps)
    return total


def finish(name):
    """The glow of the crystals in the damp air, the shaft of light, then the film stock."""
    shot = SHOTS[name]
    picture, away, _ = kept("scatha", name)
    h, w = away.shape
    rays = shot.rays(h, w).astype(np.float32)
    away = 1 / soften(1 / np.clip(away, 0.5, 60), w / 900)
    clouds = fbm((shot.eye + rays * np.minimum(away, 14)[..., None]) * np.array([0.3, 0.8, 0.3]), 3, 4)
    veil = 1 - (1 - haze(shot.eye, rays, away, 0.024, 1.0) * (0.3 + 0.9 * clouds)) * (1 - haze(shot.eye, rays, away, 0.0045, 30.0))
    light = np.array([0.020, 0.018, 0.048]) * veil[..., None]
    for position, strength, tint, reach in LAMPS:
        light = light + np.array(tint) * (halo(shot.eye, rays, away, position, reach) * strength)[..., None]
    light = light + np.array([0.70, 0.86, 1.0]) * (beam(shot.eye, rays, away) * 0.034)[..., None]
    # No side of a rock may be so dark that it looks like a hole in the hall.
    out = lift(calm(picture[..., :3], 1.0), 0.030, (0.85, 0.62, 1.25)) * (1 - veil[..., None]) + light
    keep("scatha", name, srgb(develop(out * 1.5)))


def bake(quick=False, names=None, width=None, samples=None):
    fresh(64, 64, 16)
    bpy.context.scene.cycles.max_bounces = 5
    build()
    for name in names or SHOTS:
        with timed("plate " + name):
            shoot("scatha", name, SHOTS[name], width or (640 if quick else 2048), samples or (24 if quick else 64))
            finish(name)


if __name__ == "__main__":
    bake("--quick" in sys.argv, [a for a in sys.argv[1:] if not a.startswith("--")])
