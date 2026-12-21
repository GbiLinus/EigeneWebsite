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
}
