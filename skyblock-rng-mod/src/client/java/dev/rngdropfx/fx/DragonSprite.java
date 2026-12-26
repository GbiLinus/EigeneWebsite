package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The dragon in flight, seen from the side: a film of one wing beat. It is built from boxes with pixel textures of its
 * own, see {@code blender/dragon.py}, and drawn at the size it has on a full screen, so every one of its pixels is a
 * clean square. It faces right, with its chest at the origin of the current pose; it is about 68 units long. Scale and
 * turn the pose to place it.
 *
 * <p>A second film holds only the light on its edges. It is laid over the first in any colour, so the dark dragon
 * stays readable on a dark sky and takes on the colour of what lights it.
 */
final class DragonSprite {
	private static final int HURT = 0xFF5A48;
	private static final int EYE = 0xE07BFF;
	/** How wide and high the picture is, and where in it the dragon's chest is. */
	private static final float SIDE = 85.5F;
	private static final float LEFT = -0.5684F * SIDE;
	private static final float TOP = -0.5498F * SIDE;

	private static final Atlas.Flipbook BODY = Atlas.book("dragon");
	private static final Atlas.Flipbook RIM = Atlas.book("dragon_rim");

	private DragonSprite() {
	}

	/**
	 * Draws the dragon.
	 *
	 * @param beats how many wing beats it has done; the wings are up a quarter of a beat in, down after three quarters
	 * @param alpha 0..1
	 * @param hurt  0..1, tints it red (a hit, the crash)
	 * @param eyes  0..1, how bright the eyes glow
	 * @param rim   colour of the light on its edges (RGB), drawn at {@code rimAlpha}
	 */
	static void draw(GuiGraphicsExtractor graphics, float beats, float alpha, float hurt, float eyes, int rim, float rimAlpha) {
		if (alpha <= 0.01F) {
			return;
		}
		int tint = hurt <= 0.0F ? 0xFFFFFF : FxMath.mix(0xFFFFFF, HURT, Math.min(1.0F, hurt));
		// Never two pictures over each other: that would smear the pixels.
		Paint.sprite(graphics, BODY.loop(beats), LEFT, TOP, LEFT + SIDE, TOP + SIDE, FxMath.argb(alpha, tint));
		Paint.light(graphics, RIM.loop(beats), LEFT, TOP, LEFT + SIDE, TOP + SIDE, FxMath.argb(alpha * FxMath.clamp01(rimAlpha), rim));
		float glow = FxMath.clamp01(eyes) * alpha;
		if (glow > 0.01F) {
			Shapes.light(graphics, 0.2498F * SIDE, -0.0427F * SIDE, 5.0F, FxMath.argb(glow * 0.75F, EYE));
		}
	}
}
