package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class CreatureIconsTest {
	@Test
	void goblinsHaveTheirOwnHeads() {
		SkyblockItem golden = CreatureIcons.find("Golden Goblin");
		assertNotNull(golden);
		assertEquals("SKULL_ITEM", golden.material());
		assertEquals(3, golden.durability());
		String skin = new String(Base64.getDecoder().decode(golden.skin()), StandardCharsets.UTF_8);
		assertTrue(skin.contains("textures.minecraft.net/texture/29d9fbe74cbd9ebeda4d571a4176c66e298ec409dc10510f6ddf1496f48840b1"));
		SkyblockItem diamond = CreatureIcons.find("§bDiamond Goblin");
		assertNotNull(diamond);
		assertTrue(new String(Base64.getDecoder().decode(diamond.skin()), StandardCharsets.UTF_8).contains("81d2116827a41a71"));
	}

	@Test
	void otherSpawns() {
		assertEquals("MINOS_INQUISITOR_MONSTER", CreatureIcons.find("Exalted Minos Inquisitor").id());
		assertEquals("MINOS_INQUISITOR_MONSTER", CreatureIcons.find("Minos Inquisitor").id());
		SkyblockItem vanquisher = CreatureIcons.find("Vanquisher");
		assertEquals(1, vanquisher.durability());
		assertEquals("", vanquisher.skin());
		assertEquals("ENDER_CHEST", CreatureIcons.find("Special Zealot").material());
		assertNull(CreatureIcons.find("Goblin Egg"));
		assertNull(CreatureIcons.find("Judgement Core"));
	}
}
