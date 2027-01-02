package dev.rngdropfx.waypoints;

/** One point of a {@link Route}: a block, with a name if it has one. */
public final class Waypoint {
	public int x;
	public int y;
	public int z;
	/** Empty for a point that is only a number. */
	public String name = "";

	public Waypoint() {
	}

	public Waypoint(int x, int y, int z, String name) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.name = name == null ? "" : name;
	}

	boolean at(int x, int y, int z) {
		return this.x == x && this.y == y && this.z == z;
	}

	/** How far its middle is from this place. */
	double distance(double x, double y, double z) {
		return Math.sqrt(distanceSquared(x, y, z));
	}

	double distanceSquared(double x, double y, double z) {
		double dx = this.x + 0.5 - x;
		double dy = this.y + 0.5 - y;
		double dz = this.z + 0.5 - z;
		return dx * dx + dy * dy + dz * dz;
	}
}
