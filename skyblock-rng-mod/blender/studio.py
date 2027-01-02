"""What every bake script needs: an empty scene, lights, materials, rendering to arrays, saving frames.

Blender is used as a Python module (pip install bpy pillow numpy), without its window.
Frames are kept as 16 bit PNG in out/<name>/; pack.py puts them on the picture sheets of the mod.
"""
import math
import os
import sys
import tempfile
import time

import bpy
import numpy as np
from mathutils import Vector

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
bpy.ops.preferences.addon_enable(module="cycles")


def fresh(width, height=None, samples=64, volume=False):
    """An empty scene, seen from the front by an orthographic camera 2 units high."""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.preferences.addon_enable(module="cycles")
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    scene.cycles.use_adaptive_sampling = True
    scene.cycles.max_bounces = 8
    if volume:
        scene.cycles.volume_bounces = 1
    scene.render.threads_mode = "FIXED"
    scene.render.threads = int(os.environ.get("BAKE_THREADS", "0")) or os.cpu_count()
    scene.render.film_transparent = True
    scene.render.resolution_x = width
    scene.render.resolution_y = height or width
    scene.render.use_persistent_data = True
    scene.view_settings.view_transform = "Raw" if "Raw" in _transforms() else "Standard"
    scene.world = bpy.data.worlds.new("World")
    background(0.0)
    camera = bpy.data.objects.new("Camera", bpy.data.cameras.new("Camera"))
    scene.collection.objects.link(camera)
    scene.camera = camera
    camera.data.type = "ORTHO"
    camera.data.ortho_scale = 2.0
    look(camera, (0, -10, 0), (0, 0, 0))
    return scene


def _transforms():
    return [i.identifier for i in bpy.types.ColorManagedViewSettings.bl_rna.properties["view_transform"].enum_items]


def background(strength, color=(1, 1, 1)):
    world = bpy.context.scene.world
    world.use_nodes = True
    node = world.node_tree.nodes.get("Background")
    node.inputs[0].default_value = (*color, 1)
    node.inputs[1].default_value = strength


def look(obj, position, target):
    obj.location = position
    obj.rotation_euler = (Vector(target) - Vector(position)).to_track_quat("-Z", "Y").to_euler()


def light(position, energy, size=2.0, color=(1, 1, 1), target=(0, 0, 0)):
    data = bpy.data.lights.new("Light", "AREA")
    data.energy = energy
    data.size = size
    data.color = color
    obj = bpy.data.objects.new("Light", data)
    bpy.context.scene.collection.objects.link(obj)
    look(obj, position, target)
    return obj


def material(name="M", **inputs):
    """A Principled material; inputs by their name with _ for spaces, e.g. Base_Color=(1, 0, 0)."""
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    node = mat.node_tree.nodes["Principled BSDF"]
    for key, value in inputs.items():
        socket = node.inputs[key.replace("_", " ")]
        socket.default_value = (*value, 1) if hasattr(value, "__len__") and len(value) == 3 and socket.type == "RGBA" else value
    return mat


def emission(color=(1, 1, 1), strength=1.0):
    mat = bpy.data.materials.new("Emission")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    node = tree.nodes.new("ShaderNodeEmission")
    node.inputs[0].default_value = (*color, 1)
    node.inputs[1].default_value = strength
    tree.links.new(node.outputs[0], tree.nodes.new("ShaderNodeOutputMaterial").inputs[0])
    return mat


def mesh(name, vertices, faces, mat=None, smooth=True):
    data = bpy.data.meshes.new(name)
    data.from_pydata(vertices, [], faces)
    data.update()
    if smooth:
        data.shade_smooth()
    obj = bpy.data.objects.new(name, data)
    bpy.context.scene.collection.objects.link(obj)
    if mat:
        data.materials.append(mat)
    return obj


def sphere(radius=1.0, location=(0, 0, 0), mat=None, segments=64, rings=32):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=radius, location=location, segments=segments, ring_count=rings)
    obj = bpy.context.object
    obj.data.shade_smooth()
    if mat:
        obj.data.materials.append(mat)
    return obj


_exr = os.path.join(tempfile.gettempdir(), "bake_%d.exr" % os.getpid())


def render():
    """Renders the scene: height x width x 4, linear light, colours multiplied with alpha, top row first."""
    scene = bpy.context.scene
    settings = scene.render.image_settings
    settings.file_format = "OPEN_EXR"
    settings.color_mode = "RGBA"
    settings.color_depth = "32"
    scene.render.filepath = _exr
    with quiet():
        bpy.ops.render.render(write_still=True)
    image = bpy.data.images.load(_exr, check_existing=False)
    image.colorspace_settings.name = "Non-Color"
    w, h = image.size
    pixels = np.empty(w * h * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    os.remove(_exr)
    return pixels.reshape(h, w, 4)[::-1].copy()


class quiet:
    """Keeps Blender's own lines off the terminal."""

    def __enter__(self):
        sys.stdout.flush()
        self.saved = os.dup(1)
        null = os.open(os.devnull, os.O_WRONLY)
        os.dup2(null, 1)
        os.close(null)

    def __exit__(self, *_):
        sys.stdout.flush()
        os.dup2(self.saved, 1)
        os.close(self.saved)


def srgb(x):
    x = np.clip(x, 0.0, 1.0)
    return np.where(x <= 0.0031308, x * 12.92, 1.055 * np.power(x, 1 / 2.4) - 0.055)


def solid(picture):
    """For things you can touch: the screen colour of the surface, multiplied with how much of the pixel it covers."""
    alpha = np.clip(picture[..., 3:4], 0, 1)
    straight = np.where(alpha > 1e-4, picture[..., :3] / np.maximum(alpha, 1e-4), 0)
    return np.concatenate([srgb(straight) * alpha, alpha], axis=2)


def glowing(picture):
    """For fire and light: the brightness counts, even where nothing is covered."""
    return np.concatenate([srgb(picture[..., :3]), np.clip(picture[..., 3:4], 0, 1)], axis=2)


def grey(picture, peak=None):
    """Only the brightness, stretched so its brightest part is 1: a picture the game tints."""
    out = picture.copy()
    value = out[..., :3] @ np.array([0.2126, 0.7152, 0.0722], dtype=out.dtype)
    if peak is None:
        peak = max(1e-6, float(np.percentile(value[out[..., 3] > 0.5], 99.5)) if (out[..., 3] > 0.5).any() else float(value.max()))
    out[..., :3] = np.clip(value / peak, 0, 1)[..., None]
    return out


def save(name, index, picture):
    """Keeps one frame, values 0..1, colours multiplied with alpha, as 16 bit PNG through Blender's own writer."""
    folder = os.path.join(OUT, name)
    os.makedirs(folder, exist_ok=True)
    np.save(os.path.join(folder, "%03d.npy" % index), np.clip(picture, 0, 1).astype(np.float16))


def clean(name):
    folder = os.path.join(OUT, name)
    if os.path.isdir(folder):
        for file in os.listdir(folder):
            if file.endswith(".npy"):
                os.remove(os.path.join(folder, file))


class timed:
    def __init__(self, name):
        self.name = name

    def __enter__(self):
        self.start = time.time()

    def __exit__(self, *_):
        print("%-18s %6.1f s" % (self.name, time.time() - self.start), flush=True)


def ease_out(x, power=3):
    return 1 - (1 - min(1.0, max(0.0, x))) ** power


def smooth(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


TAU = math.tau
