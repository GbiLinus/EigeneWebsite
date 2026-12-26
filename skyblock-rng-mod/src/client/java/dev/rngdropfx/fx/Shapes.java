package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fc;

/** Round shapes with smooth edges, soft light and fixed random numbers for the animations. */
final class Shapes {
	/** The baked disc has one soft texel around its edge: how much bigger the picture is than the disc in it. */
	private static final float DISC_MARGIN = 64.0F / 60.0F;
	private static final float BIG_DISC_MARGIN = 256.0F / 252.0F;
	private static final int MAX_CORNERS = 96;
	/** Cosine and sine around the circle for {@value #MAX_CORNERS} corners. */
	private static final float[] COS = new float[MAX_CORNERS + 1];
	private static final float[] SIN = new float[MAX_CORNERS + 1];

	private static Atlas.Sprite disc;
	private static Atlas.Sprite bigDisc;
	private static Atlas.Sprite glow;
	private static Atlas.Sprite spark;
	private static Atlas.Sprite rays;

	static {
		for (int i = 0; i <= MAX_CORNERS; i++) {
			COS[i] = (float) Math.cos(Math.PI * 2.0 * i / MAX_CORNERS);
			SIN[i] = (float) Math.sin(Math.PI * 2.0 * i / MAX_CORNERS);
		}
	}

	private Shapes() {
	}

	/** A filled circle with a smooth edge. */
	static void disc(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		if (radius <= 0.05F || (argb >>> 24) == 0) {
			return;
		}
		if (disc == null) {
			disc = Atlas.sprite("disc");
			bigDisc = Atlas.sprite("disc_big");
		}
		boolean big = radius * scale(graphics) > 20.0F;
		float r = radius * (big ? BIG_DISC_MARGIN : DISC_MARGIN);
		Paint.sprite(graphics, big ? bigDisc : disc, cx - r, cy - r, cx + r, cy + r, argb);
	}

	/**
	 * Soft light around a point: strongest in the middle, gone at {@code radius}. It covers a little of what is
	 * below, like haze; see {@link #light} for light that only adds.
	 */
	static void glow(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		if (radius <= 0.1F || (argb >>> 24) == 0) {
			return;
		}
		Paint.sprite(graphics, glowSprite(), cx - radius, cy - radius, cx + radius, cy + radius, argb);
	}

	/**
	 * A halo that lights up about the area of a disc of {@code radius} in that colour, but fades out softly to
	 * its edge instead of ending in one.
	 */
	static void halo(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		int alpha = Math.min(255, Math.round((argb >>> 24) * 1.6F));
		glow(graphics, cx, cy, radius * 1.5F, alpha << 24 | argb & 0xFFFFFF);
	}

	/** Soft light around a point that adds to what is below, as light does. */
	static void light(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		if (radius <= 0.1F || (argb >>> 24) == 0) {
			return;
		}
		Paint.light(graphics, glowSprite(), cx - radius, cy - radius, cx + radius, cy + radius, argb);
	}

	private static Atlas.Sprite glowSprite() {
		if (glow == null) {
			glow = Atlas.sprite("glow");
		}
		return glow;
	}

	/** A glint: a small star of light with four thin points, {@code size} from tip to tip. */
	static void spark(GuiGraphicsExtractor graphics, float cx, float cy, float size, float angle, int argb) {
		if (spark == null) {
			spark = Atlas.sprite("spark");
		}
		Paint.sprite(graphics, spark, cx, cy, size, size, angle, argb, true);
	}

	/** Beams of light from a point in all directions, reaching {@code radius} far. */
	static void rays(GuiGraphicsExtractor graphics, float cx, float cy, float radius, float angle, int argb) {
		if (rays == null) {
			rays = Atlas.sprite("rays");
		}
		Paint.sprite(graphics, rays, cx, cy, radius * 2.0F, radius * 2.0F, angle, argb, true);
	}

	/** A soft shadow on the ground, {@code rx} and {@code ry} wide and high from its middle. */
	static void shadow(GuiGraphicsExtractor graphics, float cx, float cy, float rx, float ry, float strength) {
		shadow(graphics, cx, cy, rx, ry, FxMath.argb(strength, 0x000000));
	}

	/** The same in a colour: something soft that covers what is below. */
	static void shadow(GuiGraphicsExtractor graphics, float cx, float cy, float rx, float ry, int argb) {
		Paint.sprite(graphics, glowSprite(), cx - rx, cy - ry, cx + rx, cy + ry, argb);
	}

	/** How many screen pixels one unit is in the current pose, before the GUI scale. */
	static float scale(GuiGraphicsExtractor graphics) {
		Matrix3x2fc pose = graphics.pose();
		return (float) Math.sqrt(Math.abs(pose.m00() * pose.m11() - pose.m01() * pose.m10()));
	}

	/** How many corners a circle of this radius in screen pixels needs to look round: 12 to {@value #MAX_CORNERS}, a divisor of it. */
	static int circleCorners(float screenRadius) {
		if (!(screenRadius > 6.0F)) {
			return 12;
		}
		return screenRadius < 24.0F ? 24 : screenRadius < 70.0F ? 48 : MAX_CORNERS;
	}

	/** A circle outline with soft edges. */
	static void ring(GuiGraphicsExtractor graphics, float cx, float cy, float radius, float width, int argb) {
		if ((argb >>> 24) == 0 || radius <= 0.0F) {
			return;
		}
		float scale = scale(graphics);
		int corners = circleCorners(radius * scale);
		int step = MAX_CORNERS / corners;
		// Half a screen pixel of the edge fades out on both sides.
		float feather = 0.5F / Math.max(0.05F, scale);
		float outer = radius + width / 2.0F;
		float inner = Math.max(0.0F, radius - width / 2.0F);
		int clear = argb & 0xFFFFFF;
		for (int i = 0; i < MAX_CORNERS; i += step) {
			float c0 = COS[i];
			float s0 = SIN[i];
			float c1 = COS[i + step];
			float s1 = SIN[i + step];
			band(graphics, cx, cy, c0, s0, c1, s1, outer, inner, argb, argb);
			band(graphics, cx, cy, c0, s0, c1, s1, outer + feather, outer, clear, argb);
			if (inner > feather) {
				band(graphics, cx, cy, c0, s0, c1, s1, inner, inner - feather, argb, clear);
			}
		}
	}

	private static void band(GuiGraphicsExtractor graphics, float cx, float cy, float c0, float s0, float c1, float s1, float outer, float inner,
			int outside, int inside) {
		Paint.quad(graphics, cx + c0 * outer, cy + s0 * outer, cx + c1 * outer, cy + s1 * outer, cx + c1 * inner, cy + s1 * inner, cx + c0 * inner,
				cy + s0 * inner, outside, outside, inside, inside);
	}

	/** A fixed pseudo-random number in 0..1 for an index. */
	static float hash(int index) {
		double value = Math.sin(index * 12.9898 + 78.233) * 43758.5453;
		return (float) (value - Math.floor(value));
	}
}
