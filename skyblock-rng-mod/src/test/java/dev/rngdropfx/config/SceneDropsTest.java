package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import org.junit.jupiter.api.Test;

class SceneDropsTest {
	private static DropEvent drop(String name, DropTier tier, DropCategory category, int color) {
		return new DropEvent(tier, category, "RNG DROP!", name, color, "", "RNG DROP! " + name);
	}

	private static SceneDrops.Drop named(AnimationKind kind, String name) {
		for (SceneDrops.Drop drop : SceneDrops.of(kind)) {
			if (drop.name().equals(name)) {
				return drop;
			}
		}
		throw new AssertionError(kind + " does not list " + name + ": " + SceneDrops.of(kind));
	}

	@Test
	void theScenesWithDropsListThemAndTheOthersDoNot() {
		for (AnimationKind kind : List.of(AnimationKind.CRASH, AnimationKind.SLOTS, AnimationKind.VOIDGLOOM,
				AnimationKind.REVENANT, AnimationKind.TARANTULA, AnimationKind.INFERNO, AnimationKind.TIKI)) {
			assertTrue(SceneDrops.hasList(kind), kind.name());
			Set<String> keys = new HashSet<>();
			for (SceneDrops.Drop drop : SceneDrops.of(kind)) {
				assertTrue(keys.add(drop.key()), kind + " lists " + drop.key() + " twice");
				assertFalse(drop.name().isBlank(), kind.name());
			}
		}
		assertFalse(SceneDrops.hasList(AnimationKind.BANNER));
		assertFalse(SceneDrops.hasList(AnimationKind.PLINKO));
		assertEquals(DragonLoot.Kind.values().length, SceneDrops.of(AnimationKind.CRASH).size());
		assertEquals(4, SceneDrops.of(AnimationKind.TIKI).size());
	}

	@Test
	void namesReadLikeTheGame() {
		named(AnimationKind.SLOTS, "Necron's Handle");
		named(AnimationKind.SLOTS, "Giant's Sword");
		named(AnimationKind.REVENANT, "Shredded Sinew");
		named(AnimationKind.REVENANT, "Smite VI");
		named(AnimationKind.TARANTULA, "Digested Mosquito");
		named(AnimationKind.TARANTULA, "Bane of Arthropods VI");
		named(AnimationKind.INFERNO, "High Class Archfiend Dice");
		named(AnimationKind.INFERNO, "Wilson's Engineering Plans");
		named(AnimationKind.VOIDGLOOM, "Judgement Core");
		named(AnimationKind.CRASH, "Ender Dragon (Legendary)");
		named(AnimationKind.CRASH, "Ender Dragon (Epic)");
		named(AnimationKind.TIKI, "Bobbin' Scriptures");
	}

	@Test
	void aDropFindsItsEntry() {
		SceneDrops.Drop heart = SceneDrops.find(AnimationKind.REVENANT,
				drop("Warden Heart", DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_REVENANT, 0xFFAA00));
		assertNotNull(heart);
		assertEquals("warden heart", heart.key());

		SceneDrops.Drop pet = SceneDrops.find(AnimationKind.CRASH,
				drop("Ender Dragon", DropTier.RNGESUS_INCARNATE, DropCategory.END, 0xFFAA00));
		assertNotNull(pet);
		assertEquals(DragonLoot.Kind.PET_LEGENDARY.id(), pet.key());

		SceneDrops.Drop mask = SceneDrops.find(AnimationKind.TIKI,
				drop("Tiki Mask", DropTier.PRAY_RNGESUS, DropCategory.FISHING, 0xFFAA00));
		assertNotNull(mask);
		assertEquals("Tiki Mask", mask.name());
	}

	@Test
	void unknownDropsFindNothing() {
		assertNull(SceneDrops.find(AnimationKind.REVENANT,
				drop("Some New Item", DropTier.PRAY_RNGESUS, DropCategory.SLAYER_REVENANT, 0xFFAA00)));
		assertNull(SceneDrops.find(AnimationKind.CRASH,
				drop("Some New Item", DropTier.PRAY_RNGESUS, DropCategory.END, 0xFFAA00)));
		assertNull(SceneDrops.find(AnimationKind.BANNER,
				drop("Warden Heart", DropTier.PRAY_RNGESUS, DropCategory.SLAYER_REVENANT, 0xFFAA00)));
	}

	@Test
	void theCocoonHoldsTheBiggerDrops() {
		RngConfig config = new RngConfig();
		assertTrue(config.sceneDropOn(AnimationKind.TARANTULA, named(AnimationKind.TARANTULA, "Primordial Eye")));
		assertTrue(config.sceneDropOn(AnimationKind.TARANTULA, named(AnimationKind.TARANTULA, "Fly Swatter")));
		assertFalse(config.sceneDropOn(AnimationKind.TARANTULA, named(AnimationKind.TARANTULA, "Toxic Arrow Poison")));
	}

	@Test
	void theDiceRollForTheBiggerDrops() {
		RngConfig config = new RngConfig();
		assertTrue(config.sceneDropOn(AnimationKind.INFERNO, named(AnimationKind.INFERNO, "Flame Dye")));
		assertTrue(config.sceneDropOn(AnimationKind.INFERNO, named(AnimationKind.INFERNO, "High Class Archfiend Dice")));
		assertFalse(config.sceneDropOn(AnimationKind.INFERNO, named(AnimationKind.INFERNO, "Archfiend Dice")));
		config.infernoMinTier = "VERY_RARE";
		assertTrue(config.sceneDropOn(AnimationKind.INFERNO, named(AnimationKind.INFERNO, "Archfiend Dice")));
	}

	@Test
	void switchesFollowTheTierRuleUntilYouFlipThem() {
		RngConfig config = new RngConfig();
		SceneDrops.Drop flesh = named(AnimationKind.REVENANT, "Foul Flesh");
		SceneDrops.Drop heart = named(AnimationKind.REVENANT, "Warden Heart");
		assertFalse(config.sceneDropOn(AnimationKind.REVENANT, flesh), "rare is below the Very Rare default");
		assertTrue(config.sceneDropOn(AnimationKind.REVENANT, heart));

		config.setSceneDrop(AnimationKind.REVENANT, flesh.key(), true);
		config.setSceneDrop(AnimationKind.REVENANT, heart.key(), false);
		assertTrue(config.sceneDropOn(AnimationKind.REVENANT, flesh));
		assertFalse(config.sceneDropOn(AnimationKind.REVENANT, heart));
		assertTrue(config.sceneDropOn(AnimationKind.SLOTS, named(AnimationKind.SLOTS, "Necron's Handle")),
				"a switch only changes its own scene");

		config.revenantMinTier = DropTier.RNGESUS_INCARNATE.name();
		assertTrue(config.sceneDropOn(AnimationKind.REVENANT, flesh), "a flipped switch ignores the tier rule");
	}

	@Test
	void theCrashRuleUsesTheMultiplier() {
		RngConfig config = new RngConfig();
		SceneDrops.Drop scroll = named(AnimationKind.CRASH, "Travel Scroll to Dragon's Nest");
		SceneDrops.Drop dye = named(AnimationKind.CRASH, "Pearlescent Dye");
		assertEquals(config.sceneDropByTier(AnimationKind.CRASH, scroll),
				scroll.multiplier() >= config.dragonCrashMinValue());
		assertTrue(config.sceneDropOn(AnimationKind.CRASH, dye));
	}

	@Test
	void aBrokenMapIsRepaired() {
		RngConfig config = new RngConfig();
		config.sceneDrops = null;
		SceneDrops.Drop heart = named(AnimationKind.REVENANT, "Warden Heart");
		assertTrue(config.sceneDropOn(AnimationKind.REVENANT, heart));
		config.setSceneDrop(AnimationKind.REVENANT, heart.key(), false);
		assertFalse(config.sceneDropOn(AnimationKind.REVENANT, heart));
	}
}
