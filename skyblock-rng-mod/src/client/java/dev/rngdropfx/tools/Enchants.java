package dev.rngdropfx.tools;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;

/**
 * Which enchantments an item type can have and their highest level, from the Hypixel SkyBlock Wiki (CC BY-SA
 * 4.0), bundled as {@code assets/rngdropfx/enchants.json}. Groups of enchantments that exclude each other
 * (Protection and its variants, the ultimates) are shown as one choice.
 */
public final class Enchants {
	/**
	 * One enchantment at its highest level.
	 *
	 * @param note    "silex" (levels above V come from Silex), "grows" (rises with use) or empty
	 * @param combine up to which level two books of one level make the next one on an anvil, 0 if they do not
	 * @param endcaps the items that give the highest levels, the last of them the maximum; mostly empty
	 */
	public record Enchant(String id, String name, int max, boolean ultimate, String note, int combine, List<String> endcaps) {
		public String roman() {
			return Enchants.roman(max);
		}

		/** The highest level there is as a book. */
		public int bookMax() {
			return max - endcaps.size();
		}

		/** The Bazaar's product ID of the book with this level. */
		public String book(int level) {
			return "ENCHANTMENT_" + id.toUpperCase(Locale.ROOT) + "_" + level;
		}
	}

	/** What an item type can have: single enchantments, and groups of which only one fits. */
	public record Sheet(String type, List<Enchant> single, List<List<Enchant>> choices, List<Enchant> ultimates) {
	}

	private static Map<String, List<String>> categories = Map.of();
	private static Map<String, Integer> max = Map.of();
	/** Item type → enchantment → its highest level there, where that differs (Efficiency on an axe ends at V). */
	private static Map<String, Map<String, Integer>> typeMax = Map.of();
	private static List<List<String>> pools = List.of();
	/** The first of each list excludes the others, which do not exclude each other (Mana Steal: Life Steal, Drain). */
	private static List<List<String>> conflicts = List.of();
	private static Map<String, Integer> combine = Map.of();
	private static Map<String, List<String>> endcaps = Map.of();
	private static Map<String, String> notes = Map.of();
	private static Map<String, String> names = Map.of();
	/** Shown name in lower case → highest level, also of enchantments that can no longer be had. */
	private static Map<String, Integer> levelByName = Map.of();
	private static Map<String, String> idByName = Map.of();
	private static boolean loaded;

	private Enchants() {
	}

	private static synchronized void ensureLoaded() {
		if (loaded) {
			return;
		}
		loaded = true;
		try (InputStream in = Enchants.class.getResourceAsStream("/assets/rngdropfx/enchants.json")) {
			if (in == null) {
				return;
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				parse(JsonParser.parseReader(reader).getAsJsonObject());
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the enchantment list", e);
		}
	}

	static void parse(JsonObject root) {
		categories = lists(root.getAsJsonObject("categories"));
		max = levels(root.getAsJsonObject("max"));
		Map<String, Map<String, Integer>> byType = new LinkedHashMap<>();
		if (root.has("typeMax")) {
			for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("typeMax").entrySet()) {
				byType.put(entry.getKey(), levels(entry.getValue().getAsJsonObject()));
			}
		}
		typeMax = byType;
		pools = groups(root.getAsJsonArray("pools"));
		conflicts = groups(root.getAsJsonArray("conflicts"));
		combine = levels(root.getAsJsonObject("combine"));
		endcaps = lists(root.getAsJsonObject("endcaps"));
		notes = texts(root.getAsJsonObject("notes"));
		names = texts(root.getAsJsonObject("names"));
		Map<String, Integer> shown = new HashMap<>();
		Map<String, String> ids = new HashMap<>();
		for (Map.Entry<String, Integer> entry : levels(root.getAsJsonObject("legacy")).entrySet()) {
			shown.put(name(entry.getKey()).toLowerCase(Locale.ROOT), entry.getValue());
			ids.put(name(entry.getKey()).toLowerCase(Locale.ROOT), entry.getKey());
		}
		for (Map.Entry<String, Integer> entry : max.entrySet()) {
			shown.put(name(entry.getKey()).toLowerCase(Locale.ROOT), entry.getValue());
			ids.put(name(entry.getKey()).toLowerCase(Locale.ROOT), entry.getKey());
		}
		levelByName = Map.copyOf(shown);
		idByName = Map.copyOf(ids);
		loaded = true;
	}

	private static Map<String, List<String>> lists(JsonObject json) {
		Map<String, List<String>> result = new LinkedHashMap<>();
		if (json != null) {
			for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
				result.put(entry.getKey(), strings(entry.getValue().getAsJsonArray()));
			}
		}
		return result;
	}

	private static Map<String, Integer> levels(JsonObject json) {
		Map<String, Integer> result = new LinkedHashMap<>();
		if (json != null) {
			for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
				result.put(entry.getKey(), entry.getValue().getAsInt());
			}
		}
		return result;
	}

	private static Map<String, String> texts(JsonObject json) {
		Map<String, String> result = new LinkedHashMap<>();
		if (json != null) {
			for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
				result.put(entry.getKey(), entry.getValue().getAsString());
			}
		}
		return result;
	}

	private static List<List<String>> groups(JsonArray json) {
		List<List<String>> result = new ArrayList<>();
		if (json != null) {
			for (JsonElement group : json) {
				result.add(strings(group.getAsJsonArray()));
			}
		}
		return List.copyOf(result);
	}

	private static List<String> strings(JsonArray json) {
		List<String> result = new ArrayList<>();
		for (JsonElement element : json) {
			result.add(element.getAsString());
		}
		return List.copyOf(result);
	}

	/** The item types there is data for, e.g. SWORD, DRILL. */
	public static List<String> types() {
		ensureLoaded();
		return new ArrayList<>(categories.keySet());
	}

	/** The data's item type for one of Hypixel's item categories ("FISHING_ROD", "SPADE"), or null. */
	public static String typeOf(String hypixelCategory) {
		ensureLoaded();
		if (hypixelCategory == null || hypixelCategory.isBlank()) {
			return null;
		}
		String category = hypixelCategory.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
		if (category.equals("SPADE")) {
			category = "SHOVEL";
		}
		return categories.containsKey(category) ? category : null;
	}

	/** Everything an item type can have, or null for a type without data. */
	public static Sheet sheet(String type) {
		ensureLoaded();
		List<String> ids = categories.get(type);
		if (ids == null) {
			return null;
		}
		List<Enchant> single = new ArrayList<>();
		List<Enchant> ultimates = new ArrayList<>();
		List<List<Enchant>> choices = new ArrayList<>();
		List<String> grouped = new ArrayList<>();
		for (List<String> pool : pools) {
			List<Enchant> choice = new ArrayList<>();
			for (String id : pool) {
				if (ids.contains(id)) {
					choice.add(enchant(id, type));
				}
			}
			if (choice.size() >= 2) {
				choices.add(Collections.unmodifiableList(choice));
				for (Enchant enchant : choice) {
					grouped.add(enchant.id());
				}
			}
		}
		for (String id : ids) {
			if (grouped.contains(id)) {
				continue;
			}
			Enchant enchant = enchant(id, type);
			(enchant.ultimate() ? ultimates : single).add(enchant);
		}
		single.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
		return new Sheet(type, Collections.unmodifiableList(single), Collections.unmodifiableList(choices),
				Collections.unmodifiableList(ultimates));
	}

	/** One enchantment by its ID ("sharpness"), with its highest level on this item type (null for any). */
	public static Enchant enchant(String id, String type) {
		ensureLoaded();
		boolean ultimate = id.startsWith("ultimate_");
		int level = max.getOrDefault(id, 1);
		Map<String, Integer> own = type == null ? null : typeMax.get(type);
		if (own != null) {
			level = own.getOrDefault(id, level);
		}
		return new Enchant(id, name(id), level, ultimate, notes.getOrDefault(id, ""), combine.getOrDefault(id, 0), endcaps.getOrDefault(id, List.of()));
	}

	/** The enchantments this one cannot share an item with, beyond the choices of {@link Sheet}. */
	public static List<String> conflictsOf(String id) {
		ensureLoaded();
		for (List<String> group : conflicts) {
			if (group.get(0).equals(id)) {
				return group.subList(1, group.size());
			}
		}
		return List.of();
	}

	/** Every enchantment that cannot be on an item together with this one, whichever of them is the better one. */
	public static List<String> excludes(String id) {
		List<String> result = new ArrayList<>(conflictsOf(id));
		for (List<String> group : conflicts) {
			if (group.indexOf(id) > 0) {
				result.add(group.get(0));
			}
		}
		return result;
	}

	/**
	 * The highest level of an enchantment by the name shown on items ("Sharpness"), 0 if there is none of that
	 * name.
	 *
	 * @param type the item type, or null if unknown
	 */
	public static int maxLevel(String shownName, String type) {
		ensureLoaded();
		String key = shownName.trim().toLowerCase(Locale.ROOT);
		int level = levelByName.getOrDefault(key, 0);
		Map<String, Integer> own = level == 0 || type == null ? null : typeMax.get(type);
		return own == null ? level : own.getOrDefault(idByName.get(key), level);
	}

	/** Whether the enchantment shown under this name is an ultimate one. */
	static boolean isUltimate(String shownName) {
		ensureLoaded();
		return idByName.getOrDefault(shownName.trim().toLowerCase(Locale.ROOT), "").startsWith("ultimate_");
	}

	/** "ultimate_soul_eater" is "Soul Eater", "dragon_hunter" is called "Gravity" since 2026. */
	public static String name(String id) {
		String base = id.toLowerCase(Locale.ROOT);
		String known = names.get(base);
		if (known != null) {
			return known;
		}
		if (base.startsWith("ultimate_")) {
			base = base.substring("ultimate_".length());
		}
		StringBuilder name = new StringBuilder();
		for (String word : base.split("_")) {
			if (word.isEmpty()) {
				continue;
			}
			if (name.length() > 0) {
				name.append(' ');
			}
			if (name.length() > 0 && (word.equals("of") || word.equals("the"))) {
				name.append(word);
			} else {
				name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
			}
		}
		return name.toString();
	}

	/** "VII" is 7; 0 for anything that is no Roman numeral up to X. */
	public static int level(String roman) {
		for (int level = 1; level < ROMAN.length; level++) {
			if (ROMAN[level].equals(roman)) {
				return level;
			}
		}
		return 0;
	}

	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	public static String roman(int level) {
		return level >= 0 && level < ROMAN.length ? ROMAN[level] : String.valueOf(level);
	}

	/** For tests: whether the bundled data was found. */
	static boolean hasData() {
		ensureLoaded();
		return !categories.isEmpty();
	}
}
