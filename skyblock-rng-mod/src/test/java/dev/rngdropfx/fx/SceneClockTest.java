package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SceneClockTest {
	private static SceneClock clock() {
		return new SceneClock(new String[] {"DARKEN", "FIGHT", "REVEAL", "OUTRO"}, new float[] {0.5F, 2.0F, 4.0F, 1.0F}, 2, 1.5F);
	}

	@Test
	void partsFollowEachOther() {
		SceneClock clock = clock();
		assertEquals("DARKEN", clock.phaseAt(0.0F));
		assertEquals("DARKEN", clock.phaseAt(0.49F));
		assertEquals("FIGHT", clock.phaseAt(0.5F));
		assertEquals("REVEAL", clock.phaseAt(2.5F));
		assertEquals("OUTRO", clock.phaseAt(6.5F));
		assertEquals("DONE", clock.phaseAt(7.5F));
		assertEquals(7.5F, clock.duration(), 1.0E-5F);
		assertTrue(clock.isDone(7.5F));
		assertFalse(clock.isDone(7.4F));
		assertEquals(2, clock.indexOf("REVEAL"));
		assertEquals(-1, clock.indexOf("NOPE"));
	}

	@Test
	void sinceAndLocalCountFromThePartStart() {
		SceneClock clock = clock();
		assertEquals(-0.5F, clock.since(1, 0.0F), 1.0E-5F);
		assertEquals(1.0F, clock.since(1, 1.5F), 1.0E-5F);
		assertEquals(0.5F, clock.local(1, 1.5F), 1.0E-5F);
		assertEquals(0.0F, clock.local(2, 1.0F), 1.0E-5F);
		assertEquals(1.0F, clock.local(1, 5.0F), 1.0E-5F);
		assertEquals(0.5F, clock.sinceReveal(3.0F), 1.0E-5F);
	}

	@Test
	void coverFadesInThenOut() {
		SceneClock clock = clock();
		assertEquals(0.0F, clock.cover(0.0F), 1.0E-5F);
		assertEquals(0.5F, clock.cover(0.25F), 1.0E-5F);
		assertEquals(1.0F, clock.cover(4.0F), 1.0E-5F);
		assertEquals(0.5F, clock.cover(7.0F), 1.0E-5F);
		assertEquals(0.0F, clock.cover(7.5F), 1.0E-5F);
		assertEquals(0.0F, clock.revealVisibility(2.0F), 1.0E-5F);
		assertEquals(1.0F, clock.revealVisibility(3.0F), 1.0E-5F);
		assertEquals(0.5F, clock.revealVisibility(7.0F), 1.0E-5F);
	}

	@Test
	void hurryShortensTheRevealButKeepsTheMinimum() {
		SceneClock clock = clock();
		// During the fight: the reveal still lasts its minimum.
		clock.hurry(1.0F);
		assertEquals(2.5F + 1.5F, clock.start(3), 1.0E-5F);
		assertEquals("REVEAL", clock.phaseAt(3.9F));
		assertEquals("OUTRO", clock.phaseAt(4.0F));

		// Late in the reveal: one more second, never earlier than now.
		SceneClock late = clock();
		late.hurry(5.0F);
		assertEquals(6.0F, late.start(3), 1.0E-5F);
		// A hurry never makes it longer.
		late.hurry(5.8F);
		assertEquals(6.0F, late.start(3), 1.0E-5F);
	}

	@Test
	void skipStartsTheOutroAtOnce() {
		SceneClock clock = clock();
		clock.skip(1.2F);
		assertEquals("OUTRO", clock.phaseAt(1.2F));
		assertEquals(2.2F, clock.duration(), 1.0E-5F);
		assertEquals(1.0F, clock.progress(2.2F), 1.0E-5F);
		// A second skip changes nothing.
		clock.skip(1.8F);
		assertEquals(2.2F, clock.duration(), 1.0E-5F);
	}

	@Test
	void rejectsBrokenSchedules() {
		assertThrows(IllegalArgumentException.class, () -> new SceneClock(new String[] {"A", "OUTRO"}, new float[] {1.0F}, 0, 1.0F));
		assertThrows(IllegalArgumentException.class, () -> new SceneClock(new String[] {"A", "OUTRO"}, new float[] {1.0F, 1.0F}, 1, 1.0F));
	}
}
