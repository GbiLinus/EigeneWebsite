package dev.rngdropfx.tools;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.rngdropfx.items.ItemUpgrades;
import dev.rngdropfx.items.ItemUpgrades.Cost;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;

/**
 * Everything one item needs to be maxed: books, stars, gemstones, parts, the reforge, its ultimate and every
 * other enchantment at the highest level, each as one step with what it costs. Where only one of several
 * fits, the step carries the options and starts with the one most players want.
 */
public final class MaxPlan {
	/** The parts of a plan, in the order they are shown. */
	public enum Group {
		BASICS, STARS, GEMS, PARTS, ULTIMATE, ENCHANTS
	}

	/**
	 * One way to fill a step.
	 *
	 * @param id   how the player's data names it, e.g. {@code thunderlord}, {@code JASPER}, {@code TITAN_LINE}
	 * @param name what is shown
	 * @param item the item whose picture stands for it, or null
	 */
	public record Option(String id, String name, String item) {
	}

	/** One step: from what the item has now to {@link #need}. */
	public static final class Step {
		public final String key;
		public final Group group;
		/** The shown name in the game's own words, or a language key ({@link #translated}). */
		public final String name;
		public final boolean translated;
		/** The highest level or the number of books; 1 for things an item has or has not. */
		public final int need;
		/** What can fill the step; empty if there is only one way. */
		public final List<Option> options;
		/** The option the plan uses, or null. */
		public final Option option;
		/** The enchantment behind the step, or null. */
		public final Enchants.Enchant enchant;
		/** What each level costs, one entry per level; empty for enchantments, whose books are priced apart. */
		public final List<List<Cost>> levels;
		/** Whether the step starts switched off: it conflicts with a better one. */
		public final boolean optional;
		/** The item whose picture stands for the step, or null. */
		public final String icon;

		private Step(String key, Group group, String name, boolean translated, int need, List<Option> options, Option option, Enchants.Enchant enchant,
				List<List<Cost>> levels, boolean optional, String icon) {
			this.key = key;
			this.group = group;
			this.name = name;
			this.translated = translated;
			this.need = need;
			this.options = options;
			this.option = option;
			this.enchant = enchant;
			this.levels = levels;
			this.optional = optional;
			this.icon = icon;
		}

		/** Under which key the item's progress is stored: with options, each keeps its own. */
		public String haveKey() {
			if (enchant != null) {
				return "ench:" + enchant.id();
			}
			return option == null ? key : key + ":" + option.id();
		}

		/** How far the item is, at most {@link #need}. A gemstone slot stays open whichever gemstone the plan wants. */
		public int have(Map<String, Integer> all) {
			int level = all.getOrDefault(haveKey(), 0);
			if (group == Group.GEMS) {
				level = Math.max(level, Math.min(need - 1, all.getOrDefault(key, 0)));
			}
			return Math.max(0, Math.min(need, level));
		}
	}

	/** What one of an item costs: coins, 0 if nobody sells it, below 0 while the price loads. */
	public interface Prices {
		double each(String id);
	}

	/** Something to buy for a step. */
	public record Buy(String id, long amount, double each) {
		public double total() {
			return amount * each;
		}
	}

	/**
	 * What a step still costs.
	 *
	 * @param loading whether a price is still on its way
	 * @param unknown whether something has no price: drops, NPC items, things nobody sells
	 */
	public record Price(double coins, List<Buy> buys, boolean loading, boolean unknown) {
		static final Price FREE = new Price(0.0, List.of(), false, false);
	}

	private static final Set<String> MELEE = Set.of("SWORD", "LONGSWORD", "GAUNTLET", "FISHING_WEAPON");
	private static final Set<String> ARMOR = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "CARNIVAL_MASK");
	private static final Set<String> EQUIPMENT = Set.of("NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET");
	private static final Set<String> NECRON_BLADES = Set.of("NECRON_BLADE", "HYPERION", "VALKYRIE", "ASTRAEA", "SCYLLA");
	private static final Set<String> TUNERS = Set.of("ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID", "ETHERWARP_CONDUIT", "SINSEEKER_SCYTHE");
	private static final List<String> MASTER_STARS = List.of("FIRST_MASTER_STAR", "SECOND_MASTER_STAR", "THIRD_MASTER_STAR", "FOURTH_MASTER_STAR",
			"FIFTH_MASTER_STAR");
	private static final List<String> COMBAT_GEMS = List.of("JASPER", "SAPPHIRE", "RUBY", "AMETHYST", "ONYX", "OPAL");
	private static final List<String> ALL_GEMS = List.of("JASPER", "SAPPHIRE", "RUBY", "AMETHYST", "ONYX", "OPAL", "JADE", "AMBER", "TOPAZ", "AQUAMARINE",
			"CITRINE", "PERIDOT");

	/** The start of an ID that stands for a whole item type instead of one item. */
	public static final String TYPE = "TYPE:";

	private MaxPlan() {
	}

	/** Whether there is anything to plan for an item of this category. */
	public static boolean covers(SkyblockItem item) {
		return Enchants.typeOf(item.category()) != null || item.category().equals("ACCESSORY") || item.category().equals("DEPLOYABLE");
	}

	/**
	 * All steps of an item.
	 *
	 * @param choices step key → chosen option; steps without an entry use the first or best option
	 */
	public static List<Step> steps(SkyblockItem item, Map<String, String> choices) {
		String category = item.category().toUpperCase(Locale.ROOT);
		String type = Enchants.typeOf(category);
		String kind = type == null ? category : type;
		ItemUpgrades upgrades = item.upgrades();
		String id = item.id();
		boolean mage = mage(item);
		List<Step> steps = new ArrayList<>();
		boolean weapon = MELEE.contains(kind) || kind.equals("BOW");
		boolean armor = ARMOR.contains(kind);

		// Books and other upgrades every item of the kind can have.
		steps.add(single("recomb", Group.BASICS, "RECOMBOBULATOR_3000"));
		reforge(steps, item, kind, mage, choices);
		if (weapon || armor) {
			steps.add(repeated("hpb", Group.BASICS, "HOT_POTATO_BOOK", 10));
			steps.add(repeated("fuming", Group.BASICS, "FUMING_POTATO_BOOK", 5));
		}
		if (weapon) {
			steps.add(single("war", Group.BASICS, "THE_ART_OF_WAR"));
		}
		if (armor) {
			steps.add(single("peace", Group.BASICS, "THE_ART_OF_PEACE"));
		}
		switch (kind) {
			case "FARMING_TOOL" -> {
				steps.add(repeated("ffd", Group.BASICS, "FARMING_FOR_DUMMIES", 5));
				steps.add(repeated("overclock", Group.BASICS, "OVERCLOCKER_3000", 10));
			}
			case "VACUUM" -> {
				steps.add(repeated("ffd", Group.BASICS, "FARMING_FOR_DUMMIES", 5));
				steps.add(repeated("bookworm", Group.BASICS, "BOOKWORM_BOOK", 5));
			}
			case "DRILL" -> steps.add(repeated("polarvoid", Group.BASICS, "POLARVOID_BOOK", 5));
			case "FISHING_ROD", "FISHING_WEAPON" -> steps.add(repeated("wetbook", Group.BASICS, "WET_BOOK", 5));
			case "AXE" -> steps.add(single("singularity", Group.BASICS, "WOOD_SINGULARITY"));
			case "WAND" -> steps.add(repeated("disintegrator", Group.BASICS, "MANA_DISINTEGRATOR", 10));
			case "DEPLOYABLE" -> {
				steps.add(repeated("disintegrator", Group.BASICS, "MANA_DISINTEGRATOR", 10));
				steps.add(single("jalapeno", Group.BASICS, "JALAPENO_BOOK"));
			}
			case "ACCESSORY" -> {
				if (item.tier().equals("LEGENDARY") || item.tier().equals("MYTHIC")) {
					steps.add(single("enrichment", Group.BASICS, "ACCESSORY_ENRICHMENT"));
				}
			}
			default -> {
			}
		}
		if (kind.equals("DRILL") || id.startsWith("DIVAN_")) {
			steps.add(single("divan_coating", Group.BASICS, "DIVAN_POWDER_COATING"));
		}
		if (TUNERS.contains(id)) {
			steps.add(repeated("tuner", Group.BASICS, "TRANSMISSION_TUNER", 4));
		}

		// Stars.
		if (upgrades.convert() != null && !upgrades.dungeon()) {
			steps.add(new Step("dungeon", Group.STARS, "rngdropfx.plan.dungeonize", true, 1, List.of(), null, null, List.of(List.of(upgrades.convert())), false,
					upgrades.convert().id()));
		}
		if (!upgrades.stars().isEmpty()) {
			steps.add(new Step("stars", Group.STARS, "rngdropfx.plan.stars", true, upgrades.stars().size(), List.of(), null, null, upgrades.stars(), false,
					upgrades.stars().get(0).isEmpty() ? null : upgrades.stars().get(0).get(0).id()));
			if (upgrades.stars().size() == 5 && (upgrades.dungeon() || upgrades.convert() != null)) {
				List<List<Cost>> master = new ArrayList<>();
				for (String star : MASTER_STARS) {
					master.add(List.of(new Cost(star, 1)));
				}
				steps.add(new Step("master", Group.STARS, "rngdropfx.plan.master_stars", true, 5, List.of(), null, null, master, false, "FIFTH_MASTER_STAR"));
			}
		}

		gems(steps, item, mage, choices);
		parts(steps, item, kind, choices);
		enchants(steps, item, type, mage, choices);
		return Collections.unmodifiableList(steps);
	}

	/** Whether an item is made for magic: its own gemstone slots are Sapphire, or it is known for it. */
	private static boolean mage(SkyblockItem item) {
		boolean sapphire = false;
		for (ItemUpgrades.Slot slot : item.upgrades().gems()) {
			if (slot.type().equals("JASPER") || slot.type().equals("RUBY")) {
				return false;
			}
			sapphire |= slot.type().equals("SAPPHIRE");
		}
		return sapphire || item.id().contains("AURORA");
	}

	/** What the item's own gemstone slots say it is for: mining, farming, fishing, foraging or null. */
	private static String trade(SkyblockItem item) {
		for (ItemUpgrades.Slot slot : item.upgrades().gems()) {
			switch (slot.type()) {
				case "JADE", "AMBER", "TOPAZ", "MINING" -> {
					return "mining";
				}
				case "PERIDOT" -> {
					return "farming";
				}
				case "AQUAMARINE" -> {
					return "fishing";
				}
				case "CITRINE" -> {
					return "foraging";
				}
				default -> {
				}
			}
		}
		return null;
	}

	private static Step single(String key, Group group, String itemId) {
		return repeated(key, group, itemId, 1);
	}

	private static Step repeated(String key, Group group, String itemId, int count) {
		return new Step(key, group, nameOf(itemId), false, count, List.of(), null, null, Collections.nCopies(count, List.of(new Cost(itemId, 1))), false, itemId);
	}

	/** The option chosen by the player, else the preferred one, else the first. */
	private static Option choose(String key, List<Option> options, String preferred, Map<String, String> choices) {
		String wanted = choices.get(key);
		for (int round = 0; round < 2; round++) {
			String look = round == 0 ? wanted : preferred;
			for (Option option : options) {
				if (option.id().equals(look)) {
					return option;
				}
			}
		}
		return options.get(0);
	}

	private static void reforge(List<Step> steps, SkyblockItem item, String kind, boolean mage, Map<String, String> choices) {
		String trade = trade(item);
		String group;
		String best = null;
		if (MELEE.contains(kind)) {
			group = "sword";
			best = mage ? "heroic" : "withered";
		} else if (kind.equals("BOW")) {
			group = "bow";
		} else if (ARMOR.contains(kind)) {
			group = "armor";
			if (trade != null) {
				best = switch (trade) {
					case "mining" -> "jaded";
					case "farming" -> "mossy";
					case "fishing" -> "submerged";
					default -> "groovy";
				};
			} else {
				best = mage ? kind.equals("CHESTPLATE") ? "loving" : "necrotic" : "ancient";
			}
		} else if (EQUIPMENT.contains(kind)) {
			group = "equipment";
			if (trade != null) {
				best = switch (trade) {
					case "mining" -> "royal";
					case "farming" -> "rooted";
					case "fishing" -> "snowy";
					default -> "majestic";
				};
			} else {
				best = mage ? "glistening" : "strengthened";
			}
		} else {
			group = switch (kind) {
				case "DRILL", "PICKAXE" -> "mining";
				case "FARMING_TOOL" -> "farming";
				case "AXE" -> "foraging";
				case "VACUUM" -> "vacuum";
				case "FISHING_ROD" -> "rod";
				default -> "";
			};
		}
		List<Reforges.Reforge> reforges = Reforges.of(group);
		if (reforges.isEmpty()) {
			return;
		}
		List<Option> options = new ArrayList<>();
		for (Reforges.Reforge reforge : reforges) {
			options.add(new Option(reforge.key(), reforge.name(), reforge.stone()));
		}
		Option option = choose("reforge", options, best, choices);
		Reforges.Reforge chosen = reforges.get(options.indexOf(option));
		List<Cost> cost = chosen.stone() == null ? List.of()
				: List.of(new Cost(chosen.stone(), 1), new Cost(ItemUpgrades.COINS, chosen.applyCost()));
		steps.add(new Step("reforge", Group.BASICS, option.name(), false, 1, List.copyOf(options), option, null, List.of(cost), false,
				chosen.stone() == null ? "ANVIL" : chosen.stone()));
	}

	private static void gems(List<Step> steps, SkyblockItem item, boolean mage, Map<String, String> choices) {
		List<ItemUpgrades.Slot> slots = item.upgrades().gems();
		// An open choice follows the item's other slots: a weapon with a Sapphire slot gets Sapphires.
		String own = null;
		for (ItemUpgrades.Slot slot : slots) {
			if (ALL_GEMS.contains(slot.type())) {
				own = slot.type();
				break;
			}
		}
		for (int i = 0; i < slots.size(); i++) {
			ItemUpgrades.Slot slot = slots.get(i);
			List<String> fits = switch (slot.type()) {
				case "COMBAT" -> COMBAT_GEMS;
				case "DEFENSIVE" -> List.of("RUBY", "AMETHYST", "OPAL");
				case "MINING" -> List.of("JADE", "AMBER", "TOPAZ");
				case "UNIVERSAL", "CHISEL" -> ALL_GEMS;
				default -> List.of(slot.type());
			};
			List<Option> options = new ArrayList<>();
			for (String gem : fits) {
				options.add(new Option(gem, "Perfect " + title(gem), "PERFECT_" + gem + "_GEM"));
			}
			String preferred = own != null ? own : mage ? "SAPPHIRE" : null;
			Option option = choose("gem:" + i, options, preferred, choices);
			List<List<Cost>> levels = new ArrayList<>();
			if (!slot.unlock().isEmpty()) {
				levels.add(slot.unlock());
			}
			levels.add(List.of(new Cost("PERFECT_" + option.id() + "_GEM", 1)));
			steps.add(new Step("gem:" + i, Group.GEMS, option.name(), false, levels.size(), options.size() > 1 ? List.copyOf(options) : List.of(),
					options.size() > 1 ? option : null, null, levels, false, "PERFECT_" + option.id() + "_GEM"));
		}
	}

	private static void parts(List<Step> steps, SkyblockItem item, String kind, Map<String, String> choices) {
		if (kind.equals("DRILL")) {
			steps.add(part("engine", choices, "AMBER_POLISHED_DRILL_ENGINE", "SAPPHIRE_POLISHED_DRILL_ENGINE", "RUBY_POLISHED_DRILL_ENGINE",
					"TITANIUM_DRILL_ENGINE", "MITHRIL_DRILL_ENGINE"));
			steps.add(part("tank", choices, "PERFECTLY_CUT_FUEL_TANK", "GEMSTONE_FUEL_TANK", "TITANIUM_FUEL_TANK", "MITHRIL_FUEL_TANK"));
			steps.add(part("module", choices, "GOBLIN_OMELETTE_BLUE_CHEESE", "GOBLIN_OMELETTE_PESTO", "GOBLIN_OMELETTE_SPICY",
					"GOBLIN_OMELETTE_SUNNY_SIDE", "GOBLIN_OMELETTE"));
		}
		if (kind.equals("FISHING_ROD") || kind.equals("FISHING_WEAPON")) {
			steps.add(part("line", choices, "TITAN_LINE", "SHREDDED_LINE", "TROPHY_LINE", "SPEEDY_LINE"));
			steps.add(part("hook", choices, "TREASURE_HOOK", "HOTSPOT_HOOK", "PHANTOM_HOOK", "PUDDLE_JUMPER_HOOK", "EPIC_HOOK", "RARE_HOOK", "UNCOMMON_HOOK",
					"COMMON_HOOK"));
			steps.add(part("sinker", choices, "HOTSPOT_SINKER", "LOTUS_SINKER", "JUNK_SINKER", "STINGY_SINKER", "CHUM_SINKER", "SPONGE_SINKER",
					"PRISMARINE_SINKER", "ICY_SINKER", "FESTIVE_SINKER", "COD_SINKER"));
		}
		if (NECRON_BLADES.contains(item.id())) {
			steps.add(single("scroll:WITHER_SHIELD_SCROLL", Group.PARTS, "WITHER_SHIELD_SCROLL"));
			steps.add(single("scroll:IMPLOSION_SCROLL", Group.PARTS, "IMPLOSION_SCROLL"));
			steps.add(single("scroll:SHADOW_WARP_SCROLL", Group.PARTS, "SHADOW_WARP_SCROLL"));
		}
		if (item.upgrades().powerScroll()) {
			steps.add(part("power_scroll", choices, "SAPPHIRE_POWER_SCROLL", "RUBY_POWER_SCROLL", "JASPER_POWER_SCROLL", "AMETHYST_POWER_SCROLL",
					"AMBER_POWER_SCROLL", "OPAL_POWER_SCROLL", "JADE_POWER_SCROLL", "TOPAZ_POWER_SCROLL"));
		}
		if (item.id().equals("ASPECT_OF_THE_VOID")) {
			steps.add(new Step("etherwarp", Group.PARTS, nameOf("ETHERWARP_CONDUIT"), false, 1, List.of(), null, null,
					List.of(List.of(new Cost("ETHERWARP_CONDUIT", 1), new Cost("ETHERWARP_MERGER", 1))), false, "ETHERWARP_CONDUIT"));
		}
	}

	private static Step part(String key, Map<String, String> choices, String... ids) {
		List<Option> options = new ArrayList<>();
		for (String id : ids) {
			options.add(new Option(id, nameOf(id), id));
		}
		Option option = choose("part:" + key, options, null, choices);
		return new Step("part:" + key, Group.PARTS, option.name(), false, 1, List.copyOf(options), option, null, List.of(List.of(new Cost(option.id(), 1))),
				false, option.id());
	}

	private static void enchants(List<Step> steps, SkyblockItem item, String type, boolean mage, Map<String, String> choices) {
		Enchants.Sheet sheet = type == null ? null : Enchants.sheet(type);
		if (sheet == null) {
			return;
		}
		boolean alone = false;
		List<Enchants.Enchant> ultimates = new ArrayList<>(sheet.ultimates());
		if (item.id().startsWith("ASPECT_OF_THE_JERRY")) {
			ultimates.add(0, Enchants.enchant("ultimate_jerry", type));
		}
		if (!ultimates.isEmpty()) {
			String best = null;
			if (mage) {
				best = ARMOR.contains(type) ? "ultimate_wisdom" : "ultimate_wise";
			} else if (ARMOR.contains(type) && "fishing".equals(trade(item))) {
				best = "ultimate_bobbin_time";
			}
			Step step = enchantStep("ultimate", Group.ULTIMATE, ultimates, best, choices);
			steps.add(step);
			// One For All takes every other enchantment off the item.
			alone = step.enchant.id().equals("ultimate_one_for_all");
		}
		if (alone) {
			return;
		}
		List<Step> found = new ArrayList<>();
		for (List<Enchants.Enchant> choice : sheet.choices()) {
			String key = "pool:" + choice.get(0).id();
			found.add(enchantStep(key, Group.ENCHANTS, choice, choice.get(0).id().startsWith("turbo_") ? crop(item.id()) : null, choices));
		}
		for (Enchants.Enchant enchant : sheet.single()) {
			boolean optional = false;
			for (String other : Enchants.conflictsOf(enchant.id())) {
				optional |= sheet.single().stream().anyMatch(e -> e.id().equals(other));
			}
			found.add(new Step("ench:" + enchant.id(), Group.ENCHANTS, enchant.name(), false, enchant.max(), List.of(), null, enchant, List.of(), optional, null));
		}
		found.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
		steps.addAll(found);
	}

	private static Step enchantStep(String key, Group group, List<Enchants.Enchant> enchants, String preferred, Map<String, String> choices) {
		List<Option> options = new ArrayList<>();
		for (Enchants.Enchant enchant : enchants) {
			options.add(new Option(enchant.id(), enchant.name(), null));
		}
		Option option = choose(key, options, preferred, choices);
		Enchants.Enchant enchant = enchants.get(options.indexOf(option));
		return new Step(key, group, enchant.name(), false, enchant.max(), options.size() > 1 ? List.copyOf(options) : List.of(), options.size() > 1 ? option : null,
				enchant, List.of(), false, null);
	}

	/** The turbo enchantment of a farming tool's crop, or null for tools of every crop. */
	private static String crop(String id) {
		String[][] crops = {{"CANE", "turbo_cane"}, {"CARROT", "turbo_carrot"}, {"POTATO", "turbo_potato"}, {"WHEAT", "turbo_wheat"}, {"WARTS", "turbo_warts"},
				{"SUNFLOWER", "turbo_sunflower"}, {"ROSE", "turbo_rose"}, {"CACTUS", "turbo_cactus"}, {"COCO", "turbo_coco"}, {"FUNGI", "turbo_mushrooms"},
				{"MELON", "turbo_melon"}, {"PUMPKIN", "turbo_pumpkin"}};
		for (String[] crop : crops) {
			if (id.contains(crop[0])) {
				return crop[1];
			}
		}
		return null;
	}

	// ----- What it costs -----

	/** What a step costs from the level the item has now. */
	public static Price price(Step step, int have, Prices prices) {
		if (have >= step.need) {
			return Price.FREE;
		}
		if (step.enchant != null) {
			return enchantPrice(step.enchant, Math.max(0, have), prices);
		}
		List<Buy> buys = new ArrayList<>();
		for (int level = Math.max(0, have); level < step.levels.size(); level++) {
			for (Cost cost : step.levels.get(level)) {
				merge(buys, cost.id(), cost.amount(), prices);
			}
		}
		return total(buys, false);
	}

	private static void merge(List<Buy> buys, String id, long amount, Prices prices) {
		for (int i = 0; i < buys.size(); i++) {
			if (buys.get(i).id().equals(id)) {
				buys.set(i, new Buy(id, buys.get(i).amount() + amount, buys.get(i).each()));
				return;
			}
		}
		buys.add(new Buy(id, amount, id.equals(ItemUpgrades.COINS) ? 1.0 : prices.each(id)));
	}

	private static Price total(List<Buy> buys, boolean unknown) {
		double coins = 0.0;
		boolean loading = false;
		for (Buy buy : buys) {
			if (buy.each() < 0.0) {
				loading = true;
			} else if (buy.each() == 0.0) {
				unknown = true;
			} else {
				coins += buy.total();
			}
		}
		return new Price(coins, List.copyOf(buys), loading, unknown);
	}

	private static Price enchantPrice(Enchants.Enchant enchant, int have, Prices prices) {
		List<Buy> buys = new ArrayList<>();
		boolean unknown = false;
		if (enchant.note().equals("grows")) {
			// Only the first level is a book; the rest comes with use.
			if (have < 1) {
				merge(buys, enchant.book(1), 1, prices);
			}
			return total(buys, false);
		}
		int bookMax = enchant.bookMax();
		boolean silex = enchant.note().equals("silex") && enchant.max() > 5;
		if (silex) {
			bookMax = 5;
			merge(buys, "SIL_EX", enchant.max() - Math.max(5, have), prices);
		}
		for (int i = 0; i < enchant.endcaps().size(); i++) {
			if (have < bookMax + i + 1) {
				merge(buys, enchant.endcaps().get(i), 1, prices);
			}
		}
		if (have < bookMax) {
			Buy book = book(enchant, bookMax, prices);
			if (book != null) {
				buys.add(book);
			} else if (bookMax > 5) {
				unknown = true;
			}
			// Without a price, levels up to V are what the Enchantment Table gives.
		}
		return total(buys, unknown);
	}

	/**
	 * The cheapest way to a book of this level: the book itself, or lower ones combined on an anvil (two of one
	 * level make the next). Null if none of them is for sale.
	 */
	static Buy book(Enchants.Enchant enchant, int level, Prices prices) {
		Buy best = null;
		long amount = 1;
		for (int from = level; from >= 1; from--) {
			String id = enchant.book(from);
			double each = prices.each(id);
			if (each < 0.0) {
				return new Buy(id, 1, each);
			}
			if (each > 0.0 && (best == null || each * amount < best.total())) {
				best = new Buy(id, amount, each);
			}
			if (from > enchant.combine()) {
				break;
			}
			amount *= 2;
		}
		return best;
	}

	// ----- Names -----

	/** An item's shown name from the item list, else made from its ID. */
	public static String nameOf(String id) {
		if (id.startsWith("ENCHANTMENT_")) {
			int cut = id.lastIndexOf('_');
			try {
				return Enchants.name(id.substring("ENCHANTMENT_".length(), cut)) + " " + Enchants.roman(Integer.parseInt(id.substring(cut + 1)));
			} catch (NumberFormatException | StringIndexOutOfBoundsException e) {
				return title(id);
			}
		}
		if (id.startsWith("ESSENCE_")) {
			return title(id.substring("ESSENCE_".length())) + " Essence";
		}
		SkyblockItem item = SkyblockItemIndex.byId(id);
		return item == null ? title(id) : item.name();
	}

	/** "HOT_POTATO_BOOK" is "Hot Potato Book". */
	static String title(String id) {
		StringBuilder text = new StringBuilder();
		for (String word : id.split("_")) {
			if (word.isEmpty()) {
				continue;
			}
			if (!text.isEmpty()) {
				text.append(' ');
			}
			text.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1).toLowerCase(Locale.ROOT));
		}
		return text.toString();
	}
}
