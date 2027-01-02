"""The sound of the first seconds as a picture for the concept page: time to the right, high notes on top, bright is loud.
picture.py <font for the labels>"""
import sys
import numpy as np, soundfile
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import gaussian_filter
import score                     # knows where film.py lies
import film
W, H, TO = 1280, 720, 6.35
x, sr = soundfile.read("phoenix.wav", always_2d=True)
m = np.pad(x[:int((TO + 1) * sr)].mean(1), 8192)
f = np.geomspace(45, 9000, H)[::-1]; at = 8192 + (np.arange(W) + 0.5) / W * TO * sr
n = 4096; win = np.hanning(n)
s = np.stack([np.abs(np.fft.rfft(m[int(a) - n // 2:int(a) - n // 2 + n] * win)) for a in at], 1) / win.sum() * 2
k = f * n / sr; i = k.astype(int); g = (k - i)[:, None]; im = s[i] * (1 - g) + s[i + 1] * g
d = 20 * np.log10(im + 1e-7) + 4.0 * np.log2(f / 1000)[:, None]
v = np.clip((gaussian_filter(d, (1.6, 0.8)) + 78) / 52, 0, 1) ** 1.25
ramp = np.array([[5, 2, 2], [58, 10, 5], [150, 26, 8], [236, 92, 18], [255, 190, 66], [255, 240, 205]], float)
k = v * 5; i = np.minimum(k.astype(int), 4); g = (k - i)[..., None]
out = Image.fromarray((ramp[i] * (1 - g) + ramp[i + 1] * g).astype(np.uint8)); d = ImageDraw.Draw(out)
font = ImageFont.truetype(sys.argv[1], 68)
pause = (film.CRY + 1.95, film.shown(film.BEATS[0]) - 0.26)
for a, text in ((film.CRY + 0.85, "Schrei"), (sum(pause) / 2, "Pause"), (film.shown(film.BEATS[1]) + 0.05, "Flügel")):
    d.text((a / TO * W, 668), text, font=font, fill=(255, 226, 179), anchor="mm", stroke_width=6, stroke_fill=(11, 4, 3))
out.save("../page/ton.webp", quality=90); out.resize((320, 180), Image.LANCZOS).save("../page/ton_klein.webp", quality=86)
