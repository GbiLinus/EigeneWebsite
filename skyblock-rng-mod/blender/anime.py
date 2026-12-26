"""For the anime film of the Voidgloom: a painted sky with towering clouds and a broken moon, explosions, slashes and an
aura, all in flat tones with ink lines.

The flat tones are a shader: the light on a surface is turned into three or four steps of colour. The ink line is a
second, slightly bigger copy of each shape turned inside out, so only its rim shows (the way cartoon games do it).
"""
import numpy as np

from studio import *


def toon(steps, light_direction=(-0.5, -0.55, 0.67), noise=0.0, seed=0.0):
    """Flat tones: steps are (from, colour) with from in 0..1, the darkest first. Pure emission, no lamps needed."""
    mat = bpy.data.materials.new("Toon")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    new, link = tree.nodes.new, tree.links.new
    geometry = new("ShaderNodeNewGeometry")
    dot = new("ShaderNodeVectorMath")
    dot.operation = "DOT_PRODUCT"
    dot.inputs[1].default_value = Vector(light_direction).normalized()
    link(geometry.outputs["Normal"], dot.inputs[0])
    value = new("ShaderNodeMath")
    value.operation = "MULTIPLY_ADD"
    value.inputs[1].default_value = 0.5
    value.inputs[2].default_value = 0.5
    link(dot.outputs["Value"], value.inputs[0])
    source = value.outputs[0]
    if noise > 0:
        grain = new("ShaderNodeTexNoise")
        grain.noise_dimensions = "4D"
        grain.inputs["Scale"].default_value = 3.2
        grain.inputs["Detail"].default_value = 2.0
        grain.inputs["W"].default_value = seed
        add = new("ShaderNodeMath")
        add.operation = "MULTIPLY_ADD"
        add.inputs[1].default_value = noise
        link(grain.outputs[0], add.inputs[0])
        shift = new("ShaderNodeMath")
        shift.operation = "SUBTRACT"
        shift.inputs[1].default_value = noise * 0.5
        link(source, shift.inputs[0])
        link(shift.outputs[0], add.inputs[2])
        source = add.outputs[0]
    ramp = new("ShaderNodeValToRGB")
    ramp.color_ramp.interpolation = "CONSTANT"
    elements = ramp.color_ramp.elements
    while len(elements) < len(steps):
        elements.new(0.5)
    for element, (start, color) in zip(elements, sorted(steps)):
        element.position = start
        element.color = (*color, 1)
    for i, (start, color) in enumerate(sorted(steps)):
        elements[i].position = start
        elements[i].color = (*color, 1)
    link(source, ramp.inputs[0])
    out = new("ShaderNodeEmission")
    link(ramp.outputs[0], out.inputs[0])
    link(out.outputs[0], new("ShaderNodeOutputMaterial").inputs[0])
    return mat


def ink(color=(0.012, 0.004, 0.03)):
    """The line: seen only from inside, so the bigger copy shows as a rim."""
    mat = bpy.data.materials.new("Ink")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    new, link = tree.nodes.new, tree.links.new
    geometry = new("ShaderNodeNewGeometry")
    dark = new("ShaderNodeEmission")
    dark.inputs[0].default_value = (*color, 1)
    clear = new("ShaderNodeBsdfTransparent")
    mix = new("ShaderNodeMixShader")
    link(geometry.outputs["Backfacing"], mix.inputs[0])
    link(clear.outputs[0], mix.inputs[1])
    link(dark.outputs[0], mix.inputs[2])
    link(mix.outputs[0], new("ShaderNodeOutputMaterial").inputs[0])
    return mat


def puff(position, radius, mat, line=None, width=0.0, rough=0.0, seed=0, detail=4):
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=detail, radius=1.0, location=position)
    obj = bpy.context.object
    if rough > 0:
        rng = np.random.default_rng(seed)
        points = np.empty(len(obj.data.vertices) * 3)
        obj.data.vertices.foreach_get("co", points)
        points = points.reshape(-1, 3)
        bumps = rng.normal(size=(9, 3))
        bumps /= np.linalg.norm(bumps, axis=1)[:, None]
        # Round bulges, as clouds and smoke have them.
        swell = np.max(np.maximum(0, points @ bumps.T - 0.72), axis=1) * rough * 3.0
        points *= (1 + swell)[:, None]
        obj.data.vertices.foreach_set("co", points.reshape(-1))
        obj.data.update()
    obj.scale = (radius,) * 3
    obj.data.shade_smooth()
    obj.data.materials.append(mat)
    if line:
        copy = obj.copy()
        copy.data = obj.data.copy()
        copy.data.materials.clear()
        copy.data.materials.append(line)
        k = 1 + width / radius
        copy.scale = (radius * k,) * 3
        bpy.context.scene.collection.objects.link(copy)
    return obj


def flat_render():
    """The colours exactly as chosen: they are given in linear light."""
    picture = render()
    return solid(picture)


def hexa(value):
    """0xRRGGBB as the linear colour the renderer wants."""
    c = np.array([(value >> 16 & 255) / 255, (value >> 8 & 255) / 255, (value & 255) / 255])
    return tuple(np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4))


def toon_scene(width, height, samples, scale=2.0):
    scene = fresh(width, height, samples)
    scene.cycles.use_denoising = False
    scene.cycles.max_bounces = 2
    scene.cycles.transparent_max_bounces = 64
    scene.camera.data.ortho_scale = scale
    return scene


CLOUD_TONES = {
    # Far clouds melt into the haze; near ones have the full range from ink violet to rose light.
    "far": [(0.0, 0x4A1F86), (0.46, 0x6A35A8), (0.66, 0x9A55C8), (0.86, 0xD084E0)],
    "near": [(0.0, 0x2A0F5C), (0.38, 0x4C2090), (0.60, 0x8440C0), (0.78, 0xD070DC), (0.90, 0xFFC4F0)],
}


def cloud(name, width, height, samples, seed, tone, towers):
    """A bank of cumulus clouds, flat below, piled high above."""
    rng = np.random.default_rng(seed)
    aspect = width / height
    toon_scene(width, height, samples, 2.0 * max(1.0, aspect) if aspect >= 1 else 2.0)
    mat = toon([(a, hexa(c)) for a, c in CLOUD_TONES[tone]], light_direction=(0.25, -0.35, 0.9), noise=0.10, seed=seed)
    half = aspect
    for x, top, spread in towers:
        for i in range(34):
            h = rng.uniform(0, 1) ** 1.3
            r = (0.13 + 0.17 * rng.uniform()) * (1.25 - 0.55 * h)
            px = x * half + rng.normal() * spread * (1.05 - 0.75 * h)
            pz = -0.95 + (top + 0.95 - r) * h
            if abs(px) + r * 1.15 > half * 0.985:
                continue
            puff((px, rng.uniform(-0.3, 0.3) - h * 0.1, pz), r, mat, rough=0.8, seed=seed * 100 + i, detail=4)
    for i in range(int(26 * aspect)):
        px = rng.uniform(-half * 0.86, half * 0.86)
        r = rng.uniform(0.10, 0.2)
        puff((px, rng.uniform(-0.2, 0.4), -0.94 + r * 0.55), r, mat, rough=0.7, seed=seed * 300 + i, detail=4)
    picture = flat_render()
    # The bank fades out below, where the void swallows it.
    fade = np.clip(np.linspace(9.0, 0.0, height), 0, 1)[:, None, None]
    fade = np.clip(np.linspace(0, height, height)[::-1] / (height * 0.22), 0, 1)[:, None, None]
    save(name, 0, picture * fade)


def moon(size, samples):
    """The End's moon: huge, cratered in flat tones, a piece broken out of its side."""
    rng = np.random.default_rng(4)
    toon_scene(size, size, samples, 2.3)
    tones = [(0.0, hexa(0x5A2A9A)), (0.34, hexa(0x8A50CC)), (0.52, hexa(0xC890F0)), (0.70, hexa(0xF2D0FF)), (0.88, hexa(0xFFF4FF))]
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=7, radius=1.0)
    ball = bpy.context.object
    points = np.empty(len(ball.data.vertices) * 3)
    ball.data.vertices.foreach_get("co", points)
    points = points.reshape(-1, 3)
    depth = np.zeros(len(points))
    for _ in range(46):
        c = rng.normal(size=3)
        c[1] = -abs(c[1])
        c /= np.linalg.norm(c)
        r = rng.uniform(0.05, 0.24) ** 1.0
        d = np.linalg.norm(points - c, axis=1) / r
        depth += np.where(d < 1, -0.30 * r * (1 - d * d), 0) + np.where((d >= 1) & (d < 1.25), 0.22 * r * (1.25 - d), 0)
    points *= (1 + depth)[:, None]
    ball.data.vertices.foreach_set("co", points.reshape(-1))
    ball.data.update()
    ball.data.shade_smooth()
    ball.data.materials.append(toon(tones, light_direction=(-0.45, -0.75, 0.45), noise=0.12, seed=2.0))
    # Broken off: a bite at the upper right, and the pieces floating next to it.
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, radius=0.52, location=(0.86, -0.35, 0.72))
    bite = bpy.context.object
    bite.data.materials.append(toon([(0.0, hexa(0x2C1060)), (0.5, hexa(0x4A2088)), (0.75, hexa(0x7038B4))]))
    cut = ball.modifiers.new("Bite", "BOOLEAN")
    cut.object = bite
    cut.operation = "DIFFERENCE"
    bite.hide_render = True
    stone = toon(tones, light_direction=(-0.45, -0.75, 0.45))
    for i in range(16):
        a = rng.uniform(0.15, 1.35)
        d = rng.uniform(0.82, 1.12)
        bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=1, radius=rng.uniform(0.02, 0.085), location=(math.cos(a) * d, -0.4, math.sin(a) * d))
        rock = bpy.context.object
        rock.scale = rng.uniform(0.6, 1.3, 3)
        rock.rotation_euler = rng.uniform(0, 6, 3)
        rock.data.materials.append(stone)
    save("moon", 0, flat_render())


def blast(frames, size, samples):
    """An explosion of the void, drawn like a cartoon one: white heart, rose fire, violet smoke with ink lines.
    The smoke swells, then holes eat it up from the inside."""
    rng = np.random.default_rng(9)
    puffs = []
    for i in range(74):
        d = rng.normal(size=3)
        d /= np.linalg.norm(d)
        puffs.append((d, rng.uniform(0.25, 1.0) ** 0.6, rng.uniform(0.16, 0.36), rng.uniform(0.55, 1.0), rng.uniform(0, 1)))
    for frame in range(frames):
        t = (frame + 0.5) / frames
        toon_scene(size, size, samples, 2.9)
        heat = 1 - smooth(t / 0.55)
        # The tones cool down: at first nearly all of it is white and rose, at the end violet smoke.
        tones = [(0.0, hexa(0x1E0A46)), (0.30 - 0.29 * heat, hexa(0x5A22A8)), (0.52 - 0.45 * heat, hexa(0xB044E0)),
                 (0.70 - 0.50 * heat, hexa(0xFF7CEB)), (0.93 - 0.55 * heat, hexa(0xFFF2FF))]
        mat = toon(tones, light_direction=(-0.35, -0.6, 0.72), noise=0.16, seed=t * 2)
        line = ink()
        swell = ease_out(t, 3.6)
        for i, (d, reach, r, life, turn) in enumerate(puffs):
            age = t / life
            if age >= 1:
                continue
            size_now = r * (0.55 + 0.75 * swell) * (1 - smooth((age - 0.45) / 0.55)) ** 0.8
            if size_now < 0.02:
                continue
            p = np.array(d) * reach * (0.12 + 0.88 * swell) * 1.0
            p[2] += 0.18 * t * t
            puff(tuple(p), size_now, mat, line, 0.020, rough=0.9, seed=i, detail=3)
        # Spikes of light at the start.
        if t < 0.4:
            for i in range(22):
                a = TAU * i / 22 + 0.35 * math.sin(i * 2.4)
                length = (0.7 + 0.7 * ((i * 7) % 5) / 5) * ease_out(t / 0.18)
                inner = 1.45 * smooth((t - 0.10) / 0.3) * length
                w = 0.035 * (1 - t / 0.4)
                mesh("Spike", [(math.cos(a) * length, -1.5, math.sin(a) * length), (math.cos(a + w) * inner, -1.5, math.sin(a + w) * inner),
                               (math.cos(a - w) * inner, -1.5, math.sin(a - w) * inner)], [(0, 1, 2)], emission(hexa(0xFFF2FF)), smooth=False)
        save("blast", frame, flat_render())


def slash(frames, width, height, samples):
    """One stroke of a blade: a crescent that sweeps open from one tip to the other, then thins out into strands."""
    rng = np.random.default_rng(3)
    strands = [(rng.uniform(0.0, 1.0), rng.uniform(0.25, 1.0), rng.uniform(0, 1)) for _ in range(26)]
    for frame in range(frames):
        t = (frame + 1) / frames
        toon_scene(width, height, samples, 2.0 * width / height)
        head = ease_out(t / 0.42, 2.4)
        tail = smooth((t - 0.30) / 0.70)
        start, end = math.radians(205), math.radians(-25)
        a0, a1 = start + (end - start) * tail * 0.92, start + (end - start) * head

        def band(inner, outer, a0, a1, color, depth, n=70):
            vertices, faces = [], []
            for i in range(n + 1):
                u = i / n
                a = a0 + (a1 - a0) * u
                # Fat in the middle, sharp at both ends, fuller towards the head of the stroke.
                body = math.sin(math.pi * min(1.0, u ** 0.75)) ** 0.8
                middle = outer
                r1, r0 = middle, middle - (outer - inner) * body
                for r in (r0, r1):
                    vertices.append((math.cos(a) * r * 1.55, depth, math.sin(a) * r * 0.95 - 0.12))
            for i in range(n):
                faces.append((2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2))
            if abs(a1 - a0) > 0.02:
                mesh("Band", vertices, faces, emission(color), smooth=False)

        thin = 1 - 0.75 * tail
        band(0.93 - 0.52 * thin, 0.95, a0, a1, (0.16, 0.16, 0.16), 0.2)
        band(0.93 - 0.34 * thin, 0.94, a0 * 0.97 + a1 * 0.03, a1, (0.5, 0.5, 0.5), 0.1)
        band(0.93 - 0.15 * thin, 0.93, a0 * 0.92 + a1 * 0.08, a1, (1, 1, 1), 0.0)
        for where, long, shade in strands:
            r = 0.38 + 0.52 * where
            s0 = a0 + (a1 - a0) * (0.05 + 0.5 * shade)
            s1 = s0 + (a1 - a0) * 0.45 * long * (0.3 + 0.7 * tail)
            if tail > 0.05:
                band(r - 0.022 * thin, r, s0, s1, (0.8, 0.8, 0.8) if shade > 0.4 else (0.35, 0.35, 0.35), -0.05, n=24)
        save("slash", frame, glowing(render()))


def aura(frames, width, height, samples):
    """Flames of power around a figure, as a film that starts over: tongues that run up and tear off."""
    tongues = 15
    rng = np.random.default_rng(12)
    data = [(rng.uniform(-0.62, 0.62), rng.uniform(0, 1), rng.uniform(0.75, 1.25), rng.uniform(0.12, 0.22)) for _ in range(tongues * 2)]
    for frame in range(frames):
        t = frame / frames
        toon_scene(width, height, samples, 2.0)
        for layer, (color, k, depth) in enumerate((((0.20, 0.20, 0.20), 1.0, 0.3), ((0.55, 0.55, 0.55), 0.66, 0.2), ((1, 1, 1), 0.30, 0.1))):
            mat = emission(color)
            for x, phase, tall, w in data:
                u = (t + phase) % 1.0
                rise = -0.95 + 1.45 * u * tall
                r = w * math.sin(math.pi * min(1, u * 1.05 + 0.02)) ** 0.7 * k * (1.25 - 0.5 * u)
                if r < 0.012:
                    continue
                px = x * (1 - 0.45 * u) + 0.05 * math.sin(TAU * (t + phase) * 1.0 + x * 9)
                n = 18
                vertices = []
                lean = 0.10 * math.sin(TAU * (t + phase) + 2 * x)
                for i in range(n):
                    a = TAU * i / n
                    sx, sz = math.cos(a), math.sin(a)
                    # A drop: round below, drawn out above.
                    stretch = 1.0 if sz < 0 else 1.0 + 1.9 * (1 - abs(sx)) ** 1.5
                    z = rise + sz * r * stretch
                    vertices.append((px + sx * r * (1 if sz < 0 else (1 - 0.35 * sz)) + lean * max(0, sz) * r * 3, depth, z))
                mesh("Tongue", vertices, [tuple(range(n))], mat, smooth=False)
        save("aura", frame, glowing(render()))


def bake(quick, only=None):
    k = 2 if quick else 1
    samples = 8 if quick else 32
    jobs = {
        "cloud_far": lambda: cloud("cloud_far", 1024 // k, 224 // k, samples, 3, "far", [(-0.72, 0.35, 0.34), (-0.12, 0.05, 0.4), (0.40, 0.55, 0.36), (0.82, 0.1, 0.3)]),
        "cloud_near": lambda: cloud("cloud_near", 768 // k, 256 // k, samples, 8, "near", [(-0.62, 0.72, 0.42), (0.05, 0.15, 0.45), (0.62, 0.45, 0.4)]),
        "moon": lambda: moon(384 // k, samples),
        "blast": lambda: blast(6 if quick else 20, 256 // k, samples),
        "slash": lambda: slash(4 if quick else 9, 384 // k, 240 // k, samples),
        "aura": lambda: aura(4 if quick else 12, 160 // k, 256 // k, samples),
    }
    for name, job in jobs.items():
        if only and name not in only:
            continue
        with timed(name):
            clean(name)
            job()
