package dev.rngdropfx.fx;

import java.util.SplittableRandom;

/**
 * What the two dice of the Inferno film show. The better the numbers, the rarer the drop, and the devil's roll, twelve, is
 * only for the rarest of all. The drop decides the numbers, so the dice always tell the truth.
 *
 * <p>The first die lies soon. The second one stands on its edge for a while, between the number it will show and one that
 * would have made it much better (or, after a good roll, much worse).
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class InfernoThrow {
	/** The sums of each tier, from the lowest to the rarest: from, to. */
	static final int[][] SUMS = {{4, 6}, {7, 8}, {9, 9}, {10, 11}, {12, 12}};
	static final int DEVIL = 12;

	/** The number of the die that lies first, the one of the die on its edge, and the one it nearly falls on. */
	final int first;
	final int second;
	final int nearly;
	/** What is on the other side of the edge over which the first die falls. */
	final int beside;
	/** Whether the second die falls to the left in the end. */
	final boolean left;

	private InfernoThrow(int first, int second, int nearly, int beside, boolean left) {
		this.first = first;
		this.second = second;
		this.nearly = nearly;
		this.beside = beside;
		this.left = left;
	}

	/**
	 * Throws the dice for a drop.
	 *
	 * @param level the level of its tier: 1 to 5; clamped
	 */
	static InfernoThrow roll(int level, long seed) {
		int[] sums = SUMS[Math.max(1, Math.min(SUMS.length, level)) - 1];
		SplittableRandom random = new SplittableRandom(seed);
		random.nextInt();
		int sum = sums[0] + random.nextInt(sums[1] - sums[0] + 1);
		// The better number first: then the second one could still make it the devil's roll.
		int most = Math.min(6, sum - 1);
		int least = Math.max((sum + 1) / 2, sum - 6);
		int first = least + random.nextInt(most - least + 1);
		int second = sum - first;
		int nearly = -1;
		for (int number = 1; number <= 6; number++) {
			if (number != second && number + second != 7 && (nearly < 0 || (sum == DEVIL ? number < nearly : number > nearly))) {
				nearly = number;
			}
		}
		int beside = 1 + random.nextInt(6);
		while (beside == first || beside + first == 7) {
			beside = beside % 6 + 1;
		}
		return new InfernoThrow(first, second, nearly, beside, random.nextBoolean());
	}

	int sum() {
		return first + second;
	}

	boolean devil() {
		return sum() == DEVIL;
	}
}
