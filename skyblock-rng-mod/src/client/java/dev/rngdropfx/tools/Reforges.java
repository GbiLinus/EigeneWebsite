package dev.rngdropfx.tools;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;

/**
 * The reforges worth planning for each kind of item, the best known ones first, from the Hypixel SkyBlock
 * Wiki (CC BY-SA 4.0), bundled as {@code assets/rngdropfx/reforges.json}.
 */
final class Reforges {
	/**
	 * @param key   how the game stores it on the item, e.g. "withered"
	 * @param stone the reforge stone, or null for a reforge the Blacksmith rolls
	 * @param tier  the stone's rarity, which sets what applying it costs
	 */
	record Reforge(String key, String name, String stone, String tier) {
		/** What applying the stone costs in coins, by its rarity. */
		long applyCost() {
			if (stone == null) {
				return 0L;
			}
			return switch (tier) {
				case "UNCOMMON" -> 25_000L;
				case "RARE" -> 100_000L;
				case "EPIC" -> 250_000L;
				case "LEGENDARY" -> 500_000L;
				case "MYTHIC" -> 1_000_000L;
				case "DIVINE" -> 2_000_000L;
				default -> 5_000L;
			};
		}
	}

	private static Map<String, List<Reforge>> groups;

	private Reforges() {
	}

	/** The reforges of a group: sword, bow, armor, mining, farming, foraging, vacuum, rod or equipment. */
	static synchronized List<Reforge> of(String group) {
		if (groups == null) {
			groups = read();
		}
		return groups.getOrDefault(group, List.of());
	}

	private static Map<String, List<Reforge>> read() {
		Map<String, List<Reforge>> result = new LinkedHashMap<>();
		try (InputStream in = Reforges.class.getResourceAsStream("/assets/rngdropfx/reforges.json")) {
			if (in == null) {
				return result;
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				JsonObject root = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("groups");
				for (Map.Entry<String, JsonElement> group : root.entrySet()) {
					List<Reforge> list = new ArrayList<>();
					for (JsonElement element : group.getValue().getAsJsonArray()) {
						JsonObject json = element.getAsJsonObject();
						list.add(new Reforge(json.get("key").getAsString(), json.get("name").getAsString(),
								json.has("stone") ? json.get("stone").getAsString() : null, json.has("tier") ? json.get("tier").getAsString() : "COMMON"));
					}
					result.put(group.getKey(), List.copyOf(list));
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the reforge list", e);
		}
		return result;
	}
}
