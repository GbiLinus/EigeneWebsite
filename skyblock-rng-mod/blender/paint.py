"""The paint of a dye: a crown that rises where the drop lands and falls back into a puddle, a splat on a wall that
drips, single drops, and a glass flask with paint sloshing in it.

Every film comes twice: once white, so the game can tint it in the dye's colour, and once only its gloss, which stays
white over any colour. Bodies of paint are metaballs, so drops melt together and part like a liquid.
"""
import numpy as np

from studio import *


class Paint:
    """A body of paint made of balls that melt together."""

    def __init__(self, resolution):
        self.data = bpy.data.metaballs.new("Paint")
        self.data.resolution = resolution
        self.data.render_resolution = resolution
        self.data.threshold = 0.6
        self.obj = bpy.data.objects.new("Paint", self.data)
        bpy.context.scene.collection.objects.link(self.obj)

    def clear(self):
        self.data.elements.clear()

    def ball(self, position, radius, squash=1.0):
        if radius <= 0.004:
            return
        element = self.data.elements.new(type="ELLIPSOID" if squash != 1.0 else "BALL")
        element.co = position
        element.radius = radius * 1.55
        element.stiffness = 2.0
        if squash != 1.0:
            element.size_x, element.size_y, element.size_z = 1.0, 1.0, squash


def wet_white():
    # Dull white below, a clear coat above: the coat's gloss is rendered on its own.
    return material("Paint", Base_Color=(0.8, 0.8, 0.8), Roughness=0.5, Specular_IOR_Level=0.0, Coat_Weight=0.0)


def gloss_only():
    return material("Gloss", Base_Color=(0, 0, 0), Roughness=0.13, Specular_IOR_Level=0.9, Coat_Weight=1.0, Coat_Roughness=0.06)


def both(name, index, obj, white, gloss, dim=1.0):
    """Renders one frame twice: how light falls on it, and its gloss."""
    obj.data.materials.clear()
    obj.data.materials.append(white)
    body = solid(render())
    # Keep the tint strong: the lit side is white, the shadow side about a third.
    alpha = body[..., 3:4]
    tone = np.where(alpha > 1e-3, body[..., :3] / np.maximum(alpha, 1e-3), 0)
    tone = np.clip(0.30 + 0.78 * tone * dim, 0, 1)
    save(name, index, np.concatenate([tone * alpha, alpha], axis=2))
    obj.data.materials.clear()
    obj.data.materials.append(gloss)
    lamps = [o for o in bpy.context.scene.objects if o.type == "LIGHT"]
    lamps[-1].hide_render = True
    background(0.05)
    shine = render()
    background(0.32)
    lamps[-1].hide_render = False
    value = np.clip(shine[..., :3].mean(axis=2) - 0.02, 0, None)
    value = srgb(value * 0.85)[..., None] * np.clip(shine[..., 3:4], 0, 1)
    save(name + "_shine", index, np.concatenate([np.repeat(value, 3, axis=2), value * 0.0 + value], axis=2))


def studio_lights():
    background(0.32)
    light((-4, -6, 7), 900, size=3.0)
    light((5, -4, 3), 160, size=4.0)
    # From behind, only for the body: in the gloss it would turn a flat puddle white.
    light((0, 6, 5), 260, size=5.0)


def crown(frames, size, samples):
    """The drop lands at the first frame; the last frame is the puddle at rest. Seen at a slant from above."""
    rng = np.random.default_rng(5)
    scene = fresh(size, size * 3 // 4, samples)
    scene.camera.data.ortho_scale = 2.9
    look(scene.camera, (0, -10, 5.2), (0, 0, 0.42))
    studio_lights()
    paint = Paint(0.045)
    white, gloss = wet_white(), gloss_only()
    count = 17
    arms = [(TAU * i / count + rng.uniform(-0.12, 0.12), rng.uniform(0.75, 1.15), rng.uniform(0.8, 1.2)) for i in range(count)]
    lobes = [(TAU * i / 11 + rng.uniform(-0.2, 0.2), rng.uniform(0.75, 1.0), rng.uniform(0.17, 0.27)) for i in range(11)]
    beads = [(rng.uniform(0, TAU), rng.uniform(1.12, 1.32), rng.uniform(0.035, 0.07)) for _ in range(9)]
    for frame in range(frames):
        # Time in units of the crown's life: up quickly, down slower, flat at 1.
        t = (frame + 0.6) / frames
        paint.clear()
        spread = ease_out(t / 0.55, 2.2)
        # The puddle: a flat middle with lobes at its edge.
        for ring, n in ((0.0, 1), (0.28, 6), (0.55, 10)):
            for i in range(n):
                a = TAU * i / n + ring
                paint.ball((math.cos(a) * ring * spread, math.sin(a) * ring * spread, 0), 0.20 + 0.10 * spread, 0.30)
        for a, far, r in lobes:
            d = 0.86 * far * spread
            paint.ball((math.cos(a) * d, math.sin(a) * d, 0), r * (0.5 + 0.5 * spread), 0.26)
        # The crown's wall, leaning out, and the drop on top of every point.
        life = t / 0.62
        if life < 1.0:
            up = math.sin(math.pi * min(1.0, life * 0.98 + 0.02) ** 0.72)
            radius = 0.26 + 0.42 * ease_out(life, 1.6)
            for a, tall, fat in arms:
                height = 0.78 * tall * up
                steps = 6
                for k in range(steps):
                    h = k / (steps - 1)
                    d = radius + 0.20 * h * h * (0.4 + life)
                    paint.ball((math.cos(a) * d, math.sin(a) * d, 0.04 + height * h), 0.075 * fat * (1.15 - 0.55 * h) * (1.1 - 0.4 * life))
                tip = radius + 0.2 * (0.4 + life)
                paint.ball((math.cos(a) * tip, math.sin(a) * tip, 0.06 + height), 0.082 * fat * (1 - 0.3 * life))
            for i in range(count * 2):
                a = TAU * i / (count * 2)
                for h in (0.0, 0.22, 0.42):
                    d = radius + 0.05 * h
                    paint.ball((math.cos(a) * d, math.sin(a) * d, 0.03 + 0.6 * h * up), 0.075 * (1.05 - 0.5 * h) * (1 - 0.55 * life))
        # Drops that break off the points and fly in a curve.
        for i, (a, tall, fat) in enumerate(arms):
            born = 0.10 + 0.05 * (i % 4)
            age = t - born
            if age <= 0:
                continue
            speed = 1.05 * tall
            z = 0.32 * tall + 2.7 * tall * age - 5.4 * age * age
            d = 0.42 + speed * age
            if z > -0.02 and d < 1.5:
                paint.ball((math.cos(a + 0.09) * d, math.sin(a + 0.09) * d, z), 0.055 * fat * (1 - 0.25 * age))
        # The jet that jumps back from the middle.
        jet = (t - 0.34) / 0.42
        if 0 < jet < 1:
            height = 0.62 * math.sin(math.pi * jet)
            for k in range(6):
                h = k / 5
                paint.ball((0, 0, height * h), 0.12 * (1.1 - 0.6 * h))
            paint.ball((0, 0, height + 0.05), 0.10)
        for a, d, r in beads:
            if t > 0.45:
                paint.ball((math.cos(a) * d, math.sin(a) * d, 0), r * min(1.0, (t - 0.45) * 6), 0.45)
        both("crown", frame, paint.obj, white, gloss)


def splat(frames, size, samples):
    """Paint thrown onto a wall, seen from the front: it bursts open in the first third, then drips."""
    rng = np.random.default_rng(23)
    scene = fresh(size, size, samples)
    scene.camera.data.ortho_scale = 2.9
    look(scene.camera, (0, -10, -0.12), (0, 0, -0.12))
    studio_lights()
    paint = Paint(0.045)
    white, gloss = wet_white(), gloss_only()
    arms = [(TAU * i / 15 + rng.uniform(-0.16, 0.16), rng.uniform(0.62, 1.12), rng.uniform(0.05, 0.095)) for i in range(15)]
    lobes = [(TAU * i / 9 + rng.uniform(-0.25, 0.25), rng.uniform(0.30, 0.46), rng.uniform(0.17, 0.26)) for i in range(9)]
    beads = [(rng.uniform(0, TAU), rng.uniform(0.95, 1.32), rng.uniform(0.03, 0.07)) for _ in range(16)]
    drips = [(x + rng.uniform(-0.05, 0.05), rng.uniform(0.35, 0.95), rng.uniform(0.040, 0.062), rng.uniform(0.18, 0.4)) for x in np.linspace(-0.46, 0.46, 6)]

    def flat(x, z, r):
        element_squash = 0.42
        element = paint.data.elements.new(type="ELLIPSOID")
        element.co = (x, 0, z)
        element.radius = r * 1.55
        element.stiffness = 2.0
        element.size_x, element.size_y, element.size_z = 1.0, element_squash, 1.0

    for frame in range(frames):
        t = (frame + 0.7) / frames
        burst = ease_out(t / 0.30, 2.5)
        paint.clear()
        flat(0, 0, 0.42 * burst)
        for a, d, r in lobes:
            flat(math.cos(a) * d * burst, math.sin(a) * d * burst, r * burst)
        for a, reach, r in arms:
            for k in range(8):
                h = k / 7
                d = 0.30 + (reach - 0.30) * h
                bend = a + 0.18 * math.sin(a * 7) * h
                flat(math.cos(bend) * d * burst, math.sin(bend) * d * burst, r * (1.7 - 1.25 * h) * burst)
            tip = a + 0.18 * math.sin(a * 7)
            flat(math.cos(tip) * reach * burst, math.sin(tip) * reach * burst, r * 1.15 * burst)
        for a, d, r in beads:
            flat(math.cos(a) * d * burst, math.sin(a) * d * burst, r * burst)
        for x, length, r, born in drips:
            run = ease_out((t - born) / (1 - born), 2.2)
            if run <= 0:
                continue
            top = -math.sqrt(max(0.0, 0.42 ** 2 - x * x * 0.7))
            steps = max(2, int(length * run / 0.035))
            for k in range(steps + 1):
                flat(x, top - length * run * k / steps, r * (1.0 if k < steps else 1.55))
        both("splat", frame, paint.obj, white, gloss)


def drops(samples):
    """A round drop, as it hangs in the air, and one that falls."""
    scene = fresh(64, 64, samples)
    scene.camera.data.ortho_scale = 2.2
    studio_lights()
    both("drop", 0, sphere(1.0), wet_white(), gloss_only())
    scene = fresh(64, 112, samples)
    scene.camera.data.ortho_scale = 3.9
    look(scene.camera, (0, -10, 0.72), (0, 0, 0.72))
    studio_lights()
    vertices, faces, rings, around = [], [], 40, 48
    for i in range(rings + 1):
        h = i / rings
        # Round below, drawn out to a point above.
        z = -1 + 3.4 * h
        r = math.sin(math.pi * min(1.0, h ** 0.62)) ** 1.15 * 1.0
        for k in range(around):
            a = TAU * k / around
            vertices.append((math.cos(a) * r, math.sin(a) * r, z))
    for i in range(rings):
        for k in range(around):
            n = (k + 1) % around
            faces.append((i * around + k, i * around + n, (i + 1) * around + n, (i + 1) * around + k))
    both("tear", 0, mesh("Tear", vertices, faces), wet_white(), gloss_only())


FLASK_HEIGHT = 3.3


def profile(points, around=96, mat=None, name="Turned"):
    """A body turned around the upright axis from (radius, height) points."""
    vertices, faces = [], []
    for r, z in points:
        for k in range(around):
            a = TAU * k / around
            vertices.append((math.cos(a) * r, math.sin(a) * r, z))
    for i in range(len(points) - 1):
        for k in range(around):
            n = (k + 1) % around
            faces.append((i * around + k, i * around + n, (i + 1) * around + n, (i + 1) * around + k))
    return mesh(name, vertices, faces, mat)


def flask_camera(size, samples):
    scene = fresh(size * 3 // 4, size, samples)
    scene.camera.data.ortho_scale = FLASK_HEIGHT
    look(scene.camera, (0, -10, 1.3), (0, 0, 0.50))
    return scene


def flask(size, samples):
    """The empty glass with its cork: only what glass adds, its reflections and dark rims."""
    scene = flask_camera(size, samples)
    scene.render.film_transparent = True
    scene.cycles.film_transparent_glass = True
    background(0.25, (0.8, 0.9, 1.0))
    light((-3.5, -5, 5), 700, size=1.6)
    light((4, -3, 2), 160, size=2.5, color=(0.75, 0.85, 1.0))
    light((1, 5, 3), 500, size=3.0)
    glass = material("Glass", Base_Color=(0.96, 0.99, 1.0), Roughness=0.02, IOR=1.22, Transmission_Weight=1.0, Coat_Weight=0.6, Coat_Roughness=0.02)
    outer = []
    for i in range(41):
        a = -math.pi / 2 + math.pi * 0.905 * i / 40
        outer.append((math.cos(a) * 1.0, math.sin(a) * 1.0))
    neck = 0.30
    outer += [(neck, 1.02), (neck, 1.10), (neck, 1.50), (neck + 0.03, 1.58), (neck + 0.12, 1.62), (neck + 0.13, 1.68), (neck + 0.09, 1.73), (neck - 0.04, 1.73)]
    inner = [(max(0.0, r - 0.055 if z < 1.0 else r - 0.06), z * 0.955 if z < 1.0 else z) for r, z in outer[:-3]]
    profile(outer + inner[::-1], mat=glass, name="Glass")
    cork = material("Cork", Base_Color=(0.46, 0.27, 0.13), Roughness=0.9, Specular_IOR_Level=0.1)
    tree = cork.node_tree
    noise = tree.nodes.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = 14
    noise.inputs["Detail"].default_value = 6
    ramp = tree.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].color = (0.20, 0.10, 0.04, 1)
    ramp.color_ramp.elements[0].position = 0.36
    ramp.color_ramp.elements[1].color = (0.62, 0.40, 0.21, 1)
    ramp.color_ramp.elements[1].position = 0.52
    tree.links.new(noise.outputs[0], ramp.inputs[0])
    tree.links.new(ramp.outputs[0], tree.nodes["Principled BSDF"].inputs["Base Color"])
    profile([(0, 1.45), (0.225, 1.45), (0.25, 1.75), (0.262, 1.98), (0.245, 2.02), (0, 2.02)], mat=cork, name="Cork")
    save("flask", 0, solid(render()))


def slosh(name, frames, size, samples, wave, lean):
    """The paint in the flask's belly, as a film that starts over: its surface rocks and ripples."""
    scene = flask_camera(size, samples)
    studio_lights()
    white, gloss = wet_white(), gloss_only()
    n, inner = 64, 0.93
    for frame in range(frames):
        phase = TAU * frame / frames
        vertices, faces = [], []

        def surface(x, y):
            z = 0.10 + lean * math.sin(phase) * x + lean * 0.35 * math.cos(phase) * y
            z += wave * math.sin(3.2 * x + 1.3 * y + phase) + wave * 0.55 * math.sin(5.1 * x - 2.2 * y - 2 * phase)
            return z

        # The top: a round sheet cut where it meets the glass; below it the glass's own shape.
        rings, around = 26, n
        edge = []
        for k in range(around):
            a = TAU * k / around
            r = inner
            for _ in range(20):
                z = surface(math.cos(a) * r, math.sin(a) * r)
                r = math.sqrt(max(0.05, inner * inner - z * z))
            edge.append((a, r))
        for i in range(rings + 1):
            for a, r in edge:
                x, y = math.cos(a) * r * i / rings, math.sin(a) * r * i / rings
                vertices.append((x, y, surface(x, y)))
        for i in range(rings):
            for k in range(around):
                m = (k + 1) % around
                faces.append((i * around + k, i * around + m, (i + 1) * around + m, (i + 1) * around + k))
        base = len(vertices)
        depth = 24
        for i in range(depth + 1):
            for a, r in edge:
                top = math.asin(max(-1, min(1, surface(math.cos(a) * r, math.sin(a) * r) / inner)))
                e = top + (-math.pi / 2 - top) * i / depth
                vertices.append((math.cos(a) * math.cos(e) * inner, math.sin(a) * math.cos(e) * inner, math.sin(e) * inner))
        for i in range(depth):
            for k in range(around):
                m = (k + 1) % around
                faces.append((base + i * around + k, base + (i + 1) * around + k, base + (i + 1) * around + m, base + i * around + m))
        body = mesh("Slosh", vertices, faces)
        both(name, frame, body, white, gloss)
        bpy.data.objects.remove(body)


def bake(quick, only=None):
    samples = 12 if quick else 40
    size = 128 if quick else 256
    jobs = {
        "crown": lambda: crown(8 if quick else 26, size * 11 // 8, samples),
        "splat": lambda: splat(8 if quick else 22, size * 9 // 8, samples),
        "drop": lambda: drops(samples * 2),
        "flask": lambda: flask(size * 5 // 4, samples * 8),
        "slosh": lambda: slosh("slosh", 4 if quick else 16, size * 5 // 4 * 3 // 4, samples, 0.020, 0.16),
        "calm": lambda: slosh("calm", 4 if quick else 16, size * 5 // 4 * 3 // 4, samples, 0.016, 0.0),
    }
    for name, job in jobs.items():
        if only and name not in only:
            continue
        with timed(name):
            for film in (name, name + "_shine"):
                clean(film)
            if name == "drop":
                for film in ("tear", "tear_shine"):
                    clean(film)
            job()
