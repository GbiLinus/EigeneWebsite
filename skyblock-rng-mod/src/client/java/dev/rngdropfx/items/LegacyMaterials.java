package dev.rngdropfx.items;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Hypixel's item list still uses Minecraft 1.8 material names. This maps them to today's items,
 * so an item can at least be shown with its base material when no better picture exists.
 */
final class LegacyMaterials {
	private static final String[] COLORS = {
			"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
			"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
	};
	/** INK_SACK damage values 0-15. */
	private static final String[] DYES = {
			"ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye",
			"gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"
	};
	/** SKULL_ITEM damage values 0-5. */
	private static final String[] SKULLS = {
			"skeleton_skull", "wither_skeleton_skull", "zombie_head", "player_head", "creeper_head", "dragon_head"
	};

	private static final Map<String, String> RENAMED = new HashMap<>();

	static {
		String[][] pairs = {
				{"RAW_FISH", "cod"}, {"COOKED_FISH", "cooked_cod"}, {"EMPTY_MAP", "map"}, {"MAP", "filled_map"},
				{"CARROT_STICK", "carrot_on_a_stick"}, {"WATCH", "clock"}, {"SULPHUR", "gunpowder"},
				{"EXP_BOTTLE", "experience_bottle"}, {"RED_ROSE", "poppy"}, {"YELLOW_FLOWER", "dandelion"},
				{"MONSTER_EGG", "pig_spawn_egg"}, {"LOG", "oak_log"}, {"LOG_2", "acacia_log"}, {"WOOD", "oak_planks"},
				{"STEP", "smooth_stone_slab"}, {"WOOD_STEP", "oak_slab"}, {"LEAVES", "oak_leaves"}, {"LEAVES_2", "acacia_leaves"},
				{"SAPLING", "oak_sapling"}, {"DOUBLE_PLANT", "sunflower"}, {"CARROT_ITEM", "carrot"}, {"POTATO_ITEM", "potato"},
				{"NETHER_STALK", "nether_wart"}, {"GRILLED_PORK", "cooked_porkchop"}, {"PORK", "porkchop"},
				{"RAW_CHICKEN", "chicken"}, {"RAW_BEEF", "beef"}, {"ENDER_STONE", "end_stone"}, {"SMOOTH_BRICK", "stone_bricks"},
				{"WATER_LILY", "lily_pad"}, {"IRON_PLATE", "heavy_weighted_pressure_plate"},
				{"GOLD_PLATE", "light_weighted_pressure_plate"}, {"STONE_PLATE", "stone_pressure_plate"},
				{"WOOD_PLATE", "oak_pressure_plate"}, {"GOLD_BARDING", "golden_horse_armor"}, {"IRON_BARDING", "iron_horse_armor"},
				{"DIAMOND_BARDING", "diamond_horse_armor"}, {"LEASH", "lead"}, {"SPECKLED_MELON", "glistering_melon_slice"},
				{"MELON", "melon_slice"}, {"MELON_BLOCK", "melon"}, {"HUGE_MUSHROOM_1", "brown_mushroom_block"},
				{"HUGE_MUSHROOM_2", "red_mushroom_block"}, {"MYCEL", "mycelium"}, {"SNOW_BALL", "snowball"},
				{"EYE_OF_ENDER", "ender_eye"}, {"FIREWORK", "firework_rocket"}, {"FIREWORK_CHARGE", "firework_star"},
				{"NETHER_BRICK_ITEM", "nether_brick"}, {"NETHER_BRICK", "nether_bricks"}, {"CLAY_BRICK", "brick"}, {"BRICK", "bricks"},
				{"DIODE", "repeater"}, {"REDSTONE_COMPARATOR", "comparator"}, {"REDSTONE_LAMP_OFF", "redstone_lamp"},
				{"REDSTONE_TORCH_ON", "redstone_torch"}, {"MOB_SPAWNER", "spawner"}, {"WEB", "cobweb"},
				{"LONG_GRASS", "short_grass"}, {"GRASS", "grass_block"}, {"WORKBENCH", "crafting_table"},
				{"ENCHANTMENT_TABLE", "enchanting_table"}, {"BREWING_STAND_ITEM", "brewing_stand"}, {"CAULDRON_ITEM", "cauldron"},
				{"FLOWER_POT_ITEM", "flower_pot"}, {"BOOK_AND_QUILL", "writable_book"}, {"STORAGE_MINECART", "chest_minecart"},
				{"POWERED_MINECART", "furnace_minecart"}, {"EXPLOSIVE_MINECART", "tnt_minecart"}, {"BOAT", "oak_boat"},
				{"SIGN", "oak_sign"}, {"WOOD_DOOR", "oak_door"}, {"TRAP_DOOR", "oak_trapdoor"}, {"FENCE", "oak_fence"},
				{"FENCE_GATE", "oak_fence_gate"}, {"NETHER_FENCE", "nether_brick_fence"}, {"IRON_FENCE", "iron_bars"},
				{"THIN_GLASS", "glass_pane"}, {"COBBLE_WALL", "cobblestone_wall"}, {"WOOD_STAIRS", "oak_stairs"},
				{"SPRUCE_WOOD_STAIRS", "spruce_stairs"}, {"BIRCH_WOOD_STAIRS", "birch_stairs"}, {"JUNGLE_WOOD_STAIRS", "jungle_stairs"},
				{"SMOOTH_STAIRS", "stone_brick_stairs"}, {"WOOD_BUTTON", "oak_button"}, {"RAILS", "rail"}, {"PISTON_BASE", "piston"},
				{"PISTON_STICKY_BASE", "sticky_piston"}, {"HARD_CLAY", "terracotta"}, {"QUARTZ_ORE", "nether_quartz_ore"},
				{"COMMAND", "command_block"}, {"ENDER_PORTAL_FRAME", "end_portal_frame"}, {"BED", "red_bed"},
				{"BANNER", "white_banner"}, {"GOLD_RECORD", "music_disc_13"}, {"GREEN_RECORD", "music_disc_cat"},
				{"RECORD_3", "music_disc_blocks"}, {"RECORD_4", "music_disc_chirp"}, {"RECORD_5", "music_disc_far"},
				{"RECORD_6", "music_disc_mall"}, {"RECORD_7", "music_disc_mellohi"}, {"RECORD_8", "music_disc_stal"},
				{"RECORD_9", "music_disc_strad"}, {"RECORD_10", "music_disc_ward"}, {"RECORD_11", "music_disc_11"},
				{"RECORD_12", "music_disc_wait"}, {"IRON_DOOR", "iron_door"}, {"SKULL", "skeleton_skull"},
				{"COOKED_MUTTON", "cooked_mutton"}, {"MUTTON", "mutton"}, {"WATER_BUCKET", "water_bucket"}
		};
		for (String[] pair : pairs) {
			RENAMED.put(pair[0], pair[1]);
		}
	}

	private LegacyMaterials() {
	}

	/** The modern item for a 1.8 material name and damage value, or {@code null} if there is none. */
	static Item item(String material, int durability) {
		if (material == null || material.isEmpty()) {
			return null;
		}
		String name = material.toUpperCase(Locale.ROOT);
		String modern = switch (name) {
			case "INK_SACK" -> DYES[Math.floorMod(durability, 16)];
			case "SKULL_ITEM" -> SKULLS[durability >= 0 && durability < SKULLS.length ? durability : 3];
			case "WOOL" -> COLORS[Math.floorMod(durability, 16)] + "_wool";
			case "CARPET" -> COLORS[Math.floorMod(durability, 16)] + "_carpet";
			case "STAINED_CLAY" -> COLORS[Math.floorMod(durability, 16)] + "_terracotta";
			case "STAINED_GLASS" -> COLORS[Math.floorMod(durability, 16)] + "_stained_glass";
			case "STAINED_GLASS_PANE" -> COLORS[Math.floorMod(durability, 16)] + "_stained_glass_pane";
			default -> RENAMED.get(name);
		};
		if (modern == null) {
			modern = name.toLowerCase(Locale.ROOT)
					.replace("_spade", "_shovel")
					.replace("_door_item", "_door");
			if (modern.startsWith("wood_")) {
				modern = "wooden_" + modern.substring(5);
			} else if (modern.startsWith("gold_") && !modern.equals("gold_ingot") && !modern.equals("gold_nugget")
					&& !modern.equals("gold_block") && !modern.equals("gold_ore")) {
				modern = "golden_" + modern.substring(5);
			}
		}
		Identifier id = Identifier.tryParse("minecraft:" + modern);
		if (id == null) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
		return item == Items.AIR ? null : item;
	}
}
