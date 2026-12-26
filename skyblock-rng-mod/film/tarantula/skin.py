"""Paints the skin of the figure in every picture of the Tarantula film that is made without a player: a hunter with a blue
hood, a scarf before the mouth and steel on shoulders and knees. In the game the player's own skin is worn.

skin.py writes hero.png, 64 by 64, arms four wide."""
import os
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
R = np.random.default_rng(21)
out = np.zeros((64, 64, 4), float)

hex_ = lambda h: np.array([h >> 16, h >> 8 & 255, h & 255], float)
CLOAK, CLOAK_DARK, TRIM = hex_(0x33477A), hex_(0x1E2B4F), hex_(0xC3CFE6)
CLOTH, LEATHER, LEATHER_DARK = hex_(0x5B4C45), hex_(0x7D4C2B), hex_(0x4F2F1C)
STEEL, STEEL_DARK, BRASS = hex_(0xA9B5C9), hex_(0x66718A), hex_(0xD9A441)
SKIN, SKIN_DARK, WHITE, IRIS = hex_(0xD8A27E), hex_(0xA06C52), hex_(0xF2F4F8), hex_(0x3C9CFF)
SCARF, TROUSERS, BOOT = hex_(0x8E2F3A), hex_(0x343643), hex_(0x46301F)


def fill(x, y, w, h, color, noise=0.05, fall=0.16, alpha=255.0):
    """A field that gets darker downwards, with the small differences of cloth."""
    for j in range(h):
        for i in range(w):
            k = 1.0 + fall * (0.5 - j / max(1, h - 1)) + R.normal(0, noise)
            out[y + j, x + i] = [*np.clip(color * k, 0, 255), alpha]


def dot(x, y, color, k=1.0):
    out[y, x] = [*np.clip(color * k, 0, 255), 255.0]


def line(x, y, w, h, color, k=1.0):
    for j in range(h):
        for i in range(w):
            dot(x + i, y + j, color, k * (1.0 + R.normal(0, 0.03)))


def box(u, v, w, h, d, color, **more):
    """All six sides of a part of the skin: sides, then top (lighter) and bottom (darker)."""
    fill(u, v + d, 2 * (w + d), h, color, **more)
    fill(u + d, v, w, d, color * 1.10, **more); fill(u + d + w, v, w, d, color * 0.72, **more)


# ----- The head: a face in the shade of the hood -----
box(0, 0, 8, 8, 8, CLOAK_DARK)
fill(8, 8, 8, 8, SKIN, 0.03, 0.10)
line(8, 8, 8, 2, CLOAK_DARK, 0.8)
line(8, 10, 8, 1, SKIN_DARK, 0.85)
for x in (9, 10, 13, 14):
    dot(x, 11, SKIN_DARK, 0.62)
dot(9, 12, WHITE); dot(10, 12, IRIS); dot(13, 12, IRIS); dot(14, 12, WHITE)
dot(8, 12, SKIN_DARK); dot(15, 12, SKIN_DARK); dot(11, 13, SKIN_DARK, 1.12); dot(12, 13, SKIN_DARK, 1.12)
line(8, 14, 8, 2, SCARF); line(8, 13, 1, 1, SCARF, 0.9); line(15, 13, 1, 1, SCARF, 0.9)
line(0, 14, 8, 2, SCARF, 0.85); line(16, 14, 8, 2, SCARF, 0.85); line(24, 14, 8, 2, SCARF, 0.75)
# The hood over it, open in front.
box(32, 0, 8, 8, 8, CLOAK)
out[9:15, 41:47] = 0.0
line(40, 8, 8, 1, TRIM, 0.92); line(40, 9, 1, 5, TRIM, 0.80); line(47, 9, 1, 5, TRIM, 0.80)
line(40, 15, 8, 1, SCARF, 1.12); line(40, 14, 2, 1, SCARF, 1.05); line(46, 14, 2, 1, SCARF, 1.05)
for x in (35, 53, 58, 61):                                 # folds
    line(x, 9, 1, 6, CLOAK, 0.76)

# ----- The body: a shirt with straps and a belt, the cloak on the back -----
box(16, 16, 8, 12, 4, CLOTH)
for i in range(8):                                         # a strap across the chest
    dot(20 + i, 21 + i, LEATHER, 1.05); dot(20 + i, 22 + i, LEATHER, 0.82)
line(16, 29, 24, 1, LEATHER_DARK); line(16, 28, 24, 1, LEATHER, 0.95)
line(23, 28, 2, 2, BRASS); dot(24, 29, BRASS, 0.7)
line(16, 30, 24, 2, TROUSERS, 1.05)
fill(32, 36, 8, 12, CLOAK, 0.04, 0.26)                     # the cloak
for x in (33, 36, 38):
    line(x, 38, 1, 10, CLOAK, 0.74)
line(32, 47, 8, 1, TRIM, 0.72)
fill(28, 36, 4, 12, CLOAK, 0.04, 0.26); fill(16, 36, 4, 12, CLOAK, 0.04, 0.26)
out[36:48, 28:30] = 0.0; out[36:48, 18:20] = 0.0
fill(20, 32, 16, 4, CLOAK, 0.04, 0.0)
line(20, 36, 8, 2, CLOAK, 1.05); line(20, 38, 2, 1, CLOAK, 0.9); line(26, 38, 2, 1, CLOAK, 0.9)
line(20, 35, 8, 1, SCARF); line(22, 36, 4, 1, SCARF, 0.95); line(23, 37, 2, 1, BRASS)


# ----- Arms and legs, right and left -----
def arm(u, v, overU, overV):
    box(u, v, 4, 12, 4, CLOTH * 0.94)
    line(u, v + 12, 16, 4, LEATHER_DARK, 1.15); line(u, v + 12, 16, 1, LEATHER, 1.1)
    box(overU, overV, 4, 12, 4, STEEL)                     # a steel plate on the shoulder, a cuff over the glove
    out[overV + 8:overV + 16, overU:overU + 16] = 0.0
    line(overU, overV + 7, 16, 1, STEEL_DARK); line(overU, overV + 4, 16, 1, STEEL, 1.15)
    for x in range(overU + 1, overU + 16, 4):
        dot(x, overV + 6, BRASS)
    line(overU, overV + 11, 16, 1, LEATHER, 1.2); line(overU, overV + 12, 16, 1, LEATHER, 0.95)
    out[overV:overV + 4, overU + 8:overU + 12] = 0.0


def leg(u, v, overU, overV, front):
    box(u, v, 4, 12, 4, TROUSERS)
    line(u, v + 11, 16, 5, BOOT, 1.1)
    fill(overU, overV + 4, 16, 12, BOOT * 1.15, 0.05, 0.1)
    out[overV + 4:overV + 11, overU:overU + 16] = 0.0
    line(overU, overV + 11, 16, 1, LEATHER, 1.15)
    line(overU + front, overV + 8, 4, 3, STEEL); line(overU + front, overV + 10, 4, 1, STEEL_DARK); dot(overU + front + 1, overV + 8, STEEL, 1.2)
    line(overU, overV + 9, 16, 1, LEATHER_DARK); line(overU + front, overV + 9, 4, 1, STEEL, 0.95)
    out[overV + 12:overV + 16, overU + front] = [*(BOOT * 1.3), 255.0]


arm(40, 16, 40, 32); arm(32, 48, 48, 48)
leg(0, 16, 0, 32, 4); leg(16, 48, 0, 48, 4)
Image.fromarray(np.clip(np.round(out), 0, 255).astype(np.uint8), "RGBA").save(os.path.join(HERE, "hero.png"))
