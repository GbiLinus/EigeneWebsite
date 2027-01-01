package dev.rngdropfx.waypoints;

import java.util.List;

/**
 * How far along a route you are. The next point is reached when you come near it; then the one after it is next. Whoever
 * comes to another point of the route goes on from there, so a route can be joined anywhere.
 */
final class RouteProgress {
	/** Points that are not the next one count only when you stand at them: the route may lead past them. */
	private static final double JOIN = 2.5;
	private int next;
	private int reached = -1;
	/** The point you stand at; -1 for none. Only coming to a point joins the route there, not standing at it. */
	private int standing = -1;
	/** The point chosen by hand while you were near it already: it counts as reached when you come back to it. */
	private int held = -1;

	/** The point to go to. */
	int next(int points) {
		return points == 0 ? 0 : Math.min(next, points - 1);
	}

	/** The point reached last; -1 for none. */
	int reached() {
		return reached;
	}

	void reset() {
		next = 0;
		reached = -1;
		standing = -1;
		held = -1;
	}

	/** Goes on, or back, without walking. */
	void step(int points, int by) {
		if (points > 0) {
			next = Math.floorMod(next + by, points);
			reached = points < 2 ? -1 : Math.floorMod(next - 1, points);
			held = next;
		}
	}

	/**
	 * You are here now.
	 *
	 * @return true if a point was reached
	 */
	boolean walk(List<Waypoint> points, double x, double y, double z, double radius) {
		int count = points.size();
		next = count == 0 ? 0 : Math.min(next, count - 1);
		reached = reached < count ? reached : -1;
		if (count < 2) {
			return false;
		}
		double toNext = points.get(next).distanceSquared(x, y, z);
		if (toNext > radius * radius) {
			held = -1;
		}
		// Points that lie close together are reached one by one: the next one only when you have left the last one for it.
		if (held != next && toNext <= radius * radius && (reached < 0 || toNext < points.get(reached).distanceSquared(x, y, z))) {
			arrive(next, count);
			return true;
		}
		int nearest = -1;
		double best = Math.min(radius, JOIN) * Math.min(radius, JOIN);
		for (int i = 0; i < count; i++) {
			double distance = points.get(i).distanceSquared(x, y, z);
			if (distance <= best) {
				best = distance;
				nearest = i;
			}
		}
		boolean came = nearest != standing;
		standing = nearest;
		if (!came || nearest < 0 || nearest == reached || nearest == held) {
			return false;
		}
		arrive(nearest, count);
		return true;
	}

	private void arrive(int point, int count) {
		reached = point;
		next = (point + 1) % count;
		standing = point;
		held = -1;
	}
}
