package dev.rngdropfx.stats;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import dev.rngdropfx.config.KeptFile;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemNames;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The trophy cabinet: every celebrated drop with its tier, area, the price it had and, if one was
 * recorded, the clip of the moment. Stored as {@code config/rngdropfx-trophies.json}; the clips
 * themselves are files in the clip folder.
 */
public final class Trophies {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String FILE_NAME = "rngdropfx-trophies.json";
	/**
	 * The cabinet keeps this many trophies one by one. Of those over it, the oldest without a clip are counted at a newer
	 * find of the same item (see {@link Trophy#more}); the last find of an item always stays.
	 */
	public static final int MAX = 500;

	/** One trophy. */
	public static final class Trophy implements Cloneable {
		public String id;
		public long time;
		public String item;
		public String tier;
		public String category;
		public int color;
		public int dropNumber;
		/** Name and pet rarity the price is looked up by. */
		public String priceName;
		public String priceRarity;
		/** Coins the drop was worth, or -1 while unknown. */
		public long coins = -1L;
		/** "BAZAAR" or "AUCTION". */
		public String market;
		/** File name of the clip in the clip folder, or null. */
		public String clip;
		public float clipSeconds;
		public boolean clipMic;
		public long clipBytes;
		/** A clip saved by hand, without a drop. */
		public boolean manual;
		/** Older finds of this item that are no longer kept one by one: how many, the first of them, what they were worth, the best of them. */
		public int more;
		public long moreFirst;
		public long moreCoins;
		public long moreBest;
		public String moreTier;

		/** How many finds this trophy stands for. */
		public int finds() {
			return 1 + Math.max(0, more);
		}

		/** Counts an older find of the same item here, with all it stands for itself. */
		void takeIn(Trophy older) {
			more = Math.max(0, more) + older.finds();
			long first = older.more > 0 && older.moreFirst > 0L ? Math.min(older.time, older.moreFirst) : older.time;
			moreFirst = moreFirst > 0L ? Math.min(moreFirst, first) : first;
			moreCoins += Math.max(0L, older.coins) + older.moreCoins;
			moreBest = Math.max(moreBest, Math.max(older.coins, older.moreBest));
			DropTier best = DropTier.parse(moreTier, DropTier.RARE);
			for (String name : new String[] {older.tier, older.moreTier}) {
				DropTier tier = DropTier.parse(name, DropTier.RARE);
				best = tier.compareTo(best) > 0 ? tier : best;
			}
			moreTier = best.name();
		}

		public boolean hasClip() {
			return clip != null && !clip.isEmpty();
		}

		private Trophy copy() {
			try {
				return (Trophy) clone();
			} catch (CloneNotSupportedException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	private static final class Data {
		List<Trophy> trophies = new ArrayList<>();
	}

	private static Data data = new Data();
	private static boolean loaded;
	private static int version;

	private Trophies() {
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	public static synchronized void load() {
		loaded = true;
		Data read = KeptFile.read(path(), reader -> GSON.fromJson(reader, Data.class)).value();
		data = read == null ? new Data() : read;
		if (data.trophies == null) {
			data.trophies = new ArrayList<>();
		}
		data.trophies.removeIf(trophy -> trophy == null || trophy.id == null);
	}

	private static void ensureLoaded() {
		if (!loaded) {
			load();
		}
	}

	/** Saves on the writer's thread: a drop never waits for the disk. */
	public static synchronized void save() {
		ensureLoaded();
		version++;
		// The text of an album with hundreds of finds takes longer than a frame has: only the copy is made here.
		Data copy = new Data();
		copy.trophies = new ArrayList<>(data.trophies.size());
		for (Trophy trophy : data.trophies) {
			copy.trophies.add(trophy.copy());
		}
		dev.rngdropfx.config.BackgroundWriter.write(path(), () -> GSON.toJson(copy));
	}

	/** Puts a drop into the cabinet. */
	public static synchronized Trophy record(DropEvent event, int dropNumber, String priceName, String priceRarity) {
		ensureLoaded();
		Trophy trophy = new Trophy();
		trophy.id = UUID.randomUUID().toString();
		trophy.time = System.currentTimeMillis();
		trophy.item = event.itemName();
		trophy.tier = event.tier().name();
		trophy.category = event.category().name();
		trophy.color = event.itemColor();
		trophy.dropNumber = dropNumber;
		trophy.priceName = priceName;
		trophy.priceRarity = priceRarity;
		add(trophy);
		return trophy;
	}

	/** A clip saved by hand. */
	public static synchronized Trophy recordManual(String label) {
		ensureLoaded();
		Trophy trophy = new Trophy();
		trophy.id = UUID.randomUUID().toString();
		trophy.time = System.currentTimeMillis();
		trophy.item = label;
		trophy.tier = "RARE";
		trophy.category = "GENERAL";
		trophy.color = 0xFFFFFF;
		trophy.manual = true;
		add(trophy);
		return trophy;
	}

	private static void add(Trophy trophy) {
		data.trophies.add(0, trophy);
		shorten(data.trophies, MAX);
		save();
	}

	/** Brings the list (newest first) down to {@code most}, without losing a find or a clip. */
	static void shorten(List<Trophy> trophies, int most) {
		if (trophies.size() <= most) {
			return;
		}
		Map<String, Trophy> newest = new HashMap<>();
		for (Trophy trophy : trophies) {
			if (!trophy.manual) {
				newest.putIfAbsent(place(trophy), trophy);
			}
		}
		for (int i = trophies.size() - 1; i >= 0 && trophies.size() > most; i--) {
			Trophy old = trophies.get(i);
			if (old.hasClip()) {
				continue;
			}
			Trophy into = old.manual ? null : newest.get(place(old));
			if (into == old) {
				// The only find of this item: without it the sticker would be gone.
				continue;
			}
			if (into != null) {
				into.takeIn(old);
			}
			trophies.remove(i);
		}
	}

	/** Finds with the same place are on the same sticker of the album. */
	private static String place(Trophy trophy) {
		return ItemNames.key(trophy.item) + "|" + trophy.category;
	}

	/** How often each item was found, by its key. */
	static synchronized Map<String, Integer> counts() {
		ensureLoaded();
		Map<String, Integer> counts = new TreeMap<>();
		for (Trophy trophy : data.trophies) {
			if (!trophy.manual && trophy.item != null) {
				counts.merge(ItemNames.key(trophy.item), trophy.finds(), Integer::sum);
			}
		}
		return counts;
	}

	/** Links a saved clip to the trophies it shows. */
	public static synchronized void attachClip(Collection<String> ids, String file, float seconds, boolean mic, long bytes) {
		ensureLoaded();
		for (Trophy trophy : data.trophies) {
			if (ids.contains(trophy.id)) {
				trophy.clip = file;
				trophy.clipSeconds = seconds;
				trophy.clipMic = mic;
				trophy.clipBytes = bytes;
			}
		}
		save();
	}

	/** Takes out entries that stand only for a clip saved by hand, if there is none after all. */
	public static synchronized void forgetEmpty(Collection<String> ids) {
		ensureLoaded();
		if (data.trophies.removeIf(trophy -> trophy.manual && !trophy.hasClip() && ids.contains(trophy.id))) {
			save();
		}
	}

	/** A clip file nobody knew comes back as one saved by hand: whether it was a drop is not known any more. */
	public static synchronized void adoptClip(String name, long time, String file, float seconds, boolean mic, long bytes) {
		ensureLoaded();
		Trophy trophy = new Trophy();
		trophy.id = UUID.randomUUID().toString();
		trophy.time = time;
		trophy.item = name;
		trophy.tier = "RARE";
		trophy.category = "GENERAL";
		trophy.color = 0xFFFFFF;
		trophy.manual = true;
		trophy.clip = file;
		trophy.clipSeconds = seconds;
		trophy.clipMic = mic;
		trophy.clipBytes = bytes;
		int at = 0;
		while (at < data.trophies.size() && data.trophies.get(at).time > time) {
			at++;
		}
		data.trophies.add(at, trophy);
		save();
	}

	/** Forgets the clip of every trophy that shows this file; the trophies stay. */
	public static synchronized void detachClip(String file) {
		ensureLoaded();
		boolean changed = false;
		for (Trophy trophy : data.trophies) {
			if (file.equals(trophy.clip)) {
				trophy.clip = null;
				trophy.clipSeconds = 0.0F;
				trophy.clipBytes = 0L;
				trophy.clipMic = false;
				changed = true;
			}
		}
		if (changed) {
			save();
		}
	}

	/** Takes a trophy out of the cabinet. */
	public static synchronized void remove(String id) {
		ensureLoaded();
		if (data.trophies.removeIf(trophy -> trophy.id.equals(id))) {
			save();
		}
	}

	/**
	 * Takes every find of an item (by {@link dev.rngdropfx.items.ItemNames#key}) out of the album. A find with
	 * a clip keeps the clip: it stays under the clips as one saved by hand, so nothing is deleted.
	 *
	 * @return how many finds were taken out
	 */
	public static synchronized int removeItem(String key) {
		return removeItem(key, Long.MAX_VALUE);
	}

	/** As {@link #removeItem(String)}, but only finds from before {@code before} (milliseconds since 1970). */
	public static synchronized int removeItem(String key, long before) {
		ensureLoaded();
		if (key == null || key.isEmpty()) {
			return 0;
		}
		int removed = 0;
		java.util.Iterator<Trophy> iterator = data.trophies.iterator();
		while (iterator.hasNext()) {
			Trophy trophy = iterator.next();
			if (trophy.manual || trophy.item == null || trophy.time >= before || !key.equals(dev.rngdropfx.items.ItemNames.key(trophy.item))) {
				continue;
			}
			removed += trophy.finds();
			if (trophy.hasClip()) {
				trophy.manual = true;
				trophy.more = 0;
				trophy.moreCoins = 0L;
			} else {
				iterator.remove();
			}
		}
		if (removed > 0) {
			save();
			DropStats.forget(key, removed);
		}
		return removed;
	}

	/** Remembers the price once it is known. */
	public static synchronized void setPrice(String id, long coins, String market) {
		ensureLoaded();
		for (Trophy trophy : data.trophies) {
			if (trophy.id.equals(id)) {
				trophy.coins = coins;
				trophy.market = market;
				save();
				return;
			}
		}
	}

	/** Goes up with every change, so the cabinet knows when to look again. */
	public static synchronized int version() {
		ensureLoaded();
		return version;
	}

	/** All trophies, newest first. */
	public static synchronized List<Trophy> all() {
		ensureLoaded();
		return new ArrayList<>(data.trophies);
	}

	public static synchronized Trophy find(String id) {
		ensureLoaded();
		for (Trophy trophy : data.trophies) {
			if (trophy.id.equals(id)) {
				return trophy;
			}
		}
		return null;
	}

	/** File names of all clips the cabinet knows. */
	public static synchronized List<String> clipFiles() {
		ensureLoaded();
		List<String> files = new ArrayList<>();
		for (Trophy trophy : data.trophies) {
			if (trophy.hasClip() && !files.contains(trophy.clip)) {
				files.add(trophy.clip);
			}
		}
		return files;
	}

	/** What all trophies with a known price are worth together. */
	public static synchronized long totalCoins() {
		ensureLoaded();
		long total = 0L;
		for (Trophy trophy : data.trophies) {
			if (!trophy.manual) {
				total += Math.max(0L, trophy.coins) + trophy.moreCoins;
			}
		}
		return total;
	}
}
