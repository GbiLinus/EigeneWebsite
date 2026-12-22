"""The two creatures: a dragon that beats its wings, and a phoenix of flame, in flight and as a pair of open wings.

Both are built from a few numbers: tubes along a spine, and wings that bend along their span, each joint a little
behind the one before it. The dragon comes twice: lit as it is, and only the light on its edges, which the game tints.
"""
import numpy as np

from studio import *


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

    def __init__(self, shoulder, side, joints, angles):
        self.shoulder, self.side, self.joints, self.angles = np.array(shoulder, float), side, joints, angles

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
        y -= np.sin(angle) * lift
        z += np.cos(angle) * lift
        x = -back
        return tuple(self.shoulder + np.array([x, self.side * y, z]))


# ----- The dragon -----

def scales():
    mat = material("Scales", Base_Color=linear(0x3A2D4E), Roughness=0.42, Specular_IOR_Level=0.6)
    tree = mat.node_tree
    node = tree.nodes["Principled BSDF"]
    cells = tree.nodes.new("ShaderNodeTexVoronoi")
    cells.inputs["Scale"].default_value = 26
    bump = tree.nodes.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.55
    bump.inputs["Distance"].default_value = 0.03
    coord = tree.nodes.new("ShaderNodeTexCoord")
    tree.links.new(coord.outputs["Object"], cells.inputs["Vector"])
    tree.links.new(cells.outputs["Distance"], bump.inputs["Height"])
    tree.links.new(bump.outputs[0], node.inputs["Normal"])
    return mat


def dragon_pose(phase, mats, folded=0.0):
    """One moment of the beat. Forward is x, up is z; the chest is at the origin."""
    skin, belly, bone, membrane, glow, tooth = mats
    beat = np.sin(phase)
    bob = -0.035 * np.sin(phase - 0.5)
    B = lambda x, y, z: (x, y, z + bob)

    # Spine: tail, body, neck in one.
    tail = []
    for i in range(7):
        u = 1 - i / 6
        tail.append(B(-0.42 - 0.80 * u, 0.05 * np.sin(phase * 1 - 2.2 * u) * u, 0.02 + 0.13 * np.sin(phase - 1.0 - 2.6 * u) * u ** 1.2 + 0.06 * u))
    body = [B(-0.24, 0, 0.0), B(-0.02, 0, 0.0), B(0.16, 0, 0.03)]
    nod = 0.03 * np.sin(phase - 0.9)
    neck = [B(0.32, 0, 0.12), B(0.45, 0, 0.23 + nod * 0.5), B(0.57, 0, 0.29 + nod)]
    spine = tail + body + neck
    radii = [0.006, 0.022, 0.036, 0.052, 0.070, 0.090, 0.115, 0.165, 0.185, 0.150, 0.105, 0.082, 0.078]
    tube("Spine", spine, radii, skin, squash=[1.0] * 7 + [1.05, 1.1, 1.05, 1.05, 1.0, 1.0])
    # Tail blade.
    t0, t1 = np.array(spine[0]), np.array(spine[1])
    d = (t0 - t1) / np.linalg.norm(t0 - t1)
    mesh("Blade", [tuple(t1 - d * 0.02), tuple(t0 + np.array([0, 0, 0.10]) - d * 0.02), tuple(t0 + d * 0.16), tuple(t0 - np.array([0, 0, 0.07]) - d * 0.02)],
         [(0, 1, 2, 3)], bone, smooth=False)
    # Plates of the belly.
    for i in range(9):
        u = i / 8
        x = -0.30 + 0.56 * u
        r = np.interp(x, [-0.42, -0.24, -0.02, 0.16, 0.32], [0.115, 0.165, 0.185, 0.150, 0.105])
        zc = np.interp(x, [-0.42, -0.02, 0.16, 0.32], [0.02, 0.0, 0.03, 0.12])
        plate = sphere(1, B(x, 0, zc - r * 0.62), belly, 24, 12)
        plate.scale = (0.045, r * 0.72, r * 0.48)

    # Head: skull, snout, jaw, brow, horns, eyes.
    hx, hz = 0.63, 0.31 + nod + bob
    H = lambda x, y, z: (hx + x, y, hz + z)
    tube("Skull", [H(-0.09, 0, -0.01), H(0.00, 0, 0.015), H(0.09, 0, 0.0), H(0.20, 0, -0.025), H(0.285, 0, -0.035)], [0.07, 0.10, 0.088, 0.058, 0.040], skin,
         squash=[1, 0.9, 0.82, 0.72, 0.75])
    tube("Jaw", [H(-0.02, 0, -0.06), H(0.08, 0, -0.088), H(0.18, 0, -0.105), H(0.25, 0, -0.102)], [0.06, 0.055, 0.040, 0.020], belly, squash=[0.6, 0.5, 0.5, 0.6])
    for s in (-1, 1):
        tube("Horn", [H(-0.03, s * 0.055, 0.06), H(-0.12, s * 0.085, 0.115), H(-0.23, s * 0.10, 0.125), H(-0.33, s * 0.085, 0.165)], [0.030, 0.023, 0.014, 0.002], bone, 10)
        tube("Horn2", [H(-0.05, s * 0.085, -0.01), H(-0.13, s * 0.12, 0.0), H(-0.20, s * 0.13, 0.02)], [0.020, 0.012, 0.002], bone, 10)
        tube("Brow", [H(-0.01, s * 0.075, 0.062), H(0.05, s * 0.080, 0.062), H(0.115, s * 0.058, 0.036)], [0.018, 0.020, 0.008], skin, 10)
        eye = sphere(1, H(0.055, s * 0.078, 0.030), glow, 20, 12)
        eye.scale = (0.030, 0.014, 0.015)
        nostril = sphere(0.010, H(0.262, s * 0.026, -0.012), bone, 12, 8)
        for k in range(4):
            x = 0.12 + k * 0.042
            tube("Tooth", [H(x, s * (0.060 - k * 0.008), -0.048), H(x + 0.004, s * (0.058 - k * 0.008), -0.082)], [0.008, 0.001], tooth, 6)
    # Spikes along the back.
    path = np.array(spine)
    for i in range(22):
        u = 0.06 + 0.90 * i / 21
        s = u * (len(path) - 1)
        j = int(s)
        f = s - j
        p = path[j] * (1 - f) + path[min(j + 1, len(path) - 1)] * f
        r = np.interp(s, range(len(radii)), radii)
        h = 0.035 + 0.055 * np.sin(np.pi * min(1, u * 1.05)) * (1.15 if i % 2 else 0.85)
        top = p + (0, 0, r * 0.98)
        tube("Spike", [top + (0.018, 0, -0.012), top + (0.0, 0, h * 0.5), top + (-0.030, 0, h)], [0.017, 0.010, 0.001], bone, 8)

    # Legs, tucked back in flight.
    for s in (-1, 1):
        swing = 0.02 * np.sin(phase + (0.4 if s > 0 else 0))
        tube("Thigh", [B(-0.24, s * 0.12, -0.02), B(-0.30, s * 0.155, -0.14 + swing), B(-0.43, s * 0.15, -0.19 + swing), B(-0.52, s * 0.145, -0.185 + swing)], [0.085, 0.062, 0.030, 0.026], skin, 14)
        tube("Fore", [B(0.13, s * 0.11, -0.05), B(0.10, s * 0.14, -0.155 + swing), B(-0.01, s * 0.14, -0.195 + swing)], [0.055, 0.036, 0.020], skin, 14)
        for k in (-1, 0, 1):
            tube("Claw", [B(-0.51, s * 0.145 + k * 0.018, -0.19 + swing), B(-0.585, s * 0.145 + k * 0.026, -0.205 + swing)], [0.013, 0.002], tooth, 6)
            tube("Claw", [B(-0.005, s * 0.14 + k * 0.014, -0.20 + swing), B(-0.055, s * 0.14 + k * 0.020, -0.215 + swing)], [0.010, 0.002], tooth, 6)

    # Wings: arm, forearm, four fingers and the skin between them.
    a1 = np.radians(12 + 42 * beat)
    a2 = a1 + np.radians(-8 + 26 * np.sin(phase - 0.75))
    a3 = a2 + np.radians(-6 + 34 * np.sin(phase - 1.35))
    fold = 1 - 0.16 * max(0.0, np.cos(phase)) - 0.5 * folded
    for s in (-1, 1):
        wing = Wing(B(0.10, s * 0.10, 0.13), s, (0.40 * fold, 0.78 * fold), (a1, a2, a3))
        W = lambda q, c, l=0.0: wing.at(q * fold, c, l)
        shoulder, elbow, wrist = (0, 0.0), (0.40, -0.03), (0.78, -0.17)
        tips = [(1.52, 0.10), (1.36, 0.50), (1.02, 0.74), (0.62, 0.80)]
        tube("Arm", [W(*shoulder), W(0.2, -0.01), W(*elbow)], [0.052, 0.036, 0.030], skin, 12)
        tube("Forearm", [W(*elbow), W(0.6, -0.11), W(*wrist)], [0.030, 0.024, 0.024], skin, 12)
        tube("Thumb", [W(*wrist), W(0.80, -0.24, 0.02), W(0.84, -0.29, 0.03)], [0.018, 0.012, 0.001], tooth, 8)

        def finger(tip, u):
            # Fingers bow a little.
            q = wrist[0] + (tip[0] - wrist[0]) * u
            c = wrist[1] + (tip[1] - wrist[1]) * u - 0.05 * np.sin(np.pi * u)
            return q, c

        for tip in tips:
            tube("Finger", [W(*finger(tip, u)) for u in (0, 0.33, 0.66, 1.0)], [0.017, 0.012, 0.008, 0.002], skin, 8)
        # The last panel hangs between the lowest finger and the body.
        inner = (0.04, 0.44)
        panels = [(lambda u, t=tips[i]: finger(t, u), lambda u, t=tips[i + 1]: finger(t, u)) for i in range(3)]
        for a, b in panels:
            skin_panel(W, a, b, membrane, beat_speed=np.cos(phase))
        low = lambda u, t=tips[3]: finger(t, u)

        def root(u):
            # Along the arm to the shoulder, then down the flank.
            if u < 0.55:
                v = u / 0.55
                return (wrist[0] * (1 - v), wrist[1] * (1 - v))
            v = (u - 0.55) / 0.45
            return (inner[0] * v, inner[1] * v)
        skin_panel(W, low, root, membrane, beat_speed=np.cos(phase), scallop=0.20)


def skin_panel(W, a, b, mat, beat_speed, scallop=0.17, n=14, m=12):
    """The skin between two fingers; its free edge hangs in, and the air blows it out against the beat."""
    vertices, faces = [], []
    for i in range(n + 1):
        for j in range(m + 1):
            v = j / m
            u = i / n * (1 - scallop * np.sin(np.pi * v))
            (q0, c0), (q1, c1) = a(u), b(u)
            q, c = q0 + (q1 - q0) * v, c0 + (c1 - c0) * v
            vertices.append(W(q, c, -0.055 * beat_speed * np.sin(np.pi * v) * u))
    for i in range(n):
        for j in range(m):
            k = i * (m + 1) + j
            faces.append((k, k + 1, k + m + 2, k + m + 1))
    mesh("Skin", vertices, faces, mat)


def membrane_material():
    mat = material("Membrane", Base_Color=linear(0x7A4FA8), Roughness=0.55, Specular_IOR_Level=0.3, Transmission_Weight=0.0)
    tree = mat.node_tree
    node = tree.nodes["Principled BSDF"]
    back = tree.nodes.new("ShaderNodeBsdfTranslucent")
    back.inputs[0].default_value = (*linear(0xB070E8), 1)
    mix = tree.nodes.new("ShaderNodeMixShader")
    mix.inputs[0].default_value = 0.4
    out = [n for n in tree.nodes if n.type == "OUTPUT_MATERIAL"][0]
    tree.links.new(node.outputs[0], mix.inputs[1])
    tree.links.new(back.outputs[0], mix.inputs[2])
    tree.links.new(mix.outputs[0], out.inputs[0])
    return mat


def clear():
    scene = bpy.context.scene
    for obj in list(scene.objects):
        if obj.type == "MESH":
            data = obj.data
            bpy.data.objects.remove(obj)
            bpy.data.meshes.remove(data)


def dragon(count, width, samples):
    scene = fresh(width, width, samples)
    camera = scene.camera
    camera.data.ortho_scale = 2.84
    # From the side, a little ahead and above.
    look(camera, (4.2, -9.2, 3.0), (-0.12, 0, 0.17))
    mats = (scales(), material("Belly", Base_Color=linear(0x6B5A86), Roughness=0.5), material("Bone", Base_Color=linear(0x8D7AA8), Roughness=0.35),
            membrane_material(), emission(linear(0xF0A0FF), 6.0), material("Tooth", Base_Color=linear(0xE6DCF2), Roughness=0.3))
    background(0.42, linear(0xB9A6E8))
    light((3, -7, 7), 620, size=3.0)
    light((6, -3, -2), 120, size=4.0, color=linear(0xC08CFF))
    edge = edge_light()
    layer = bpy.context.view_layer
    clean("dragon")
    clean("dragon_rim")
    for i in range(count):
        clear()
        dragon_pose(TAU * i / count, mats)
        layer.material_override = None
        scene.cycles.samples = samples
        save("dragon", i, solid(render()))
        layer.material_override = edge
        scene.cycles.samples = max(8, samples // 3)
        rim = render()
        value = srgb(np.clip(rim[..., :3].mean(axis=2), 0, 1))[..., None]
        save("dragon_rim", i, np.concatenate([np.repeat(value, 3, axis=2), value], axis=2))


def edge_light():
    """White where a surface turns away from the eye and up: the light on the edges."""
    mat = emission()
    tree = mat.node_tree
    glow = tree.nodes["Emission"]
    link = tree.links.new
    facing = tree.nodes.new("ShaderNodeLayerWeight")
    facing.inputs["Blend"].default_value = 0.35
    power = tree.nodes.new("ShaderNodeMath")
    power.operation = "POWER"
    power.inputs[1].default_value = 2.6
    geometry = tree.nodes.new("ShaderNodeNewGeometry")
    split = tree.nodes.new("ShaderNodeSeparateXYZ")
    up = tree.nodes.new("ShaderNodeMapRange")
    up.inputs["From Min"].default_value = -0.7
    up.inputs["From Max"].default_value = 0.8
    up.inputs["To Min"].default_value = 0.25
    up.inputs["To Max"].default_value = 1.4
    both = tree.nodes.new("ShaderNodeMath")
    both.operation = "MULTIPLY"
    link(facing.outputs["Facing"], power.inputs[0])
    link(geometry.outputs["Normal"], split.inputs[0])
    link(split.outputs["Z"], up.inputs[0])
    link(power.outputs[0], both.inputs[0])
    link(up.outputs[0], both.inputs[1])
    link(both.outputs[0], glow.inputs[1])
    return mat


# ----- The phoenix -----

HOT = [(0.0, 0xFFF9D8), (0.18, 0xFFE27A), (0.42, 0xFFB02E), (0.68, 0xFF6A12), (0.88, 0xD9280E), (1.0, 0x8C0F12)]


def hot(u):
    xs = [h[0] for h in HOT]
    return tuple(np.interp(u, xs, [linear(h[1])[k] for h in HOT]) for k in range(3))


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


def blades(name, feathers, mat, n=12, m=4):
    """Many feathers as one mesh. A feather is (place(u, side), heat0, heat1, fray): place gives points for u 0..1, side -1..1."""
    vertices, faces, heat, along = [], [], [], []
    for number, (place, h0, h1, fray) in enumerate(feathers):
        base = len(vertices)
        for i in range(n + 1):
            u = i / n
            for j in range(m + 1):
                v = j / m * 2 - 1
                vertices.append(tuple(place(u, v)))
                shaft = 0.10 * (1 - abs(v)) - 0.05
                heat.append((*hot(np.clip(h0 + (h1 - h0) * u ** 0.85 - shaft, 0, 1)), 1.0 - fray * np.clip((u - 0.45) / 0.55, 0, 1) ** 1.3))
                along.append((u * 0.9 + number * 3.7, v * 0.35 + number * 1.3))
        for i in range(n):
            for j in range(m):
                k = base + i * (m + 1) + j
                faces.append((k, k + 1, k + m + 2, k + m + 1))
    obj = mesh(name, vertices, faces, mat)
    colors = obj.data.color_attributes.new("Heat", "FLOAT_COLOR", "POINT")
    colors.data.foreach_set("color", np.array(heat, np.float32).ravel())
    layer = obj.data.uv_layers.new(name="Along")
    index = np.empty(len(obj.data.loops), np.int32)
    obj.data.loops.foreach_get("vertex_index", index)
    layer.data.foreach_set("uv", np.array(along, np.float32)[index].ravel())
    return obj


def leaf(u, width):
    """Half the width of a feather along its length."""
    return width * np.clip(u / 0.12, 0, 1) ** 0.5 * (1 - np.clip((u - 0.55) / 0.45, 0, 1) ** 2.2 * 0.92)


def feathered_wing(wing, fold, phase, side):
    """Three rows: long flight feathers, a row over them, and small bright ones along the arm."""
    out = []
    edge = lambda q: np.interp(q, [0, 0.36, 0.74, 1.0], [0.0, -0.06, -0.15, -0.06])

    def row(count, q0, q1, long0, long1, turn0, turn1, width, lift, h0, h1, fray):
        for i in range(count):
            f = i / (count - 1)
            q, l = q0 + (q1 - q0) * f, long0 + (long1 - long0) * f ** 1.15
            turn = turn0 + (turn1 - turn0) * f ** 1.4
            flutter = 0.05 * np.sin(phase * 2 + i * 0.9)

            def place(u, v, q=q, l=l, turn=turn, flutter=flutter, f=f):
                w = leaf(u, width)
                bend = turn + 0.20 * u + flutter * u
                span = q + np.cos(bend) * l * u - np.sin(bend) * v * w
                back = edge(q) + np.sin(bend) * l * u + np.cos(bend) * v * w
                # Each feather lies like a roof tile on the next.
                return wing.at(max(0.0, span * fold), back, lift + 0.014 * v - 0.05 * u * u)
            out.append((place, h0, h1, fray))

    row(11, 0.60, 1.02, 0.62, 0.80, 1.35, 0.18, 0.052, 0.000, 0.16, 1.02, 0.62)
    row(9, 0.06, 0.62, 0.46, 0.62, 1.62, 1.36, 0.058, 0.004, 0.16, 0.95, 0.60)
    row(13, 0.05, 0.98, 0.30, 0.34, 1.58, 0.40, 0.046, 0.022, 0.05, 0.70, 0.35)
    row(16, 0.02, 0.96, 0.15, 0.17, 1.55, 0.55, 0.036, 0.040, 0.00, 0.42, 0.10)
    return out


def phoenix_wings(phase, spread, shoulders, mat, solid_mat, lift=8, beat=40):
    a1 = np.radians(lift + beat * np.sin(phase))
    a2 = a1 + np.radians(4 + 0.55 * beat * np.sin(phase - 0.7))
    a3 = a2 + np.radians(8 + 0.75 * beat * np.sin(phase - 1.25))
    fold = spread * (1 - 0.13 * max(0.0, np.cos(phase)))
    for s in (-1, 1):
        wing = Wing((shoulders[0], s * shoulders[1], shoulders[2]), s, (0.36 * fold, 0.74 * fold), (a1, a2, a3))
        blades("Wing", feathered_wing(wing, fold, phase, s), mat)
        W = lambda q, c: wing.at(q * fold, c, 0.03)
        tube("Arm", [W(0, 0.02), W(0.36, -0.05), W(0.74, -0.14), W(0.99, -0.07)], [0.060, 0.042, 0.030, 0.008], solid_mat, 12)


def warm(rgb, glow):
    mat = material("Warm", Base_Color=linear(rgb), Roughness=0.45, Emission_Color=linear(rgb), Emission_Strength=glow)
    return mat


def phoenix(count, width, samples):
    """In flight to the right."""
    scene = fresh(width, width * 15 // 16, samples)
    scene.cycles.transparent_max_bounces = 24
    scene.camera.data.ortho_scale = 3.4
    look(scene.camera, (4.0, -9.0, 2.6), (-0.32, 0, 0.26))
    background(0.35, linear(0xFFC890))
    light((2, -6, 8), 360, size=2.0, color=linear(0xFFF0C8))
    light((-4, 5, 3), 300, size=3.0, color=linear(0xFF7A30))
    mat = plumage()
    gold, orange, beak, eye, glint = warm(0xFFB43A, 0.38), warm(0xFF7A18, 0.4), material("Beak", Base_Color=linear(0xFFE9A8), Roughness=0.25), material("Eye", Base_Color=(0.01, 0.004, 0.0), Roughness=0.1), emission((1, 1, 0.9), 3)
    clean("phoenix")
    for i in range(count):
        clear()
        phase = TAU * i / count
        bob = -0.04 * np.sin(phase - 0.5)
        B = lambda x, y, z: (x, y, z + bob)
        tube("Body", [B(-0.40, 0, -0.03), B(-0.24, 0, -0.02), B(-0.02, 0, 0.0), B(0.17, 0, 0.05), B(0.31, 0, 0.14), B(0.42, 0, 0.20)], [0.03, 0.09, 0.145, 0.125, 0.075, 0.068], gold,
             squash=[0.8, 0.95, 1.05, 1.05, 1, 1])
        head = sphere(0.088, B(0.47, 0, 0.225), gold, 32, 16)
        head.scale = (1.1, 0.95, 0.95)
        tube("Beak", [B(0.535, 0, 0.225), B(0.60, 0, 0.215), B(0.655, 0, 0.175)], [0.042, 0.027, 0.003], beak, 12, squash=[0.9, 0.9, 1])
        for s in (-1, 1):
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
        for ring in range(9):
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
        blades("Plumes", feathers, mat, n=18)
        phoenix_wings(phase, 1.0, (0.08, 0.10, 0.10 + bob), mat, orange)
        save("phoenix", i, solid(render()))


def wings(count, width, samples):
    """Only the two wings, open towards the eye, for the pet to stand in front of."""
    scene = fresh(width, width // 2, samples)
    scene.cycles.transparent_max_bounces = 24
    scene.camera.data.ortho_scale = 2.95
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


def bake(quick, only=None):
    samples = 8 if quick else 48
    jobs = {
        "dragon": lambda: dragon(4 if quick else 16, 160 if quick else 224, samples),
        "phoenix": lambda: phoenix(4 if quick else 16, 192 if quick else 448, samples),
        "wings": lambda: wings(3 if quick else 10, 240 if quick else 576, samples),
    }
    for name, job in jobs.items():
        if not only or name in only:
            with timed(name):
                job()
