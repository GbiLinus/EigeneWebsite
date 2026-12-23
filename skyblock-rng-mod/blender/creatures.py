"""A phoenix of flame, in flight and as a pair of open wings.

It is built from a few numbers: tubes along a spine, and wings that bend along their span, each joint a little behind
the one before it.
"""
import numpy as np

from studio import *
from mathutils import Matrix


def linear(rgb):
    c = np.array([(rgb >> 16 & 255) / 255, (rgb >> 8 & 255) / 255, (rgb & 255) / 255])
    return tuple(np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4))


def tube(name, points, radii, mat, sides=20, squash=None, detail=6):
    """A body along points; radii are its half thickness, squash its height against its width at each point."""
    points, radii = np.array(points, float), np.array(radii, float)
    squash = np.ones(len(points)) if squash is None else np.array(squash, float)
    n = (len(points) - 1) * detail + 1
    s = np.linspace(0, len(points) - 1, n)

    def spline(values):
        # Catmull-Rom, so the body has no kinks.
        i = np.clip(np.floor(s).astype(int), 0, len(points) - 2)
        f = (s - i).reshape([-1] + [1] * (values.ndim - 1))
        g = lambda j: values[np.clip(j, 0, len(points) - 1)]
        a, b, c, d = g(i - 1), g(i), g(i + 1), g(i + 2)
        return 0.5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f ** 2 + (3 * b - a - 3 * c + d) * f ** 3)

    path, r, q = spline(points), np.maximum(spline(radii), 0.0005), spline(squash)
    along = np.gradient(path, axis=0)
    along /= np.linalg.norm(along, axis=1)[:, None]
    side = np.cross(along, (0, 0, 1))
    side /= np.maximum(np.linalg.norm(side, axis=1), 1e-6)[:, None]
    up = np.cross(side, along)
    vertices = [tuple(path[0])]
    for i in range(n):
        for k in range(sides):
            a = TAU * k / sides
            vertices.append(tuple(path[i] + r[i] * (np.cos(a) * side[i] + np.sin(a) * q[i] * up[i])))
    vertices.append(tuple(path[-1]))
    at = lambda i, k: 1 + i * sides + k % sides
    faces = [(0, at(0, k + 1), at(0, k)) for k in range(sides)]
    faces += [(at(i, k), at(i, k + 1), at(i + 1, k + 1), at(i + 1, k)) for i in range(n - 1) for k in range(sides)]
    faces += [(len(vertices) - 1, at(n - 1, k), at(n - 1, k + 1)) for k in range(sides)]
    return mesh(name, vertices, faces, mat)


class Wing:
    """Bends points given along the span and the chord into place; side is -1 towards the eye, 1 away from it."""

    def __init__(self, shoulder, side, joints, angles, over=1, sweep=0.0):
        """over is -1 for a wing that is seen from below: its rows of feathers then lie on that side. sweep (degrees) turns
        the whole wing towards the head."""
        self.shoulder, self.side, self.joints, self.angles, self.over = np.array(shoulder, float), side, joints, angles, over
        self.cos, self.sin = np.cos(np.radians(sweep)), np.sin(np.radians(sweep))

    def at(self, span, back, lift=0.0):
        """span outwards, back towards the tail, lift off the surface."""
        y = z = 0.0
        start = 0.0
        angle = self.angles[0]
        for i, a in enumerate(self.angles):
            end = self.joints[i] if i < len(self.joints) else 1e9
            step = min(span, end) - start
            if step <= 0 and i > 0:
                break
            angle = a
            y += np.cos(a) * step
            z += np.sin(a) * step
            start = end
        lift *= self.over
        y -= np.sin(angle) * lift
        z += np.cos(angle) * lift
        x, y = -back * self.cos + y * self.sin, y * self.cos + back * self.sin
        return tuple(self.shoulder + np.array([x, self.side * y, z]))


def clear():
    scene = bpy.context.scene
    for obj in list(scene.objects):
        if obj.type == "MESH":
            data = obj.data
            bpy.data.objects.remove(obj)
            bpy.data.meshes.remove(data)


# ----- The phoenix -----

HOT = [(0.0, 0xFFF9D8), (0.18, 0xFFE27A), (0.42, 0xFFB02E), (0.68, 0xFF6A12), (0.88, 0xD9280E), (1.0, 0x8C0F12)]


# Richer: these feathers have light and shadow of their own.
RICH = [(0.0, 0xFFE89A), (0.14, 0xFFCB3C), (0.38, 0xFF9C1C), (0.64, 0xFF5A0E), (0.86, 0xDC260C), (1.0, 0x7E0C10)]


def hot(u, table=HOT):
    xs = [h[0] for h in table]
    return tuple(np.interp(u, xs, [linear(h[1])[k] for h in table]) for k in range(3))


def plumage():
    """Feathers glow from within, brightest at the root; towards their tips they fray into flames."""
    mat = bpy.data.materials.new("Plumage")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    color = tree.nodes.new("ShaderNodeVertexColor")
    color.layer_name = "Heat"
    glow = tree.nodes.new("ShaderNodeEmission")
    glow.inputs[1].default_value = 0.50
    body = tree.nodes.new("ShaderNodeBsdfDiffuse")
    add = tree.nodes.new("ShaderNodeAddShader")
    clear_ = tree.nodes.new("ShaderNodeBsdfTransparent")
    mix = tree.nodes.new("ShaderNodeMixShader")
    link = tree.links.new
    link(color.outputs["Color"], glow.inputs[0])
    link(color.outputs["Color"], body.inputs[0])
    link(glow.outputs[0], add.inputs[0])
    link(body.outputs[0], add.inputs[1])
    # The colour's alpha says how solid the feather is; noise eats the rest away.
    noise = tree.nodes.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = 9
    noise.inputs["Detail"].default_value = 3
    uv = tree.nodes.new("ShaderNodeUVMap")
    uv.uv_map = "Along"
    link(uv.outputs[0], noise.inputs["Vector"])
    math_ = tree.nodes.new("ShaderNodeMath")
    math_.operation = "ADD"
    link(noise.outputs[0], math_.inputs[0])
    link(color.outputs["Alpha"], math_.inputs[1])
    ramp = tree.nodes.new("ShaderNodeMapRange")
    ramp.inputs["From Min"].default_value = 0.52
    ramp.inputs["From Max"].default_value = 0.66
    link(math_.outputs[0], ramp.inputs[0])
    link(ramp.outputs[0], mix.inputs[0])
    link(clear_.outputs[0], mix.inputs[1])
    link(add.outputs[0], mix.inputs[2])
    link(mix.outputs[0], tree.nodes.new("ShaderNodeOutputMaterial").inputs[0])
    return mat


def fine_plumage():
    """Feathers for pictures that fill the screen: each has a shaft, slanted barbs that catch the light, darker edges, and
    a tip that splits into flames."""
    mat = bpy.data.materials.new("Fine plumage")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    link = tree.links.new

    def node(kind, **settings):
        out = tree.nodes.new(kind)
        for key, value in settings.items():
            setattr(out, key, value)
        return out

    def calc(operation, *values):
        out = node("ShaderNodeMath", operation=operation)
        for i, value in enumerate(values):
            if isinstance(value, (int, float)):
                out.inputs[i].default_value = value
            else:
                link(value, out.inputs[i])
        return out.outputs[0]

    def ramp(value, a, b, c, d):
        out = node("ShaderNodeMapRange", interpolation_type="SMOOTHSTEP")
        link(value, out.inputs[0])
        for i, number in enumerate((a, b, c, d)):
            out.inputs[i + 1].default_value = number
        return out.outputs[0]

    color = node("ShaderNodeVertexColor", layer_name="Heat")
    place = node("ShaderNodeSeparateXYZ")
    link(node("ShaderNodeUVMap", uv_map="Feather").outputs[0], place.inputs[0])
    own = node("ShaderNodeSeparateXYZ")
    link(node("ShaderNodeUVMap", uv_map="Own").outputs[0], own.inputs[0])
    u, side, seed, length = place.outputs[0], calc("ABSOLUTE", place.outputs[1]), own.outputs[0], own.outputs[1]
    # Barbs run from the shaft outwards and towards the tip; a few stick together.
    slant = calc("SUBTRACT", calc("MULTIPLY", u, length), calc("MULTIPLY", side, 0.055))
    where = node("ShaderNodeCombineXYZ")
    link(calc("MULTIPLY", slant, 26.0), where.inputs[0])
    link(calc("ADD", calc("MULTIPLY", place.outputs[1], 0.8), calc("MULTIPLY", seed, 37.0)), where.inputs[1])
    clumps = node("ShaderNodeTexNoise")
    clumps.inputs["Scale"].default_value = 1.0
    clumps.inputs["Detail"].default_value = 3
    link(where.outputs[0], clumps.inputs["Vector"])
    barbs = calc("ADD", calc("MULTIPLY", calc("SINE", calc("MULTIPLY", slant, 520.0)), 0.5), 0.5)
    relief = calc("ADD", calc("MULTIPLY", barbs, 0.45), calc("MULTIPLY", clumps.outputs[0], 1.1))
    shaft = ramp(side, 0.05, 0.13, 1.0, 0.0)
    shade = calc("MULTIPLY", ramp(relief, 0.35, 1.05, 0.50, 1.10), ramp(side, 0.55, 1.0, 1.0, 0.45))
    shade = calc("MULTIPLY", shade, calc("ADD", calc("MULTIPLY", seed, 0.30), 0.82))
    # Where it comes out from under the next row it lies in shadow.
    shade = calc("MULTIPLY", shade, ramp(u, 0.0, 0.30, 0.55, 1.0))
    shade = calc("ADD", shade, calc("MULTIPLY", shaft, 0.55))
    # Shadows of fire are red, not grey.
    deep = node("ShaderNodeCombineXYZ")
    for channel, power in enumerate((0.9, 1.6, 2.3)):
        link(calc("POWER", shade, power), deep.inputs[channel])
    tint = node("ShaderNodeVectorMath", operation="MULTIPLY")
    link(color.outputs["Color"], tint.inputs[0])
    link(deep.outputs[0], tint.inputs[1])
    bump = node("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.55
    bump.inputs["Distance"].default_value = 0.006
    link(calc("ADD", relief, calc("MULTIPLY", shaft, 0.8)), bump.inputs["Height"])
    body = node("ShaderNodeBsdfPrincipled")
    link(tint.outputs[0], body.inputs["Base Color"])
    link(tint.outputs[0], body.inputs["Emission Color"])
    link(bump.outputs[0], body.inputs["Normal"])
    body.inputs["Emission Strength"].default_value = 0.46
    body.inputs["Roughness"].default_value = 0.42
    body.inputs["Specular IOR Level"].default_value = 0.35
    # The tip splits along its barbs, not in round holes.
    split = node("ShaderNodeCombineXYZ")
    link(calc("MULTIPLY", slant, 7.0), split.inputs[0])
    link(calc("ADD", calc("MULTIPLY", place.outputs[1], 2.6), calc("MULTIPLY", seed, 91.0)), split.inputs[1])
    holes = node("ShaderNodeTexNoise")
    holes.inputs["Scale"].default_value = 1.6
    holes.inputs["Detail"].default_value = 4
    link(split.outputs[0], holes.inputs["Vector"])
    there = ramp(calc("ADD", holes.outputs[0], calc("MULTIPLY", color.outputs["Alpha"], 1.6)), 1.10, 1.20, 0.0, 1.0)
    mix = node("ShaderNodeMixShader")
    link(there, mix.inputs[0])
    link(node("ShaderNodeBsdfTransparent").outputs[0], mix.inputs[1])
    link(body.outputs[0], mix.inputs[2])
    link(mix.outputs[0], node("ShaderNodeOutputMaterial").inputs[0])
    return mat


def blades(name, feathers, mat, n=12, m=4):
    """Many feathers as one mesh. A feather is (place(u, side), heat0, heat1, fray): place gives points for u 0..1, side -1..1."""
    vertices, faces, heat, along = [], [], [], []
    table = RICH if mat.name.startswith("Fine") else HOT
    for number, (place, h0, h1, fray) in enumerate(feathers):
        base = len(vertices)
        for i in range(n + 1):
            u = i / n
            for j in range(m + 1):
                v = j / m * 2 - 1
                vertices.append(tuple(place(u, v)))
                shaft = 0.10 * (1 - abs(v)) - 0.05
                heat.append((*hot(np.clip(h0 + (h1 - h0) * u ** 0.85 - shaft, 0, 1), table), 1.0 - fray * np.clip((u - 0.45) / 0.55, 0, 1) ** 1.3))
                along.append((u * 0.9 + number * 3.7, v * 0.35 + number * 1.3))
        for i in range(n):
            for j in range(m):
                k = base + i * (m + 1) + j
                faces.append((k, k + 1, k + m + 2, k + m + 1))
    obj = mesh(name, vertices, faces, mat)
    colors = obj.data.color_attributes.new("Heat", "FLOAT_COLOR", "POINT")
    colors.data.foreach_set("color", np.array(heat, np.float32).ravel())
    index = np.empty(len(obj.data.loops), np.int32)
    obj.data.loops.foreach_get("vertex_index", index)
    layer = obj.data.uv_layers.new(name="Along")
    layer.data.foreach_set("uv", np.array(along, np.float32)[index].ravel())
    if mat.name.startswith("Fine"):
        # Where on its feather a point is, and which feather it is and how long.
        points = np.array(vertices, np.float32).reshape(len(feathers), n + 1, m + 1, 3)
        lengths = np.linalg.norm(np.diff(points[:, :, m // 2], axis=1), axis=2).sum(1)
        u, v = np.meshgrid(np.linspace(0, 1, n + 1), np.linspace(-1, 1, m + 1), indexing="ij")
        place = np.tile(np.stack([u, v], 2).reshape(-1, 2), (len(feathers), 1)).astype(np.float32)
        seeds = np.array([(k * 0.61803399 + 0.17 * np.sin(k * 12.9)) % 1.0 for k in range(len(feathers))])
        own = np.repeat(np.stack([seeds, lengths], 1), (n + 1) * (m + 1), axis=0).astype(np.float32)
        for title, values in (("Feather", place), ("Own", own)):
            obj.data.uv_layers.new(name=title).data.foreach_set("uv", values[index].ravel())
    return obj


def scales(spine, radii, first, last, rings, around, width, long, h0, h1, squash=1.0):
    """Small feathers like tiles from x = first to x = last around a body whose middle line is spine: (x, y, z) points."""
    xs = [q[0] for q in spine]
    out = []
    for ring in range(rings):
        f = ring / (rings - 1)
        x = first + (last - first) * f
        for k in range(around):
            a = TAU * (k + 0.5 * (ring % 2)) / around
            wobble = 0.012 * np.sin(k * 5.1 + ring * 2.3)

            def tile(u, v, x=x + wobble, a=a, grow=0.75 + 0.5 * f):
                here = x - long * grow * u
                r, y, z = np.interp(here, xs, radii), np.interp(here, xs, [q[1] for q in spine]), np.interp(here, xs, [q[2] for q in spine])
                w = leaf(u, width * grow) / max(r, 0.045)
                q = r + 0.004 + 0.016 * u - 0.006 * v * v
                return (here, y + np.cos(a + v * w) * q, z + np.sin(a + v * w) * q * squash)
            out.append((tile, h0 + (h1 - h0) * f, h0 + 0.26 + (h1 - h0 + 0.10) * f, 0.0))
    return out


def cap(middle, radius, axis):
    """The feathers of the head: they grow from the beak (which points along axis, 0 for x or 1 for y) to the back."""
    out = []
    for ring in range(9):
        a = 0.62 + ring * 0.25
        count = max(8, int(24 * np.sin(min(a, 1.57))))
        for k in range(count):
            b = TAU * (k + 0.5 * (ring % 2)) / count

            def tile(u, v, a=a, b=b):
                at = a + 0.55 * u
                turn = b + v * leaf(u, 0.017) / radius / max(0.3, np.sin(min(a + 0.2, 2.6)))
                q = radius * (1.015 + 0.10 * u - 0.03 * v * v)
                along, one, two = np.cos(at) * q, np.sin(at) * np.cos(turn) * q, np.sin(at) * np.sin(turn) * q
                return tuple(np.array(middle) + (np.array([along * 1.08, one * 0.95, two * 0.95]) if axis == 0 else np.array([one * 0.98, along * 1.10, two * 0.95])))
            out.append((tile, 0.02 + 0.012 * ring, 0.26 + 0.02 * ring, 0.0))
    return out


def leaf(u, width):
    """Half the width of a feather along its length."""
    return width * np.clip(u / 0.12, 0, 1) ** 0.5 * (1 - np.clip((u - 0.55) / 0.45, 0, 1) ** 2.2 * 0.92)


def feathered_wing(wing, fold, phase, side, fine=False):
    """Three rows: long flight feathers, a row over them, and small bright ones along the arm. A fine wing has more and
    thinner ones in seven rows."""
    out = []
    edge = lambda q: np.interp(q, [0, 0.36, 0.74, 1.0], [0.0, -0.06, -0.15, -0.06])

    def row(count, q0, q1, long0, long1, turn0, turn1, width, lift, h0, h1, fray):
        for i in range(count):
            f = i / (count - 1)
            q, l = q0 + (q1 - q0) * f, long0 + (long1 - long0) * f ** 1.15
            turn = turn0 + (turn1 - turn0) * f ** 1.4
            flutter = 0.05 * np.sin(phase * 2 + i * 0.9)

            def place(u, v, q=q, l=l, turn=turn, flutter=flutter, f=f):
                w = leaf(u, width) * (np.clip((1.0 - u) / 0.10, 0, 1) ** 0.6 if fine else 1.0)
                bend = turn + 0.20 * u + flutter * u
                span = q + np.cos(bend) * l * u - np.sin(bend) * v * w
                back = edge(q) + np.sin(bend) * l * u + np.cos(bend) * v * w
                # Each feather lies like a roof tile on the next.
                return wing.at(max(0.0, span * fold), back, lift + 0.014 * v - 0.05 * u * u)
            out.append((place, h0, h1, fray))

    if fine:
        row(13, 0.56, 1.02, 0.60, 0.86, 1.40, 0.14, 0.044, 0.000, 0.20, 1.02, 0.74)
        row(14, 0.03, 0.58, 0.46, 0.60, 1.64, 1.40, 0.046, 0.004, 0.20, 0.98, 0.72)
        row(22, 0.03, 0.99, 0.33, 0.40, 1.60, 0.34, 0.034, 0.018, 0.14, 0.80, 0.60)
        row(27, 0.02, 0.98, 0.21, 0.24, 1.58, 0.44, 0.025, 0.030, 0.10, 0.62, 0.16)
        row(33, 0.01, 0.98, 0.135, 0.15, 1.56, 0.52, 0.020, 0.040, 0.05, 0.46, 0.05)
        row(38, 0.00, 0.98, 0.085, 0.09, 1.55, 0.60, 0.016, 0.048, 0.02, 0.32, 0.0)
        for start in (-0.030, -0.058):
            for i in range(44):
                q = 0.01 + 0.96 * i / 43

                def small(u, v, q=q, start=start):
                    w = leaf(u, 0.014)
                    span = q + 0.05 * u + 0.78 * v * w
                    return wing.at(max(0.0, span * fold), edge(q) + start + 0.062 * u - 0.62 * v * w, 0.056 + 0.006 * v * v - 0.012 * u - 0.25 * (-0.030 - start))
                out.append((small, 0.12, 0.30, 0.0))
        return out
    row(11, 0.60, 1.02, 0.62, 0.80, 1.35, 0.18, 0.052, 0.000, 0.16, 1.02, 0.62)
    row(9, 0.06, 0.62, 0.46, 0.62, 1.62, 1.36, 0.058, 0.004, 0.16, 0.95, 0.60)
    row(13, 0.05, 0.98, 0.30, 0.34, 1.58, 0.40, 0.046, 0.022, 0.05, 0.70, 0.35)
    row(16, 0.02, 0.96, 0.15, 0.17, 1.55, 0.55, 0.036, 0.040, 0.00, 0.42, 0.10)
    return out


def phoenix_wings(phase, spread, shoulders, mat, solid_mat, lift=8, beat=40, over=1, sweep=0.0, fine=False):
    a1 = np.radians(lift + beat * np.sin(phase))
    a2 = a1 + np.radians(4 + 0.55 * beat * np.sin(phase - 0.7))
    a3 = a2 + np.radians(8 + 0.75 * beat * np.sin(phase - 1.25))
    fold = spread * (1 - 0.13 * max(0.0, np.cos(phase)))
    for s in (-1, 1):
        wing = Wing((shoulders[0], s * shoulders[1], shoulders[2]), s, (0.36 * fold, 0.74 * fold), (a1, a2, a3), over, sweep)
        blades("Wing", feathered_wing(wing, fold, phase, s, fine), mat, n=22 if fine else 12, m=6 if fine else 4)
        W = lambda q, c: wing.at(q * fold, c, 0.03)
        tube("Arm", [W(0, 0.02), W(0.36, -0.05), W(0.74, -0.14), W(0.99, -0.07)], [0.034, 0.026, 0.018, 0.004] if fine else [0.060, 0.042, 0.030, 0.008], solid_mat, 12)


def warm(rgb, glow):
    mat = material("Warm", Base_Color=linear(rgb), Roughness=0.45, Emission_Color=linear(rgb), Emission_Strength=glow)
    return mat


def fringe(streamer, reach):
    """The fine plumes on both sides of a long tail feather."""
    out = []
    for i in range(26):
        for side in (-1, 1):
            start = 0.05 + 0.86 * i / 25

            def plume(u, v, start=start, side=side):
                return streamer(min(1.0, start + 0.085 * u + v * leaf(u, 0.0065)), side * u * (1.0 - 0.25 * u) * reach)
            out.append((plume, 0.10 + 0.62 * start, 0.34 + 0.66 * start, 0.70))
    return out


def fierce(head, beak, out, up, size=0.088):
    """The eyes: a glowing slit under a dark brow. head is the middle of the head; beak, out and up are its directions."""
    ember, brow = emission(linear(0xFFF6D0), 5.0), material("Brow", Base_Color=linear(0xB03008), Roughness=0.5)
    head, beak, out, up = (np.array(q, float) for q in (head, beak, out, up))
    for s in (1, -1):
        eye = sphere(size * 0.17, tuple(head + size * (0.52 * beak + s * 0.84 * out + 0.16 * up)), ember, 24, 12)
        eye.scale = tuple(np.abs(1.5 * beak + 0.6 * out + 0.75 * up))
        line = [head + size * (a * beak + s * b * out + c * up) for a, b, c in ((0.95, 0.62, 0.20), (0.62, 0.90, 0.40), (0.10, 1.04, 0.52), (-0.35, 1.02, 0.62))]
        tube("Brow", [tuple(q) for q in line], [0.004, 0.012, 0.010, 0.002], brow, 10)


def phoenix(count, width, samples, name="phoenix", fine=False, frames=None):
    """In flight to the right. frames: only these pictures, the others stay."""
    scene = fresh(width, width * 15 // 16, samples)
    scene.cycles.transparent_max_bounces = 24
    scene.camera.data.ortho_scale = 3.4
    look(scene.camera, (4.0, -9.0, 2.6), (-0.32, 0, 0.26))
    background(0.35, linear(0xFFC890))
    light((2, -6, 8), 360, size=2.0, color=linear(0xFFF0C8))
    light((-4, 5, 3), 300, size=3.0, color=linear(0xFF7A30))
    if fine:
        light((-5, -3, -4), 260, size=2.0, color=linear(0xFF5A18))
    mat = fine_plumage() if fine else plumage()
    gold, orange, beak, eye, glint = warm(0xFFB43A, 0.38), warm(0xFF7A18, 0.4), material("Beak", Base_Color=linear(0xFFE9A8), Roughness=0.25), material("Eye", Base_Color=(0.01, 0.004, 0.0), Roughness=0.1), emission((1, 1, 0.9), 3)
    if frames is None:
        clean(name)
    for i in frames or range(count):
        clear()
        phase = TAU * i / count
        bob = -0.04 * np.sin(phase - 0.5)
        B = lambda x, y, z: (x, y, z + bob)
        tube("Body", [B(-0.40, 0, -0.03), B(-0.24, 0, -0.02), B(-0.02, 0, 0.0), B(0.17, 0, 0.05), B(0.31, 0, 0.14), B(0.42, 0, 0.20)], [0.024, 0.078, 0.128, 0.108, 0.062, 0.058] if fine else [0.03, 0.09, 0.145, 0.125, 0.075, 0.068], gold,
             squash=[0.8, 0.95, 1.05, 1.05, 1, 1])
        head = sphere(0.088, B(0.47, 0, 0.225), gold, 32, 16)
        head.scale = (1.1, 0.95, 0.95)
        if fine:
            tube("Beak", [B(0.53, 0, 0.235), B(0.59, 0, 0.234), B(0.64, 0, 0.212), B(0.655, 0, 0.165)], [0.044, 0.032, 0.018, 0.002], beak, 20, squash=[0.75, 0.75, 0.75, 1])
            tube("Jaw", [B(0.53, 0, 0.205), B(0.585, 0, 0.196), B(0.625, 0, 0.186)], [0.032, 0.020, 0.003], beak, 16, squash=[0.8, 0.8, 1])
            fierce(B(0.47, 0, 0.225), (1, 0, 0), (0, 1, 0), (0, 0, 1))
        for s in () if fine else (-1, 1):
            sphere(0.019, B(0.515, s * 0.070, 0.245), eye, 16, 10)
            sphere(0.006, B(0.524, s * 0.087, 0.252), glint, 8, 6)
        feathers = []
        # Crest, blown back.
        for k in range(5):
            a = 2.55 - k * 0.16 + 0.10 * np.sin(phase + k)
            l = 0.30 - 0.025 * abs(k - 1.5)

            def crest(u, v, a=a, l=l, k=k):
                w = leaf(u, 0.026)
                bend = a + 0.55 * u
                return B(0.44 - 0.02 * k + np.cos(bend) * l * u - np.sin(bend) * v * w, (k - 2) * 0.012 + v * 0.01, 0.295 - 0.006 * k + np.sin(bend) * l * u + np.cos(bend) * v * w)
            feathers.append((crest, 0.05, 0.85, 0.5))
        # Breast and back: small feathers like tiles.
        if fine:
            feathers += scales([(-0.40, 0, -0.03 + bob), (-0.24, 0, -0.02 + bob), (-0.02, 0, bob), (0.17, 0, 0.05 + bob), (0.31, 0, 0.14 + bob), (0.42, 0, 0.20 + bob)],
                               [0.032, 0.092, 0.150, 0.132, 0.084, 0.076], 0.44, -0.30, 22, 30, 0.021, 0.085, 0.02, 0.42)
            feathers += cap(B(0.47, 0, 0.225), 0.088, 0)
        for ring in range(0 if fine else 9):
            x = 0.30 - ring * 0.072
            r = np.interp(x, [-0.40, -0.24, -0.02, 0.17, 0.31], [0.03, 0.09, 0.148, 0.128, 0.078])
            z = np.interp(x, [-0.40, -0.02, 0.17, 0.31], [-0.03, 0.0, 0.05, 0.14])
            for k in range(14):
                a = TAU * (k + 0.5 * (ring % 2)) / 14

                def tile(u, v, x=x, r=r, z=z, a=a):
                    w = leaf(u, 0.036) / max(r, 0.05)
                    q = r * (1.0 + 0.10 * u) + 0.006
                    return B(x - 0.15 * u, np.cos(a + v * w) * q, z + np.sin(a + v * w) * q - 0.02 * u)
                feathers.append((tile, 0.02 + 0.045 * ring, 0.34 + 0.05 * ring, 0.0))
        # Tail: long streamers that wave behind, brightest in the middle.
        for k in range(7):
            f = k - 3
            l = 1.24 - 0.09 * abs(f) - (0.14 if k % 2 else 0)

            def streamer(u, v, f=f, l=l, k=k):
                # Thin like a ribbon, with an eye of flame near the end.
                w = 0.016 + 0.012 * u + 0.040 * np.exp(-((u - 0.86) / 0.075) ** 2)
                w *= np.clip((1.0 - u) / 0.05, 0, 1) ** 0.6
                wave = np.sin(phase - u * 4.6 + k * 0.7) * 0.12 * u ** 1.1
                return B(-0.34 - l * u, f * 0.05 * (0.4 + 1.6 * u) + 0.3 * v * w, -0.02 + wave + v * w - 0.02 * u + 0.092 * f * u ** 0.8)
            feathers.append((streamer, 0.08, 0.95, 0.30))
            if fine:
                feathers += fringe(streamer, 3.4)
        blades("Plumes", feathers, mat, n=26 if fine else 18, m=6 if fine else 4)
        phoenix_wings(phase, 1.0, (0.08, 0.10, 0.10 + bob), mat, orange, fine=fine)
        save(name, i, solid(render()))


def wings(count, width, samples):
    """Only the two wings, open towards the eye, for the pet to stand in front of."""
    scene = fresh(width, width // 2, samples)
    scene.cycles.transparent_max_bounces = 24
    scene.camera.data.ortho_scale = 3.36
    look(scene.camera, (-10, 0, 0.6), (0, 0, 0.17))
    background(0.35, linear(0xFFC890))
    light((-6, 0, 7), 420, size=3.0, color=linear(0xFFF0C8))
    light((5, 0, -2), 260, size=3.0, color=linear(0xFF6A20))
    mat, orange = plumage(), warm(0xFFB040, 0.6)
    clean("wings")
    for i in range(count):
        clear()
        phase = TAU * i / count
        # Upright wings: the chord points down, so turn them about the span.
        phoenix_wings(phase, 1.0, (0.0, 0.10, 0.0), mat, orange, lift=33, beat=6)
        for obj in bpy.context.scene.objects:
            if obj.type == "MESH":
                obj.rotation_euler = (0, np.radians(-74), 0)
        save("wings", i, solid(render()))


def upright(name, poses, width, samples, frames=None):
    """Risen from the fire, its breast towards the eye and its head in profile. A pose is (phase, spread, sweep, beat, tail)."""
    scene = fresh(width, width, samples)
    scene.cycles.transparent_max_bounces = 24
    scene.camera.data.ortho_scale = 4.2
    look(scene.camera, (10, 0, 0.4), (0, 0, 0.16))
    background(0.35, linear(0xFFC890))
    light((6, -2, 7), 420, size=3.0, color=linear(0xFFF0C8))
    light((5, 3, -3), 200, size=3.0, color=linear(0xFF6A20))
    light((-5, 0, 3), 300, size=3.0, color=linear(0xFF8A30))
    mat = fine_plumage()
    gold, orange, beak = warm(0xE08A20, 0.2), warm(0xE07818, 0.2), material("Beak", Base_Color=linear(0xFFD98A), Roughness=0.22)
    if frames is None:
        clean(name)
    for i in frames or range(len(poses)):
        phase, spread, sweep, beat, tail = poses[i]
        clear()
        # Built lying down with its head to the right and its breast below, then stood up.
        spine = [(-0.44, 0, 0.02), (-0.26, 0, 0.0), (-0.02, 0, -0.03), (0.17, 0, -0.02), (0.32, -0.015, 0.0), (0.45, 0.0, -0.01)]
        tube("Body", spine, [0.026, 0.076, 0.124, 0.106, 0.056, 0.050], gold, squash=[0.8, 0.95, 1, 1, 1, 1])
        head = sphere(0.088, (0.505, 0.030, -0.015), gold, 32, 16)
        head.scale = (0.98, 1.12, 0.95)
        tube("Beak", [(0.512, 0.095, -0.015), (0.512, 0.155, -0.015), (0.490, 0.200, -0.015), (0.445, 0.212, -0.015)], [0.044, 0.032, 0.018, 0.002], beak, 20)
        tube("Jaw", [(0.482, 0.095, -0.015), (0.474, 0.150, -0.015), (0.462, 0.188, -0.015)], [0.032, 0.020, 0.003], beak, 16)
        fierce((0.505, 0.030, -0.015), (0, 1, 0), (0, 0, 1), (1, 0, 0))
        feathers = []
        for k in range(6):
            a = 2.25 - k * 0.20 + 0.08 * np.sin(phase + k)
            l = 0.36 - 0.03 * abs(k - 2)

            def crest(u, v, a=a, l=l, k=k):
                w = leaf(u, 0.027)
                bend = a + 0.55 * u
                # Up from the crown and blown to the back of the head.
                return (0.575 - 0.012 * k + np.sin(bend) * l * u + np.cos(bend) * v * w, 0.035 - 0.022 * k + np.cos(bend) * l * u - np.sin(bend) * v * w, -0.015 - 0.008 * k + v * 0.01)
            feathers.append((crest, 0.05, 0.85, 0.5))
        feathers += scales([(-0.44, 0, 0.02), (-0.26, 0, 0.0), (-0.02, 0, -0.03), (0.17, 0, -0.02), (0.32, -0.015, 0.0), (0.45, 0.0, -0.01)],
                           [0.034, 0.094, 0.146, 0.128, 0.072, 0.064], 0.46, -0.36, 25, 30, 0.021, 0.085, 0.05, 0.46)
        feathers += cap((0.505, 0.030, -0.015), 0.090, 1)
        for k in range(9):
            f = k - 4
            l = (1.30 - 0.055 * abs(f) - (0.16 if k % 2 else 0)) * (0.45 + 0.55 * tail)

            def streamer(u, v, f=f, l=l, k=k):
                w = 0.018 + 0.014 * u + 0.046 * np.exp(-((u - 0.86) / 0.075) ** 2)
                w *= np.clip((1.0 - u) / 0.05, 0, 1) ** 0.6
                wave = np.sin(phase - u * 4.6 + k * 0.7) * 0.10 * u ** 1.1
                return (-0.36 - l * u, f * (0.018 + 0.125 * tail * u ** 0.9) + wave + v * w, 0.02 + 0.012 * f * u + 0.2 * v * w)
            feathers.append((streamer, 0.08, 0.95, 0.30))
            feathers += fringe(streamer, 3.4)
        blades("Plumes", feathers, mat, n=26, m=6)
        phoenix_wings(phase, 1.22 * spread, (0.12, 0.08, 0.02), mat, orange, lift=6, beat=beat, over=-1, sweep=sweep + 0.7 * beat * np.sin(phase), fine=True)
        for obj in bpy.context.scene.objects:
            if obj.type == "MESH":
                obj.matrix_world = Matrix.Rotation(np.radians(-82), 4, "Y") @ obj.matrix_basis
        save(name, i, solid(render()))


def risen(count):
    """Its wings close to its body, then thrown open."""
    out = []
    for i in range(count):
        u = i / count
        open_ = u * u * (3 - 2 * u)
        out.append((-1.3 * (1 - open_), 0.34 + 0.66 * open_, -62 + 100 * open_, 17 * open_, open_))
    return out


def hovering(count):
    return [(TAU * i / count, 1.0, 38, 17, 1.0) for i in range(count)]


def bake(quick, only=None):
    samples = 8 if quick else 48
    jobs = {
        "phoenix": lambda: phoenix(4 if quick else 16, 192 if quick else 448, samples),
        "phoenix_far": lambda: phoenix(4 if quick else 16, 384 if quick else 1344, samples, "phoenix_far", True),
        "phoenix_rise": lambda: upright("phoenix_rise", risen(4 if quick else 15), 384 if quick else 1024, samples),
        "phoenix_hover": lambda: upright("phoenix_hover", hovering(4 if quick else 20), 384 if quick else 1024, samples),
        "wings": lambda: wings(3 if quick else 10, 272 if quick else 656, samples),
    }
    for name, job in jobs.items():
        if not only or name in only:
            with timed(name):
                job()
