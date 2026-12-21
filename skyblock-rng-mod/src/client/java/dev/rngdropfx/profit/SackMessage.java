package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hypixel's sack line, "[Sacks] +1,234 items. (Last 30s.)": items that went straight into the sacks. The
 * line only says how many; the items are in its tooltip, one a line, e.g. "+1,280 Enchanted Coal (Mining Sack)".
 * Lines with a minus (items taken out) are left out.
 */
public final class SackMessage {
	private static final Pattern ADDED = Pattern.compile("^\\s*\\+([\\d,]+)\\s+(.+?)\\s*\\(([^()]*Sacks?)\\)\\s*$");

	/** Items that went into a sack: their name as shown and how many. */
	public record Added(String name, long count) {
	}

	private SackMessage() {
	}

	/** Whether a chat line is the sack line. */
	public static boolean isSackLine(String text) {
		return text != null && text.trim().startsWith("[Sacks]");
	}

	/** The items a tooltip of the sack line lists as added. */
	public static List<Added> parseTooltip(String tooltip) {
		List<Added> added = new ArrayList<>();
		if (tooltip == null) {
			return added;
		}
		for (String line : tooltip.split("\n")) {
			Matcher matcher = ADDED.matcher(line);
			if (!matcher.matches()) {
				continue;
			}
			try {
				long count = Long.parseLong(matcher.group(1).replace(",", ""));
				if (count > 0) {
					added.add(new Added(matcher.group(2).trim(), count));
				}
			} catch (NumberFormatException ignored) {
				// Not a count.
			}
		}
		return added;
	}
}
