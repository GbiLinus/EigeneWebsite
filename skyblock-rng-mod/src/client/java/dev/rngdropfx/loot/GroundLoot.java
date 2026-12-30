package dev.rngdropfx.loot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.rngdropfx.detect.DropEvent;

/**
 * Loot on the ground that is wrapped in a white box until its animation has shown it. What appears within a moment is
 * one batch: once nothing more comes, its drops are handed out together, and when no animation runs any more the boxes open.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested. All times are in milliseconds.
 */
public final class GroundLoot {
	/** A batch is complete when nothing new appeared for this long, */
	static final long QUIET = 800L;
	/** or this long after its first item. */
	static final long LONGEST_BATCH = 3_000L;
	/** The animation gets a moment to start before anybody looks whether one runs. */
	static final long BEFORE_OPENING = 250L;
	/** No box stays shut longer than this, whatever plays. */
	static final long LONGEST_SHUT = 90_000L;
	/** How long a box takes to pop up and to open. */
	public static final long APPEARS = 260L;
	public static final long OPENS = 650L;
	/** The same item in the same place is the same item for this long, also after you were away. */
	static final long KNOWN = 5L * 60L * 1000L;
	private static final double SAME_PLACE = 4.0;

	/** Why an item on the ground is no loot of yours, or that it is. */
	public enum Verdict {
		BOXED, THROWN, OWNED, SEEN_BEFORE, NO_DROP
	}

	/**
	 * An item that has just appeared.
	 *
	 * @param id     of the entity
	 * @param key    the item's own number if it has one, else its name
	 * @param unique whether that is a number of its own
	 * @param drop   what is celebrated; null for something that is none, or not known to be one yet
	 * @param thrown whether a player threw it away
	 * @param owned  whether you had it before
	 * @param sample whether it only shows what the boxes look like
	 */
	public record Thing(int id, String key, boolean unique, DropEvent drop, double x, double y, double z, boolean thrown, boolean owned, boolean sample) {
	}

	/** A drop to celebrate. */
	public record Drop(DropEvent event, boolean sample) {
	}

	private static final class Box {
		private final Thing thing;
		private final long since;
		private DropEvent drop;
		private long handedOut = Long.MIN_VALUE;
		private long opening = Long.MIN_VALUE;

		private Box(Thing thing, long since) {
			this.thing = thing;
			this.since = since;
			this.drop = thing.drop();
		}
	}

	private record Place(int id, double x, double y, double z, long time) {
	}

	private final Map<Integer, Box> boxes = new HashMap<>();
	private final Set<Integer> opened = new HashSet<>();
	private final Map<String, List<Place>> known = new HashMap<>();
	private long batchFrom = Long.MIN_VALUE;
	private long batchLast;

	/**
	 * Decides about a new item.
	 *
	 * @param wrapUnknown whether to wrap also what is no drop as far as anybody can tell
	 */
	public Verdict appeared(Thing thing, long now, boolean wrapUnknown) {
		if (boxes.containsKey(thing.id())) {
			return Verdict.BOXED;
		}
		if (opened.contains(thing.id())) {
			return Verdict.SEEN_BEFORE;
		}
		if (thing.thrown()) {
			return Verdict.THROWN;
		}
		if (thing.owned()) {
			return Verdict.OWNED;
		}
		if (thing.drop() == null && !wrapUnknown) {
			return Verdict.NO_DROP;
		}
		List<Place> places = known.computeIfAbsent(thing.key(), key -> new ArrayList<>());
		places.removeIf(place -> now - place.time() > KNOWN);
		for (Place place : places) {
			// A second one of the same kind lies there while the first still does; one that comes back is the first.
			if (thing.unique() || !boxes.containsKey(place.id()) && near(place, thing)) {
				return Verdict.SEEN_BEFORE;
			}
		}
		places.add(new Place(thing.id(), thing.x(), thing.y(), thing.z(), now));
		boxes.put(thing.id(), new Box(thing, now));
		if (batchFrom == Long.MIN_VALUE) {
			batchFrom = now;
		}
		batchLast = now;
		return Verdict.BOXED;
	}

	private static boolean near(Place place, Thing thing) {
		double x = place.x() - thing.x();
		double y = place.y() - thing.y();
		double z = place.z() - thing.z();
		return x * x + y * y + z * z < SAME_PLACE * SAME_PLACE;
	}

	/** The name tag of a wrapped item came later and tells what it is. */
	public void named(int id, DropEvent drop) {
		Box box = boxes.get(id);
		if (box != null && box.drop == null && box.handedOut == Long.MIN_VALUE) {
			box.drop = drop;
		}
	}

	/** Whether this box still waits to learn what is in it. */
	public boolean isUnnamed(int id) {
		Box box = boxes.get(id);
		return box != null && box.drop == null && box.handedOut == Long.MIN_VALUE;
	}

	/**
	 * Once a tick.
	 *
	 * @param animating whether an animation plays or waits
	 * @return the drops of a batch that is complete, usually none
	 */
	public List<Drop> look(long now, boolean animating) {
		List<Drop> drops = List.of();
		if (batchFrom != Long.MIN_VALUE && (now - batchLast >= QUIET || now - batchFrom >= LONGEST_BATCH)) {
			batchFrom = Long.MIN_VALUE;
			drops = new ArrayList<>();
			for (Box box : boxes.values()) {
				if (box.handedOut == Long.MIN_VALUE) {
					box.handedOut = now;
					if (box.drop != null) {
						drops.add(new Drop(box.drop, box.thing.sample()));
					}
				}
			}
		}
		boxes.values().removeIf(box -> {
			if (box.opening != Long.MIN_VALUE) {
				if (now - box.opening >= OPENS) {
					opened.add(box.thing.id());
					return true;
				}
				return false;
			}
			boolean over = box.handedOut != Long.MIN_VALUE && now - box.handedOut >= BEFORE_OPENING && !animating && batchFrom == Long.MIN_VALUE;
			if (over || now - box.since >= LONGEST_SHUT) {
				box.opening = now;
			}
			return false;
		});
		return drops;
	}

	/** The ids of the boxes that began to open at this moment. */
	public List<Integer> openedAt(long now) {
		List<Integer> ids = new ArrayList<>();
		for (Box box : boxes.values()) {
			if (box.opening == now) {
				ids.add(box.thing.id());
			}
		}
		return ids;
	}

	public boolean isBoxed(int id) {
		return boxes.containsKey(id);
	}

	/** Whether the box is there and still shut. */
	public boolean isShut(int id) {
		Box box = boxes.get(id);
		return box != null && box.opening == Long.MIN_VALUE;
	}

	public boolean isEmpty() {
		return boxes.isEmpty();
	}

	/** Milliseconds since the box appeared. */
	public long age(int id, long now) {
		Box box = boxes.get(id);
		return box == null ? 0L : now - box.since;
	}

	/** How far the box is open, from 0 (shut) to 1. */
	public float opening(int id, long now) {
		Box box = boxes.get(id);
		return box == null || box.opening == Long.MIN_VALUE ? 0.0F : Math.min(1.0F, (now - box.opening) / (float) OPENS);
	}

	/** Forgets everything: another world. */
	public void clear() {
		boxes.clear();
		opened.clear();
		known.clear();
		batchFrom = Long.MIN_VALUE;
	}
}
