package dev.rngdropfx.fx;

import dev.rngdropfx.config.DyeLook;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.Dyes;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * How every scene reveals its drop: like a Totem of Undying going off. The drop appears small, rushes
 * at the camera spinning around its upright axis until it is huge, swings and tilts, then settles in
 * its place facing front, while green and yellow sparks fly out of it, the totem's colours. The scenes
 * play {@link SoundScheduler#playTotemReveal} with it.
 *
 * <p>The motion is a pure function of time, so a scene can draw it several times per frame.
 */
public final class TotemReveal {
	/** Seconds from the start until the drop has settled. */
	static final float FLIGHT = 1.0F;
	/** Seconds after the start when text under the drop may appear: the drop has (almost) settled. */
	static final float TEXT = 0.8F;
	/** How much bigger than its final size the drop is when it passes closest to the camera. */
	private static final float PEAK = 3.0F;
	private static final float PEAK_AT = 0.42F;
	private static final float TURNS = 3.0F;
	private static final int SPARKS = 30;
	/** How far the camera looks down onto a cube, in radians, so its top shows. */
	private static final float CUBE_PITCH = 0.45F;
	private static final int[] SPARK_COLORS = {0x7CFC3B, 0x3FBF3F, 0xFFE94A, 0xF5C542, 0xB8FF6A};

	private TotemReveal() {
	}

	/** The drop's size, as a share of its final size, at {@code u} (0..1) of the flight. */
	static float scale(float u) {
		if (u >= 1.0F) {
			return 1.0F;
		}
		if (u <= 0.0F) {
			return 0.15F;
		}
		if (u < PEAK_AT) {
			return 0.15F + (PEAK - 0.15F) * FxMath.easeOutCubic(u / PEAK_AT);
		}
		return PEAK + (1.0F - PEAK) * FilmRig.smooth((u - PEAK_AT) / (1.0F - PEAK_AT));
	}

	/** How far the drop has turned around its upright axis, in radians; whole turns at the end, so it faces front. */
	static float spin(float u) {
		float k = 1.0F - FxMath.clamp01(u);
		return (float) (Math.PI * 2.0 * TURNS) * (1.0F - k * k * k);
	}

	/**
	 * Draws the drop at ({@code x}, {@code y}), {@code size} big once it has settled.
	 *
	 * @param since  seconds since the reveal began; before 0 nothing is drawn
	 * @param length seconds the flight takes, usually {@link #FLIGHT}
	 * @param alpha  how visible the sparks and the glow are
	 */
	static void draw(GuiGraphicsExtractor graphics, String itemName, ItemStack fallback, float x, float y, float size, float since, float length,
			float alpha) {
		draw(graphics, itemName, fallback, x, y, size, since, length, alpha, true);
	}

	/** The same with or without the totem's own glow and its square sparks. */
	static void draw(GuiGraphicsExtractor graphics, String itemName, ItemStack fallback, float x, float y, float size, float since, float length,
			float alpha, boolean sparks) {
		if (since < 0.0F || size <= 0.5F) {
			if (since > -3.0F) {
				// Asks for the head's skin early, so it is there when the drop appears.
				ItemImages.cube(itemName);
			}
			return;
		}
		float u = FxMath.clamp01(since / Math.max(0.05F, length));
		float rest = 1.0F - u;
		float scale = scale(u);
		float drawn = size * scale;
		// It swings out to the side and up while it comes closest, then comes back to its place.
		float cx = x + size * 0.28F * (float) Math.sin(u * Math.PI * 1.5) * rest;
		float cy = y - size * 0.3F * (float) Math.sin(u * Math.PI) * rest;
		float tilt = 0.35F * (float) Math.sin(u * Math.PI * 2.0) * rest;
		float turn = (float) Math.cos(spin(u));
		// A flat picture turning: keep a sliver when it is edge-on, so it never vanishes. Never mirror it:
		// a mirrored picture is culled, so the back half of each turn shows the front again.
		float squeeze = Math.max(0.06F, Math.abs(turn));
		if (sparks && rest > 0.01F) {
			Shapes.light(graphics, cx, cy, drawn * 1.05F, FxMath.argb(0.4F * rest * alpha, 0xFFF0B8));
		}
		Dyes.Dye dye = Dyes.find(itemName);
		if (sparks) {
			drawSparks(graphics, dye, x, y, size, since, length, alpha);
		}
		if (dye != null) {
			// A dye lands with a splash of its paint behind it.
			DyeArt.splash(graphics, dye, x, y + size * 0.22F, size * 0.6F, since - length * 0.82F, since, alpha);
		}
		if (dye != null && RngConfig.get().dyeLookValue() == DyeLook.FLASK) {
			// As its flask, sloshing.
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy);
			graphics.pose().rotate(tilt);
			graphics.pose().scale(squeeze, 1.0F);
			DyeArt.flask(graphics, dye, 0.0F, 0.0F, drawn * 1.15F, since, alpha, 0.4F + 0.6F * rest);
			graphics.pose().popMatrix();
			return;
		}
		body(graphics, itemName, fallback, cx, cy, drawn, spin(u) + sway(since - length), tilt, alpha, dye == null ? 0 : dye.colorAt(since));
	}

	/** The drop as a solid body, turned as given: a head or a block as a cube, anything else as thick as Minecraft's items. */
	public static void body(GuiGraphicsExtractor graphics, String itemName, ItemStack fallback, float cx, float cy, float size, float spin, float tilt,
			float alpha, int bounce) {
		ItemImages.Cube cube = ItemImages.cube(itemName);
		if (cube != null) {
			// A dye keeps the colour it has, also if that is black.
			if (cube.head() && Dyes.find(itemName) == null) {
				cube = new ItemImages.Cube(BrightSkin.of(cube.texture()), cube.width(), cube.height(), true);
			}
			drawCube(graphics, cube, cx, cy, size, spin, tilt, CUBE_PITCH, alpha, bounce);
			return;
		}
		if (ItemImages.loading(itemName)) {
			// A ball of light until the skin is there, instead of the head of Steve.
			Shapes.light(graphics, cx, cy, size * 0.75F, FxMath.argb(0.85F * alpha, 0xFFF4D8));
			return;
		}
		ItemImages.Picture picture = ItemImages.picture(itemName);
		SolidItem plate = picture == null ? null : SolidItem.plate(picture.texture(), picture.width(), picture.height());
		if (plate != null) {
			plate.draw(graphics, cx, cy, size, spin, 0.10F, tilt, alpha, bounce, 0xFFFFFF);
			return;
		}
		// An item of the game: its picture in slices, one behind the other, as thick as one of its pixels.
		float turn = (float) Math.cos(spin);
		float depth = (float) Math.sin(spin) * size / 16.0F * (turn < 0.0F ? -1.0F : 1.0F);
		int slices = Math.max(1, Math.min(9, 1 + Math.round(Math.abs(depth) * 1.5F)));
		for (int i = 0; i < slices; i++) {
			float back = slices == 1 ? 0.0F : i / (float) (slices - 1) - 0.5F;
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy);
			graphics.pose().rotate(tilt);
			graphics.pose().translate(depth * back, 0.0F);
			// Never mirrored: the game leaves out a mirrored picture.
			graphics.pose().scale(Math.max(0.04F, Math.abs(turn)), 1.0F);
			ItemImages.draw(graphics, itemName, fallback, 0.0F, 0.0F, size);
			graphics.pose().popMatrix();
		}
	}

	/** Once it has landed a drop keeps turning a little to both sides, so it is seen to be solid. */
	private static float sway(float rested) {
		if (rested <= 0.0F) {
			return 0.0F;
		}
		return 0.55F * (float) Math.sin(rested * 1.25F) * FilmRig.smooth(rested / 0.8F);
	}

	/**
	 * Heads (pets, dyes) and blocks turn as real cubes with rounded edges: the head with its hat layer standing out
	 * from it, the block with its texture on every side. At rest they are turned a little to the side and seen a little
	 * from above, like a block in the inventory, so the front and one side show.
	 *
	 * @param pitch  how far the camera looks down onto it (negative: from below, so its bottom shows)
	 * @param bounce the colour of the light from below, 0 for none
	 */
	static void drawCube(GuiGraphicsExtractor graphics, ItemImages.Cube cube, float cx, float cy, float size, float spin, float tilt, float pitch,
			float alpha, int bounce) {
		// A cube seen from its edge is about 1.4 blocks wide: one block is a bit more than half the size.
		SolidItem.of(cube).draw(graphics, cx, cy, size * 0.6F, spin + (float) Math.PI / 4.0F, pitch, tilt, alpha, bounce, 0xFFFFFF);
	}

	/** A plain cube in a colour, for a dye whose own head has not been loaded yet. */
	static boolean drawPlainCube(GuiGraphicsExtractor graphics, float cx, float cy, float size, float spin, float tilt, float pitch, float alpha,
			int color) {
		ItemImages.Cube cube = ItemImages.plainCube();
		if (cube == null) {
			return false;
		}
		SolidItem.of(cube).draw(graphics, cx, cy, size * 0.6F, spin + (float) Math.PI / 4.0F, pitch, tilt, alpha, color, color);
		return true;
	}

	/**
	 * The drop at rest after its flight, for the scenes that keep showing it once the totem flight is over.
	 *
	 * @param rested seconds since it landed
	 */
	static void drawResting(GuiGraphicsExtractor graphics, String itemName, ItemStack fallback, float x, float y, float size, float rested) {
		Dyes.Dye dye = Dyes.find(itemName);
		if (dye != null) {
			float time = (SceneTime.nanos() % 3_600_000_000_000L) / 1.0E9F;
			if (RngConfig.get().dyeLookValue() == DyeLook.FLASK) {
				DyeArt.flask(graphics, dye, x, y, size * 1.15F, time, 1.0F, 0.0F);
			} else {
				DyeArt.head(graphics, dye, itemName, fallback, x, y, size, time, 1.0F, 0.0F, size * 0.9F, false);
			}
			return;
		}
		body(graphics, itemName, fallback, x, y, size, sway(rested), 0.0F, 1.0F, 0);
	}

	/** Green and yellow sparks bursting out of the drop and falling, like the totem's; a dye throws its own colour instead. */
	private static void drawSparks(GuiGraphicsExtractor graphics, Dyes.Dye dye, float x, float y, float size, float since, float length, float alpha) {
		for (int i = 0; i < SPARKS; i++) {
			float born = length * (0.1F + 0.5F * Shapes.hash(i * 5 + 3100));
			float age = since - born;
			if (age < 0.0F || age > 1.1F) {
				continue;
			}
			double angle = Math.PI * 2.0 * Shapes.hash(i * 5 + 3101);
			float speed = size * (1.6F + 2.4F * Shapes.hash(i * 5 + 3102));
			float px = x + (float) Math.cos(angle) * speed * age;
			float py = y + (float) Math.sin(angle) * speed * age * 0.8F + 0.5F * size * 3.0F * age * age;
			float fade = 1.0F - age / 1.1F;
			float bit = Math.max(1.0F, size * 0.045F * (0.6F + Shapes.hash(i * 5 + 3103))) * (0.5F + 0.5F * fade);
			int color = dye == null ? SPARK_COLORS[i % SPARK_COLORS.length] : DyeArt.shade(DyeArt.color(dye, since, i * 0.1F), 0.3F * (i % 4));
			// A little square that tumbles as it flies, with its own shine.
			float turn = age * (4.0F + 5.0F * Shapes.hash(i * 5 + 3104)) * (i % 2 == 0 ? 1.0F : -1.0F);
			float c = (float) Math.cos(turn) * bit;
			float s = (float) Math.sin(turn) * bit;
			Paint.quad(graphics, px - c + s, py - s - c, px - c - s, py - s + c, px + c - s, py + s + c, px + c + s, py + s - c, FxMath.argb(alpha * fade, color));
			Shapes.light(graphics, px, py, bit * 3.2F, FxMath.argb(0.4F * alpha * fade, color));
		}
	}
}
