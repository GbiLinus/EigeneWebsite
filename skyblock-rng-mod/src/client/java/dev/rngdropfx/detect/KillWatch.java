package dev.rngdropfx.detect;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Follows the name tags of rare mobs that just spawned and tells when each is dead, so its film can wait for the kill.
 *
 * <p>Hypixel names no chat line for the kill. What there is: a tag above the mob with its name and health, such as
 * "[Lv176] Titanoboa 20/20❤". The mob is dead when that health is 0, or when the tag goes away while you stand near it.
 * A tag that goes away while you are far off only left your sight. Sea creatures nobody kills leave after 6 minutes, and
 * with the player who fished them up.
 *
 * <p>Plain logic without Minecraft classes, so it is unit tested. All times are in milliseconds.
 *
 * @param <T> what the caller wants back when it is over
 */
public final class KillWatch<T> {
	/** For so long a mob may stay without a tag that the mod knows. */
	static final long SEARCH = 15_000L;
	/** After so long the tag of another one that was there before will do. */
	static final long PICKY = 4_000L;
	/** For so long a tag may be away: some mobs dive or change their shape, and get a new one. */
	static final long AWAY = 1_500L;
	/** The loot's own lines get so long after the kill. */
	static final long LOOT = 1_000L;
	/** From here on a mob that goes away has given up; it was not killed. */
	static final long LIFE = 355_000L;
	/** What went out of sight is forgotten after this time. */
	static final long FORGET = 600_000L;
	/** Blocks around you in which a tag does not go away on its own. */
	static final double NEAR = 40.0;
	/** Blocks in which a new tag can belong to the same mob. */
	private static final double JUMP = 30.0;

	private static final Pattern HEALTH = Pattern.compile("([\\d.,]+)\\s*[kKmMbB]?(?:\\s*/\\s*[\\d.,]+\\s*[kKmMbB]?)?\\s*❤");
	private static final Pattern FULL = Pattern.compile("([\\d.,]+\\s*[kKmMbB]?)\\s*/\\s*([\\d.,]+\\s*[kKmMbB]?)\\s*❤");
	private static final Pattern LEVEL = Pattern.compile("\\[Lv\\.?\\s?\\d+]");

	/** How it ended. */
	public enum End {
		/** It is dead. */
		KILLED,
		/** It never had a tag that names it, so nobody can tell. */
		UNSEEN,
		/** It left, or you did. */
		GONE
	}

	/**
	 * A name tag in the world.
	 *
	 * @param age for how long you have seen it
	 */
	public record Sight(int id, String text, double x, double y, double z, long age) {
		private double distance(double toX, double toY, double toZ) {
			return Math.sqrt((x - toX) * (x - toX) + (y - toY) * (y - toY) + (z - toZ) * (z - toZ));
		}
	}

	public record Verdict<T>(T what, End end) {
	}

	private final class Hunt {
		private final String creature;
		private final T what;
		private final long since;
		/** It takes many hits: gone at full health, it only left. */
		private final boolean tough;
		private Sight tag;
		private long seenAt;
		private long deadAt = -1L;
		private boolean lost;

		private Hunt(String creature, T what, long since, boolean tough) {
			this.creature = creature;
			this.what = what;
			this.since = since;
			this.tough = tough;
		}
	}

	private final List<Hunt> hunts = new ArrayList<>();
	private final List<String> notes = new ArrayList<>();

	/** From now on this mob is followed. */
	public void watch(String creature, T what, long now) {
		watch(creature, what, now, false);
	}

	/** @param tough no single hit can kill it, so it must have been hurt before it was killed */
	public void watch(String creature, T what, long now, boolean tough) {
		hunts.add(new Hunt(key(creature), what, now, tough));
		notes.clear();
		notes.add("Waiting for the kill of: " + creature);
	}

	public boolean isEmpty() {
		return hunts.isEmpty();
	}

	/** Another world or server: nothing that was there can be seen any more. */
	public void clear() {
		if (!hunts.isEmpty()) {
			notes.add("Left the world before the kill");
		}
		hunts.clear();
	}

	/** Whether a tag can be that of a mob being followed; keeps the list for {@link #look} short. */
	public boolean concerns(String text) {
		for (Hunt hunt : hunts) {
			if (names(text, hunt.creature)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Looks around.
	 *
	 * @param tags every tag in sight that {@link #concerns} the watch
	 * @return the mobs whose story is over
	 */
	public List<Verdict<T>> look(long now, double x, double y, double z, List<Sight> tags) {
		List<Verdict<T>> over = new ArrayList<>();
		for (Iterator<Hunt> all = hunts.iterator(); all.hasNext(); ) {
			Hunt hunt = all.next();
			End end = look(hunt, now, x, y, z, tags);
			if (end != null) {
				all.remove();
				notes.add("After " + (now - hunt.since) / 1000L + " s: " + end + (hunt.tag == null ? "" : ", last tag: " + hunt.tag.text()));
				over.add(new Verdict<>(hunt.what, end));
			}
		}
		return over;
	}

	private End look(Hunt hunt, long now, double x, double y, double z, List<Sight> tags) {
		if (hunt.deadAt >= 0L) {
			return now - hunt.deadAt >= LOOT ? End.KILLED : null;
		}
		Sight tag = find(hunt, now, x, y, z, tags);
		if (tag != null) {
			if (hunt.tag == null) {
				notes.add("Tag as sent: " + tag.text());
			}
			hunt.tag = tag;
			hunt.seenAt = now;
			hunt.lost = false;
			if (health(tag.text()) == 0.0) {
				hunt.deadAt = now;
			}
			return null;
		}
		if (hunt.tag == null) {
			return now - hunt.since >= SEARCH ? End.UNSEEN : null;
		}
		if (hunt.lost) {
			return now - hunt.seenAt >= FORGET ? End.GONE : null;
		}
		if (hunt.tag.distance(x, y, z) > NEAR) {
			hunt.lost = true;
			return null;
		}
		if (now - hunt.seenAt < AWAY) {
			return null;
		}
		return hunt.seenAt - hunt.since >= LIFE || hunt.tough && unhurt(hunt.tag.text()) ? End.GONE : End.KILLED;
	}

	/** The tag of this mob: the one it had, or the best of those no other hunt has. */
	private Sight find(Hunt hunt, long now, double x, double y, double z, List<Sight> tags) {
		Sight best = null;
		double least = Double.MAX_VALUE;
		for (Sight tag : tags) {
			if (!names(tag.text(), hunt.creature)) {
				continue;
			}
			if (hunt.tag != null && tag.id() == hunt.tag.id()) {
				return tag;
			}
			if (taken(tag, hunt)) {
				continue;
			}
			double distance;
			if (hunt.tag == null) {
				// It came with its line in the chat. A tag that was there before is somebody else's.
				if (tag.age() > now - hunt.since + 3_000L && now - hunt.since < PICKY || health(tag.text()) == 0.0) {
					continue;
				}
				distance = tag.distance(x, y, z);
			} else {
				// A new tag, or one of several that came together, like those of a snake's parts.
				boolean fresh = tag.age() <= now - hunt.seenAt + 500L;
				boolean together = Math.abs(tag.age() - (hunt.tag.age() + now - hunt.seenAt)) < 2_000L;
				distance = tag.distance(hunt.tag.x(), hunt.tag.y(), hunt.tag.z());
				if (!hunt.lost && !fresh && !together || distance > (hunt.lost ? 2.0 * JUMP : JUMP)) {
					continue;
				}
			}
			if (distance < least) {
				least = distance;
				best = tag;
			}
		}
		return best;
	}

	private boolean taken(Sight tag, Hunt by) {
		for (Hunt other : hunts) {
			if (other != by && other.tag != null && other.tag.id() == tag.id()) {
				return true;
			}
		}
		return false;
	}

	/** What the last mob was, how its tag looked and how it ended, for the report. */
	public List<String> report() {
		return List.copyOf(notes);
	}

	/** The part of a mob's name that is on its tag in any case: "Exalted Minos Inquisitor" and "The Loch Emperor" lose their first word. */
	private static String key(String creature) {
		String name = creature.trim().toLowerCase(Locale.ROOT);
		int inquisitor = name.indexOf("minos inquisitor");
		if (inquisitor > 0) {
			return name.substring(inquisitor);
		}
		return name.startsWith("the ") ? name.substring(4) : name;
	}

	/** A mob's tag has a health, or at least a level; a pet has a level too, but it is somebody's. */
	private static boolean names(String text, String creature) {
		return text.toLowerCase(Locale.ROOT).contains(creature)
				&& (text.indexOf('❤') >= 0 || LEVEL.matcher(text).find() && !text.contains("'s ") && !text.contains("’s "));
	}

	/** Whether the tag shows full health, "10/10❤". */
	static boolean unhurt(String text) {
		Matcher matcher = FULL.matcher(text);
		return matcher.find() && matcher.group(1).equals(matcher.group(2));
	}

	/** The health on a tag without its unit, so only 0 says something; -1 if there is none. */
	static double health(String text) {
		Matcher matcher = HEALTH.matcher(text);
		if (!matcher.find()) {
			return -1.0;
		}
		try {
			return Double.parseDouble(matcher.group(1).replace(",", ""));
		} catch (NumberFormatException e) {
			return -1.0;
		}
	}
}
