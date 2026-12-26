"""Joins the three pieces: the collapse, the loudness of every moment, the last hand of the desk."""
from score import *
import film
import voices
from concurrent.futures import ProcessPoolExecutor
SPACE = hall(5.2, 0.75, 13, 0.04, 1.4)
WANT = [(20, -4.0), (45, -1.0), (90, 0.0), (180, -3.0), (360, -5.0), (720, -7.0), (1450, -10.0), (2900, -13.5), (5800, -18.0), (11500, -24.0), (18000, -34.0)]     # power per octave


def match(x, a, b, much=0.5, most=4.0):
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
    put(quiet, heart(1.0), 14.0, 0.24); put(quiet, heart(1.0), 14.5, 0.34)
    y += quiet
    first = first.copy(); first *= np.linspace(1, 0, len(first))[:, None]
    back = wash(np.vstack([first, np.zeros((SR, 2))]), SPACE)[::-1][-int(0.46 * SR):]
    back = back * np.linspace(0, 1, len(back))[:, None] ** 2.0
    put(y, back / np.abs(back).max(), 14.52, 0.26)
    y[int(14.98 * SR):] = 0
    return y


# (time, loudness, measured from, to): what the ear is meant to feel. Calm: about four decibels below a loud film trailer,
# and between the great moments a good deal less. Until the wings are heard there is nothing at all.
RIDE = {"A": [(3.0, -44, 0, .3), (3.6, -36, 0, .3), (4.05, -27, 0, .4), (4.6, -24.5, 0, .4), (5.2, -22.5, 0, .5), (6.1, -21.5, 0, .5), (6.8, -22.5, 0, .3), (7.3, -27, 0, .3), (7.8, -34, 0, .3), (8.4, -44, 0, .3)],
        "B": [(7.0, -34, 0, .3), (7.5, -32, 0, .3), (8.35, -25, -.2, .05), (8.45, -33, 0, .04), (8.5, -21.5, 0, .4), (8.95, -26, -.1, 0), (9.05, -20.0, 0, .4), (9.7, -22, 0, .3), (10.3, -25, 0, .4), (10.9, -23.5, -.3, 0), (11.05, -19.5, 0, .4), (11.6, -21, 0, .3), (12.1, -19.5, 0, .3), (12.9, -15.0, -.2, .05), (13.0, -15.0, -.1, .1)],
        "C": [(15.0, -11.5, 0, .35), (15.6, -16.5, 0, .3), (16.3, -24.5, 0, .3), (16.8, -24.5, 0, .3), (17.6, -21.5, 0, .3), (18.4, -17.0, -.2, .05), (18.5, -13.5, 0, .4), (19.2, -15.5, 0, .5), (20.4, -15.8, -.4, 0), (20.5, -14.6, 0, .4), (21.4, -15.4, -.4, 0), (22.5, -14.3, 0, .4), (24.4, -14.8, -.5, 0), (25.4, -14.4, -.5, 0), (26.45, -14.4, -.4, 0), (26.5, -13.8, 0, .4), (27.3, -16.5, 0, .4), (28.4, -22, 0, .4), (29.3, -30, 0, .4)]}


# The breath before the great strokes: the music holds back for a moment, so that the stroke lands without being loud.
BREATH = {"A": [], "B": [], "C": [(18.5, 0.55), (26.5, 0.55)]}


CALL = -16.5        # how loud the cry is: it comes out of silence, so it needs no more


def breathe(x, at):
    g = np.ones(N)
    for t, low in at:
        g *= np.interp(T, [t - 0.17, t - 0.055, t - 0.010, t - 0.001], [1.0, low, low, 1.0])
    return x * g[:, None]


def hand(job):
    key, x, a, b = job
    x, d = match(x, a, b)
    x = x * db({"A": -11.0, "B": -3.0, "C": -9.0}[key])
    x, g = ride(x, RIDE[key], 14.0)
    x = breathe(x, BREATH[key])
    if key == "A":
        x = x * np.clip((T - 2.9) / 0.1, 0, 1)[:, None]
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
    # The wings are not touched by the hand on the fader: they are as loud as they are near.
    wings = np.load("raw_W.npy").astype(float)
    print("beats of the wings:", " ".join(f"{t:g}: {moment_(wings, 0.3)[int((t - 0.03) * SR):int((t + 0.12) * SR)].max():.1f}" for t in (2.5, 3.25, 4.0, 4.75, 5.5, 6.25, 7.0, 7.75, 18.5, 26.57)),
          "| music there:", " ".join(f"{moment_(out['A'], 0.3)[int((t - 0.03) * SR):int((t + 0.12) * SR)].max():.1f}" for t in (3.25, 4.0, 4.75, 5.5, 6.25, 7.0)))
    out["A"] = limit(out["A"] + wings * (T < 10.0)[:, None], -1.2); out["C"] = limit(out["C"] + wings * (T > 15.0)[:, None], -1.2)
    total = limit(sum(out.values()), -1.0)
    # The film stands still in the black: there the phoenix cries, and then for a moment there is nothing at all.
    call = voices.cry_in(hall(3.4, 0.45, 31, 0.045, 1.5)); call *= db(CALL - moment_(np.vstack([call, np.zeros((SR, 2))]), 0.3).max())
    at = int(film.HOLD * SR); total = np.vstack([total[:at], np.zeros((int(film.WAIT * SR), 2)), total[at:]])
    put(total, call, film.CRY); total = limit(total, -1.0)
    end = 31.0 + film.WAIT; cut = int(end * SR)
    total = total[:cut] * np.clip((end - np.arange(cut) / SR) / 1.6, 0, 1)[:, None]
    soundfile.write("phoenix.wav", total, SR, subtype="PCM_24")
    for key, a_, b_ in (("A", 0, 10.5), ("B", 7.0, 15.0), ("C", 15.0, 31.0)):
        s = out[key][int(a_ * SR):int(b_ * SR)]
        soundfile.write(f"piece_{key}.wav", s * np.clip((len(s) - np.arange(len(s))) / SR / (1.0 if key != "B" else 0.01), 0, 1)[:, None], SR, subtype="PCM_24")
    print("all: %.1f LUFS, range %.1f, peak %.1f" % loudness(total))
