package dev.rngdropfx.config;

import java.util.Locale;

/** Which of the three films plays for a Voidgloom drop; see {@link RngConfig#voidgloomStyle}. */
public enum VoidgloomStyle {
	/** The fight as an anime: painted sky, ink lines, cut-ins, impact frames and one stroke that cuts the picture. */
	ANIME(0xFFFF4FD8),
	/** The same duel as a film: moonlight, haze, a lens with depth of field, smoke and fire instead of ink. */
	CINEMA(0xFF8FB4FF),
	/** The film of the earlier versions, shot like with a real camera. */
	CLASSIC(0xFFC64DFF);

	private final int color;

	VoidgloomStyle(int color) {
		this.color = color;
	}

	public int color() {
		return color;
	}

	public String translationKey() {
		return "rngdropfx.menu.voidgloom_style." + name().toLowerCase(Locale.ROOT);
	}

	/** Reads a stored value; unknown values give the fallback. */
	public static VoidgloomStyle parse(String value, VoidgloomStyle fallback) {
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
