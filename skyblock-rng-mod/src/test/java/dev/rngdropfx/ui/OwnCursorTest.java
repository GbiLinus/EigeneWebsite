package dev.rngdropfx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rngdropfx.config.RngConfig;
import org.junit.jupiter.api.Test;

class OwnCursorTest {
	@Test
	void thePointerIsSmallButNeverTiny() {
		assertEquals(12, PointerShape.heightFor(480));
		assertEquals(13, PointerShape.heightFor(1080));
		assertEquals(26, PointerShape.heightFor(2160));
		assertEquals(30, PointerShape.heightFor(4320));
	}

	@Test
	void theArrowIsWhiteWithADarkRimAndEndsAtItsTip() {
		for (int height : new int[] {12, 13, 17, 26, 30}) {
			PointerShape shape = new PointerShape(height);
			int middle = pixel(shape, shape.tip + height / 6, shape.tip + height / 2);
			assertEquals(0xFFFFFFFF, middle, "the middle of the arrow at " + height);
			assertTrue(pixel(shape, shape.tip - 1, shape.tip + height / 2) >>> 24 > 200, "there is no rim at " + height);
			assertTrue((pixel(shape, shape.tip - 1, shape.tip + height / 2) & 0xFF) < 90, "the rim is not dark at " + height);
			assertEquals(0, pixel(shape, shape.size - 1, 0), "something is beside the arrow at " + height);
			assertEquals(0, pixel(shape, 0, 0), "the rim sticks out over the tip at " + height);
			assertEquals(0, pixel(shape, shape.size - 1, shape.size - 1), "something is below the arrow at " + height);
		}
	}

	@Test
	void itIsOnFromTheStart() {
		assertTrue(new RngConfig().ownCursor, "who cannot see the pointer cannot switch it on");
	}

	private static int pixel(PointerShape shape, int x, int y) {
		return shape.argb[y * shape.size + x];
	}
}
