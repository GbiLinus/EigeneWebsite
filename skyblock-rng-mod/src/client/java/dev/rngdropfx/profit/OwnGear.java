package dev.rngdropfx.profit;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import net.minecraft.nbt.CompoundTag;

/**
 * Tells your own gear from what you find. Every single item (gear, pets) has a number of its own and the time it was
 * made. It is yours, and no find, if it was made long ago, if you saw it in a menu before it was in your inventory
 * (a chest, a backpack, the Auction House), or if it is a drill, which nothing ever drops.
 */
public final class OwnGear {
	/** An item made longer ago than this did not just drop. */
	static final long OLD_ITEM_MS = 10L * 60_000L;
	private static final Pattern DRILL = Pattern.compile(".*_DRILL(_\\d+)?|GEMSTONE_GAUNTLET");
	/** How Hypixel wrote the time before it became a number, "6/15/20 5:34 PM". */
	private static final DateTimeFormatter OLD_TIME = DateTimeFormatter.ofPattern("M/d/yy h:mm a", Locale.ENGLISH);
	private static final int KEPT = 2_000;

	/** The numbers of items that were new when they came in: they stay counted when they get older. */
	private final Set<String> found = new LinkedHashSet<>();
	/** The numbers of items seen in a menu before they were ever found. */
	private final Set<String> owned = new LinkedHashSet<>();

	/** Whether nothing ever drops this: it is forged or bought. */
	public static boolean neverDrops(String id) {
		SkyblockItem item = SkyblockItemIndex.byId(id);
		return DRILL.matcher(id).matches() || item != null && (item.category().equals("DRILL") || item.category().equals("GAUNTLET"));
	}

	/** An item lies in an open menu. */
	void seenInMenu(CompoundTag tag) {
		String number = tag.getStringOr("uuid", "");
		if (!number.isEmpty() && !found.contains(number)) {
			remember(owned, number);
		}
	}

	/** Whether an item in the inventory is your own and no find. */
	boolean isOwn(CompoundTag tag, long now) {
		if (neverDrops(tag.getStringOr("id", ""))) {
			return true;
		}
		String number = tag.getStringOr("uuid", "");
		if (number.isEmpty() || found.contains(number)) {
			return false;
		}
		if (owned.contains(number) || isOld(madeAt(tag), now)) {
			return true;
		}
		remember(found, number);
		return false;
	}

	private static void remember(Set<String> numbers, String number) {
		if (numbers.add(number) && numbers.size() > KEPT) {
			numbers.remove(numbers.iterator().next());
		}
	}

	/** When an item was made, in milliseconds since 1970; 0 if it does not say. */
	static long madeAt(CompoundTag tag) {
		long number = tag.getLongOr("timestamp", 0L);
		String text = tag.getStringOr("timestamp", "");
		if (number != 0L || text.isEmpty()) {
			return number;
		}
		try {
			return LocalDateTime.parse(text.trim().toUpperCase(Locale.ROOT), OLD_TIME).toInstant(ZoneOffset.UTC).toEpochMilli();
		} catch (DateTimeParseException e) {
			// Written the old way, so it is old.
			return 1_500_000_000_001L;
		}
	}

	static boolean isOld(long madeAt, long now) {
		return madeAt > 1_500_000_000_000L && now - madeAt > OLD_ITEM_MS;
	}
}
