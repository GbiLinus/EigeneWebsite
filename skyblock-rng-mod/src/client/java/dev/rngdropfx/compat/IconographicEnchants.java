package dev.rngdropfx.compat;

import java.util.Optional;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.tools.MaxEnchants;
import dev.rngdropfx.tools.MaxEnchants.Mode;
import dev.rngdropfx.ui.Theme;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Maxed enchantments in the tooltips of the mod Iconographic. It takes the lines of a tooltip apart and builds every
 * enchantment anew, as a name with its level on a small plate, so the colours of {@link MaxEnchants} would be lost. Its
 * finished enchantments pass through here (see the mixins in {@code dev.rngdropfx.mixin.compat}); nothing of that mod is
 * needed to build or run this one.
 */
public final class IconographicEnchants {
	/** Letters coloured so far in this tooltip, so the rainbow runs on from one enchantment to the next. */
	private static int place;

	private IconographicEnchants() {
	}

	/** A new tooltip begins. */
	public static void begin() {
		place = 0;
	}

	/** One of its maxed enchantments in the look chosen for them; the same one if they are left alone. */
	public static Component maxed(Component enchant, boolean ultimate) {
		RngConfig config = RngConfig.get();
		Mode mode = Mode.parse(config.maxEnchants);
		if (enchant == null || mode == Mode.OFF || ultimate && !config.maxEnchantsUltimate) {
			return enchant;
		}
		int own = Theme.parseHex(config.maxEnchantsColor).orElse(0xFFC83D);
		float moved = MaxEnchants.seconds() * Math.max(0.0F, Math.min(4.0F, config.maxEnchantsSpeed));
		int[] at = {place};
		Component colored = paint(enchant, index -> MaxEnchants.letter(mode, own, index, 0, moved), config.maxEnchantsBold, at);
		place = at[0];
		return colored;
	}

	/** The colour of the letter with this number. */
	interface Colors {
		int at(int index);
	}

	/**
	 * Colours names and the plates behind the levels. What is written on a plate stays white: Iconographic gives that text a
	 * shadow of its own, and nothing else.
	 *
	 * @param at the number of the first letter; afterwards that of the next one
	 */
	static Component paint(Component enchant, Colors colors, boolean bold, int[] at) {
		MutableComponent out = Component.empty();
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
				Style own = plain.withColor(colors.at(at[0]));
				// Bold makes a letter wider, and the pieces of a plate must keep their width.
				out.append(Component.literal(Character.toString(letter)).withStyle(bold && !piece(letter) ? own.withBold(true) : own));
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
