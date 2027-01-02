package dev.rngdropfx.config;

import java.util.Locale;

/** The language of the mod's own texts; see {@link RngConfig#language}. */
public enum ModLanguage {
	/** The language the game is set to. */
	GAME(null),
	GERMAN("de_de"),
	ENGLISH("en_us");

	private final String file;

	ModLanguage(String file) {
		this.file = file;
	}

	/** The name of its language file, or null for the game's language. */
	public String file() {
		return file;
	}

	public String translationKey() {
		return "rngdropfx.language." + name().toLowerCase(Locale.ROOT);
	}

	/** Lenient parser: accepts the constant name in any case. */
	public static ModLanguage parse(String value) {
		if (value != null) {
			for (ModLanguage language : values()) {
				if (language.name().equalsIgnoreCase(value.trim())) {
					return language;
				}
			}
		}
		return GAME;
	}
}
