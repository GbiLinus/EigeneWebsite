package dev.rngdropfx.items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Hypixel's public SkyBlock item list ({@value #ITEMS_URL}, no API key needed), used to find
 * the real item behind a name from chat. It is downloaded in the background, kept in
 * {@code config/rngdropfx/items.json} and refreshed every few days.
 */
public final class SkyblockItemIndex {
	static final String ITEMS_URL = "https://api.hypixel.net/v2/resources/skyblock/items";
	private static final Duration MAX_AGE = Duration.ofDays(3);

	public enum State {
		NOT_LOADED, LOADING, READY, FAILED
	}

	private static volatile Map<String, SkyblockItem> byName = Map.of();
	/** Every item by its SkyBlock ID; several items can share a name, never an ID. */
	private static volatile Map<String, SkyblockItem> byId = Map.of();
	private static volatile State state = State.NOT_LOADED;
	private static volatile int version;
	private static final long RETRY_NANOS = 120_000_000_000L;
	/** When to look again after a failure; 0 while no time is set. */
	private static long retryAt;

	private SkyblockItemIndex() {
	}

	static Path cacheDir() {
		return FabricLoader.getInstance().getConfigDir().resolve("rngdropfx");
	}

	private static Path cacheFile() {
		return cacheDir().resolve("items.json");
	}

	/** Loads the list from the cache and refreshes it from the internet if it is old. Returns at once. */
	public static synchronized void start() {
		if (state == State.LOADING) {
			return;
		}
		state = State.LOADING;
		boolean internet = RngConfig.get().internetAccess;
		Net.EXECUTOR.execute(() -> load(internet));
	}

	/** Once a tick: without the list (no internet when the game started) looks for it again now and then. */
	public static void tick() {
		if (state != State.FAILED || !RngConfig.get().internetAccess) {
			return;
		}
		long now = System.nanoTime();
		if (retryAt == 0L) {
			retryAt = now + RETRY_NANOS;
		} else if (now - retryAt >= 0L) {
			retryAt = 0L;
			start();
		}
	}

	private static void load(boolean internet) {
		Path file = cacheFile();
		boolean haveCache = false;
		boolean fresh = false;
		try {
			if (Files.isRegularFile(file)) {
				Map<String, SkyblockItem> ids = new HashMap<>();
				Map<String, SkyblockItem> cached = parseCache(Files.readString(file, StandardCharsets.UTF_8), ids);
				if (!cached.isEmpty()) {
					publish(cached, ids);
					haveCache = true;
					FileTime modified = Files.getLastModifiedTime(file);
					fresh = System.currentTimeMillis() - modified.toMillis() < MAX_AGE.toMillis();
					// Lists cached before categories and upgrades were kept are loaded again.
					fresh &= cached.values().stream().anyMatch(item -> !item.category().isEmpty());
					fresh &= cached.values().stream().anyMatch(item -> item.upgrades() != ItemUpgrades.NONE);
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Item cache {} could not be read, downloading again", file, e);
		}

		if (fresh || !internet) {
			state = haveCache ? State.READY : State.FAILED;
			return;
		}

		try {
			byte[] body = Net.get(ITEMS_URL);
			JsonObject root = JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
			if (!root.has("success") || !root.get("success").getAsBoolean() || !root.has("items")) {
				throw new IOException("The item list answered without items");
			}
			Map<String, SkyblockItem> items = new HashMap<>();
			Map<String, SkyblockItem> ids = new HashMap<>();
			JsonArray compact = new JsonArray();
			for (JsonElement element : root.getAsJsonArray("items")) {
				SkyblockItem item = fromApi(element.getAsJsonObject());
				if (item != null) {
					add(items, item);
					ids.put(item.id(), item);
					compact.add(toJson(item));
				}
			}
			if (items.isEmpty()) {
				throw new IOException("The item list was empty");
			}
			publish(items, ids);
			state = State.READY;
			haveCache = true;
			writeCache(file, compact.toString());
			RngDropFxClient.LOGGER.info("SkyBlock item list loaded: {} names", items.size());
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("SkyBlock item list could not be downloaded: {}", e.toString());
			state = haveCache ? State.READY : State.FAILED;
		}
	}

	private static void writeCache(Path file, String json) throws IOException {
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling("items.json.tmp");
		Files.writeString(temp, json, StandardCharsets.UTF_8);
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
	}

	private static void publish(Map<String, SkyblockItem> items, Map<String, SkyblockItem> ids) {
		byName = Map.copyOf(items);
		byId = Map.copyOf(ids);
		version++;
	}

	private static void add(Map<String, SkyblockItem> items, SkyblockItem item) {
		String key = ItemNames.key(item.name());
		if (key.isEmpty()) {
			return;
		}
		SkyblockItem existing = items.get(key);
		// Several items can share a name: the block itself goes before the builder's decoration, and then the one with a
		// texture of its own.
		int rank = existing == null ? 1 : rank(item) - rank(existing);
		if (rank > 0 || rank == 0 && existing.itemModel().isEmpty() && existing.skin().isEmpty()
				&& (!item.itemModel().isEmpty() || !item.skin().isEmpty())) {
			items.put(key, item);
		}
	}

	private static int rank(SkyblockItem item) {
		return item.id().equals(item.material()) ? 2 : item.id().startsWith("BUILDER_") ? 0 : 1;
	}

	private static SkyblockItem fromApi(JsonObject json) {
		String id = string(json, "id");
		String name = string(json, "name");
		if (id.isEmpty() || name.isEmpty()) {
			return null;
		}
		String skin = "";
		String signature = "";
		if (json.has("skin") && json.get("skin").isJsonObject()) {
			JsonObject skinJson = json.getAsJsonObject("skin");
			skin = string(skinJson, "value");
			signature = string(skinJson, "signature");
		}
		int color = -1;
		String colorText = string(json, "color");
		if (!colorText.isEmpty()) {
			String[] parts = colorText.split(",");
			if (parts.length == 3) {
				try {
					color = (Integer.parseInt(parts[0].trim()) & 0xFF) << 16 | (Integer.parseInt(parts[1].trim()) & 0xFF) << 8
							| (Integer.parseInt(parts[2].trim()) & 0xFF);
				} catch (NumberFormatException ignored) {
					color = -1;
				}
			}
		}
		return new SkyblockItem(id, ItemNames.clean(name), string(json, "material"), integer(json, "durability"),
				string(json, "item_model"), skin, signature, json.has("glowing") && bool(json, "glowing"), color, string(json, "category"),
				string(json, "tier"), ItemUpgrades.fromApi(json));
	}

	private static JsonObject toJson(SkyblockItem item) {
		JsonObject json = new JsonObject();
		json.addProperty("id", item.id());
		json.addProperty("name", item.name());
		json.addProperty("material", item.material());
		if (item.durability() != 0) {
			json.addProperty("durability", item.durability());
		}
		if (!item.itemModel().isEmpty()) {
			json.addProperty("item_model", item.itemModel());
		}
		if (!item.skin().isEmpty()) {
			json.addProperty("skin", item.skin());
		}
		if (!item.signature().isEmpty()) {
			json.addProperty("signature", item.signature());
		}
		if (item.glowing()) {
			json.addProperty("glowing", true);
		}
		if (item.color() >= 0) {
			json.addProperty("color", item.color());
		}
		if (!item.category().isEmpty()) {
			json.addProperty("category", item.category());
		}
		if (!item.tier().isEmpty()) {
			json.addProperty("tier", item.tier());
		}
		String upgrades = item.upgrades().pack();
		if (!upgrades.isEmpty()) {
			json.addProperty("upgrades", upgrades);
		}
		return json;
	}

	private static Map<String, SkyblockItem> parseCache(String text, Map<String, SkyblockItem> ids) {
		Map<String, SkyblockItem> items = new HashMap<>();
		try {
			for (JsonElement element : JsonParser.parseString(text).getAsJsonArray()) {
				JsonObject json = element.getAsJsonObject();
				int color = json.has("color") ? json.get("color").getAsInt() : -1;
				SkyblockItem item = new SkyblockItem(string(json, "id"), string(json, "name"), string(json, "material"),
						integer(json, "durability"), string(json, "item_model"), string(json, "skin"), string(json, "signature"),
						json.has("glowing") && bool(json, "glowing"), color, string(json, "category"), string(json, "tier"),
						ItemUpgrades.unpack(string(json, "upgrades")));
				if (!item.id().isEmpty()) {
					add(items, item);
					ids.put(item.id(), item);
				}
			}
		} catch (JsonParseException | IllegalStateException | UnsupportedOperationException | ClassCastException e) {
			return Map.of();
		}
		return items;
	}

	private static String string(JsonObject json, String key) {
		JsonElement element = json.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return "";
		}
		return element.getAsString();
	}

	private static int integer(JsonObject json, String key) {
		JsonElement element = json.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return 0;
		}
		try {
			return element.getAsInt();
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static boolean bool(JsonObject json, String key) {
		JsonElement element = json.get(key);
		return element != null && element.isJsonPrimitive() && element.getAsBoolean();
	}

	// ----- Lookup -----

	/**
	 * Items whose name contains every word of the query, those starting with it first, at most {@code limit};
	 * only items the filter accepts.
	 */
	public static java.util.List<SkyblockItem> search(String query, int limit, java.util.function.Predicate<SkyblockItem> filter) {
		java.util.List<SkyblockItem> result = new java.util.ArrayList<>();
		String lower = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
		if (lower.isEmpty()) {
			return result;
		}
		String[] words = lower.split("\\s+");
		java.util.List<SkyblockItem> starting = new java.util.ArrayList<>();
		java.util.List<SkyblockItem> containing = new java.util.ArrayList<>();
		for (SkyblockItem item : byName.values()) {
			String name = item.name().toLowerCase(java.util.Locale.ROOT);
			boolean all = true;
			for (String word : words) {
				if (!name.contains(word)) {
					all = false;
					break;
				}
			}
			if (!all || !filter.test(item)) {
				continue;
			}
			(name.startsWith(lower) ? starting : containing).add(item);
		}
		java.util.Comparator<SkyblockItem> byLength = java.util.Comparator.comparingInt((SkyblockItem item) -> item.name().length())
				.thenComparing(SkyblockItem::name);
		starting.sort(byLength);
		containing.sort(byLength);
		for (SkyblockItem item : starting) {
			if (result.size() < limit) {
				result.add(item);
			}
		}
		for (SkyblockItem item : containing) {
			if (result.size() < limit) {
				result.add(item);
			}
		}
		return result;
	}

	/** The item with this display name, or {@code null} if it is unknown or the list is not loaded yet. */
	public static SkyblockItem find(String displayName) {
		Map<String, SkyblockItem> items = byName;
		if (items.isEmpty()) {
			return null;
		}
		String key = ItemNames.key(displayName);
		if (key.isEmpty()) {
			return null;
		}
		SkyblockItem item = items.get(key);
		if (item == null) {
			// "Enchanted Book (Fortune IV)" -> "Enchanted Book"
			String cleaned = ItemNames.clean(displayName);
			int paren = cleaned.indexOf('(');
			if (paren > 0) {
				item = items.get(ItemNames.key(cleaned.substring(0, paren)));
			}
		}
		return item;
	}

	/** The item with this SkyBlock ID ("DIVAN_DRILL"), or {@code null}. */
	public static SkyblockItem byId(String id) {
		return id == null ? null : byId.get(id);
	}

	/** Takes over a list as if it had been downloaded; for tests. */
	public static void useForTest(java.util.Collection<SkyblockItem> list) {
		Map<String, SkyblockItem> items = new HashMap<>();
		Map<String, SkyblockItem> ids = new HashMap<>();
		for (SkyblockItem item : list) {
			add(items, item);
			ids.put(item.id(), item);
		}
		publish(items, ids);
		state = State.READY;
	}

	public static State state() {
		return state;
	}

	public static int size() {
		return byName.size();
	}

	/** Changes whenever a new list was loaded, so caches built from the old one can be dropped. */
	public static int version() {
		return version;
	}

	/** Deletes the cached list and downloads it again. */
	public static synchronized void refresh() {
		try {
			Files.deleteIfExists(cacheFile());
		} catch (IOException e) {
			RngDropFxClient.LOGGER.warn("Could not delete the item cache", e);
		}
		state = State.NOT_LOADED;
		start();
	}
}
