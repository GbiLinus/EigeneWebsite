package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.config.FilmQuality;
import org.junit.jupiter.api.Test;

/** The frame rate governor of the film stage and the cheap shapes that keep the 3D scenes fast. */
class FrameRateTest {
	private static final long MS = 1_000_000L;

	/** Feeds frames of the given length; returns the time after the last one. */
	private static long run(FilmGovernor governor, long start, int frames, float ms, int limit) {
		long now = start;
		for (int i = 0; i < frames; i++) {
			now += Math.round(ms * MS);
			governor.frame(now, limit);
		}
		return now;
	}

	@Test
	void fastFramesKeepTheFullLook() {
		FilmGovernor governor = new FilmGovernor();
		run(governor, 1L, 600, 8.0F, FilmGovernor.UNLIMITED);
		assertEquals(0, governor.level());
	}

	@Test
	void slowFramesStepTheQualityDown() {
		FilmGovernor governor = new FilmGovernor();
		run(governor, 1L, 11, 30.0F, FilmGovernor.UNLIMITED);
		assertEquals(1, governor.level());
		run(governor, 1L + 11 * 30 * MS, 10, 30.0F, FilmGovernor.UNLIMITED);
		assertEquals(2, governor.level());
	}

	@Test
	void farTooSlowFramesStepTwiceAndEndPlain() {
		FilmGovernor governor = new FilmGovernor();
		run(governor, 1L, 11, 120.0F, FilmGovernor.UNLIMITED);
		assertEquals(2, governor.level());
		run(governor, 1L + 11 * 120 * MS, 40, 120.0F, FilmGovernor.UNLIMITED);
		assertEquals(FilmGovernor.PLAIN, governor.level());
	}

	@Test
	void aSingleHitchChangesNothing() {
		FilmGovernor governor = new FilmGovernor();
		long now = run(governor, 1L, 30, 10.0F, FilmGovernor.UNLIMITED);
		now = run(governor, now, 1, 200.0F, FilmGovernor.UNLIMITED);
		now = run(governor, now, 2, 40.0F, FilmGovernor.UNLIMITED);
		run(governor, now, 30, 10.0F, FilmGovernor.UNLIMITED);
		assertEquals(0, governor.level());
	}

	@Test
	void pausesBetweenScenesAreNoFrames() {
		FilmGovernor governor = new FilmGovernor();
		long now = 1L;
		for (int i = 0; i < 20; i++) {
			now += 2_000 * MS;
			governor.frame(now, FilmGovernor.UNLIMITED);
		}
		assertEquals(0, governor.level());
	}

	@Test
	void framesAsLongAsAPauseAreSlowWhenTheyComeInARow() {
		FilmGovernor governor = new FilmGovernor();
		run(governor, 1L, 30, 600.0F, FilmGovernor.UNLIMITED);
		assertTrue(governor.level() > 0, "a film at less than two frames per second kept its full look");
	}

	@Test
	void shortPausesBetweenFastScenesAreNoFrames() {
		FilmGovernor governor = new FilmGovernor();
		long now = 1L;
		for (int scene = 0; scene < 40; scene++) {
			now = run(governor, now, 25, 10.0F, FilmGovernor.UNLIMITED);
			now = run(governor, now, 1, 800.0F, FilmGovernor.UNLIMITED);
		}
		assertEquals(0, governor.level());
	}

	@Test
	void theQualityComesBackSlowerAfterEachFailure() {
		FilmGovernor governor = new FilmGovernor();
		long now = run(governor, 1L, 11, 30.0F, FilmGovernor.UNLIMITED);
		assertEquals(1, governor.level());
		// 12 good windows of 10 frames bring it back.
		now = run(governor, now, 119, 10.0F, FilmGovernor.UNLIMITED);
		assertEquals(1, governor.level());
		now = run(governor, now, 2, 10.0F, FilmGovernor.UNLIMITED);
		assertEquals(0, governor.level());
		// Slow again at the full look: down again, and now it takes twice as long to come back.
		now = run(governor, now, 10, 30.0F, FilmGovernor.UNLIMITED);
		assertEquals(1, governor.level());
		now = run(governor, now, 150, 10.0F, FilmGovernor.UNLIMITED);
		assertEquals(1, governor.level());
		run(governor, now, 100, 10.0F, FilmGovernor.UNLIMITED);
		assertEquals(0, governor.level());
	}

	@Test
	void thePlainLookEndsBetweenTwoScenesOnly() {
		FilmGovernor governor = new FilmGovernor();
		long now = run(governor, 1L, 60, 120.0F, FilmGovernor.UNLIMITED);
		assertEquals(FilmGovernor.PLAIN, governor.level());
		now = run(governor, now, 2000, 10.0F, FilmGovernor.UNLIMITED);
		assertEquals(FilmGovernor.PLAIN, governor.level(), "the look changed in the middle of a film");
		run(governor, now, 1, 5000.0F, FilmGovernor.UNLIMITED);
		assertEquals(FilmGovernor.PLAIN - 1, governor.level());
	}

	@Test
	void aLowFrameRateLimitIsNotMistakenForSlowFrames() {
		FilmGovernor governor = new FilmGovernor();
		// The game is capped at 30 frames per second, e.g. while the player is away.
		run(governor, 1L, 300, 1000.0F / 30.0F, 30);
		assertEquals(0, governor.level());
	}

	@Test
	void filmQualitySettings() {
		assertEquals(FilmQuality.AUTO, FilmQuality.parse(null, FilmQuality.AUTO));
		assertEquals(FilmQuality.LOW, FilmQuality.parse(" low ", FilmQuality.AUTO));
		assertEquals(FilmQuality.AUTO, FilmQuality.parse("ULTRA", FilmQuality.AUTO));
		assertEquals(-1, FilmQuality.AUTO.fixedLevel());
		assertEquals(0, FilmQuality.HIGH.fixedLevel());
		assertTrue(FilmQuality.LOW.fixedLevel() < FilmGovernor.PLAIN);
	}

	@Test
	void circlesGetMoreCornersWhenBigger() {
		assertEquals(12, Shapes.circleCorners(0.0F));
		assertTrue(Shapes.circleCorners(40.0F) > Shapes.circleCorners(4.0F));
		assertEquals(96, Shapes.circleCorners(10_000.0F));
		assertEquals(12, Shapes.circleCorners(Float.NaN));
	}

	/** A film of which every fifth picture stays twice as long as the others is not slow, but it jerks. */
	@Test
	void unevenFramesStepTheQualityDownALittle() {
		FilmGovernor governor = new FilmGovernor();
		long now = 1L;
		for (int i = 0; i < 400; i++) {
			now = run(governor, now, 1, i % 5 == 0 ? 33.3F : 16.6F, 60);
		}
		assertEquals(2, governor.level());
		// Now and then a long frame is the game's own, for instance when chunks arrive.
		FilmGovernor calm = new FilmGovernor();
		now = 1L;
		for (int i = 0; i < 400; i++) {
			now = run(calm, now, 1, i % 25 == 0 ? 33.3F : 16.6F, 60);
		}
		assertEquals(0, calm.level());
	}

	@Test
	void theNextGameGoesOnWithTheLevelOfTheLastOne() {
		String computer = "Graphics card: A (B), driver: 1, mod: 7.4";
		for (int level = 0; level <= FilmGovernor.PLAIN; level++) {
			String pace = FilmGovernor.remember(level, computer);
			assertEquals(Math.min(level, FilmGovernor.PLAIN - 1), FilmGovernor.remembered(pace, computer));
			assertEquals(0, FilmGovernor.remembered(pace, computer + ".1"));
		}
		assertEquals(0, FilmGovernor.remembered("", computer));
		FilmGovernor governor = new FilmGovernor();
		governor.startAt(FilmGovernor.remembered(FilmGovernor.remember(2, computer), computer));
		assertEquals(2, governor.level());
		// Another card in the same computer: it may turn out to be fast again.
		run(governor, 1L, 2000, 8.0F, FilmGovernor.UNLIMITED);
		assertEquals(0, governor.level());
	}
}
