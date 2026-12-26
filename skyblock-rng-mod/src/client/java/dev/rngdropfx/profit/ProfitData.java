package dev.rngdropfx.profit;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import dev.rngdropfx.items.ItemPrices;

/**
 * Everything the profit trackers know, as it stands in {@code rngdropfx-profit.json}: the sessions that run, every
 * tracker's total and latest sessions, and for the statistics what every day brought, by tracker and place. A session
 * is booked once, when it has ended and its prices are known; from then on its worth is fixed. {@link ProfitJournal}
 * keeps every booked session besides, so this file can be made again from it.
 */
final class ProfitData {
	static final int VERSION = 2;
	static final int MAX_HISTORY = 200;
	static final int MAX_BOOKED = 1000;
	private static final int MAX_SKIPPED = 60;
	private static final int MAX_DAY_ITEMS = 16;

	/** One tracker: everything it ever counted, and its latest sessions. */
	static final class Record {
		ProfitSession total = new ProfitSession();
		List<ProfitSession> history = new ArrayList<>();
	}

	/** What one tracker brought in one place on one day, in the prices of that day. */
	static final class Day {
		long activeMs;
		long coins;
		long bazaar;
		long auction;
		long costs;
		long motes;
		int runs;
		int sessions;
		Map<String, Sum> items = new LinkedHashMap<>();

		long total() {
			return coins + bazaar + auction - costs;
		}

		void add(Day other, int sign) {
			activeMs = Math.max(0L, activeMs + sign * other.activeMs);
			coins += sign * other.coins;
			bazaar += sign * other.bazaar;
			auction += sign * other.auction;
			costs += sign * other.costs;
			motes += sign * other.motes;
			runs = Math.max(0, runs + sign * other.runs);
			sessions = Math.max(0, sessions + sign * other.sessions);
			for (Map.Entry<String, Sum> entry : other.items.entrySet()) {
				Sum sum = items.computeIfAbsent(entry.getKey(), k -> new Sum(entry.getValue().name));
				sum.count += sign * entry.getValue().count;
				sum.value += sign * entry.getValue().value;
				if (sum.count <= 0) {
					items.remove(entry.getKey());
				}
			}
		}
	}

	/** One kind of item on one day: how many and what they were worth in coins. */
	static final class Sum {
		String name = "";
		long count;
		long value;

		Sum() {
		}

		Sum(String name) {
			this.name = name;
		}
	}

	/** Something that came in and was not counted, and why. */
	static final class Skipped {
		long at;
		String what = "";
		long amount;
		String why = "";
	}

	/** The trackers before 5.6: one for each place, with everything that came in there. */
	static final class OldArea {
		ProfitSession session;
		ProfitSession total;
		List<ProfitSession> history;
	}

	int version;
	long savedAt;
	Map<String, Record> trackers = new LinkedHashMap<>();
	/** The sessions that run, by tracker and place. */
	Map<String, ProfitSession> open = new LinkedHashMap<>();
	/** Sessions that ended and wait for prices. */
	List<ProfitSession> settling = new ArrayList<>();
	/** The Crystal Nucleus run you are on: its time, its costs and how many crystals are placed. */
	ProfitSession run;
	int crystals;
	/** "2026-12-23", then tracker and place. */
	TreeMap<String, Map<String, Day>> days = new TreeMap<>();
	/** The numbers of the sessions booked last. */
	List<String> booked = new ArrayList<>();
	List<Skipped> skipped = new ArrayList<>();
	ProfitSession custom;
	boolean customRunning;
	ProfitSession pendingSave;
	List<ProfitSession> saved = new ArrayList<>();
	Map<String, OldArea> areas;

	// ----- Booking -----

	static String day(long time) {
		return LocalDate.ofInstant(Instant.ofEpochMilli(time), ZoneId.systemDefault()).toString();
	}

	static String openKey(TrackerId tracker, ProfitArea place) {
		return tracker.key() + "@" + (place == null ? "" : place.id());
	}

	private static String dayKey(ProfitSession session) {
		return session.tracker + "@" + session.area;
	}

	Record record(String tracker) {
		return trackers.computeIfAbsent(tracker, k -> new Record());
	}

	boolean isBooked(ProfitSession session) {
		return !session.id.isEmpty() && booked.contains(session.id);
	}

	/** Books a finished session with fixed prices, once: on its tracker and on the day it started. */
	boolean book(ProfitSession session) {
		if (session.isEmpty() || TrackerId.parse(session.tracker) == null || isBooked(session)) {
			return false;
		}
		Record record = record(session.tracker);
		int at = 0;
		while (at < record.history.size() && record.history.get(at).startedAt > session.startedAt) {
			at++;
		}
		record.history.add(at, session);
		while (record.history.size() > MAX_HISTORY) {
			record.history.remove(record.history.size() - 1);
		}
		record.total.merge(session);
		record.total.tracker = session.tracker;
		if (session.inRift()) {
			record.total.area = ProfitArea.RIFT.id();
		}
		record.total.endedAt = 1L;
		days.computeIfAbsent(day(session.startedAt), k -> new LinkedHashMap<>()).computeIfAbsent(dayKey(session), k -> new Day()).add(dayOf(session), 1);
		if (!session.id.isEmpty()) {
			booked.add(session.id);
			while (booked.size() > MAX_BOOKED) {
				booked.remove(0);
			}
		}
		return true;
	}

	/** Takes a booked session out again. */
	boolean unbook(ProfitSession session) {
		Record record = trackers.get(session.tracker);
		if (record == null || !record.history.remove(session)) {
			return false;
		}
		record.total.subtract(session);
		Map<String, Day> rows = days.get(day(session.startedAt));
		Day row = rows == null ? null : rows.get(dayKey(session));
		if (row != null) {
			row.add(dayOf(session), -1);
			if (row.sessions <= 0) {
				rows.remove(dayKey(session));
			}
		}
		if (record.history.isEmpty() && record.total.isEmpty()) {
			trackers.remove(session.tracker);
		}
		return true;
	}

	/** Forgets a tracker: its sessions, its total and its share of every day. */
	void forget(String tracker) {
		trackers.remove(tracker);
		open.values().removeIf(session -> session.tracker.equals(tracker));
		settling.removeIf(session -> session.tracker.equals(tracker));
		for (Map<String, Day> rows : days.values()) {
			rows.keySet().removeIf(key -> key.startsWith(tracker + "@"));
		}
		days.values().removeIf(Map::isEmpty);
	}

	/** What a session is worth, as a row of its day. A finished session has its prices in it; for one that runs they are asked for. */
	static Day dayOf(ProfitSession session) {
		return dayOf(session, ProfitValues.of(session, dev.rngdropfx.config.RngConfig.get().profitInstaSell));
	}

	static Day dayOf(ProfitSession session, ProfitValues.Valuation valuation) {
		Day day = new Day();
		day.activeMs = session.activeMs;
		day.coins = valuation.coins();
		day.bazaar = valuation.bazaarTotal();
		day.auction = valuation.binTotal();
		day.costs = valuation.costs();
		day.motes = valuation.motes();
		day.runs = session.runs;
		day.sessions = 1;
		for (ProfitValues.Row row : valuation.rows()) {
			// The rows come with the most worth first.
			if (day.items.size() >= MAX_DAY_ITEMS) {
				break;
			}
			if (row.market() == ItemPrices.Market.AUCTION || row.market() == ItemPrices.Market.BAZAAR) {
				Sum sum = new Sum(row.name());
				sum.count = row.count();
				sum.value = row.value();
				day.items.put(row.key(), sum);
			}
		}
		return day;
	}

	/** Hears of booked sessions that were put right. */
	interface Corrected {
		void corrected(ProfitSession before, ProfitSession after);
	}

	/**
	 * Takes the drills out of everything that was counted. Until 6.4 one that was put into the inventory could count as
	 * found, with all it is worth. A booked session is booked anew without it, under a number of its own.
	 *
	 * @return how many sessions were put right
	 */
	int dropDrills(Corrected listener) {
		int corrected = 0;
		for (Record record : new ArrayList<>(trackers.values())) {
			for (ProfitSession session : new ArrayList<>(record.history)) {
				if (session.items.keySet().stream().noneMatch(OwnGear::neverDrops) || !unbook(session)) {
					continue;
				}
				ProfitSession right = session.copy();
				right.id = session.id + "d";
				dropDrills(right);
				book(right);
				listener.corrected(session, right);
				corrected++;
			}
		}
		// Sessions too old for the list still stand in the totals and on their days.
		trackers.values().forEach(record -> dropDrills(record.total));
		for (Map<String, Day> rows : days.values()) {
			for (Day day : rows.values()) {
				day.items.entrySet().removeIf(entry -> {
					if (!OwnGear.neverDrops(entry.getKey())) {
						return false;
					}
					day.auction = Math.max(0L, day.auction - entry.getValue().value);
					return true;
				});
			}
		}
		for (ProfitSession session : open.values()) {
			corrected += dropDrills(session);
		}
		for (List<ProfitSession> list : List.of(settling, saved)) {
			for (ProfitSession session : list) {
				corrected += dropDrills(session);
			}
		}
		corrected += custom == null ? 0 : dropDrills(custom);
		corrected += pendingSave == null ? 0 : dropDrills(pendingSave);
		return corrected;
	}

	private static int dropDrills(ProfitSession session) {
		return session.items.keySet().removeIf(OwnGear::neverDrops) ? 1 : 0;
	}

	void skip(String what, long amount, String why, long now) {
		if (amount <= 0) {
			return;
		}
		if (!skipped.isEmpty()) {
			Skipped last = skipped.get(0);
			if (last.what.equals(what) && last.why.equals(why) && now - last.at < 60_000L) {
				last.amount += amount;
				last.at = now;
				return;
			}
		}
		Skipped entry = new Skipped();
		entry.at = now;
		entry.what = what;
		entry.amount = amount;
		entry.why = why;
		skipped.add(0, entry);
		while (skipped.size() > MAX_SKIPPED) {
			skipped.remove(skipped.size() - 1);
		}
	}

	// ----- Reading and writing -----

	/** Mends what an older, hand-edited or half-written file lacks; null gives an empty one. */
	static ProfitData repair(ProfitData read) {
		ProfitData data = read == null ? new ProfitData() : read;
		if (data.trackers == null) {
			data.trackers = new LinkedHashMap<>();
		}
		data.trackers.entrySet().removeIf(entry -> TrackerId.parse(entry.getKey()) == null || entry.getValue() == null);
		for (Record record : data.trackers.values()) {
			if (record.total == null) {
				record.total = new ProfitSession();
			}
			record.total.repair();
			record.history = sessions(record.history);
		}
		if (data.open == null) {
			data.open = new LinkedHashMap<>();
		}
		data.open.values().removeIf(session -> session == null);
		data.open.values().forEach(ProfitSession::repair);
		data.open.values().removeIf(session -> session.trackerId() == null);
		data.settling = sessions(data.settling);
		data.saved = sessions(data.saved);
		if (data.days == null) {
			data.days = new TreeMap<>();
		}
		data.days.values().removeIf(rows -> rows == null);
		for (Map<String, Day> rows : data.days.values()) {
			rows.values().removeIf(day -> day == null);
			for (Day day : rows.values()) {
				if (day.items == null) {
					day.items = new LinkedHashMap<>();
				}
				day.items.values().removeIf(sum -> sum == null || sum.name == null);
			}
		}
		if (data.booked == null) {
			data.booked = new ArrayList<>();
		}
		data.booked.removeIf(id -> id == null);
		if (data.skipped == null) {
			data.skipped = new ArrayList<>();
		}
		data.skipped.removeIf(entry -> entry == null || entry.what == null || entry.why == null);
		if (data.run != null) {
			data.run.repair();
		}
		if (data.custom != null) {
			data.custom.repair();
		} else {
			data.customRunning = false;
		}
		if (data.pendingSave != null) {
			data.pendingSave.repair();
		}
		// What was booked must not run or wait any more: the game stopped between the two.
		Set<String> booked = new HashSet<>(data.booked);
		data.open.values().removeIf(session -> booked.contains(session.id));
		data.settling.removeIf(session -> booked.contains(session.id));
		return data;
	}

	private static List<ProfitSession> sessions(List<ProfitSession> list) {
		List<ProfitSession> sessions = list == null ? new ArrayList<>() : list;
		sessions.removeIf(session -> session == null);
		sessions.forEach(ProfitSession::repair);
		return sessions;
	}

	/**
	 * Takes over the trackers of 5.5 and older. There a place had one tracker for everything that came in, so it becomes
	 * the place's own tracker; that of the Crystal Hollows mixed runs with what lay between them, which nobody can take
	 * apart any more, so it is kept as it was and the Nucleus tracker starts at nothing.
	 *
	 * @return the sessions booked by this, for the journal
	 */
	List<ProfitSession> takeOverAreas() {
		List<ProfitSession> moved = new ArrayList<>();
		if (areas == null) {
			version = VERSION;
			return moved;
		}
		for (Map.Entry<String, OldArea> entry : areas.entrySet()) {
			ProfitArea place = ProfitArea.parse(entry.getKey());
			OldArea old = entry.getValue();
			if (place == null || old == null) {
				continue;
			}
			TrackerId tracker = switch (place) {
				case DUNGEONS -> TrackerId.DUNGEON;
				case KUUDRA -> TrackerId.KUUDRA;
				case RIFT -> TrackerId.RIFT;
				default -> new TrackerId(place.isSlayer() ? Activity.SLAYER : Activity.OTHER, place.id());
			};
			List<ProfitSession> sessions = sessions(old.history);
			ProfitSession known = new ProfitSession();
			sessions.forEach(known::merge);
			if (old.session != null) {
				old.session.repair();
				sessions.add(old.session);
			}
			int number = 0;
			for (ProfitSession session : sessions) {
				if (session.isEmpty()) {
					continue;
				}
				session.tracker = tracker.key();
				session.area = place.isSlayer() ? "" : place.id();
				session.id = "old-" + place.id() + "-" + Long.toString(session.startedAt, 36) + "-" + number++;
				if (session.finished()) {
					if (book(session)) {
						moved.add(session);
					}
				} else {
					session.endedAt = Math.max(session.startedAt, session.lastGainAt);
					settling.add(session);
				}
			}
			// Sessions beyond the last hundred were only in the total: what they made is kept there.
			if (old.total != null) {
				old.total.repair();
				ProfitSession rest = old.total.copy();
				rest.subtract(known);
				if (rest.itemCount() > 0 || rest.coins > 0) {
					Record record = record(tracker.key());
					record.total.merge(rest);
					record.total.tracker = tracker.key();
					record.total.endedAt = 1L;
				}
			}
		}
		areas = null;
		version = VERSION;
		return moved;
	}

	/** A copy of all that still changes, to be written by another thread. Booked sessions change no more, so those are shared. */
	ProfitData snapshot() {
		ProfitData copy = new ProfitData();
		copy.version = VERSION;
		copy.savedAt = savedAt;
		for (Map.Entry<String, Record> entry : trackers.entrySet()) {
			Record record = new Record();
			record.total = entry.getValue().total.copy();
			record.history = new ArrayList<>(entry.getValue().history);
			copy.trackers.put(entry.getKey(), record);
		}
		for (Map.Entry<String, ProfitSession> entry : open.entrySet()) {
			copy.open.put(entry.getKey(), entry.getValue().copy());
		}
		settling.forEach(session -> copy.settling.add(session.copy()));
		copy.run = run == null ? null : run.copy();
		copy.crystals = crystals;
		for (Map.Entry<String, Map<String, Day>> entry : days.entrySet()) {
			Map<String, Day> rows = new LinkedHashMap<>();
			for (Map.Entry<String, Day> row : entry.getValue().entrySet()) {
				Day day = new Day();
				day.add(row.getValue(), 1);
				rows.put(row.getKey(), day);
			}
			copy.days.put(entry.getKey(), rows);
		}
		copy.booked = new ArrayList<>(booked);
		for (Iterator<Skipped> iterator = skipped.iterator(); iterator.hasNext();) {
			Skipped from = iterator.next();
			Skipped to = new Skipped();
			to.at = from.at;
			to.what = from.what;
			to.amount = from.amount;
			to.why = from.why;
			copy.skipped.add(to);
		}
		copy.custom = custom == null ? null : custom.copy();
		copy.customRunning = customRunning;
		copy.pendingSave = pendingSave == null ? null : pendingSave.copy();
		copy.saved = new ArrayList<>(saved);
		return copy;
	}
}
