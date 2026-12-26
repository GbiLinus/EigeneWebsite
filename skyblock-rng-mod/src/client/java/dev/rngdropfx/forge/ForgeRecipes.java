package dev.rngdropfx.forge;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.items.ItemNames;

/**
 * Every recipe of the Forge in the Dwarven Mines: what goes in, how long it takes and which Heart of the
 * Mountain tier it needs. The list is the Hypixel SkyBlock Wiki's (hypixelskyblock.minecraft.wiki,
 * The Forge/Table, December 2026), bundled as {@code assets/rngdropfx/forge.json}.
 */
public final class ForgeRecipes {
	/** The ID that stands for plain coins among the ingredients. */
	public static final String COINS = "COINS";

	/** The groups of the Forge's menu. */
	public enum Group {
		REFINING, FORGING, TOOLS, GEAR, REFORGE_STONES, DRILL_PARTS, PERFECT_GEMSTONES, PETS, OTHER;

		public String translationKey() {
			return "rngdropfx.forge.group." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** One ingredient. */
	public record Need(String id, String name, int count) {
	}

	/**
	 * @param id        SkyBlock ID; a pet's with its rarity, "PET_MOLE:LEGENDARY"
	 * @param seconds   how long it takes without any perk
	 * @param hotm      the Heart of the Mountain tier it needs
	 * @param alsoNeeds what else unlocks it, e.g. a collection "Tungsten III", or empty
	 * @param soulbound whether the result cannot be sold
	 */
	public record Recipe(String id, String name, Group group, int seconds, int hotm, String alsoNeeds, boolean soulbound, List<Need> needs) {
	}

	private static final Pattern LEVEL = Pattern.compile("^\\[Lvl \\d+\\]\\s*");
	private static final Pattern PET = Pattern.compile("\\s+Pet$");
	private static List<Recipe> all;
	private static Map<String, Recipe> byName;

	private ForgeRecipes() {
	}

	public static synchronized List<Recipe> all() {
		if (all == null) {
			List<Recipe> list = new ArrayList<>();
			Map<String, Recipe> names = new HashMap<>();
			try (InputStream in = ForgeRecipes.class.getResourceAsStream("/assets/rngdropfx/forge.json")) {
				JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				for (JsonElement element : root.getAsJsonArray("recipes")) {
					Recipe recipe = read(element.getAsJsonObject());
					list.add(recipe);
					names.put(key(recipe.name()), recipe);
				}
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.error("Could not read the Forge's recipes", e);
			}
			all = List.copyOf(list);
			byName = names;
		}
		return all;
	}

	private static Recipe read(JsonObject json) {
		List<Need> needs = new ArrayList<>();
		for (JsonElement element : json.getAsJsonArray("items")) {
			JsonArray need = element.getAsJsonArray();
			needs.add(new Need(need.get(0).getAsString(), need.get(1).getAsString(), need.get(2).getAsInt()));
		}
		return new Recipe(json.get("id").getAsString(), json.get("name").getAsString(),
				Group.valueOf(json.get("cat").getAsString().toUpperCase(java.util.Locale.ROOT)), json.get("secs").getAsInt(), json.get("hotm").getAsInt(),
				json.has("needs_also") ? json.get("needs_also").getAsString() : "", json.has("soulbound"), List.copyOf(needs));
	}

	/** The recipe of an item as the game writes it ("⸕ Perfect Amber Gemstone", "[Lvl 1] Mole"), or null. */
	public static Recipe find(String name) {
		all();
		return name == null ? null : byName.get(key(name));
	}

	private static String key(String name) {
		return ItemNames.key(PET.matcher(LEVEL.matcher(plain(name)).replaceFirst("")).replaceFirst(""));
	}

	/** A name without colours and the symbols gemstones carry in front. */
	static String plain(String name) {
		return name.replaceAll("§.", "").replaceAll("^[^\\p{L}\\p{N}\\[]+", "").trim();
	}
}
