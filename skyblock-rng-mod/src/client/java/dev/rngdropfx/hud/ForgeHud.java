package dev.rngdropfx.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.forge.ForgeReminder;
import dev.rngdropfx.forge.ForgeState;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The running forges on the screen: only the one that ends next, or all of them. Also draws the reminder's banner.
 * Place and size from the HUD editor.
 */
public final class ForgeHud {
	public static final int WIDTH = 150;
	private static final int ROW = 14;

	private ForgeHud() {
	}

	/** What is shown, the first to end on top; examples while the HUD editor is open and nothing is forged. */
	private static List<ForgeState.Process> rows() {
		List<ForgeState.Process> rows = new ArrayList<>(ForgeState.processes());
		if (rows.isEmpty() && HudEditorScreen.isOpen()) {
			rows.add(example("Refined Titanium", 1, 0L));
			rows.add(example("Drill Motor", 2, 5_400_000L));
		}
		rows.sort(Comparator.comparingLong(process -> process.end));
		return rows;
	}

	private static ForgeState.Process example(String item, int slot, long left) {
		ForgeState.Process process = new ForgeState.Process();
		process.item = item;
		process.slot = slot;
		process.end = System.currentTimeMillis() + left;
		process.start = process.end - 7_200_000L;
		return process;
	}

	/** The panel's height now, before scaling. */
	public static int height() {
		int rows = RngConfig.get().forgeHudList ? Math.max(1, rows().size()) : 1;
		return 6 + rows * ROW;
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		renderPanel(graphics, minecraft);
		// Above the panel: in a narrow window the two meet.
		ForgeReminder.INSTANCE.render(graphics, minecraft.font);
	}

	private static void renderPanel(GuiGraphicsExtractor graphics, Minecraft minecraft) {
		if (!HudPart.FORGE.enabled(RngConfig.get()) || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		if (!HudEditorScreen.isOpen() && (AnimationManager.INSTANCE.playsScene() || minecraft.getDebugOverlay().showDebugScreen())) {
			return;
		}
		List<ForgeState.Process> rows = rows();
		if (rows.isEmpty()) {
			return;
		}
		HudLayout.Box box = HudLayout.box(HudPart.FORGE, minecraft, graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		draw(graphics, minecraft.font, rows, RngConfig.get().forgeHudList);
		graphics.pose().popMatrix();
	}

	private static void draw(GuiGraphicsExtractor graphics, Font font, List<ForgeState.Process> rows, boolean list) {
		long now = System.currentTimeMillis();
		int shown = list ? rows.size() : 1;
		HudStyle.panel(graphics, 0, 0, WIDTH, 6 + shown * ROW, 7);
		int ready = 0;
		for (ForgeState.Process process : rows) {
			ready += process.ready(now) ? 1 : 0;
		}
		for (int i = 0; i < shown; i++) {
			ForgeState.Process process = rows.get(i);
			int y = 3 + i * ROW;
			boolean done = process.ready(now);
			String name = process.item;
			String time = done ? Component.translatable("rngdropfx.forge.ready").getString() : ForgeReminder.left(process.remaining(now));
			if (!list && ready > 1) {
				name = Component.translatable("rngdropfx.forge.hud.ready", ready).getString();
				time = "";
			} else if (!list && rows.size() > 1) {
				time += " +" + (rows.size() - 1);
			}
			ItemImages.draw(graphics, process.item, ForgeReminder.fallback(), 13.0F, y + 7.0F, 12.0F);
			int timeWidth = font.width(time);
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, WIDTH - 34 - timeWidth), 23, y + 3, Theme.argb(1.0F, Theme.TEXT));
			UiDraw.text(graphics, font, time, WIDTH - 7 - timeWidth, y + 3,
					Theme.argb(1.0F, done ? Theme.SUCCESS : Theme.mix(ForgeReminder.COLOR, 0xFFFFFF, 0.3F)));
		}
	}
}
