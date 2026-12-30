package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.SplittableRandom;
import java.util.regex.Pattern;

/**
 * Ender Dragon loot for the Dragon Crash: which drop it is and how high its multiplier climbs.
 * The rarer the drop, the higher the multiplier: 100x for the Legendary Ender Dragon pet, 75x for
 * Power VII. Everything above 100x belongs to the Pearlescent Dye: it crashes somewhere between
 * 120x and 1000x. Dragon Fragments are not loot for the Crash.
 *
 * <p>The order follows the loot quality of the Hypixel SkyBlock wiki.
 */
public final class DragonLoot {
	/** One kind of Ender Dragon loot. */
	public enum Kind {
		PEARLESCENT_DYE("pearlescent_dye", DYE_LOWEST, DropTier.RNGESUS_INCARNATE, 0xF0E6D2, "Pearlescent Dye"),
		PET_LEGENDARY("pet_legendary", 100.0F, DropTier.RNGESUS_INCARNATE, 0xFFAA00, "Ender Dragon"),
		POWER_VII("power_vii", 75.0F, DropTier.PRAY_RNGESUS, 0xFF55FF, "Enchanted Book (Power VII)"),
		PET_EPIC("pet_epic", 50.0F, DropTier.PRAY_RNGESUS, 0xAA00AA, "Ender Dragon"),
		DRAGON_HORN("dragon_horn", 25.0F, DropTier.PRAY_RNGESUS, 0xAA00AA, "Dragon Horn"),
		ASPECT_OF_THE_DRAGONS("aspect_of_the_dragons", 15.0F, DropTier.CRAZY_RARE, 0xFFAA00, "Aspect of the Dragons"),
		DRAGON_CLAW("dragon_claw", 12.0F, DropTier.CRAZY_RARE, 0xAA00AA, "Dragon Claw"),
		CHESTPLATE("chestplate", 6.0F, DropTier.VERY_RARE, 0xFFAA00, "Superior Dragon Chestplate"),
		LEGGINGS("leggings", 5.0F, DropTier.VERY_RARE, 0xFFAA00, "Strong Dragon Leggings"),
		DRAGON_SCALE("dragon_scale", 4.0F, DropTier.VERY_RARE, 0x5555FF, "Dragon Scale"),
		HELMET("helmet", 3.5F, DropTier.RARE, 0xFFAA00, "Wise Dragon Helmet"),
		BOOTS("boots", 3.0F, DropTier.RARE, 0xFFAA00, "Unstable Dragon Boots"),
		TRAVEL_SCROLL("travel_scroll", 2.5F, DropTier.RARE, 0x5555FF, "Travel Scroll to Dragon's Nest");

		private final String id;
		private final float multiplier;
		private final DropTier tier;
		private final int color;
		private final String sampleName;

		Kind(String id, float multiplier, DropTier tier, int color, String sampleName) {
			this.id = id;
			this.multiplier = multiplier;
			this.tier = tier;
			this.color = color;
			this.sampleName = sampleName;
		}

		/** An example item name of this loot, as it appears in chat. Used by the test buttons and commands. */
		public String sampleName() {
			return sampleName;
		}

		/** True for the Ender Dragon pet: it drops with a "PET DROP!" message. */
		public boolean isPet() {
			return this == PET_LEGENDARY || this == PET_EPIC;
		}

		/** The id used in commands and translation keys, e.g. "power_vii". */
		public String id() {
			return id;
		}

		/** The kind with this id, or {@code null}. */
		public static Kind byId(String id) {
			for (Kind kind : values()) {
				if (kind.id.equalsIgnoreCase(id)) {
					return kind;
				}
			}
			return null;
		}

		/** The multiplier without variance; for the Pearlescent Dye the lowest it can crash at. */
		public float multiplier() {
			return multiplier;
		}

		/** True for the loot that owns the open top of the ladder: everything above 100x. */
		public boolean isOpenEnded() {
			return this == PEARLESCENT_DYE;
		}

		/** The tier this loot should at least have. */
		public DropTier tier() {
			return tier;
		}

		/** Usual rarity colour of the item name. */
		public int color() {
			return color;
		}

		public String translationKey() {
			return "rngdropfx.crash.loot." + id;
		}
	}

	/** The Pearlescent Dye crashes between these two, every value above 100x being its own. */
	public static final float DYE_LOWEST = 120.0F;
	public static final float DYE_HIGHEST = 1000.0F;

	/** Rarity colour of a Legendary pet in chat (gold). */
	private static final int LEGENDARY_COLOR = 0xFFAA00;
	/** From this multiplier on the value is exact; below it varies a little with every drop. */
	private static final float EXACT_FROM = 75.0F;
	/** Variance of the smaller multipliers: plus or minus this share. */
	private static final float VARIANCE = 0.04F;

	private static final Pattern POWER_VII = Pattern.compile("\\bpower vii\\b");
	private static final Pattern ARMOR = Pattern.compile("\\bdragon (helmet|chestplate|leggings|boots)\\b");

	private DragonLoot() {
	}

	/**
	 * Which Ender Dragon loot this is.
	 *
	 * @param itemName  the item name from the chat message
	 * @param itemColor RGB colour of the item name; tells a Legendary pet from an Epic one
	 * @return the kind, or {@code null} if it is no loot for the Crash (also Dragon Fragments)
	 */
	public static Kind classify(String itemName, int itemColor) {
		if (itemName == null || itemName.isBlank()) {
			return null;
		}
		String name = itemName.toLowerCase(Locale.ROOT).replace('’', '\'');
		if (name.contains("fragment")) {
			return null;
		}
		if (name.contains("pearlescent dye")) {
			return Kind.PEARLESCENT_DYE;
		}
		if (name.contains("ender dragon")) {
			boolean legendary = name.contains("legendary") || (itemColor & 0xFFFFFF) == LEGENDARY_COLOR;
			return legendary ? Kind.PET_LEGENDARY : Kind.PET_EPIC;
		}
		if (POWER_VII.matcher(name).find()) {
			return Kind.POWER_VII;
		}
		if (name.contains("dragon horn")) {
			return Kind.DRAGON_HORN;
		}
		if (name.contains("aspect of the dragons")) {
			return Kind.ASPECT_OF_THE_DRAGONS;
		}
		if (name.contains("dragon claw")) {
			return Kind.DRAGON_CLAW;
		}
		if (name.contains("dragon scale")) {
			return Kind.DRAGON_SCALE;
		}
		if (name.contains("travel scroll") && name.contains("dragon's nest")) {
			return Kind.TRAVEL_SCROLL;
		}
		var armor = ARMOR.matcher(name);
		if (armor.find()) {
			return switch (armor.group(1)) {
				case "chestplate" -> Kind.CHESTPLATE;
				case "leggings" -> Kind.LEGGINGS;
				case "helmet" -> Kind.HELMET;
				default -> Kind.BOOTS;
			};
		}
		return null;
	}

	/** Whether an Ender Dragon drops this: loot of the Crash, a Dragon Fragment or Dragon Essence. Ender Pearls are not told from those of an Enderman. */
	public static boolean isDropped(String itemName, int itemColor) {
		if (itemName == null) {
			return false;
		}
		String name = itemName.toLowerCase(Locale.ROOT);
		return classify(itemName, itemColor) != null || name.contains("dragon fragment") || name.contains("dragon essence");
	}

	/**
	 * The crash point for one drop. 100x and 75x are exact; smaller values vary by up to 4 %, so the
	 * same drop does not always crash at the same point. The Pearlescent Dye flies on past 100x and
	 * crashes anywhere from 120x to 1000x: every step up is as likely as the one before, so about
	 * half its rounds end below 350x. The result has two decimals.
	 */
	public static float multiplier(Kind kind, long seed) {
		if (kind.isOpenEnded()) {
			// SplittableRandom mixes the seed well: java.util.Random's first value barely moves between close seeds.
			double share = new SplittableRandom(seed).nextDouble();
			double value = DYE_LOWEST * Math.pow(DYE_HIGHEST / DYE_LOWEST, share);
			return (float) Math.min(DYE_HIGHEST, Math.max(DYE_LOWEST, Math.round(value * 100.0) / 100.0));
		}
		float base = kind.multiplier();
		if (base >= EXACT_FROM) {
			return base;
		}
		float factor = 1.0F + ((float) new SplittableRandom(seed).nextDouble() * 2.0F - 1.0F) * VARIANCE;
		float value = Math.round(base * factor * 100.0F) / 100.0F;
		return Math.max(1.01F, value);
	}

	/** Crash point for a drop that is no dragon loot (test buttons and commands): by tier. */
	public static float multiplierForTier(DropTier tier) {
		return switch (tier) {
			case RARE -> 2.0F;
			case VERY_RARE -> 5.0F;
			case CRAZY_RARE -> 15.0F;
			case PRAY_RNGESUS -> 50.0F;
			case RNGESUS_INCARNATE -> 100.0F;
		};
	}
}
