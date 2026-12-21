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
	/** A {@link ProfitArea} id, or "CUSTOM" for the player's own tracker. */
	public String area = "";
	/** When it started and ended (0: still running), in milliseconds since 1970. */
	public long startedAt;
	public long endedAt;
	/** The time it counted, in milliseconds: without pauses and idle stretches. */
	public long activeMs;
	/** When something last came in, in milliseconds since 1970. */
	public long lastGainAt;
	/** Crystal Nucleus runs. */
	public int runs;
	/** Coins that came into the purse. */
	public long coins;
	/** What came in, by item: the SkyBlock ID or, without one, the name's key. */
	public Map<String, Item> items = new LinkedHashMap<>();

	/** One kind of item. {@code each} and {@code market} are the price when the session ended, if it did. */
	public static final class Item {
		public String name = "";
		public String id = "";
		public long count;
		public long each;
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

	public void addCoins(long amount, long now) {
		if (amount > 0) {
			coins += amount;
			lastGainAt = now;
		}
	}

	public void addRun(long now) {
		runs++;
		lastGainAt = now;
	}

	/** Whether anything came in yet. */
	public boolean isEmpty() {
		return items.isEmpty() && coins == 0 && runs == 0;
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
		for (Map.Entry<String, Item> entry : items.entrySet()) {
			Item item = new Item(entry.getValue().name, entry.getValue().id);
			item.count = entry.getValue().count;
			item.each = entry.getValue().each;
			item.market = entry.getValue().market;
			copy.items.put(entry.getKey(), item);
		}
		return copy;
	}

	/** Adds everything of {@code other} to this one: items, coins, runs and time. */
	public void merge(ProfitSession other) {
		for (Map.Entry<String, Item> entry : other.items.entrySet()) {
			Item item = items.computeIfAbsent(entry.getKey(), k -> new Item(entry.getValue().name, entry.getValue().id));
			item.count += entry.getValue().count;
		}
		coins += other.coins;
		runs += other.runs;
		activeMs += other.activeMs;
		lastGainAt = Math.max(lastGainAt, other.lastGainAt);
	}

	/** Repairs what a hand-edited or older file may lack. */
	void repair() {
		if (name == null) {
			name = "";
		}
		if (area == null) {
			area = "";
		}
		if (items == null) {
			items = new LinkedHashMap<>();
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
		activeMs = Math.max(0L, activeMs);
		runs = Math.max(0, runs);
		coins = Math.max(0L, coins);
	}
}
