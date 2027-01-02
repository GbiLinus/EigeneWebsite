package dev.rngdropfx.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.rngdropfx.config.RngConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

class MaxEnchantsTest {
	private static List<String> found(String text, String type, boolean ultimates) {
		List<String> parts = new ArrayList<>();
		for (MaxEnchants.Found found : MaxEnchants.find(text, type, ultimates)) {
			if (found.max()) {
				parts.add(text.substring(found.start(), found.end()));
			}
		}
		return parts;
	}

	@Test
	void onlyTheHighestLevels() {
		assertEquals(List.of("Critical VII", "Sharpness VII"), found("Critical VII, Cubism V, Sharpness VII", "SWORD", true));
		assertEquals(List.of(), found("Critical VI, Sharpness VI", "SWORD", true));
		assertEquals(List.of("Ultimate Wise V"), found("Ultimate Wise V, Cleave V", "SWORD", true));
		assertEquals(List.of(), found("Ultimate Wise V, Cleave V", "SWORD", false));
		// Written with numbers, with a counter behind it, with a mark in front.
		assertEquals(List.of("Sharpness 7"), found("Sharpness 7", "SWORD", true));
		assertEquals(List.of("Compact X"), found("Compact X 1,234,567", "DRILL", true));
		assertEquals(List.of("Bane of Arthropods VII"), found("◆ Bane of Arthropods VII", "SWORD", true));
		assertEquals(List.of("Turbo-Wheat VII"), found("Harvesting V, Turbo-Wheat " + Enchants.roman(Enchants.maxLevel("Turbo-Wheat", null)), "FARMING_TOOL", true)
				.stream().map(name -> name.replaceAll(" [IVX]+$", " VII")).toList());
	}

	@Test
	void theItemTypeDecides() {
		assertEquals(List.of("Efficiency V"), found("Efficiency V", "AXE", true));
		assertEquals(List.of(), found("Efficiency V", "DRILL", true));
		assertEquals(List.of("Efficiency X"), found("Efficiency X", "DRILL", true));
	}

	@Test
	void otherTextStays() {
		for (String text : List.of("Damage: +345", "Increases damage dealt by 65%", "Tier X Drill", "Gear Score: 990 (3021)", "", "V", " VII",
				"Regain 1.5 ❤ for 5 seconds", "Requires Combat Skill 25.")) {
			assertEquals(List.of(), found(text, "SWORD", true), text);
		}
	}

	@Test
	void oneLevelBelowTheHighestIsALookOfItsOwn() {
		assertEquals(List.of("Critical VI", "Ultimate Wise IV"), MaxEnchants.shown("Critical VI, Ultimate Wise IV, Sharpness V, Smite VII", "SWORD", false));
		// What the highest level is depends on the item.
		assertEquals(List.of(), MaxEnchants.shown("Efficiency V", "DRILL", false));
		assertEquals(List.of("Efficiency IX"), MaxEnchants.shown("Efficiency IX", "DRILL", false));
		RngConfig config = new RngConfig();
		config.maxLook.effect = "NONE";
		config.maxLook.colors = "#112233";
		config.nearLook.colors = "#445566";
		Component line = Component.literal("Critical VII, Sharpness VI, Cubism I").withColor(0x5555FF);
		assertEquals(List.of("Critical VII=112233", ", =5555ff", "Sharpness VI=445566", ", Cubism I=5555ff"), parts(MaxEnchants.color(line, "SWORD", 1, config)));
		config.nearLook.on = false;
		assertEquals(List.of("Critical VII=112233", ", Sharpness VI, Cubism I=5555ff"), parts(MaxEnchants.color(line, "SWORD", 1, config)));
	}

	private static List<String> parts(Component line) {
		List<String> parts = new ArrayList<>();
		line.visit((style, text) -> {
			parts.add(text + "=" + Integer.toHexString(style.getColor().getValue()));
			return Optional.empty();
		}, Style.EMPTY);
		return parts;
	}

	@Test
	void coloursTheNameAndKeepsTheRest() {
		RngConfig config = new RngConfig();
		config.maxLook.effect = "NONE";
		config.maxLook.colors = "#123456";
		Component line = Component.empty().append(Component.literal("Critical VII").withColor(0x5555FF)).append(Component.literal(", ").withColor(0x5555FF))
				.append(Component.literal("Cubism I").withColor(0x5555FF));
		Component colored = MaxEnchants.color(line, "SWORD", 1, config);
		assertEquals(line.getString(), colored.getString());
		assertEquals(List.of("Critical VII=123456", ", =5555ff", "Cubism I=5555ff"), parts(colored));
		// Made once: the letters move by themselves.
		assertSame(colored, MaxEnchants.color(line, "SWORD", 1, config));
		Component plain = Component.literal("Cubism I");
		assertSame(plain, MaxEnchants.color(plain, "SWORD", 1, config));
	}
}
