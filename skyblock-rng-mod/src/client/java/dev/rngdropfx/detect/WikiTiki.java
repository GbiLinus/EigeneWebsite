package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Wiki Tiki, the Mythic sea creature of the Backwater Bayou hotspots, and the four drops of its
 * tower scene. The tower's rows stand for them, bottom to top: Bobbin' Scriptures (2.5 %), Troubled
 * Bubble (2 %), Tiki Mask (0.66 %) and the Aquamarine Dye (1 in 25,000). Its other drops (clay,
 * cooked cod and the like) play no tower.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested.
 */
public final class WikiTiki {
	/** The drops of the tower's rows, bottom to top. */
	private static final String[] ROWS = {"Bobbin' Scriptures", "Troubled Bubble", "Tiki Mask", "Aquamarine Dye"};
	/** Their rarity colours in chat: Epic, Epic, Legendary, and the Dye's own. */
	private static final int[] COLORS = {0xAA00AA, 0xAA00AA, 0xFFAA00, 0x55FFFF};

	/** A count after the name, e.g. " x2". */
	private static final Pattern COUNT = Pattern.compile("\\s+x\\d+$");

	private WikiTiki() {
	}

	/** How many rows the tower has. */
	public static int rows() {
		return ROWS.length;
	}

	/** The drop of row {@code index}, 0 at the bottom. */
	public static String row(int index) {
		return ROWS[index];
	}

	/** The chat colour of row {@code index}'s drop. */
	public static int rowColor(int index) {
		return COLORS[index];
	}

	/**
	 * How high the tower goes for this drop: 1 for Bobbin' Scriptures up to 4 for the Aquamarine Dye;
	 * 0 for anything that plays no tower.
	 */
	public static int level(String itemName) {
		if (itemName == null) {
			return 0;
		}
		String name = itemName.trim().toLowerCase(Locale.ROOT).replace('’', '\'').replace('`', '\'');
		name = COUNT.matcher(name).replaceFirst("");
		for (int i = 0; i < ROWS.length; i++) {
			String row = ROWS[i].toLowerCase(Locale.ROOT);
			if (name.equals(row) || name.equals(row.replace("'", ""))) {
				return i + 1;
			}
		}
		return 0;
	}
}
