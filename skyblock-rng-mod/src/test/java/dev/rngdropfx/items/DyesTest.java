package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DyesTest {
	@Test
	void plainDyesHaveTheirWikiColour() {
		Dyes.Dye jade = Dyes.find("Jade Dye");
		assertNotNull(jade);
		assertFalse(jade.animated());
		assertEquals(0x00A86B, jade.main());
		assertEquals("#00A86B", jade.hex());
		assertEquals(0x00A86B, jade.colorAt(12.3F));
		assertEquals("Legendary", jade.rarity());
		assertEquals(0x7FFFD4, Dyes.find("§6Aquamarine Dye").main());
		assertNotNull(Dyes.find("pearlescent dye"));
	}

	@Test
	void animatedDyesRunThroughTheirColours() {
		Dyes.Dye aurora = Dyes.find("Aurora Dye");
		assertNotNull(aurora);
		assertTrue(aurora.animated());
		assertTrue(aurora.colors().length >= 10, "Aurora has " + aurora.colors().length + " colours");
		assertEquals(aurora.main(), aurora.colorAt(0.0F));
		assertNotEquals(aurora.colorAt(0.0F), aurora.colorAt(1.6F));
		// The cycle comes back to where it started.
		assertEquals(aurora.colorAt(0.4F), aurora.colorAt(0.4F + 3.2F));
	}

	@Test
	void otherItemsAreNoDyes() {
		assertNull(Dyes.find("Judgement Core"));
		assertNull(Dyes.find(""));
		assertNull(Dyes.find(null));
		assertTrue(Dyes.count() >= 60, "only " + Dyes.count() + " dyes");
	}

	@Test
	void mixBlendsEachChannel() {
		assertEquals(0x808080, Dyes.mix(0x000000, 0xFFFFFF, 0.5F));
		assertEquals(0xFF0000, Dyes.mix(0xFF0000, 0x0000FF, 0.0F));
		assertEquals(0x0000FF, Dyes.mix(0xFF0000, 0x0000FF, 1.0F));
	}
}
