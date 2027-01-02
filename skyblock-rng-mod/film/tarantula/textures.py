"""Paints the materials of the Tarantula film: textures.py [picture.png]

Sixteen squares of 32 by 32 pixels in two rows, each without a seam. Red, green and blue say how bright a pixel makes the
colour of its box (the shader takes twice the square, so 180 leaves it as it is), alpha is how far it stands out. The
numbers of the squares are those in BoxList."""
import os
import sys

import numpy as np
from PIL import Image

N = 32
R = np.random.default_rng(41)
Y, X = np.mgrid[0:N, 0:N]


def noise(cells, seed):
    """Soft noise that repeats, `cells` spots wide."""
    r = np.random.default_rng(seed).random((cells, cells))
    u, v = X / N * cells, Y / N * cells
    i, j = u.astype(int), v.astype(int)
    f, g = u - i, v - j
    f, g = f * f * (3 - 2 * f), g * g * (3 - 2 * g)
    a, b = i % cells, j % cells
    c, d = (i + 1) % cells, (j + 1) % cells
    return (r[b, a] * (1 - f) + r[b, c] * f) * (1 - g) + (r[d, a] * (1 - f) + r[d, c] * f) * g


def grain(seed):
    return np.random.default_rng(seed).random((N, N))


def steps(x, n):
    """Only n different values, as on a painter's palette."""
    return np.floor(np.clip(x, 0, 0.9999) * n) / (n - 1)


def crack(seed, length, wander=0.7):
    """A thin line that wanders over the square."""
    r = np.random.default_rng(seed); m = np.zeros((N, N), bool); x, y, a = r.random() * N, r.random() * N, r.random() * 2 * np.pi
    for _ in range(length):
        m[int(y) % N, int(x) % N] = True
        a += r.normal() * wander * 0.5
        x, y = x + np.cos(a), y + np.sin(a)
        if r.random() < 0.05:
            b = a + r.choice([-1, 1]) * 0.9; u, v = x, y
            for _ in range(int(length * 0.25)):
                m[int(v) % N, int(u) % N] = True; b += r.normal() * 0.3; u, v = u + np.cos(b), v + np.sin(b)
    return m


def shades(x, dark, light):
    x = x[..., None]
    return np.array(dark) * (1 - x) + np.array(light) * x


def stone(seed, cracks, rough):
    h = 0.50 * noise(4, seed) + 0.30 * noise(8, seed + 1) + 0.20 * noise(16, seed + 2)
    h = (h - h.min()) / (h.max() - h.min())
    h = np.clip(h * 0.8 + 0.1 + (grain(seed + 3) - 0.5) * rough, 0, 1)
    h = steps(h, 7)
    c = shades(h, (0.40, 0.38, 0.52), (1.34, 1.30, 1.36))
    for k in range(cracks):
        m = crack(seed * 10 + k, 30 + 6 * k)
        c[m] = np.array([0.20, 0.18, 0.28]); h = np.where(m, 0.0, h)
        lip = np.roll(m, 1, 0) & ~m
        c[lip] *= 1.25; h = np.where(lip, np.minimum(1, h + 0.18), h)
    return c, 0.15 + 0.7 * h


def slab(seed, cracks):
    h = 0.6 * noise(2, seed) + 0.4 * noise(8, seed + 1)
    h = (h - h.min()) / (h.max() - h.min())
    h = steps(np.clip(0.38 + h * 0.5 + (grain(seed + 2) - 0.5) * 0.22, 0, 1), 7)
    c = shades(h, (0.66, 0.64, 0.74), (1.18, 1.16, 1.24))
    pits = grain(seed + 3) > 0.965
    c[pits] *= 0.70; h = np.where(pits, h * 0.4, h)
    for k in range(cracks):
        m = crack(seed * 7 + k, 34, 0.5)
        c[m] = np.array([0.18, 0.16, 0.25]); h = np.where(m, 0.0, h)
        lip = np.roll(m, 1, 0) & ~m
        c[lip] *= 1.22
    return c, 0.25 + 0.6 * h


def silk(seed, woven):
    r = np.random.default_rng(seed)
    row = np.repeat(r.random(16), 2)[:N] * 0.5 + r.random(N) * 0.5
    wave = (X + np.round(1.3 * np.sin(Y / N * 2 * np.pi + seed))).astype(int) % N
    h = row[wave]
    h = 0.72 * h + 0.28 * noise(8, seed + 1)
    if woven:
        other = np.repeat(r.random(16), 2)[:N]
        cross = other[(X + Y) % N]
        h = np.where(((X + Y) // 2) % 3 == 0, 0.55 + 0.45 * cross, h * 0.85)
        third = other[(X - Y) % N]
        h = np.where(((X - Y) // 2) % 5 == 0, 0.65 + 0.35 * third, h)
    gaps = (row[wave] < 0.22)
    h = np.where(gaps & ~(((X + Y) // 2) % 3 == 0 if woven else np.zeros((N, N), bool)), 0.05, h)
    h = steps(np.clip(h, 0, 1), 6)
    return shades(h, (0.46, 0.42, 0.50), (1.42, 1.40, 1.38)), 0.1 + 0.8 * h


def fur(seed):
    r = np.random.default_rng(seed)
    h = 0.12 + 0.25 * noise(8, seed)
    top = np.zeros((N, N))
    for _ in range(210):
        x, y, long, bright = r.integers(N), r.integers(N), r.integers(4, 11), 0.35 + 0.65 * r.random() ** 1.5
        for k in range(long):
            u = (x + (k > long * 0.6) * r.choice([-1, 0, 0, 1])) % N; v = (y + k) % N
            value = bright * (0.35 + 0.65 * (1 - k / long))
            if value > top[v, u] * 0.8:
                h[v, u] = value; top[v, u] = value
    h = steps(np.clip(h, 0, 1), 7)
    return shades(h, (0.42, 0.38, 0.44), (1.62, 1.48, 1.52)), 0.05 + 0.9 * h


def shell(seed):
    h = 0.55 + 0.35 * (noise(2, seed) - 0.5) + 0.20 * (noise(8, seed + 1) - 0.5)
    h += (grain(seed + 2) > 0.94) * -0.25 + (grain(seed + 3) > 0.96) * 0.25
    h = steps(np.clip(h, 0, 1), 8)
    return shades(h, (0.45, 0.40, 0.46), (1.55, 1.40, 1.45)), 0.4 + 0.3 * h


def bone(seed):
    h = 0.62 + 0.45 * (noise(4, seed) - 0.5) + 0.25 * (grain(seed + 1) - 0.5)
    m = crack(seed + 5, 40, 0.4); h = np.where(m, 0.12, h); h = np.where(grain(seed + 6) > 0.95, 0.2, h)
    h = steps(np.clip(h, 0, 1), 7)
    return shades(h, (0.42, 0.32, 0.34), (1.25, 1.20, 1.12)), 0.2 + 0.6 * h


def steel(seed):
    row = np.random.default_rng(seed).random(N)
    h = 0.60 + 0.30 * (row[X] - 0.5) + 0.20 * (noise(4, seed + 1) - 0.5)
    h = steps(np.clip(h, 0, 1), 9)
    return shades(h, (0.55, 0.58, 0.68), (1.25, 1.28, 1.34)), 0.45 + 0.1 * h


def leather(seed):
    h = 0.5 + 0.5 * (noise(16, seed) - 0.5) + 0.2 * (grain(seed + 1) - 0.5) - 0.35 * ((Y % 6) == 0)
    h = steps(np.clip(h, 0, 1), 6)
    return shades(h, (0.45, 0.40, 0.42), (1.30, 1.22, 1.20)), 0.2 + 0.6 * h


def flesh(seed):
    h = 0.6 * noise(8, seed) + 0.4 * grain(seed + 1)
    h = steps(h, 6)
    return shades(h, (0.45, 0.25, 0.35), (1.45, 1.10, 1.15)), 0.2 + 0.6 * h


def ember(seed):
    """Veins of light: what glows in the middle of the cocoon."""
    a = np.abs(noise(4, seed) - 0.5) * 2; b = np.abs(noise(8, seed + 1) - 0.5) * 2
    h = np.clip(1.15 - 1.3 * np.minimum(a, b * 1.2) + 0.15 * (grain(seed + 2) - 0.5), 0, 1)
    h = steps(h, 7)
    return shades(h, (0.55, 0.32, 0.20), (1.90, 1.75, 1.45)), h


def plain(_):
    return np.ones((N, N, 3)), np.full((N, N), 0.5)


def main(path):
    made = [stone(3, 1, 0.34), stone(11, 3, 0.30), slab(5, 1), slab(8, 3), silk(2, False), silk(6, True), fur(1), shell(4),
            bone(9), steel(2), leather(7), flesh(3), ember(12), plain(0), plain(0), plain(0)]
    sheet = np.zeros((2 * N, 8 * N, 4))
    for i, (color, height) in enumerate(made):
        y, x = i // 8 * N, i % 8 * N
        sheet[y:y + N, x:x + N, :3] = np.sqrt(np.clip(color, 0, 2) / 2)
        # Alpha 0 would let programs throw the colour away.
        sheet[y:y + N, x:x + N, 3] = 0.02 + 0.98 * np.clip(height, 0, 1)
    Image.fromarray(np.round(sheet * 255).astype(np.uint8), "RGBA").save(path, optimize=True)


if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, "../../src/main/resources/assets/rngdropfx/textures/film/tarantula.png"))
