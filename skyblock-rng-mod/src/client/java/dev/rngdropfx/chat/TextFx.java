package dev.rngdropfx.chat;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import dev.rngdropfx.ui.Theme;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Moving text: colours that run, breathe or sparkle and letters that bounce or shake. A letter's colour
 * carries a mark with its look and its place, and the game's font asks for the colour and the place of every
 * marked letter while it draws it (see FontFxMixin). So the text itself is made once and moves wherever the game
 * shows it: chat, tab list, tooltips, name tags. Where the mark is lost, the letter keeps its resting colour.
 */
public final class TextFx {
	/** What the colours do. */
	public enum Effect {
		NONE, WAVE, PULSE, CHROMA, SHINE, FLASH, SPARKLE;

		public String translationKey() {
			return "rngdropfx.fx.effect." + name().toLowerCase(Locale.ROOT);
		}

		public static Effect parse(String name) {
			for (Effect effect : values()) {
				if (effect.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return effect;
				}
			}
			return NONE;
		}
	}

	/** What the letters do. */
	public enum Motion {
		NONE, WAVY, BOUNCE, SHAKE, GLITCH, HEARTBEAT;

		public String translationKey() {
			return "rngdropfx.fx.motion." + name().toLowerCase(Locale.ROOT);
		}

		public static Motion parse(String name) {
			for (Motion motion : values()) {
				if (motion.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return motion;
				}
			}
			return NONE;
		}
	}

	/**
	 * The mark of one letter.
	 *
	 * @param index the letter's number in its text, from 0
	 * @param count how many letters the text has
	 * @param phase where on the line (or tooltip) the text starts, so a light runs on from one text to the next
	 */
	public record Letter(TextLook look, int index, int count, int phase) {
		float along() {
			return count <= 1 ? 0.0F : index / (float) (count - 1);
		}
	}

	/** A colour that can carry a mark; the game's own colours can, by TextColorMixin. */
	public interface Carrier {
		Letter rngdropfx$letter();

		void rngdropfx$mark(Letter letter);
	}

	/** A part of a line that gets a look; the letters are counted from {@code start}. */
	public record Span(int start, int end, TextLook look, int phase) {
	}

	private TextFx() {
	}

	/** The clock of everything that moves, in seconds; starts over every 1000 seconds to stay exact. */
	public static float seconds() {
		return System.nanoTime() / 1_000_000L % 1_000_000L / 1000.0F;
	}

	// ----- Colours -----

	/** The colour of a letter that stands still. */
	public static int resting(TextLook look, Letter letter) {
		if (look.effect() == Effect.CHROMA) {
			return chroma(letter, 0.0F);
		}
		return TextLook.colorAt(look.stops(), letter.along());
	}

	/** The colour of a letter at this time. */
	public static int color(Letter letter, float seconds) {
		TextLook look = letter.look();
		float s = seconds * look.speed();
		int base = TextLook.colorAt(look.stops(), letter.along());
		return switch (look.effect()) {
			case NONE -> base;
			case WAVE -> wave(look.stops(), letter, s);
			case PULSE -> {
				float beat = 0.5F - 0.5F * (float) Math.cos(s * Math.PI * 1.7);
				yield Theme.mix(Theme.mix(base, 0x000000, 0.42F), Theme.mix(base, 0xFFFFFF, 0.40F), beat);
			}
			case CHROMA -> chroma(letter, s);
			case SHINE -> {
				// A soft light that crosses the text, or runs on through a whole tooltip.
				float way = Math.max(26.0F, letter.count() + 12.0F);
				float distance = Math.abs(wrap(letter.phase() + letter.index() - s * 16.0F, way) - way / 2.0F);
				float light = Math.max(0.0F, 1.0F - distance / 4.5F);
				yield lit(base, light * light * 0.9F);
			}
			case FLASH -> Theme.mix(base, 0xFFFFFF, (float) Math.exp(-wrap(s, 1.5F) * 5.0F));
			case SPARKLE -> {
				// Every letter has moments of its own; about one in three is used.
				float own = s * 1.1F + hash(letter.index(), 17) * 7.0F;
				float moment = own - (float) Math.floor(own);
				boolean lit = hash(letter.index() + letter.phase(), (int) Math.floor(own)) < 0.38F;
				float spark = lit ? (float) Math.sin(Math.min(1.0F, moment * 2.2F) * Math.PI) : 0.0F;
				yield Theme.mix(Theme.mix(base, 0x000000, 0.12F), 0xFFFFFF, spark * 0.95F);
			}
		};
	}

	/** The colours travel along the letters, there and back again, so there is never a hard edge. */
	private static int wave(int[] stops, Letter letter, float s) {
		float place = (letter.phase() + letter.index()) / Math.max(14.0F, letter.count() * 1.4F) - s * 0.55F;
		if (stops == null) {
			return Theme.hsv(wrap(place, 1.0F), 0.72F, 1.0F);
		}
		float there = 1.0F - Math.abs(wrap(place, 1.0F) * 2.0F - 1.0F);
		// One colour alone runs between itself and a lighter self.
		return stops.length == 1 ? Theme.mix(stops[0], Theme.mix(stops[0], 0xFFFFFF, 0.65F), there) : TextLook.colorAt(stops, there);
	}

	/** Every hue, running; paler around blue, so it is never mistaken for the plain blue of other enchantments. */
	private static int chroma(Letter letter, float s) {
		float hue = wrap((letter.phase() + letter.index()) * 0.022F - s * 0.22F, 1.0F);
		float blue = Math.max(0.0F, 1.0F - Math.abs(hue - 0.65F) / 0.12F);
		return Theme.hsv(hue, 0.62F - 0.30F * blue, 1.0F);
	}

	/** With a light on it; on letters that are nearly white already it is the rest that darkens. */
	private static int lit(int base, float light) {
		return Theme.luminance(base) < 0.8F ? Theme.mix(base, 0xFFFFFF, light) : Theme.mix(Theme.mix(base, 0x000000, 0.3F), 0xFFFFFF, light);
	}

	// ----- Motions; all in pixels of the interface -----

	/** How far a letter stands to the right of its place. */
	public static float shiftX(Letter letter, float seconds) {
		float s = seconds * letter.look().speed();
		return switch (letter.look().motion()) {
			case SHAKE -> (hash(letter.index(), (int) (s * 20.0F)) - 0.5F) * 1.5F;
			case GLITCH -> glitched(letter, s) ? (hash(letter.index() / 3, (int) (s * 11.0F) + 5) < 0.5F ? -2.0F : 2.0F) : 0.0F;
			default -> 0.0F;
		};
	}

	/** How far a letter stands below its place; above is negative. */
	public static float shiftY(Letter letter, float seconds) {
		float s = seconds * letter.look().speed();
		return switch (letter.look().motion()) {
			case WAVY -> (float) Math.sin(s * 5.0F - letter.index() * 0.6F) * 1.3F;
			case BOUNCE -> {
				float up = (float) Math.sin(s * 4.2F - letter.index() * 0.38F);
				yield up > 0.0F ? -up * 2.6F : 0.0F;
			}
			case SHAKE -> (hash(letter.index() + 31, (int) (s * 20.0F)) - 0.5F) * 1.5F;
			case GLITCH -> glitched(letter, s) && hash(letter.index(), (int) (s * 11.0F) + 9) < 0.3F ? -1.0F : 0.0F;
			default -> 0.0F;
		};
	}

	/** How big a letter is; 1 is its normal size. */
	public static float scale(Letter letter, float seconds) {
		if (letter.look().motion() != Motion.HEARTBEAT) {
			return 1.0F;
		}
		// Two beats, then a rest.
		float beat = wrap(seconds * letter.look().speed(), 1.25F);
		return 1.0F + 0.26F * bump(beat, 0.14F) + 0.17F * bump(beat, 0.42F);
	}

	private static float bump(float at, float middle) {
		float distance = (at - middle) / 0.11F;
		return (float) Math.exp(-distance * distance);
	}

	/** Short disturbances: a few letters jump aside and turn cyan or magenta. */
	static boolean glitched(Letter letter, float s) {
		int moment = (int) (s * 11.0F);
		return hash(moment / 2, 3) < 0.3F && hash(letter.index() / 3, moment) < 0.55F;
	}

	/** The colour with what the motion does to it. */
	public static int shown(Letter letter, float seconds) {
		int color = color(letter, seconds);
		if (letter.look().motion() == Motion.GLITCH) {
			float s = seconds * letter.look().speed();
			if (glitched(letter, s)) {
				return Theme.mix(color, hash(letter.index() / 3, (int) (s * 11.0F) + 5) < 0.5F ? 0x22E6FF : 0xFF2BD0, 0.85F);
			}
		}
		return color;
	}

	private static float wrap(float value, float length) {
		float rest = value % length;
		return rest < 0.0F ? rest + length : rest;
	}

	/** A fixed random number from 0 to 1 for these two. */
	static float hash(int a, int b) {
		int h = a * 0x27D4EB2D ^ b * 0x165667B1;
		h = (h ^ h >>> 15) * 0x85EBCA6B;
		h = (h ^ h >>> 13) * 0xC2B2AE35;
		return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0x1000000;
	}

	// ----- Putting a look on a text -----

	/** The mark on a style's colour, or null. */
	public static Letter letterOf(Style style) {
		return style.getColor() == null ? null : letterOf(style.getColor());
	}

	static Letter letterOf(Object color) {
		return color instanceof Carrier carrier ? carrier.rngdropfx$letter() : null;
	}

	/** A style with the look's colour for this letter, and the mark that lets it move. */
	public static Style styled(Style style, Letter letter) {
		TextLook look = letter.look();
		TextColor color = TextColor.fromRgb(resting(look, letter));
		if (look.moves() && (Object) color instanceof Carrier carrier) {
			carrier.rngdropfx$mark(letter);
		}
		// Through no colour: a style that has the same colour already would keep its own, without the mark.
		Style styled = style.withColor((TextColor) null).withColor(color);
		styled = look.bold() ? styled.withBold(true) : styled;
		styled = look.italic() ? styled.withItalic(true) : styled;
		return look.underline() ? styled.withUnderlined(true) : styled;
	}

	/** A text all in one look. */
	public static MutableComponent text(String text, TextLook look, int phase) {
		MutableComponent out = Component.empty();
		int count = text.codePointCount(0, text.length());
		int[] index = {0};
		text.codePoints().forEach(c -> out.append(Component.literal(Character.toString(c)).withStyle(styled(Style.EMPTY, new Letter(look, index[0]++, count, phase)))));
		return out;
	}

	/** The line with these parts in their looks; text, hover and click actions and all other parts stay as they are. */
	public static Component apply(Component line, List<Span> spans) {
		if (spans.isEmpty()) {
			return line;
		}
		MutableComponent out = Component.empty();
		int[] position = {0};
		line.visit((style, text) -> {
			int start = position[0];
			int from = 0;
			for (int i = 0; i < text.length(); ) {
				Span span = spanAt(spans, start + i);
				if (span == null) {
					i++;
					continue;
				}
				if (i > from) {
					out.append(Component.literal(text.substring(from, i)).withStyle(style));
				}
				int letter = Character.charCount(text.codePointAt(i));
				Letter mark = new Letter(span.look(), start + i - span.start(), span.end() - span.start(), span.phase());
				Style styled = styled(style, mark);
				int to = i + letter;
				// Letters that stand still and share a colour stay one piece of text.
				while (!span.look().moves() && to < text.length() && start + to < span.end()
						&& resting(span.look(), new Letter(span.look(), start + to - span.start(), mark.count(), mark.phase())) == styled.getColor().getValue()) {
					to += Character.charCount(text.codePointAt(to));
				}
				out.append(Component.literal(text.substring(i, to)).withStyle(styled));
				i = to;
				from = to;
			}
			if (from < text.length()) {
				out.append(Component.literal(text.substring(from)).withStyle(style));
			}
			position[0] = start + text.length();
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	private static Span spanAt(List<Span> spans, int at) {
		for (Span span : spans) {
			if (at >= span.start() && at < span.end()) {
				return span;
			}
		}
		return null;
	}
}
