"""Draws the pixel flames of the Inferno film: a fire of little squares that starts over without a jump.

    python flames.py

Tongues of noise rise through the shape of a flame and are cut into a few steps of heat. After FRAMES pictures the noise
has risen by exactly its own height, so the fire starts over unseen. Writes textures/film/inferno.png.
"""
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TARGET = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "rngdropfx", "textures", "film", "inferno.png")
WIDTH, HEIGHT = 20, 28
COLUMNS, ROWS = 8, 3
FRAMES = COLUMNS * ROWS
# From the coolest to the hottest; only so many, as in the textures of a game made of blocks.
PALETTE = ("5a1014", "8a1a12", "c0300e", "e85010", "ff7a18", "ffa42c", "ffca50", "ffeb9a", "fffbe6")
# How far the noise rises in all, in squares; each layer repeats after that.
RISE = 48


def noise(rng, across, up):
    """Smooth noise that repeats after RISE squares from bottom to top; a knot every so many squares."""
    knots = rng.random((RISE // up, WIDTH // across + 3))

    def at(x, y):
        u, v = x / across, y / up
        i, j = np.floor(u).astype(int), np.floor(v).astype(int)
        f, g = u - i, v - j
        f, g = f * f * (3 - 2 * f), g * g * (3 - 2 * g)
        pick = lambda k, l: knots[k % len(knots), l]
        return (pick(j, i) * (1 - f) + pick(j, i + 1) * f) * (1 - g) + (pick(j + 1, i) * (1 - f) + pick(j + 1, i + 1) * f) * g
    return at


def fire(seed):
    rng = np.random.default_rng(seed)
    layers = [(noise(rng, 7, 16), 1, 0.50), (noise(rng, 4, 8), 1, 0.34), (noise(rng, 2, 4), 2, 0.20)]
    sway = noise(rng, 20, 12)
    x, y = np.meshgrid(np.arange(WIDTH), np.arange(HEIGHT)[::-1])
    high = y / (HEIGHT - 1)
    out = []
    for f in range(FRAMES):
        risen = RISE * f / FRAMES
        # The higher, the further a tongue swings.
        middle = (WIDTH - 1) / 2 + 9.0 * high * (sway(np.zeros_like(x), (y * 0.7 - risen) % RISE) - 0.5)
        wide = WIDTH / 2 * (1.0 - 0.5 * high ** 1.4) * np.clip(0.72 + 3.0 * high, 0, 1)
        shape = 1.0 - np.abs(x - middle) / wide
        heat = sum(much * (at(x, (y - risen * times) % RISE) - 0.5) for at, times, much in layers)
        heat = 0.98 * np.clip(shape, -1, 1) + 2.1 * heat * (0.35 + 1.1 * high) + 0.26 - 0.92 * high - 3.2 * np.clip(high - 0.8, 0, 1)
        out.append(np.where(shape > 0, heat, 0))
    return out


def paint(heat):
    colours = np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in PALETTE], np.uint8)
    step = np.clip(np.floor(heat * len(PALETTE)).astype(int), 0, len(PALETTE))
    picture = np.zeros((HEIGHT, WIDTH, 4), np.uint8)
    lit = step > 0
    picture[lit, :3] = colours[step[lit] - 1]
    picture[lit, 3] = 255
    return picture


if __name__ == "__main__":
    sheet = np.zeros((ROWS * HEIGHT, COLUMNS * WIDTH, 4), np.uint8)
    for i, heat in enumerate(fire(4)):
        y, x = i // COLUMNS * HEIGHT, i % COLUMNS * WIDTH
        sheet[y:y + HEIGHT, x:x + WIDTH] = paint(heat)
    Image.fromarray(sheet, "RGBA").save(TARGET, optimize=True)
    print(os.path.relpath(TARGET, HERE), sheet.shape[1], "x", sheet.shape[0])
