package dev.rngdropfx.profit;

/**
 * Watches a purse in the sidebar. Only what it grows by while you act counts: not while a menu is open or just
 * closed (selling, trading, the bank), not after a change of world or profile, and not a jump no action makes.
 */
final class PurseWatch {
	private final long tooMuch;
	private long last = -1L;
	private long skipped;
	/** What was paid lately without a menu, and when: a slayer quest that starts by itself. */
	private long paid;
	private long paidAt;

	PurseWatch(long tooMuch) {
		this.tooMuch = tooMuch;
	}

	/** Forgets what was in it: the next value is only the new start. */
	void reset() {
		last = -1L;
	}

	/**
	 * Looks at it.
	 *
	 * @param value what the sidebar says; below 0 if it shows no purse
	 * @param menu  whether a menu is or was just open
	 * @return what came in and counts; what did not count is in {@link #takeSkipped}
	 */
	long look(long value, boolean menu, long now) {
		long before = last;
		last = value;
		if (value < 0 || before < 0 || value == before) {
			return 0L;
		}
		if (value < before) {
			paid = before - value;
			paidAt = now;
			return 0L;
		}
		long more = value - before;
		if (menu) {
			return 0L;
		}
		if (more > tooMuch) {
			skipped = more;
			return 0L;
		}
		return more;
	}

	/** A jump that did not count, once. */
	long takeSkipped() {
		long jump = skipped;
		skipped = 0L;
		return jump;
	}

	/** What was really paid for something with this price in the last moments (a perk makes slayer quests cheaper), else the price. */
	long paidFor(long price, long now) {
		return now - paidAt < 12_000L && paid <= price && paid >= Math.round(price * 0.9) ? paid : price;
	}
}
