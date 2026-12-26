package dev.rngdropfx.profit;

import java.util.HashMap;
import java.util.Map;

/**
 * Books what comes into and goes out of the inventory, so it counts what you made, not what
 * moved: items it counted that leave again come off (raw items an auto-compactor turns into their enchanted
 * form, food you eat); items you had before that you drop and pick up again within a minute do not count. In the
 * Crystal Hollows, what a run uses up of what you brought (see {@link RunCosts}) is booked as a cost.
 */
public final class SessionLedger {
	/** How long items that left may come back without counting, in milliseconds. */
	static final long RETURN_WINDOW_MS = 60_000L;

	/** Items that left without having been counted here: how many, and when the last of them left. */
	private final Map<String, Integer> returnable = new HashMap<>();
	private final Map<String, Long> returnableAt = new HashMap<>();

	/**
	 * Books items that came in.
	 *
	 * @return how many of them had left before and only came back
	 */
	public long gain(ProfitSession session, String key, String id, String name, long count, long now) {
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
			session.refund(key, back);
		}
		session.add(key, id, name, count - back, now);
		return back;
	}

	/** Books items that went out of the inventory. */
	public void loss(ProfitSession session, String key, long count, long now) {
		loss(session, key, "", count, false, now);
	}

	/**
	 * Books items that went out of the inventory.
	 *
	 * @param cost whether those that were not counted here before are a cost
	 * @return how many were not counted here before
	 */
	public long loss(ProfitSession session, String key, String name, long count, boolean cost, long now) {
		expire(now);
		long taken = session.remove(key, count);
		long rest = count - taken;
		if (rest > 0) {
			returnable.merge(key, (int) Math.min(Integer.MAX_VALUE, rest), Integer::sum);
			returnableAt.put(key, now);
			if (cost) {
				session.spend(key, key, name, rest, now);
			}
		}
		return rest;
	}

	/** Items went out that no tracker had counted: they may come back without counting. */
	void gone(String key, long count, long now) {
		expire(now);
		returnable.merge(key, (int) Math.min(Integer.MAX_VALUE, count), Integer::sum);
		returnableAt.put(key, now);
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
