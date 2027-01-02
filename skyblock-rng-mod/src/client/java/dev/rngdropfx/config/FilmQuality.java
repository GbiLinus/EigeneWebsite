package dev.rngdropfx.config;

import java.util.Locale;

/** How much of the film look the 3D scenes get; see {@link RngConfig#filmQuality}. */
public enum FilmQuality {
	/** Adjusts itself so the scenes stay between 45 and 60 frames per second. */
	AUTO(-1, 0xFF6FD3FF),
	/** Everything: motion blur with many pictures per frame, depth of field, glow. */
	HIGH(0, 0xFFFFD36A),
	/** Fewer pictures per frame for the motion blur, no blur in front of the lens. */
	MEDIUM(2, 0xFFB9E66D),
	/** No motion blur and no depth of field; glow and colour grade stay. */
	LOW(3, 0xFFB8B8C8);

	private final int level;
	private final int color;

	FilmQuality(int level, int color) {
		this.level = level;
		this.color = color;
	}

	/** The film stage's quality level this setting fixes, or -1 if it adjusts itself. */
	public int fixedLevel() {
		return level;
	}

	public int color() {
		return color;
	}

	public String translationKey() {
		return "rngdropfx.menu.film_quality." + name().toLowerCase(Locale.ROOT);
	}

	/** Reads a stored value; unknown values give the fallback. */
	public static FilmQuality parse(String value, FilmQuality fallback) {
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
