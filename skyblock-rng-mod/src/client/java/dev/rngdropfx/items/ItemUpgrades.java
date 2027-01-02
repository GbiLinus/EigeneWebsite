package dev.rngdropfx.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * What Hypixel's item list says about upgrading one item: its gemstone slots, the price of each star, and
 * whether it is a dungeon item or can become one.
 *
 * @param gems        the gemstone slots in the game's order
 * @param stars       what each star costs, the first star first
 * @param dungeon     whether the item is a dungeon item from the start (its stars can become master stars)
 * @param convert     the essence that turns the item into a dungeon item, or null
 * @param powerScroll whether a gemstone power scroll fits
 */
public record ItemUpgrades(List<Slot> gems, List<List<Cost>> stars, boolean dungeon, Cost convert, boolean powerScroll) {
	public static final ItemUpgrades NONE = new ItemUpgrades(List.of(), List.of(), false, null, false);
	/** The ID of plain coins in a {@link Cost}. */
	public static final String COINS = "COINS";

	/** So many of one item, of an essence ({@code ESSENCE_WITHER}) or of {@link #COINS}. */
	public record Cost(String id, long amount) {
	}

	/** A gemstone slot, e.g. SAPPHIRE or COMBAT, and what opening it costs (nothing if it is open from the start). */
	public record Slot(String type, List<Cost> unlock) {
	}

	/** Reads the fields of one entry of Hypixel's item list. */
	public static ItemUpgrades fromApi(JsonObject item) {
		List<Slot> gems = new ArrayList<>();
		if (item.has("gemstone_slots") && item.get("gemstone_slots").isJsonArray()) {
			for (JsonElement element : item.getAsJsonArray("gemstone_slots")) {
				JsonObject slot = element.getAsJsonObject();
				if (slot.has("slot_type")) {
					gems.add(new Slot(slot.get("slot_type").getAsString().toUpperCase(Locale.ROOT), costs(slot.get("costs"))));
				}
			}
		}
		List<List<Cost>> stars = new ArrayList<>();
		if (item.has("upgrade_costs") && item.get("upgrade_costs").isJsonArray()) {
			for (JsonElement star : item.getAsJsonArray("upgrade_costs")) {
				stars.add(costs(star));
			}
		}
		Cost convert = item.has("dungeon_item_conversion_cost") && item.get("dungeon_item_conversion_cost").isJsonObject()
				? cost(item.getAsJsonObject("dungeon_item_conversion_cost")) : null;
		boolean dungeon = flag(item, "dungeon_item");
		boolean scroll = flag(item, "can_have_power_scroll");
		if (gems.isEmpty() && stars.isEmpty() && convert == null && !dungeon && !scroll) {
			return NONE;
		}
		return new ItemUpgrades(List.copyOf(gems), List.copyOf(stars), dungeon, convert, scroll);
	}

	private static boolean flag(JsonObject json, String key) {
		return json.has(key) && json.get(key).isJsonPrimitive() && json.get(key).getAsBoolean();
	}

	private static List<Cost> costs(JsonElement element) {
		List<Cost> costs = new ArrayList<>();
		if (element != null && element.isJsonArray()) {
			for (JsonElement entry : element.getAsJsonArray()) {
				Cost cost = entry.isJsonObject() ? cost(entry.getAsJsonObject()) : null;
				if (cost != null) {
					costs.add(cost);
				}
			}
		}
		return List.copyOf(costs);
	}

	private static Cost cost(JsonObject json) {
		if (json.has("essence_type") && json.has("amount")) {
			return new Cost("ESSENCE_" + json.get("essence_type").getAsString().toUpperCase(Locale.ROOT), json.get("amount").getAsLong());
		}
		if (json.has("item_id")) {
			return new Cost(json.get("item_id").getAsString(), json.has("amount") ? json.get("amount").getAsLong() : 1L);
		}
		if (json.has("coins")) {
			return new Cost(COINS, json.get("coins").getAsLong());
		}
		return null;
	}

	// ----- The mod's own copy of the list -----

	/** One short text for the cache, e.g. {@code g=SAPPHIRE:COINS*250000+FLAWLESS_SAPPHIRE_GEM*4;s=ESSENCE_WITHER*150;d=1}. */
	String pack() {
		StringBuilder text = new StringBuilder();
		if (!gems.isEmpty()) {
			text.append("g=");
			for (int i = 0; i < gems.size(); i++) {
				text.append(i == 0 ? "" : ",").append(gems.get(i).type()).append(':').append(pack(gems.get(i).unlock()));
			}
		}
		if (!stars.isEmpty()) {
			text.append(";s=");
			for (int i = 0; i < stars.size(); i++) {
				text.append(i == 0 ? "" : ",").append(pack(stars.get(i)));
			}
		}
		if (dungeon) {
			text.append(";d=1");
		}
		if (convert != null) {
			text.append(";c=").append(pack(List.of(convert)));
		}
		if (powerScroll) {
			text.append(";p=1");
		}
		return text.toString();
	}

	private static String pack(List<Cost> costs) {
		StringBuilder text = new StringBuilder();
		for (Cost cost : costs) {
			text.append(text.isEmpty() ? "" : "+").append(cost.id()).append('*').append(cost.amount());
		}
		return text.toString();
	}

	static ItemUpgrades unpack(String text) {
		if (text == null || text.isBlank()) {
			return NONE;
		}
		List<Slot> gems = new ArrayList<>();
		List<List<Cost>> stars = new ArrayList<>();
		boolean dungeon = false;
		boolean scroll = false;
		Cost convert = null;
		for (String part : text.split(";")) {
			if (part.length() < 3) {
				continue;
			}
			String value = part.substring(2);
			switch (part.charAt(0)) {
				case 'g' -> {
					for (String slot : value.split(",")) {
						int colon = slot.indexOf(':');
						gems.add(new Slot(colon < 0 ? slot : slot.substring(0, colon), colon < 0 ? List.of() : unpackCosts(slot.substring(colon + 1))));
					}
				}
				case 's' -> {
					for (String star : value.split(",")) {
						stars.add(unpackCosts(star));
					}
				}
				case 'd' -> dungeon = true;
				case 'p' -> scroll = true;
				case 'c' -> {
					List<Cost> costs = unpackCosts(value);
					convert = costs.isEmpty() ? null : costs.get(0);
				}
				default -> {
				}
			}
		}
		return new ItemUpgrades(List.copyOf(gems), List.copyOf(stars), dungeon, convert, scroll);
	}

	private static List<Cost> unpackCosts(String text) {
		List<Cost> costs = new ArrayList<>();
		for (String part : text.split("\\+")) {
			int star = part.indexOf('*');
			if (star > 0) {
				try {
					costs.add(new Cost(part.substring(0, star), Long.parseLong(part.substring(star + 1))));
				} catch (NumberFormatException ignored) {
					// A damaged entry of the cache: the list is loaded again after a few days anyway.
				}
			}
		}
		return List.copyOf(costs);
	}
}
