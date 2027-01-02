package dev.rngdropfx.fx;

/** Small colour and easing helpers for the animations. */
final class FxMath {
	private FxMath() {
	}

	static float clamp01(float value) {
		return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
	}

	/** An angle (radians) between minus and plus half a turn. */
	static float wrap(float angle) {
		return (float) Math.IEEEremainder(angle, Math.PI * 2.0);
	}

	/** ARGB colour from an alpha of 0..1 and an RGB colour. */
	static int argb(float alpha, int rgb) {
		int a = Math.round(clamp01(alpha) * 255.0F);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** Mixes two RGB colours; {@code t} = 0 gives {@code from}, 1 gives {@code to}. */
	static int mix(int from, int to, float t) {
		float k = clamp01(t);
		int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
		int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
		int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
		return (r << 16) | (g << 8) | b;
	}

	/** RGB colour from hue (0..1, wraps around), saturation and value (0..1). */
	static int hsv(float hue, float saturation, float value) {
		float h = (hue - (float) Math.floor(hue)) * 6.0F;
		int sector = (int) h;
		float f = h - sector;
		float p = value * (1.0F - saturation);
		float q = value * (1.0F - saturation * f);
		float t = value * (1.0F - saturation * (1.0F - f));
		float r;
		float g;
		float b;
		switch (sector) {
			case 0 -> {
				r = value;
				g = t;
				b = p;
			}
			case 1 -> {
				r = q;
				g = value;
				b = p;
			}
			case 2 -> {
				r = p;
				g = value;
				b = t;
			}
			case 3 -> {
				r = p;
				g = q;
				b = value;
			}
			case 4 -> {
				r = t;
				g = p;
				b = value;
			}
			default -> {
				r = value;
				g = p;
				b = q;
			}
		}
		return (Math.round(r * 255.0F) << 16) | (Math.round(g * 255.0F) << 8) | Math.round(b * 255.0F);
	}

	/** Overshoots a little and settles: a "pop" for the banner. */
	static float easeOutBack(float x) {
		float c1 = 1.70158F;
		float c3 = c1 + 1.0F;
		float k = clamp01(x) - 1.0F;
		return 1.0F + c3 * k * k * k + c1 * k * k;
	}

	static float easeOutCubic(float x) {
		float k = 1.0F - clamp01(x);
		return 1.0F - k * k * k;
	}

	/**
	 * One row of a filled circle sector that starts at the top and turns clockwise by
	 * {@code limit} radians (screen coordinates: y points down). Used for the sweep of the
	 * film leader; works per row instead of per pixel, so it stays cheap on big screens.
	 *
	 * @param dy    the row's vertical distance from the centre (negative above it)
	 * @param half  half the width of the circle in this row
	 * @param limit 0..2π
	 * @return up to two spans {from, to, from, to} as x distances from the centre; a span with
	 *         {@code to <= from} is empty
	 */
	static double[] sectorRow(double dy, double half, double limit) {
		double[] spans = {0.0, 0.0, 0.0, 0.0};
		if (half <= 0.0 || limit <= 0.0) {
			return spans;
		}
		if (limit >= Math.PI * 2.0) {
			spans[0] = -half;
			spans[1] = half;
			return spans;
		}
		double quarter = Math.PI / 2.0;
		double cross = -dy * Math.tan(limit);
		// Right half (angles 0..π): above the centre the angle grows to the right, below it shrinks.
		if (dy < 0.0) {
			if (limit >= quarter) {
				spans[1] = half;
			} else {
				spans[1] = Math.min(half, cross);
			}
		} else if (dy > 0.0) {
			if (limit >= Math.PI) {
				spans[1] = half;
			} else if (limit > quarter) {
				spans[0] = Math.max(0.0, cross);
				spans[1] = half;
			}
		} else if (limit >= quarter) {
			spans[1] = half;
		}
		// Left half (angles π..2π).
		if (limit > Math.PI) {
			double threeQuarters = Math.PI * 1.5;
			if (dy < 0.0) {
				if (limit > threeQuarters) {
					spans[2] = -half;
					spans[3] = Math.min(0.0, cross);
				}
			} else if (dy > 0.0) {
				spans[2] = limit >= threeQuarters ? -half : Math.max(-half, cross);
				spans[3] = 0.0;
			} else if (limit >= threeQuarters) {
				spans[2] = -half;
				spans[3] = 0.0;
			}
		}
		return spans;
	}

	/** 0..1 to 0..1 bell, used for pulses. */
	static float pulse(float seconds, float speed) {
		return 0.5F + 0.5F * (float) Math.sin(seconds * speed);
	}
}
