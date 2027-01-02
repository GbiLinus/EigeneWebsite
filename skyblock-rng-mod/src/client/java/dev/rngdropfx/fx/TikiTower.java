package dev.rngdropfx.fx;

import java.util.Random;

/**
 * The deal of the Tiki tower: four rows of four boxes, a Tiki mask in every box. The first mask you
 * open sets the eye colour; in each row above, exactly one box (25 %) holds a mask with the same
 * eyes, and only that one lets you climb. At the top the aura counts too: the Dye needs every mask
 * with the same eyes and the same aura. The drop decides the deal, so the tower always ends where
 * the drop says: a Tiki Mask (level 3) climbs three rows and misses at the top, sometimes by the
 * aura alone.
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class TikiTower {
	static final int ROWS = 4;
	static final int BOXES = 4;
	/** Eye colours: green, red, blue, gold, purple, white. */
	static final int[] EYES = {0x55FF6A, 0xFF4D4D, 0x4DB8FF, 0xFFC23D, 0xD066FF, 0xF2F2F2};
	/** Auras: aquamarine (the Dye's own), ember, void, sun, leaf. */
	static final int[] AURAS = {0x4FE6C8, 0xFF7A30, 0x9A5CFF, 0xFFE34D, 0x7BE36B};

	/** Why the last row was missed, if it was. */
	enum Miss {
		NONE, EYES, AURA
	}

	final int level;
	final int rowsPlayed;
	/** Indexes into {@link #EYES} and {@link #AURAS}, per row and box. */
	final int[][] eye = new int[ROWS][BOXES];
	final int[][] aura = new int[ROWS][BOXES];
	/** The box you open in each row, and the one that would have let you climb (row 0 has none). */
	final int[] pick = new int[ROWS];
	final int[] safe = new int[ROWS];
	final Miss miss;

	private TikiTower(int level, int rowsPlayed, Miss miss) {
		this.level = level;
		this.rowsPlayed = rowsPlayed;
		this.miss = miss;
	}

	/**
	 * Deals a tower for a drop.
	 *
	 * @param level 1 (Bobbin' Scriptures) to 4 (Aquamarine Dye); clamped
	 */
	static TikiTower deal(int level, long seed) {
		level = Math.max(1, Math.min(ROWS, level));
		Random random = new Random(seed);
		int rowsPlayed = Math.min(level + 1, ROWS);
		int eyes = random.nextInt(EYES.length);
		int auraIndex = level == ROWS ? 0 : random.nextInt(AURAS.length);
		// At the top, a Tiki Mask misses half the time by the aura alone: same eyes, other aura.
		Miss miss = level == ROWS ? Miss.NONE : level == ROWS - 1 && random.nextBoolean() ? Miss.AURA : Miss.EYES;
		TikiTower tower = new TikiTower(level, rowsPlayed, miss);
		for (int row = 0; row < ROWS; row++) {
			int safe = random.nextInt(BOXES);
			tower.safe[row] = safe;
			// A decoy in the top row: the right eyes, the wrong aura.
			int decoy = row == ROWS - 1 ? (safe + 1 + random.nextInt(BOXES - 1)) % BOXES : -1;
			for (int box = 0; box < BOXES; box++) {
				if (box == safe) {
					tower.eye[row][box] = eyes;
					tower.aura[row][box] = auraIndex;
				} else if (box == decoy) {
					tower.eye[row][box] = eyes;
					tower.aura[row][box] = otherThan(auraIndex, AURAS.length, random);
				} else if (row == 0) {
					tower.eye[row][box] = random.nextInt(EYES.length);
					tower.aura[row][box] = random.nextInt(AURAS.length);
				} else {
					tower.eye[row][box] = otherThan(eyes, EYES.length, random);
					tower.aura[row][box] = random.nextInt(AURAS.length);
				}
			}
			if (row == 0 || row < level) {
				tower.pick[row] = safe;
			} else if (row == level) {
				tower.pick[row] = miss == Miss.AURA ? decoy : missBox(safe, decoy, random);
			} else {
				tower.pick[row] = -1;
			}
		}
		return tower;
	}

	private static int otherThan(int value, int count, Random random) {
		return (value + 1 + random.nextInt(count - 1)) % count;
	}

	/** A box with the wrong eyes: neither the safe one nor the decoy. */
	private static int missBox(int safe, int decoy, Random random) {
		int box;
		do {
			box = random.nextInt(BOXES);
		} while (box == safe || box == decoy);
		return box;
	}

	/** True if the box you open in this row lets you climb (row 0 always does). */
	boolean climbs(int row) {
		return row < rowsPlayed && row < level;
	}

	int eyeColor(int row, int box) {
		return EYES[eye[row][box]];
	}

	int auraColor(int row, int box) {
		return AURAS[aura[row][box]];
	}

	/** The eye colour of the first mask, the one every other must match. */
	int eyes() {
		return eyeColor(0, pick[0]);
	}
}
