package dev.rngdropfx.config;

import java.util.Locale;

/** How much of a totem's flight the dye animation has; see {@link RngConfig#dyeTotem}. */
public enum DyeTotem {
	/** The dye rises out of its splash. */
	OFF(0xFF8A8FA3),
	/** The dye flies at you like a totem going off: it spins, swells to three times its size and settles. */
	FLIGHT(0xFF7CFC3B),
	/** The flight, and Minecraft's own totem animation with the dye over the whole screen. */
	FULL(0xFFFFE94A);

	private final int color;

	DyeTotem(int color) {
		this.color = color;
	}

	public int color() {
		return color;
	}

	public String translationKey() {
		return "rngdropfx.menu.dye_totem." + name().toLowerCase(Locale.ROOT);
	}

	/** Reads a stored value; unknown values give the fallback. */
	public static DyeTotem parse(String value, DyeTotem fallback) {
		if (value == null) {
			return fallback;
		}
		try {
			return valueOf(value.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}
}
