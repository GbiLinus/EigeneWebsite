package dev.rngdropfx.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkinTintTest {
	@Test
	void turningTheHueKeepsTheRest() {
		assertEquals(0xFF00FF00, SkinTint.turned(0xFFFF0000, 1.0F / 3.0F));
		assertEquals(0x800000FF, SkinTint.turned(0x80FF0000, 2.0F / 3.0F));
		assertEquals(0xFF123456, SkinTint.turned(0xFF123456, 0.0F));
		assertEquals(0xFF777777, SkinTint.turned(0xFF777777, 0.3F));
		assertEquals(0x00FFFFFF, SkinTint.turned(0x00FFFFFF, 0.3F));
	}

	@Test
	void theAquamarineDyeIsNoLongerGreen() {
		// Colours of the head's skin: as much blue as green afterwards, and far less red.
		for (int color : new int[] {0xFF5AE9C2, 0xFF7FFFD4, 0xFF34B392}) {
			int now = SkinTint.turned(color, 24.0F / 360.0F);
			assertTrue((now & 255) >= (now >> 8 & 255) - 4, Integer.toHexString(now));
			assertTrue((now >> 16 & 255) < (now & 255));
		}
		int paint = Dyes.find("Aquamarine Dye").colorAt(0.0F);
		assertTrue((paint & 255) > (paint >> 8 & 255), "painted green: " + Integer.toHexString(paint));
		assertEquals("#7FFFD4", Dyes.find("Aquamarine Dye").hex());
	}
}
