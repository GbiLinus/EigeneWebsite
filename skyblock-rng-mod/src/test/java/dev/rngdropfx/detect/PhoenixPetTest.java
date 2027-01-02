package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhoenixPetTest {
	private static final String ME = "Steve";
	private static final String S = "§";

	private static DropEvent found(String legacy) {
		return PhoenixPet.found(StyledText.ofLegacy(legacy), ME);
	}

	@Test
	void yourOwnFindIsAPetDrop() {
		DropEvent event = found("Wow! Steve found a Phoenix pet!");
		assertNotNull(event);
		assertEquals(DropTier.RNGESUS_INCARNATE, event.tier());
		assertEquals(DropCategory.PETS, event.category());
		assertEquals("Phoenix", event.itemName());
		assertTrue(PhoenixPet.isPhoenix(event.itemName()));
	}

	@Test
	void acceptsRankTagsYouAndOtherCase() {
		assertNotNull(found("Wow! [MVP+] Steve found a Phoenix pet!"));
		assertNotNull(found("Wow! You found a Phoenix pet!"));
		assertNotNull(found("Wow! steve found a phoenix pet!"));
		assertNotNull(found("  Wow! Steve found a Phoenix pet!  "));
	}

	@Test
	void ignoresOtherPlayersAndFakes() {
		assertNull(found("Wow! Alex found a Phoenix pet!"));
		assertNull(found("Wow! [VIP] Alex found a Phoenix pet!"));
		assertNull(found("[MVP+] Alex: Wow! Steve found a Phoenix pet!"));
		assertNull(found("Wow! Steve found a Phoenix Skin!"));
		assertNull(found("Wow! Steve found a Griffin pet!"));
		assertNull(PhoenixPet.found(StyledText.ofLegacy("Wow! Steve found a Phoenix pet!"), ""));
		assertNull(PhoenixPet.found(StyledText.ofLegacy("Wow! Steve found a Phoenix pet!"), null));
	}

	@Test
	void takesTheColourOfThePetName() {
		DropEvent gold = found(S + "dWow! " + S + "bSteve " + S + "dfound a " + S + "6Phoenix " + S + "dpet!");
		assertNotNull(gold);
		assertEquals(0xFFAA00, gold.itemColor());
		DropEvent plain = found("Wow! Steve found a Phoenix pet!");
		assertEquals(PhoenixPet.SPECIAL_RED, plain.itemColor());
	}

	@Test
	void recognisesThePetButNotItsSkins() {
		assertTrue(PhoenixPet.isPhoenix("Phoenix"));
		assertTrue(PhoenixPet.isPhoenix("Phoenix Pet"));
		assertTrue(PhoenixPet.isPhoenix("[Lvl 100] Phoenix"));
		assertTrue(PhoenixPet.isPhoenix("[Lvl 1] phoenix pet"));
		assertFalse(PhoenixPet.isPhoenix("Ice Phoenix Skin"));
		assertFalse(PhoenixPet.isPhoenix("Flamingo Phoenix Skin"));
		assertFalse(PhoenixPet.isPhoenix("Phoenix Skin"));
		assertFalse(PhoenixPet.isPhoenix("Ender Dragon"));
		assertFalse(PhoenixPet.isPhoenix(null));
	}
}
