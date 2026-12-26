package dev.rngdropfx.profit;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * Names one tracker: what you do and, where that says more, what exactly: the material you gather
 * ("MINING/DIAMOND"), the slayer boss ("SLAYER/SLAYER_VOIDGLOOM") or the place ("FISHING/BAYOU"). Crystal Nucleus
 * runs, dungeons and Kuudra need nothing more. Written as its {@link #key} in the profit files.
 */
public record TrackerId(Activity activity, String what) {
	public static final TrackerId NUCLEUS = new TrackerId(Activity.NUCLEUS, "");
	public static final TrackerId DUNGEON = new TrackerId(Activity.DUNGEON, "");
	public static final TrackerId KUUDRA = new TrackerId(Activity.KUUDRA, "");
	public static final TrackerId RIFT = new TrackerId(Activity.RIFT, "");

	public TrackerId {
		what = what == null ? "" : what;
	}

	public static TrackerId of(Gather gather) {
		return new TrackerId(gather.activity(), gather.name());
	}

	public static TrackerId of(Activity activity, ProfitArea place) {
		return new TrackerId(activity, place == null ? "" : place.id());
	}

	public String key() {
		return what.isEmpty() ? activity.name() : activity.name() + "/" + what;
	}

	private static final java.util.Map<String, java.util.Optional<TrackerId>> PARSED = new java.util.concurrent.ConcurrentHashMap<>();
	private static final int MOST_PARSED = 500;

	/** Reads a stored key; one that names nothing known gives null. The tracker on the screen asks in every frame. */
	public static TrackerId parse(String key) {
		if (key == null || key.isBlank()) {
			return null;
		}
		java.util.Optional<TrackerId> known = PARSED.get(key);
		if (known == null) {
			known = java.util.Optional.ofNullable(read(key));
			if (PARSED.size() >= MOST_PARSED) {
				PARSED.clear();
			}
			PARSED.put(key, known);
		}
		return known.orElse(null);
	}

	private static TrackerId read(String key) {
		int slash = key.indexOf('/');
		Activity activity;
		try {
			activity = Activity.valueOf(slash < 0 ? key : key.substring(0, slash));
		} catch (IllegalArgumentException e) {
			return null;
		}
		String what = slash < 0 ? "" : key.substring(slash + 1);
		if (!what.isEmpty() && Gather.parse(what) == null && ProfitArea.parse(what) == null) {
			return null;
		}
		return new TrackerId(activity, what);
	}

	/** The material, or null if it is not about one. */
	public Gather gather() {
		return activity.gathers() ? Gather.parse(what) : null;
	}

	/** The place or slayer boss it is about, or null. */
	public ProfitArea place() {
		return activity.gathers() ? null : ProfitArea.parse(what);
	}

	/** Whether it counts runs: Nucleus runs, slayer bosses, dungeon and Kuudra chests. */
	public boolean countsRuns() {
		return activity == Activity.NUCLEUS || activity == Activity.SLAYER || activity == Activity.DUNGEON || activity == Activity.KUUDRA;
	}

	public Item icon() {
		Gather gather = gather();
		if (gather != null) {
			return gather.icon();
		}
		ProfitArea place = place();
		return place != null && activity != Activity.FISHING ? place.icon() : activity.icon();
	}

	public int color() {
		Gather gather = gather();
		if (gather != null) {
			return gather.color();
		}
		ProfitArea place = place();
		return place != null ? place.color() : activity.color();
	}

	/** Its name in the menu and on the screen, e.g. "Mining: Diamond" or "Fishing: Backwater Bayou". */
	public String title() {
		Gather gather = gather();
		if (gather != null) {
			return activity == Activity.RIFT ? "Rift: " + gather.label() : gather.label();
		}
		ProfitArea place = place();
		if (place == null) {
			return Component.translatable(activity.translationKey()).getString();
		}
		String name = Component.translatable(place.translationKey()).getString();
		return activity == Activity.SLAYER ? name : Component.translatable(activity.translationKey()).getString() + ": " + name;
	}
}
