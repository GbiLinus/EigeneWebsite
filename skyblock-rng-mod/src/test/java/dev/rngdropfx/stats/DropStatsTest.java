package dev.rngdropfx.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class DropStatsTest {
	@Test
	void everyItemIsCountedForItself() {
		Map<String, Integer> counts = DropStats.countItems(List.of("Judgement Core", "Foul Flesh", "Judgement Core", "Jade Dye", "judgement core"));
		assertEquals(Map.of("judgementcore", 3, "foulflesh", 1, "jadedye", 1), counts);
	}

	@Test
	void anOldFileWithoutNamesIsNoProblem() {
		assertEquals(Map.of("foulflesh", 1), DropStats.countItems(Arrays.asList(null, "Foul Flesh")));
		assertTrue(DropStats.countItems(List.of()).isEmpty());
	}
}
