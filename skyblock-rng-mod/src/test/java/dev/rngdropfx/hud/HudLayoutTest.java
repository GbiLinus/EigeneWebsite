package dev.rngdropfx.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.RngConfig.HudPlacement;
import dev.rngdropfx.ui.Theme;
import org.junit.jupiter.api.Test;

class HudLayoutTest {
	@Test
	void placementSurvivesTheRoundTrip() {
		HudPlacement placement = HudLayout.store(100.0F, 40.0F, 60.0F, 20.0F, 640, 360, 1.25F);
		float[] position = HudLayout.place(placement, 640, 360, 60.0F, 20.0F);
		assertEquals(100.0F, position[0], 0.5F);
		assertEquals(40.0F, position[1], 0.5F);
		assertEquals(1.25F, placement.scale, 0.0001F);
	}

	@Test
	void pinnedAtTheEdgeOfItsThird() {
		// Right third: pinned at its right edge, at the same share of the width in a wider window.
		HudPlacement right = HudLayout.store(570.0F, 300.0F, 60.0F, 20.0F, 640, 360, 1.0F);
		assertEquals(1.0F, right.anchorX);
		assertEquals(1.0F, right.anchorY);
		float[] wide = HudLayout.place(right, 1000, 500, 60.0F, 20.0F);
		assertEquals(1000.0F * 630.0F / 640.0F, wide[0] + 60.0F, 0.5F);
		assertEquals(500.0F * 320.0F / 360.0F, wide[1] + 20.0F, 0.5F);
		// A part at the right edge stays at the right edge.
		HudPlacement edge = HudLayout.store(580.0F, 0.0F, 60.0F, 20.0F, 640, 360, 1.0F);
		assertEquals(1000.0F, HudLayout.place(edge, 1000, 500, 60.0F, 20.0F)[0] + 60.0F, 0.5F);
		// Middle: pinned at its centre.
		HudPlacement middle = HudLayout.store(290.0F, 10.0F, 60.0F, 20.0F, 640, 360, 1.0F);
		assertEquals(0.5F, middle.anchorX);
		assertEquals(0.0F, middle.anchorY);
		float[] moved = HudLayout.place(middle, 1000, 500, 60.0F, 20.0F);
		assertEquals(500.0F, moved[0] + 30.0F, 1.0F);
		assertEquals(500.0F * 10.0F / 360.0F, moved[1], 0.6F);
	}

	@Test
	void neverOffTheScreen() {
		HudPlacement placement = HudLayout.store(-50.0F, 900.0F, 60.0F, 20.0F, 640, 360, 1.0F);
		float[] position = HudLayout.place(placement, 640, 360, 60.0F, 20.0F);
		assertEquals(0.0F, position[0]);
		assertEquals(340.0F, position[1]);
		// A part bigger than a small window still starts on it.
		position = HudLayout.place(placement, 40, 10, 60.0F, 20.0F);
		assertEquals(0.0F, position[0]);
		assertEquals(0.0F, position[1]);
	}

	@Test
	void snapsToEdgesCentreAndOtherParts() {
		float[] screenEdge = HudLayout.snap(6.0F, 50.0F, 640, List.of());
		assertEquals(4.0F, screenEdge[0]);
		assertEquals(4.0F, screenEdge[1]);
		float[] centre = HudLayout.snap(297.0F, 50.0F, 640, List.of());
		assertEquals(295.0F, centre[0]);
		assertEquals(320.0F, centre[1]);
		float[] next = HudLayout.snap(203.0F, 50.0F, 640, List.of(new float[] {100.0F, 200.0F}));
		assertEquals(200.0F, next[0]);
		float[] free = HudLayout.snap(150.0F, 20.0F, 640, List.of());
		assertEquals(150.0F, free[0]);
		assertTrue(Float.isNaN(free[1]));
	}

	@Test
	void defaultPlaces() {
		RngConfig config = new RngConfig();
		float[] hotbar = HudLayout.defaultPosition(HudPart.HOTBAR, config, 640, 360, 182, 49);
		assertEquals(229.0F, hotbar[0]);
		assertEquals(311.0F, hotbar[1]);
		// Wide screen: the inventory sits in the bottom right corner.
		float w = InventoryHud.WIDTH;
		float h = InventoryHud.HEIGHT;
		float[] inventory = HudLayout.defaultPosition(HudPart.INVENTORY, config, 640, 360, w, h);
		assertEquals(640 - w - 4, inventory[0]);
		assertEquals(360 - h - 4, inventory[1]);
		// Narrow screen: above the hotbar and the hearts.
		inventory = HudLayout.defaultPosition(HudPart.INVENTORY, config, 427, 240, w, h);
		assertEquals(240 - h - 52, inventory[1]);
		float[] banner = HudLayout.defaultPosition(HudPart.BANNER, config, 640, 360, 220, 100);
		assertEquals(210.0F, banner[0]);
		assertEquals(Math.round(360 * 0.27F - 50.0F), banner[1], 0.5F);
	}

	@Test
	void theSidebarMakesRoomForTheInventory() {
		RngConfig config = new RngConfig();
		float[] inventory = HudLayout.defaultPosition(HudPart.INVENTORY, config, 640, 360, InventoryHud.WIDTH, InventoryHud.HEIGHT);
		float[] sidebar = HudLayout.defaultPosition(HudPart.SIDEBAR, config, 640, 360, 130, 120);
		assertEquals(640 - 130 - 3, sidebar[0]);
		assertTrue(sidebar[1] + 120 <= inventory[1], "the sidebar covers the inventory");
		// Without the inventory it sits where the game puts its own.
		config.inventoryHud = false;
		sidebar = HudLayout.defaultPosition(HudPart.SIDEBAR, config, 640, 360, 130, 120);
		assertEquals(Math.round(180 - 40.0F), sidebar[1]);
	}

	@Test
	void anchorsByThird() {
		assertEquals(0.0F, HudLayout.anchor(100.0F, 640));
		assertEquals(0.5F, HudLayout.anchor(320.0F, 640));
		assertEquals(1.0F, HudLayout.anchor(600.0F, 640));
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

	@Test
	void thePickaxeBarSitsAtTheProfitTracker() {
		// Above it, since the tracker's list grows downwards.
		assertArrayEquals(new float[] {4, 51}, HudLayout.pickaxeHome(new float[] {4, 79, 200, 120}, 640, 360, 200, 25));
		// No room above: below.
		assertArrayEquals(new float[] {4, 123}, HudLayout.pickaxeHome(new float[] {4, 0, 200, 120}, 640, 360, 200, 25));
		// Down where the tracker grows upwards it goes below too, if it fits.
		assertArrayEquals(new float[] {400, 323}, HudLayout.pickaxeHome(new float[] {400, 220, 200, 100}, 640, 360, 200, 25));
		assertArrayEquals(new float[] {400, 212}, HudLayout.pickaxeHome(new float[] {400, 240, 200, 120}, 640, 360, 200, 25));
	}
}
