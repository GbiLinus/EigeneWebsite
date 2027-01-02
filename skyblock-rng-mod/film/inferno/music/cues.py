"""What happens when in the film: the moments of InfernoStory, and where its dice touch the floor. There are four films, one
for each way the throw can go; which one is meant says the environment variable COURSE (low, six, two or devil)."""
import os

COURSE = os.environ.get("COURSE", "two")
# For each die: when it strikes, when it stands on its edge, when it falls. Then: the number, the cracks, the burst, the film fades, the end.
STRIKES, STANDS, FALLS, NUMBER, CRACK, BURST, LEAVE, END = {
    "low": ((0.85,), (2.00,), (3.20,), 3.32, 3.66, 4.10, 6.30, 6.80),
    "six": ((0.85,), (2.00,), (3.20,), 4.72, 5.00, 5.45, 7.95, 8.45),
    "two": ((0.85, 4.55), (2.00, 5.65), (3.20, 6.85), 6.98, 7.36, 7.84, 10.44, 10.94),
    "devil": ((0.85, 4.95, 7.85), (2.00, 6.05, 8.25), (3.20, 7.25, 8.35), 8.50, 9.10, 9.66, 12.60, 13.10),
}[COURSE]
DICE = len(STRIKES)
ASK = 3.62                                       # after a six: does another one come? With the devil: a seventh eye burns through
CALL = STRIKES[1] - 0.52 if DICE > 1 else None   # the camera shows the sky, and the second die falls out of it
LIES = FALLS[-1]
LENGTH = END + 1.4
# How big the end is: 0 for the small drops, 3 for a dye.
SIZE = ("low", "six", "two", "devil").index(COURSE)


def smoothed(u):
    return 0.0 if u <= 0 else u - 0.5 if u >= 1 else u ** 3 - u ** 4 / 2


def slow(since):
    """The time in the world of a die: see InfernoStory.slow."""
    return since - 0.64 * 0.09 * smoothed(since / 0.09) + 0.70 * 0.28 * smoothed((since - 0.46) / 0.28)


def touches(die):
    """When a die touches the floor between its strike and its edge."""
    hops = (0.44, 0.32, 0.22) if die < 2 else (0.26, 0.16)
    world = slow if die < 2 else (lambda since: since)
    full = world(STANDS[die] - STRIKES[die]); out, at = [], 0.0
    for hop in hops[:-1]:
        at += hop * full / sum(hops); low, high = 0.0, STANDS[die] - STRIKES[die]
        for _ in range(40):
            middle = (low + high) / 2
            low, high = (middle, high) if world(middle) < at else (low, middle)
        out.append(STRIKES[die] + high)
    return out


# The cracks run through the dice in these steps: (when, how far to the side in degrees, how hard).
CRACKS = [(CRACK + u * (BURST - CRACK), side, hard) for u, side, hard in ((0.0, -14, 0.5), (0.23, 16, 0.6), (0.44, -8, 0.7), (0.60, 10, 0.85), (0.75, 0, 1.0))]
