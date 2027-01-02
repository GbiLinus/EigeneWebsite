package dev.rngdropfx.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TickRateMeterTest {
	private static final long SECOND = 1_000_000_000L;

	@Test
	void unknownUntilTwoUpdatesASecondApart() {
		TickRateMeter meter = new TickRateMeter();
		assertTrue(Float.isNaN(meter.tps(0L)));
		meter.onTime(100L, 0L);
		assertTrue(Float.isNaN(meter.tps(0L)));
		meter.onTime(110L, SECOND / 2);
		assertTrue(Float.isNaN(meter.tps(SECOND / 2)));
		meter.onTime(120L, SECOND);
		assertEquals(20.0F, meter.tps(SECOND), 0.01F);
	}

	@Test
	void aLaggingServer() {
		TickRateMeter meter = new TickRateMeter();
		// 20 ticks every 1.25 seconds: 16 TPS.
		for (int i = 0; i <= 8; i++) {
			meter.onTime(1000L + i * 20L, i * (SECOND + SECOND / 4));
		}
		assertEquals(16.0F, meter.tps(8 * (SECOND + SECOND / 4)), 0.05F);
	}

	@Test
	void neverAboveTwenty() {
		TickRateMeter meter = new TickRateMeter();
		meter.onTime(0L, 0L);
		meter.onTime(25L, SECOND);
		assertEquals(20.0F, meter.tps(SECOND), 0.001F);
	}

	@Test
	void silenceCountsWhenTheServerFreezes() {
		TickRateMeter meter = new TickRateMeter();
		for (int i = 0; i <= 5; i++) {
			meter.onTime(i * 20L, i * SECOND);
		}
		assertEquals(20.0F, meter.tps(5 * SECOND + SECOND / 2), 0.01F);
		// Nothing for 10 seconds: 100 ticks in 5 s of updates plus 9 s of silence.
		float frozen = meter.tps(15 * SECOND);
		assertTrue(frozen < 8.0F, "tps " + frozen);
	}

	@Test
	void aWorldChangeStartsOver() {
		TickRateMeter meter = new TickRateMeter();
		meter.onTime(5000L, 0L);
		meter.onTime(5020L, SECOND);
		meter.onTime(40L, 2 * SECOND);
		assertTrue(Float.isNaN(meter.tps(2 * SECOND)));
		meter.onTime(60L, 3 * SECOND);
		assertEquals(20.0F, meter.tps(3 * SECOND), 0.01F);
	}

	@Test
	void repeatedUpdatesAreIgnored() {
		TickRateMeter meter = new TickRateMeter();
		meter.onTime(0L, 0L);
		meter.onTime(0L, SECOND / 2);
		meter.onTime(20L, SECOND);
		assertEquals(20.0F, meter.tps(SECOND), 0.01F);
	}
}
