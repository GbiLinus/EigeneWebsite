package dev.rngdropfx.fx;

import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The sky of the cinema film: a nebula all the way round, stars, a sea of clouds under the horizon and in some shots
 * the broken moon. The moon and the clouds are rendered in Blender with real light (see {@code blender/cinema.py}).
 */
final class CinemaSky {
	private static final Atlas.Flipbook MOON = Atlas.book("moon_real");
	private static final Atlas.Flipbook NEBULA = Atlas.book("nebula");
	private static final Atlas.Flipbook SEA = Atlas.book("sea");
	/** Stage units per radian the camera turns. */
	private static final float TURN = 190.0F;
	private static final float AROUND = 6.2832F * TURN;

	/** The moon's middle on the stage and how wide it is. */
	record Moon(float x, float y, float size) {
		/** How wide the picture must be for a moon of this size: it has room around it for the broken pieces. */
		float picture() {
			return size * 1.25F;
		}
	}

	private CinemaSky() {
	}

	static void draw(GuiGraphicsExtractor graphics, Camera3D camera, float t, Moon moon) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		float horizon = SceneFrame.HEIGHT / 2.0F - camera.pitch * 210.0F + 6.0F;
		int line = Math.max(2, Math.min(h - 1, Math.round(horizon)));
		Paint.fillGradient(graphics, 0, 0, w, line, 0xFF04020C, 0xFF1C0B38);
		Paint.fillGradient(graphics, 0, line, w, h, 0xFF1C0B38, 0xFF050210);
		// The nebula twice around, its lower part behind the haze.
		float width = AROUND / 2.0F;
		for (float x = wrap(-camera.yaw * TURN, width) - width; x < SceneFrame.WIDTH; x += width) {
			Paint.light(graphics, NEBULA.first(), x, horizon - 142.0F, x + width, horizon + 7.0F, FxMath.argb(0.40F, 0xE4DCFF));
		}
		for (int i = 0; i < 150; i++) {
			float x = wrap((Shapes.hash(i * 3 + 1) * 6.2832F - camera.yaw) * TURN, AROUND) - 200.0F;
			float y = (horizon - 12.0F) * Shapes.hash(i * 3 + 2);
			if (x < -3.0F || x > w + 3.0F || y < 0.0F) {
				continue;
			}
			float bright = Shapes.hash(i * 3 + 700);
			bright *= bright * bright;
			float twinkle = 0.75F + 0.25F * (float) Math.sin(t * (2.0F + 5.0F * Shapes.hash(i)) + i);
			int color = i % 5 == 0 ? 0xFFD9C0 : i % 5 == 1 ? 0xC8B4FF : 0xEEF0FF;
			Shapes.light(graphics, x, y, 0.65F + 0.9F * bright, FxMath.argb((0.40F + 0.60F * bright) * twinkle, color));
			if (bright > 0.7F) {
				Shapes.light(graphics, x, y, 4.5F * bright, FxMath.argb(0.22F * twinkle, color));
			}
		}
		if (moon != null) {
			moon(graphics, moon);
		}
		sea(graphics, camera, 330.0F, 62.0F, horizon + 24.0F, 0.80F, t * 0.7F, false, 0xFF564A7E);
		// Haze where the sky meets the clouds.
		Paint.fillGradient(graphics, 0, line - 26, w, line + 4, 0x00564488, 0x46564488);
		Paint.fillGradient(graphics, 0, line + 4, w, Math.max(line + 5, h), 0x46564488, 0x0014102C);
		sea(graphics, camera, 420.0F, 96.0F, horizon + 64.0F, 1.0F, t * 1.5F, true, 0xFF7A6EA6);
	}

	/** Only the moon, with the light around it. */
	static void moon(GuiGraphicsExtractor graphics, Moon moon) {
		Shapes.light(graphics, moon.x(), moon.y(), moon.size() * 1.5F, FxMath.argb(0.16F, 0x7C68E0));
		Shapes.light(graphics, moon.x(), moon.y(), moon.size() * 0.85F, FxMath.argb(0.18F, 0xC4B8FF));
		float half = moon.picture() / 2.0F;
		if (MOON.first() != null && MOON.first().page().ready()) {
			// Its night side hides the stars.
			Shapes.disc(graphics, moon.x(), moon.y(), moon.size() * 0.485F, 0xFF120A24);
		}
		Paint.sprite(graphics, MOON.first(), moon.x() - half, moon.y() - half, moon.x() + half, moon.y() + half, 0xFFC4BCDC);
	}

	/** One layer of clouds all the way round: pictures side by side, their feet at {@code bottom}. */
	private static void sea(GuiGraphicsExtractor graphics, Camera3D camera, float width, float height, float bottom, float speed, float drift,
			boolean turned, int argb) {
		// The pictures fade at their ends, so they overlap.
		float step = width * 0.86F;
		int pictures = Math.max(2, Math.round(AROUND / step));
		step = AROUND / pictures;
		float offset = -camera.yaw * TURN * speed + drift;
		int first = (int) Math.floor(-offset / step) - 2;
		for (int i = first; i * step + offset < SceneFrame.WIDTH; i++) {
			float x = i * step + offset;
			boolean mirrored = (i & 1) == (turned ? 0 : 1);
			Paint.sprite(graphics, SEA.first(), mirrored ? x + width : x, bottom - height, mirrored ? x : x + width, bottom, argb);
		}
	}

	private static float wrap(float value, float length) {
		float rest = value % length;
		return rest < 0.0F ? rest + length : rest;
	}
}
