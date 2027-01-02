package dev.rngdropfx.gui;

import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A live level meter of the microphone, so the player sees it is heard before a drop comes. */
final class MicMeter extends Rows.SettingRow {
	private float level;
	private float peak;

	MicMeter(String title, String description) {
		super(title, description);
	}

	@Override
	int controlWidth(RngMenuScreen ui) {
		return 96;
	}

	@Override
	void renderControl(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		ClipRecorder.Status status = ClipRecorder.INSTANCE.status();
		float target = status.mic() == ClipRecorder.MicState.RECORDING ? (float) Math.min(1.0, Math.sqrt(status.micLevel() * 1.6)) : 0.0F;
		level = target > level ? target : UiDraw.approach(level, target, ui.dt(), 6.0F);
		peak = Math.max(level, peak - ui.dt() * 0.6F);
		int barTop = cy + 3;
		UiDraw.roundRect(graphics, cx, barTop, cx + 96, barTop + 6, 3, Theme.argb(1.0F, Theme.LINE_STRONG));
		int filled = Math.round(96 * level);
		if (filled > 2) {
			int color = level > 0.85F ? Theme.DANGER : level > 0.6F ? Theme.WARNING : Theme.SUCCESS;
			UiDraw.roundRect(graphics, cx, barTop, cx + filled, barTop + 6, 3, Theme.argb(1.0F, color));
		}
		int peakX = cx + Math.round(95 * peak);
		if (peak > 0.02F) {
			Paint.fill(graphics, peakX, barTop, peakX + 1, barTop + 6, Theme.argb(0.8F, 0xFFFFFF));
		}
	}

	@Override
	boolean highlights() {
		return false;
	}
}
