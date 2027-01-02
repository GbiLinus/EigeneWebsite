"""The bullet of the Scatha film in slow motion: copper over lead, six grooves from the barrel, and a tip cut from an
amethyst. It is seen from behind and beside, the way the film's camera flies with it; its pictures turn it by one groove.
"""
from blocks import *

FRAMES = 8
SIZE = (704, 352)
# How far the camera looks past its flight, in degrees, and how much of it one sees from above.
ASIDE, ABOVE = 47.0, 5.0


def turned_shape(name, profile, mat, groove=0.0, twist=0.0, sides=192):
    """A turned body along x from (place, radius) pairs; grooves are cut where the profile says so (third value)."""
    vertices, faces = [], []
    for x, r, cut in profile:
        for i in range(sides):
            a = TAU * i / sides
            wave = math.cos(6 * (a - twist * x))
            deep = groove * cut * min(1.0, max(0.0, (wave - 0.35) * 6))
            vertices.append((x, (r - deep) * math.cos(a), (r - deep) * math.sin(a)))
    for j in range(len(profile) - 1):
        for i in range(sides):
            k = (i + 1) % sides
            faces.append((j * sides + i, j * sides + k, (j + 1) * sides + k, (j + 1) * sides + i))
    return mesh(name, vertices, faces, mat, smooth=True)


def metal(name, color, rough, streak=0.5):
    mat = material(name, Base_Color=color, Metallic=1.0, Roughness=rough, Anisotropic=0.5)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    shader = tree.nodes["Principled BSDF"]
    where = new("ShaderNodeTexCoord")
    map_ = new("ShaderNodeMapping")
    # Marks of the lathe run around it, marks of the barrel along it.
    map_.inputs["Scale"].default_value = (90, 3, 3)
    link(where.outputs["Object"], map_.inputs[0])
    lines = new("ShaderNodeTexNoise")
    lines.inputs["Scale"].default_value = 1.6
    lines.inputs["Detail"].default_value = 5
    link(map_.outputs[0], lines.inputs["Vector"])
    ramp = new("ShaderNodeMapRange")
    ramp.inputs[1].default_value, ramp.inputs[2].default_value = 0.3, 0.7
    ramp.inputs[3].default_value, ramp.inputs[4].default_value = rough * (1 - streak * 0.5), rough * (1 + streak)
    link(lines.outputs[0], ramp.inputs[0])
    link(ramp.outputs[0], shader.inputs["Roughness"])
    bump = new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.10
    bump.inputs["Distance"].default_value = 0.01
    link(lines.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], shader.inputs["Normal"])
    return mat


def curve(points, n=14):
    """Smooths a list of (place, radius, cut) by straight steps, so grooves have corners to be cut into."""
    out = []
    for (x0, r0, c0), (x1, r1, c1) in zip(points, points[1:]):
        steps = max(2, int(n * abs(x1 - x0) / 0.3))
        for i in range(steps):
            f = i / steps
            out.append((x0 + (x1 - x0) * f, r0 + (r1 - r0) * f, c0 + (c1 - c0) * f))
    return out + [points[-1]]


def scene_(width, height, samples):
    scene = fresh(width, height, samples)
    reset()
    scene.cycles.max_bounces = 8
    copper = metal("Copper", (0.86, 0.36, 0.16), 0.20)
    lead = metal("Lead", (0.30, 0.31, 0.36), 0.34)
    brass = metal("Band", (0.95, 0.68, 0.30), 0.16)
    whole = bpy.data.objects.new("Bullet", None)
    scene.collection.objects.link(whole)
    parts = [
        # The base, drawn in, then the body with its grooves.
        turned_shape("Base", curve([(-1.30, 0.0, 0), (-1.30, 0.20, 0), (-1.285, 0.225, 0), (-1.02, 0.292, 0)]), lead),
        turned_shape("Body", curve([(-1.02, 0.292, 0), (-1.00, 0.305, 0), (-0.98, 0.31, 1), (-0.42, 0.31, 1), (-0.40, 0.31, 0), (-0.385, 0.288, 0),
                                    (-0.345, 0.288, 0), (-0.33, 0.31, 0), (-0.31, 0.31, 1), (-0.12, 0.31, 1), (-0.10, 0.31, 0)], 30), copper, 0.022, 0.9),
        turned_shape("Ring", curve([(-0.40, 0.2905, 0), (-0.385, 0.296, 0), (-0.345, 0.296, 0), (-0.33, 0.2905, 0)]), brass),
        turned_shape("Nose", [(x, 0.31 * math.sqrt(max(0.0, 1 - ((x + 0.10) / 1.12) ** 2)) ** 1.25, 0) for x in np.linspace(-0.10, 0.62, 40)], copper),
        turned_shape("Collar", curve([(0.60, 0.216, 0), (0.605, 0.232, 0), (0.655, 0.222, 0), (0.66, 0.19, 0)]), brass),
    ]
    tip = material("Tip", Base_Color=(0.50, 0.20, 0.95), Roughness=0.06, Specular_IOR_Level=0.9, Coat_Weight=1.0, Coat_Roughness=0.03,
                   Emission_Color=(0.55, 0.18, 1.0, 1), Emission_Strength=1.1)
    b = Builder(3)
    rng = RNG(4)
    ring = [(0.64, 0.185 * math.cos(TAU * i / 6), 0.185 * math.sin(TAU * i / 6)) for i in range(6)]
    high = [(0.86, 0.125 * math.cos(TAU * (i + 0.5) / 6), 0.125 * math.sin(TAU * (i + 0.5) / 6)) for i in range(6)]
    point = (1.12, 0.01, 0.0)
    vertices = ring + high + [point]
    faces = []
    for i in range(6):
        j = (i + 1) % 6
        faces += [(i, j, 6 + i), (j, 6 + j, 6 + i), (6 + i, 6 + j, 12)]
    parts.append(mesh("Tip", vertices, faces, tip, smooth=False))
    for obj in parts:
        obj.parent = whole
    camera = scene.camera
    camera.data.type = "PERSP"
    camera.data.lens = 72
    a, e = math.radians(ASIDE), math.radians(ABOVE)
    # It flies along x. Behind it and to its right, it shrinks to the left of the picture.
    way = np.array([-math.cos(a) * math.cos(e), -math.sin(a) * math.cos(e), math.sin(e)])
    camera.data.sensor_width = 36
    look(camera, tuple(way * 5.4 + np.array([-0.16, 0, 0])), (-0.16, 0, 0))
    scene.render.film_transparent = True

    def panel(position, energy, size, color):
        light(position, energy, size, color, (0, 0, 0))
    # The muzzle's fire behind it, violet and cyan crystals on both sides, a cold sky for the long highlight.
    panel((-4.0, 1.6, 0.6), 190, 1.1, (1.0, 0.55, 0.22))
    panel((1.4, -3.0, 2.8), 260, 1.6, (0.60, 0.42, 1.0))
    panel((-0.6, -3.4, -1.6), 70, 1.6, (0.15, 0.65, 1.0))
    panel((0.4, 1.0, 3.6), 150, 0.7, (0.85, 0.90, 1.0))
    panel((3.2, -1.0, -0.8), 110, 1.0, (1.0, 0.25, 0.8))
    background(0.035, (0.5, 0.4, 1.0))
    return whole


def bake(quick=False, frames=None):
    width, height = (s // (2 if quick else 1) for s in SIZE)
    whole = scene_(width, height, 32 if quick else 96)
    clean("bullet")
    with timed("bullet"):
        for i in range(frames or (1 if quick else FRAMES)):
            whole.rotation_euler = (TAU / 6 * i / FRAMES, 0, 0)
            save("bullet", i, solid(render() * np.array([1.15, 1.15, 1.15, 1.0], np.float32)))


if __name__ == "__main__":
    bake("--quick" in sys.argv)
