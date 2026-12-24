"""Renders the draft film: movie.py <width> <grade> <stage> <cosmos quality> <name> part <i> <n>; join.sh puts the parts together."""
import sys, os, time, subprocess
import numpy as np
W, grade, stage, q, name = int(sys.argv[1]), sys.argv[2], int(sys.argv[3]), int(sys.argv[4]), sys.argv[5]
H = W * 9 // 16
FPS = 30
LONG = 30.0            # the last chord may ring in the dark
import film
total = int(film.END * FPS)
if sys.argv[6] in ("part", "piece"):
    from render import Studio
    from titles import overlay, before
    i, n = (int(sys.argv[7]), int(sys.argv[8])) if sys.argv[6] == 'part' else (0, 1)
    # By weight: some pictures take longer than others.
    ts = np.arange(total) / FPS
    cost = np.array([0.16 + 0.10 * (film.bird(t) is not None) + 0.13 * (film.shutter(t)[1] - 1) + 0.10 * (8.5 < t < 13.9) + 0.15 * (15 < t < 18.4) for t in ts])
    edge = np.searchsorted(np.cumsum(cost) / cost.sum(), np.linspace(0, 1, n + 1)); edge[0], edge[-1] = 0, total
    mine = range(edge[i], edge[i + 1])
    if sys.argv[6] == 'piece':        # only some seconds: piece <from> <to>
        mine = range(int(round(float(sys.argv[7]) * FPS)), int(round(float(sys.argv[8]) * FPS))); i = 'p' + sys.argv[7]
    s = Studio(W, H, cosmos=q, scale=1.0)
    out = subprocess.Popen(["ffmpeg", "-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-preset", "veryfast", "-qp", "8", "-pix_fmt", "yuv444p",
                            "-threads", "1", f"{name}_{i}.mkv"], stdin=subprocess.PIPE)
    a = time.time()
    for k, f in enumerate(mine):
        t = f / FPS
        im = s.read(film.picture(s, t, grade, stage)).copy()
        if stage >= 2:
            im = before(overlay(im, t, film.DROP + 0.7, film.LEAVE + 0.02), film.game(t))
        out.stdin.write(im.tobytes())
        if k % 40 == 0:
            print(i, f"{k}/{len(mine)}", round(time.time() - a), "s", flush=True)
    out.stdin.close(); out.wait()
    print(i, "done", round(time.time() - a), "s", flush=True)
