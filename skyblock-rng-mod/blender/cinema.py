"""For the cinema film of the Voidgloom: a sky as a camera would see it. A cratered, broken moon in hard sunlight, a
nebula all the way round, a sea of clouds lit from behind and an explosion of violet fire.
"""
import numpy as np
from scipy.ndimage import gaussian_filter

from fire import Gas, fade_edges, sized
from studio import *

VOID_FIRE = [(0.0, 0x000000), (0.10, 0x1E0440), (0.26, 0x5A12B8), (0.48, 0xB23CFF), (0.72, 0xF08CFF), (0.90, 0xFFE4FF), (1.0, 0xFFFFFF)]


def bumps(points, rng, count, low, high):
    """Craters: how far every point of the unit sphere is pushed in or out."""
    depth = np.zeros(len(points))
    for _ in range(count):
        c = rng.normal(size=3)
        c /= np.linalg.norm(c)
        r = low * (high / low) ** (rng.uniform() ** 2.6)
        d = np.linalg.norm(points - c, axis=1) / r
        near = d < 1.6
        x = d[near]
        # A flat floor, a steep wall, a rim and the apron of what was thrown out.
        bowl = -np.clip((1.0 - x) / 0.45, 0, 1) ** 0.7
        rim = np.exp(-((x - 1.0) / 0.16) ** 2) * 0.55 + 0.22 * np.clip((1.6 - x) / 0.6, 0, 1) * (x > 1)
        peak = 0.45 * np.exp(-(x / 0.16) ** 2) if r > 0.14 else 0
        depth[near] += (bowl + rim + peak) * r * (0.13 if r < 0.08 else 0.075)
    return depth


def rock_material(tone, rough=1.0, scale=5.0):
    mat = material("Rock", Base_Color=tone, Roughness=rough, Specular_IOR_Level=0.1)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    noise = new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = scale
    noise.inputs["Detail"].default_value = 9.0
    noise.inputs["Roughness"].default_value = 0.62
    ramp = new("ShaderNodeValToRGB")
    dark, bright = ramp.color_ramp.elements
    dark.position, bright.position = 0.36, 0.64
    dark.color = (*[c * 0.42 for c in tone], 1)
    bright.color = (*[min(1, c * 1.12) for c in tone], 1)
    link(noise.outputs[0], ramp.inputs[0])
    link(ramp.outputs[0], tree.nodes["Principled BSDF"].inputs["Base Color"])
    fine = new("ShaderNodeTexNoise")
    fine.inputs["Scale"].default_value = scale * 6
    fine.inputs["Detail"].default_value = 8.0
    bump = new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.45
    bump.inputs["Distance"].default_value = 0.02
    link(fine.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], tree.nodes["Principled BSDF"].inputs["Normal"])
    return mat


def sun(direction, strength, color=(1, 1, 1), angle=0.5):
    data = bpy.data.lights.new("Sun", "SUN")
    data.energy = strength
    data.angle = math.radians(angle)
    data.color = color
    obj = bpy.data.objects.new("Sun", data)
    bpy.context.scene.collection.objects.link(obj)
    look(obj, direction, (0, 0, 0))


def moon(size, samples, fine):
    rng = np.random.default_rng(11)
    scene = fresh(size, size, samples)
    scene.camera.data.ortho_scale = 2.5
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=fine, radius=1.0)
    ball = bpy.context.object
    points = np.empty(len(ball.data.vertices) * 3)
    ball.data.vertices.foreach_get("co", points)
    points = points.reshape(-1, 3)
    points *= (1 + bumps(points, rng, 900, 0.014, 0.26))[:, None]
    ball.data.vertices.foreach_set("co", points.reshape(-1))
    ball.data.update()
    ball.data.shade_smooth()
    stone = rock_material((0.62, 0.55, 0.68), scale=2.6)
    ball.data.materials.append(stone)
    # The broken corner: a rough bite, its inside darker and still glowing in the cracks.
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=5, radius=0.60, location=(0.84, -0.42, 0.74))
    bite = bpy.context.object
    q = np.empty(len(bite.data.vertices) * 3)
    bite.data.vertices.foreach_get("co", q)
    q = q.reshape(-1, 3)
    n = np.zeros(len(q))
    for k in range(5):
        w = rng.normal(size=(6, 3)) * 5.0 * 1.9 ** k
        n += np.abs(np.sin(q @ w.T + rng.uniform(0, 6, 6))).mean(axis=1) * 0.55 ** k
    q *= (1 + 0.34 * (n - n.mean()))[:, None]
    bite.data.vertices.foreach_set("co", q.reshape(-1))
    bite.data.update()
    inside = rock_material((0.20, 0.13, 0.26), scale=6.0)
    tree = inside.node_tree
    veins = tree.nodes.new("ShaderNodeTexVoronoi")
    veins.feature = "DISTANCE_TO_EDGE"
    veins.inputs["Scale"].default_value = 9.0
    hot = tree.nodes.new("ShaderNodeValToRGB")
    hot.color_ramp.elements[0].color = (0.9, 0.12, 1.0, 1)
    hot.color_ramp.elements[1].color = (0, 0, 0, 1)
    hot.color_ramp.elements[1].position = 0.022
    tree.links.new(veins.outputs[0], hot.inputs[0])
    shader = tree.nodes["Principled BSDF"]
    tree.links.new(hot.outputs[0], shader.inputs["Emission Color"])
    shader.inputs["Emission Strength"].default_value = 1.1
    bite.data.materials.append(inside)
    cut = ball.modifiers.new("Bite", "BOOLEAN")
    cut.object = bite
    cut.operation = "DIFFERENCE"
    cut.material_mode = "TRANSFER"
    bite.hide_render = True
    # The pieces, small and many near the break, thinning out along an arc.
    for i in range(90):
        a = rng.normal(0.72, 0.30)
        d = 0.80 + 0.42 * rng.uniform() ** 0.8
        r = 0.010 + 0.075 * rng.uniform() ** 3.5
        bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=3, radius=r, location=(math.cos(a) * d, -0.35 + rng.normal() * 0.15, math.sin(a) * d))
        rock = bpy.context.object
        v = np.empty(len(rock.data.vertices) * 3)
        rock.data.vertices.foreach_get("co", v)
        v = v.reshape(-1, 3)
        for _ in range(9):
            normal = rng.normal(size=3)
            normal /= np.linalg.norm(normal)
            h = v @ normal - r * rng.uniform(0.45, 0.8)
            v -= np.clip(h, 0, None)[:, None] * normal
        rock.data.vertices.foreach_set("co", v.reshape(-1))
        rock.data.update()
        rock.scale = rng.uniform(0.6, 1.3, 3)
        rock.rotation_euler = rng.uniform(0, 6, 3)
        rock.data.materials.append(stone)
    # Hard light from the side shows every crater; a little violet comes back from the clouds.
    sun((-0.95, -1.0, 0.62), 5.2, (1.0, 0.95, 1.0))
    sun((0.8, -0.5, -0.9), 0.35, (0.62, 0.35, 1.0), 40)
    background(0.05, (0.5, 0.3, 0.9))
    save("moon_real", 0, solid(render()))


def periodic_noise(width, height, rng, octaves, start, gain=0.5, stretch=1.0):
    """Clouds of numbers that go on without a seam from the right border to the left."""
    out = np.zeros((height, width), np.float32)
    weight = 1.0
    for i in range(octaves):
        n = rng.normal(size=(height, width)).astype(np.float32)
        s = start / 2 ** i
        n = gaussian_filter(n, (s, s * stretch), mode=("reflect", "wrap"))
        out += weight * n / n.std()
        weight *= gain
    return out / out.std()


def bend(field, dx, dy):
    """Moves every point of a field by dx, dy: what makes smoke out of noise."""
    from scipy.ndimage import map_coordinates
    h, w = field.shape
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    return map_coordinates(field, [np.clip(y + dy, 0, h - 1), (x + dx) % w], order=1, mode="grid-wrap")


def nebula(width, height):
    """Gas and dust between the stars, once all the way round: violet, rose and a little teal, with dark lanes."""
    rng = np.random.default_rng(29)
    k = width / 1536
    a = periodic_noise(width, height, rng, 7, 60 * k, 0.56, 1.5)
    dx, dy = periodic_noise(width, height, rng, 4, 70 * k), periodic_noise(width, height, rng, 4, 70 * k)
    a = bend(a, dx * 34 * k, dy * 26 * k)
    ridges = periodic_noise(width, height, rng, 7, 44 * k, 0.60, 1.4)
    ridges = np.exp(-(bend(ridges, dx * 40 * k, dy * 30 * k) / 0.42) ** 2)
    dust = bend(periodic_noise(width, height, rng, 7, 50 * k, 0.60, 1.8), dy * 30 * k, dx * 24 * k)
    x = np.linspace(0, 1, width, endpoint=False)[None]
    y = np.linspace(0, 1, height)[:, None]
    # The band of the galaxy swings up and down once around.
    middle = 0.46 + 0.20 * np.sin(TAU * x + 0.6)
    band = np.exp(-((y - middle) / 0.24) ** 2)
    gas = np.clip(0.5 + 0.36 * a, 0, 1.4) ** 2.0 * (0.22 + 0.95 * band)
    veil = ridges * band * np.clip(0.5 + 0.4 * a, 0, 1)
    lane = 1 - 0.80 * np.clip((dust - 0.25) * 1.1, 0, 1) * band
    hue = np.clip(0.5 + 0.38 * periodic_noise(width, height, rng, 3, 110 * k), 0, 1)
    violet, rose, teal = (np.array(c, np.float32) for c in ((0.115, 0.030, 0.42), (0.52, 0.045, 0.40), (0.015, 0.22, 0.36)))
    tone = violet * (1 - hue[..., None]) + rose * hue[..., None]
    tone = tone * (1 - 0.65 * np.clip(0.3 - hue, 0, 1)[..., None] / 0.3) + teal * 0.65 * np.clip(0.3 - hue, 0, 1)[..., None] / 0.3
    light = gas[..., None] * tone * 0.46 + veil[..., None] * (tone * 0.6 + np.array((0.16, 0.07, 0.20), np.float32)) * 0.44
    light *= lane[..., None]
    # Dust of far stars, too fine to count.
    grain = np.clip(rng.normal(size=(height, width)) - 2.5, 0, None) * band * lane
    light += grain[..., None] * np.array((0.30, 0.26, 0.36), np.float32) * 0.55
    light = 1 - np.exp(-light * 1.5)
    save("nebula", 0, np.concatenate([srgb(light), np.ones((height, width, 1), np.float32)], axis=2))


def sea(width, height, samples, seed):
    """Real clouds, seen from just above them, with the moon behind: bright seams, dark bellies."""
    scene = fresh(width, height, samples, volume=True)
    scene.cycles.volume_bounces = 3
    scene.cycles.volume_step_rate = 1.0
    scene.cycles.volume_max_steps = 256
    camera = scene.camera
    camera.data.type = "PERSP"
    camera.data.lens = 40
    look(camera, (0, -13.5, 1.75), (0, 0, 0.55))
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0, 3.0, -0.2))
    box = bpy.context.object
    box.scale = (17.0, 15.0, 3.4)
    mat = bpy.data.materials.new("Cloud")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    new, link = tree.nodes.new, tree.links.new

    def math_node(kind, a, b=None, c=None, clamp=False):
        node = new("ShaderNodeMath")
        node.operation = kind
        node.use_clamp = clamp
        for socket, value in zip(node.inputs, (a, b, c)):
            if value is None:
                continue
            if hasattr(value, "links"):
                link(value, socket)
            else:
                socket.default_value = value
        return node.outputs[0]

    where = new("ShaderNodeNewGeometry").outputs["Position"]
    split = new("ShaderNodeSeparateXYZ")
    link(where, split.inputs[0])

    def noise(scale, detail, roughness, w):
        node = new("ShaderNodeTexNoise")
        node.noise_dimensions = "4D"
        node.inputs["Scale"].default_value = scale
        node.inputs["Detail"].default_value = detail
        node.inputs["Roughness"].default_value = roughness
        node.inputs["W"].default_value = w
        link(where, node.inputs["Vector"])
        return node.outputs[0]

    big, fine = noise(0.42, 2.0, 0.5, seed), noise(1.5, 7.0, 0.62, seed + 4)
    # Hills of cloud: the top of the sea is a rolling line, its surface is eaten by the fine noise.
    top = math_node("MULTIPLY_ADD", big, 4.6, -2.35)
    depth = math_node("SUBTRACT", top, split.outputs[2])
    eaten = math_node("MULTIPLY_ADD", math_node("SUBTRACT", fine, 0.5), 2.7, depth)
    density = math_node("MULTIPLY", math_node("MULTIPLY", eaten, 2.4, clamp=True), 8.0)
    # Nothing may end at the walls of the box.
    side = math_node("SUBTRACT", 8.0, math_node("ABSOLUTE", split.outputs[0]))
    density = math_node("MULTIPLY", density, math_node("MULTIPLY", side, 0.7, clamp=True))
    volume = new("ShaderNodeVolumePrincipled")
    volume.inputs["Color"].default_value = (0.90, 0.86, 0.96, 1)
    volume.inputs["Anisotropy"].default_value = 0.45
    link(density, volume.inputs["Density"])
    link(volume.outputs[0], new("ShaderNodeOutputMaterial").inputs["Volume"])
    box.data.materials.append(mat)
    sun((0.30, 1.0, 0.42), 9.0, (0.94, 0.76, 1.0), 3)
    sun((-0.7, -0.4, 0.9), 0.35, (0.40, 0.22, 0.95), 30)
    background(0.10, (0.24, 0.10, 0.60))
    picture = render()
    picture[..., :3] = 1 - np.exp(-picture[..., :3] * 1.15)
    picture = solid(picture)
    x = np.linspace(0, 1, width)[None, :, None]
    y = np.linspace(0, 1, height)[:, None, None]
    picture = picture * np.clip(np.minimum(x, 1 - x) / 0.10, 0, 1) * np.clip((1 - y) / 0.25, 0, 1)
    save("sea", 0, picture)


def smoke(n, picks, size, seed=11):
    """A wisp of smoke or dust that curls and thins out, lit from behind: white, to be tinted."""
    gas = Gas(n, n * 3 // 4, n, seed)
    c = np.array([n / 2, n * 3 / 8, n * 0.46])
    lumps, fine = gas.noise(n / 16), gas.noise(n / 40)
    # Torn from the start: a cloud with holes, not a ball.
    torn = np.clip(0.35 + 0.55 * lumps + 0.35 * fine, 0, 1.3)
    gas.smoke = (gas.ball(c, n * (0.20 + 0.05 * lumps), n * 0.10) * torn).astype(np.float32)
    gas.heat = gas.smoke * 0.35
    out = gas.cells - c[:, None, None, None]
    r = np.sqrt((out ** 2).sum(axis=0)) + 1e-3
    near = np.exp(-((r / (n * 0.26)) ** 2))
    gas.u = (out / r * near * n * 0.012 * (1 + 0.9 * lumps)).astype(np.float32)
    for axis in range(3):
        gas.u[axis] += near * n * 0.010 * gas.noise(n / 12)
    clean("smoke")
    pictures = {}
    for step in range(1, max(picks) + 1):
        if step < 7:
            push = near * n * 0.020 * (1 - step / 7) * (1 + 0.6 * fine)
            gas.smoke = gas.carry(gas.smoke, gas.cells - out / r * push)
        gas.step(lift=0.035 * n / 96, swirl=0.46, cool=0.006, thin=0.022)
        if step in picks:
            pictures[step] = gas.look(dense=17 / n, glow=0, lights=((0.95, (0.5, 1.0, 1.4)), (0.25, (-1, -0.6, 0.6))))
    for i, step in enumerate(picks):
        body, _, cover = pictures[step]
        last = np.clip((len(picks) - i) / 6, 0, 1)
        color = np.repeat(srgb(np.clip(body * 1.25, 0, 1))[..., None], 3, axis=2)
        picture = np.concatenate([color, np.clip(cover, 0, 1)[..., None]], axis=2)
        save("smoke", i, fade_edges(sized(picture, size), 0.12, round_off=True) * last)


def bake(quick, only=None):
    from fire import fireball
    k = 2 if quick else 1
    jobs = {
        "moon_real": lambda: moon(640 // k, 24 if quick else 96, 7 if quick else 8),
        "nebula": lambda: nebula(1536 // k, 384 // k),
        "sea": lambda: sea(1024 // k, 288 // k, 24 if quick else 128, 3.0),
        "voidfire": lambda: fireball(64 if quick else 208, [1, 2, 4, 7, 12, 18, 26, 36] if quick else [1, 2, 3, 4, 5, 7, 9, 11, 14, 17, 20, 24, 28, 33, 38, 44, 51, 59, 67, 75],
                                     160 if quick else 416, "voidfire", VOID_FIRE, (0.30, 0.22, 0.42), 7),
        "smoke": lambda: smoke(64 if quick else 128, [1, 3, 6, 10, 15, 21, 28, 36] if quick else [1, 2, 4, 6, 8, 11, 14, 18, 22, 27, 32, 38, 45, 52, 60, 68],
                               128 if quick else 256),
    }
    for name, job in jobs.items():
        if only and name not in only:
            continue
        with timed(name):
            clean(name)
            job()
