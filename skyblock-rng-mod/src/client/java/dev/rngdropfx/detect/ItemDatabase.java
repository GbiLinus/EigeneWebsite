package dev.rngdropfx.detect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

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
		// Drop pools of December 2026 (SkyBlock 0.28), from the drop tables of the official Hypixel SkyBlock Wiki
		// (hypixelskyblock.minecraft.wiki). The tier comes from the chance: 2 % and more Rare, from 0.5 % Very Rare,
		// from 0.15 % Crazy Rare, from 0.025 % Pray RNGesus, below that and every dye RNGesus Incarnate. Slayers
		// per boss at the highest tier that drops it, dungeons per run, Kuudra per paid chest; see each group.
		// Items that cannot drop (crafted, like the Spirit Sceptre, or no longer obtainable) are in NEVER_DROPPED.

		// Revenant Horror (Zombie Slayer)
		add(DropCategory.SLAYER_REVENANT, DropTier.RARE, "foul flesh", "revenant viscera");
		add(DropCategory.SLAYER_REVENANT, DropTier.VERY_RARE, "undead catalyst", "revenant catalyst");
		add(DropCategory.SLAYER_REVENANT, DropTier.CRAZY_RARE, "pestilence rune", "smite vi", "snake rune", "scythe blade");
		add(DropCategory.SLAYER_REVENANT, DropTier.PRAY_RNGESUS, "beheaded horror", "festering maggot", "shredded sinew", "severed hand");
		add(DropCategory.SLAYER_REVENANT, DropTier.RNGESUS_INCARNATE, "matcha dye", "warden heart");

		// Tarantula Broodfather (Spider Slayer)
		add(DropCategory.SLAYER_TARANTULA, DropTier.RARE, "toxic arrow poison", "tarantula silk");
		add(DropCategory.SLAYER_TARANTULA, DropTier.VERY_RARE, "spider catalyst", "tarantula catalyst");
		add(DropCategory.SLAYER_TARANTULA, DropTier.CRAZY_RARE, "bite rune", "bane of arthropods vi", "fly swatter", "tarantula talisman",
				"darkness within rune", "shriveled wasp");
		add(DropCategory.SLAYER_TARANTULA, DropTier.PRAY_RNGESUS, "vial of venom", "digested mosquito", "ensnared snail");
		add(DropCategory.SLAYER_TARANTULA, DropTier.RNGESUS_INCARNATE, "brick red dye", "primordial eye");

		// Sven Packmaster (Wolf Slayer, Tier V since 0.28)
		add(DropCategory.SLAYER_SVEN, DropTier.RARE, "hamster wheel", "golden tooth");
		add(DropCategory.SLAYER_SVEN, DropTier.VERY_RARE, "furball", "strong wolf catalyst");
		add(DropCategory.SLAYER_SVEN, DropTier.CRAZY_RARE, "spirit rune", "critical vi", "butcher vi", "red claw egg", "slayen't ring",
				"couture rune", "ever regenerating heart");
		add(DropCategory.SLAYER_SVEN, DropTier.PRAY_RNGESUS, "bowl of fresh air", "grizzly salmon", "overflux capacitor", "nature spirit",
				"pointy eye", "soul of the omega");
		add(DropCategory.SLAYER_SVEN, DropTier.RNGESUS_INCARNATE, "celeste dye", "plasma nucleus");

		// Voidgloom Seraph (Enderman Slayer)
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.RARE, "twilight arrow poison", "mana steal i", "transmission tuner", "null atom",
				"smarty pants i");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.VERY_RARE, "hazmat enderman", "pocket espresso machine", "end rune",
				"etherwarp merger");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.CRAZY_RARE, "endersnake rune", "big brain iii", "handy blood chalice", "sinful dice",
				"void conqueror enderman skin");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.PRAY_RNGESUS, "exceedingly rare ender artifact upgrade", "enchant rune", "end stone idol",
				"judgement core");
		add(DropCategory.SLAYER_VOIDGLOOM, DropTier.RNGESUS_INCARNATE, "byzantium dye");

		// Inferno Demonlord (Blaze Slayer)
		add(DropCategory.SLAYER_INFERNO, DropTier.RARE, "bundle of magma arrows", "wisp's ice-flavored water i splash potion", "lavatears rune",
				"mana disintegrator", "kelvin inverter", "scorched power crystal", "duplex i");
		add(DropCategory.SLAYER_INFERNO, DropTier.VERY_RARE, "scorched books", "archfiend dice");
		add(DropCategory.SLAYER_INFERNO, DropTier.CRAZY_RARE, "smoldering vi", "fiery burst rune", "high class archfiend dice");
		add(DropCategory.SLAYER_INFERNO, DropTier.PRAY_RNGESUS, "subzero inverter", "wilson's engineering plans", "sharpness vii");
		add(DropCategory.SLAYER_INFERNO, DropTier.RNGESUS_INCARNATE, "flame dye");

		// Riftstalker Bloodfiend (Vampire Slayer)
		add(DropCategory.SLAYER_RIFTSTALKER, DropTier.RARE, "quantum iii", "soultwist rune", "bubba blister", "fang-tastic chocolate chip",
				"guardian lucky block", "mcgrubber's burger");
		add(DropCategory.SLAYER_RIFTSTALKER, DropTier.VERY_RARE, "unfanged vampire part", "the one");
		add(DropCategory.SLAYER_RIFTSTALKER, DropTier.RNGESUS_INCARNATE, "sangria dye");

		// Dungeons: reward chests of Floor I-VII and Master Mode, rated per run at half the chance of the best chest
		add(DropCategory.DUNGEONS, DropTier.RARE, "adaptive boots", "adaptive helmet", "spirit bone", "spirit wing", "wither leggings");
		add(DropCategory.DUNGEONS, DropTier.VERY_RARE, "bonzo's staff", "master skull - tier 1", "red scarf", "adaptive blade",
				"adaptive chestplate", "adaptive leggings", "first master star", "spirit boots", "spirit shortbow", "spirit sword", "second master star",
				"livid dagger", "shadow assassin cloak", "shadow assassin leggings", "master skull - tier 4", "necromancer lord helmet",
				"sadan's brooch", "necromancer sword", "necromancer lord leggings", "soulweaver gloves");
		add(DropCategory.DUNGEONS, DropTier.CRAZY_RARE, "spirit mask", "warped stone", "shadow fury", "last breath", "shadow assassin chestplate",
				"third master star", "summoning ring", "necromancer lord chestplate", "fel skull", "fourth master star", "giant killer vii",
				"wither chestplate", "auto recombobulator 3000", "fifth master star", "master skull - tier 5", "thunderlord vii", "ice spray wand");
		add(DropCategory.DUNGEONS, DropTier.PRAY_RNGESUS, "precursor eye", "giant's sword", "implosion", "shadow warp", "wither shield",
				"dark claymore");
		add(DropCategory.DUNGEONS, DropTier.RNGESUS_INCARNATE, "livid dye", "necron's handle", "necron dye");

		// Kuudra: paid chest; anything else named after Kuudra (keys, teeth) is at least Rare there.
		add(DropCategory.KUUDRA, DropTier.RARE, "kuudra");
		add(DropCategory.KUUDRA, DropTier.RARE, "wheel of fate");
		add(DropCategory.KUUDRA, DropTier.VERY_RARE, "burning kuudra core", "dusty travel scroll to the kuudra skull", "aurora staff",
				"hollow wand", "mandraa", "molten belt", "molten bracelet", "molten cloak", "molten necklace", "kuudra mandible");
		add(DropCategory.KUUDRA, DropTier.CRAZY_RARE, "ananke feather");
		add(DropCategory.KUUDRA, DropTier.PRAY_RNGESUS, "hellstorm wand", "tormentor");
		add(DropCategory.KUUDRA, DropTier.RNGESUS_INCARNATE, "tentacle dye");

		// Diana (Mythological Ritual): drop chance times the share of the creature among Griffin burrow mobs
		add(DropCategory.DIANA, DropTier.RARE, "hilt of revelations", "griffin feather");
		add(DropCategory.DIANA, DropTier.VERY_RARE, "crochet tiger plushie", "washed-up souvenir", "cretan urn", "antique remedies",
				"dwarf turtle shelmet");
		add(DropCategory.DIANA, DropTier.CRAZY_RARE, "chimera i");
		add(DropCategory.DIANA, DropTier.PRAY_RNGESUS, "daedalus stick", "minos relic", "brain food", "looting vii", "crown of greed");
		add(DropCategory.DIANA, DropTier.RNGESUS_INCARNATE, "fateful stinger", "manti-core", "shimmering wool", "mythological dye");

		// Fishing: drop chance times the share of the sea creature among catches
		add(DropCategory.FISHING, DropTier.RARE, "slug boots", "moogma leggings", "thunder fragment");
		add(DropCategory.FISHING, DropTier.VERY_RARE, "fairy's fedora", "fairy's polo", "fairy's trousers", "fairy's galoshes", "respite i",
				"eroc enots egrofer", "unlucky doubloon", "emperor's skull", "blade of the volcano", "charm i", "flaming chestplate",
				"staff of the volcano", "icy sinker", "pumpkin guts", "lucky hoof", "great white shark tooth", "squid boots", "squid pet",
				"broken radar", "edible seaweed", "rabbit hat", "caster vi");
		add(DropCategory.FISHING, DropTier.CRAZY_RARE, "magnet vi", "frail vi", "water hydra head", "blessing vi", "flying fish pet",
				"pitchin' koi", "taurus helmet", "flash i", "magma lord fragment", "fire protection vi", "baby yeti pet", "megalodon pet",
				"lucky clover core");
		add(DropCategory.FISHING, DropTier.PRAY_RNGESUS, "bobbin' scriptures", "mound of seagrass", "distant echo", "isopod husk", "pyroclasm vi",
				"severed pincer", "chain of the end times", "deep sea orb", "spooky hook", "vampire fang", "shredded line", "octopus tendril",
				"troubled bubble");
		add(DropCategory.FISHING, DropTier.RNGESUS_INCARNATE, "aquamarine dye", "bone dye", "snake eyes", "titanoboa shed", "prince's crown jewel",
				"lily pad minion xii upgrade stone", "vibrant coral", "carmine dye", "reinforced netting", "radioactive vial", "scuttler shell",
				"brimstone handle", "burnt texts", "iceberg dye", "midnight dye", "tiki mask");

		// Mining: Crystal Nucleus per bundle, Glacite, Scatha, Bal, Sneaky Creepers
		add(DropCategory.MINING, DropTier.RARE, "treasurite", "wishing compass", "precious pearl", "claw fossil", "jaderald",
				"dwarven o's gemstone grahams", "prehistoric egg");
		add(DropCategory.MINING, DropTier.VERY_RARE, "recall potion", "scatha pet", "pure mithril gem", "glacite jewel");
		add(DropCategory.MINING, DropTier.CRAZY_RARE, "quick claw", "perfect+gemstone");
		add(DropCategory.MINING, DropTier.PRAY_RNGESUS, "divan's alloy", "flawless jasper gemstone", "flawless ruby gemstone",
				"flawless amethyst gemstone", "flawless jade gemstone", "flawless amber gemstone", "flawless sapphire gemstone",
				"flawless topaz gemstone", "gunpowder mines legacy disc");
		add(DropCategory.MINING, DropTier.RNGESUS_INCARNATE, "jade dye", "bal pet", "exp share core");

		// Garden: pests and RARE CROPs
		add(DropCategory.GARDEN, DropTier.RARE, "clipped wings", "fire in a bottle", "mantid claw", "vermin vaporizer chip", "beady eyes",
				"bookworm's favorite book", "locust larva", "cropie");
		add(DropCategory.GARDEN, DropTier.VERY_RARE, "atmospheric filter", "chirping stereo", "slug pet", "squeaky mousemat", "wriggling larva",
				"squash");
		add(DropCategory.GARDEN, DropTier.CRAZY_RARE, "rat pet", "fermento", "overclocker 3000");
		add(DropCategory.GARDEN, DropTier.PRAY_RNGESUS, "burrowing spores", "pesterminator");
		add(DropCategory.GARDEN, DropTier.RNGESUS_INCARNATE, "dung dye");

		// The End: Zealots, Endermen, the End Stone Protector and the dragons
		add(DropCategory.END, DropTier.RARE, "crystal fragment");
		add(DropCategory.END, DropTier.VERY_RARE, "protection vii");
		add(DropCategory.END, DropTier.CRAZY_RARE, "tier boost core", "dragon claw", "aspect of the dragons");
		add(DropCategory.END, DropTier.PRAY_RNGESUS, "enderman pet", "dragon horn", "ender dragon", "power vii");
		add(DropCategory.END, DropTier.RNGESUS_INCARNATE, "pearlescent dye");

		// Crimson Isle minibosses
		add(DropCategory.CRIMSON_ISLE, DropTier.RARE, "vicious iii", "magma cube pet");
		add(DropCategory.CRIMSON_ISLE, DropTier.VERY_RARE, "counter-strike v", "flaming fist", "fire freeze staff", "wand of strength",
				"ragnarock", "fire veil wand", "fire fury staff", "molten cube");
		add(DropCategory.CRIMSON_ISLE, DropTier.RNGESUS_INCARNATE, "cyclamen dye");

		// The Rift
		add(DropCategory.RIFT, DropTier.RNGESUS_INCARNATE, "celadon dye");

		// Summoning Eyes drop from the Voidgloom Seraph and from Special Zealots: the area decides.
		add(null, DropTier.CRAZY_RARE, "summoning eye");

		// Pets: the Phoenix drops from any mob, about once in millions of kills.
		add(DropCategory.PETS, DropTier.RNGESUS_INCARNATE, "phoenix");

		// Anywhere: every dye is a famous RNG drop; the Recombobulator a welcome one.
		add(null, DropTier.RARE, "recombobulator");
		add(null, DropTier.PRAY_RNGESUS, " dye");

		ENTRIES.sort(Comparator.comparingInt(Entry::length).reversed());
	}

	/**
	 * Items that cannot drop at all, so a line naming one never plays an animation: the Spirit Sceptre is
	 * crafted from Spirit Wings (no reward chest or mob has it), the Enrager can no longer be obtained, and
	 * the Dwarven Handwarmers are forged.
	 */
	private static final List<String> NEVER_DROPPED = List.of("spirit sceptre", "enrager", "dwarven handwarmers");

	private ItemDatabase() {
	}

	/** True for an item that cannot drop (see {@link #NEVER_DROPPED}). */
	public static boolean isNeverDropped(String itemName) {
		if (itemName == null) {
			return false;
		}
		String lower = itemName.toLowerCase(Locale.ROOT);
		for (String name : NEVER_DROPPED) {
			if (lower.contains(name)) {
				return true;
			}
		}
		return false;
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

	/** What was found for a name: the album asks for hundreds of finds at once, and the list is long. */
	private static final Map<String, Optional<Entry>> FOUND = new ConcurrentHashMap<>();
	private static final int KEPT = 2_000;

	/** Returns the best entry for this item name, or {@code null} if the item is not known. */
	public static Entry find(String itemName) {
		if (itemName == null || itemName.isBlank()) {
			return null;
		}
		Optional<Entry> known = FOUND.get(itemName);
		if (known == null) {
			known = Optional.ofNullable(search(itemName));
			if (FOUND.size() >= KEPT) {
				FOUND.clear();
			}
			FOUND.put(itemName, known);
		}
		return known.orElse(null);
	}

	private static Entry search(String itemName) {
		String lower = " " + itemName.toLowerCase(Locale.ROOT);
		for (Entry entry : ENTRIES) {
			if (entry.matches(lower)) {
				return entry;
			}
		}
		return null;
	}
}
