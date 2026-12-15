package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The Scatha pet: a rare drop from the Scatha, the big Worm of the Crystal Hollows. Hypixel announces
 * it as {@code PET DROP! Scatha}, with the pet's name in the colour of its rarity: Rare, Epic or
 * Legendary. The Scatha scene mines a gemstone wall; the rarer the pet, the better the gems behind it.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested.
 */
public final class ScathaPet {
	public static final String NAME = "Scatha";

	/** "[Lvl 1] " in front of a pet name. */
	private static final Pattern LEVEL = Pattern.compile("^\\[lvl \\d+\\]\\s*");

	/** The rarities the pet drops in, with their colours in chat. */
	public enum Rarity {
		RARE(0x5555FF, "Rare"),
		EPIC(0xAA00AA, "Epic"),
		LEGENDARY(0xFFAA00, "Legendary");

		private final int color;
		private final String label;

		Rarity(int color, String label) {
			this.color = color;
			this.label = label;
		}

		public int color() {
			return color;
		}

		/** The name as Hypixel writes it, e.g. "Legendary". */
		public String label() {
			return label;
		}
	}

	/** The qualities of a gemstone in SkyBlock, worst to best, with their colours. */
	public enum Quality {
		ROUGH(0xFFFFFF, "Rough"),
		FLAWED(0x55FF55, "Flawed"),
		FINE(0x5555FF, "Fine"),
		FLAWLESS(0xAA00AA, "Flawless"),
		PERFECT(0xFFAA00, "Perfect");

		private final int color;
		private final String label;

		Quality(int color, String label) {
			this.color = color;
			this.label = label;
		}

		public int color() {
			return color;
		}

		public String label() {
			return label;
		}
	}

	/** The gems in the wall, in the order the scene mines them out. Every row has the same length. */
	private static final Quality[][] GEMS = {
			{Quality.ROUGH, Quality.FLAWED, Quality.FINE, Quality.ROUGH, Quality.FLAWED, Quality.FINE, Quality.FLAWED, Quality.FINE},
			{Quality.FLAWED, Quality.FINE, Quality.FINE, Quality.FLAWLESS, Quality.FINE, Quality.FLAWLESS, Quality.FINE, Quality.FLAWLESS},
			{Quality.FINE, Quality.FLAWLESS, Quality.FLAWLESS, Quality.PERFECT, Quality.FLAWLESS, Quality.PERFECT, Quality.PERFECT,
					Quality.PERFECT}};

	private ScathaPet() {
	}

	/** True for the pet itself ("Scatha", "Scatha Pet", "[Lvl 1] Scatha"); false for skins, items and anything else. */
	public static boolean isScatha(String itemName) {
		if (itemName == null) {
			return false;
		}
		String name = LEVEL.matcher(itemName.trim().toLowerCase(Locale.ROOT)).replaceFirst("");
		return name.equals("scatha") || name.equals("scatha pet");
	}

	/**
	 * The pet's rarity: from the colour of its name if that is one of the three, otherwise from how
	 * rare the drop was announced.
	 */
	public static Rarity rarity(int itemColor, DropTier tier) {
		int rgb = itemColor & 0xFFFFFF;
		for (Rarity rarity : Rarity.values()) {
			if (rarity.color == rgb) {
				return rarity;
			}
		}
		if (tier != null && tier.atLeast(DropTier.PRAY_RNGESUS)) {
			return Rarity.LEGENDARY;
		}
		if (tier != null && tier.atLeast(DropTier.CRAZY_RARE)) {
			return Rarity.EPIC;
		}
		return Rarity.RARE;
	}

	public static Rarity rarity(DropEvent event) {
		return rarity(event.itemColor(), event.tier());
	}

	/** The gems the scene mines out for a pet of this rarity, in order. */
	public static Quality[] gems(Rarity rarity) {
		return GEMS[rarity.ordinal()].clone();
	}

	/** How many of the gems are at least Fine. */
	public static int fineOrBetter(Rarity rarity) {
		int count = 0;
		for (Quality quality : GEMS[rarity.ordinal()]) {
			if (quality.ordinal() >= Quality.FINE.ordinal()) {
				count++;
			}
		}
		return count;
	}
}
