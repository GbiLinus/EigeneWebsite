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
	BANNER("banner"),
	/** The SkyBlock sidebar (scoreboard) in the menu's look. */
	SIDEBAR("sidebar"),
	/** The profit tracker: your own, or the one of the area you are in. */
	PROFIT("profit"),
	/** The pickaxe ability while you mine; it sits at the profit tracker until it is moved. */
	PICKAXE("pickaxe"),
	/** The item plan pinned in the item planner. */
	PLAN("plan"),
	/** The running forges, or only the next one. */
	FORGE("forge"),
	/** What the forge plan still needs. */
	FORGE_PLAN("forge_plan");

	private final String id;

	HudPart(String id) {
		this.id = id;
	}

	/** The colour of the part's frame in the HUD editor when the menus are colourful. */
	public int color() {
		return switch (this) {
			case HOTBAR -> 0x6C8CFF;
			case INVENTORY -> 0x79D65A;
			case STATS -> 0x2EE6CF;
			case DON_TIMER -> 0xFF8A3D;
			case BANNER -> 0xFFC23D;
			case SIDEBAR -> 0xC77DFF;
			case PROFIT -> 0xF5C542;
			case PICKAXE -> 0x6FE3F2;
			case PLAN -> 0xFF6BB5;
			case FORGE -> 0xFF7A2E;
			case FORGE_PLAN -> 0xFFA94D;
		};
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
			case INVENTORY -> config.showInventoryHud();
			case STATS -> config.showStatsHud();
			case DON_TIMER -> config.donTimer && config.donCountdown;
			case BANNER -> config.banner;
			case SIDEBAR -> config.showSidebarHud();
			case PROFIT -> config.customHud && config.profitHud && config.profitTracker;
			case PICKAXE -> config.customHud && config.pickaxeHud;
			case PLAN -> config.customHud && dev.rngdropfx.tools.ItemPlans.pinned() && dev.rngdropfx.tools.ItemPlans.kept() != null;
			case FORGE -> config.forgeHud;
			case FORGE_PLAN -> config.customHud && config.forgePlanHud && dev.rngdropfx.forge.ForgePlans.recipe() != null;
		};
	}
}
