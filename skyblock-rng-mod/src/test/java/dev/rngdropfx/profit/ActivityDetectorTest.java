package dev.rngdropfx.profit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ActivityDetectorTest {
	private static final TrackerId DIAMOND = TrackerId.of(Gather.DIAMOND);
	private static final TrackerId COAL = TrackerId.of(Gather.COAL);
	private static final TrackerId COMBAT = TrackerId.of(Activity.COMBAT, ProfitArea.DEEP_CAVERNS);
	private final Map<TrackerId, Long> time = new HashMap<>();
	private final ActivityDetector detector = new ActivityDetector((tracker, ms, at) -> time.merge(tracker, ms, Long::sum));

	private long dig(TrackerId tracker, int blocks, long from) {
		long now = from;
		for (int i = 0; i < blocks; i++) {
			detector.dig(tracker, from + i, now);
			now += 500L;
		}
		return now - 500L;
	}

	@Test
	void threeBlocksStartAnAction() {
		long now = dig(DIAMOND, 2, 1000L);
		assertNull(detector.current(60_000L, now), "two blocks may be on the way");
		detector.dig(DIAMOND, 99L, now + 500L);
		assertEquals(DIAMOND, detector.current(60_000L, now + 500L));
		assertNull(detector.current(30_000L, now + 31_000L), "stopped");
	}

	@Test
	void oneBlockHeldCountsOnceASecond() {
		for (long now = 0L; now < 1_900L; now += 50L) {
			detector.dig(DIAMOND, 7L, 10_000L + now);
		}
		assertNull(detector.current(60_000L, 12_000L));
		detector.dig(DIAMOND, 7L, 12_050L);
		assertEquals(DIAMOND, detector.current(60_000L, 12_050L), "a hard block for two seconds is mining too");
	}

	@Test
	void anOreOnTheWayChangesNothing() {
		long now = dig(DIAMOND, 8, 1000L);
		detector.dig(COAL, 500L, now + 200L);
		detector.dig(COAL, 501L, now + 400L);
		assertEquals(DIAMOND, detector.current(60_000L, now + 400L));
		now = dig(COAL, 12, now + 5_000L);
		assertEquals(COAL, detector.current(60_000L, now), "but a new vein does");
	}

	@Test
	void breaksDoNotCount() {
		long now = dig(DIAMOND, 5, 0L);
		assertEquals(2_000L, time.get(DIAMOND));
		now = dig(DIAMOND, 1, now + 40_000L);
		assertEquals(42_000L, time.get(DIAMOND), "a short break is part of it");
		dig(DIAMOND, 1, now + 600_000L);
		assertEquals(42_000L, time.get(DIAMOND), "ten minutes away are not");
	}

	@Test
	void aMobAtTheVeinIsNoFight() {
		long now = dig(DIAMOND, 6, 0L);
		for (int i = 0; i < 5; i++) {
			detector.fight(COMBAT, 2, now + 5_000L + i * 1000L);
		}
		assertEquals(DIAMOND, detector.current(60_000L, now + 10_000L));
		for (int i = 0; i < 5; i++) {
			detector.fight(COMBAT, 2, now + 60_000L + i * 1000L);
		}
		assertEquals(COMBAT, detector.current(60_000L, now + 65_000L));
	}

	@Test
	void anythingGoesBeforeBeingInTheRift() {
		TrackerId timite = TrackerId.of(Gather.TIMITE);
		for (int i = 0; i < 10; i++) {
			detector.sign(TrackerId.RIFT, 1, i * 1000L);
		}
		assertEquals(TrackerId.RIFT, detector.current(5_000L, 9_000L));
		detector.dig(timite, 1L, 9_100L);
		detector.dig(timite, 2L, 9_400L);
		detector.dig(timite, 3L, 9_800L);
		assertEquals(timite, detector.current(5_000L, 9_800L));
	}
}
