package dev.rngdropfx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.OptionalInt;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ThemeTest {
	@Test
	void parsesHexCodes() {
		assertEquals(OptionalInt.of(0x6482D2), Theme.parseHex("#6482D2"));
		assertEquals(OptionalInt.of(0x6482D2), Theme.parseHex("6482d2"));
		assertEquals(OptionalInt.of(0x6482D2), Theme.parseHex("  0x6482D2 "));
		assertEquals(OptionalInt.of(0xFFAA00), Theme.parseHex("#fa0"));
		assertEquals(OptionalInt.empty(), Theme.parseHex(""));
		assertEquals(OptionalInt.empty(), Theme.parseHex(null));
		assertEquals(OptionalInt.empty(), Theme.parseHex("#12345"));
		assertEquals(OptionalInt.empty(), Theme.parseHex("#GGGGGG"));
		assertEquals("#6482D2", Theme.toHex(0x6482D2));
		assertEquals("#00000A", Theme.toHex(0xFF00000A));
	}

	@Test
	void hsvRoundTripKeepsColours() {
		for (int rgb : new int[] {0x6482D2, 0xE07A9B, 0x5FBF8F, 0xFFFFFF, 0x000000, 0xFF0000, 0x00FF00, 0x0000FF, 0x123456}) {
			float[] hsv = Theme.toHsv(rgb);
			int back = Theme.hsv(hsv[0], hsv[1], hsv[2]);
			assertTrue(channelDistance(rgb, back) <= 1, () -> Theme.toHex(rgb) + " came back as " + Theme.toHex(back));
		}
		assertEquals(0xFF0000, Theme.hsv(1.0F, 1.0F, 1.0F), "hue 1.0 wraps around to red");
	}

	@Test
	void derivedShadesMatchTheDefaultDesign() {
		Theme.Palette palette = Theme.derive(Theme.DEFAULT_ACCENT);
		assertEquals(0x6482D2, palette.accent());
		// The hand-picked shades of the default design: strong #3F64D0, text #ADC1FF.
		assertTrue(channelDistance(palette.strong(), 0x3F64D0) <= 24, () -> "strong was " + Theme.toHex(palette.strong()));
		assertTrue(channelDistance(palette.text(), 0xADC1FF) <= 24, () -> "text was " + Theme.toHex(palette.text()));
	}

	@Test
	void everyAccentStaysReadable() {
		for (int rgb = 0; rgb <= 0xFFFFFF; rgb += 0x0F0F0F) {
			Theme.Palette palette = Theme.derive(rgb);
			// Selected text must be lighter than the panels, and white must be readable on the strong shade.
			assertTrue(luminance(palette.text()) >= 0.55, Theme.toHex(rgb));
			assertTrue(luminance(palette.strong()) <= 0.52, Theme.toHex(rgb));
		}
	}

	@Test
	void presetsAreDistinctAndFindable() {
		Set<Integer> colours = new HashSet<>();
		Set<String> ids = new HashSet<>();
		for (int i = 0; i < Theme.PRESETS.size(); i++) {
			Theme.Preset preset = Theme.PRESETS.get(i);
			assertTrue(colours.add(preset.rgb()), "duplicate colour " + preset.id());
			assertTrue(ids.add(preset.id()), "duplicate id " + preset.id());
			assertEquals(i, Theme.presetIndex(preset.rgb()));
		}
		assertEquals(0, Theme.presetIndex(Theme.DEFAULT_ACCENT));
		assertEquals(-1, Theme.presetIndex(0x010203));
	}

	@Test
	void mixAndAlpha() {
		assertEquals(0x000000, Theme.mix(0x000000, 0xFFFFFF, 0.0F));
		assertEquals(0xFFFFFF, Theme.mix(0x000000, 0xFFFFFF, 1.0F));
		assertEquals(0x808080, Theme.mix(0x000000, 0xFFFFFF, 0.5F));
		assertEquals(0xFF6482D2, Theme.argb(1.0F, 0x6482D2));
		assertEquals(0x006482D2, Theme.argb(-1.0F, 0x6482D2));
	}

	private static int channelDistance(int a, int b) {
		int dr = Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
		int dg = Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF));
		int db = Math.abs((a & 0xFF) - (b & 0xFF));
		return Math.max(dr, Math.max(dg, db));
	}

	private static double luminance(int rgb) {
		return (0.2126 * ((rgb >> 16) & 0xFF) + 0.7152 * ((rgb >> 8) & 0xFF) + 0.0722 * (rgb & 0xFF)) / 255.0;
	}
}
