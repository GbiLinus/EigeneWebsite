package dev.rngdropfx.profit;

import java.util.HashMap;
import java.util.Map;

/**
 * Books what comes into and goes out of the inventory on one tracker, so it counts what you made, not what
 * moved: items it counted that leave again come off (raw items an auto-compactor turns into their enchanted
 * form, food you eat); items you had before that you drop and pick up again within a minute do not count.
 */
public final class SessionLedger {
	/** How long items that left may come back without counting, in milliseconds. */
	static final long RETURN_WINDOW_MS = 60_000L;

	/** Items that left without having been counted here: how many, and when the last of them left. */
	private final Map<String, Integer> returnable = new HashMap<>();
	private final Map<String, Long> returnableAt = new HashMap<>();

	/** Books items that came in. */
	public void gain(ProfitSession session, String key, String id, String name, long count, long now) {
		expire(now);
		long back = Math.min(count, returnable.getOrDefault(key, 0));
		if (back > 0) {
			int left = returnable.get(key) - (int) back;
			if (left > 0) {
				returnable.put(key, left);
			} else {
				returnable.remove(key);
				returnableAt.remove(key);
			}
		}
		session.add(key, id, name, count - back, now);
	}

	/** Books items that went out of the inventory. */
	public void loss(ProfitSession session, String key, long count, long now) {
		expire(now);
		long taken = session.remove(key, count);
		long rest = count - taken;
		if (rest > 0) {
			returnable.merge(key, (int) Math.min(Integer.MAX_VALUE, rest), Integer::sum);
			returnableAt.put(key, now);
		}
	}

	private void expire(long now) {
		returnableAt.entrySet().removeIf(entry -> {
			if (now - entry.getValue() > RETURN_WINDOW_MS) {
				returnable.remove(entry.getKey());
				return true;
			}
			return false;
		});
	}
}
