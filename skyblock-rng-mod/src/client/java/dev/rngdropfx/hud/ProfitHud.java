package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.profit.ProfitSession;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The profit tracker on the screen: your own tracker while it runs, else the one of what you do. It slides in when you
 * start (mining diamonds, fishing, a slayer quest) and out again some seconds after you stopped. Place and size from the HUD editor.
 */
public final class ProfitHud {
	public static final int WIDTH = 200;

	private static final float FADE_SECONDS = 0.25F;
	private static final ProfitTrackers.Shown EMPTY = new ProfitTrackers.Shown("", null, new ProfitSession(ProfitTrackers.CUSTOM, "", 0L), false, true, "");
	private static ProfitTrackers.Shown last;
	private static float strength;
	private static long drawnAt;

	private ProfitHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		RngConfig config = RngConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		if (!config.profitHud || !config.customHud || minecraft.player == null || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		if (!HudEditorScreen.isOpen() && (AnimationManager.INSTANCE.playsScene() || minecraft.getDebugOverlay().showDebugScreen())) {
			return;
		}
		ProfitTrackers.Shown shown = ProfitTrackers.shown();
		long now = System.nanoTime();
		float step = Math.min(0.1F, (now - drawnAt) / 1.0E9F) / FADE_SECONDS;
		drawnAt = now;
		if (shown != null) {
			last = shown;
			strength = Math.min(1.0F, strength + step);
		} else if (HudEditorScreen.isOpen()) {
			// In the editor an empty panel shows where it goes.
			last = EMPTY;
			strength = 1.0F;
		} else {
			// It slides out as it came in, still showing what it counted.
			strength = Math.max(0.0F, strength - step);
			if (strength <= 0.0F || last == null) {
				last = null;
				return;
			}
		}
		ProfitSession session = last.session();
		HudLayout.Box box = HudLayout.box(HudPart.PROFIT, minecraft, graphics.guiWidth(), graphics.guiHeight());
		int height = ProfitTable.height(session, last.tracker(), config.profitRows, !last.extra().isEmpty());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		float in = UiDraw.easeOut(strength);
		// From the nearer side of the screen.
		boolean left = box.x() + WIDTH * box.scale() / 2.0F < graphics.guiWidth() / 2.0F;
		graphics.pose().translate((left ? -1.0F : 1.0F) * (1.0F - in) * (WIDTH * box.scale() + 12.0F + (left ? box.x() : graphics.guiWidth() - box.x() - WIDTH * box.scale())), 0.0F);
		graphics.pose().scale(box.scale(), box.scale());
		HudStyle.panel(graphics, 0, 0, WIDTH, height, 7);
		ProfitTable.draw(graphics, minecraft.font, session, last.tracker(), last.title(), last.running(), 0, 0, WIDTH, config.profitRows, config.profitInstaSell,
				last.extra(), 1.0F);
		graphics.pose().popMatrix();
	}

	/** The panel's height now, before scaling. */
	public static int height() {
		ProfitTrackers.Shown shown = ProfitTrackers.shown();
		if (shown == null) {
			shown = last == null ? EMPTY : last;
		}
		return ProfitTable.height(shown.session(), shown.tracker(), RngConfig.get().profitRows, !shown.extra().isEmpty());
	}
}
