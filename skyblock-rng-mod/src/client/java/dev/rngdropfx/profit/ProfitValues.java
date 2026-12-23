package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.rngdropfx.items.ItemPrices;

/**
 * What a session is worth: every item with its price (the Bazaar's sell order or instant sell price, or the
 * lowest BIN), the totals per market, the coins and the profit per hour. A finished session keeps the prices it
 * had when it ended; a running one asks for today's.
 */
public final class ProfitValues {
	/**
	 * One kind of item.
	 *
	 * @param each    one item's worth; 0 if not known
	 * @param market  where the price comes from, or null if not known (yet)
	 * @param loading whether the price is still on its way
	 */
	public record Row(String key, String name, long count, long each, ItemPrices.Market market, boolean loading) {
		public long value() {
			return each * count;
		}
	}

	/**
	 * @param rows        the items, the most worth first
	 * @param binTotal    what the items sold at the Auction House bring at their lowest BIN
	 * @param bazaarTotal what the Bazaar items bring
	 * @param costs       what was used up for it, at what it costs to buy; already taken off the total
	 * @param unknown     how many kinds of item have no price
	 */
	public record Valuation(List<Row> rows, long binTotal, long bazaarTotal, long coins, long costs, int unknown, long total, long perHour) {
	}

	private ProfitValues() {
	}

	/** Prices a session. */
	public static Valuation of(ProfitSession session, boolean instaSell) {
		return of(session, instaSell, (id, name) -> ItemPrices.quote(id, name));
	}

	/** Where prices come from; the tests give their own. */
	@FunctionalInterface
	public interface Prices {
		ItemPrices.Quote quote(String id, String name);
	}

	public static Valuation of(ProfitSession session, boolean instaSell, Prices prices) {
		List<Row> rows = new ArrayList<>();
		long bin = 0L;
		long bazaar = 0L;
		int unknown = 0;
		for (var entry : session.items.entrySet()) {
			Row row = row(entry.getKey(), entry.getValue(), session.finished(), instaSell, prices);
			rows.add(row);
			if (row.market() == ItemPrices.Market.AUCTION) {
				bin += row.value();
			} else if (row.market() == ItemPrices.Market.BAZAAR) {
				bazaar += row.value();
			} else if (!ItemPrices.neverSold(row.name())) {
				unknown++;
			}
		}
		rows.sort(Comparator.comparingLong(Row::value).reversed().thenComparing(Row::name));
		long costs = 0L;
		for (var entry : session.costs.entrySet()) {
			// What you used, you would have to buy again: never the instant sell price.
			costs += row(entry.getKey(), entry.getValue(), session.finished(), false, prices).value();
		}
		long total = bin + bazaar + session.coins - costs;
		return new Valuation(List.copyOf(rows), bin, bazaar, session.coins, costs, unknown, total, session.perHour(total));
	}

	private static Row row(String key, ProfitSession.Item item, boolean finished, boolean instaSell, Prices prices) {
		if (finished && !item.market.isEmpty()) {
			return new Row(key, item.name, item.count, item.each, item.each > 0 ? parseMarket(item.market) : null, false);
		}
		ItemPrices.Quote quote = prices.quote(item.id, item.name);
		long each = quote.each(instaSell);
		return new Row(key, item.name, item.count, each, each > 0 ? quote.market() : null, quote.loading());
	}

	/** What {@code count} of a named item are worth now, as the trackers count it: 0 without a price, -1 while it loads. */
	public static long worth(String name, long count, boolean instaSell) {
		ItemPrices.Quote quote = ItemPrices.quote("", name);
		return quote.loading() ? -1L : quote.each(instaSell) * count;
	}

	/** What these items cost to buy; what has no price yet is left out. */
	public static long cost(java.util.Map<String, ProfitSession.Item> items) {
		long total = 0L;
		for (var entry : items.entrySet()) {
			total += row(entry.getKey(), entry.getValue(), false, false, ItemPrices::quote).value();
		}
		return total;
	}

	/** Fixes the price of every item as it is now, so a finished session keeps its worth. */
	public static void freeze(ProfitSession session, boolean instaSell) {
		freeze(session, instaSell, (id, name) -> ItemPrices.quote(id, name));
	}

	static void freeze(ProfitSession session, boolean instaSell, Prices prices) {
		freeze(session.items, instaSell, prices);
		freeze(session.costs, false, prices);
	}

	private static void freeze(java.util.Map<String, ProfitSession.Item> items, boolean instaSell, Prices prices) {
		for (ProfitSession.Item item : items.values()) {
			ItemPrices.Quote quote = prices.quote(item.id, item.name);
			long each = quote.each(instaSell);
			if (each > 0 && quote.market() != null) {
				item.each = each;
				item.market = quote.market().name();
			}
		}
	}

	private static ItemPrices.Market parseMarket(String market) {
		try {
			return ItemPrices.Market.valueOf(market);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
