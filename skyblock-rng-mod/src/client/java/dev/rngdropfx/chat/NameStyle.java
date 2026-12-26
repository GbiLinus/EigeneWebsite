package dev.rngdropfx.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Your own name in a colour gradient, letter by letter, in the chat and the tab list: with the rank in
 * front of it ("[MVP+] ") if you like, as some players' names look on Hypixel. Only your own game draws it
 * so; the server sends everyone else your name as before. The rest of each line (hover and click actions
 * included) stays as it was.
 */
public final class NameStyle {
	/** A rank tag right before the name: "[MVP+] ", "[VIP] ", "[YOUTUBE] ", "[MVP++] ". */
	private static final Pattern RANK_BEFORE = Pattern.compile("\\[[A-Z]{2,8}\\+{0,2}] $");

	/** The gradients to choose from; RAINBOW runs through every hue, CUSTOM takes the two colours of the settings. */
	public enum Preset {
		ICE(0x2B5BD7, 0x8FA8DA, 0xF4F7FF),
		FIRE(0xD7261E, 0xFF8A00, 0xFFE36E),
		TOXIC(0x0E9F4F, 0x6DE34A, 0xE4FF7A),
		AMETHYST(0x6A2FE0, 0xB45CF2, 0xF2B8FF),
		GOLD(0xB07A12, 0xF2C94C, 0xFFF6D2),
		OCEAN(0x0B4FB3, 0x2EA8E8, 0x9BF2FF),
		SUNSET(0xE0325A, 0xFF7A45, 0xFFD36B),
		RAINBOW(),
		CUSTOM();

		private final int[] stops;

		Preset(int... stops) {
			this.stops = stops;
		}

		public String translationKey() {
			return "rngdropfx.name_style." + name().toLowerCase(Locale.ROOT);
		}

		/** A colour to show the preset by in the menu. */
		public int sample() {
			return stops.length > 0 ? stops[stops.length / 2] : 0xFF55FF;
		}

		static Preset parse(String name) {
			for (Preset preset : values()) {
				if (preset.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return preset;
				}
			}
			return ICE;
		}
	}

	private NameStyle() {
	}

	/** Your name as the game knows it, or empty. */
	public static String ownName() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.getUser() == null ? "" : minecraft.getUser().getName();
	}

	/** The line with your name in the chosen gradient; the same line when the setting is off or the name is not in it. */
	public static Component style(Component line) {
		RngConfig config = RngConfig.get();
		if (!config.nameStyle || line == null) {
			return line;
		}
		return apply(line, ownName(), stops(config), config.nameStyleRank, config.nameStyleBold);
	}

	/** The line as it looks with the chosen gradient, also while the setting is off; for the preview in the menu. */
	public static Component preview(Component line, String name) {
		RngConfig config = RngConfig.get();
		return apply(line, name, stops(config), config.nameStyleRank, config.nameStyleBold);
	}

	/** The chosen gradient's colour at {@code t} (0..1); for the menu. */
	public static int previewColor(float t) {
		return colorAt(stops(RngConfig.get()), t);
	}

	/** The colour stops of the chosen gradient; null for the rainbow. */
	static int[] stops(RngConfig config) {
		Preset preset = Preset.parse(config.nameStylePreset);
		if (preset == Preset.RAINBOW) {
			return null;
		}
		if (preset == Preset.CUSTOM) {
			int from = Theme.parseHex(config.nameStyleFrom).orElse(Preset.ICE.stops[0]);
			int to = Theme.parseHex(config.nameStyleTo).orElse(0xFFFFFF);
			return new int[] {from, to};
		}
		return preset.stops;
	}

	/** The colour at {@code t} (0..1) along the stops; the rainbow when {@code stops} is null. */
	static int colorAt(int[] stops, float t) {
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

	/**
	 * Where the name stands in this text, each as {start, end}: whole words only, so "Lost_Linus2" is not
	 * "Lost_Linus". With {@code withRank} a rank tag right before the name belongs to it.
	 */
	static List<int[]> ranges(String text, String name, boolean withRank) {
		List<int[]> ranges = new ArrayList<>();
		if (text == null || name == null || name.isEmpty()) {
			return ranges;
		}
		int from = 0;
		while (true) {
			int start = text.indexOf(name, from);
			if (start < 0) {
				return ranges;
			}
			int end = start + name.length();
			boolean wordBefore = start > 0 && isNameChar(text.charAt(start - 1));
			boolean wordAfter = end < text.length() && isNameChar(text.charAt(end));
			if (!wordBefore && !wordAfter) {
				int begin = start;
				if (withRank) {
					Matcher rank = RANK_BEFORE.matcher(text.substring(Math.max(0, start - 12), start));
					if (rank.find()) {
						begin = start - (rank.end() - rank.start());
					}
				}
				ranges.add(new int[] {begin, end});
			}
			from = end;
		}
	}

	private static boolean isNameChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** The line rebuilt with the name ranges in the gradient; every other part keeps its own style. */
	static Component apply(Component line, String name, int[] stops, boolean withRank, boolean bold) {
		String plain = line.getString();
		if (name == null || name.isEmpty() || !plain.contains(name)) {
			return line;
		}
		List<int[]> ranges = ranges(plain, name, withRank);
		if (ranges.isEmpty()) {
			return line;
		}
		return recolor(line, ranges, (at, range) -> {
			float t = range[1] - range[0] <= 1 ? 0.0F : (at - range[0]) / (float) (range[1] - range[0] - 1);
			return colorAt(stops, t);
		}, bold);
	}

	/** The colour of the letter {@code at} (counted from the line's start) in a range {start, end}. */
	public interface LetterColor {
		int at(int at, int[] range);
	}

	/** The line with the letters of these ranges in new colours; text, hover and click actions stay as they are. */
	public static Component recolor(Component line, List<int[]> ranges, LetterColor color, boolean bold) {
		MutableComponent out = Component.empty();
		int[] position = {0};
		line.visit((style, text) -> {
			int start = position[0];
			StringBuilder run = new StringBuilder();
			// Letters of one colour stay one piece of text.
			int runColor = -1;
			for (int i = 0; i <= text.length(); i++) {
				int[] range = i < text.length() ? rangeAt(ranges, start + i) : null;
				int next = range == null ? -1 : color.at(start + i, range) & 0xFFFFFF;
				if (!run.isEmpty() && (i == text.length() || next != runColor)) {
					Style styled = runColor < 0 ? style : style.withColor(TextColor.fromRgb(runColor));
					out.append(Component.literal(run.toString()).withStyle(runColor >= 0 && bold ? styled.withBold(true) : styled));
					run.setLength(0);
				}
				if (i < text.length()) {
					run.append(text.charAt(i));
					runColor = next;
				}
			}
			position[0] = start + text.length();
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	private static int[] rangeAt(List<int[]> ranges, int at) {
		for (int[] range : ranges) {
			if (at >= range[0] && at < range[1]) {
				return range;
			}
		}
		return null;
	}
}
