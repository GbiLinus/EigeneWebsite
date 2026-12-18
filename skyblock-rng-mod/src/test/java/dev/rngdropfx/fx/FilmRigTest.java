package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class FilmRigTest {
	@Test
	void timeRunsNormallyOutsideTheSegments() {
		TimeWarp warp = new TimeWarp(List.of(), 5.0F);
		assertEquals(0.0F, warp.story(0.0F), 1.0E-4F);
		assertEquals(2.5F, warp.story(2.5F), 1.0E-3F);
		assertEquals(7.0F, warp.story(7.0F), 1.0E-3F);
	}

	@Test
	void aHoldStopsTheStory() {
		TimeWarp warp = new TimeWarp(List.of(TimeWarp.Segment.hold(1.0F, 0.06F)), 3.0F);
		assertEquals(1.0F, warp.story(1.0F), 2.0E-3F);
		assertEquals(warp.story(1.01F), warp.story(1.05F), 2.0E-3F);
		assertEquals(2.94F, warp.story(3.0F), 3.0E-3F);
	}

	@Test
	void slowMotionRampsDownAndBack() {
		TimeWarp warp = new TimeWarp(List.of(new TimeWarp.Segment(2.0F, 2.5F, 0.25F, 0.2F, 0.3F)), 4.0F);
		assertEquals(1.0F, warp.speed(1.5F), 1.0E-5F);
		assertEquals(0.25F, warp.speed(2.2F), 1.0E-5F);
		assertTrue(warp.speed(1.9F) < 1.0F && warp.speed(1.9F) > 0.25F);
		assertEquals(1.0F, warp.speed(3.0F), 1.0E-5F);
		// Half a second at quarter speed plus the ramps: the story falls behind the clock.
		float behind = 4.0F - warp.story(4.0F);
		assertTrue(behind > 0.37F && behind < 0.75F, "behind by " + behind);
	}

	@Test
	void storyTimeNeverRunsBackwards() {
		TimeWarp warp = new TimeWarp(List.of(TimeWarp.Segment.hold(0.5F, 0.05F), new TimeWarp.Segment(1.0F, 1.4F, 0.2F, 0.15F, 0.2F)), 3.0F);
		float last = -1.0F;
		for (float t = 0.0F; t < 3.5F; t += 0.0037F) {
			float story = warp.story(t);
			assertTrue(story >= last - 1.0E-6F);
			last = story;
		}
	}

	@Test
	void noiseIsSmoothAndBounded() {
		float last = FilmRig.noise(0.0F, 3);
		for (float x = 0.0F; x < 20.0F; x += 0.01F) {
			float n = FilmRig.noise(x, 3);
			assertTrue(n >= -1.0F && n <= 1.0F);
			assertTrue(Math.abs(n - last) < 0.05F, "jump at " + x);
			last = n;
		}
	}

	@Test
	void aWhipRushesThroughTheMiddleAndSettles() {
		assertEquals(0.0F, FilmRig.whip(0.0F), 1.0E-6F);
		assertEquals(1.0F, FilmRig.whip(1.0F), 1.0E-6F);
		assertTrue(FilmRig.whipSpeed(0.4F) > FilmRig.whipSpeed(0.1F));
		assertTrue(FilmRig.whipSpeed(0.4F) > FilmRig.whipSpeed(0.95F));
	}

	@Test
	void traumaFadesAndTheShakeGrowsWithItsSquare() {
		assertEquals(0.0F, FilmRig.trauma(-0.1F, 1.0F, 0.3F));
		assertEquals(0.5F, FilmRig.trauma(0.15F, 1.0F, 0.3F), 1.0E-6F);
		assertEquals(0.0F, FilmRig.trauma(0.3F, 1.0F, 0.3F));
		float[] none = FilmRig.shake(1.234F, 0.0F);
		assertEquals(0.0F, Math.abs(none[0]));
		float small = Math.abs(FilmRig.shake(1.234F, 0.3F)[0]);
		float big = Math.abs(FilmRig.shake(1.234F, 0.9F)[0]);
		assertTrue(big >= small);
	}
}
