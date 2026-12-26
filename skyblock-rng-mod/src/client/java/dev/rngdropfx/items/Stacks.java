package dev.rngdropfx.items;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Makes item stacks to show. The game learns the details of its items only with the first world: before that, on the
 * title screen, making a stack ends with an error. There the mod's menu can be opened as well, and shows no item then.
 */
public final class Stacks {
	private Stacks() {
	}

	/** Whether the game knows this item's details by now. */
	public static boolean known(Item item) {
		return item.builtInRegistryHolder().areComponentsBound();
	}

	/** One of the item, or an empty stack if the game does not know its details yet. */
	public static ItemStack of(Item item) {
		return known(item) ? new ItemStack(item) : ItemStack.EMPTY;
	}
}
