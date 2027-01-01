package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class PurseTest {
	@Test
	void purseFromTheSidebar() {
		assertEquals(12_345_678L, AreaDetector.purse(List.of("Late Winter 3rd", "Purse: 12,345,678 (+50)", "Bits: 1,200")));
		assertEquals(5_031L, AreaDetector.purse(List.of("Piggy: 5,031.7")));
		assertEquals(-1L, AreaDetector.purse(List.of("Bits: 1,200")));
		assertEquals(-1L, AreaDetector.purse(List.of("Purse: ?")));
	}

	@Test
	void thePlaceOfTheSidebar() {
		assertEquals("Goblin Holdout", AreaDetector.zone(List.of("12/20/26 m12AB", " ⏣ Goblin \uD83C\uDF6DHoldout", "Purse: 5")));
		assertEquals("Dragon's Nest", AreaDetector.zone(List.of("⏣ Dragon's Nest")));
		assertEquals("Wizard Tower", AreaDetector.zone(List.of("ф Wizard Tower")));
		assertEquals("", AreaDetector.zone(List.of("Purse: 5")));
	}
}
