"""The titles of the drop, drawn over a finished picture as the mod's film titles are: headline, name, line, origin, price."""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

# Pixelify Sans (OFL), for example out of the npm package @fontsource/pixelify-sans.
F = os.environ.get("FONTS", os.path.join(os.path.dirname(os.path.abspath(__file__)), "fonts"))
NAME = os.path.join(F, "pixelify-sans-latin-700-normal.woff")
SMALL = os.path.join(F, "pixelify-sans-latin-500-normal.woff")
CACHE = {}


def font(path, size):
    k = (path, int(round(size)))
    if k not in CACHE:
        CACHE[k] = ImageFont.truetype(path, k[1])
    return CACHE[k]


def clamp(x): return min(1.0, max(0.0, x))


def line(draw, shade, text, y, size, color, since, alpha, wide, path, w, name=False):
    """Letters that fade in one after the other and drift apart a little."""
    if since < 0 or alpha <= 0.01:
        return
    f = font(path, size)
    gap = wide * size * (0.72 + 0.28 * (1 - (1 - clamp(since / 1.6)) ** 3))
    widths = [f.getlength(c) + gap for c in text]
    x = w / 2 - (sum(widths) - gap) / 2
    for i, c in enumerate(text):
        seen = clamp((since - 0.35 * i / len(text)) / 0.22) * alpha
        if seen > 0.01:
            col = color(i / max(1, len(text) - 1)) if callable(color) else color
            flash = clamp(1 - since * 2.5 + 0.5)
            col = tuple(int(v + (255 - v) * flash) for v in col)
            drop = max(1, size * 0.07)
            shade.text((x + drop, y + drop), c, font=f, fill=(20, 2, 0, int(255 * seen * 0.9)))
            draw.text((x, y), c, font=f, fill=(*col, int(255 * seen)))
        x += widths[i]


def gold(u):
    stops = [(255, 222, 128), (255, 186, 62), (255, 132, 30), (255, 186, 62), (255, 222, 128)]
    x = u * (len(stops) - 1); i = min(len(stops) - 2, int(x)); k = x - i
    return tuple(int(a * (1 - k) + b * k) for a, b in zip(stops[i], stops[i + 1]))


def overlay(picture, t, start, end):
    """picture: array of the frame; start: when the titles begin; end: when they are gone."""
    if t < start or t > end:
        return picture
    h, w = picture.shape[:2]
    s = t - start
    out = clamp((end - t) / 0.35)
    u = h / 180.0
    base = Image.fromarray(picture).convert("RGBA")
    # A soft dark bed under the letters.
    y0, y1 = int(108 * u), h
    yy = np.linspace(0, 1, h)[:, None]; xx = np.linspace(-1, 1, w)[None, :]
    a = np.exp(-((yy - 0.79) / 0.16) ** 2) * np.exp(-(xx / 0.55) ** 4) * 0.74 * clamp(s / 0.4) * out
    # It takes more green than red away: gold that only got darker behind it would look olive.
    dark = picture.astype(float) * (1 - np.clip(a[..., None] * np.array([0.90, 1.16, 1.25]), 0, 1))
    base = Image.fromarray(dark.astype(np.uint8)).convert("RGBA")
    shade, ink = Image.new("RGBA", (w, h)), Image.new("RGBA", (w, h))
    ds, di = ImageDraw.Draw(shade), ImageDraw.Draw(ink)
    line(di, ds, "PET DROP!", 117 * u, 8 * u, (255, 214, 110), s, out, 0.32, NAME, w)
    line(di, ds, "Phoenix", 124.5 * u, 22 * u, gold, s - 0.12, out, 0.07, NAME, w, True)
    k = 1 - (1 - clamp((s - 0.35) / 0.6)) ** 3
    if s > 0.35:
        for x in range(int(w / 2 - 82 * u * k), int(w / 2 + 82 * u * k)):
            v = 1 - abs(x - w / 2) / (82 * u * k + 1)
            di.line([(x, 150.5 * u), (x, 150.5 * u + max(1, 0.6 * u))], fill=(255, 176, 70, int(220 * v * out)))
    line(di, ds, "Aus der Asche wiedergeboren", 153 * u, 7.2 * u, (255, 217, 176), s - 0.45, out, 0.10, SMALL, w)
    line(di, ds, "Preis: niedrigster BIN", 163 * u, 6.2 * u, (255, 205, 92), s - 0.8, out, 0.06, SMALL, w)
    base = Image.alpha_composite(base, shade)
    glow = ink.filter(ImageFilter.GaussianBlur(2.2 * u))
    base = Image.alpha_composite(base, Image.fromarray((np.asarray(glow) * np.array([1, 0.6, 0.3, 0.45])).astype(np.uint8)))
    base = Image.alpha_composite(base, ink)
    return np.asarray(base.convert("RGB"))


GAME = os.path.join(os.path.dirname(os.path.abspath(__file__)), "spiel.png")
_game = {}


def before(picture, much):
    """The game's own picture under the film: at the very start it is all there is, then it turns black. A screenshot stands in for it."""
    if much <= 0 or not os.path.exists(GAME):
        return picture
    h, w = picture.shape[:2]
    if w not in _game:
        _game[w] = np.asarray(Image.open(GAME).convert("RGB").resize((w, h), Image.LANCZOS)).astype(float)
    return np.clip(picture + _game[w] * much, 0, 255).astype(np.uint8)
