package dev.rngdropfx.items;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropTier;

/**
 * The attribute shards of SkyBlock (Hunting): every shard with its rarity, its skill (Combat, Mining, ...),
 * its attribute and the stats the attribute gives. The list is the Hypixel SkyBlock Wiki's
 * (hypixelskyblock.minecraft.wiki, Attributes/List, December 2026), the head textures are from the
 * NotEnoughUpdates-REPO (MIT License, Moulberry), bundled as {@code assets/rngdropfx/shards.json}.
 *
 * <p>The settings decide which shards play an animation: the skill groups that are on, a lowest rarity,
 * and stat filters (Magic Find, Attack Speed, ...). With no filter chosen every shard of the groups that
 * are on counts.
 */
public final class Shards {
	public enum Rarity {
		COMMON(0xFFFFFF, DropTier.RARE),
		UNCOMMON(0x55FF55, DropTier.RARE),
		RARE(0x5555FF, DropTier.VERY_RARE),
		EPIC(0xAA00AA, DropTier.CRAZY_RARE),
		LEGENDARY(0xFFAA00, DropTier.PRAY_RNGESUS);

		private final int color;
		private final DropTier tier;

		Rarity(int color, DropTier tier) {
			this.color = color;
			this.tier = tier;
		}

		public int color() {
			return color;
		}

		/** How big the animation of a shard of this rarity is at least. */
		public DropTier tier() {
			return tier;
		}

		public String translationKey() {
			return "rngdropfx.shards.rarity." + name().toLowerCase(Locale.ROOT);
		}

		public static Rarity parse(String name, Rarity fallback) {
			if (name != null) {
				for (Rarity rarity : values()) {
					if (rarity.name().equalsIgnoreCase(name.trim())) {
						return rarity;
					}
				}
			}
			return fallback;
		}
	}

	/** The skill a shard's attribute belongs to, as the wiki groups them. */
	public enum Skill {
		COMBAT, MINING, FISHING, FORAGING, FARMING, HUNTING, TAMING, ENCHANTING, ALCHEMY, GLOBAL;

		public String translationKey() {
			return "rngdropfx.shards.skill." + name().toLowerCase(Locale.ROOT);
		}

		static Skill parse(String name) {
			for (Skill skill : values()) {
				if (skill.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return skill;
				}
			}
			return GLOBAL;
		}
	}

	/** Stat filters: a shard passes a filter if its attribute gives one of the filter's stats. */
	public enum Filter {
		MAGIC_FIND("magic find"),
		ATTACK_SPEED("attack speed", "bonus attack speed"),
		STRENGTH("strength"),
		DAMAGE("damage", "crit damage", "crit chance", "ferocity", "sweep", "true damage"),
		DEFENSE("defense", "true defense", "health", "vitality", "health regen"),
		SPEED("speed"),
		INTELLIGENCE("intelligence", "ability damage", "mana regen"),
		FORTUNE(),
		WISDOM(),
		FISHING("fishing speed", "double hook chance", "sea creature chance", "treasure chance", "trophy chance"),
		MINING("mining speed", "mining spread", "gemstone spread", "pristine", "pressure resistance", "cold resistance", "heat resistance"),
		HUNTING("tracking", "charm chance"),
		/** Attributes that give no stat of the groups above (abilities, cooldowns, ...). */
		OTHER();

		private final List<String> stats;

		Filter(String... stats) {
			this.stats = List.of(stats);
		}

		public String translationKey() {
			return "rngdropfx.shards.filter." + name().toLowerCase(Locale.ROOT);
		}

		/** True if this stat (lower case) belongs to the filter. */
		boolean takes(String stat) {
			return switch (this) {
				case FORTUNE -> stat.contains("fortune");
				case WISDOM -> stat.contains("wisdom");
				case OTHER -> false;
				default -> stats.contains(stat);
			};
		}

		public boolean matches(Shard shard) {
			if (this == OTHER) {
				for (String stat : shard.stats()) {
					for (Filter filter : values()) {
						if (filter != OTHER && filter.takes(stat)) {
							return false;
						}
					}
				}
				return true;
			}
			for (String stat : shard.stats()) {
				if (takes(stat)) {
					return true;
				}
			}
			return false;
		}

		public static Filter parse(String name) {
			for (Filter filter : values()) {
				if (filter.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return filter;
				}
			}
			return null;
		}
	}

	/** One shard; {@code name} as the game writes it ("Grove Shard"), {@code skin} the hash of its head texture or empty. */
	public record Shard(String name, String id, String skin, Rarity rarity, Skill skill, String family, String attribute, List<String> stats) {
	}

	private static List<Shard> all;
	private static Map<String, Shard> byKey;

	private Shards() {
	}

	/** Every shard, in the wiki's order (by rarity). */
	public static List<Shard> all() {
		load();
		return all;
	}

	/** The shard with this name ("Grove Shard", "2 Grove Shards", "§9Grove Shard"), or null; the word "Shard" must be there. */
	public static Shard find(String name) {
		if (name == null) {
			return null;
		}
		load();
		String cleaned = ItemNames.clean(name);
		cleaned = cleaned.replaceFirst("^[\\d,]+x?\\s+", "");
		String key = ItemNames.key(cleaned);
		if (key.endsWith("shards")) {
			key = key.substring(0, key.length() - 1);
		}
		// Only a name that says "Shard": a pet or mob with the same name as a shard is no shard.
		return key.endsWith("shard") ? byKey.get(key) : null;
	}

	/** True if the settings want an animation for this shard: its skill is on, it is rare enough and passes a chosen filter. */
	public static boolean wanted(RngConfig config, Shard shard) {
		if (shard == null) {
			return true;
		}
		if (!config.shardSkillEnabled(shard.skill())) {
			return false;
		}
		if (shard.rarity().ordinal() < config.shardMinRarityValue().ordinal()) {
			return false;
		}
		List<Filter> filters = config.shardFilterValues();
		if (filters.isEmpty()) {
			return true;
		}
		for (Filter filter : filters) {
			if (filter.matches(shard)) {
				return true;
			}
		}
		return false;
	}

	/** How many shards a skill group has. */
	public static int count(Skill skill) {
		int count = 0;
		for (Shard shard : all()) {
			if (shard.skill() == skill) {
				count++;
			}
		}
		return count;
	}

	private static synchronized void load() {
		if (all != null) {
			return;
		}
		List<Shard> list = new ArrayList<>();
		Map<String, Shard> keys = new HashMap<>();
		try (InputStream in = Shards.class.getResourceAsStream("/assets/rngdropfx/shards.json")) {
			if (in != null) {
				try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
					JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
					for (JsonElement element : root.getAsJsonArray("shards")) {
						JsonObject o = element.getAsJsonObject();
						List<String> stats = new ArrayList<>();
						JsonArray statArray = o.getAsJsonArray("stats");
						if (statArray != null) {
							for (JsonElement stat : statArray) {
								stats.add(stat.getAsString().toLowerCase(Locale.ROOT));
							}
						}
						Shard shard = new Shard(o.get("name").getAsString(), string(o, "id"), string(o, "skin"),
								Rarity.parse(string(o, "rarity"), Rarity.COMMON), Skill.parse(string(o, "skill")), string(o, "family"),
								string(o, "attribute"), List.copyOf(stats));
						list.add(shard);
						keys.putIfAbsent(ItemNames.key(shard.name()), shard);
					}
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the shard list", e);
		}
		byKey = keys;
		all = Collections.unmodifiableList(list);
	}

	private static String string(JsonObject object, String key) {
		JsonElement element = object.get(key);
		return element == null || element.isJsonNull() ? "" : element.getAsString();
	}
}
