package dev.rngdropfx.config;

import java.util.Locale;

/** How a drop sounds; see {@link RngConfig#dropSound}. */
public enum DropSound {
	/** Crystal chimes rise, a short silence, then a bell chord with a low hit and a sparkling tail. */
	CRYSTAL(0xFF7FE7FF),
	/** The note-block jingles of the first versions. */
	CLASSIC(0xFFFFC857),
	/** Chiptune: fast runs and arpeggios on the bit note block. */
	ARCADE(0xFF7CFF6B),
	/** A drum roll, then harp, flute, bells and brass, ending on a cadence. */
	ORCHESTRA(0xFFFF8A65);

	private final int color;

	DropSound(int color) {
		this.color = color;
	}

	public int color() {
		return color;
	}

	public String translationKey() {
		return "rngdropfx.menu.drop_sound." + name().toLowerCase(Locale.ROOT);
	}

	/** Reads a stored value; unknown values give the fallback. */
	public static DropSound parse(String value, DropSound fallback) {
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
