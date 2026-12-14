package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;

import org.junit.jupiter.api.Test;

class PlinkoPathTest {
	@Test
	void everyPathEndsInItsSlot() {
		Random random = new Random(42);
		for (int slot = 0; slot < PlinkoAnimation.SLOTS; slot++) {
			for (int run = 0; run < 50; run++) {
				boolean[] rights = PlinkoAnimation.path(slot, random);
				assertEquals(PlinkoAnimation.ROWS, rights.length);
				int count = 0;
				for (boolean right : rights) {
					if (right) {
						count++;
					}
				}
				assertEquals(slot, count, "a ball for slot " + slot + " must go right " + slot + " times");
			}
		}
	}

	@Test
	void ringColoursCoverEveryRing() {
		assertEquals(dev.rngdropfx.nucleus.NucleusLoot.RINGS, PlinkoAnimation.RING_COLORS.length);
	}
}
