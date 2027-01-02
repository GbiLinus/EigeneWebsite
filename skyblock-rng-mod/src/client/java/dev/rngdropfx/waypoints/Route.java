package dev.rngdropfx.waypoints;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A group of waypoints that belongs to one region of SkyBlock and is only there while you are in it: a route whose points
 * are numbered and walked one after the other, e.g. along gemstone veins, or a loose group of places.
 */
public final class Route {
	/** Colours to choose from; all of them can be told from the ground and from each other. */
	public static final int[] COLORS = {0x55C8FF, 0xC77DFF, 0xFF6BD5, 0xFF5A5F, 0xFF8A3D, 0xFFC83D, 0x4FE08A, 0xF4F7FF};

	public String id;
	public String name;
	/** The region it is shown in, see {@link Regions}. */
	public String region;
	/** The part of the region it is shown in, as the sidebar names it ("Goblin Holdout"); empty for the whole region. */
	public String zone = "";
	public int color = COLORS[0];
	/** A route, walked in order; false for places that only have names. */
	public boolean numbered = true;
	/** After the last point comes the first again, with a line between them. */
	public boolean loop = true;
	public boolean shown = true;
	/** Folded out in the menu. */
	public boolean open;
	public List<Waypoint> points = new ArrayList<>();

	Route() {
	}

	Route(String name, String region, int color) {
		this.id = UUID.randomUUID().toString();
		this.name = name;
		this.region = region;
		this.color = color;
	}

	/** Whether it is shown to someone in this place. Nobody knows where that is ("")? Then it is not. */
	public boolean shownIn(String region, String zone) {
		return shown && belongsTo(region, zone);
	}

	/** Whether this place is in its region (and its part of it). */
	public boolean belongsTo(String region, String zone) {
		return !region.isEmpty() && region.equals(this.region) && (this.zone.isEmpty() || this.zone.equalsIgnoreCase(zone));
	}

	/** Takes out what a broken file or a wrong code left in it. */
	boolean repair() {
		if (region == null || region.isBlank() || points == null) {
			return false;
		}
		id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
		name = Waypoints.shorten(name, Waypoints.NAME);
		name = name.isEmpty() ? "Route" : name;
		zone = Waypoints.shorten(zone, Waypoints.NAME);
		color &= 0xFFFFFF;
		points.removeIf(point -> point == null || !Waypoints.inWorld(point.x, point.y, point.z));
		for (Waypoint point : points) {
			point.name = Waypoints.shorten(point.name, Waypoints.NAME);
		}
		while (points.size() > Waypoints.MAX_POINTS) {
			points.removeLast();
		}
		return true;
	}
}
