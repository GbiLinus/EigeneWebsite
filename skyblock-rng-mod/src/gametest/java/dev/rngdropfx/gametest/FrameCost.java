package dev.rngdropfx.gametest;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;

import com.sun.management.ThreadMXBean;

/**
 * What a frame costs on the render thread, for {@link AnimationBench}: processor time (not wall time, so other
 * programs on the machine do not matter), memory allocated, and how many pieces the GUI has to draw. The
 * mixins of the test mod fill it.
 */
public final class FrameCost {
	private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();
	private static final int MAX = 20_000;

	private static boolean recording;
	private static long[] ours = new long[MAX];
	private static int frames;
	private static long allocated;
	private static long prepare;
	private static long elements;
	private static int mostElements;
	private static int frameElements;
	private static long startedCpu;
	private static long startedBytes;
	private static long prepareCpu;
	private static long firstFrame;
	private static long lastFrame;

	private FrameCost() {
	}

	/** One measured stretch. */
	public record Result(String name, int frames, double averageMs, double p95Ms, double maxMs, double prepareMs, double elements, int mostElements,
			double kilobytes, double intervalMs) {
		@Override
		public String toString() {
			return String.format(Locale.ROOT, "BENCH %-22s frames %4d | ours avg %6.2f p95 %6.2f max %6.2f ms | gui prepare %6.2f ms | elements avg %6.0f max %5d"
					+ " | alloc %7.0f KB | interval %6.1f ms", name, frames, averageMs, p95Ms, maxMs, prepareMs, elements, mostElements, kilobytes, intervalMs);
		}
	}

	public static void start() {
		frames = 0;
		allocated = 0L;
		prepare = 0L;
		elements = 0L;
		mostElements = 0;
		frameElements = 0;
		firstFrame = 0L;
		recording = true;
	}

	public static Result stop(String name) {
		recording = false;
		int n = Math.max(1, Math.min(frames, MAX));
		long[] sorted = Arrays.copyOf(ours, n);
		Arrays.sort(sorted);
		long sum = 0L;
		for (long value : sorted) {
			sum += value;
		}
		return new Result(name, frames, sum / 1.0E6 / n, sorted[(int) Math.min(n - 1, Math.floor(n * 0.95))] / 1.0E6, sorted[n - 1] / 1.0E6,
				prepare / 1.0E6 / n, elements / (double) n, mostElements, allocated / 1024.0 / n,
				frames < 2 ? 0.0 : (lastFrame - firstFrame) / 1.0E6 / (frames - 1));
	}

	/** Before the mod draws its animations. */
	public static void beginOurs() {
		if (recording) {
			startedBytes = THREADS.getCurrentThreadAllocatedBytes();
			startedCpu = THREADS.getCurrentThreadCpuTime();
		}
	}

	/** After it; ends the frame for the counting. */
	public static void endOurs() {
		if (!recording) {
			return;
		}
		long cpu = THREADS.getCurrentThreadCpuTime() - startedCpu;
		allocated += THREADS.getCurrentThreadAllocatedBytes() - startedBytes;
		if (frames < MAX) {
			ours[frames] = cpu;
		}
		mostElements = Math.max(mostElements, frameElements);
		frameElements = 0;
		frames++;
		lastFrame = System.nanoTime();
		if (firstFrame == 0L) {
			firstFrame = lastFrame;
		}
	}

	/** Before a GUI renderer sorts its elements and writes their corners. */
	public static void beginPrepare(int count) {
		if (recording) {
			elements += count;
			frameElements += count;
			prepareCpu = THREADS.getCurrentThreadCpuTime();
		}
	}

	public static void endPrepare() {
		if (recording) {
			prepare += THREADS.getCurrentThreadCpuTime() - prepareCpu;
		}
	}
}
