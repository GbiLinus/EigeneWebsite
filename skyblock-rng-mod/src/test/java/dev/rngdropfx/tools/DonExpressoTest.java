package dev.rngdropfx.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DonExpressoTest {
	private static final long T = 1_000_000L;

	@Test
	void startRunsTenMinutesAndWarnsAtBothMoments() {
		DonExpresso don = new DonExpresso();
		assertTrue(don.onChat("MITHRIL GOURMAND STARTED!", T));
		assertEquals(600_000L, don.remaining(T));
		assertTrue(don.running(T));
		// Nothing until 1:45 before the end.
		assertFalse(don.checkWarnings(T + 400_000L, 105, 30));
		assertTrue(don.checkWarnings(T + 495_000L, 105, 30));
		assertFalse(don.checkWarnings(T + 500_000L, 105, 30));
		assertTrue(don.checkWarnings(T + 570_000L, 105, 30));
		assertFalse(don.checkWarnings(T + 580_000L, 105, 30));
		assertEquals("0:30", DonExpresso.clock(30_000L));
		assertEquals("1:45", DonExpresso.clock(104_200L));
	}

	@Test
	void finishedEarlyLeavesInOneMinute() {
		DonExpresso don = new DonExpresso();
		don.onChat("MITHRIL GOURMAND STARTED!", T);
		assertTrue(don.onChat("Don Expresso is leaving in 1 minute! Make sure to feed him everything you have before he leaves!", T + 200_000L));
		assertEquals(60_000L, don.remaining(T + 200_000L));
		// Below 1:45 already: one banner now, the second one at 0:30.
		assertTrue(don.checkWarnings(T + 200_100L, 105, 30));
		assertFalse(don.checkWarnings(T + 220_000L, 105, 30));
		assertTrue(don.checkWarnings(T + 230_000L, 105, 30));
		// The 20 seconds line sets the clock again without a new warning.
		don.onChat("Don Expresso is leaving in 20 seconds! Make sure to feed him everything you have before he leaves! [Teleport to Don Expresso]",
				T + 240_500L);
		assertEquals(20_000L, don.remaining(T + 240_500L));
		assertFalse(don.checkWarnings(T + 241_000L, 105, 30));
	}

	@Test
	void endAndPlayerChat() {
		DonExpresso don = new DonExpresso();
		don.onChat("MITHRIL GOURMAND STARTED!", T);
		assertFalse(don.onChat("[MVP+] Steve: Don Expresso is leaving in 1 minute!", T + 1000L));
		assertEquals(599_000L, don.remaining(T + 1000L));
		assertTrue(don.onChat("MITHRIL GOURMAND ENDED!", T + 2000L));
		assertFalse(don.running(T + 2000L));
		assertEquals(0L, don.remaining(T + 2000L));
		assertTrue(don.onChat("The Mithril Gourmand event starts in 20 seconds!", T));
		assertFalse(don.running(T));
	}

	@Test
	void warningsSwitchedOff() {
		DonExpresso don = new DonExpresso();
		don.onChat("MITHRIL GOURMAND STARTED!", T);
		assertFalse(don.checkWarnings(T + 599_000L, 0, 0));
		assertTrue(don.checkWarnings(T + 599_500L, 0, 1));
	}
}
