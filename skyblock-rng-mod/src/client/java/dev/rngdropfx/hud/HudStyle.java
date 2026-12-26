package dev.rngdropfx.hud;

import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The look of the menu for the HUD: the same dark window colour, outline, soft shadow and accent glow
 * line along the top as the menu window, slots like the menu's cards, and labels like its section titles.
 * The accent is the one chosen in the Design tab (rainbow too).
 */
public final class HudStyle {
	private HudStyle() {
	}

	/** A panel like the menu window. */
	public static void panel(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int radius) {
		int accent = Theme.accent();
		UiDraw.shadow(graphics, x1, y1, x2, y2, radius, 0.45F);
		UiDraw.roundRect(graphics, x1, y1, x2, y2, radius, Theme.argb(0.94F, Theme.PANEL));
		int sheen = Math.min(14, (y2 - y1) / 2);
		boolean colourful = Theme.colourful();
		Paint.fillGradient(graphics, x1 + 2, y1 + 2, x2 - 2, y1 + sheen, Theme.argb(colourful ? 0.2F : 0.14F, accent), Theme.argb(0.0F, accent));
		UiDraw.roundBorder(graphics, x1, y1, x2, y2, radius,
				Theme.argb(1.0F, colourful ? Theme.mix(Theme.LINE_STRONG, accent, 0.3F) : Theme.LINE_STRONG));
		UiDraw.accentLine(graphics, x1 + Math.min(8, (x2 - x1) / 4), x2 - Math.min(8, (x2 - x1) / 4), y1, 0.9F, accent);
	}

	/** A slot like a card of the menu. */
	public static void slot(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2) {
		UiDraw.tile(graphics, x1, y1, x2, y2, Theme.argb(1.0F, Theme.TILE), Theme.argb(1.0F, Theme.LINE));
	}

	/** A section label like the menu's: an accent dot and spaced capitals. */
	public static void label(GuiGraphicsExtractor graphics, Font font, String text, int x, int y) {
		Paint.fill(graphics, x, y + 3, x + 2, y + 5, Theme.argb(1.0F, Theme.accent()));
		UiDraw.label(graphics, font, text, x + 5, y, Theme.argb(1.0F, Theme.TEXT_MUTED));
	}
}
