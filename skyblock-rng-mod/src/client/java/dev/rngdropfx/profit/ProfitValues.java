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
	 * @param motes   whether the price is in Motes, the Rift's coins
	 */
	public record Row(String key, String name, long count, double each, ItemPrices.Market market, boolean loading, boolean motes) {
		public long value() {
			return Math.round(each * count);
		}
	}

	/**
	 * @param rows        the items, the most worth first
	 * @param binTotal    what the items sold at the Auction House bring at their lowest BIN
	 * @param bazaarTotal what the Bazaar items bring
	 * @param costs       what was used up for it, at what it costs to buy; already taken off the total
	 * @param unknown     how many kinds of item have no price
	 * @param motes       the Motes of a stay in the Rift: found, and what the Motes Grubber pays for the items, less what was paid;
	 *                    never mixed with coins
	 */
	public record Valuation(List<Row> rows, long binTotal, long bazaarTotal, long coins, long costs, int unknown, long total, long perHour, long motes,
			long motesPerHour) {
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
		long motes = session.motes - session.spentMotes;
		int unknown = 0;
		boolean rift = session.inRift();
		for (var entry : session.items.entrySet()) {
			Row row = row(entry.getKey(), entry.getValue(), session.finished(), instaSell, rift, prices);
			rows.add(row);
			if (row.motes()) {
				motes += row.value();
			} else if (row.market() == ItemPrices.Market.AUCTION) {
				bin += row.value();
			} else if (row.market() == ItemPrices.Market.BAZAAR) {
				bazaar += row.value();
			} else if (!ItemPrices.neverSold(row.name())) {
				unknown++;
			}
		}
		// In the Rift what is worth coins comes first, then what is worth Motes.
		rows.sort(Comparator.comparing(Row::motes).thenComparing(Comparator.comparingLong(Row::value).reversed()).thenComparing(Row::name));
		long costs = session.spent;
		for (var entry : session.costs.entrySet()) {
			// What you used, you would have to buy again: never the instant sell price.
			Row row = row(entry.getKey(), entry.getValue(), session.finished(), false, rift, prices);
			if (row.motes()) {
				motes -= row.value();
			} else {
				costs += row.value();
			}
		}
		long total = bin + bazaar + session.coins - costs;
		return new Valuation(List.copyOf(rows), bin, bazaar, session.coins, costs, unknown, total, session.perHour(total), motes, session.perHour(motes));
	}

	private static Row row(String key, ProfitSession.Item item, boolean finished, boolean instaSell, boolean rift, Prices prices) {
		if (finished && !item.market.isEmpty()) {
			if (item.market.equals(ProfitSession.MOTES)) {
				return new Row(key, item.name, item.count, item.each, null, false, true);
			}
			return new Row(key, item.name, item.count, item.each, item.each > 0 ? parseMarket(item.market) : null, false, false);
		}
		if (rift && !RiftItems.leaves(key)) {
			// It cannot be taken out: only the Motes Grubber buys it.
			long motes = RiftItems.motes(key);
			return new Row(key, item.name, item.count, motes, null, false, motes > 0);
		}
		ItemPrices.Quote quote = prices.quote(item.id, item.name);
		double each = quote.each(instaSell);
		if (rift && each <= 0 && !quote.loading() && RiftItems.motes(key) > 0) {
			return new Row(key, item.name, item.count, RiftItems.motes(key), null, false, true);
		}
		return new Row(key, item.name, item.count, each, each > 0 ? quote.market() : null, quote.loading(), false);
	}

	/** What {@code count} of a named item are worth now, as the trackers count it: 0 without a price, -1 while it loads. */
	public static long worth(String name, long count, boolean instaSell) {
		ItemPrices.Quote quote = ItemPrices.quote("", name);
		return quote.loading() ? -1L : Math.round(quote.each(instaSell) * count);
	}

	/** What these items cost to buy; what has no price yet is left out. */
	public static long cost(java.util.Map<String, ProfitSession.Item> items) {
		long total = 0L;
		for (var entry : items.entrySet()) {
			total += row(entry.getKey(), entry.getValue(), false, false, false, ItemPrices::quote).value();
		}
		return total;
	}

	/** Fixes the price of every item as it is now, so a finished session keeps its worth. */
	public static void freeze(ProfitSession session, boolean instaSell) {
		freeze(session, instaSell, (id, name) -> ItemPrices.quote(id, name));
	}

	static void freeze(ProfitSession session, boolean instaSell, Prices prices) {
		freeze(session.items, instaSell, session.inRift(), prices);
		freeze(session.costs, false, session.inRift(), prices);
	}

	private static void freeze(java.util.Map<String, ProfitSession.Item> items, boolean instaSell, boolean rift, Prices prices) {
		for (var entry : items.entrySet()) {
			ProfitSession.Item item = entry.getValue();
			Row row = row(entry.getKey(), item, false, instaSell, rift, prices);
			if (row.each() > 0 && (row.market() != null || row.motes())) {
				item.each = row.each();
				item.market = row.motes() ? ProfitSession.MOTES : row.market().name();
			}
		}
	}

	/** Whether every price is there: none is on its way, and nothing that is sold lacks one. */
	static boolean ready(ProfitSession session, Prices prices, boolean unknownToo) {
		Valuation valuation = of(session, false, prices);
		for (Row row : valuation.rows()) {
			if (row.loading()) {
				return false;
			}
		}
		for (var entry : session.costs.entrySet()) {
			if (row(entry.getKey(), entry.getValue(), session.finished(), false, session.inRift(), prices).loading()) {
				return false;
			}
		}
		return !unknownToo || valuation.unknown() == 0;
	}

	/** Marks what still has no price as having none, so a booked session never changes its worth again. */
	static void close(ProfitSession session) {
		for (var items : List.of(session.items, session.costs)) {
			for (ProfitSession.Item item : items.values()) {
				if (item.market.isEmpty()) {
					item.market = ProfitSession.NONE;
				}
			}
		}
	}

	private static ItemPrices.Market parseMarket(String market) {
		// Items without a price have no market: an exception for each of them would cost more than the whole list.
		for (ItemPrices.Market known : ItemPrices.Market.values()) {
			if (known.name().equals(market)) {
				return known;
			}
		}
		return null;
	}
}
