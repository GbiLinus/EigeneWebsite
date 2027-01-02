package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One stretch of tracked profit: what came in, how long it took and, for Crystal Nucleus runs, how many runs.
 * Kept in the profit file as it is; prices are worked out when it is shown, except for a finished session,
 * which keeps the price each item had when it ended.
 */
public final class ProfitSession {
	/** The name the player gave it, or an empty one. */
	public String name = "";
	/** The {@link ProfitArea} it happened in, or "CUSTOM" for the player's own tracker. */
	public String area = "";
	/** The {@link TrackerId} it belongs to, as its key; empty for the player's own. */
	public String tracker = "";
	/** Its number, the same in every file, so nothing is ever booked twice; empty for the player's own and for totals. */
	public String id = "";
	/** When it started and ended (0: still running), in milliseconds since 1970. */
	public long startedAt;
	public long endedAt;
	/** The time it counted, in milliseconds: without pauses and idle stretches. */
	public long activeMs;
	/** When something last came in, in milliseconds since 1970. */
	public long lastGainAt;
	/** The last sign of the action, in milliseconds since 1970. */
	public long lastActionAt;
	/** Crystal Nucleus runs, slayer bosses or reward chests. */
	public int runs;
	/** Coins that came into the purse. */
	public long coins;
	/** Coins it cost to start: slayer quests and reward chests. */
	public long spent;
	/** Motes that came into the Rift's purse, and what was paid there. */
	public long motes;
	public long spentMotes;
	/** What came in, by item: the SkyBlock ID or, without one, the name's key. */
	public Map<String, Item> items = new LinkedHashMap<>();
	/** What it used up that was not found on the way: a Nucleus run's Jungle Key and robot parts, a Kuudra Key. */
	public Map<String, Item> costs = new LinkedHashMap<>();

	/** What stands in an item's {@code market} when its price is in Motes. */
	public static final String MOTES = "MOTES";

	/** The market of an item that had no price when the session was booked: it stays without one. */
	public static final String NONE = "NONE";

	/** One kind of item. {@code each} and {@code market} are the price when the session ended, if it did. */
	public static final class Item {
		public String name = "";
		public String id = "";
		public long count;
		public double each;
		public String market = "";

		public Item() {
		}

		Item(String name, String id) {
			this.name = name;
			this.id = id;
		}
	}

	public ProfitSession() {
	}

	public ProfitSession(String area, String name, long now) {
		this.area = area;
		this.name = name == null ? "" : name;
		this.startedAt = now;
	}

	/** A tracker's session. */
	public ProfitSession(TrackerId tracker, ProfitArea place, long now) {
		this(place == null ? "" : place.id(), "", now);
		this.tracker = tracker.key();
		this.id = Long.toString(now, 36) + "-" + Integer.toString(java.util.concurrent.ThreadLocalRandom.current().nextInt(0x3FFFFFFF), 36);
		this.lastActionAt = now;
	}

	/** The tracker it belongs to, or null for the player's own. */
	public TrackerId trackerId() {
		return TrackerId.parse(tracker);
	}

	/** Where it happened, or null. */
	public ProfitArea place() {
		return ProfitArea.parse(area);
	}

	/** Whether it happened in the Rift, where items are worth Motes. */
	public boolean inRift() {
		return place() == ProfitArea.RIFT;
	}

	/** Adds {@code count} of an item, filed under {@code key}. */
	public void add(String key, String id, String name, long count, long now) {
		if (count <= 0 || key == null || key.isEmpty()) {
			return;
		}
		Item item = items.computeIfAbsent(key, k -> new Item(name, id == null ? "" : id));
		if (item.name.isEmpty() && name != null) {
			item.name = name;
		}
		if (item.id.isEmpty() && id != null) {
			item.id = id;
		}
		item.count += count;
		lastGainAt = now;
	}

	/** Takes up to {@code count} of an item off again; returns how many it took. */
	public long remove(String key, long count) {
		Item item = items.get(key);
		if (item == null || count <= 0) {
			return 0L;
		}
		long taken = Math.min(count, item.count);
		item.count -= taken;
		if (item.count <= 0) {
			items.remove(key);
		}
		return taken;
	}

	/** Books {@code count} of an item as used up. */
	public void spend(String key, String id, String name, long count, long now) {
		if (count <= 0 || key == null || key.isEmpty()) {
			return;
		}
		costs.computeIfAbsent(key, k -> new Item(name == null ? "" : name, id == null ? "" : id)).count += count;
		lastGainAt = now;
	}

	/** Takes back up to {@code count} of an item booked as used up, e.g. dropped and picked up again. */
	public void refund(String key, long count) {
		Item item = costs.get(key);
		if (item == null || count <= 0) {
			return;
		}
		item.count -= count;
		if (item.count <= 0) {
			costs.remove(key);
		}
	}

	public void addCoins(long amount, long now) {
		if (amount > 0) {
			coins += amount;
			lastGainAt = now;
		}
	}

	public void addMotes(long amount, long now) {
		if (amount > 0) {
			motes += amount;
			lastGainAt = now;
		}
	}

	public void addRun(long now) {
		runs++;
		lastGainAt = now;
	}

	/** Whether anything came in yet. */
	public boolean isEmpty() {
		return items.isEmpty() && costs.isEmpty() && coins == 0 && motes == 0 && spent == 0 && spentMotes == 0 && runs == 0;
	}

	public boolean finished() {
		return endedAt > 0;
	}

	/** How many items came in, all kinds together. */
	public long itemCount() {
		long total = 0;
		for (Item item : items.values()) {
			total += item.count;
		}
		return total;
	}

	/** Coins an hour at this total, over the counted time; 0 before a minute has passed. */
	public long perHour(long total) {
		if (activeMs < 60_000L) {
			return 0L;
		}
		return Math.round(total * 3_600_000.0 / activeMs);
	}

	/** A copy, e.g. to keep a finished session while the tracker goes on. */
	public ProfitSession copy() {
		ProfitSession copy = new ProfitSession();
		copy.name = name;
		copy.area = area;
		copy.startedAt = startedAt;
		copy.endedAt = endedAt;
		copy.activeMs = activeMs;
		copy.lastGainAt = lastGainAt;
		copy.runs = runs;
		copy.coins = coins;
		copy.tracker = tracker;
		copy.id = id;
		copy.lastActionAt = lastActionAt;
		copy.spent = spent;
		copy.motes = motes;
		copy.spentMotes = spentMotes;
		copyItems(items, copy.items);
		copyItems(costs, copy.costs);
		return copy;
	}

	/** Until 7.1 the sack line's "Cactus" was taken for the decoration of the same name, and listed besides the real one. */
	private static final Map<String, String> SAME = Map.of("BUILDER_CACTUS", "CACTUS", "BUILDER_BROWN_MUSHROOM", "BROWN_MUSHROOM", "BUILDER_MELON", "MELON_BLOCK",
			"BUILDER_APPLE", "APPLE", "HAY_BALE", "HAY_BLOCK");

	/** The key an item is listed under, where it once had another. */
	static String canonical(String key) {
		return SAME.getOrDefault(key, key);
	}

	/**
	 * Files items anew whose key was made of their name because the item list was not there yet, so that the same item is
	 * not listed twice.
	 *
	 * @param keys gives the key of a name now
	 */
	boolean rekey(java.util.function.UnaryOperator<String> keys) {
		boolean changed = false;
		for (Map<String, Item> all : List.of(items, costs)) {
			for (String key : new ArrayList<>(all.keySet())) {
				Item item = all.get(key);
				String now = item.id.isEmpty() && !item.name.isEmpty() ? keys.apply(item.name) : canonical(key);
				if (now.equals(key)) {
					continue;
				}
				all.remove(key);
				Item there = all.computeIfAbsent(now, k -> new Item(item.name, k));
				there.count += item.count;
				changed = true;
			}
		}
		return changed;
	}

	private static void copyItems(Map<String, Item> from, Map<String, Item> to) {
		for (Map.Entry<String, Item> entry : from.entrySet()) {
			Item item = new Item(entry.getValue().name, entry.getValue().id);
			item.count = entry.getValue().count;
			item.each = entry.getValue().each;
			item.market = entry.getValue().market;
			to.put(entry.getKey(), item);
		}
	}

	/** Adds the items; one that has a price of its own keeps what all of them were worth, so its price becomes the mean. */
	private static void mergeItems(Map<String, Item> from, Map<String, Item> to) {
		for (Map.Entry<String, Item> entry : from.entrySet()) {
			Item more = entry.getValue();
			String key = canonical(entry.getKey());
			Item item = to.computeIfAbsent(key, k -> new Item(more.name, more.id.equals(entry.getKey()) ? key : more.id));
			if (!more.market.isEmpty()) {
				boolean coins = !item.market.equals(MOTES) && !item.market.equals(NONE) && !item.market.isEmpty();
				if (item.count <= 0 || item.market.isEmpty()) {
					item.market = more.market;
					item.each = more.each;
				} else {
					item.each = (item.each * item.count + more.each * more.count) / (item.count + more.count);
					item.market = coins || more.market.equals(NONE) ? item.market : more.market;
				}
			}
			item.count += more.count;
		}
	}

	private static void subtractItems(Map<String, Item> from, Map<String, Item> less) {
		for (Map.Entry<String, Item> entry : less.entrySet()) {
			String key = from.containsKey(entry.getKey()) ? entry.getKey() : canonical(entry.getKey());
			Item item = from.get(key);
			if (item == null) {
				continue;
			}
			long left = item.count - entry.getValue().count;
			if (left <= 0) {
				from.remove(key);
				continue;
			}
			if (!item.market.isEmpty() && !entry.getValue().market.isEmpty()) {
				item.each = Math.max(0.0, (item.each * item.count - entry.getValue().each * entry.getValue().count) / left);
			}
			item.count = left;
		}
	}

	/** Adds everything of {@code other} to this one: items, costs, coins, Motes, runs and time. */
	public void merge(ProfitSession other) {
		mergeItems(other.items, items);
		mergeItems(other.costs, costs);
		coins += other.coins;
		spent += other.spent;
		motes += other.motes;
		spentMotes += other.spentMotes;
		runs += other.runs;
		activeMs += other.activeMs;
		lastGainAt = Math.max(lastGainAt, other.lastGainAt);
		lastActionAt = Math.max(lastActionAt, other.lastActionAt);
	}

	/** Takes everything of {@code other} off again, e.g. a session you delete. */
	public void subtract(ProfitSession other) {
		subtractItems(items, other.items);
		subtractItems(costs, other.costs);
		coins = Math.max(0L, coins - other.coins);
		spent = Math.max(0L, spent - other.spent);
		motes = Math.max(0L, motes - other.motes);
		spentMotes = Math.max(0L, spentMotes - other.spentMotes);
		runs = Math.max(0, runs - other.runs);
		activeMs = Math.max(0L, activeMs - other.activeMs);
	}

	/** Repairs what a hand-edited or older file may lack. */
	void repair() {
		if (name == null) {
			name = "";
		}
		if (area == null) {
			area = "";
		}
		items = repairItems(items);
		costs = repairItems(costs);
		activeMs = Math.max(0L, activeMs);
		runs = Math.max(0, runs);
		coins = Math.max(0L, coins);
		spent = Math.max(0L, spent);
		motes = Math.max(0L, motes);
		spentMotes = Math.max(0L, spentMotes);
		if (tracker == null) {
			tracker = "";
		}
		if (id == null) {
			id = "";
		}
	}

	private static Map<String, Item> repairItems(Map<String, Item> items) {
		if (items == null) {
			return new LinkedHashMap<>();
		}
		List<String> broken = new ArrayList<>();
		for (Map.Entry<String, Item> entry : items.entrySet()) {
			Item item = entry.getValue();
			if (item == null || item.count <= 0) {
				broken.add(entry.getKey());
				continue;
			}
			if (item.name == null) {
				item.name = "";
			}
			if (item.id == null) {
				item.id = "";
			}
			if (item.market == null) {
				item.market = "";
			}
		}
		broken.forEach(items::remove);
		return items;
	}
}
