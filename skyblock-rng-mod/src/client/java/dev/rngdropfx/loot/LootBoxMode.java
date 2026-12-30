package dev.rngdropfx.loot;

import java.util.Locale;

/** For which loot on the ground there are white boxes. */
public enum LootBoxMode {
	/** None: the animation starts when you pick the item up, as before 7.0. */
	OFF,
	/** Only what an Ender Dragon leaves. */
	DRAGONS,
	/** Every drop the mod knows that lies on the ground. */
	ALL;

	public String translationKey() {
		return "rngdropfx.loot_boxes." + name().toLowerCase(Locale.ROOT);
	}
}
