package dev.rngdropfx.loot;

/** Whether loot on the ground gets white boxes. Only what an Ender Dragon leaves ever does. */
public enum LootBoxMode {
	/** No boxes: the animation starts when you pick the loot up, as before 7.0. */
	OFF,
	/** The loot of an Ender Dragon. */
	DRAGONS
}
