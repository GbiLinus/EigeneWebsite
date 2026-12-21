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
	 * @param unknown     how many kinds of item have no price
	 */
	public record Valuation(List<Row> rows, long binTotal, long bazaarTotal, long coins, int unknown, long total, long perHour) {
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
			ProfitSession.Item item = entry.getValue();
			long each;
			ItemPrices.Market market;
			boolean loading = false;
			if (session.finished() && !item.market.isEmpty()) {
				each = item.each;
				market = parseMarket(item.market);
			} else {
				ItemPrices.Quote quote = prices.quote(item.id, item.name);
				each = quote.each(instaSell);
				market = quote.market();
				loading = quote.loading();
			}
			Row row = new Row(entry.getKey(), item.name, item.count, each, each > 0 ? market : null, loading);
			rows.add(row);
			if (row.market() == ItemPrices.Market.AUCTION) {
				bin += row.value();
			} else if (row.market() == ItemPrices.Market.BAZAAR) {
				bazaar += row.value();
			} else {
				unknown++;
			}
		}
		rows.sort(Comparator.comparingLong(Row::value).reversed().thenComparing(Row::name));
		long total = bin + bazaar + session.coins;
		return new Valuation(List.copyOf(rows), bin, bazaar, session.coins, unknown, total, session.perHour(total));
	}

	/** Fixes the price of every item as it is now, so a finished session keeps its worth. */
	public static void freeze(ProfitSession session, boolean instaSell) {
		freeze(session, instaSell, (id, name) -> ItemPrices.quote(id, name));
	}

	static void freeze(ProfitSession session, boolean instaSell, Prices prices) {
		for (ProfitSession.Item item : session.items.values()) {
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
