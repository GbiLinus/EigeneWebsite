"""Films the Tarantula film without the game: with the numbers and boxes Reel wrote down and the shaders of the mod itself.

render.py (file) (folder) (width) (height) [skin.png]     one picture per moment: folder/00000.png and so on

What happens here step by step is what TarantulaStudio does in the mod."""
import os
import re
import struct
import sys

import moderngl
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "../../src/main/resources/assets/rngdropfx")
ROW, NUMBERS = 18, 112
COPY = 8192    # from here on a box is one of several copies, see BoxSmear
PARTS = (("Middle", 3), ("AxisX", 3), ("AxisY", 3), ("AxisZ", 3), ("Tint", 4), ("Own", 2))


def source(name, define=None, folder="core"):
    """A shader of the mod with everything it imports."""
    text = open(os.path.join(ASSETS, "shaders", folder, name)).read()
    text = re.sub(r"#moj_import <rngdropfx:(.*?)>", lambda m: source(m[1], folder="include"), text)
    return re.sub(r"(#version.*\n)", r"\1#define %s\n" % define, text, count=1) if define else text


class Studio:
    def __init__(self, w, h, skin=None, lamp=2048, heart=1024):
        self.w, self.h = w, h
        g = self.g = moderngl.create_standalone_context(backend="egl")
        faces = []
        for k in range(3):
            for s in (-1, 1):
                a, b = [(1, 2), (2, 0), (0, 1)][k]
                for u, v in ((-1, -1), (1, -1), (1, 1), (-1, -1), (1, 1), (-1, 1)):
                    p = [0, 0, 0]; p[k], p[a], p[b] = s, u * s, v
                    n = [0, 0, 0]; n[k] = s
                    faces.append(p + n)
        self.cube = g.buffer(np.array(faces, "f4").tobytes())
        self.numbers = g.buffer(reserve=NUMBERS * 4, dynamic=True)
        self.actors = g.buffer(reserve=ROW * 4 * 12000, dynamic=True)
        self.set = None
        self.programs = {}
        self.textures = {}
        self.targets = {}
        half = (w // 2, h // 2)
        for name, size, kind, deep in (("lamp", (lamp, lamp), "r32", True), ("heart", (heart * 2, heart), "r32", True), ("shape", half, "rgba", True), ("dark", half, "rgba", False),
                                       ("calm", half, "rgba", False), ("one", (w, h), "rgba", True), ("sum", (w, h), "rgba", False), ("air", half, "rgba", False),
                                       ("airy", half, "rgba", False), ("lens", half, "rgba", False), ("film", (w, h), "byte", False)):
            self.target(name, size, kind, deep)
        size, self.steps = (w, h), 0
        while min(size) > 12 and self.steps < 6:
            size = (max(1, size[0] // 2), max(1, size[1] // 2))
            self.target("down%d" % self.steps, size, "rgba", False)
            self.steps += 1
        self.stuff = self.picture(os.path.join(ASSETS, "textures/film/tarantula.png"))
        self.skin = self.picture(skin) if skin else self.gray()
        self.stuff.filter = self.skin.filter = (moderngl.NEAREST, moderngl.NEAREST)

    def picture(self, path):
        im = Image.open(path).convert("RGBA")
        return self.g.texture(im.size, 4, im.tobytes())

    def gray(self):
        r = np.random.default_rng(3).integers(90, 170, (64, 64, 1)).repeat(4, 2).astype("u1"); r[..., 3] = 255
        return self.g.texture((64, 64), 4, r.tobytes())

    def target(self, name, size, kind, deep):
        t = self.g.texture(size, 1 if kind == "r32" else 4, dtype="f4" if kind == "r32" else "f1" if kind == "byte" else "f2")
        t.repeat_x = t.repeat_y = False
        if kind == "r32":
            t.filter = (moderngl.NEAREST, moderngl.NEAREST)
        self.textures[name] = t
        self.targets[name] = self.g.framebuffer([t], self.g.depth_renderbuffer(size) if deep else None)

    def program(self, vertex, fragment, define=None):
        key = (vertex, fragment, define)
        if key not in self.programs:
            p = self.g.program(vertex_shader=source(vertex, define), fragment_shader=source(fragment, define))
            for name in p:
                if isinstance(p[name], moderngl.UniformBlock):
                    p[name].binding = 0
                elif name.startswith("Sampler"):
                    p[name].value = int(name[7:])
            self.programs[key] = p
        return self.programs[key]

    def boxes(self, p, buffer, count, name):
        key = (p, name)
        if key not in self.programs:
            cube = "3f 3f" if "Side" in p else "3f 3x4"
            row = " ".join("%df" % n if part in p else "%dx4" % n for part, n in PARTS) + "/i"
            self.programs[key] = self.g.vertex_array(p, [(self.cube, cube, *(n for n in ("Corner", "Side") if n in p)), (buffer, row, *(n for n, _ in PARTS if n in p))])
        if count:
            self.programs[key].render(moderngl.TRIANGLES, 36, instances=count)

    def pour(self, numbers):
        self.numbers.orphan(); self.numbers.write(np.asarray(numbers, "f4").tobytes()); self.numbers.bind_to_uniform_block(0)

    def scene(self, to, vertex, fragment, numbers, many, clear=None, define=None):
        g, target = self.g, self.targets[to]
        target.use()
        if clear is not None:
            target.clear(*clear, depth=1.0)
        g.enable(moderngl.DEPTH_TEST | moderngl.CULL_FACE); g.disable(moderngl.BLEND)
        self.pour(numbers)
        p = self.program(vertex, fragment, define)
        if not define:
            self.boxes(p, self.set, self.set_count, "set")
        self.boxes(p, self.actors, many, "actors")
        g.disable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)

    def full(self, to, fragment, numbers, *textures, add=False, over=False):
        g, target = self.g, self.targets[to]
        target.use()
        for i, t in enumerate(textures):
            (self.textures[t] if isinstance(t, str) else t).use(i)
        self.pour(numbers)
        p = self.program("film.vsh", fragment)
        if p not in self.programs:
            self.programs[p] = g.vertex_array(p, [])
        if add or over:
            g.enable(moderngl.BLEND); g.blend_func = (moderngl.ONE, moderngl.ONE) if add else (moderngl.ONE, moderngl.ONE_MINUS_SRC_ALPHA)
        else:
            g.disable(moderngl.BLEND)
        self.programs[p].render(moderngl.TRIANGLES, 3)
        g.disable(moderngl.BLEND)

    def moment(self, m):
        """Draws one moment and gives back its picture."""
        T = self.textures
        first = m["takes"][0]
        self.load(first[1])
        # Threads, grit and dust are too small for a shadow, and for the picture of the shapes, which is half as big.
        n = first[2]
        self.scene("lamp", "tarantula_lamp.vsh", "tarantula_far.fsh", m["lamp"], n, (1000.0, 0.0, 0.0, 0.0))
        self.scene("heart", "tarantula_heart.vsh", "tarantula_far.fsh", m["before"], n, (1000.0, 0.0, 0.0, 0.0))
        self.scene("heart", "tarantula_heart.vsh", "tarantula_far.fsh", m["behind"], n)
        self.scene("shape", "tarantula_box.vsh", "tarantula_shape.fsh", m["cave"], n, (0.0, 0.0, 0.0, 60.0))
        self.full("dark", "tarantula_dark.fsh", m["air"], "shape")
        w, h = T["shape"].size
        self.full("calm", "tarantula_calm.fsh", [1 / w, 1 / h, 12.0, 0.0], "dark", "shape")
        self.targets["sum"].clear(0.0, 0.0, 0.0, 0.0)
        for numbers, rows, _, hidden in m["takes"]:
            for k, t in enumerate((self.stuff, T["lamp"], T["heart"], T["calm"], self.skin)):
                t.use(k)
            # The first few may only be there for the lamps, and the last ones are the copies of what rushes past.
            still = rows[rows[:, 16] < COPY][hidden:]
            self.load(still)
            self.scene("one", "tarantula_box.vsh", "tarantula_box.fsh", numbers, len(still), (*numbers[88:91], 1.0))
            copies = rows[rows[:, 16] >= COPY]
            if len(copies):
                self.load(copies)
                self.scene("one", "tarantula_box.vsh", "tarantula_box.fsh", numbers, len(copies), define="RUSHING")
            self.full("sum", "film_mean.fsh", [1 / len(m["takes"]), 0, 0, 0], "one", add=True)
        if any((rows[:, 16] >= COPY).any() for _, rows, _, _ in m["takes"]):
            T["sum"].filter = T["one"].filter = (moderngl.NEAREST, moderngl.NEAREST)
            self.full("one", "tarantula_smooth.fsh", [1 / self.w, 1 / self.h, 0.999, 0], "sum")
            self.full("sum", "tarantula_smooth.fsh", [3 / self.w, 3 / self.h, 0.9, 1], "one")
            T["sum"].filter = T["one"].filter = (moderngl.LINEAR, moderngl.LINEAR)
        self.full("air", "tarantula_air.fsh", m["air"], "shape", "lamp", "heart")
        self.full("airy", "tarantula_calm.fsh", [1 / w, 1 / h, 3.0, 0.0], "air", "shape")
        self.full("sum", "film_mean.fsh", [1, 0, 0, 0], "airy", add=True)
        if m["focus"][1] > 0 and m["focus"][2] > 0:
            self.full("air", "tarantula_calm.fsh", [1 / self.w, 1 / self.h, 3.0, 0.0], "sum", "shape")
            self.full("lens", "tarantula_lens.fsh", [m["focus"][1], m["focus"][2], self.w / self.h, m["focus"][3]], "air", "shape")
            self.full("airy", "tarantula_calm.fsh", [1 / w, 1 / h, 3.0, 0.0], "lens", "shape")
            self.full("sum", "film_copy.fsh", [0, 0, 0, 0], "airy", over=True)
        last = "sum"
        for i in range(self.steps):
            w, h = T[last].size
            self.full("down%d" % i, "tarantula_down.fsh", [1 / w, 1 / h, 0.9 if i == 0 else 0.0, 0.0], last)
            last = "down%d" % i
        for i in range(self.steps - 1, 0, -1):
            w, h = T["down%d" % i].size
            self.full("down%d" % (i - 1), "tarantula_up.fsh", [1 / w, 1 / h, 0.85, 0.0], "down%d" % i, add=True)
        self.full("film", "tarantula_develop.fsh", m["develop"], "sum", "down0")
        return np.frombuffer(T["film"].read(), np.uint8).reshape(self.h, self.w, 4)[::-1, :, :3]

    def load(self, rows):
        self.actors.orphan()
        if len(rows):
            self.actors.write(rows.tobytes())

    def stand(self, rows):
        self.set = self.g.buffer(rows.tobytes()); self.set_count = len(rows)


def read(path):
    """The cave and one moment after the other."""
    with open(path, "rb") as f:
        ints = lambda n: struct.unpack("<%di" % n, f.read(4 * n))
        floats = lambda n: np.frombuffer(f.read(4 * n), "<f4")
        moments, count = ints(2)
        yield floats(count * ROW).reshape(-1, ROW)
        for _ in range(moments):
            m = {name: floats(NUMBERS) for name in ("lamp", "before", "behind", "cave", "air", "develop")}
            m["focus"] = floats(4); m["takes"] = []
            for _ in range(ints(1)[0]):
                numbers = floats(NUMBERS); n, solid, hidden = ints(3)
                m["takes"].append((numbers, floats(n * ROW).reshape(-1, ROW), solid, hidden))
            yield m


if __name__ == "__main__":
    path, folder, w, h = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
    os.makedirs(folder, exist_ok=True)
    studio = Studio(w, h, sys.argv[5] if len(sys.argv) > 5 else None)
    parts = read(path)
    studio.stand(next(parts))
    for i, m in enumerate(parts):
        Image.fromarray(studio.moment(m)).save(os.path.join(folder, "%05d.png" % i))
