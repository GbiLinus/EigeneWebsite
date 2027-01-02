package dev.rngdropfx.gametest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Finds what of the mod holds up the game's thread, for {@link StutterBench}: about once a millisecond another thread
 * looks what the game's thread is doing. Looks in a row that find the same piece of the mod are one stretch; the long
 * ones are printed with the places they spent their time in.
 */
final class StallWatch {
	private static final long EVERY_NANOS = 1_000_000L;

	/** One stretch of work of the mod without a break. */
	private static final class Stretch {
		private final String entry;
		private final long start;
		private long end;
		private long cpuStart;
		private long cpuEnd;
		private final Map<String, Integer> places = new HashMap<>();

		private Stretch(String entry, long start) {
			this.entry = entry;
			this.start = start;
			this.end = start;
		}

		private double millis() {
			return (end - start) / 1.0E6;
		}

		/** What the thread worked in it: less than {@link #millis} where it waited, or where the computer did something else. */
		private double worked() {
			return (cpuEnd - cpuStart) / 1.0E6;
		}
	}

	private static final java.lang.management.ThreadMXBean THREADS = java.lang.management.ManagementFactory.getThreadMXBean();

	private final Thread game;
	private final List<Stretch> stretches = new ArrayList<>();
	private Thread watcher;
	private volatile boolean running;

	StallWatch(Thread game) {
		this.game = game;
	}

	void start() {
		stretches.clear();
		running = true;
		watcher = new Thread(this::watch, "RNG Drop FX stall watch");
		watcher.setDaemon(true);
		watcher.setPriority(Thread.MAX_PRIORITY);
		watcher.start();
	}

	/** The longest stretches since the start, at least {@code least} milliseconds long. */
	String stop(String name, double least, int most) {
		running = false;
		try {
			watcher.join();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		StringBuilder text = new StringBuilder();
		List<Stretch> longest = new ArrayList<>(stretches);
		longest.sort(Comparator.comparingDouble(Stretch::millis).reversed());
		for (Stretch stretch : longest.subList(0, Math.min(most, longest.size()))) {
			if (stretch.millis() < least) {
				break;
			}
			text.append(String.format(Locale.ROOT, "STALL %-16s %7.1f ms  worked %5.1f ms  %s%n", name, stretch.millis(), stretch.worked(), stretch.entry));
			stretch.places.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
					.forEach(place -> text.append(String.format(Locale.ROOT, "STALL %-16s    %4d x %s%n", "", place.getValue(), place.getKey())));
		}
		return text.isEmpty() ? String.format(Locale.ROOT, "STALL %-16s nothing over %.1f ms%n", name, least) : text.toString();
	}

	/** The places of the mod's code where the game's thread was seen most often, in all stretches together, long or short. */
	String spots(String name, int most) {
		Map<String, Integer> places = new java.util.HashMap<>();
		for (Stretch stretch : stretches) {
			stretch.places.forEach((place, seen) -> places.merge(stretch.entry.replaceAll(".*\\.", "") + ": " + place.replaceAll(" \\.\\.\\. .*", ""), seen, Integer::sum));
		}
		StringBuilder text = new StringBuilder();
		places.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(most)
				.forEach(place -> text.append(String.format(Locale.ROOT, "SPOT %-16s %4d x %s%n", name, place.getValue(), place.getKey())));
		return text.toString();
	}

	private void watch() {
		Stretch open = null;
		long next = System.nanoTime();
		while (running) {
			StackTraceElement[] stack = game.getStackTrace();
			long now = System.nanoTime();
			long cpu = THREADS.getThreadCpuTime(game.threadId());
			int outer = -1;
			int inner = -1;
			for (int i = 0; i < stack.length; i++) {
				if (ours(stack[i])) {
					outer = i;
					inner = inner < 0 ? i : inner;
				}
			}
			if (outer < 0) {
				open = null;
			} else {
				String entry = name(stack[outer]);
				if (open == null || !open.entry.equals(entry)) {
					open = new Stretch(entry, now);
					open.cpuStart = cpu;
					stretches.add(open);
				}
				open.end = now + EVERY_NANOS;
				open.cpuEnd = cpu;
				String place = name(stack[inner]) + ":" + stack[inner].getLineNumber() + (inner == 0 ? "" : " > " + name(stack[inner - 1]))
						+ (inner <= 1 ? "" : " ... " + name(stack[0]));
				open.places.merge(place, 1, Integer::sum);
			}
			next = Math.max(next + EVERY_NANOS, System.nanoTime());
			while (System.nanoTime() < next) {
				Thread.onSpinWait();
				if (next - System.nanoTime() > 300_000L) {
					java.util.concurrent.locks.LockSupport.parkNanos(200_000L);
				}
			}
		}
	}

	private static boolean ours(StackTraceElement frame) {
		String type = frame.getClassName();
		if (type.startsWith("dev.rngdropfx.")) {
			return !type.startsWith("dev.rngdropfx.gametest") && !type.startsWith("dev.rngdropfx.perf.ModProfiler");
		}
		return frame.getMethodName().contains("rngdropfx$");
	}

	private static String name(StackTraceElement frame) {
		String type = frame.getClassName();
		return type.substring(type.lastIndexOf('.') + 1) + "." + frame.getMethodName().replaceAll("\\$\\d+$", "").replaceAll("^handler\\$[a-z0-9]+\\$", "");
	}
}
