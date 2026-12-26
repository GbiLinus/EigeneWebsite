package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WikiTikiTest {
	@Test
	void theTowerRowsAreTheFourDrops() {
		assertEquals(4, WikiTiki.rows());
		assertEquals(1, WikiTiki.level("Bobbin' Scriptures"));
		assertEquals(1, WikiTiki.level("Bobbin’ Scriptures"));
		assertEquals(1, WikiTiki.level("bobbin scriptures"));
		assertEquals(2, WikiTiki.level("Troubled Bubble"));
		assertEquals(3, WikiTiki.level(" Tiki Mask "));
		assertEquals(4, WikiTiki.level("Aquamarine Dye"));
		assertEquals(2, WikiTiki.level("Troubled Bubble x2"));
	}

	@Test
	void otherDropsPlayNoTower() {
		assertEquals(0, WikiTiki.level("Enchanted Clay Block"));
		assertEquals(0, WikiTiki.level("Enchanted Cooked Cod"));
		assertEquals(0, WikiTiki.level("Tiki Mask Skin"));
		assertEquals(0, WikiTiki.level(""));
		assertEquals(0, WikiTiki.level(null));
	}
}
