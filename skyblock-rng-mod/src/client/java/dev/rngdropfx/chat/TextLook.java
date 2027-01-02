package dev.rngdropfx.chat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.rngdropfx.ui.Theme;

/**
 * How a piece of text looks: up to five colours it runs through (or the rainbow), an effect that moves the
 * colours, a motion of the letters and their style. Made from the settings, see {@link LookSettings}.
 *
 * @param stops the colours from the first to the last letter; null for the rainbow
 * @param speed 1 is normal, 0 stands still
 */
public record TextLook(int[] stops, TextFx.Effect effect, TextFx.Motion motion, float speed, boolean bold, boolean italic, boolean underline) {
	public static final int MOST_COLORS = 5;
	/** In place of the colours: every hue. */
	public static final String RAINBOW = "RAINBOW";

	/** Whether the letters change with the time, so every one of them needs its own mark. */
	public boolean moves() {
		return effect != TextFx.Effect.NONE || motion != TextFx.Motion.NONE;
	}

	/** The colour at {@code t} (0..1) along the stops; the rainbow when {@code stops} is null. */
	public static int colorAt(int[] stops, float t) {
		float u = Math.max(0.0F, Math.min(1.0F, t));
		if (stops == null) {
			return Theme.hsv(u * 0.83F, 0.75F, 1.0F);
		}
		if (stops.length == 1) {
			return stops[0];
		}
		float scaled = u * (stops.length - 1);
		int index = Math.min(stops.length - 2, (int) scaled);
		return Theme.mix(stops[index], stops[index + 1], scaled - index);
	}

	/** Reads "#2B5BD7 #FFFFFF"; null for the rainbow. Never empty: without one good colour it is white. */
	public static int[] parse(String colors) {
		String text = colors == null ? "" : colors.trim();
		if (text.equalsIgnoreCase(RAINBOW)) {
			return null;
		}
		List<Integer> found = new ArrayList<>();
		for (String part : text.split("[\\s,;]+")) {
			if (found.size() < MOST_COLORS) {
				Theme.parseHex(part).ifPresent(found::add);
			}
		}
		return found.isEmpty() ? new int[] {0xFFFFFF} : found.stream().mapToInt(Integer::intValue).toArray();
	}

	/** The colours as the settings keep them. */
	public static String write(int[] stops) {
		return stops == null ? RAINBOW : String.join(" ", Arrays.stream(stops).mapToObj(Theme::toHex).toList());
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof TextLook look && Arrays.equals(stops, look.stops) && effect == look.effect && motion == look.motion && speed == look.speed
				&& bold == look.bold && italic == look.italic && underline == look.underline;
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(stops) * 31 + effect.ordinal() * 7 + motion.ordinal();
	}
}
