package dev.rngdropfx.items;

import dev.rngdropfx.mixin.CustomDataAccessor;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;

/**
 * Reads what Hypixel writes on an item. The game copies all of it for everyone who asks, a backpack with everything in it;
 * for a look at the ID that is too much work, as Hypixel sends the items of the inventory anew all the time.
 */
public final class ItemData {
	private ItemData() {
	}

	/** The item's data to read from. It belongs to the item: never change it, and do not keep it. */
	public static CompoundTag read(CustomData custom) {
		return (Object) custom instanceof CustomDataAccessor data ? data.rngdropfx$tag() : custom.copyTag();
	}
}
