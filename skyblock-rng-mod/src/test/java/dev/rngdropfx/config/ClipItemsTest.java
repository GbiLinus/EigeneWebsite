package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.detect.DropTier;

class ClipItemsTest {
	@Test
	void tierRuleWithoutOwnChoice() {
		RngConfig config = new RngConfig();
		assertEquals(DropTier.CRAZY_RARE, config.clipMinTierValue());
		assertFalse(config.clipFor("Foul Flesh", DropTier.RARE));
		assertTrue(config.clipFor("Warden Heart", DropTier.RNGESUS_INCARNATE));
		assertNull(config.clipItemChoice("Warden Heart"));
	}

	@Test
	void ownChoiceBeatsTheTier() {
		RngConfig config = new RngConfig();
		config.setClipItem("Foul Flesh", true);
		config.setClipItem("Warden Heart", false);
		assertTrue(config.clipFor("Foul Flesh", DropTier.RARE));
		assertFalse(config.clipFor("Warden Heart", DropTier.RNGESUS_INCARNATE));
		// Names match however they are written.
		assertTrue(config.clipFor("§9FOUL FLESH", DropTier.RARE));
		assertEquals(Boolean.FALSE, config.clipItemChoice("warden heart"));
		assertEquals(2, config.clipItems.size());
		assertTrue(config.clipItems.containsKey("foul flesh"));
	}

	@Test
	void choiceCanBeChangedAndHandedBack() {
		RngConfig config = new RngConfig();
		config.setClipItem("Warden Heart", false);
		config.setClipItem("WARDEN HEART", true);
		assertEquals(1, config.clipItems.size());
		assertTrue(config.clipFor("Warden Heart", DropTier.RARE));
		config.setClipItem("Warden Heart", null);
		assertTrue(config.clipItems.isEmpty());
		assertFalse(config.clipFor("Warden Heart", DropTier.RARE));
		config.clipItems = null;
		assertNull(config.clipItemChoice("Warden Heart"));
		config.setClipItem("Warden Heart", true);
		assertTrue(config.clipFor("Warden Heart", DropTier.RARE));
	}
}
