package dev.rngdropfx.fx;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small drawing helpers for the animations: smooth discs, big soft discs and fixed random numbers. */
final class Shapes {
	/** Steps per GUI pixel for {@link #disc}: half pixels, so small round shapes do not look blocky. */
	private static final float SUB = 2.0F;

	private Shapes() {
	}

	/** A filled circle with half-pixel rows. For small and medium circles; use {@link #softDisc} for big ones. */
	static void disc(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb) {
		if (radius <= 0.25F || (argb >>> 24) == 0) {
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

	/** A filled circle drawn in horizontal bands of {@code band} pixels: cheap for big, soft discs. */
	static void softDisc(GuiGraphicsExtractor graphics, float cx, float cy, float radius, int argb, int band) {
		if (radius <= 0.5F || (argb >>> 24) == 0) {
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

	/** A thin circle outline, drawn as short bars around it. */
	static void ring(GuiGraphicsExtractor graphics, float cx, float cy, float radius, float width, int argb) {
		int segments = Math.max(12, Math.min(96, Math.round(radius * 0.8F)));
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
