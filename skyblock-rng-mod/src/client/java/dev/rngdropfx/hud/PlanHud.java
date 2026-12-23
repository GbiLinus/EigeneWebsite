package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.tools.ItemPlans;
import dev.rngdropfx.tools.MaxPlan;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The item plan pinned to the screen: how far the item is, what is still missing and the three cheapest next
 * steps. Place and size from the HUD editor.
 */
public final class PlanHud {
	public static final int WIDTH = 170;
	private static final int STEPS = 3;
	/** How often the plan is added up again. */
	private static final long REFRESH_MS = 1000L;
	private static final ItemStack FALLBACK = new ItemStack(Items.ENCHANTED_BOOK);

	private static ItemPlans.Plan plan;
	private static ItemPlans.Summary summary;
	private static int version = -1;
	private static long addedAt;

	private PlanHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!HudPart.PLAN.enabled(RngConfig.get()) || minecraft.player == null || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		if (!HudEditorScreen.isOpen() && (AnimationManager.INSTANCE.playsScene() || minecraft.getDebugOverlay().showDebugScreen())) {
			return;
		}
		update();
		if (plan == null || summary == null) {
			return;
		}
		HudLayout.Box box = HudLayout.box(HudPart.PLAN, minecraft, graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		draw(graphics, minecraft.font);
		graphics.pose().popMatrix();
	}

	private static void update() {
		long now = System.currentTimeMillis();
		if (version != ItemPlans.version() || now - addedAt > REFRESH_MS) {
			version = ItemPlans.version();
			addedAt = now;
			plan = ItemPlans.kept();
			summary = plan == null ? null : ItemPlans.summary(plan, ItemPlans.MARKET);
		}
	}

	private static int steps() {
		return summary == null ? 0 : Math.min(STEPS, summary.cheapest().size());
	}

	/** The panel's height now, before scaling. */
	public static int height() {
		update();
		return 38 + steps() * 10 + (steps() > 0 ? 3 : 0);
	}

	private static void draw(GuiGraphicsExtractor graphics, Font font) {
		int accent = Theme.accent();
		HudStyle.panel(graphics, 0, 0, WIDTH, height(), 7);
		ItemImages.draw(graphics, plan.name, FALLBACK, 15.0F, 15.0F, 16.0F);
		boolean maxed = summary.counted() > 0 && summary.done() == summary.counted();
		String percent = Math.round(summary.progress() * 100.0F) + "%";
		int color = maxed ? Theme.SUCCESS : accent;
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, plan.name, WIDTH - 40 - font.width(percent)), 27, 6, Theme.argb(1.0F, Theme.TEXT));
		UiDraw.text(graphics, font, percent, WIDTH - 8 - font.width(percent), 6, Theme.argb(1.0F, color));
		String missing = maxed ? Component.translatable("rngdropfx.plan.maxed").getString()
				: Component.translatable("rngdropfx.plan.missing", summary.coins() > 0.0 ? ProfitTable.coins(Math.round(summary.coins())) : "…").getString();
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, missing, WIDTH - 35), 27, 17, Theme.argb(1.0F, maxed ? Theme.SUCCESS : 0xF5C542));
		UiDraw.roundRect(graphics, 8, 29, WIDTH - 8, 32, 1, Theme.argb(1.0F, Theme.LINE_STRONG));
		int filled = Math.round((WIDTH - 16) * summary.progress());
		if (filled > 2) {
			UiDraw.roundRect(graphics, 8, 29, 8 + filled, 32, 1, Theme.argb(1.0F, color));
		}
		for (int i = 0; i < steps(); i++) {
			MaxPlan.Step step = summary.cheapest().get(i);
			String price = ProfitTable.coins(Math.round(summary.prices().get(step.key).coins()));
			String name = step.translated ? Component.translatable(step.name).getString() : step.name;
			if (step.enchant != null) {
				name += " " + step.enchant.roman();
			}
			int y = 38 + i * 10;
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, WIDTH - 24 - font.width(price)), 8, y, Theme.argb(1.0F, Theme.TEXT_SUB));
			UiDraw.text(graphics, font, price, WIDTH - 8 - font.width(price), y, Theme.argb(1.0F, 0xF5C542));
		}
	}
}
