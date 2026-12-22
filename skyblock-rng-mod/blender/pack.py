"""Puts the baked frames onto the picture sheets of the mod and writes atlas.json, which says where each is."""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "out")
TARGET = os.path.join(HERE, "..", "src", "main", "resources", "assets", "rngdropfx", "textures", "baked")
GAP = 2


def load(name):
    folder = os.path.join(OUT, name)
    return [np.load(os.path.join(folder, f)).astype(np.float32) for f in sorted(os.listdir(folder)) if f.endswith(".npy")]


def load_wet(name):
    """Paint and its gloss in one picture: red, green and how much is covered."""
    out = []
    for body, shine in zip(load(name), load(name + "_shine")):
        frame = np.zeros_like(body)
        frame[..., 0], frame[..., 1], frame[..., 3] = body[..., 0], shine[..., 0], np.maximum(body[..., 3], shine[..., 0])
        out.append(frame)
    return out


def pack(sheets, wet=()):
    os.makedirs(TARGET, exist_ok=True)
    atlas = {"pages": {}, "pictures": {}}
    for page, names in sheets.items():
        books = {name: load_wet(name) if page in wet else load(name) for name in names if os.path.isdir(os.path.join(OUT, name))}
        if not books:
            continue
        # Each film is a block of its own, wide films in rows; blocks are set on shelves, the tallest first.
        blocks = []
        for name, frames in books.items():
            h, w = frames[0].shape[:2]
            columns = min(len(frames), max(1, min(2048 // (w + GAP), math.ceil(math.sqrt(len(frames) * h / w)))))
            rows = math.ceil(len(frames) / columns)
            blocks.append((name, frames, columns, rows, columns * (w + GAP), rows * (h + GAP)))
        blocks.sort(key=lambda b: (-b[5], -b[4]))
        best = None
        for width in (256, 512, 1024, 2048):
            if width < max(b[4] for b in blocks) + GAP:
                continue
            x, y, shelf, places = GAP + 6, GAP, 0, {}
            for name, frames, columns, rows, bw, bh in blocks:
                if x + bw > width:
                    x, y, shelf = GAP, y + max(shelf, 6), 0
                places[name] = (x, y)
                x += bw
                shelf = max(shelf, bh)
            height = y + max(shelf, 6)
            height = 2 ** math.ceil(math.log2(height)) if height < 256 else math.ceil(height / 64) * 64
            if best is None or width * height < best[0]:
                best = (width * height, width, height, places)
        _, width, height, places = best
        sheet = np.zeros((height, width, 4), np.float32)
        sheet[0:4, 0:4] = 1.0
        for name, frames, columns, rows, bw, bh in blocks:
            x0, y0 = places[name]
            h, w = frames[0].shape[:2]
            for i, frame in enumerate(frames):
                x, y = x0 + (i % columns) * (w + GAP), y0 + (i // columns) * (h + GAP)
                sheet[y:y + h, x:x + w] = frame
            entry = {"page": page, "x": x0, "y": y0, "w": w, "h": h}
            if len(frames) > 1:
                entry.update(frames=len(frames), columns=columns, step=GAP)
            atlas["pictures"][name] = entry
        file = os.path.join(TARGET, page + ".png")
        Image.fromarray((np.clip(sheet, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA").save(file, optimize=True)
        atlas["pages"][page] = {"width": width, "height": height}
        if page in wet:
            atlas["pages"][page]["wet"] = True
        print("%-10s %4d x %-4d %7.0f KB  %s" % (page, width, height, os.path.getsize(file) / 1024, " ".join(places)))
    with open(os.path.join(TARGET, "atlas.json"), "w") as f:
        json.dump(atlas, f, indent="\t")
        f.write("\n")


if __name__ == "__main__":
    from bake import SHEETS, WET
    pack(SHEETS, WET)
