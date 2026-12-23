package dev.rngdropfx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.config.RngConfig;
import org.junit.jupiter.api.Test;

class OwnCursorTest {
	@Test
	void thePointerIsNeitherTinyNorHuge() {
		assertEquals(0.9F, OwnCursor.size(480), 1.0E-3F);
		assertEquals(0.9F, OwnCursor.size(1080), 1.0E-3F);
		assertEquals(1.8F, OwnCursor.size(2160), 1.0E-3F);
		assertEquals(2.2F, OwnCursor.size(4320), 1.0E-3F);
	}

	@Test
	void itIsOnFromTheStart() {
		assertTrue(new RngConfig().ownCursor, "who cannot see the pointer cannot switch it on");
	}
}
