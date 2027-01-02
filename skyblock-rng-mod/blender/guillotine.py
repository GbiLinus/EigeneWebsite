"""What moves in the Revenant film and is not a Minecraft model: the blade in its carriage, and a bank of mist.

The blade is one picture, seen from straight ahead; the film puts it into the scene by its four corners.
"""
from blocks import *

# The picture shows this much of the blade's plane, in blocks: from its lowest point at 0 up.
BLADE_LEFT, BLADE_RIGHT, BLADE_LOW, BLADE_HIGH = -0.84, 0.84, -0.04, 1.30
SLANT = 0.30


def scratched(name, color, rough, seed):
    """Forged steel: scratches that run down with the stroke, stains, and a reflection that is not quite even."""
    mat = material(name, Base_Color=color, Metallic=1.0, Roughness=rough)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    shader = tree.nodes["Principled BSDF"]
    where = new("ShaderNodeTexCoord")
    map_ = new("ShaderNodeMapping")
    map_.inputs["Scale"].default_value = (46, 1, 1.6)
    map_.inputs["Location"].default_value = (seed, 0, 0)
    link(where.outputs["Object"], map_.inputs[0])
    lines = new("ShaderNodeTexNoise")
    lines.inputs["Scale"].default_value = 2.2
    lines.inputs["Detail"].default_value = 6
    link(map_.outputs[0], lines.inputs["Vector"])
    stains = new("ShaderNodeTexNoise")
    stains.inputs["Scale"].default_value = 7.0
    stains.inputs["Detail"].default_value = 8
    link(where.outputs["Object"], stains.inputs["Vector"])
    ramp = new("ShaderNodeMapRange")
    ramp.inputs[1].default_value, ramp.inputs[2].default_value = 0.35, 0.7
    ramp.inputs[3].default_value, ramp.inputs[4].default_value = rough * 0.7, rough * 1.9
    link(stains.outputs[0], ramp.inputs[0])
    link(ramp.outputs[0], shader.inputs["Roughness"])
    dirt = new("ShaderNodeMix")
    dirt.data_type = "RGBA"
    dirt.inputs[6].default_value = (*color, 1)
    dirt.inputs[7].default_value = (color[0] * 0.66, color[1] * 0.60, color[2] * 0.54, 1)
    much = new("ShaderNodeMapRange")
    much.inputs[1].default_value, much.inputs[2].default_value = 0.52, 0.86
    link(stains.outputs[0], much.inputs[0])
    link(much.outputs[0], dirt.inputs[0])
    link(dirt.outputs[2], shader.inputs["Base Color"])
    bump = new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.16
    bump.inputs["Distance"].default_value = 0.02
    link(lines.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], shader.inputs["Normal"])
    return mat


def slab(name, outline, z0, z1, mat, bevel=0.0):
    """A flat shape in the blade's plane with a thickness; outline against the clock."""
    n = len(outline)
    vertices = [tuple(blend((x, y, z))) for z in (z1, z0) for x, y in outline]
    faces = [tuple(range(n)), tuple(range(2 * n - 1, n - 1, -1))] + [(i, i + n, (i + 1) % n + n, (i + 1) % n) for i in range(n)]
    obj = mesh(name, vertices, faces, mat, smooth=False)
    if bevel:
        soft = obj.modifiers.new("Bevel", "BEVEL")
        soft.width = bevel
        soft.segments = 3
    return obj


def blade(quick=False):
    width = 768
    height = round(width * (BLADE_HIGH - BLADE_LOW) / (BLADE_RIGHT - BLADE_LEFT))
    scene = fresh(width // (2 if quick else 1), height // (2 if quick else 1), 48 if quick else 200)
    reset()
    camera = scene.camera
    camera.data.ortho_scale = BLADE_RIGHT - BLADE_LEFT
    middle = ((BLADE_LEFT + BLADE_RIGHT) / 2, (BLADE_LOW + BLADE_HIGH) / 2)
    look(camera, tuple(blend((middle[0], middle[1], 10))), tuple(blend((middle[0], middle[1], 0))))
    steel_ = scratched("Steel", (0.50, 0.53, 0.58), 0.26, 3.0)
    ground = scratched("Ground", (0.82, 0.85, 0.90), 0.16, 9.0)
    slab("Blade", [(-0.66, 0.085), (0.66, 0.085 + SLANT), (0.66, 0.86), (-0.66, 0.86)], -0.02, 0.02, steel_, 0.004)
    # The ground edge leans back, so it catches other light than the face.
    edge = [(-0.66, 0.0, 0.0), (0.66, SLANT, 0.0), (0.66, SLANT + 0.105, 0.024), (-0.66, 0.105, 0.024)]
    mesh("Edge", [tuple(blend(p)) for p in edge], [(0, 1, 2, 3)], ground, smooth=False)
    b = Builder(4)
    log_ = skin("log", log(5, 0x20150D, 0x46301D, 0x6A4C30), 0.7, spec=0.35)
    iron = skin("iron", steel(41, 0x14161B, 0x2C3038, 0x565C68), 0.36, 0.3, metal=0.85)
    lead = skin("lead", steel(44, 0x1E2026, 0x3A3D45, 0x5C616C), 0.45, 0.4, metal=0.6)
    b.box((-0.68, 0.80, -0.08), (0.68, 1.12, 0.08), log_, shade=1.0, shift=(0, 0))
    b.box((-0.44, 0.84, 0.08), (0.44, 1.08, 0.14), lead, shade=1.0)
    for x in (-0.58, -0.03, 0.52):
        b.box((x, 0.72, 0.075), (x + 0.06, 1.13, 0.15), iron, shade=1.0)
    for s in (-1, 1):
        lo, hi = sorted((s * 0.62, s * 0.82))
        b.box((lo, 0.70, -0.06), (hi, 0.80, 0.11), iron, shade=1.0)
        b.box((lo, 1.06, -0.06), (hi, 1.16, 0.11), iron, shade=1.0)
    b.box((-0.05, 1.12, -0.05), (0.05, 1.17, 0.05), iron, shade=1.0)
    b.object("Carriage")
    rivets = material("Rivet", Base_Color=(0.35, 0.36, 0.40), Metallic=1.0, Roughness=0.3)
    for x in (-0.55, 0.0, 0.55):
        for y in (0.76, 0.88, 1.04):
            sphere(0.016, tuple(blend((x, y, 0.15))), rivets, 16, 8)
    for x in (-0.52, -0.26, 0.26, 0.52):
        sphere(0.02, tuple(blend((x, 0.74, 0.022))), rivets, 16, 8)
    bpy.ops.mesh.primitive_torus_add(location=blend((0, 1.215, 0)), rotation=(math.pi / 2, 0, 0), major_radius=0.05, minor_radius=0.014)
    bpy.context.object.data.materials.append(rivets)
    # The moon from behind the left shoulder, the lanterns on both sides, and dark walls for the steel to mirror.
    light(tuple(blend((-3.2, 3.6, 2.4))), 260, 1.6, (0.55, 0.72, 1.0), tuple(blend((0, 0.5, 0))))
    light(tuple(blend((-1.3, 1.6, 0.9))), 16, 0.35, (1.0, 0.60, 0.25), tuple(blend((-0.2, 0.6, 0))))
    light(tuple(blend((1.3, 1.6, 0.9))), 22, 0.35, (1.0, 0.60, 0.25), tuple(blend((0.2, 0.6, 0))))
    light(tuple(blend((0.4, -1.2, 5.0))), 40, 2.4, (0.55, 0.70, 1.0), tuple(blend((0, 0.3, 0))))
    background(0.05, (0.35, 0.5, 0.9))
    clean("blade")
    with timed("blade"):
        save("blade", 0, solid(render() * np.array([1.25, 1.25, 1.25, 1.0], np.float32)))


def mist():
    """A long bank of mist whose ends meet, so it can drift past for ever: white, only its density counts."""
    h, w = 256, 1024
    turn = np.arange(w) / w * TAU
    y = np.linspace(1, 0, h)
    ring = np.stack(np.broadcast_arrays(np.cos(turn)[None] * 2.6, np.sin(turn)[None] * 2.6, y[:, None] * 3.4), axis=2)
    big = fbm(ring * 0.7, 21, 6)
    small = fbm(ring * 1.9 + big[..., None] * 1.6, 22, 5)
    top = 0.42 + 0.5 * big
    body = np.clip((top - y[:, None]) / 0.45, 0, 1) * np.clip(y[:, None] / 0.18, 0, 1)
    dense = body * np.clip(0.15 + 1.5 * (big * 0.55 + small * 0.75 - 0.42), 0, 1)
    dense = np.clip(dense, 0, 1) ** 1.15
    clean("mist")
    save("mist", 0, np.repeat(dense[..., None], 4, 2))


def bake(quick=False):
    blade(quick)
    mist()


if __name__ == "__main__":
    bake("--quick" in sys.argv)
