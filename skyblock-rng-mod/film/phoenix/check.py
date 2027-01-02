"""Looks for faults in the finished film: check.py page/film.mp4

Pictures that differ from both neighbours (flicker), dark gaps, and colours that do not belong into a fire: dim yellow
that reads as olive, green, blue. The first second is left out there: it still shows the game."""
import subprocess
import sys
import numpy as np

W, H, FPS = 320, 180, 30
raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", sys.argv[1], "-vf", f"scale={W}:{H}:flags=area", "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], capture_output=True, check=True).stdout
v = np.frombuffer(raw, np.uint8).reshape(-1, H, W, 3).astype(np.float32)
light = v @ np.array([0.30, 0.59, 0.11], np.float32)
step = np.abs(np.diff(light, axis=0)).mean((1, 2))
two = np.abs(light[2:] - light[:-2]).mean((1, 2))
odd = np.minimum(step[:-1], step[1:]) - two
at = lambda i: round(float(i) / FPS, 2)
print("pictures", len(v))
print("flicker:", [(at(i + 1), round(float(odd[i]), 1)) for i in np.argsort(-odd)[:8] if odd[i] > 0.8] or "none")
dark = [i for i in range(len(v)) if light[i].max() < 40]
runs = []
for i in dark:
    if runs and runs[-1][1] == i - 1: runs[-1][1] = i
    else: runs.append([i, i])
print("dark from - to:", [(at(a), at(b)) for a, b in runs])
GAME = FPS
r, g, b = v[GAME:, ..., 0], v[GAME:, ..., 1], v[GAME:, ..., 2]
for name, m in (("olive", (r > 60) & (r < 200) & (g > 0.76 * r) & (b < 0.6 * g)), ("green over red", (g > r * 1.03) & (g > 40)), ("blue over red", (b > r * 1.05) & (b > 40)), ("lemon", (r > 150) & (g > 0.92 * r) & (b < 0.45 * g))):
    s = m.mean((1, 2)) * 100
    print(f"{name}: {s.mean():.4f} % on average, worst {s.max():.2f} % at {at(s.argmax() + GAME)} s")
