package dev.rngdropfx.detect;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counts the Summoning Eyes you placed on the altar in the Dragon's Nest, only from what the chat says:
 *
 * <ul>
 *   <li>{@code ☬ You placed a Summoning Eye! (3/8)}, for others with their name, and with "Brace yourselves!" at 8/8.</li>
 *   <li>{@code You recovered a Summoning Eye!}: one less.</li>
 *   <li>{@code Your Sleeping Eyes have been awoken by the magic of the Dragon.}: some of the eyes are yours, even if the
 *       lines before were missed.</li>
 *   <li>{@code SUPERIOR DRAGON DOWN!}: the fight is over, now comes the loot.</li>
 * </ul>
 *
 * <p>A new altar round (1/8, or any eye after a full altar) starts from zero. Your eyes count for {@link
 * #FIGHT_WINDOW_MILLIS} after the altar is full and for {@link #LOOT_WINDOW_MILLIS} after the dragon is down, or for {@link
 * #WAIT_WINDOW_MILLIS} after your last eye while the altar still fills.
 *
 * <p>Free of Minecraft classes: the time is passed in, so it can be tested.
 */
public final class SummoningEyes {
	public static final SummoningEyes INSTANCE = new SummoningEyes();

	/** The altar holds this many eyes. */
	public static final int ALTAR_SIZE = 8;
	/** Loot Quality per placed eye, from the wiki. */
	public static final int QUALITY_PER_EYE = 100;
	/** How long after the altar is full the eyes count: longer than any fight. */
	static final long FIGHT_WINDOW_MILLIS = 30L * 60L * 1000L;
	/** How long after the dragon is down they count: it takes a while to collect the loot. */
	static final long LOOT_WINDOW_MILLIS = 5L * 60L * 1000L;
	/** How long after your last eye they count if the full altar was not seen. */
	static final long WAIT_WINDOW_MILLIS = 30L * 60L * 1000L;

	/** What may stand before a name: the sign of the altar, ranks and emblems, but never the colon of player chat. */
	private static final String BEFORE = "^(?:[^\\w\\s\\[:]+\\s*)?(?:\\[[^\\]:]+\\]\\s*)*(?<name>[A-Za-z0-9_]{1,16})(?: [^\\w\\s\\[:]+)? ";
	private static final Pattern PLACED = Pattern.compile(BEFORE + "placed a Summoning Eye!(?: Brace yourselves!)? \\((?<count>\\d)/8\\)$");
	private static final Pattern RECOVERED = Pattern.compile(BEFORE + "(?:recovered|retrieved|removed|took back) (?:an?|your|their) Summoning Eye\\b[^:]*$");
	private static final Pattern AWOKEN = Pattern.compile("^Your Sleeping Eyes? (?:has|have) been awoken\\b.*$");
	private static final Pattern DOWN = Pattern.compile("^[^:]*\\bDRAGON DOWN!$");

	private int own;
	private int altar;
	private long lastOwnMillis = Long.MIN_VALUE;
	private long fullMillis = Long.MIN_VALUE;
	private long downMillis = Long.MIN_VALUE;

	SummoningEyes() {
	}

	/**
	 * Reads one chat line.
	 *
	 * @param text       the line without formatting codes
	 * @param playerName your own name; also "You" counts as you
	 * @param nowMillis  the current time
	 * @return true if it was a Summoning Eye line
	 */
	public synchronized boolean onMessage(String text, String playerName, long nowMillis) {
		if (text == null) {
			return false;
		}
		String line = text.strip();
		if (line.endsWith("DRAGON DOWN!")) {
			if (DOWN.matcher(line).matches()) {
				downMillis = nowMillis;
				// The altar was full, whether its last line was seen or not: the next eye begins a new round.
				altar = ALTAR_SIZE;
				fullMillis = fullMillis == Long.MIN_VALUE ? nowMillis : fullMillis;
			}
			return false;
		}
		if (!line.contains("Summoning Eye") && !line.contains("Sleeping Eye")) {
			return false;
		}
		if (AWOKEN.matcher(line).matches()) {
			own = Math.max(1, own);
			altar = ALTAR_SIZE;
			lastOwnMillis = nowMillis;
			fullMillis = nowMillis;
			downMillis = Long.MIN_VALUE;
			return true;
		}
		Matcher back = RECOVERED.matcher(line);
		if (back.matches()) {
			altar = Math.max(0, altar - 1);
			if (DragonPickup.isYou(back.group("name"), playerName)) {
				own = Math.max(0, own - 1);
			}
			return true;
		}
		Matcher matcher = PLACED.matcher(line);
		if (!matcher.matches()) {
			return false;
		}
		int count = Integer.parseInt(matcher.group("count"));
		if (count <= 1 || count <= altar && fullMillis != Long.MIN_VALUE) {
			// The first eye of a new round, or a new round after a full altar: start over.
			own = 0;
			fullMillis = Long.MIN_VALUE;
			downMillis = Long.MIN_VALUE;
		}
		altar = Math.min(ALTAR_SIZE, count);
		if (DragonPickup.isYou(matcher.group("name"), playerName)) {
			own = Math.min(ALTAR_SIZE, Math.min(own + 1, altar));
			lastOwnMillis = nowMillis;
		}
		if (altar >= ALTAR_SIZE) {
			fullMillis = nowMillis;
		}
		return true;
	}

	/** Your eyes for the current or the last fight; 0 if none, or if they are too old. */
	public synchronized int eyes(long nowMillis) {
		if (own <= 0) {
			return 0;
		}
		if (downMillis != Long.MIN_VALUE) {
			return nowMillis - downMillis <= LOOT_WINDOW_MILLIS ? own : 0;
		}
		if (fullMillis != Long.MIN_VALUE) {
			return nowMillis - fullMillis <= FIGHT_WINDOW_MILLIS ? own : 0;
		}
		return nowMillis - lastOwnMillis <= WAIT_WINDOW_MILLIS ? own : 0;
	}

	/**
	 * A line of the fight for the player's report, without any name: "you" or "(player)" stands there instead. {@code null}
	 * if it is no such line, above all player chat.
	 */
	static String nameless(String text, String playerName) {
		String line = text.strip();
		if (DOWN.matcher(line).matches()) {
			return "DRAGON DOWN!";
		}
		if (AWOKEN.matcher(line).matches()) {
			return "Your Sleeping Eyes have been awoken";
		}
		Matcher placed = PLACED.matcher(line);
		if (placed.matches()) {
			return who(placed, playerName) + " placed an eye (" + placed.group("count") + "/8)";
		}
		Matcher back = RECOVERED.matcher(line);
		return back.matches() ? who(back, playerName) + " took an eye back" : null;
	}

	private static String who(Matcher matcher, String playerName) {
		return DragonPickup.isYou(matcher.group("name"), playerName) ? "you" : "(player)";
	}

	/**
	 * When the dragon went down, or, while that is not seen, when the altar was full: from then on there may be loot. {@link
	 * Long#MIN_VALUE} if there is no fight or it is too long ago, whoever placed the eyes.
	 */
	public synchronized long fight(long nowMillis) {
		if (downMillis != Long.MIN_VALUE) {
			return nowMillis - downMillis <= LOOT_WINDOW_MILLIS ? downMillis : Long.MIN_VALUE;
		}
		return fullMillis != Long.MIN_VALUE && nowMillis - fullMillis <= FIGHT_WINDOW_MILLIS ? fullMillis : Long.MIN_VALUE;
	}

	/** When the dragon went down; {@link Long#MIN_VALUE} if none did or it is too long ago. */
	public synchronized long down(long nowMillis) {
		return downMillis != Long.MIN_VALUE && nowMillis - downMillis <= LOOT_WINDOW_MILLIS ? downMillis : Long.MIN_VALUE;
	}

	/** Eyes on the altar in the current round, yours and others'. */
	public synchronized int altarEyes() {
		return altar;
	}

	/** Another island or lobby: what you put on an altar that never got full does not count at the next one. */
	public synchronized void onNewWorld() {
		if (fullMillis == Long.MIN_VALUE) {
			reset();
		}
	}

	/** Forgets everything, e.g. when leaving the server. */
	public synchronized void reset() {
		own = 0;
		altar = 0;
		lastOwnMillis = Long.MIN_VALUE;
		fullMillis = Long.MIN_VALUE;
		downMillis = Long.MIN_VALUE;
	}
}
