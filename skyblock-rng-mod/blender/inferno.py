"""The set of the Inferno film: an altar of obsidian in a lake of lava, cliffs of basalt around it, six falls of lava and
the gate of a fortress. It is built like one builds in Minecraft: out of blocks that are as big as a die, with pixel
textures drawn for this film. Light, air and lens are those of a cinema film.

Every camera sees the set twice: by the light of the lava, and only what its own fires light, white, so the game can let
them flare up in any colour.

    python inferno.py --quick wide     one camera, small and grainy
"""
import sys

from blocks import *

# The film's own measures, see InfernoStory: the top of the altar is at 0, and a block is as big as a die.
BLOCK = 2.0
LAKE = -4.25
# The blocks that burn on their pillars, and how high their top is. None stands before the camera.
BOWLS = ((5, 2), (5, -2), (2, -5), (-2, -5), (-5, -2), (-5, 2))
BOWL_Y = 3.0

SHOTS = {
    # Low over the altar, towards the gate.
    "wide": Shot((0.0, 2.2, 0.0), 14, 7.5, 9.4, (160.0, 108.0), 27.0, sharp=(0, 0, 2.0), stop=1.4),
    # Down on the floor the dice roll over.
    "table": Shot((0.0, 0.8, 0.6), -20, 31, 19.5, (160.0, 98.0), 20.0, sharp=(0, 0.6, 1.0), stop=0.9),
    # Close by, where the first one stands on its edge.
    "first": Shot((-2.6, 1.45, 0.4), -26, 25.0, 46.0, (160.0, 96.0), 12.5, sharp=(-2.6, 1.4, 0.9), stop=0.55),
    # Close by, where the second one does.
    "edge": Shot((1.5, 1.45, 2.3), 24, 25.0, 46.0, (160.0, 96.0), 12.5, sharp=(1.5, 1.4, 2.8), stop=0.55),
    # From above, so the numbers can be read.
    "top": Shot((0.0, 0.9, 1.0), -9, 50, 26.5, (160.0, 92.0), 18.0, sharp=(0, 1.5, 1.5), stop=0.8),
}
NAMES = list(SHOTS)
for _name in NAMES:
    SHOTS[_name + "_fire"] = SHOTS[_name]

LAMPS = []
FIRES = []


# ----- Nodes -----

def nodes(mat):
    tree = mat.node_tree
    return tree.nodes.new, tree.links.new, tree.nodes["Principled BSDF"]


def put(socket, value):
    socket.default_value = value


def texture(new, link, kind, scale, where, **more):
    node = new(kind)
    put(node.inputs["Scale"], scale)
    for key, value in more.items():
        name = key.replace("_", " ")
        if name in node.inputs:
            put(node.inputs[name], value)
        else:
            setattr(node, key, value)
    link(where, node.inputs["Vector"])
    return node


def ramp(new, link, source, stops):
    node = new("ShaderNodeValToRGB")
    points = node.color_ramp.elements
    while len(points) < len(stops):
        points.new(0.5)
    for point, (at, color) in zip(points, stops):
        point.position = at
        point.color = (*color, 1) if len(color) == 3 else color
    link(source, node.inputs[0])
    return node


# ----- Materials: pixel textures for the blocks, noise in pixel steps for the lava -----

def tile(seed, dark, mid, bright, rim=0.6, streaks=0):
    """A polished block: a lit edge at the top and on the left, a dark one below and on the right."""
    rng = RNG(seed)
    v = noise(rng, weights=(0.30, 0.40, 0.40)) * 0.70
    for _ in range(streaks):
        # Obsidian: short light streaks across the grain.
        x, y, n = int(rng.integers(0, 16)), int(rng.integers(0, 16)), int(rng.integers(2, 5))
        for k in range(n):
            v[(y - k) % 16, (x + k) % 16] += 0.8
    v[1:15, 1] += rim * 0.35
    v[1, 1:15] += rim * 0.35
    v[0, :] = np.maximum(v[0, :], 0) * 0.4 + rim
    v[:, 0] = np.maximum(v[:, 0], 0) * 0.4 + rim
    v[15, :] = -1.0
    v[:, 15] = -1.0
    v[0, 15] = v[15, 0] = 0.0
    return tinted(v, dark, mid, bright)


def small_bricks(seed, dark, mid, bright, cracks=0):
    """Four courses of bricks on a block."""
    rng = RNG(seed)
    v = noise(rng) * 0.35
    for row in range(4):
        y = row * 4
        for x0 in ((0, 8) if row % 2 == 0 else (4, 12)):
            cols = (x0 + np.arange(8)) % 16
            v[y:y + 3, cols] += rng.uniform(-0.3, 0.3)
            v[y, cols] += 0.45
            v[y:y + 4, cols[7]] = -1.0
        v[y + 3] = -1.0
    for _ in range(cracks):
        x, y = int(rng.integers(1, 15)), int(rng.integers(0, 8))
        for _ in range(int(rng.integers(4, 9))):
            v[y % 16, x % 16] = -1.0
            x += int(rng.integers(-1, 2))
            y += 1
    return tinted(v, dark, mid, bright)


def column(seed, dark, mid, bright):
    """The side of basalt: ribs from top to bottom."""
    rng = RNG(seed)
    v = np.repeat(np.repeat(rng.uniform(-0.7, 0.6, 8), 2)[None], 16, 0).astype(np.float32)
    v += np.repeat(rng.uniform(-0.25, 0.25, 16)[None], 16, 0)
    for _ in range(8):
        x, y, n = rng.integers(0, 16), rng.integers(0, 16), rng.integers(2, 7)
        v[(y + np.arange(n)) % 16, x] = rng.choice([-1.0, 0.8])
    return tinted(v + noise(rng) * 0.25, dark, mid, bright)


def cracked(seed, dark, mid, bright, hot, much=0.55):
    """Rock with fire in its cracks: one texture for the stone, one for what glows."""
    rng = RNG(seed)
    points = rng.uniform(0, 16, (11, 2))
    y, x = np.mgrid[0:16, 0:16] + 0.5
    d = np.sort(np.stack([np.hypot((x - px + 8) % 16 - 8, (y - py + 8) % 16 - 8) for px, py in points]), 0)
    gap = d[1] - d[0]
    rock = tinted(noise(rng) * 0.6 + np.clip(gap - 1.5, -1, 1) * 0.5, dark, mid, bright)
    heat = np.clip(1.10 - gap / 0.95, 0, 1) * (noise(rng, cells=(2, 4, 8), weights=(0.6, 0.4, 0.2)) * 0.9 + much > 0)
    heat = np.ceil(heat * 3) / 3
    lo, hi = np.clip(heat * 2, 0, 1)[..., None], np.clip(heat * 2 - 1, 0, 1)[..., None]
    return rock, rgb(hot[0]) * lo * (1 - hi) + rgb(hot[1]) * hi


FACE = ("................", "#..............#", "##............##", ".##..........##.", ".####......####.", "..############..", "..############..", "..#oo######oo#..",
        "..##oo####oo##..", "..###o####o###..", "..############..", "...##########...", "...#.#.##.#.#...", "...#.#.##.#.#...", ".....#.##.#.....", "................")


def mask_of(seed, dark, mid, bright, hot):
    """The lord of this place, cut into a block: horns and teeth, and eyes that glow."""
    base = tile(seed, dark, mid, bright)
    glow = np.zeros((16, 16, 3), np.float32)
    raised = tinted(noise(RNG(seed + 1)) * 0.5 + 0.35, dark, mid, bright)
    for y, row in enumerate(FACE):
        for x, c in enumerate(row):
            if c == "#":
                base[y, x] = raised[y, x] * 1.35
            elif c == "o":
                base[y, x] = 0.02
                glow[y, x] = rgb(hot)
    return base, glow


def rune(seed):
    """A sign of gold, drawn on a block."""
    rng = RNG(900 + seed)
    drawn = np.zeros((16, 16), bool)
    drawn[3:13, 7:9] = True
    for side in (-1, 1):
        for y in rng.choice([3, 6, 9, 11], int(rng.integers(1, 3)), replace=False):
            n = int(rng.integers(2, 5))
            xs = slice(9, 9 + n) if side > 0 else slice(7 - n, 7)
            drawn[y:y + 2, xs] = True
            if rng.uniform() < 0.6:
                edge = 8 + n - 1 if side > 0 else 7 - n
                drawn[y:min(13, y + 4), edge:edge + 2] = True
    out = np.zeros((16, 16, 4), np.float32)
    out[..., :3] = tinted(noise(rng) * 0.9, 0xA8681C, 0xE0A63A, 0xFFE28A)
    out[..., 3] = drawn
    return out


GLOWS = {}


def glowing(name, pair, strength, **more):
    """A block whose second texture shines."""
    rock, heat = pair
    mat = skin(name, rock, **more)
    tree = mat.node_tree
    image = bpy.data.images.new(name + " glow", 16, 16, alpha=False, float_buffer=False)
    full = np.ones((16, 16, 4), np.float32)
    full[..., :3] = heat
    image.pixels.foreach_set(full[::-1].reshape(-1))
    image.pack()
    picture = tree.nodes.new("ShaderNodeTexImage")
    picture.image = image
    picture.interpolation = "Closest"
    shader = tree.nodes["Principled BSDF"]
    tree.links.new(picture.outputs[0], shader.inputs["Emission Color"])
    shader.inputs["Emission Strength"].default_value = strength
    GLOWS[name] = strength
    return mat


# The pixels of the lava are twice as big as those of the blocks, or nobody would see them from afar.
PIXEL = BLOCK / 8
# From black crust to white heat, in the steps of a drawn palette.
HEAT = ((0.00, (0.0035, 0.0006, 0.0004)), (0.20, (0.030, 0.0022, 0.0006)), (0.36, (0.160, 0.0085, 0.0010)), (0.50, (0.52, 0.040, 0.0025)), (0.64, (1.0, 0.125, 0.007)),
        (0.78, (1.0, 0.27, 0.022)), (0.90, (1.0, 0.50, 0.095)))


def stepped(new, link, along=(1.0, 1.0, 1.0)):
    """The place in the world in steps of one pixel, so noise comes out as a pixel texture that never repeats."""
    where = new("ShaderNodeNewGeometry").outputs["Position"]
    # A hair inside, or a face that lies on a step flickers between two of them.
    inside = new("ShaderNodeVectorMath")
    inside.operation = "ADD"
    link(where, inside.inputs[0])
    put(inside.inputs[1], (PIXEL * 0.37,) * 3)
    snap = new("ShaderNodeVectorMath")
    snap.operation = "SNAP"
    link(inside.outputs[0], snap.inputs[0])
    put(snap.inputs[1], (PIXEL,) * 3)
    scale = new("ShaderNodeMapping")
    put(scale.inputs["Scale"], along)
    link(snap.outputs[0], scale.inputs[0])
    return scale.outputs[0]


def palette(new, link, source, stops):
    node = ramp(new, link, source, stops)
    node.color_ramp.interpolation = "CONSTANT"
    return node


def lava(name, strength, scale=0.30):
    """Molten rock: plates of black crust that drift apart, and between them it glows."""
    mat = material(name, Base_Color=(0.012, 0.008, 0.009), Roughness=0.75, Specular_IOR_Level=0.25)
    new, link, shader = nodes(mat)
    where = stepped(new, link)
    bend = texture(new, link, "ShaderNodeTexNoise", scale * 1.3, where, Detail=3.0, Roughness=0.55)
    shift = new("ShaderNodeVectorMath")
    shift.operation = "MULTIPLY_ADD"
    link(bend.outputs["Color"], shift.inputs[0])
    put(shift.inputs[1], (1.8,) * 3)
    link(where, shift.inputs[2])
    plates_ = texture(new, link, "ShaderNodeTexVoronoi", scale, shift.outputs[0], feature="DISTANCE_TO_EDGE")
    small = texture(new, link, "ShaderNodeTexVoronoi", scale * 2.6, shift.outputs[0], feature="DISTANCE_TO_EDGE")
    open_ = texture(new, link, "ShaderNodeTexNoise", scale * 0.40, where, Detail=3.0, Roughness=0.5)
    grit = texture(new, link, "ShaderNodeTexNoise", 3.1, where, Detail=1.0)

    def span(source, a, b, c, d):
        node = new("ShaderNodeMapRange")
        link(source, node.inputs[0])
        for i, value in enumerate((a, b, c, d)):
            put(node.inputs[i + 1], value)
        return node.outputs[0]

    def maths(kind, a, b, c=None):
        node = new("ShaderNodeMath")
        node.operation = kind
        for i, value in enumerate((a, b, c)):
            if value is None:
                continue
            if isinstance(value, (int, float)):
                put(node.inputs[i], value)
            else:
                link(value, node.inputs[i])
        return node.outputs[0]
    veins = maths("MAXIMUM", span(plates_.outputs[0], 0.0, 0.13, 1.0, 0.0), span(small.outputs[0], 0.0, 0.10, 0.56, 0.0))
    heat = maths("MULTIPLY_ADD", veins, 0.84, span(open_.outputs[0], 0.52, 0.82, 0.0, 0.70))
    heat = maths("ADD", heat, span(grit.outputs[0], 0.3, 0.7, -0.09, 0.09))
    color = palette(new, link, heat, HEAT)
    link(color.outputs[0], shader.inputs["Emission Color"])
    put(shader.inputs["Emission Strength"], strength)
    GLOWS[name] = strength
    return mat


def falling(name, strength):
    """Lava that falls: long streaks."""
    mat = material(name, Base_Color=(0.02, 0.01, 0.01), Roughness=0.6)
    new, link, shader = nodes(mat)
    where = stepped(new, link, (1.0, 1.0, 0.24))
    streaks = texture(new, link, "ShaderNodeTexNoise", 1.25, where, Detail=4.0, Roughness=0.70, Distortion=0.6)
    color = palette(new, link, streaks.outputs[0], ((0.0, HEAT[2][1]), (0.37, HEAT[3][1]), (0.44, HEAT[4][1]), (0.52, HEAT[5][1]), (0.60, HEAT[6][1]), (0.69, (1.0, 0.72, 0.26))))
    link(color.outputs[0], shader.inputs["Emission Color"])
    put(shader.inputs["Emission Strength"], strength)
    GLOWS[name] = strength
    return mat


def materials():
    reset()
    GLOWS.clear()
    night, dusk, dawn = 0x14111D, 0x282338, 0x4C4468
    coal, ash, smoke = 0x1D1B20, 0x36323A, 0x5C5560
    blood, wine, rose = 0x1E0B0F, 0x431A20, 0x74343A
    fire = (0xB02405, 0xFF7A1C)
    stone_ = dict(relief=0.55, edge=0.045)
    return {
        "obsidian": [skin("Obsidian%d" % i, tile(20 + i, 0x0D0A13, 0x211A2D, 0x62527F, 0.6, 6), 0.44, spec=0.34, **stone_) for i in range(4)],
        "polished": [skin("Polished%d" % i, tile(30 + i, 0x28232F, 0x464050, 0x7A7088, 0.55), 0.66, spec=0.22, **stone_) for i in range(4)],
        "bricks": [skin("Bricks%d" % i, small_bricks(40 + i, night, 0x2C2738, 0x544C69, i % 2), 0.55, spec=0.45, **stone_) for i in range(4)],
        "basalt": [skin("Basalt%d" % i, column(50 + i, coal, ash, smoke), 0.8, **stone_) for i in range(4)],
        "top": [skin("Top%d" % i, tile(60 + i, coal, ash, smoke, 0.35), 0.8, **stone_) for i in range(3)],
        "rock": [skin("Rock%d" % i, cobble(70 + i, coal, 0x312B33, 0x564B55), 0.85, **stone_) for i in range(3)],
        "wall": [skin("Wall%d" % i, small_bricks(80 + i, blood, wine, rose, i % 2), 0.7, **stone_) for i in range(4)],
        "magma": [glowing("Magma%d" % i, cracked(90 + i, 0x140A0B, 0x2C1517, 0x4E2622, fire), 0.55, rough=0.8, **stone_) for i in range(4)],
        "grate": [glowing("Grate%d" % i, cracked(100 + i, 0x120A0B, 0x34191A, 0x6A3630, (0x8A1804, 0xE8541A), 0.45), 0.30, rough=0.8, **stone_) for i in range(4)],
        "mask": glowing("Mask", mask_of(7, blood, wine, 0x8A4440, 0xFF9A24), 5.0, rough=0.4, spec=0.6, **stone_),
        "bone": [skin("Horn%d" % i, column(110 + i, 0x1C1214, 0x3A2624, 0x6A4A40), 0.6, **stone_) for i in range(2)],
        "rune": [skin("Rune%d" % i, rune(i), 0.32, relief=0.0, metal=1.0, edge=0) for i in range(8)],
        "gold": skin("Gold", tile(5, 0x7A4210, 0xC88A2C, 0xFFE08A, 0.8), 0.34, metal=0.9, **stone_),
        "iron": skin("Iron", tile(6, 0x17161B, 0x35343C, 0x6A6974, 0.5), 0.45, metal=0.8, **stone_),
        "window": glowing("Window", panes(), 2.6, rough=0.5, **stone_),
        "lake": lava("Lake", 2.5),
        "fall": falling("Fall", 2.7),
    }


def panes():
    """A window: four panes in a frame, the fire of the fortress behind them."""
    frame = tile(3, 0x150B0C, 0x2C1816, 0x503028)
    glow = tinted(noise(RNG(4)) * 0.8, 0xF0701A, 0xFF9A2C, 0xFFCB66)
    open_ = np.zeros((16, 16), bool)
    open_[2:7, 2:7] = open_[2:7, 9:14] = open_[9:14, 2:7] = open_[9:14, 9:14] = True
    return np.where(open_[..., None], 0.05, frame).astype(np.float32), np.where(open_[..., None], glow, 0).astype(np.float32)


class Blocks(Builder):
    """Builds like the game: on a grid of blocks, whose middle one lies under the middle of the altar. Everything is counted in blocks."""

    def pick(self, kind):
        return kind[int(self.rng.integers(0, len(kind)))] if isinstance(kind, list) else kind

    def block(self, x, y, z, kind, top=None):
        self.cell(x, y, z, self.pick(kind), self.pick(top) if top else None)

    def part(self, x0, y0, z0, x1, y1, z1, kind, **more):
        """A part of a block, or more than one, with its texture where the game would have it."""
        self.box((x0, y0, z0), (x1, y1, z1), self.pick(kind), shift=(x0 % 1, -y1 % 1), **more)

    def object(self, name="Set", index=0):
        obj = super().object(name, index)
        obj.scale = (BLOCK,) * 3
        obj.location = (-BLOCK / 2, BLOCK / 2, 0)
        return obj


# ----- The altar -----

def ring_cells():
    """The blocks of the ring that burns: a circle as it is drawn in blocks. InfernoAnimation sets its flames on them."""
    return [(i, k) for i in range(-4, 5) for k in range(-4, 5) if 2.75 < math.hypot(i, k) < 3.25]


def disc(radius):
    n = int(radius) + 1
    return [(i, k) for i in range(-n, n + 1) for k in range(-n, n + 1) if math.hypot(i, k) <= radius]


def altar(m):
    b = Blocks(5)
    ring = set(ring_cells())
    table = set(disc(4.6))
    for i, k in table:
        far = math.hypot(i, k)
        if (i, k) in ring:
            b.block(i, -1, k, m["grate"][(i + 2 * k) % 4])
            continue
        if far < 3:
            kind = "obsidian" if (i + k) % 2 else "polished"
        else:
            kind = "bricks"
        b.block(i, -1, k, m[kind])
    runes = [(4, 0), (3, 3), (0, 4), (-3, 3), (-4, 0), (-3, -3), (0, -4), (3, -3)]
    for n, (i, k) in enumerate(runes):
        b.part(i, 0.0, k, i + 1, 0.004, k + 1, m["rune"][n], faces=("+y",), shade=1.0)
    # Steps of half a block down to the lake.
    done = set(table)
    for radius, top, kinds in ((5.7, -0.5, ("polished", "bricks")), (6.7, -1.0, ("bricks", "rock")), (7.6, -1.5, ("rock", "basalt"))):
        for i, k in disc(radius):
            if (i, k) in done:
                continue
            done.add((i, k))
            kind = m[kinds[int(b.rng.uniform() < 0.3)]]
            b.part(i, top - 1, k, i + 1, top, k + 1, kind)
            b.part(i, -3.5, k, i + 1, top - 1, k + 1, m["rock"])
    b.object("Altar")
    b = Blocks(7)
    for i, k in BOWLS:
        pillar(b, m, i, k)
    b.object("Pillars")
    debris(m)


def pillar(b, m, i, k):
    """A pillar with a block on top that burns."""
    top = BOWL_Y / BLOCK
    b.part(i - 0.12, -0.5, k - 0.12, i + 1.12, -0.25, k + 1.12, m["polished"])
    b.block(i, -1, k, m["bricks"])
    b.part(i + 0.25, -0.25, k + 0.25, i + 0.75, top - 1.25, k + 0.75, m["basalt"])
    b.part(i + 0.12, top - 1.25, k + 0.12, i + 0.88, top - 1, k + 0.88, m["gold"])
    b.box((i, top - 1, k), (i + 1, top, k + 1), b.pick(m["magma"]), shift=(0, 0), shade=1.0)


def debris(m):
    """Chips of blocks at the edge of the floor; the middle stays clear for the dice."""
    rng = RNG(8)
    b = Blocks(8)
    for _ in range(34):
        a, r = rng.uniform(0, TAU), rng.uniform(3.6, 6.4)
        x, z = r * math.sin(a) + 0.5, r * math.cos(a) + 0.5
        i, k = math.floor(x), math.floor(z)
        far = math.hypot(i, k)
        y = 0.0 if far <= 4.6 else -0.5 if far <= 5.7 else -1.0
        s = int(rng.choice([1, 1, 2])) / 16
        x, z = round(x * 16) / 16, round(z * 16) / 16
        b.part(x, y, z, x + s, y + s, z + s, m["basalt" if rng.uniform() < 0.6 else "obsidian"])
    b.object("Debris")


# ----- The world around it -----

# Where lava falls into the lake, in blocks: the left edge, the front, how wide, how high it comes from, and the side it falls towards.
FALLS = ((-13, -13, 2, 7, "z"), (11, -12, 3, 8, "z"), (-20, -6, 2, 6, "x"), (19, -3, 2, 6, "-x"), (-7, -23, 1, 7, "z"), (6, -24, 1, 8, "z"))


def cliffs(m):
    """Basalt around the lake, in steps of blocks, lower towards the shore."""
    rng = RNG(11)
    heights = {}
    for i in range(-44, 45):
        for k in range(-44, 14):
            x, z = i * BLOCK, k * BLOCK
            r = math.hypot(x, z)
            if r < 21 or r > 88:
                continue
            a = math.atan2(x, -z)
            slow = float(fbm(np.array([[x * 0.055, 0.0, z * 0.055]]), 71, 4)[0])
            # The shore comes and goes; behind it the cliffs go up in steps.
            shore = 25 + 11 * slow + (6.0 if abs(a) < 0.30 else 0.0)
            deep = r - shore
            if deep < 0:
                # Single stacks stand in the lake.
                if rng.uniform() < 0.030 * (r - 20) / 6 and abs(a) > 0.34:
                    top = LAKE + rng.uniform(1.0, 5.0)
                else:
                    continue
            else:
                top = LAKE + 1.0 + 7.5 * (1 - math.exp(-deep / 5.0)) + 0.40 * deep * (0.5 + slow) + 7.0 * max(0, slow - 0.52) * min(1, deep / 8)
                top += rng.normal(0, 0.8)
            if abs(a) < 0.26 and deep > 0:
                top = min(top, LAKE + 3.0 + rng.normal(0, 0.4))
            heights[(i, k)] = int(round(top / BLOCK))
    # Behind a fall the rock is as high as the fall, before it there is only the lake.
    for x, z, wide, top, side in FALLS:
        for i in range(-2, wide + 2):
            for d in range(-4, 5):
                cell = {"z": (x + i, z - 1 - d), "x": (x - 1 - d, z + i), "-x": (x + 1 + d, z + i)}[side]
                if d >= 0:
                    edge = 0 if 0 <= i < wide else int(rng.integers(0, 3)) - 1
                    heights[cell] = max(heights.get(cell, -9), top + edge) if 0 > i or i >= wide else top
                elif 0 <= i < wide or d == -1:
                    heights.pop(cell, None)
    b = Blocks(11)
    low = -3
    for (i, k), h in heights.items():
        floor = min(heights.get((i + di, k + dk), low) for di, dk in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        slow = float(fbm(np.array([[i * 0.21, 3.0, k * 0.21]]), 73, 3)[0])
        for y in range(max(low, min(h - 1, floor)), h):
            luck = b.rng.uniform()
            if luck < 0.045:
                b.block(i, y, k, m["magma"])
            elif slow > 0.55:
                b.block(i, y, k, m["rock"])
            else:
                b.block(i, y, k, m["basalt"], m["top"])
        if b.rng.uniform() < 0.16:
            b.part(i, h, k, i + 1, h + 0.5, k + 1, m["top"])
    b.object("Cliffs")


def falls(m):
    b = Blocks(13)
    lake = LAKE / BLOCK
    for x, z, wide, top, side in FALLS:
        for i in range(wide):
            # Out of the rock, over its edge and down.
            drop = top - 2 / 16 * (1 + i % 2)
            if side == "z":
                b.part(x + i, lake, z, x + i + 1, drop, z + 0.9 - 0.1 * (i % 2), m["fall"])
                b.part(x + i, top, z - 2, x + i + 1, top + 0.1, z, m["fall"])
            elif side == "x":
                b.part(x, lake, z + i, x + 0.9 - 0.1 * (i % 2), drop, z + i + 1, m["fall"])
            else:
                b.part(x + 0.1 + 0.1 * (i % 2), lake, z + i, x + 1, drop, z + i + 1, m["fall"])
    b.object("Falls")


TOWER = 7


def gate(m):
    """The fortress at the end of the lake: two towers, a gate between them, horns above it."""
    b = Blocks(17)
    k0, k1 = -20, -17
    low = -3
    for side in (-1, 1):
        cells = [(side * i, k) for i in range(3, 8) for k in range(k0 - 1, k1 + 1)]
        for i, k in cells:
            for y in range(low, TOWER):
                window = k == k1 and abs(i) in (4, 6) and y in (0, 1, 3, 4)
                if window:
                    # Set back into the wall, as one builds it.
                    b.block(i, y, k - 1, m["wall"])
                    b.part(i, y, k, i + 1, y + 1, k + 0.3, m["window"], shade=1.0)
                else:
                    b.block(i, y, k, m["wall"])
        x0, x1 = (3, 8) if side > 0 else (-7, -2)
        for y in (2.5, TOWER - 0.5):
            b.part(x0 - 0.2, y - 0.25, k0 - 1.2, x1 + 0.2, y + 0.0, k1 + 1.2, m["top"])
        for i in range(x0, x1):
            for k in range(k0 - 1, k1 + 1):
                if (i in (x0, x1 - 1) or k in (k0 - 1, k1)) and (i - x0 + k - k1) % 2 == 0:
                    b.block(i, TOWER, k, m["wall"])
    # The wall between them: an arch in steps, above it the mask of its lord.
    for i in range(-2, 3):
        for y in range(low, 6):
            if y < (1, 0, -9)[abs(i)] + 2 and abs(i) < 2:
                continue
            for k in (k1 - 1, k1):
                b.block(i, y, k, m["wall"])
    for i, k in ((-2, k1), (0, k1), (2, k1)):
        b.block(i, 6, k, m["wall"])
    b.part(-2, 5.75, k0, 3, 6, k1 + 1.2, m["top"])
    b.object("Gate")
    face = Builder(18)
    face.quad([(-1.5, 2.5, 0), (1.5, 2.5, 0), (1.5, 5.5, 0), (-1.5, 5.5, 0)], [(0, 0), (1, 0), (1, 1), (0, 1)], m["mask"], 1.0)
    obj = face.object("Lord")
    obj.scale = (BLOCK,) * 3
    obj.location = (0, -(k1 + 0.52) * BLOCK, 0)
    b = Blocks(19)
    # What burns behind the gate, and its bars.
    b.part(-1, low, k1 - 3, 2, 4, k1 - 2.8, m["fall"])
    for i in (-1, 0, 1):
        for x in (0.25, 0.69):
            b.part(i + x, low, k1 + 0.4, i + x + 0.07, 3, k1 + 0.47, m["iron"])
    for y in (-1.3, 0.2, 1.7):
        b.part(-1, y, k1 + 0.38, 2, y + 0.1, k1 + 0.49, m["iron"])
    # A road of slabs from the gate to the altar, broken in the middle.
    for k in range(-16, -7):
        for i in (-1, 0, 1):
            if k in (-13, -12) or b.rng.uniform() < 0.12:
                continue
            b.part(i, -2.5, k, i + 1, -1.5, k + 1, m["bricks" if b.rng.uniform() < 0.6 else "rock"])
    b.object("Road")
    horns(m, k1)
    lamp((0, 3.0, (k1 - 2) * BLOCK), 5200, (1.0, 0.30, 0.07), 1.5)


def horns(m, k1):
    """A horn grows out of every tower and bends over the gate, in half blocks."""
    b = Builder(23, 0.5)
    half = BLOCK / 2
    top = TOWER * BLOCK
    for side in (-1, 1):
        for i in range(90):
            f = i / 89
            hx = side * (10.5 + 4.2 * math.sin(math.pi * min(1, f * 1.05)) - 3.6 * f ** 2.0)
            hy = top - 0.5 + 12.0 * f ** 0.84
            s = 1.9 * (1 - f) ** 0.8 + 0.28
            n = int(s / half) + 1
            cx, cy = hx / half, hy / half
            for dx in range(-n, n + 1):
                for dy in range(-n, n + 1):
                    for dz in range(-n, n + 1):
                        x, y, z = round(cx) + dx, round(cy) + dy, dz
                        if math.sqrt((x - cx) ** 2 + (y - cy) ** 2 + dz * dz) * half <= s:
                            b.cells.setdefault((x, y, z), (m["bone"][int(b.rng.integers(0, 2))], None))
    obj = b.object("Horns")
    obj.scale = (half,) * 3
    obj.location = (-half / 2, -(k1 - 1) * BLOCK, 0)


def lake(m):
    b = Builder(3)
    b.quad([(-130, LAKE, 60), (130, LAKE, 60), (130, LAKE, -130), (-130, LAKE, -130)], [(0, 0)] * 4, m["lake"])
    b.object("Lake")
    # Crust that has gone cold, in flat blocks.
    rng = RNG(29)
    b = Blocks(29)
    for _ in range(46):
        a, r = rng.uniform(0, TAU), rng.uniform(9, 20)
        i, k = round(r * math.sin(a)), round(r * math.cos(a))
        for di, dk in ((0, 0), (1, 0), (0, 1))[:int(rng.integers(1, 4))]:
            if math.hypot(i + di, k + dk) > 8.6 and not (abs(i + di) < 3 and k < 0) and k < 7:
                b.part(i + di, -3, k + dk, i + di + 1, LAKE / BLOCK + 0.06 + 0.06 * int(rng.integers(0, 2)), k + dk + 1, m["magma" if rng.uniform() < 0.5 else "rock"])
    b.object("Crust")


def lights():
    """Cold light from high behind, or everything would be one orange; and the glow of the lake from below."""
    from cinema import sun
    sun(tuple(blend((-0.50, 0.72, -0.62))), 1.5, (0.40, 0.42, 1.0), 2.5)
    light(tuple(blend((9, 19, 9))), 1250, 9.0, (0.40, 0.38, 1.0), tuple(blend((0, 0, 0))))
    light(tuple(blend((-15, 2.0, 15))), 900, 7.0, (1.0, 0.34, 0.09), tuple(blend((0, 1.0, 0))))
    background(0.05, (0.35, 0.16, 0.30))


def fire_places():
    return [(i * BLOCK, BOWL_Y + 0.9, k * BLOCK) for i, k in BOWLS]


def fires(m):
    """What the game lights: the blocks on the pillars and the ring in the floor."""
    for x, y, z in fire_places():
        FIRES.append(lamp((x, y, z), 900, (1, 1, 1), 0.45))
    b = Blocks(31)
    molten = []
    for n in range(4):
        # Exactly the cracks of the blocks below, see altar().
        heat = cracked(100 + n, 0x0E0809, 0x22110F, 0x3E1F18, (0x404040, 0xFFFFFF), 0.45)[1]
        molten.append(skin("Molten%d" % n, np.concatenate([heat, (heat.max(axis=2, keepdims=True) > 0).astype(np.float32)], axis=2), relief=0.0, glow=1.8))
    for i, k in ring_cells():
        b.part(i, 0.0, k, i + 1, 0.004, k + 1, molten[(i + 2 * k) % 4], faces=("+y",), shade=1.0)
    FIRES.append(b.object("Molten"))


def only_fires(on):
    """Puts out everything but those, for the pictures that only hold their light; or lights everything but them."""
    for obj in bpy.context.scene.objects:
        if obj in FIRES:
            obj.hide_render = not on
        elif obj.type == "LIGHT":
            obj.hide_render = on
    for name, strength in GLOWS.items():
        bpy.data.materials[name].node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 0.0 if on else strength
    background(0.0 if on else 0.05, (0.35, 0.16, 0.30))


def build():
    LAMPS.clear()
    FIRES.clear()
    m = materials()
    altar(m)
    lake(m)
    cliffs(m)
    falls(m)
    gate(m)
    lights()
    fires(m)
    prepare()


# ----- Air and film -----

def sky(rays):
    """Clouds of ash, lit from below by the lava, torn open here and there onto a cold violet night."""
    up = np.clip(rays[..., 1], 0, 1)
    q = rays / np.maximum(up + 0.13, 0.05)[..., None]
    # In squares, as the clouds of the game are.
    p = np.stack([np.floor(q[..., 0] * 9) / 9 * 0.55, np.floor(q[..., 2] * 9) / 9 * 0.9, np.zeros_like(up)], 2)
    big = fbm(p * 0.62 + 3.0, 41, 7)
    bulge = fbm(p * 1.5 + 9.0, 43, 6)
    cover = np.clip((big - 0.36) * 2.6, 0, 1)
    low = np.exp(-up * 4.6)
    under = np.clip((bulge - 0.30) * 1.9, 0, 1)
    night = np.array([0.030, 0.026, 0.110]) * (1 - 0.3 * up)[..., None]
    ash = np.array([0.0050, 0.0035, 0.0085]) + np.array([0.42, 0.060, 0.010]) * (low * (0.02 + 0.85 * under ** 2.4))[..., None] + np.array([0.030, 0.006, 0.010]) * (under ** 2)[..., None]
    out = night * (1 - cover)[..., None] + ash * cover[..., None]
    return out + np.array([0.45, 0.070, 0.012]) * (np.exp(-up * 17.0) * 0.45)[..., None]


SMOKE = np.array([0.046, 0.0120, 0.0135])


def air(shot, rays, away):
    """Smoke over the lake that the lava lights from below."""
    mist = fbm((shot.eye + rays * np.minimum(away, 60)[..., None]) * np.array([0.10, 0.30, 0.10]), 3, 5)
    low = haze(shot.eye, rays, away, 0.017, 5.0) * (0.30 + 1.0 * mist)
    high = haze(shot.eye, rays, away, 0.0055, 30.0)
    veil = np.clip(1 - (1 - np.clip(low, 0, 1)) * (1 - high), 0, 1)[..., None]
    light_ = SMOKE * (0.55 + 1.1 * mist)[..., None] * veil
    for position, strength, tint, reach in LAMPS:
        light_ = light_ + np.array(tint) * (halo(shot.eye, rays, away, position, reach) * strength)[..., None]
    return veil, light_


def finish(name):
    shot = SHOTS[name]
    picture, away, _ = kept("inferno", name)
    h, w = away.shape
    rays = shot.rays(h, w).astype(np.float32)
    if name.endswith("_fire"):
        near = 1 / soften(1 / np.clip(away, 0.5, 120), w / 900)
        light_ = picture[..., :3].mean(axis=2)
        for place in fire_places():
            light_ = light_ + halo(shot.eye, rays, near, place, 0.5) * 0.05
        keep("inferno", name, np.repeat(srgb(develop(light_ * 1.3))[..., None], 3, axis=2))
        return
    covered = np.clip(picture[..., 3:4], 0, 1)
    near = soften(1 / np.clip(away, 0.5, 120), w / 900)
    front, back = (air(shot, rays, v) for v in (1 / near, np.full_like(away, 120.0)))
    behind = defocus(sky(rays), shot.softness() * 0.5 * w / (STAGE[0] * REACH))
    out = picture[..., :3] * (1 - front[0]) + front[1] * covered + (behind * (1 - back[0]) + back[1]) * (1 - covered)
    seen = srgb(develop(calm(lift(out, 0.014, (1.15, 0.80, 1.45)) * 1.45)))
    # The film makes dark things darker still; no spot may end up as a hole.
    level = np.maximum(soften(seen.max(axis=2), w / 1000), 0.02)
    keep("inferno", name, seen * np.minimum(np.sqrt(1 + (0.125 / level) ** 2), 3.0)[..., None])


def prepare():
    """What the air needs to know of the set: what shines in it."""
    LAMPS.clear()
    for x, z, wide, top, side in FALLS:
        px, pz = ((x + wide / 2 - 0.5) * BLOCK, z * BLOCK) if side == "z" else (x * BLOCK, (z + wide / 2 - 0.5) * BLOCK)
        LAMPS.append(((px, LAKE + 1.2, pz + 1.0), 0.20, (1.0, 0.20, 0.025), 1.9))
        LAMPS.append(((px, (top * BLOCK + LAKE) / 2, pz), 0.06, (1.0, 0.20, 0.025), 2.6))
    LAMPS.append(((0, 2.0, -38.0), 0.30, (1.0, 0.22, 0.03), 2.6))


def bake(quick=False, names=None, width=None, samples=None):
    names = names or list(SHOTS)
    fresh(64, 64, 16)
    bpy.context.scene.cycles.max_bounces = 5
    build()
    for name in names:
        fire = name.endswith("_fire")
        with timed("plate " + name):
            only_fires(fire)
            shoot("inferno", name, SHOTS[name], width or ((480 if quick else 1024) if fire else (640 if quick else 2048)), samples or (24 if quick else 128))
            finish(name)


if __name__ == "__main__":
    wanted = [a for a in sys.argv[1:] if not a.startswith("--")] or None
    if "--develop" in sys.argv:
        prepare()
        for one in wanted or list(SHOTS):
            finish(one)
    else:
        bake("--quick" in sys.argv, wanted)
