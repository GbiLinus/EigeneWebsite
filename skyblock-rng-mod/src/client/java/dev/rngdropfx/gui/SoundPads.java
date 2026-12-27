package dev.rngdropfx.gui;

import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Listen pads in the Sounds tab: one per tier and one for the reveal of the scenes. A click plays that
 * sound in the chosen style; the pad's bars dance while it plays.
 */
final class SoundPads extends Rows.Row {
	private static final int PAD_HEIGHT = 30;
	private static final int GAP = 4;
	private static final int REVEAL = DropTier.values().length;
	private final float[] hovers = new float[REVEAL + 1];
	/** Menu time of each pad's last click; negative: never. */
	private final float[] played = new float[REVEAL + 1];

	SoundPads(String title) {
		super(title, tierNames());
		java.util.Arrays.fill(played, -10.0F);
	}

	private static String tierNames() {
		StringBuilder text = new StringBuilder();
		for (DropTier tier : DropTier.values()) {
			text.append(Component.translatable(tier.translationKey()).getString()).append(' ');
		}
		return text.toString();
	}

	/** As many side by side as leave room for the longest name. */
	private static int columns(int width) {
		return width >= 800 ? 6 : width >= 412 ? 3 : 2;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		int rows = (REVEAL + 1 + columns(width) - 1) / columns(width);
		return 8 + rows * PAD_HEIGHT + (rows - 1) * GAP;
	}

	private int padAt(double mouseX, double mouseY) {
		int columns = columns(w);
		int padWidth = (w - 8 - (columns - 1) * GAP) / columns;
		for (int i = 0; i <= REVEAL; i++) {
			int px = x + 4 + (i % columns) * (padWidth + GAP);
			int py = y + 4 + (i / columns) * (PAD_HEIGHT + GAP);
			if (mouseX >= px && mouseX < px + padWidth && mouseY >= py && mouseY < py + PAD_HEIGHT) {
				return i;
			}
		}
		return -1;
	}

	private static int color(int pad) {
		return pad == REVEAL ? 0x7FE7FF : DropTier.values()[pad].color();
	}

	private static String name(int pad) {
		String key = pad == REVEAL ? "rngdropfx.menu.sound_pad.reveal" : DropTier.values()[pad].translationKey();
		return Component.translatable(key).getString();
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		Font font = ui.font();
		int columns = columns(w);
		int padWidth = (w - 8 - (columns - 1) * GAP) / columns;
		int under = hovered ? padAt(mouseX, mouseY) : -1;
		float now = ui.time();
		for (int i = 0; i <= REVEAL; i++) {
			int px = x + 4 + (i % columns) * (padWidth + GAP);
			int py = y + 4 + (i / columns) * (PAD_HEIGHT + GAP);
			int color = color(i);
			hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
			float since = now - played[i];
			// A flash when clicked, fading over a second and a half.
			float playing = since >= 0.0F && since < 1.6F ? 1.0F - since / 1.6F : 0.0F;
			UiDraw.panel(graphics, px, py, px + padWidth, py + PAD_HEIGHT, 5,
					Theme.argb(1.0F, Theme.mix(Theme.TILE, color, 0.08F + 0.08F * hovers[i] + 0.18F * playing)),
					Theme.argb(1.0F, Theme.mix(Theme.LINE, color, 0.35F + 0.4F * Math.max(hovers[i], playing))));
			Paint.fillGradient(graphics, px + 2, py + 1, px + padWidth - 2, py + 10, Theme.argb(0.12F + 0.1F * playing, color), Theme.argb(0.0F, color));
			UiDraw.roundRect(graphics, px + 4, py + 6, px + 6, py + PAD_HEIGHT - 6, 1, Theme.argb(0.9F, color));
			// Five small bars: still, or dancing while the sound plays.
			int barsLeft = px + padWidth - 22;
			for (int b = 0; b < 5; b++) {
				float wave = playing > 0.0F ? (float) Math.abs(Math.sin(now * (9.0F + b * 2.3F) + b * 1.7F)) * playing : 0.0F;
				int height = 2 + Math.round(wave * 12.0F) + (playing > 0.0F ? 0 : Math.round(hovers[i] * (b % 2 == 0 ? 3.0F : 5.0F)));
				int bx = barsLeft + b * 3;
				Paint.fill(graphics, bx, py + PAD_HEIGHT / 2 + 7 - height, bx + 2, py + PAD_HEIGHT / 2 + 7,
						Theme.argb(0.45F + 0.55F * Math.max(playing, hovers[i]), color));
			}
			String label = UiDraw.ellipsize(font, name(i), padWidth - 35);
			int textColor = Theme.mix(Theme.TEXT_SUB, Theme.TEXT, Math.max(hovers[i], playing));
			UiDraw.text(graphics, font, label, px + 11, py + 6, Theme.argb(1.0F, textColor));
			UiDraw.text(graphics, font, "▶", px + 11, py + 17, Theme.argb(0.6F + 0.4F * hovers[i], color));
			if (under == i && !label.equals(name(i))) {
				ui.tooltip(Component.literal(name(i)), mouseX, mouseY);
			}
		}
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		int pad = padAt(mouseX, mouseY);
		if (pad < 0 || button != 0) {
			return false;
		}
		played[pad] = ui.time();
		if (pad == REVEAL) {
			AnimationManager.INSTANCE.previewReveal();
		} else {
			AnimationManager.INSTANCE.previewSound(DropTier.values()[pad]);
		}
		return true;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return padAt(mouseX, mouseY) >= 0;
	}
}
