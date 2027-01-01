package dev.rngdropfx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.rngdropfx.config.RngConfig;
import org.junit.jupiter.api.Test;

class UiFontTest {
	@Test
	void theMenuHasTheGamesLettersUnlessThePlayerWantsOthers() {
		assertEquals(UiFont.Look.PIXEL, UiFont.Look.parse(new RngConfig().menuFont));
		// The default of 7.1 to 7.3, in every settings file of those versions.
		assertEquals(UiFont.Look.PIXEL, UiFont.Look.parse("SMOOTH"));
		assertEquals(UiFont.Look.PIXEL, UiFont.Look.parse(null));
		assertEquals(UiFont.Look.MODERN, UiFont.Look.parse(UiFont.Look.MODERN.name()));
	}
}
