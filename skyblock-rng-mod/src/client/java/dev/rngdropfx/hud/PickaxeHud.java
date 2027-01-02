package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.tools.PickaxeAbility;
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
 * The pickaxe ability as a bar at the profit tracker: it fills while the ability loads, is green once it is ready and
 * runs down in gold while it works. Only there while you mine; it comes and goes like the tracker.
 */
public final class PickaxeHud {
	public static final int WIDTH = ProfitHud.WIDTH;
	public static final int HEIGHT = 25;
	private static final int READY = 0x4FE07F;
	private static final int ACTIVE = 0xFFC23D;
	private static final float FADE_SECONDS = 0.25F;
	private static final long FLASH_MS = 900L;
	private static final PickaxeAbility.State EXAMPLE = new PickaxeAbility.State("Pickobulus", false, false, 18_000L, 0.7F, 0L);

	private static PickaxeAbility.State last;
	private static float strength;
	private static long drawnAt;

	private PickaxeHud() {
	}

	public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!HudPart.PICKAXE.enabled(RngConfig.get()) || minecraft.player == null || MovieHud.isHidden() || minecraft.gui.hud.isHidden()) {
			return;
		}
		boolean editing = HudEditorScreen.isOpen();
		if (!editing && (AnimationManager.INSTANCE.playsScene() || minecraft.getDebugOverlay().showDebugScreen())) {
			return;
		}
		PickaxeAbility.State state = PickaxeAbility.INSTANCE.shown();
		long now = System.nanoTime();
		float step = Math.min(0.1F, (now - drawnAt) / 1.0E9F) / FADE_SECONDS;
		drawnAt = now;
		if (state != null || editing) {
			last = state != null ? state : EXAMPLE;
			strength = editing ? 1.0F : Math.min(1.0F, strength + step);
		} else {
			strength = Math.max(0.0F, strength - step);
			if (strength <= 0.0F || last == null) {
				last = null;
				return;
			}
		}
		HudLayout.Box box = HudLayout.box(HudPart.PICKAXE, minecraft, graphics.guiWidth(), graphics.guiHeight());
		boolean left = box.centerX() < graphics.guiWidth() / 2.0F;
		float away = (1.0F - UiDraw.easeOut(strength)) * (box.width() + 12.0F + (left ? box.x() : graphics.guiWidth() - box.right()));
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x() + (left ? -away : away), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		draw(graphics, minecraft.font, last);
		graphics.pose().popMatrix();
	}

	private static void draw(GuiGraphicsExtractor graphics, Font font, PickaxeAbility.State state) {
		HudStyle.panel(graphics, 0, 0, WIDTH, HEIGHT, 7);
		int color = state.active() ? ACTIVE : state.ready() ? READY : Theme.accent();
		ItemStack held = PickaxeAbility.INSTANCE.heldTool();
		graphics.pose().pushMatrix();
		graphics.pose().translate(5.0F, 4.5F);
		graphics.item(held.isEmpty() ? Stacks.of(Items.DIAMOND_PICKAXE) : held, 0, 0);
		graphics.pose().popMatrix();
		String time = state.ready() ? Component.translatable("rngdropfx.pickaxe.ready").getString()
				: state.active() ? Component.translatable("rngdropfx.pickaxe.active", seconds(state.remaining())).getString() : seconds(state.remaining());
		int right = WIDTH - 7;
		int timeWidth = font.width(time);
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, state.name(), right - 25 - timeWidth - 6), 25, 5, Theme.argb(1.0F, Theme.TEXT));
		UiDraw.text(graphics, font, time, right - timeWidth, 5, Theme.argb(1.0F, Theme.mix(color, 0xFFFFFF, 0.2F)));
		UiDraw.roundRect(graphics, 25, 16, right, 20, 2, Theme.argb(1.0F, Theme.mix(Theme.PANEL, 0xFFFFFF, 0.12F)));
		int end = 25 + Math.round((right - 25) * state.progress());
		if (end > 26) {
			UiDraw.roundRect(graphics, 25, 16, end, 20, Math.min(2, (end - 25) / 2), Theme.argb(1.0F, color));
		}
		if (state.ready() && state.readyFor() < FLASH_MS) {
			// A short glow when it has just become ready.
			float glow = 1.0F - state.readyFor() / (float) FLASH_MS;
			UiDraw.roundRect(graphics, 25, 16, right, 20, 2, Theme.argb(0.7F * glow, 0xFFFFFF));
			UiDraw.roundBorder(graphics, 0, 0, WIDTH, HEIGHT, 7, Theme.argb(glow, READY));
		}
	}

	/** "45s" or "1:05". */
	static String seconds(long ms) {
		long seconds = Math.max(0L, (ms + 999L) / 1000L);
		return seconds < 60L ? seconds + "s" : String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
	}
}
