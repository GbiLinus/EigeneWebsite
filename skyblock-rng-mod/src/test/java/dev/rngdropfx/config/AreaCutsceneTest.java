package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;

class AreaCutsceneTest {
	private final RngConfig config = RngConfig.get();

	@AfterEach
	void reset() {
		config.cutscenes = true;
		config.cutsceneMinTier = "PRAY_RNGESUS";
		config.cutsceneAreas.clear();
		config.dragonCrashMin = 1.0F;
	}

	@Test
	void normalizeAcceptsTiersAndAntiDowntime() {
		assertEquals(RngConfig.AREA_DEFAULT, RngConfig.normalizeArea(null));
		assertEquals(RngConfig.AREA_DEFAULT, RngConfig.normalizeArea("  "));
		assertEquals(RngConfig.AREA_DEFAULT, RngConfig.normalizeArea("default"));
		assertEquals(RngConfig.AREA_DEFAULT, RngConfig.normalizeArea("nonsense"));
		assertEquals(RngConfig.AREA_ANTI_DOWNTIME, RngConfig.normalizeArea("Anti Downtime"));
		assertEquals(RngConfig.AREA_ANTI_DOWNTIME, RngConfig.normalizeArea("anti-downtime"));
		assertEquals(RngConfig.AREA_ANTI_DOWNTIME, RngConfig.normalizeArea("off"));
		assertEquals("CRAZY_RARE", RngConfig.normalizeArea("crazy rare"));
		assertEquals("RARE", RngConfig.normalizeArea("1"));
	}

	@Test
	void defaultAreaFollowsTheGlobalTier() {
		config.cutsceneMinTier = "CRAZY_RARE";
		assertEquals(Optional.of(DropTier.CRAZY_RARE), config.cutsceneTierFor(DropCategory.DUNGEONS));
		assertTrue(config.wantsCutscene(DropTier.CRAZY_RARE, DropCategory.DUNGEONS));
		assertFalse(config.wantsCutscene(DropTier.VERY_RARE, DropCategory.DUNGEONS));
	}

	@Test
	void areaTierOverridesTheGlobalTier() {
		config.cutsceneMinTier = "RNGESUS_INCARNATE";
		config.setCutsceneArea(DropCategory.SLAYER_VOIDGLOOM, "RARE");
		assertTrue(config.wantsCutscene(DropTier.RARE, DropCategory.SLAYER_VOIDGLOOM));
		assertFalse(config.wantsCutscene(DropTier.PRAY_RNGESUS, DropCategory.DUNGEONS));
	}

	@Test
	void antiDowntimeNeverPlaysACutscene() {
		config.setCutsceneArea(DropCategory.DUNGEONS, "anti downtime");
		assertTrue(config.isAntiDowntime(DropCategory.DUNGEONS));
		assertEquals(Optional.empty(), config.cutsceneTierFor(DropCategory.DUNGEONS));
		assertFalse(config.wantsCutscene(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS));
		assertFalse(config.isAntiDowntime(DropCategory.FISHING));
	}

	@Test
	void cutscenesSwitchedOffWinsOverEveryArea() {
		config.cutscenes = false;
		config.setCutsceneArea(DropCategory.DUNGEONS, "RARE");
		assertFalse(config.wantsCutscene(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS));
	}

	@Test
	void crashMinimumSnapsToTheSteps() {
		config.dragonCrashMin = 0.0F;
		assertEquals(1.0F, config.dragonCrashMinValue());
		config.dragonCrashMin = 30.0F;
		assertEquals(25.0F, config.dragonCrashMinValue());
		config.dragonCrashMin = 75.0F;
		assertEquals(75.0F, config.dragonCrashMinValue());
		config.dragonCrashMin = 500.0F;
		assertEquals(100.0F, config.dragonCrashMinValue());
	}
}
