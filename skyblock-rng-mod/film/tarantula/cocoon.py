"""Draft of the Tarantula Broodfather film "Kokon": cocoon.py <width> <folder> <i> <n> renders every n-th picture, starting with the i-th.
cocoon.py <width> <folder> at 1.6,2.4 renders single moments."""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from studio import Studio, box, unit

FPS, END = 30, 11.4
EYES, DOWN, HIT, CURL, HANG, SNAPS, BURST, NAME = 0.5, 2.0, 3.7, 3.9, 5.0, (6.0, 6.7, 7.25, 7.6, 7.85), 8.1, 8.9
SILK, WARM = np.array([0.80, 0.77, 0.86]), np.array([1.0, 0.46, 0.13])
X, Y, Z = np.eye(3)


def clamp(x): return min(1.0, max(0.0, x))
def ss(t, a, b): u = clamp((t - a) / (b - a)); return u * u * (3 - 2 * u)
def out(t, a, b, k=3): return 1 - (1 - clamp((t - a) / (b - a))) ** k
def mix(a, b, u): return np.asarray(a, float) * (1 - u) + np.asarray(b, float) * u
def spring(t, speed=9.0, soft=2.6): return 0.0 if t <= 0 else 1 - np.exp(-soft * t) * np.cos(speed * t)
def turn(axis, a):
    x, y, z = unit(axis); c, s, k = np.cos(a), np.sin(a), 1 - np.cos(a)
    return np.array([[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]])


def beam(a, b, thick, col, emi=0.0, px=8.0, seed=0.0, flat=1.0):
    a, b = np.asarray(a, float), np.asarray(b, float); d = b - a; n = unit(d)
    s = unit(np.cross(n, Z if abs(n[2]) < 0.9 else X)); u = np.cross(s, n)
    return box((a + b) / 2, s * thick, d / 2, u * thick * flat, col, emi, px, seed)


def cave():
    r = np.random.default_rng(4); b = []
    for x in range(-11, 12):
        for y in range(-7, 12):
            d = np.hypot(x, y - 1); h = r.random() * 0.45 + max(0, d - 7) * 0.5
            c = mix((0.21, 0.19, 0.30), (0.33, 0.30, 0.43), r.random())
            b.append(box((x, y, h / 2 - 0.9), X * .5, Y * .5, Z * (h / 2 + .5), c, seed=r.random()))
    for a in np.arange(0.02, 0.98, 0.0165):
        for z in np.arange(0, 13, 1.35):
            w = np.pi * a; d = 10.5 + r.random() * 1.8 - z * 0.18 - 1.6 * (r.random() < 0.13)
            p = np.array([np.cos(w) * d, 1 + np.sin(w) * d * 0.92, z]); m = turn(Z, w + r.normal() * 0.12)
            c = mix((0.15, 0.13, 0.23), (0.27, 0.24, 0.37), r.random())
            b.append(box(p, m[:, 0] * .8, m[:, 1] * .5, Z * .78, c, seed=r.random()))
    for _ in range(26):                                            # stalactites
        w, d = r.random() * np.pi, 4.5 + r.random() * 5.5; p = np.array([np.cos(w) * d, 1 + np.sin(w) * d, 11.5]); s = 0.6 + r.random() * 0.5
        for k in range(5): b.append(box(p - Z * k * 1.15, X * s * (1 - k * .19), Y * s * (1 - k * .19), Z * .6, (0.20, 0.18, 0.29), seed=r.random()))
    hub = np.array([0.4, 6.6, 5.2]); spokes = [hub + np.array([np.cos(a) * (6.6 + r.random()), 1.0 * abs(np.cos(a)), np.sin(a) * (4.7 + r.random())]) for a in np.arange(0, 2 * np.pi, np.pi / 8)]
    for p in spokes: b.append(beam(hub, p, .022, SILK * .9, px=0))
    for ring in np.linspace(.14, .92, 9):
        for i, p in enumerate(spokes):
            q = spokes[(i + 1) % len(spokes)]; b.append(beam(mix(hub, p, ring), mix(hub, q, ring * .985), .014, SILK * .8, px=0))
    for _ in range(16):                                            # loose threads across the cave
        a, c = r.random(2) * np.pi; p, q = [np.array([np.cos(w) * 9.5, 1 + np.sin(w) * 8.5, 1 + r.random() * 9]) for w in (a, c)]
        b.append(beam(p, q, .014, SILK * .6, px=0))
    for p, s in (((-5.4, 4.6, 6.2), .55), ((5.6, 5.4, 5.4), .75), ((-3.6, 7.0, 7.4), .5), ((7.0, 3.2, 7.2), .5), ((3.4, 7.2, 7.9), .45)):   # old catches
        p = np.array(p); b += shell(p, s, 0, 0.0, 0.0, rings=7, seed=int(s * 100)); b.append(beam(p + Z * s * 1.4, p + Z * 9, .02, SILK * .7, px=0))
    return b


def shell(at, size, t, glow, shake, rings=13, seed=1, live=False, tilt=0.0):
    """The cocoon out of wound bands. Alive, its bands snap one after the other and fly off when it bursts."""
    r = np.random.default_rng(seed); b = []; m = turn(Y, tilt) @ turn(X, shake)
    for i in range(rings):
        v = (i + .5) / rings * np.pi; wide, high = np.sin(v) ** .8 * .74, np.cos(v) * 1.22; n = max(5, int(round(16 * np.sin(v) ** .7))) if rings > 9 else 8
        lean = (.16 if i % 2 else -.13) + r.normal() * .05; band = [2, 0, 3, 1, 4][(i * 7 // 3) % 5]
        for k in range(n):
            a = 2 * np.pi * (k + .5 * (i % 2)) / n; h = r.random(4); d = np.array([np.cos(a), np.sin(a), 0]); s = np.array([-np.sin(a), np.cos(a), 0])
            p = d * wide + Z * (high + lean * np.sin(a * 1.0 + i)); up = unit(Z * 1.0 - d * np.cos(v) * .9); nor = np.cross(s, up)
            size_s, size_u = max(.05, wide * np.pi / n * (1.06 + .1 * h[0])), 1.22 / rings * (1.0 + .5 * h[1]); spin = np.eye(3); fly = np.zeros(3); shine = glow * (.08 + .20 * h[2] ** 2)
            if live:
                gone = t - SNAPS[band] - .05 * k / n; every = h[3] < .52
                if gone > 0 and every:                              # this band has snapped
                    fly = (d * (2.4 + 2 * h[0]) + s * (1.5 - 3 * h[1]) + Z * (1.8 * h[2])) * gone - Z * 4.9 * gone ** 2; spin = turn(s * (h[0] - .5) + d * h[1] + Z * .1, gone * 11); shine = 0
                elif t > BURST:
                    g = t - BURST; fly = (d * (4.5 + 5 * h[0]) * (1 if d[1] > -.3 else .55) + s * (h[1] - .5) * 4 + Z * (high * 2.6 + 1.5)) * g - Z * 4.9 * g ** 2; spin = turn(s + d * (h[2] - .5), g * (8 + 9 * h[1])); shine = glow * .25 * np.exp(-g * 3)
            q = at + m @ (p * size + fly); q[2] = max(q[2], -.12 + .05 * h[1]); w = m @ spin
            shade = SILK * (.72 + .36 * h[0]); hot = mix(shade * .0 + WARM, (1, .8, .55), .25 * clamp(glow - 1))
            b.append(box(q, w @ s * size_s * size, w @ nor * .035 * size, w @ up * size_u * size, mix(shade, hot, min(.8, shine)), shine * .55, 11, h[3]))
    return b


def spider(at, m, curl, legs, dead, t):
    """Its head looks along m's y, its back along m's z."""
    b = []; F = lambda p, h, c, e=0.0, a=np.eye(3), px=9: b.append(box(at + m @ np.asarray(p, float), m @ a[:, 0] * h[0], m @ a[:, 1] * h[1], m @ a[:, 2] * h[2], c, e, px, len(b) * .137))
    fur, dark, red = (0.105, 0.075, 0.095), (0.055, 0.042, 0.060), (0.52, 0.045, 0.055)
    F((0, .15, 0), (.46, .42, .34), fur); F((0, .95, .05), (.52, .46, .42), fur); F((0, .85, .48), (.36, .28, .06), dark)
    F((0, -.95, .22), (.80, .82, .62), fur); F((0, -.95, .22), (.66, .95, .50), dark); F((0, -1.0, .22), (.90, .56, .46), dark); F((0, -.95, .82), (.52, .60, .12), fur)
    for x, y, w, h in ((0, -.45, .10, .16), (0, -.85, .24, .10), (0, -1.12, .12, .18), (0, -1.42, .20, .08), (-.24, -.98, .07, .08), (.24, -.98, .07, .08)): F((x, y, .945), (w, h, .02), red, .10)
    lit = 0 if dead > .5 else 2.6 * (1 - dead) + 4.5 * np.exp(-((t - 2.95) / .16) ** 2)
    for x, z, s in ((.13, .10, .085), (.36, .12, .075), (.24, .30, .055), (.42, .30, .045)):
        for g in (-1, 1): F((g * x, 1.42, z), (s, .03, s), (1.0, .035, .03), .12 + lit * .55, px=0)
    bite = .25 * np.sin(t * 9) * (1 - dead) + .15
    for g in (-1, 1):
        F((g * .22, 1.42, -.30), (.13, .16, .17), dark); a = turn(Z, g * bite); F((g * .22, 1.52, -.56), (.055, .06, .20), (.62, .55, .50), a=a)
        for i in range(4):
            side = turn(Z, -g * (np.radians([52, 20, -14, -46][i]))); wave = .10 * np.sin(t * 7 + i * 1.9 + g) * legs
            lift, knee, foot = mix(.72 + wave, 1.25, curl), mix(1.45 + wave, 2.35, curl), mix(.75, 2.0, curl)
            p = np.array([g * .40, .42 - i * .26, .02]); d = side @ (X * g); q = p
            for long, ang, thick in ((1.05, lift, .115), (1.35, lift - knee, .088), (1.0, lift - knee - foot * .55, .055)):
                e = q + (d * np.cos(ang) + Z * np.sin(ang)) * long * (1 - .18 * curl); b.append(beam(at + m @ q, at + m @ e, thick, fur if thick > .1 else dark, px=9, seed=i * .2 + thick)); q = e
    return b


def eyeball():
    """The Primordial Eye out of little cubes."""
    n, b = 7, []; r = np.random.default_rng(2)
    for x in range(-n, n + 1):
        for y in range(-n, n + 1):
            for z in range(-n, n + 1):
                d = np.sqrt(x * x + y * y + z * z)
                if not n - 1.3 < d <= n + .2: continue
                f = np.hypot(x, z); front = y < 0
                if front and f < 4.4 and abs(x) < .9 and abs(z) < 3.6: c, e = (.02, .01, .02), 0
                elif front and f < 2.4: c, e = (1.0, .55, .14), 1.3
                elif front and f < 4.4: c, e = (.92, .14, .07), .8
                elif front and f < 5.3: c, e = (.22, .02, .05), 0
                else: c, e = mix((.70, .58, .66), (.50, .05, .10), .8 * (r.random() < .22 + .3 * (y > 3))), 0
                b.append((x, y, z, c, e))
    return b


CAVE, EYE = np.array(cave()), eyeball()
R = np.random.default_rng(8)
WATCH = [(np.array([np.cos(a) * d, 1 + np.sin(a) * d * .9, z]), EYES + (.0 if k < 1 else .35 + 1.15 * (k / 26) ** .8), s) for k, (a, d, z, s) in enumerate(
    zip([1.9, .75, 2.45, 1.2, .42, 2.8, 1.62, 2.15, 1.0] + list(R.uniform(.3, 2.85, 18)), [7.4, 7.2, 7.4, 8, 7, 7, 8, 7.8, 8] + list(R.uniform(6.8, 8.4, 18)), [1.3, 2.6, 3.4, .8, 1.4, 1.5, 4.6, 5.9, 5.3] + list(R.uniform(.5, 7.5, 18)), R.uniform(.7, 1.5, 27)))]


def scene(t):
    b = [CAVE]; more = []; tt = t - .16 * ss(t, HIT, HIT + .16) if t < CURL + 2 else t   # the blow stops everything for a moment
    for k, (p, on, s) in enumerate(WATCH):
        if t < on or t > HIT + .25 + .02 * k: continue
        to = unit(np.array([0, -8, 2.2]) - p); side = unit(np.cross(to, Z)); up = np.cross(side, to); lid = min(1, (t - on) / .07) * (0.08 if (t * .7 + k * .37) % 1.6 < .06 else 1)
        for x, z, h in ((.10, 0, .050), (.26, .03, .042), (.17, .13, .030), (.32, .14, .024)):
            for g in (-1, 1): more.append(box(p + (side * g * x + up * z) * s, side * h * s, to * .02, up * h * s * lid, (1.0, .04, .03), 1.9, 0))
    core = np.array([0, 0, 3.0]); glow = 0.0; flash = 0.0; white = 0.0; rays = 0.0; shake = 0.0
    if t < BURST:                                                  # the spider
        z = 12.5 - 8.9 * spring(tt - DOWN, 5.2, 3.0) if t > DOWN else 13
        fall = max(0, tt - CURL - .12); curl = ss(tt, HIT + .12, CURL + .45); dead = ss(t, HIT, HIT + .3)
        m = turn(X, np.radians(-122)) @ turn(Z, np.pi) ; m = np.stack([X, unit([0, -.74, -.67]), unit([0, -.67, .74])], 1); m[:, 0] = np.cross(m[:, 1], m[:, 2])
        sway = turn(Z, .10 * np.sin(tt * 1.7)) @ turn(Y, .05 * np.sin(tt * 2.3)); m = sway @ m
        rear = .22 * np.exp(-((tt - 3.35) / .3) ** 2); at = np.array([0, .5 * ss(t, HIT, HIT + .3) - rear * 1.5, z + rear]); m = turn(X, -rear) @ m
        if fall > 0: at[2] = max(.55, z - 7.5 * fall ** 2); at[:2] += np.array([2.6, 2.6]) * min(fall, .75); m = turn(X, 2.2 * min(fall, .64)) @ turn(Y, 1.4 * min(fall, .64)) @ m
        tail = at + m @ np.array([0, -1.85, .25]); more += spider(at, m, curl, 1 - curl, dead, tt)
        if fall <= 0: more.append(beam(tail, (0, .4, 14), .035, SILK, px=0))
        else: more.append(beam((.2 * np.sin(fall * 20), .4, min(13, 5.5 + 14 * fall)), (0, .4, 14), .03, SILK, px=0))
    s = t - HIT
    if -.05 < s < .42:                                             # the blow: a cut through the dark
        for k in range(46):
            u = k / 45; head = clamp((s + .05) / .10); w = np.exp(-((u - head) / .45) ** 2) * (u <= head) * (1 - ss(s, .10, .42)); a = mix(2.55, .35, u)
            if w > .02: p = np.array([np.cos(a) * 3.3, -2.0, 1.55 + np.sin(a) * 3.1 - u * 1.4]); d = np.array([np.sin(a) * 3.3, 0, -np.cos(a) * 3.1 - 1.4]); more.append(box(p, unit(d) * .11, Y * .02, np.cross(unit(d), Y) * .15 * w, (.62, .80, 1.0), 3.4 * w, 0))
        flash += .8 * np.exp(-((s - .03) / .07) ** 2); white += .30 * np.exp(-((s - .04) / .035) ** 2); shake += .30 * np.exp(-max(0, s) * 7) * (s > 0)
    if 0 < s < 1.6:
        r = np.random.default_rng(5)
        for k in range(90):
            v = r.normal(size=3) * (2.6, 1.8, 2.4) + (1.2, -1.5, 1.2); g = max(0, s - .14); p = np.array([0, -.6, 3.3]) + r.normal(size=3) * .25 + v * g - Z * 4.9 * g ** 2; h = .03 + .06 * r.random()
            if p[2] > -.2: more.append(box(p, X * h, Y * h, Z * h, (.34, .02, .10) if k % 3 else (.10, .07, .09), .15, 0))
    if HANG - .3 < t:                                              # the cocoon
        z = 9.5 - 6.4 * spring(t - HANG, 5.0, 3.0); jolt = tilt = 0.0; glow = .35 * ss(t, HANG + .3, SNAPS[0])
        for k, at in enumerate(SNAPS):
            g = t - at
            if g > 0: jolt += (.16 + .03 * k) * np.exp(-3.2 * g) * np.sin(19 * g + k); tilt += (.13 + .03 * k) * np.exp(-2.8 * g) * np.cos(15 * g + 2 * k) * min(1, g * 20); glow += .34 * out(t, at, at + .12) + .7 * np.exp(-g * 9); shake += .035 * np.exp(-g * 10)
        knock = [np.exp(-((t - a + .16) / .06) ** 2) for a in SNAPS]; tilt += .07 * sum(knock) * np.sin(t * 60)
        c = np.array([0, 0, z]); g = t - BURST; core = c.copy()
        if g > 0: glow = 6.5 * np.exp(-g * 5.0) + 1.0; white += .92 * np.exp(-(g / .10) ** 2) ; shake += .22 * np.exp(-g * 6)
        elif g > -.12: white += .92 * ss(g, -.10, 0)
        more += shell(c, 1.0, t, min(glow, 3.2), jolt, live=True, tilt=tilt)
        top = c + turn(Y, tilt) @ Z * 1.2
        if g < 0:
            more.append(beam(top, (0, 0, 14), .04, SILK, px=0))
            for k in range(3): more.append(beam(c + Z * (.95 + .1 * k), top + Z * (.5 + .35 * k), .03, SILK, px=0))
            puff = 1 + .10 * np.sin(t * 7) * ss(t, HANG + 1, BURST); r = np.random.default_rng(3)
            for i in range(7):
                v = (i + .5) / 7 * np.pi; wd, hh = np.sin(v) * .50 * puff, np.cos(v) * .92 * puff
                more.append(box(c + turn(Y, tilt) @ Z * hh, X * wd, Y * wd, Z * .15, mix(WARM, (1, .78, .5), clamp(glow - .6)), .10 + .85 * glow, 0))
        else: more.append(beam(c + Z * (1.4 + 5 * g), (0, 0, 14), .035, SILK, px=0))
        rays = .45 * clamp(glow) + .5 * clamp(glow - 1) * (1 if g < .6 else np.exp(-(g - .6) * 2) * .7 + .3)
    if t > BURST:                                                  # the drop
        g = t - BURST; at = np.array([0, -.5, 2.55 + .75 * np.exp(-3.4 * g) * np.cos(6.5 * g) + .05 * np.sin(t * 2.4)]); core = at + (0, .9, 0)
        grow = .115 * (1 + .7 * np.exp(-5 * g)) * out(t, BURST, BURST + .15); a = 2 * np.pi * 2 * (1 - out(t, BURST, BURST + 1.5, 3)) + .16 * np.sin(t * 1.3); m = turn(Z, a)
        for x, y, z, c, e in EYE: more.append(box(at + m @ np.array([x, y, z]) * grow, m[:, 0] * grow * .5, m[:, 1] * grow * .5, Z * grow * .5, c, e, 0))
        r = np.random.default_rng(12)
        for k in range(70):                                        # threads of silk that drift down
            p = np.array([r.uniform(-4, 4), r.uniform(-2, 4), 0]); z = 7 - (g * r.uniform(.5, 1.3) + r.random() * 7) % 7; w = turn(r.normal(size=3), g * 3 + k); p[2] = z; p[0] += .25 * np.sin(g * 2 + k)
            if g > .3: more.append(box(p, w[:, 0] * .10, w[:, 1] * .012, w[:, 2] * .012, WARM if k % 2 else SILK, .7 * ss(g, .3, .9), 0))
    # the camera
    if t < HIT: eye, to, fov = mix((-.7, -11.2, 1.7), (0, -7.7, 2.2), ss(t, 0, 3.4)), mix((0, 0, 2.6), (0, 0, 3.5), ss(t, 1.4, 2.6)), 50 - 5 * ss(t, 3.0, HIT)
    elif t < HANG: u = ss(t, CURL, HANG); eye, to, fov = mix((0, -7.7, 2.2), (-1.7, -7.2, 1.7), u), mix((0, 0, 3.5), (0, 0, 3.3), u) - Z * 1.7 * np.sin(np.pi * u) , 45 + 4 * np.exp(-(t - HIT) * 5)
    elif t < BURST: u = ss(t, HANG, BURST); eye, to, fov = mix((-1.7, -7.2, 1.7), (1.0, -5.3, 2.6), u), mix((0, 0, 3.3), (0, 0, 3.15), u), 45 - 6 * u
    else: u = out(t, BURST, BURST + 1.4); eye, to, fov = mix((1.0, -5.3, 2.6), (0, -6.6, 2.5), u) + X * .5 * np.sin((t - BURST) * .5), mix((0, 0, 3.15), (0, -.5, 2.25), u), 39 + 6 * u
    n = np.random.default_rng(int(t * 60)).normal(size=6) * shake; eye, to = eye + n[:3] * .35, to + n[3:] * .5
    moon = np.array([.62, .68, 1.15]) * 6.5 * (ss(t, 1.5, 2.6) * .85 + .15 * ss(t, .3, 1.2)) * (1 - .72 * ss(t, HANG - .4, HANG + .5) + .30 * ss(t, BURST, BURST + 1)) * (1 - .3 * ss(t, BURST - .1, BURST))
    fade = ss(t, 0, .5) * (1 - ss(t, END - .4, END - .05))
    return dict(boxes=np.concatenate([CAVE, np.array(more)]) if more else CAVE, eye=eye, to=to, fov=fov, roll=n[0] * .06, t=t, lamp=np.array([-1.8, -2.2, 15.5]), aim=np.array([.1, .6, 2.0]), moon=moon,
                core=core, glow=WARM * min(glow, 4) * 1.5, flash=np.array([.7, .85, 1.2]) * flash, rays=rays, white=clamp(white), fade=fade)


F = os.environ.get("FONTS", "fonts")
def titles(im, t):
    """What the drop is called, letter by letter."""
    w, h = im.size; layer = Image.new("RGBA", im.size, (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
    for text, y, size, col, at in (("RNGESUS INCARNATE DROP!", .735, .052, (255, 200, 40), NAME), ("Primordial Eye", .795, .098, (255, 214, 170), NAME + .15), ("Slayer · Tarantula Broodfather", .915, .036, (205, 195, 220), NAME + .6)):
        if t < at: continue
        f = ImageFont.truetype(os.path.join(F, "pixelify-sans-latin-%d-normal.woff" % (700 if size > .04 else 500)), int(size * h)); x = (w - f.getlength(text)) / 2
        for i, ch in enumerate(text):
            a = clamp((t - at - i * .022) / .12) * (1 - ss(t, END - .5, END - .1)); lift = (1 - a) * size * h * .4; px = x + f.getlength(text[:i])
            d.text((px + h * .004, y * h + h * .004 - lift), ch, font=f, fill=(20, 6, 16, int(220 * a))); d.text((px, y * h - lift), ch, font=f, fill=col + (int(255 * a),))
    d.text((w * .015, h * .02), "ENTWURF", font=ImageFont.truetype(os.path.join(F, "pixelify-sans-latin-500-normal.woff"), int(h * .032)), fill=(255, 255, 255, 90))
    return Image.alpha_composite(im.convert("RGBA"), layer).convert("RGB")


if __name__ == "__main__":
    w, folder = int(sys.argv[1]), sys.argv[2]; s = Studio(w, w * 9 // 16); os.makedirs(folder, exist_ok=True)
    pictures = [round(float(x) * FPS) for x in sys.argv[4].split(",")] if sys.argv[3] == "at" else range(int(sys.argv[3]), int(sys.argv[5]) if len(sys.argv) > 5 else int(END * FPS), int(sys.argv[4]))
    for f in pictures:
        im = Image.fromarray(s.draw(**scene(f / FPS)))
        titles(im, f / FPS).save(f"{folder}/{f:04d}.png", compress_level=1)
