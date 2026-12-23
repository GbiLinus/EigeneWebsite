package dev.rngdropfx.fx;

/**
 * The pulse of the Tiki tower's music, {@code music/tiki_lagoon.py}: sixteenths of 0.15 s, so half a bar lasts 1.2 s, as
 * long as one row of the tower. The lagoon is quiet; the first stroke of the big drum comes with the tower out of the
 * water, and from the first row on the drum plays its figure. The picture pulses with it.
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class TikiBeat {
	/** Seconds per step (a sixteenth note). */
	static final float STEP = 0.15F;
	/** The step on which the tower breaks through the water, and the one on which the first row begins. */
	static final int RISE = 8;
	static final int CLIMB = 16;
	/** The strokes of the big drum in two bars; the same as KICKS in {@code music/tiki_lagoon.py}. */
	private static final int LOOP = 32;
	private static final int[] KICKS = {0, 6, 8, 14, 16, 22, 26, 28};

	private TikiBeat() {
	}

	/** True if the big drum plays on a step, counted from the start of the music. */
	static boolean kick(int step) {
		if (step < CLIMB) {
			return step == RISE;
		}
		int in = (step - CLIMB) % LOOP;
		for (int kick : KICKS) {
			if (kick == in) {
				return true;
			}
		}
		return false;
	}

	/** Note-block pitch of a semitone (0 to 24, 12 is the middle), 0.5 to 2. */
	static float pitch(int semitone) {
		return (float) Math.pow(2.0, (Math.max(0, Math.min(24, semitone)) - 12) / 12.0);
	}
}
