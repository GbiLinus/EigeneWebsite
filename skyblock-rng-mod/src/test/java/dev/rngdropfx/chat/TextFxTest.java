package dev.rngdropfx.chat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import dev.rngdropfx.ui.Theme;
import org.junit.jupiter.api.Test;

class TextFxTest {
	private static final int[] BLUE = {0x2040C0};

	private static TextFx.Letter letter(TextFx.Effect effect, TextFx.Motion motion, int index) {
		return new TextFx.Letter(new TextLook(BLUE, effect, motion, 1.0F, false, false, false), index, 10, 0);
	}

	@Test
	void everyEffectChangesTheColourWithTheTime() {
		for (TextFx.Effect effect : TextFx.Effect.values()) {
			Set<Integer> seen = new HashSet<>();
			for (int i = 0; i < 200; i++) {
				seen.add(TextFx.color(letter(effect, TextFx.Motion.NONE, 3), i * 0.05F));
			}
			if (effect == TextFx.Effect.NONE) {
				assertEquals(Set.of(BLUE[0]), seen);
			} else {
				assertTrue(seen.size() > 10, effect + " has " + seen.size() + " colours");
			}
		}
	}

	@Test
	void colourEffectsNeverJumpExceptTheFlash() {
		for (TextFx.Effect effect : new TextFx.Effect[] {TextFx.Effect.WAVE, TextFx.Effect.PULSE, TextFx.Effect.CHROMA, TextFx.Effect.SHINE, TextFx.Effect.SPARKLE}) {
			for (int i = 0; i < 3000; i++) {
				int a = TextFx.color(letter(effect, TextFx.Motion.NONE, 4), i * 0.004F);
				int b = TextFx.color(letter(effect, TextFx.Motion.NONE, 4), (i + 1) * 0.004F);
				for (int shift = 0; shift <= 16; shift += 8) {
					int step = Math.abs((a >> shift & 255) - (b >> shift & 255));
					assertTrue(step < 24, effect + " jumps by " + step + " at " + i);
				}
			}
		}
	}

	@Test
	void thePulseTurnsTheWholeTextDarkAndBright() {
		float dark = 1.0F;
		float bright = 0.0F;
		for (int i = 0; i < 100; i++) {
			int color = TextFx.color(letter(TextFx.Effect.PULSE, TextFx.Motion.NONE, 0), i * 0.02F);
			assertEquals(color, TextFx.color(letter(TextFx.Effect.PULSE, TextFx.Motion.NONE, 9), i * 0.02F));
			dark = Math.min(dark, Theme.luminance(color));
			bright = Math.max(bright, Theme.luminance(color));
		}
		assertTrue(bright > dark * 2.0F, dark + " to " + bright);
	}

	@Test
	void motionsStaySmallSoTextStaysReadable() {
		for (TextFx.Motion motion : TextFx.Motion.values()) {
			boolean moved = false;
			for (int i = 0; i < 2000; i++) {
				TextFx.Letter letter = letter(TextFx.Effect.NONE, motion, i % 10);
				float s = i * 0.017F;
				assertTrue(Math.abs(TextFx.shiftX(letter, s)) <= 2.0F && Math.abs(TextFx.shiftY(letter, s)) <= 3.0F, motion + " goes too far");
				float scale = TextFx.scale(letter, s);
				assertTrue(scale >= 1.0F && scale < 1.3F, motion + " " + scale);
				moved |= TextFx.shiftX(letter, s) != 0.0F || TextFx.shiftY(letter, s) != 0.0F || scale > 1.01F;
			}
			assertEquals(motion != TextFx.Motion.NONE, moved, motion.name());
		}
	}

	@Test
	void withoutSpeedEverythingStandsStill() {
		for (TextFx.Effect effect : TextFx.Effect.values()) {
			TextLook look = new TextLook(BLUE, effect, TextFx.Motion.WAVY, 0.0F, false, false, false);
			TextFx.Letter letter = new TextFx.Letter(look, 2, 10, 0);
			assertEquals(TextFx.color(letter, 0.0F), TextFx.color(letter, 7.3F));
			assertEquals(TextFx.shiftY(letter, 0.0F), TextFx.shiftY(letter, 7.3F));
		}
	}

	@Test
	void coloursAreReadAndWrittenTheSame() {
		assertArrayEquals(new int[] {0xFF0000, 0x00FF00}, TextLook.parse("#FF0000 #00FF00"));
		assertArrayEquals(new int[] {0xFFFFFF}, TextLook.parse("nonsense"));
		assertEquals(5, TextLook.parse("#111111 #222222 #333333 #444444 #555555 #666666").length);
		assertNull(TextLook.parse("rainbow"));
		assertEquals("#FF0000 #00FF00", TextLook.write(TextLook.parse("#ff0000, #0f0")));
		assertEquals(TextLook.RAINBOW, TextLook.write(null));
	}

	@Test
	void aLookIsMadeAnewOnlyWhenASettingChanges() {
		LookSettings settings = new LookSettings(true, "#FF0000", TextFx.Effect.PULSE);
		TextLook first = settings.look();
		assertSame(first, settings.look());
		settings.motion = "glitch";
		assertNotSame(first, settings.look());
		assertEquals(TextFx.Motion.GLITCH, settings.look().motion());
		settings.colors = "#00FF00";
		assertNotEquals(first, settings.look());
		settings.speed = Float.NaN;
		settings.effect = null;
		settings.repair();
		assertEquals(1.0F, settings.speed);
		assertEquals("NONE", settings.effect);
	}
}
