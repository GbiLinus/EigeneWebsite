"""Fire and smoke: a fireball that turns to smoke, a puff of dust, a flame that burns on.

The Blender module on PyPI cannot run Blender's own gas solver (its Python classes are broken there), so the gas is
simulated here: heat and smoke carried by an incompressible flow on a grid, with swirls kept alive. The volume is then
lit and looked at along the grid, which is quick and needs no camera. Heat becomes colour through a ramp.
"""
import numpy as np
from scipy.fft import irfftn, rfftn
from scipy.ndimage import gaussian_filter, map_coordinates, zoom

from studio import clean, save, smooth, srgb, timed

WORKERS = 2


class Gas:
    """A box of gas: x to the right, y into the picture, z up. One unit is one cell, one step one frame."""

    def __init__(self, nx, ny, nz, seed):
        self.shape = (nx, ny, nz)
        self.rng = np.random.default_rng(seed)
        self.u = np.zeros((3, nx, ny, nz), np.float32)
        self.heat = np.zeros(self.shape, np.float32)
        self.smoke = np.zeros(self.shape, np.float32)
        self.cells = np.stack(np.meshgrid(*[np.arange(n, dtype=np.float32) for n in self.shape], indexing="ij"))
        k = np.meshgrid(np.fft.fftfreq(nx), np.fft.fftfreq(ny), np.fft.rfftfreq(nz), indexing="ij")
        self.k = [2 * np.pi * a.astype(np.float32) for a in k]
        square = sum(a * a for a in self.k)
        square[0, 0, 0] = 1
        self.square = square
        edge = np.ones(self.shape, np.float32)
        for axis, n in enumerate(self.shape):
            line = np.clip(np.minimum(np.arange(n), n - 1 - np.arange(n)) / 6.0, 0, 1).astype(np.float32)
            edge = edge * line.reshape([-1 if a == axis else 1 for a in range(3)])
        self.edge = edge

    def noise(self, scale):
        n = gaussian_filter(self.rng.normal(size=self.shape).astype(np.float32), scale, mode="wrap")
        return n / n.std()

    def ball(self, center, radius, soft=2.0):
        d = np.sqrt(sum((self.cells[a] - center[a]) ** 2 for a in range(3)))
        return np.clip((radius - d) / soft + 0.5, 0, 1)

    def project(self):
        """Takes out what would squeeze the gas."""
        f = [rfftn(self.u[a], workers=WORKERS) for a in range(3)]
        p = sum(self.k[a] * f[a] for a in range(3)) / self.square
        for a in range(3):
            self.u[a] = irfftn(f[a] - self.k[a] * p, s=self.shape, workers=WORKERS)

    def carry(self, field, back):
        return map_coordinates(field, back, order=1, mode="constant", prefilter=False)

    def carry_sharp(self, field, back, forth):
        """Carries and corrects its own blur (MacCormack), kept within what was there."""
        once = self.carry(field, back)
        again = self.carry(once, forth)
        out = once + 0.5 * (field - again)
        low = np.minimum(once * 0.6, once)
        return np.clip(out, low, once * 1.5 + 0.02)

    def swirl(self, strength):
        d = lambda f, a: np.gradient(f, axis=a)
        w = np.stack([d(self.u[2], 1) - d(self.u[1], 2), d(self.u[0], 2) - d(self.u[2], 0), d(self.u[1], 0) - d(self.u[0], 1)])
        size = np.sqrt((w * w).sum(axis=0)) + 1e-5
        g = np.stack([d(size, a) for a in range(3)])
        g /= np.sqrt((g * g).sum(axis=0)) + 1e-5
        self.u += strength * np.cross(g, w, axis=0)

    def step(self, lift, swirl, cool, thin, drag=0.985):
        self.u[2] += lift * self.heat
        self.swirl(swirl)
        self.project()
        self.u *= self.edge * drag
        half = self.cells - 0.5 * self.u
        middle = np.stack([self.carry(self.u[a], half) for a in range(3)])
        back, forth = self.cells - middle, self.cells + middle
        self.u = np.stack([self.carry(self.u[a], back) for a in range(3)])
        self.heat = self.carry_sharp(self.heat, back, forth) * self.edge
        self.smoke = self.carry_sharp(self.smoke, back, forth) * self.edge
        # Hot gas cools quickly, warm gas slowly; as it cools it turns to soot.
        self.heat = np.maximum(0, self.heat - cool * (0.25 + self.heat ** 2))
        self.smoke = np.maximum(0, self.smoke * (1 - thin) - thin * 0.05)

    def look(self, dense, glow, lights=((0.75, (-1, -1, 2)), (0.3, (1, -1, 0.5)))):
        """What the eye sees along y: brightness of the smoke, light of the fire, how much is covered. Top row first."""
        light = np.full(self.shape, 0.20, np.float32)
        coarse = self.smoke[::2, ::2, ::2]
        for strength, direction in lights:
            # The shadow the smoke throws on itself, walked towards the lamp on a coarser grid.
            d = np.array(direction, np.float32)
            d /= np.linalg.norm(d)
            cells = self.cells[:, ::2, ::2, ::2] / 2
            shade = np.zeros(coarse.shape, np.float32)
            for i in range(1, 15):
                shade += self.carry(coarse, cells + d[:, None, None, None] * i * 1.5)
            full = zoom(np.exp(-shade * dense * 3.0 * 0.55), [a / b for a, b in zip(self.shape, shade.shape)], order=1)
            light += strength * full
        fire = np.clip(self.heat, 0, None)
        absorb = self.smoke * dense + fire * dense * 0.25
        through = np.exp(-np.cumsum(absorb, axis=1) + absorb * 0.5)
        seen = 1 - np.exp(-absorb)
        body = (through * seen * light).sum(axis=1)
        # How hot the fire is where the eye meets it, not how much of it there is behind.
        bright = 1 - np.exp(-np.minimum(fire, 1.0) * glow)
        veil = np.exp(-np.cumsum(bright * 0.55 + absorb, axis=1) + bright * 0.55)
        flame = (veil * bright * fire).sum(axis=1) / np.maximum(0.35, (veil * bright).sum(axis=1))
        cover = 1 - np.exp(-absorb.sum(axis=1))
        return [a.T[::-1] for a in (body, flame, cover)]


def ramp(value, stops):
    """Colours for heat: stops are (heat, 0xRRGGBB)."""
    xs = [s[0] for s in stops]
    return np.stack([np.interp(value, xs, [(s[1] >> shift & 255) / 255 for s in stops]) for shift in (16, 8, 0)], axis=2)


FIRE = [(0.0, 0x000000), (0.10, 0x4A0E02), (0.26, 0xC23404), (0.48, 0xFF8412), (0.72, 0xFFD044), (0.90, 0xFFF4C0), (1.0, 0xFFFFFF)]


def sized(picture, height):
    k = height / picture.shape[0]
    return np.clip(zoom(picture, (k, k, 1), order=2), 0, 1).astype(np.float32)


def fade_edges(picture, soft=0.08, round_off=False):
    """Nothing may end hard at the picture's edge."""
    h, w = picture.shape[:2]
    y, x = np.mgrid[0:h, 0:w]
    d = np.minimum(np.minimum(x + 0.5, w - x - 0.5) / w, np.minimum(y + 0.5, h - y - 0.5) / h)
    # A cloud that reached the walls of its box would look square: round it off.
    r = np.hypot((x + 0.5) / w - 0.5, (y + 0.5) / h - 0.5) * 2 if round_off else 0
    return picture * (np.clip(d / soft, 0, 1) * np.clip((1.06 - r) / 0.30, 0, 1))[..., None]


def fireball(n, picks, size, name="fireball", stops=FIRE, soot=(0.40, 0.33, 0.31), seed=7):
    gas = Gas(n, n * 3 // 4, n, seed)
    c = np.array([n / 2, n * 3 / 8, n * 0.44])
    lumps = gas.noise(n / 22)
    fine = gas.noise(n / 60)
    core = gas.ball(c, n * (0.115 + 0.022 * lumps + 0.010 * fine), 1.5)
    gas.heat = core * np.clip(1.15 + 0.22 * fine + 0.18 * lumps, 0.3, 1.8).astype(np.float32)
    gas.smoke = core * 1.0
    out = gas.cells - c[:, None, None, None]
    r = np.sqrt((out ** 2).sum(axis=0)) + 1e-3
    burst = np.exp(-((r / (n * 0.30)) ** 2)) * n * 0.040 * (1 + 0.42 * lumps + 0.12 * fine)
    pictures = {}
    for step in range(1, max(picks) + 1):
        if step < 9:
            # The blast pushes outwards for a moment; this gas may swell, so the push is added after the solver.
            push = burst * (1 - step / 9) ** 1.2 * (1.0 if step < 3 else 0.6)
            moved = gas.cells - out / r * push
            gas.heat = gas.carry(gas.heat, moved)
            gas.smoke = gas.carry(gas.smoke, moved)
            gas.u += 0.07 * out / r * burst * (1 + 1.1 * fine)
        gas.step(lift=0.045 * n / 96, swirl=0.40, cool=0.034, thin=0.010)
        if step in picks:
            pictures[step] = gas.look(dense=30 / n, glow=26 / n)
    clean(name)
    for i, step in enumerate(picks):
        body, flame, cover = pictures[step]
        heat = np.clip(flame * 1.12 - 0.05, 0, 1) ** 1.25
        last = np.clip((len(picks) - i) / 6, 0, 1)
        # Smoke in the light of the lamps, darker where the fire outshines it.
        lit = (srgb(np.clip(body, 0, 1)) * (1 - 0.75 * np.clip(heat * 2.2, 0, 1)))[..., None] * np.array(soot)
        color = 1 - (1 - np.clip(lit, 0, 1)) * (1 - ramp(heat, stops))
        picture = np.concatenate([color, np.clip(cover, 0, 1)[..., None]], axis=2)
        save(name, i, fade_edges(sized(picture, size), round_off=True) * last)


def puff(n, picks, size):
    """A cloud of dust that bursts from the ground and drifts apart: white, to be tinted."""
    gas = Gas(n, n * 3 // 4, n, 21)
    c = np.array([n / 2, n * 3 / 8, n * 0.42])
    lumps = gas.noise(n / 14)
    gas.smoke = gas.ball(c, n * (0.13 + 0.03 * lumps + 0.012 * gas.noise(n / 45)), 2.0)
    gas.heat = gas.smoke * 0.25
    out = gas.cells - c[:, None, None, None]
    r = np.sqrt((out ** 2).sum(axis=0)) + 1e-3
    gas.u = (out / r * np.exp(-((r / (n * 0.2)) ** 2)) * n * 0.020 * (1 + 0.7 * lumps)).astype(np.float32)
    clean("puff")
    pictures = {}
    for step in range(1, max(picks) + 1):
        if step < 8:
            push = np.exp(-((r / (n * 0.32)) ** 2)) * n * 0.036 * (1 - step / 8) * (1 + 0.5 * lumps)
            moved = gas.cells - out / r * push
            gas.smoke = gas.carry(gas.smoke, moved)
        gas.step(lift=0.03, swirl=0.42, cool=0.004, thin=0.020)
        if step in picks:
            pictures[step] = gas.look(dense=24 / n, glow=0.0)
    for i, step in enumerate(picks):
        body, _, cover = pictures[step]
        tone = np.clip(srgb(np.clip(body, 0, 1)) * 1.12, 0, cover)
        picture = np.concatenate([np.repeat(tone[..., None], 3, axis=2), cover[..., None]], axis=2)
        save("puff", i, fade_edges(sized(picture, size)) * np.clip((len(picks) - i) / 5, 0, 1))


def flame(n, count, size):
    """A flame that burns on a wick; the film starts over without a jump."""
    gas = Gas(n * 5 // 8, n // 2, n, 3)
    nx, ny, nz = gas.shape
    foot = (nx / 2, ny / 2, nz * 0.13)
    source = gas.ball(foot, n * 0.085, 5.0)
    pictures = []
    warm = 45
    for step in range(warm + count * 4):
        wobble = 1 + 0.25 * np.sin(step * 0.9) + 0.18 * np.sin(step * 0.53 + 1)
        gas.heat = np.maximum(gas.heat, source * 1.5)
        gas.u[0] += 0.05 * n / 96 * np.sin(step * 0.37) * source
        gas.u[2] += 0.10 * source * wobble
        gas.step(lift=0.15 * n / 96, swirl=0.10, cool=0.062, thin=0.2, drag=0.97)
        if step >= warm and (step - warm) % 2 == 0:
            pictures.append((1 - np.exp(-(np.clip(gas.heat, 0, None) ** 1.5).sum(axis=1) * 26 / n)).T[::-1])
    # The foot of a flame is bluish and thin; the light sits above it.
    height = np.linspace(1, 0, nz)[:, None]
    heats = [np.clip(p * 1.05, 0, 1) * np.clip((height - 0.06) / 0.16, 0, 1) ** 0.7 for p in pictures]
    clean("flame")
    for i in range(count):
        u = smooth(i / count)
        heat = heats[i + count] * (1 - u) + heats[i] * u
        picture = np.concatenate([ramp(heat, FIRE), np.clip(heat * 0.4, 0, 1)[..., None]], axis=2)
        save("flame", i, fade_edges(sized(picture, size), 0.04))


def bake(quick, only=None):
    jobs = {
        "fireball": lambda: fireball(64 if quick else 128, [1, 2, 4, 7, 12, 18, 26, 36] if quick else [1, 2, 3, 4, 5, 6, 8, 10, 12, 14, 17, 20, 23, 27, 31, 36, 42, 48, 55, 62], 128 if quick else 224),
        "puff": lambda: puff(56 if quick else 96, [1, 3, 6, 10, 16, 24] if quick else [1, 2, 3, 5, 7, 9, 12, 15, 18, 22, 27, 32, 38, 45], 96 if quick else 128),
        "flame": lambda: flame(64 if quick else 112, 6 if quick else 16, 128 if quick else 192),
    }
    for name, job in jobs.items():
        if not only or name in only:
            with timed(name):
                job()
