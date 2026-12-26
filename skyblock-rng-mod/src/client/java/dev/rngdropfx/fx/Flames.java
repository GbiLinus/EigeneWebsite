package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Fire and smoke from the baked gas simulations (see {@code blender/fire.py}). */
final class Flames {
	private static final Atlas.Flipbook FLAME = Atlas.book("flame");
	private static final Atlas.Flipbook FIREBALL = Atlas.book("fireball");
	private static final Atlas.Flipbook PUFF = Atlas.book("puff");
	/** Width of the flame picture as a share of its height, and how much of it is empty below the flame. */
	private static final float FLAME_WIDTH = 0.625F;
	private static final float FLAME_FOOT = 0.08F;

	private Flames() {
	}

	/** A flame that burns on ({@code x}, {@code y}) and reaches {@code height} up. */
	static void flame(GuiGraphicsExtractor graphics, float x, float y, float height, float time, float alpha) {
		float half = height * FLAME_WIDTH / 2.0F;
		float bottom = y + height * FLAME_FOOT;
		Paint.film(graphics, FLAME, time, x - half, bottom - height, x + half, bottom, FxMath.argb(alpha, 0xFFFFFF));
	}

	/** A blast of fire around a point: {@code progress} 0 at the bang, 1 when the smoke is gone. */
	static void fireball(GuiGraphicsExtractor graphics, float x, float y, float size, float angle, float progress, float alpha) {
		if (progress < 0.0F || progress >= 1.0F) {
			return;
		}
		Paint.sprite(graphics, FIREBALL.at(progress), x, y, size, size, angle, FxMath.argb(alpha, 0xFFFFFF), false);
	}

	/** A cloud of dust or smoke that swells and thins out: {@code progress} 0..1. */
	static void puff(GuiGraphicsExtractor graphics, float x, float y, float size, float angle, float progress, int argb) {
		if (progress < 0.0F || progress >= 1.0F) {
			return;
		}
		Paint.sprite(graphics, PUFF.at(progress), x, y, size, size, angle, argb, false);
	}
}
