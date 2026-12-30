package dev.rngdropfx.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropDetector;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;

class GroundLootTest {
	private static final DropEvent SWORD = DropDetector.dragonOnGround("Aspect of the Dragons", 0xFFAA00);
	private final GroundLoot loot = new GroundLoot();

	private static GroundLoot.Thing thing(int id, String key, DropEvent drop) {
		return new GroundLoot.Thing(id, key, key.startsWith("#"), drop, id, 64, 0, false, false, false);
	}

	@Test
	void everythingOfOneMomentIsOneBatch() {
		assertEquals(GroundLoot.Verdict.BOXED, loot.appeared(thing(1, "Fragment", null), 1000, true));
		assertEquals(List.of(), loot.look(1500, false));
		assertEquals(GroundLoot.Verdict.BOXED, loot.appeared(thing(2, "#2", SWORD), 1500, true));
		assertEquals(List.of(), loot.look(2000, false));
		assertEquals(List.of(new GroundLoot.Drop(SWORD, false)), loot.look(2300, false));
		assertEquals(List.of(), loot.look(2350, true));
		assertTrue(loot.isShut(1));
		assertTrue(loot.isShut(2));
		// The film runs: both stay shut. Then both open, and are gone after that.
		loot.look(12_000, true);
		assertTrue(loot.isShut(1));
		loot.look(12_050, false);
		assertEquals(2, loot.openedAt(12_050).size());
		assertFalse(loot.isShut(1));
		assertEquals(0.5F, loot.opening(2, 12_050 + GroundLoot.OPENS / 2), 0.01F);
		loot.look(12_050 + GroundLoot.OPENS, false);
		assertTrue(loot.isEmpty());
		assertEquals(GroundLoot.Verdict.SEEN_BEFORE, loot.appeared(thing(2, "#2", SWORD), 13_000, true));
	}

	@Test
	void aSteadyStreamDoesNotHoldTheAnimationBack() {
		List<GroundLoot.Drop> drops = List.of();
		long now = 0;
		loot.appeared(thing(1, "#1", SWORD), now, false);
		for (int id = 2; drops.isEmpty() && now < 10_000; id++) {
			now += 100;
			loot.appeared(thing(id, "Fragment " + id, null), now, true);
			drops = loot.look(now, false);
		}
		assertEquals(1, drops.size());
		assertEquals(GroundLoot.LONGEST_BATCH, now);
	}

	@Test
	void whatIsNoLootGetsNoBox() {
		assertEquals(GroundLoot.Verdict.NO_DROP, loot.appeared(thing(1, "Dirt", null), 0, false));
		assertEquals(GroundLoot.Verdict.THROWN, loot.appeared(new GroundLoot.Thing(2, "#2", true, SWORD, 0, 0, 0, true, false, false), 0, true));
		assertEquals(GroundLoot.Verdict.OWNED, loot.appeared(new GroundLoot.Thing(3, "#3", true, SWORD, 0, 0, 0, false, true, false), 0, true));
		assertTrue(loot.isEmpty());
	}

	@Test
	void theSameItemIsCelebratedOnce() {
		loot.appeared(thing(1, "#own", SWORD), 0, false);
		// The same number under another entity: you went away and came back.
		assertEquals(GroundLoot.Verdict.SEEN_BEFORE, loot.appeared(thing(50, "#own", SWORD), 20_000, false));
		// Without a number the place decides, and whether the first one is still there.
		loot.appeared(thing(100, "Dragon Claw", SWORD), 20_000, false);
		assertEquals(GroundLoot.Verdict.BOXED, loot.appeared(thing(101, "Dragon Claw", SWORD), 20_100, false));
		for (long now = 20_100; now < 24_000; now += 50) {
			loot.look(now, false);
		}
		assertTrue(loot.isEmpty());
		assertEquals(GroundLoot.Verdict.SEEN_BEFORE, loot.appeared(thing(102, "Dragon Claw", SWORD), 24_000, false));
		assertEquals(GroundLoot.Verdict.BOXED, loot.appeared(thing(200, "Dragon Claw", SWORD), 24_000, false));
	}

	@Test
	void aNameTagTellsWhatIsInside() {
		loot.appeared(thing(1, "Leather Tunic", null), 0, true);
		assertTrue(loot.isUnnamed(1));
		loot.named(1, SWORD);
		assertFalse(loot.isUnnamed(1));
		assertEquals(List.of(new GroundLoot.Drop(SWORD, false)), loot.look(900, false));
	}

	@Test
	void noBoxStaysShutForEver() {
		loot.appeared(thing(1, "#1", SWORD), 0, false);
		loot.look(1000, true);
		loot.look(GroundLoot.LONGEST_SHUT - 1, true);
		assertTrue(loot.isShut(1));
		loot.look(GroundLoot.LONGEST_SHUT, true);
		assertFalse(loot.isShut(1));
	}

	@Test
	void onlyDropsOfTheAreaCount() {
		DropEvent core = DropDetector.onGround("Tier Boost Core", 0xFFAA00, false, false, DropCategory.END, null);
		assertEquals(DropCategory.END, core.category());
		assertEquals(DropTier.CRAZY_RARE, core.tier());
		assertNull(DropDetector.onGround("Tier Boost Core", 0xFFAA00, false, false, DropCategory.MINING, null));
		// Dragon loot outside of a fight is somebody's own.
		assertNull(DropDetector.onGround("Aspect of the Dragons", 0xFFAA00, false, false, DropCategory.END, null));
		assertNull(DropDetector.onGround("Cobblestone", 0xFFFFFF, false, false, DropCategory.MINING, null));
		assertEquals(DropCategory.SLAYER_REVENANT,
				DropDetector.onGround("Scythe Blade", 0xFFAA00, false, false, DropCategory.GENERAL, DropCategory.SLAYER_REVENANT).category());
		// A pet somebody has levelled is none that dropped.
		assertNull(DropDetector.onGround("Enderman", 0xFFAA00, true, false, DropCategory.END, null));
		assertEquals(DropCategory.PETS, DropDetector.onGround("Enderman", 0xFFAA00, true, true, DropCategory.END, null).category());
	}

	@Test
	void booksAreNamedLikeInTheDropList() {
		assertEquals("Enchanted Book (Power VII)", LootBoxes.bookName("power", 7));
		assertEquals("Enchanted Book (Chimera I)", LootBoxes.bookName("ultimate_chimera", 1));
		assertEquals("Enchanted Book (Bane Of Arthropods VI)", LootBoxes.bookName("bane_of_arthropods", 6));
	}

	@Test
	void theBoxPopsUpToItsSize() {
		assertEquals(0.0F, LootBoxRenderer.pop(0.0F), 0.001F);
		assertTrue(LootBoxRenderer.pop(0.7F) > 1.0F);
		assertEquals(1.0F, LootBoxRenderer.pop(1.0F), 0.001F);
	}
}
