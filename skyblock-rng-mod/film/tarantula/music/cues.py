"""What happens when in the film: the moments of TarantulaStory."""
BURST, LEAVE, END = 2.7, 5.9, 7.0
LENGTH = 8.4

# When something kicks in the cocoon (from which side, how hard), and the steps in which its wrapping tears.
KICKS = [(0.70, 0.2, 0.09), (1.06, -0.6, 0.13), (1.47, 0.7, 0.15), (1.83, -0.1, 0.15), (2.11, -0.8, 0.16), (2.34, 0.4, 0.17), (2.52, -0.3, 0.19)]
TEARS = (1.10, 1.52, 1.87, 2.15, 2.38)


def hearts():
    """The heart in the cocoon: slow, then faster."""
    at, step, out = 0.40, 0.50, []
    while at < BURST - 0.05:
        out.append(round(at, 3)); at += step; step *= 0.88
    return out
