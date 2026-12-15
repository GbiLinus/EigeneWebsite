package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DragonLootTest {
	private static final int GOLD = 0xFFAA00;
	private static final int PURPLE = 0xAA00AA;

	@Test
	void legendaryPetAndPowerSevenHitTheTopValues() {
		assertEquals(DragonLoot.Kind.PET_LEGENDARY, DragonLoot.classify("Ender Dragon", GOLD));
		assertEquals(100.0F, DragonLoot.multiplier(DragonLoot.Kind.PET_LEGENDARY, 1L));
		assertEquals(DragonLoot.Kind.POWER_VII, DragonLoot.classify("Enchanted Book (Power VII)", 0xFF55FF));
		assertEquals(75.0F, DragonLoot.multiplier(DragonLoot.Kind.POWER_VII, 2L));
		assertEquals(DragonLoot.Kind.PEARLESCENT_DYE, DragonLoot.classify("Pearlescent Dye", 0xFFFFFF));
	}

	@Test
	void petRarityComesFromTheColourOrTheName() {
		assertEquals(DragonLoot.Kind.PET_EPIC, DragonLoot.classify("Ender Dragon", PURPLE));
		assertEquals(DragonLoot.Kind.PET_LEGENDARY, DragonLoot.classify("Legendary Ender Dragon", PURPLE));
		assertEquals(DragonLoot.Kind.PET_LEGENDARY, DragonLoot.classify("[Lvl 1] Ender Dragon", GOLD));
	}

	@Test
	void everyDragonArmorPieceIsKnown() {
		assertEquals(DragonLoot.Kind.CHESTPLATE, DragonLoot.classify("Superior Dragon Chestplate", GOLD));
		assertEquals(DragonLoot.Kind.LEGGINGS, DragonLoot.classify("Old Dragon Leggings", GOLD));
		assertEquals(DragonLoot.Kind.HELMET, DragonLoot.classify("Protector Dragon Helmet", GOLD));
		assertEquals(DragonLoot.Kind.BOOTS, DragonLoot.classify("Young Dragon Boots", GOLD));
	}

	@Test
	void fragmentsAndOtherItemsAreNoCrashLoot() {
		assertNull(DragonLoot.classify("Superior Dragon Fragment", 0x5555FF));
		assertNull(DragonLoot.classify("Judgement Core", GOLD));
		assertNull(DragonLoot.classify("Enchanted Book (Power VI)", 0x5555FF));
		assertNull(DragonLoot.classify("Enchanted Book (Power VIII)", 0x5555FF));
		assertNull(DragonLoot.classify("", GOLD));
		assertNull(DragonLoot.classify(null, GOLD));
	}

	@Test
	void everySampleNameIsRecognised() {
		for (DragonLoot.Kind kind : DragonLoot.Kind.values()) {
			assertEquals(kind, DragonLoot.classify(kind.sampleName(), kind.color()), kind.name());
			assertEquals(kind, DragonLoot.Kind.byId(kind.id()));
		}
	}

	@Test
	void rarerLootClimbsHigher() {
		DragonLoot.Kind[] kinds = DragonLoot.Kind.values();
		for (int i = 1; i < kinds.length; i++) {
			assertTrue(kinds[i - 1].multiplier() >= kinds[i].multiplier(), kinds[i].name());
			assertTrue(kinds[i - 1].tier().atLeast(kinds[i].tier()), kinds[i].name());
		}
	}

	@Test
	void smallerValuesVaryByAtMostFourPercent() {
		for (long seed = 0; seed < 200; seed++) {
			float value = DragonLoot.multiplier(DragonLoot.Kind.DRAGON_CLAW, seed);
			assertTrue(value >= 12.0F * 0.96F - 0.01F && value <= 12.0F * 1.04F + 0.01F, "seed " + seed + ": " + value);
			assertEquals(value, Math.round(value * 100.0F) / 100.0F, 1.0E-4F);
		}
		assertEquals(DragonLoot.multiplier(DragonLoot.Kind.DRAGON_HORN, 7L), DragonLoot.multiplier(DragonLoot.Kind.DRAGON_HORN, 7L));
	}

	@Test
	void theDyeTakesEverythingAboveAHundred() {
		float lowest = Float.MAX_VALUE;
		float highest = 0.0F;
		for (long seed = 0; seed < 500; seed++) {
			float value = DragonLoot.multiplier(DragonLoot.Kind.PEARLESCENT_DYE, seed);
			assertTrue(value >= DragonLoot.DYE_LOWEST && value <= DragonLoot.DYE_HIGHEST, "seed " + seed + ": " + value);
			lowest = Math.min(lowest, value);
			highest = Math.max(highest, value);
			for (DragonLoot.Kind kind : DragonLoot.Kind.values()) {
				if (kind != DragonLoot.Kind.PEARLESCENT_DYE) {
					assertTrue(DragonLoot.multiplier(kind, seed) <= 100.0F, kind + " must stay at or below 100x");
				}
			}
		}
		assertTrue(lowest < 250.0F && highest > 500.0F, "the Dye spreads over its range: " + lowest + " to " + highest);
		assertEquals(120.0F, DragonLoot.DYE_LOWEST, 1.0E-4F);
		assertEquals(1000.0F, DragonLoot.DYE_HIGHEST, 1.0E-4F);
		assertEquals(DragonLoot.multiplier(DragonLoot.Kind.PEARLESCENT_DYE, 99L), DragonLoot.multiplier(DragonLoot.Kind.PEARLESCENT_DYE, 99L));
	}

	@Test
	void itemDatabaseKnowsTheNewTopDrops() {
		assertEquals(DropTier.PRAY_RNGESUS, ItemDatabase.find("Enchanted Book (Power VII)").minTier());
		assertEquals(DropTier.RNGESUS_INCARNATE, ItemDatabase.find("Pearlescent Dye").minTier());
		assertEquals(DropCategory.END, ItemDatabase.find("Pearlescent Dye").category());
	}
}
