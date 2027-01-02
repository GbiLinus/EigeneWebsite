"""The phoenix for the short flight, as films of a few pictures on a clear ground:

    python3 sheets.py            both, into ../../blender/out; then pack them with ../../blender/pack.py
    python3 sheets.py phoenix    only this one
    python3 sheets.py --look     only sheets to look at, into the folder it is started from

"phoenix" is one beat of the wings in flight, "reborn" the phoenix upright behind the pet while it breathes. The last
picture of each leads into the first. Flames and tail never come back to where they were, so they move over into a
second film of the same beat, that ends where the first begins."""
import os
import sys

import moderngl
import numpy as np
from PIL import Image

import film
from model import GRADES, Pose, phoenix
from render import Look, Studio, look_at, perspective

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "blender", "out")


def picture(studio, rows, place, forward, bank, camera, look, t, reach, way):
    """The phoenix with its flames on a clear picture, its colours multiplied by how much of it is there."""
    c = studio.c
    eye, target, fov = camera
    aspect = studio.w / studio.h
    view, proj = look_at(eye, target), perspective(fov, aspect)
    model = film.frame(place, forward, (0, 0, 1), 1.0, bank)
    many, _ = studio.target("ms", depth=True, samples=studio.samples)
    bird, bird_t = studio.target("bird")
    one, one_t = studio.target("one", dtype="f2")
    many.use()
    c.clear(0, 0, 0, 0, depth=1.0)
    c.enable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
    studio.draw_boxes(rows, model, view, proj, eye, look, t, GRADES["B"].pixel, 2.0, (0.05, 0, 0), 1)
    c.disable(moderngl.DEPTH_TEST | moderngl.CULL_FACE)
    c.copy_framebuffer(bird, many)
    one.use()
    c.clear(0, 0, 0, 0)
    at = proj @ view @ np.append(place, 1)
    size = 1 / (2 * np.tan(np.radians(fov) / 2) * at[3])
    hole = (at[0] / at[3] * 0.5 + 0.5, at[1] / at[3] * 0.5 + 0.5, size, reach * size)
    for over in (0.0, None, 1.0):
        if over is None:
            studio.run("copy", one, [bird_t], blend=studio.OVER, tint=(1, 1, 1, 1))
        else:
            studio.run("aura", one, [bird_t], blend=studio.OVER, u_hole=hole, u_power=(way, look.aura, over, 1.0), u_seconds=t)
    data = np.frombuffer(one.read(components=4, dtype="f4"), np.float32).reshape(studio.h, studio.w, 4)[::-1]
    # Taken at twice the size, so its edges are smooth.
    data = (data[::2, ::2] + data[1::2, ::2] + data[::2, 1::2] + data[1::2, 1::2]) / 4
    return stock(np.clip(data, 0, 1))


def stock(picture):
    """The film stock for fire of the long film: richer colours, and yellow in the shade turns into orange, not into olive."""
    alpha = np.maximum(picture[..., 3:], 1e-4)
    color = np.clip(picture[..., :3] / alpha, 0, 1)
    luma = (color * np.array([0.2126, 0.7152, 0.0722])).sum(axis=2, keepdims=True)
    r, g, b = np.moveaxis(np.clip(luma + (color - luma) * 1.15, 0, 1), 2, 0)
    ease = lambda x, low, high: (lambda u: u * u * (3 - 2 * u))(np.clip((x - low) / (high - low), 0, 1))
    yellow = ease((g - b) / np.maximum(g, 0.001), 0.12, 0.50)
    most = r * (0.46 + (0.86 - 0.46) * ease(r, 0.28, 0.97))
    g = np.minimum(g * (1 - yellow) + np.minimum(g, most) * yellow, r)
    return np.dstack([np.dstack([r, g, np.minimum(b, g)]) * picture[..., 3:], picture[..., 3]]).astype(np.float32)


def loop(count, seconds, bird, shot):
    """count pictures of a movement that takes so many seconds and then begins again. bird(phase, time) gives its boxes,
    shot(boxes, phase, time) takes the picture."""
    out = []
    for i in range(count):
        u = i / count
        now, before = 40 + u * seconds, 40 + (u - 1) * seconds
        rows = bird(u, now) * (1 - u) + bird(u, before) * u
        out.append(shot(rows, u, now) * (1 - u) + (shot(rows, u, before) * u if i else 0))
    return out


def flight(count=20, width=1040, height=880):
    studio = Studio(width * 2, height * 2, samples=4)
    look = Look(glow=0.62, aura=0.95)
    middle = (-0.76, 0, 0.30)
    camera = (film.around(-9, 4, 4.5, middle), np.array(middle), 35)

    def bird(u, t):
        return phoenix(Pose(flap=2 * np.pi * u, time=t, sweep=0.50, lift=9, beat=1.0), "B")

    def shot(rows, u, t):
        return picture(studio, rows, np.array([0, 0, 0.045 * np.cos(2 * np.pi * u)]), np.array([1.0, 0, 0]), -0.12, camera, look, t, 0.34, 0.47)

    return loop(count, 1 / 1.7, bird, shot)


def reborn(count=16, width=1120, height=1080):
    studio = Studio(width * 2, height * 2, samples=4)
    drop = film.look(film.DROP + 1.0)
    look = Look(key=drop.key, rim=drop.rim, low=drop.low, glow=drop.glow, aura=0.9)
    # The eye is at the height of the pet, as in the long film.
    middle = (0, 0, -0.36)
    camera = (film.around(1.0, 0.0, 4.5, middle), np.array(middle), 44)
    tilt = np.radians(62)

    def bird(u, t):
        breath = np.sin(2 * np.pi * u)
        return phoenix(Pose(flap=0.0, time=t, sweep=-0.60 + 0.10 * breath, lift=6 + 5 * breath, spread=1.0, beat=0.0, trail=1.0, fan=1.0, look=(0, -1.12 + 0.06 * breath)), "B")

    def shot(rows, u, t):
        return picture(studio, rows, np.array([0, 0, 0.10 + 0.04 * np.sin(2 * np.pi * u + 0.6)]), np.array([0, -np.cos(tilt), np.sin(tilt)]), 0.0, camera, look, t, 0.30, 0.25)

    return loop(count, 3.3, bird, shot)


if __name__ == "__main__":
    trial = "--look" in sys.argv
    wanted = [a for a in sys.argv[1:] if not a.startswith("--")] or ["phoenix", "reborn"]
    for name in wanted:
        make = {"phoenix": flight, "reborn": reborn}[name]
        frames = make(4) if trial else make()
        there = np.max([f.max(axis=2) for f in frames], axis=0) > 0.01
        print(name, len(frames), "pictures; used", np.flatnonzero(there.any(0))[[0, -1]], np.flatnonzero(there.any(1))[[0, -1]], "of", there.shape[::-1])
        if trial:
            row = np.concatenate([f[..., :3] + (1 - f[..., 3:]) * np.array([0.05, 0.03, 0.06]) for f in frames], axis=1)
            Image.fromarray((np.clip(row, 0, 1) * 255).astype(np.uint8)).save(name + ".png")
            continue
        folder = os.path.join(OUT, name)
        os.makedirs(folder, exist_ok=True)
        for old in os.listdir(folder):
            if old.endswith(".npy"):
                os.remove(os.path.join(folder, old))
        for i, frame in enumerate(frames):
            np.save(os.path.join(folder, "%03d.npy" % i), frame.astype(np.float16))
