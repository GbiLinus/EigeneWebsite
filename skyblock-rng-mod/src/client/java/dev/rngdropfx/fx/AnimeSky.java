package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The painted sky of the anime film: night blue above, pink light on the horizon, towers of violet clouds in two
 * layers that move past each other, and in some shots a huge broken moon. The clouds and the moon are rendered
 * in Blender with flat tones (see {@code blender/anime.py}).
 */
final class AnimeSky {
	private static final Atlas.Flipbook MOON = Atlas.book("moon");
	private static final Atlas.Flipbook FAR = Atlas.book("cloud_far");
	private static final Atlas.Flipbook NEAR = Atlas.book("cloud_near");
	/** Stage units per radian the camera turns. */
	private static final float TURN = 190.0F;

	/** The moon's middle on the stage and how wide it is. */
	record Moon(float x, float y, float size) {
	}

	private AnimeSky() {
	}

	static void draw(GuiGraphicsExtractor graphics, Camera3D camera, float t, Moon moon) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		float horizon = SceneFrame.HEIGHT / 2.0F - camera.pitch * 210.0F + 10.0F;
		int line = Math.max(2, Math.min(h - 1, Math.round(horizon)));
		int middle = Math.max(1, Math.round(line * 0.55F));
		Paint.fillGradient(graphics, 0, 0, w, middle, 0xFF120845, 0xFF5A1C9C);
		Paint.fillGradient(graphics, 0, middle, w, line, 0xFF5A1C9C, 0xFFFF86C8);
		Paint.fillGradient(graphics, 0, line, w, h, 0xFF6A1E9E, 0xFF12062E);
		for (int i = 0; i < 90; i++) {
			float around = Shapes.hash(i * 3 + 1) * 6.2832F - camera.yaw;
			float x = wrap(around * TURN, 6.2832F * TURN) - 200.0F;
			float y = (horizon - 24.0F) * Shapes.hash(i * 3 + 2);
			if (x < -3.0F || x > w + 3.0F || y < 0.0F) {
				continue;
			}
			float twinkle = 0.45F + 0.55F * (0.5F + 0.5F * (float) Math.sin(t * (1.0F + 2.5F * Shapes.hash(i)) + i));
			float size = i % 9 == 0 ? 7.0F : 2.4F;
			Shapes.spark(graphics, x, y, size * (0.7F + 0.5F * twinkle), 0.0F, FxMath.argb(twinkle, i % 4 == 0 ? 0xF0B0FF : 0xFFFFFF));
		}
		if (moon != null) {
			Shapes.light(graphics, moon.x(), moon.y(), moon.size() * 0.95F, FxMath.argb(0.3F, 0xC86BFF));
			float half = moon.size() / 2.0F;
			Paint.sprite(graphics, MOON.first(), moon.x() - half, moon.y() - half, moon.x() + half, moon.y() + half, 0xFFDCC6F4);
		}
		clouds(graphics, camera, FAR.first(), 260.0F, 57.0F, horizon + 10.0F, 0.75F, t * 1.2F, 0xFFFFFFFF);
		clouds(graphics, camera, NEAR.first(), 270.0F, 90.0F, horizon + 44.0F, 1.0F, t * 2.6F, 0xFFFFFFFF);
	}

	/** One layer of clouds all the way round: pictures side by side, their feet at {@code bottom}. */
	private static void clouds(GuiGraphicsExtractor graphics, Camera3D camera, Atlas.Sprite picture, float width, float height, float bottom, float speed,
			float drift, int argb) {
		float x = wrap(-camera.yaw * TURN * speed + drift, width) - width;
		for (; x < SceneFrame.WIDTH; x += width) {
			// A little overlap: the pictures fade at their ends.
			Paint.sprite(graphics, picture, x - 6.0F, bottom - height, x + width + 6.0F, bottom, argb);
		}
	}

	private static float wrap(float value, float length) {
		float rest = value % length;
		return rest < 0.0F ? rest + length : rest;
	}
}
