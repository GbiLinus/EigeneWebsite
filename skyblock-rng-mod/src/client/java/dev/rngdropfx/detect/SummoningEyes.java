package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counts the Summoning Eyes you placed on the altar in the Dragon's Nest, from the chat line
 * {@code ☬ [player] placed a Summoning Eye! (3/8)} (with "Brace yourselves!" before the 8/8),
 * as the Hypixel SkyBlock Wiki gives it. Only lines with your own name count as yours.
 *
 * <p>The wiki names no chat line for taking an eye back, for the dragon spawn or for the end of
 * the fight. So the count is kept for a while instead: a new altar round (1/8) starts from zero,
 * and the eyes stay valid for {@link #FIGHT_WINDOW_MILLIS} after the altar is full, or for
 * {@link #WAIT_WINDOW_MILLIS} after your last eye if the 8/8 line was missed.
 *
 * <p>Free of Minecraft classes: the time is passed in, so it can be tested.
 */
public final class SummoningEyes {
	public static final SummoningEyes INSTANCE = new SummoningEyes();

	/** The altar holds this many eyes. */
	public static final int ALTAR_SIZE = 8;
	/** Loot Quality per placed eye, from the wiki. */
	public static final int QUALITY_PER_EYE = 100;
	/** How long after the altar is full the eyes count: the fight and the loot. */
	static final long FIGHT_WINDOW_MILLIS = 10L * 60L * 1000L;
	/** How long after your last eye they count if the full altar was not seen. */
	static final long WAIT_WINDOW_MILLIS = 30L * 60L * 1000L;

	private static final Pattern PLACED = Pattern.compile(
			"^☬ (?:\\[[^\\]]+\\] )?(?<name>[A-Za-z0-9_]{1,16}) placed a Summoning Eye!(?: Brace yourselves!)? \\((?<count>\\d)/8\\)$");

	private int own;
	private int altar;
	private long lastOwnMillis = Long.MIN_VALUE;
	private long fullMillis = Long.MIN_VALUE;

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
		if (text == null || text.indexOf('☬') < 0) {
			return false;
		}
		Matcher matcher = PLACED.matcher(text.strip());
		if (!matcher.matches()) {
			return false;
		}
		int count = Integer.parseInt(matcher.group("count"));
		if (count <= 1 || count <= altar && fullMillis != Long.MIN_VALUE) {
			// The first eye of a new round, or a new round after a full altar: start over.
			own = 0;
			fullMillis = Long.MIN_VALUE;
		}
		altar = Math.min(ALTAR_SIZE, count);
		String name = matcher.group("name");
		boolean mine = name.equalsIgnoreCase("You") || playerName != null && name.toLowerCase(Locale.ROOT).equals(playerName.toLowerCase(Locale.ROOT));
		if (mine) {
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
		if (fullMillis != Long.MIN_VALUE) {
			return nowMillis - fullMillis <= FIGHT_WINDOW_MILLIS ? own : 0;
		}
		return nowMillis - lastOwnMillis <= WAIT_WINDOW_MILLIS ? own : 0;
	}

	/** Eyes on the altar in the current round, yours and others'. */
	public synchronized int altarEyes() {
		return altar;
	}

	/** Forgets everything, e.g. when leaving the server. */
	public synchronized void reset() {
		own = 0;
		altar = 0;
		lastOwnMillis = Long.MIN_VALUE;
		fullMillis = Long.MIN_VALUE;
	}
}
