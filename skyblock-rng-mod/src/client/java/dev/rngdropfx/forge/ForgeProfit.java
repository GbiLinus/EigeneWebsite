package dev.rngdropfx.forge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.AuctionList;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.Mayor;

/**
 * What the Forge's recipes bring: the price of the result after the market's fees, minus the materials. The
 * profit per hour counts for one forge slot and never more pieces than players really buy, so an item that
 * sells once a week does not look like a gold mine.
 */
public final class ForgeProfit {
	/** Recipes this short need no waiting: they are a purchase and a sale, and only listed on request. */
	static final int SHORT_SECONDS = 60;
	/** The Bazaar keeps 1.25 % of every sale; the Bazaar Flipper upgrade, which lowers it, is not counted. */
	static final double BAZAAR_TAX = 0.0125;
	private static final double COLE = 0.75;

	/** What the list is sorted by. */
	public enum Sort {
		HOUR, PROFIT, RETURN;

		public String translationKey() {
			return "rngdropfx.forge.sort." + name().toLowerCase(java.util.Locale.ROOT);
		}

		public static Sort of(String name) {
			for (Sort sort : values()) {
				if (sort.name().equals(name)) {
					return sort;
				}
			}
			return HOUR;
		}
	}

	/** How sure a result is. */
	public enum State {
		KNOWN,
		/** A price is still on its way. */
		LOADING,
		/** The result or a material has no price now. */
		NO_PRICE,
		/** The result is bound to its owner. */
		UNSELLABLE
	}

	/**
	 * The price of one item. Every amount is 0 if there is none.
	 *
	 * @param buy     what buying one now costs
	 * @param buyOrder what one costs with a buy order
	 * @param sell    what one brings with a sell order or as a Buy It Now
	 * @param sellNow what one brings sold to the Bazaar instantly
	 * @param perDay  how many are sold a day with {@code sell}, -1 while unknown
	 * @param perDayNow the same for {@code sellNow}
	 */
	public record Price(boolean loading, boolean bazaar, double buy, double buyOrder, double sell, double sellNow, double perDay, double perDayNow) {
		static final Price NONE = new Price(false, false, 0.0, 0.0, 0.0, 0.0, -1.0, -1.0);
		static final Price LOADING = new Price(true, false, 0.0, 0.0, 0.0, 0.0, -1.0, -1.0);
	}

	/** Where prices come from; {@code result} is true for what is sold, false for materials. */
	public interface Market {
		Price price(String id, boolean result);
	}

	/** How the player trades and how fast their Forge is. */
	public record Settings(boolean buyOrders, boolean instaSell, int quickForge, boolean moltenForge) {
		public static Settings current() {
			RngConfig config = RngConfig.get();
			return new Settings(config.forgeBuyOrders, config.forgeInstaSell, config.forgeQuickValue(), Mayor.has("Molten Forge"));
		}
	}

	/** One material: its price for one piece (0 if unknown) and whether the player must bring it because it is never sold. */
	public record Line(ForgeRecipes.Need need, double each, boolean own, boolean loading) {
		public double total() {
			return each * need.count();
		}
	}

	/**
	 * @param sale    what the result brings before the fees
	 * @param fee     what the market keeps
	 * @param cost    what the materials cost
	 * @param perHour the profit of one forge slot per hour, limited by what players buy
	 * @param perDay  how many are sold a day, -1 while unknown
	 * @param millis  how long it takes with the player's perks
	 * @param limited whether the demand and not the time limits the profit per hour
	 */
	public record Result(ForgeRecipes.Recipe recipe, State state, boolean bazaar, double sale, double fee, double cost, double perHour, double perDay,
			long millis, boolean limited, List<Line> lines) {
		public double profit() {
			return sale - fee - cost;
		}

		/** The profit as a part of what the materials cost. */
		public double ratio() {
			return cost > 0.0 ? profit() / cost : 0.0;
		}
	}

	/** The live prices: the Bazaar if the item is sold there, else the lowest Buy It Now. */
	public static final Market LIVE = (id, result) -> {
		ItemPrices.Quote quote = ItemPrices.bazaarQuote(id);
		if (quote.loading()) {
			return Price.LOADING;
		}
		if (quote.known()) {
			double sellOrder = quote.sellOrder();
			double instant = quote.instaSell() > 0.0 ? quote.instaSell() : 0.0;
			return new Price(false, true, sellOrder, instant > 0.0 ? instant : sellOrder, sellOrder, instant, ItemPrices.bazaarPerDay(id, false),
					ItemPrices.bazaarPerDay(id, true));
		}
		long bin = AuctionList.lowestBin(id);
		if (bin < 0L) {
			return Price.LOADING;
		}
		if (bin == 0L) {
			return Price.NONE;
		}
		if (!result) {
			return new Price(false, false, bin, bin, bin, 0.0, -1.0, -1.0);
		}
		// A lone, far too expensive offer says nothing: the usual price of the last sales limits it.
		AuctionList.Sales sales = AuctionList.sales(id);
		double sale = sales.median() > 0.0 ? Math.min(bin, sales.median()) : bin;
		return new Price(false, false, bin, bin, sale, 0.0, sales.perDay(), -1.0);
	};

	private ForgeProfit() {
	}

	/** How much of the time is left with Quick Forge at this level: 0.7 at the highest. */
	static double quickForge(int level) {
		return level <= 0 ? 1.0 : 1.0 - Math.min(30.0, 10.0 + level * 0.5 + Math.floor(level * 0.05) * 10.0) / 100.0;
	}

	/** How long a recipe takes with the player's perks. */
	public static long millis(ForgeRecipes.Recipe recipe, Settings settings) {
		return Math.round(recipe.seconds() * 1000.0 * quickForge(settings.quickForge()) * (settings.moltenForge() ? COLE : 1.0));
	}

	/**
	 * What the Auction House keeps of a Buy It Now: 1 % to list it (2 % from 10 million, 2.5 % from 100 million) and
	 * 1 % when it is collected, but never so much that less than a million is left.
	 */
	static double auctionFee(double price) {
		double listing = price * (price >= 100_000_000.0 ? 0.025 : price >= 10_000_000.0 ? 0.02 : 0.01);
		double claim = price > 1_000_000.0 ? Math.min(price * 0.01, price - 1_000_000.0) : 0.0;
		return listing + claim;
	}

	/** Adds one recipe up. */
	public static Result of(ForgeRecipes.Recipe recipe, Settings settings, Market market) {
		boolean loading = false;
		boolean missing = false;
		double cost = 0.0;
		List<Line> lines = new ArrayList<>();
		for (ForgeRecipes.Need need : recipe.needs()) {
			Line line;
			if (need.id().equals(ForgeRecipes.COINS)) {
				line = new Line(need, 1.0, false, false);
			} else if (ItemPrices.neverSold(need.name())) {
				line = new Line(need, 0.0, true, false);
			} else {
				Price price = market.price(need.id(), false);
				line = new Line(need, settings.buyOrders() ? price.buyOrder() : price.buy(), false, price.loading());
				loading |= price.loading();
				missing |= !price.loading() && line.each() <= 0.0;
			}
			cost += line.total();
			lines.add(line);
		}
		long millis = millis(recipe, settings);
		if (recipe.soulbound()) {
			return new Result(recipe, State.UNSELLABLE, false, 0.0, 0.0, cost, 0.0, -1.0, millis, false, lines);
		}
		Price result = market.price(recipe.id(), true);
		boolean now = settings.instaSell() && result.bazaar();
		double sale = now ? result.sellNow() : result.sell();
		double perDay = now ? result.perDayNow() : result.perDay();
		loading |= result.loading();
		missing |= !result.loading() && sale <= 0.0;
		State state = missing ? State.NO_PRICE : loading ? State.LOADING : State.KNOWN;
		double fee = result.bazaar() ? sale * BAZAAR_TAX : auctionFee(sale);
		double rate = 3_600_000.0 / Math.max(1L, millis);
		double demand = perDay >= 0.0 ? perDay / 24.0 : isShort(recipe) ? 0.0 : rate;
		return new Result(recipe, state, result.bazaar(), sale, fee, cost, (sale - fee - cost) * Math.min(rate, demand), perDay, millis, demand < rate, lines);
	}

	/** Whether a recipe is so short that no forge time is needed. */
	public static boolean isShort(ForgeRecipes.Recipe recipe) {
		return recipe.seconds() < SHORT_SECONDS;
	}

	/** Every recipe added up, best first; what has no price comes last. */
	public static List<Result> ranking(Settings settings, Sort sort, Market market) {
		List<Result> results = new ArrayList<>();
		for (ForgeRecipes.Recipe recipe : ForgeRecipes.all()) {
			results.add(of(recipe, settings, market));
		}
		results.sort(order(sort));
		return results;
	}

	private static Comparator<Result> order(Sort sort) {
		Comparator<Result> value = Comparator.comparingDouble(result -> switch (sort) {
			case HOUR -> result.perHour();
			case PROFIT -> result.profit();
			case RETURN -> result.ratio();
		});
		return Comparator.comparing((Result result) -> result.state()).thenComparing(value.reversed());
	}
}
