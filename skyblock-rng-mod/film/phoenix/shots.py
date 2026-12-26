import sys, time
import numpy as np
from PIL import Image
from render import Studio
import film
from titles import overlay, before
out, W, grade, stage = sys.argv[1], int(sys.argv[2]), sys.argv[3], int(sys.argv[4])
ts = [float(x) for x in sys.argv[5].split(",")]
cols = int(sys.argv[6]) if len(sys.argv) > 6 else 4
q = int(sys.argv[7]) if len(sys.argv) > 7 else 0
H = W * 9 // 16
s = Studio(W, H, cosmos=q, scale=1.0 if q else 0.75)
tiles = []
for t in ts:
    a = time.time()
    tex = film.picture(s, t, grade, stage)
    im = s.read(tex).copy()
    tiles.append(before(overlay(im, t, film.DROP + 0.7, film.LEAVE + 0.25), film.game(t)) if stage >= 2 else im)
    print(t, round(time.time() - a, 2), end="  ", flush=True)
while len(tiles) % cols:
    tiles.append(np.zeros_like(tiles[0]))
Image.fromarray(np.vstack([np.hstack(tiles[i:i + cols]) for i in range(0, len(tiles), cols)])).save(out, quality=88)
print()
