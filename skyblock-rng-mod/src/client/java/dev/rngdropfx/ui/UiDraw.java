package dev.rngdropfx.ui;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Drawing helpers for the flat, rounded look of the menu and the HUD panels.
 * Coordinates are GUI pixels; colours are ARGB.
 */
public final class UiDraw {
	private UiDraw() {
	}

	/** How far row {@code i} (counted from the top edge) of a rounded corner is pulled in. */
	private static int inset(int radius, int i) {
		float dy = radius - i - 0.5F;
		return radius - Math.round((float) Math.sqrt(Math.max(0.0F, radius * radius - dy * dy)));
	}

	private static int fitRadius(int x1, int y1, int x2, int y2, int radius) {
		return Math.max(0, Math.min(radius, Math.min((x2 - x1) / 2, (y2 - y1) / 2)));
	}

	/** A filled rectangle with rounded corners. */
	public static void roundRect(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, int argb) {
		roundRect(graphics, x1, y1, x2, y2, radius, argb, true, true, true, true);
	}

	/** A filled rectangle where only the chosen corners are rounded. */
	public static void roundRect(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, int argb,
			boolean topLeft, boolean topRight, boolean bottomLeft, boolean bottomRight) {
		if (x2 <= x1 || y2 <= y1 || (argb >>> 24) == 0) {
			return;
		}
		int r = fitRadius(x1, y1, x2, y2, radius);
		for (int i = 0; i < r; i++) {
			int in = inset(r, i);
			Paint.fill(graphics, x1 + (topLeft ? in : 0), y1 + i, x2 - (topRight ? in : 0), y1 + i + 1, argb);
			Paint.fill(graphics, x1 + (bottomLeft ? in : 0), y2 - i - 1, x2 - (bottomRight ? in : 0), y2 - i, argb);
		}
		Paint.fill(graphics, x1, y1 + r, x2, y2 - r, argb);
	}

	/** A one pixel outline with rounded corners. */
	public static void roundBorder(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, int argb) {
		if (x2 <= x1 || y2 <= y1 || (argb >>> 24) == 0) {
			return;
		}
		int r = fitRadius(x1, y1, x2, y2, radius);
		if (r == 0) {
			Paint.fill(graphics, x1, y1, x2, y1 + 1, argb);
			Paint.fill(graphics, x1, y2 - 1, x2, y2, argb);
			Paint.fill(graphics, x1, y1 + 1, x1 + 1, y2 - 1, argb);
			Paint.fill(graphics, x2 - 1, y1 + 1, x2, y2 - 1, argb);
			return;
		}
		int first = inset(r, 0);
		Paint.fill(graphics, x1 + first, y1, x2 - first, y1 + 1, argb);
		Paint.fill(graphics, x1 + first, y2 - 1, x2 - first, y2, argb);
		int previous = first;
		for (int i = 1; i < r; i++) {
			int in = inset(r, i);
			int end = Math.max(in + 1, previous);
			Paint.fill(graphics, x1 + in, y1 + i, x1 + end, y1 + i + 1, argb);
			Paint.fill(graphics, x2 - end, y1 + i, x2 - in, y1 + i + 1, argb);
			Paint.fill(graphics, x1 + in, y2 - i - 1, x1 + end, y2 - i, argb);
			Paint.fill(graphics, x2 - end, y2 - i - 1, x2 - in, y2 - i, argb);
			previous = in;
		}
		Paint.fill(graphics, x1, y1 + r, x1 + 1, y2 - r, argb);
		Paint.fill(graphics, x2 - 1, y1 + r, x2, y2 - r, argb);
	}

	/** A rounded panel: fill plus outline. */
	public static void panel(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, int fill, int border) {
		roundRect(graphics, x1, y1, x2, y2, radius, fill);
		roundBorder(graphics, x1, y1, x2, y2, radius, border);
	}

	/**
	 * A soft drop shadow below a panel, like {@code 0 12px 32px -8px rgba(0,0,0,.6)}. Four layers, each
	 * twice as far out as the last: it looks the same as eight thin ones but needs half the shapes, and it
	 * is drawn every frame under every HUD panel.
	 */
	public static void shadow(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, float strength) {
		int layers = 4;
		for (int i = layers; i >= 1; i--) {
			float alpha = strength * 0.15F * (1.0F - (i - 1) / (float) layers);
			int spread = i * 4 - 6;
			roundRect(graphics, x1 - spread, y1 - spread + 6, x2 + spread, y2 + spread + 6, radius + Math.max(0, spread),
					Theme.argb(alpha, 0x000000));
		}
	}

	/**
	 * A small tile with a fill and a one pixel outline, its corners cut by one pixel: seven shapes, where a
	 * rounded panel needs about twenty. For the many slots of the HUD.
	 */
	public static void tile(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int fill, int border) {
		if (x2 - x1 < 3 || y2 - y1 < 3) {
			Paint.fill(graphics, x1, y1, x2, y2, fill);
			return;
		}
		Paint.fill(graphics, x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
		Paint.fill(graphics, x1 + 1, y1, x2 - 1, y1 + 1, border);
		Paint.fill(graphics, x1 + 1, y2 - 1, x2 - 1, y2, border);
		Paint.fill(graphics, x1, y1 + 1, x1 + 1, y2 - 1, border);
		Paint.fill(graphics, x2 - 1, y1 + 1, x2, y2 - 1, border);
	}

	/** A filled circle. */
	public static void circle(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		int top = Math.round(cy - radius);
		int bottom = Math.round(cy + radius);
		for (int y = top; y < bottom; y++) {
			float dy = y + 0.5F - cy;
			float half = (float) Math.sqrt(Math.max(0.0F, radius * radius - dy * dy));
			int left = Math.round(cx - half);
			int right = Math.round(cx + half);
			if (right > left) {
				Paint.fill(graphics, left, y, right, y + 1, argb);
			}
		}
	}

	/** A horizontal line that is brightest in the middle and fades out to both ends. */
	public static void glowLine(GuiGraphicsExtractor graphics, int x1, int x2, int y, float alpha, int rgb) {
		int segments = 16;
		float width = (x2 - x1) / (float) segments;
		for (int i = 0; i < segments; i++) {
			float t = (i + 0.5F) / segments;
			float a = alpha * (1.0F - Math.abs(t - 0.5F) * 2.0F);
			int from = x1 + Math.round(i * width);
			int to = x1 + Math.round((i + 1) * width);
			if (a > 0.01F && to > from) {
				Paint.fill(graphics, from, y, to, y + 1, Theme.argb(a, rgb));
			}
		}
	}

	/** Like {@link #glowLine(GuiGraphicsExtractor, int, int, int, float, int)}, its colour running from {@code from} to {@code to}. */
	public static void glowLine(GuiGraphicsExtractor graphics, int x1, int x2, int y, float alpha, int from, int to) {
		int segments = 16;
		float width = (x2 - x1) / (float) segments;
		for (int i = 0; i < segments; i++) {
			float t = (i + 0.5F) / segments;
			float a = alpha * (1.0F - Math.abs(t - 0.5F) * 1.6F);
			int left = x1 + Math.round(i * width);
			int right = x1 + Math.round((i + 1) * width);
			if (a > 0.01F && right > left) {
				Paint.fill(graphics, left, y, right, y + 1, Theme.argb(a, Theme.mix(from, to, t)));
			}
		}
	}

	/** The glow line of a panel in {@code rgb}; with colourful menus it runs into the second colour. */
	public static void accentLine(GuiGraphicsExtractor graphics, int x1, int x2, int y, float alpha, int rgb) {
		if (Theme.colourful()) {
			glowLine(graphics, x1, x2, y, alpha, rgb, Theme.secondary(rgb));
		} else {
			glowLine(graphics, x1, x2, y, alpha, rgb);
		}
	}

	/** Plain text without shadow, the flat look of the menu. */
	public static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int argb) {
		if ((argb >>> 24) > 3) {
			graphics.text(font, text, x, y, argb, false);
		}
	}

	/** A label's text, ready to draw, and its width. */
	private record Label(FormattedCharSequence text, int width) {
	}

	/** The mod's font for labels: the game's own, with a character that is one pixel wide and draws nothing. */
	private static final FontDescription LABEL_FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("rngdropfx", "label"));
	private static final char LABEL_GAP = '\uE010';
	private static final Map<String, Label> LABELS = new HashMap<>();

	/** The label in capitals with a one pixel gap after every letter, as a single text; most are drawn frame after frame. */
	private static Label label(Font font, String text) {
		Label known = LABELS.get(text);
		if (known != null) {
			return known;
		}
		String upper = text.toUpperCase(Locale.ROOT);
		StringBuilder spaced = new StringBuilder(upper.length() * 2);
		int width = 0;
		for (int i = 0; i < upper.length(); ) {
			int codePoint = upper.codePointAt(i);
			i += Character.charCount(codePoint);
			spaced.appendCodePoint(codePoint).append(LABEL_GAP);
			width += font.width(Character.toString(codePoint)) + 1;
		}
		Label made = new Label(Component.literal(spaced.toString()).withStyle(Style.EMPTY.withFont(LABEL_FONT)).getVisualOrderText(), Math.max(0, width - 1));
		if (LABELS.size() > 500) {
			LABELS.clear();
		}
		LABELS.put(text, made);
		return made;
	}

	/** Small uppercase label with letter spacing, as used for section titles. */
	public static void label(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int argb) {
		if ((argb >>> 24) > 3 && !text.isEmpty()) {
			graphics.text(font, label(font, text).text, x, y, argb, false);
		}
	}

	public static int labelWidth(Font font, String text) {
		return label(font, text).width;
	}

	/** Cuts the text to fit {@code maxWidth}, adding "…" if anything was cut. */
	public static String ellipsize(Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		int dots = font.width("…");
		if (maxWidth <= dots) {
			return "";
		}
		return font.plainSubstrByWidth(text, maxWidth - dots).stripTrailing() + "…";
	}

	/** A tiny magnifying glass, 8x8, for search fields. */
	public static void searchIcon(GuiGraphicsExtractor graphics, int x, int y, int argb) {
		Paint.fill(graphics, x + 1, y, x + 4, y + 1, argb);
		Paint.fill(graphics, x + 1, y + 5, x + 4, y + 6, argb);
		Paint.fill(graphics, x, y + 1, x + 1, y + 5, argb);
		Paint.fill(graphics, x + 4, y + 1, x + 5, y + 5, argb);
		Paint.fill(graphics, x + 4, y + 5, x + 6, y + 6, argb);
		Paint.fill(graphics, x + 5, y + 6, x + 7, y + 7, argb);
		Paint.fill(graphics, x + 6, y + 7, x + 8, y + 8, argb);
	}

	/** Fast start, soft landing: 0..1 to 0..1. */
	public static float easeOut(float x) {
		float k = 1.0F - Math.max(0.0F, Math.min(1.0F, x));
		return 1.0F - k * k * k;
	}

	/** Moves {@code current} towards {@code target}; {@code speed} is roughly 1 / seconds to settle. */
	public static float approach(float current, float target, float dt, float speed) {
		float k = 1.0F - (float) Math.exp(-dt * speed);
		float next = current + (target - current) * k;
		return Math.abs(next - target) < 0.002F ? target : next;
	}
}
