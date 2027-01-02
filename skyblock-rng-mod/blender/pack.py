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
# Between two pictures on a sheet: enough for the sheet at a quarter of its size.
GAP = 4
# The white spot in the corner of every sheet, for plain shapes: as big as a block of a JPEG, so it stays white.
WHITE = 8
# Every graphics card can hold a sheet this tall.
TALLEST = 4096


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


def plates(shots, folder):
    """The painted sets of the films: a JPEG for each camera, a grey cut-out of what stands before the actors, and the
    camera's numbers."""
    target = os.path.join(TARGET, "plates")
    os.makedirs(target, exist_ok=True)
    out = {}
    for film, cameras in shots.items():
        for name, shot in cameras.items():
            source = os.path.join(folder, "%s_%s" % (film, name))
            if not os.path.isfile(source + ".png"):
                continue
            picture = Image.open(source + ".png")
            file = os.path.join(target, "%s_%s.jpg" % (film, name))
            picture.save(file, quality=88, subsampling=1, optimize=True, progressive=False)
            entry = {"width": picture.width, "height": picture.height, **shot.record()}
            size = os.path.getsize(file)
            if os.path.isfile(source + "_mask.png"):
                mask = Image.open(source + "_mask.png")
                solid = np.asarray(mask) > 6
                rows, columns = np.flatnonzero(solid.any(1)), np.flatnonzero(solid.any(0))
                if len(rows):
                    # On even numbers, so half the size still fits.
                    x0, y0 = int(columns[0]) & ~1, int(rows[0]) & ~1
                    x1, y1 = min(mask.width, int(columns[-1]) + 2 & ~1), min(mask.height, int(rows[-1]) + 2 & ~1)
                    cut = file[:-4] + "_mask.png"
                    mask.crop((x0, y0, x1, y1)).save(cut, optimize=True)
                    entry["cutout"] = [x0, y0, x1 - x0, y1 - y0]
                    size += os.path.getsize(cut)
            out["%s_%s" % (film, name)] = entry
            print("%-16s %4d x %-4d %7.0f KB" % (film + "_" + name, picture.width, picture.height, size / 1024))
    return out


def trim(frame):
    """The part of a picture that is not empty, with a pixel of nothing around it, so its edge stays soft."""
    there = frame.max(axis=2) > 0.6 / 255
    rows, columns = np.flatnonzero(there.any(1)), np.flatnonzero(there.any(0))
    if not len(rows):
        return 0, 0, 2, 2
    h, w = there.shape
    return max(0, int(columns[0]) - 1), max(0, int(rows[0]) - 1), min(w, int(columns[-1]) + 2), min(h, int(rows[-1]) + 2)


def arrange(sizes):
    """Places for rectangles on the smallest sheet: each goes as high up as it fits, the tallest first."""
    order = sorted(range(len(sizes)), key=lambda i: (-sizes[i][1], -sizes[i][0]))
    best = None
    for width in (256, 512, 1024, 1536, 2048, 3072, 4096):
        if width < max(w for w, _ in sizes) + GAP:
            continue
        # The skyline: how far down each column is taken. The first corner belongs to the white spot.
        sky = np.zeros(width, int)
        sky[:WHITE] = WHITE
        places = [None] * len(sizes)
        for i in order:
            w, h = sizes[i][0] + GAP, sizes[i][1] + GAP
            reach = min(w, width)
            tops = np.lib.stride_tricks.sliding_window_view(sky, reach).max(axis=1)
            x = int(tops.argmin())
            y = int(tops[x])
            places[i] = (x, y)
            sky[x:x + reach] = y + h
        height = math.ceil(int(sky.max()) / 64) * 64
        if height <= TALLEST and (best is None or width * height < best[0] * best[1]):
            best = (width, height, places)
    if best is None:
        raise SystemExit("Too much for one sheet")
    return best


def pack(sheets, wet=(), shots=None, photos=()):
    os.makedirs(TARGET, exist_ok=True)
    atlas = {"pages": {}, "pictures": {}}
    for page, names in sheets.items():
        books = {name: load_wet(name) if page in wet else load(name) for name in names if os.path.isdir(os.path.join(OUT, name))}
        if not books:
            raise SystemExit("Nothing is baked for the sheet %s" % page)
        cuts = [(name, i, frame, trim(frame)) for name, frames in books.items() for i, frame in enumerate(frames)]
        width, height, places = arrange([(x1 - x0, y1 - y0) for _, _, _, (x0, y0, x1, y1) in cuts])
        sheet = np.zeros((height, width, 4), np.float32)
        sheet[0:WHITE, 0:WHITE] = 1.0
        for name, frames in books.items():
            h, w = frames[0].shape[:2]
            atlas["pictures"][name] = {"page": page, "size": [w, h], "frames": []}
        for (name, _, frame, (x0, y0, x1, y1)), (x, y) in zip(cuts, places):
            sheet[y:y + y1 - y0, x:x + x1 - x0] = frame[y0:y1, x0:x1]
            atlas["pictures"][name]["frames"].append([x, y, x1 - x0, y1 - y0, x0, y0])
        pixels = (np.clip(sheet, 0, 1) * 255 + 0.5).astype(np.uint8)
        atlas["pages"][page] = {"width": width, "height": height}
        if page in wet:
            atlas["pages"][page]["wet"] = True
        files = [os.path.join(TARGET, page + end) for end in ((".jpg", "_cover.jpg") if page in photos else (".png",))]
        for end in (".png", ".jpg", "_cover.jpg"):
            if os.path.isfile(os.path.join(TARGET, page + end)):
                os.remove(os.path.join(TARGET, page + end))
        if page in photos:
            Image.fromarray(pixels[..., :3], "RGB").save(files[0], quality=92, subsampling=0, optimize=True)
            Image.fromarray(pixels[..., 3], "L").save(files[1], quality=92, optimize=True)
            atlas["pages"][page]["photo"] = True
            if (pixels[..., :3].max(2).astype(int) - pixels[..., 3]).max() > 2:
                atlas["pages"][page]["glows"] = True
        else:
            Image.fromarray(pixels, "RGBA").save(files[0], optimize=True)
        print("%-10s %4d x %-4d %7.0f KB  %s" % (page, width, height, sum(map(os.path.getsize, files)) / 1024, " ".join(books)))
    atlas["plates"] = plates(shots or {}, os.path.join(OUT, "plates"))
    with open(os.path.join(TARGET, "atlas.json"), "w") as f:
        json.dump(atlas, f, indent="\t")
        f.write("\n")


def replace(film, cameras):
    """Only the painted sets of one film: every other picture stays as it is."""
    with open(os.path.join(TARGET, "atlas.json")) as f:
        atlas = json.load(f)
    others = {name: plate for name, plate in atlas["plates"].items() if not name.startswith(film + "_")}
    atlas["plates"] = {**others, **plates({film: cameras}, os.path.join(OUT, "plates"))}
    with open(os.path.join(TARGET, "atlas.json"), "w") as f:
        json.dump(atlas, f, indent="\t")
        f.write("\n")


if __name__ == "__main__":
    from bake import PHOTOS, SHEETS, WET, shots
    if len(sys.argv) > 1:
        for wanted in sys.argv[1:]:
            replace(wanted, shots()[wanted])
    else:
        pack(SHEETS, WET, shots(), PHOTOS)
