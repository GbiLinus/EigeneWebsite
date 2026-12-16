package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TotemRevealTest {
	@Test
	void startsSmallAndSettlesAtItsSize() {
		assertEquals(0.15F, TotemReveal.scale(0.0F), 1.0E-4F);
		assertEquals(1.0F, TotemReveal.scale(1.0F), 1.0E-4F);
		assertEquals(1.0F, TotemReveal.scale(1.5F), 1.0E-4F);
	}

	@Test
	void rushesAtTheCameraThenBacksOff() {
		float previous = TotemReveal.scale(0.0F);
		for (int i = 1; i <= 42; i++) {
			float now = TotemReveal.scale(i / 100.0F);
			assertTrue(now >= previous, "grows until the peak");
			previous = now;
		}
		assertEquals(3.0F, TotemReveal.scale(0.42F), 1.0E-3F);
		for (int i = 43; i <= 100; i++) {
			float now = TotemReveal.scale(i / 100.0F);
			assertTrue(now <= previous + 1.0E-5F, "shrinks back after the peak");
			previous = now;
		}
	}

	@Test
	void spinsWholeTurnsAndEndsFacingFront() {
		assertEquals(0.0F, TotemReveal.spin(0.0F), 1.0E-5F);
		assertEquals(1.0F, (float) Math.cos(TotemReveal.spin(1.0F)), 1.0E-4F);
		assertEquals((float) (Math.PI * 6.0), TotemReveal.spin(1.0F), 1.0E-4F);
		// It turns fast at first and slows down as it settles.
		float early = TotemReveal.spin(0.1F) - TotemReveal.spin(0.0F);
		float late = TotemReveal.spin(1.0F) - TotemReveal.spin(0.9F);
		assertTrue(early > late * 10.0F);
	}

	@Test
	void textComesBeforeTheFlightEnds() {
		assertTrue(TotemReveal.TEXT < TotemReveal.FLIGHT);
		assertTrue(TotemReveal.TEXT > 0.5F);
	}
}
