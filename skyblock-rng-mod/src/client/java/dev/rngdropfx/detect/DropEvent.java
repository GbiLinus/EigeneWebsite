package dev.rngdropfx.detect;

/**
 * One detected RNG event.
 *
 * @param tier      how rare it is; decides how big the animation gets
 * @param category  the area or activity; decides colours, icon, particles and accent sound
 * @param headline  the announcement as Hypixel wrote it, e.g. "CRAZY RARE DROP!"
 * @param itemName  the dropped item or the spawned mob, e.g. "Judgement Core"
 * @param itemColor RGB colour of the item name in the chat message (its rarity colour)
 * @param bonus     extra text such as "+245% ✯ Magic Find", or an empty string
 * @param message   the whole chat line without formatting codes
 */
public record DropEvent(
		DropTier tier,
		DropCategory category,
		String headline,
		String itemName,
		int itemColor,
		String bonus,
		String message) {

	public DropEvent {
		headline = headline == null ? "" : headline;
		itemName = itemName == null ? "" : itemName;
		bonus = bonus == null ? "" : bonus;
		message = message == null ? "" : message;
		itemColor &= 0xFFFFFF;
	}
}
