package dev.rngdropfx.hud;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * This mod's own hotbar, in the colours of its menu: a bar like the menu window with slots like its cards and a frame in
 * the accent colour that slides to the selected slot on a spring (it shoots a little past and settles),
 * glows while it moves and makes the newly selected item pop up. It takes exactly the place of the
 * game's hotbar (182 × 22 at the bottom), so the hearts, food and experience bar stay where they are.
 * Switched off, the game's own hotbar shows.
 */
public final class CustomHotbar {
	private static long pausedUntil = Long.MIN_VALUE;
	private static final int WIDTH = 182;
	private static final int HEIGHT = 22;
	private static final int SLOT = 20;

	private static final HotbarMotion MOTION = new HotbarMotion();
	private static long lastFrame;

	private CustomHotbar() {
	}

	/** Wraps the game's hotbar once at start-up: this hotbar draws in its place while it is switched on. */
	public static void install() {
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (graphics, deltaTracker) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (System.nanoTime() < pausedUntil || !RngConfig.get().showCustomHotbar() || minecraft.player == null || minecraft.player.isSpectator()) {
				original.extractRenderState(graphics, deltaTracker);
				return;
			}
			if (!MovieHud.isHidden()) {
				long start = dev.rngdropfx.perf.ModProfiler.start();
				try {
					render(graphics, deltaTracker, minecraft, minecraft.player);
				} catch (RuntimeException | LinkageError e) {
					// The game's own hotbar takes its place for a while.
					dev.rngdropfx.Guard.failed("HUD HOTBAR", e);
					pausedUntil = System.nanoTime() + 10_000_000_000L;
				}
				dev.rngdropfx.perf.ModProfiler.end(dev.rngdropfx.perf.ModProfiler.Part.HOTBAR, start);
			}
		});
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, Minecraft minecraft, Player player) {
		long now = System.nanoTime();
		float seconds = lastFrame == 0L ? 0.0F : (now - lastFrame) / 1.0E9F;
		lastFrame = now;
		int selected = player.getInventory().getSelectedSlot();
		float position = MOTION.update(selected, seconds, RngConfig.get().hotbarAnimation);

		int center = graphics.guiWidth() / 2;
		int x0 = center - WIDTH / 2;
		int y0 = graphics.guiHeight() - HEIGHT;
		int accent = Theme.accent();
		Theme.Palette palette = Theme.palette();

		// The bar and its slots, like the menu window and its cards.
		HudStyle.panel(graphics, x0, y0, x0 + WIDTH, y0 + HEIGHT, 6);
		for (int i = 0; i < 9; i++) {
			int sx = x0 + 2 + i * SLOT;
			HudStyle.slot(graphics, sx, y0 + 2, sx + 18, y0 + 20);
		}

		// The selection: glow, frame and a light line under the slot, between two slots while it slides.
		float glow = MOTION.glow();
		graphics.pose().pushMatrix();
		graphics.pose().translate(x0 + 1 + position * SLOT, y0);
		UiDraw.roundRect(graphics, 0, 1, 20, 21, 4, Theme.argb(0.55F + 0.35F * glow, palette.deep()));
		UiDraw.roundRect(graphics, 2, 2, 18, 20, 3, Theme.argb(0.22F * glow, accent));
		UiDraw.roundBorder(graphics, 0, 0, 20, 22, 5, Theme.argb(0.95F, accent));
		UiDraw.roundBorder(graphics, 1, 1, 19, 21, 4, Theme.argb(0.35F * glow, palette.text()));
		Paint.fill(graphics, 7, 0, 13, 1, Theme.argb(1.0F, palette.text()));
		graphics.pose().popMatrix();
		UiDraw.glowLine(graphics, Math.round(x0 - 8 + position * SLOT), Math.round(x0 + 30 + position * SLOT), y0 + HEIGHT - 1, 0.8F * glow, accent);

		// The items; the one just selected pops up a little.
		Font font = minecraft.font;
		float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
		int seed = 1;
		for (int i = 0; i < 9; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			int ix = x0 + 3 + i * SLOT;
			int iy = y0 + 3;
			float scale = i == selected ? MOTION.popScale() : 1.0F;
			drawItem(graphics, font, player, stack, ix, iy, scale, partial, seed++);
		}

		// The offhand, on the side of the free hand.
		ItemStack offhand = player.getOffhandItem();
		HumanoidArm offhandArm = player.getMainArm().getOpposite();
		if (!offhand.isEmpty()) {
			int ox = offhandArm == HumanoidArm.LEFT ? x0 - 26 : x0 + WIDTH + 4;
			HudStyle.panel(graphics, ox, y0, ox + 22, y0 + HEIGHT, 6);
			HudStyle.slot(graphics, ox + 2, y0 + 2, ox + 20, y0 + 20);
			drawItem(graphics, font, player, offhand, ox + 3, y0 + 3, 1.0F, partial, seed);
		}

		// The attack cooldown as a small bar filling up, on the other side.
		if (minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
			float strength = player.getAttackStrengthScale(0.0F);
			if (strength < 1.0F) {
				int ax = offhandArm == HumanoidArm.RIGHT ? x0 - 10 : x0 + WIDTH + 6;
				UiDraw.panel(graphics, ax, y0 + 2, ax + 4, y0 + 20, 2, Theme.argb(1.0F, Theme.TILE), Theme.argb(1.0F, Theme.LINE));
				int filled = Math.round(18 * strength);
				UiDraw.roundRect(graphics, ax, y0 + 20 - filled, ax + 4, y0 + 20, 2, Theme.argb(1.0F, accent));
			}
		}
	}

	private static void drawItem(GuiGraphicsExtractor graphics, Font font, Player player, ItemStack stack, int x, int y, float scale, float partial,
			int seed) {
		if (stack.isEmpty()) {
			return;
		}
		// The game's own squeeze when an item is picked up, and this hotbar's pop.
		float pickup = stack.getPopTime() - partial;
		float squeeze = pickup > 0.0F ? 1.0F + pickup / 5.0F : 1.0F;
		boolean transformed = squeeze != 1.0F || scale != 1.0F;
		if (transformed) {
			float lift = (scale - 1.0F) * 8.0F;
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 8, y + 12 - lift);
			graphics.pose().scale(scale / squeeze, scale * (squeeze + 1.0F) / 2.0F);
			graphics.pose().translate(-(x + 8), -(y + 12));
		}
		graphics.item(player, stack, x, y, seed);
		if (transformed) {
			graphics.pose().popMatrix();
		}
		graphics.itemDecorations(font, stack, x, y);
	}
}
