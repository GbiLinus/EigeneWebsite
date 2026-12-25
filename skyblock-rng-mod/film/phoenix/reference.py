"""Writes down numbers of the draft film, so that a test can check that the mod computes the same film:
python3 reference.py ../../src/test/resources/phoenix_film.txt

Each line: what it is, the moment of the story, and its numbers."""
import sys

import numpy as np

import film
from model import GRADES, phoenix
from render import look_at

MOMENTS = [0.0, 2.2, 3.4, 4.1, 5.0, 5.45, 6.3, 6.95, 7.3, 8.0, 8.52, 9.05, 9.6, 10.99, 11.0, 12.4, 13.0, 13.7, 14.02, 14.7, 15.02, 15.4, 16.2, 16.9, 17.8, 18.3, 18.5, 18.7, 19.2, 20.6, 21.3, 23.0, 26.4,
           26.7, 27.2, 27.6]
lines = []


def line(what, t, *numbers):
    lines.append(" ".join([what, repr(t)] + ["%.6g" % x for x in np.concatenate([np.zeros(0)] + [np.ravel(np.asarray(n, float)) for n in numbers])]))


for t in MOMENTS:
    eye, to, fov, roll = film.camera(t)
    if not 11.4 < t < 13.0 and not 13.3 < t < 14.0 and not 15.0 < t < 16.5 and not 18.3 < t < 19.2:
        # The shaking of the camera is made of other random numbers.
        line("camera", t, look_at(eye, to, roll=0.0)[:3, :3], eye, fov, roll)
    bird = film.bird(t)
    if bird:
        p, forward, bank, pose, grown = bird
        boxes = phoenix(pose, "B")
        assert len(boxes) == 416
        line("bird", t, p, forward, bank, grown)
        line("boxes", t, boxes[::13, :14], boxes[::13, 16])
    k = film.look(t)
    hole = k.hole or (0, 0, 0, 0)
    line("hole", t, hole[0], *(hole[1:] if hole[0] else (0, 0, 0)))
    cloud = k.cloud or (0, 0)
    line("light", t, cloud[1], k.bloom, k.shafts, k.flare, k.white, k.exposure, k.heat, k.glow, k.aura if bird else 1.0)
    line("shutter", t, film.shutter(t)[0])
    glows = [g for g in k.glows if g[7] > 0.002]
    if not 18.3 < t < 19.2 and not (bird and t < 7.0):
        line("glows", t, *[(g[0], g[1], g[2], g[3], g[4] * g[7], g[5] * g[7], g[6] * g[7]) for g in glows])
    shock = k.shock if k.shock and k.shock[3] > 0.001 else (0.5, 0.5, 0, 0)
    line("shock", t, shock[3], *(shock[:3] if shock[3] else (0.5, 0.5, 0)))
with open(sys.argv[1], "w") as out:
    out.write("\n".join(lines) + "\n")
print(len(lines), "lines")
