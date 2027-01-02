package dev.rngdropfx.fx;

/**
 * Keeps the filmed scenes between 45 and 60 frames per second. It watches how long the frames take
 * and steps the film's quality down when too many are slow, and back up after a long run of fast
 * frames. Each step back up that failed before has to wait longer, so the quality does not flicker
 * between two levels. The plain look is so different from the filmed ones that it only ends between two
 * scenes, never in the middle of one.
 *
 * <p>Levels: 0 is the full look; each higher level leaves out a costly part (see {@link FilmStage});
 * {@link #PLAIN} draws the scene without the film stage.
 */
final class FilmGovernor {
	/** The highest level: the scene is drawn plainly. */
	static final int PLAIN = 4;
	/** Slower than this (45 frames per second) counts as a slow frame. */
	static final float SLOW_MS = 1000.0F / 45.0F;
	/** Faster than this (58 frames per second) counts as a fast frame. */
	static final float FAST_MS = 1000.0F / 58.0F;
	/** A frame rate limit of this or more means no limit, as in the video settings. */
	static final int UNLIMITED = 260;
	/** A pause longer than this is not a frame, unless the one before was as long: the scene was not shown in between. */
	private static final float GAP_MS = 250.0F;
	/** A pause longer than this is never a frame. */
	private static final float LONG_GAP_MS = 1500.0F;
	private static final int WINDOW = 10;
	/** Of the frames in one window, this many slow ones step the quality down. */
	private static final int SLOW_TO_DROP = 6;
	/**
	 * Of the frames in one window, this many slow ones between fast ones make it an uneven one. That is no slow film, but
	 * one that jerks: every fifth picture stays twice as long as the others. A few such windows step the quality down too.
	 */
	private static final int SLOW_TO_JERK = 2;
	private static final int JERKS_TO_DROP = 4;
	/** An uneven film steps down to this level at most: what still jerks then is not the film. */
	private static final int JERK_LEVEL = 2;
	/** Of the frames in one window, this many fast ones make it a good window. */
	private static final int FAST_TO_COUNT = 9;
	/** Good windows in a row before the quality steps up, doubled for every further failure at that level. */
	private static final int GOOD_WINDOWS = 12;

	private final int[] failures = new int[PLAIN + 1];
	private int level;
	private long last;
	private int windowFrames;
	private int slowFrames;
	private int fastFrames;
	private float windowMs;
	private int goodWindows;
	private int jerks;
	private boolean afterGap;

	/** What a level looks like in the settings, see {@link #remembered}. */
	static String remember(int level, String computer) {
		return level + " " + computer;
	}

	/** The level an earlier game found for this computer: the full look if it was another one. Never the plain look: that one is tried anew. */
	static int remembered(String pace, String computer) {
		for (int level = 1; level <= PLAIN; level++) {
			if (remember(level, computer).equals(pace)) {
				return Math.min(level, PLAIN - 1);
			}
		}
		return 0;
	}

	/** Starts at a level that is known to work. */
	void startAt(int known) {
		level = Math.max(0, Math.min(PLAIN - 1, known));
	}

	/** The level to film at now. */
	int level() {
		return level;
	}

	/**
	 * Counts one shown frame.
	 *
	 * @param nanos          the time now, from {@link System#nanoTime()}
	 * @param framerateLimit the game's current frame rate limit; a limit below 45 lowers what counts as slow
	 * @return the level to film this frame at
	 */
	int frame(long nanos, int framerateLimit) {
		long previous = last;
		last = nanos;
		if (previous == 0L) {
			return level;
		}
		float ms = (nanos - previous) / 1.0E6F;
		// One long pause lies between two scenes; one after the other are the frames of a very slow computer.
		boolean gap = ms > GAP_MS;
		boolean pause = gap && (!afterGap || ms > LONG_GAP_MS);
		afterGap = gap;
		if (ms <= 0.0F || pause) {
			if (pause) {
				jerks = 0;
			}
			if (pause && level == PLAIN && mayFilm()) {
				level--;
				goodWindows = 0;
			}
			startWindow();
			return level;
		}
		float limitMs = framerateLimit <= 0 || framerateLimit >= UNLIMITED ? 0.0F : 1000.0F / framerateLimit;
		float slow = Math.max(SLOW_MS, limitMs * 1.15F);
		float fast = Math.max(FAST_MS, limitMs * 1.05F);
		windowFrames++;
		windowMs += ms;
		if (ms > slow) {
			slowFrames++;
		}
		if (ms < fast) {
			fastFrames++;
		}
		if (windowFrames < WINDOW) {
			return level;
		}
		jerks = slowFrames >= SLOW_TO_JERK ? jerks + 1 : Math.max(0, jerks - 1);
		if (slowFrames < SLOW_TO_DROP && jerks >= JERKS_TO_DROP && level < JERK_LEVEL) {
			failures[level]++;
			level++;
			jerks = 0;
			goodWindows = 0;
		} else if (slowFrames >= SLOW_TO_DROP && level < PLAIN) {
			failures[level]++;
			// Far too slow: two steps at once.
			int steps = windowMs / windowFrames > slow * 2.5F ? 2 : 1;
			level = Math.min(PLAIN, level + steps);
			jerks = 0;
			goodWindows = 0;
		} else if (fastFrames >= FAST_TO_COUNT) {
			goodWindows++;
			if (level > 0 && level < PLAIN && mayFilm()) {
				level--;
				goodWindows = 0;
			}
		} else {
			goodWindows = 0;
		}
		startWindow();
		return level;
	}

	/** Whether the frames were fast for long enough to try the next better level. */
	private boolean mayFilm() {
		return goodWindows >= GOOD_WINDOWS << Math.min(3, Math.max(0, failures[level - 1] - 1));
	}

	private void startWindow() {
		windowFrames = 0;
		slowFrames = 0;
		fastFrames = 0;
		windowMs = 0.0F;
	}
}
