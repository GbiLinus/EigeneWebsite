package dev.rngdropfx.fx;

import java.util.Random;

/**
 * The three reels of the slot machine. Every reel is a strip of symbols that runs past the pay line
 * and stops on the dropped item, one reel after another; the last reel takes longest and lets the
 * item pass once before it stops on it.
 *
 * <p>The strips and stops are fixed at the start, so every frame can work out the reels from the
 * time alone. Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class SlotReels {
	static final int REELS = 3;
	/** Seconds after the spin starts at which each reel stops. */
	static final float[] STOPS = {0.95F, 1.55F, 2.6F};
	/** How long a stopped reel rocks back and forth. */
	static final float SETTLE = 0.25F;

	private final int symbols;
	private final int target;
	private final int[][] strips = new int[REELS][];
	private final int[] travel = new int[REELS];

	/**
	 * @param symbols how many different symbols there are (at least 2)
	 * @param target  the symbol all reels stop on
	 */
	SlotReels(int symbols, int target, long seed) {
		if (symbols < 2 || target < 0 || target >= symbols) {
			throw new IllegalArgumentException("Need at least two symbols and a target among them");
		}
		this.symbols = symbols;
		this.target = target;
		Random random = new Random(seed);
		int[] base = {20, 32, 54};
		for (int reel = 0; reel < REELS; reel++) {
			int distance = base[reel] + random.nextInt(4);
			travel[reel] = distance;
			int[] strip = new int[distance + 4];
			for (int i = 0; i < strip.length; i++) {
				int symbol;
				do {
					symbol = random.nextInt(symbols);
				} while (symbol == target || symbols > 2 && i > 0 && symbol == strip[i - 1]);
				strip[i] = symbol;
			}
			strip[distance] = target;
			if (reel == REELS - 1 && distance >= 3) {
				// The last reel shows the item once on its way, three places early.
				strip[distance - 3] = target;
			}
			strips[reel] = strip;
		}
	}

	int target() {
		return target;
	}

	int symbols() {
		return symbols;
	}

	/** Symbols this reel runs before it stops on the target. */
	int travel(int reel) {
		return travel[reel];
	}

	/** The symbol at place {@code index} of a reel's strip; places outside the strip wrap around. */
	int symbolAt(int reel, int index) {
		int[] strip = strips[reel];
		int i = Math.floorMod(index, strip.length);
		return strip[i];
	}

	/**
	 * How far the reel has run at {@code t} seconds after the spin started, in symbols. It starts fast
	 * and slows down until it stands on the target at its stop time, rocks a little, then stays.
	 */
	float position(int reel, float t) {
		if (t <= 0.0F) {
			return 0.0F;
		}
		float stop = STOPS[reel];
		if (t < stop) {
			float u = t / stop;
			return travel[reel] * (1.0F - (1.0F - u) * (1.0F - u));
		}
		float s = t - stop;
		if (s < SETTLE) {
			float f = s / SETTLE;
			return travel[reel] + 0.16F * (float) Math.sin(Math.PI * f) * (1.0F - f);
		}
		return travel[reel];
	}

	/** Symbols per second the reel runs at, for the motion blur. */
	float speed(int reel, float t) {
		float stop = STOPS[reel];
		if (t <= 0.0F || t >= stop) {
			return 0.0F;
		}
		return 2.0F * travel[reel] / stop * (1.0F - t / stop);
	}

	boolean stopped(int reel, float t) {
		return t >= STOPS[reel];
	}

	/** Seconds the spin takes until the last reel has settled. */
	static float spinLength() {
		return STOPS[REELS - 1] + SETTLE + 0.15F;
	}
}
