"""The new phoenix film as a function of time. The singularity sits at the origin; its ring lies in the plane z = 0.
The phoenix crosses the picture along x, the camera looks from the side of negative y."""
import numpy as np
from model import *
from render import Look, frame, unit, look_at, perspective

END = 28.5
# The music runs in steps of half a second (120 beats a minute); the turns of the story lie on them.
PULL, OPEN, RING, NEAR, FALL, NOVA, BIRTH, WINGS, DROP, LEAVE = 7.5, 8.5, 9.0, 11.0, 13.0, 15.0, 16.5, 18.5, 20.5, 26.5


def clamp(x): return min(1.0, max(0.0, x))
def ramp(t, a, b): return clamp((t - a) / (b - a))
def ss(t, a, b):
    u = ramp(t, a, b)
    return u * u * (3 - 2 * u)
def ease_out(t, a, b, k=3): return 1 - (1 - ramp(t, a, b)) ** k
def ease_in(t, a, b, k=3): return ramp(t, a, b) ** k
def mix(a, b, u): return np.asarray(a, float) * (1 - u) + np.asarray(b, float) * u
def bump(t, at, rise, fall): return np.exp(-((t - at) / (rise if t < at else fall)) ** 2)
def curve(t, keys):
    """Smooth way through (time, value) pairs."""
    ts = np.array([k[0] for k in keys]); vs = np.array([np.atleast_1d(np.asarray(k[1], float)) for k in keys])
    if t <= ts[0]: v = vs[0]
    elif t >= ts[-1]: v = vs[-1]
    else:
        i = int(np.searchsorted(ts, t, "right") - 1)
        h = ts[i + 1] - ts[i]
        m = lambda j: (vs[min(j + 1, len(ts) - 1)] - vs[max(j - 1, 0)]) / (ts[min(j + 1, len(ts) - 1)] - ts[max(j - 1, 0)]) if 0 < j < len(ts) - 1 else np.zeros_like(vs[0])
        u = (t - ts[i]) / h
        v = (2 * u**3 - 3 * u**2 + 1) * vs[i] + (u**3 - 2 * u**2 + u) * h * m(i) + (-2 * u**3 + 3 * u**2) * vs[i + 1] + (u**3 - u**2) * h * m(i + 1)
    return v if len(v) > 1 else float(v[0])


# The beat of the wings, the same all the way. BEATS are the moments at which they strike down hardest:
# two are only heard in the dark, with the third the phoenix comes into the picture.
BEAT, ENTER = 0.75, 4.0
BEATS = [ENTER + BEAT * i for i in range(-2, 5)]
# Before the wings one hears its voice: a cry in the black, then a short pause. For that the film stands still in the black,
# at HOLD, for WAIT seconds. Every time in this file, and in the music, counts without them; CRY is a time of the finished film.
HOLD, WAIT, CRY = 1.0, 2.0, 1.45


def shown(t):
    """When a moment of this file is seen in the finished film."""
    return t if t < HOLD else t + WAIT


def told(s):
    """Which moment of this file is seen after so many seconds of the finished film."""
    return s if s < HOLD else max(HOLD, s - WAIT)


def phase(t):
    p = 2 * np.pi * (t - ENTER) / BEAT + 3.379
    return p + 0.32 * np.sin(p + 0.6)      # down with force, up with less


def stroke(t):
    """1 when the wings strike down, 0 in between."""
    return max(bump(t, at, 0.10, 0.24) for at in BEATS)


def shake(t, much, seed=0.0):
    return much * np.array([np.sin(t * 31.3 + seed) + 0.6 * np.sin(t * 53.7 + 1.3 + seed), np.sin(t * 27.1 + 2.1 + seed), np.sin(t * 37.9 + 0.7 + seed) + 0.6 * np.sin(t * 61.1 + seed)]) * 0.6


# ----- Where the phoenix is -----
def crossing(t):
    """Once through the whole picture, from the left to the right, at one speed. Outside it hurries off."""
    x = curve(t, [(1.5, -11.0), (4.0, -3.95), (6.55, 3.05), (7.0, 4.9), (7.5, 8.6), (8.3, 16.0)])
    return np.array([x, 0.10 * np.sin(x * 0.8), 0.16 + 0.10 * np.sin(x * 0.9 + 0.8)])


def bird(t):
    """The phoenix's place, the pose it holds and how much of it exists, or None."""
    if 3.0 <= t < 7.4:
        f = phase(t)
        p = crossing(t); v = crossing(t + 0.01) - crossing(t - 0.01)
        # Every stroke lifts it a little, and once it glances over.
        p = p + np.array([0, 0, 0.045 * np.cos(f)])
        pose = Pose(flap=f, time=t, sweep=0.50, lift=9, beat=1.0, look=(-0.45 * bump(t, 5.45, 0.42, 0.42), 0.0))
        return p, unit(v), -0.12, pose, 2.0
    if t >= NOVA + 0.9:
        grow = ramp(t, NOVA + 0.95, WINGS - 0.15)
        up_ = ss(t, WINGS - 0.6, WINGS)
        calm = ss(t, WINGS + 0.7, WINGS + 1.7)
        breath = np.sin((t - WINGS - 0.4) * 1.9) * calm
        go = t - LEAVE
        # Upright the wings rise by turning towards the head: from hanging at its sides, in a wide bow, to the V of 4.3.
        sweep = curve(t - WINGS, [(-2.6, 1.10), (-1.2, 1.02), (-0.55, 0.62), (0.0, -1.02), (0.45, -0.52), (1.0, -0.68), (1.6, -0.60)]) + 0.10 * breath
        lift = curve(t - WINGS, [(-2.6, -34), (-0.9, -30), (-0.3, -8), (0.0, 16), (0.45, -4), (1.0, 6)]) + 5 * breath
        if go > -0.8:
            sweep = curve(go, [(-0.8, sweep), (-0.12, -1.10), (0.14, 0.75), (0.7, 0.3)])
            lift = curve(go, [(-0.8, lift), (-0.12, 24), (0.14, -36), (0.7, 0)])
        pose = Pose(flap=0.0, time=t, sweep=sweep, lift=lift, spread=1.0, beat=0.0, trail=1.0 - 0.7 * ss(go, -0.1, 0.5), fan=0.35 + 0.65 * up_, mouth=0.95 * ss(t, WINGS - 0.05, WINGS + 0.12) * (1 - ss(t, WINGS + 1.0, WINGS + 1.25)),
                    look=(0, -1.12 + 0.42 * bump(t, WINGS + 0.33, 0.25, 0.5) + 0.06 * breath))
        rise = 0.05 * np.sin(t * 2.6) * ss(t, WINGS + 0.4, WINGS + 1.4)
        p = np.array([0, 0.0, 0.10 + rise - 0.16 * bump(t, WINGS - 0.3, 0.35, 0.14) + 0.24 * bump(t, WINGS + 0.18, 0.14, 0.5)])
        tilt = np.radians(62)
        if go > -0.05:
            u = ramp(go, -0.05, 1.05)
            p = p + np.array([0, -1.2 * u, 7.5 * u ** 2.4])
            tilt = np.radians(62 + 20 * ss(go, -0.05, 0.45))
        return p, np.array([0, -np.cos(tilt), np.sin(tilt)]), 0.0, pose, grow * 1.02 if grow < 1 else 2.0
    return None


# ----- The camera -----
def around(down, turn, dist, at=(0, 0, 0)):
    a, b = np.radians(turn), np.radians(down)
    return np.asarray(at, float) + dist * np.array([np.sin(a) * np.cos(b), -np.cos(a) * np.cos(b), np.sin(b)])


SHOTS = [("Schwarz", 0.0, 1.6), ("Flügelschläge", 1.6, 4.0), ("Einmal durchs Bild", 4.0, 7.0), ("Die Glut bleibt", 7.0, OPEN), ("Die Singularität", OPEN, NEAR), ("Sie frisst", NEAR, FALL),
         ("Kollaps und Stille", FALL, NOVA), ("Explosion", NOVA, BIRTH), ("Wiedergeburt", BIRTH, DROP), ("Der Drop", DROP, LEAVE), ("Abflug", LEAVE, END)]


def camera(t):
    if t < 7.0:
        # Beside the way and a little below; it rises, turns after the phoenix and settles.
        turn = curve(t, [(2.5, -13), (4.0, -11), (5.4, 4), (6.5, 27), (7.0, 30)])
        mid = np.array([curve(t, [(2.5, -0.45), (4.0, -0.40), (5.4, 0.10), (7.0, 0.0)]), 0, 0.10 * (1 - ss(t, 6.0, 7.0))])
        dist = curve(t, [(2.5, 4.9), (4.0, 4.8), (5.4, 4.5), (7.0, 5.4)])
        return around(curve(t, [(2.5, -20), (4.0, -18), (5.4, -9), (7.0, 6)]), turn, dist, mid), mid, 40, 0.02 * np.sin(t * 0.9) * (1 - ss(t, 6.0, 7.0))
    if t < 11.0:
        turn = curve(t, [(7.0, 30), (8.6, 14), (11.0, -16)])
        down = curve(t, [(7.0, 6), (8.4, 26), (9.6, 24), (11.0, 12)])
        dist = curve(t, [(7.0, 5.4), (8.6, 7.2), (11.0, 6.3)])
        return around(down, turn, dist, (0, 0, 0)), np.zeros(3), 40, 0.0
    if t < 13.0:
        turn = curve(t, [(11.0, 62), (13.0, 84)])
        return around(curve(t, [(11.0, 7), (13.0, 4.2)]), turn, curve(t, [(11.0, 4.7), (13.0, 3.9)])) + shake(t, 0.004 + 0.018 * ramp(t, 11.4, 13.0) ** 2), np.zeros(3), 52, 0.10
    if t < 15.0:
        return around(curve(t, [(13.0, 15), (15.0, 9)]), curve(t, [(13.0, -20), (15.0, -10)]), curve(t, [(13.0, 7.4), (13.8, 6.4), (15.0, 5.6)])) + shake(t, 0.03 * bump(t, 13.75, 0.4, 0.06)), np.zeros(3), 40, 0.0
    if t < BIRTH:
        return around(curve(t, [(15.0, 8), (16.6, -8)]), curve(t, [(15.0, -8), (16.6, -34)]), 5.4 + 3.4 * ease_out(t, 15.0, 16.4, 3)) + shake(t, 0.14 * np.exp(-(t - 15.0) * 3.2)), np.zeros(3), 44, 0.0
    if t < 20.2:
        turn = curve(t, [(16.5, -58), (18.2, -30), (18.9, -10), (20.2, 0)])
        down = curve(t, [(16.5, -20), (18.2, -14), (18.9, -4), (20.2, 1)])
        dist = curve(t, [(16.5, 2.35), (17.4, 2.45), (18.2, 3.05), (18.45, 3.5), (18.95, 4.7), (20.0, 4.5)])
        at = curve(t, [(16.5, (0, 0, 0.14)), (17.5, (0, 0, 0.10)), (18.3, (0, 0, 0.12)), (19.0, (0, 0, -0.02)), (20.2, (0, 0, -0.42))])
        return around(down, turn, dist, at) + shake(t, 0.05 * bump(t, WINGS, 0.05, 0.25)), np.asarray(at), 42, 0.0
    dist = curve(t, [(20.0, 4.5), (26.3, 4.15), (28.0, 4.9)])
    turn = 5.5 * np.sin((t - 20.0) * 0.55)
    at = np.array([0, 0, -0.42 + 1.2 * ease_in(t, LEAVE, LEAVE + 1.2, 2)])
    return around(1.0 + 1.5 * np.sin(t * 0.5), turn, dist, (0, 0, -0.42)), at, 42, 0.0


# ----- The embers: small cubes, every one of them -----
R = np.random.default_rng(7)
HOT = np.array([[1.0, 0.97, 0.86], [1.0, 0.88, 0.50], [1.0, 0.70, 0.22], [1.0, 0.46, 0.09], [0.90, 0.24, 0.06], [0.55, 0.08, 0.06], [0.20, 0.02, 0.03]])


def tint(heat):
    x = np.clip(heat, 0, 0.9999) * 6
    i = x.astype(int)
    f = (x - i)[:, None]
    return HOT[i] * (1 - f) + HOT[np.minimum(i + 1, 6)] * f


def rows(p, size, axis, angle, color, alpha, pull=None):
    n = len(p)
    out = np.zeros((n, 15), np.float32)
    out[:, 0:3], out[:, 3], out[:, 4:7], out[:, 7], out[:, 8:11], out[:, 11] = p, size, axis, angle, color, alpha
    if pull is not None:
        out[:, 12:15] = pull
    return out[(size > 0.0004) & (alpha > 0.01)]


def ball(n):
    v = R.normal(size=(n, 3))
    return v / np.linalg.norm(v, axis=1)[:, None]


# The first sparks: what the wind of the wings carries ahead.
N0 = 70
_x, _y, _z = R.uniform(0, 1, N0), R.uniform(0, 1, N0), R.uniform(0, 1, N0)
_f, _s, _u = R.uniform(0, 1, N0), R.uniform(-1, 1, N0), R.uniform(0, 1, N0)
_g = (_x * 37.7 + _f * 61.3) % 1.0         # as good as drawn anew: how far out a spark starts has nothing to do with how fast it is
SP = dict(t=3.15 + 0.75 * _x, p=np.column_stack([-4.3 - 0.9 * _g, -1.5 + 2.8 * _y, -0.95 + 2.1 * _z]), v=np.column_stack([1.5 + 3.4 * _f ** 1.5, 0.25 * _s, 0.10 + 0.35 * _u]),
          s=R.uniform(0.008, 0.020, N0), a=ball(N0), w=R.uniform(1, 5, N0), q=R.uniform(0, 6.28, N0))

# What the wings lose on the way.
def emit(n, t0, t1, where, spread):
    tb = R.uniform(t0, t1, n)
    if where is crossing:
        # As many on every stretch of the way, however fast it flies.
        ts = np.linspace(t0, t1, 400); way = np.array([where(q)[0] for q in ts])
        tb = np.interp(R.uniform(way[0], min(way[-1], 8.5), n), way, ts)
    p = np.array([where(q) for q in tb]); v = np.array([(where(q + 0.01) - where(q - 0.01)) / 0.02 for q in tb])
    f = v / np.linalg.norm(v, axis=1)[:, None]
    l = np.cross([0, 0, 1.0], f); l /= np.linalg.norm(l, axis=1)[:, None]
    u = np.cross(f, l)
    k = np.array([phase(q) for q in tb])
    side = R.uniform(-1, 1, n) * spread
    wing = np.sin(np.radians(9 + 36 * np.sin(k)))
    p = p + l * side[:, None] + u * (np.abs(side) * wing + R.normal(0, 0.06, n))[:, None] - f * (0.15 + R.exponential(0.45, n))[:, None]
    return dict(t=tb, p=p, v=v * 0.055 + ball(n) * R.uniform(0.05, 0.42, n)[:, None] + np.array([0, 0, 0.10]), s=0.009 + 0.034 * R.uniform(0, 1, n) ** 3, a=ball(n), w=R.uniform(1, 7, n),
                q=R.uniform(0, 6.28, n), life=R.uniform(0.5, 1.0, n), far=np.linalg.norm(p, axis=1), d=R.uniform(0, 1, n))


emit(1500, 1.5, 4.0, lambda q: np.array([q, 0.0, 0.0]), 1.15)      # an earlier opening drew these numbers: spent, so that all that follows stays as it was
T2 = emit(3000, 3.56, 7.5, crossing, 1.15)


def spiral(p0, t, start, dur, swirl=1.0):
    """Falls towards the middle: ever faster, ever closer around it, ever flatter. Turns with the ring."""
    s = np.clip((t - start) / dur, 0, 0.9995)
    r0 = np.maximum(0.02, np.hypot(p0[:, 0], p0[:, 1]))
    a0 = np.arctan2(p0[:, 1], p0[:, 0])
    left = 1 - s
    r = r0 * left ** (2 / 3)
    a = a0 + swirl * 2.3 * dur * r0 ** -1.0 * np.log(left) - swirl * 0.8 * s * s
    return np.column_stack([r * np.cos(a), r * np.sin(a), p0[:, 2] * left ** 1.15]), s, r


def hang(e, t):
    """Where a lost ember is at a time while nothing pulls it."""
    age = np.maximum(0, t - e["t"])
    k = 1.5
    p = e["p"] + e["v"] * ((1 - np.exp(-k * age)) / k)[:, None]
    p[:, 2] += 0.045 * np.sin(age * 1.7 + e["q"]) * np.minimum(1, age)
    p[:, 0] += 0.035 * np.sin(age * 1.3 + 2 * e["q"]) * np.minimum(1, age)
    return p, age


def trail(e, t, pulled, size=None):
    p, age = hang(e, t)
    heat = 0.08 + 0.60 * (1 - np.exp(-age * 1.25 / e["life"])) + 0.08 * np.sin(t * 9 * e["life"] + e["q"])
    alpha = np.where(t >= e["t"], 1.0, 0.0)
    pull = np.zeros_like(p)
    s = e["s"].copy()
    if pulled and t > PULL:
        start = PULL + 0.10 * np.minimum(e["far"], 6) + 0.25 * e["d"]
        dur = 1.35 + 0.42 * np.minimum(e["far"], 9) + 0.9 * e["d"]
        base, _ = hang(e, np.minimum(t, start))
        q, u, r = spiral(base, t, start, dur)
        q0, _, _ = spiral(base, t - 0.03, start, dur)
        on = t > start
        p = np.where(on[:, None], q, p)
        pull = np.where(on[:, None], (q - q0) * 1.0, 0)
        long = np.linalg.norm(pull, axis=1)
        pull *= (np.minimum(long, 0.55) / np.maximum(long, 1e-6))[:, None]
        heat = np.where(on, heat * (1 - u ** 2) + 0.16 * u ** 2, heat)
        s = np.where(on, s * (1 - 0.55 * u), s)
        alpha = np.where(on, np.clip((r - 0.85) / 0.45, 0, 1), alpha)
    out = rows(p, s, e["a"], e["w"] * t + e["q"], tint(heat), alpha, pull)
    return near(t, out) if t > 8.6 else out


# More of them come from everywhere while it feeds.
N3 = 1700
FEED = dict(t=R.uniform(8.3, 12.5, N3), r=R.uniform(3.2, 9.5, N3), a=R.uniform(0, 6.283, N3), z=R.normal(0, 0.55, N3), s=0.006 + 0.020 * R.uniform(0, 1, N3) ** 4, ax=ball(N3), w=R.uniform(1, 8, N3))
FEED["p"] = np.column_stack([FEED["r"] * np.cos(FEED["a"]), FEED["r"] * np.sin(FEED["a"]), FEED["z"]])


def near(t, e, close=0.9):
    """Nothing flies into the lens."""
    if e is None:
        return None
    d = np.linalg.norm(e[:, 0:3] - camera(t)[0], axis=1)
    e[:, 3] *= np.clip((d - close) / 0.9, 0, 1)
    e[:, 12:15] *= np.clip((d - close) / 0.9, 0, 1)[:, None]
    return e[e[:, 3] > 0.0004]


def feed(t):
    dur = 0.9 + 0.24 * FEED["r"]
    rate = 1.0 + 0.9 * ramp(t, 11.0, 13.0)
    end = 13.0
    q, s, r = spiral(FEED["p"], t, FEED["t"], dur)
    q0, _, _ = spiral(FEED["p"], t - 0.03, FEED["t"], dur)
    pull = (q - q0)
    long = np.linalg.norm(pull, axis=1)
    pull *= (np.minimum(long * rate, 0.6) / np.maximum(long, 1e-6))[:, None]
    alive = (t > FEED["t"]) & (s < 0.99)
    heat = 0.80 - 0.62 * s ** 1.6 + 0.10 * np.sin(5 * FEED["a"])
    alpha = np.where(alive, np.clip(s * 9, 0, 1) * np.clip((r - 0.85) / 0.45, 0, 1), 0)
    return near(t, rows(q, FEED["s"], FEED["ax"], FEED["w"] * t, tint(heat), alpha, pull))


def swallow(t, e):
    """The collapse takes everything along that still circles around it: all of it falls into the shrinking hole."""
    if t <= FALL or e is None:
        return e
    k, before = (1 - ramp(a, FALL, FALL + 0.80) ** 2.2 for a in (t, t - 0.03))
    hole = 1 - ramp(t, FALL, FALL + 0.82) ** 2.6
    e[:, 12:15] = e[:, 12:15] * k + e[:, 0:3] * (k - before)
    long = np.linalg.norm(e[:, 12:15], axis=1)
    e[:, 12:15] *= (np.minimum(long, 0.6) / np.maximum(long, 1e-6))[:, None]
    e[:, 0:3] *= k
    e[:, 11] *= np.clip((np.linalg.norm(e[:, 0:3], axis=1) - 0.85 * hole) / (0.45 * hole + 0.03), 0, 1)
    return e[e[:, 11] > 0.01]


# The bang.
N4 = 2600
D4 = ball(N4); D4[:, 2] *= 0.8
BANG = dict(d=D4, v=1.2 + 10.5 * R.uniform(0, 1, N4) ** 1.7, s=0.010 + 0.052 * R.uniform(0, 1, N4) ** 4, a=ball(N4), w=R.uniform(2, 13, N4), k=R.uniform(0.75, 1.35, N4), c=R.uniform(0.6, 1.5, N4), q=R.uniform(0, 6.28, N4))


def bang(t, e=None, at=15.0, middle=(0, 0, 0), speed=1.0, cool=1.0):
    e = e or BANG
    age = t - at
    if age < 0:
        return None
    go = lambda a: e["d"] * (e.get("r0", 0.0) + speed * e["v"] * (1 - np.exp(-e["k"] * a)) / e["k"])[:, None] + np.asarray(middle, float)
    p = go(age)
    pull = p - go(max(0, age - 0.035))
    long = np.linalg.norm(pull, axis=1)
    pull *= (np.minimum(long, 0.35) / np.maximum(long, 1e-6))[:, None]
    heat = np.clip(0.02 + (0.60 * age * cool) * e["c"], 0, 0.74) + 0.05 * np.sin(t * 11 * e["c"] + e["q"])
    alpha = np.clip((2.3 / cool * e["c"] - age) / 0.7, 0, 1)
    return rows(p, e["s"] * np.clip(age * 14, 0.2, 1), e["a"], e["w"] * age / (1 + 0.5 * age) + e["q"], tint(np.clip(heat, 0, 0.99)), alpha, pull)


N5 = 620
a5 = R.uniform(0, 6.283, N5)
GUST = dict(d=np.column_stack([np.cos(a5), R.normal(-0.15, 0.35, N5), np.sin(a5)]), v=2.0 + 7.0 * R.uniform(0, 1, N5) ** 1.3, s=0.010 + 0.045 * R.uniform(0, 1, N5) ** 3, a=ball(N5), w=R.uniform(2, 12, N5),
            r0=R.uniform(0.75, 1.15, N5), k=R.uniform(1.2, 2.2, N5), c=R.uniform(0.7, 1.5, N5), q=R.uniform(0, 6.28, N5))

# What floats in the air afterwards.
N6 = 420
AIR = dict(p=np.column_stack([R.uniform(-4.5, 4.5, N6), R.uniform(-3.4, 2.5, N6), R.uniform(-3, 3, N6)]), v=R.uniform(0.10, 0.45, N6), s=0.006 + 0.020 * R.uniform(0, 1, N6) ** 3, a=ball(N6), w=R.uniform(0.5, 4, N6), q=R.uniform(0, 6.28, N6), h=R.uniform(0.15, 0.7, N6))


def air(t, much):
    p = AIR["p"].copy()
    p[:, 2] = (p[:, 2] + AIR["v"] * t + 3) % 6 - 3
    p[:, 0] += 0.12 * np.sin(t * 0.8 + AIR["q"])
    alpha = np.clip(3 - np.abs(p[:, 2]), 0, 1) * much * (0.55 + 0.45 * np.sin(t * 5 + 3 * AIR["q"]))
    # Nothing floats in front of the phoenix.
    alpha *= np.where(p[:, 1] < 0.4, np.clip((np.abs(p[:, 0]) - 0.75) / 0.35, 0, 1), 1)
    return rows(p, AIR["s"], AIR["a"], AIR["w"] * t + AIR["q"], tint(AIR["h"]), alpha)


def halo(t):
    """The ring of golden beads around the pet, as in 4.3."""
    n = 22
    show = ease_out(t, DROP + 0.25, DROP + 0.85, 3) * (1 - ss(t, LEAVE - 0.15, LEAVE + 0.2))
    if show <= 0:
        return None
    a = np.arange(n) / n * 2 * np.pi + t * 0.7
    r = 0.50 * show * (1 + 0.025 * np.sin(t * 5 + np.arange(n) * 1.7))
    p = np.column_stack([r * np.cos(a), np.full(n, PET[1]) + 0.05 * np.sin(a * 2 + t), PET[2] + r * np.sin(a)])
    big = 0.021 + 0.013 * (np.arange(n) % 2)
    return rows(p, big * show, np.tile([0.3, 1, 0.2], (n, 1)), t * 2 + np.arange(n), tint(np.where(np.arange(n) % 2, 0.18, 0.36)), np.ones(n))


PET = (0.0, -0.95, -0.22)


def pet(t):
    show = clamp(1 - np.exp(-7 * (t - DROP)) * np.cos(11 * (t - DROP))) if t > DROP else 0.0
    show *= 1 - ss(t, LEAVE - 0.05, LEAVE + 0.3)
    if show <= 0.01:
        return []
    b = Boxes()
    r = 0.190
    b.add(np.zeros(3), np.array([r, 0, 0]), np.array([0, r, 0]), np.array([0, 0, r]), 0.4, 0.4, 4)
    # It comes out spinning and then sways, so that its face stays in sight.
    turn = 0.55 * np.sin(1.25 * (t - DROP - 1.3)) + 10.0 * np.exp(-3.0 * (t - DROP))
    m = np.eye(4)
    m[:3, :3] = rot(np.array([1.0, 0, 0]), 0.24) @ rot(np.array([0, 0, 1.0]), turn) * show
    m[:3, 3] = (PET[0], PET[1], PET[2] + 0.03 * np.sin(t * 2.1))
    return [(b.array(), m, 2.0, (0, 0, 0))]


# The gust of the opening wings starts behind the phoenix as the camera sees it, so that it opens around it evenly.
_p = bird(WINGS + 0.12)[0]
BEHIND = _p + 0.75 * unit(_p - camera(WINGS + 0.12)[0]) + np.array([0, 0, 0.04])


def embers(t):
    parts = []
    if 3.1 < t < 7.4:
        # The wind of the wings comes first and blows a few sparks in from the left.
        age = np.maximum(0, t - SP["t"])
        p = SP["p"] + SP["v"] * ((1 - np.exp(-1.15 * age)) / 1.15)[:, None] + np.column_stack([0 * age, 0 * age, 0.05 * np.sin(2.1 * age + SP["q"])])
        parts.append(rows(p, SP["s"], SP["a"], SP["w"] * t + SP["q"], tint(0.30 + 0.16 * age / (0.6 + age) + 0.08 * np.sin(t * 7 + SP["q"])), np.clip(age * 9, 0, 1) * np.clip((3.4 - age) / 1.4, 0, 1)))
    if 3.5 <= t < 13.2:
        parts.append(trail(T2, t, True))
    if 8.3 < t < FALL + 0.82:
        parts.append(swallow(t, feed(t)))
    if t > 15.0:
        parts.append(near(t, bang(t), 0.7))
    if t > WINGS:
        parts.append(bang(t, GUST, WINGS, BEHIND, 1.0, 1.15))
    if t > 16.4:
        parts.append(air(t, ss(t, 16.4, 19.0) * (1 - ss(t, 27.2, 28.3))))
    if t > DROP:
        parts.append(halo(t))
    if t > LEAVE:
        parts.append(bang(t, GUST, LEAVE + 0.04, (0, 0.5, -0.35), 0.7, 1.3))
    parts = [p for p in parts if p is not None and len(p)]
    return np.vstack(parts) if parts else None


# ----- The light -----
def look(t, stage=4):
    k = Look(stage=stage)
    low = (0.5, -0.12, 1.0, 0.62)      # the glow from below, as in 4.3
    if t < 7.0:
        # Black until the light of the phoenix reaches the edge of the picture; it swells with every stroke.
        k.glows = [(*low, 0.30, 0.045, 0.02, 0.75 * ss(t, 3.4, 5.0))]
        b = bird(t)
        if b:
            x, y = project(t, b[0])
            r = min(1.5, 2.6 / max(0.6, np.linalg.norm(b[0] - camera(t)[0])))
            k.glows.append((x, y, r, r, 0.42, 0.15, 0.03, (0.44 + 0.20 * stroke(t)) * ss(t, 3.0, 3.6)))
        k.aura = 0.85
        k.flare = 0.4
        k.black = 1 - ss(t, 2.5, 3.1)      # not even the grain of the film
    elif t < 13.0:
        k.glows = [(*low, 0.30, 0.045, 0.02, 0.75 * (1 - ss(t, 7.2, 8.6)))]
        size = 0.0
        if t > OPEN:
            u = t - OPEN
            size = 0.27 * (1 - np.exp(-4.2 * u) * np.cos(7.5 * u)) * (1 + 0.20 * ss(t, 11.0, 13.0)) * (1 + 0.012 * np.sin(t * 23))
        fire = bump(t, RING + 0.05, 0.03, 0.26)            # the ring catches fire at one stroke
        ring = (1 - np.exp(-9.0 * max(0.0, t - RING + 0.015))) * (1 + 0.5 * fire)
        k.hole = (size, ring, 0.55 * fire + 0.10 * ss(t, 9.5, 11) + 0.75 * ramp(t, 11.2, 13.0) ** 1.5, ss(t, 11.05, 12.2) * 0.95) if size > 0.004 else None
        if 7.4 < t < 9.2:
            g = 0.5 * bump(t, OPEN, 0.5, 0.25)
            k.glows += [(0.5, 0.5, 0.7, 0.7, 0.55, 0.16, 0.03, g), (0.5, 0.5, 0.10, 0.10, 1.0, 0.75, 0.4, g * 1.6)]
            k.glows += [(0.5, 0.5, 1.2, 0.9, 0.62, 0.17, 0.035, 0.75 * fire)] if t > OPEN else []
        k.bloom = 0.42 + 0.2 * ramp(t, 11.5, 13.0) + 0.35 * (fire if t > OPEN else 0)
        k.flare = 0.5
        k.shock = (0.5, 0.5, 1.5 * ramp(t, RING, RING + 0.9), 0.8 * (1 - ramp(t, RING, RING + 0.9))) if RING < t < RING + 0.9 else None
    elif t < 15.0:
        u = ramp(t, 13.0, 13.82)
        size = 0.33 * (1 - u ** 2.6)
        k.hole = (size, 1.0 + 0.0 * u, 0.75 + 0.6 * u, 0.9 * (1 - u) ** 0.5) if size > 0.01 else None
        k.bloom = 0.55
        g = bump(t, 13.84, 0.22, 0.10) * 1.3
        beat = bump(t, 14.0, 0.04, 0.16) + bump(t, 14.5, 0.04, 0.16)
        dot = ss(t, 13.7, 13.84) * (0.35 + 0.65 * beat)
        k.glows = [(0.5, 0.5, 1.1, 1.1, 1.0, 0.45, 0.13, 0.75 * g), (0.5, 0.5, 0.55 * dot + 0.02, 0.55 * dot + 0.02, 0.8, 0.30, 0.07, 0.8 * dot), (0.5, 0.5, 0.05, 0.05, 1.0, 0.96, 0.86, 2.5 * dot)]
        k.shock = (0.5, 0.5, 1.1 * (1 - u), 0.7 * u) if 0.02 < u < 1 else None
        k.flare = 0.5 + 1.0 * bump(t, 13.84, 0.1, 0.12)
    else:
        age = t - 15.0
        radius = 0.35 + 2.7 * (1 - np.exp(-1.5 * age))
        light = np.exp(-0.95 * age) * (1 - ss(t, 17.4, 18.4))
        k.cloud = (radius, light)
        k.white = 1.25 * np.exp(-age * 7.5) + 0.30 * bump(t, WINGS, 0.04, 0.12)
        k.shock = (0.5, 0.5, 2.0 * ramp(t, 15.0, 15.9), 1.0 * (1 - ramp(t, 15.0, 15.9))) if t < 15.9 else (0.5, 0.52, 0.42 + 1.5 * ramp(t, WINGS, WINGS + 0.75), 0.8 * (1 - ramp(t, WINGS, WINGS + 0.75))) if WINGS < t < WINGS + 0.75 else None
        k.bloom = 0.50 - 0.18 * ss(t, 16.0, 17.0)
        k.heat = 0.75 * (1 - ss(t, 16.6, 18.5)) + 0.5 * bump(t, WINGS, 0.06, 0.25)
        k.flare = 0.6
        warm = ss(t, 16.2, 18.4)
        out = 1 - ss(t, LEAVE + 0.1, LEAVE + 1.1)
        pulse = 1 + 0.06 * np.sin(t * 3.1)
        burst = 1.1 * bump(t, WINGS + 0.02, 0.05, 0.30)
        k.glows = [(0.5, 0.60, 1.05 * pulse, 0.95 * pulse, 0.46, 0.105, 0.022, (0.55 * warm + burst) * out), (0.5, 0.62, 0.42 * pulse, 0.42 * pulse, 0.80, 0.30 - 0.12 * min(1, burst), 0.07 - 0.03 * min(1, burst), (0.30 * warm + 0.42 * burst) * out), (*low, 0.30, 0.045, 0.02, 0.8 * warm * out)]
        k.rim = ((0.0, 0.85, 0.5), (0.95, 0.42, 0.12))
        k.key = ((0.30, -0.75, 0.62), (0.46, 0.42, 0.36))
        k.glow = 0.46
        k.low = (0.42, 0.10, 0.03)
        k.scatter = 2.7
        k.shafts = 0.55 * ss(t, WINGS - 0.05, WINGS + 0.2) * (1 - 0.45 * ss(t, 19.2, 20.4)) * out
        k.shaft_at = (0.5, 0.58)
        k.shaft_clear = 0.75
        k.aura = 0.9 * ss(t, 16.6, 18.2)
        k.black = ss(t, 27.7, 28.4)
        k.exposure = 0.05 + 1.1 * np.exp(-age * 11)      # the flash burns the film out to its corners
    return k


ASPECT = 16 / 9


def project(t, p):
    eye, to, fov, roll = camera(t)
    q = perspective(fov, ASPECT) @ look_at(eye, to, roll=roll) @ np.append(p, 1)
    return (q[0] / q[3] * 0.5 + 0.5, q[1] / q[3] * 0.5 + 0.5) if q[3] > 0.01 else (0.5, 0.5)


def shutter(t):
    """How long the shutter stays open and how many pictures it takes."""
    fast = max(ss(t, 6.55, 6.8) * (t < 7.0), bump(t, WINGS, 0.08, 0.2), bump(t, LEAVE + 0.3, 0.25, 0.5))
    return (0.028 * fast, 5) if fast > 0.12 else (0.0, 1)


def moment(t, grade):
    eye, to, fov, roll = camera(t)
    birds, props = [], pet(t)
    b = bird(t)
    if b:
        p, fwd, bank, pose, grow = b
        up = (0, 0, 1) if abs(fwd[2]) < 0.95 else (0, 1, 0)
        birds.append((phoenix(pose, grade), frame(p, fwd, up, 1.0, bank), grow, (0.05, 0, 0.0)))
    return (eye, to, fov, roll), birds, embers(t), props


def picture(studio, t, grade="B", stage=4, blur=True):
    open_, n = shutter(t) if blur and stage >= 2 else (0, 1)
    side = [0, 4.0, 7.0, NEAR, FALL, NOVA, BIRTH]
    cut = max(s for s in side if s <= t + 1e-6)
    ts = [max(cut, t - open_ * i / max(1, n - 1)) for i in range(n)][::-1]
    k = look(t, stage)
    b = bird(t)
    if b:
        p, fwd = b[0], b[1]
        v = (bird(t)[0] - (bird(t - 0.02) or b)[0]) / 0.02
        eye, to, fov, roll = camera(t)
        view = look_at(eye, to, roll=roll)[:3, :3]
        s = view @ v
        speed = np.hypot(s[0], s[1])
        way = np.array([-s[0], -s[1] + 1.6])       # against the flight, and always a little upwards
        k.aura_dir = float(np.arctan2(way[1], way[0]))
        far = max(0.5, -(look_at(eye, to, roll=roll) @ np.append(p, 1))[2])
        size = 1 / (2 * np.tan(np.radians(fov) / 2) * far)
        k.aura_reach = float(np.clip(0.40 * size * (0.75 + 0.05 * min(speed, 8)), 0.015, 0.34))
    return studio.shot([moment(q, grade) for q in ts], k, t, pixel=GRADES[grade].pixel)


def game(t):
    """How much of the game's picture is left before the film begins: it turns black first of all."""
    return 1 - ss(t, 0.1, 0.8)
