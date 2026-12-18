package dev.rngdropfx.stats;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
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

	private static void save() {
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			RngDropFxClient.LOGGER.error("Could not save {}", path, e);
		}
	}

	/**
	 * Counts a drop.
	 *
	 * @return how many drops were counted this session, including this one
	 */
	public static int record(DropEvent event) {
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
		return sessionTotal;
	}

	public static void reset() {
		data = new Data();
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
