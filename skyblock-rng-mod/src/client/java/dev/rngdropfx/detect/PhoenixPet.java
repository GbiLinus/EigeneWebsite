package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Phoenix pet: a very rare drop from any mob. Since the update of October 6, 2026 it only comes
 * as SPECIAL or VERY SPECIAL. When someone gets one, Hypixel tells the whole server:
 * {@code Wow! <player> found a Phoenix pet!}. Only your own find plays the Phoenix animation.
 */
public final class PhoenixPet {
	/** Colour of the SPECIAL and VERY SPECIAL rarities. */
	public static final int SPECIAL_RED = 0xFF5555;
	public static final String NAME = "Phoenix";

	private static final Pattern FOUND = Pattern.compile(
			"^Wow! (?:\\[[^\\]]+\\] )?(?<name>[A-Za-z0-9_]{1,16}) found an? (?<pet>Phoenix) pet!$", Pattern.CASE_INSENSITIVE);
	/** "[Lvl 1] " in front of a pet name. */
	private static final Pattern LEVEL = Pattern.compile("^\\[lvl \\d+\\]\\s*");

	private PhoenixPet() {
	}

	/** True for the pet itself ("Phoenix", "Phoenix Pet", "[Lvl 1] Phoenix"); false for skins and anything else. */
	public static boolean isPhoenix(String itemName) {
		if (itemName == null) {
			return false;
		}
		String name = LEVEL.matcher(itemName.trim().toLowerCase(Locale.ROOT)).replaceFirst("");
		return name.equals("phoenix") || name.equals("phoenix pet");
	}

	/**
	 * Reads the server's announcement.
	 *
	 * @param playerName your own name; the line counts only if it names you (or "You")
	 * @return the drop, or {@code null} if the line is no Phoenix find of yours
	 */
	public static DropEvent found(StyledText styled, String playerName) {
		String text = styled.text();
		Matcher matcher = FOUND.matcher(text.strip());
		if (!matcher.matches()) {
			return null;
		}
		String name = matcher.group("name");
		boolean mine = name.equalsIgnoreCase("You") || (playerName != null && !playerName.isBlank() && name.equalsIgnoreCase(playerName));
		if (!mine) {
			return null;
		}
		int petStart = text.indexOf(matcher.group("pet"), text.indexOf(name) + name.length());
		int color = petStart < 0 ? 0 : styled.colorAt(petStart);
		if (color == 0 || color == 0xFFFFFF) {
			color = SPECIAL_RED;
		}
		return new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.PETS, "PET DROP!", NAME, color, "", text);
	}
}
