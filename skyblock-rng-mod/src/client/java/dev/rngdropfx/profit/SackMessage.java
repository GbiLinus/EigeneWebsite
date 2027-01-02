package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hypixel's sack line, "[Sacks] +1,234 items. (Last 30s.)": items that went straight into the sacks. The
 * line only says how many; the items are in its tooltip, one a line, e.g. "+1,280 Enchanted Coal (Mining Sack)" and
 * "-160 Coal (Mining Sack)" for what left them: taken out, sold or compacted.
 */
public final class SackMessage {
	private static final Pattern CHANGE = Pattern.compile("^\\s*([+\\-\u2212])\\s?([\\d,]+)\\s+(.+?)\\s*\\(([^()]*Sacks?)\\)\\s*$");

	/** Items that went into a sack ({@code count} above 0) or left it (below 0), and their name as shown. */
	public record Change(String name, long count) {
	}

	private SackMessage() {
	}

	/** Whether a chat line is the sack line. */
	public static boolean isSackLine(String text) {
		return text != null && text.trim().startsWith("[Sacks]");
	}

	/** The items a tooltip of the sack line lists, those that left the sacks with a count below 0. */
	public static List<Change> parseTooltip(String tooltip) {
		List<Change> changes = new ArrayList<>();
		if (tooltip == null) {
			return changes;
		}
		for (String line : tooltip.split("\n")) {
			Matcher matcher = CHANGE.matcher(line);
			if (!matcher.matches()) {
				continue;
			}
			try {
				long count = Long.parseLong(matcher.group(2).replace(",", ""));
				if (count > 0) {
					changes.add(new Change(matcher.group(3).trim(), matcher.group(1).equals("+") ? count : -count));
				}
			} catch (NumberFormatException ignored) {
				// Not a count.
			}
		}
		return changes;
	}
}
