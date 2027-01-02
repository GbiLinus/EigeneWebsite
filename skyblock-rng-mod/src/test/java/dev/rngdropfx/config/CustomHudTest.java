package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CustomHudTest {
	@Test
	void oneSwitchForTheWholeOwnUi() {
		RngConfig config = new RngConfig();
		assertTrue(config.showSidebarHud() && config.showCustomHotbar() && config.showInventoryHud() && config.showStatsHud());
		config.customHud = false;
		assertFalse(config.showSidebarHud() || config.showCustomHotbar() || config.showInventoryHud() || config.showStatsHud());
		// The single switches keep their values for when the own UI is on again.
		assertTrue(config.sidebarHud && config.customHotbar && config.inventoryHud && config.statsHud);
		config.customHud = true;
		config.statsHud = false;
		assertFalse(config.showStatsHud());
		assertTrue(config.showSidebarHud());
	}
}
