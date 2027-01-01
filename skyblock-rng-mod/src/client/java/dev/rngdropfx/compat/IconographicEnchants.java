package dev.rngdropfx.compat;

import java.util.Optional;

import dev.rngdropfx.chat.LookSettings;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.tools.Enchants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Maxed enchantments, and those one level below, in the tooltips of the mod Iconographic. It takes the lines of a tooltip apart and builds every
 * enchantment anew, as a name with its level on a small plate, so the colours of {@link dev.rngdropfx.tools.MaxEnchants} would be lost. Its
 * finished enchantments pass through here (see the mixins in {@code dev.rngdropfx.mixin.compat}); nothing of that mod is
 * needed to build or run this one.
 */
public final class IconographicEnchants {
	/** Letters coloured so far in this tooltip, so a light runs on from one enchantment to the next. */
	private static int place;
	/** What kind of item the tooltip is for; the highest level can depend on it. */
	private static String type;

	private IconographicEnchants() {
	}

	/** A new tooltip begins, for an item of this type (null if it is not known). */
	public static void begin(String itemType) {
		place = 0;
		type = itemType;
	}

	/** One of its enchantments in the look chosen for its level; the same one if it is left alone. */
	public static Component shown(Component enchant, int level, boolean maxed, boolean ultimate) {
		RngConfig config = RngConfig.get();
		if (enchant == null || ultimate && !config.maxEnchantsUltimate) {
			return enchant;
		}
		LookSettings look = maxed ? config.maxLook : config.nearLook;
		if (!look.on || !maxed && !oneBelow(enchant, level)) {
			return enchant;
		}
		int[] at = {place};
		Component colored = paint(enchant, look.look(), at);
		place = at[0];
		return colored;
	}

	private static boolean oneBelow(Component enchant, int level) {
		return level > 0 && level == Enchants.maxLevel(name(enchant.getString(), level), type) - 1;
	}

	/** The name alone: without the pieces of its plates, which can stand before and between the letters, and without its level. */
	static String name(String enchant, int level) {
		String text = enchant.codePoints().filter(letter -> !piece(letter)).collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
				.toString().trim();
		if (text.endsWith(String.valueOf(level))) {
			return text.substring(0, text.length() - String.valueOf(level).length()).trim();
		}
		for (int length = Math.min(5, text.length() - 1); length > 0; length--) {
			if (Enchants.level(text.substring(text.length() - length)) == level) {
				return text.substring(0, text.length() - length).trim();
			}
		}
		return text;
	}

	/**
	 * Colours names and the plates behind the levels. What is written on a plate stays white: Iconographic gives that text a
	 * shadow of its own, and nothing else. A plate takes part in the colours, but it does not move: its pieces would come apart.
	 *
	 * @param at the number of the first letter; afterwards that of the next one
	 */
	static Component paint(Component enchant, TextLook look, int[] at) {
		TextLook plate = new TextLook(look.stops(), look.effect(), TextFx.Motion.NONE, look.speed(), false, false, false);
		MutableComponent out = Component.empty();
		int first = at[0];
		int count = (int) enchant.getString().codePoints().filter(letter -> !piece(letter)).count();
		enchant.visit((style, text) -> {
			// Built anew, so a moving gradient of its own does not cover the colours.
			Style plain = Style.EMPTY.withFont(style.getFont()).withItalic(style.isItalic()).withBold(style.isBold());
			if (style.getShadowColor() != null) {
				Style onPlate = plain.withShadowColor(style.getShadowColor());
				out.append(Component.literal(text).withStyle(style.getColor() == null ? onPlate : onPlate.withColor(style.getColor())));
				at[0] += text.length();
				return Optional.empty();
			}
			text.codePoints().forEach(letter -> {
				int index = Math.min(at[0] - first, count - 1);
				out.append(Component.literal(Character.toString(letter)).withStyle(TextFx.styled(plain, new TextFx.Letter(piece(letter) ? plate : look, index, count, first))));
				if (!piece(letter)) {
					at[0]++;
				}
			});
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	/** The pieces of its plates, and the gaps between them, have letters of their own from the private area of Unicode. */
	private static boolean piece(int letter) {
		return letter >= 0xE000 && letter <= 0xF8FF;
	}
}
