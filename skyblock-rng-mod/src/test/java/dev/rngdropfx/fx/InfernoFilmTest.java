package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.SceneDrops;
import dev.rngdropfx.detect.DropTier;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class InfernoFilmTest {
	private static final int THROWS = 40;
	/** One drop for each film. */
	private static final List<String> DROPS = List.of("kelvin inverter", "smoldering vi", "subzero inverter", "flame dye");

	private static InfernoThrow thrown(String key, long seed) {
		return InfernoThrow.of(key, 3, key.endsWith(" dye"), seed * 7919 + 13);
	}

	/** Throws of every film, with every way the dice can fall. */
	private static List<InfernoThrow> throwsOfAll() {
		List<InfernoThrow> out = new ArrayList<>();
		for (int seed = 0; seed < THROWS; seed++) {
			for (SceneDrops.Drop drop : SceneDrops.of(AnimationKind.INFERNO)) {
				out.add(thrown(drop.key(), seed));
			}
		}
		return out;
	}

	@Test
	void everyDropHasOneNumberAndEveryNumberOneToThreeDrops() {
		List<String> listed = new ArrayList<>();
		InfernoThrow.ALONE.forEach(listed::addAll);
		InfernoThrow.SECOND.forEach(listed::addAll);
		assertEquals(listed.size(), new HashSet<>(listed).size(), "a drop has two numbers");
		for (List<String> drops : InfernoThrow.ALONE) {
			assertTrue(drops.size() >= 1 && drops.size() <= 3, drops.toString());
		}
		for (List<String> drops : InfernoThrow.SECOND) {
			assertTrue(drops.size() >= 1 && drops.size() <= 3, drops.toString());
		}
		// All of them are drops of the boss, and all but the dye have a number.
		Set<String> known = new HashSet<>();
		for (SceneDrops.Drop drop : SceneDrops.of(AnimationKind.INFERNO)) {
			known.add(drop.key());
		}
		known.remove("flame dye");
		assertEquals(known, new HashSet<>(listed));
	}

	@Test
	void theHigherTheNumberTheRarerTheDrop() {
		int[] best = new int[22];
		int[] worst = new int[22];
		Arrays.fill(worst, 9);
		for (SceneDrops.Drop drop : SceneDrops.of(AnimationKind.INFERNO)) {
			int sum = thrown(drop.key(), 1).sum();
			best[sum] = Math.max(best[sum], drop.tier().level());
			worst[sum] = Math.min(worst[sum], drop.tier().level());
			for (long seed = 2; seed < 50; seed++) {
				assertEquals(sum, thrown(drop.key(), seed).sum(), drop.name() + " does not always have the same number");
			}
		}
		int level = 0;
		for (int sum = 1; sum < best.length; sum++) {
			if (best[sum] > 0) {
				assertTrue(worst[sum] >= level, "a " + sum + " is less than the number before it");
				level = best[sum];
			}
		}
		assertEquals(0, best[7], "seven is the devil's number");
		assertEquals(DropTier.RNGESUS_INCARNATE.level(), best[21]);
	}

	@Test
	void onlyASixCallsAnotherDie() {
		boolean alone = false;
		boolean called = false;
		for (InfernoThrow numbers : throwsOfAll()) {
			if (numbers.devil()) {
				assertEquals(3, numbers.dice());
				for (int die = 0; die < 3; die++) {
					assertEquals(7, numbers.shown(die));
					assertEquals(6, numbers.side(die));
				}
				assertEquals("7 7 7", numbers.words());
				continue;
			}
			assertTrue(numbers.shown(0) >= 1 && numbers.shown(0) <= 6);
			assertTrue(numbers.dice() == 1 || numbers.shown(0) == 6, "another die after a " + numbers.shown(0));
			alone |= numbers.dice() == 1 && numbers.shown(0) == 6;
			called |= numbers.dice() == 2;
		}
		assertTrue(alone, "a second die always comes");
		assertTrue(called, "a second die never comes");
		assertEquals("6 + 6", thrown("sharpness vii", 3).words());
		assertEquals("3", thrown("kelvin inverter", 3).words());
	}

	@Test
	void aDropTheFilmDoesNotKnowGoesByItsTier() {
		int before = 0;
		for (int level = -1; level <= 7; level++) {
			for (long seed = 0; seed < 60; seed++) {
				InfernoThrow numbers = InfernoThrow.of(null, level, false, seed);
				assertFalse(numbers.devil());
				assertNotEquals(7, numbers.sum());
				assertTrue(level > 2 || numbers.sum() < 6, level + " threw " + numbers.sum());
				assertTrue(level < 3 || numbers.sum() >= 6, level + " threw " + numbers.sum());
			}
			int sum = InfernoThrow.of("something new", level, false, 4).sum();
			assertTrue(level < 2 || sum >= before);
			before = sum;
		}
		assertTrue(InfernoThrow.of(null, 1, true, 5).devil(), "another dye");
	}

	/** Two numbers on one edge: they are neighbours, never the same and never opposite each other. */
	@Test
	void aDieStandsBetweenTwoNeighbours() {
		boolean left = false;
		boolean right = false;
		for (InfernoThrow numbers : throwsOfAll()) {
			for (int die = 0; die < numbers.dice(); die++) {
				assertNotEquals(numbers.side(die), numbers.nearly(die));
				assertNotEquals(7, numbers.side(die) + numbers.nearly(die));
				assertTrue(numbers.nearly(die) >= 1 && numbers.nearly(die) <= 6);
				left |= numbers.left(die);
				right |= !numbers.left(die);
			}
		}
		assertTrue(left && right);
	}

	@Test
	void everyDieShowsItsNumberWhenItLies() {
		for (InfernoThrow numbers : throwsOfAll()) {
			InfernoStory.Course course = InfernoStory.Course.of(numbers);
			InfernoStory.Die[] dice = InfernoStory.dice(numbers);
			assertEquals(numbers.dice(), dice.length);
			for (int die = 0; die < dice.length; die++) {
				for (double t = course.falls[die]; t < course.burst; t += 0.07) {
					InfernoStory.Pose pose = dice[die].at(t);
					assertEquals(numbers.side(die), InfernoStory.top(pose.turn()));
					if (t > course.falls[die] + 0.2) {
						assertEquals(1.0, pose.at().y, 1.0E-6);
						assertEquals(1.0, InfernoStory.side(numbers.side(die)).rotate(pose.turn()).y, 1.0E-6);
					}
				}
				// On its edge the other number is on top for a while.
				boolean nearly = die == 2;
				for (double t = course.stands[die]; t < course.falls[die]; t += 0.02) {
					nearly |= InfernoStory.top(dice[die].at(t).turn()) == numbers.nearly(die);
				}
				assertTrue(nearly, "die " + die + " was never close to the other number");
			}
		}
	}

	@Test
	void theDiceNeverSinkIntoTheAltarNorIntoEachOther() {
		for (InfernoThrow numbers : throwsOfAll().subList(0, 16 * 12)) {
			InfernoStory.Course course = InfernoStory.Course.of(numbers);
			InfernoStory.Die[] dice = InfernoStory.dice(numbers);
			for (double t = 0.0; t < course.burst; t += 1.0 / 120.0) {
				for (int die = 0; die < dice.length; die++) {
					if (t < course.seen(die)) {
						continue;
					}
					InfernoStory.Pose pose = dice[die].at(t);
					double lowest = 9.0;
					for (int corner = 0; corner < 8; corner++) {
						Vector3d p = new Vector3d((corner & 1) * 2 - 1, (corner >> 1 & 1) * 2 - 1, (corner >> 2) * 2 - 1).rotate(pose.turn());
						lowest = Math.min(lowest, p.y + pose.at().y);
					}
					assertTrue(lowest > -0.02, "die " + die + " in the ground by " + lowest + " at " + t);
					if (t > course.strikes[die]) {
						assertTrue(Math.hypot(pose.at().x, pose.at().z) < 7.2, "die " + die + " off the altar at " + t);
					}
					for (int other = 0; other < die; other++) {
						double apart = dice[other].at(t).at().distance(pose.at());
						assertTrue(apart > 2.85, "the dice " + other + " and " + die + " touch at " + t + ": " + apart);
					}
				}
			}
		}
	}

	@Test
	void theyMoveWithoutAJump() {
		for (String drop : DROPS) {
			for (int seed = 0; seed < 6; seed++) {
				InfernoThrow numbers = thrown(drop, seed);
				InfernoStory.Course course = InfernoStory.Course.of(numbers);
				InfernoStory.Die[] dice = InfernoStory.dice(numbers);
				for (int die = 0; die < dice.length; die++) {
					double step = 1.0 / 480.0;
					double from = course.seen(die);
					InfernoStory.Pose before = dice[die].at(from);
					for (double t = from + step; t < course.burst; t += step) {
						InfernoStory.Pose now = dice[die].at(t);
						double most = (t < course.strikes[die] + 0.02 ? 42.0 : 24.0) * step + 0.02;
						assertTrue(now.at().distance(before.at()) < most, "die " + die + " jumped " + now.at().distance(before.at()) + " at " + t);
						double turned = 2.0 * Math.acos(Math.min(1.0, Math.abs(now.turn().dot(before.turn()))));
						assertTrue(turned < 0.11, "die " + die + " turned " + turned + " at " + t);
						before = now;
					}
				}
			}
		}
	}

	@Test
	void theTouchesAreInOrderAndInTheShot() {
		for (String drop : DROPS) {
			InfernoThrow numbers = thrown(drop, 9);
			InfernoStory.Course course = InfernoStory.Course.of(numbers);
			InfernoStory.Die[] dice = InfernoStory.dice(numbers);
			for (int die = 0; die < dice.length; die++) {
				double[] times = dice[die].touches();
				assertEquals(course.strikes[die], times[0], 0.01);
				assertEquals(course.stands[die], times[times.length - 1], 0.01);
				for (int i = 1; i < times.length; i++) {
					assertTrue(times[i] > times[i - 1] + 0.1);
				}
			}
		}
	}

	/** Until the first number lies, all films look the same: nobody may know before what comes. */
	@Test
	void everyFilmBeginsTheSame() {
		for (InfernoStory.Course course : InfernoStory.Course.values()) {
			assertEquals(InfernoStory.STRIKE, course.strikes[0]);
			assertEquals(InfernoStory.EDGE, course.stands[0]);
			assertEquals(InfernoStory.FALL, course.falls[0]);
			for (double t = 0.0; t < InfernoStory.FALL + 0.1; t += 0.01) {
				assertEquals(InfernoStory.Course.LOW.camera(t), course.camera(t));
			}
		}
		// And after a six nobody knows whether another one comes, until it does.
		for (double t = 0.0; t < InfernoStory.Course.TWO.call(); t += 0.01) {
			assertEquals(InfernoStory.Course.SIX.camera(t), InfernoStory.Course.TWO.camera(t));
		}
		assertTrue(InfernoStory.Course.SIX.number > InfernoStory.Course.TWO.strikes[1], "the six gives up before the second die could have come");
	}

	@Test
	void everyFilmTellsItsStoryInOrder() {
		for (InfernoStory.Course course : InfernoStory.Course.values()) {
			double before = 0.0;
			for (int die = 0; die < course.dice(); die++) {
				assertTrue(course.strikes[die] > before);
				assertTrue(course.stands[die] > course.strikes[die]);
				assertTrue(course.falls[die] > course.stands[die]);
				before = course.falls[die];
			}
			double[] rest = {course.lies(), course.number, course.crack, course.burst, course.arena(), course.leave, course.end};
			for (int i = 1; i < rest.length; i++) {
				assertTrue(rest[i] > rest[i - 1], course + " " + i);
			}
			assertTrue(course.leave - course.burst >= 2.2, "the drop is seen too shortly");
			SceneClock clock = InfernoAnimation.clock(course);
			assertEquals(course.end, clock.duration(), 1.0E-4);
			assertEquals(course.burst, clock.start(clock.indexOf("REVEAL")), 1.0E-4);
			assertEquals("SUM", clock.phaseAt((float) course.crack));
			// A shot lasts long enough to be understood.
			int camera = -1;
			double since = -1.0;
			for (double t = 0.0; t < course.leave; t += 0.005) {
				if (course.camera(t) != camera) {
					assertTrue(camera < 0 || t - since > 0.5, course + ": a shot of " + (t - since) + " s");
					camera = course.camera(t);
					since = t;
					assertEquals(t, course.cut(t), 0.006);
				}
			}
		}
	}

	@Test
	void everyFilmHasItsSound() throws java.io.IOException {
		for (InfernoStory.Course course : InfernoStory.Course.values()) {
			byte[] sound = Files.readAllBytes(Path.of("src/main/resources/assets/rngdropfx/sounds", course.sound + ".ogg"));
			// The last page of an Ogg file tells how many samples came before it.
			int page = sound.length - 27;
			while (sound[page] != 'O' || sound[page + 1] != 'g' || sound[page + 2] != 'g' || sound[page + 3] != 'S') {
				page--;
			}
			long samples = 0;
			for (int i = 7; i >= 0; i--) {
				samples = samples << 8 | sound[page + 6 + i] & 255;
			}
			// The first page holds the head of the sound, and that the rate.
			int rate = sound[40] & 255 | (sound[41] & 255) << 8 | (sound[42] & 255) << 16;
			double seconds = (double) samples / rate;
			assertTrue(seconds > course.end && seconds < course.end + 2.5, course + " sounds for " + seconds + " s");
		}
	}

	/** What looks like a stutter: a set that changes its speed from one picture to the next because the camera follows a bounce. */
	@Test
	void theCameraMovesWithoutJerks() {
		double[] a = new double[2];
		double[] b = new double[2];
		double[] c = new double[2];
		double step = 1.0 / 60.0;
		for (InfernoThrow numbers : throwsOfAll().subList(0, 16 * 12)) {
			InfernoStory.Course course = InfernoStory.Course.of(numbers);
			InfernoStory.Die[] dice = InfernoStory.dice(numbers);
			InfernoStory.Gaze gaze = new InfernoStory.Gaze(course, dice);
			for (int die = 0; die < dice.length; die++) {
				for (double t = course.strikes[die] + step; t < course.burst - step; t += step) {
					gaze.at(t - step, die, a);
					gaze.at(t, die, b);
					gaze.at(t + step, die, c);
					for (int k = 0; k < 2; k++) {
						// The third one pulls the camera only a little.
						double change = Math.abs(c[k] - 2.0 * b[k] + a[k]) * (die == 2 ? 0.34 : 1.0);
						assertTrue(change < 0.010, "at " + t + " the camera jerks by " + change + " blocks");
					}
					// Calm, but it never loses it.
					Vector3d at = dice[die].at(t).at();
					assertTrue(Math.hypot(at.x - b[0], at.z - b[1]) < 1.5, "at " + t + " the camera lost die " + die);
				}
			}
		}
	}
}
