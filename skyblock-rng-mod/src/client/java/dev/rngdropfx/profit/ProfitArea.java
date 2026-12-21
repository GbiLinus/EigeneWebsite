package dev.rngdropfx.profit;

import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Where a profit tracker counts: an island or area of SkyBlock, told by the tab list's "Area:" line (or
 * "Dungeon:"), or a slayer quest while it runs. Each has its own tracker, which starts by itself when you
 * are there and is saved without asking.
 */
public enum ProfitArea {
	/** Crystal Nucleus runs: the loot bundles count, with the number of runs. */
	CRYSTAL_HOLLOWS(() -> Items.AMETHYST_CLUSTER, 0xC77DFF, true, null, "crystal hollows"),
	DWARVEN_MINES(() -> Items.IRON_PICKAXE, 0x55FFFF, false, null, "dwarven mines"),
	MINESHAFT(() -> Items.PACKED_ICE, 0x9BD8FF, false, null, "mineshaft"),
	DEEP_CAVERNS(() -> Items.DIAMOND_ORE, 0x6FE3F2, false, null, "deep caverns"),
	GOLD_MINE(() -> Items.GOLD_ORE, 0xFFD45A, false, null, "gold mine"),
	DUNGEONS(() -> Items.WITHER_SKELETON_SKULL, 0xE0475F, false, null, "catacombs"),
	KUUDRA(() -> Items.MAGMA_CREAM, 0xFF8C00, false, null, "kuudra"),
	CRIMSON_ISLE(() -> Items.NETHERRACK, 0xFF5555, false, null, "crimson isle"),
	THE_END(() -> Items.END_STONE, 0xB04DFF, false, null, "the end"),
	GARDEN(() -> Items.WHEAT, 0x79D65A, false, null, "the garden"),
	FARMING_ISLANDS(() -> Items.HAY_BLOCK, 0xC9D16A, false, null, "the farming islands", "the barn", "mushroom desert"),
	RIFT(() -> Items.AMETHYST_SHARD, 0xE070FF, false, null, "the rift"),
	HUB(() -> Items.GOLDEN_SHOVEL, 0xFFC23D, false, null, "hub"),
	SPIDERS_DEN(() -> Items.COBWEB, 0xB22222, false, null, "spider's den"),
	PARK(() -> Items.OAK_SAPLING, 0x4CAF50, false, null, "the park"),
	GALATEA(() -> Items.SPRUCE_LOG, 0x3FD9A0, false, null, "galatea"),
	BAYOU(() -> Items.FISHING_ROD, 0x3FA9F5, false, null, "backwater bayou"),
	JERRY(() -> Items.SNOWBALL, 0xD8EEFF, false, null, "jerry's workshop"),
	SLAYER_REVENANT(() -> Items.ROTTEN_FLESH, 0x5FBF4A, false, "SLAYER_REVENANT"),
	SLAYER_TARANTULA(() -> Items.SPIDER_EYE, 0xB22222, false, "SLAYER_TARANTULA"),
	SLAYER_SVEN(() -> Items.BONE, 0xD8D8D8, false, "SLAYER_SVEN"),
	SLAYER_VOIDGLOOM(() -> Items.ENDER_PEARL, 0xC64DFF, false, "SLAYER_VOIDGLOOM"),
	SLAYER_INFERNO(() -> Items.BLAZE_POWDER, 0xFF6A00, false, "SLAYER_INFERNO"),
	SLAYER_RIFTSTALKER(() -> Items.REDSTONE, 0xC0002A, false, "SLAYER_RIFTSTALKER");

	private final Supplier<Item> icon;
	private final int color;
	private final boolean runs;
	private final String slayer;
	private final String[] names;

	ProfitArea(Supplier<Item> icon, int color, boolean runs, String slayer, String... names) {
		this.icon = icon;
		this.color = color;
		this.runs = runs;
		this.slayer = slayer;
		this.names = names;
	}

	public Item icon() {
		return icon.get();
	}

	public int color() {
		return color;
	}

	/** Whether the tracker counts runs (Crystal Nucleus runs): then it shows runs, time and profit per run. */
	public boolean countsRuns() {
		return runs;
	}

	/** Whether this tracker belongs to a slayer quest instead of an area. */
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
	 * line, any case); null for none or one without a tracker (the private island, the dungeon hub).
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

	/** Reads a stored id; unknown ids give null. */
	public static ProfitArea parse(String id) {
		if (id == null) {
			return null;
		}
		try {
			return valueOf(id.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
