package dev.rngdropfx.detect;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loot of the Ender Dragon as the chat told it until 20 April 2022: whoever picked it up was named to everyone near, "[VIP]
 * Steve has obtained Superior Dragon Chestplate!". Should such a line come again, only those with your own name count. What
 * finds the loot today is {@link DragonLootWatch}.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested.
 */
public final class DragonPickup {
	/** Your line, with or without a rank; no colon comes before the name, as it would in player chat. */
	private static final Pattern OBTAINED = Pattern.compile(
			"^\\s*(?:\\[[^\\]:]+\\]\\s*)*(?<name>[A-Za-z0-9_]{1,16})(?: [^\\w\\s\\[:]+)? (?:has|have) obtained (?:an? |the )?(?:\\[Lvl \\d+\\] )?(?<item>[^:]+?)[!.]*\\s*$");

	private DragonPickup() {
	}

	/**
	 * @param playerName your own name; "You" counts as well
	 * @return the drop, or {@code null} if the line is no dragon loot of yours
	 */
	public static DropEvent found(StyledText styled, String playerName) {
		String text = styled.text();
		if (!text.contains(" obtained ")) {
			return null;
		}
		Matcher matcher = OBTAINED.matcher(text);
		if (!matcher.matches() || !isYou(matcher.group("name"), playerName)) {
			return null;
		}
		String item = matcher.group("item");
		int color = styled.colorAt(matcher.start("item"));
		return event(item, color, text);
	}

	/** The drop for a piece of dragon loot of yours, or {@code null} if the item is none. */
	static DropEvent event(String item, int color, String text) {
		DragonLoot.Kind kind = DragonLoot.classify(item, color);
		if (kind == null) {
			return null;
		}
		String headline = kind.isPet() ? "PET DROP!" : kind.tier().atLeast(DropTier.CRAZY_RARE) ? "CRAZY RARE DROP!" : "RARE DROP!";
		return new DropEvent(kind.tier(), kind.isPet() ? DropCategory.PETS : DropCategory.END, headline, item, color, "", text);
	}

	static boolean isYou(String name, String playerName) {
		return name.equalsIgnoreCase("You") || playerName != null && !playerName.isBlank() && name.equalsIgnoreCase(playerName);
	}
}
