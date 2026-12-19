package dev.rngdropfx.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A small bar with frames per second, ping and the server's ticks per second, each with a coloured
 * dot: green is good, yellow so-so, red bad. Hidden while the debug screen (F3) shows the same, while
 * the HUD is hidden (F1), during MovieMode films and while a drop scene plays.
 */
public final class StatsHud {
	private static final int MARGIN = 4;
	private static final int HEIGHT = 14;
	private static final int GAP = 9;

	/** One value of the bar: "144" and "FPS". */
	record Part(String value, String unit, int color) {
	}

	private StatsHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		RngConfig config = RngConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		if (!config.statsHud || minecraft.player == null || MovieHud.isHidden() || dev.rngdropfx.fx.AnimationManager.INSTANCE.playsScene() || minecraft.gui.hud.isHidden()
				|| minecraft.getDebugOverlay().showDebugScreen()) {
			return;
		}
		List<Part> parts = parts(config, minecraft.getFps(), config.statsPing ? NetStats.ping(minecraft) : -1, NetStats.tps());
		if (parts.isEmpty()) {
			return;
		}
		Font font = minecraft.font;
		int width = 6;
		for (Part part : parts) {
			width += 7 + font.width(part.value()) + 2 + font.width(part.unit()) + GAP;
		}
		width = width - GAP + 6;
		HudCorner corner = config.statsHudCornerValue();
		int x = corner.x(graphics.guiWidth(), width, MARGIN);
		int y = corner.y(graphics.guiHeight(), HEIGHT, MARGIN);
		int accent = Theme.hudThemed() ? Theme.accent() : Theme.LINE_STRONG;
		UiDraw.roundRect(graphics, x, y, x + width, y + HEIGHT, 7, Theme.argb(0.72F, Theme.PANEL));
		UiDraw.roundBorder(graphics, x, y, x + width, y + HEIGHT, 7, Theme.argb(0.55F, Theme.mix(Theme.LINE_STRONG, accent, 0.45F)));
		int cursor = x + 6;
		for (int i = 0; i < parts.size(); i++) {
			Part part = parts.get(i);
			UiDraw.circle(graphics, cursor + 2.0F, y + 7.0F, 2.0F, Theme.argb(1.0F, part.color()));
			cursor += 7;
			UiDraw.text(graphics, font, part.value(), cursor, y + 3, Theme.argb(1.0F, Theme.TEXT));
			cursor += font.width(part.value()) + 2;
			UiDraw.text(graphics, font, part.unit(), cursor, y + 3, Theme.argb(1.0F, Theme.TEXT_MUTED));
			cursor += font.width(part.unit());
			if (i < parts.size() - 1) {
				graphics.fill(cursor + GAP / 2, y + 4, cursor + GAP / 2 + 1, y + HEIGHT - 4, Theme.argb(0.6F, Theme.LINE_STRONG));
				cursor += GAP;
			}
		}
	}

	/** The values the settings ask for, with their colours; -1 or NaN shows a dash. */
	static List<Part> parts(RngConfig config, int fps, int ping, float tps) {
		List<Part> parts = new ArrayList<>(3);
		if (config.statsFps) {
			parts.add(new Part(String.valueOf(Math.max(0, fps)), "FPS", fpsColor(fps)));
		}
		if (config.statsPing) {
			parts.add(new Part(ping < 0 ? "–" : String.valueOf(ping), "ms", pingColor(ping)));
		}
		if (config.statsTps) {
			parts.add(new Part(Float.isNaN(tps) ? "–" : String.format(Locale.ROOT, "%.1f", tps), "TPS", tpsColor(tps)));
		}
		return parts;
	}

	static int fpsColor(int fps) {
		return fps >= 60 ? Theme.SUCCESS : fps >= 30 ? Theme.WARNING : Theme.DANGER;
	}

	static int pingColor(int ping) {
		if (ping < 0) {
			return Theme.TEXT_FAINT;
		}
		return ping <= 80 ? Theme.SUCCESS : ping <= 180 ? Theme.WARNING : Theme.DANGER;
	}

	static int tpsColor(float tps) {
		if (Float.isNaN(tps)) {
			return Theme.TEXT_FAINT;
		}
		return tps >= 18.5F ? Theme.SUCCESS : tps >= 14.0F ? Theme.WARNING : Theme.DANGER;
	}
}
