package dev.rngdropfx.profit;

import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Where the profit trackers count: an island or area of SkyBlock, told by the tab list's "Area:" line (or
 * "Dungeon:"), or a slayer quest while it runs.
 */
public enum ProfitArea {
	CRYSTAL_HOLLOWS(() -> Items.AMETHYST_BLOCK, 0xC77DFF, null, "crystal hollows"),
	DWARVEN_MINES(() -> Items.IRON_PICKAXE, 0x55FFFF, null, "dwarven mines"),
	MINESHAFT(() -> Items.PACKED_ICE, 0x9BD8FF, null, "mineshaft"),
	DEEP_CAVERNS(() -> Items.DIAMOND_ORE, 0x6FE3F2, null, "deep caverns"),
	GOLD_MINE(() -> Items.GOLD_ORE, 0xFFD45A, null, "gold mine"),
	DUNGEONS(() -> Items.WITHER_SKELETON_SKULL, 0xE0475F, null, "catacombs"),
	KUUDRA(() -> Items.MAGMA_CREAM, 0xFF8C00, null, "kuudra"),
	CRIMSON_ISLE(() -> Items.NETHERRACK, 0xFF5555, null, "crimson isle"),
	THE_END(() -> Items.END_STONE, 0xB04DFF, null, "the end"),
	GARDEN(() -> Items.WHEAT, 0x79D65A, null, "the garden", "garden"),
	FARMING_ISLANDS(() -> Items.HAY_BLOCK, 0xC9D16A, null, "the farming islands", "the barn", "mushroom desert"),
	RIFT(() -> Items.AMETHYST_SHARD, 0xE070FF, null, "the rift"),
	HUB(() -> Items.GOLDEN_SHOVEL, 0xFFC23D, null, "hub"),
	SPIDERS_DEN(() -> Items.COBWEB, 0xB22222, null, "spider's den"),
	PARK(() -> Items.OAK_SAPLING, 0x4CAF50, null, "the park"),
	GALATEA(() -> Items.SPRUCE_LOG, 0x3FD9A0, null, "galatea"),
	BAYOU(() -> Items.FISHING_ROD, 0x3FA9F5, null, "backwater bayou"),
	JERRY(() -> Items.SNOWBALL, 0xD8EEFF, null, "jerry's workshop"),
	/** Only what you gather, fish and fight there counts: chests and minions do not. */
	PRIVATE_ISLAND(() -> Items.GRASS_BLOCK, 0x8FD07A, null, "private island"),
	SLAYER_REVENANT(() -> Items.ROTTEN_FLESH, 0x5FBF4A, "SLAYER_REVENANT"),
	SLAYER_TARANTULA(() -> Items.SPIDER_EYE, 0xB22222, "SLAYER_TARANTULA"),
	SLAYER_SVEN(() -> Items.BONE, 0xD8D8D8, "SLAYER_SVEN"),
	SLAYER_VOIDGLOOM(() -> Items.ENDER_PEARL, 0xC64DFF, "SLAYER_VOIDGLOOM"),
	SLAYER_INFERNO(() -> Items.BLAZE_POWDER, 0xFF6A00, "SLAYER_INFERNO"),
	SLAYER_RIFTSTALKER(() -> Items.REDSTONE, 0xC0002A, "SLAYER_RIFTSTALKER");

	private final Supplier<Item> icon;
	private final int color;
	private final String slayer;
	private final String[] names;

	ProfitArea(Supplier<Item> icon, int color, String slayer, String... names) {
		this.icon = icon;
		this.color = color;
		this.slayer = slayer;
		this.names = names;
	}

	public Item icon() {
		return icon.get();
	}

	public int color() {
		return color;
	}

	/** Whether this is a slayer quest and no place. */
	public boolean isSlayer() {
		return slayer != null;
	}

	public String id() {
		return name();
	}

	public String translationKey() {
		return "rngdropfx.profit.area." + name().toLowerCase(Locale.ROOT);
	}

	/**
	 * The area for what the tab list says, e.g. "area: crystal hollows" or "dungeon: catacombs" (one entry a
	 * line, any case); null for none or one where nothing counts (the dungeon hub).
	 */
	public static ProfitArea of(String areaText) {
		if (areaText == null || areaText.isBlank()) {
			return null;
		}
		for (String line : areaText.toLowerCase(Locale.ROOT).split("\n")) {
			String value = line.trim();
			int colon = value.indexOf(':');
			if (colon >= 0 && (value.startsWith("area") || value.startsWith("dungeon"))) {
				value = value.substring(colon + 1).trim();
			}
			if (value.isEmpty()) {
				continue;
			}
			for (ProfitArea area : values()) {
				for (String name : area.names) {
					if (value.equals(name) || value.startsWith(name + " ") || value.startsWith(name + "'")) {
						return area;
					}
				}
			}
		}
		return null;
	}

	/** The tracker of a slayer quest, by the quest's drop category ("SLAYER_REVENANT"); null for none. */
	public static ProfitArea ofSlayer(String category) {
		if (category == null) {
			return null;
		}
		for (ProfitArea area : values()) {
			if (category.equals(area.slayer)) {
				return area;
			}
		}
		return null;
	}

	private static final java.util.Map<String, ProfitArea> BY_NAME = new java.util.HashMap<>();

	static {
		for (ProfitArea area : values()) {
			BY_NAME.put(area.name(), area);
		}
	}

	/** Reads a stored id; unknown ids give null. The tracker asks in every frame, so no exception is made for those. */
	public static ProfitArea parse(String id) {
		return id == null ? null : BY_NAME.get(id.trim().toUpperCase(Locale.ROOT));
	}
}
