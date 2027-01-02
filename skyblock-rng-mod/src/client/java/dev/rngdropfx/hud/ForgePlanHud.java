package dev.rngdropfx.hud;

import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.forge.ForgePlan;
import dev.rngdropfx.forge.ForgePlans;
import dev.rngdropfx.forge.ForgeRecipes;
import dev.rngdropfx.forge.ForgeReminder;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The pinned forge plan on the screen: the item, how far its base resources are and which are still missing. */
public final class ForgePlanHud {
	public static final int WIDTH = 170;
	private static final int ROW = 11;
	private static final int ROWS = 8;
	private static ForgePlan.Result listed;
	private static List<ForgePlan.Piece> missing = List.of();

	private ForgePlanHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!HudPart.FORGE_PLAN.enabled(RngConfig.get()) || minecraft.player == null || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		if (!HudEditorScreen.isOpen() && (AnimationManager.INSTANCE.playsScene() || minecraft.getDebugOverlay().showDebugScreen())) {
			return;
		}
		ForgePlan.Result plan = ForgePlans.result();
		if (plan == null) {
			return;
		}
		HudLayout.Box box = HudLayout.box(HudPart.FORGE_PLAN, minecraft, graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		draw(graphics, minecraft.font, plan);
		graphics.pose().popMatrix();
	}

	private static List<ForgePlan.Piece> missing(ForgePlan.Result plan) {
		if (plan != listed) {
			listed = plan;
			missing = plan == null ? List.of() : plan.base().stream().filter(piece -> !piece.done()).toList();
		}
		return missing;
	}

	/** The panel's height now, before scaling. */
	public static int height() {
		int rows = missing(ForgePlans.result()).size();
		return 27 + Math.max(1, Math.min(ROWS, rows)) * ROW + (rows > ROWS ? ROW : 0) + 4;
	}

	private static void draw(GuiGraphicsExtractor graphics, Font font, ForgePlan.Result plan) {
		HudStyle.panel(graphics, 0, 0, WIDTH, height(), 7);
		ItemImages.draw(graphics, plan.recipe().name(), ForgeReminder.fallback(), 14.0F, 12.0F, 14.0F);
		String percent = Math.round(plan.progress() * 100.0F) + "%";
		String name = (plan.count() > 1 ? plan.count() + "× " : "") + plan.recipe().name();
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, WIDTH - 40 - font.width(percent)), 25, 8, Theme.argb(1.0F, Theme.TEXT));
		List<ForgePlan.Piece> rows = missing(plan);
		int color = rows.isEmpty() ? Theme.SUCCESS : ForgeReminder.COLOR;
		UiDraw.text(graphics, font, percent, WIDTH - 8 - font.width(percent), 8, Theme.argb(1.0F, color));
		UiDraw.roundRect(graphics, 8, 21, WIDTH - 8, 24, 1, Theme.argb(1.0F, Theme.LINE_STRONG));
		int filled = Math.round((WIDTH - 16) * plan.progress());
		if (filled > 2) {
			UiDraw.roundRect(graphics, 8, 21, 8 + filled, 24, 1, Theme.argb(1.0F, color));
		}
		int y = 28;
		if (rows.isEmpty()) {
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, Component.translatable("rngdropfx.forge_plan.all_there").getString(), WIDTH - 16), 8, y,
					Theme.argb(1.0F, Theme.SUCCESS));
		}
		for (int i = 0; i < Math.min(ROWS, rows.size()); i++) {
			ForgePlan.Piece piece = rows.get(i);
			boolean coins = piece.id().equals(ForgeRecipes.COINS);
			String count = coins ? ProfitTable.coins(piece.needed()) : ProfitTable.count(piece.have()) + "/" + ProfitTable.count(piece.needed());
			String label = coins ? Component.translatable("rngdropfx.forge.coins").getString() : piece.name();
			if (!coins) {
				ItemImages.draw(graphics, piece.name(), ForgeReminder.fallback(), 13.0F, y + 4.0F, 9.0F);
			}
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, label, WIDTH - 32 - font.width(count)), 21, y, Theme.argb(1.0F, Theme.TEXT_SUB));
			UiDraw.text(graphics, font, count, WIDTH - 8 - font.width(count), y, Theme.argb(1.0F, piece.have() > 0 ? 0xF5C542 : Theme.TEXT_MUTED));
			y += ROW;
		}
		if (rows.size() > ROWS) {
			UiDraw.text(graphics, font, Component.translatable("rngdropfx.forge_plan.more", rows.size() - ROWS).getString(), 21, y,
					Theme.argb(1.0F, Theme.TEXT_FAINT));
		}
	}
}
