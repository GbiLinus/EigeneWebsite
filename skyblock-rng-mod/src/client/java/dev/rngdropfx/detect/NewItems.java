package dev.rngdropfx.detect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tells what is new in the inventory. An item counts as new only beyond the most of it that was ever there, so something
 * that is dropped and picked up again, or moved between the slots, is not found twice.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested.
 */
final class NewItems {
	private final Map<String, Integer> most = new HashMap<>();

	/** Starts over with what is there now: none of it is new. */
	void start(Map<String, Integer> counts) {
		most.clear();
		most.putAll(counts);
	}

	/** Takes over what is there now without calling any of it new, e.g. what came out of a chest. */
	void accept(Map<String, Integer> counts) {
		counts.forEach((key, count) -> most.merge(key, count, Math::max));
	}

	/** The keys of which there is more now than ever before. */
	List<String> look(Map<String, Integer> counts) {
		List<String> fresh = counts.entrySet().stream().filter(entry -> entry.getValue() > most.getOrDefault(entry.getKey(), 0))
				.map(Map.Entry::getKey).sorted().toList();
		accept(counts);
		return fresh;
	}
}
