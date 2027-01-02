package dev.rngdropfx.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WarmUpTest {
	@Test
	void namesOfTheClassesInTheJar() {
		assertEquals("dev.rngdropfx.gui.Rows$SettingRow", WarmUp.className("dev/rngdropfx/gui/Rows$SettingRow.class"));
		// In a folder on Windows, as in the workshop.
		assertEquals("dev.rngdropfx.RngDropFxClient", WarmUp.className("dev\\rngdropfx\\RngDropFxClient.class"));
	}
}
