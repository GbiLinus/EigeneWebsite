"""The carved masks of the Tiki tower: blocks with a face in relief on one side and a question mark on the other, and the
big head on top of the tower. Pixel textures drawn here, one box at a time, on one sheet in the layout of Minecraft's
models; the boxes themselves go into a list the game reads, so set, shadow and actor have the same shape.

A box: x to the mask's left, y down, z to its back, in pixels from the middle of the block; its face looks to -z.
"""
import json
import os

import numpy as np
from PIL import Image

from blocks import RNG, noise, rgb, tinted

HERE = os.path.dirname(os.path.abspath(__file__))
TARGET = os.path.join(HERE, "..", "src", "main", "resources", "assets", "rngdropfx", "textures", "baked")
SHEET = 256

# Wood: dark, middle, bright, brightest.
WOODS = {
    "oak": (0x2E1A0D, 0x6B4121, 0x99632F, 0xC98D4B),
    "red": (0x2C100A, 0x6E2C1A, 0xA04A28, 0xCF7443),
    "drift": (0x1D2420, 0x47544A, 0x6E7F6C, 0x9DAE92),
    "gold": (0x33200B, 0x7F5A1E, 0xB98A30, 0xE8BD55),
    "old": (0x1C130C, 0x4C321D, 0x73502F, 0xA37B49),
}
INK = {"k": 0x0B0705, "w": 0xEDE2C4, "r": 0xC23A26, "R": 0x8A2418, "t": 0x2FB6A6, "T": 0x1C7A74, "y": 0xF0BE3C, "g": 0x5AA83C, "G": 0x34702A,
       "o": 0xE07A28, "b": 0x2F6FC4}
# 'd' dark, 'm' middle, 'l' bright, 'h' brightest of the wood; '.' its grain; the rest is paint.


def wood(rng, w, h, tones, across=False):
    """Carved wood: streaks, a worn bright edge above and a dark one below."""
    dark, mid, bright, top = tones
    lines = rng.uniform(-0.55, 0.5, h if across else w)
    v = np.repeat(lines[:, None], w, 1) if across else np.repeat(lines[None], h, 0)
    v = v + rng.uniform(-0.22, 0.22, (h, w))
    out = tinted(v, FX(dark, mid, 0.35), mid, bright)
    out[0] = out[0] * 0.35 + rgb(top) * 0.65
    out[-1] = out[-1] * 0.45 + rgb(dark) * 0.55
    if w > 3:
        out[1:, 0] = out[1:, 0] * 0.6 + rgb(bright) * 0.4
        out[1:, -1] = out[1:, -1] * 0.55 + rgb(dark) * 0.45
    return out


def FX(a, b, f):
    c = rgb(a) * (1 - f) + rgb(b) * f
    return (int(c[0] * 255) << 16) | (int(c[1] * 255) << 8) | int(c[2] * 255)


def carve(picture, art, tones):
    """Lines and paint on the wood, one letter a pixel."""
    dark, mid, bright, top = tones
    for y, row in enumerate(art):
        for x, c in enumerate(row):
            if c in ". ":
                continue
            tone = {"d": dark, "m": mid, "l": bright, "h": top}.get(c)
            picture[y, x] = rgb(tone if tone is not None else INK[c]) * (0.9 + 0.1 * ((x * 7 + y * 3) % 3) / 2 if tone is None and c not in "k" else 1.0)
    return picture


class Mask:
    def __init__(self, name, tone, seed):
        self.name, self.tone, self.rng = name, WOODS[tone], RNG(seed)
        self.boxes = []

    def box(self, x, y, z, w, h, d, front=None, group="wood", tone=None, back=None, side=None, color=None):
        tones = WOODS[tone] if tone else self.tone
        faces = {}
        for name, (fw, fh) in (("front", (w, h)), ("back", (w, h)), ("right", (d, h)), ("left", (d, h)), ("top", (w, d)), ("bottom", (w, d))):
            if color is not None:
                v = self.rng.uniform(-0.12, 0.12, (fh, fw, 1))
                p = np.clip(rgb(color) * (1 + v) * {"top": 1.12, "bottom": 0.6, "front": 1.0, "back": 0.8}.get(name, 0.75), 0, 1)
            else:
                p = wood(self.rng, fw, fh, tones, name in ("top", "bottom"))
                if name == "bottom":
                    p = p * 0.6
            faces[name] = p
        if front:
            carve(faces["front"], front, tones)
        if back:
            carve(faces["back"], back, tones)
        if side:
            carve(faces["left"], side, tones)
            carve(faces["right"], [r[::-1] for r in side], tones)
        self.boxes.append(((x, y, z, w, h, d), group, faces))
        return self


QUESTION = [
    "hhhhhhhhhhhhhhhh",
    "hddddddddddddddd",
    "hd............ld",
    "hd..t......t..ld",
    "hd....yyyy....ld",
    "hd...yyyyyy...ld",
    "hd...yy..yy...ld",
    "hd.......yy...ld",
    "hd......yyy...ld",
    "hd.....yyy....ld",
    "hd.....yy.....ld",
    "hd............ld",
    "hd..t..yy..t..ld",
    "hd.....yy.....ld",
    "hdlllllllllllldd",
    "dddddddddddddddd",
]
SIDE = [
    "hhhhhhhhhhhh",
    "d..........d",
    "drrrrrrrrrrd",
    "d.d..dd..d.d",
    "d..dd..dd..d",
    "dtttttttttt d",
    "d..........d",
    "d.l......l.d",
    "d.ld....ld.d",
    "d..........d",
    "dtttttttttt d",
    "d..dd..dd..d",
    "d.d..dd..d.d",
    "drrrrrrrrrrd",
    "d..........d",
    "dddddddddddd",
]
SIDE = [r.replace(" ", "")[:12].ljust(12, "d") for r in SIDE]


def core(m, front):
    m.box(-8, -8, -6, 16, 16, 12, front=front, back=QUESTION, side=SIDE)


def angry():
    m = Mask("angry", "oak", 3)
    core(m, ["rrr.rrr..rrr.rrr", "r..............r", "................", "................", "d..............d", "dkkkkk....kkkkkd", "dkkkkk....kkkkkd",
             "dkkkkk....kkkkkd", ".ddddd....ddddd.", "..ww........ww..", "...ww......ww...", ".kkkkkkkkkkkkkk.", ".kkkkkkkkkkkkkk.", ".kkkkkkkkkkkkkk.",
             ".kkkkkkkkkkkkkk.", "...rr..rr..rr..."])
    # A heavy brow that drops towards the nose.
    m.box(-8, -5, -9, 4, 2, 3).box(-5, -4, -9, 4, 2, 3).box(1, -4, -9, 4, 2, 3).box(4, -5, -9, 4, 2, 3)
    m.box(-2, -6, -8, 4, 3, 2, ["rttr", "tyyt", "rttr"])
    m.box(-1, -3, -10, 2, 4, 4).box(-3, 0, -9, 6, 2, 3, ["......", "dk..kd"])
    m.box(-7, 2, -8, 14, 1, 2).box(-7, 7, -8, 14, 1, 2, group="jaw")
    for x in (-6, -3, 1, 4):
        m.box(x, 3, -7, 2, 2, 1, color=0xEDE2C4)
    for x in (-5, -1, 3):
        m.box(x, 5, -7, 2, 2, 1, group="jaw", color=0xE2D5B0)
    m.box(-6, -2, -7, 3, 2, 1, group="eye", color=0xFFFFFF).box(3, -2, -7, 3, 2, 1, group="eye", color=0xFFFFFF)
    return m


def laughing():
    m = Mask("laughing", "red", 5)
    core(m, ["yy.yy.yyyy.yy.yy", "................", "..wwwww..wwwww..", ".w.....ww.....w.", ".wkkkkk..kkkkkw.", ".wkkkkk..kkkkkw.", ".wkkkkk..kkkkkw.",
             "..wwwww..wwwww..", "................", "tkkkkkkkkkkkkkkt", "tkkkkkkkkkkkkkkt", ".kkkkkkkkkkkkkk.", ".kkRRRRRRRRRRkk.", "..kkRRrrrrRRkk..",
             "...kkkkkkkkkk...", "y..............y"])
    m.box(-7, -7, -8, 6, 1, 2).box(1, -7, -8, 6, 1, 2)
    m.box(-2, -4, -9, 4, 4, 3, ["....", "....", "dl.d", "k..k"])
    m.box(-8, 0, -8, 2, 2, 2, tone="gold").box(6, 0, -8, 2, 2, 2, tone="gold")
    m.box(-7, 1, -7, 14, 1, 1, color=0xEDE2C4, front=["wkwwkwwkkwwkwwkw"[:14]])
    m.box(-4, 6, -8, 8, 2, 2, group="jaw")
    m.box(-5, -4, -7, 2, 3, 1, group="eye", color=0xFFFFFF).box(3, -4, -7, 2, 3, 1, group="eye", color=0xFFFFFF)
    return m


def tongue():
    m = Mask("tongue", "drift", 7)
    core(m, ["..t..t....t..t..", "...tt......tt...", "................", "yyyyyyy..yyyyyyy", ".kkkkkk..kkkkkk.", ".kkkkkk..kkkkkk.", ".kkkkkk..kkkkkk.",
             "yyyyyyy..yyyyyyy", "................", ".r............r.", ".rkkkkkkkkkkkkr.", ".rkkkkkkkkkkkkr.", ".rkkkkkkkkkkkkr.", "..kkkkkkkkkkkk..",
             "................", "..t..t....t..t.."])
    m.box(-8, -6, -8, 7, 1, 2, tone="gold").box(1, -6, -8, 7, 1, 2, tone="gold")
    m.box(-1, -7, -9, 2, 6, 3, ["yy", "..", "yy", "..", "yy", ".."]).box(-2, -1, -10, 4, 2, 4, ["....", "k..k"])
    m.box(-7, 1, -8, 14, 1, 2)
    m.box(-6, 2, -7, 2, 2, 1, color=0xEDE2C4).box(4, 2, -7, 2, 2, 1, color=0xEDE2C4)
    # The tongue hangs over the lip.
    m.box(-2, 3, -9, 4, 6, 3, group="jaw", color=0xB83224, front=["rrrr", "rRRr", "rRRr", "rRRr", "rrrr", "RrrR"])
    m.box(-6, -3, -7, 4, 1, 1, group="eye", color=0xFFFFFF).box(2, -3, -7, 4, 1, 1, group="eye", color=0xFFFFFF)
    m.box(-5, -4, -7, 2, 1, 1, group="eye", color=0xFFFFFF).box(3, -4, -7, 2, 1, 1, group="eye", color=0xFFFFFF)
    return m


def bird():
    m = Mask("bird", "gold", 9)
    core(m, ["bbb..rrrrrr..bbb", "b..rr......rr..b", "..r..........r..", "................", ".kkkkk....kkkkk.", ".kkkkk....kkkkk.", ".kkkkk....kkkkk.",
             "..bbb......bbb..", "...b........b...", "................", "..kkkkkkkkkkkk..", "..kkkkkkkkkkkk..", "................", ".t.t.t....t.t.t.",
             "..t.t......t.t..", "................"])
    m.box(-7, -5, -8, 5, 1, 2, tone="red").box(2, -5, -8, 5, 1, 2, tone="red")
    # A beak in steps.
    m.box(-3, -3, -8, 6, 6, 2, tone="red").box(-2, -2, -10, 4, 5, 2, color=0xE07A28).box(-1, 0, -12, 2, 4, 2, color=0xF0A03C)
    m.box(-4, 4, -8, 8, 1, 2, group="jaw", tone="red")
    m.box(-6, -4, -7, 2, 2, 1, group="eye", color=0xFFFFFF).box(4, -4, -7, 2, 2, 1, group="eye", color=0xFFFFFF)
    return m


def chief():
    """The Wiki Tiki itself: a head of 24 x 26 pixels with horns, ears, a crown of feathers and a jaw that opens."""
    m = Mask("chief", "old", 11)
    face = ["yryryryryryryryryryryryr", "rttttttttttttttttttttttr", "rt.t.t.t.t.tt.t.t.t.t.tr", "rttttttttttttttttttttttr", "yryryryryryryryryryryryr", "........................",
            "d......................d", "d......................d", "dkkkkkkkk......kkkkkkkkd", "dkkkkkkkk......kkkkkkkkd", "dkkkkkkkk......kkkkkkkkd", "dkkkkkkkk......kkkkkkkkd",
            "..dddddd........dddddd..", "...ww..............ww...", "....ww............ww....", ".....ww..........ww.....", "........................", ".kkkkkkkkkkkkkkkkkkkkkk.",
            ".kkkkkkkkkkkkkkkkkkkkkk.", ".kkkkkkkkkkkkkkkkkkkkkk.", ".kkkkkkkkkkkkkkkkkkkkkk."]
    m.box(-12, -13, -8, 24, 21, 16, front=face)
    # The lower jaw.
    m.box(-12, 8, -8, 24, 6, 16, group="jaw", front=[".kkkkkkkkkkkkkkkkkkkkkk.", ".kkkkkkkkkkkkkkkkkkkkkk.", "........................", ".r.rr.rr.rr.rr.rr.rr.rr.",
                                                       "..r..r..r..r..r..r..r..r", "........................"])
    # Brow, in steps down to the nose, and the shield on the forehead.
    m.box(-12, -8, -12, 5, 3, 4).box(-8, -7, -12, 6, 3, 4).box(2, -7, -12, 6, 3, 4).box(7, -8, -12, 5, 3, 4)
    m.box(-3, -11, -11, 6, 6, 3, ["yyyyyy", "yttrty", "ytrrty", "ytrrty", "yttrty", "yyyyyy"], tone="gold")
    # Nose.
    m.box(-2, -5, -13, 4, 7, 5).box(-5, 1, -12, 10, 3, 4, ["..........", ".kk....kk.", ".kk....kk."])
    # Cheeks and lips.
    m.box(-12, 1, -10, 4, 2, 2, tone="oak").box(8, 1, -10, 4, 2, 2, tone="oak")
    m.box(-11, 3, -10, 6, 1, 2).box(5, 3, -10, 6, 1, 2).box(-11, 12, -10, 22, 2, 2, group="jaw")
    for x in (-10, -6, -2, 2, 6):
        m.box(x + (1 if x > 0 else 0), 4, -9, 3, 3, 1, color=0xEDE2C4)
    for x in (-8, -4, 1, 5):
        m.box(x, 9, -9, 3, 3, 1, group="jaw", color=0xE2D5B0)
    # Tusks.
    m.box(-11, 7, -11, 2, 5, 2, group="jaw", color=0xF2E8CC).box(9, 7, -11, 2, 5, 2, group="jaw", color=0xF2E8CC)
    # Ears with rings.
    m.box(-16, -7, -3, 4, 11, 6, side=None).box(12, -7, -3, 4, 11, 6)
    m.box(-16, 4, -2, 3, 4, 4, tone="gold").box(13, 4, -2, 3, 4, 4, tone="gold")
    # Horns.
    m.box(-15, -13, -4, 3, 6, 5, color=0xD8C79A).box(-17, -18, -3, 3, 7, 4, color=0xE6D8B0).box(12, -13, -4, 3, 6, 5, color=0xD8C79A).box(14, -18, -3, 3, 7, 4, color=0xE6D8B0)
    # A crown of feathers, the highest in the middle, a second row behind it.
    tones = (0x2F9E4A, 0xF0BE3C, 0xC23A26, 0x2FB6A6, 0xE07A28, 0x2FB6A6, 0xC23A26, 0xF0BE3C, 0x2F9E4A)
    for i, tone in enumerate(tones):
        tall = (6, 8, 10, 11, 13, 11, 10, 8, 6)[i]
        x = -11 + i * 22 // 9
        m.box(x, -13 - tall, -6, 2, tall, 1, color=tone)
        m.box(x + (0 if i < 5 else 1), -13 - tall + 2, -6, 1, tall - 4, 2, color=0xF4EBD0)
        if i < 8:
            m.box(x + 1, -12 - tall, 2, 3, tall - 1, 1, color=tones[(i + 3) % 9])
    m.box(-12, -14, -9, 24, 2, 17, tone="gold", front=["yryryryryryryryryryryryr", "rttrttrttrttrttrttrttrtt"])
    # Eyes.
    m.box(-10, -4, -9, 6, 2, 1, group="eye", color=0xFFFFFF).box(4, -4, -9, 6, 2, 1, group="eye", color=0xFFFFFF)
    return m


def masks():
    return [angry(), laughing(), tongue(), bird(), chief()]


def sheet():
    """All boxes on one sheet, as Minecraft lays them out, and the list for the game."""
    everything = [(m, b) for m in masks() for b in m.boxes]
    picture = np.zeros((SHEET, SHEET, 4), np.float32)
    order = sorted(range(len(everything)), key=lambda i: -(everything[i][1][0][4] + everything[i][1][0][5]))
    sky = np.zeros(SHEET, int)
    places = {}
    for i in order:
        (_, _, _, w, h, d), _, faces = everything[i][1]
        wide, tall = 2 * (w + d), h + d
        tops = np.lib.stride_tricks.sliding_window_view(sky, wide).max(axis=1)
        u = int(tops.argmin())
        v = int(tops[u])
        if v + tall > SHEET:
            raise SystemExit("Too many boxes for one sheet")
        sky[u:u + wide] = v + tall
        places[i] = (u, v)

        def put(face, x, y):
            fh, fw = faces[face].shape[:2]
            picture[v + y:v + y + fh, u + x:u + x + fw, :3] = np.clip(faces[face], 0, 1)
            picture[v + y:v + y + fh, u + x:u + x + fw, 3] = 1
        put("top", d, 0)
        put("bottom", d + w, 0)
        put("right", 0, d)
        put("front", d, d)
        put("left", d + w, d)
        put("back", 2 * d + w, d)
    models = {}
    for i, (m, (size, group, _)) in enumerate(everything):
        models.setdefault(m.name, []).append({"at": list(size[:3]), "size": list(size[3:]), "uv": list(places[i]), "group": group})
    return picture, models


def bake(quick=False):
    picture, models = sheet()
    Image.fromarray((picture * 255 + 0.5).astype(np.uint8)).save(os.path.join(TARGET, "tiki_masks.png"), optimize=True)
    with open(os.path.join(TARGET, "tiki_masks.json"), "w") as f:
        f.write("{\n" + ",\n".join('\t"%s": [\n%s\n\t]' % (name, ",\n".join("\t\t" + json.dumps(b) for b in boxes)) for name, boxes in models.items()) + "\n}\n")
    print("tiki_masks", sum(len(b) for b in models.values()), "boxes")


if __name__ == "__main__":
    bake()
