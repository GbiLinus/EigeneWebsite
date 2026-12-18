package dev.rngdropfx.fx;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small drawing helpers for the animations: smooth discs, big soft discs and fixed random numbers. */
final class Shapes {
	/** Steps per GUI pixel for {@link #disc}: half pixels, so small round shapes do not look blocky. */
	private static final float SUB = 2.0F;

	private Shapes() {
	}

	/** A filled circle, drawn by the graphics card as one shape (in half-pixel rows if that is not possible). */
	static void disc(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		if (radius <= 0.25F || (argb >>> 24) == 0 || circle(graphics, cx, cy, radius, argb)) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / SUB, 1.0F / SUB);
		float x = cx * SUB;
		float y = cy * SUB;
		float r = radius * SUB;
		int top = Math.round(y - r);
		int bottom = Math.round(y + r);
		for (int row = top; row < bottom; row++) {
			float dy = row + 0.5F - y;
			float half = (float) Math.sqrt(Math.max(0.0F, r * r - dy * dy));
			int left = Math.round(x - half);
			int right = Math.round(x + half);
			if (right > left) {
				graphics.fill(left, row, right, row + 1, argb);
			}
		}
		graphics.pose().popMatrix();
	}

	/**
	 * A big filled circle. Drawn by the graphics card as one shape; if that is not possible, in
	 * horizontal bands of {@code band} pixels, which is cheap but shows steps.
	 */
	static void softDisc(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb, int band) {
		if (radius <= 0.5F || (argb >>> 24) == 0 || circle(graphics, cx, cy, radius, argb)) {
			return;
		}
		int step = Math.max(1, band);
		int top = Math.round(cy - radius);
		int bottom = Math.round(cy + radius);
		for (int y = top; y < bottom; y += step) {
			float dy = y + step / 2.0F - cy;
			float half = (float) Math.sqrt(Math.max(0.0F, radius * radius - dy * dy));
			int left = Math.round(cx - half);
			int right = Math.round(cx + half);
			if (right > left) {
				graphics.fill(left, y, right, Math.min(bottom, y + step), argb);
			}
		}
	}

	/** A circle as one polygon, with enough corners for its size on the screen; false if polygons cannot be drawn. */
	private static boolean circle(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		org.joml.Matrix3x2fc pose = graphics.pose();
		float scale = (float) Math.sqrt(Math.abs(pose.m00() * pose.m11() - pose.m01() * pose.m10()));
		int corners = circleCorners(radius * scale);
		float[] xs = new float[corners];
		float[] ys = new float[corners];
		for (int i = 0; i < corners; i++) {
			double angle = Math.PI * 2.0 * i / corners;
			xs[i] = cx + (float) Math.cos(angle) * radius;
			ys[i] = cy + (float) Math.sin(angle) * radius;
		}
		return Polygons.polygon(graphics, xs, ys, corners, argb);
	}

	/** How many corners a circle of this radius in screen pixels needs to look round: 12 to 96. */
	static int circleCorners(float screenRadius) {
		if (!Float.isFinite(screenRadius)) {
			return 12;
		}
		return Math.max(12, Math.min(96, 12 + Math.round(screenRadius * 0.75F)));
	}

	/** A thin circle outline, drawn as one shape (as short bars around it if that is not possible). */
	static void ring(GuiGraphicsExtractor graphics, float cx, float cy, float radius, float width, int argb) {
		int segments = Math.max(12, Math.min(96, Math.round(radius * 0.8F)));
		if ((argb >>> 24) == 0) {
			return;
		}
		float outer = radius + width / 2.0F;
		float inner = Math.max(0.0F, radius - width / 2.0F);
		float[] corners = new float[segments * 8];
		for (int i = 0; i < segments; i++) {
			double a0 = Math.PI * 2.0 * i / segments;
			double a1 = Math.PI * 2.0 * (i + 1) / segments;
			float c0 = (float) Math.cos(a0);
			float s0 = (float) Math.sin(a0);
			float c1 = (float) Math.cos(a1);
			float s1 = (float) Math.sin(a1);
			int k = i * 8;
			corners[k] = cx + c0 * outer;
			corners[k + 1] = cy + s0 * outer;
			corners[k + 2] = cx + c1 * outer;
			corners[k + 3] = cy + s1 * outer;
			corners[k + 4] = cx + c1 * inner;
			corners[k + 5] = cy + s1 * inner;
			corners[k + 6] = cx + c0 * inner;
			corners[k + 7] = cy + s0 * inner;
		}
		if (Polygons.quads(graphics, corners, segments, argb)) {
			return;
		}
		for (int i = 0; i < segments; i++) {
			double a0 = Math.PI * 2.0 * i / segments;
			double a1 = Math.PI * 2.0 * (i + 1) / segments;
			Sprites.bar(graphics, cx + (float) Math.cos(a0) * radius, cy + (float) Math.sin(a0) * radius, cx + (float) Math.cos(a1) * radius,
					cy + (float) Math.sin(a1) * radius, width, argb);
		}
	}

	/** A fixed pseudo-random number in 0..1 for an index. */
	static float hash(int index) {
		double value = Math.sin(index * 12.9898 + 78.233) * 43758.5453;
		return (float) (value - Math.floor(value));
	}
}
