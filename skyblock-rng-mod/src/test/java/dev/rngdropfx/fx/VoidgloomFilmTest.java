package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.SceneDrops;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.ItemDatabase;
import org.junit.jupiter.api.Test;

class VoidgloomFilmTest {
	@Test
	void theFourGreatDropsCutToBlack() {
		assertTrue(VoidgloomAnimation.isGreatDrop("Judgement Core"));
		assertTrue(VoidgloomAnimation.isGreatDrop("Byzantium Dye"));
		assertTrue(VoidgloomAnimation.isGreatDrop("Exceedingly Rare Ender Artifact Upgrade"));
		assertTrue(VoidgloomAnimation.isGreatDrop("Exceedingly Rare Ender Artifact Upgrader"));
		assertTrue(VoidgloomAnimation.isGreatDrop("Void Conqueror Enderman Skin"));
	}

	@Test
	void ordinaryDropsDoNot() {
		assertFalse(VoidgloomAnimation.isGreatDrop("Pocket Espresso Machine"));
		assertFalse(VoidgloomAnimation.isGreatDrop("Ender Slayer VII"));
		assertFalse(VoidgloomAnimation.isGreatDrop("Null Atom"));
		assertFalse(VoidgloomAnimation.isGreatDrop("Pearlescent Dye"));
	}

	@Test
	void theByzantiumDyeIsAVoidglooomDrop() {
		ItemDatabase.Entry entry = ItemDatabase.find("Byzantium Dye");
		assertNotNull(entry);
		assertEquals(DropCategory.SLAYER_VOIDGLOOM, entry.category());
		boolean listed = SceneDrops.of(AnimationKind.VOIDGLOOM).stream().anyMatch(drop -> drop.name().equals("Byzantium Dye"));
		assertTrue(listed, "the menu lists the Byzantium Dye for the Voidgloom film");
		assertTrue(SceneDrops.of(AnimationKind.VOIDGLOOM).stream().anyMatch(drop -> drop.name().equals("Exceedingly Rare Ender Artifact Upgrade")));
	}
}
