package dev.rngdropfx.fx;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * What the dice of the Inferno film show. Every drop has one number of its own, so the dice always tell the truth:
 *
 * <ul>
 *   <li>The first die is thrown alone. From one to five it stays alone: those are the small drops.</li>
 *   <li>After a six a second die may come. For one drop it does not; for the bigger ones it does, and both are added.</li>
 *   <li>A dye is the devil's roll: three dice, and each of them shows a seven, which no die has.</li>
 * </ul>
 *
 * <p>A die stands on its edge for a while, between the number it will show and another one beside it.
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class InfernoThrow {
	/** The number that is on no die. */
	static final int DEVIL = 7;
	static final int SIX = 6;

	/** The drops of each number, by the names of {@code ItemDatabase}, from the most common to the rarest; one to five, then six alone. */
	static final List<List<String>> ALONE = List.of(
			List.of("bundle of magma arrows", "wisp's ice-flavored water i splash potion"),
			List.of("lavatears rune", "mana disintegrator"),
			List.of("kelvin inverter", "scorched power crystal"),
			List.of("duplex i"),
			List.of("scorched books", "archfiend dice"),
			List.of("smoldering vi"));
	/** The drops of the second die, if it shows two to six. With a one both would make seven, and that is the devil's number. */
	static final List<List<String>> SECOND = List.of(
			List.of("fiery burst rune"),
			List.of("high class archfiend dice"),
			List.of("subzero inverter"),
			List.of("wilson's engineering plans"),
			List.of("sharpness vii"));

	/** What each die shows: one to three numbers. */
	private final int[] shown;
	/** The number each die nearly falls on, and whether it falls to the left in the end. */
	private final int[] nearly;
	private final boolean[] left;

	private InfernoThrow(int[] shown, SplittableRandom random) {
		this.shown = shown;
		this.nearly = new int[shown.length];
		this.left = new boolean[shown.length];
		for (int die = 0; die < shown.length; die++) {
			nearly[die] = beside(side(die), random);
			// The second die of the devil makes room for the third one.
			left[die] = random.nextBoolean() || die == 1 && devil();
		}
	}

	/**
	 * Throws the dice for a drop.
	 *
	 * @param key   the name of the drop as the film knows it, or {@code null} if it does not
	 * @param level the level of its tier, 1 to 5; clamped. Decides if the drop is unknown
	 * @param dye   whether it is a dye
	 * @param seed  for everything that does not matter
	 */
	static InfernoThrow of(String key, int level, boolean dye, long seed) {
		SplittableRandom random = new SplittableRandom(seed);
		random.nextInt();
		if (dye) {
			return new InfernoThrow(new int[] {DEVIL, DEVIL, DEVIL}, random);
		}
		for (int i = 0; key != null && i < ALONE.size(); i++) {
			if (ALONE.get(i).contains(key)) {
				return new InfernoThrow(new int[] {i + 1}, random);
			}
		}
		for (int i = 0; key != null && i < SECOND.size(); i++) {
			if (SECOND.get(i).contains(key)) {
				return new InfernoThrow(new int[] {SIX, i + 2}, random);
			}
		}
		// A drop that is newer than this film.
		int[] shown = switch (Math.max(1, Math.min(5, level))) {
			case 1 -> new int[] {2 + random.nextInt(3)};
			case 2 -> new int[] {5};
			case 3 -> new int[] {SIX};
			case 4 -> new int[] {SIX, 4 + random.nextInt(2)};
			default -> new int[] {SIX, SIX};
		};
		return new InfernoThrow(shown, random);
	}

	/** A number on a side that touches the one of this number. */
	private static int beside(int number, SplittableRandom random) {
		// Often it is the six it nearly was: that would have called the second die.
		if (number > 1 && number < SIX && random.nextInt(5) < 3) {
			return SIX;
		}
		int other = 1 + random.nextInt(SIX);
		while (other == number || other + number == 7) {
			other = other % SIX + 1;
		}
		return other;
	}

	/** How many dice are thrown. */
	int dice() {
		return shown.length;
	}

	/** What a die shows in the end. */
	int shown(int die) {
		return shown[die];
	}

	/** The side of a die that is on top in the end: the seven is burnt into that of the six. */
	int side(int die) {
		return Math.min(SIX, shown[die]);
	}

	int nearly(int die) {
		return nearly[die];
	}

	boolean left(int die) {
		return left[die];
	}

	int sum() {
		return Arrays.stream(shown).sum();
	}

	/** Whether this is the devil's roll. */
	boolean devil() {
		return shown.length == 3;
	}

	/** How good the throw is, 0 for a one up to 1 for the devil's roll: that high the arena burns. */
	float worth() {
		return devil() ? 1.0F : (sum() - 1) / 12.0F;
	}

	/** The throw in words: {@code 4}, {@code 6 + 5} or {@code 7 7 7}. */
	String words() {
		StringBuilder words = new StringBuilder();
		for (int number : shown) {
			words.append(words.isEmpty() ? "" : devil() ? " " : " + ").append(number);
		}
		return words.toString();
	}
}
