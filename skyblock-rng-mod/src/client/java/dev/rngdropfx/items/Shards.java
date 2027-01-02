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
 * its attribute, what the attribute does and how to get the shard. The list is the Hypixel SkyBlock Wiki's
 * (hypixelskyblock.minecraft.wiki, Attributes/List, December 2026), the head textures are from the
 * NotEnoughUpdates-REPO (MIT License, Moulberry), bundled as {@code assets/rngdropfx/shards.json}.
 *
 * <p>It is a book to look things up in (the Shards tab). A shard drop plays an animation only while the
 * Shards category is on (it is off by default) and the shard is at least the chosen rarity.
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
		COMBAT(0xFF5D5D), MINING(0x55D7E8), FISHING(0x5C8DFF), FORAGING(0x5CD65C), FARMING(0xF2D24B), HUNTING(0xFF9A3C), TAMING(0xFF7FC8),
		ENCHANTING(0xB574FF), ALCHEMY(0xE05CE0), GLOBAL(0xC8CEDC);

		private final int color;

		Skill(int color) {
			this.color = color;
		}

		/** The colour of the skill's chip in the Shards tab. */
		public int color() {
			return color;
		}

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
		MAGIC_FIND(0x55FFFF, "magic find"),
		ATTACK_SPEED(0xFFE55C, "attack speed", "bonus attack speed"),
		STRENGTH(0xFF5555, "strength"),
		DAMAGE(0xFF7A5C, "damage", "crit damage", "crit chance", "ferocity", "sweep", "true damage"),
		DEFENSE(0x6EE06E, "defense", "true defense", "health", "vitality", "health regen"),
		SPEED(0xF0F0F0, "speed"),
		INTELLIGENCE(0x6FB8FF, "intelligence", "ability damage", "mana regen"),
		FORTUNE(0xFFB84D),
		WISDOM(0x4DE0D0),
		FISHING(0x5C8DFF, "fishing speed", "double hook chance", "sea creature chance", "treasure chance", "trophy chance"),
		MINING(0x55D7E8, "mining speed", "mining spread", "gemstone spread", "pristine", "pressure resistance", "cold resistance", "heat resistance"),
		HUNTING(0xFF9A3C, "tracking", "charm chance"),
		/** Attributes that give no stat of the groups above (abilities, cooldowns, ...). */
		OTHER(0x9AA3B8);

		private final int color;
		private final List<String> stats;

		Filter(int color, String... stats) {
			this.color = color;
			this.stats = List.of(stats);
		}

		/** The colour of the filter's chip in the Shards tab. */
		public int color() {
			return color;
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

	/**
	 * One shard; {@code name} as the game writes it ("Grove Shard"), {@code skin} the hash of its head texture or
	 * empty, {@code effect} what its attribute does ("Grants +2–20 Health"), {@code sources} the ways to get it.
	 */
	public record Shard(String name, String id, String skin, Rarity rarity, Skill skill, String family, String attribute, List<String> stats,
			String effect, List<String> sources) {
		/** True if every word of the search (lower case) is in the name, attribute, family, stats, effect or sources. */
		public boolean matches(String search) {
			if (search == null || search.isBlank()) {
				return true;
			}
			String text = searchText(this);
			for (String word : WHITESPACE.split(search.toLowerCase(Locale.ROOT).trim())) {
				if (!text.contains(word)) {
					return false;
				}
			}
			return true;
		}
	}

	private static final java.util.regex.Pattern WHITESPACE = java.util.regex.Pattern.compile("\\s+");
	private static final java.util.regex.Pattern LEADING_COUNT = java.util.regex.Pattern.compile("^[\\d,]+x?\\s+");
	private static List<Shard> all;
	private static Map<String, Shard> byKey;
	private static Map<Skill, Integer> counts;
	/** The lower-case text a search looks through, made once per shard. */
	private static final Map<String, String> SEARCH_TEXT = new java.util.concurrent.ConcurrentHashMap<>();

	private static String searchText(Shard shard) {
		return SEARCH_TEXT.computeIfAbsent(shard.id() + "|" + shard.name(), key -> (shard.name() + " " + shard.attribute() + " " + shard.family()
				+ " " + String.join(" ", shard.stats()) + " " + shard.effect() + " " + String.join(" ", shard.sources())).toLowerCase(Locale.ROOT));
	}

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
		cleaned = LEADING_COUNT.matcher(cleaned).replaceFirst("");
		String key = ItemNames.key(cleaned);
		if (key.endsWith("shards")) {
			key = key.substring(0, key.length() - 1);
		}
		// Only a name that says "Shard": a pet or mob with the same name as a shard is no shard.
		return key.endsWith("shard") ? byKey.get(key) : null;
	}

	/** True if the shard is rare enough for an animation (the Shards category itself is checked with the others). */
	public static boolean wanted(RngConfig config, Shard shard) {
		return shard == null || shard.rarity().ordinal() >= config.shardMinRarityValue().ordinal();
	}

	/** How many shards a skill group has. */
	public static int count(Skill skill) {
		load();
		return counts.getOrDefault(skill, 0);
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
						List<String> sources = new ArrayList<>();
						JsonArray sourceArray = o.getAsJsonArray("sources");
						if (sourceArray != null) {
							for (JsonElement source : sourceArray) {
								sources.add(source.getAsString());
							}
						}
						Shard shard = new Shard(o.get("name").getAsString(), string(o, "id"), string(o, "skin"),
								Rarity.parse(string(o, "rarity"), Rarity.COMMON), Skill.parse(string(o, "skill")), string(o, "family"),
								string(o, "attribute"), List.copyOf(stats), string(o, "effect"), List.copyOf(sources));
						list.add(shard);
						keys.putIfAbsent(ItemNames.key(shard.name()), shard);
					}
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the shard list", e);
		}
		Map<Skill, Integer> skillCounts = new java.util.EnumMap<>(Skill.class);
		for (Shard shard : list) {
			skillCounts.merge(shard.skill(), 1, Integer::sum);
		}
		counts = skillCounts;
		byKey = keys;
		all = Collections.unmodifiableList(list);
	}

	private static String string(JsonObject object, String key) {
		JsonElement element = object.get(key);
		return element == null || element.isJsonNull() ? "" : element.getAsString();
	}
}
