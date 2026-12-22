package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The dark stage behind an animation that plays in fullscreen: it covers the world with a deep
 * gradient, a soft glow in the animation's colour, slowly rising dust and a vignette.
 */
final class FullscreenStage {
	private static final int DUST = 56;

	private FullscreenStage() {
	}

	/** Scale that fits a panel of this size into the screen, keeping {@code margin} free on every side. */
	static float fit(int width, int height, float panelWidth, float panelHeight, float margin) {
		return Math.max(0.1F, Math.min((width - 2.0F * margin) / panelWidth, (height - 2.0F * margin) / panelHeight));
	}

	/**
	 * Draws the stage over the whole screen.
	 *
	 * @param alpha  0..1, follows the fade of the animation
	 * @param accent colour of the glow in the middle
	 * @param time   seconds since the animation started, for the dust
	 */
	static void draw(GuiGraphicsExtractor graphics, float alpha, int accent, float time) {
		if (alpha <= 0.004F) {
			return;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		boolean themed = Theme.hudThemed();
		int top = themed ? FxMath.mix(Theme.BG_DEEP, 0x000000, 0.25F) : 0x0B0814;
		int bottom = themed ? FxMath.mix(Theme.BG_DEEP, 0x000000, 0.7F) : 0x020104;
		Paint.fillGradient(graphics, 0, 0, width, height, FxMath.argb(0.96F * alpha, top), FxMath.argb(0.98F * alpha, bottom));

		// A soft glow in the middle, in bands so a big disc stays cheap.
		float cx = width / 2.0F;
		float cy = height * 0.46F;
		float reach = Math.max(width, height) * 0.5F;
		for (int i = 0; i < 5; i++) {
			Shapes.halo(graphics, cx, cy, reach * (1.0F - i * 0.17F), FxMath.argb(0.028F * alpha, accent));
		}

		// Dust that drifts upwards and twinkles.
		for (int i = 0; i < DUST; i++) {
			float fx = Shapes.hash(i * 3 + 1);
			float speed = 4.0F + 10.0F * Shapes.hash(i * 3 + 2);
			float y = (Shapes.hash(i * 3 + 3) * (height + 20.0F) - time * speed) % (height + 20.0F);
			if (y < 0.0F) {
				y += height + 20.0F;
			}
			y -= 10.0F;
			float x = fx * width + (float) Math.sin(time * 0.7F + i) * 3.0F;
			float twinkle = 0.35F + 0.65F * (0.5F + 0.5F * (float) Math.sin(time * (1.5F + Shapes.hash(i) * 2.0F) + i * 1.7F));
			int color = i % 4 == 0 ? accent : 0xFFFFFF;
			int px = Math.round(x);
			int py = Math.round(y);
			Paint.fill(graphics, px, py, px + 1, py + 1, FxMath.argb(0.5F * twinkle * alpha, color));
		}

		// Vignette: darker towards the edges.
		int edgeY = Math.max(8, height / 4);
		Paint.fillGradient(graphics, 0, 0, width, edgeY, FxMath.argb(0.55F * alpha, 0x000000), FxMath.argb(0.0F, 0x000000));
		Paint.fillGradient(graphics, 0, height - edgeY, width, height, FxMath.argb(0.0F, 0x000000), FxMath.argb(0.55F * alpha, 0x000000));
		int stripes = 10;
		int stripe = Math.max(1, width / 6 / stripes);
		for (int i = 0; i < stripes; i++) {
			int color = FxMath.argb(0.45F * alpha * (1.0F - (i + 0.5F) / stripes) / 2.0F, 0x000000);
			Paint.fill(graphics, i * stripe, 0, (i + 1) * stripe, height, color);
			Paint.fill(graphics, width - (i + 1) * stripe, 0, width - i * stripe, height, color);
		}
	}
}
