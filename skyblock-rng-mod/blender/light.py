"""Light and small shapes every scene uses: discs, glow, glint, beams, streak, panel shadow. Mostly plain mathematics;
the beams are real light: a lamp in a perforated ball, standing in haze."""
import numpy as np

from studio import *


def grid(size):
    """Coordinates of the pixel centres, -1 to 1."""
    line = (np.arange(size) + 0.5) / size * 2 - 1
    return np.meshgrid(line, line)


def white(alpha):
    alpha = np.clip(alpha, 0, 1)[..., None]
    return np.concatenate([np.repeat(alpha, 3, axis=2), alpha], axis=2)


def disc(size, margin):
    """A disc with one soft texel around it; margin texels stay free on every side."""
    x, y = grid(size)
    distance = np.hypot(x, y) * size / 2
    return white((size / 2 - margin) + 0.5 - distance)


def glow(size):
    x, y = grid(size)
    r = np.clip(np.hypot(x, y), 0, 1)
    # A bright heart and a wide, soft skirt that ends exactly at the edge.
    return white(0.72 * (1 - r * r) ** 2.4 + 0.28 * np.exp(-r * r * 22) * (1 - r))


def spark(size):
    x, y = grid(size)
    r = np.hypot(x, y)
    fade = np.clip(1 - r, 0, 1)
    across = np.exp(-np.abs(y) * 70) * np.clip(1 - np.abs(x), 0, 1) ** 2.2
    along = np.exp(-np.abs(x) * 70) * np.clip(1 - np.abs(y), 0, 1) ** 2.2
    u, v = (x + y) * 0.7071, (x - y) * 0.7071
    diagonal = (np.exp(-np.abs(u) * 80) + np.exp(-np.abs(v) * 80)) * np.clip(1 - r * 2.2, 0, 1) ** 2 * 0.5
    heart = np.exp(-r * r * 160) + 0.35 * np.exp(-r * r * 22) * fade
    return white(across + along + diagonal + heart)


def streak(width, height):
    """A thin line of light, brightest in the middle, gone at both ends."""
    x = (np.arange(width) + 0.5) / width * 2 - 1
    y = (np.arange(height) + 0.5) / height * 2 - 1
    x, y = np.meshgrid(x, y)
    return white(np.clip(1 - np.abs(x), 0, 1) ** 1.6 * np.exp(-y * y * 9) * (1 - y * y))


def shadow(size):
    """A panel's soft shadow, to be stretched by its middle: a rounded square blurred at its edge."""
    x, y = grid(size)
    inner = 0.30
    dx, dy = np.maximum(np.abs(x) - inner, 0), np.maximum(np.abs(y) - inner, 0)
    distance = np.hypot(dx, dy) / (1 - inner)
    return white(np.clip(1 - distance, 0, 1) ** 2.2)


def rays(size, samples):
    """Beams of light: a lamp inside a ball full of holes, in haze. Cycles traces the light through the holes."""
    rng = np.random.default_rng(11)
    scene = fresh(size, samples=samples, volume=True)
    scene.camera.data.ortho_scale = 2.0
    scene.cycles.volume_bounces = 0
    lamp = bpy.data.lights.new("Lamp", "POINT")
    lamp.energy = 60
    lamp.shadow_soft_size = 0.004
    obj = bpy.data.objects.new("Lamp", lamp)
    scene.collection.objects.link(obj)
    # The ball: a ring of plates around the lamp in the picture's plane, with gaps of different width between them.
    edges, angle = [], 0.0
    while angle < TAU:
        gap, plate = rng.uniform(0.015, 0.075), rng.uniform(0.05, 0.16)
        edges.append((angle + gap, min(TAU, angle + gap + plate)))
        angle += gap + plate
    vertices, faces = [], []
    for a, b in edges:
        n = len(vertices)
        for t in (a, b):
            for h in (-0.3, 0.3):
                vertices.append((math.cos(t) * 0.045, h, math.sin(t) * 0.045))
        faces.append((n, n + 1, n + 3, n + 2))
    mesh("Ball", vertices, faces, material(Base_Color=(0, 0, 0), Roughness=1.0), smooth=False)
    bpy.ops.mesh.primitive_cube_add(size=1)
    box = bpy.context.object
    box.scale = (2.2, 0.12, 2.2)
    haze = bpy.data.materials.new("Haze")
    haze.use_nodes = True
    haze.node_tree.nodes.clear()
    scatter = haze.node_tree.nodes.new("ShaderNodeVolumeScatter")
    scatter.inputs["Density"].default_value = 0.6
    out = haze.node_tree.nodes.new("ShaderNodeOutputMaterial")
    haze.node_tree.links.new(scatter.outputs[0], out.inputs["Volume"])
    box.data.materials.append(haze)
    picture = render()
    value = picture[..., 0]
    x, y = grid(size)
    r = np.hypot(x, y)
    # Light thins out with the distance squared; the picture keeps the beams and fades them evenly.
    value = value * np.maximum(r, 0.05) ** 1.15
    value /= np.percentile(value[(r > 0.1) & (r < 0.8)], 99)
    fade = np.clip(1 - r, 0, 1) ** 1.5 * np.clip((r - 0.01) / 0.09, 0, 1)
    return white(np.clip(value, 0, 1) * fade)


def bake(quick):
    for name, picture in {
        "disc": lambda: disc(64, 2),
        "disc_big": lambda: disc(256, 2),
        "glow": lambda: glow(256),
        "spark": lambda: spark(128),
        "streak": lambda: streak(256, 16),
        "shadow": lambda: shadow(96),
        "rays": lambda: rays(256 if quick else 512, 64 if quick else 400),
    }.items():
        with timed(name):
            clean(name)
            save(name, 0, picture())
