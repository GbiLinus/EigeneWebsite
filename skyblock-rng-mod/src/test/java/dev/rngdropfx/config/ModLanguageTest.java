package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import org.junit.jupiter.api.Test;

class ModLanguageTest {
	@Test
	void theModSpeaksTheLanguageOfTheGameUnlessToldOtherwise() {
		RngConfig config = new RngConfig();
		assertEquals(ModLanguage.GAME, ModLanguage.parse(config.language));
		assertNull(ModLanguage.GAME.file());
		assertFalse(config.phoenixSingularity, "the new Phoenix film waits until it is chosen");
	}

	@Test
	void unknownLanguagesFallBackToTheGame() {
		assertEquals(ModLanguage.ENGLISH, ModLanguage.parse(" english "));
		assertEquals(ModLanguage.GERMAN, ModLanguage.parse("GERMAN"));
		assertEquals(ModLanguage.GAME, ModLanguage.parse("KLINGON"));
		assertEquals(ModLanguage.GAME, ModLanguage.parse(null));
	}

	@Test
	void bothLanguagesComeWithTheMod() {
		Map<String, String> german = ModTexts.read(ModLanguage.GERMAN);
		Map<String, String> english = ModTexts.read(ModLanguage.ENGLISH);
		assertEquals(english.keySet(), german.keySet());
		assertEquals("Fishing", english.get("rngdropfx.menu.tab.fishing"));
		assertEquals("Angeln", german.get("rngdropfx.menu.tab.fishing"));
		assertNotEquals(english.get("rngdropfx.menu.language.tip"), german.get("rngdropfx.menu.language.tip"));
	}
}
