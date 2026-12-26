package dev.rngdropfx.profit;

import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What you do for your profit. Every tracker belongs to one of these; see {@link TrackerId}. */
public enum Activity {
	/** Crystal Nucleus runs: only their loot bundles count, never what is picked up on the way. */
	NUCLEUS(() -> Items.AMETHYST_CLUSTER, 0xC77DFF),
	MINING(() -> Items.DIAMOND_PICKAXE, 0x6FE3F2),
	FARMING(() -> Items.WHEAT, 0x79D65A),
	FORAGING(() -> Items.OAK_LOG, 0xC08A4E),
	FISHING(() -> Items.FISHING_ROD, 0x3FA9F5),
	COMBAT(() -> Items.IRON_SWORD, 0xFF7A6B),
	SLAYER(() -> Items.ROTTEN_FLESH, 0xB04DFF),
	DUNGEON(() -> Items.WITHER_SKELETON_SKULL, 0xE0475F),
	KUUDRA(() -> Items.MAGMA_CREAM, 0xFF8C00),
	/** Everything in the Rift that is no slayer quest; it counts Motes. */
	RIFT(() -> Items.AMETHYST_SHARD, 0xE070FF),
	/** What came in while no action was seen, by place. Before 5.6 everything was counted by place. */
	OTHER(() -> Items.CHEST, 0xFFC23D);

	private final Supplier<Item> icon;
	private final int color;

	Activity(Supplier<Item> icon, int color) {
		this.icon = icon;
		this.color = color;
	}

	public Item icon() {
		return icon.get();
	}

	public int color() {
		return color;
	}

	public String translationKey() {
		return "rngdropfx.profit.activity." + name().toLowerCase(Locale.ROOT);
	}

	/** Whether this is an action that shows in the blocks you break. */
	public boolean gathers() {
		return this == MINING || this == FARMING || this == FORAGING || this == RIFT;
	}
}
