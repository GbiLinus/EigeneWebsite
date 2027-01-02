package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remembers what is on its way to you but was not found: bought at the Bazaar, crafted, collected from a minion, put
 * into the sacks by hand. Hypixel puts all of these into the sacks too, and the sack line does not say where its items
 * came from, so without this they would count as finds: a Supercraft's result besides what it was made of, and a buy
 * order as if it had been mined.
 *
 * <p>The sack line sums up 30 seconds, so a credit lasts a little longer than that. What arrives in the inventory while
 * the menu is still open is not counted anyway and uses its credit up.
 */
final class Foreign {
	/** How long something on its way is waited for. */
	static final long KEEP_MS = 45_000L;
	/** The chat line of a purchase and its items arrive in any order, but together. */
	private static final long TOGETHER_MS = 10_000L;
	/** A credit without a number covers what comes in at once, not what is found a moment later. */
	private static final long OPEN_HANDS_MS = 3_000L;

	static final String BOUGHT = "bought";
	static final String CRAFTED = "crafted";
	static final String COLLECTED = "collected";
	static final String STASH = "sacks";
	/** Put into the sacks by hand: it was counted when it was found, so there is nothing to tell about it. */
	static final String MOVED = "";

	/** What a chat line says came to you: a number of an item, or with {@code count} -1 all of it that comes now. */
	record Told(String name, long count, String why) {
	}

	/** Some of an item that did not count, and why. */
	record Taken(long count, String why) {
	}

	private static final class Credit {
		private final String key;
		private final String why;
		/** Only a click so far; the chat line of the same purchase takes its place. */
		private final boolean clicked;
		private final boolean sacksOnly;
		/** Without a number: everything of it that comes in next. */
		private final boolean open;
		private final long at;
		private long left;

		private Credit(String key, long left, String why, boolean clicked, boolean sacksOnly, boolean open, long at) {
			this.key = key;
			this.left = left;
			this.why = why;
			this.clicked = clicked;
			this.sacksOnly = sacksOnly;
			this.open = open;
			this.at = at;
		}
	}

	private record Arrived(String key, long count, long at) {
	}

	private static final Pattern BAZAAR = Pattern.compile("^\\[Bazaar] (?:Cancelled! )?(?:Bought|Claimed|Refunded) ([\\d,]+)x (.+?)"
			+ "(?: (?:for|worth|from|bought) .*|[.!]*)$");
	private static final Pattern SHOP = Pattern.compile("^You bought (?:back )?(.+?)(?: x([\\d,]+))? for .+$");
	private static final Pattern CRAFT = Pattern.compile("(?i)^You (?:super|quick)[ -]?crafted (?:[\\d,]+x )?(.+?)(?: x[\\d,]+)?[.!]*$");
	private static final Pattern FROM_STASH = Pattern.compile("(?i)^From stash: (?:[\\d,]+x )?(.+?)(?: x[\\d,]+)?$");
	private static final Pattern ORDER = Pattern.compile("^BUY (.+)$");
	private static final Pattern TO_CLAIM = Pattern.compile("(?i)^You have ([\\d,]+) items? to claim.*$");

	private final List<Credit> credits = new ArrayList<>();
	private final List<Arrived> arrived = new ArrayList<>();
	/** When everything in the next sack line comes from the stash; 0 for no. */
	private long stashAt;

	/** What a chat line says you got without finding it, or null. */
	static Told read(String line) {
		Matcher matcher = BAZAAR.matcher(line);
		if (matcher.matches()) {
			return new Told(matcher.group(2), number(matcher.group(1)), BOUGHT);
		}
		matcher = SHOP.matcher(line);
		if (matcher.matches()) {
			return new Told(matcher.group(1), matcher.group(2) == null ? 1L : number(matcher.group(2)), BOUGHT);
		}
		matcher = CRAFT.matcher(line);
		if (matcher.matches()) {
			// Its number may be that of the crafts, and some recipes make several at once.
			return new Told(matcher.group(1), -1L, CRAFTED);
		}
		matcher = FROM_STASH.matcher(line);
		return matcher.matches() ? new Told(matcher.group(1), -1L, STASH) : null;
	}

	/** What a click on a buy order in the Bazaar's order menu claims, from the order's name and lines; null if nothing. */
	static Told order(String name, List<String> lines) {
		Matcher order = ORDER.matcher(name.trim());
		if (!order.matches()) {
			return null;
		}
		for (String line : lines) {
			Matcher claim = TO_CLAIM.matcher(line.trim());
			if (claim.matches()) {
				return new Told(order.group(1), number(claim.group(1)), BOUGHT);
			}
		}
		return null;
	}

	private static long number(String text) {
		try {
			return Long.parseLong(text.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0L;
		}
	}

	/** The chat says you got so many; those that arrived just before the line are known already. */
	void told(String key, long count, String why, long now) {
		expire(now);
		credits.removeIf(credit -> credit.clicked && credit.key.equals(key) && now - credit.at < TOGETHER_MS);
		if (count < 0L) {
			open(key, why, now);
			return;
		}
		long left = count;
		for (Iterator<Arrived> iterator = arrived.iterator(); iterator.hasNext() && left > 0L;) {
			Arrived before = iterator.next();
			if (before.key().equals(key)) {
				left -= before.count();
				iterator.remove();
			}
		}
		add(key, left, why, false, false, now);
	}

	/** A click that should bring so many: into the sacks or the inventory. */
	void clicked(String key, long count, String why, long now) {
		expire(now);
		add(key, count, why, true, false, now);
	}

	/** So many went from here to the sacks. */
	void toSacks(String key, long count, String why, long now) {
		expire(now);
		add(key, count, why, false, true, now);
	}

	/** Everything of this item that comes in next was not found. */
	void open(String key, String why, long now) {
		expire(now);
		credits.removeIf(credit -> credit.open && credit.key.equals(key));
		credits.add(new Credit(key, Long.MAX_VALUE, why, false, false, true, now));
	}

	/** The stash was emptied into the sacks: the next sack line tells of it. */
	void stashToSacks(long now) {
		stashAt = now;
	}

	private void add(String key, long count, String why, boolean clicked, boolean sacksOnly, long now) {
		if (count > 0L) {
			credits.add(new Credit(key, count, why, clicked, sacksOnly, false, now));
		}
	}

	/** So many came into the inventory while a menu was open, where nothing counts: they are not on their way any more. */
	void arrivedInMenu(String key, long count, long now) {
		expire(now);
		long left = count;
		for (Credit credit : credits) {
			if (!credit.key.equals(key) || credit.sacksOnly && !credit.why.equals(COLLECTED) || left <= 0L) {
				continue;
			}
			if (credit.open) {
				credit.left = 0L;
				left = 0L;
			} else if (!credit.clicked) {
				long taken = Math.min(left, credit.left);
				credit.left -= taken;
				left -= taken;
			}
		}
		if (left > 0L) {
			// The line about it may still come.
			arrived.add(new Arrived(key, left, now));
			for (Credit credit : credits) {
				if (credit.clicked && credit.key.equals(key)) {
					long taken = Math.min(left, credit.left);
					credit.left -= taken;
					left -= taken;
				}
			}
		}
		credits.removeIf(credit -> credit.left <= 0L);
	}

	/**
	 * So many came in: those that were on their way.
	 *
	 * @param sacks whether a sack line tells of them
	 */
	List<Taken> take(String key, long count, boolean sacks, long now) {
		expire(now);
		List<Taken> taken = new ArrayList<>();
		if (sacks && stashAt != 0L) {
			taken.add(new Taken(count, STASH));
			return taken;
		}
		long left = count;
		for (Credit credit : credits) {
			if (left <= 0L) {
				break;
			}
			if (!credit.key.equals(key) || credit.sacksOnly && !sacks || credit.open && !sacks && now - credit.at > OPEN_HANDS_MS) {
				continue;
			}
			long part = Math.min(left, credit.left);
			if (!credit.open) {
				credit.left -= part;
			} else if (sacks && now - credit.at > OPEN_HANDS_MS) {
				// A line tells of everything up to now: the next one is about something else.
				credit.left = 0L;
			}
			left -= part;
			taken.add(new Taken(part, credit.why));
		}
		credits.removeIf(credit -> credit.left <= 0L);
		return taken;
	}

	/** A sack line is through: what has no number was in it, unless it only just began. */
	void lineDone(boolean any, long now) {
		if (any && now - stashAt > OPEN_HANDS_MS) {
			stashAt = 0L;
		}
	}

	private void expire(long now) {
		credits.removeIf(credit -> now - credit.at > KEEP_MS);
		arrived.removeIf(each -> now - each.at() > TOGETHER_MS);
		if (stashAt != 0L && now - stashAt > KEEP_MS) {
			stashAt = 0L;
		}
	}
}
