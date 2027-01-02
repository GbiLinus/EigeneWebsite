package dev.rngdropfx.loot;

import java.util.List;
import java.util.UUID;

import dev.rngdropfx.items.Stacks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** What a dragon could leave, to try the white boxes out. */
final class Samples {
	private Samples() {
	}

	static List<ItemStack> dragon() {
		return List.of(item(Items.DRAGON_BREATH, "Superior Dragon Fragment", "SUPERIOR_FRAGMENT", 0xAA00AA),
				item(Items.LEATHER_CHESTPLATE, "Superior Dragon Chestplate", "SUPERIOR_DRAGON_CHESTPLATE", 0xFFAA00),
				item(Items.DIAMOND_SWORD, "Aspect of the Dragons", "ASPECT_OF_THE_DRAGON", 0xFFAA00),
				item(Items.DRAGON_BREATH, "Superior Dragon Fragment", "SUPERIOR_FRAGMENT", 0xAA00AA));
	}

	private static ItemStack item(Item item, String name, String id, int color) {
		ItemStack stack = Stacks.of(item);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", id);
		tag.putString("uuid", UUID.randomUUID().toString());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withColor(color));
		return stack;
	}
}
