package dev.rngdropfx.fx;

import java.util.function.LongSupplier;

/**
 * The clock the animations play by: the computer's, unless a test sets its own. The client test counts game
 * ticks instead, so a slow computer shows the same pictures as a fast one.
 */
public final class SceneTime {
	private static LongSupplier source = System::nanoTime;

	private SceneTime() {
	}

	/** The time now in nanoseconds; only the difference between two calls means anything. */
	static long nanos() {
		return source.getAsLong();
	}

	/** For tests: plays the animations by another clock; null goes back to the computer's. */
	public static void setSourceForTest(LongSupplier clock) {
		source = clock == null ? System::nanoTime : clock;
	}
}
