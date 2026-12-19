package dev.rngdropfx.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Theme;
import org.junit.jupiter.api.Test;

class HudLayoutTest {
	@Test
	void corners() {
		assertEquals(4, HudCorner.TOP_LEFT.x(640, 100, 4));
		assertEquals(536, HudCorner.TOP_RIGHT.x(640, 100, 4));
		assertEquals(4, HudCorner.TOP_RIGHT.y(360, 50, 4));
		assertEquals(306, HudCorner.BOTTOM_LEFT.y(360, 50, 4));
		assertEquals(HudCorner.BOTTOM_RIGHT, HudCorner.parse("bottom_right", HudCorner.TOP_LEFT));
		assertEquals(HudCorner.TOP_LEFT, HudCorner.parse("nonsense", HudCorner.TOP_LEFT));
	}

	@Test
	void inventoryMovesAboveTheHotbarOnNarrowScreens() {
		int width = InventoryHud.WIDTH;
		int height = InventoryHud.HEIGHT;
		// Wide screen: the bottom right corner is clear of the hotbar.
		int x = HudCorner.BOTTOM_RIGHT.x(640, width, 4);
		int y = HudCorner.BOTTOM_RIGHT.y(360, height, 4);
		assertEquals(y, InventoryHud.clearOfHotbar(HudCorner.BOTTOM_RIGHT, x, y, width, height, 640, 360));
		// Narrow screen: it would cover the hotbar, so it moves up.
		x = HudCorner.BOTTOM_RIGHT.x(427, width, 4);
		y = HudCorner.BOTTOM_RIGHT.y(240, height, 4);
		assertEquals(240 - height - 52, InventoryHud.clearOfHotbar(HudCorner.BOTTOM_RIGHT, x, y, width, height, 427, 240));
		// Top corners never move.
		assertEquals(4, InventoryHud.clearOfHotbar(HudCorner.TOP_RIGHT, x, 4, width, height, 427, 240));
	}

	@Test
	void statsParts() {
		RngConfig config = new RngConfig();
		List<StatsHud.Part> parts = StatsHud.parts(config, 144, 42, 19.96F);
		assertEquals(3, parts.size());
		assertEquals("144", parts.get(0).value());
		assertEquals("42", parts.get(1).value());
		assertEquals("20.0", parts.get(2).value());
		assertEquals(Theme.SUCCESS, parts.get(2).color());
		parts = StatsHud.parts(config, 25, -1, Float.NaN);
		assertEquals(Theme.DANGER, parts.get(0).color());
		assertEquals("–", parts.get(1).value());
		assertEquals("–", parts.get(2).value());
		config.statsFps = false;
		config.statsTps = false;
		assertEquals(1, StatsHud.parts(config, 60, 300, 20.0F).size());
		assertEquals(Theme.DANGER, StatsHud.pingColor(300));
		assertEquals(Theme.WARNING, StatsHud.tpsColor(15.0F));
	}
}
