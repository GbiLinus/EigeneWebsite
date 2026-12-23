package dev.rngdropfx.tools;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SharedStore;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.ItemUpgrades;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The items the player is maxing: for each, how far every step of its {@link MaxPlan} is, which options were
 * picked and which steps are left out. Stored as {@code config/rngdropfx-plans.json} and, like the settings,
 * shared with the other instances. A plan made from an item in the hand is brought up to date whenever the
 * player holds that item again.
 */
public final class ItemPlans {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	public static final int MAX_PLANS = 40;

	/** One item to max. */
	public static final class Plan {
		public String id;
		/** The SkyBlock ID, or {@link MaxPlan#TYPE} and an item type. */
		public String item;
		public String name;
		/** The number of the item it was read from; empty if the item was only searched. */
		public String uuid = "";
		/** Step (or step and option) → how far the item is. */
		public Map<String, Integer> have = new HashMap<>();
		/** Step → the option picked by hand or found on the item. */
		public Map<String, String> choices = new HashMap<>();
		/** Step → left out (true) or taken in although it starts left out (false). */
		public Map<String, Boolean> skipped = new HashMap<>();
	}

	private static final class Data {
		/** When the file was last saved; the newer of two copies wins at the start (see {@link SharedStore}). */
		long savedAt;
		/** The plan the menu shows and, if {@link #pinned}, the screen too. */
		String selected;
		boolean pinned;
		List<Plan> plans = new ArrayList<>();
	}

	/**
	 * Where a plan stands: its steps, how many count and are done, and what is missing.
	 *
	 * @param prices   what each open step costs, by its key
	 * @param cheapest the open steps with a known price, the cheapest first
	 */
	public record Summary(List<MaxPlan.Step> steps, int counted, int done, double coins, boolean loading, boolean unknown,
			Map<String, MaxPlan.Price> prices, List<MaxPlan.Step> cheapest) {
		public float progress() {
			return counted == 0 ? 0.0F : done / (float) counted;
		}

		/** Everything still to buy, added up over all steps, the most expensive first; coins for fees are left out. */
		public List<MaxPlan.Buy> shopping() {
			Map<String, MaxPlan.Buy> all = new java.util.LinkedHashMap<>();
			for (MaxPlan.Price price : prices.values()) {
				for (MaxPlan.Buy buy : price.buys()) {
					if (!buy.id().equals(ItemUpgrades.COINS)) {
						all.merge(buy.id(), buy, (a, b) -> new MaxPlan.Buy(a.id(), a.amount() + b.amount(), a.each()));
					}
				}
			}
			List<MaxPlan.Buy> list = new ArrayList<>(all.values());
			list.sort(java.util.Comparator.comparingDouble(MaxPlan.Buy::total).reversed());
			return list;
		}
	}

	private static Data data;
	/** An item that was only looked up: it becomes a plan with the first change. */
	private static Plan draft;
	private static int version;
	/** Where the plans are stored; tests point it elsewhere. */
	static Path file;

	private ItemPlans() {
	}

	// ----- Saving -----

	private static Path path() {
		return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve("rngdropfx-plans.json");
	}

	private static boolean sharing() {
		RngConfig config = RngConfig.get();
		return config == null || config.sharedSettings;
	}

	private static void ensureLoaded() {
		if (data != null) {
			return;
		}
		data = new Data();
		Path path = path();
		if (file == null) {
			SharedStore.restore(path, sharing(), false, java.util.Set.of());
		}
		if (!Files.exists(path)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			Data read = GSON.fromJson(reader, Data.class);
			if (read != null && read.plans != null) {
				read.plans.removeIf(plan -> plan == null || plan.id == null || plan.item == null);
				for (Plan plan : read.plans) {
					plan.name = plan.name == null ? plan.item : plan.name;
					plan.uuid = plan.uuid == null ? "" : plan.uuid;
					plan.have = plan.have == null ? new HashMap<>() : plan.have;
					plan.have.values().removeIf(java.util.Objects::isNull);
					plan.choices = plan.choices == null ? new HashMap<>() : plan.choices;
					plan.skipped = plan.skipped == null ? new HashMap<>() : plan.skipped;
				}
				data = read;
			}
		} catch (IOException | JsonParseException e) {
			RngDropFxClient.LOGGER.error("Could not read {}, the item plans start empty", path, e);
		}
	}

	private static void save() {
		version++;
		Path path = path();
		data.savedAt = System.currentTimeMillis();
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(data), StandardCharsets.UTF_8);
			Files.move(temp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			RngDropFxClient.LOGGER.error("Could not save {}", path, e);
			return;
		}
		if (file == null) {
			SharedStore.mirror(path, sharing());
		}
	}

	// ----- The plans -----

	/** Goes up with every change. */
	public static synchronized int version() {
		ensureLoaded();
		return version;
	}

	public static synchronized List<Plan> all() {
		ensureLoaded();
		return new ArrayList<>(data.plans);
	}

	/** The plan the menu shows: an item just looked up, else the one picked last; null without any. */
	public static synchronized Plan selected() {
		return draft != null ? draft : kept();
	}

	/** The saved plan picked last; null without any. */
	public static synchronized Plan kept() {
		ensureLoaded();
		for (Plan plan : data.plans) {
			if (plan.id.equals(data.selected)) {
				return plan;
			}
		}
		return data.plans.isEmpty() ? null : data.plans.get(0);
	}

	public static synchronized boolean isDraft(Plan plan) {
		return plan != null && plan == draft;
	}

	public static synchronized void select(Plan plan) {
		ensureLoaded();
		draft = null;
		data.selected = plan == null ? null : plan.id;
		save();
	}

	public static synchronized boolean pinned() {
		ensureLoaded();
		return data.pinned;
	}

	public static synchronized void setPinned(boolean pinned) {
		ensureLoaded();
		data.pinned = pinned;
		save();
	}

	/** The item behind a plan, or null while the item list is not loaded. */
	public static SkyblockItem item(Plan plan) {
		if (plan.item.startsWith(MaxPlan.TYPE)) {
			String type = plan.item.substring(MaxPlan.TYPE.length());
			return new SkyblockItem(plan.item, plan.name, "", 0, "", "", "", false, -1, type, "");
		}
		return SkyblockItemIndex.byId(plan.item);
	}

	/** Shows an item: its plan if there is one, else a fresh one that is only kept once something is changed on it. */
	public static synchronized Plan open(String itemId, String name) {
		ensureLoaded();
		for (Plan plan : data.plans) {
			if (plan.item.equals(itemId)) {
				select(plan);
				return plan;
			}
		}
		draft = fresh(itemId, name);
		version++;
		return draft;
	}

	private static Plan fresh(String itemId, String name) {
		Plan plan = new Plan();
		plan.id = UUID.randomUUID().toString();
		plan.item = itemId;
		plan.name = name;
		return plan;
	}

	/** Keeps an item that was only looked up; false if there are too many plans. */
	public static synchronized boolean keep(Plan plan) {
		if (plan != draft) {
			return true;
		}
		ensureLoaded();
		if (data.plans.size() >= MAX_PLANS) {
			return false;
		}
		draft = null;
		data.plans.add(0, plan);
		data.selected = plan.id;
		save();
		return true;
	}

	public static synchronized void remove(Plan plan) {
		ensureLoaded();
		if (plan == draft) {
			draft = null;
			version++;
			return;
		}
		int index = data.plans.indexOf(plan);
		if (index >= 0) {
			data.plans.remove(index);
			if (plan.id.equals(data.selected)) {
				data.selected = data.plans.isEmpty() ? null : data.plans.get(Math.min(index, data.plans.size() - 1)).id;
			}
			save();
		}
	}

	/** What reading the hand came to. */
	public enum Read {
		/** The hand is empty or holds nothing Hypixel gave an ID. */
		NO_ITEM,
		/** There is nothing to plan for this item, or it is not in the item list. */
		UNKNOWN,
		/** There are too many plans. */
		FULL, DONE
	}

	/** Makes or updates the plan of an item from what is on it. */
	public static synchronized Read read(ItemStack stack) {
		ensureLoaded();
		CompoundTag tag = tag(stack);
		if (tag == null) {
			return Read.NO_ITEM;
		}
		return read(tag, stack.getHoverName().getString());
	}

	static synchronized Read read(CompoundTag tag, String shownName) {
		ensureLoaded();
		SkyblockItem item = SkyblockItemIndex.byId(tag.getStringOr("id", ""));
		if (item == null || !MaxPlan.covers(item)) {
			return Read.UNKNOWN;
		}
		String uuid = HeldItem.uuid(tag);
		Plan plan = null;
		for (Plan candidate : data.plans) {
			if (candidate.item.equals(item.id()) && (candidate.uuid.equals(uuid) || plan == null && candidate.uuid.isEmpty())) {
				plan = candidate;
				if (candidate.uuid.equals(uuid)) {
					break;
				}
			}
		}
		if (plan == null) {
			if (data.plans.size() >= MAX_PLANS) {
				return Read.FULL;
			}
			plan = fresh(item.id(), item.name());
			data.plans.add(0, plan);
		}
		plan.uuid = uuid;
		apply(plan, HeldItem.read(tag, item), true);
		draft = null;
		data.selected = plan.id;
		save();
		return Read.DONE;
	}

	/** Takes over what is on the item; the player's own picks stay unless {@code fresh}. Returns whether anything changed. */
	private static boolean apply(Plan plan, HeldItem.State state, boolean fresh) {
		boolean changed = !plan.have.equals(state.have());
		plan.have = new HashMap<>(state.have());
		for (Map.Entry<String, String> choice : state.choices().entrySet()) {
			if (fresh || !plan.choices.containsKey(choice.getKey())) {
				changed |= !choice.getValue().equals(plan.choices.put(choice.getKey(), choice.getValue()));
			}
		}
		return changed;
	}

	private static CustomData lastHeld;
	private static int ticks;

	/** Four times a second: if the player holds an item a plan was read from and it changed, the plan follows. */
	public static void tick(Minecraft minecraft) {
		if (++ticks % 5 != 0 || minecraft.player == null) {
			return;
		}
		ItemStack stack = minecraft.player.getMainHandItem();
		CustomData custom = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
		if (custom == lastHeld) {
			return;
		}
		lastHeld = custom;
		if (custom == null || custom.isEmpty()) {
			return;
		}
		follow(custom.copyTag());
	}

	static synchronized void follow(CompoundTag tag) {
		ensureLoaded();
		String uuid = HeldItem.uuid(tag);
		if (uuid.isEmpty() || data.plans.isEmpty()) {
			return;
		}
		String id = tag.getStringOr("id", "");
		for (Plan plan : data.plans) {
			if (plan.uuid.equals(uuid)) {
				SkyblockItem item = SkyblockItemIndex.byId(id);
				if (item != null) {
					boolean changed = !plan.item.equals(id);
					// An item keeps its number when it is upgraded into another (Hyperion from Necron's Blade).
					plan.item = id;
					plan.name = item.name();
					if (apply(plan, HeldItem.read(tag, item), false) || changed) {
						save();
					}
				}
				return;
			}
		}
	}

	private static CompoundTag tag(ItemStack stack) {
		CustomData custom = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null || custom.isEmpty()) {
			return null;
		}
		CompoundTag tag = custom.copyTag();
		return tag.getStringOr("id", "").isEmpty() ? null : tag;
	}

	// ----- Changes by hand -----

	/** Ticks a step or takes the tick off again. */
	public static synchronized void toggle(Plan plan, MaxPlan.Step step) {
		keep(plan);
		if (step.have(plan.have) >= step.need) {
			plan.have.remove(step.haveKey());
			plan.have.remove(step.key);
		} else {
			plan.have.put(step.haveKey(), step.need);
			plan.skipped.remove(step.key);
			if (step.optional) {
				plan.skipped.put(step.key, false);
			}
		}
		save();
	}

	/** One level or one book further; after the last it starts again at nothing. */
	public static synchronized void advance(Plan plan, MaxPlan.Step step) {
		int have = step.have(plan.have);
		if (have + 1 >= step.need || have >= step.need) {
			toggle(plan, step);
			return;
		}
		keep(plan);
		plan.have.put(step.haveKey(), have + 1);
		save();
	}

	/** Leaves a step out or takes it in again. */
	public static synchronized void setSkipped(Plan plan, MaxPlan.Step step, boolean skip) {
		keep(plan);
		if (skip == step.optional) {
			plan.skipped.remove(step.key);
		} else {
			plan.skipped.put(step.key, skip);
		}
		save();
	}

	public static synchronized void choose(Plan plan, MaxPlan.Step step, MaxPlan.Option option) {
		keep(plan);
		plan.choices.put(step.key, option.id());
		save();
	}

	public static boolean skipped(Plan plan, MaxPlan.Step step) {
		return plan.skipped.getOrDefault(step.key, step.optional);
	}

	// ----- Where a plan stands -----

	/** The game's prices: the Bazaar's lowest sell offer or the lowest Buy It Now. */
	public static final MaxPlan.Prices MARKET = id -> {
		if (id.equals(ItemUpgrades.COINS)) {
			return 1.0;
		}
		ItemPrices.Quote quote = ItemPrices.quote(id, null);
		return quote.known() ? quote.each(false) : quote.loading() ? -1.0 : 0.0;
	};

	/** Adds a plan up; null while the item list is not loaded. */
	public static Summary summary(Plan plan, MaxPlan.Prices prices) {
		SkyblockItem item = item(plan);
		if (item == null) {
			return null;
		}
		List<MaxPlan.Step> steps = MaxPlan.steps(item, plan.choices);
		int counted = 0;
		int done = 0;
		double coins = 0.0;
		boolean loading = false;
		boolean unknown = false;
		Map<String, MaxPlan.Price> open = new java.util.LinkedHashMap<>();
		List<MaxPlan.Step> cheapest = new ArrayList<>();
		for (MaxPlan.Step step : steps) {
			if (skipped(plan, step)) {
				continue;
			}
			counted++;
			int have = step.have(plan.have);
			if (have >= step.need) {
				done++;
				continue;
			}
			MaxPlan.Price price = MaxPlan.price(step, have, prices);
			coins += price.coins();
			loading |= price.loading();
			unknown |= price.unknown();
			open.put(step.key, price);
			if (!price.loading() && !price.unknown() && !price.buys().isEmpty()) {
				cheapest.add(step);
			}
		}
		cheapest.sort(java.util.Comparator.comparingDouble((MaxPlan.Step step) -> open.get(step.key).coins()).thenComparing(step -> step.name));
		return new Summary(steps, counted, done, coins, loading, unknown, open, cheapest);
	}

	/** For tests: forget what is loaded and read from this file. */
	static synchronized void useFile(Path path) {
		file = path;
		data = null;
		draft = null;
	}
}
