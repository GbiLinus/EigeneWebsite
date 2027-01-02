package dev.rngdropfx.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Breaks plain text into lines. How wide a text is, the font says; so it works, and can be tested, without the game. */
public final class Lines {
	private Lines() {
	}

	/** Word wrap; the last allowed line ends with "…" if text is left over, like a word that is longer than its line and has no hyphen. */
	public static List<String> wrap(ToIntFunction<String> measure, String text, int width, int most) {
		List<String> lines = new ArrayList<>();
		if (text == null || text.isBlank() || width <= 10) {
			return lines;
		}
		String[] words = text.trim().split("\\s+");
		StringBuilder line = new StringBuilder();
		int i = 0;
		while (i < words.length) {
			String candidate = line.isEmpty() ? words[i] : line + " " + words[i];
			if (measure.applyAsInt(candidate) <= width) {
				line.setLength(0);
				line.append(candidate);
				i++;
				continue;
			}
			if (line.isEmpty()) {
				// A single word longer than the line, like the path of a folder: it goes on in the next one.
				int end = lastBreak(measure, words[i], width);
				if (end > 0) {
					line.append(words[i], 0, end);
					words[i] = words[i].substring(end);
				} else {
					line.append(ellipsize(measure, words[i], width));
					i++;
				}
			}
			lines.add(line.toString());
			line.setLength(0);
			if (lines.size() == most) {
				break;
			}
		}
		if (!line.isEmpty() && lines.size() < most) {
			lines.add(line.toString());
		}
		if (i < words.length && !lines.isEmpty()) {
			// Text is left over: the next word did not fit, so this cuts the line and adds "…".
			int last = lines.size() - 1;
			lines.set(last, ellipsize(measure, lines.get(last) + " " + words[i], width));
		}
		return lines;
	}

	/** Up to where a word that is too long fits if it is broken after a hyphen or a slash; 0 if it has none in reach. */
	private static int lastBreak(ToIntFunction<String> measure, String word, int width) {
		for (int end = word.length() - 1; end > 1; end--) {
			if ("-/\\_".indexOf(word.charAt(end - 1)) >= 0 && measure.applyAsInt(word.substring(0, end)) <= width) {
				return end;
			}
		}
		return 0;
	}

	/** Whether the lines hold all of the text. */
	public static boolean whole(String text, List<String> lines) {
		return String.join("", lines).replaceAll("\\s+", "").equals(text.replaceAll("\\s+", ""));
	}

	/** The text as far as it fits, with "…" if something is missing. */
	private static String ellipsize(ToIntFunction<String> measure, String text, int width) {
		if (measure.applyAsInt(text) <= width) {
			return text;
		}
		int dots = measure.applyAsInt("…");
		if (width <= dots) {
			return "";
		}
		int end = text.length();
		while (end > 0 && measure.applyAsInt(text.substring(0, end)) > width - dots) {
			end = text.offsetByCodePoints(end, -1);
		}
		return text.substring(0, end).stripTrailing() + "…";
	}
}
