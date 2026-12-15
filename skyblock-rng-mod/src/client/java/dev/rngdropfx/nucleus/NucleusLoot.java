package dev.rngdropfx.nucleus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.detect.StyledText;

/**
 * Collects the rewards of a Crystal Nucleus run from chat. Hypixel announces them like this
 * (Hypixel SkyBlock Wiki, "Crystal Nucleus"):
 *
 * <pre>
 * ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬
 *   CRYSTAL NUCLEUS LOOT BUNDLE
 *   REWARDS
 *   &lt;one line per reward&gt;
 *   Gemstone Powder &lt;amount&gt;
 * ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬
 *   Pick it up near the Nucleus Vault!
 * </pre>
 *
 * The exact form of a reward line is not documented, so counts are accepted as "2x Item",
 * "Item x2" or "Item (2)". Collection ends at the closing line, at the "Pick it up" line, or
 * when no further line arrives for a moment.
 */
public final class NucleusLoot {
	/** Rings of slots on the Plinko board, from the jackpot in the middle (0) to the edge (4). */
	public static final int RINGS = 5;

	private static final String HEADER = "crystal nucleus loot bundle";
	private static final long TIMEOUT_NANOS = 1_500_000_000L;
	private static final int MAX_REWARDS = 40;

	private static final Pattern LEADING_COUNT = Pattern.compile("^\\+?([\\d,]+) ?x\\s+(.+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TRAILING_COUNT = Pattern.compile("^(.+?)\\s+x ?([\\d,]+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern PAREN_COUNT = Pattern.compile("^(.+?)\\s*\\(x?([\\d,]+)\\)$", Pattern.CASE_INSENSITIVE);
	/** "Gemstone Powder 3,456" or "+3,456 Gemstone Powder": an amount, not part of the name. */
	private static final Pattern AMOUNT_AFTER = Pattern.compile("^(.+ (?:Powder|EXP|Experience|XP))\\s+\\+?([\\d,]+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern AMOUNT_BEFORE = Pattern.compile("^\\+?([\\d,]+)\\s+(.+ (?:Powder|EXP|Experience|XP))$", Pattern.CASE_INSENSITIVE);

	/** The middle slot: Quick Claw, Divan's Alloy and the Jade Dye share it. */
	private static final String[] JACKPOT = {"divan's alloy", "divans alloy", "quick claw"};
	private static final String[] RING_1 = {"flawless", "fine jasper", "recall potion"};
	private static final String[] RING_2 = {"wishing compass", "precious pearl", "claw fossil", "flawed jasper", "gemstone mixture",
			"enchanted book", "fortune", "essence", "fine "};
	private static final String[] RING_3 = {"jaderald", "grahams", "crystal", "fossil", "lapidary", "prehistoric egg", "divan fragment",
			"oil barrel", "treasurite"};

	private static boolean collecting;
	private static long lastLineNanos;
	private static final List<NucleusReward> REWARDS = new ArrayList<>();
	private static List<NucleusReward> finished = List.of();

	private NucleusLoot() {
	}

	/** True while the lines of a loot bundle are coming in; the Plinko board starts once they are complete. */
	public static boolean isCollecting() {
		return collecting;
	}

	/**
	 * Looks at a chat message.
	 *
	 * @return true if the message belonged to a loot bundle and should not be checked for drops
	 */
	public static boolean onMessage(StyledText message) {
		boolean consumed = false;
		for (StyledText line : message.lines()) {
			consumed |= onLine(line);
		}
		return consumed;
	}

	private static boolean onLine(StyledText line) {
		String text = line.text();
		String lower = text.toLowerCase(Locale.ROOT);
		if (lower.contains(HEADER)) {
			collecting = true;
			REWARDS.clear();
			lastLineNanos = System.nanoTime();
			return true;
		}
		if (!collecting) {
			return false;
		}
		lastLineNanos = System.nanoTime();
		if (text.isEmpty() || lower.equals("rewards") || lower.equals("rewards:")) {
			return true;
		}
		if (isSeparator(text)) {
			if (!REWARDS.isEmpty()) {
				finish();
			}
			return true;
		}
		if (lower.startsWith("pick it up")) {
			finish();
			return true;
		}
		if (text.contains(": ")) {
			// Someone else's chat line: the bundle is over.
			finish();
			return false;
		}
		NucleusReward reward = parseReward(line);
		if (reward != null && REWARDS.size() < MAX_REWARDS) {
			REWARDS.add(reward);
		}
		return true;
	}

	/** Ends the collection if no line arrived for a moment. Call every tick. */
	public static void tick() {
		if (collecting && System.nanoTime() - lastLineNanos > TIMEOUT_NANOS) {
			finish();
		}
	}

	private static void finish() {
		collecting = false;
		finished = List.copyOf(REWARDS);
		REWARDS.clear();
	}

	/** Returns the rewards of a finished bundle once, then an empty list. */
	public static List<NucleusReward> takeFinished() {
		List<NucleusReward> result = finished;
		finished = List.of();
		return result;
	}

	public static void reset() {
		collecting = false;
		REWARDS.clear();
		finished = List.of();
	}

	static boolean isSeparator(String text) {
		if (text.length() < 5) {
			return false;
		}
		for (int i = 0; i < text.length(); i++) {
			char ch = text.charAt(i);
			if (ch != '▬' && ch != '-' && ch != '=' && ch != '━' && ch != '─' && ch != ' ') {
				return false;
			}
		}
		return true;
	}

	/** Reads one reward line, or returns {@code null} if the line holds no item name. */
	public static NucleusReward parseReward(StyledText line) {
		String text = line.text();
		int offset = 0;
		while (offset < text.length() && !Character.isLetterOrDigit(text.charAt(offset)) && text.charAt(offset) != '+') {
			offset++;
		}
		String body = text.substring(offset).trim();
		if (body.isEmpty()) {
			return null;
		}
		String name = body;
		int count = 1;
		Matcher matcher;
		if ((matcher = AMOUNT_AFTER.matcher(body)).matches()) {
			name = matcher.group(1);
			count = number(matcher.group(2));
		} else if ((matcher = AMOUNT_BEFORE.matcher(body)).matches()) {
			name = matcher.group(2);
			count = number(matcher.group(1));
		} else if ((matcher = LEADING_COUNT.matcher(body)).matches()) {
			name = matcher.group(2);
			count = number(matcher.group(1));
		} else if ((matcher = TRAILING_COUNT.matcher(body)).matches()) {
			name = matcher.group(1);
			count = number(matcher.group(2));
		} else if ((matcher = PAREN_COUNT.matcher(body)).matches()) {
			name = matcher.group(1);
			count = number(matcher.group(2));
		}
		name = name.trim();
		boolean hasLetter = false;
		for (int i = 0; i < name.length() && !hasLetter; i++) {
			hasLetter = Character.isLetter(name.charAt(i));
		}
		if (!hasLetter) {
			return null;
		}
		int nameStart = text.indexOf(name);
		int color = line.colorAt(nameStart < 0 ? offset : nameStart);
		return new NucleusReward(name, count, color, ring(name, count, color));
	}

	private static int number(String text) {
		try {
			return Integer.parseInt(text.replace(",", ""));
		} catch (NumberFormatException e) {
			return 1;
		}
	}

	/** Which ring of the Plinko board a reward lands in, from its name and, if unknown, its rarity colour. */
	public static int ring(String name, int count, int color) {
		String lower = " " + name.toLowerCase(Locale.ROOT) + " ";
		for (String key : JACKPOT) {
			if (lower.contains(key)) {
				return 0;
			}
		}
		if (lower.trim().endsWith(" dye")) {
			// The Jade Dye, 1 in 100,000 rolls.
			return 0;
		}
		if (lower.contains("treasurite")) {
			return count >= 10 ? 1 : 3;
		}
		if (containsAny(lower, RING_1)) {
			return 1;
		}
		if (containsAny(lower, RING_2)) {
			return 2;
		}
		if (containsAny(lower, RING_3)) {
			return 3;
		}
		if (lower.contains("flawed") || lower.contains("powder") || lower.contains("pickonimbus") || lower.contains("bob-omb")
				|| lower.contains(" exp ")) {
			return 4;
		}
		return switch (color) {
			case 0xFFAA00, 0xFF55FF, 0xFF5555 -> 1;
			case 0xAA00AA -> 2;
			case 0x5555FF -> 3;
			default -> 4;
		};
	}

	/**
	 * How big a jackpot is, for the drop animation after the board: 3 for a Dye, 2 for Divan's Alloy,
	 * 1 for the Quick Claw and for any other reward in the middle slot, 0 for no jackpot.
	 */
	public static int jackpotRank(NucleusReward reward) {
		if (reward == null || !reward.isJackpot()) {
			return 0;
		}
		String lower = reward.name().toLowerCase(Locale.ROOT).trim();
		if (lower.endsWith(" dye")) {
			return 3;
		}
		if (lower.contains("alloy")) {
			return 2;
		}
		return 1;
	}

	private static boolean containsAny(String text, String[] keys) {
		for (String key : keys) {
			if (text.contains(key)) {
				return true;
			}
		}
		return false;
	}
}
