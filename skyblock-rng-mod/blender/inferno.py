"""The set of the Inferno film: an altar of obsidian in a lake of lava, cliffs of basalt around it, three falls of lava and
the gate of a fortress. Unlike the dice, which the game draws in big pixels, everything here is as fine as it gets: stone
and lava come out of noise, not out of pixel textures.

Every camera sees the set twice: by the light of the lava, and only what its own fires light, white, so the game can let
them flare up in any colour.

    python inferno.py --quick wide     one camera, small and grainy
"""
import sys

from blocks import *

# The film's own measures, see InfernoStory: the top of the altar is at 0, the edge of a die is 2 long.
TOP_RADIUS = 9.0
RING = (6.55, 7.05)
LAKE = -4.2
# The fire bowls around the altar: how far out, how high.
BOWL_RADIUS = 10.6
BOWL_Y = 3.3
# None stands before the camera.
BOWLS = [TAU * (i + 0.5) / 8 for i in range(1, 7)]

SHOTS = {
    # Low over the altar, towards the gate.
    "wide": Shot((0.0, 2.2, 0.0), 14, 7.5, 9.4, (160.0, 108.0), 27.0, sharp=(0, 0, 2.0), stop=1.4),
    # Down on the floor the dice roll over.
    "table": Shot((0.0, 0.8, 0.6), -20, 31, 19.5, (160.0, 98.0), 20.0, sharp=(0, 0.6, 1.0), stop=0.9),
    # Close by, where one of them stands on its edge.
    "edge": Shot((1.5, 1.45, 2.3), 24, 25.0, 46.0, (160.0, 96.0), 12.5, sharp=(1.5, 1.4, 2.8), stop=0.55),
    # From above, so the numbers can be read.
    "top": Shot((0.0, 0.9, 1.0), -9, 50, 26.5, (160.0, 92.0), 18.0, sharp=(0, 1.5, 1.5), stop=0.8),
}
NAMES = list(SHOTS)
for _name in NAMES:
    SHOTS[_name + "_fire"] = SHOTS[_name]

LAMPS = []
FIRES = []
# How bright what glows is.
LAVA, FALL, WINDOW = 2.7, 3.2, 3.0


# ----- Materials out of noise -----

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


def stone(name, dark, mid, bright, rough=(0.35, 0.8), scale=1.0, relief=0.5, chips=0.5, spec=0.5, edge=0.06, veins=None):
    """Broken rock: big blotches, fine grain, chips and worn edges. Veins: a colour for thin cracks that glow."""
    mat = material(name, Specular_IOR_Level=spec)
    new, link, shader = nodes(mat)
    where = new("ShaderNodeNewGeometry").outputs["Position"]
    big = texture(new, link, "ShaderNodeTexNoise", 0.55 * scale, where, Detail=6.0, Roughness=0.62, Distortion=0.6)
    fine = texture(new, link, "ShaderNodeTexNoise", 7.0 * scale, where, Detail=8.0, Roughness=0.7)
    broken = texture(new, link, "ShaderNodeTexVoronoi", 1.7 * scale, where, feature="DISTANCE_TO_EDGE")
    both = new("ShaderNodeMath")
    both.operation = "MULTIPLY_ADD"
    link(fine.outputs[0], both.inputs[0])
    put(both.inputs[1], 0.45)
    link(big.outputs[0], both.inputs[2])
    tone = ramp(new, link, both.outputs[0], ((0.46, dark), (0.70, mid), (0.98, bright)))
    vary = new("ShaderNodeHueSaturation")
    shade = new("ShaderNodeAttribute")
    shade.attribute_name = "shade"
    link(shade.outputs["Fac"], vary.inputs["Value"])
    link(tone.outputs[0], vary.inputs["Color"])
    link(vary.outputs[0], shader.inputs["Base Color"])
    wet = new("ShaderNodeMapRange")
    link(fine.outputs[0], wet.inputs[0])
    put(wet.inputs[1], 0.3)
    put(wet.inputs[2], 0.7)
    put(wet.inputs[3], rough[0])
    put(wet.inputs[4], rough[1])
    link(wet.outputs[0], shader.inputs["Roughness"])
    gap = new("ShaderNodeMapRange")
    link(broken.outputs[0], gap.inputs[0])
    put(gap.inputs[2], 0.07)
    height = new("ShaderNodeMath")
    height.operation = "MULTIPLY_ADD"
    link(gap.outputs[0], height.inputs[0])
    put(height.inputs[1], chips)
    link(both.outputs[0], height.inputs[2])
    bump = new("ShaderNodeBump")
    put(bump.inputs["Strength"], relief)
    put(bump.inputs["Distance"], 0.10)
    link(height.outputs[0], bump.inputs["Height"])
    if edge:
        bevel = new("ShaderNodeBevel")
        bevel.samples = 4
        put(bevel.inputs["Radius"], edge)
        link(bevel.outputs[0], bump.inputs["Normal"])
    link(bump.outputs[0], shader.inputs["Normal"])
    if veins:
        crack = ramp(new, link, broken.outputs[0], ((0.0, (1, 1, 1)), (0.035, (0, 0, 0))))
        where_ = ramp(new, link, big.outputs[0], ((0.60, (0, 0, 0)), (0.72, (1, 1, 1))))
        glow = new("ShaderNodeMath")
        glow.operation = "MULTIPLY"
        link(crack.outputs[0], glow.inputs[0])
        link(where_.outputs[0], glow.inputs[1])
        strong = new("ShaderNodeMath")
        strong.operation = "MULTIPLY"
        link(glow.outputs[0], strong.inputs[0])
        put(strong.inputs[1], veins[1])
        put(shader.inputs["Emission Color"], (*veins[0], 1))
        link(strong.outputs[0], shader.inputs["Emission Strength"])
    return mat


HOT = ((0.00, (0.000, 0.000, 0.000)), (0.34, (0.022, 0.0008, 0.0001)), (0.56, (0.34, 0.020, 0.001)), (0.76, (1.0, 0.145, 0.008)), (0.93, (1.0, 0.38, 0.045)),
       (1.00, (1.0, 0.62, 0.17)))


def lava(name, strength, scale=0.34, crust=1.0):
    """Molten rock: plates of black crust that drift apart, and between them it glows."""
    mat = material(name, Base_Color=(0.012, 0.009, 0.010), Roughness=0.62, Specular_IOR_Level=0.35)
    new, link, shader = nodes(mat)
    where = new("ShaderNodeNewGeometry").outputs["Position"]
    bend = texture(new, link, "ShaderNodeTexNoise", scale * 1.6, where, Detail=5.0, Roughness=0.6)
    shift = new("ShaderNodeVectorMath")
    shift.operation = "MULTIPLY_ADD"
    link(bend.outputs["Color"], shift.inputs[0])
    put(shift.inputs[1], (1.7 / (scale / 0.34),) * 3)
    link(where, shift.inputs[2])
    plates_ = texture(new, link, "ShaderNodeTexVoronoi", scale, shift.outputs[0], feature="DISTANCE_TO_EDGE")
    small = texture(new, link, "ShaderNodeTexVoronoi", scale * 3.4, shift.outputs[0], feature="DISTANCE_TO_EDGE")
    open_ = texture(new, link, "ShaderNodeTexNoise", scale * 0.38, where, Detail=3.0, Roughness=0.5)
    # How hot: 1 in the gaps, less on the plates, and everywhere more where the lake is open.
    a = new("ShaderNodeMapRange")
    link(plates_.outputs[0], a.inputs[0])
    put(a.inputs[2], 0.11)
    put(a.inputs[3], 1.0)
    put(a.inputs[4], 0.0)
    b = new("ShaderNodeMapRange")
    link(small.outputs[0], b.inputs[0])
    put(b.inputs[2], 0.09)
    put(b.inputs[3], 0.52)
    put(b.inputs[4], 0.0)
    c = new("ShaderNodeMapRange")
    link(open_.outputs[0], c.inputs[0])
    put(c.inputs[1], 0.50)
    put(c.inputs[2], 0.78)
    put(c.inputs[3], 0.0)
    put(c.inputs[4], 0.75 / crust)
    most = new("ShaderNodeMath")
    most.operation = "MAXIMUM"
    link(a.outputs[0], most.inputs[0])
    link(b.outputs[0], most.inputs[1])
    heat = new("ShaderNodeMath")
    heat.operation = "MULTIPLY_ADD"
    link(most.outputs[0], heat.inputs[0])
    put(heat.inputs[1], 0.82)
    link(c.outputs[0], heat.inputs[2])
    color = ramp(new, link, heat.outputs[0], HOT)
    link(color.outputs[0], shader.inputs["Emission Color"])
    put(shader.inputs["Emission Strength"], strength)
    bump = new("ShaderNodeBump")
    bump.invert = True
    put(bump.inputs["Strength"], 0.8)
    put(bump.inputs["Distance"], 0.35)
    link(heat.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], shader.inputs["Normal"])
    return mat


def falling(name, strength):
    """Lava that falls: long streaks."""
    mat = material(name, Base_Color=(0.02, 0.01, 0.01), Roughness=0.5)
    new, link, shader = nodes(mat)
    where = new("ShaderNodeNewGeometry").outputs["Position"]
    long_ = new("ShaderNodeMapping")
    put(long_.inputs["Scale"], (1.0, 1.0, 0.10))
    link(where, long_.inputs[0])
    streaks = texture(new, link, "ShaderNodeTexNoise", 1.5, long_.outputs[0], Detail=7.0, Roughness=0.68, Distortion=0.5)
    color = ramp(new, link, streaks.outputs[0], ((0.34, HOT[1][1]), (0.46, HOT[2][1]), (0.57, HOT[3][1]), (0.69, HOT[4][1]), (0.82, HOT[5][1])))
    link(color.outputs[0], shader.inputs["Emission Color"])
    put(shader.inputs["Emission Strength"], strength)
    return mat


def materials():
    reset()
    m = {
        "obsidian": stone("Obsidian", (0.0040, 0.0032, 0.0075), (0.014, 0.011, 0.024), (0.050, 0.041, 0.078), (0.07, 0.30), 1.3, 0.16, 0.10, 0.8, 0.05),
        "slab": stone("Slab", (0.0075, 0.0060, 0.0115), (0.024, 0.019, 0.034), (0.078, 0.062, 0.098), (0.16, 0.48), 1.1, 0.24, 0.14, 0.65, 0.05),
        "basalt": stone("Basalt", (0.010, 0.009, 0.011), (0.036, 0.032, 0.037), (0.100, 0.088, 0.096), (0.5, 0.9), 0.9, 0.6, 0.35, 0.4, 0.08),
        "cliff": stone("Cliff", (0.008, 0.007, 0.009), (0.030, 0.026, 0.031), (0.085, 0.072, 0.078), (0.6, 0.95), 0.32, 0.9, 0.9, 0.35, 0.0, ((1.0, 0.14, 0.010), 2.2)),
        "brick": stone("Brick", (0.012, 0.004, 0.005), (0.046, 0.014, 0.016), (0.120, 0.044, 0.040), (0.5, 0.9), 1.2, 0.6, 0.5, 0.4, 0.07),
        "gold": material("Gold", Base_Color=(0.55, 0.27, 0.07), Metallic=1.0, Roughness=0.34),
        "iron": material("Iron", Base_Color=(0.05, 0.045, 0.05), Metallic=1.0, Roughness=0.48),
        "lake": lava("Lake", LAVA),
        "fall": falling("Fall", FALL),
        "groove": material("Groove", Base_Color=(0.006, 0.004, 0.006), Roughness=0.7),
        "coal": material("Coal", Base_Color=(0.010, 0.006, 0.005), Roughness=0.9),
        "window": material("Window", Base_Color=(0, 0, 0), Emission_Color=(1.0, 0.30, 0.05), Emission_Strength=WINDOW),
    }
    return m


# ----- The altar -----

def ring_of(b, mat, inner, outer, low, high, parts, rng, gap=0.05, uneven=0.0, start=0.0, shade=None):
    """Curved stones laid in a circle."""
    for i in range(parts):
        a0, a1 = TAU * (i + start) / parts, TAU * (i + 1 + start) / parts
        pad = gap / (inner + outer)
        a0, a1 = a0 + pad, a1 - pad
        lift_ = rng.uniform(-uneven, uneven)
        tone = rng.uniform(0.75, 1.25) if shade is None else shade
        cuts = max(1, int(round((a1 - a0) * outer / 0.7)))
        for k in range(cuts):
            p0, p1 = a0 + (a1 - a0) * k / cuts, a0 + (a1 - a0) * (k + 1) / cuts

            def at(a, r, y):
                return (r * math.sin(a), y, r * math.cos(a))
            lo, hi = low, high + lift_
            b.quad([at(p0, outer, hi), at(p1, outer, hi), at(p1, inner, hi), at(p0, inner, hi)], [(0, 0)] * 4, mat, tone)
            b.quad([at(p0, outer, lo), at(p1, outer, lo), at(p1, outer, hi), at(p0, outer, hi)], [(0, 0)] * 4, mat, tone)
            b.quad([at(p1, inner, lo), at(p0, inner, lo), at(p0, inner, hi), at(p1, inner, hi)], [(0, 0)] * 4, mat, tone)
            if k == 0:
                b.quad([at(p0, inner, lo), at(p0, outer, lo), at(p0, outer, hi), at(p0, inner, hi)], [(0, 0)] * 4, mat, tone)
            if k == cuts - 1:
                b.quad([at(p1, outer, lo), at(p1, inner, lo), at(p1, inner, hi), at(p1, outer, hi)], [(0, 0)] * 4, mat, tone)


def polar(a, r, y=0.0):
    return (r * math.sin(a), y, r * math.cos(a))


def altar(m):
    rng = RNG(5)
    b = Builder(5)
    # What lies under the joints.
    b.box((-4.55, -1.0, -4.55), (4.55, -0.10, 4.55), m["groove"], shade=1.0)
    ring_of(b, m["groove"], 2.0, 8.5, -1.0, -0.17, 1, rng, 0.0, shade=1.0)
    # The floor the dice roll over: square tiles, like the blocks of the game but of real stone.
    size = 1.5
    n = int(RING[0] / size) + 1
    for i in range(-n, n):
        for k in range(-n, n):
            x0, z0 = i * size, k * size
            far = max(math.hypot(x0 + dx, z0 + dz) for dx in (0, size) for dz in (0, size))
            if far > RING[0] - 0.05:
                continue
            g = 0.022
            up = rng.uniform(-0.012, 0.012)
            b.box((x0 + g, -0.5, z0 + g), (x0 + size - g, up, z0 + size - g), m["obsidian" if (i + k) % 2 else "slab"], shade=rng.uniform(0.7, 1.35))
    # What is left up to the ring is paved with small stones.
    ring_of(b, m["slab"], 4.6, RING[0] - 0.03, -0.5, -0.035, 40, rng, 0.05, 0.012)
    ring_of(b, m["basalt"], RING[1] + 0.03, 8.1, -0.5, 0.0, 28, rng, 0.05, 0.02)
    ring_of(b, m["obsidian"], 8.13, 9.0, -0.9, 0.14, 20, rng, 0.06, 0.03, 0.5)
    ring_of(b, m["basalt"], 8.6, 10.0, -1.9, -0.62, 22, rng, 0.07, 0.04)
    ring_of(b, m["slab"], 9.4, 11.6, -3.2, -1.5, 18, rng, 0.08, 0.06, 0.3)
    ring_of(b, m["basalt"], 10.8, 13.2, -5.2, -2.7, 16, rng, 0.10, 0.10)
    # Eight runes between the ring and the edge, cut out of gold.
    for i in range(16):
        a = TAU * (i + 0.5) / 16
        t = turned((0, 0, 0), math.degrees(a))
        for x0, x1, z0, z1 in rune(i):
            b.box((x0, 0.0, 7.58 + z0), (x1, 0.035, 7.58 + z1), m["gold"], turn=t, shade=1.0)
    b.object("Altar")
    # The groove of the ring: dark until the game lights it.
    b = Builder(6)
    ring_of(b, m["groove"], RING[0], RING[1], -0.5, -0.16, 1, rng, 0.0, 0.0, shade=1.0)
    b.object("Groove")
    b = Builder(7)
    for a in BOWLS:
        pillar(b, m, a, rng)
    b.object("Pillars")
    debris(m)


def rune(i):
    """A sign out of straight strokes: x and z of its corners."""
    rng = RNG(900 + i % 8)
    w = 0.055
    out = [(-w, w, -0.33, 0.33)]
    for side in (-1, 1):
        for z in rng.choice([-0.27, -0.09, 0.09, 0.27], int(rng.integers(1, 3)), replace=False):
            x = side * rng.uniform(0.16, 0.26)
            out.append((min(0, x), max(0, x), z - w, z + w))
            if rng.uniform() < 0.5:
                out.append((x - w, x + w, z - w, min(0.33, z + 0.24)))
    return out


def pillar(b, m, a, rng):
    """A square pillar with a bowl of coals on top."""
    x, _, z = polar(a, BOWL_RADIUS)
    t = turned((x, 0, z), math.degrees(a))
    y = -3.0

    def block(w, y0, y1, mat, shade=None):
        b.box((x - w, y0, z - w), (x + w, y1, z + w), m[mat], turn=t, shade=shade or rng.uniform(0.75, 1.3))
    block(0.95, y, -1.0, "basalt")
    block(0.78, -1.0, -0.55, "slab")
    at = -0.55
    while at < BOWL_Y - 0.9:
        tall = rng.uniform(0.55, 0.95)
        block(0.55 + rng.uniform(-0.02, 0.02), at, min(at + tall - 0.03, BOWL_Y - 0.7), "obsidian" if rng.uniform() < 0.5 else "basalt")
        at += tall
    block(0.66, BOWL_Y - 0.72, BOWL_Y - 0.60, "gold", 1.0)
    block(0.76, BOWL_Y - 0.60, BOWL_Y - 0.38, "slab")
    # The bowl: four walls that lean out.
    for side in range(4):
        q = turned((x, 0, z), math.degrees(a) + 90 * side)
        w0, w1, y0, y1 = 0.52, 0.86, BOWL_Y - 0.38, BOWL_Y + 0.10
        outer = [(x - w0, y0, z + w0), (x + w0, y0, z + w0), (x + w1, y1, z + w1), (x - w1, y1, z + w1)]
        inner = [(x + w0, y0, z + w0 - 0.1), (x - w0, y0, z + w0 - 0.1), (x - w1, y1, z + w1 - 0.1), (x + w1, y1, z + w1 - 0.1)]
        rim = [(x - w1, y1, z + w1), (x + w1, y1, z + w1), (x + w1, y1, z + w1 - 0.1), (x - w1, y1, z + w1 - 0.1)]
        for corners in (outer, inner, rim):
            b.quad([q(p) for p in corners], [(0, 0)] * 4, m["iron"], 1.0)
        spike_ = [(x + w1 - 0.16, y1 - 0.1, z + w1 - 0.16), (x + w1 + 0.03, y1 + 0.42, z + w1 + 0.03)]
        b.box(spike_[0], spike_[1], m["gold"], turn=q, shade=1.0)
    for _ in range(22):
        px, pz, s = x + rng.uniform(-0.55, 0.55), z + rng.uniform(-0.55, 0.55), rng.uniform(0.07, 0.16)
        b.box((px - s, BOWL_Y - 0.25, pz - s), (px + s, BOWL_Y + rng.uniform(-0.08, 0.10), pz + s), m["coal"], turn=turned((px, BOWL_Y, pz), rng.uniform(0, 90)))


def debris(m):
    """Chips of stone at the edge of the floor; the middle stays clear for the dice."""
    rng = RNG(8)
    b = Builder(8)
    for _ in range(260):
        a, r = rng.uniform(0, TAU), rng.uniform(7.1, 11.0)
        x, _, z = polar(a, r)
        s = 0.03 + 0.13 * rng.uniform() ** 3
        y = 0.0 if r < 8.1 else 0.12 if r < 9 else -0.62 if r < 10 else -1.5
        t1, t2 = turned((x, y, z), rng.uniform(0, 90)), turned((x, y, z), rng.uniform(-25, 25), "x")
        b.box((x - s, y - s * 0.4, z - s), (x + s, y + s * rng.uniform(0.7, 1.5), z + s), m["basalt" if rng.uniform() < 0.6 else "obsidian"], turn=lambda p: t1(t2(p)))
    b.object("Debris")


# ----- The world around it -----

def columns(m):
    """Basalt breaks into six-sided columns: cliffs of them, lower towards the lake."""
    rng = RNG(11)
    vertices, faces, shades, kinds = [], [], [], []
    size = 1.45
    for i in range(-62, 63):
        for k in range(-60, 40):
            x = i * size * 1.02
            z = (k + 0.5 * (i % 2)) * size * 1.18
            r = math.hypot(x, z)
            if r < 21 or r > 84 or z > 30:
                continue
            a = math.atan2(x, -z)
            slow = float(fbm(np.array([[x * 0.055, 0.0, z * 0.055]]), 71, 4)[0])
            # The shore comes and goes; behind it the cliffs go up in steps.
            shore = 25 + 11 * slow + (6.0 if abs(a) < 0.30 else 0.0)
            deep = r - shore
            if deep < 0:
                # Single stacks stand in the lake.
                if rng.uniform() < 0.022 * (r - 20) / 6 and abs(a) > 0.34:
                    top = LAKE + rng.uniform(0.5, 4.5)
                else:
                    continue
            else:
                top = LAKE + 1.0 + 7.5 * (1 - math.exp(-deep / 5.0)) + 0.40 * deep * (0.5 + slow) + 7.0 * max(0, slow - 0.52) * min(1, deep / 8)
            top += rng.normal(0, 0.45)
            if abs(a) < 0.24 and deep > 0:
                top = min(top, LAKE + 3.2 + rng.normal(0, 0.25))
            n = len(vertices)
            w = size * 0.60
            lean = rng.normal(0, 0.035, 2)
            for y, s in ((LAKE - 1.0, 1.0), (top - 0.10, 1.0), (top, 0.90)):
                for c in range(6):
                    t = TAU * c / 6
                    up = y - LAKE
                    vertices.append((x + w * s * math.cos(t) + lean[0] * up, -(z + w * s * math.sin(t) + lean[1] * up), y))
            for level in (0, 1):
                for c in range(6):
                    d = (c + 1) % 6
                    faces.append((n + level * 6 + c, n + level * 6 + 6 + c, n + level * 6 + 6 + d, n + level * 6 + d))
            faces.append(tuple(n + 12 + c for c in reversed(range(6))))
            shades += [float(rng.uniform(0.7, 1.3))] * 18
    data = bpy.data.meshes.new("Columns")
    data.from_pydata(vertices, [], faces)
    data.attributes.new("shade", "FLOAT", "POINT").data.foreach_set("value", np.array(shades, np.float32))
    data.materials.append(m["cliff"])
    data.update()
    import bmesh
    mesh_ = bmesh.new()
    mesh_.from_mesh(data)
    bmesh.ops.recalc_face_normals(mesh_, faces=mesh_.faces)
    mesh_.to_mesh(data)
    mesh_.free()
    obj = bpy.data.objects.new("Columns", data)
    bpy.context.scene.collection.objects.link(obj)


# Where lava falls into the lake: middle, half its width, how high it comes from.
FALLS = ((-23.0, -27.0, 2.1, 15.0), (25.0, -24.0, 2.6, 17.0), (-37.0, -9.0, 1.9, 13.0), (39.0, -3.0, 1.7, 12.0), (-9.5, -46.0, 1.3, 15.0), (14.0, -49.0, 1.5, 17.0))


def falls(m):
    rng = RNG(13)
    for x, z, w, top in FALLS:
        a = math.atan2(x, z)
        vertices, faces = [], []
        rows, cols = 40, 12
        for j in range(rows + 1):
            f = j / rows
            y = top + (LAKE - 0.3 - top) * f
            # It shoots over the edge and falls away from the cliff.
            out = 2.2 * math.sqrt(min(1, f * 1.15))
            for i in range(cols + 1):
                u = i / cols * 2 - 1
                ragged = 1 + 0.10 * math.sin(f * 9 + u * 3 + x)
                px, pz = u * w * ragged * (1 + 0.25 * f), out + 0.25 * math.sin(u * 5.0 + f * 7.0) + 0.5 * (1 - u * u)
                qx, qz = x * 0.93 + px * math.cos(a) - pz * math.sin(a), z * 0.93 - px * math.sin(a) - pz * math.cos(a)
                vertices.append((qx, -qz, y))
        for j in range(rows):
            for i in range(cols):
                n = j * (cols + 1) + i
                faces.append((n, n + 1, n + cols + 2, n + cols + 1))
        mesh("Fall", vertices, faces, m["fall"])
        LAMPS.append(((x * 0.88, LAKE + 1.2, z * 0.88), 0.20, (1.0, 0.20, 0.025), 1.9))
        LAMPS.append(((x * 0.9, (top + LAKE) / 2, z * 0.9), 0.06, (1.0, 0.20, 0.025), 2.6))


def gate(m):
    """The fortress at the end of the lake: two towers, an arch between them, horns above it."""
    rng = RNG(17)
    b = Builder(17)
    z = -37.0
    y = LAKE - 0.5
    for side in (-1, 1):
        for storey in range(7):
            w = 4.3 - 0.28 * storey
            x = side * (8.6 - 0.10 * storey)
            b.box((x - w, y + storey * 3.3, z - w), (x + w, y + storey * 3.3 + 2.95, z + w), m["brick"])
            b.box((x - w - 0.35, y + storey * 3.3 + 2.95, z - w - 0.35), (x + w + 0.35, y + storey * 3.3 + 3.32, z + w + 0.35), m["basalt"])
            if storey in (2, 3, 4, 5):
                for dx in ((-1.3, 1.3) if storey < 5 else (0.0,)):
                    b.box((x + dx - 0.36, y + storey * 3.3 + 0.7, z + w - 0.1), (x + dx + 0.36, y + storey * 3.3 + 2.3, z + w + 0.05), m["window"], shade=1.0)
                    for ex in (-0.52, 0.40):
                        b.box((x + dx + ex, y + storey * 3.3 + 0.55, z + w - 0.1), (x + dx + ex + 0.12, y + storey * 3.3 + 2.45, z + w + 0.22), m["basalt"])
        top = y + 7 * 3.3
        for dx in (-2.3, 0.0, 2.3):
            for dz in (-2.3, 0.0, 2.3):
                if dx or dz:
                    b.box((side * 7.9 + dx - 0.6, top, z + dz - 0.6), (side * 7.9 + dx + 0.6, top + rng.uniform(0.9, 1.7), z + dz + 0.6), m["brick"])
        # A horn grows out of every tower and bends over the gate.
        for i in range(22):
            f = i / 21
            a = math.radians(8 + 82 * f ** 1.3)
            hx = side * (10.6 + 3.6 * math.sin(math.pi * min(1, f * 1.05)) - 6.2 * f ** 2.2)
            hy = top - 1.0 + 15.5 * f ** 0.86
            s = 1.55 * (1 - f) ** 0.8 + 0.10
            b.box((hx - s, hy - 0.55, z - s), (hx + s, hy + 0.55, z + s), m["basalt"], turn=turned((hx, hy, z), side * (18 - 78 * f), "z"), shade=1.1)
    # The wall between them and its pointed arch, dark inside with a glow at its end.
    for i in range(-5, 6):
        for storey in range(5):
            x0, y0 = i * 0.95 - 0.475, y + storey * 3.3
            for half in range(3):
                h0 = y0 + half * 1.1
                mid = h0 + 0.55 - y
                wide = 3.3 if mid < 7.0 else 3.3 * max(0.0, 1 - (mid - 7.0) / 4.4)
                if abs(i * 0.95) < wide:
                    continue
                b.box((x0, h0, z - 1.6), (x0 + 0.93, h0 + 1.07, z + 1.4 + rng.uniform(-0.05, 0.05)), m["brick"])
    b.box((-5.4, y + 16.5, z - 2.2), (5.4, y + 17.4, z + 2.1), m["basalt"])
    for i in range(-3, 4):
        b.box((i * 1.5 - 0.42, y + 17.4, z - 0.5), (i * 1.5 + 0.42, y + 18.5 + 0.5 * (i % 2), z + 1.2), m["brick"])
    b.box((-3.6, y, z - 6.0), (3.6, y + 12.0, z - 5.9), m["fall"], shade=1.0)
    for dx in (-2.1, -0.7, 0.7, 2.1):
        b.box((dx - 0.13, y, z - 1.0), (dx + 0.13, y + 11.5, z - 0.74), m["iron"])
    for dy in (2.4, 5.0, 7.6):
        b.box((-3.3, y + dy, z - 1.05), (3.3, y + dy + 0.24, z - 0.70), m["iron"])
    # A road of slabs from the gate to the altar, broken in the middle.
    for i in range(13):
        zz = -34.0 + i * 1.95
        if 6 <= i <= 8:
            continue
        b.box((-1.7 + rng.uniform(-0.1, 0.1), LAKE - 0.6, zz), (1.7 + rng.uniform(-0.1, 0.1), -3.0 + 0.08 * i + rng.uniform(-0.12, 0.12), zz + 1.8), m["slab"],
              turn=turned((0, 0, zz), rng.uniform(-3, 3)))
    b.object("Gate")
    lamp((0, 3.0, z - 5.0), 5200, (1.0, 0.30, 0.07), 1.5)
    LAMPS.append(((0, 2.0, z - 1.0), 0.30, (1.0, 0.22, 0.03), 2.6))


def lake(m):
    b = Builder(3)
    b.quad([(-130, LAKE, 60), (130, LAKE, 60), (130, LAKE, -130), (-130, LAKE, -130)], [(0, 0)] * 4, m["lake"])
    b.object("Lake")


def lights():
    """Cold light from high behind, or everything would be one orange; and the glow of the lake from below."""
    from cinema import sun
    sun(tuple(blend((-0.50, 0.72, -0.62))), 1.5, (0.40, 0.42, 1.0), 5.0)
    light(tuple(blend((9, 19, 9))), 1250, 9.0, (0.40, 0.38, 1.0), tuple(blend((0, 0, 0))))
    light(tuple(blend((-15, 2.0, 15))), 900, 7.0, (1.0, 0.34, 0.09), tuple(blend((0, 1.0, 0))))
    background(0.05, (0.35, 0.16, 0.30))


def fire_places():
    return [polar(a, BOWL_RADIUS, BOWL_Y + 0.9) for a in BOWLS]


def fires(m):
    """What the game lights: the coals in the bowls and the ring in the floor."""
    for x, y, z in fire_places():
        FIRES.append(lamp((x, y, z), 900, (1, 1, 1), 0.45))
    glow = bpy.data.materials.new("Ring")
    glow.use_nodes = True
    tree = glow.node_tree
    tree.nodes.clear()
    node = tree.nodes.new("ShaderNodeEmission")
    where = tree.nodes.new("ShaderNodeNewGeometry")
    flow = texture(tree.nodes.new, tree.links.new, "ShaderNodeTexNoise", 2.6, where.outputs["Position"], Detail=5.0, Distortion=1.2)
    tone = ramp(tree.nodes.new, tree.links.new, flow.outputs[0], ((0.32, (0.12,) * 3), (0.66, (1, 1, 1))))
    tree.links.new(tone.outputs[0], node.inputs[0])
    node.inputs[1].default_value = 9.0
    tree.links.new(node.outputs[0], tree.nodes.new("ShaderNodeOutputMaterial").inputs[0])
    b = Builder(31)
    ring_of(b, glow, RING[0] + 0.02, RING[1] - 0.02, -0.15, -0.10, 1, RNG(1), 0.0, 0.0, shade=1.0)
    FIRES.append(b.object("Molten"))


def only_fires(on):
    """Puts out everything but those, for the pictures that only hold their light; or lights everything but them."""
    for obj in bpy.context.scene.objects:
        if obj in FIRES:
            obj.hide_render = not on
        elif obj.type == "LIGHT":
            obj.hide_render = on
    for name, strength in (("Lake", LAVA), ("Fall", FALL), ("Window", WINDOW)):
        bpy.data.materials[name].node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 0.0 if on else strength
    cliff = bpy.data.materials["Cliff"].node_tree.nodes["Principled BSDF"].inputs["Emission Color"]
    cliff.default_value = (0, 0, 0, 1) if on else (1.0, 0.16, 0.012, 1)
    background(0.0 if on else 0.05, (0.35, 0.16, 0.30))


def build():
    LAMPS.clear()
    FIRES.clear()
    m = materials()
    altar(m)
    lake(m)
    columns(m)
    falls(m)
    gate(m)
    lights()
    fires(m)


# ----- Air and film -----

def sky(rays):
    """Clouds of ash, lit from below by the lava, torn open here and there onto a cold violet night."""
    up = np.clip(rays[..., 1], 0, 1)
    q = rays / np.maximum(up + 0.13, 0.05)[..., None]
    p = np.stack([q[..., 0] * 0.55, q[..., 2] * 0.9, np.zeros_like(up)], 2)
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
    # What only the air needs, without the set: the lamps in it.
    LAMPS.clear()
    for x, z, w, top in FALLS:
        LAMPS.append(((x * 0.88, LAKE + 1.2, z * 0.88), 0.20, (1.0, 0.20, 0.025), 1.9))
        LAMPS.append(((x * 0.9, (top + LAKE) / 2, z * 0.9), 0.06, (1.0, 0.20, 0.025), 2.6))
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
