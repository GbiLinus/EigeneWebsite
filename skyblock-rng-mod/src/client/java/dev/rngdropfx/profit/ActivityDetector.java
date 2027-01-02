package dev.rngdropfx.profit;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Finds out what you do from what you do with your hands: the blocks you break, a cast rod, the skill experience over
 * the hotbar, the mobs you hit. One action starts only after some evidence (three blocks, two kills, three seconds at
 * the rod), so an ore broken on the way starts nothing, and only one is the current one at a time.
 *
 * <p>It also measures the time. The time between two signs of the same action counts; a break longer than
 * {@link #IDLE_MS} does not, and neither does the time after the last sign. So waiting, talking or an evening at the
 * Auction House never lowers the coins an hour.
 */
final class ActivityDetector {
	/** A longer break than this between two signs of an action does not count as time for it. */
	static final long IDLE_MS = 60_000L;
	/** Evidence older than this is forgotten. */
	static final long WINDOW_MS = 12_000L;
	/** This much evidence starts an action. */
	static final int START = 3;
	/** An action with a sign this fresh is only pushed aside by more evidence than it has itself. */
	static final long BUSY_MS = 4_000L;
	/** For so long after breaking blocks, hitting a mob is part of it: a Goblin at the vein, a pest on the farm. */
	static final long SIDE_FIGHT_MS = 30_000L;
	/** Working on one block counts as evidence once in this time. */
	private static final long SAME_BLOCK_MS = 1_000L;

	/** Takes the time an action lasted. */
	interface Clock {
		/** {@code ms} more of the action, the last sign of which came at {@code at}. */
		void add(TrackerId tracker, long ms, long at);
	}

	private record Hit(TrackerId tracker, long at, int weight) {
	}

	private final Clock clock;
	private final Deque<Hit> hits = new ArrayDeque<>();
	private final Map<TrackerId, Long> lastAt = new HashMap<>();
	private TrackerId current;
	private long block = Long.MIN_VALUE;
	private long blockAt;

	ActivityDetector(Clock clock) {
		this.clock = clock;
	}

	/** You work on a block of a material. */
	void dig(TrackerId tracker, long position, long now) {
		boolean counts = position != block || now - blockAt >= SAME_BLOCK_MS;
		if (counts) {
			block = position;
			blockAt = now;
		}
		sign(tracker, counts ? 1 : 0, now);
	}

	/** You fight; {@code weight} 1 for a hit, 2 for a kill. */
	void fight(TrackerId tracker, int weight, long now) {
		if (current != null && !current.equals(tracker) && (current.activity().gathers() || current.activity() == Activity.FISHING)
				&& tracker.activity() == Activity.COMBAT && now - last(current) < SIDE_FIGHT_MS) {
			return;
		}
		sign(tracker, weight, now);
	}

	/** A sign of an action, with how much evidence it is: 0 only keeps it going. */
	void sign(TrackerId tracker, int weight, long now) {
		if (tracker == null) {
			return;
		}
		expire(now);
		if (weight > 0) {
			hits.addLast(new Hit(tracker, now, weight));
		}
		if (tracker.equals(current)) {
			long gap = now - last(tracker);
			if (gap > 0 && gap <= IDLE_MS) {
				clock.add(tracker, gap, now);
			} else if (gap > IDLE_MS) {
				clock.add(tracker, 0L, now);
			}
			lastAt.put(tracker, now);
			return;
		}
		int evidence = evidence(tracker);
		// Being in the Rift is no action of its own: whatever you do there goes first.
		boolean busy = current != null && !current.equals(TrackerId.RIFT) && now - last(current) < BUSY_MS;
		if (evidence >= START && (!busy || evidence > evidence(current))) {
			long first = now;
			for (Hit hit : hits) {
				if (hit.tracker().equals(tracker)) {
					first = hit.at();
					break;
				}
			}
			// The time that already counted for the other action does not count again.
			first = Math.max(first, current == null ? first : last(current));
			current = tracker;
			lastAt.put(tracker, now);
			clock.add(tracker, Math.max(0L, now - first), now);
		}
	}

	private int evidence(TrackerId tracker) {
		int sum = 0;
		for (Hit hit : hits) {
			if (hit.tracker().equals(tracker)) {
				sum += hit.weight();
			}
		}
		return sum;
	}

	private void expire(long now) {
		Iterator<Hit> iterator = hits.iterator();
		while (iterator.hasNext() && now - iterator.next().at() > WINDOW_MS) {
			iterator.remove();
		}
	}

	/** The action you do now, or null when its last sign is more than {@code within} ago. */
	TrackerId current(long within, long now) {
		return current != null && now - last(current) <= within ? current : null;
	}

	/** When the last sign of an action came; long ago for one never seen. */
	long last(TrackerId tracker) {
		return lastAt.getOrDefault(tracker, Long.MIN_VALUE / 4);
	}

	/** Whether an action was going on within this time. */
	boolean recent(TrackerId tracker, long within, long now) {
		return now - last(tracker) <= within;
	}

	/** Starts over: another world, another place. The times stay, for what comes in late. */
	void pause() {
		hits.clear();
		current = null;
		block = Long.MIN_VALUE;
	}
}
