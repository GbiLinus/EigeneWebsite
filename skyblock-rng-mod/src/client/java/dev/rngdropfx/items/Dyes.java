package dev.rngdropfx.items;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rngdropfx.RngDropFxClient;

/**
 * The colours of SkyBlock's dyes, from the Hypixel SkyBlock Wiki, bundled as {@code assets/rngdropfx/dyes.json}:
 * one colour for a plain dye; for an animated dye the colours it runs through, in order, ending where it
 * starts again. The drop animations paint a dye in these colours.
 */
public final class Dyes {
	/** Seconds an animated dye takes to run through all its colours once. */
	private static final float CYCLE_SECONDS = 3.2F;
	private static Map<String, Dye> byKey;

	private Dyes() {
	}

	/**
	 * A dye: its name, its rarity as the wiki gives it ("Legendary"), and its colours (0xRRGGBB): one for a
	 * plain dye, several for an animated one.
	 *
	 * @param paint the colour a plain dye is painted with: its own, unless that looks like another colour in the light of
	 *              a scene
	 */
	public record Dye(String name, String rarity, int[] colors, int paint) {
		public boolean animated() {
			return colors.length > 1;
		}

		/** The first colour, the one a plain dye has. */
		public int main() {
			return colors[0];
		}

		/** The colour to paint with at {@code seconds}: a plain dye's {@link #paint}; an animated dye runs through its colours, blending between them. */
		public int colorAt(float seconds) {
			if (colors.length == 1) {
				return paint;
			}
			float position = (seconds / CYCLE_SECONDS) % 1.0F;
			if (position < 0.0F) {
				position += 1.0F;
			}
			float exact = position * colors.length;
			int index = (int) exact;
			return mix(colors[index % colors.length], colors[(index + 1) % colors.length], exact - index);
		}

		/** The colour as text, e.g. "#00A86B". */
		public String hex() {
			return String.format(Locale.ROOT, "#%06X", colors[0] & 0xFFFFFF);
		}
	}

	/** The dye with this name ("Jade Dye", any case or colour codes), or null if it is not a dye. */
	public static Dye find(String itemName) {
		if (itemName == null || itemName.isEmpty()) {
			return null;
		}
		load();
		return byKey.get(ItemNames.key(itemName));
	}

	/** How many dyes are known; for the tests. */
	public static int count() {
		load();
		return byKey.size();
	}

	private static synchronized void load() {
		if (byKey != null) {
			return;
		}
		Map<String, Dye> keys = new HashMap<>();
		try (InputStream in = Dyes.class.getResourceAsStream("/assets/rngdropfx/dyes.json")) {
			if (in != null) {
				try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
					JsonObject dyes = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("dyes");
					for (Map.Entry<String, JsonElement> entry : dyes.entrySet()) {
						JsonObject o = entry.getValue().getAsJsonObject();
						// An animated dye runs through its frames; without them, from its first colour to its last and back.
						JsonArray list = o.has("frames") ? o.getAsJsonArray("frames") : o.getAsJsonArray("colors");
						int[] colors = new int[list.size()];
						for (int i = 0; i < colors.length; i++) {
							colors[i] = Integer.parseInt(list.get(i).getAsString(), 16);
						}
						if (colors.length == 0) {
							continue;
						}
						String rarity = o.has("rarity") ? o.get("rarity").getAsString() : "";
						keys.put(ItemNames.key(entry.getKey()), new Dye(entry.getKey(), rarity, colors,
								o.has("paint") ? Integer.parseInt(o.get("paint").getAsString(), 16) : colors[0]));
					}
				}
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read the dye colours", e);
		}
		byKey = keys;
	}

	/** Blends from {@code a} to {@code b} (0xRRGGBB), {@code t} from 0 to 1. */
	static int mix(int a, int b, float t) {
		float k = Math.max(0.0F, Math.min(1.0F, t));
		int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * k);
		int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * k);
		int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * k);
		return (r << 16) | (g << 8) | bl;
	}
}
