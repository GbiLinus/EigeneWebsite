package dev.rngdropfx.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.perf.ModProfiler.Part;
import dev.rngdropfx.perf.ModProfiler.Report;
import dev.rngdropfx.perf.ModProfiler.Stats;

class ModProfilerTest {
	private static final long MS = 1_000_000L;

	/** 60 frames of 16 ms in one second, each with 0.5 ms of animation and 0.1 ms of sidebar. */
	private static long playSecond(Stats stats, long start) {
		long now = start;
		for (int i = 0; i < 60; i++) {
			stats.record(Part.ANIMATIONS, MS / 2);
			stats.record(Part.SIDEBAR, MS / 10);
			now += 16 * MS;
			stats.frame(now);
		}
		return now;
	}

	@Test
	void timePerFrameAndShare() {
		Stats stats = new Stats(0L);
		stats.frame(0L);
		long now = playSecond(stats, 0L);
		Report report = stats.report(now);
		assertEquals(0.6, report.modMsPerFrame(), 1.0E-6);
		assertEquals(16.0, report.frameMs(), 1.0E-6);
		assertEquals(62.5, report.fps(), 1.0E-6);
		assertEquals(0.6 / 16.0, report.share(), 1.0E-6);
		assertEquals(0.5, report.parts().get(Part.ANIMATIONS).msPerFrame(), 1.0E-6);
		assertEquals(0.5, report.parts().get(Part.ANIMATIONS).peakMs(), 1.0E-6);
		assertTrue(report.parts().get(Part.SIDEBAR).active());
		assertFalse(report.parts().get(Part.CLIPS).active());
		assertEquals(0.6, report.modPeakMs(), 1.0E-6);
	}

	@Test
	void aSingleSlowRunShowsAsThePeak() {
		Stats stats = new Stats(0L);
		stats.frame(0L);
		stats.record(Part.CHAT, 3 * MS);
		stats.frame(16 * MS);
		long now = playSecond(stats, 16 * MS);
		Report report = stats.report(now);
		assertEquals(3.0, report.parts().get(Part.CHAT).peakMs(), 1.0E-6);
		assertTrue(report.parts().get(Part.CHAT).msPerFrame() < 0.1);
	}

	@Test
	void oldSecondsLeaveTheWindow() {
		Stats stats = new Stats(0L);
		stats.frame(0L);
		long now = playSecond(stats, 0L);
		// Seven quiet seconds later the window holds nothing of the busy one.
		now += 7_000 * MS;
		stats.frame(now);
		Report report = stats.report(now);
		assertFalse(report.parts().get(Part.ANIMATIONS).active());
		assertEquals(0.0, report.modMsPerFrame(), 1.0E-9);
	}

	@Test
	void theGraphKeepsTheLastFramesInOrder() {
		Stats stats = new Stats(0L);
		stats.frame(0L);
		for (int i = 1; i <= Stats.RING + 20; i++) {
			stats.record(Part.TICK, i * 1000L);
			stats.frame(i * 10 * MS);
		}
		float[][] frames = stats.frames();
		assertEquals(Stats.RING, frames[0].length);
		assertEquals(10.0F, frames[1][0], 1.0E-4F);
		assertTrue(frames[0][Stats.RING - 1] > frames[0][0]);
		stats.reset(0L);
		assertEquals(0, stats.frames()[0].length);
	}
}
