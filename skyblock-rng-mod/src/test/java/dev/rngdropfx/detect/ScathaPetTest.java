package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ScathaPetTest {
	@Test
	void onlyThePetItselfCounts() {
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
	void theScathaDropsThePetAtCommonOnly() {
		assertEquals(ScathaPet.Rarity.COMMON, ScathaPet.rarity(0xFFFFFF));
		assertEquals(ScathaPet.Rarity.COMMON, ScathaPet.rarity(0xFFFFFFFF));
		// Any other colour is the Common pet too: it is the only one the Scatha drops.
		assertEquals(ScathaPet.Rarity.COMMON, ScathaPet.rarity(0));
		assertEquals(ScathaPet.Rarity.COMMON, ScathaPet.rarity(0x55FFFF));
		// The colours of the upgraded pets are still known.
		assertEquals(ScathaPet.Rarity.RARE, ScathaPet.rarity(0x5555FF));
		assertEquals(ScathaPet.Rarity.EPIC, ScathaPet.rarity(0xAA00AA));
		assertEquals(ScathaPet.Rarity.LEGENDARY, ScathaPet.rarity(0xFFAA00));
	}

	@Test
	void thePetComesOutOfTheHead() {
		List<ScathaPet.Loot> head = ScathaPet.loot(ScathaPet.HEAD, 1);
		assertEquals(1, head.size());
		assertEquals(ScathaPet.NAME, head.get(0).name());
		assertEquals(ScathaPet.Rarity.COMMON.color(), head.get(0).color());
	}

	@Test
	void theBodyDropsTheScathasLoot() {
		assertEquals(5, ScathaPet.PARTS);
		assertEquals(List.of(new ScathaPet.Loot("Worm Membrane", 4, 0x55FF55, -1)), ScathaPet.loot(ScathaPet.TAIL, 1));
		// The five Flawed Gemstones, 32 each, spread over the body; none twice.
		java.util.Set<String> gems = new java.util.HashSet<>();
		for (int part = 1; part < ScathaPet.TAIL; part++) {
			for (ScathaPet.Loot item : ScathaPet.loot(part, 1)) {
				if (item.gem() >= 0) {
					assertEquals(32, item.count());
					assertTrue(item.name().startsWith("Flawed ") && item.name().endsWith(" Gemstone"), item.name());
					assertTrue(gems.add(item.name()), item.name());
				}
			}
		}
		assertEquals(java.util.Set.of("Flawed Amethyst Gemstone", "Flawed Jade Gemstone", "Flawed Sapphire Gemstone", "Flawed Amber Gemstone",
				"Flawed Topaz Gemstone"), gems);
		assertThrows(IllegalArgumentException.class, () -> ScathaPet.loot(5, 1));
	}

	@Test
	void theBranComesFromTheNeckInAboutOneFightOfTen() {
		int bran = 0;
		for (int seed = 0; seed < 10_000; seed++) {
			boolean drops = ScathaPet.branDrops(seed);
			if (drops) {
				bran++;
			}
			boolean listed = ScathaPet.loot(1, seed).stream().anyMatch(item -> item.name().equals("Dwarven O's Block Bran"));
			assertEquals(drops, listed);
			assertEquals(drops, ScathaPet.branDrops(seed), "the same fight always drops the same");
		}
		assertTrue(bran > 800 && bran < 1200, "Bran in " + bran + " of 10000 fights");
	}
}
