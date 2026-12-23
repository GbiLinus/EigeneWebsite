package dev.rngdropfx.nucleus;

/**
 * One reward of a Crystal Nucleus loot bundle.
 *
 * @param name  item name as shown in chat, without the count
 * @param count how many, 1 if no count was shown
 * @param color RGB colour of the name in chat (the item's rarity)
 * @param ring  slot ring on the Plinko board: 0 is the jackpot in the middle, 4 the outer slots
 */
public record NucleusReward(String name, int count, int color, int ring) {
	public NucleusReward {
		name = name == null ? "" : name;
		count = Math.max(1, count);
		ring = Math.max(0, Math.min(NucleusLoot.RINGS - 1, ring));
	}

	/** The same reward in another ring. */
	public NucleusReward inRing(int other) {
		return other == ring ? this : new NucleusReward(name, count, color, other);
	}

	public boolean isJackpot() {
		return ring == 0;
	}
}
