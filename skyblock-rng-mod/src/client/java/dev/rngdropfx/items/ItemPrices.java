package dev.rngdropfx.items;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;

/**
 * What a drop is worth, from public price lists that need no API key:
 *
 * <ul>
 *   <li>Items sold on the Bazaar: the price to buy one instantly, from Hypixel's Bazaar list
 *       ({@value #BAZAAR_URL}). The whole list is loaded at most every ten minutes.</li>
 *   <li>Everything else: the lowest Buy It Now offer on the Auction House, from SkyCofl
 *       ({@code sky.coflnet.com}).</li>
 * </ul>
 *
 * <p>Nothing here waits for the internet: {@link #lookup} answers at once from what is known and
 * starts loading what is missing in the background. Only item IDs are sent, never anything about
 * the player.
 */
public final class ItemPrices {
	static final String BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";
	private static final String BIN_URL = "https://sky.coflnet.com/api/item/price/%s/bin";
	/** SkyCofl's search, to find a rune's tag: runes have their own, e.g. RUNE_ZOMBIE_SLAYER for the Pestilence Rune. */
	private static final String SEARCH_URL = "https://sky.coflnet.com/api/search/%s";
	/** The filters an item has on SkyCofl; a rune's level is one, e.g. "PestilenceRune". */
	private static final String FILTER_URL = "https://sky.coflnet.com/api/filter/options?itemTag=%s";
	/** "Pestilence Rune I", "◆ Snake Rune III". */
	private static final Pattern RUNE = Pattern.compile("^(?:◆\\s*)?(.+? Rune) ([IVX]+)$", Pattern.CASE_INSENSITIVE);
	/** Prices older than this are loaded again. */
	private static final long MAX_AGE_MS = 10L * 60L * 1000L;
	/** After a failed download, wait this long before trying again. */
	private static final long RETRY_MS = 2L * 60L * 1000L;

	private static final Pattern ROMAN = Pattern.compile("^(.+?) ([IVX]+)$");
	private static final Pattern BOOK = Pattern.compile("^Enchanted Book \\((.+)\\)$", Pattern.CASE_INSENSITIVE);
	/** Rewards that are no items and are never sold: powders, experience and the Heart of the Mountain's crystals. */
	private static final Pattern NOT_SOLD = Pattern.compile("^(?:.*\\b(?:powder|exp|experience|xp)"
			+ "|(?:jade|amber|amethyst|sapphire|topaz|ruby|jasper|opal|onyx|aquamarine|citrine|peridot) crystal)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern LEADING_COUNT = Pattern.compile("^\\+?([\\d,]+) ?x\\s+", Pattern.CASE_INSENSITIVE);
	private static final Pattern TRAILING_COUNT = Pattern.compile("\\s+(?:x ?([\\d,]+)|\\(x?([\\d,]+)\\))$", Pattern.CASE_INSENSITIVE);

	/** Where the price comes from. */
	public enum Market {
		BAZAAR, AUCTION
	}

	/** What is known about a price. */
	public enum State {
		/** Prices are switched off, or the mod may not use the internet. */
		OFF,
		/** Not known yet; it is being loaded. */
		LOADING,
		/** Known: see the coins. */
		KNOWN,
		/** Neither market has it. */
		NONE
	}

	/**
	 * @param coins  what the whole drop is worth (the price of one times the count), if {@link State#KNOWN}
	 * @param market where the price comes from, if known
	 */
	public record Lookup(State state, long coins, Market market) {
		static final Lookup OFF = new Lookup(State.OFF, 0L, null);
		static final Lookup LOADING = new Lookup(State.LOADING, 0L, null);
		static final Lookup NONE = new Lookup(State.NONE, 0L, null);

		public boolean known() {
			return state == State.KNOWN;
		}
	}

	/** A price of one item, or none, and when it was found out. */
	private record Entry(long each, Market market, long at, boolean loading) {
	}

	/** A thread of its own, so prices do not wait behind picture downloads. */
	private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX prices");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});
	private static final Map<String, Entry> BY_NAME = new ConcurrentHashMap<>();
	/** Bazaar product ID → price to buy one; replaced as a whole. */
	private static volatile Map<String, Double> bazaar = Map.of();
	/** Bazaar product ID → what one brings when sold instantly (to the highest buy order). */
	private static volatile Map<String, Double> bazaarInstaSell = Map.of();
	/** Bazaar product ID → how many are bought instantly and how many sold instantly a day, on average over the last week. */
	private static volatile Map<String, double[]> bazaarPerDay = Map.of();
	private static volatile boolean bazaarLoading;
	private static volatile long bazaarAt;
	private static volatile long bazaarFailedAt;

	private ItemPrices() {
	}

	/** The price of a drop with this name as it appears in chat ("2x Null Atom" counts twice). Never waits. */
	public static Lookup lookup(String displayName) {
		return lookup(displayName, null);
	}

	/**
	 * Like {@link #lookup(String)}, for a pet of the given rarity ("LEGENDARY"): pets of one kind
	 * cost very different amounts per rarity. Null for any rarity.
	 */
	public static Lookup lookup(String displayName, String rarity) {
		RngConfig config = RngConfig.get();
		if (!config.showPrices || !config.internetAccess) {
			return Lookup.OFF;
		}
		String key = ItemNames.key(displayName);
		if (key.isEmpty() || neverSold(displayName)) {
			return Lookup.NONE;
		}
		String filter = rarity == null || rarity.isBlank() ? "" : rarity.trim().toUpperCase(Locale.ROOT);
		if (!filter.isEmpty()) {
			key = key + "@" + filter;
		}
		long now = System.currentTimeMillis();
		Entry entry = BY_NAME.get(key);
		if (entry == null || !entry.loading() && now - entry.at() > (entry.market() == null ? RETRY_MS : MAX_AGE_MS)) {
			Entry loading = new Entry(entry == null ? 0L : entry.each(), entry == null ? null : entry.market(), now, true);
			if (entry == null ? BY_NAME.putIfAbsent(key, loading) == null : BY_NAME.replace(key, entry, loading)) {
				List<String> ids = candidateIds(displayName);
				String entryKey = key;
				Rune rune = rune(displayName);
				EXECUTOR.execute(() -> load(entryKey, ids, filter, rune));
			}
			entry = BY_NAME.get(key);
		}
		if (entry == null || entry.market() == null) {
			return entry != null && !entry.loading() ? Lookup.NONE : Lookup.LOADING;
		}
		return new Lookup(State.KNOWN, entry.each() * count(displayName), entry.market());
	}

	/** True for rewards that are no items, so neither market has them: "Gemstone Powder", "HOTM Experience", "Ruby Crystal". */
	public static boolean neverSold(String displayName) {
		return displayName != null && NOT_SOLD.matcher(ItemNames.clean(displayName)).matches();
	}

	/** Starts loading the price now, so it is there when the animation shows it. */
	public static void prefetch(String displayName, String rarity) {
		lookup(displayName, rarity);
	}

	// ----- Loading (on the download thread) -----

	private static void load(String key, List<String> ids, String rarity, Rune rune) {
		long each = 0L;
		Market market = null;
		try {
			if (rune != null) {
				long lowest = runePrice(rune);
				if (lowest > 0L) {
					BY_NAME.put(key, new Entry(lowest, Market.AUCTION, System.currentTimeMillis(), false));
					return;
				}
			}
			Map<String, Double> products = bazaar();
			for (String id : ids) {
				Double price = products.get(id);
				if (price != null && price > 0.0) {
					each = Math.round(price);
					market = Market.BAZAAR;
					break;
				}
			}
			if (market == null) {
				for (String id : ids) {
					if (id.startsWith("ENCHANTMENT_")) {
						// Enchanted books are only sold on the Bazaar.
						continue;
					}
					long lowest = lowestBin(id, rarity);
					if (lowest > 0L) {
						each = lowest;
						market = Market.AUCTION;
						break;
					}
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.debug("No price for {}: {}", ids, e.toString());
			Entry before = BY_NAME.get(key);
			if (before != null && before.market() != null) {
				// No answer is not "no price": the last one stays, and the next look comes soon.
				BY_NAME.put(key, new Entry(before.each(), before.market(), System.currentTimeMillis() - MAX_AGE_MS + RETRY_MS, false));
				return;
			}
		}
		BY_NAME.put(key, new Entry(each, market, System.currentTimeMillis(), false));
	}

	/** The Bazaar's instant buy prices, loaded again when older than ten minutes. */
	private static Map<String, Double> bazaar() throws IOException {
		long now = System.currentTimeMillis();
		if (now - bazaarAt < MAX_AGE_MS || now - bazaarFailedAt < RETRY_MS) {
			return bazaar;
		}
		try {
			Bazaar found = readBazaar(new InputStreamReader(new ByteArrayInputStream(Net.get(BAZAAR_URL)), StandardCharsets.UTF_8));
			bazaar = found.prices();
			bazaarInstaSell = found.instaSell();
			bazaarPerDay = found.perDay();
			bazaarAt = now;
		} catch (IOException | RuntimeException e) {
			bazaarFailedAt = now;
			throw e;
		}
		return bazaar;
	}

	/**
	 * What the mod keeps of the Bazaar, by product ID.
	 *
	 * @param prices    the price to buy one instantly (or, without sell offers, to sell one)
	 * @param instaSell what one brings when sold instantly; products nobody buys are left out
	 * @param perDay    how many a day are bought instantly (from sell orders) and sold instantly (to buy orders)
	 */
	record Bazaar(Map<String, Double> prices, Map<String, Double> instaSell, Map<String, double[]> perDay) {
	}

	/**
	 * Reads the Bazaar's answer in one go and keeps nothing else of it: it is several megabytes long, nearly all of it single
	 * orders. As a whole in the memory it took more than a hundred, every ten minutes, and the game stood still while Java
	 * cleaned them up.
	 */
	static Bazaar readBazaar(Reader answer) throws IOException {
		Bazaar found = new Bazaar(new HashMap<>(), new HashMap<>(), new HashMap<>());
		boolean success = false;
		boolean products = false;
		JsonReader json = new JsonReader(answer);
		json.beginObject();
		while (json.hasNext()) {
			switch (json.nextName()) {
				case "success" -> success = json.nextBoolean();
				case "products" -> {
					products = true;
					json.beginObject();
					while (json.hasNext()) {
						readProduct(json, json.nextName(), found);
					}
					json.endObject();
				}
				default -> json.skipValue();
			}
		}
		json.endObject();
		if (!success || !products) {
			throw new IllegalStateException("The Bazaar answered without products");
		}
		return found;
	}

	private static void readProduct(JsonReader json, String id, Bazaar found) throws IOException {
		json.beginObject();
		while (json.hasNext()) {
			if (!json.nextName().equals("quick_status") || json.peek() != JsonToken.BEGIN_OBJECT) {
				json.skipValue();
				continue;
			}
			double buy = 0.0;
			double sell = 0.0;
			double bought = -1.0;
			double sold = -1.0;
			json.beginObject();
			while (json.hasNext()) {
				switch (json.nextName()) {
					case "buyPrice" -> buy = json.nextDouble();
					case "sellPrice" -> sell = json.nextDouble();
					case "buyMovingWeek" -> bought = json.nextDouble();
					case "sellMovingWeek" -> sold = json.nextDouble();
					default -> json.skipValue();
				}
			}
			json.endObject();
			if (buy > 0.0 || sell > 0.0) {
				found.prices().put(id, buy > 0.0 ? buy : sell);
			}
			if (sell > 0.0) {
				found.instaSell().put(id, sell);
			}
			if (bought >= 0.0 && sold >= 0.0) {
				found.perDay().put(id, new double[] {bought / 7.0, sold / 7.0});
			}
		}
		json.endObject();
	}

	/**
	 * How many of a Bazaar product go a day: with {@code instaSell} what players sell instantly, else what they buy
	 * instantly, which is what empties sell orders. -1 if the Bazaar does not have it.
	 */
	public static double bazaarPerDay(String id, boolean instaSell) {
		double[] amounts = bazaarPerDay.get(id);
		return amounts == null ? -1.0 : amounts[instaSell ? 1 : 0];
	}

	// ----- Quotes for the profit trackers -----

	/**
	 * What one item is worth on each market: on the Bazaar what a sell order brings (the lowest sell offer, the
	 * price to buy one instantly) and what selling instantly brings; elsewhere the lowest Buy It Now.
	 *
	 * @param market where the item is sold, or null while unknown
	 */
	public record Quote(Market market, double sellOrder, double instaSell, long lowestBin, boolean loading) {
		public static final Quote NONE = new Quote(null, 0L, 0L, 0L, false);
		static final Quote WAITING = new Quote(null, 0L, 0L, 0L, true);

		public boolean known() {
			return market != null;
		}

		/** One item's worth: the Bazaar's sell order (or instant sell) price with its decimals, or the lowest BIN. */
		public double each(boolean instaSell) {
			if (market == Market.BAZAAR) {
				return instaSell && this.instaSell > 0 ? this.instaSell : sellOrder;
			}
			return market == Market.AUCTION ? lowestBin : 0.0;
		}
	}

	/**
	 * The price of one item for the profit trackers, by its SkyBlock ID if known and else its name. A pet's ID may
	 * carry its rarity ("PET_ENDER_DRAGON:LEGENDARY"). Never waits; what is missing loads in the background. Works without the price display switched on, but not without
	 * internet access.
	 */
	public static Quote quote(String id, String displayName) {
		RngConfig config = RngConfig.get();
		if (!config.internetAccess || (id == null || id.isEmpty()) && neverSold(displayName)) {
			return Quote.NONE;
		}
		refreshBazaar();
		Map<String, Double> products = bazaar;
		// Hypixel's own ID is certain; the name only stands in for items without one (sack lines, loot bundles).
		List<String> ids = new ArrayList<>();
		int colon = id == null ? -1 : id.indexOf(':');
		String rarity = colon > 0 ? id.substring(colon + 1) : "";
		if (colon > 0) {
			ids.add(id.substring(0, colon));
		} else if (id != null && !id.isEmpty()) {
			ids.add(id);
		} else if (displayName != null && !displayName.isEmpty()) {
			ids.addAll(candidateIds(displayName));
		}
		for (String candidate : ids) {
			Double sellOrder = products.get(candidate);
			if (sellOrder != null && sellOrder > 0.0) {
				Double insta = bazaarInstaSell.get(candidate);
				return new Quote(Market.BAZAAR, sellOrder, insta == null ? 0.0 : insta, 0L, false);
			}
		}
		if (bazaarAt == 0L) {
			// Wait for the Bazaar list first: an item sold there must not be priced at the Auction House.
			return Quote.WAITING;
		}
		String key = id != null && !id.isEmpty() ? "id:" + id : ItemNames.key(displayName == null ? "" : displayName);
		if (key.isEmpty() || key.equals("id:")) {
			return Quote.NONE;
		}
		long now = System.currentTimeMillis();
		Entry entry = BY_NAME.get(key);
		if (entry == null || !entry.loading() && now - entry.at() > (entry.market() == null ? RETRY_MS : MAX_AGE_MS)) {
			Entry loading = new Entry(entry == null ? 0L : entry.each(), entry == null ? null : entry.market(), now, true);
			if (entry == null ? BY_NAME.putIfAbsent(key, loading) == null : BY_NAME.replace(key, entry, loading)) {
				String entryKey = key;
				Rune rune = displayName == null ? null : rune(displayName);
				EXECUTOR.execute(() -> load(entryKey, ids, rarity, rune));
			}
			entry = BY_NAME.get(key);
		}
		if (entry == null || entry.market() == null) {
			return entry != null && !entry.loading() ? Quote.NONE : Quote.WAITING;
		}
		return entry.market() == Market.AUCTION ? new Quote(Market.AUCTION, 0L, 0L, entry.each(), false)
				: new Quote(Market.BAZAAR, entry.each(), 0L, 0L, false);
	}

	/**
	 * Only the Bazaar's price of an item: {@link Quote#NONE} if it is not sold there, a loading one while the list is
	 * on its way. Unlike {@link #quote} it never asks for a single auction, so it suits pages with many items.
	 */
	public static Quote bazaarQuote(String id) {
		if (!RngConfig.get().internetAccess) {
			return Quote.NONE;
		}
		refreshBazaar();
		Double sellOrder = bazaar.get(id);
		if (sellOrder != null && sellOrder > 0.0) {
			return new Quote(Market.BAZAAR, sellOrder, bazaarInstaSell.getOrDefault(id, 0.0), 0L, false);
		}
		return bazaarAt == 0L && bazaarLoading ? Quote.WAITING : Quote.NONE;
	}

	/** Loads the Bazaar list in the background if it is missing or old, so it is there when prices are needed. */
	public static void warmUp() {
		if (RngConfig.get().internetAccess) {
			refreshBazaar();
		}
	}

	private static void refreshBazaar() {
		long now = System.currentTimeMillis();
		if (bazaarLoading || now - bazaarAt < MAX_AGE_MS || now - bazaarFailedAt < RETRY_MS) {
			return;
		}
		bazaarLoading = true;
		EXECUTOR.execute(() -> {
			try {
				bazaar();
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.debug("No Bazaar list: {}", e.toString());
			} finally {
				bazaarLoading = false;
			}
		});
	}

	private static long lowestBin(String id, String rarity) throws IOException {
		String url = String.format(Locale.ROOT, BIN_URL, URLEncoder.encode(id, StandardCharsets.UTF_8));
		if (!rarity.isEmpty()) {
			url = url + "?Rarity=" + URLEncoder.encode(rarity, StandardCharsets.UTF_8);
		}
		try {
			return parseLowestBin(new String(Net.get(url), StandardCharsets.UTF_8));
		} catch (IOException e) {
			// SkyCofl answers 404 for items it does not know.
			if (e.getMessage() != null && e.getMessage().startsWith("HTTP 404")) {
				return 0L;
			}
			throw e;
		}
	}

	// ----- Runes -----

	/** A rune and its level, e.g. Pestilence Rune and 1. */
	record Rune(String name, int level) {
	}

	/** The rune a chat name stands for, or null if it is no rune. */
	static Rune rune(String displayName) {
		if (displayName == null) {
			return null;
		}
		Matcher matcher = RUNE.matcher(ItemNames.clean(displayName).trim());
		if (!matcher.matches()) {
			return null;
		}
		int level = roman(matcher.group(2).toUpperCase(Locale.ROOT));
		return level > 0 ? new Rune(matcher.group(1).trim(), level) : null;
	}

	/** The lowest BIN of a rune at its level: its SkyCofl tag from the search, its level filter from the filter list. */
	private static long runePrice(Rune rune) throws IOException {
		String search = new String(Net.get(String.format(Locale.ROOT, SEARCH_URL,
				URLEncoder.encode(rune.name(), StandardCharsets.UTF_8).replace("+", "%20"))), StandardCharsets.UTF_8);
		String tag = parseRuneTag(search, rune.name());
		if (tag == null) {
			return 0L;
		}
		String options = new String(Net.get(String.format(Locale.ROOT, FILTER_URL, URLEncoder.encode(tag, StandardCharsets.UTF_8))),
				StandardCharsets.UTF_8);
		String filter = parseRuneFilter(options);
		String url = String.format(Locale.ROOT, BIN_URL, URLEncoder.encode(tag, StandardCharsets.UTF_8));
		if (filter != null) {
			url = url + "?" + URLEncoder.encode(filter, StandardCharsets.UTF_8) + "=" + rune.level();
		}
		try {
			return parseLowestBin(new String(Net.get(url), StandardCharsets.UTF_8));
		} catch (IOException e) {
			if (e.getMessage() != null && e.getMessage().startsWith("HTTP 404")) {
				return 0L;
			}
			throw e;
		}
	}

	/** The tag of the rune with this name in SkyCofl's search answer ("Pestilence Rune" is RUNE_ZOMBIE_SLAYER), or null. */
	static String parseRuneTag(String json, String runeName) {
		JsonElement root = JsonParser.parseString(json);
		if (!root.isJsonArray()) {
			return null;
		}
		for (JsonElement element : root.getAsJsonArray()) {
			if (!element.isJsonObject()) {
				continue;
			}
			JsonObject result = element.getAsJsonObject();
			JsonElement name = result.get("name");
			JsonElement id = result.get("id");
			if (name == null || id == null || name.isJsonNull() || id.isJsonNull()) {
				continue;
			}
			String shown = name.getAsString().replace("◆", "").trim();
			String tag = id.getAsString();
			if (shown.equalsIgnoreCase(runeName) && tag.startsWith("RUNE_")) {
				return tag;
			}
		}
		return null;
	}

	/** The name of the level filter in SkyCofl's filter list of a rune, e.g. "PestilenceRune", or null. */
	static String parseRuneFilter(String json) {
		JsonElement root = JsonParser.parseString(json);
		if (!root.isJsonArray()) {
			return null;
		}
		for (JsonElement element : root.getAsJsonArray()) {
			if (element.isJsonObject() && element.getAsJsonObject().has("name")) {
				String name = element.getAsJsonObject().get("name").getAsString();
				if (name.endsWith("Rune")) {
					return name;
				}
			}
		}
		return null;
	}

	/** The lowest BIN from SkyCofl's answer, 0 if there is none. */
	static long parseLowestBin(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		JsonElement lowest = root.get("lowest");
		return lowest == null || lowest.isJsonNull() ? 0L : Math.max(0L, lowest.getAsLong());
	}

	// ----- Names to IDs -----

	/**
	 * The item IDs a name may have, most likely first: from Hypixel's item list, as an enchanted
	 * book ("Ender Slayer VII" is {@code ENCHANTMENT_ENDER_SLAYER_7}, ultimate enchantments have
	 * {@code ULTIMATE_} in front), and guessed from the name.
	 */
	static List<String> candidateIds(String displayName) {
		List<String> ids = new ArrayList<>();
		SkyblockItem item = SkyblockItemIndex.find(displayName);
		if (item != null && !item.id().isEmpty() && !item.id().equals("ENCHANTED_BOOK")) {
			ids.add(item.id());
		}
		String cleaned = ItemNames.clean(displayName);
		Matcher book = BOOK.matcher(cleaned);
		String enchantment = book.matches() ? book.group(1).trim() : cleaned;
		Matcher roman = ROMAN.matcher(enchantment);
		if (roman.matches()) {
			int level = roman(roman.group(2));
			if (level > 0) {
				String name = ItemNames.guessId(roman.group(1));
				if (name.startsWith("ULTIMATE_")) {
					ids.add("ENCHANTMENT_" + name + "_" + level);
				} else {
					ids.add("ENCHANTMENT_" + name + "_" + level);
					ids.add("ENCHANTMENT_ULTIMATE_" + name + "_" + level);
				}
			}
		}
		String guess = ItemNames.guessId(displayName);
		if (!guess.isEmpty() && !ids.contains(guess)) {
			ids.add(guess);
		}
		return ids;
	}

	/**
	 * The Bazaar ID of an enchanted book as loot lines name it, "Enchanted Book (Fortune IV)" or only "Fortune IV":
	 * {@code ENCHANTMENT_FORTUNE_4}. Null for anything else.
	 */
	public static String bookId(String displayName) {
		SkyblockItem item = SkyblockItemIndex.find(displayName);
		if (item != null && !item.id().equals("ENCHANTED_BOOK")) {
			return null;
		}
		Map<String, Double> products = bazaar;
		String first = null;
		for (String id : candidateIds(displayName)) {
			if (id.startsWith("ENCHANTMENT_")) {
				if (products.containsKey(id)) {
					return id;
				}
				first = first == null ? id : first;
			}
		}
		// Without the Bazaar's list at hand, only what calls itself a book is one: a rune has a number too.
		return item != null || BOOK.matcher(ItemNames.clean(displayName)).matches() ? first : null;
	}

	/** I to X; 0 for anything else. */
	static int roman(String numeral) {
		return switch (numeral) {
			case "I" -> 1;
			case "II" -> 2;
			case "III" -> 3;
			case "IV" -> 4;
			case "V" -> 5;
			case "VI" -> 6;
			case "VII" -> 7;
			case "VIII" -> 8;
			case "IX" -> 9;
			case "X" -> 10;
			default -> 0;
		};
	}

	/** How many items a chat name stands for: "2x Null Atom", "Null Atom x2" and "Null Atom (2)" are two. */
	static int count(String displayName) {
		if (displayName == null) {
			return 1;
		}
		String name = displayName.replaceAll("§.", "").trim();
		Matcher leading = LEADING_COUNT.matcher(name);
		String digits = null;
		if (leading.find()) {
			digits = leading.group(1);
		} else {
			Matcher trailing = TRAILING_COUNT.matcher(name);
			if (trailing.find()) {
				digits = trailing.group(1) != null ? trailing.group(1) : trailing.group(2);
			}
		}
		if (digits == null) {
			return 1;
		}
		try {
			return Math.max(1, Math.min(1_000_000, Integer.parseInt(digits.replace(",", ""))));
		} catch (NumberFormatException e) {
			return 1;
		}
	}

	// ----- Showing -----

	/**
	 * Coins the way SkyBlock players write them: 950, 12.5k, 540k, 4.6M, 82.5M, 280M, 1.25B. The
	 * decimal mark is a comma for languages that use one. A loss has a minus in front.
	 */
	public static String format(long coins, boolean decimalComma) {
		if (coins < 0L) {
			return "-" + format(-Math.max(coins, -Long.MAX_VALUE), decimalComma);
		}
		String[] units = {"", "k", "M", "B"};
		double value = coins;
		int unit = 0;
		while (value >= 1_000.0 && unit < units.length - 1) {
			value /= 1_000.0;
			unit++;
		}
		String text = shorten(value, decimals(value, unit));
		if (unit < units.length - 1 && Double.parseDouble(text) >= 1_000.0) {
			// 999,999 rounds up to the next unit.
			value /= 1_000.0;
			unit++;
			text = shorten(value, decimals(value, unit));
		}
		text += units[unit];
		return decimalComma ? text.replace('.', ',') : text;
	}

	private static int decimals(double value, int unit) {
		if (unit == 0) {
			return 0;
		}
		if (value < 10.0) {
			return unit == 1 ? 1 : 2;
		}
		return value < 100.0 ? 1 : 0;
	}

	private static String shorten(double value, int decimals) {
		String text = String.format(Locale.ROOT, "%." + decimals + "f", value);
		if (text.indexOf('.') >= 0) {
			int end = text.length();
			while (text.charAt(end - 1) == '0') {
				end--;
			}
			text = text.substring(0, text.charAt(end - 1) == '.' ? end - 1 : end);
		}
		return text;
	}
}
