package dev.rngdropfx.hud;

import java.util.Locale;

/** The corner of the screen a HUD panel sits in. */
public enum HudCorner {
	TOP_LEFT(false, false),
	TOP_RIGHT(true, false),
	BOTTOM_LEFT(false, true),
	BOTTOM_RIGHT(true, true);

	private final boolean right;
	private final boolean bottom;

	HudCorner(boolean right, boolean bottom) {
		this.right = right;
		this.bottom = bottom;
	}

	public static HudCorner parse(String name, HudCorner fallback) {
		if (name != null) {
			for (HudCorner corner : values()) {
				if (corner.name().equalsIgnoreCase(name.trim())) {
					return corner;
				}
			}
		}
		return fallback;
	}

	/** Left edge of a panel {@code width} wide, {@code margin} away from the screen's side. */
	public int x(int screenWidth, int width, int margin) {
		return right ? screenWidth - width - margin : margin;
	}

	/** Top edge of a panel {@code height} high, {@code margin} away from the screen's top or bottom. */
	public int y(int screenHeight, int height, int margin) {
		return bottom ? screenHeight - height - margin : margin;
	}

	public boolean right() {
		return right;
	}

	public boolean bottom() {
		return bottom;
	}

	public String translationKey() {
		return "rngdropfx.hud.corner." + name().toLowerCase(Locale.ROOT);
	}
}
