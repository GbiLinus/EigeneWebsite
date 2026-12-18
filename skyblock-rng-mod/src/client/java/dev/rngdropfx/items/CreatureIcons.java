package dev.rngdropfx.items;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Pictures for rare spawns, which are creatures and not items, so neither Hypixel's item list nor the
 * picture service knows them: the Golden and Diamond Goblin and the Minos Inquisitor get their own head
 * (the textures NotEnoughUpdates' repository lists for these mobs), the Vanquisher a wither skeleton skull
 * and the Special Zealot an ender chest.
 */
final class CreatureIcons {
	private static final Map<String, SkyblockItem> BY_KEY = Map.of(
			"goldengoblin", head("GOLDEN_GOBLIN_CREATURE", "Golden Goblin", "29d9fbe74cbd9ebeda4d571a4176c66e298ec409dc10510f6ddf1496f48840b1"),
			"diamondgoblin", head("DIAMOND_GOBLIN_CREATURE", "Diamond Goblin", "81d2116827a41a713660bb52c9ba3bc6dd038175afb74a473b85f0cf60ff70e2"),
			"minosinquisitor", head("MINOS_INQUISITOR_MONSTER", "Minos Inquisitor", "3e1a601b1ad6409049a5fdf48047cfa52a1a7797a8ac5ee93fb0a2b1bb3bcd32"),
			"vanquisher", block("VANQUISHER_MONSTER", "Vanquisher", "SKULL_ITEM", 1),
			"specialzealot", block("ZEALOT_SPECIAL_MONSTER", "Special Zealot", "ENDER_CHEST", 0));

	private CreatureIcons() {
	}

	/** The picture of a creature with this name ("Exalted Minos Inquisitor" counts as a Minos Inquisitor), or null. */
	static SkyblockItem find(String name) {
		String key = ItemNames.key(name);
		SkyblockItem item = BY_KEY.get(key);
		if (item == null && key.endsWith("minosinquisitor")) {
			item = BY_KEY.get("minosinquisitor");
		}
		return item;
	}

	private static SkyblockItem head(String id, String name, String hash) {
		String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
		String skin = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
		return new SkyblockItem(id, name, "SKULL_ITEM", 3, "", skin, "", false, -1, "", "");
	}

	private static SkyblockItem block(String id, String name, String material, int durability) {
		return new SkyblockItem(id, name, material, durability, "", "", "", false, -1, "", "");
	}
}
