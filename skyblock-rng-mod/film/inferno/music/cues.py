"""What happens when in the film: the moments of InfernoStory, and where its dice touch the floor."""
STRIKE, STRIKE_SECOND, LIES, EDGE, SLAP, NUMBER, CRACK, BURST, LEAVE, END = 0.85, 1.02, 2.12, 2.24, 3.52, 3.68, 4.02, 4.50, 7.10, 7.60
LENGTH = 9.0

# (when, how far to the side in degrees, how hard)
BOUNCES = [(1.646, -24, 0.8), (1.724, 20, 0.7), (1.920, -14, 0.5), (2.030, 14, 0.5), (2.12, -12, 0.35), (2.24, 8, 0.4)]
# The cracks run through the dice in these steps.
CRACKS = [(4.02, -14, 0.5), (4.13, 16, 0.6), (4.23, -8, 0.7), (4.31, 10, 0.85), (4.38, 0, 1.0)]
