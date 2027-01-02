package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A reward chest of a dungeon run or of Kuudra, as its menu shows it: what is in it and what it costs to open. It is
 * read before you open it and only counts once you did.
 *
 * @param kuudra whether it is Kuudra's (a "Free Chest" or "Paid Chest") and not a dungeon's
 * @param loot   what is in it
 * @param coins  what it costs in coins
 * @param keys   what it costs in items, a Kuudra Key or a Dungeon Chest Key
 */
record RewardChest(boolean kuudra, List<Loot> loot, long coins, List<Loot> keys) {
	/** Some of an item; {@code id} is its SkyBlock ID or empty. */
	record Loot(String id, String name, long count) {
	}

	private static final Pattern DUNGEON = Pattern.compile("(?i)(?:wood|wooden|gold|diamond|emerald|obsidian|bedrock)(?: reward)? chest(?: chest)?");
	private static final Pattern KUUDRA = Pattern.compile("(?i)(?:free|paid)(?: reward)? chest(?: chest)?");
	private static final Pattern COINS = Pattern.compile("(?i)([\\d,.]+)\\s*coins?");
	private static final Pattern MANY = Pattern.compile("^(.+?)\\s+x([\\d,]+)$");
	private static final Pattern MANY_FIRST = Pattern.compile("^([\\d,]+)x\\s+(.+)$");

	/** Whether a menu with this title is a reward chest. */
	static boolean isTitle(String title) {
		return title != null && (DUNGEON.matcher(title.trim()).matches() || KUUDRA.matcher(title.trim()).matches());
	}

	static boolean isKuudra(String title) {
		return title != null && KUUDRA.matcher(title.trim()).matches();
	}

	/** Whether this is the button that opens the chest. */
	static boolean isButton(String name) {
		return name != null && name.toLowerCase(Locale.ROOT).contains("open reward chest");
	}

	/** Some of an item from how a menu names it: "Undead Essence x32", "2x Hot Potato Book" or just the name. */
	static Loot loot(String id, String name, long stack) {
		String clean = name.trim();
		Matcher many = MANY.matcher(clean);
		if (many.matches()) {
			return new Loot(id, many.group(1).trim(), number(many.group(2)) * Math.max(1L, stack));
		}
		many = MANY_FIRST.matcher(clean);
		if (many.matches()) {
			return new Loot(id, many.group(2).trim(), number(many.group(1)) * Math.max(1L, stack));
		}
		return new Loot(id, clean, Math.max(1L, stack));
	}

	/** The chest, from its title, its items and the lines of the button that opens it: the price stands under "Cost". */
	static RewardChest of(String title, List<Loot> loot, List<String> buttonLines) {
		long coins = 0L;
		List<Loot> keys = new ArrayList<>();
		boolean cost = false;
		for (String line : buttonLines) {
			String text = line.trim();
			if (text.toLowerCase(Locale.ROOT).startsWith("cost")) {
				cost = true;
				text = text.substring(4).replaceFirst("^\\s*:", "").trim();
				if (text.isEmpty()) {
					continue;
				}
			}
			if (!cost) {
				continue;
			}
			if (text.isEmpty()) {
				break;
			}
			Matcher price = COINS.matcher(text);
			if (price.matches()) {
				coins += number(price.group(1).replaceFirst("\\.\\d+$", ""));
			} else if (!text.equalsIgnoreCase("free")) {
				keys.add(loot("", text, 1L));
			}
		}
		return new RewardChest(isKuudra(title), List.copyOf(loot), coins, List.copyOf(keys));
	}

	private static long number(String text) {
		try {
			return Long.parseLong(text.replace(",", ""));
		} catch (NumberFormatException e) {
			return 1L;
		}
	}
}
