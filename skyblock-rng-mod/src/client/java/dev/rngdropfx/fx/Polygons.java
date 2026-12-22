package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Filled convex shapes from their corners, drawn through {@link Paint}. */
final class Polygons {
	private Polygons() {
	}

	/** Fills the convex polygon with the given corners (in order around it) in one colour. */
	static void polygon(GuiGraphicsExtractor graphics, float[] xs, float[] ys, int n, int argb) {
		if ((argb >>> 24) == 0) {
			return;
		}
		// Four-cornered pieces that share the first corner; a last piece of three corners repeats its last one.
		for (int i = 1; i + 1 < n; i += 2) {
			int last = Math.min(i + 2, n - 1);
			Paint.quad(graphics, xs[0], ys[0], xs[i], ys[i], xs[i + 1], ys[i + 1], xs[last], ys[last], argb);
		}
	}

	/** Many small four-cornered shapes of one colour: x, y pairs, four corners per shape, in order around it. */
	static void quads(GuiGraphicsExtractor graphics, float[] corners, int count, int argb) {
		if ((argb >>> 24) == 0) {
			return;
		}
		for (int i = 0, n = count * 8; i < n; i += 8) {
			Paint.quad(graphics, corners[i], corners[i + 1], corners[i + 2], corners[i + 3], corners[i + 4], corners[i + 5], corners[i + 6],
					corners[i + 7], argb);
		}
	}
}
