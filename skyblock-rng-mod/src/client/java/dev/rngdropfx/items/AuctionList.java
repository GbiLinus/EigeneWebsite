package dev.rngdropfx.items;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;

/**
 * The lowest Buy It Now of every item at once, from SkyCofl's list, for pages that compare many items: one
 * download in place of one per item. For single items there is {@link #sales}: what the item usually goes for
 * and how many are sold a day, so an item nobody buys does not look like a good deal.
 *
 * <p>Nothing here waits: what is missing loads in the background. Only item IDs are sent.
 */
public final class AuctionList {
	private static final String LIST_URL = "https://sky.coflnet.com/api/prices/neu";
	private static final String SALES_URL = "https://sky.coflnet.com/api/item/price/%s";
	private static final long LIST_AGE_MS = 10L * 60L * 1000L;
	private static final long SALES_AGE_MS = 60L * 60L * 1000L;
	private static final long RETRY_MS = 2L * 60L * 1000L;
	/** Between two sales requests, so the public API is not flooded when a whole page asks. */
	private static final long PAUSE_MS = 700L;
	/** The list names pets "MOLE;4": the kind and the number of the rarity. */
	private static final String[] PET_RARITIES = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};

	/** What an item usually sells for and how many are sold a day; {@code at} is when it was found out. */
	public record Sales(double median, double perDay, long at, boolean loading) {
		public static final Sales UNKNOWN = new Sales(0.0, -1.0, 0L, true);

		public boolean known() {
			return perDay >= 0.0;
		}
	}

	private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX auctions");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});
	private static final Map<String, Sales> SALES = new ConcurrentHashMap<>();
	private static volatile Map<String, Long> list = Map.of();
	private static volatile long listAt;
	private static volatile long failedAt;
	private static volatile boolean loading;

	private AuctionList() {
	}

	/** The lowest Buy It Now of an item ("PET_MOLE:LEGENDARY" for a pet): 0 if there is none, -1 while the list loads. */
	public static long lowestBin(String id) {
		refresh();
		if (listAt == 0L) {
			return loading ? -1L : 0L;
		}
		return list.getOrDefault(listKey(id), 0L);
	}

	/** The list's name for one of Hypixel's IDs. */
	static String listKey(String id) {
		if (!id.startsWith("PET_") || id.indexOf(':') < 0) {
			return id;
		}
		String rarity = id.substring(id.indexOf(':') + 1);
		for (int i = 0; i < PET_RARITIES.length; i++) {
			if (PET_RARITIES[i].equals(rarity)) {
				return id.substring("PET_".length(), id.indexOf(':')) + ";" + i;
			}
		}
		return id;
	}

	private static void refresh() {
		long now = System.currentTimeMillis();
		if (loading || !RngConfig.get().internetAccess || now - listAt < LIST_AGE_MS || now - failedAt < RETRY_MS) {
			return;
		}
		loading = true;
		EXECUTOR.execute(() -> {
			try {
				list = parseList(new String(Net.get(LIST_URL), StandardCharsets.UTF_8));
				listAt = System.currentTimeMillis();
			} catch (IOException | RuntimeException e) {
				failedAt = System.currentTimeMillis();
				RngDropFxClient.LOGGER.debug("No list of auctions: {}", e.toString());
			} finally {
				loading = false;
			}
		});
	}

	static Map<String, Long> parseList(String json) {
		Map<String, Long> prices = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : JsonParser.parseString(json).getAsJsonObject().entrySet()) {
			if (entry.getValue().isJsonPrimitive()) {
				long price = Math.round(entry.getValue().getAsDouble());
				if (price > 0L) {
					prices.put(entry.getKey(), price);
				}
			}
		}
		if (prices.isEmpty()) {
			throw new IllegalStateException("The list of auctions is empty");
		}
		return prices;
	}

	/** What an item usually sells for at the Auction House and how often. */
	public static Sales sales(String id) {
		if (!RngConfig.get().internetAccess) {
			return new Sales(0.0, -1.0, 0L, false);
		}
		long now = System.currentTimeMillis();
		Sales known = SALES.get(id);
		if (known == null || !known.loading() && now - known.at() > (known.known() ? SALES_AGE_MS : RETRY_MS)) {
			Sales waiting = known == null ? Sales.UNKNOWN : new Sales(known.median(), known.perDay(), known.at(), true);
			if (known == null ? SALES.putIfAbsent(id, waiting) == null : SALES.replace(id, known, waiting)) {
				EXECUTOR.execute(() -> loadSales(id));
			}
			known = SALES.get(id);
		}
		return known;
	}

	private static void loadSales(String id) {
		Sales found = new Sales(0.0, -1.0, System.currentTimeMillis(), false);
		try {
			int colon = id.indexOf(':');
			String url = String.format(Locale.ROOT, SALES_URL, URLEncoder.encode(colon < 0 ? id : id.substring(0, colon), StandardCharsets.UTF_8));
			if (colon > 0) {
				url += "?Rarity=" + URLEncoder.encode(id.substring(colon + 1), StandardCharsets.UTF_8);
			}
			found = parseSales(new String(Net.get(url), StandardCharsets.UTF_8), System.currentTimeMillis());
			Thread.sleep(PAUSE_MS);
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.debug("No sales for {}: {}", id, e.toString());
			Sales before = SALES.get(id);
			if (before != null && before.known()) {
				// The last answer stays, and the next look comes soon.
				found = new Sales(before.median(), before.perDay(), System.currentTimeMillis() - SALES_AGE_MS + RETRY_MS, false);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			SALES.put(id, found);
		}
	}

	static Sales parseSales(String json, long now) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		return new Sales(number(root, "median"), Math.max(0.0, number(root, "volume")), now, false);
	}

	private static double number(JsonObject root, String key) {
		JsonElement value = root.get(key);
		return value == null || value.isJsonNull() ? 0.0 : value.getAsDouble();
	}
}
