package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class CheckReportTest {
	@Test
	void namesOfPlayersAreTakenOut() {
		assertEquals("Party: (player), (player)", CheckReport.hideNames("Party: Steve, Alex_99", List.of("Steve", "Alex_99")));
		// Only whole words: a player called "Drag" must not eat the dragon.
		assertEquals("Dragon Claw by (player)", CheckReport.hideNames("Dragon Claw by Drag", List.of("Drag")));
		// Hypixel fills its tab list with players that have no real name.
		assertEquals("!A-a Area: The End", CheckReport.hideNames("!A-a Area: The End", List.of("!A-a", "")));
		assertEquals("Nothing", CheckReport.hideNames("Nothing", List.of()));
	}

	@Test
	void rowsOfPlayersAreTakenOutEvenIfTheyAreElsewhere() {
		assertEquals("[215] [MVP+] (player) ♲", CheckReport.hideNames("[215] [MVP+] Somebody ♲", List.of()));
		assertEquals("[88] (player)", CheckReport.hideNames("[88] Somebody", List.of()));
		assertEquals("[M] (player) 12,000", CheckReport.hideNames("[M] Somebody 12,000", List.of()));
	}

	@Test
	void everyPartHasItsPlace() {
		Map<String, List<String>> parts = new LinkedHashMap<>();
		parts.put("Place", List.of("Area: The End  ", "Purse: 5"));
		parts.put("Item in the hand", List.of());
		assertEquals("== Place ==\nArea: The End\nPurse: 5\n\n== Item in the hand ==\n(nothing)\n\n", CheckReport.layout(parts));
	}
}
