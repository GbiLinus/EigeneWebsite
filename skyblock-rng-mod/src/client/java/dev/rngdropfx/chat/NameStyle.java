package dev.rngdropfx.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Your own name in a look of your own (colours, effect and motion, see {@link TextFx}): in the chat, the tab list,
 * tooltips and name tags, with the SkyBlock level and the rank in front of it if you like ("[283] [MVP+] "). The server
 * sends everyone your name as before; only games with this mod draw it so: yours, and those of other players with the mod
 * if you share your look (see {@link dev.rngdropfx.users.ModUsers}). The rest of each line (hover and click actions
 * included) stays as it was.
 */
public final class NameStyle {
	/** A rank tag right before the name: "[MVP+] ", "[VIP] ", "[YOUTUBE] ", "[MVP++] ". */
	private static final Pattern RANK_BEFORE = Pattern.compile("\\[[A-Z]{2,8}\\+{0,2}] $");
	/** Only what players have: no "[NPC]" and no "[BOSS]". */
	private static final Pattern PLAYER_RANK_BEFORE = Pattern.compile("\\[(?:(?:VIP|MVP)\\+{0,2}|YOUTUBE|GM|ADMIN)] $");
	/** The SkyBlock level before rank and name, with an emblem between them or without: "[283] ", "[283] ♲ ". */
	private static final Pattern LEVEL_BEFORE = Pattern.compile("(\\[\\d{1,3}])(?: [^\\s\\[\\]\\w]{1,3})? $");
	/** The farthest the two may reach in front of the name. */
	private static final int BEFORE = 24;

	/** Colours to start from. */
	public enum Preset {
		ICE(0x2B5BD7, 0x8FA8DA, 0xF4F7FF),
		FIRE(0xD7261E, 0xFF8A00, 0xFFE36E),
		TOXIC(0x0E9F4F, 0x6DE34A, 0xE4FF7A),
		AMETHYST(0x6A2FE0, 0xB45CF2, 0xF2B8FF),
		GOLD(0xB07A12, 0xF2C94C, 0xFFF6D2),
		OCEAN(0x0B4FB3, 0x2EA8E8, 0x9BF2FF),
		SUNSET(0xE0325A, 0xFF7A45, 0xFFD36B),
		CANDY(0xFF6BD5, 0xB98CFF, 0x6FD8FF),
		GALAXY(0x3A1E8C, 0x8A3FFC, 0xFF5FC8, 0xFFC7F2),
		AURORA(0x19C6B7, 0x4FE08A, 0x58A6FF, 0xA66BFF),
		BLOOD(0x5A0010, 0xC4122F, 0xFF5A5F),
		RAINBOW((int[]) null);

		private final int[] stops;

		Preset(int... stops) {
			this.stops = stops;
		}

		public String translationKey() {
			return "rngdropfx.name_style." + name().toLowerCase(Locale.ROOT);
		}

		/** The colours; null for the rainbow. */
		public int[] stops() {
			return stops;
		}
	}

	/** How a tag in front of the name is drawn. */
	public enum Part {
		/** As the server sent it. */
		PLAIN,
		/** In the look of the name. */
		NAME,
		/** In its own look. */
		OWN;

		public String translationKey() {
			return "rngdropfx.name_style.part." + name().toLowerCase(Locale.ROOT);
		}

		public static Part parse(String name, Part fallback) {
			for (Part part : values()) {
				if (part.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return part;
				}
			}
			return fallback;
		}
	}

	/** The signs to put before or behind the name; the first is none. */
	public static final List<String> SYMBOLS = List.of("", "✦", "★", "✪", "❤", "⚡", "☠", "⚔", "♛", "❄", "☀", "☾", "✿", "∞", "◆", "✧");

	/**
	 * Everything that makes up the look of a name.
	 *
	 * @param rank   the look of the rank tag, null to leave it as it is
	 * @param level  the look of the level, null to leave it as it is
	 * @param joined rank and name are one text whose colours run through both
	 * @param before a sign before the name, or empty
	 * @param after  a sign behind the name, or empty
	 */
	public record Looks(TextLook name, TextLook rank, TextLook level, boolean joined, String before, String after) {
		public static Looks of(RngConfig config) {
			TextLook name = config.nameLook.look();
			Part rank = Part.parse(config.nameRank, Part.NAME);
			Part level = Part.parse(config.nameLevel, Part.PLAIN);
			return new Looks(name, rank == Part.PLAIN ? null : rank == Part.NAME ? name : config.rankLook.look(),
					level == Part.PLAIN ? null : level == Part.NAME ? name : config.levelLook.look(), rank == Part.NAME, config.nameSymbolBefore, config.nameSymbolAfter);
		}
	}

	/** Where your name stands, and the tags before it; -1 for a tag that is not there. */
	record Place(int level, int levelEnd, int rank, int name, int end) {
	}

	private NameStyle() {
	}

	/** Your name as the game knows it, or empty. */
	public static String ownName() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft == null || minecraft.getUser() == null ? "" : minecraft.getUser().getName();
	}

	/** The line with your name in the chosen look; the same line when the setting is off or the name is not in it. */
	public static Component style(Component line) {
		return style(line, null);
	}

	/**
	 * As above, with something behind your name.
	 *
	 * @param tail null for nothing
	 */
	public static Component style(Component line, Component tail) {
		RngConfig config = RngConfig.get();
		if (!config.nameLook.on && tail == null || line == null) {
			return line;
		}
		return apply(line, ownName(), config.nameLook.on ? Looks.of(config) : null, tail);
	}

	/** As {@link #style}, for tooltips. */
	public static Component styleElsewhere(Component line) {
		return RngConfig.get().nameEverywhere ? style(line) : line;
	}

	/** Whether this is a rank or a level ("[MVP+] ", "[283] ") or the name of a channel ("Party > "), behind which a player's name stands. */
	public static boolean introduced(String text, int name) {
		String before = text.substring(Math.max(0, name - BEFORE), name);
		return before.endsWith("> ") || PLAYER_RANK_BEFORE.matcher(before).find() || LEVEL_BEFORE.matcher(before).find();
	}

	/** The line as it looks with the chosen look, also while the setting is off; for the preview in the menu. */
	public static Component preview(Component line, String name) {
		return apply(line, name, Looks.of(RngConfig.get()));
	}

	/** Where the name stands in this text: whole words only, so "Lost_Linus2" is not "Lost_Linus". */
	static List<Place> places(String text, String name) {
		List<Place> places = new ArrayList<>();
		if (text == null || name == null || name.isEmpty()) {
			return places;
		}
		int from = 0;
		while (true) {
			int start = text.indexOf(name, from);
			if (start < 0) {
				return places;
			}
			int end = start + name.length();
			boolean wordBefore = start > 0 && isNameChar(text.charAt(start - 1));
			boolean wordAfter = end < text.length() && isNameChar(text.charAt(end));
			if (!wordBefore && !wordAfter) {
				int base = Math.max(from, start - BEFORE);
				String before = text.substring(base, start);
				Matcher rank = RANK_BEFORE.matcher(before);
				int rankAt = rank.find() ? rank.start() : -1;
				Matcher level = LEVEL_BEFORE.matcher(rankAt < 0 ? before : before.substring(0, rankAt));
				boolean leveled = level.find();
				places.add(new Place(leveled ? base + level.start(1) : -1, leveled ? base + level.end(1) : -1, rankAt < 0 ? -1 : base + rankAt, start, end));
			}
			from = end;
		}
	}

	private static boolean isNameChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** The line with the name in its looks; every other part keeps its own style. */
	static Component apply(Component line, String name, Looks looks) {
		return apply(line, name, looks, null);
	}

	/**
	 * As above, with something behind the first place of the name.
	 *
	 * @param looks how the name looks; null to leave it as it is
	 * @param tail  what comes behind the name (and its sign); null for nothing
	 */
	public static Component apply(Component line, String name, Looks looks, Component tail) {
		if (name == null || name.isEmpty()) {
			return line;
		}
		String plain = line.getString();
		if (!plain.contains(name)) {
			return line;
		}
		List<Place> places = places(plain, name);
		if (places.isEmpty()) {
			return line;
		}
		if (looks == null) {
			return tail == null ? line : withSigns(line, places.getFirst(), null, tail);
		}
		List<TextFx.Span> spans = new ArrayList<>();
		for (Place place : places) {
			if (looks.level != null && place.level >= 0) {
				spans.add(new TextFx.Span(place.level, place.levelEnd, looks.level, 0));
			}
			boolean ranked = looks.rank != null && place.rank >= 0;
			if (ranked && !looks.joined) {
				spans.add(new TextFx.Span(place.rank, place.name - 1, looks.rank, 0));
			}
			spans.add(new TextFx.Span(ranked && looks.joined ? place.rank : place.name, place.end, looks.name, 0));
		}
		Component styled = TextFx.apply(line, spans);
		return looks.before.isEmpty() && looks.after.isEmpty() && tail == null ? styled : withSigns(styled, places.getFirst(), looks, tail);
	}

	/** The signs beside the first name of the line, in the name's look, and what comes behind them. */
	private static Component withSigns(Component line, Place place, Looks looks, Component tail) {
		String before = looks == null ? "" : looks.before;
		String after = looks == null ? "" : looks.after;
		MutableComponent out = Component.empty();
		int[] at = {0};
		line.visit((style, text) -> {
			int start = at[0];
			int end = start + text.length();
			int done = 0;
			if (!before.isEmpty() && place.name >= start && place.name < end) {
				done = place.name - start;
				piece(out, text.substring(0, done), style);
				out.append(TextFx.text(before + " ", looks.name, 0));
			}
			if ((!after.isEmpty() || tail != null) && place.end > start && place.end <= end) {
				int cut = place.end - start;
				piece(out, text.substring(done, cut), style);
				if (!after.isEmpty()) {
					out.append(TextFx.text(" " + after, looks.name, 0));
				}
				if (tail != null) {
					out.append(tail);
				}
				done = cut;
			}
			piece(out, text.substring(done), style);
			at[0] = end;
			return java.util.Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	private static void piece(MutableComponent out, String text, Style style) {
		if (!text.isEmpty()) {
			out.append(Component.literal(text).withStyle(style));
		}
	}
}
