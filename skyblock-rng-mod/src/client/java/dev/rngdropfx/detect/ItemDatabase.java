package dev.rngdropfx.detect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Well-known SkyBlock RNG items. A match gives a drop its category and a minimum tier,
 * so a famous drop such as a Judgement Core always gets the big animation even when the
 * chat line itself only says "RARE DROP!".
 *
 * <p>A key matches when the lower-case item name contains it. A key with {@code +} matches
 * when the name contains every part. Longer keys are checked first, so
 * "high class archfiend dice" wins over "archfiend dice".
 */
public final class ItemDatabase {
	/** One known item: its category ({@code null} keeps the category found otherwise) and minimum tier. */
	public record Entry(String[] parts, DropCategory category, DropTier minTier, int length) {
		/** The item's name for menus, e.g. "Necron's Handle"; null for a key of several parts. */
		public String label() {
			if (parts.length != 1 || parts[0].isBlank() || parts[0].startsWith(" ")) {
				return null;
			}
			StringBuilder name = new StringBuilder();
			for (String word : parts[0].split(" ")) {
				if (word.isEmpty()) {
					continue;
				}
				if (name.length() > 0) {
					name.append(' ');
				}
				if (word.matches("[ivx]{1,4}")) {
					name.append(word.toUpperCase(Locale.ROOT));
				} else if (name.length() > 0 && (word.equals("of") || word.equals("the") || word.equals("to"))) {
					name.append(word);
				} else {
					name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
				}
			}
			return name.toString();
		}

		boolean matches(String lowerName) {
			for (String part : parts) {
				if (!lowerName.contains(part)) {
					return false;
				}
			}
			return true;
		}
	}

	private static final List<Entry> ENTRIES = new ArrayList<>();
	/** The same entries in the order they are listed here, for menus. */
	private static final List<Entry> LISTED = new ArrayList<>();

	static {
		// Revenant Horror (Zombie Slayer)
		add(DropCategory.SLAYER_REVENANT, DropTier.RARE, "foul flesh", "revenant viscera");
		add(DropCategory.SLAYER_REVENANT, DropTier.VERY_RARE, "undead catalyst", "pestilence rune", "severed hand");
		add(DropCategory.SLAYER_REVENANT, DropTier.CRAZY_RARE, "revenant catalyst", "snake rune", "smite vi");
		add(DropCategory.SLAYER_REVENANT, DropTier.PRAY_RNGESUS, "beheaded horror", "scythe blade");
		add(DropCategory.SLAYER_REVENANT, DropTier.RNGESUS_INCARNATE, "shard of the shredded", "warden heart");

		// Tarantula Broodfather (Spider Slayer)
		add(DropCategory.SLAYER_TARANTULA, DropTier.RARE, "toxic arrow poison");
		add(DropCategory.SLAYER_TARANTULA, DropTier.VERY_RARE, "tarantula talisman");
		add(DropCategory.SLAYER_TARANTULA, DropTier.CRAZY_RARE, "bite rune", "spider catalyst", "fly swatter", "bane of arthropods vi");
		add(DropCategory.SLAYER_TARANTULA, DropTier.PRAY_RNGESUS, "digested mosquito", "shriveled wasp", "ensnared snail");
		add(DropCategory.SLAYER_TARANTULA, DropTier.RNGESUS_INCARNATE, "primordial eye");

		// Sven Packmaster (Wolf Slayer)
		add(DropCategory.SLAYER_SVEN, DropTier.RARE, "hamster wheel", "furball");
		add(DropCategory.SLAYER_SVEN, DropTier.CRAZY_RARE, "spirit rune", "critical vi");
		add(DropCategory.SLAYER_SVEN, DropTier.PRAY_RNGESUS, "red claw egg", "grizzly bait", "couture rune", "overflux capacitor");

		// Voidgloom Seraph (Enderman Slayer)
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.RARE, "twilight arrow poison");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.VERY_RARE, "null atom", "transmission tuner");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.CRAZY_RARE, "endersnake rune", "pocket espresso machine", "sinful dice",
				"handy blood chalice", "etherwarp merger", "hazmat enderman");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.PRAY_RNGESUS, "judgement core", "enchant rune", "ender slayer vii");
		// The wiki calls the Upgrade without an r; "upgrade" also finds the older spelling.
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.RNGESUS_INCARNATE, "exceedingly rare ender artifact upgrade",
				"void conqueror enderman skin", "byzantium dye");

		// Inferno Demonlord (Blaze Slayer)
		add(DropCategory.SLAYER_INFERNO, DropTier.VERY_RARE, "scorched books");
		add(DropCategory.SLAYER_INFERNO, DropTier.CRAZY_RARE, "wilson's engineering plans", "kelvin inverter", "subzero inverter",
				"fiery burst rune", "archfiend dice", "duplex i", "fire aspect iv");
		add(DropCategory.SLAYER_INFERNO, DropTier.PRAY_RNGESUS, "high class archfiend dice", "lavatears rune");

		// Riftstalker Bloodfiend (Vampire Slayer)
		add(DropCategory.SLAYER_RIFTSTALKER, DropTier.CRAZY_RARE, "mcgrubber's burger", "unfanged vampire part", "coven seal");
		add(DropCategory.SLAYER_RIFTSTALKER, DropTier.PRAY_RNGESUS, "bubba blister", "fang-tastic chocolate chip",
				"guardian lucky claw", "soultwist rune");

		// Dungeons (Catacombs)
		add(DropCategory.DUNGEONS, DropTier.VERY_RARE, "bonzo's staff", "bonzo's mask", "fuming potato book", "shadow assassin");
		add(DropCategory.DUNGEONS, DropTier.CRAZY_RARE, "spirit wing", "spirit mask", "spirit sceptre", "scarf's studies",
				"adaptive blade", "wither blood", "master skull", "recombobulator 3000", "ice spray wand", "livid dagger", "dark orb");
		add(DropCategory.DUNGEONS, DropTier.PRAY_RNGESUS, "giant's sword", "shadow fury", "last breath", "precursor eye",
				"auto recombobulator", "master star", "implosion", "wither shield", "shadow warp");
		add(DropCategory.DUNGEONS, DropTier.RNGESUS_INCARNATE, "necron's handle", "dark claymore", "necron dye", "livid dye");

		// Kuudra
		add(DropCategory.KUUDRA, DropTier.RARE, "kuudra");
		add(DropCategory.KUUDRA, DropTier.CRAZY_RARE, "enrager");
		add(DropCategory.KUUDRA, DropTier.PRAY_RNGESUS, "wheel of fate", "burning kuudra core");
		add(DropCategory.KUUDRA, DropTier.RNGESUS_INCARNATE, "tentacle dye");

		// Diana (Mythological Ritual)
		add(DropCategory.DIANA, DropTier.RARE, "griffin feather");
		add(DropCategory.DIANA, DropTier.CRAZY_RARE, "daedalus stick", "dwarf turtle shelmet", "crochet tiger plushie", "antique remedies");
		add(DropCategory.DIANA, DropTier.PRAY_RNGESUS, "minos relic", "chimera");

		// Fishing
		add(DropCategory.FISHING, DropTier.VERY_RARE, "deep sea orb", "great white shark tooth", "bobbin' scriptures", "troubled bubble");
		add(DropCategory.FISHING, DropTier.CRAZY_RARE, "lucky clover core", "lucky hoof");
		add(DropCategory.FISHING, DropTier.PRAY_RNGESUS, "tiki mask", "titanoboa shed", "emperor's skull");
		add(DropCategory.FISHING, DropTier.RNGESUS_INCARNATE, "radioactive vial");

		// Mining (Dwarven Mines, Crystal Hollows, Glacite)
		add(DropCategory.MINING, DropTier.VERY_RARE, "treasurite", "pickonimbus 2000");
		add(DropCategory.MINING, DropTier.CRAZY_RARE, "prehistoric egg", "dwarven handwarmers", "perfect+gemstone");
		add(DropCategory.MINING, DropTier.PRAY_RNGESUS, "divan's alloy");

		// Garden
		add(DropCategory.GARDEN, DropTier.RARE, "cropie");
		add(DropCategory.GARDEN, DropTier.VERY_RARE, "squash");
		add(DropCategory.GARDEN, DropTier.CRAZY_RARE, "atmospheric filter", "chirping stereo", "overclocker 3000", "wriggling larva");
		add(DropCategory.GARDEN, DropTier.PRAY_RNGESUS, "fermento", "burrowing spores", "pesterminator");

		// The End: Zealots and Dragons
		add(DropCategory.END, DropTier.VERY_RARE, "crystal fragment");
		add(DropCategory.END, DropTier.CRAZY_RARE, "summoning eye", "dragon claw", "aspect of the dragons");
		add(DropCategory.END, DropTier.PRAY_RNGESUS, "dragon horn", "ender dragon", "power vii");
		add(DropCategory.END, DropTier.RNGESUS_INCARNATE, "pearlescent dye");

		// Pets: the Phoenix drops from any mob, about once in millions of kills.
		add(DropCategory.PETS, DropTier.RNGESUS_INCARNATE, "phoenix");

		// Anywhere: every dye and the Recombobulator are famous RNG drops.
		add(null, DropTier.CRAZY_RARE, "recombobulator");
		add(null, DropTier.PRAY_RNGESUS, " dye");

		ENTRIES.sort(Comparator.comparingInt(Entry::length).reversed());
	}

	private ItemDatabase() {
	}

	private static void add(DropCategory category, DropTier tier, String... keys) {
		for (String key : keys) {
			String[] parts = key.toLowerCase(Locale.ROOT).split("\\+");
			int length = 0;
			for (String part : parts) {
				length += part.length();
			}
			Entry entry = new Entry(parts, category, tier, length);
			ENTRIES.add(entry);
			LISTED.add(entry);
		}
	}

	/** The known items of one category, in the order they are listed, rarest last. */
	public static List<Entry> inCategory(DropCategory category) {
		List<Entry> result = new ArrayList<>();
		for (Entry entry : LISTED) {
			if (entry.category() == category) {
				result.add(entry);
			}
		}
		return result;
	}

	/** Returns the best entry for this item name, or {@code null} if the item is not known. */
	public static Entry find(String itemName) {
		if (itemName == null || itemName.isBlank()) {
			return null;
		}
		String lower = " " + itemName.toLowerCase(Locale.ROOT);
		for (Entry entry : ENTRIES) {
			if (entry.matches(lower)) {
				return entry;
			}
		}
		return null;
	}
}
