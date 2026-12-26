"""python view.py out.png name...: the baked frames of films on a dark ground, to look at them."""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

from pack import load

tint = {"crown": (0.0, 0.66, 0.42), "splat": (0.72, 0.1, 0.85), "slosh": (0.72, 0.1, 0.85), "calm": (0.72, 0.1, 0.85), "drop": (0.0, 0.66, 0.42), "tear": (0.0, 0.66, 0.42)}
rows = []
for name in sys.argv[2:]:
    frames = load(name)
    shine = load(name + "_shine") if os.path.isdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), "out", name + "_shine")) else None
    step = max(1, len(frames) // 12)
    strip = []
    for i in range(0, len(frames), step):
        f = frames[i][..., :4].copy()
        ground = np.full(f.shape[:2] + (3,), (0.07, 0.06, 0.12), np.float32)
        color = f[..., :3] * np.array(tint.get(name, (1, 1, 1)), np.float32)
        picture = color + ground * (1 - f[..., 3:4])
        if shine:
            s = shine[i]
            picture = s[..., :3] + picture * (1 - s[..., 3:4])
        strip.append(np.clip(picture, 0, 1))
    row = np.concatenate(strip, axis=1)
    image = Image.fromarray((row * 255).astype(np.uint8))
    ImageDraw.Draw(image).text((3, 3), "%s %d x %s" % (name, len(frames), frames[0].shape[:2]), fill=(255, 255, 0))
    rows.append(image)
width = max(r.width for r in rows)
out = Image.new("RGB", (width, sum(r.height for r in rows)))
y = 0
for r in rows:
    out.paste(r, (0, y))
    y += r.height
if out.width > 2000:
    out = out.resize((2000, out.height * 2000 // out.width), Image.LANCZOS)
out.save(sys.argv[1])
