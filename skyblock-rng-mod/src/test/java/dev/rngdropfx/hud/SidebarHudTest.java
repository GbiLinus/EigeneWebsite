package dev.rngdropfx.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.hud.SidebarHud.Kind;

class SidebarHudTest {
	@Test
	void everySkyBlockLineIsKnown() {
		assertEquals(Kind.SERVER, SidebarHud.kind("12/20/26 m12AB"));
		assertEquals(Kind.DATE, SidebarHud.kind("Late Winter 20th"));
		assertEquals(Kind.DATE, SidebarHud.kind("Spring 1st"));
		assertEquals(Kind.TIME, SidebarHud.kind("10:20pm ☽"));
		assertEquals(Kind.TIME, SidebarHud.kind("7:00am ☀"));
		assertEquals(Kind.LOCATION, SidebarHud.kind("⏣ Village"));
		assertEquals(Kind.LOCATION, SidebarHud.kind("ф Wyld Woods"));
		assertEquals(Kind.PURSE, SidebarHud.kind("Purse: 12,345,678"));
		assertEquals(Kind.PURSE, SidebarHud.kind("Piggy: 1,000"));
		assertEquals(Kind.BITS, SidebarHud.kind("Bits: 4,280 (+20)"));
		assertEquals(Kind.MOTES, SidebarHud.kind("Motes: 512"));
		assertEquals(Kind.COPPER, SidebarHud.kind("Copper: 1,234"));
		assertEquals(Kind.POWDER, SidebarHud.kind("Mithril: 120,000"));
		assertEquals(Kind.HEAT, SidebarHud.kind("Heat: 40♨"));
		assertEquals(Kind.COLD, SidebarHud.kind("Cold: -12❄"));
		assertEquals(Kind.SLAYER, SidebarHud.kind("Slayer Quest"));
		assertEquals(Kind.OBJECTIVE, SidebarHud.kind("Objective"));
		assertEquals(Kind.FOOTER, SidebarHud.kind("www.hypixel.net"));
		assertEquals(Kind.EMPTY, SidebarHud.kind(""));
		assertEquals(Kind.OTHER, SidebarHud.kind("Talk to the Elder"));
	}

	@Test
	void markersAndColoursAreLeftOut() {
		assertEquals("Purse: 1,000", SidebarHud.clean("§fPurse: §61,000\uD83C\uDF81"));
		assertEquals("", SidebarHud.clean("§1§r"));
	}

	@Test
	void labelAndValue() {
		assertArrayEquals(new String[] {"Purse", "12,345,678"}, SidebarHud.labelValue("Purse: 12,345,678"));
		assertArrayEquals(new String[] {"Bits", "4,280 (+20)"}, SidebarHud.labelValue("Bits: 4,280 (+20)"));
		assertNull(SidebarHud.labelValue("Talk to the Elder"));
	}
}
