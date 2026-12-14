package dev.rngdropfx.fx;

/** Small colour and easing helpers for the animations. */
final class FxMath {
	private FxMath() {
	}

	static float clamp01(float value) {
		return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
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

	/** 0..1 to 0..1 bell, used for pulses. */
	static float pulse(float seconds, float speed) {
		return 0.5F + 0.5F * (float) Math.sin(seconds * speed);
	}
}
