package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhoenixTimelineTest {
	private static final float EPS = 1.0E-3F;
	private static final float FLIGHT_START = PhoenixTimeline.DARKEN;
	private static final float IGNITE_START = FLIGHT_START + PhoenixTimeline.FLIGHT;
	private static final float REVEAL_START = IGNITE_START + PhoenixTimeline.IGNITE;
	private static final float OUTRO_START = REVEAL_START + PhoenixTimeline.REVEAL;

	@Test
	void phasesFollowEachOther() {
		PhoenixTimeline timeline = new PhoenixTimeline();
		assertEquals(PhoenixTimeline.Phase.DARKEN, timeline.phaseAt(0.0F));
		assertEquals(PhoenixTimeline.Phase.FLIGHT, timeline.phaseAt(FLIGHT_START + 0.01F));
		assertEquals(PhoenixTimeline.Phase.IGNITE, timeline.phaseAt(IGNITE_START + 0.01F));
		assertEquals(PhoenixTimeline.Phase.REVEAL, timeline.phaseAt(REVEAL_START + 0.01F));
		assertEquals(PhoenixTimeline.Phase.OUTRO, timeline.phaseAt(OUTRO_START + 0.01F));
		assertFalse(timeline.isDone(OUTRO_START + PhoenixTimeline.OUTRO - 0.01F));
		assertTrue(timeline.isDone(OUTRO_START + PhoenixTimeline.OUTRO + 0.01F));
		assertEquals(OUTRO_START + PhoenixTimeline.OUTRO, timeline.duration(), EPS);
	}

	@Test
	void theScreenDarkensFirstAndLightensAtTheEnd() {
		PhoenixTimeline timeline = new PhoenixTimeline();
		assertEquals(0.0F, timeline.darkness(0.0F), EPS);
		assertEquals(0.5F, timeline.darkness(PhoenixTimeline.DARKEN / 2.0F), EPS);
		assertEquals(1.0F, timeline.darkness(IGNITE_START), EPS);
		assertEquals(1.0F, timeline.darkness(OUTRO_START), EPS);
		assertEquals(0.5F, timeline.darkness(OUTRO_START + PhoenixTimeline.OUTRO / 2.0F), EPS);
		assertEquals(0.0F, timeline.darkness(OUTRO_START + PhoenixTimeline.OUTRO), EPS);
		assertEquals(0.0F, timeline.revealVisibility(IGNITE_START), EPS);
		assertEquals(1.0F, timeline.revealVisibility(REVEAL_START + 1.0F), EPS);
	}

	@Test
	void hurryKeepsTheFlightButShortensTheReveal() {
		PhoenixTimeline timeline = new PhoenixTimeline();
		timeline.hurry(FLIGHT_START + 1.0F);
		assertEquals(PhoenixTimeline.Phase.FLIGHT, timeline.phaseAt(FLIGHT_START + 2.0F));
		assertEquals(PhoenixTimeline.Phase.REVEAL, timeline.phaseAt(REVEAL_START + PhoenixTimeline.MIN_REVEAL - 0.01F));
		assertEquals(PhoenixTimeline.Phase.OUTRO, timeline.phaseAt(REVEAL_START + PhoenixTimeline.MIN_REVEAL + 0.01F));

		PhoenixTimeline late = new PhoenixTimeline();
		float now = REVEAL_START + 3.0F;
		late.hurry(now);
		assertEquals(PhoenixTimeline.Phase.REVEAL, late.phaseAt(now + 0.99F));
		assertEquals(PhoenixTimeline.Phase.OUTRO, late.phaseAt(now + 1.01F));
		// In the outro, hurry changes nothing.
		float duration = late.duration();
		late.hurry(now + 1.5F);
		assertEquals(duration, late.duration(), EPS);
	}

	@Test
	void skipFadesOutAtOnce() {
		PhoenixTimeline timeline = new PhoenixTimeline();
		timeline.skip(2.0F);
		assertEquals(PhoenixTimeline.Phase.OUTRO, timeline.phaseAt(2.0F));
		assertTrue(timeline.isDone(2.0F + PhoenixTimeline.OUTRO + 0.01F));
	}

	@Test
	void thePhoenixCrossesTheWholeScreen() {
		assertTrue(PhoenixTimeline.pathX(0.0F) < 0.0F, "starts left of the screen");
		assertTrue(PhoenixTimeline.pathX(1.0F) > 1.0F, "ends right of the screen");
		float previous = Float.NEGATIVE_INFINITY;
		for (int i = 0; i <= 100; i++) {
			float p = i / 100.0F;
			float x = PhoenixTimeline.pathX(p);
			float y = PhoenixTimeline.pathY(p);
			assertTrue(x > previous, "always flies to the right");
			assertTrue(y > 0.25F && y < 0.75F, "stays in the middle band: " + y);
			previous = x;
		}
		assertTrue(PhoenixTimeline.heading(0.1F, 1280.0F, 720.0F) < 0.0F, "rises at the start");
		assertTrue(PhoenixTimeline.heading(0.9F, 1280.0F, 720.0F) > 0.0F, "sinks at the end");
		for (int i = 0; i < 50; i++) {
			float flap = PhoenixTimeline.flap(i * 0.07F);
			assertTrue(flap >= -1.0F && flap <= 1.0F);
		}
	}
}
