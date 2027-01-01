package dev.rngdropfx.ui;

import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.mixin.FontAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * The letters of the mod's own windows: smooth ones, or the game's pixels. The smooth font is there once for every size
 * of the interface, each drawn so that one dot of a letter is one dot of the screen, so nothing is ever scaled and the
 * edges stay sharp. Signs it does not have come from the game's font. Whoever measures and draws with the font from
 * {@link #get} needs to know nothing of this.
 */
public final class UiFont {
	/** The font of the menu. */
	public enum Look {
		PIXEL, MODERN;

		public String translationKey() {
			return "rngdropfx.menu_font." + name().toLowerCase(Locale.ROOT);
		}

		/** "SMOOTH" was the default from 7.1 to 7.3 and stands in every settings file of those versions, so it means no choice. */
		public static Look parse(String name) {
			return "MODERN".equalsIgnoreCase(name == null ? "" : name.trim()) ? MODERN : PIXEL;
		}
	}

	private static final int SMALLEST = 2;
	private static final int LARGEST = 8;
	static final FontDescription LABEL = named("label");
	private static final FontDescription BOLD = named("bold");
	private static final FontDescription TITLE = named("title");
	private static final FontDescription[] PLAIN_SIZES = sizes("ui_");
	private static final FontDescription[] BOLD_SIZES = sizes("ui_bold_");
	private static final FontDescription[] TITLE_SIZES = sizes("ui_title_");

	private static Font smooth;
	private static Font.Provider source;

	private UiFont() {
	}

	private static FontDescription named(String name) {
		return new FontDescription.Resource(Identifier.fromNamespaceAndPath("rngdropfx", name));
	}

	private static FontDescription[] sizes(String name) {
		FontDescription[] sizes = new FontDescription[LARGEST + 1];
		for (int i = SMALLEST; i <= LARGEST; i++) {
			sizes[i] = named(name + i);
		}
		return sizes;
	}

	/** The size of the interface now, as far as the smooth font knows it; 0 if it is too small for smooth letters. */
	static int size() {
		int scale = Minecraft.getInstance().getWindow().getGuiScale();
		return scale < SMALLEST ? 0 : Math.min(LARGEST, scale);
	}

	/** Changes whenever text has to be measured anew: with the chosen font and with the size of the interface. */
	public static int version() {
		return Look.parse(RngConfig.get().menuFont) == Look.PIXEL ? 0 : size();
	}

	/** The font for the mod's windows. */
	public static Font get() {
		Font game = Minecraft.getInstance().font;
		if (version() == 0) {
			return game;
		}
		Font.Provider provider = ((FontAccessor) game).rngdropfx$provider();
		if (smooth == null || source != provider) {
			source = provider;
			smooth = new Font(new Font.Provider() {
				@Override
				public GlyphSource glyphs(FontDescription font) {
					return provider.glyphs(translated(font));
				}

				@Override
				public EffectGlyph effect() {
					return provider.effect();
				}
			});
		}
		return smooth;
	}

	private static FontDescription translated(FontDescription font) {
		int size = Math.max(SMALLEST, size());
		if (font.equals(FontDescription.DEFAULT) || font == LABEL) {
			return PLAIN_SIZES[size];
		}
		return font == BOLD ? BOLD_SIZES[size] : font == TITLE ? TITLE_SIZES[size] : font;
	}

	private static boolean smooth(Font font) {
		return font == smooth && smooth != null;
	}

	/** A text in strong letters: a cut of its own in the smooth font, doubled pixels in the game's. */
	public static MutableComponent bold(Font font, String text) {
		return Component.literal(text).withStyle(smooth(font) ? Style.EMPTY.withFont(BOLD) : Style.EMPTY.withBold(true));
	}

	/** A heading: larger in the smooth font, bold in the game's. */
	public static MutableComponent title(Font font, String text) {
		return smooth(font) ? Component.literal(text).withStyle(Style.EMPTY.withFont(TITLE)) : Component.literal(text).withStyle(ChatFormatting.BOLD);
	}

	/** How much higher a heading is than a line of text. */
	public static int titleExtra(Font font) {
		return smooth(font) ? 4 : 0;
	}
}
