package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class InfernoFilmTest {
	private static final int THROWS = 60;

	@Test
	void theDiceTellTheTierOfTheDrop() {
		for (int level = 1; level <= 5; level++) {
			int[] sums = InfernoThrow.SUMS[level - 1];
			boolean[] seen = new boolean[13];
			for (long seed = 0; seed < 400; seed++) {
				InfernoThrow numbers = InfernoThrow.roll(level, seed * 7919 + 13);
				assertTrue(numbers.first >= 1 && numbers.first <= 6 && numbers.second >= 1 && numbers.second <= 6);
				assertTrue(numbers.sum() >= sums[0] && numbers.sum() <= sums[1], level + " threw " + numbers.sum());
				assertEquals(level == 5, numbers.devil());
				assertTrue(numbers.first >= numbers.second);
				seen[numbers.sum()] = true;
				// Two numbers on one edge: they are neighbours, never opposite each other.
				assertNotEquals(numbers.second, numbers.nearly);
				assertNotEquals(7, numbers.second + numbers.nearly);
				assertNotEquals(numbers.first, numbers.beside);
				assertNotEquals(7, numbers.first + numbers.beside);
				if (level < 5 && numbers.second < 5) {
					assertTrue(numbers.nearly > numbers.second, "the other number would have been better");
				}
			}
			for (int sum = sums[0]; sum <= sums[1]; sum++) {
				assertTrue(seen[sum], "never threw " + sum);
			}
		}
		assertTrue(InfernoThrow.roll(-3, 1).sum() <= 6);
		assertTrue(InfernoThrow.roll(99, 1).devil());
	}

	@Test
	void everyDieShowsItsNumberWhenItLies() {
		for (int seed = 0; seed < THROWS; seed++) {
			InfernoThrow numbers = InfernoThrow.roll(1 + seed % 5, seed);
			InfernoStory.Die first = InfernoStory.first(numbers);
			InfernoStory.Die second = InfernoStory.second(numbers);
			for (double t = InfernoStory.SLAP + 0.2; t < InfernoStory.BURST; t += 0.05) {
				assertEquals(numbers.first, InfernoStory.top(first.at(t).turn()));
				assertEquals(numbers.second, InfernoStory.top(second.at(t).turn()));
				assertEquals(1.0, first.at(t).at().y, 1.0E-6);
				assertEquals(1.0, second.at(t).at().y, 1.0E-6);
				assertEquals(1.0, InfernoStory.side(numbers.second).rotate(second.at(t).turn()).y, 1.0E-6);
			}
			assertEquals(numbers.first, InfernoStory.top(first.at(InfernoStory.LIES).turn()));
			// At its closest to the other number that one is nearly on top.
			assertEquals(numbers.nearly, InfernoStory.top(second.at(2.84).turn()));
		}
	}

	@Test
	void theDiceNeverSinkIntoTheAltarNorIntoEachOther() {
		for (int seed = 0; seed < THROWS; seed++) {
			InfernoThrow numbers = InfernoThrow.roll(1 + seed % 5, seed);
			InfernoStory.Die[] dice = {InfernoStory.first(numbers), InfernoStory.second(numbers)};
			for (double t = 0.0; t < InfernoStory.BURST; t += 1.0 / 120.0) {
				for (InfernoStory.Die die : dice) {
					InfernoStory.Pose pose = die.at(t);
					double lowest = 9.0;
					for (int corner = 0; corner < 8; corner++) {
						Vector3d p = new Vector3d((corner & 1) * 2 - 1, (corner >> 1 & 1) * 2 - 1, (corner >> 2) * 2 - 1).rotate(pose.turn());
						lowest = Math.min(lowest, p.y + pose.at().y);
					}
					assertTrue(lowest > -0.02, "in the ground by " + lowest + " at " + t);
					if (t > InfernoStory.STRIKE_SECOND) {
						assertTrue(Math.hypot(pose.at().x, pose.at().z) < 7.2, "off the altar at " + t);
					}
				}
				if (t > InfernoStory.STRIKE_SECOND) {
					double apart = dice[0].at(t).at().distance(dice[1].at(t).at());
					assertTrue(apart > 2.9, "the dice touch at " + t + ": " + apart);
				}
			}
		}
	}

	@Test
	void theyMoveWithoutAJump() {
		InfernoThrow numbers = InfernoThrow.roll(4, 5);
		for (InfernoStory.Die die : new InfernoStory.Die[] {InfernoStory.first(numbers), InfernoStory.second(numbers)}) {
			double step = 1.0 / 480.0;
			InfernoStory.Pose before = die.at(0.0);
			for (double t = step; t < InfernoStory.BURST; t += step) {
				InfernoStory.Pose now = die.at(t);
				double most = (t < InfernoStory.STRIKE_SECOND + 0.02 ? 42.0 : 22.0) * step + 0.02;
				assertTrue(now.at().distance(before.at()) < most, "jumped " + now.at().distance(before.at()) + " at " + t);
				double turned = 2.0 * Math.acos(Math.min(1.0, Math.abs(now.turn().dot(before.turn()))));
				assertTrue(turned < 0.10, "turned " + turned + " at " + t);
				before = now;
			}
		}
	}

	@Test
	void theTouchesAreInOrderAndInTheShot() {
		InfernoThrow numbers = InfernoThrow.roll(3, 9);
		double[] first = InfernoStory.first(numbers).touches();
		double[] second = InfernoStory.second(numbers).touches();
		assertEquals(InfernoStory.STRIKE, first[0], 0.01);
		assertEquals(InfernoStory.STRIKE_SECOND, second[0], 0.01);
		assertEquals(InfernoStory.EDGE, second[second.length - 1], 0.01);
		for (double[] times : new double[][] {first, second}) {
			for (int i = 1; i < times.length; i++) {
				assertTrue(times[i] > times[i - 1] + 0.1);
			}
		}
	}

	/** What looks like a stutter: a set that changes its speed from one picture to the next because the camera follows a bounce. */
	@Test
	void theCameraMovesWithoutJerks() {
		double[] a = new double[2];
		double[] b = new double[2];
		double[] c = new double[2];
		double step = 1.0 / 60.0;
		for (int seed = 0; seed < THROWS; seed++) {
			InfernoThrow numbers = InfernoThrow.roll(1 + seed % 5, seed);
			InfernoStory.Die first = InfernoStory.first(numbers);
			InfernoStory.Die second = InfernoStory.second(numbers);
			InfernoStory.Gaze gaze = new InfernoStory.Gaze(first, second);
			for (double t = InfernoStory.STRIKE + step; t < InfernoStory.BURST - step; t += step) {
				gaze.at(t - step, 0.5, a);
				gaze.at(t, 0.5, b);
				gaze.at(t + step, 0.5, c);
				for (int k = 0; k < 2; k++) {
					double change = Math.abs(c[k] - 2.0 * b[k] + a[k]);
					assertTrue(change < 0.006, "at " + t + " the camera jerks by " + change + " blocks");
				}
				// Calm, but it never loses them.
				Vector3d one = first.at(t).at();
				Vector3d two = second.at(t).at();
				assertTrue(Math.hypot((one.x + two.x) / 2.0 - b[0], (one.z + two.z) / 2.0 - b[1]) < 0.9, "at " + t + " the camera lost the dice");
			}
		}
	}
}
