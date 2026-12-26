"""What happens when in the film: the moments of TarantulaStory, and where things are for the one who looks through the camera."""
SHADOW, DESCENT, FREE, CAUGHT, SHRIEK = 2.9, 4.4, 4.52, 5.10, 5.86
BLOW, LEAP, CLOSE, HIT, BEHIND, LANDED = 6.6, 6.80, 7.06, 7.30, 7.66, 7.98
SNAP, FALLEN, COCOON, CLOSER, BURST = 9.15, 9.62, 10.1, 11.35, 13.2
SWORD, LEAVE, END = 15.05, 17.9, 19.2
LENGTH = 20.8

# The small ones in the dark. Size; when the eyes open, at which angle (left is less than 0) and how far away; the same
# for when they flee and for when they are back.
BROOD = [(1.00, (0.75, -14, 17.8), (9.62, 109, 4.6), (18.02, -21, 13.3)), (0.95, (1.15, 18, 17.5), (10.00, -80, 6.2), (18.25, 21, 13.8)),
         (0.85, (1.40, -25, 14.7), (10.39, -26, 11.7), (18.47, -38, 10.9)), (0.90, (1.62, 29, 14.5), (9.90, -54, 8.1), (18.70, 36, 11.6)),
         (0.80, (1.80, -7, 18.9), (10.28, 1, 15.1), (18.20, -12, 15.1)), (0.80, (1.95, 11, 18.8), (9.78, -116, 4.7), (18.43, 10, 15.4)),
         (0.90, (2.08, -34, 12.8), (10.17, -39, 10.8), (18.65, -49, 9.6)), (0.75, (2.18, 25, 16.9), (9.67, -70, 8.8), (18.16, 28, 14.1)),
         (0.70, (2.27, -16, 17.6), (10.06, 121, 5.0), (18.38, -22, 14.3)), (0.70, (2.35, 3, 19.1), (10.44, 14, 15.1), (18.61, 0, 15.8)),
         (0.85, (2.42, 40, 12.1), (9.95, -39, 10.5), (18.11, 50, 10.2)), (0.60, (2.48, -11, 18.2), (10.33, -4, 15.2), (18.34, -17, 15.0)),
         (0.60, (2.53, 15, 18.4), (9.84, -94, 8.0), (18.56, 15, 15.6)), (0.65, (2.58, -29, 16.2), (10.23, -26, 14.3), (18.07, -40, 13.3)),
         (0.60, (2.62, 8, 18.6), (9.73, -124, 5.9), (18.29, 6, 15.6)), (0.60, (2.66, 35, 14.9), (10.11, 50, 11.7), (18.52, 41, 13.0))]
# Her own eyes: four pairs that light up and go out one after the other.
EYES = (5.36, 5.48, 5.62, 5.74)
BLIND = (8.30, 8.43, 8.56, 8.69)
# Her legs curl up, each a little after the other.
LEGS = [round(8.52 + 0.055 * i, 3) for i in range(8)]
# The cocoon: when something kicks in it (from which side, how hard), and when its bands tear.
KICKS = [(11.50, 0.2, 0.10), (11.83, -0.6, 0.13), (12.20, 0.7, 0.15), (12.46, -0.1, 0.15), (12.66, -0.8, 0.16), (12.82, 0.4, 0.17), (12.96, -0.3, 0.18), (13.08, 0.5, 0.20)]
TEARS = (11.85, 12.22, 12.48, 12.67, 12.81, 12.91, 12.99, 13.06, 13.12)
STEPS = (13.365, 13.531, 13.696)


def hearts():
    """The heart in the cocoon: slow, then faster."""
    at, step, out = 10.45, 0.62, []
    while at < BURST - 0.05:
        out.append(round(at, 3)); at += step; step *= 0.88
    return out
