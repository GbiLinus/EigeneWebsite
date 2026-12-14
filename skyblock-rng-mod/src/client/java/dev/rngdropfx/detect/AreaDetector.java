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

	private static DropCategory area;
	private static DropCategory slayer;
	private static String areaText = "";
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
		ticksUntilUpdate = 0;
	}

	/** Re-reads sidebar and tab list now. */
	public static void update(Minecraft minecraft) {
		List<String> sidebar = sidebarLines(minecraft);
		List<String> tab = tabLines(minecraft);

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
		areaText = areaBuilder.toString().trim();
	}

	private static DropCategory firstMatch(String text, String[][] table) {
		for (String[] row : table) {
			if (text.contains(row[0])) {
				return DropCategory.valueOf(row[1]);
			}
		}
		return null;
	}

	private static List<String> sidebarLines(Minecraft minecraft) {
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

	private static List<String> tabLines(Minecraft minecraft) {
		List<String> lines = new ArrayList<>();
		ClientPacketListener connection = minecraft.getConnection();
		if (connection == null) {
			return lines;
		}
		for (PlayerInfo info : connection.getListedOnlinePlayers()) {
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

	/** The raw "Area:" lines of the tab list, for the debug command. */
	public static String areaText() {
		return areaText;
	}
}
