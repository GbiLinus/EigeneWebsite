package dev.rngdropfx.fx;

import java.util.List;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.rngdropfx.ui.FxPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;

/**
 * Turns a scene into anime. Like in a real animation studio the picture is made of layers that are treated
 * differently, each by a shader of its own (see {@code shaders/core/anime_*.fsh}):
 *
 * <ol>
 *   <li><b>The background is painted.</b> The set is drawn, then a Kuwahara filter turns block textures into
 *       flat strokes with a few tones.</li>
 *   <li><b>The actors are cels.</b> The 3D models are drawn alone on a clear picture; the shader gives them flat
 *       tones, violet shadows, an ink line and a rim of light. The same picture, filled with one colour, is a
 *       silhouette or an afterimage.</li>
 *   <li><b>Effects</b> lie behind and in front of the actors.</li>
 *   <li><b>Cut-ins:</b> slanted panels with a close-up of a face.</li>
 *   <li><b>The camera's tricks:</b> glow, streaks towards a point, the picture cut in two, and impact frames of
 *       only ink and paper.</li>
 *   <li><b>The finish:</b> colours and a soft vignette.</li>
 * </ol>
 *
 * <p>It works with the pictures, the frame rate governor and the safety net of the {@link FilmStage}: when frames
 * are slow, first the glow goes, then the painted background, then the streaks; then the scene is drawn plainly.
 */
final class AnimeStage {
	private static final RenderPipeline PAINT = FxPipelines.quads("anime_paint", BlendFunction.TRANSLUCENT, "anime_paint");
	private static final RenderPipeline CEL = FxPipelines.quads("anime_cel", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, "anime_cel");
	private static final RenderPipeline INK = FxPipelines.quads("anime_ink", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, "anime_ink");
	private static final RenderPipeline IMPACT = FxPipelines.quads("anime_impact", BlendFunction.TRANSLUCENT, "anime_impact");
	private static final RenderPipeline ZOOM = FxPipelines.quads("anime_zoom", BlendFunction.TRANSLUCENT, "anime_zoom");
	private static final RenderPipeline SPLIT = FxPipelines.quads("anime_split", BlendFunction.TRANSLUCENT, "anime_split");
	private static final RenderPipeline GRADE = FxPipelines.quads("anime_grade", BlendFunction.TRANSLUCENT, "anime_grade");

	/** A copy of the actors in one colour, moved and scaled around a point of the screen (GUI units). */
	record Ghost(float dx, float dy, float scale, float aroundX, float aroundY, int argb) {
	}

	/**
	 * How one moment is treated.
	 *
	 * @param rim        the light around the actors: its colour, the alpha is its strength
	 * @param silhouette the actors filled with this colour instead of drawn as cels; 0 for cels
	 * @param ghosts     afterimages behind the actors, the farthest first
	 * @param bloom      how strongly bright parts glow, 0 to 1
	 * @param zoomX      the point the streaks run to, on the screen in GUI units
	 * @param zoom       how strong the streaks are, 0 to 1
	 * @param drift      how far the colours drift apart, 0 to 1
	 * @param splitAngle the angle of the cut in degrees, -90 to 90, counted against the clock
	 * @param split      how far the halves have slid apart, 0 to 1
	 * @param cutGlow    how bright the cut glows, 0 to 1
	 * @param impact     how much of the picture is only ink and paper, 0 to 1
	 * @param threshold  where ink ends and paper begins, 0 to 1
	 * @param inverted   ink and paper the other way round
	 */
	record Look(int rim, int silhouette, List<Ghost> ghosts, float bloom, float zoomX, float zoomY, float zoom, float drift, float splitAngle,
			float split, float cutGlow, float impact, float threshold, boolean inverted) {
		static Look of(int rim, float bloom) {
			return new Look(rim, 0, List.of(), bloom, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, false);
		}

		Look withSilhouette(int argb) {
			return new Look(rim, argb, ghosts, bloom, zoomX, zoomY, zoom, drift, splitAngle, split, cutGlow, impact, threshold, inverted);
		}

		Look withGhosts(List<Ghost> more) {
			return new Look(rim, silhouette, more, bloom, zoomX, zoomY, zoom, drift, splitAngle, split, cutGlow, impact, threshold, inverted);
		}

		Look withZoom(float x, float y, float strength, float colours) {
			return new Look(rim, silhouette, ghosts, bloom, x, y, strength, colours, splitAngle, split, cutGlow, impact, threshold, inverted);
		}

		Look withSplit(float angle, float slid, float glow) {
			return new Look(rim, silhouette, ghosts, bloom, zoomX, zoomY, zoom, drift, angle, slid, glow, impact, threshold, inverted);
		}

		Look withImpact(float amount, float border, boolean other) {
			return new Look(rim, silhouette, ghosts, bloom, zoomX, zoomY, zoom, drift, splitAngle, split, cutGlow, amount, border, other);
		}
	}

	/** A slanted panel laid over the picture. Its four corners are on the screen in GUI units, in order around it. */
	interface Panel {
		float[] corners();

		/** Colour and lines behind the face; covers at least the panel. */
		void background(GuiGraphicsExtractor graphics);

		/** The face, at its place on the screen. */
		void face(GuiGraphicsExtractor graphics);

		/** The panel's edges, over the picture. */
		void border(GuiGraphicsExtractor graphics);
	}

	/** A scene drawn in the layers of an anime. Every method draws in GUI units, the same as on the screen. */
	interface Scene {
		void scenery(GuiGraphicsExtractor graphics);

		void behind(GuiGraphicsExtractor graphics);

		void actors(GuiGraphicsExtractor graphics);

		void front(GuiGraphicsExtractor graphics);

		List<Panel> panels();

		Look look();
	}

	private AnimeStage() {
	}

	/**
	 * Draws the scene and puts it on the screen inside the given rectangle (GUI units).
	 *
	 * @return false if the stage does not work or the frame rate asks for the plain scene
	 */
	static boolean render(GuiGraphicsExtractor screen, Scene scene, int x0, int y0, int x1, int y1) {
		return FilmStage.INSTANCE.film(screen, x0, y0, x1, y1, (stage, level) -> draw(stage, scene, level));
	}

	/** The scene without any shader, straight onto the screen. */
	static void plain(GuiGraphicsExtractor graphics, Scene scene) {
		scene.scenery(graphics);
		scene.behind(graphics);
		scene.actors(graphics);
		scene.front(graphics);
		for (Panel panel : scene.panels()) {
			float[] c = panel.corners();
			int left = (int) Math.ceil(Math.min(c[0], c[6]));
			int right = (int) Math.floor(Math.max(c[2], c[4]));
			int top = (int) Math.ceil(Math.max(c[1], c[3]));
			int bottom = (int) Math.floor(Math.min(c[5], c[7]));
			if (right > left && bottom > top) {
				graphics.pose().pushMatrix();
				graphics.pose().identity();
				graphics.enableScissor(left, top, right, bottom);
				graphics.pose().popMatrix();
				panel.background(graphics);
				panel.face(graphics);
				graphics.disableScissor();
				panel.border(graphics);
			}
		}
	}

	private static RenderTarget draw(FilmStage stage, Scene scene, int level) {
		Look look = scene.look();
		RenderTarget film = stage.film;
		RenderTarget other = stage.frame;
		FilmStage.clear(film);

		// 1. The set, painted at half the size: strokes twice as wide for a quarter of the work.
		if (level < 2) {
			FilmStage.clear(stage.sharp);
			stage.draw(stage.sharp, scene::scenery);
			FilmStage.clear(stage.background);
			stage.draw(stage.background, graphics -> stage.blit(stage.sharp, FxPipelines.COPY, 0xFFFFFFFF));
			stage.draw(stage.nearSoft, graphics -> stage.blit(stage.background, PAINT, 0xFFFFFFFF));
		}

		// 2. The actors alone on a clear picture.
		FilmStage.clear(stage.near, 0.0F);
		stage.draw(stage.near, scene::actors);

		// 3. All of it together.
		stage.draw(film, graphics -> {
			if (level < 2) {
				stage.blit(stage.nearSoft, FxPipelines.COPY, 0xFFFFFFFF);
				graphics.nextStratum();
			} else {
				scene.scenery(graphics);
				graphics.nextStratum();
			}
			scene.behind(graphics);
			graphics.nextStratum();
			for (Ghost ghost : look.ghosts()) {
				Matrix3x2f pose = new Matrix3x2f().translate(ghost.dx() + ghost.aroundX(), ghost.dy() + ghost.aroundY()).scale(ghost.scale())
						.translate(-ghost.aroundX(), -ghost.aroundY());
				stage.blit(stage.near, INK, ghost.argb(), pose);
				graphics.nextStratum();
			}
			stage.blit(stage.near, look.silhouette() != 0 ? INK : CEL, look.silhouette() != 0 ? look.silhouette() : look.rim());
			graphics.nextStratum();
			scene.front(graphics);
		});

		// 4. The panels: each on a picture of its own, cut out along its slanted edges.
		for (Panel panel : scene.panels()) {
			FilmStage.clear(stage.near, 0.0F);
			stage.draw(stage.near, panel::face);
			FilmStage.clear(stage.frame);
			stage.draw(stage.frame, graphics -> {
				panel.background(graphics);
				graphics.nextStratum();
				stage.blit(stage.near, CEL, look.rim());
			});
			stage.draw(film, graphics -> {
				stage.blitPiece(stage.frame, FxPipelines.COPY, panel.corners());
				graphics.nextStratum();
				panel.border(graphics);
			});
		}

		// 5. The camera's tricks. Each reads one picture and writes the other.
		if (look.bloom() > 0.01F && level < 1) {
			stage.bloom(film, look.bloom());
		}
		if ((look.zoom() > 0.01F || look.drift() > 0.01F) && level < 3) {
			int color = channels(look.zoomX() / stage.guiWidth(), 1.0F - look.zoomY() / stage.guiHeight(), look.zoom(), look.drift());
			film = pass(stage, film, other, ZOOM, color);
			other = film == stage.film ? stage.frame : stage.film;
		}
		if (look.split() > 0.001F || look.cutGlow() > 0.01F) {
			film = pass(stage, film, other, SPLIT, channels(look.splitAngle() / 180.0F + 0.5F, look.split(), look.cutGlow(), 1.0F));
			other = film == stage.film ? stage.frame : stage.film;
		}
		if (look.impact() > 0.01F) {
			film = pass(stage, film, other, IMPACT, channels(look.impact(), look.threshold(), look.inverted() ? 1.0F : 0.0F, 1.0F));
			other = film == stage.film ? stage.frame : stage.film;
		}
		return pass(stage, film, other, GRADE, 0xFFFFFFFF);
	}

	private static RenderTarget pass(FilmStage stage, RenderTarget from, RenderTarget to, RenderPipeline pipeline, int color) {
		FilmStage.clear(to);
		stage.draw(to, graphics -> stage.blit(from, pipeline, color));
		return to;
	}

	/** Four numbers from 0 to 1 as a colour: how the corners of a picture carry them to its shader. */
	private static int channels(float red, float green, float blue, float alpha) {
		return channel(alpha) << 24 | channel(red) << 16 | channel(green) << 8 | channel(blue);
	}

	private static int channel(float value) {
		return Math.round(255.0F * FxMath.clamp01(value));
	}
}
