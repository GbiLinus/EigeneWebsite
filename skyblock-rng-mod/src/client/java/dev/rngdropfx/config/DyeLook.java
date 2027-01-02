package dev.rngdropfx.config;

import java.util.Locale;

/** How a dye itself is shown in the animations; see {@link RngConfig#dyeLook}. */
public enum DyeLook {
	/** Its own head from SkyBlock as a turning 3D cube, with paint orbiting it and dripping from it. */
	HEAD(0xFFFFC857),
	/** A round glass flask filled with its colour, sloshing and bubbling. */
	FLASK(0xFF7FE7FF);

	private final int color;

	DyeLook(int color) {
		this.color = color;
	}

	public int color() {
		return color;
	}

	public String translationKey() {
		return "rngdropfx.menu.dye_look." + name().toLowerCase(Locale.ROOT);
	}

	/** Reads a stored value; unknown values give the fallback. */
	public static DyeLook parse(String value, DyeLook fallback) {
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
