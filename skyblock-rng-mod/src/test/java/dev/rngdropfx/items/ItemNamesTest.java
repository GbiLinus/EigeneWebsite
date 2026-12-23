package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ItemNamesTest {
	@Test
	void cleanRemovesCountsAndColours() {
		assertEquals("Foul Flesh", ItemNames.clean("§92x Foul Flesh"));
		assertEquals("Treasurite", ItemNames.clean("Treasurite x10"));
		assertEquals("Bob-omb", ItemNames.clean("Bob-omb (20)"));
		assertEquals("Judgement Core", ItemNames.clean("  ✦ Judgement Core  "));
		assertEquals("Enchanted Book (Fortune IV)", ItemNames.clean("Enchanted Book (Fortune IV)"));
	}

	@Test
	void keysIgnoreCaseAndPunctuation() {
		assertEquals(ItemNames.key("Necron's Handle"), ItemNames.key("necrons handle"));
		assertEquals("divansalloy", ItemNames.key("Divan's Alloy"));
		assertEquals("pickonimbus2000", ItemNames.key("Pickonimbus 2000"));
	}

	@Test
	void guessedIdsFollowHypixelNaming() {
		assertEquals("DYE_JADE", ItemNames.guessId("Jade Dye"));
		assertEquals("ESSENCE_GOLD", ItemNames.guessId("Gold Essence"));
		assertEquals("ESSENCE_DIAMOND", ItemNames.guessId("10x Diamond Essence"));
		assertEquals("DYE_PURE_BLACK", ItemNames.guessId("Pure Black Dye"));
		assertEquals("JUDGEMENT_CORE", ItemNames.guessId("Judgement Core"));
		assertEquals("PET_PHOENIX", ItemNames.guessId("Phoenix Pet"));
		assertEquals("PET_ENDER_DRAGON", ItemNames.guessId("[Lvl 1] Ender Dragon Pet"));
		assertEquals("OVERFLUX_CAPACITOR", ItemNames.guessId("2x Overflux Capacitor"));
	}

	@Test
	void onlySafeIdsAreUsedInUrlsAndFiles() {
		assertTrue(ItemNames.isSafeId("DIVAN_ALLOY"));
		assertTrue(ItemNames.isSafeId("INK_SACK:4"));
		assertFalse(ItemNames.isSafeId("../../etc/passwd"));
		assertFalse(ItemNames.isSafeId("A B"));
		assertFalse(ItemNames.isSafeId(""));
	}
}
