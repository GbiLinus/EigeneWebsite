package dev.rngdropfx.stats;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.detect.ItemDatabase;
import dev.rngdropfx.items.ItemNames;

/**
 * The trophy cabinet as a sticker album: one page per area or event (Revenant Horror, Dungeons, Fishing,
 * ...), each with a numbered place for every drop the mod knows there, from the commonest to the rarest.
 * A drop fills its place once; every further find of the same item only counts up ("×3"), so repeated
 * drops sit under their event instead of filling a long list. Drops the list does not know (a dye, an
 * item from somewhere else) are extra stickers on the page of the area they came from. Clips saved by
 * hand are not in the album.
 */
public final class Album {
	/** A numbered place on a page: the item it is for and the tier it is known as. */
	public record Sticker(int number, String name, String key, DropTier tier) {
	}

	/** Every find of one item: how often, first and last time, the best price, the best tier, a clip. */
	public record Found(String item, String key, int count, long first, long last, long bestCoins, DropTier bestTier, int color,
			Trophies.Trophy newestClip, Trophies.Trophy newest) {
	}

	/** One page: the area, its places, what is found (by item key) and the extra stickers. */
	public record Page(DropCategory category, List<Sticker> stickers, Map<String, Found> found, List<Found> extras) {
		/** How many places are filled. */
		public int collected() {
			int filled = 0;
			for (Sticker sticker : stickers) {
				if (found.containsKey(sticker.key())) {
					filled++;
				}
			}
			return filled;
		}

		public int total() {
			return stickers.size();
		}

		/** Every place filled (a page without places is never complete). */
		public boolean complete() {
			return !stickers.isEmpty() && collected() == stickers.size();
		}

		/** All finds on this page, places and extras: how many drops in all. */
		public int drops() {
			int drops = 0;
			for (Found item : found.values()) {
				drops += item.count();
			}
			for (Found item : extras) {
				drops += item.count();
			}
			return drops;
		}
	}

	private Album() {
	}

	/** The places of every area, in the order of the drop list; areas without a known drop have none. */
	static Map<DropCategory, List<Sticker>> stickers() {
		Map<DropCategory, List<Sticker>> all = new EnumMap<>(DropCategory.class);
		for (DropCategory category : DropCategory.values()) {
			List<Sticker> stickers = new ArrayList<>();
			java.util.Set<String> seen = new java.util.HashSet<>();
			for (ItemDatabase.Entry entry : ItemDatabase.inCategory(category)) {
				String label = entry.label();
				if (label == null || ItemDatabase.isNeverDropped(label)) {
					continue;
				}
				String key = ItemNames.key(label);
				if (key.isEmpty() || !seen.add(key)) {
					continue;
				}
				stickers.add(new Sticker(stickers.size() + 1, label, key, entry.minTier()));
			}
			all.put(category, Collections.unmodifiableList(stickers));
		}
		return all;
	}

	private static Map<DropCategory, List<Sticker>> stickerCache;

	private static synchronized Map<DropCategory, List<Sticker>> cachedStickers() {
		if (stickerCache == null) {
			stickerCache = stickers();
		}
		return stickerCache;
	}

	/** The page an item is filed on: its area in the drop list, else the area it dropped in. */
	static DropCategory pageOf(String item, String recordedCategory) {
		ItemDatabase.Entry entry = ItemDatabase.find(item);
		if (entry != null && entry.category() != null) {
			return entry.category();
		}
		DropCategory recorded = DropCategory.parse(recordedCategory == null ? "" : recordedCategory, null);
		return recorded == null ? DropCategory.GENERAL : recorded;
	}

	/**
	 * The album for these trophies (newest first, as the cabinet keeps them). Pages without places and
	 * without finds are left out.
	 */
	public static List<Page> build(List<Trophies.Trophy> trophies) {
		Map<DropCategory, List<Sticker>> stickers = cachedStickers();
		Map<DropCategory, Map<String, Builder>> finds = new EnumMap<>(DropCategory.class);
		// Oldest first, so "first" and "newest" come out right whatever the order of the list.
		List<Trophies.Trophy> ordered = new ArrayList<>(trophies);
		ordered.sort((a, b) -> Long.compare(a.time, b.time));
		for (Trophies.Trophy trophy : ordered) {
			if (trophy == null || trophy.manual || trophy.item == null || trophy.item.isBlank()) {
				continue;
			}
			String key = ItemNames.key(trophy.item);
			if (key.isEmpty()) {
				continue;
			}
			DropCategory page = pageOf(trophy.item, trophy.category);
			finds.computeIfAbsent(page, ignored -> new LinkedHashMap<>()).computeIfAbsent(key, ignored -> new Builder(trophy.item, key)).add(trophy);
		}
		List<Page> pages = new ArrayList<>();
		for (DropCategory category : DropCategory.values()) {
			List<Sticker> places = stickers.getOrDefault(category, List.of());
			Map<String, Builder> pageFinds = finds.getOrDefault(category, Map.of());
			if (places.isEmpty() && pageFinds.isEmpty()) {
				continue;
			}
			java.util.Set<String> placeKeys = new java.util.HashSet<>();
			for (Sticker sticker : places) {
				placeKeys.add(sticker.key());
			}
			Map<String, Found> found = new LinkedHashMap<>();
			List<Found> extras = new ArrayList<>();
			for (Builder builder : pageFinds.values()) {
				Found item = builder.build();
				if (placeKeys.contains(item.key())) {
					found.put(item.key(), item);
				} else {
					extras.add(item);
				}
			}
			// Extras: the rarest first, then the most found.
			extras.sort((a, b) -> a.bestTier() != b.bestTier() ? b.bestTier().compareTo(a.bestTier()) : Integer.compare(b.count(), a.count()));
			pages.add(new Page(category, places, Collections.unmodifiableMap(found), Collections.unmodifiableList(extras)));
		}
		return pages;
	}

	/** Places filled and places in all, over every page. */
	public static int[] progress(List<Page> pages) {
		int collected = 0;
		int total = 0;
		for (Page page : pages) {
			collected += page.collected();
			total += page.total();
		}
		return new int[] {collected, total};
	}

	/** Collects the finds of one item. */
	private static final class Builder {
		private final String item;
		private final String key;
		private int count;
		private long first = Long.MAX_VALUE;
		private long last;
		private long bestCoins = -1L;
		private DropTier bestTier = DropTier.RARE;
		private int color;
		private Trophies.Trophy newestClip;
		private Trophies.Trophy newest;

		Builder(String item, String key) {
			this.item = item;
			this.key = key;
		}

		void add(Trophies.Trophy trophy) {
			count += trophy.finds();
			first = Math.min(first, trophy.more > 0 && trophy.moreFirst > 0L ? Math.min(trophy.time, trophy.moreFirst) : trophy.time);
			if (trophy.time >= last) {
				last = trophy.time;
				newest = trophy;
				if (trophy.color != 0) {
					color = trophy.color & 0xFFFFFF;
				}
			}
			bestCoins = Math.max(bestCoins, trophy.more > 0 ? Math.max(trophy.coins, trophy.moreBest) : trophy.coins);
			for (String name : new String[] {trophy.tier, trophy.moreTier}) {
				DropTier tier = DropTier.parse(name, DropTier.RARE);
				if (tier.compareTo(bestTier) > 0) {
					bestTier = tier;
				}
			}
			if (trophy.hasClip() && (newestClip == null || trophy.time >= newestClip.time)) {
				newestClip = trophy;
			}
		}

		Found build() {
			return new Found(newest == null ? item : newest.item, key, count, first == Long.MAX_VALUE ? 0L : first, last, bestCoins, bestTier, color,
					newestClip, newest);
		}
	}
}
