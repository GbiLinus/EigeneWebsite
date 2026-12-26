package dev.rngdropfx.profit;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The statistics: what you made in a period, where the coins came from, in which places and with what, day by day,
 * and the items that brought the most. Every number is the sum of the same day rows, so they always agree. A session
 * counts on the day it started, with the prices it ended with.
 */
public final class ProfitStats {
	/** A stretch of time to look at; {@code days} 0 for everything. */
	public enum Period {
		TODAY(1), WEEK(7), MONTH(30), ALL(0);

		private final int days;

		Period(int days) {
			this.days = days;
		}

		public String translationKey() {
			return "rngdropfx.profit.period." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** What a place or a tracker made. */
	public record Part(String key, long total, long motes, long activeMs, int runs, int sessions) {
		/** Coins an hour; 0 before a minute has passed. */
		public long perHour() {
			return activeMs < 60_000L ? 0L : Math.round(total * 3_600_000.0 / activeMs);
		}
	}

	/** One bar: a day or a month, and what it made. */
	public record Bar(String label, long total) {
	}

	/** An item and what all of it was worth. */
	public record Top(String key, String name, long count, long value) {
	}

	/**
	 * @param coins      into the purse
	 * @param bazaar     items sold on the Bazaar
	 * @param auction    items sold at the Auction House
	 * @param costs      quests, chests and what was used up
	 * @param byPlace    by {@link ProfitArea} id, the most coins first
	 * @param byTracker  by {@link TrackerId} key, the most coins first
	 */
	public record Result(Period period, long total, long coins, long bazaar, long auction, long costs, long motes, long activeMs, int sessions, List<Bar> bars,
			List<Part> byPlace, List<Part> byTracker, List<Top> items) {
		public long perHour() {
			return new Part("", total, motes, activeMs, 0, 0).perHour();
		}
	}

	private ProfitStats() {
	}

	/**
	 * Adds up a period.
	 *
	 * @param running the sessions not booked yet, with their prices in them
	 */
	static Result of(ProfitData data, List<ProfitSession> running, Period period, LocalDate today) {
		LocalDate from = period.days == 0 ? LocalDate.MIN : today.minusDays(period.days - 1L);
		Map<LocalDate, List<Map.Entry<String, ProfitData.Day>>> days = new java.util.TreeMap<>();
		data.days.forEach((day, rows) -> {
			LocalDate date = parse(day);
			if (date != null) {
				days.computeIfAbsent(date, k -> new ArrayList<>()).addAll(rows.entrySet());
			}
		});
		for (ProfitSession session : running) {
			if (!session.isEmpty()) {
				LocalDate date = parse(ProfitData.day(session.startedAt));
				days.computeIfAbsent(date, k -> new ArrayList<>()).add(Map.entry(session.tracker + "@" + session.area, ProfitData.dayOf(session)));
			}
		}
		ProfitData.Day all = new ProfitData.Day();
		Map<String, ProfitData.Day> places = new LinkedHashMap<>();
		Map<String, ProfitData.Day> trackers = new LinkedHashMap<>();
		Map<LocalDate, Long> perDay = new java.util.TreeMap<>();
		days.forEach((date, rows) -> {
			long sum = 0L;
			for (Map.Entry<String, ProfitData.Day> row : rows) {
				sum += row.getValue().total();
				if (date.isBefore(from) || date.isAfter(today) && period != Period.ALL) {
					continue;
				}
				int at = row.getKey().lastIndexOf('@');
				all.add(row.getValue(), 1);
				places.computeIfAbsent(row.getKey().substring(at + 1), k -> new ProfitData.Day()).add(row.getValue(), 1);
				trackers.computeIfAbsent(row.getKey().substring(0, Math.max(0, at)), k -> new ProfitData.Day()).add(row.getValue(), 1);
			}
			perDay.merge(date, sum, Long::sum);
		});
		List<Top> items = all.items.entrySet().stream().map(entry -> new Top(entry.getKey(), entry.getValue().name, entry.getValue().count, entry.getValue().value))
				.sorted(Comparator.comparingLong(Top::value).reversed()).limit(12).toList();
		return new Result(period, all.total(), all.coins, all.bazaar, all.auction, all.costs, all.motes, all.activeMs, all.sessions,
				bars(perDay, period, today), parts(places), parts(trackers), items);
	}

	private static List<Bar> bars(Map<LocalDate, Long> perDay, Period period, LocalDate today) {
		List<Bar> bars = new ArrayList<>();
		if (period == Period.ALL) {
			// Month by month, the last twelve.
			Function<LocalDate, YearMonth> month = YearMonth::from;
			Map<YearMonth, Long> months = new java.util.TreeMap<>();
			perDay.forEach((date, total) -> months.merge(month.apply(date), total, Long::sum));
			for (int i = 11; i >= 0; i--) {
				YearMonth each = YearMonth.from(today).minusMonths(i);
				bars.add(new Bar(String.format(java.util.Locale.ROOT, "%02d.%02d", each.getMonthValue(), each.getYear() % 100), months.getOrDefault(each, 0L)));
			}
			return bars;
		}
		// Today alone would be one bar: the week around it says more.
		int count = Math.max(7, period.days);
		for (int i = count - 1; i >= 0; i--) {
			LocalDate date = today.minusDays(i);
			bars.add(new Bar(String.format(java.util.Locale.ROOT, "%02d.%02d.", date.getDayOfMonth(), date.getMonthValue()), perDay.getOrDefault(date, 0L)));
		}
		return bars;
	}

	private static List<Part> parts(Map<String, ProfitData.Day> rows) {
		return rows.entrySet().stream()
				.map(entry -> new Part(entry.getKey(), entry.getValue().total(), entry.getValue().motes, entry.getValue().activeMs, entry.getValue().runs,
						entry.getValue().sessions))
				.sorted(Comparator.comparingLong(Part::total).reversed().thenComparing(Comparator.comparingLong(Part::motes).reversed())).toList();
	}

	private static LocalDate parse(String day) {
		try {
			return LocalDate.parse(day);
		} catch (java.time.format.DateTimeParseException e) {
			return null;
		}
	}
}
