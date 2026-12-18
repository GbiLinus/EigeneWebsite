package dev.rngdropfx.tools;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;

/**
 * Which enchantments an item type can have and their highest level: the data of NotEnoughUpdates' public
 * repository (MIT License, Moulberry), bundled as {@code assets/rngdropfx/enchants.json}. Groups of
 * enchantments that exclude each other (Smite, Bane of Arthropods and Sharpness, the ultimates) are shown
 * as one choice.
 */
public final class Enchants {
	/** One enchantment at its highest level; {@code note} is "silex", "grows" or empty. */
	public record Enchant(String id, String name, int max, boolean ultimate, String note) {
		public String roman() {
			return Enchants.roman(max);
		}
	}

	/** What an item type can have: single enchantments, and groups of which only one fits. */
	public record Sheet(String type, List<Enchant> single, List<List<Enchant>> choices, List<Enchant> ultimates) {
	}

	private static Map<String, List<String>> categories = Map.of();
	private static Map<String, Integer> max = Map.of();
	private static List<List<String>> pools = List.of();
	private static Map<String, String> notes = Map.of();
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
		Map<String, List<String>> cats = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("categories").entrySet()) {
			List<String> ids = new ArrayList<>();
			for (JsonElement id : entry.getValue().getAsJsonArray()) {
				ids.add(id.getAsString());
			}
			cats.put(entry.getKey(), List.copyOf(ids));
		}
		Map<String, Integer> levels = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("max").entrySet()) {
			levels.put(entry.getKey(), entry.getValue().getAsInt());
		}
		List<List<String>> groups = new ArrayList<>();
		for (JsonElement pool : root.getAsJsonArray("pools")) {
			List<String> ids = new ArrayList<>();
			for (JsonElement id : pool.getAsJsonArray()) {
				ids.add(id.getAsString());
			}
			groups.add(List.copyOf(ids));
		}
		Map<String, String> extra = new LinkedHashMap<>();
		JsonObject noteJson = root.getAsJsonObject("notes");
		if (noteJson != null) {
			for (Map.Entry<String, JsonElement> entry : noteJson.entrySet()) {
				extra.put(entry.getKey(), entry.getValue().getAsString());
			}
		}
		categories = cats;
		max = levels;
		pools = groups;
		notes = extra;
		loaded = true;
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
			boolean ultimatePool = false;
			for (String id : pool) {
				if (ids.contains(id)) {
					choice.add(enchant(id));
					ultimatePool |= id.startsWith("ultimate_");
				}
			}
			if (choice.size() >= 2 && !ultimatePool) {
				choices.add(choice);
				for (Enchant enchant : choice) {
					grouped.add(enchant.id());
				}
			}
		}
		for (String id : ids) {
			if (grouped.contains(id)) {
				continue;
			}
			Enchant enchant = enchant(id);
			if (enchant.ultimate()) {
				ultimates.add(enchant);
			} else {
				single.add(enchant);
			}
		}
		single.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
		ultimates.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
		return new Sheet(type, Collections.unmodifiableList(single), Collections.unmodifiableList(choices),
				Collections.unmodifiableList(ultimates));
	}

	private static Enchant enchant(String id) {
		boolean ultimate = id.startsWith("ultimate_");
		return new Enchant(id, name(id), max.getOrDefault(id, 1), ultimate, notes.getOrDefault(id, ""));
	}

	/** "ultimate_soul_eater" is "Soul Eater", "bane_of_arthropods" is "Bane of Arthropods". */
	static String name(String id) {
		String base = id.toLowerCase(Locale.ROOT);
		String special = switch (base) {
			case "ultimate_wise" -> "Ultimate Wise";
			case "ultimate_jerry" -> "Ultimate Jerry";
			case "ultimate_reiterate", "ultimate_duplex" -> "Duplex";
			case "ultimate_bobbin_time" -> "Bobbin' Time";
			case "ultimate_one_for_all" -> "One For All";
			case "ultimate_no_pain_no_gain" -> "No Pain No Gain";
			case "dragon_tracer" -> "Dragon Tracer";
			case "turbo_coco", "turbo_cocoa" -> "Turbo-Cocoa";
			case "turbo_cactus", "turbo_cacti" -> "Turbo-Cacti";
			default -> null;
		};
		if (special != null) {
			return special;
		}
		if (base.startsWith("ultimate_")) {
			base = base.substring("ultimate_".length());
		} else if (base.startsWith("turbo_")) {
			base = "turbo-" + base.substring("turbo_".length());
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

	static String roman(int level) {
		String[] numerals = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return level >= 0 && level < numerals.length ? numerals[level] : String.valueOf(level);
	}

	/** For tests: whether the bundled data was found. */
	static boolean hasData() {
		ensureLoaded();
		return !categories.isEmpty();
	}

}
