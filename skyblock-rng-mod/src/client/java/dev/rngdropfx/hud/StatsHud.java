package dev.rngdropfx.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A small bar with frames per second, ping and the server's ticks per second, each with a coloured
 * dot: green is good, yellow so-so, red bad. In the menu's colours; place and size from the HUD editor.
 * Hidden while the debug screen (F3) shows the same, while the HUD is hidden (F1), during MovieMode
 * films and while a drop scene plays.
 */
public final class StatsHud {
	public static final int HEIGHT = 15;
	private static final int GAP = 9;

	/** One value of the bar: "144" and "FPS". */
	record Part(String value, String unit, int color) {
	}

	private StatsHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		RngConfig config = RngConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		if (!config.showStatsHud() || minecraft.player == null || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		if (!HudEditorScreen.isOpen() && (AnimationManager.INSTANCE.playsScene() || minecraft.getDebugOverlay().showDebugScreen())) {
			return;
		}
		List<Part> parts = currentParts(minecraft);
		if (parts.isEmpty()) {
			return;
		}
		Font font = minecraft.font;
		int width = width(font, parts);
		HudLayout.Box box = HudLayout.box(HudPart.STATS, minecraft, graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		HudStyle.panel(graphics, 0, 0, width, HEIGHT, 7);
		int cursor = 7;
		for (int i = 0; i < parts.size(); i++) {
			Part part = parts.get(i);
			UiDraw.circle(graphics, cursor + 2.0F, 7.5F, 2.0F, Theme.argb(1.0F, part.color()));
			cursor += 7;
			UiDraw.text(graphics, font, part.value(), cursor, 4, Theme.argb(1.0F, Theme.TEXT));
			cursor += font.width(part.value()) + 2;
			UiDraw.text(graphics, font, part.unit(), cursor, 4, Theme.argb(1.0F, Theme.TEXT_MUTED));
			cursor += font.width(part.unit());
			if (i < parts.size() - 1) {
				Paint.fill(graphics, cursor + GAP / 2, 4, cursor + GAP / 2 + 1, HEIGHT - 4, Theme.argb(1.0F, Theme.LINE_STRONG));
				cursor += GAP;
			}
		}
		graphics.pose().popMatrix();
	}

	/** Width of the bar now, before scaling; with every value switched off, the width it would have with all three. */
	static int width(Minecraft minecraft) {
		List<Part> parts = currentParts(minecraft);
		if (parts.isEmpty()) {
			RngConfig all = new RngConfig();
			parts = parts(all, minecraft.getFps(), 0, 20.0F);
		}
		return width(minecraft.font, parts);
	}

	private static List<Part> currentParts(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		return parts(config, minecraft.getFps(), config.statsPing ? NetStats.ping(minecraft) : -1, NetStats.tps());
	}

	static int width(Font font, List<Part> parts) {
		int width = 7;
		for (Part part : parts) {
			width += 7 + font.width(part.value()) + 2 + font.width(part.unit()) + GAP;
		}
		return width - GAP + 7;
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
