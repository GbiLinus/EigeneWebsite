package dev.rngdropfx.items;

/**
 * One entry of Hypixel's public SkyBlock item list.
 *
 * @param id          SkyBlock item ID, e.g. {@code DIVAN_ALLOY}
 * @param name        display name without colour codes
 * @param material    Minecraft 1.8 material name, e.g. {@code SKULL_ITEM}
 * @param durability  1.8 damage value (colour of dyes, wool, skull type)
 * @param itemModel   item model ID used by Hypixel's resource pack, or empty
 * @param skin        base64 skin texture of player-head items, or empty
 * @param signature   signature of the skin texture, or empty
 * @param glowing     whether the item has the enchantment glint
 * @param color       leather armour colour as RGB, or -1
 * @param category    Hypixel's item category, e.g. {@code SWORD}, {@code DRILL}, or empty
 * @param tier        the item's rarity, e.g. {@code LEGENDARY}, or empty
 * @param upgrades    its gemstone slots, stars and other upgrades from the item list
 */
public record SkyblockItem(String id, String name, String material, int durability, String itemModel, String skin,
		String signature, boolean glowing, int color, String category, String tier, ItemUpgrades upgrades) {

	public SkyblockItem {
		id = id == null ? "" : id;
		name = name == null ? "" : name;
		material = material == null ? "" : material;
		itemModel = itemModel == null ? "" : itemModel;
		skin = skin == null ? "" : skin;
		signature = signature == null ? "" : signature;
		category = category == null ? "" : category;
		tier = tier == null ? "" : tier;
		upgrades = upgrades == null ? ItemUpgrades.NONE : upgrades;
	}

	/** An item without upgrade data. */
	public SkyblockItem(String id, String name, String material, int durability, String itemModel, String skin, String signature, boolean glowing,
			int color, String category, String tier) {
		this(id, name, material, durability, itemModel, skin, signature, glowing, color, category, tier, ItemUpgrades.NONE);
	}
}
