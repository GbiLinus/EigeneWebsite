package dev.rngdropfx.profit;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * What is gathered by breaking blocks: each has a tracker of its own, which starts once you work on its blocks. The
 * blocks are those the SkyBlock wiki names for each material; some mean something else in
 * another place, prismarine is Mithril only in the mines. The items are matched by their SkyBlock ID, so what a
 * compactor makes of them and what goes into the sacks belongs to the same tracker.
 */
public enum Gather {
	DIAMOND(Activity.MINING, "Diamond", () -> Items.DIAMOND, 0x6FE3F2, "(ENCHANTED_)?DIAMOND(_BLOCK|_ORE)?", "diamond_ore", "deepslate_diamond_ore", "diamond_block"),
	COAL(Activity.MINING, "Coal", () -> Items.COAL, 0x8C95A6, "(ENCHANTED_)?COAL(_BLOCK|_ORE)?", "coal_ore", "deepslate_coal_ore", "coal_block"),
	IRON(Activity.MINING, "Iron", () -> Items.IRON_INGOT, 0xE0D3C8, "(ENCHANTED_)?IRON(_INGOT|_BLOCK|_ORE)?", "iron_ore", "deepslate_iron_ore", "iron_block"),
	GOLD(Activity.MINING, "Gold", () -> Items.GOLD_INGOT, 0xFFD45A, "(ENCHANTED_)?GOLD(_INGOT|_BLOCK|_ORE)?", "gold_ore", "deepslate_gold_ore", "nether_gold_ore",
			"gold_block"),
	LAPIS(Activity.MINING, "Lapis Lazuli", () -> Items.LAPIS_LAZULI, 0x5B82FF, "INK_SACK:4|LAPIS_(ORE|BLOCK)|ENCHANTED_LAPIS_LAZULI(_BLOCK)?", "lapis_ore",
			"deepslate_lapis_ore", "lapis_block"),
	REDSTONE(Activity.MINING, "Redstone", () -> Items.REDSTONE, 0xFF5A4F, "(ENCHANTED_)?REDSTONE(_BLOCK|_ORE)?", "redstone_ore", "deepslate_redstone_ore",
			"redstone_block"),
	EMERALD(Activity.MINING, "Emerald", () -> Items.EMERALD, 0x4FE07F, "(ENCHANTED_)?EMERALD(_BLOCK|_ORE)?", "emerald_ore", "deepslate_emerald_ore", "emerald_block"),
	QUARTZ(Activity.MINING, "Quartz", () -> Items.QUARTZ, 0xF1E9DF, "(ENCHANTED_)?QUARTZ(_BLOCK|_ORE)?", "nether_quartz_ore", "quartz_block"),
	OBSIDIAN(Activity.MINING, "Obsidian", () -> Items.OBSIDIAN, 0x9A7BD0, "(ENCHANTED_)?OBSIDIAN", "obsidian"),
	GLOWSTONE(Activity.MINING, "Glowstone", () -> Items.GLOWSTONE_DUST, 0xFFD98A, "GLOWSTONE(_DUST)?|ENCHANTED_GLOWSTONE(_DUST)?", "glowstone"),
	END_STONE(Activity.MINING, "End Stone", () -> Items.END_STONE, 0xE8E5A8, "ENDER_STONE|ENCHANTED_ENDSTONE", "end_stone"),
	MYCELIUM(Activity.MINING, "Mycelium", () -> Items.MYCELIUM, 0xB79BC4, "MYCEL|ENCHANTED_MYCELIUM(_CUBE)?", "mycelium"),
	RED_SAND(Activity.MINING, "Red Sand", () -> Items.RED_SAND, 0xE08A4A, "SAND:1|ENCHANTED_RED_SAND(_CUBE)?", "red_sand"),
	SULPHUR(Activity.MINING, "Sulphur", () -> Items.GLOWSTONE_DUST, 0xF2E35A, "SULPHUR(_ORE)?|ENCHANTED_SULPHUR(_CUBE)?", "sponge"),
	MITHRIL(Activity.MINING, "Mithril & Titanium", () -> Items.PRISMARINE_CRYSTALS, 0x7FE0C8,
			"MITHRIL_ORE|ENCHANTED_MITHRIL|TITANIUM_ORE|ENCHANTED_TITANIUM", "cyan_terracotta", "gray_wool", "dark_prismarine", "prismarine_bricks", "prismarine",
			"light_blue_wool", "polished_diorite"),
	GEMSTONE(Activity.MINING, "Gemstones", () -> Items.AMETHYST_SHARD, 0xE07BFF, "(ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_\\w+_GEM"),
	GLACITE(Activity.MINING, "Glacite", () -> Items.PACKED_ICE, 0x9BD8FF, "(ENCHANTED_)?GLACITE", "packed_ice"),
	UMBER(Activity.MINING, "Umber", () -> Items.TERRACOTTA, 0xC07A4A, "(ENCHANTED_)?UMBER", "terracotta", "brown_terracotta", "red_sandstone",
			"smooth_red_sandstone"),
	TUNGSTEN(Activity.MINING, "Tungsten", () -> Items.CLAY_BALL, 0xAAB4C4, "(ENCHANTED_)?TUNGSTEN", "clay", "cobblestone", "cobblestone_slab", "cobblestone_stairs",
			"infested_cobblestone"),

	WHEAT(Activity.FARMING, "Wheat", () -> Items.WHEAT, 0xE8CF5A, "WHEAT|SEEDS|(ENCHANTED_)?HAY_(BLOCK|BALE)|ENCHANTED_(WHEAT|SEEDS|BREAD)|TIGHTLY_TIED_HAY_BALE",
			"wheat"),
	CARROT(Activity.FARMING, "Carrot", () -> Items.CARROT, 0xFF9A3D, "CARROT_ITEM|ENCHANTED_CARROT|ENCHANTED_GOLDEN_CARROT", "carrots"),
	POTATO(Activity.FARMING, "Potato", () -> Items.POTATO, 0xE0B85A, "POTATO_ITEM|POISONOUS_POTATO|ENCHANTED_(BAKED_|POISONOUS_)?POTATO", "potatoes"),
	PUMPKIN(Activity.FARMING, "Pumpkin", () -> Items.PUMPKIN, 0xF08A24, "PUMPKIN|ENCHANTED_PUMPKIN|POLISHED_PUMPKIN", "pumpkin", "carved_pumpkin"),
	MELON(Activity.FARMING, "Melon", () -> Items.MELON_SLICE, 0x7FD04F, "MELON(_BLOCK)?|ENCHANTED_MELON(_BLOCK)?", "melon"),
	SUGAR_CANE(Activity.FARMING, "Sugar Cane", () -> Items.SUGAR_CANE, 0x9BE07A, "SUGAR_CANE|ENCHANTED_SUGAR(_CANE)?", "sugar_cane"),
	CACTUS(Activity.FARMING, "Cactus", () -> Items.CACTUS, 0x5FB04F, "CACTUS|ENCHANTED_CACTUS(_GREEN)?", "cactus"),
	COCOA(Activity.FARMING, "Cocoa Beans", () -> Items.COCOA_BEANS, 0xB0703A, "INK_SACK:3|ENCHANTED_COCOA", "cocoa"),
	MUSHROOM(Activity.FARMING, "Mushroom", () -> Items.RED_MUSHROOM, 0xE06A5A,
			"(ENCHANTED_)?(RED|BROWN)_MUSHROOM|(ENCHANTED_)?HUGE_MUSHROOM_[12]|MUSHROOM_COLLECTION", "red_mushroom", "brown_mushroom", "red_mushroom_block",
			"brown_mushroom_block", "mushroom_stem"),
	NETHER_WART(Activity.FARMING, "Nether Wart", () -> Items.NETHER_WART, 0xC0394A, "(ENCHANTED_|MUTANT_)?NETHER_STALK", "nether_wart"),
	SUNFLOWER(Activity.FARMING, "Sunflower & Moonflower", () -> Items.SUNFLOWER, 0xFFD93D, "DOUBLE_PLANT|(ENCHANTED_|COMPACTED_)?(SUNFLOWER|MOONFLOWER)", "sunflower"),
	WILD_ROSE(Activity.FARMING, "Wild Rose", () -> Items.ROSE_BUSH, 0xFF5F7A, "(ENCHANTED_|COMPACTED_)?WILD_ROSE", "rose_bush"),

	OAK(Activity.FORAGING, "Oak", () -> Items.OAK_LOG, 0xC09A5E, "LOG|ENCHANTED_OAK_LOG", "oak_log", "oak_wood"),
	SPRUCE(Activity.FORAGING, "Spruce", () -> Items.SPRUCE_LOG, 0x9A7044, "LOG:1|ENCHANTED_SPRUCE_LOG", "spruce_log", "spruce_wood"),
	BIRCH(Activity.FORAGING, "Birch", () -> Items.BIRCH_LOG, 0xE8DFC4, "LOG:2|ENCHANTED_BIRCH_LOG", "birch_log", "birch_wood"),
	JUNGLE(Activity.FORAGING, "Jungle", () -> Items.JUNGLE_LOG, 0xC98F5F, "LOG:3|ENCHANTED_JUNGLE_LOG", "jungle_log", "jungle_wood"),
	ACACIA(Activity.FORAGING, "Acacia", () -> Items.ACACIA_LOG, 0xE07F45, "LOG_2|ENCHANTED_ACACIA_LOG", "acacia_log", "acacia_wood"),
	DARK_OAK(Activity.FORAGING, "Dark Oak", () -> Items.DARK_OAK_LOG, 0x7A5A38, "LOG_2:1|ENCHANTED_DARK_OAK_LOG", "dark_oak_log", "dark_oak_wood"),
	FIG(Activity.FORAGING, "Fig", () -> Items.STRIPPED_SPRUCE_LOG, 0xD0A060, "(ENCHANTED_)?FIG_LOG", "stripped_spruce_log", "stripped_spruce_wood"),
	MANGROVE(Activity.FORAGING, "Mangrove", () -> Items.MANGROVE_LOG, 0xC0504A, "(ENCHANTED_)?MANGROVE_LOG", "mangrove_log", "mangrove_wood"),

	BERBERIS(Activity.RIFT, "Wilted Berberis", () -> Items.DEAD_BUSH, 0xC79A6A, "WILTED_BERBERIS(_BUNCH)?|(ENCHANTED_)?LUSH_BERBERIS", "dead_bush"),
	CADUCOUS(Activity.RIFT, "Caducous Stem", () -> Items.LEAF_LITTER, 0x9BC46A, "CADUCOUS_(STEM(_BUNCH)?|LEGUME)", "rose_bush"),
	AGARICUS(Activity.RIFT, "Agaricus Cap", () -> Items.RED_MUSHROOM, 0xE06A5A, "AGARICUS_CAP(_BUNCH)?", "red_mushroom", "brown_mushroom"),
	HALF_EATEN_CARROT(Activity.RIFT, "Half-Eaten Carrot", () -> Items.CARROT, 0xFF9A3D, "HALF_EATEN_CARROT|EXPORTABLE_CARROTS", "carrots"),
	HEMOVIBE(Activity.RIFT, "Hemovibe", () -> Items.REDSTONE, 0xE0304A, "HEMOVIBE"),
	LIVING_METAL(Activity.RIFT, "Living Metal", () -> Items.LAPIS_LAZULI, 0x5B9BFF, "LIVING_METAL|METAL_HEART", "lapis_ore", "deepslate_lapis_ore"),
	TIMITE(Activity.RIFT, "Timite", () -> Items.CLOCK, 0x7AD0FF, "YOUNGITE|TIMITE|OBSOLITE");

	private static final Set<ProfitArea> DWARVEN = Set.of(ProfitArea.DWARVEN_MINES, ProfitArea.MINESHAFT, ProfitArea.CRYSTAL_HOLLOWS);
	private static final Set<ProfitArea> GLACIAL = Set.of(ProfitArea.DWARVEN_MINES, ProfitArea.MINESHAFT);
	private static final Map<String, Gather> BY_NAME = new HashMap<>();
	private static final Map<String, Gather> BLOCKS = new HashMap<>();
	private static final Map<String, Gather> RIFT_BLOCKS = new HashMap<>();
	/** What an item belongs to, once looked up; items that belong to nothing too. */
	private static final Map<String, java.util.Optional<Gather>> KNOWN = new java.util.concurrent.ConcurrentHashMap<>();

	static {
		for (Gather gather : values()) {
			BY_NAME.put(gather.name(), gather);
			for (String block : gather.blocks) {
				(gather.activity == Activity.RIFT ? RIFT_BLOCKS : BLOCKS).put(block, gather);
			}
		}
	}

	private final Activity activity;
	private final String label;
	private final Supplier<Item> icon;
	private final int color;
	private final Pattern items;
	private final String[] blocks;

	Gather(Activity activity, String label, Supplier<Item> icon, int color, String items, String... blocks) {
		this.activity = activity;
		this.label = label;
		this.icon = icon;
		this.color = color;
		this.items = Pattern.compile(items);
		this.blocks = blocks;
	}

	public Activity activity() {
		return activity;
	}

	/** Its name in SkyBlock, which has no other languages. */
	public String label() {
		return label;
	}

	public Item icon() {
		return icon.get();
	}

	public int color() {
		return color;
	}

	/**
	 * What you gather from a block, or null if it is none that counts (Hard Stone on the way through the Hollows).
	 *
	 * @param block the block's name without "minecraft:", e.g. {@code diamond_ore}
	 * @param place where you are, or null if not known
	 */
	public static Gather ofBlock(String block, ProfitArea place) {
		if (block == null || block.isEmpty()) {
			return null;
		}
		if (place == ProfitArea.RIFT) {
			return RIFT_BLOCKS.get(block);
		}
		if (block.endsWith("_stained_glass") || block.endsWith("_stained_glass_pane")) {
			return DWARVEN.contains(place) || place == ProfitArea.CRIMSON_ISLE ? GEMSTONE : null;
		}
		Gather found = BLOCKS.get(block);
		if (found == null) {
			return null;
		}
		return switch (found) {
			case MITHRIL -> DWARVEN.contains(place) ? found : null;
			case GLACITE, UMBER, TUNGSTEN -> GLACIAL.contains(place) ? found : null;
			case SULPHUR, MYCELIUM, RED_SAND -> place == ProfitArea.CRIMSON_ISLE || place == ProfitArea.PRIVATE_ISLAND ? found : null;
			case END_STONE -> place == ProfitArea.THE_END ? found : null;
			default -> found;
		};
	}

	/** What an item comes from, by its SkyBlock ID; null for one that is not gathered. */
	public static Gather ofItem(String id) {
		if (id == null || id.isEmpty()) {
			return null;
		}
		return KNOWN.computeIfAbsent(id, key -> {
			for (Gather gather : values()) {
				if (gather.items.matcher(key).matches()) {
					return java.util.Optional.of(gather);
				}
			}
			return java.util.Optional.empty();
		}).orElse(null);
	}

	/** Reads a stored name; an unknown one gives null. */
	public static Gather parse(String name) {
		return name == null ? null : BY_NAME.get(name.trim().toUpperCase(Locale.ROOT));
	}
}
