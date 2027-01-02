package dev.rngdropfx.detect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * A chat message as plain text plus the RGB colour of every character.
 *
 * <p>Hypixel colours item names by rarity. Keeping the colour per character lets the
 * animation show the item in the same colour as the chat line. Both modern component
 * colours and legacy section-sign codes inside the text are understood.
 */
public final class StyledText {
	private static final int DEFAULT_COLOR = 0xFFFFFF;

	/** The 16 legacy chat colours, indexed by their code 0-9 and a-f. */
	private static final int[] LEGACY_COLORS = {
			0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
			0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};

	private final String text;
	private final int[] colors;

	private StyledText(String text, int[] colors) {
		this.text = text;
		this.colors = colors;
	}

	/** Builds a StyledText from a chat component, with leading and trailing white space removed. */
	public static StyledText of(Component component) {
		StringBuilder builder = new StringBuilder();
		int[][] colorHolder = {new int[64]};
		int[] size = {0};

		component.<Object>visit((style, segment) -> {
			int base = colorOf(style);
			int current = base;
			for (int i = 0; i < segment.length(); i++) {
				char ch = segment.charAt(i);
				if (ch == '§' && i + 1 < segment.length()) {
					char code = Character.toLowerCase(segment.charAt(i + 1));
					int legacy = legacyColor(code);
					if (legacy >= 0) {
						current = legacy;
					} else if (code == 'r') {
						current = base;
					}
					i++;
					continue;
				}
				builder.append(ch);
				if (size[0] == colorHolder[0].length) {
					colorHolder[0] = Arrays.copyOf(colorHolder[0], colorHolder[0].length * 2);
				}
				colorHolder[0][size[0]++] = current;
			}
			return Optional.empty();
		}, Style.EMPTY);

		return trimmed(builder.toString(), Arrays.copyOf(colorHolder[0], size[0]));
	}

	/** Builds a StyledText from a string that may contain legacy section-sign colour codes. */
	public static StyledText ofLegacy(String legacyText) {
		return of(Component.literal(legacyText));
	}

	private static StyledText trimmed(String raw, int[] rawColors) {
		int start = 0;
		int end = raw.length();
		while (start < end && Character.isWhitespace(raw.charAt(start))) {
			start++;
		}
		while (end > start && Character.isWhitespace(raw.charAt(end - 1))) {
			end--;
		}
		return new StyledText(raw.substring(start, end), Arrays.copyOfRange(rawColors, start, end));
	}

	private static int colorOf(Style style) {
		TextColor color = style.getColor();
		return color == null ? DEFAULT_COLOR : color.getValue() & 0xFFFFFF;
	}

	private static int legacyColor(char code) {
		if (code >= '0' && code <= '9') {
			return LEGACY_COLORS[code - '0'];
		}
		if (code >= 'a' && code <= 'f') {
			return LEGACY_COLORS[10 + code - 'a'];
		}
		return -1;
	}

	/** Splits a message with line breaks into its lines, each trimmed. Blank lines are kept as empty texts. */
	public List<StyledText> lines() {
		if (text.indexOf('\n') < 0) {
			return List.of(this);
		}
		List<StyledText> lines = new ArrayList<>();
		int start = 0;
		for (int i = 0; i <= text.length(); i++) {
			if (i == text.length() || text.charAt(i) == '\n') {
				lines.add(trimmed(text.substring(start, i), Arrays.copyOfRange(colors, start, i)));
				start = i + 1;
			}
		}
		return lines;
	}

	/** The plain text without any formatting. */
	public String text() {
		return text;
	}

	/**
	 * The colour of the first visible character at or after {@code index}.
	 * Returns white if there is none.
	 */
	public int colorAt(int index) {
		for (int i = Math.max(0, index); i < text.length(); i++) {
			if (!Character.isWhitespace(text.charAt(i))) {
				return colors[i];
			}
		}
		return DEFAULT_COLOR;
	}
}
