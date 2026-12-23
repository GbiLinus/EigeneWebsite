"""The dragon of Dragon Crash: built from boxes like a creature of the game, with pixel textures of its own, and drawn
sharp enough that every one of its pixels is a clean square. It flies to the right; one beat of its wings is a film.

Measures are blocks. The chest is at the origin, x is forward, y up and z towards the camera.
"""
from blocks import *

FRAMES = 24
SIZE = 576
# How many blocks the picture is wide and high: room for the tail and the wing tips in every frame of the beat.
VIEW = 9.9
# A block of the dragon has this many pixels: big ones, so they are still seen when it flies by small.
PIXELS = 8
# The middle of the picture.
MIDDLE = (-0.75, 0.42, 0.0)


# ----- Pixel textures -----

def scales(seed, dark, mid, bright, light_):
    """Rows of scales, four pixels wide, every second row moved by half a scale; light on top, dark where they overlap."""
    rng = RNG(seed)
    out = np.zeros((16, 16, 3), np.float32)
    for row in range(4):
        for column in range(4):
            tone = rng.uniform(-0.3, 0.3)
            for y in range(4):
                for x in range(4):
                    v = tone + (0.75 if y == 0 and x in (1, 2) else 0.25 if y == 1 else -0.2 if y == 2 else -0.9)
                    if x == 0 and y > 0:
                        v -= 0.45
                    color = tinted(np.array([[v]]), dark, mid, bright)[0, 0]
                    if y == 0 and x == 1 and rng.uniform() < 0.35:
                        color = rgb(light_)
                    out[row * 4 + y, (column * 4 + x + 2 * (row % 2)) % 16] = color
    return out


def plates(seed, dark, mid, bright):
    """Broad plates across the belly."""
    rng = RNG(seed)
    v = noise(rng) * 0.25
    for row in range(4):
        v[row * 4] += 0.7
        v[row * 4 + 1] += 0.2
        v[row * 4 + 3] = -0.9
    return tinted(v, dark, mid, bright)


def horn(seed, dark, mid, bright):
    rng = RNG(seed)
    v = noise(rng) * 0.35 + np.where(np.arange(16)[None] % 4 == 0, -0.6, 0.15)
    return tinted(v, dark, mid, bright)


def inside(points, q, c):
    """Which places lie in a polygon."""
    hit = np.zeros(q.shape, bool)
    for (x0, y0), (x1, y1) in zip(points, points[1:] + points[:1]):
        cross = (y0 > c) != (y1 > c)
        with np.errstate(divide="ignore", invalid="ignore"):
            hit ^= cross & (q < (x1 - x0) * (c - y0) / (y1 - y0) + x0)
    return hit


def scalloped(tips, sag):
    """The edge of the skin between the tips of the fingers: it hangs in arcs."""
    out = []
    for (x0, y0), (x1, y1) in zip(tips, tips[1:]):
        for i in range(10):
            f = i / 10
            hang = sag * 4 * f * (1 - f)
            mx, my = x0 + (x1 - x0) * f, y0 + (y1 - y0) * f
            length = math.hypot(mx, my) or 1
            out.append((mx - mx / length * hang, my - my / length * hang))
    return out + [tips[-1]]


def membrane(seed, width, height, outline, fingers):
    """The skin of a wing as pixels: ragged at its edge, darker towards the bones, with fine veins; transparent around it."""
    rng = RNG(seed)
    w, h = round(width * PIXELS), round(height * PIXELS)
    q, c = np.meshgrid((np.arange(w) + 0.5) / PIXELS, (np.arange(h) + 0.5) / PIXELS)
    solid_ = inside(outline, q, c)
    v = np.kron(rng.uniform(-1, 1, (h // 2 + 1, w // 2 + 1)), np.ones((2, 2)))[:h, :w] * 0.2 + rng.uniform(-0.3, 0.3, (h, w))
    # Lighter towards the edge, where light falls through it.
    v += np.clip(np.hypot(q, c) / max(width, height), 0, 1) * 1.1 - 0.55
    for (x0, y0), (x1, y1) in fingers:
        length = math.hypot(x1 - x0, y1 - y0)
        along = np.clip(((q - x0) * (x1 - x0) + (c - y0) * (y1 - y0)) / length ** 2, 0, 1)
        away = np.hypot(q - x0 - along * (x1 - x0), c - y0 - along * (y1 - y0))
        v -= 0.9 * np.exp(-(away / 0.16) ** 2)
        # Veins that leave the bone.
        for k in range(5):
            f = 0.15 + 0.17 * k
            bx, by = x0 + (x1 - x0) * f, y0 + (y1 - y0) * f
            vein = np.abs((q - bx) * 0.5 - (c - by) * 0.35)
            v -= 0.3 * (vein < 0.035) * (away < 0.45)
    grown = solid_.copy()
    edge = solid_ & ~(np.roll(solid_, 1, 0) & np.roll(solid_, -1, 0) & np.roll(solid_, 1, 1) & np.roll(solid_, -1, 1))
    color = tinted(v, 0x3C1460, 0x7A2CA6, 0xCB62EC)
    color[edge] = rgb(0xE79BFF) * 0.9
    return np.concatenate([color, grown[..., None].astype(np.float32)], axis=2)


# ----- A skeleton of boxes -----

# Skins of the wings are marked by how bright they are, so the light on the edges leaves them out.
SKIN = 1.25


class Joint:
    """A place that can be turned, with everything that hangs on it."""

    def __init__(self, matrix=None):
        self.matrix = np.eye(4) if matrix is None else matrix

    def move(self, x, y, z):
        step = np.eye(4)
        step[:3, 3] = (x, y, z)
        return Joint(self.matrix @ step)

    def turn(self, axis, degrees):
        c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
        i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
        step = np.eye(4)
        step[i, i], step[i, j], step[j, i], step[j, j] = c, -s, s, c
        return Joint(self.matrix @ step)

    def __call__(self, p):
        return tuple((self.matrix @ np.array([*p, 1.0]))[:3])


class Dragon:
    def __init__(self):
        reset()
        self.skin = skin("d_scales", scales(3, 0x1E1734, 0x3B2D63, 0x6A55A6, 0xA48BE0), 0.46, 0.5, spec=0.55, edge=0)
        self.dark = skin("d_dark", scales(9, 0x17112A, 0x2C214C, 0x4F3E82, 0x7D68BA), 0.5, 0.5, spec=0.5, edge=0)
        self.belly = skin("d_belly", plates(5, 0x5B4A86, 0x8E7ABF, 0xC6B4EC), 0.55, 0.4, edge=0)
        self.horn = skin("d_horn", horn(6, 0x6F6090, 0xAE9FD0, 0xEDE4FF), 0.4, 0.4, spec=0.5, edge=0)
        self.tooth = skin("d_tooth", speckled(7, 0xC9BEDC, 0xEDE6F8, 0xFFFFFF, 0.6), 0.35, 0, edge=0)
        self.mouth = skin("d_mouth", speckled(8, 0x4A0C34, 0x8A1C5A, 0xC83C88), 0.6, 0, edge=0)
        self.eye = skin("d_eye", np.concatenate([np.tile(rgb(0xF070FF), (16, 1, 1)), np.tile(rgb(0xFFE6FF), (16, 15, 1))], 1), glow=5.0, relief=0)
        self.arm = [(0.0, 0.0), (1.62, -0.10)]
        # The fingers of the outer wing: from the wrist to these tips.
        self.tips = [(2.72, 0.18), (2.42, 1.22), (1.62, 1.96), (0.46, 2.20)]
        self.fingers = [((0.0, 0.0), tip) for tip in self.tips]
        self.outer = skin("d_outer", membrane(11, 2.8125, 2.3125, [(0.0, -0.02), (1.4, 0.02)] + scalloped(self.tips, 0.36) + [(0.0, 1.2)], self.fingers), 0.6, 0.3,
                          glow=0.30, edge=0)
        inner = [(0.0, 0.0), (1.66, 0.0)] + scalloped([(1.66, 2.1), (0.95, 2.02), (0.0, 1.62)], 0.24)
        self.inner = skin("d_inner", membrane(12, 1.6875, 2.3125, inner, [((1.62, 0.0), (0.95, 2.02))]), 0.6, 0.3, glow=0.24, edge=0)

    def wing(self, b, root, side, a1, a2, a3, sweep):
        """Span runs away from the body, the chord backwards."""
        arm = root.turn("x", -side * a1).turn("y", side * sweep)

        def sheet(joint, width, height, mat):
            z = lambda q: side * q
            corners = [(0, 0, 0), (-height, 0, 0), (-height, 0, z(width)), (0, 0, z(width))]
            b.quad([joint(p) for p in corners], [(0, 1), (0, 0), (1, 0), (1, 1)], mat, SKIN)

        def bone(joint, start, end, thick, mat, lift=0.0):
            dq, dc = end[0] - start[0], end[1] - start[1]
            length = math.hypot(dq, dc)
            along = joint.move(-start[1], lift, side * start[0]).turn("y", -side * math.degrees(math.atan2(dc, dq)))
            lo, hi = sorted((0, side * length))
            b.box((-thick / 2, -thick / 2, lo), (thick / 2, thick / 2, hi), mat, turn=along, shade=1.0)
        sheet(arm.move(0, -0.03, 0), 1.6875, 2.3125, self.inner)
        bone(arm, (-0.1, 0.0), (0.85, 0.0), 0.34, self.skin)
        # The shoulder.
        b.box((-0.24, -0.22, -0.24), (0.22, 0.20, 0.24), self.skin, turn=root.turn("x", -side * a1 * 0.5), shade=1.05)
        bone(arm, (0.80, 0.0), (1.66, 0.0), 0.26, self.skin)
        outer = arm.move(0, 0, side * 1.62).turn("x", -side * a2).turn("y", side * a3)
        sheet(outer.move(0, -0.03, 0), 2.8125, 2.3125, self.outer)
        b.box((-0.16, -0.16, -0.16), (0.2, 0.16, 0.16), self.dark, turn=outer, shade=1.0)
        claw = outer.move(0.16, 0.05, 0).turn("z", 24)
        b.box((0, -0.06, -0.06), (0.26, 0.06, 0.06), self.horn, turn=claw, shade=1.0)
        b.box((0.26, -0.035, -0.035), (0.40, 0.035, 0.035), self.tooth, turn=claw, shade=1.0)
        for i, tip in enumerate(self.tips):
            first = (tip[0] * 0.55, tip[1] * 0.55)
            bone(outer, (0.0, 0.0), first, 0.17 - 0.02 * i, self.dark, 0.01)
            bone(outer, first, tip, 0.10 - 0.01 * i, self.dark, 0.01)

    def spike(self, b, joint, size):
        """A plate on the back in two steps, like a stair."""
        b.box((-0.20 * size, 0, -0.05), (0.20 * size, 0.26 * size, 0.05), self.horn, turn=joint, shade=0.85)
        b.box((-0.26 * size, 0.26 * size, -0.04), (0.04 * size, 0.50 * size, 0.04), self.horn, turn=joint, shade=1.05)

    def pose(self, phase):
        b = Builder(5, PIXELS / 16)
        beat, late = math.sin(phase), math.sin(phase - 0.75)
        body = Joint().move(0, -0.09 * math.sin(phase - 0.5), 0).turn("z", 2.5 * math.sin(phase - 0.4))
        # The trunk: chest, waist, hips.
        b.box((-0.15, -0.52, -0.50), (0.85, 0.56, 0.50), self.skin, turn=body, shade=1.0)
        b.box((0.02, -0.64, -0.38), (0.78, -0.50, 0.38), self.belly, turn=body, shade=1.0)
        b.box((-0.80, -0.42, -0.42), (-0.15, 0.50, 0.42), self.skin, turn=body, shade=0.95)
        b.box((-0.74, -0.52, -0.32), (0.02, -0.40, 0.32), self.belly, turn=body, shade=0.95)
        hips = body.move(-0.80, 0.04, 0).turn("z", -5 + 3 * late)
        b.box((-0.60, -0.40, -0.40), (0.05, 0.42, 0.40), self.skin, turn=hips, shade=0.9)
        # The shoulders, where the neck begins.
        b.box((0.36, 0.50, -0.36), (0.84, 0.70, 0.36), self.dark, turn=body, shade=1.05)
        self.spike(b, body.move(0.60, 0.69, 0), 1.0)
        self.spike(b, body.move(0.14, 0.55, 0), 1.0)
        self.spike(b, body.move(-0.36, 0.49, 0), 0.95)
        self.spike(b, hips.move(-0.28, 0.41, 0), 0.9)
        # The tail swings after the body.
        joint = hips.move(-0.58, 0.02, 0)
        for i in range(9):
            wave = 9.0 * math.sin(phase - 0.9 - 0.42 * i) * (0.5 + 0.09 * i)
            joint = joint.turn("z", wave + (3.0 if i < 3 else -2.5)).turn("y", 4.0 * math.sin(phase * 1 - 0.5 * i))
            size = 0.56 * (1 - i / 9) ** 0.75 + 0.13
            length = 0.44 - 0.012 * i
            b.box((-length - 0.02, -size / 2, -size / 2), (0.05, size / 2, size / 2), self.skin if i % 2 else self.dark, turn=joint, shade=1.0)
            if i < 5:
                b.box((-length, -size / 2 - 0.05, -size * 0.32), (0, -size / 2 + 0.02, size * 0.32), self.belly, turn=joint, shade=0.95)
            if i < 8:
                self.spike(b, joint.move(-length / 2, size / 2 - 0.02, 0), 0.82 - 0.07 * i)
            joint = joint.move(-length, 0, 0)
        # Its blade.
        b.box((-0.20, -0.22, -0.045), (0.02, 0.22, 0.045), self.horn, turn=joint, shade=1.0)
        b.box((-0.42, -0.36, -0.04), (-0.20, 0.36, 0.04), self.horn, turn=joint, shade=0.95)
        b.box((-0.62, -0.20, -0.035), (-0.42, 0.24, 0.035), self.horn, turn=joint, shade=1.05)
        b.box((-0.80, -0.06, -0.03), (-0.62, 0.10, 0.03), self.tooth, turn=joint, shade=1.05)
        # The neck: up, then level, so the head stays where it looks.
        joint = body.move(0.74, 0.18, 0)
        for i, bend in enumerate((36, -3, -7, -10, -9)):
            joint = joint.turn("z", bend + 2.4 * math.sin(phase - 0.9 - 0.3 * i))
            size = 0.66 - 0.05 * i
            b.box((-0.06, -size / 2, -size / 2), (0.40, size / 2, size / 2), self.skin if i % 2 == 0 else self.dark, turn=joint, shade=1.0)
            b.box((0.0, -size / 2 - 0.06, -size * 0.32), (0.36, -size / 2 + 0.02, size * 0.32), self.belly, turn=joint, shade=1.0)
            self.spike(b, joint.move(0.18, size / 2 - 0.02, 0), 0.86 - 0.06 * i)
            joint = joint.move(0.37, 0, 0)
        level = joint.turn("z", -14 - 1.5 * math.sin(phase - 2.2))
        self.head(b, level.move(0.02, 0.05, 0), 9 + 3 * math.sin(phase - 1.2))
        # Legs, tucked back.
        for side in (-1, 1):
            swing = 5 * math.sin(phase + (0.5 if side > 0 else 0))
            thigh = body.move(-0.95, -0.12, side * 0.44).turn("z", -52 + swing)
            b.box((-0.24, -0.62, -0.17), (0.24, 0.16, 0.17), self.skin, turn=thigh, shade=1.05)
            shin = thigh.move(-0.02, -0.56, 0).turn("z", -38)
            b.box((-0.15, -0.62, -0.13), (0.15, 0.08, 0.13), self.dark, turn=shin, shade=1.0)
            foot = shin.move(0.0, -0.58, 0).turn("z", 34)
            b.box((-0.16, -0.30, -0.16), (0.12, 0.06, 0.16), self.dark, turn=foot, shade=1.05)
            for k in (-0.10, 0.0, 0.10):
                b.box((-0.10, -0.46, k - 0.035), (0.0, -0.29, k + 0.035), self.tooth, turn=foot, shade=1.0)
            upper = body.move(0.58, -0.38, side * 0.46).turn("z", -38 + swing * 0.8)
            b.box((-0.16, -0.46, -0.12), (0.16, 0.12, 0.12), self.skin, turn=upper, shade=1.05)
            lower = upper.move(0, -0.42, 0).turn("z", -52)
            b.box((-0.11, -0.48, -0.10), (0.11, 0.06, 0.10), self.dark, turn=lower, shade=1.0)
            for k in (-0.07, 0.0, 0.07):
                b.box((-0.05, -0.62, k - 0.028), (0.04, -0.47, k + 0.028), self.tooth, turn=lower, shade=1.0)
        # The wings: the outer half follows the inner one.
        for side in (-1, 1):
            root = body.move(0.52, 0.48, side * 0.40)
            self.wing(b, root, side, 14 + 40 * beat, -10 + 30 * late, 10 - 10 * math.cos(phase), 8)
        return b.object("Dragon", 1)

    def head(self, b, h, open_):
        b.box((-0.10, -0.30, -0.36), (0.62, 0.32, 0.36), self.skin, turn=h, shade=1.1)
        b.box((0.62, -0.20, -0.27), (1.26, 0.12, 0.27), self.skin, turn=h, shade=1.0)
        b.box((1.02, 0.12, -0.21), (1.24, 0.19, 0.21), self.dark, turn=h, shade=1.1)
        for side in (-1, 1):
            # Brow, eye, nostril, cheek.
            lo, hi = sorted((side * 0.24, side * 0.42))
            b.box((0.08, 0.20, lo), (0.66, 0.36, hi), self.dark, turn=h, shade=1.15)
            lo, hi = sorted((side * 0.355, side * 0.372))
            b.box((0.34, 0.02, lo), (0.58, 0.17, hi), self.eye, turn=h, shade=1.0, shift=(0, 0))
            lo, hi = sorted((side * 0.12, side * 0.20))
            b.box((1.255, 0.0, lo), (1.27, 0.07, hi), self.mouth, turn=h, shade=0.4)
            lo, hi = sorted((side * 0.34, side * 0.44))
            b.box((-0.16, -0.24, lo), (0.22, 0.04, hi), self.dark, turn=h, shade=1.0)
            horn_ = h.move(0.02, 0.26, side * 0.24).turn("z", 26).turn("y", side * 10)
            b.box((-0.46, -0.09, -0.09), (0.10, 0.09, 0.09), self.horn, turn=horn_, shade=1.0)
            tip = horn_.move(-0.44, 0, 0).turn("z", -20)
            b.box((-0.40, -0.06, -0.06), (0.02, 0.06, 0.06), self.horn, turn=tip, shade=1.05)
            b.box((-0.62, -0.03, -0.03), (-0.40, 0.03, 0.03), self.tooth, turn=tip, shade=1.05)
            small = h.move(-0.06, -0.10, side * 0.36).turn("z", 6).turn("y", side * 26)
            b.box((-0.34, -0.05, -0.05), (0.05, 0.05, 0.05), self.horn, turn=small, shade=0.95)
            for k in range(4):
                x = 0.70 + 0.145 * k
                lo, hi = sorted((side * 0.20, side * 0.262))
                b.box((x, -0.30, lo), (x + 0.065, -0.19, hi), self.tooth, turn=h, shade=1.0)
        jaw = h.move(0.10, -0.24, 0).turn("z", -open_)
        b.box((-0.05, -0.20, -0.28), (0.55, -0.02, 0.28), self.dark, turn=jaw, shade=1.0)
        b.box((0.55, -0.17, -0.22), (1.08, -0.05, 0.22), self.belly, turn=jaw, shade=0.9)
        b.box((0.30, -0.05, -0.17), (1.0, -0.02, 0.17), self.mouth, turn=jaw, shade=1.0)
        for side in (-1, 1):
            for k in range(3):
                x = 0.66 + 0.15 * k
                lo, hi = sorted((side * 0.15, side * 0.205))
                b.box((x, -0.06, lo), (x + 0.055, 0.05, hi), self.tooth, turn=jaw, shade=1.0)


# ----- The light on its edges -----

def edges():
    """White along the edges that look up: laid over the dragon in the colour of what lights it."""
    mat = emission()
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    glow = tree.nodes["Emission"]
    worn = new("ShaderNodeBevel")
    worn.samples = 12
    worn.inputs["Radius"].default_value = 0.055
    geometry = new("ShaderNodeNewGeometry")
    dot = new("ShaderNodeVectorMath")
    dot.operation = "DOT_PRODUCT"
    link(worn.outputs[0], dot.inputs[0])
    link(geometry.outputs["Normal"], dot.inputs[1])
    sharp = new("ShaderNodeMapRange")
    sharp.inputs[1].default_value, sharp.inputs[2].default_value = 0.995, 0.86
    link(dot.outputs["Value"], sharp.inputs[0])
    split = new("ShaderNodeSeparateXYZ")
    link(worn.outputs[0], split.inputs[0])
    up = new("ShaderNodeMapRange")
    up.inputs[1].default_value, up.inputs[2].default_value = -0.3, 0.75
    up.inputs[3].default_value, up.inputs[4].default_value = 0.05, 1.0
    link(split.outputs["Z"], up.inputs[0])
    both = new("ShaderNodeMath")
    both.operation = "MULTIPLY_ADD"
    link(sharp.outputs[0], both.inputs[0])
    link(up.outputs[0], both.inputs[1])
    # A little on everything that looks up, so the light also lies on its back.
    lying = new("ShaderNodeMapRange")
    lying.inputs[1].default_value, lying.inputs[2].default_value = 0.55, 1.0
    lying.inputs[3].default_value, lying.inputs[4].default_value = 0.0, 0.22
    link(split.outputs["Z"], lying.inputs[0])
    link(lying.outputs[0], both.inputs[2])
    shade = new("ShaderNodeAttribute")
    shade.attribute_name = "shade"
    box = new("ShaderNodeMath")
    box.operation = "LESS_THAN"
    box.inputs[1].default_value = SKIN - 0.02
    link(shade.outputs["Fac"], box.inputs[0])
    only = new("ShaderNodeMath")
    only.operation = "MULTIPLY"
    link(both.outputs[0], only.inputs[0])
    link(box.outputs[0], only.inputs[1])
    link(only.outputs[0], glow.inputs[1])
    return mat


def bake(quick=False, frames=None):
    size = SIZE // 2 if quick else SIZE
    samples = 24 if quick else 40
    scene = fresh(size, size, samples)
    scene.render.filter_size = 0.9
    camera = scene.camera
    camera.data.ortho_scale = VIEW
    look(camera, tuple(blend((MIDDLE[0] + 9.5, MIDDLE[1] + 6.3, 20.0))), tuple(blend(MIDDLE)))
    background(0.32, (0.55, 0.50, 1.0))
    light(tuple(blend((5, 9, 7))), 2300, 2.5, (1.0, 0.95, 1.0))
    light(tuple(blend((8, -4, 6))), 260, 5.0, (0.75, 0.45, 1.0))
    light(tuple(blend((-8, 5, -5))), 700, 3.0, (0.65, 0.55, 1.0))
    beast = Dragon()
    edge = edges()
    layer = bpy.context.view_layer
    clean("dragon")
    clean("dragon_rim")
    with timed("dragon"):
        for i in frames or range(4 if quick else FRAMES):
            obj = beast.pose(TAU * i / (4 if quick and not frames else FRAMES))
            layer.material_override = None
            scene.cycles.samples = samples
            body = render()
            save("dragon", i, solid(body))
            layer.material_override = edge
            scene.cycles.samples = 16
            value = srgb(np.clip(render()[..., :3].mean(axis=2), 0, 1))[..., None] * np.clip(body[..., 3:4], 0, 1)
            save("dragon_rim", i, np.concatenate([np.repeat(value, 3, axis=2), value], axis=2))
            layer.material_override = None
            bpy.data.objects.remove(obj, do_unlink=True)


if __name__ == "__main__":
    bake("--quick" in sys.argv)
