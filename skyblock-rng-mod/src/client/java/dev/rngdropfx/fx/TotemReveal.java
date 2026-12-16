package dev.rngdropfx.fx;

import dev.rngdropfx.items.ItemImages;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * How every scene reveals its drop: like a Totem of Undying going off. The drop appears small, rushes
 * at the camera spinning around its upright axis until it is huge, swings and tilts, then settles in
 * its place facing front, while green and yellow sparks fly out of it, the totem's colours. The scenes
 * play {@link SoundScheduler#playTotemReveal} with it.
 *
 * <p>The motion is a pure function of time, so a scene can draw it several times per frame.
 */
final class TotemReveal {
	/** Seconds from the start until the drop has settled. */
	static final float FLIGHT = 1.0F;
	/** Seconds after the start when text under the drop may appear: the drop has (almost) settled. */
	static final float TEXT = 0.8F;
	/** How much bigger than its final size the drop is when it passes closest to the camera. */
	private static final float PEAK = 3.0F;
	private static final float PEAK_AT = 0.42F;
	private static final float TURNS = 3.0F;
	private static final int SPARKS = 30;
	private static final int[] SPARK_COLORS = {0x7CFC3B, 0x3FBF3F, 0xFFE94A, 0xF5C542, 0xB8FF6A};

	private TotemReveal() {
	}

	/** The drop's size, as a share of its final size, at {@code u} (0..1) of the flight. */
	static float scale(float u) {
		if (u >= 1.0F) {
			return 1.0F;
		}
		if (u <= 0.0F) {
			return 0.15F;
		}
		if (u < PEAK_AT) {
			return 0.15F + (PEAK - 0.15F) * FxMath.easeOutCubic(u / PEAK_AT);
		}
		return PEAK + (1.0F - PEAK) * FilmRig.smooth((u - PEAK_AT) / (1.0F - PEAK_AT));
	}

	/** How far the drop has turned around its upright axis, in radians; whole turns at the end, so it faces front. */
	static float spin(float u) {
		float k = 1.0F - FxMath.clamp01(u);
		return (float) (Math.PI * 2.0 * TURNS) * (1.0F - k * k * k);
	}

	/**
	 * Draws the drop at ({@code x}, {@code y}), {@code size} big once it has settled.
	 *
	 * @param since  seconds since the reveal began; before 0 nothing is drawn
	 * @param length seconds the flight takes, usually {@link #FLIGHT}
	 * @param alpha  how visible the sparks and the glow are
	 */
	static void draw(GuiGraphicsExtractor graphics, String itemName, ItemStack fallback, float x, float y, float size, float since, float length,
			float alpha) {
		if (since < 0.0F || size <= 0.5F) {
			return;
		}
		float u = FxMath.clamp01(since / Math.max(0.05F, length));
		float rest = 1.0F - u;
		float scale = scale(u);
		float drawn = size * scale;
		// It swings out to the side and up while it comes closest, then comes back to its place.
		float cx = x + size * 0.28F * (float) Math.sin(u * Math.PI * 1.5) * rest;
		float cy = y - size * 0.3F * (float) Math.sin(u * Math.PI) * rest;
		float tilt = 0.35F * (float) Math.sin(u * Math.PI * 2.0) * rest;
		float turn = (float) Math.cos(spin(u));
		// A flat picture turning: keep a sliver when it is edge-on, so it never vanishes. Never mirror it:
		// a mirrored picture is culled, so the back half of each turn shows the front again.
		float squeeze = Math.max(0.06F, Math.abs(turn));
		if (rest > 0.01F) {
			Shapes.softDisc(graphics, cx, cy, drawn * 0.75F, FxMath.argb(0.18F * rest * alpha, 0xFFF6C8), 2);
		}
		drawSparks(graphics, x, y, size, since, length, alpha);
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, cy);
		graphics.pose().rotate(tilt);
		graphics.pose().scale(squeeze, 1.0F);
		ItemImages.draw(graphics, itemName, fallback, 0.0F, 0.0F, drawn);
		graphics.pose().popMatrix();
	}

	/** Green and yellow sparks bursting out of the drop and falling, like the totem's. */
	private static void drawSparks(GuiGraphicsExtractor graphics, float x, float y, float size, float since, float length, float alpha) {
		for (int i = 0; i < SPARKS; i++) {
			float born = length * (0.1F + 0.5F * Shapes.hash(i * 5 + 3100));
			float age = since - born;
			if (age < 0.0F || age > 1.1F) {
				continue;
			}
			double angle = Math.PI * 2.0 * Shapes.hash(i * 5 + 3101);
			float speed = size * (1.6F + 2.4F * Shapes.hash(i * 5 + 3102));
			float px = x + (float) Math.cos(angle) * speed * age;
			float py = y + (float) Math.sin(angle) * speed * age * 0.8F + 0.5F * size * 3.0F * age * age;
			float fade = 1.0F - age / 1.1F;
			int bit = Math.max(1, Math.round(size * 0.05F * (0.6F + Shapes.hash(i * 5 + 3103))));
			int color = SPARK_COLORS[i % SPARK_COLORS.length];
			int sx = Math.round(px);
			int sy = Math.round(py);
			graphics.fill(sx - bit, sy - bit, sx + bit, sy + bit, FxMath.argb(alpha * fade, color));
		}
	}
}
