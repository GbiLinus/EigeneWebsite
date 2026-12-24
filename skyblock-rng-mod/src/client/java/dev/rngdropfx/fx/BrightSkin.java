package dev.rngdropfx.fx;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Skins of heads for the lens. Some heads are painted so dark that a film shows nothing but a black block where they
 * turn away from the light, which looks like a hole in the picture. Their dark pixels are lifted here, in their own
 * colour; what is bright enough stays exactly as it was painted.
 */
final class BrightSkin {
	/** Up to this brightness a pixel is lifted, 0 to 255. */
	static final int DARK = 112;
	/** How bright a pixel without any light of its own becomes. */
	static final int FLOOR = 62;

	private record Copy(AbstractTexture source, Identifier texture) {
	}

	private static final Map<Identifier, Copy> COPIES = new HashMap<>();

	private BrightSkin() {
	}

	/** The lifted copy of a skin, or the skin itself as long as its pixels are not there. */
	static Identifier of(Identifier skin) {
		AbstractTexture source = Minecraft.getInstance().getTextureManager().getTexture(skin);
		Copy known = COPIES.get(skin);
		if (known != null && known.source == source) {
			return known.texture;
		}
		NativeImage painted = source instanceof DynamicTexture dynamic ? dynamic.getPixels() : null;
		if (painted == null) {
			return skin;
		}
		NativeImage image = new NativeImage(painted.getWidth(), painted.getHeight(), false);
		for (int y = 0; y < painted.getHeight(); y++) {
			for (int x = 0; x < painted.getWidth(); x++) {
				image.setPixel(x, y, lifted(painted.getPixel(x, y)));
			}
		}
		Identifier texture = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "bright/" + skin.getNamespace() + "/" + skin.getPath());
		Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> "RNG Drop FX bright " + skin, image));
		COPIES.put(skin, new Copy(source, texture));
		return texture;
	}

	/** A pixel (ARGB) with its darkness taken out: its brightest channel comes up to at least {@link #FLOOR}. */
	static int lifted(int argb) {
		int r = argb >> 16 & 255;
		int g = argb >> 8 & 255;
		int b = argb & 255;
		int most = Math.max(r, Math.max(g, b));
		if (most >= DARK) {
			return argb;
		}
		// From FLOOR at black to DARK at DARK. Black itself has no colour to keep: it becomes a cool grey.
		float want = FLOOR + (DARK - FLOOR) * most / (float) DARK;
		float own = most / (most + 12.0F);
		float gain = most == 0 ? 0.0F : want / most;
		return argb & 0xFF000000 | channel(r * gain * own + 0.80F * want * (1.0F - own)) << 16 | channel(g * gain * own + 0.78F * want * (1.0F - own)) << 8
				| channel(b * gain * own + want * (1.0F - own));
	}

	private static int channel(float value) {
		return Math.max(0, Math.min(255, Math.round(value)));
	}
}
