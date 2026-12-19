package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HeadIconsTest {
	@Test
	void dyesAndPetsAreBundled() {
		assertTrue(HeadIcons.size() > 150, "pets and dyes: " + HeadIcons.size());
	}

	@Test
	void dyesHaveTheirHead() {
		SkyblockItem jade = HeadIcons.find("§2Jade Dye");
		assertNotNull(jade);
		assertEquals("DYE_JADE", jade.id());
		assertEquals("SKULL_ITEM", jade.material());
		assertEquals(3, jade.durability());
		assertEquals("8b215ff671f111e98d17a473fda8e5e9d0425ccd6e79426654ccb55f3f0cc652", HeadIcons.skinHash(jade.skin()));
		assertEquals("DYE_NECRON", HeadIcons.find("Necron Dye").id());
	}

	@Test
	void petsInEveryForm() {
		assertEquals("PET_SCATHA", HeadIcons.find("Scatha Pet").id());
		assertEquals("PET_SCATHA", HeadIcons.find("[Lvl 1] Scatha").id());
		assertEquals("PET_SCATHA", HeadIcons.find("Lvl 1] Scatha").id());
		assertEquals("PET_ENDER_DRAGON", HeadIcons.find("Legendary Ender Dragon").id());
		assertEquals("PET_PHOENIX", HeadIcons.find("Phoenix Pet").id());
		assertEquals("PET_BABY_YETI", HeadIcons.find("Baby Yeti").id());
		assertEquals("PET_MEGALODON", HeadIcons.find("§6Megalodon").id());
	}

	@Test
	void otherItemsAreNoHeads() {
		assertNull(HeadIcons.find("Divan's Alloy"));
		assertNull(HeadIcons.find(""));
		assertNull(HeadIcons.find(null));
	}

	@Test
	void skinHashOfBrokenDataIsEmpty() {
		assertEquals("", HeadIcons.skinHash(""));
		assertEquals("", HeadIcons.skinHash("not base64!"));
		assertEquals("", HeadIcons.skinHash(null));
	}
}
