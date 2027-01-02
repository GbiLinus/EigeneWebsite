package dev.rngdropfx.waypoints;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.profit.ProfitArea;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The regions waypoints belong to: the islands and areas the mod knows, and any other the tab list's "Area:" line names.
 * A region is stored as the area's id ("CRYSTAL_HOLLOWS") or, for one the mod does not know, as its name in small letters.
 */
public final class Regions {
	private Regions() {
	}

	/** The region for the "Area:" lines of the tab list; empty if there are none. */
	public static String of(String areaText) {
		ProfitArea area = ProfitArea.of(areaText);
		if (area != null) {
			return area.id();
		}
		if (areaText == null) {
			return "";
		}
		for (String line : areaText.toLowerCase(Locale.ROOT).split("\n")) {
			String name = line.substring(line.indexOf(':') + 1).trim();
			if (!name.isEmpty()) {
				return Waypoints.shorten(name, Waypoints.NAME);
			}
		}
		return "";
	}

	private static ProfitArea known(String region) {
		ProfitArea area = ProfitArea.parse(region);
		return area == null || area.isSlayer() ? null : area;
	}

	/** Its name as the player reads it. */
	public static String name(String region) {
		ProfitArea area = known(region);
		if (area != null) {
			return Component.translatable(area.translationKey()).getString();
		}
		StringBuilder out = new StringBuilder();
		for (String word : region.split(" ")) {
			if (!word.isEmpty()) {
				out.append(out.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
			}
		}
		return out.toString();
	}

	public static int color(String region) {
		ProfitArea area = known(region);
		return area == null ? 0x9AA7BD : area.color();
	}

	public static Item icon(String region) {
		ProfitArea area = known(region);
		return area == null ? Items.COMPASS : area.icon();
	}

	/** Every region to choose from: the known ones, and this one if it is another. */
	public static List<String> choices(String current) {
		List<String> out = new ArrayList<>();
		for (ProfitArea area : ProfitArea.values()) {
			if (!area.isSlayer()) {
				out.add(area.id());
			}
		}
		if (!current.isEmpty() && !out.contains(current)) {
			out.add(current);
		}
		return out;
	}
}
