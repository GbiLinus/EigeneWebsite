package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrashTimelineTest {
	private static final float EPS = 1.0E-3F;

	@Test
	void phasesFollowEachOther() {
		CrashTimeline timeline = new CrashTimeline(100.0F);
		float flight = CrashTimeline.flightTime(100.0F);
		assertEquals(CrashTimeline.Phase.BETTING, timeline.phaseAt(0.0F));
		assertEquals(CrashTimeline.Phase.FLIGHT, timeline.phaseAt(CrashTimeline.BETTING + 0.1F));
		assertEquals(CrashTimeline.Phase.CRASH, timeline.phaseAt(CrashTimeline.BETTING + flight + 0.1F));
		float reveal = CrashTimeline.BETTING + flight + CrashTimeline.CRASH_HOLD;
		assertEquals(CrashTimeline.Phase.REVEAL, timeline.phaseAt(reveal + 0.1F));
		assertEquals(CrashTimeline.Phase.OUTRO, timeline.phaseAt(reveal + CrashTimeline.REVEAL + 0.1F));
		assertTrue(timeline.isDone(reveal + CrashTimeline.REVEAL + CrashTimeline.OUTRO + 0.01F));
	}

	@Test
	void aHundredFliesLongerThanTenSeconds() {
		float flight = CrashTimeline.flightTime(100.0F);
		assertTrue(flight > 10.0F && flight < 16.0F, "flight " + flight);
		assertTrue(CrashTimeline.flightTime(75.0F) < flight);
		assertTrue(CrashTimeline.flightTime(3.0F) < 4.0F);
	}

	@Test
	void multiplierClimbsAndStopsAtTheTarget() {
		CrashTimeline timeline = new CrashTimeline(75.0F);
		assertEquals(1.0F, timeline.multiplierAt(0.0F), EPS);
		float previous = 1.0F;
		for (float t = CrashTimeline.BETTING; t < 30.0F; t += 0.25F) {
			float value = timeline.multiplierAt(t);
			assertTrue(value >= previous - EPS, "falls at " + t);
			assertTrue(value <= 75.0F + EPS, "too high at " + t);
			previous = value;
		}
		assertEquals(75.0F, previous, EPS);
		assertEquals(75.0F, timeline.multiplierAt(CrashTimeline.BETTING + CrashTimeline.flightTime(75.0F)), EPS);
	}

	@Test
	void growthDoesNotDependOnTheTarget() {
		CrashTimeline low = new CrashTimeline(5.0F);
		CrashTimeline high = new CrashTimeline(100.0F);
		float t = CrashTimeline.BETTING + 2.0F;
		assertEquals(low.multiplierAt(t), high.multiplierAt(t), EPS);
	}

	@Test
	void moreLootRaisesTheTargetOnlyBeforeTheCrash() {
		CrashTimeline timeline = new CrashTimeline(6.0F);
		assertTrue(timeline.raise(1.0F, 100.0F));
		assertEquals(100.0F, timeline.target(), EPS);
		assertTrue(timeline.raise(1.0F, 12.0F));
		assertEquals(100.0F, timeline.target(), EPS);
		float afterCrash = CrashTimeline.BETTING + CrashTimeline.flightTime(100.0F) + 0.1F;
		assertFalse(timeline.canRaise(afterCrash));
		assertFalse(timeline.raise(afterCrash, 200.0F));
		assertEquals(100.0F, timeline.target(), EPS);
	}

	@Test
	void skipJumpsToTheCrashThenToTheEnd() {
		CrashTimeline timeline = new CrashTimeline(100.0F);
		timeline.skip(3.0F);
		assertEquals(CrashTimeline.Phase.CRASH, timeline.phaseAt(3.0F));
		assertEquals(100.0F, timeline.multiplierAt(3.0F), EPS);
		float later = 3.0F + CrashTimeline.CRASH_HOLD + 1.0F;
		assertEquals(CrashTimeline.Phase.REVEAL, timeline.phaseAt(later));
		timeline.skip(later);
		assertEquals(CrashTimeline.Phase.OUTRO, timeline.phaseAt(later));
		assertTrue(timeline.isDone(later + CrashTimeline.OUTRO + 0.01F));
	}

	@Test
	void hurryRunsTheFlightFasterAndShortensTheReveal() {
		CrashTimeline timeline = new CrashTimeline(100.0F);
		float t = CrashTimeline.BETTING + 1.0F;
		float before = timeline.multiplierAt(t);
		timeline.hurry(t);
		assertTrue(timeline.multiplierAt(t) > before);
		// Called every tick, the flight ends long before it would on its own.
		float time = t;
		while (!timeline.isDone(time) && time < 60.0F) {
			timeline.hurry(time);
			time += 0.05F;
		}
		float normal = CrashTimeline.BETTING + CrashTimeline.flightTime(100.0F) + CrashTimeline.CRASH_HOLD + CrashTimeline.REVEAL
				+ CrashTimeline.OUTRO;
		assertTrue(time < normal - 8.0F, "hurried end " + time + " vs " + normal);
	}

	@Test
	void hurryInTheOutroDoesNotRestartIt() {
		CrashTimeline timeline = new CrashTimeline(2.0F);
		float outro = CrashTimeline.BETTING + CrashTimeline.flightTime(2.0F) + CrashTimeline.CRASH_HOLD + CrashTimeline.REVEAL + 0.3F;
		assertEquals(CrashTimeline.Phase.OUTRO, timeline.phaseAt(outro));
		timeline.hurry(outro);
		assertTrue(timeline.isDone(outro + CrashTimeline.OUTRO));
	}

	@Test
	void yourEyesLightUpBeforeTheBetting() {
		CrashTimeline timeline = new CrashTimeline(100.0F, 3);
		float eyes = CrashTimeline.eyesDuration(3);
		assertEquals(CrashTimeline.Phase.EYES, timeline.phaseAt(0.0F));
		assertEquals(0, timeline.eyesLit(0.0F));
		assertEquals(1, timeline.eyesLit(CrashTimeline.EYES_LEAD + 0.01F));
		assertEquals(3, timeline.eyesLit(CrashTimeline.EYES_LEAD + 2 * CrashTimeline.EYE_STEP + 0.01F));
		assertEquals(3, timeline.eyesLit(eyes - 0.01F));
		assertEquals(CrashTimeline.Phase.BETTING, timeline.phaseAt(eyes + 0.01F));
		assertEquals(CrashTimeline.Phase.FLIGHT, timeline.phaseAt(eyes + CrashTimeline.BETTING + 0.01F));
		assertEquals(1.0F, timeline.multiplierAt(eyes + 0.5F), EPS);
		assertEquals(0.0F, CrashTimeline.eyesDuration(0), EPS);
		assertTrue(CrashTimeline.eyesDuration(8) < 4.0F, "eight eyes take " + CrashTimeline.eyesDuration(8));
	}

	@Test
	void hurrySkipsTheEyesAndTheBetting() {
		CrashTimeline timeline = new CrashTimeline(50.0F, 8);
		timeline.hurry(0.5F);
		assertEquals(CrashTimeline.Phase.FLIGHT, timeline.phaseAt(0.5F));
		assertEquals(8, timeline.eyesLit(0.5F));
	}

	@Test
	void milestonesAreFoundInOrder() {
		assertArrayEquals(new float[] {2.0F, 5.0F, 10.0F}, CrashTimeline.milestonesBetween(1.5F, 10.0F));
		assertArrayEquals(new float[0], CrashTimeline.milestonesBetween(10.0F, 10.0F));
		assertArrayEquals(new float[] {75.0F, 100.0F}, CrashTimeline.milestonesBetween(60.0F, 100.0F));
	}

	@Test
	void theDyeLadderGoesPastAHundred() {
		assertArrayEquals(new float[] {250.0F, 500.0F, 1000.0F}, CrashTimeline.milestonesBetween(100.0F, 1000.0F));
		assertArrayEquals(new float[] {100.0F, 250.0F}, CrashTimeline.milestonesBetween(90.0F, 300.0F));
		for (float target : new float[] {120.0F, 400.0F, 1000.0F}) {
			float top = CrashTimeline.axisTop(target);
			assertTrue(top > target);
			float lines = (top - 1.0F) / CrashTimeline.gridStep(top);
			assertTrue(lines <= 5.0F + EPS && lines >= 1.0F - EPS, "top " + top + " lines " + lines);
		}
		assertTrue(CrashTimeline.flightTime(1000.0F) > CrashTimeline.flightTime(100.0F));
	}

	@Test
	void ticksGetFasterButStayAudible() {
		assertTrue(CrashTimeline.tickInterval(1.0F) > CrashTimeline.tickInterval(10.0F));
		assertTrue(CrashTimeline.tickInterval(100.0F) >= 0.09F - EPS);
	}

	@Test
	void axisKeepsRoomAboveTheLine() {
		assertEquals(2.0F, CrashTimeline.axisTop(1.0F), EPS);
		assertTrue(CrashTimeline.axisTop(100.0F) > 100.0F);
		assertEquals(6.0F, CrashTimeline.axisSeconds(1.0F), EPS);
		assertEquals(20.0F, CrashTimeline.firstGridLine(20.0F), EPS);
		assertEquals(1.5F, CrashTimeline.firstGridLine(0.5F), EPS);
		assertEquals(2.0F, CrashTimeline.firstGridLine(1.0F), EPS);
		assertTrue(CrashTimeline.axisSeconds(12.0F) > 12.0F);
		for (float top : new float[] {2.0F, 3.0F, 8.0F, 30.0F, 124.75F}) {
			float lines = (top - 1.0F) / CrashTimeline.gridStep(top);
			assertTrue(lines <= 5.0F + EPS && lines >= 1.0F - EPS, "top " + top + " lines " + lines);
		}
	}

	@Test
	void ladderMarkerClimbsRowByRow() {
		float[] rows = {100.0F, 100.0F, 75.0F, 50.0F, 25.0F, 15.0F, 12.0F, 6.0F, 5.0F, 4.0F, 3.5F, 3.0F, 2.5F};
		assertEquals(0.0F, CrashTimeline.ladderPosition(100.0F, rows), EPS);
		assertEquals(0.0F, CrashTimeline.ladderPosition(150.0F, rows), EPS);
		assertEquals(2.0F, CrashTimeline.ladderPosition(75.0F, rows), EPS);
		assertEquals(12.0F, CrashTimeline.ladderPosition(2.5F, rows), EPS);
		assertEquals(13.0F, CrashTimeline.ladderPosition(1.0F, rows), EPS);
		float between = CrashTimeline.ladderPosition(87.0F, rows);
		assertTrue(between > 1.0F && between < 2.0F, "between 100x and 75x: " + between);
		float previous = Float.POSITIVE_INFINITY;
		for (float multiplier = 1.0F; multiplier <= 100.0F; multiplier *= 1.05F) {
			float position = CrashTimeline.ladderPosition(multiplier, rows);
			assertTrue(position <= previous + EPS, "never moves down while the multiplier rises");
			assertTrue(position >= 0.0F && position <= rows.length);
			previous = position;
		}
	}

	@Test
	void lineColourBlendsBetweenTheBands() {
		assertEquals(0xE8ECF5, CrashAnimation.smoothColor(1.0F, 0.0F));
		assertEquals(0x55FFFF, CrashAnimation.smoothColor(2.0F, 0.0F));
		assertEquals(0xFF55FF, CrashAnimation.smoothColor(50.0F, 0.0F));
		assertEquals(0xFFAA00, CrashAnimation.smoothColor(75.0F, 0.0F));
		assertEquals(CrashAnimation.multiplierColor(100.0F, 1.0F), CrashAnimation.smoothColor(100.0F, 1.0F));
		int between = CrashAnimation.smoothColor(3.0F, 0.0F);
		assertTrue(between != 0x55FFFF && between != 0x55FF55, "blended between 2x and 5x");
	}
}
