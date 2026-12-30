package dev.rngdropfx;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Runs the parts of the mod one by one, so that a failing part stops neither the game nor the parts after it. */
public final class Guard {
	/** What failed already: every part says it once, not twenty times a second. */
	private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

	private Guard() {
	}

	/** @return false if the part failed */
	public static boolean run(String part, Runnable work) {
		try {
			work.run();
			return true;
		} catch (RuntimeException | LinkageError e) {
			failed(part, e);
			return false;
		}
	}

	/** Notes a failure in the log, once for each part. */
	public static void failed(String part, Throwable e) {
		if (LOGGED.add(part)) {
			RngDropFxClient.LOGGER.error("The part \"{}\" failed; the rest of the mod goes on", part, e);
		}
	}

	/** Every part that has failed since the game started. */
	public static List<String> failures() {
		return LOGGED.stream().sorted().toList();
	}
}
