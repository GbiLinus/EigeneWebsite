package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.fx.MovieTimeline.Phase;

class MovieTimelineTest {
	private static final float EPS = 1.0E-4F;

	@Test
	void fullFilmRunsThroughEveryPartInOrder() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		Phase previous = Phase.OPENING;
		boolean[] seen = new boolean[Phase.values().length];
		for (float t = 0.0F; t <= film.end() + 0.1F; t += 0.01F) {
			Phase phase = film.phaseAt(t);
			assertTrue(phase.ordinal() >= previous.ordinal(), "phases go backwards at " + t);
			seen[phase.ordinal()] = true;
			previous = phase;
		}
		for (Phase phase : Phase.values()) {
			assertTrue(seen[phase.ordinal()], "phase never shown: " + phase);
		}
		assertEquals(Phase.DONE, film.phaseAt(film.end()));
	}

	@Test
	void titlesAndCountdownAreOnBlackAndTheCutBringsTheWorldBack() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		assertEquals(0.0F, film.blackness(0.0F), EPS);
		assertEquals(1.0F, film.blackness(film.titleStart() + 0.1F), EPS);
		assertEquals(1.0F, film.blackness(film.countdownStart() + 0.1F), EPS);
		assertEquals(1.0F, film.blackness(film.revealStart()), EPS);
		assertEquals(0.0F, film.blackness(film.revealStart() + MovieTimeline.CUT_IN), EPS);
		assertEquals(0.0F, film.blackness(film.creditsStart() + 1.0F), EPS);
		assertEquals(1.0F, film.blackness(film.blackAt() + 0.01F), EPS);
		assertTrue(film.blackness(film.end() - 0.01F) < 0.05F, "the film must fade back into the game");
	}

	@Test
	void countdownCountsThreeTwoOne() {
		MovieTimeline film = new MovieTimeline(true, false, false, 1.0F);
		float start = film.countdownStart();
		assertEquals(3, film.countdownNumber(start + 0.01F));
		assertEquals(2, film.countdownNumber(start + MovieTimeline.COUNT_STEP + 0.01F));
		assertEquals(1, film.countdownNumber(start + 2 * MovieTimeline.COUNT_STEP + 0.01F));
		assertEquals(0, film.countdownNumber(film.revealStart() + 0.01F));
		assertEquals(0.5F, film.countdownSweep(start + MovieTimeline.COUNT_STEP * 1.5F), 0.01F);
		// The countdown keeps its beat whatever the duration setting.
		MovieTimeline slow = new MovieTimeline(true, false, false, 3.0F);
		assertEquals(3 * MovieTimeline.COUNT_STEP, slow.revealStart() - slow.countdownStart(), EPS);
	}

	@Test
	void titleCardsSplitTheTitlePart() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		assertEquals(0, film.titleCardAt(film.titleStart() + 0.01F));
		assertEquals(1, film.titleCardAt(film.titleStart() + film.titleCard() + 0.01F));
		assertEquals(-1, film.titleCardAt(film.countdownStart() + 0.01F));
		assertEquals(-1, film.titleCardAt(0.1F));
	}

	@Test
	void withoutIntroTheRevealStartsAtOnce() {
		MovieTimeline film = new MovieTimeline(false, true, false, 1.0F);
		assertEquals(0.0F, film.revealStart(), EPS);
		assertEquals(Phase.REVEAL, film.phaseAt(0.0F));
		assertEquals(0.0F, film.blackness(0.2F), EPS);
		assertEquals(MovieTimeline.IMPACT, film.impactAt(), EPS);
	}

	@Test
	void withoutCreditsTheFinaleFollowsTheReveal() {
		MovieTimeline film = new MovieTimeline(true, false, false, 1.0F);
		assertFalse(film.hasCredits());
		assertEquals(film.creditsStart(), film.finaleStart(), EPS);
		for (float t = 0.0F; t < film.end(); t += 0.01F) {
			assertTrue(film.phaseAt(t) != Phase.CREDITS, "credits shown although they are off");
		}
	}

	@Test
	void durationSettingStretchesButNeverCutsTheReveal() {
		MovieTimeline normal = new MovieTimeline(true, true, false, 1.0F);
		MovieTimeline longer = new MovieTimeline(true, true, false, 2.0F);
		MovieTimeline shortest = new MovieTimeline(true, true, false, 0.3F);
		MovieTimeline broken = new MovieTimeline(true, true, false, Float.NaN);
		assertTrue(longer.end() > normal.end());
		assertTrue(shortest.revealLength() >= MovieTimeline.MIN_REVEAL);
		assertEquals(normal.end(), broken.end(), EPS);
		assertTrue(new MovieTimeline(true, true, true, 1.0F).end() > normal.end(), "RNGesus Incarnate gets the longer film");
	}

	@Test
	void hurryDropsTitlesAndCreditsButKeepsTheReveal() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		float jumped = film.hurry(1.0F);
		assertEquals(film.revealStart(), jumped, EPS);
		assertFalse(film.hasCredits());
		assertEquals(MovieTimeline.MIN_REVEAL, film.revealLength(), EPS);
		assertEquals(film.finaleStart() + MovieTimeline.FINALE, film.end(), EPS);

		MovieTimeline late = new MovieTimeline(true, true, false, 1.0F);
		float t = late.revealStart() + 5.0F;
		assertEquals(t, late.hurry(t), EPS);
		assertEquals(t + MovieTimeline.REVEAL_OUTRO, late.creditsStart(), EPS);

		MovieTimeline inCredits = new MovieTimeline(true, true, false, 1.0F);
		float c = inCredits.creditsStart() + 1.0F;
		inCredits.hurry(c);
		assertEquals(c + 0.5F, inCredits.finaleStart(), EPS);
		assertTrue(inCredits.hurry(inCredits.finaleStart() + 0.1F) > 0.0F);
	}

	@Test
	void skipEndsWithTheShortFade() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		// During the black titles: continue from the black moment, no flash of the world.
		assertEquals(film.blackAt(), film.skip(1.5F), EPS);
		assertEquals(1.0F, film.blackness(film.blackAt()), EPS);
		// During the reveal: start the finale.
		float t = film.revealStart() + 2.0F;
		assertEquals(film.finaleStart(), film.skip(t), EPS);
		// In the finale nothing changes.
		float f = film.finaleStart() + 0.3F;
		assertEquals(f, film.skip(f), EPS);
	}

	@Test
	void cameraAndHudFollowTheFilm() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		assertFalse(film.cameraActive(film.countdownStart()));
		assertTrue(film.cameraActive(film.revealStart()));
		assertTrue(film.cameraActive(film.creditsStart() + 1.0F));
		assertFalse(film.cameraActive(film.blackAt()));
		assertTrue(film.hudHidden(0.0F));
		assertFalse(film.hudHidden(film.blackAt()));
	}

	@Test
	void barsSlideInAndOut() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		assertEquals(0.0F, film.bars(0.0F), EPS);
		assertEquals(1.0F, film.bars(film.revealStart()), EPS);
		assertEquals(1.0F, film.bars(film.blackAt()), EPS);
		assertEquals(0.0F, film.bars(film.end()), EPS);
	}

	@Test
	void creditsRollUntilTheEndHolds() {
		MovieTimeline film = new MovieTimeline(true, true, false, 1.0F);
		assertEquals(0.0F, film.creditsProgress(film.creditsStart()), EPS);
		assertEquals(1.0F, film.creditsProgress(film.finaleStart() - MovieTimeline.CREDITS_HOLD), EPS);
		assertEquals(1.0F, film.creditsProgress(film.finaleStart()), EPS);
	}

	@Test
	void cinemascopeBarsStayInBounds() {
		assertEquals(46, MovieTimeline.barHeight(640, 360));
		assertEquals(Math.round(480 * 0.11F), MovieTimeline.barHeight(1280, 480));
		assertEquals(Math.round(600 * 0.16F), MovieTimeline.barHeight(300, 600));
		assertEquals(0, MovieTimeline.barHeight(0, 0));
	}
}
