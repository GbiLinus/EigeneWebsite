"""Things that turn, roll and pay out: confetti and coins that tumble, the ball and pegs of the plinko board, the slot
machine with its lever, and the cone of a spotlight."""
import numpy as np

from studio import *


def linear(rgb):
    c = np.array([(rgb >> 16 & 255) / 255, (rgb >> 8 & 255) / 255, (rgb & 255) / 255])
    return tuple(np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4))


def box(name, size, location, mat, bevel=0.0, segments=4, rotation=(0, 0, 0)):
    bpy.ops.mesh.primitive_cube_add(size=1, location=location, rotation=rotation)
    obj = bpy.context.object
    obj.name = name
    obj.scale = size
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    if bevel:
        mod = obj.modifiers.new("Bevel", "BEVEL")
        mod.width = bevel
        mod.segments = segments
        obj.data.shade_smooth()
    obj.data.materials.append(mat)
    return obj


def cylinder(radius, depth, location, mat, rotation=(0, 0, 0), bevel=0.0, vertices=64):
    bpy.ops.mesh.primitive_cylinder_add(radius=radius, depth=depth, location=location, rotation=rotation, vertices=vertices)
    obj = bpy.context.object
    if bevel:
        mod = obj.modifiers.new("Bevel", "BEVEL")
        mod.width = bevel
        mod.segments = 4
        mod.limit_method = "ANGLE"
    obj.data.shade_smooth()
    obj.data.materials.append(mat)
    return obj


def gold(roughness=0.22):
    return material("Gold", Base_Color=linear(0xFFC23C), Metallic=1.0, Roughness=roughness)


def show_room(strength=0.5):
    """Metal needs something to mirror: a bright floor and a few soft boxes."""
    background(strength, linear(0xBFC6E0))
    light((-4, -6, 6), 700, size=2.5)
    light((5, -5, 2), 260, size=2.0, color=linear(0xFFE2B8))
    light((0, -3, -6), 160, size=5.0, color=linear(0x9FB4FF))


def confetti(count, size, samples):
    """One scrap of paper, turning over; white, for any colour."""
    fresh(size, samples=samples)
    background(0.25)
    light((-3, -6, 6), 750, size=2.0)
    light((4, 3, -4), 120, size=4.0)
    mat = material("Paper", Base_Color=(0.8, 0.8, 0.8), Roughness=0.55)
    n, m = 10, 6
    bent = [(x / n * 1.5 - 0.75, 0.16 * np.sin(np.pi * x / n) - 0.08, y / m * 0.86 - 0.43) for x in range(n + 1) for y in range(m + 1)]
    faces = [(x * (m + 1) + y, x * (m + 1) + y + 1, (x + 1) * (m + 1) + y + 1, (x + 1) * (m + 1) + y) for x in range(n) for y in range(m)]
    obj = mesh("Scrap", bent, faces, mat)
    clean("confetti")
    for i in range(count):
        a = TAU * i / count
        obj.rotation_euler = (a, 0.5 * np.sin(a), 0.7 + 0.5 * np.sin(a + 1))
        picture = grey(solid(render()), 0.95)
        save("confetti", i, picture)


def coin(count, size, samples):
    fresh(size, samples=samples)
    show_room()
    metal = gold(0.24)
    field = material("Field", Base_Color=linear(0xC4761A), Metallic=1.0, Roughness=0.42)
    parts = [cylinder(0.92, 0.16, (0, 0, 0), metal, (np.pi / 2, 0, 0), 0.03), cylinder(0.80, 0.175, (0, 0, 0), field, (np.pi / 2, 0, 0))]
    bpy.ops.mesh.primitive_torus_add(major_radius=0.82, minor_radius=0.065, location=(0, 0, 0), rotation=(np.pi / 2, 0, 0), major_segments=64, minor_segments=12)
    parts.append(bpy.context.object)
    for y in (-0.09, 0.09):
        star = [(0.0, y * 2.4, 0.0)] + [(np.sin(TAU * k / 10) * (0.56 if k % 2 == 0 else 0.25), y, np.cos(TAU * k / 10) * (0.56 if k % 2 == 0 else 0.25)) for k in range(10)]
        parts.append(mesh("Star", star, [(0, 1 + k, 1 + (k + 1) % 10) for k in range(10)], metal, smooth=False))
    parts[2].data.shade_smooth()
    parts[2].data.materials.append(metal)
    pivot = bpy.data.objects.new("Pivot", None)
    bpy.context.scene.collection.objects.link(pivot)
    for p in parts:
        p.parent = pivot
    clean("coin")
    for i in range(count):
        pivot.rotation_euler = (0.16, 0.0, np.pi * i / count)
        save("coin", i, solid(render()))


def ball(count, size, samples):
    """The plinko ball: gold, with rings around it, so one sees it roll."""
    fresh(size, samples=samples)
    show_room()
    sphere_ = sphere(0.94, mat=gold(0.16), segments=96, rings=48)
    dark = material("Ring", Base_Color=linear(0xB4561A), Metallic=1.0, Roughness=0.3)
    pivot = bpy.data.objects.new("Pivot", None)
    bpy.context.scene.collection.objects.link(pivot)
    sphere_.parent = pivot
    for tilt in (0.35, 0.35 + np.pi / 2):
        bpy.ops.mesh.primitive_torus_add(major_radius=0.925, minor_radius=0.045, rotation=(0.9, tilt, 0), major_segments=96, minor_segments=10)
        ring = bpy.context.object
        ring.data.shade_smooth()
        ring.data.materials.append(dark)
        ring.parent = pivot
    clean("ball")
    for i in range(count):
        pivot.rotation_euler = (0, TAU * i / count, 0)
        save("ball", i, solid(render()))


def peg(size, samples):
    fresh(size, samples=samples)
    show_room(0.35)
    sphere(0.93, mat=material("Pearl", Base_Color=linear(0xD8DCF0), Metallic=0.7, Roughness=0.2), segments=64, rings=32)
    clean("peg")
    save("peg", 0, solid(render()))


def bulb(size, samples):
    """A lamp in its socket, dark; the game puts the light on top."""
    fresh(size, samples=samples)
    show_room(0.3)
    cylinder(0.94, 0.3, (0, 0.5, 0), gold(0.3), (np.pi / 2, 0, 0), 0.08)
    sphere(0.70, mat=material("Glass", Base_Color=linear(0xFFF0D0), Roughness=0.12, Coat_Weight=1.0), segments=48, rings=24)
    clean("bulb")
    save("bulb", 0, solid(render()))


def lever(count, width, samples):
    """The arm of the slot machine from up (first frame) to down (last)."""
    height = width * 2
    scene = fresh(width, height, samples)
    scene.camera.data.ortho_scale = 4.0
    look(scene.camera, (3.0, -10, 1.8), (0, 0, 0))
    show_room()
    metal, red = material("Steel", Base_Color=linear(0xD8DCE6), Metallic=1.0, Roughness=0.18), material("Red", Base_Color=linear(0xD0142C), Roughness=0.14, Coat_Weight=1.0)
    brass = gold()
    cylinder(0.42, 0.46, (0, 0, 0), brass, (0, np.pi / 2, 0), 0.06)
    cylinder(0.27, 0.62, (0, 0, 0), material("Dark", Base_Color=linear(0x4A1220), Roughness=0.35), (0, np.pi / 2, 0), 0.05)
    pivot = bpy.data.objects.new("Pivot", None)
    scene.collection.objects.link(pivot)
    rod = cylinder(0.095, 1.42, (0, 0, 0.71), metal, bevel=0.02)
    collar = cylinder(0.15, 0.12, (0, 0, 1.22), brass, bevel=0.03)
    knob = sphere(0.30, (0, 0, 1.52), red, 64, 32)
    for part in (rod, collar, knob):
        part.parent = pivot
    clean("lever")
    for i in range(count):
        # Towards the player and down.
        pivot.rotation_euler = (np.radians(-8 + 158 * i / (count - 1)), 0, 0)
        save("lever", i, solid(render()))


def slots(width, samples):
    """The machine without its reels: cabinet, sign, window frame, tray. Same measures as in SlotMachineAnimation (262 x 196)."""
    units_w, units_h = 232.0, 200.0
    height = round(width * units_h / units_w)
    scene = fresh(width, height, samples)
    scene.camera.data.ortho_scale = units_w / 100.0
    # Unit: 1/100 panel unit, origin in the middle of the picture, whose top is 2 units above the panel.
    X = lambda x: x / 100.0
    Z = lambda y: (98.0 - y) / 100.0
    background(0.55, linear(0xC8B8D8))
    light((-3, -5, 4), 260, size=2.0)
    light((3, -5, 3), 120, size=2.0, color=linear(0xFFD9A0))
    light((0, -4, -4), 50, size=4.0, color=linear(0xFF8AA0))
    brass = gold(0.26)
    red = material("Lacquer", Base_Color=linear(0x8E1230), Roughness=0.28, Coat_Weight=1.0, Coat_Roughness=0.05)
    deep = material("Deep", Base_Color=linear(0x5A0C20), Roughness=0.4, Specular_IOR_Level=0.3, Coat_Weight=0.35, Coat_Roughness=0.12)
    black = material("Black", Base_Color=linear(0x0A0407), Roughness=0.8, Specular_IOR_Level=0.0)

    def slab(x0, y0, x1, y1, front, back, mat, bevel):
        return box("Slab", ((x1 - x0) / 100, back - front, (y1 - y0) / 100), (X((x0 + x1) / 2), (front + back) / 2, Z((y0 + y1) / 2)), mat, bevel)

    def cut(target, x0, y0, x1, y1, bevel=0.03):
        tool = box("Cut", ((x1 - x0) / 100, 3, (y1 - y0) / 100), (X((x0 + x1) / 2), 0, Z((y0 + y1) / 2)), black, bevel)
        tool.hide_render = True
        mod = target.modifiers.new("Cut", "BOOLEAN")
        mod.object = tool
        mod.solver = "EXACT"

    window = (-93, 50, 93, 132.4)
    body = slab(-112, 32, 112, 196, 0.0, 0.6, red, 0.10)
    cut(body, *window)
    cut(body, -58, 175, 58, 189, 0.04)
    # Brass around the edge: the same slab, a little larger and further back.
    trim = slab(-114, 30, 114, 198, 0.08, 0.6, brass, 0.11)
    cut(trim, *window)
    cut(trim, -58, 175, 58, 189, 0.04)
    frame = slab(window[0] - 4, window[1] - 4, window[2] + 4, window[3] + 4, -0.05, 0.1, brass, 0.03)
    cut(frame, window[0] + 1, window[1] + 1, window[2] - 1, window[3] - 1, 0.03)
    tray = slab(-61, 172, 61, 192, -0.05, 0.1, brass, 0.04)
    cut(tray, -56, 176, 56, 188, 0.04)
    slab(-60, 170, 60, 194, 0.45, 0.5, black, 0)
    # Plate for the text under the window.
    plate = slab(-90, 137, 90, 156, -0.02, 0.1, brass, 0.05)
    cut(plate, -87, 139.5, 87, 153.5, 0.04)
    slab(-88, 138, 88, 155, -0.008, 0.06, black, 0.0)
    # Columns left and right of the lower part.
    for x in (-101, 101):
        cylinder(0.035, 1.36, (X(x), -0.01, Z(114)), brass, bevel=0.01)
        for y in (46, 182):
            sphere(0.055, (X(x), -0.02, Z(y)), brass, 32, 16)
    # The sign on top.
    slab(-106, 0, 106, 40, -0.10, 0.4, brass, 0.13)
    slab(-103, 3, 103, 37, -0.16, 0.3, deep, 0.11)
    clean("slots")
    save("slots", 0, solid(render()))


def gem(location, height, radius, rgb, tilt=0.0, lean=0.0, glow=0.9):
    """A six-sided crystal with a point, lit from inside."""
    rings = [(0.0, radius * 0.82), (height * 0.66, radius), (height, 0.0)]
    points = [(r * np.cos(TAU * k / 6 + 0.3), r * np.sin(TAU * k / 6 + 0.3), z) for z, r in rings[:2] for k in range(6)] + [(0, 0, height)]
    faces = [(k, (k + 1) % 6, 6 + (k + 1) % 6, 6 + k) for k in range(6)] + [(6 + k, 6 + (k + 1) % 6, 12) for k in range(6)]
    color = linear(rgb)
    mat = material("Gem", Base_Color=color, Roughness=0.08, Coat_Weight=1.0, Emission_Color=color, Emission_Strength=glow)
    obj = mesh("Gem", points, faces, mat, smooth=False)
    obj.location = location
    obj.rotation_euler = (lean, tilt, 0)
    return obj


# The five crystals of the Nucleus: Jade, Amber, Amethyst, Sapphire, Topaz.
CRYSTALS = [0x2FD67A, 0xFF9420, 0xB04DFF, 0x33AFFF, 0xFFE03A]
# The colours of the slots from the middle outwards, as in PlinkoAnimation.
RINGS = [0xFFD24A, 0xC040FF, 0x4F7BFF, 0x4FE06A, 0x9AA2B4]


def board(width, samples):
    """The plinko board with its pegs and slots. Same measures as in PlinkoAnimation: units from the middle, y down."""
    left, top, units_w, units_h = -86.0, 31.0, 172.0, 158.0
    height = round(width * units_h / units_w)
    scene = fresh(width, height, samples)
    scene.camera.data.ortho_scale = units_w / 100.0
    X = lambda x: x / 100.0
    Z = lambda y: (top + units_h / 2 - y) / 100.0
    background(0.42, linear(0xBDB4E4))
    light((-2.2, -3.2, 3.4), 95, size=0.9)
    light((2.6, -4.0, 1.0), 26, size=1.6, color=linear(0xFFD9A0))
    light((0.0, -2.6, -2.6), 10, size=2.0, color=linear(0x8AA0FF), target=(0, 0, -0.5))
    brass = gold(0.24)
    dark = material("Dark", Base_Color=linear(0x0C0A18), Roughness=0.55)

    # The back: a wall of dark amethyst, cut in flat faces.
    wall = bpy.data.materials.new("Wall")
    wall.use_nodes = True
    tree = wall.node_tree
    shader = tree.nodes["Principled BSDF"]
    shader.inputs["Roughness"].default_value = 0.62
    shader.inputs["Specular IOR Level"].default_value = 0.28
    place = tree.nodes.new("ShaderNodeTexCoord")
    cells = tree.nodes.new("ShaderNodeTexVoronoi")
    cells.inputs["Scale"].default_value = 5.2
    ramp = tree.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].color = (*linear(0x15103A), 1)
    ramp.color_ramp.elements[1].color = (*linear(0x32215F), 1)
    tree.links.new(place.outputs["Object"], cells.inputs["Vector"])
    split = tree.nodes.new("ShaderNodeSeparateColor")
    tree.links.new(cells.outputs["Color"], split.inputs[0])
    tree.links.new(split.outputs[0], ramp.inputs[0])
    tree.links.new(ramp.outputs[0], shader.inputs["Base Color"])
    rng = np.random.default_rng(11)
    nx, ny = 22, 20
    grid = [(X(-84 + 168 * i / nx) + (0.022 * (rng.random() - 0.5) if 0 < i < nx else 0), 0.07 * rng.random(), Z(33 + 154 * j / ny) + (0.022 * (rng.random() - 0.5) if 0 < j < ny else 0))
            for j in range(ny + 1) for i in range(nx + 1)]
    faces = []
    for j in range(ny):
        for i in range(nx):
            a, b, c, d = j * (nx + 1) + i, j * (nx + 1) + i + 1, (j + 1) * (nx + 1) + i + 1, (j + 1) * (nx + 1) + i
            faces += [(a, b, c), (a, c, d)] if (i + j) % 2 else [(a, b, d), (b, c, d)]
    mesh("Back", grid, faces, wall, smooth=False)

    def slab(x0, y0, x1, y1, front, back, mat, bevel):
        return box("Slab", ((x1 - x0) / 100, back - front, (y1 - y0) / 100), (X((x0 + x1) / 2), (front + back) / 2, Z((y0 + y1) / 2)), mat, bevel)

    def cut(target, x0, y0, x1, y1, bevel):
        tool = box("Cut", ((x1 - x0) / 100, 3, (y1 - y0) / 100), (X((x0 + x1) / 2), 0, Z((y0 + y1) / 2)), dark, bevel)
        tool.hide_render = True
        mod = target.modifiers.new("Cut", "BOOLEAN")
        mod.object = tool
        mod.solver = "EXACT"

    # The frame: brass with a dark line in it.
    outer = slab(-85.4, 31.6, 85.4, 188.4, -0.13, 0.10, brass, 0.05)
    cut(outer, -82.6, 34.4, 82.6, 185.6, 0.035)
    inner = slab(-83.2, 33.8, 83.2, 186.2, -0.09, 0.10, dark, 0.03)
    cut(inner, -81.4, 35.6, 81.4, 179.4, 0.02)

    # The funnel the balls come from.
    for side in (-1, 1):
        lip = slab(side * 11.0 - 6.5, 36.0, side * 11.0 + 6.5, 38.2, -0.12, 0.02, brass, 0.01)
        lip.rotation_euler = (0, side * 0.62, 0)
    # The five crystals: a pair in each upper corner, the Amethyst over the funnel's sides.
    grow = [(-74, 0, 15, 3.6, 0.5), (-65, 0, 11, 2.8, 0.25), (74, 3, 15, 3.6, -0.5), (65, 3, 11, 2.8, -0.25),
            (-54, 1, 8, 2.2, 0.15), (54, 4, 8, 2.2, -0.15), (-25, 2, 9, 2.4, 0.35), (25, 2, 9, 2.4, -0.35), (-31, 2, 6, 1.9, 0.1), (31, 2, 6, 1.9, -0.1)]
    for x, kind, tall, wide, tilt in grow:
        # Upside down: they hang from the frame.
        g = gem((X(x), 0.0, Z(34.4)), tall / 100, wide / 100, CRYSTALS[kind], np.pi + tilt, 0.25, 0.55)
        g.data.shade_flat()

    # The pegs, each on a small brass foot.
    pearl = material("Pearl", Base_Color=linear(0xE4E8FA), Metallic=0.55, Roughness=0.16, Coat_Weight=0.6)
    for row in range(8):
        for j in range(-8, 17):
            x = (j - row / 2) * 18.0
            if abs(x) > 4.3 * 18.0:
                continue
            y = 46.0 + row * 14.0
            cylinder(0.0225, 0.05, (X(x), -0.01, Z(y)), brass, (np.pi / 2, 0, 0), 0.006, 32)
            sphere(0.0175, (X(x), -0.065, Z(y)), pearl, 32, 16)

    # The slots: a lit cup in the colour of what lands there, brass fins between them.
    for slot in range(9):
        ring = abs(slot - 4)
        x = (slot - 4) * 18.0
        rgb = linear(RINGS[ring])
        cup = material("Cup", Base_Color=tuple(0.16 * c for c in rgb), Roughness=0.4, Emission_Color=rgb, Emission_Strength=0.035 if ring else 0.10)
        slab(x - 8.6, 157.5, x + 8.6, 178.6, 0.0, 0.05, cup, 0.0)
        lamp = material("Lamp", Base_Color=rgb, Emission_Color=rgb, Emission_Strength=2.2 if ring else 3.4)
        slab(x - 7.6, 176.7, x + 7.6, 178.3, -0.06, 0.02, lamp, 0.006)
    for edge in range(10):
        x = (edge - 4.5) * 18.0
        middle = edge in (4, 5)
        slab(x - 0.85, 151.0 if middle else 153.0, x + 0.85, 179.2, -0.11, 0.05, brass, 0.006)
        sphere(0.016 if middle else 0.0125, (X(x), -0.05, Z(150.6 if middle else 152.8)), brass, 32, 16)
    # The strip under the slots, for their names.
    slab(-81.0, 179.4, 81.0, 186.0, -0.085, 0.0, dark, 0.004)
    slab(-81.0, 178.7, 81.0, 179.6, -0.10, 0.0, brass, 0.002)
    clean("board")
    save("board", 0, solid(render()))


def cone(width):
    """The beam of a spotlight that shines down from the top middle; only light."""
    height = width * 2
    y, x = np.mgrid[0:height, 0:width]
    u = (y + 0.5) / height
    half = 0.05 + 0.40 * u
    d = np.abs((x + 0.5) / width - 0.5) / half
    body = np.clip(1 - d, 0, 1)
    beam = (body ** 0.8 * 0.55 + np.exp(-(d * 1.6) ** 2) * 0.45 * (d < 1.4)) * np.clip((1.35 - d) / 0.5, 0, 1)
    beam *= (1 - u) ** 0.9 * np.clip(u / 0.02, 0, 1)
    # Dust in the beam: faint streaks along the light.
    rng = np.random.default_rng(3)
    side = ((x + 0.5) / width - 0.5) / half
    rays = np.interp(side.ravel(), np.linspace(-1.4, 1.4, 60), np.convolve(rng.random(62), np.ones(3) / 3, "valid")).reshape(side.shape)
    beam *= 0.80 + 0.35 * rays
    clean("cone")
    value = np.clip(beam, 0, 1)[..., None].astype(np.float32)
    save("cone", 0, np.repeat(value, 4, axis=2))


def bake(quick, only=None):
    n = 10 if quick else 64
    jobs = {
        "confetti": lambda: confetti(4 if quick else 16, 32, n),
        "coin": lambda: coin(4 if quick else 12, 48 if quick else 64, n),
        "ball": lambda: ball(4 if quick else 24, 48 if quick else 64, n),
        "peg": lambda: peg(32, n),
        "bulb": lambda: bulb(32, n),
        "lever": lambda: lever(4 if quick else 12, 64 if quick else 96, n),
        "slots": lambda: slots(320 if quick else 812, 16 if quick else 96),
        "cone": lambda: cone(128),
        "board": lambda: board(430 if quick else 1032, 24 if quick else 160),
    }
    for name, job in jobs.items():
        if not only or name in only:
            with timed(name):
                job()
