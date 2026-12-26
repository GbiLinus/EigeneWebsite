"""The pictures of the concept page: stills.py <part> <parts>"""
import sys, os, time
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from render import Studio, look_at, perspective
import film
from titles import overlay, before, SMALL
W, H = 1280, 720
OUT = "page/"
os.makedirs(OUT, exist_ok=True)
SHOT = [(1, 0.50), (2, 3.95), (3, 5.45), (4, 7.42), (5, 10.15), (6, 12.35), (7, 13.52), (8, 15.42), (9, 17.72), (10, 22.6), (11, 26.70)]
jobs = [(f"s{n:02d}_{st}", t, "B", st) for n, t in SHOT for st in (0, 4)]
jobs += [(f"stufe_{st}", 18.93, "B", st) for st in (0, 1, 2, 3, 4)]
jobs += [(f"grad_{g}_{st}", 5.45, g, st) for g in "ABC" for st in (0, 4)]
jobs += [("poster", 19.25, "B", 4), ("seite", 5.45, "B", 4)]
# The same amount of work for everyone.
def cost(j):
    t = j[1]
    return 0.3 + (1.6 if 8.5 < t < 13.9 and j[3] else 0) + 0.5 * (film.shutter(t)[1] > 1) + 0.4 * (15 < t < 18.4)
i, n = int(sys.argv[1]), int(sys.argv[2])
if len(sys.argv) > 3:
    jobs = [j for j in jobs if any(j[0].startswith(p) for p in sys.argv[3].split(","))]
bins = [[] for _ in range(n)]; load = [0.0] * n
for j in sorted(jobs, key=cost, reverse=True):
    k = load.index(min(load)); bins[k].append(j); load[k] += cost(j)


def guides(im, t):
    """What a raw picture cannot show yet, as thin lines: the hole, its ring, the titles."""
    big = Image.fromarray(im).resize((W * 2, H * 2), Image.BICUBIC); d = ImageDraw.Draw(big)
    eye, to, fov, roll = film.camera(t)
    vp = perspective(fov, W / H) @ look_at(eye, to, roll=roll)
    def line(ps, colour, width=3):
        q = np.array([vp @ np.append(p, 1) for p in ps]); ok = q[:, 3] > 0.05
        xy = np.column_stack([(q[:, 0] / q[:, 3] * 0.5 + 0.5) * W * 2, (0.5 - q[:, 1] / q[:, 3] * 0.5) * H * 2])
        for a in range(len(ps) - 1):
            if ok[a] and ok[a + 1]:
                d.line([tuple(xy[a]), tuple(xy[a + 1])], fill=colour, width=width)
    k = film.look(t, 4)
    amber, dim = (255, 158, 56), (150, 88, 36)
    if k.hole:
        r = k.hole[0] * 2.45
        a = np.linspace(0, 2 * np.pi, 97)
        f = (np.zeros(3) - eye); f /= np.linalg.norm(f); u = np.cross(f, [0, 0, 1.0]); u /= np.linalg.norm(u); v = np.cross(u, f)
        line([r * (np.cos(x) * u + np.sin(x) * v) for x in a], amber, 5)
        for q in np.linspace(-0.8, 0.8, 5):
            line([(r * np.cos(np.arcsin(q)) * np.cos(x), r * np.cos(np.arcsin(q)) * np.sin(x), r * q) for x in a], dim, 2)
        for q in (2.45, 3.6, 5.2, 7.2):
            line([(k.hole[0] * q * np.cos(x), k.hole[0] * q * np.sin(x), 0) for x in a], amber if q in (2.45, 7.2) else dim, 4 if q in (2.45, 7.2) else 2)
        if k.hole[3] > 0.05:
            line([(0, 0, r), (0, 0, 6)], amber, 4); line([(0, 0, -r), (0, 0, -6)], amber, 4)
    if film.DROP + 0.7 < t < film.LEAVE:
        f = ImageFont.truetype(SMALL, 30)
        for x0, y0, x1, y1, text in ((0.36, 0.638, 0.64, 0.694, "Kopfzeile"), (0.33, 0.702, 0.67, 0.822, "Name"), (0.30, 0.842, 0.70, 0.888, "Zeile"), (0.36, 0.900, 0.64, 0.942, "Preis")):
            d.rectangle((x0 * W * 2, y0 * H * 2, x1 * W * 2, y1 * H * 2), outline=amber, width=3, fill=(16, 9, 6))
            d.text(((x0 + x1) * W, (y0 + y1) * H), text, font=f, fill=amber, anchor="mm")
    return np.asarray(big.resize((W, H), Image.LANCZOS))


CLOSE = (107, 62)          # the bird alone, 1.775 times as large: corner of the part that is shown
s = Studio(W, H, cosmos=2, scale=1.0)
a = time.time()
for name, t, grade, st in bins[i]:
    if name.startswith("grad_") or name == "seite":
        big = Studio(2272, 1278, cosmos=0, scale=1.0)
        im = big.read(film.picture(big, t, grade, st))[CLOSE[1]:CLOSE[1] + H, CLOSE[0]:CLOSE[0] + W].copy()
        if st == 0:
            room = np.linspace(0.155, 0.085, H)[:, None, None] * np.array([255, 236, 226]); m = np.clip(im.astype(float).max(2, keepdims=True) / 24, 0, 1)
            im = (im * m + room * (1 - m)).astype(np.uint8)
        Image.fromarray(im).save(f"{OUT}{name}.webp", quality=84, method=6)
        continue
    im = s.read(film.picture(s, t, grade, st)).copy()
    if name == "s01_0":                 # before the first picture there is only the game
        im = before(im, 1.0)
    elif st == 0:
        # Not on black: a raw model stands in an empty room.
        room = np.linspace(0.155, 0.085, H)[:, None, None] * np.array([255, 236, 226])
        m = np.clip(im.astype(float).max(2, keepdims=True) / 24, 0, 1)
        im = guides((im * m + room * (1 - m)).astype(np.uint8), t)
    elif st >= 2:
        im = before(overlay(im, t, film.DROP + 0.7, film.LEAVE + 0.02), film.game(t))
    Image.fromarray(im).save(f"{OUT}{name}.webp", quality=84, method=6)
print(i, len(bins[i]), "pictures", round(time.time() - a), "s")
