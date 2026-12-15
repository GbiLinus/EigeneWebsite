package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DancerTest {
	@Test
	void theLegsKickInTurn() {
		float half = Dancer.KICK / 2.0F;
		assertNotEquals(Dancer.kickingSide(half), Dancer.kickingSide(Dancer.KICK + half));
		assertEquals(Dancer.kickingSide(half), Dancer.kickingSide(2.0F * Dancer.KICK + half));
	}

	@Test
	void theKickingLegSwingsOutAndTheBodyHops() {
		float half = Dancer.KICK / 2.0F;
		Boxes3D.Limbs right = Dancer.pose(half);
		Boxes3D.Limbs left = Dancer.pose(Dancer.KICK + half);
		assertTrue(Math.abs(right.rightLeg[2]) > 0.5F && Math.abs(right.leftLeg[2]) < 0.2F);
		assertTrue(Math.abs(left.leftLeg[2]) > 0.5F && Math.abs(left.rightLeg[2]) < 0.2F);
		assertTrue(Dancer.hop(half) > 0.1F);
		assertEquals(0.0F, Dancer.hop(0.0F), 1.0E-6F);
	}

	@Test
	void oneHandStaysAtTheForeheadThroughTheDance() {
		for (float t = 0.0F; t < 2.0F; t += 0.05F) {
			Boxes3D.Limbs limbs = Dancer.pose(t);
			assertTrue(limbs.rightArm[0] < -2.0F, "the right arm is raised to the head at " + t);
		}
	}
}
