package dev.rngdropfx.profit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compares how many of each item the inventory holds now with before: what came in and what went out.
 * Moving items around inside a menu is not seen here: the caller starts over after a menu was open.
 */
public final class InventoryDiff {
	/** An item that came in ({@code delta} above 0) or went out (below 0). */
	public record Change(String key, int delta) {
	}

	private Map<String, Integer> last;

	/** Forgets what the inventory held: the next {@link #update} only takes it as the new start. */
	public void reset() {
		last = null;
	}

	/** Takes what the inventory holds now as the new start, without counting the difference. */
	public void rebase(Map<String, Integer> now) {
		last = new HashMap<>(now);
	}

	public boolean started() {
		return last != null;
	}

	/**
	 * Compares with the last call and returns what changed since then.
	 *
	 * @param now how many of each item the inventory holds now, by key
	 */
	public List<Change> update(Map<String, Integer> now) {
		List<Change> changes = new ArrayList<>();
		if (last == null) {
			last = new HashMap<>(now);
			return changes;
		}
		for (Map.Entry<String, Integer> entry : now.entrySet()) {
			int delta = entry.getValue() - last.getOrDefault(entry.getKey(), 0);
			if (delta != 0) {
				changes.add(new Change(entry.getKey(), delta));
			}
		}
		for (Map.Entry<String, Integer> entry : last.entrySet()) {
			if (!now.containsKey(entry.getKey()) && entry.getValue() > 0) {
				changes.add(new Change(entry.getKey(), -entry.getValue()));
			}
		}
		last = new HashMap<>(now);
		return changes;
	}
}
