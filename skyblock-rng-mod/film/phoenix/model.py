"""The phoenix as boxes, in the shapes and colours of version 4.3, in three grades of blockiness.

x looks forward (the beak), y to its left, z up. One unit is about half its wingspan.
Every box: middle, three half axes (vectors), heat at both ends of its first axis (0 cream .. 1 dark red), what it is,
a seed, and its place in the order in which the phoenix is built (0 heart .. 1 tips).
"""
import numpy as np

FIRE, EYE, GLINT, BEAK, PET = 0, 1, 2, 3, 4
TAU = 2 * np.pi


def unit(v):
    return v / max(1e-9, np.linalg.norm(v))


def rot(axis, angle):
    x, y, z = axis
    c, s = np.cos(angle), np.sin(angle)
    k = 1 - c
    return np.array([[c + x * x * k, x * y * k - z * s, x * z * k + y * s],
                     [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
                     [z * x * k - y * s, z * y * k + x * s, c + z * z * k]])


def smooth(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def h(n):
    return float((np.sin(n * 127.1 + 11.7) * 43758.5453) % 1.0)


class Pose:
    """flap: where in the beat (radians); beat: how far the wings swing; lift: where the middle of the swing is (degrees);
    sweep: 0 wings straight out, 1 swept back like an arrow; spread: 0 folded, 1 open; trail: how far the tail hangs
    against flying straight behind (0 flies, 1 hangs); mouth: 0..1; look: (yaw, pitch) of the head."""

    def __init__(self, **k):
        self.flap = 0.0
        self.beat = 1.0
        self.lift = 6.0
        self.sweep = 0.55
        self.spread = 1.0
        self.trail = 0.0
        self.mouth = 0.0
        self.look = (0.0, 0.0)
        self.time = 0.0
        self.hot = 0.0
        self.fan = 0.0
        self.wrap = 0.0      # 1: the wings lie around the body like a cloak
        self.__dict__.update(k)


class Grade:
    """How blocky: number of feathers in each row, steps of a feather, boxes of a streamer, pixels on the faces."""

    def __init__(self, name, flight, cover, small, steps, streamer, body, pixel, arm, wide=1.0):
        self.thick = {"A": 0.9, "B": 1.15, "C": 1.7}[name]
        self.name, self.flight, self.cover, self.small, self.steps, self.streamer, self.body, self.pixel, self.arm, self.wide = \
            name, flight, cover, small, steps, streamer, body, pixel, arm, wide


GRADES = {
    "A": Grade("A", 15, 13, 13, 5, 26, 12, 0.0100, 14, 0.90),
    "B": Grade("B", 10, 8, 7, 4, 15, 8, 0.0180, 8, 1.0),
    "C": Grade("C", 6, 4, 0, 3, 8, 5, 0.0340, 4, 1.18),
}


class Boxes:
    def __init__(self):
        self.rows = []

    def add(self, middle, a, b, c, heat0, heat1=None, kind=FIRE, order=0.0):
        n = len(self.rows)
        self.rows.append((*middle, *a, *b, *c, heat0, heat0 if heat1 is None else heat1, kind, h(n + 1), order))

    def array(self):
        return np.array(self.rows, np.float32)


def phoenix(pose, grade="B"):
    g = GRADES[grade]
    out = Boxes()
    X, Y, Z = np.eye(3)
    p = pose
    bob = -0.035 * np.sin(p.flap - 0.5) * p.beat
    up = np.array([0, 0, bob])

    # ----- Body: slabs like the plates of armour; cream along the back, orange at the sides, red below -----
    xs = np.array([-0.42, -0.31, -0.20, -0.08, 0.04, 0.15, 0.25, 0.33, 0.39])
    zs = np.array([-0.035, -0.028, -0.018, -0.004, 0.010, 0.030, 0.062, 0.105, 0.140])
    ws = np.array([0.080, 0.150, 0.218, 0.272, 0.306, 0.304, 0.256, 0.188, 0.152])
    hs = np.array([0.064, 0.116, 0.172, 0.220, 0.246, 0.240, 0.208, 0.166, 0.142])
    n = g.body
    at = np.linspace(xs[0], xs[-1], n + 1)
    for i in range(n):
        x0, x1 = at[i], at[i + 1]
        x = (x0 + x1) / 2
        z, w, t = (np.interp(x, xs, q) for q in (zs, ws, hs))
        slope = (np.interp(x1, xs, zs) - np.interp(x0, xs, zs)) / (x1 - x0)
        along, high = unit(np.array([1, 0, slope])), unit(np.array([-slope, 0, 1]))
        half = (x1 - x0) / 2 * np.hypot(1, slope)
        f = i / max(1, n - 1)
        order = 0.02 + 0.16 * abs(f - 0.55)
        # Flanks: the lower half orange, the upper one gold; every plate a little bigger than the one before it.
        flank = 0.56 - 0.12 * f
        out.add(np.array([x, 0, z]) - high * (t * 0.16) + up, along * half * 1.05, Y * w / 2, high * (t * 0.34), flank + 0.10, flank, order=order)
        out.add(np.array([x - 0.06 * half, 0, z]) + high * (t * 0.17) + up, along * half * 1.12, Y * w * 0.47, high * (t * 0.22), 0.30 - 0.14 * f, 0.20 - 0.14 * f, order=order)
        # The back: cream, narrower, standing out.
        out.add(np.array([x - 0.12 * half, 0, z]) + high * (t * 0.43) + up, along * half * 1.20, Y * w * 0.33, high * (t * 0.14), 0.10 * (1 - f), 0.02, order=order + 0.02)
        # The belly.
        out.add(np.array([x, 0, z]) - high * (t * 0.45) + up, along * half * 1.10, Y * w * 0.33, high * (t * 0.11), 0.86 - 0.20 * f, 0.76 - 0.20 * f, order=order + 0.01)

    if g.name != "C":
        for r_ in range(3):
            for i in range(3 + r_ % 2):
                n_ = 3 + r_ % 2
                v = (i - (n_ - 1) / 2) / n_
                x = 0.330 - 0.105 * r_
                z, w, t = (np.interp(x, xs, q) for q in (zs, ws, hs))
                out.add(np.array([x - 0.045, v * w * 1.05, z - t * 0.50 - 0.004 * r_]) + up, unit(np.array([-1, 0, -0.10])) * 0.066, Y * w * 0.155, unit(np.array([-0.10, 0, 1])) * 0.012,
                        0.20 + 0.10 * r_, 0.52 + 0.08 * r_, order=0.10 + 0.02 * r_)

    # ----- Head -----
    neck = np.array([0.375, 0, 0.135]) + up
    turn = rot(Z, p.look[0]) @ rot(Y, -p.look[1])
    H = lambda x, y, z: neck + turn @ np.array([x, y, z])
    hx, hy, hz = turn @ X, turn @ Y, turn @ Z
    s = 0.098 * (1.0 if g.name != "C" else 1.12)
    m = (0.062, 0, 0.052)
    out.add(H(*m), hx * s, hy * s * 0.90, hz * s * 0.92, 0.58, 0.50, order=0.20)
    # The cream face inside its orange frame, at both sides, in front and on top.
    out.add(H(m[0] + s * 0.10, 0, m[2] + s * 0.02), hx * s * 0.72, hy * s * 0.99, hz * s * 0.66, 0.12, 0.02, order=0.22)
    out.add(H(m[0] + s * 0.60, 0, m[2] - s * 0.02), hx * s * 0.45, hy * s * 0.74, hz * s * 0.62, 0.10, 0.03, order=0.22)
    out.add(H(m[0] - s * 0.05, 0, m[2] + s * 0.86), hx * s * 0.80, hy * s * 0.52, hz * s * 0.14, 0.20, 0.06, order=0.22)
    for side in (1, -1):
        ex, ez = m[0] + s * 0.66, m[2] + s * 0.20
        out.add(H(ex, side * s * 0.76, ez), hx * s * 0.365, hy * s * 0.275, hz * s * 0.33, 0, kind=EYE, order=0.27)
        out.add(H(ex + s * 0.14, side * s * 1.045, ez + s * 0.13), hx * s * 0.115, hy * s * 0.035, hz * s * 0.115, 0, kind=GLINT, order=0.28)
        out.add(H(ex + s * 0.375, side * s * 0.84, ez + s * 0.13), hx * s * 0.035, hy * s * 0.10, hz * s * 0.115, 0, kind=GLINT, order=0.28)
        # The brow gives it its look: it falls towards the beak.
        brow = rot(hy, 0.34)
        out.add(H(ex - s * 0.10, side * s * 0.80, ez + s * 0.47), brow @ hx * s * 0.56, hy * s * 0.30, brow @ hz * s * 0.10, 0.52, 0.66, order=0.25)
    # Beak: upper part with a hook, lower jaw that opens.
    b0 = m[0] + s
    out.add(H(b0 + 0.030, 0, m[2] - 0.010), hx * 0.034, hy * 0.031, hz * 0.025, 0.10, 0.30, BEAK, 0.26)
    out.add(H(b0 + 0.086, 0, m[2] - 0.014), hx * 0.026, hy * 0.020, hz * 0.017, 0.30, 0.50, BEAK, 0.27)
    if g.name != "C":
        out.add(H(b0 + 0.112, 0, m[2] - 0.033), hx * 0.012, hy * 0.012, hz * 0.012, 0.60, 0.75, BEAK, 0.28)
    jaw = rot(hy, 0.10 + 0.55 * p.mouth)
    out.add(H(b0 + 0.004, 0, m[2] - 0.042) + jaw @ hx * 0.036, jaw @ hx * 0.036, hy * 0.022, jaw @ hz * 0.009, 0.45, 0.62, BEAK, 0.26)
    # Crest: three flames over the head, as in 4.3.
    parts = {"A": 5, "B": 4, "C": 2}[g.name]
    for i in range(3):
        a = np.radians(134 - i * 20)
        flick = 0.9 + 0.1 * np.sin(p.time * 17 + i * 2.1)
        length = (0.19, 0.27, 0.20)[i] * flick
        pos = np.array(H(m[0] - s * 0.74 + i * s * 0.42, 0, m[2] + s * 0.90))
        for j in range(parts):
            u = (j + 0.5) / parts
            b = a + 0.30 * u * u + 0.08 * np.sin(p.time * 9 - 2.5 * u + i)
            d = np.cos(b) * hx + np.sin(b) * hz
            e = np.cross(hy, d)
            l = length / parts
            w = 0.027 * (1 - 0.70 * u) * g.wide
            pos = pos + d * l / 2
            out.add(pos + hy * (i - 1) * 0.016, d * l * 0.54, hy * w * 0.8, e * w, 0.05 + 0.85 * (u - 0.5 / parts), 0.05 + 0.85 * (u + 0.5 / parts), order=0.28 + 0.06 * u)
            pos = pos + d * l / 2

    # ----- Wings -----
    for side in (1, -1):
        wing(out, p, g, side, up)

    # Short flat feathers cover the root of the tail.
    n_ = {"A": 9, "B": 7, "C": 5}[g.name]
    for i in range(n_):
        v = (i - (n_ - 1) / 2) / ((n_ - 1) / 2)
        for layer in range(2):
            a = v * (0.42 + 0.20 * p.fan) * (1 - 0.25 * layer)
            tilt = 0.10 + 0.55 * p.trail * 0.25
            d = unit(np.array([-np.cos(a), np.sin(a), -np.sin(tilt) * 0.5]))
            c = unit(np.cross(Z, d)); e = np.cross(d, c)
            long = (0.40 - 0.10 * abs(v)) * (1 - 0.42 * layer) * (1 + 0.15 * p.trail)
            pos = np.array([-0.30 + 0.05 * layer, v * 0.07, 0.010 + 0.022 * layer - 0.012 * abs(v)]) + up
            for j, (share, wide_) in enumerate(((0.5, 1.0), (0.3, 0.72), (0.2, 0.42))):
                l = long * share
                pos = pos + d * l / 2
                h0 = (0.10 + 0.34 * layer * 0) + 0.62 * (0, 0.5, 0.8)[j] * (1 - 0.45 * layer)
                out.add(pos, d * l * 0.52, c * 0.036 * wide_ * g.wide * (7 / n_), e * 0.010 * g.thick, h0, h0 + 0.62 * share * (1 - 0.45 * layer), order=0.34 + 0.10 * j + 0.05 * abs(v))
                pos = pos + d * l / 2

    # ----- Tail: five streamers that part and wave, each with a glowing cube at its end -----
    for k in range(5):
        f = k - 2
        length = 1.36 + (0.26 if k == 2 else 0.12 if k in (1, 3) else 0.0)
        # It flies behind, or it hangs.
        down = 0.04 + 1.15 * p.trail
        rise = (0.13, -0.10, 0.02, 0.10, -0.15)[k]
        pos = np.array([-0.40, f * 0.026, -0.030 + 0.10 * rise]) + up
        m_ = g.streamer
        for j in range(m_):
            u = (j + 0.5) / m_
            # A wave that runs to the end and grows on the way: up and down, and a slower one to the sides.
            wave = 0.62 * np.cos(p.time * 6.4 - u * 5.8 + k * 1.3) * u ** 0.8
            sway = 0.34 * np.cos(p.time * 4.3 - u * 4.4 + k * 2.1) * u ** 0.9
            a = (1 - 0.45 * p.trail) * (wave + 1.5 * rise * (1 - u)) - down * (1 - 0.30 * u * p.trail)
            b = f * (0.20 + 0.10 * p.fan) * (1 - 0.85 * u) + f * p.fan * (0.55 * np.sin(np.pi * min(1, u * 1.25)) * u - 0.34 * u ** 3) + sway * (1 - 0.35 * p.fan)
            d = np.array([-np.cos(a) * np.cos(b), np.sin(b), np.sin(a) * np.cos(b)])
            d = unit(d)
            e = unit(np.cross(d, Y if abs(d[1]) < 0.9 else Z))
            c = np.cross(d, e)
            l = length / m_
            w = (0.042 * (1 - u) ** 0.8 + 0.0110) * g.wide * (1.16 if k == 2 else 1.0) * (1 + 0.25 * p.trail)
            pos = pos + d * l / 2
            # Closed at the root, single beads at the end.
            gap = 0.56 - 0.24 * u ** 1.6
            out.add(pos, d * l * gap, c * w * 0.9, e * w, 0.20 + 0.72 * max(0, u - 0.5 / m_), 0.20 + 0.72 * (u + 0.5 / m_), order=0.40 + 0.55 * u)
            pos = pos + d * l / 2
        r = 0.033 * (1.15 if k == 2 else 1.0) * g.wide
        spin = rot(unit(np.array([0.4, 1.0, 0.3])), p.time * 2.2 + k) @ np.eye(3)
        out.add(pos + d * 0.030, spin[0] * r, spin[1] * r, spin[2] * r, 0.30, 0.26, order=1.0)
    return out.array()


def wing(out, p, g, side, up):
    """An arm of three parts at the front edge; rows of feathers behind it. Each feather gets narrower and redder in steps
    and ends in a glowing cube, like the dots at the tips in 4.3."""
    swing = np.sin(p.flap) * p.beat
    late = np.sin(p.flap - 0.75) * p.beat
    later = np.sin(p.flap - 1.35) * p.beat
    fold = 0.35 + 0.65 * max(p.spread, p.wrap)
    a = np.radians([p.lift + 36 * swing, p.lift * 1.05 + 36 * swing + 6 + 20 * late, p.lift * 1.1 + 36 * swing + 12 + 20 * late + 27 * later])
    sw = p.sweep
    b = np.radians([10 - 46 * sw - 40 * (1 - p.spread), 20 - 44 * sw + 62 * (1 - p.spread), -8 - 52 * sw - 95 * (1 - p.spread)])
    if p.wrap > 0:
        near = 1 if side > 0 else 0
        a = a * (1 - p.wrap) + np.radians([-22, -98 - 4 * near, -168 + 5 * near]) * p.wrap
        b = b * (1 - p.wrap) + np.radians([34 + 3 * near, 16, -26]) * p.wrap
    twist = np.radians(-10 * np.cos(p.flap) * p.beat - 5)
    lengths = np.array([0.27, 0.37, 0.31]) * fold ** 0.3
    start = np.array([0.105, side * 0.096, 0.086]) + up
    points, frames = [start], []
    for i in range(3):
        d = np.array([np.sin(b[i]), side * np.cos(b[i]) * np.cos(a[i]), np.cos(b[i]) * np.sin(a[i])])
        c = np.array([-1.0, 0, 0])
        c = unit(c - d * (c @ d))
        c = rot(d, side * twist * (0.5 + 0.5 * i)) @ c
        frames.append((d, c, side * np.cross(d, c)))
        points.append(points[-1] + d * lengths[i])
    ends = np.concatenate([[0], np.cumsum(lengths)]) / lengths.sum()

    def at(q):
        """A place on the arm (0 shoulder .. 1 hand) and the frame there, bent softly at the joints."""
        i = min(2, int(np.searchsorted(ends, q, "right") - 1))
        f = (q - ends[i]) / (ends[i + 1] - ends[i])
        place = points[i] + (points[i + 1] - points[i]) * f
        j, w = (i - 1, 0.5 * (1 - f / 0.45)) if f < 0.45 and i > 0 else (i + 1, 0.5 * (f - 0.55) / 0.45) if f > 0.55 and i < 2 else (i, 0)
        d = unit(frames[i][0] * (1 - w) + frames[j][0] * w)
        c = frames[i][1] * (1 - w) + frames[j][1] * w
        c = unit(c - d * (c @ d))
        return place, d, c, side * np.cross(d, c)

    # The feathers lag behind the arm: their tips bend against the stroke.
    lag = 0.30 * np.cos(p.flap - 0.9) * p.beat

    def row(count, q0, q1, turn0, turn1, long, wide, thick, lift, heat0, heat1, steps, ember, first):
        for i in range(count):
            u = i / max(1, count - 1)
            q = q0 + (q1 - q0) * u
            place, d, c, n = at(q)
            turn = np.radians(turn0 + (turn1 - turn0) * u ** 1.35) * (0.25 + 0.75 * p.spread) * (1 - 0.45 * p.wrap) + np.radians(26 * sw) * -u * 0.6
            turn += 0.035 * np.sin(p.time * 11 + i * 1.9 + side)
            f = np.cos(turn) * c + np.sin(turn) * d
            e = np.cos(turn) * d - np.sin(turn) * c
            # Each lies like a roof tile on the next.
            tile = rot(f, side * -0.13)
            e, m = tile @ e, tile @ n
            l = np.interp(u, np.linspace(0, 1, len(long)), long) * (0.95 + 0.05 * np.sin(p.time * 13 + i * 2.3))
            w = wide * g.wide * (1.06 - 0.24 * u)
            pos = place + n * lift - f * 0.012
            shares = np.array([[1], [0.62, 0.38], [0.46, 0.32, 0.22], [0.36, 0.28, 0.21, 0.15], [0.30, 0.25, 0.19, 0.15, 0.11]][steps - 1])
            widths = [[1], [1, 0.62], [1, 0.76, 0.46], [1, 0.84, 0.62, 0.36], [1, 0.90, 0.74, 0.54, 0.32]][steps - 1]
            done = 0.0
            for j in range(steps):
                bend = lag * (0.25 + 0.75 * u) * (done + shares[j] / 2) ** 1.4
                ff = np.cos(bend) * f + np.sin(bend) * n
                mm = np.cos(bend) * m - np.sin(bend) * f
                part = l * shares[j]
                h0 = heat0 + (heat1 - heat0) * done ** 0.9
                done += shares[j]
                h1 = heat0 + (heat1 - heat0) * done ** 0.9
                pos = pos + ff * part / 2
                out.add(pos, ff * part * 0.515, e * w / 2 * widths[j], mm * thick / 2 * (1 - 0.12 * j), h0, h1, order=first + (0.92 - first) * (0.55 * u + 0.40 * done))
                pos = pos + ff * part / 2
            if ember:
                r = 0.0145 * g.wide * (1.25 if g.name == "C" else 1.0)
                pos = pos + ff * 0.030
                t = rot(ff, 0.6 + i)
                out.add(pos, ff * r, t @ e * r, t @ mm * r, 0.42, 0.42, order=first + (0.96 - first) * (0.60 * u + 0.40))

    st = g.steps
    row(g.flight, 0.05, 0.995, 6, 78, (0.33, 0.40, 0.47, 0.57, 0.68), 0.112 * 10 / max(7, g.flight), 0.024 * g.thick, 0.0, 0.20, 0.98, st, True, 0.34)
    row(g.cover, 0.04, 0.985, 6, 70, (0.20, 0.24, 0.28, 0.32), 0.118 * 8 / max(5, g.cover), 0.026 * g.thick, 0.026, 0.06, 0.52, max(2, st - 2), False, 0.32)
    if g.small:
        row(g.small, 0.02, 0.97, 8, 58, (0.115, 0.13, 0.13), 0.118 * 7 / g.small, 0.026 * g.thick, 0.050, 0.00, 0.22, 2 if g.name == "A" else 1, False, 0.30)
    # The same from below, redder: there the light of the body falls on them.
    row(g.cover, 0.04, 0.985, 6, 70, (0.18, 0.22, 0.25, 0.28), 0.118 * 8 / max(5, g.cover), 0.022 * g.thick, -0.024, 0.10, 0.58, max(2, st - 2), False, 0.32)
    if g.small:
        row(g.small, 0.02, 0.97, 8, 58, (0.10, 0.12, 0.12), 0.118 * 7 / g.small, 0.022 * g.thick, -0.046, 0.02, 0.28, 1, False, 0.30)
    # The arm itself.
    for i in range(g.arm):
        q0, q1 = i / g.arm, (i + 1) / g.arm
        place, d, c, n = at((q0 + q1) / 2)
        l = lengths.sum() / g.arm
        w = 0.046 * (1 - 0.52 * (q0 + q1) / 2) * g.wide
        out.add(place + n * 0.022 - c * 0.010, d * l * 0.54, c * w, n * w * 0.86, 0.10 * q0, 0.10 * q1 + 0.02, order=0.28 + 0.45 * q0)
        if g.name != "C":
            # The front edge, orange as the outline in 4.3.
            out.add(place + n * 0.012 - c * (w + 0.012), d * l * 0.52, c * 0.012, n * w * 0.55, 0.50, 0.56, order=0.29 + 0.45 * q0)


if __name__ == "__main__":
    for k in "ABC":
        print(k, phoenix(Pose(), k).shape)
