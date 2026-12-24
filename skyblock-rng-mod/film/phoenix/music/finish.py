"""Joins the three pieces: the collapse, the loudness of every moment, the last hand of the desk."""
from score import *
from concurrent.futures import ProcessPoolExecutor
SPACE = hall(5.2, 0.75, 13, 0.04, 1.4)
WANT = [(20, -4.0), (45, -1.0), (90, 0.0), (180, -3.0), (360, -5.0), (720, -7.0), (1450, -10.0), (2900, -13.5), (5800, -18.0), (11500, -24.0), (18000, -34.0)]     # power per octave


def match(x, a, b, much=0.65, most=6.0):
    """Moves the balance of low and high towards that of a big orchestra on film: gently, and never by much."""
    s = x[int(a * SR):int(b * SR)].mean(1)
    f, p = signal.welch(s, SR, nperseg=8192)
    mids = np.array([m for m, _ in WANT]); goal = np.array([g for _, g in WANT])
    have = np.array([10 * np.log10(p[(f >= m / 1.41) & (f < m * 1.41)].sum() + 1e-15) for m in mids])
    d = goal - have
    d -= np.average(d, weights=[0, 1, 1, 1, 1, 1, 1, 1, .5, .2, 0])
    d = np.clip(d * much, -most, most)
    grid = np.concatenate([[0], np.geomspace(20, SR / 2, 200)]); gain = np.interp(np.log(np.maximum(grid, 15)), np.log(mids), d)
    h = signal.firwin2(4097, grid, db(gain), fs=SR)
    return signal.oaconvolve(x, h[:, None], axes=0)[2048:2048 + len(x)], np.round(d, 1)


def collapse(b, first):
    u = np.clip((T - 13.0) / 0.84, 0, 1)
    speed = np.where(T < 13.0, 1.0, np.maximum(0.0, 1 - u ** 1.35))
    way = np.cumsum(speed) / SR
    way = np.where(T < 13.0, T, 13.0 + (way - way[int(13.0 * SR)]))
    stop = np.column_stack([np.interp(way, T, b[:, k]) for k in (0, 1)])
    fade = np.where(T < 13.0, 1.0, np.clip(1 - u, 0, 1) ** 0.6)
    k = np.where(T < 13.0, 0.0, u ** 0.8)[:, None]
    y = (stop * (1 - k) + band(stop, None, 900, 1) * k) * fade[:, None]
    y[int(13.84 * SR):] = 0
    suck = np.zeros((N, 2)); put(suck, whoosh(0.80, 0.03, 200, 6200, 34, (0, 0), 2.6), 13.02, 0.16)
    y += suck
    y += wash(np.where((T > 13.3)[:, None] & (T < 13.84)[:, None], y, 0), SPACE) * 0.06       # what the hall remembers
    quiet = np.zeros((N, 2))
    bell_run(["A6"], 13.84, 0.1, quiet, 0.020); bell_run(["D7"], 13.84, 0.1, quiet, 0.010)
    quiet += wash(quiet, SPACE) * 0.6
    put(quiet, heart(1.0), 14.0, 0.40); put(quiet, heart(1.0), 14.5, 0.55)
    y += quiet
    first = first.copy(); first *= np.linspace(1, 0, len(first))[:, None]
    back = wash(np.vstack([first, np.zeros((SR, 2))]), SPACE)[::-1][-int(0.46 * SR):]
    back = back * np.linspace(0, 1, len(back))[:, None] ** 2.0
    put(y, back / np.abs(back).max(), 14.52, 0.26)
    y[int(14.98 * SR):] = 0
    return y


# (time, loudness, measured from, to): what the ear is meant to feel.
RIDE = {"A": [(0.0, -31, 0, .5), (1.0, -28.5, 0, .5), (2.0, -25, 0, .5), (2.8, -20, -.2, .1), (2.95, -25, 0, .3), (3.45, -20, -.2, .05), (3.6, -21, 0, .2), (3.97, -14.5, -.2, 0), (4.0, -11.5, 0, .3), (4.5, -13.2, 0, .5), (5.0, -13, 0, .5), (6.0, -12.6, 0, .5), (6.9, -13.0, -.3, 0), (7.05, 0, None, 0), (7.6, -4, None, 0), (9.0, -4, None, 0)],
        "B": [(7.0, -27, 0, .3), (7.5, -27, 0, .3), (8.35, -19, -.2, .05), (8.45, -30, 0, .04), (8.5, -17.5, 0, .4), (8.95, -21, -.1, 0), (9.0, -12.0, 0, .3), (9.4, -14, 0, .3), (10.2, -23, 0, .4), (10.9, -20.5, -.3, 0), (11.0, -12.0, 0, .3), (11.45, -17, 0, .3), (12.0, -15.5, 0, .3), (12.9, -10.8, -.2, .05), (13.0, -10.8, -.1, .1)],
        "C": [(15.0, -8.0, 0, .35), (15.6, -13, 0, .3), (16.3, -22, 0, .3), (16.8, -22, 0, .3), (17.6, -18, 0, .3), (18.4, -11.5, -.2, .05), (18.5, -8.8, 0, .4), (19.2, -11.0, 0, .5), (20.4, -11.2, -.4, 0), (20.5, -10.2, 0, .4), (21.4, -11.0, -.4, 0), (22.5, -10.0, 0, .4), (24.4, -10.6, -.5, 0), (25.4, -10.0, -.5, 0), (26.45, -9.4, -.4, 0), (26.5, -8.0, 0, .4), (27.3, -12.5, 0, .4), (28.5, -24, 0, .4), (29.5, -33, 0, .4)]}


# The breath before the great strokes: the roll holds back for a moment, so that the stroke lands.
BREATH = {"A": [(4.0, 0.42)], "B": [(9.0, 0.6), (11.0, 0.5)], "C": [(18.5, 0.30), (20.5, 0.62), (22.5, 0.66), (26.5, 0.30)]}


def breathe(x, at):
    g = np.ones(N)
    for t, low in at:
        g *= np.interp(T, [t - 0.17, t - 0.055, t - 0.010, t - 0.001], [1.0, low, low, 1.0])
    return x * g[:, None]


def hand(job):
    key, x, a, b = job
    x, d = match(x, a, b)
    x = x * db({"A": -10.0, "B": -9.0, "C": -9.0}[key])
    x, g = ride(x, RIDE[key], 14.0)
    x = breathe(x, BREATH[key])
    x = warm(x, 0.55) if key != "B" else np.where(T[:, None] < 13.0, warm(x, 0.55), x * 0.55 / np.tanh(0.55))
    y = limit(x, -1.2)
    red = 20 * np.log10(np.abs(x).max() + 1e-9) + 1.2
    return key, y, f"{key}: balance {d} | rides {g} | over the ceiling by {red:.1f} dB"


if __name__ == "__main__":
    raw = {k: np.load(f"raw_{k}.npy").astype(float) for k in "ABC"}
    b = collapse(raw["B"], raw["C"][int(15.0 * SR):int(17.2 * SR)])
    out = {}
    with ProcessPoolExecutor(3) as pool:
        for key, y, text in pool.map(hand, [("A", raw["A"], 4, 7), ("B", b, 9, 13), ("C", raw["C"], 18.5, 26.5)]):
            out[key] = y; print(text)
    total = limit(sum(out.values()), -1.0)
    end = 31.0; cut = int(end * SR)
    total = total[:cut] * np.clip((end - np.arange(cut) / SR) / 1.6, 0, 1)[:, None]
    soundfile.write("phoenix.wav", total, SR, subtype="PCM_24")
    for key, a_, b_ in (("A", 0, 10.5), ("B", 7.0, 15.0), ("C", 15.0, 31.0)):
        s = out[key][int(a_ * SR):int(b_ * SR)]
        soundfile.write(f"piece_{key}.wav", s * np.clip((len(s) - np.arange(len(s))) / SR / (1.0 if key != "B" else 0.01), 0, 1)[:, None], SR, subtype="PCM_24")
    print("all: %.1f LUFS, range %.1f, peak %.1f" % loudness(total))
