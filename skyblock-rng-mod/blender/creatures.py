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


def phoenix_wings(phase, spread, shoulders, mat, solid_mat, lift=8, beat=40, over=1, sweep=0.0):
    a1 = np.radians(lift + beat * np.sin(phase))
    a2 = a1 + np.radians(4 + 0.55 * beat * np.sin(phase - 0.7))
    a3 = a2 + np.radians(8 + 0.75 * beat * np.sin(phase - 1.25))
    fold = spread * (1 - 0.13 * max(0.0, np.cos(phase)))
    for s in (-1, 1):
        wing = Wing((shoulders[0], s * shoulders[1], shoulders[2]), s, (0.36 * fold, 0.74 * fold), (a1, a2, a3), over, sweep)
        blades("Wing", feathered_wing(wing, fold, phase, s), mat)
        W = lambda q, c: wing.at(q * fold, c, 0.03)
        tube("Arm", [W(0, 0.02), W(0.36, -0.05), W(0.74, -0.14), W(0.99, -0.07)], [0.060, 0.042, 0.030, 0.008], solid_mat, 12)


def warm(rgb, glow):
    mat = material("Warm", Base_Color=linear(rgb), Roughness=0.45, Emission_Color=linear(rgb), Emission_Strength=glow)
    return mat


def phoenix(count, width, samples, name="phoenix"):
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
    clean(name)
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


def upright(name, poses, width, samples):
    """Risen from the fire, its breast towards the eye and its head in profile. A pose is (phase, spread, sweep, beat, tail)."""
    scene = fresh(width, width, samples)
    scene.cycles.transparent_max_bounces = 24
    scene.camera.data.ortho_scale = 4.2
    look(scene.camera, (10, 0, 0.4), (0, 0, 0.16))
    background(0.35, linear(0xFFC890))
    light((6, -2, 7), 420, size=3.0, color=linear(0xFFF0C8))
    light((5, 3, -3), 200, size=3.0, color=linear(0xFF6A20))
    light((-5, 0, 3), 300, size=3.0, color=linear(0xFF8A30))
    mat = plumage()
    gold, orange, beak, eye, glint = warm(0xFFB43A, 0.38), warm(0xFFB040, 0.5), material("Beak", Base_Color=linear(0xFFE9A8), Roughness=0.25), material("Eye", Base_Color=(0.01, 0.004, 0.0), Roughness=0.1), emission((1, 1, 0.9), 3)
    clean(name)
    for i, (phase, spread, sweep, beat, tail) in enumerate(poses):
        clear()
        # Built lying down with its head to the right and its breast below, then stood up.
        spine = [(-0.44, 0, 0.02), (-0.26, 0, 0.0), (-0.02, 0, -0.03), (0.17, 0, -0.02), (0.32, -0.015, 0.0), (0.45, 0.0, -0.01)]
        tube("Body", spine, [0.030, 0.088, 0.138, 0.120, 0.064, 0.056], gold, squash=[0.8, 0.95, 1, 1, 1, 1])
        head = sphere(0.088, (0.505, 0.030, -0.015), gold, 32, 16)
        head.scale = (0.98, 1.12, 0.95)
        tube("Beak", [(0.505, 0.105, -0.015), (0.492, 0.165, -0.015), (0.450, 0.215, -0.015)], [0.042, 0.027, 0.003], beak, 12, squash=[0.9, 0.9, 1])
        sphere(0.019, (0.527, 0.072, -0.092), eye, 16, 10)
        sphere(0.006, (0.533, 0.080, -0.110), glint, 8, 6)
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
        for ring in range(12):
            x = 0.42 - ring * 0.070
            r = np.interp(x, [-0.44, -0.26, -0.02, 0.17, 0.32, 0.45], [0.030, 0.090, 0.142, 0.124, 0.068, 0.060])
            z = np.interp(x, [-0.44, -0.02, 0.17, 0.32], [0.02, -0.03, -0.02, 0.0])
            for k in range(16):
                a = TAU * (k + 0.5 * (ring % 2)) / 16

                def tile(u, v, x=x, r=r, z=z, a=a):
                    w = leaf(u, 0.036) / max(r, 0.05)
                    q = r * (1.0 + 0.10 * u) + 0.006
                    return (x - 0.15 * u, np.cos(a + v * w) * q, z + np.sin(a + v * w) * q)
                feathers.append((tile, 0.16 + 0.022 * ring, 0.46 + 0.032 * ring, 0.0))
        for k in range(9):
            f = k - 4
            l = (1.30 - 0.055 * abs(f) - (0.16 if k % 2 else 0)) * (0.45 + 0.55 * tail)

            def streamer(u, v, f=f, l=l, k=k):
                w = 0.018 + 0.014 * u + 0.046 * np.exp(-((u - 0.86) / 0.075) ** 2)
                w *= np.clip((1.0 - u) / 0.05, 0, 1) ** 0.6
                wave = np.sin(phase - u * 4.6 + k * 0.7) * 0.10 * u ** 1.1
                return (-0.36 - l * u, f * (0.018 + 0.125 * tail * u ** 0.9) + wave + v * w, 0.02 + 0.012 * f * u + 0.2 * v * w)
            feathers.append((streamer, 0.08, 0.95, 0.30))
        blades("Plumes", feathers, mat, n=18)
        phoenix_wings(phase, 1.22 * spread, (0.12, 0.08, 0.02), mat, orange, lift=6, beat=beat, over=-1, sweep=sweep + 0.7 * beat * np.sin(phase))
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


def bake(quick, only=None):
    samples = 8 if quick else 48
    jobs = {
        "phoenix": lambda: phoenix(4 if quick else 16, 192 if quick else 448, samples),
        "phoenix_far": lambda: phoenix(4 if quick else 12, 256 if quick else 800, samples, "phoenix_far"),
        "phoenix_rise": lambda: upright("phoenix_rise", risen(4 if quick else 15), 256 if quick else 736, samples),
        "phoenix_hover": lambda: upright("phoenix_hover", [(TAU * i / (4 if quick else 12), 1.0, 38, 17, 1.0) for i in range(4 if quick else 12)], 256 if quick else 864, samples),
        "wings": lambda: wings(3 if quick else 10, 272 if quick else 656, samples),
    }
    for name, job in jobs.items():
        if not only or name in only:
            with timed(name):
                job()
