package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;

/** The parts of the HUD that can be moved and resized in the HUD editor. */
public enum HudPart {
	/** The hotbar with the hearts, food, armour and experience bar above it, moved as one. */
	HOTBAR("hotbar"),
	INVENTORY("inventory"),
	STATS("stats"),
	/** The small Don Expresso countdown. */
	DON_TIMER("don_timer"),
	/** The drop banner; its size is the "banner size" setting. */
	BANNER("banner");

	private final String id;

	HudPart(String id) {
		this.id = id;
	}

	/** The key in the settings' {@code hudLayout}. */
	public String id() {
		return id;
	}

	public String translationKey() {
		return "rngdropfx.hud.part." + id;
	}

	/** Whether the part shows at all with these settings; the editor shows the others faded. */
	public boolean enabled(RngConfig config) {
		return switch (this) {
			case HOTBAR -> true;
			case INVENTORY -> config.inventoryHud;
			case STATS -> config.statsHud;
			case DON_TIMER -> config.donTimer && config.donCountdown;
			case BANNER -> config.banner;
		};
	}
}
