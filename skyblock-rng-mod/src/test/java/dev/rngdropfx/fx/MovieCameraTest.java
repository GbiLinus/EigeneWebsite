package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class MovieCameraTest {
	@Test
	void startsInFrontOfThePlayerAndCircles() {
		assertEquals(180.0F + MovieCamera.START_OFFSET, MovieCamera.yawAt(0.0F, 0.0F), 1.0E-3F);
		float before = MovieCamera.yawAt(0.0F, 1.0F);
		float after = MovieCamera.yawAt(0.0F, 2.0F);
		assertEquals(MovieCamera.ORBIT_SPEED, MovieCamera.wrapDegrees(after - before), 1.0E-3F);
	}

	@Test
	void yawStaysInRange() {
		for (float seconds = 0.0F; seconds < 60.0F; seconds += 0.37F) {
			float yaw = MovieCamera.yawAt(170.0F, seconds);
			assertTrue(yaw >= -180.0F && yaw < 180.0F, "yaw out of range: " + yaw);
		}
	}

	@Test
	void pushesInThenDriftsOutWithinLimits() {
		assertEquals(MovieCamera.START_DISTANCE, MovieCamera.distanceAt(0.0F), 1.0E-4F);
		assertEquals(MovieCamera.CLOSE_DISTANCE, MovieCamera.distanceAt(MovieCamera.PUSH_IN), 1.0E-4F);
		float previous = MovieCamera.distanceAt(0.0F);
		for (float seconds = 0.0F; seconds < 120.0F; seconds += 0.05F) {
			float distance = MovieCamera.distanceAt(seconds);
			assertTrue(distance >= MovieCamera.CLOSE_DISTANCE - 1.0E-4F && distance <= MovieCamera.MAX_DISTANCE + 1.0E-4F);
			// No jumps: the move must be smooth from frame to frame.
			assertTrue(Math.abs(distance - previous) < 0.1F, "camera jumps at " + seconds);
			previous = distance;
		}
	}

	@Test
	void cranesUpSmoothly() {
		assertEquals(MovieCamera.START_PITCH, MovieCamera.pitchAt(0.0F), 1.0E-4F);
		assertEquals(MovieCamera.END_PITCH, MovieCamera.pitchAt(MovieCamera.CRANE), 1.0E-4F);
		assertEquals(MovieCamera.END_PITCH, MovieCamera.pitchAt(100.0F), 1.0E-4F);
	}

	@Test
	void wrapDegreesWorksForAnyAngle() {
		Random random = new Random(7);
		for (int i = 0; i < 1000; i++) {
			float angle = (random.nextFloat() - 0.5F) * 4000.0F;
			float wrapped = MovieCamera.wrapDegrees(angle);
			assertTrue(wrapped >= -180.0F && wrapped < 180.0F);
			float difference = (angle - wrapped) / 360.0F;
			assertEquals(Math.round(difference), difference, 1.0E-3F);
		}
	}

	@Test
	void sectorRowMatchesAPixelByPixelCheck() {
		Random random = new Random(42);
		float radius = 40.0F;
		for (int test = 0; test < 60; test++) {
			double limit = random.nextDouble() * Math.PI * 2.0;
			for (int row = -40; row < 40; row++) {
				double dy = row + 0.5;
				double half = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
				double[] spans = FxMath.sectorRow(dy, half, limit);
				for (int column = -40; column < 40; column++) {
					double dx = column + 0.5;
					if (Math.abs(dx) >= half - 0.01 || Math.abs(dx) < 0.01) {
						continue;
					}
					double angle = Math.atan2(dx, -dy);
					if (angle < 0.0) {
						angle += Math.PI * 2.0;
					}
					// Skip pixels right on the edge of the sector, where rounding may go either way.
					if (Math.abs(angle - limit) < 0.02) {
						continue;
					}
					boolean expected = angle <= limit;
					boolean actual = dx >= spans[0] && dx <= spans[1] || dx >= spans[2] && dx <= spans[3];
					assertEquals(expected, actual, "limit " + limit + " at " + dx + "," + dy);
				}
			}
		}
	}
}
