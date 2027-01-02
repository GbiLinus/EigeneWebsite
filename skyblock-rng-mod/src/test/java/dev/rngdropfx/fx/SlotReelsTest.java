package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SlotReelsTest {
	@Test
	void everyReelStopsOnTheTarget() {
		for (long seed = 0; seed < 200; seed++) {
			int symbols = 2 + (int) (seed % 11);
			int target = (int) (seed * 7 % symbols);
			SlotReels reels = new SlotReels(symbols, target, seed);
			for (int reel = 0; reel < SlotReels.REELS; reel++) {
				int travel = reels.travel(reel);
				assertEquals(travel, reels.position(reel, SlotReels.STOPS[reel]), 1.0E-4F);
				assertEquals(travel, reels.position(reel, SlotReels.spinLength()), 1.0E-4F);
				assertEquals(target, reels.symbolAt(reel, travel), "seed " + seed + " reel " + reel);
			}
		}
	}

	@Test
	void theTargetOnlyShowsUpWhereItShould() {
		for (long seed = 0; seed < 100; seed++) {
			SlotReels reels = new SlotReels(12, 4, seed);
			for (int reel = 0; reel < SlotReels.REELS; reel++) {
				int travel = reels.travel(reel);
				for (int i = 0; i < travel; i++) {
					boolean early = reel == SlotReels.REELS - 1 && i == travel - 3;
					assertEquals(early, reels.symbolAt(reel, i) == 4, "seed " + seed + " reel " + reel + " place " + i);
				}
				// The neighbours of the target on the pay line are other symbols.
				assertNotEquals(4, reels.symbolAt(reel, travel - 1));
				assertNotEquals(4, reels.symbolAt(reel, travel + 1));
			}
		}
	}

	@Test
	void neighboursDifferWithEnoughSymbols() {
		SlotReels reels = new SlotReels(12, 0, 42L);
		for (int reel = 0; reel < SlotReels.REELS; reel++) {
			for (int i = 1; i < reels.travel(reel) + 4; i++) {
				assertNotEquals(reels.symbolAt(reel, i - 1), reels.symbolAt(reel, i), "reel " + reel + " place " + i);
			}
		}
	}

	@Test
	void reelsRunForwardAndStopOneAfterAnother() {
		SlotReels reels = new SlotReels(12, 3, 7L);
		for (int reel = 0; reel < SlotReels.REELS; reel++) {
			float last = -1.0F;
			for (float t = 0.0F; t < SlotReels.STOPS[reel]; t += 0.01F) {
				float position = reels.position(reel, t);
				assertTrue(position >= last, "reel " + reel + " ran back at " + t);
				last = position;
				assertTrue(reels.speed(reel, t) >= 0.0F);
			}
			assertFalse(reels.stopped(reel, SlotReels.STOPS[reel] - 0.01F));
			assertTrue(reels.stopped(reel, SlotReels.STOPS[reel]));
			assertEquals(0.0F, reels.speed(reel, SlotReels.STOPS[reel]), 0.0F);
		}
		assertTrue(SlotReels.STOPS[0] < SlotReels.STOPS[1] && SlotReels.STOPS[1] < SlotReels.STOPS[2]);
		assertTrue(reels.travel(0) < reels.travel(1) && reels.travel(1) < reels.travel(2));
		assertTrue(SlotReels.spinLength() > SlotReels.STOPS[SlotReels.REELS - 1] + SlotReels.SETTLE);
	}

	@Test
	void stripsWrapAround() {
		SlotReels reels = new SlotReels(5, 1, 3L);
		int length = reels.travel(0) + 4;
		assertEquals(reels.symbolAt(0, 2), reels.symbolAt(0, 2 + length));
		assertEquals(reels.symbolAt(0, length - 1), reels.symbolAt(0, -1));
	}

	@Test
	void rejectsBadInput() {
		assertThrows(IllegalArgumentException.class, () -> new SlotReels(1, 0, 0L));
		assertThrows(IllegalArgumentException.class, () -> new SlotReels(4, 4, 0L));
		assertThrows(IllegalArgumentException.class, () -> new SlotReels(4, -1, 0L));
	}
}
