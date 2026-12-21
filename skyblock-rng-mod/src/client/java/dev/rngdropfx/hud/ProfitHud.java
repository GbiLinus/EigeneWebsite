package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.profit.ProfitArea;
import dev.rngdropfx.profit.ProfitSession;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.profit.ProfitTrackers;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The profit tracker on the screen: your own tracker while it runs, else the one of the slayer quest or the area
 * you are in, which shows up by itself when you get there. Place and size from the HUD editor.
 */
public final class ProfitHud {
	public static final int WIDTH = 200;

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
		ProfitSession session;
		ProfitArea area;
		String title;
		boolean running;
		if (shown != null) {
			session = shown.session();
			area = shown.area();
			title = shown.title();
			running = shown.running();
		} else if (HudEditorScreen.isOpen()) {
			// In the editor an empty panel shows where it goes.
			session = new ProfitSession(ProfitTrackers.CUSTOM, "", 0L);
			area = null;
			title = "";
			running = false;
		} else {
			return;
		}
		HudLayout.Box box = HudLayout.box(HudPart.PROFIT, minecraft, graphics.guiWidth(), graphics.guiHeight());
		int height = ProfitTable.height(session, area, config.profitRows);
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		HudStyle.panel(graphics, 0, 0, WIDTH, height, 7);
		ProfitTable.draw(graphics, minecraft.font, session, area, title, running, 0, 0, WIDTH, config.profitRows, config.profitInstaSell, 1.0F);
		graphics.pose().popMatrix();
	}

	/** The panel's height now, before scaling. */
	public static int height() {
		ProfitTrackers.Shown shown = ProfitTrackers.shown();
		int rows = RngConfig.get().profitRows;
		if (shown == null) {
			return ProfitTable.height(new ProfitSession(), null, rows);
		}
		return ProfitTable.height(shown.session(), shown.area(), rows);
	}
}
