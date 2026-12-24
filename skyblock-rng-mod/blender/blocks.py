"""Sets built from blocks, for films that stand in the world of the game: small pixel textures drawn here (none of the
game's own), blocks with real edges and relief, a camera that sees exactly what the film's Camera3D sees, and haze
that is worked out afterwards from how far everything is away.

Places are given as in the film: x to the right, y up, z towards the camera. Blender's own axes are x, -z, y.
"""
import numpy as np
from PIL import Image

from studio import *

RNG = np.random.default_rng


# ----- Pixel textures: 16 x 16 x 3 (or 4), screen colours from 0 to 1, top row first -----

def rgb(h):
    return np.array([(h >> 16) & 255, (h >> 8) & 255, h & 255], np.float32) / 255


def noise(rng, size=16, cells=(4, 8, 16), weights=(0.5, 0.3, 0.2)):
    """Blotches in pixel steps that repeat at the edges, from -1 to 1."""
    out = np.zeros((size, size), np.float32)
    for c, w in zip(cells, weights):
        grid = rng.uniform(-1, 1, (c, c))
        out += w * np.kron(grid, np.ones((size // c, size // c)))
    return out


def tinted(value, dark, mid, bright):
    """-1 to 1 onto three colours, in eight steps like a drawn palette."""
    v = np.round(np.clip(value, -1, 1) * 4) / 4
    lo, hi = np.clip(-v, 0, 1)[..., None], np.clip(v, 0, 1)[..., None]
    return rgb(mid) * (1 - lo - hi) + rgb(dark) * lo + rgb(bright) * hi


def planks(seed, dark, mid, bright, seams=True):
    rng = RNG(seed)
    v = np.zeros((16, 16), np.float32)
    for row in range(4):
        y = row * 4
        v[y:y + 4] += rng.uniform(-0.35, 0.35)
        for line in range(4):
            streak = np.repeat(rng.uniform(-0.45, 0.45, 8), 2)
            v[y + line] += np.roll(streak, int(rng.integers(0, 16)))
        v[y] += 0.3
        v[y + 3] = -1.0
        if seams:
            seam = int(rng.integers(0, 16))
            v[y:y + 3, seam] = -0.9
            v[y + 1, (seam + 1) % 16] = -0.6
    return tinted(v, dark, mid, bright)


def log(seed, dark, mid, bright):
    rng = RNG(seed)
    v = np.repeat(rng.uniform(-0.7, 0.5, 16)[None], 16, 0).astype(np.float32)
    for _ in range(9):
        x, y, n = rng.integers(0, 16), rng.integers(0, 16), rng.integers(3, 9)
        v[(y + np.arange(n)) % 16, x] = rng.choice([-1.0, 0.7])
    return tinted(v + noise(rng) * 0.25, dark, mid, bright)


def grain(seed, dark, mid, bright):
    """One worn board: long streaks from top to bottom, here and there a knot or a crack."""
    rng = RNG(seed)
    v = np.repeat(rng.uniform(-0.45, 0.45, 16)[None], 16, 0).astype(np.float32)
    for _ in range(14):
        x, y, n = rng.integers(0, 16), rng.integers(0, 16), rng.integers(4, 12)
        v[(y + np.arange(n)) % 16, x] += rng.choice([-0.7, -0.4, 0.45])
    x, y = rng.integers(2, 14, 2)
    v[y:y + 2, x:x + 2] = -1.0
    return tinted(v + noise(rng) * 0.2, dark, mid, bright)


def rings(seed, dark, mid, bright):
    y, x = np.mgrid[0:16, 0:16]
    r = np.maximum(np.abs(x - 7.5), np.abs(y - 7.5))
    v = np.where(np.floor(r) % 2 == 0, 0.35, -0.3) + noise(RNG(seed)) * 0.4
    v[r > 7] = -0.9
    return tinted(v, dark, mid, bright)


def bricks(seed, dark, mid, bright, moss=0.0, cracks=0):
    rng = RNG(seed)
    v = noise(rng) * 0.45
    for row in range(2):
        y = row * 8
        for x0 in ((0, 8) if row == 0 else (4, 12)):
            tone = rng.uniform(-0.25, 0.25)
            cols = (x0 + np.arange(8)) % 16
            v[y:y + 8, cols] += tone
            v[y, cols] += 0.55
            v[y:y + 8, cols[0]] += 0.3
            v[y + 7, cols] = -1.0
            v[y:y + 8, cols[7]] = -1.0
    for _ in range(cracks):
        x, y = int(rng.integers(2, 14)), int(rng.integers(0, 5))
        for _ in range(int(rng.integers(4, 9))):
            v[y % 16, x % 16] = -1.0
            x += int(rng.integers(-1, 2))
            y += 1
    out = tinted(v, dark, mid, bright)
    if moss:
        grown = noise(rng, cells=(4, 8, 16), weights=(0.5, 0.35, 0.3)) + np.linspace(-0.35, 0.35, 16)[:, None]
        green = tinted(noise(rng), 0x26331A, 0x3E5426, 0x5C7434)
        out = np.where((grown > 1 - 2 * moss)[..., None], green, out)
    return out


def cobble(seed, dark, mid, bright, moss=0.0):
    rng = RNG(seed)
    points = rng.uniform(0, 16, (13, 2))
    y, x = np.mgrid[0:16, 0:16] + 0.5
    d = np.stack([np.hypot((x - px + 8) % 16 - 8, (y - py + 8) % 16 - 8) for px, py in points])
    order = np.sort(d, 0)
    near = d.argmin(0)
    v = rng.uniform(-0.4, 0.5, 13)[near] + noise(rng) * 0.25
    v[order[1] - order[0] < 1.1] = -1.0
    out = tinted(v, dark, mid, bright)
    if moss:
        out = np.where((noise(rng) > 1 - 2 * moss)[..., None], tinted(noise(rng), 0x26331A, 0x3E5426, 0x5C7434), out)
    return out


def speckled(seed, dark, mid, bright, strength=1.0):
    rng = RNG(seed)
    return tinted((noise(rng, weights=(0.25, 0.35, 0.6)) * strength), dark, mid, bright)


def slates(seed, dark, mid, bright):
    rng = RNG(seed)
    v = noise(rng) * 0.4
    for row in range(4):
        y = row * 4
        v[y] += 0.45
        v[y + 3] = -1.0
        for x in range(0, 16, 4):
            v[y:y + 4, (x + 2 * (row % 2)) % 16] -= 0.7
            v[y:y + 4, (x + 2 * (row % 2) + np.arange(4)) % 16] += rng.uniform(-0.25, 0.25)
    return tinted(v, dark, mid, bright)


def glass(seed, dark, mid, bright):
    """A window: panes of old glass in lead."""
    rng = RNG(seed)
    out = tinted(noise(rng, weights=(0.6, 0.4, 0.1)), dark, mid, bright)
    y, x = np.mgrid[0:16, 0:16]
    lead = ((x + y) % 8 == 0) | ((x - y) % 8 == 0)
    out[lead] = rgb(0x100C08)
    out[:, [0, 15]] = rgb(0x100C08)
    return out


def tuft(seed, tones, height=13, blades=11):
    """Dry grass on a clear ground: red, green, blue, covered."""
    rng = RNG(seed)
    out = np.zeros((16, 16, 4), np.float32)
    for _ in range(blades):
        x = float(rng.uniform(2, 14))
        lean = rng.uniform(-0.28, 0.28)
        tone = rgb(int(rng.choice(tones)))
        n = int(rng.integers(height // 2, height + 1))
        for i in range(n):
            px = int(round(x + lean * i))
            if 0 <= px < 16:
                out[15 - i, px, :3] = tone * (0.55 + 0.6 * i / n)
                out[15 - i, px, 3] = 1
    return out


def steel(seed, dark, mid, bright):
    rng = RNG(seed)
    v = np.repeat(rng.uniform(-0.3, 0.3, 16)[:, None], 16, 1) + noise(rng) * 0.3
    return tinted(v, dark, mid, bright)


# ----- Materials -----

_materials = {}


def reset():
    _materials.clear()


def skin(name, pixels, rough=0.85, relief=0.6, glow=0.0, metal=0.0, spec=0.3, edge=0.025):
    """A material from a pixel texture: its bright pixels stand out, its edges are worn round and catch the light."""
    if name in _materials:
        return _materials[name]
    h, w = pixels.shape[:2]
    image = bpy.data.images.new(name, w, h, alpha=True, float_buffer=False)
    full = np.ones((h, w, 4), np.float32)
    full[..., :pixels.shape[2]] = pixels
    image.pixels.foreach_set(full[::-1].reshape(-1))
    image.pack()
    mat = material(name, Roughness=rough, Metallic=metal, Specular_IOR_Level=spec)
    tree = mat.node_tree
    new, link = tree.nodes.new, tree.links.new
    shader = tree.nodes["Principled BSDF"]
    picture = new("ShaderNodeTexImage")
    picture.image = image
    picture.interpolation = "Closest"
    # Every block a little different, or a wall looks like wallpaper.
    vary = new("ShaderNodeHueSaturation")
    shade = new("ShaderNodeAttribute")
    shade.attribute_name = "shade"
    link(shade.outputs["Fac"], vary.inputs["Value"])
    link(picture.outputs[0], vary.inputs["Color"])
    link(vary.outputs[0], shader.inputs["Base Color"])
    if relief:
        grey_ = new("ShaderNodeRGBToBW")
        link(picture.outputs[0], grey_.inputs[0])
        bump = new("ShaderNodeBump")
        bump.inputs["Strength"].default_value = relief
        bump.inputs["Distance"].default_value = 0.05
        link(grey_.outputs[0], bump.inputs["Height"])
        if edge:
            bevel = new("ShaderNodeBevel")
            bevel.samples = 4
            bevel.inputs["Radius"].default_value = edge
            link(bevel.outputs[0], bump.inputs["Normal"])
        link(bump.outputs[0], shader.inputs["Normal"])
    if glow:
        link(picture.outputs[0], shader.inputs["Emission Color"])
        shader.inputs["Emission Strength"].default_value = glow
    if pixels.shape[2] == 4:
        link(picture.outputs[1], shader.inputs["Alpha"])
    _materials[name] = mat
    return mat


# ----- Geometry -----

# The six faces of a box: how its corners are picked, and which way "right" and "down" run on its texture.
FACES = {
    "+z": ((0, 0, 1), lambda a, b: [(a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], b[1], b[2]), (a[0], b[1], b[2])], 0, 1),
    "-z": ((0, 0, -1), lambda a, b: [(b[0], a[1], a[2]), (a[0], a[1], a[2]), (a[0], b[1], a[2]), (b[0], b[1], a[2])], 0, 1),
    "+x": ((1, 0, 0), lambda a, b: [(b[0], a[1], b[2]), (b[0], a[1], a[2]), (b[0], b[1], a[2]), (b[0], b[1], b[2])], 2, 1),
    "-x": ((-1, 0, 0), lambda a, b: [(a[0], a[1], a[2]), (a[0], a[1], b[2]), (a[0], b[1], b[2]), (a[0], b[1], a[2])], 2, 1),
    "+y": ((0, 1, 0), lambda a, b: [(a[0], b[1], b[2]), (b[0], b[1], b[2]), (b[0], b[1], a[2]), (a[0], b[1], a[2])], 0, 2),
    "-y": ((0, -1, 0), lambda a, b: [(a[0], a[1], a[2]), (b[0], a[1], a[2]), (b[0], a[1], b[2]), (a[0], a[1], b[2])], 0, 2),
}


class Builder:
    """Collects boxes and single blocks and makes one object of them."""

    def __init__(self, seed=1, fine=1.0):
        """Fine: how many blocks of texture lie on a block; at 0.5 its pixels are twice as big."""
        self.rng = RNG(seed)
        self.fine = fine
        self.vertices, self.faces, self.uvs, self.shades, self.mats = [], [], [], [], []
        self.cells = {}

    def quad(self, corners, uv, mat, shade=1.0):
        n = len(self.vertices)
        self.vertices += [(x, -z, y) for x, y, z in corners]
        self.faces.append((n, n + 1, n + 2, n + 3))
        self.uvs += uv
        self.shades += [shade] * 4
        self.mats.append(mat)

    def box(self, a, b, mat, top=None, turn=None, shade=None, faces=FACES, shift=None):
        """A box from corner a to corner b; a block is 16 pixels of its texture. Turn: a function for its corners."""
        shade = self.rng.uniform(0.86, 1.12) if shade is None else shade
        su, sv = self.rng.integers(0, 16, 2) / 16 if shift is None else shift
        for name in faces:
            _, corners, u, v = FACES[name]
            points = corners(a, b)
            lu, lv = (b[u] - a[u]) * self.fine, (b[v] - a[v]) * self.fine
            uv = [(su, sv), (su + lu, sv), (su + lu, sv + lv), (su, sv + lv)]
            if turn:
                points = [turn(p) for p in points]
            self.quad(points, uv, top if top and name in ("+y", "-y") else mat, shade)

    def cell(self, x, y, z, mat, top=None):
        self.cells[(x, y, z)] = (mat, top)

    def object(self, name="Set", index=0):
        for (x, y, z), (mat, top) in self.cells.items():
            seen = [f for f, (n, *_) in FACES.items() if (x + n[0], y + n[1], z + n[2]) not in self.cells]
            if seen:
                self.box((x, y, z), (x + 1, y + 1, z + 1), mat, top, faces=seen, shift=(0, 0))
        data = bpy.data.meshes.new(name)
        data.from_pydata(self.vertices, [], self.faces)
        layer = data.uv_layers.new(name="UV")
        layer.data.foreach_set("uv", np.array(self.uvs, np.float32).reshape(-1))
        tones = data.attributes.new("shade", "FLOAT", "POINT")
        tones.data.foreach_set("value", np.array(self.shades, np.float32))
        kinds = list(dict.fromkeys(self.mats))
        for mat in kinds:
            data.materials.append(mat)
        place = {mat: i for i, mat in enumerate(kinds)}
        data.polygons.foreach_set("material_index", np.array([place[m] for m in self.mats], np.int32))
        data.update()
        obj = bpy.data.objects.new(name, data)
        obj.pass_index = index
        bpy.context.scene.collection.objects.link(obj)
        return obj


def turned(center, degrees, axis="y"):
    """Turns corners around a point, for things that no longer stand straight."""
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    i, j = {"y": (2, 0), "z": (0, 1), "x": (1, 2)}[axis]

    def go(p):
        q = [p[k] - center[k] for k in range(3)]
        q[i], q[j] = q[i] * c - q[j] * s, q[i] * s + q[j] * c
        return tuple(q[k] + center[k] for k in range(3))
    return go


def blend(p):
    """A place of the film on Blender's axes."""
    return Vector((p[0], -p[2], p[1]))


def lamp(position, energy, color, size=0.12):
    data = bpy.data.lights.new("Lamp", "POINT")
    data.energy = energy
    data.color = color
    data.shadow_soft_size = size
    obj = bpy.data.objects.new("Lamp", data)
    obj.location = blend(position)
    bpy.context.scene.collection.objects.link(obj)
    return obj


# ----- The film's camera -----

# The stage of the film is 320 x 180; the plates reach a little further, so the picture can move and shake.
STAGE = (320.0, 180.0)
REACH = 1.125


class Shot:
    """The numbers of a Camera3D: what it looks at, yaw and pitch in degrees, zoom, where the target lands, distance."""

    def __init__(self, target, yaw, pitch, zoom, center=(160.0, 96.0), distance=14.0, sharp=None, stop=0.0):
        self.target, self.yaw, self.pitch, self.zoom, self.center, self.distance = target, yaw, pitch, zoom, center, distance
        self.sharp, self.stop = sharp, stop
        y, p = math.radians(yaw), math.radians(pitch)
        self.back = np.array([math.sin(y) * math.cos(p), math.sin(p), math.cos(y) * math.cos(p)])
        self.right = np.array([math.cos(y), 0.0, -math.sin(y)])
        self.up = np.cross(self.back, self.right)
        self.eye = np.array(target) + distance * self.back

    def install(self, width):
        scene = bpy.context.scene
        scene.render.resolution_x = width
        scene.render.resolution_y = round(width * STAGE[1] / STAGE[0])
        camera = scene.camera
        camera.data.type = "PERSP"
        camera.data.sensor_width = 36.0
        camera.data.lens = 36.0 * self.zoom * self.distance / (STAGE[0] * REACH)
        camera.data.shift_x = (STAGE[0] / 2 - self.center[0]) / (STAGE[0] * REACH)
        camera.data.shift_y = (self.center[1] - STAGE[1] / 2) / (STAGE[0] * REACH)
        camera.data.clip_end = 400.0
        matrix = np.eye(4)
        for i, axis in enumerate((self.right, self.up, self.back)):
            matrix[:3, i] = blend(axis)
        matrix[:3, 3] = blend(self.eye)
        from mathutils import Matrix
        camera.matrix_world = Matrix(matrix.tolist())
        if self.stop:
            camera.data.dof.use_dof = True
            camera.data.dof.focus_distance = float(np.dot(self.eye - np.array(self.sharp or self.target), self.back))
            camera.data.dof.aperture_fstop = self.stop
            # A block is a metre and the lens is wide: open it like a big film camera's.
            camera.data.dof.aperture_blades = 7

    def softness(self):
        """How big a point infinitely far away gets on the stage because the lens is not sharp there."""
        if not self.stop:
            return 0.0
        opening = self.zoom * self.distance / (STAGE[0] * REACH / 36.0) / self.stop / 1000.0
        return opening / float(np.dot(self.eye - np.array(self.sharp or self.target), self.back)) * self.zoom * self.distance

    def rays(self, h, w):
        """The direction every pixel of a plate looks in, in the film's axes."""
        u = ((np.arange(w) + 0.5) / w - 0.5) * STAGE[0] * REACH + STAGE[0] / 2 - self.center[0]
        v = ((np.arange(h) + 0.5) / h - 0.5) * STAGE[1] * REACH + STAGE[1] / 2 - self.center[1]
        lens = self.zoom * self.distance
        d = -self.back[None, None] + self.right[None, None] * (u[None, :, None] / lens) - self.up[None, None] * (v[:, None, None] / lens)
        return d / np.linalg.norm(d, axis=2, keepdims=True)

    def project(self, p):
        """Where a place lands on the stage, as Camera3D.project says."""
        q = np.array(p) - np.array(self.target)
        depth = q @ self.back
        s = self.distance / (self.distance - depth)
        return self.center[0] + q @ self.right * self.zoom * s, self.center[1] - q @ self.up * self.zoom * s

    def record(self):
        return {"target": [round(float(v), 4) for v in self.target], "yaw": self.yaw, "pitch": self.pitch, "zoom": self.zoom,
                "center": list(self.center), "distance": self.distance}


def measure(index=1, samples=24):
    """How far every pixel is away, and how much of it belongs to objects with this index: a second, quick look."""
    scene = bpy.context.scene
    mat = bpy.data.materials.new("Measure")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    new, link = tree.nodes.new, tree.links.new
    away = new("ShaderNodeCameraData")
    info = new("ShaderNodeObjectInfo")
    same = new("ShaderNodeMath")
    same.operation = "COMPARE"
    same.inputs[1].default_value = index
    same.inputs[2].default_value = 0.1
    link(info.outputs["Object Index"], same.inputs[0])
    both = new("ShaderNodeCombineColor")
    link(away.outputs["View Distance"], both.inputs[0])
    link(same.outputs[0], both.inputs[1])
    glow = new("ShaderNodeEmission")
    link(both.outputs[0], glow.inputs[0])
    link(glow.outputs[0], new("ShaderNodeOutputMaterial").inputs[0])
    layer = bpy.context.view_layer
    keep = scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.use_adaptive_sampling, scene.cycles.max_bounces
    layer.material_override = mat
    scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.use_adaptive_sampling, scene.cycles.max_bounces = samples, False, False, 0
    picture = render()
    layer.material_override = None
    scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.use_adaptive_sampling, scene.cycles.max_bounces = keep
    cover = np.clip(picture[..., 3], 0, 1)
    return np.where(cover > 0.02, picture[..., 0] / np.maximum(cover, 0.02), 1e4), np.clip(picture[..., 1], 0, 1), cover


# ----- Air -----

def haze(eye, rays, away, thickness, height):
    """How much air lies between the camera and what a pixel shows, when it is thickest on the ground."""
    y0 = eye[1]
    y1 = y0 + rays[..., 1] * away
    level = np.abs(y1 - y0) < 1e-2
    dy = np.where(level, 1.0, y1 - y0)
    # Never thicker than on the ground itself; a look along the ground stays in one layer all the way.
    layer = height * (np.exp(-np.maximum(y0, 0) / height) - np.exp(-np.maximum(y1, 0) / height)) / dy
    layer = np.where(level, np.exp(-np.maximum(y0, 0) / height), layer)
    return 1 - np.exp(-thickness * away * np.abs(layer))


def halo(eye, rays, away, position, reach=0.25):
    """Light of a lamp scattered in the air on the way to the camera, and none of it where something stands before it."""
    q = np.array(position) - eye
    t = rays @ q
    h = np.sqrt(np.maximum((q @ q) - t * t, 0) + reach * reach)
    # The air swallows it on the way as well, so a lamp lights its surroundings and not the whole valley.
    return (np.arctan((away - t) / h) + np.arctan(t / h)) / h * np.exp(-h / (1.5 + 7 * reach))


def fbm(points, seed, octaves=5):
    """Soft clouds of noise anywhere in space, about 0 to 1."""
    rng = RNG(seed)
    out = np.zeros(points.shape[:-1], np.float32)
    total = 0.0
    for k in range(octaves):
        amp = 0.55 ** k
        waves = rng.normal(size=(7, 3)) * 1.7 * 2.03 ** k
        phase = rng.uniform(0, TAU, 7)
        out += amp * np.sin(points @ waves.T + phase + 1.7 * np.sin(points @ waves[::-1].T * 0.6 + phase[::-1])).mean(axis=-1)
        total += amp
    return np.clip(0.5 + 1.35 * out / total, 0, 1)


# ----- Plates: the set as one camera of the film sees it -----

def develop(x):
    """Film stock: a soft shoulder, so lamps do not burn out flat."""
    x = np.maximum(x, 0) * 1.0
    y = np.clip((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0, 1)
    return y


PLATES = os.path.join(OUT, "plates")


def shoot(film, name, shot, width, samples):
    """Renders the set for one camera and keeps the light, the distances and the cut-out as they are."""
    shot.install(width)
    bpy.context.scene.cycles.samples = samples
    picture = render()
    away, mask, _ = measure()
    os.makedirs(PLATES, exist_ok=True)
    np.savez(os.path.join(PLATES, "%s_%s.npz" % (film, name)), picture=picture.astype(np.float16), away=np.minimum(away, 6e4).astype(np.float16),
             mask=mask.astype(np.float16))


def kept(film, name):
    """What shoot() kept: light, distances, cut-out."""
    with np.load(os.path.join(PLATES, "%s_%s.npz" % (film, name))) as file:
        return tuple(file[k].astype(np.float32) for k in ("picture", "away", "mask"))


def keep(film, name, picture, mask=None):
    """The developed plate, for pack.py: screen colours from 0 to 1."""
    # A little grain, so soft skies do not fall into steps.
    grain = RNG(1).triangular(-1, 0, 1, picture.shape[:2] + (1,))
    path = os.path.join(PLATES, "%s_%s" % (film, name))
    Image.fromarray(np.clip(np.clip(picture, 0, 1) * 255 + 0.5 + grain * 0.7, 0, 255).astype(np.uint8)).save(path + ".png")
    if mask is not None:
        Image.fromarray((np.clip(mask, 0, 1) * 255 + 0.5).astype(np.uint8)).save(path + "_mask.png")


def soften(x, radius):
    """A small blur in both directions."""
    n = int(math.ceil(radius * 2.5))
    tap = np.exp(-0.5 * (np.arange(-n, n + 1) / max(radius, 0.3)) ** 2)
    tap /= tap.sum()
    for axis in (0, 1):
        edge = np.pad(x, [(n, n) if a == axis else (0, 0) for a in (0, 1)], mode="edge")
        x = sum(t * np.take(edge, np.arange(i, i + x.shape[axis]), axis=axis) for i, t in enumerate(tap))
    return x


def lift(x, floor, tint=(1.0, 1.0, 1.0), most=9.0):
    """A fill light for the dark corners: what is darker than the floor comes up towards it, with all its texture and in
    the colour of the tint, and what is bright stays. A side without any light at all would look like a hole in the
    picture."""
    level = np.maximum(soften(x.max(axis=2), x.shape[1] / 2000), 1e-5)
    gain = np.minimum(np.sqrt(1 + (floor / level) ** 2), most)
    dark = np.clip(1.15 - level / (2.5 * floor), 0, 1)[..., None]
    up = x * gain[..., None]
    up = up * (1 - 0.8 * dark) + up.mean(axis=2, keepdims=True) * np.array(tint) * 0.8 * dark
    return up + np.array(tint) * (0.5 * floor * np.clip(1 - level / floor, 0, 1))[..., None]


def calm(x, amount=0.9):
    """Takes the green cast out: green never stands far above the two other colours."""
    r, g, b = x[..., 0], x[..., 1], x[..., 2]
    most = np.maximum(r, b)
    allowed = 0.72 * most + 0.28 * (r + b) / 2
    out = x.copy()
    out[..., 1] = g - amount * np.maximum(0, g - allowed)
    return out


def defocus(x, diameter):
    """Every point becomes a disc, as behind the plane a lens is sharp at."""
    if diameter < 1.5:
        return x
    n = int(math.ceil(diameter / 2)) + 1
    y, z = np.mgrid[-n:n + 1, -n:n + 1]
    disc = np.clip(diameter / 2 - np.hypot(y, z) + 0.5, 0, 1)
    padded = np.pad(x, [(n, n), (n, n), (0, 0)], mode="edge")
    size = padded.shape[:2]
    lens = np.fft.rfft2(disc / disc.sum(), size)
    out = np.stack([np.fft.irfft2(np.fft.rfft2(padded[..., i]) * lens, size) for i in range(3)], axis=2)
    return out[2 * n:, 2 * n:].astype(np.float32)
