package dev.rngdropfx.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
		for (int[] range : MaxEnchants.ranges(text, type, ultimates)) {
			parts.add(text.substring(range[0], range[1]));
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
	void coloursTheNameAndKeepsTheRest() {
		RngConfig config = new RngConfig();
		config.maxEnchants = "COLOR";
		config.maxEnchantsColor = "#123456";
		Component line = Component.empty().append(Component.literal("Critical VII").withColor(0x5555FF)).append(Component.literal(", ").withColor(0x5555FF))
				.append(Component.literal("Cubism V").withColor(0x5555FF));
		Component colored = MaxEnchants.color(line, "SWORD", 1, 0.0F, config);
		assertEquals(line.getString(), colored.getString());
		List<String> parts = new ArrayList<>();
		colored.visit((style, text) -> {
			parts.add(text + "=" + Integer.toHexString(style.getColor().getValue()));
			return Optional.empty();
		}, Style.EMPTY);
		assertEquals(List.of("Critical VII=123456", ", =5555ff", "Cubism V=5555ff"), parts);
		Component plain = Component.literal("Cubism V");
		assertSame(plain, MaxEnchants.color(plain, "SWORD", 1, 0.0F, config));
	}

	@Test
	void theRainbowMovesAndTheShinePasses() {
		int first = MaxEnchants.letter(MaxEnchants.Mode.RAINBOW, 0, 0, 0, 0.0F);
		assertNotEquals(first, MaxEnchants.letter(MaxEnchants.Mode.RAINBOW, 0, 8, 0, 0.0F));
		assertNotEquals(first, MaxEnchants.letter(MaxEnchants.Mode.RAINBOW, 0, 0, 0, 1.0F));
		boolean lit = false;
		boolean own = false;
		for (int at = 0; at < 34; at++) {
			int color = MaxEnchants.letter(MaxEnchants.Mode.SHINE, 0x204060, at, 0, 0.0F);
			lit |= color != 0x204060;
			own |= color == 0x204060;
		}
		assertTrue(lit && own);
		assertEquals(MaxEnchants.Mode.RAINBOW, MaxEnchants.Mode.parse("nonsense"));
		assertEquals(MaxEnchants.Mode.SHINE, MaxEnchants.Mode.parse("shine"));
	}
}
