package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.detect.DropTier;
import org.junit.jupiter.api.Test;

class AreaScenesTest {
	@Test
	void scenesAreOnWithSensibleTiers() {
		RngConfig config = new RngConfig();
		assertTrue(config.slots);
		assertTrue(config.voidgloom);
		assertTrue(config.revenant);
		assertEquals(DropTier.PRAY_RNGESUS, config.slotsMinTierValue());
		assertEquals(DropTier.CRAZY_RARE, config.voidgloomMinTierValue());
		assertEquals(DropTier.VERY_RARE, config.revenantMinTierValue());
		assertEquals(DropTier.PRAY_RNGESUS, config.revenantGoodTierValue());
	}

	@Test
	void brokenTiersFallBackToTheDefaults() {
		RngConfig config = new RngConfig();
		config.slotsMinTier = null;
		config.voidgloomMinTier = "nonsense";
		config.revenantMinTier = "";
		config.revenantGoodTier = null;
		config.tarantulaMinTier = "nonsense";
		config.infernoMinTier = null;
		assertEquals(DropTier.PRAY_RNGESUS, config.slotsMinTierValue());
		assertEquals(DropTier.CRAZY_RARE, config.voidgloomMinTierValue());
		assertEquals(DropTier.VERY_RARE, config.revenantMinTierValue());
		assertEquals(DropTier.PRAY_RNGESUS, config.revenantGoodTierValue());
		assertEquals(DropTier.CRAZY_RARE, config.tarantulaMinTierValue());
		assertEquals(DropTier.CRAZY_RARE, config.infernoMinTierValue());
	}

	@Test
	void theSlayerScenesPlayFullscreenAndTheSlotsOverTheWorld() {
		RngConfig config = new RngConfig();
		assertTrue(config.isFullscreen(AnimationKind.VOIDGLOOM));
		assertTrue(config.isFullscreen(AnimationKind.REVENANT));
		assertTrue(config.isFullscreen(AnimationKind.TARANTULA));
		assertTrue(config.isFullscreen(AnimationKind.INFERNO));
		assertFalse(config.isFullscreen(AnimationKind.SLOTS));
		assertTrue(config.hidesChat(AnimationKind.SLOTS));
		assertTrue(config.hidesChat(AnimationKind.VOIDGLOOM));
		assertTrue(config.hidesChat(AnimationKind.REVENANT));
		assertTrue(config.hidesChat(AnimationKind.TARANTULA));
		assertTrue(config.hidesChat(AnimationKind.INFERNO));
	}
}
