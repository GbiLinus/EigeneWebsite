package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The stage behind an animation that plays in fullscreen: it covers the world with a dusk sky in the
 * animation's colour, a soft light in the middle, slowly rising dust and a light vignette. It is never
 * black: a black surround looks like a picture that is missing.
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
		int sky = high(accent);
		int ground = low(accent);
		Paint.fillGradient(graphics, 0, 0, width, height, FxMath.argb(0.98F * alpha, sky), FxMath.argb(0.98F * alpha, ground));

		// A soft light in the middle.
		float cx = width / 2.0F;
		float cy = height * 0.46F;
		float reach = Math.max(width, height) * 0.5F;
		Shapes.light(graphics, cx, cy, reach, FxMath.argb(0.30F * alpha, accent));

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

		// Vignette: a little darker towards the edges, in the colour of the sky.
		int edgeY = Math.max(8, height / 4);
		int shade = FxMath.mix(sky, 0x000000, 0.45F);
		Paint.fillGradient(graphics, 0, 0, width, edgeY, FxMath.argb(0.40F * alpha, shade), FxMath.argb(0.0F, shade));
		Paint.fillGradient(graphics, 0, height - edgeY, width, height, FxMath.argb(0.0F, shade), FxMath.argb(0.40F * alpha, shade));
	}

	/** The sky at the top of the screen. */
	static int high(int accent) {
		return FxMath.mix(base(0x1E1C42), accent, 0.08F);
	}

	/** The sky at the bottom of the screen. */
	static int low(int accent) {
		return FxMath.mix(base(0x362C6C), accent, 0.16F);
	}

	private static int base(int dusk) {
		return Theme.hudThemed() ? FxMath.mix(dusk, Theme.BG_DEEP, 0.35F) : dusk;
	}
}
