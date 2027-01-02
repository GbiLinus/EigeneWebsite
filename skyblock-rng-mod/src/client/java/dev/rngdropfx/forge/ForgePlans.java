package dev.rngdropfx.forge;

import java.util.HashMap;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.ItemData;
import dev.rngdropfx.items.ItemPrices;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The player's own Forge plan: which item, how many and from which older version, all kept in the settings. What is in the
 * inventory counts by itself; what lies in the sacks or a chest the player types in.
 */
public final class ForgePlans {
	/** How often the inventory and the prices are looked at again. */
	private static final long REFRESH_MS = 500L;
	private static ForgePlan.Result result;
	private static Map<String, Long> carried = Map.of();
	private static long madeAt;

	private ForgePlans() {
	}

	/** The recipe of the plan, or null without one. */
	public static ForgeRecipes.Recipe recipe() {
		return ForgePlan.recipe(RngConfig.get().forgePlan);
	}

	/** The plan added up with what the player has now; null without one. */
	public static ForgePlan.Result result() {
		long now = System.currentTimeMillis();
		if (madeAt == 0L || now - madeAt > REFRESH_MS) {
			madeAt = now;
			RngConfig config = RngConfig.get();
			ForgeRecipes.Recipe recipe = recipe();
			carried = carried(Minecraft.getInstance());
			Map<String, Long> stock = new HashMap<>(carried);
			config.forgePlanHave.forEach((id, count) -> stock.merge(id, (long) count, Long::sum));
			result = recipe == null ? null
					: ForgePlan.of(recipe, config.forgePlanCountValue(), config.forgePlanStart, stock, ForgeProfit.Settings.current());
		}
		return result;
	}

	/** Adds up anew with the next look. */
	public static void changed() {
		madeAt = 0L;
	}

	/** How many of each item are in the inventory. */
	private static Map<String, Long> carried(Minecraft minecraft) {
		Map<String, Long> counts = new HashMap<>();
		if (minecraft.player == null) {
			return counts;
		}
		Inventory inventory = minecraft.player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			CustomData custom = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
			String id = custom == null ? "" : ItemData.read(custom).getStringOr("id", "");
			if (!id.isEmpty()) {
				counts.merge(id, (long) stack.getCount(), Long::sum);
			}
		}
		return counts;
	}

	/** Starts a plan for an item. What the player typed in for the last one stays. */
	public static void open(ForgeRecipes.Recipe recipe) {
		RngConfig config = RngConfig.get();
		config.forgePlan = recipe == null ? "" : recipe.id();
		config.forgePlanStart = "";
		config.forgePlanCount = 1;
		changed();
	}

	public static void start(String id) {
		RngConfig.get().forgePlanStart = id;
		changed();
	}

	public static void count(int count) {
		RngConfig.get().forgePlanCount = Math.max(1, Math.min(ForgePlan.MAX_COUNT, count));
		changed();
	}

	/** So many the player has outside the inventory. */
	public static int stored(String id) {
		return RngConfig.get().forgePlanHave.getOrDefault(id, 0);
	}

	public static void store(String id, long count) {
		if (count <= 0L) {
			RngConfig.get().forgePlanHave.remove(id);
		} else {
			RngConfig.get().forgePlanHave.put(id, (int) Math.min(999_999_999L, count));
		}
		changed();
	}

	/** Marks an item as complete, or takes back what was typed in for it. */
	public static void toggle(ForgePlan.Piece piece) {
		store(piece.id(), piece.done() ? 0L : piece.needed() - carried.getOrDefault(piece.id(), 0L));
	}

	/** What one piece costs now: 0 if it is unknown or never sold, below 0 while the price is on its way. */
	public static double price(String id, String name, ForgeProfit.Market market) {
		if (id.equals(ForgeRecipes.COINS)) {
			return 1.0;
		}
		if (ItemPrices.neverSold(name)) {
			return 0.0;
		}
		ForgeProfit.Price price = market.price(id, false);
		return price.loading() ? -1.0 : RngConfig.get().forgeBuyOrders ? price.buyOrder() : price.buy();
	}
}
