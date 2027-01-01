package dev.rngdropfx.detect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Reads the sidebar and the tab list to find out where the player is and which
 * slayer quest is active. Drops that are not in the {@link ItemDatabase} get their
 * category from here.
 */
public final class AreaDetector {
	private static final int UPDATE_INTERVAL_TICKS = 20;

	private static final String[][] SLAYER_BOSSES = {
			{"revenant horror", "SLAYER_REVENANT"},
			{"atoned horror", "SLAYER_REVENANT"},
			{"tarantula broodfather", "SLAYER_TARANTULA"},
			{"sven packmaster", "SLAYER_SVEN"},
			{"voidgloom seraph", "SLAYER_VOIDGLOOM"},
			{"inferno demonlord", "SLAYER_INFERNO"},
			{"riftstalker bloodfiend", "SLAYER_RIFTSTALKER"}
	};

	private static final String[][] AREAS = {
			{"catacombs", "DUNGEONS"},
			{"kuudra", "KUUDRA"},
			{"the rift", "RIFT"},
			{"crimson isle", "CRIMSON_ISLE"},
			{"scarleton", "CRIMSON_ISLE"},
			{"dragontail", "CRIMSON_ISLE"},
			{"blazing volcano", "CRIMSON_ISLE"},
			{"burning desert", "CRIMSON_ISLE"},
			{"mystic marsh", "CRIMSON_ISLE"},
			{"smoldering tomb", "CRIMSON_ISLE"},
			{"the garden", "GARDEN"},
			{"crystal hollows", "MINING"},
			{"dwarven mines", "MINING"},
			{"glacite", "MINING"},
			{"mineshaft", "MINING"},
			{"deep caverns", "MINING"},
			{"gold mine", "MINING"},
			{"the end", "END"},
			{"dragon's nest", "END"},
			{"void sepulture", "END"},
			{"zealot bruiser hideout", "END"},
			{"spider's den", "SLAYER_TARANTULA"},
			{"backwater bayou", "FISHING"}
	};

	private static final java.util.Comparator<PlayerInfo> TAB_ORDER = java.util.Comparator
			.comparingInt((PlayerInfo info) -> -info.getTabListOrder())
			.thenComparing(info -> info.getTeam() == null ? "" : info.getTeam().getName())
			.thenComparing(info -> info.getProfile().name(), String::compareToIgnoreCase);

	private static DropCategory area;
	private static DropCategory slayer;
	private static String areaText = "";
	/** The part of the area as the sidebar's "⏣" line names it; empty without one. */
	private static String zone = "";
	/** Coins in the purse (or piggy bank) as the sidebar shows them; -1 if it shows none. */
	private static long purse = -1L;
	/** Motes in the Rift's purse as the sidebar shows them; -1 outside the Rift. */
	private static long motes = -1L;
	/** The tier of the slayer quest in the sidebar, from 1; 0 for none. */
	private static int slayerTier;
	private static int ticksUntilUpdate;

	private AreaDetector() {
	}

	public static void tick(Minecraft minecraft) {
		if (--ticksUntilUpdate > 0) {
			return;
		}
		ticksUntilUpdate = UPDATE_INTERVAL_TICKS;
		update(minecraft);
	}

	public static void reset() {
		area = null;
		slayer = null;
		areaText = "";
		zone = "";
		purse = -1L;
		motes = -1L;
		slayerTier = 0;
		ticksUntilUpdate = 0;
	}

	/** Re-reads sidebar and tab list now. */
	public static void update(Minecraft minecraft) {
		List<String> sidebar = sidebarLines(minecraft);
		List<String> tab = tabLines(minecraft);
		dev.rngdropfx.forge.ForgeState.onTab(tab);
		dev.rngdropfx.tools.PickaxeAbility.INSTANCE.onTab(tab);

		String sidebarText = String.join("\n", sidebar).toLowerCase(Locale.ROOT);
		StringBuilder areaBuilder = new StringBuilder();
		for (String line : tab) {
			String lower = line.toLowerCase(Locale.ROOT);
			if (lower.startsWith("area:") || lower.startsWith("dungeon:")) {
				areaBuilder.append(lower).append('\n');
			}
		}
		String all = areaBuilder + sidebarText;

		DropCategory foundSlayer = null;
		if (sidebarText.contains("slayer quest")) {
			foundSlayer = firstMatch(sidebarText, SLAYER_BOSSES);
		}
		slayer = foundSlayer;
		area = firstMatch(all, AREAS);
		slayerTier = foundSlayer == null ? 0 : slayerTier(sidebar);
		purse = purse(sidebar);
		motes = amount(sidebar, "motes:");
		areaText = areaBuilder.toString().trim();
		zone = zone(sidebar);
	}

	/** The place in the sidebar's "⏣ Goblin Holdout" line ("ф" in the Rift); empty without one. */
	static String zone(List<String> sidebar) {
		for (String line : sidebar) {
			int mark = Math.max(line.indexOf('⏣'), line.indexOf('ф'));
			if (mark < 0) {
				continue;
			}
			StringBuilder out = new StringBuilder();
			// Servers put invisible marks and emoji between the letters to keep the lines apart.
			line.substring(mark + 1).codePoints().filter(c -> c < 0x2000 && !Character.isISOControl(c)).forEach(out::appendCodePoint);
			return out.toString().trim();
		}
		return "";
	}

	/** The coins of the sidebar's "Purse:" or "Piggy:" line ("Purse: 12,345,678.5 (+50)"); -1 without one. */
	static long purse(List<String> sidebar) {
		return amount(sidebar, "purse:", "piggy:");
	}

	/** The number after one of these labels in the sidebar; -1 without one. */
	static long amount(List<String> sidebar, String... labels) {
		for (String line : sidebar) {
			String trimmed = line.trim();
			String lower = trimmed.toLowerCase(Locale.ROOT);
			boolean found = false;
			for (String label : labels) {
				found |= lower.startsWith(label);
			}
			if (!found) {
				continue;
			}
			String value = trimmed.substring(trimmed.indexOf(':') + 1).trim();
			int end = 0;
			while (end < value.length() && (Character.isDigit(value.charAt(end)) || value.charAt(end) == ',' || value.charAt(end) == '.')) {
				end++;
			}
			String number = value.substring(0, end).replace(",", "");
			if (number.isEmpty()) {
				return -1L;
			}
			try {
				return (long) Math.floor(Double.parseDouble(number));
			} catch (NumberFormatException e) {
				return -1L;
			}
		}
		return -1L;
	}

	/** The tier in the sidebar's slayer line, "Voidgloom Seraph IV"; 0 without one. */
	static int slayerTier(List<String> sidebar) {
		for (String line : sidebar) {
			String lower = line.trim().toLowerCase(Locale.ROOT);
			for (String[] boss : SLAYER_BOSSES) {
				if (lower.startsWith(boss[0])) {
					return switch (lower.substring(boss[0].length()).trim()) {
						case "i" -> 1;
						case "ii" -> 2;
						case "iii" -> 3;
						case "iv" -> 4;
						case "v" -> 5;
						default -> 0;
					};
				}
			}
		}
		return 0;
	}

	/** The tier of the running slayer quest, from 1; 0 if not known. */
	public static int slayerTier() {
		return slayerTier;
	}

	/** Motes in the Rift's purse as the sidebar shows them, or -1. */
	public static long motes() {
		return motes;
	}

	/** Coins in the purse as the sidebar shows them, or -1. */
	public static long purse() {
		return purse;
	}

	private static DropCategory firstMatch(String text, String[][] table) {
		for (String[] row : table) {
			if (text.contains(row[0])) {
				return DropCategory.valueOf(row[1]);
			}
		}
		return null;
	}

	static List<String> sidebarLines(Minecraft minecraft) {
		List<String> lines = new ArrayList<>();
		if (minecraft.level == null) {
			return lines;
		}
		Scoreboard scoreboard = minecraft.level.getScoreboard();
		Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (objective == null) {
			return lines;
		}
		lines.add(plain(objective.getDisplayName()));
		Collection<PlayerScoreEntry> entries = scoreboard.listPlayerScores(objective);
		for (PlayerScoreEntry entry : entries) {
			if (entry.isHidden()) {
				continue;
			}
			PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
			lines.add(plain(PlayerTeam.formatNameForTeam(team, entry.ownerName())));
		}
		return lines;
	}

	static List<String> tabLines(Minecraft minecraft) {
		List<String> lines = new ArrayList<>();
		ClientPacketListener connection = minecraft.getConnection();
		if (connection == null) {
			return lines;
		}
		List<PlayerInfo> players = new ArrayList<>(connection.getListedOnlinePlayers());
		// From top to bottom as the game lists them: a line of a widget only means something below its heading.
		players.sort(TAB_ORDER);
		for (PlayerInfo info : players) {
			Component name = info.getTabListDisplayName();
			if (name != null) {
				lines.add(plain(name).trim());
			}
		}
		return lines;
	}

	private static String plain(Component component) {
		String text = ChatFormatting.stripFormatting(component.getString());
		return text == null ? "" : text;
	}

	/** The area found in the sidebar or tab list, or {@code null}. */
	public static DropCategory area() {
		return area;
	}

	/** The boss of the active slayer quest, or {@code null}. */
	public static DropCategory slayer() {
		return slayer;
	}

	/** The part of the area you are in, e.g. "Goblin Holdout"; empty if the sidebar names none. */
	public static String zone() {
		return zone;
	}

	/** The raw "Area:" lines of the tab list, for the debug command. */
	public static String areaText() {
		return areaText;
	}
}
