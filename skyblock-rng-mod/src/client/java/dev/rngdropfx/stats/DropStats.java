package dev.rngdropfx.stats;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemNames;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Counts detected drops, for this session and in total, and keeps the latest ones.
 * Stored as {@code config/rngdropfx-stats.json}.
 */
public final class DropStats {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String FILE_NAME = "rngdropfx-stats.json";
	private static final int HISTORY_SIZE = 50;

	/** One remembered drop. */
	public static final class Entry {
		public long time;
		public String tier;
		public String category;
		public String item;
		public int color;
	}

	/** What is written to disk. */
	private static final class Data {
		int total;
		Map<String, Integer> byCategory = new LinkedHashMap<>();
		Map<String, Integer> byTier = new LinkedHashMap<>();
		List<Entry> history = new ArrayList<>();
		/** How often each item dropped, by {@link ItemNames#key}; null in files from before 6.0, see {@link #items()}. */
		Map<String, Integer> byItem;
	}

	private static Data data = new Data();
	private static int sessionTotal;
	private static final Map<DropCategory, Integer> SESSION_BY_CATEGORY = new LinkedHashMap<>();

	private DropStats() {
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	public static void load() {
		Path path = path();
		if (!Files.exists(path)) {
			data = new Data();
			return;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			Data loaded = GSON.fromJson(reader, Data.class);
			data = loaded == null ? new Data() : loaded;
		} catch (IOException | JsonParseException e) {
			RngDropFxClient.LOGGER.error("Could not read {}, starting with empty statistics", path, e);
			data = new Data();
		}
		if (data.byCategory == null) {
			data.byCategory = new LinkedHashMap<>();
		}
		if (data.byTier == null) {
			data.byTier = new LinkedHashMap<>();
		}
		if (data.history == null) {
			data.history = new ArrayList<>();
		}
		data.history.removeIf(entry -> entry == null);
	}

	/** Saves on the writer's thread: a drop never waits for the disk. */
	private static void save() {
		// Only the copy is made here; what is in the history does not change any more.
		Data copy = new Data();
		copy.total = data.total;
		copy.byCategory = new LinkedHashMap<>(data.byCategory);
		copy.byTier = new LinkedHashMap<>(data.byTier);
		copy.byItem = data.byItem == null ? null : new TreeMap<>(data.byItem);
		copy.history = new ArrayList<>(data.history);
		dev.rngdropfx.config.BackgroundWriter.write(path(), () -> GSON.toJson(copy));
	}

	/**
	 * Counts a drop.
	 *
	 * @return how often this item has dropped (all sessions), including this one: the number its animation shows
	 */
	public static int record(DropEvent event) {
		// Before the album gets this drop: a file from before 6.0 is counted from the album.
		int number = next(event);
		items().put(ItemNames.key(event.itemName()), number);
		sessionTotal++;
		SESSION_BY_CATEGORY.merge(event.category(), 1, Integer::sum);

		data.total++;
		data.byCategory.merge(event.category().name(), 1, Integer::sum);
		data.byTier.merge(event.tier().name(), 1, Integer::sum);

		Entry entry = new Entry();
		entry.time = System.currentTimeMillis();
		entry.tier = event.tier().name();
		entry.category = event.category().name();
		entry.item = event.itemName();
		entry.color = event.itemColor();
		data.history.add(0, entry);
		while (data.history.size() > HISTORY_SIZE) {
			data.history.remove(data.history.size() - 1);
		}
		save();
		return number;
	}

	/** The number the next drop of this item gets: 1 if it never dropped. */
	public static int next(DropEvent event) {
		return items().getOrDefault(ItemNames.key(event.itemName()), 0) + 1;
	}

	/** Finds that were taken out of the album no longer count for their item. */
	static void forget(String key, int finds) {
		if (data.byItem != null && data.byItem.containsKey(key)) {
			data.byItem.computeIfPresent(key, (item, count) -> count > finds ? count - finds : null);
			save();
		}
	}

	/** The drops of each item. Files from before 6.0 only knew the sum: there the album says what dropped how often. */
	private static Map<String, Integer> items() {
		if (data.byItem == null) {
			List<String> album = Trophies.all().stream().filter(trophy -> !trophy.manual).map(trophy -> trophy.item).toList();
			data.byItem = countItems(album.isEmpty() ? data.history.stream().map(entry -> entry.item).toList() : album);
		}
		return data.byItem;
	}

	/** How often each item is in the list, by its key. */
	static Map<String, Integer> countItems(List<String> names) {
		Map<String, Integer> counts = new TreeMap<>();
		for (String name : names) {
			if (name != null) {
				counts.merge(ItemNames.key(name), 1, Integer::sum);
			}
		}
		return counts;
	}

	public static void reset() {
		data = new Data();
		data.byItem = new TreeMap<>();
		sessionTotal = 0;
		SESSION_BY_CATEGORY.clear();
		save();
	}

	public static int sessionTotal() {
		return sessionTotal;
	}

	public static int sessionCount(DropCategory category) {
		return SESSION_BY_CATEGORY.getOrDefault(category, 0);
	}

	public static int total() {
		return data.total;
	}

	public static int totalCount(DropCategory category) {
		return data.byCategory.getOrDefault(category.name(), 0);
	}

	public static int totalCount(DropTier tier) {
		return data.byTier.getOrDefault(tier.name(), 0);
	}

	/** Newest first. */
	public static List<Entry> history() {
		return List.copyOf(data.history);
	}
}
