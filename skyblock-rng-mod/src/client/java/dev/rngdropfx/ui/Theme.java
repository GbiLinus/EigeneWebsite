package dev.rngdropfx.ui;

import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

import dev.rngdropfx.config.RngConfig;

/**
 * Colours of the menu and the HUD panels: a dark navy base, thin outlines and one accent colour
 * that the player can change. All colours are RGB without alpha.
 *
 * <p>The accent-dependent colours are derived in HSV space, so every accent gets a darker
 * "strong" shade for primary buttons and a light shade for selected text.
 */
public final class Theme {
	private Theme() {
	}

	// ----- Fixed base colours -----

	/** Deepest background, behind everything. */
	public static final int BG_DEEP = 0x05070D;
	/** Page background. */
	public static final int BG = 0x0A0E1A;
	/** Panels and windows. */
	public static final int PANEL = 0x0F1523;
	/** Cards and tiles on a panel. */
	public static final int TILE = 0x141B2E;
	/** Hovered or selected tiles. */
	public static final int HOVER = 0x1A2438;

	public static final int LINE = 0x1E2841;
	public static final int LINE_STRONG = 0x2B3858;
	public static final int LINE_HOVER = 0x3A4663;

	public static final int TEXT = 0xEEF2FB;
	public static final int TEXT_SUB = 0xC3CEE6;
	public static final int TEXT_MUTED = 0x8796B5;
	public static final int TEXT_FAINT = 0x5B6884;

	public static final int SUCCESS = 0x7ABF8E;
	public static final int WARNING = 0xC9B07A;
	public static final int DANGER = 0xE0848C;
	public static final int INFO = 0x7A9DBF;

	/** The default accent: a calm sapphire blue. */
	public static final int DEFAULT_ACCENT = 0x6482D2;

	/** A named accent colour offered in the menu. */
	public record Preset(String id, int rgb) {
		public String translationKey() {
			return "rngdropfx.theme.preset." + id;
		}
	}

	public static final List<Preset> PRESETS = List.of(
			new Preset("sapphire", DEFAULT_ACCENT),
			new Preset("violet", 0x9A7BE0),
			new Preset("orchid", 0xC77DD8),
			new Preset("rose", 0xE07A9B),
			new Preset("coral", 0xE8875F),
			new Preset("amber", 0xD9AE5B),
			new Preset("emerald", 0x5FBF8F),
			new Preset("teal", 0x4FB8C4),
			new Preset("sky", 0x5AA9E6),
			new Preset("silver", 0xA3AEC6));

	/** The colours that depend on the accent. */
	public record Palette(int accent, int strong, int text, int deep) {
	}

	// ----- Current theme -----

	private static final long START = System.nanoTime();
	private static String cachedHex;
	private static int cachedRgb = DEFAULT_ACCENT;

	/** The accent colour from the config, cycling through the hues if the rainbow option is on. */
	public static int accent() {
		RngConfig config = RngConfig.get();
		int base = configuredAccent(config);
		if (!config.themeRainbow) {
			return base;
		}
		float[] hsv = toHsv(base);
		float seconds = (System.nanoTime() - START) / 1.0E9F;
		return hsv(hsv[0] + seconds * 0.06F, Math.max(0.45F, hsv[1]), Math.max(0.78F, hsv[2]));
	}

	/** The accent colour stored in the config, without the rainbow effect. */
	public static int configuredAccent(RngConfig config) {
		String hex = config.themeAccent;
		if (hex == null) {
			return DEFAULT_ACCENT;
		}
		if (!hex.equals(cachedHex)) {
			cachedRgb = parseHex(hex).orElse(DEFAULT_ACCENT);
			cachedHex = hex;
		}
		return cachedRgb;
	}

	public static Palette palette() {
		return derive(accent());
	}

	/** Whether the menus are colourful: each area in its own colour, two-colour glows. */
	public static boolean colourful() {
		return RngConfig.get().colorfulMenu;
	}

	/** A second colour that goes with {@code rgb}: its hue turned a sixth round the colour wheel. */
	public static int secondary(int rgb) {
		float[] hsv = toHsv(rgb & 0xFFFFFF);
		return hsv(hsv[0] + 0.17F, Math.max(0.45F, hsv[1]), Math.max(0.7F, hsv[2]));
	}

	/** Whether the HUD panels (banner, Plinko, cutscene bars) use the menu colours. */
	public static boolean hudThemed() {
		return RngConfig.get().hudThemed;
	}

	// ----- Colour maths (pure, unit tested) -----

	/** Derives the accent shades: a stronger one for buttons, a light one for text, a deep one for fills. */
	public static Palette derive(int accent) {
		float[] hsv = toHsv(accent & 0xFFFFFF);
		float h = hsv[0];
		float s = hsv[1];
		float v = hsv[2];
		// Strong: more saturated, never too bright, so white text stays readable on it.
		float strongSaturation = Math.min(1.0F, s * 1.35F + 0.04F);
		float strongValue = Math.min(v, 0.84F);
		int strong = hsv(h, strongSaturation, strongValue);
		while (luminance(strong) > 0.5F && strongValue > 0.05F) {
			strongValue -= 0.03F;
			strong = hsv(h, strongSaturation, strongValue);
		}
		// Text: light and soft, readable on the dark panels.
		float textSaturation = Math.min(s, 1.0F) * 0.62F;
		int text = hsv(h, textSaturation, 1.0F);
		while (luminance(text) < 0.6F && textSaturation > 0.0F) {
			textSaturation = Math.max(0.0F, textSaturation - 0.04F);
			text = hsv(h, textSaturation, 1.0F);
		}
		// Deep: the accent sunk into the panel colour, for selected backgrounds.
		int deep = mix(PANEL, accent, 0.22F);
		return new Palette(accent & 0xFFFFFF, strong, text, deep);
	}

	/** Relative brightness of a colour, 0..1 (Rec. 709 weights, without gamma). */
	public static float luminance(int rgb) {
		return (0.2126F * ((rgb >> 16) & 0xFF) + 0.7152F * ((rgb >> 8) & 0xFF) + 0.0722F * (rgb & 0xFF)) / 255.0F;
	}

	/** Reads "#RRGGBB", "RRGGBB", "#RGB" or "RGB" (any case). */
	public static OptionalInt parseHex(String text) {
		if (text == null) {
			return OptionalInt.empty();
		}
		String hex = text.trim();
		if (hex.startsWith("#")) {
			hex = hex.substring(1);
		} else if (hex.startsWith("0x") || hex.startsWith("0X")) {
			hex = hex.substring(2);
		}
		if (hex.length() == 3) {
			StringBuilder longForm = new StringBuilder(6);
			for (char c : hex.toCharArray()) {
				longForm.append(c).append(c);
			}
			hex = longForm.toString();
		}
		if (hex.length() != 6) {
			return OptionalInt.empty();
		}
		for (char c : hex.toCharArray()) {
			if (Character.digit(c, 16) < 0) {
				return OptionalInt.empty();
			}
		}
		return OptionalInt.of(Integer.parseInt(hex, 16));
	}

	public static String toHex(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}

	/** Hue, saturation and value, each 0..1. */
	public static float[] toHsv(int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255.0F;
		float g = ((rgb >> 8) & 0xFF) / 255.0F;
		float b = (rgb & 0xFF) / 255.0F;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float delta = max - min;
		float h;
		if (delta == 0.0F) {
			h = 0.0F;
		} else if (max == r) {
			h = ((g - b) / delta) / 6.0F;
		} else if (max == g) {
			h = ((b - r) / delta + 2.0F) / 6.0F;
		} else {
			h = ((r - g) / delta + 4.0F) / 6.0F;
		}
		if (h < 0.0F) {
			h += 1.0F;
		}
		float s = max == 0.0F ? 0.0F : delta / max;
		return new float[] {h, s, max};
	}

	/** RGB from hue (0..1, wraps around), saturation and value (0..1). */
	public static int hsv(float hue, float saturation, float value) {
		float s = clamp01(saturation);
		float v = clamp01(value);
		float h = (hue - (float) Math.floor(hue)) * 6.0F;
		int sector = (int) h % 6;
		float f = h - (int) h;
		float p = v * (1.0F - s);
		float q = v * (1.0F - s * f);
		float t = v * (1.0F - s * (1.0F - f));
		float r;
		float g;
		float b;
		switch (sector) {
			case 0 -> {
				r = v;
				g = t;
				b = p;
			}
			case 1 -> {
				r = q;
				g = v;
				b = p;
			}
			case 2 -> {
				r = p;
				g = v;
				b = t;
			}
			case 3 -> {
				r = p;
				g = q;
				b = v;
			}
			case 4 -> {
				r = t;
				g = p;
				b = v;
			}
			default -> {
				r = v;
				g = p;
				b = q;
			}
		}
		return (Math.round(r * 255.0F) << 16) | (Math.round(g * 255.0F) << 8) | Math.round(b * 255.0F);
	}

	/** Mixes two RGB colours; {@code t} = 0 gives {@code from}, 1 gives {@code to}. */
	public static int mix(int from, int to, float t) {
		float k = clamp01(t);
		int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
		int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
		int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
		return (r << 16) | (g << 8) | b;
	}

	/** ARGB colour from an alpha of 0..1 and an RGB colour. */
	public static int argb(float alpha, int rgb) {
		int a = Math.round(clamp01(alpha) * 255.0F);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	public static float clamp01(float value) {
		return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
	}

	/** Index of the preset with this colour, or -1. */
	public static int presetIndex(int rgb) {
		for (int i = 0; i < PRESETS.size(); i++) {
			if (PRESETS.get(i).rgb() == (rgb & 0xFFFFFF)) {
				return i;
			}
		}
		return -1;
	}
}
