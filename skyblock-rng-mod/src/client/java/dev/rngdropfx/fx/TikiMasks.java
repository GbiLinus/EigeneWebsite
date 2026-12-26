package dev.rngdropfx.fx;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.fx.Boxes3D.Basis;
import dev.rngdropfx.fx.Boxes3D.Skin;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * The carved masks of the Tiki tower: blocks with a face in relief and a question mark on the back, and the Wiki Tiki's
 * big head. Their boxes and the sheet with their wood come from {@code blender/tiki.py}, which also puts them into the
 * painted set.
 */
final class TikiMasks {
	/** The four kinds of masks in the rows. */
	static final List<String> FACES = List.of("angry", "laughing", "tongue", "bird");
	/** The head on top of the tower. */
	static final String CHIEF = "chief";
	/** The sheet is this many pixels wide and high. */
	static final int SHEET = 256;
	private static final Skin SKIN = new Skin(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "textures/baked/tiki_masks.png"), SHEET, SHEET);
	private static final String BOXES = "/assets/" + RngDropFxClient.MOD_ID + "/textures/baked/tiki_masks.json";

	enum Group {
		WOOD, JAW, EYE
	}

	/** A box of a mask in pixels from its middle: x to its left, y down, z to its back; and where its wood is on the sheet. */
	record Box(float x, float y, float z, int w, int h, int d, int u, int v, Group group) {
	}

	private static Map<String, List<Box>> masks;

	private TikiMasks() {
	}

	/** The boxes of every mask by its name. */
	static Map<String, List<Box>> masks() {
		if (masks == null) {
			try (InputStream in = TikiMasks.class.getResourceAsStream(BOXES)) {
				if (in == null) {
					throw new IOException("not there");
				}
				masks = read(new InputStreamReader(in, StandardCharsets.UTF_8));
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.warn("Could not read the Tiki masks", e);
				masks = Map.of();
			}
		}
		return masks;
	}

	private static Map<String, List<Box>> read(Reader reader) {
		Map<String, List<Box>> all = new TreeMap<>();
		for (Map.Entry<String, JsonElement> entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
			List<Box> boxes = new ArrayList<>();
			for (JsonElement element : entry.getValue().getAsJsonArray()) {
				JsonObject box = element.getAsJsonObject();
				JsonArray at = box.getAsJsonArray("at");
				JsonArray size = box.getAsJsonArray("size");
				JsonArray uv = box.getAsJsonArray("uv");
				boxes.add(new Box(at.get(0).getAsFloat(), at.get(1).getAsFloat(), at.get(2).getAsFloat(), size.get(0).getAsInt(), size.get(1).getAsInt(),
						size.get(2).getAsInt(), uv.get(0).getAsInt(), uv.get(1).getAsInt(),
						Group.valueOf(box.get("group").getAsString().toUpperCase(Locale.ROOT))));
			}
			all.put(entry.getKey(), List.copyOf(boxes));
		}
		return all;
	}

	/**
	 * A mask's place in the world: its middle, which way it looks (0 away from an audience at positive z, π towards it),
	 * how far it leans forwards and how long one of its pixels is.
	 */
	static Basis basis(float x, float y, float z, float facing, float tilt, float roll, float pixel) {
		Basis basis = Basis.model(x, y, z, facing, tilt).scaled(pixel * 16.0F).placed(0.0F, 0.0F, 0.0F, x, y, z);
		return roll == 0.0F ? basis : basis.part(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, roll);
	}

	/**
	 * Draws a mask, the far boxes first.
	 *
	 * @param open  how far its mouth is open, in its own pixels
	 * @param eyes  the colour of its eyes
	 * @param glow  how bright they burn: 0 out, 1 lit, more for a flare
	 */
	static void draw(GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, String name, float open, int eyes, float glow, int tint, float alpha) {
		List<Box> boxes = masks().get(name);
		if (boxes == null || alpha <= 0.01F) {
			return;
		}
		float[] p = new float[3];
		List<Boxes3D.Piece> pieces = new ArrayList<>(boxes.size());
		for (Box box : boxes) {
			float drop = box.group() == Group.JAW ? open : 0.0F;
			basis.point(box.x() + box.w() / 2.0F, box.y() + box.h() / 2.0F + drop, box.z() + box.d() / 2.0F, p);
			float depth = camera.depth(p[0], p[1], p[2]);
			pieces.add(new Boxes3D.Piece(depth, () -> {
				if (box.group() == Group.EYE) {
					eye(graphics, camera, basis, box, eyes, glow, alpha);
				} else {
					Boxes3D.box(graphics, camera, basis, box.x(), box.y() + drop, box.z(), box.w(), box.h(), box.d(), 0.0F, SKIN, box.u(), box.v(), false, tint,
							alpha, null);
				}
			}));
		}
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Boxes3D.Piece piece : pieces) {
			piece.draw().run();
		}
	}

	/** An eye shines by itself, whatever light falls on the wood: a hot middle in the colour of the mask. */
	private static void eye(GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, Box box, int color, float glow, float alpha) {
		float[][] at = new float[4][3];
		float[] p = new float[3];
		for (int i = 0; i < 4; i++) {
			basis.point(box.x() + (i == 0 || i == 3 ? 0 : box.w()), box.y() + (i < 2 ? 0 : box.h()), box.z(), p);
			camera.project(p[0], p[1], p[2], at[i]);
		}
		if ((at[1][0] - at[0][0]) * (at[3][1] - at[0][1]) - (at[1][1] - at[0][1]) * (at[3][0] - at[0][0]) <= 0.02F) {
			return;
		}
		float lit = FxMath.clamp01(glow);
		int edge = FxMath.argb(alpha, FxMath.mix(0x120B07, color, lit));
		int heart = FxMath.argb(alpha, FxMath.mix(0x120B07, FxMath.mix(color, 0xFFFFFF, FxMath.clamp01(0.45F + 0.4F * (glow - 1.0F))), lit));
		Paint.quad(graphics, at[0][0], at[0][1], at[1][0], at[1][1], at[2][0], at[2][1], at[3][0], at[3][1], heart, heart, edge, edge);
	}

	/** The middle of one eye on the stage: {@code side} 0 or 1; the third number is how big a block is there against the target. */
	static float[] eyeAt(Camera3D camera, Basis basis, String name, int side) {
		float[] p = new float[3];
		float[] out = new float[3];
		int seen = 0;
		for (Box box : masks().getOrDefault(name, List.of())) {
			if (box.group() == Group.EYE && seen++ == side) {
				basis.point(box.x() + box.w() / 2.0F, box.y() + box.h() / 2.0F, box.z(), p);
			}
		}
		camera.project(p[0], p[1], p[2], out);
		return out;
	}
}
