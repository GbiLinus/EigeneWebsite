package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the books of the profit trackers. It is told what you do and what comes in, and gives every income exactly
 * one owner: the tracker of what you do, in the place where you are. So the sums of the statistics never count
 * anything twice. Only your own tracker counts everything besides, and is not part of the statistics.
 *
 * <p>A Crystal Nucleus run is one entry: its loot bundle, what it used up and how long it took. What you mine, find
 * and earn between the crystals belongs to the mining trackers or to the Crystal Hollows, never to the run.
 *
 * <p>Nothing in here knows the game, so all of it can be tested.
 */
final class ProfitBook {
	/** What comes in within this time after the last sign of an action belongs to it. */
	static final long OWNER_MS = 120_000L;
	/** Without a sign and without income for this long a session ends. */
	static final long SESSION_GAP_MS = 10L * 60_000L;
	/** Items of a bundle or chest picked up within this time are not counted a second time. */
	static final long EXPECT_MS = 5L * 60_000L;
	/** Items that left the sacks wait this long for what a compactor made of them. */
	private static final long EARLY_MS = 5_000L;
	/** A sack line tells of the last 30 seconds, and may come a moment late. */
	private static final long SACK_LINE_MS = 35_000L;
	/** Nucleus runs with a shorter break than this between them are shown together. */
	static final long RUN_GAP_MS = 2L * 60L * 60_000L;
	/** So long after its end a session waits for the price of an item no market has shown yet. */
	private static final long UNKNOWN_WAIT_MS = 3L * 60_000L;
	/** And so long at most for prices at all, when there is no internet. */
	private static final long PRICE_WAIT_MS = 7L * 24L * 60L * 60_000L;

	/** Hears of booked sessions, to write them into the journal. */
	interface Listener {
		void booked(ProfitSession session);
	}

	final ProfitData data;
	final ActivityDetector detector;
	private final ProfitValues.Prices prices;
	private final Listener listener;
	private final SessionLedger ledger = new SessionLedger();
	private SessionLedger customLedger = new SessionLedger();
	private ProfitSession customOf;
	/** Items of loot bundles and chests not picked up yet: how many and since when. */
	private final Map<String, long[]> expected = new HashMap<>();
	/** What comes in without being found: bought, crafted, collected, or moved to the sacks by hand. */
	final Foreign foreign = new Foreign();
	/** What came in lately and may have been made of other items by a compactor. */
	private final Compactor compactor = new Compactor();
	/** Items that left the sacks before what they became was seen: how many and since when. */
	private final Map<String, long[]> leftEarly = new HashMap<>();
	/** Shares of a compacted item that were made of items not counted here, until they make a whole one. */
	private final Map<String, Double> notFound = new HashMap<>();
	private final Map<String, Double> notFoundCustom = new HashMap<>();
	private Set<String> off = Set.of();
	private ProfitArea place;
	private ProfitArea slayer;
	private TrackerId lastOwner;
	private long lastOwnerAt = Long.MIN_VALUE / 4;
	private long lastRunAt = Long.MIN_VALUE / 4;
	private long lastCrystalAt = Long.MIN_VALUE / 4;
	private long inHollowsAt = Long.MIN_VALUE / 4;
	/** Books of the last bundle that are named only when they are picked up. */
	private int booksToCome;
	/** When the chat last said a quest began, until its cost is booked; 0 for none. */
	private long questBegunAt;
	private boolean slainUnclaimed;
	/** When you last did something with your hands, whatever it was, and when you last clicked in a menu or were on your island. */
	private long busyAt = Long.MIN_VALUE / 4;
	private long menuClickAt = Long.MIN_VALUE / 4;
	private long onIslandAt = Long.MIN_VALUE / 4;
	private boolean changed;

	ProfitBook(ProfitData data, ProfitValues.Prices prices, Listener listener) {
		this.data = data;
		this.prices = prices;
		this.listener = listener;
		this.detector = new ActivityDetector(this::addTime);
	}

	/** Whether something is to be written since the last question. */
	boolean takeChanged() {
		boolean was = changed;
		changed = false;
		return was;
	}

	void changed() {
		changed = true;
	}

	/** The trackers that are switched off, by key. */
	void setOff(Set<String> off) {
		this.off = off;
	}

	boolean isOff(TrackerId tracker) {
		return off.contains(tracker.key()) || off.contains(tracker.activity().name());
	}

	/** The item list is there or changed: running sessions are filed by its IDs. */
	boolean rekey(java.util.function.UnaryOperator<String> keys) {
		boolean any = false;
		for (ProfitSession session : unbooked()) {
			any |= session.rekey(keys);
		}
		for (ProfitSession session : new ProfitSession[] {data.custom, data.run}) {
			any |= session != null && session.rekey(keys);
		}
		return any;
	}

	ProfitArea place() {
		return place;
	}

	// ----- Where you are and what you do -----

	void at(ProfitArea place, ProfitArea slayer, long now) {
		if (place != this.place) {
			this.place = place;
			detector.pause();
		}
		this.slayer = slayer;
		if (place == ProfitArea.CRYSTAL_HOLLOWS) {
			inHollowsAt = now;
		} else if (place == ProfitArea.PRIVATE_ISLAND) {
			onIslandAt = now;
		}
	}

	/** You clicked something in a menu, which may bring items that were not found. */
	void menuClicked(long now) {
		menuClickAt = now;
	}

	/** You work on a block; {@code block} is its name without "minecraft:". */
	void dig(String block, long position, long now) {
		busyAt = now;
		if (background() != null && place != ProfitArea.RIFT) {
			return;
		}
		Gather gather = Gather.ofBlock(block, place);
		if (gather != null && !isOff(TrackerId.of(gather))) {
			detector.dig(TrackerId.of(gather), position, now);
		}
	}

	/** Your rod is cast; asked once a second. */
	void fish(long now) {
		busyAt = now;
		if (place == null || background() != null) {
			return;
		}
		sign(TrackerId.of(Activity.FISHING, place), 1, now);
	}

	/** You hit a mob ({@code weight} 1) or got combat experience for a kill (2). */
	void fight(int weight, long now) {
		busyAt = now;
		TrackerId tracker = slayer != null ? new TrackerId(Activity.SLAYER, slayer.id()) : place == null || background() != null ? null
				: TrackerId.of(Activity.COMBAT, place);
		if (tracker != null && !isOff(tracker)) {
			// A slayer quest says by itself what you fight for.
			detector.fight(tracker, slayer != null ? weight + 1 : weight, now);
		}
	}

	private void sign(TrackerId tracker, int weight, long now) {
		if (!isOff(tracker)) {
			detector.sign(tracker, weight, now);
		}
	}

	/** Skill experience over the hotbar: "Mining", "Farming", "Foraging", "Fishing" or "Combat". */
	void skill(String skill, long now) {
		Activity activity = switch (skill) {
			case "Mining" -> Activity.MINING;
			case "Farming" -> Activity.FARMING;
			case "Foraging" -> Activity.FORAGING;
			case "Fishing" -> Activity.FISHING;
			case "Combat" -> Activity.COMBAT;
			default -> null;
		};
		if (activity == null) {
			return;
		}
		busyAt = now;
		if (activity == Activity.COMBAT) {
			fight(2, now);
		} else if (activity == Activity.FISHING) {
			if (place != null && background() == null) {
				sign(TrackerId.of(Activity.FISHING, place), 2, now);
			}
		} else {
			// The line does not say what you gather: it only keeps going what is already known.
			TrackerId current = detector.current(ActivityDetector.IDLE_MS, now);
			if (current != null && current.activity() == activity) {
				detector.sign(current, 1, now);
			}
		}
	}

	/** Where the place itself is the action: a dungeon, Kuudra, a visit to the Rift. */
	private TrackerId background() {
		if (place == null) {
			return null;
		}
		return switch (place) {
			case DUNGEONS -> TrackerId.DUNGEON;
			case KUUDRA -> TrackerId.KUUDRA;
			case RIFT -> TrackerId.RIFT;
			default -> null;
		};
	}

	/** Called about once a second; {@code moving} is whether you went anywhere lately, {@code elapsed} the time since the last call. */
	void second(boolean moving, long elapsed, long now) {
		TrackerId background = background();
		if (background != null && moving && !isOff(background)) {
			TrackerId current = detector.current(10_000L, now);
			if (current == null || current.equals(background)) {
				detector.sign(background, 1, now);
			}
		}
		if (place == ProfitArea.CRYSTAL_HOLLOWS && moving && !isOff(TrackerId.NUCLEUS) && detector.current(10_000L, now) == null) {
			// On the way to the crystals. While you mine or fish there, the run stands still.
			run(now).activeMs += Math.min(2_000L, Math.max(0L, elapsed));
			data.run.lastActionAt = now;
			changed = true;
		} else if (data.run != null && data.crystals == 0 && data.run.costs.isEmpty() && now - Math.max(inHollowsAt, data.run.lastActionAt) > 30L * 60_000L) {
			// It never began.
			data.run = null;
		}
		if (data.custom != null && data.customRunning) {
			data.custom.activeMs += Math.min(2_000L, Math.max(0L, elapsed));
			changed = true;
		}
		endSessions(now);
		settle(now);
	}

	private void addTime(TrackerId tracker, long ms, long at) {
		ProfitSession session = session(tracker, at);
		if (session != null) {
			session.activeMs += ms;
			session.lastActionAt = at;
			changed = true;
		}
	}

	// ----- Whose it is -----

	/** The tracker an item or coins belong to; null if they count nowhere. {@code late} for the sacks, which report up to 30 s later. */
	TrackerId owner(String id, boolean late, long now) {
		TrackerId background = background();
		if (background != null && place != ProfitArea.RIFT) {
			return background;
		}
		TrackerId current = detector.current(OWNER_MS, now);
		Gather gather = Gather.ofItem(id);
		if (gather != null && (gather.activity() == Activity.RIFT) != (place == ProfitArea.RIFT)) {
			gather = null;
		}
		if (gather != null) {
			TrackerId its = TrackerId.of(gather);
			if (its.equals(current) || detector.recent(its, OWNER_MS, now)) {
				return its;
			}
			if (current == null || current.equals(TrackerId.RIFT)) {
				// Blocks the mod does not know, or a tool that breaks them from afar: what comes in says what you do.
				if (place == null || place == ProfitArea.PRIVATE_ISLAND) {
					return null;
				}
				return its;
			}
		}
		if (current != null) {
			return current;
		}
		if (late && lastOwner != null && now - lastOwnerAt < OWNER_MS) {
			return lastOwner;
		}
		if (background != null) {
			return background;
		}
		return place == null || place == ProfitArea.PRIVATE_ISLAND ? null : new TrackerId(Activity.OTHER, place.id());
	}

	/** The running session of a tracker, made if there is none; null if the tracker is off. */
	ProfitSession session(TrackerId tracker, long now) {
		if (tracker == null || isOff(tracker)) {
			return null;
		}
		ProfitSession here = data.open.get(ProfitData.openKey(tracker, place));
		if (here != null && !ended(here, now)) {
			return here;
		}
		// Just left the place: what comes in now still belongs to the session there.
		ProfitSession latest = null;
		for (ProfitSession session : data.open.values()) {
			if (session.tracker.equals(tracker.key()) && now - session.lastActionAt < OWNER_MS && (latest == null || session.lastActionAt > latest.lastActionAt)) {
				latest = session;
			}
		}
		if (latest != null && !detector.recent(tracker, 1_000L, now)) {
			return latest;
		}
		if (here != null) {
			end(here);
		}
		ProfitArea where = tracker.equals(TrackerId.DUNGEON) ? ProfitArea.DUNGEONS : tracker.equals(TrackerId.KUUDRA) ? ProfitArea.KUUDRA : place;
		ProfitSession session = new ProfitSession(tracker, where, now);
		data.open.put(ProfitData.openKey(tracker, where), session);
		return session;
	}

	private ProfitSession custom() {
		if (data.custom == null || !data.customRunning) {
			return null;
		}
		if (customOf != data.custom) {
			customOf = data.custom;
			customLedger = new SessionLedger();
		}
		return data.custom;
	}

	// ----- What comes in and goes out -----

	/** Items came in: {@code sacks} if straight into the sacks. */
	void gain(String key, String id, String name, long count, boolean sacks, long now) {
		long left = count;
		for (Foreign.Taken taken : foreign.take(key, count, sacks, now)) {
			left -= taken.count();
			if (!taken.why().equals(Foreign.MOVED)) {
				data.skip(name, taken.count(), taken.why(), now);
			}
		}
		left = left > 0 ? take(expected, key, left, EXPECT_MS, now) : 0L;
		if (sacks && left > 0 && isDoubtful(key, now)) {
			data.skip(name, left, "menu", now);
			left = 0L;
		}
		if (left < count) {
			changed = true;
		}
		if (left <= 0) {
			return;
		}
		compactor.cameIn(key, left, now);
		if (booksToCome > 0 && key.startsWith("ENCHANTMENT_") && now - lastRunAt < EXPECT_MS) {
			ProfitSession run = lastRun();
			if (run != null && !data.isBooked(run)) {
				booksToCome--;
				run.add(key, id, name, left, now);
				ProfitSession custom = custom();
				if (custom != null) {
					custom.add(key, id, name, left, now);
				}
				changed = true;
				return;
			}
		}
		TrackerId owner = owner(key, sacks, now);
		ProfitSession session = session(owner, now);
		if (session != null) {
			long back = ledger.gain(session, key, id, name, left, now);
			if (data.run != null) {
				data.run.refund(key, back);
			}
			if (back < left) {
				own(owner, now);
				TrackerId current = detector.current(OWNER_MS, now);
				if (!sacks && owner.gather() != null && (current == null || current.equals(TrackerId.RIFT))) {
					detector.sign(owner, 1, now);
				}
			}
		}
		ProfitSession custom = custom();
		if (custom != null) {
			customLedger.gain(custom, key, id, name, left, now);
		}
		for (String of : Compactor.madeOf(key)) {
			long[] early = leftEarly.remove(of);
			if (early != null && now - early[1] < EARLY_MS) {
				compacted(of, early[0], now);
			}
		}
		changed = true;
	}

	/**
	 * Whether the sacks got something no action explains, right after you used a menu or were on your island: bought,
	 * crafted, or from a minion. Of what is gathered only the material you work on is a find then.
	 */
	private boolean isDoubtful(String key, long now) {
		if (place == ProfitArea.DUNGEONS || place == ProfitArea.KUUDRA || place == ProfitArea.RIFT) {
			return false;
		}
		boolean menu = now - menuClickAt < SACK_LINE_MS;
		if (!menu && now - onIslandAt >= SACK_LINE_MS) {
			return false;
		}
		if (now - busyAt >= SACK_LINE_MS) {
			return true;
		}
		Gather gather = Gather.ofItem(key);
		TrackerId current = detector.current(OWNER_MS, now);
		return gather != null && current != null && current.activity().gathers() && !detector.recent(TrackerId.of(gather), OWNER_MS, now);
	}

	/** Items went into the sacks ({@code count} above 0) or left them. */
	record SackChange(String key, String id, String name, long count) {
	}

	/**
	 * Books a sack line. What left the sacks only matters if a compactor made something of it that came in: then what
	 * was counted before comes off. What was taken out or sold stays counted, it was found all the same.
	 */
	void sacks(List<SackChange> changes, long now) {
		for (SackChange change : changes) {
			if (change.count() > 0) {
				gain(change.key(), change.id(), change.name(), change.count(), true, now);
			}
		}
		// What was compacted twice shows only where it began: the highest tier first.
		List<SackChange> gone = new ArrayList<>(changes.stream().filter(change -> change.count() < 0).toList());
		gone.sort(java.util.Comparator.comparingInt((SackChange change) -> Compactor.tier(change.key())).reversed());
		for (SackChange change : gone) {
			long rest = compacted(change.key(), -change.count(), now);
			if (rest > 0) {
				leftEarly.put(change.key(), new long[] {rest, now});
			}
		}
		foreign.lineDone(changes.stream().anyMatch(change -> change.count() > 0), now);
	}

	/**
	 * Items left: those a compactor made into something that came in lately come off again. Were they never counted
	 * (they lay in the sacks before), what was made of them is no find either.
	 *
	 * @return how many of them left for another reason
	 */
	private long compacted(String key, long count, long now) {
		List<Compactor.Used> used = compactor.left(key, count, now);
		if (used.isEmpty()) {
			return count;
		}
		long all = Math.min(count, Math.round(used.stream().mapToDouble(Compactor.Used::amount).sum()));
		if (all <= 0) {
			return count;
		}
		takeBack(key, all, used, notFound, this::uncount);
		ProfitSession custom = custom();
		if (custom != null) {
			takeBack(key, all, used, notFoundCustom, custom::remove);
		}
		changed = true;
		return count - all;
	}

	/** Takes up to so many of an item off again; returns how many had been counted. */
	private interface Remover {
		long remove(String key, long count);
	}

	private static void takeBack(String key, long count, List<Compactor.Used> used, Map<String, Double> shares, Remover from) {
		double old = count - from.remove(key, count);
		for (Compactor.Used part : used) {
			double share = Math.min(old, part.amount());
			if (share <= 0.0) {
				break;
			}
			old -= share;
			double sum = shares.getOrDefault(part.out(), 0.0) + share / part.per();
			long whole = Math.round(sum);
			if (whole > 0L) {
				from.remove(part.out(), whole);
			}
			shares.put(part.out(), sum - whole);
		}
	}

	/** Takes items off the running sessions, the last used first; returns how many were counted there. */
	private long uncount(String key, long count) {
		long left = count;
		List<ProfitSession> sessions = new ArrayList<>(data.open.values());
		sessions.sort((a, b) -> Long.compare(b.lastGainAt, a.lastGainAt));
		for (ProfitSession session : sessions) {
			if (left > 0) {
				left -= session.remove(key, left);
			}
		}
		return count - left;
	}

	private void own(TrackerId owner, long now) {
		if (owner.activity() != Activity.OTHER) {
			lastOwner = owner;
			lastOwnerAt = now;
		}
	}

	/**
	 * Items went out without a menu: used up, eaten, dropped or made into something else by a compactor. What came in
	 * at the same time has to be told first.
	 */
	void loss(String key, String name, long lost, long now) {
		long count = compacted(key, lost, now);
		if (count <= 0) {
			return;
		}
		long left = count - uncount(key, count);
		boolean cost = place == ProfitArea.CRYSTAL_HOLLOWS && RunCosts.isCost(key);
		if (left > 0) {
			ledger.gone(key, left, now);
			if (cost && !isOff(TrackerId.NUCLEUS)) {
				run(now).spend(key, key, name, left, now);
				lastCrystalAt = now;
			}
		}
		ProfitSession custom = custom();
		if (custom != null) {
			customLedger.loss(custom, key, name, count, cost, now);
		}
		changed = true;
	}

	/** Items were thrown out of the open inventory: they count as what they were, but not again when they are picked up. */
	void thrownOut(String key, long count, long now) {
		ledger.gone(key, count, now);
		if (custom() != null) {
			customLedger.gone(key, count, now);
		}
	}

	/** Items left the inventory in the menu of a sack: when the sacks report them, they were only moved there. */
	void movedInMenu(String key, long count, long now) {
		foreign.toSacks(key, count, Foreign.MOVED, now);
	}

	private static long take(Map<String, long[]> waiting, String key, long count, long within, long now) {
		for (Iterator<long[]> iterator = waiting.values().iterator(); iterator.hasNext();) {
			if (now - iterator.next()[1] > within) {
				iterator.remove();
			}
		}
		long[] entry = waiting.get(key);
		if (entry == null) {
			return count;
		}
		long taken = Math.min(entry[0], count);
		entry[0] -= taken;
		if (entry[0] <= 0) {
			waiting.remove(key);
		}
		return count - taken;
	}

	/** The purse grew. */
	void coins(long amount, long now) {
		TrackerId owner = owner("", false, now);
		ProfitSession session = session(owner, now);
		if (session != null) {
			session.addCoins(amount, now);
			own(owner, now);
		}
		ProfitSession custom = custom();
		if (custom != null) {
			custom.addCoins(amount, now);
		}
		changed = true;
	}

	/** The Rift's purse grew. */
	void motes(long amount, long now) {
		TrackerId owner = owner("", false, now);
		ProfitSession session = session(owner, now);
		if (session != null && session.inRift()) {
			session.addMotes(amount, now);
			own(owner, now);
		}
		ProfitSession custom = custom();
		if (custom != null) {
			custom.addMotes(amount, now);
		}
		changed = true;
	}

	// ----- Slayer quests -----

	/** The chat says a quest began. Its boss and tier come from the sidebar a moment later. */
	void questBegun(long now) {
		questBegunAt = now;
	}

	/** Books what the quest that just began cost, once the sidebar shows it. */
	void questShown(int tier, PurseWatch coins, PurseWatch motes, long now) {
		if (questBegunAt == 0L || slayer == null || tier <= 0) {
			return;
		}
		boolean late = now - questBegunAt > 60_000L;
		questBegunAt = 0L;
		if (late) {
			return;
		}
		long price = SlayerCosts.of(slayer, tier);
		ProfitSession session = session(new TrackerId(Activity.SLAYER, slayer.id()), now);
		if (price <= 0L) {
			return;
		}
		boolean rift = slayer == ProfitArea.SLAYER_RIFTSTALKER;
		long paid = (rift ? motes : coins).paidFor(price, now);
		for (ProfitSession each : new ProfitSession[] {session, custom()}) {
			if (each != null && rift) {
				each.spentMotes += paid;
			} else if (each != null) {
				each.spent += paid;
			}
		}
		changed = true;
	}

	/** A boss is dead ({@code slain}) or its quest was handed in: one boss, whichever line comes first. */
	void questDone(boolean slain, long now) {
		if (!slain && slainUnclaimed) {
			slainUnclaimed = false;
			return;
		}
		slainUnclaimed = slain;
		TrackerId tracker = slayer != null ? new TrackerId(Activity.SLAYER, slayer.id()) : lastOwner != null && lastOwner.activity() == Activity.SLAYER ? lastOwner : null;
		ProfitSession session = session(tracker, now);
		if (session != null) {
			session.addRun(now);
		}
		if (custom() != null) {
			custom().addRun(now);
		}
		changed = true;
	}

	// ----- Reward chests -----

	/** A reward chest was opened. */
	void chest(RewardChest chest, KeyFinder keys, long now) {
		TrackerId tracker = chest.kuudra() ? TrackerId.KUUDRA : TrackerId.DUNGEON;
		List<ProfitSession> sessions = new ArrayList<>();
		if (!isOff(tracker)) {
			sessions.add(session(tracker, now));
		}
		if (custom() != null) {
			sessions.add(custom());
		}
		for (ProfitSession session : sessions) {
			session.addRun(now);
			session.spent += chest.coins();
			for (RewardChest.Loot key : chest.keys()) {
				String id = keys.key(key);
				session.spend(id, id, key.name(), key.count(), now);
			}
			for (RewardChest.Loot loot : chest.loot()) {
				String id = keys.key(loot);
				session.add(id, keys.id(loot), loot.name(), loot.count(), now);
			}
		}
		for (RewardChest.Loot loot : chest.loot()) {
			expect(keys.key(loot), loot.count(), now);
		}
		changed = true;
	}

	/** Finds the ID of a named item; the game's item list in the game, a table in the tests. */
	interface KeyFinder {
		String key(RewardChest.Loot loot);

		String id(RewardChest.Loot loot);
	}

	private void expect(String key, long count, long now) {
		expected.merge(key, new long[] {count, now}, (a, b) -> new long[] {a[0] + b[0], now});
	}

	// ----- Crystal Nucleus runs -----

	private ProfitSession run(long now) {
		if (data.run == null) {
			data.run = new ProfitSession(TrackerId.NUCLEUS, ProfitArea.CRYSTAL_HOLLOWS, now);
			data.crystals = 0;
		}
		return data.run;
	}

	/** A crystal was placed in the Nucleus. */
	void crystal(long now) {
		if (isOff(TrackerId.NUCLEUS)) {
			return;
		}
		run(now);
		data.crystals = Math.min(5, data.crystals + 1);
		lastCrystalAt = now;
		changed = true;
	}

	/**
	 * A run ended with its loot bundle. It becomes one entry of the Nucleus tracker, with what it used up and its time.
	 *
	 * @param books how many books are in it that the chat does not name
	 * @return the run, or null if the tracker is off
	 */
	ProfitSession nucleusRun(List<RewardChest.Loot> loot, int books, KeyFinder keys, java.util.function.Predicate<String> picked, long now) {
		ProfitSession run = null;
		if (!isOff(TrackerId.NUCLEUS)) {
			run = run(now);
			data.run = null;
			data.crystals = 0;
		}
		for (ProfitSession session : new ProfitSession[] {run, custom()}) {
			if (session == null) {
				continue;
			}
			session.addRun(now);
			for (RewardChest.Loot reward : loot) {
				session.add(keys.key(reward), keys.id(reward), reward.name(), reward.count(), now);
			}
		}
		for (RewardChest.Loot reward : loot) {
			if (picked.test(reward.name())) {
				expect(keys.key(reward), reward.count(), now);
			}
		}
		booksToCome = books;
		lastRunAt = now;
		changed = true;
		if (run != null) {
			run.endedAt = now;
			data.settling.add(run);
		}
		return run;
	}

	private ProfitSession lastRun() {
		for (int i = data.settling.size() - 1; i >= 0; i--) {
			if (data.settling.get(i).tracker.equals(TrackerId.NUCLEUS.key())) {
				return data.settling.get(i);
			}
		}
		return null;
	}

	/** All finished runs, the newest first. */
	List<ProfitSession> runs() {
		List<ProfitSession> runs = new ArrayList<>();
		for (int i = data.settling.size() - 1; i >= 0; i--) {
			if (data.settling.get(i).tracker.equals(TrackerId.NUCLEUS.key())) {
				runs.add(data.settling.get(i));
			}
		}
		ProfitData.Record record = data.trackers.get(TrackerId.NUCLEUS.key());
		if (record != null) {
			runs.addAll(record.history);
		}
		return runs;
	}

	/** The runs you did in one go, together: those with less than two hours between them, up to now. */
	ProfitSession runsInARow(long now) {
		ProfitSession together = new ProfitSession(ProfitArea.CRYSTAL_HOLLOWS.id(), "", now);
		together.tracker = TrackerId.NUCLEUS.key();
		// Its prices are those of its runs.
		together.endedAt = now;
		long next = now;
		for (ProfitSession run : runs()) {
			if (next - run.endedAt > RUN_GAP_MS) {
				break;
			}
			together.merge(priced(run));
			together.startedAt = run.startedAt;
			next = run.endedAt - run.activeMs;
		}
		return together;
	}

	// ----- Ending and booking -----

	private boolean ended(ProfitSession session, long now) {
		return now - Math.max(session.lastActionAt, session.lastGainAt) > SESSION_GAP_MS;
	}

	private void endSessions(long now) {
		for (ProfitSession session : new ArrayList<>(data.open.values())) {
			if (ended(session, now)) {
				end(session);
			}
		}
	}

	/** Ends a running session; it is booked as soon as its prices are there. */
	void end(ProfitSession session) {
		if (!data.open.values().remove(session)) {
			return;
		}
		changed = true;
		if (session.isEmpty()) {
			return;
		}
		session.endedAt = Math.max(session.startedAt + 1L, Math.max(session.lastActionAt, session.lastGainAt));
		data.settling.add(session);
	}

	/** Books the ended sessions whose prices are known. */
	void settle(long now) {
		for (Iterator<ProfitSession> iterator = data.settling.iterator(); iterator.hasNext();) {
			ProfitSession session = iterator.next();
			long waited = now - session.endedAt;
			boolean nucleus = session.tracker.equals(TrackerId.NUCLEUS.key());
			if (nucleus && booksToCome > 0 && waited < EXPECT_MS) {
				continue;
			}
			if (waited < PRICE_WAIT_MS && !ProfitValues.ready(session, prices, waited < UNKNOWN_WAIT_MS)) {
				continue;
			}
			ProfitValues.freeze(session, dev.rngdropfx.config.RngConfig.get().profitInstaSell, prices);
			ProfitValues.close(session);
			iterator.remove();
			if (data.book(session)) {
				listener.booked(session);
			}
			changed = true;
		}
	}

	/** A copy with the prices of now in it, to be added to booked ones. */
	ProfitSession priced(ProfitSession session) {
		if (!data.settling.contains(session) && !data.open.containsValue(session)) {
			return session;
		}
		ProfitSession copy = session.copy();
		ProfitValues.freeze(copy, dev.rngdropfx.config.RngConfig.get().profitInstaSell, prices);
		return copy;
	}

	/** Everything a tracker counted: what is booked, what waits and what runs. */
	ProfitSession total(TrackerId tracker) {
		ProfitSession total = new ProfitSession("", "", 0L);
		total.tracker = tracker.key();
		total.endedAt = 1L;
		ProfitData.Record record = data.trackers.get(tracker.key());
		if (record != null) {
			total.area = record.total.area;
			total.merge(record.total);
		}
		for (ProfitSession session : unbooked()) {
			if (session.tracker.equals(tracker.key())) {
				total.area = session.inRift() ? session.area : total.area;
				total.merge(priced(session));
			}
		}
		return total;
	}

	/** The sessions that run or wait for prices. */
	List<ProfitSession> unbooked() {
		List<ProfitSession> sessions = new ArrayList<>(data.open.values());
		sessions.addAll(data.settling);
		return sessions;
	}

	/** Every tracker that ever counted something, with its total; the most recently used first. */
	Map<TrackerId, ProfitSession> totals() {
		Map<TrackerId, ProfitSession> totals = new LinkedHashMap<>();
		Map<String, Long> last = new HashMap<>();
		data.trackers.forEach((key, record) -> last.merge(key, record.total.lastGainAt, Math::max));
		for (ProfitSession session : unbooked()) {
			if (!session.isEmpty()) {
				last.merge(session.tracker, Math.max(session.lastGainAt, session.lastActionAt), Math::max);
			}
		}
		last.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).forEach(entry -> {
			TrackerId tracker = TrackerId.parse(entry.getKey());
			if (tracker != null) {
				totals.put(tracker, total(tracker));
			}
		});
		return totals;
	}

	// ----- What the screen shows -----

	/**
	 * The tracker to show, or null for none: the Nucleus tracker for a minute after a run (ten seconds if you
	 * start something else), else that of what you do, until
	 * {@code hideAfter} after its last sign; on the way to the crystals the Nucleus tracker again.
	 */
	TrackerId shown(long hideAfter, long now) {
		TrackerId current = detector.current(hideAfter, now);
		boolean somethingNew = current != null && detector.last(current) > lastRunAt && now - lastRunAt > 10_000L;
		if (now - lastRunAt < 60_000L && !somethingNew && !isOff(TrackerId.NUCLEUS)) {
			return TrackerId.NUCLEUS;
		}
		if (current != null) {
			return current;
		}
		if (place == ProfitArea.CRYSTAL_HOLLOWS && now - lastCrystalAt < Math.max(hideAfter, 180_000L)) {
			return TrackerId.NUCLEUS;
		}
		return null;
	}

	/** The tracker last used in the place where you are; for those who want it on the screen all the time. */
	TrackerId lastHere() {
		ProfitSession latest = null;
		for (ProfitSession session : data.open.values()) {
			if (session.place() == place && place != null && (latest == null || session.lastActionAt > latest.lastActionAt)) {
				latest = session;
			}
		}
		if (latest == null && place == ProfitArea.CRYSTAL_HOLLOWS && data.run != null && !isOff(TrackerId.NUCLEUS)) {
			return TrackerId.NUCLEUS;
		}
		return latest == null ? null : latest.trackerId();
	}

	/** What a tracker shows on the screen: its running session, for the Nucleus the runs done in a row. */
	ProfitSession showing(TrackerId tracker, long now) {
		if (tracker.equals(TrackerId.NUCLEUS)) {
			return runsInARow(now);
		}
		ProfitSession best = data.open.get(ProfitData.openKey(tracker, place));
		if (best != null) {
			return best;
		}
		for (ProfitSession session : data.open.values()) {
			if (session.tracker.equals(tracker.key()) && (best == null || session.lastActionAt > best.lastActionAt)) {
				best = session;
			}
		}
		return best;
	}

	/** Another world: what is in the hands and purses starts anew. */
	void worldChanged() {
		detector.pause();
		leftEarly.clear();
	}
}
