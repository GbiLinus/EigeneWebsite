package dev.rngdropfx.ui;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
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

	// ----- Smooth edges -----
	//
	// With the smooth letters every corner is a real arc whose edge runs out over one pixel of the screen; with the game's
	// letters the corners keep the steps of its pixels. An arc is a few shapes, whatever its size.

	private static final int ARC_STEPS = 4;
	private static final float[] ARC_COS = new float[ARC_STEPS + 1];
	private static final float[] ARC_SIN = new float[ARC_STEPS + 1];

	static {
		for (int i = 0; i <= ARC_STEPS; i++) {
			ARC_COS[i] = (float) Math.cos(Math.PI / 2.0 * i / ARC_STEPS);
			ARC_SIN[i] = (float) Math.sin(Math.PI / 2.0 * i / ARC_STEPS);
		}
	}

	/** Half a pixel of the screen in pixels of the interface; 0 for corners with steps. */
	private static float half() {
		int scale = UiFont.version();
		return scale == 0 ? 0.0F : 0.5F / scale;
	}

	/** A quarter of a disc around (cx, cy), towards the sides given by the signs, its edge half a pixel in and out. */
	private static void quarter(GuiGraphicsExtractor graphics, float cx, float cy, int sx, int sy, float radius, float half, int argb) {
		float in = Math.max(0.0F, radius - half) * sx;
		float inY = Math.max(0.0F, radius - half) * sy;
		for (int i = 0; i + 2 <= ARC_STEPS; i += 2) {
			Paint.quad(graphics, cx, cy, cx + ARC_COS[i] * in, cy + ARC_SIN[i] * inY, cx + ARC_COS[i + 1] * in, cy + ARC_SIN[i + 1] * inY,
					cx + ARC_COS[i + 2] * in, cy + ARC_SIN[i + 2] * inY, argb);
		}
		ring(graphics, cx, cy, sx, sy, Math.max(0.0F, radius - half), radius + half, argb, argb & 0xFFFFFF);
	}

	/** A quarter of a ring from one radius to another, its colour running from the inner to the outer edge. */
	private static void ring(GuiGraphicsExtractor graphics, float cx, float cy, int sx, int sy, float inner, float outer, int from, int to) {
		for (int i = 0; i < ARC_STEPS; i++) {
			float ax = ARC_COS[i] * sx;
			float ay = ARC_SIN[i] * sy;
			float bx = ARC_COS[i + 1] * sx;
			float by = ARC_SIN[i + 1] * sy;
			Paint.quad(graphics, cx + ax * inner, cy + ay * inner, cx + ax * outer, cy + ay * outer, cx + bx * outer, cy + by * outer,
					cx + bx * inner, cy + by * inner, from, to, to, from);
		}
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
		float half = half();
		if (half > 0.0F && r > 0) {
			corner(graphics, x1, y1, x1 + r, y1 + r, 1, 1, topLeft, r, half, argb);
			corner(graphics, x2 - r, y1, x2, y1 + r, -1, 1, topRight, r, half, argb);
			corner(graphics, x1, y2 - r, x1 + r, y2, 1, -1, bottomLeft, r, half, argb);
			corner(graphics, x2 - r, y2 - r, x2, y2, -1, -1, bottomRight, r, half, argb);
			Paint.fill(graphics, x1 + r, y1, x2 - r, y1 + r, argb);
			Paint.fill(graphics, x1 + r, y2 - r, x2 - r, y2, argb);
			Paint.fill(graphics, x1, y1 + r, x2, y2 - r, argb);
			return;
		}
		for (int i = 0; i < r; i++) {
			int in = inset(r, i);
			Paint.fill(graphics, x1 + (topLeft ? in : 0), y1 + i, x2 - (topRight ? in : 0), y1 + i + 1, argb);
			Paint.fill(graphics, x1 + (bottomLeft ? in : 0), y2 - i - 1, x2 - (bottomRight ? in : 0), y2 - i, argb);
		}
		Paint.fill(graphics, x1, y1 + r, x2, y2 - r, argb);
	}

	/** One corner of a rectangle; the signs point from its edge inwards. */
	private static void corner(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int inX, int inY, boolean round, int r, float half, int argb) {
		if (round) {
			quarter(graphics, inX > 0 ? x2 : x1, inY > 0 ? y2 : y1, -inX, -inY, r, half, argb);
		} else {
			Paint.fill(graphics, x1, y1, x2, y2, argb);
		}
	}

	/** A quarter of a one pixel outline around (cx, cy). */
	private static void line(GuiGraphicsExtractor graphics, float cx, float cy, int sx, int sy, int r, float half, int argb) {
		int clear = argb & 0xFFFFFF;
		ring(graphics, cx, cy, sx, sy, r - 1 - half, r - 1 + half, clear, argb);
		ring(graphics, cx, cy, sx, sy, r - 1 + half, r - half, argb, argb);
		ring(graphics, cx, cy, sx, sy, r - half, r + half, argb, clear);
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
		float half = half();
		if (half > 0.0F && r > 1) {
			line(graphics, x1 + r, y1 + r, -1, -1, r, half, argb);
			line(graphics, x2 - r, y1 + r, 1, -1, r, half, argb);
			line(graphics, x1 + r, y2 - r, -1, 1, r, half, argb);
			line(graphics, x2 - r, y2 - r, 1, 1, r, half, argb);
			Paint.fill(graphics, x1 + r, y1, x2 - r, y1 + 1, argb);
			Paint.fill(graphics, x1 + r, y2 - 1, x2 - r, y2, argb);
			Paint.fill(graphics, x1, y1 + r, x1 + 1, y2 - r, argb);
			Paint.fill(graphics, x2 - 1, y1 + r, x2, y2 - r, argb);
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
		float edge = half();
		if (edge > 0.0F) {
			for (int corner = 0; corner < 4; corner++) {
				quarter(graphics, cx, cy, (corner & 1) * 2 - 1, (corner & 2) - 1, radius, edge, argb);
			}
			return;
		}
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

	/** A straight line between any two points; its edges run out smoothly if the corners do. */
	public static void stroke(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float width, int argb) {
		float length = (float) Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1));
		if (length < 0.01F) {
			return;
		}
		float nx = -(y2 - y1) / length;
		float ny = (x2 - x1) / length;
		float half = half();
		float in = width / 2.0F - half;
		Paint.quad(graphics, x1 + nx * in, y1 + ny * in, x2 + nx * in, y2 + ny * in, x2 - nx * in, y2 - ny * in, x1 - nx * in, y1 - ny * in, argb);
		if (half > 0.0F) {
			int clear = argb & 0xFFFFFF;
			float out = width / 2.0F + half;
			for (int side = -1; side <= 1; side += 2) {
				Paint.quad(graphics, x1 + nx * in * side, y1 + ny * in * side, x2 + nx * in * side, y2 + ny * in * side,
						x2 + nx * out * side, y2 + ny * out * side, x1 + nx * out * side, y1 + ny * out * side, argb, argb, clear, clear);
			}
		}
	}

	/** A light along the top of a rounded panel that fades out downwards, or upwards from its bottom; it follows the round corners. */
	public static void sheen(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, int argb, boolean fromTop) {
		int clear = argb & 0xFFFFFF;
		int r = Math.min(fitRadius(x1, y1, x2, y2, radius), y2 - y1);
		if (half() == 0.0F || r < 2) {
			int in = Math.min(2, r);
			Paint.fillGradient(graphics, x1 + in, y1, x2 - in, y2, fromTop ? argb : clear, fromTop ? clear : argb);
			return;
		}
		int away = fromTop ? y2 : y1;
		int edge = fromTop ? y1 : y2;
		int down = fromTop ? 1 : -1;
		float height = y2 - y1;
		int arc = edge + down * r;
		int atArc = Theme.argb((argb >>> 24) / 255.0F * (1.0F - r / height), clear);
		Paint.fillGradient(graphics, x1 + r, y1, x2 - r, y2, fromTop ? argb : clear, fromTop ? clear : argb);
		for (int side = -1; side <= 1; side += 2) {
			int cx = side < 0 ? x1 + r : x2 - r;
			int out = side < 0 ? x1 : x2;
			Paint.fillGradient(graphics, Math.min(cx, out), Math.min(arc, away), Math.max(cx, out), Math.max(arc, away), fromTop ? atArc : clear, fromTop ? clear : atArc);
			for (int i = 0; i < ARC_STEPS; i++) {
				float ay = ARC_SIN[i] * r;
				float by = ARC_SIN[i + 1] * r;
				int ca = Theme.argb((argb >>> 24) / 255.0F * (1.0F - (r - ay) / height), clear);
				int cb = Theme.argb((argb >>> 24) / 255.0F * (1.0F - (r - by) / height), clear);
				Paint.quad(graphics, cx, arc - down * ay, cx + side * ARC_COS[i] * r, arc - down * ay, cx + side * ARC_COS[i + 1] * r, arc - down * by, cx, arc - down * by,
						ca, ca, cb, cb);
			}
		}
	}

	/**
	 * A bar with round ends whose colour runs through {@code stops}, evenly spaced; its ends have the first and the last colour.
	 */
	public static void gradientBar(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius, int[] stops) {
		int r = fitRadius(x1, y1, x2, y2, radius);
		if (stops.length == 1) {
			roundRect(graphics, x1, y1, x2, y2, r, Theme.argb(1.0F, stops[0]));
			return;
		}
		roundRect(graphics, x1, y1, x1 + 2 * r, y2, r, Theme.argb(1.0F, stops[0]), true, false, true, false);
		roundRect(graphics, x2 - 2 * r, y1, x2, y2, r, Theme.argb(1.0F, stops[stops.length - 1]), false, true, false, true);
		float step = (x2 - x1 - 2.0F * r) / (stops.length - 1);
		for (int i = 0; i + 1 < stops.length; i++) {
			Paint.fillAcross(graphics, x1 + r + i * step, y1, x1 + r + (i + 1) * step, y2, Theme.argb(1.0F, stops[i]), Theme.argb(1.0F, stops[i + 1]));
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
	private static final char LABEL_GAP = '\uE010';
	/** By font: the menu and the game's own font take turns within one frame. */
	private static final Map<Font, Map<String, Label>> LABELS = new java.util.IdentityHashMap<>();
	private static int labelsVersion;

	/** The label in capitals with a one pixel gap after every letter, as a single text; most are drawn frame after frame. */
	private static Label label(Font font, String text) {
		if (UiFont.version() != labelsVersion) {
			labelsVersion = UiFont.version();
			LABELS.clear();
		}
		Map<String, Label> labels = LABELS.computeIfAbsent(font, f -> new HashMap<>());
		Label known = labels.get(text);
		if (known != null) {
			return known;
		}
		String upper = text.toUpperCase(Locale.ROOT);
		StringBuilder spaced = new StringBuilder(upper.length() * 2);
		for (int i = 0; i < upper.length(); ) {
			int codePoint = upper.codePointAt(i);
			i += Character.charCount(codePoint);
			spaced.appendCodePoint(codePoint).append(LABEL_GAP);
		}
		FormattedCharSequence ready = Component.literal(spaced.toString()).withStyle(Style.EMPTY.withFont(UiFont.LABEL)).getVisualOrderText();
		Label made = new Label(ready, Math.max(0, font.width(ready) - 1));
		if (labels.size() > 500) {
			labels.clear();
		}
		labels.put(text, made);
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
		float half = half();
		if (half > 0.0F) {
			int clear = argb & 0xFFFFFF;
			for (int corner = 0; corner < 4; corner++) {
				int sx = (corner & 1) * 2 - 1;
				int sy = (corner & 2) - 1;
				ring(graphics, x + 3.2F, y + 3.2F, sx, sy, 2.2F - half, 2.2F + half, clear, argb);
				ring(graphics, x + 3.2F, y + 3.2F, sx, sy, 2.2F + half, 3.2F - half, argb, argb);
				ring(graphics, x + 3.2F, y + 3.2F, sx, sy, 3.2F - half, 3.2F + half, argb, clear);
			}
			stroke(graphics, x + 5.4F, y + 5.4F, x + 7.8F, y + 7.8F, 1.3F, argb);
			return;
		}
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
