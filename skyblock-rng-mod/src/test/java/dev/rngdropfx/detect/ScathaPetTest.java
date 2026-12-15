package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScathaPetTest {
	@Test
	void recognisesThePet() {
		assertTrue(ScathaPet.isScatha("Scatha"));
		assertTrue(ScathaPet.isScatha("scatha pet"));
		assertTrue(ScathaPet.isScatha("[Lvl 1] Scatha"));
		assertTrue(ScathaPet.isScatha("  Scatha "));
		assertFalse(ScathaPet.isScatha("Scatha Skin"));
		assertFalse(ScathaPet.isScatha("Worm Membrane"));
		assertFalse(ScathaPet.isScatha(""));
		assertFalse(ScathaPet.isScatha(null));
	}

	@Test
	void rarityComesFromTheColourFirst() {
		assertEquals(ScathaPet.Rarity.RARE, ScathaPet.rarity(0x5555FF, DropTier.PRAY_RNGESUS));
		assertEquals(ScathaPet.Rarity.EPIC, ScathaPet.rarity(0xAA00AA, DropTier.RARE));
		assertEquals(ScathaPet.Rarity.LEGENDARY, ScathaPet.rarity(0xFFFFAA00, DropTier.VERY_RARE));
	}

	@Test
	void rarityFallsBackToTheTier() {
		assertEquals(ScathaPet.Rarity.LEGENDARY, ScathaPet.rarity(0xFFFFFF, DropTier.PRAY_RNGESUS));
		assertEquals(ScathaPet.Rarity.EPIC, ScathaPet.rarity(0, DropTier.CRAZY_RARE));
		assertEquals(ScathaPet.Rarity.RARE, ScathaPet.rarity(0, DropTier.VERY_RARE));
		assertEquals(ScathaPet.Rarity.RARE, ScathaPet.rarity(0, null));
	}

	@Test
	void rarerPetsMineBetterGems() {
		ScathaPet.Rarity[] rarities = ScathaPet.Rarity.values();
		for (int i = 1; i < rarities.length; i++) {
			assertTrue(ScathaPet.fineOrBetter(rarities[i]) > ScathaPet.fineOrBetter(rarities[i - 1]) || best(rarities[i]) > best(rarities[i - 1]),
					"a " + rarities[i] + " pet must show better gems than a " + rarities[i - 1] + " one");
			assertTrue(sum(rarities[i]) > sum(rarities[i - 1]));
			assertEquals(ScathaPet.gems(rarities[0]).length, ScathaPet.gems(rarities[i]).length);
		}
		assertEquals(ScathaPet.Quality.PERFECT, ScathaPet.gems(ScathaPet.Rarity.LEGENDARY)[ScathaPet.gems(ScathaPet.Rarity.LEGENDARY).length - 1]);
		for (ScathaPet.Quality quality : ScathaPet.gems(ScathaPet.Rarity.RARE)) {
			assertTrue(quality.ordinal() <= ScathaPet.Quality.FINE.ordinal(), "a Rare pet shows no gem above Fine");
		}
	}

	@Test
	void gemsAreACopy() {
		ScathaPet.gems(ScathaPet.Rarity.EPIC)[0] = ScathaPet.Quality.ROUGH;
		assertEquals(ScathaPet.Quality.FLAWED, ScathaPet.gems(ScathaPet.Rarity.EPIC)[0]);
	}

	private static int best(ScathaPet.Rarity rarity) {
		int best = 0;
		for (ScathaPet.Quality quality : ScathaPet.gems(rarity)) {
			best = Math.max(best, quality.ordinal());
		}
		return best;
	}

	private static int sum(ScathaPet.Rarity rarity) {
		int sum = 0;
		for (ScathaPet.Quality quality : ScathaPet.gems(rarity)) {
			sum += quality.ordinal();
		}
		return sum;
	}
}
