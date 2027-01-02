package dev.rngdropfx.perf;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;

/**
 * Measures how much time the mod's own code takes on the game's render thread: every HUD part, the drop
 * animations, the menu, the clip recorder, the work each tick and the chat check. The Performance tab
 * shows it next to the game's own frame time.
 *
 * <p>Each measured piece is two calls to {@link System#nanoTime()} (a few dozen nanoseconds) and an
 * addition; nothing is allocated. Work on the mod's background threads (saving, downloads, prices) is not
 * on the render thread and never holds up a frame, so it is not counted here.
 */
public final class ModProfiler {
	/** The measured parts of the mod. */
	public enum Part {
		ANIMATIONS, SIDEBAR, HOTBAR, INVENTORY, STATS, PROFIT, PICKAXE, PLAN, DON, FORGE, WAYPOINTS, MENU, CLIPS, TICK, CHAT;

		public String translationKey() {
			return "rngdropfx.perf.part." + name().toLowerCase(Locale.ROOT);
		}

		/** Where this part is switched off, as a language key. */
		public String hintKey() {
			return translationKey() + ".hint";
		}
	}

	/** How long a HUD part that failed is left out. */
	private static final long PAUSE_NANOS = 10_000_000_000L;
	private static final Stats STATS = new Stats(System.nanoTime());

	private ModProfiler() {
	}

	/** The start of a measured piece. */
	public static long start() {
		return System.nanoTime();
	}

	/** The end of a measured piece of {@code part} that began at {@code start}. */
	public static void end(Part part, long start) {
		STATS.record(part, System.nanoTime() - start);
	}

	/** Marks the end of a frame; called once per frame, also with a menu open. */
	public static void frame() {
		STATS.frame(System.nanoTime());
	}

	/** A HUD part that is measured as {@code part}. */
	public static HudElement measured(Part part, HudElement element) {
		long[] pausedUntil = {Long.MIN_VALUE};
		return (GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) -> {
			long start = System.nanoTime();
			if (start < pausedUntil[0]) {
				return;
			}
			try {
				element.extractRenderState(graphics, deltaTracker);
			} catch (RuntimeException | LinkageError e) {
				// A picture on the HUD must not end the game. It stays away for a while: it may have left the matrices unbalanced.
				dev.rngdropfx.Guard.failed("HUD " + part, e);
				pausedUntil[0] = System.nanoTime() + PAUSE_NANOS;
			}
			STATS.record(part, System.nanoTime() - start);
		};
	}

	/** What was measured over the last few seconds. */
	public static Report report() {
		return STATS.report(System.nanoTime());
	}

	/** Mod time and frame time of each of the last frames, oldest first, in milliseconds. */
	public static float[][] frames() {
		return STATS.frames();
	}

	public static void reset() {
		STATS.reset(System.nanoTime());
	}

	/** How many frames the graph holds. */
	public static int ringSize() {
		return Stats.RING;
	}

	/** One part over the window: time per frame on average, the longest single run, runs per second. */
	public record PartReport(double msPerFrame, double peakMs, double callsPerSecond) {
		public boolean active() {
			return callsPerSecond > 0.0;
		}
	}

	/**
	 * The window's numbers: the mod's time per frame on average and in the slowest frame, the game's frame
	 * time and frames per second, and each part.
	 */
	public record Report(double modMsPerFrame, double modPeakMs, double frameMs, double fps, double seconds, Map<Part, PartReport> parts) {
		/** The mod's share of the frame time, 0..1. */
		public double share() {
			return frameMs <= 0.0 ? 0.0 : Math.min(1.0, modMsPerFrame / frameMs);
		}
	}

	/**
	 * The counting itself, with the clock handed in, so it can be tested. Per part, one-second buckets of
	 * the last {@value #WINDOW} seconds; per frame, a ring of the last {@value #RING} frames.
	 */
	static final class Stats {
		static final int WINDOW = 5;
		static final int RING = 300;
		private static final long SECOND = 1_000_000_000L;
		private static final int PARTS = Part.values().length;

		private final long[][] nanos = new long[WINDOW][PARTS];
		private final long[][] peaks = new long[WINDOW][PARTS];
		private final int[][] calls = new int[WINDOW][PARTS];
		private final int[] frameCount = new int[WINDOW];
		private final long[] frameNanos = new long[WINDOW];
		private final long[] modPeak = new long[WINDOW];
		private int bucket;
		private long bucketStart;
		private int bucketsFilled = 1;

		private final float[] ringMod = new float[RING];
		private final float[] ringFrame = new float[RING];
		private int ringNext;
		private int ringSize;
		private long lastFrame;
		private boolean hadFrame;
		private long frameMod;

		Stats(long now) {
			bucketStart = now;
		}

		void record(Part part, long elapsed) {
			int i = part.ordinal();
			nanos[bucket][i] += elapsed;
			calls[bucket][i]++;
			if (elapsed > peaks[bucket][i]) {
				peaks[bucket][i] = elapsed;
			}
			frameMod += elapsed;
		}

		void frame(long now) {
			advance(now);
			if (hadFrame) {
				long length = now - lastFrame;
				frameCount[bucket]++;
				frameNanos[bucket] += length;
				if (frameMod > modPeak[bucket]) {
					modPeak[bucket] = frameMod;
				}
				ringMod[ringNext] = frameMod / 1.0E6F;
				ringFrame[ringNext] = length / 1.0E6F;
				ringNext = (ringNext + 1) % RING;
				ringSize = Math.min(RING, ringSize + 1);
			}
			lastFrame = now;
			hadFrame = true;
			frameMod = 0L;
		}

		/** Starts a new bucket for each second that has passed. */
		private void advance(long now) {
			int steps = 0;
			while (now - bucketStart >= SECOND && steps < WINDOW) {
				bucket = (bucket + 1) % WINDOW;
				clear(bucket);
				bucketStart += SECOND;
				bucketsFilled = Math.min(WINDOW, bucketsFilled + 1);
				steps++;
			}
			if (now - bucketStart >= SECOND) {
				// Away for longer than the window: start over from now.
				bucketStart = now;
			}
		}

		private void clear(int b) {
			java.util.Arrays.fill(nanos[b], 0L);
			java.util.Arrays.fill(peaks[b], 0L);
			java.util.Arrays.fill(calls[b], 0);
			frameCount[b] = 0;
			frameNanos[b] = 0L;
			modPeak[b] = 0L;
		}

		Report report(long now) {
			advance(now);
			int frames = 0;
			long frameTime = 0L;
			long peak = 0L;
			long[] partNanos = new long[PARTS];
			long[] partPeaks = new long[PARTS];
			int[] partCalls = new int[PARTS];
			for (int b = 0; b < WINDOW; b++) {
				frames += frameCount[b];
				frameTime += frameNanos[b];
				peak = Math.max(peak, modPeak[b]);
				for (int i = 0; i < PARTS; i++) {
					partNanos[i] += nanos[b][i];
					partPeaks[i] = Math.max(partPeaks[i], peaks[b][i]);
					partCalls[i] += calls[b][i];
				}
			}
			double seconds = Math.max(0.001, (bucketsFilled - 1) + (now - bucketStart) / (double) SECOND);
			double perFrame = Math.max(1, frames);
			Map<Part, PartReport> parts = new EnumMap<>(Part.class);
			long total = 0L;
			for (Part part : Part.values()) {
				int i = part.ordinal();
				total += partNanos[i];
				parts.put(part, new PartReport(partNanos[i] / perFrame / 1.0E6, partPeaks[i] / 1.0E6, partCalls[i] / seconds));
			}
			double frameMs = frames == 0 ? 0.0 : frameTime / (double) frames / 1.0E6;
			double fps = frameTime == 0L ? 0.0 : frames / (frameTime / (double) SECOND);
			return new Report(total / perFrame / 1.0E6, peak / 1.0E6, frameMs, fps, seconds, parts);
		}

		float[][] frames() {
			float[][] out = new float[2][ringSize];
			int first = (ringNext - ringSize + RING) % RING;
			for (int k = 0; k < ringSize; k++) {
				int index = (first + k) % RING;
				out[0][k] = ringMod[index];
				out[1][k] = ringFrame[index];
			}
			return out;
		}

		void reset(long now) {
			for (int b = 0; b < WINDOW; b++) {
				clear(b);
			}
			bucket = 0;
			bucketStart = now;
			bucketsFilled = 1;
			ringNext = 0;
			ringSize = 0;
			lastFrame = 0L;
			hadFrame = false;
			frameMod = 0L;
		}
	}
}
