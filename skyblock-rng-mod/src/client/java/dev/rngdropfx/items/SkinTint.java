package dev.rngdropfx.items;

import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * Turns the hue of the few item pictures that look like another colour in the light of a scene. The head of the
 * Aquamarine Dye is a mint that a dusky film shows as plain green; here it becomes the blue-green its name promises.
 */
final class SkinTint {
	/** Pictures by their name in {@link IconTextures}, and how far their hue is turned, as a share of the colour wheel. */
	private static final Map<String, Float> TURNS = Map.of(
			"skin_471915663c27fcc4eb50b334aa03fff175ed0363f4ef3e028b9cc771c81f545f", 24.0F / 360.0F,
			"DYE_AQUAMARINE", 24.0F / 360.0F);

	private SkinTint() {
	}

	/** Recolours a picture that is on the list; leaves every other one as it is. */
	static void apply(String id, NativeImage image) {
		Float turn = TURNS.get(id);
		if (turn == null) {
			return;
		}
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int color = image.getPixel(x, y);
				// Only the mint: the gold and the black of the lid stay.
				if ((color >> 8 & 255) >= (color & 255) && (color & 255) > (color >> 16 & 255)) {
					image.setPixel(x, y, turned(color, turn));
				}
			}
		}
	}

	/** A colour (ARGB) with its hue turned; its alpha, its brightness and how strong it is stay. */
	static int turned(int argb, float turn) {
		int r = argb >> 16 & 255;
		int g = argb >> 8 & 255;
		int b = argb & 255;
		int max = Math.max(r, Math.max(g, b));
		int range = max - Math.min(r, Math.min(g, b));
		if (range == 0) {
			return argb;
		}
		float hue = max == r ? (float) (g - b) / range : max == g ? 2.0F + (float) (b - r) / range : 4.0F + (float) (r - g) / range;
		hue += turn * 6.0F;
		int out = argb & 0xFF000000;
		for (int channel = 0; channel < 3; channel++) {
			// How far the hue is from the middle of the channel's own third of the wheel.
			float away = Math.abs(((hue - channel * 2.0F) % 6.0F + 9.0F) % 6.0F - 3.0F);
			float share = Math.max(0.0F, Math.min(1.0F, 2.0F - away));
			out |= Math.round(max - range * (1.0F - share)) << 16 - 8 * channel;
		}
		return out;
	}
}
