package dev.rngdropfx.items;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns item names from chat into keys that can be looked up in the SkyBlock item list. */
public final class ItemNames {
	private static final Pattern FORMATTING = Pattern.compile("§.");
	private static final Pattern LEADING_COUNT = Pattern.compile("^\\+?[\\d,]+ ?x\\s+", Pattern.CASE_INSENSITIVE);
	private static final Pattern TRAILING_COUNT = Pattern.compile("\\s+x ?[\\d,]+$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TRAILING_PAREN_COUNT = Pattern.compile("\\s*\\(x?[\\d,]+\\)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern DYE = Pattern.compile("^(.+?) Dye$", Pattern.CASE_INSENSITIVE);
	/** "Gold Essence": the Bazaar's product is ESSENCE_GOLD. */
	private static final Pattern ESSENCE = Pattern.compile("^(\\w+) Essence$", Pattern.CASE_INSENSITIVE);
	/**
	 * "Phoenix Pet", "[Lvl 1] Ender Dragon Pet": pets have IDs like PET_PHOENIX. {@link #clean} has already
	 * cut the opening bracket of the level, so it is optional here.
	 */
	private static final Pattern PET = Pattern.compile("^(?:\\[?Lvl \\d+\\]\\s*)?(.+?) Pet$", Pattern.CASE_INSENSITIVE);

	private ItemNames() {
	}

	/** Removes colour codes, counts such as "2x " or " x10", and symbols around the name. */
	public static String clean(String displayName) {
		if (displayName == null) {
			return "";
		}
		String name = FORMATTING.matcher(displayName).replaceAll("").trim();
		name = LEADING_COUNT.matcher(name).replaceFirst("");
		name = TRAILING_COUNT.matcher(name).replaceFirst("");
		name = TRAILING_PAREN_COUNT.matcher(name).replaceFirst("");
		int start = 0;
		int end = name.length();
		while (start < end && !Character.isLetterOrDigit(name.charAt(start))) {
			start++;
		}
		while (end > start && !Character.isLetterOrDigit(name.charAt(end - 1)) && name.charAt(end - 1) != ')') {
			end--;
		}
		return name.substring(start, end).trim();
	}

	/** Lower case letters and digits only, so "Necron's Handle" and "necrons handle" match. */
	public static String key(String displayName) {
		String cleaned = clean(displayName).toLowerCase(Locale.ROOT);
		StringBuilder builder = new StringBuilder(cleaned.length());
		for (int i = 0; i < cleaned.length(); i++) {
			char ch = cleaned.charAt(i);
			if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9')) {
				builder.append(ch);
			}
		}
		return builder.toString();
	}

	/**
	 * Guesses the SkyBlock item ID from a name, for items missing from the public item list.
	 * Special dyes use the form {@code DYE_<NAME>} ("Jade Dye" becomes {@code DYE_JADE}); other
	 * items usually use their name in upper case with underscores ("Judgement Core" becomes
	 * {@code JUDGEMENT_CORE}).
	 */
	public static String guessId(String displayName) {
		String cleaned = clean(displayName);
		if (cleaned.isEmpty()) {
			return "";
		}
		Matcher dye = DYE.matcher(cleaned);
		if (dye.matches()) {
			return "DYE_" + idPart(dye.group(1));
		}
		Matcher pet = PET.matcher(cleaned);
		if (pet.matches()) {
			return "PET_" + idPart(pet.group(1));
		}
		Matcher essence = ESSENCE.matcher(cleaned);
		if (essence.matches()) {
			return "ESSENCE_" + idPart(essence.group(1));
		}
		return idPart(cleaned);
	}

	private static String idPart(String text) {
		StringBuilder builder = new StringBuilder(text.length());
		boolean lastUnderscore = false;
		for (int i = 0; i < text.length(); i++) {
			char ch = Character.toUpperCase(text.charAt(i));
			if ((ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) {
				builder.append(ch);
				lastUnderscore = false;
			} else if (ch == ' ' || ch == '-' || ch == '_') {
				if (!lastUnderscore && builder.length() > 0) {
					builder.append('_');
					lastUnderscore = true;
				}
			}
			// Apostrophes and other symbols are dropped: "Necron's" becomes "NECRONS".
		}
		int end = builder.length();
		while (end > 0 && builder.charAt(end - 1) == '_') {
			end--;
		}
		return builder.substring(0, end);
	}

	/** Characters that are safe in a URL path segment and a file name. */
	public static boolean isSafeId(String id) {
		if (id == null || id.isEmpty() || id.length() > 80) {
			return false;
		}
		for (int i = 0; i < id.length(); i++) {
			char ch = id.charAt(i);
			boolean ok = (ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || ch == '_' || ch == ':' || ch == '-' || ch == ';';
			if (!ok) {
				return false;
			}
		}
		return true;
	}
}
