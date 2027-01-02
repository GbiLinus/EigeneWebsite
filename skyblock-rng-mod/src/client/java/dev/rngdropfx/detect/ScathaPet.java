package dev.rngdropfx.detect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The Scatha pet: a rare drop from the Scatha, the big worm of the Crystal Hollows. Hypixel announces
 * it as {@code PET DROP! Scatha}, with the pet's name in the colour of its rarity. Since SkyBlock
 * 0.28 (December 2026) the Scatha only drops the pet at Common rarity; Rare, Epic and Legendary pets
 * are made from it, so their colours are still known here.
 *
 * <p>The Scatha scene snipes the worm part by part. In the game a Scatha is a chain of heads; here it
 * has five parts, and every part drops its share of the Scatha's loot when it is shot off: the four
 * body parts the loot every Scatha drops, the head the pet.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested.
 */
public final class ScathaPet {
	public static final String NAME = "Scatha";
	/** The worm's parts: the head (0) and four body parts behind it, the tail last. */
	public static final int PARTS = 5;
	public static final int HEAD = 0;
	public static final int TAIL = PARTS - 1;
	/** The chance of the Dwarven O's Block Bran, one roll per Scatha. */
	public static final float BRAN_CHANCE = 0.1F;

	/** "[Lvl 1] " in front of a pet name. */
	private static final Pattern LEVEL = Pattern.compile("^\\[lvl \\d+\\]\\s*");
	/** Colours of item qualities in SkyBlock. */
	private static final int UNCOMMON = 0x55FF55;
	private static final int RARE_BLUE = 0x5555FF;

	/** The rarities a Scatha pet can have, with their colours in chat. It drops at Common only. */
	public enum Rarity {
		COMMON(0xFFFFFF, "Common"),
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

		/** The name as Hypixel writes it, e.g. "Common". */
		public String label() {
			return label;
		}
	}

	/**
	 * One item that comes out of a part when it is shot off.
	 *
	 * @param name  the item's name
	 * @param count how many
	 * @param color the colour of its name (its rarity, or the gemstone's own colour for gems)
	 * @param gem   the gemstone's glow colour, or -1 for no gemstone
	 */
	public record Loot(String name, int count, int color, int gem) {
	}

	/** The line for a worm that digs its way to you, a Scatha or a Stoneworm: only its name tag tells which. */
	public static boolean isWormComing(String text) {
		return text.strip().equals("You hear the sound of something approaching...");
	}

	/** A Scatha that is dead and left no pet: no drop, only the reason for the short film. */
	public static DropEvent killed() {
		return new DropEvent(DropTier.RARE, DropCategory.MINING, "SCATHA", NAME, Rarity.COMMON.color(), "", NAME);
	}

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

	/** The pet's rarity from the colour of its name; Common, the rarity it drops in, for any other colour. */
	public static Rarity rarity(int itemColor) {
		int rgb = itemColor & 0xFFFFFF;
		for (Rarity rarity : Rarity.values()) {
			if (rarity.color == rgb) {
				return rarity;
			}
		}
		return Rarity.COMMON;
	}

	public static Rarity rarity(DropEvent event) {
		return rarity(event.itemColor());
	}

	/**
	 * What comes out of a part when it is shot off, following the Scatha's drop table: 4 Worm
	 * Membranes from the tail, 32 each of the five Flawed Gemstones from the body, the Dwarven O's
	 * Block Bran from the neck in one of ten fights, and the pet from the head.
	 *
	 * @param part 0 (the head) to 4 (the tail)
	 * @param seed picks whether the Bran drops; the same seed always gives the same loot
	 */
	public static List<Loot> loot(int part, int seed) {
		List<Loot> loot = new ArrayList<>();
		switch (part) {
			case HEAD -> loot.add(new Loot(NAME, 1, Rarity.COMMON.color(), -1));
			case 1 -> {
				loot.add(gem("Topaz", 0xFFEE4A));
				if (branDrops(seed)) {
					loot.add(new Loot("Dwarven O's Block Bran", 1, RARE_BLUE, -1));
				}
			}
			case 2 -> {
				loot.add(gem("Jade", 0x6CFF4A));
				loot.add(gem("Amber", 0xFFA531));
			}
			case 3 -> {
				loot.add(gem("Amethyst", 0xB65CFF));
				loot.add(gem("Sapphire", 0x4FB8FF));
			}
			case TAIL -> loot.add(new Loot("Worm Membrane", 4, UNCOMMON, -1));
			default -> throw new IllegalArgumentException("A Scatha has parts 0 to " + TAIL + ", not " + part);
		}
		return loot;
	}

	/** True if the Bran drops in the fight with this seed: one in ten. */
	public static boolean branDrops(int seed) {
		int h = seed * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA77;
		h ^= h >>> 13;
		return Math.floorMod(h, 1000) < Math.round(BRAN_CHANCE * 1000.0F);
	}

	private static Loot gem(String kind, int glow) {
		return new Loot("Flawed " + kind + " Gemstone", 32, UNCOMMON, glow);
	}
}
