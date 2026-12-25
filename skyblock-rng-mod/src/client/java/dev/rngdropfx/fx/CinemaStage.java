package dev.rngdropfx.fx;

import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import dev.rngdropfx.ui.FxPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix3x2f;

/**
 * Films a scene with a real camera's faults and a gaffer's lamps. Where the {@link AnimeStage} turns the picture into
 * a drawing, this one works on light:
 *
 * <ol>
 *   <li><b>The lens.</b> The set goes out of focus in discs, sharp only at the height of the actors' feet, and
 *       smears along the way the camera moves while the shutter is open.</li>
 *   <li><b>The lamps.</b> The actors are lit anew from behind, by the moon or by the fire, and throw a shadow and a
 *       faint reflection on the floor.</li>
 *   <li><b>The air.</b> What shines sends beams past everything that stands in front of it.</li>
 *   <li><b>The glass.</b> Bright parts glow and draw the streak of a wide-screen lens.</li>
 *   <li><b>Tricks.</b> A wave of pressure that bends the picture, and the stroke that cuts it.</li>
 *   <li><b>The laboratory.</b> Exposure, film colours, grain, vignette and the wide-screen bars.</li>
 * </ol>
 *
 * <p>It works with the pictures, the frame rate governor and the safety net of the {@link FilmStage}: when frames are
 * slow, first the streak and the reflections go, then the lens and the beams, then the smear.
 */
final class CinemaStage {
	private static final FilmPass BOKEH = new FilmPass("cine_bokeh", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
	private static final FilmPass PAN = new FilmPass("cine_pan", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
	private static final FilmPass LIGHT = new FilmPass("cine_light", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
	private static final RenderPipeline SHADE = FxPipelines.quads("cine_shade", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, "cine_shade");
	private static final FilmPass SPOT = new FilmPass("cine_spot", BlendFunction.TRANSLUCENT);
	private static final FilmPass SHAFTS = new FilmPass("cine_shafts", BlendFunction.TRANSLUCENT);
	private static final FilmPass FLARE = new FilmPass("cine_flare", BlendFunction.TRANSLUCENT);
	private static final FilmPass SHOCK = new FilmPass("cine_shock", BlendFunction.TRANSLUCENT);
	private static final FilmPass SPLIT = new FilmPass("cine_split", BlendFunction.TRANSLUCENT);
	private static final FilmPass GRADE = new FilmPass("cine_grade", BlendFunction.TRANSLUCENT);

	/** The colours of a {@link Lamp}; what lies between two neighbours is a mixture of them. */
	static final float MOON = 0.0F;
	static final float FIRE = 0.5F;
	static final float BLOOD = 1.0F;
	static final float FROST = 1.5F;
	static final float LANTERN = 2.0F;

	/**
	 * A lamp behind an {@link Actor}.
	 *
	 * @param angle    where it is around the actor as seen on the picture, in radians against the clock from the right
	 * @param strength how bright the edge towards it is, 0 to 1
	 * @param dark     how dark the side towards the camera is, 0 to 1
	 * @param color    {@link #MOON} to {@link #LANTERN}
	 */
	record Lamp(float angle, float strength, float dark, float color) {
		/** Lights a picture of an actor and puts it on an empty one. */
		private void light(RenderTarget actor, RenderTarget to) {
			FilmStage.clear(to, 0.0F);
			LIGHT.run(actor, to, angle, FxMath.clamp01(strength), FxMath.clamp01(dark), 4.0F * FxMath.clamp01(color / LANTERN));
		}
	}

	/**
	 * Someone or something in front of the set, on a picture of its own.
	 *
	 * @param draw       draws it, in GUI units, the same as on the screen
	 * @param lamp       how it is lit, or null to show it as it was drawn
	 * @param blur       how far it is out of focus, 0 to 1
	 * @param shadow     moves its outline to where its shadow falls, or null for none
	 * @param shadowed   how dark the shadow is, 0 to 1
	 * @param mirror     moves its picture to where the floor mirrors it, or null for none
	 * @param mirrored   how clear the reflection is, 0 to 1
	 */
	record Actor(Consumer<GuiGraphicsExtractor> draw, Lamp lamp, float blur, Matrix3x2f shadow, float shadowed, Matrix3x2f mirror, float mirrored) {
		static Actor plain(Consumer<GuiGraphicsExtractor> draw) {
			return new Actor(draw, null, 0.0F, null, 0.0F, null, 0.0F);
		}
	}

	/** How one moment is filmed. Everything starts switched off; places are on the screen in GUI units. */
	static final class Look {
		/** How far the set is out of focus, 0 to 1; the height that stays sharp; how far around it (GUI units), 0 for none. */
		float blur;
		float focusY;
		float focusRange;
		/** How far the set moved across the picture while the shutter was open (GUI units). */
		float panX;
		float panY;
		/** Beams of light: their source, how much of the set around it shines, how clear of them it stays and how strong they are, 0 to 1. */
		float shaftX;
		float shaftY;
		float shaftSpot;
		float shaftClear = 0.85F;
		float shafts;
		float bloom = 0.5F;
		float flare;
		/** The colour of the streak: 0 blue violet, 1 golden. */
		float flareWarm;
		/** The wave of pressure: its middle, its radius (GUI units) and its strength, 0 to 1. */
		float shockX;
		float shockY;
		float shockRadius;
		float shock;
		/** The cut: its angle in degrees, how far the halves slid, how bright it glows and how far it has run, 0 to 1. */
		float splitAngle;
		float split;
		float cutGlow;
		float cutRun = 1.0F;
		/** Stops brighter (or darker) than it was shot, -2 to 2; how much colour is left; height of each bar (GUI units). */
		float exposure;
		float colour = 1.0F;
		/** The film in the camera: 1 turns the shadows violet, 0 leaves them the cold blue of a night on earth. */
		float violet = 1.0F;
		float bars;
	}

	/** A scene drawn in the layers this stage needs. Every method draws in GUI units, the same as on the screen. */
	interface Scene {
		/** The set and its sky. */
		void scenery(GuiGraphicsExtractor graphics);

		/** What shines by itself besides the bright parts of the set, on black: the source of the beams. */
		void shine(GuiGraphicsExtractor graphics);

		/** Smoke, light and ground between the set and the actors. */
		void behind(GuiGraphicsExtractor graphics);

		/** At most two, the one farther away first. */
		List<Actor> actors();

		/** What stands behind the second actor but in front of the first. */
		default void between(GuiGraphicsExtractor graphics) {
		}

		/**
		 * What an actor's own outline gives off, such as {@link FireAura}. Not asked for in a plain picture.
		 *
		 * @param picture the actor alone on a clear picture
		 * @param over    false before the actor is drawn, true after it
		 */
		default void aura(GuiGraphicsExtractor graphics, int actor, TextureSetup picture, boolean over) {
		}

		/** Everything in front of the actors. */
		void front(GuiGraphicsExtractor graphics);

		Look look();
	}

	private CinemaStage() {
	}

	/**
	 * Films the scene, which fills the stage {@code from}, and shows it.
	 *
	 * @return false if the stage does not work or the frame rate asks for the plain scene
	 */
	static boolean render(GuiGraphicsExtractor screen, Scene scene, SceneFrame from, FilmWindow window) {
		boolean whole = window.frame().fullscreen;
		float left = whole ? window.x0() : from.left;
		float top = whole ? window.y0() : from.top;
		float right = whole ? window.x1() : from.left + SceneFrame.WIDTH * from.scale;
		float bottom = whole ? window.y1() : from.top + SceneFrame.HEIGHT * from.scale;
		return FilmStage.INSTANCE.film(screen, left, top, right, bottom, window, graphics -> plain(graphics, scene), (stage, level) -> draw(stage, scene, level));
	}

	/** The scene without any shader, straight onto the screen. */
	static void plain(GuiGraphicsExtractor graphics, Scene scene) {
		scene.scenery(graphics);
		scene.behind(graphics);
		List<Actor> actors = scene.actors();
		for (int i = 0; i < actors.size(); i++) {
			actors.get(i).draw().accept(graphics);
			if (i == 0) {
				scene.between(graphics);
			}
		}
		if (actors.isEmpty()) {
			scene.between(graphics);
		}
		scene.front(graphics);
	}

	private static RenderTarget draw(FilmStage stage, Scene scene, int level) {
		Look look = scene.look();
		List<Actor> actors = scene.actors();
		float width = stage.guiWidth();
		float height = stage.guiHeight();
		boolean lens = level < 2 && look.blur > 0.01F && FilmPass.works(BOKEH);
		float panX = quarter(look.panX / width);
		float panY = quarter(look.panY / height);
		boolean pan = level < 3 && Math.abs(panX) + Math.abs(panY) > 0.004F && FilmPass.works(PAN);
		boolean shaded = FilmStage.works(SHADE);
		boolean lit = FilmPass.works(LIGHT);

		// 1. The set, and the same out of focus and smeared at half the size.
		FilmStage.clear(stage.sharp);
		stage.draw(stage.sharp, scene::scenery);
		if (lens) {
			// In two goes: a small disc first, which fills the gaps between the taps of the big one.
			float focus = FxMath.clamp01(1.0F - look.focusY / height);
			float range = FxMath.clamp01(look.focusRange / height);
			FilmStage.clear(stage.glow, 0.0F);
			BOKEH.run(stage.sharp, stage.glow, FxMath.clamp01(look.blur * 0.22F), focus, range, 0.0F);
			FilmStage.clear(stage.background, 0.0F);
			BOKEH.run(stage.glow, stage.background, FxMath.clamp01(look.blur), focus, range, 1.0F);
		}
		if (pan) {
			FilmStage.clear(stage.nearSoft, 0.0F);
			PAN.run(stage.sharp, stage.nearSoft, panX, panY, 0.0F, 0.0F);
			if (lens) {
				PAN.run(stage.background, stage.nearSoft, panX, panY, 0.0F, 0.0F);
			}
		}

		// 2. Each actor on a clear picture, out of focus where the shot asks for it.
		RenderTarget[] cast = new RenderTarget[actors.size()];
		for (int i = 0; i < cast.length; i++) {
			Actor actor = actors.get(i);
			TextureTarget own = i == 0 ? stage.near : stage.second();
			FilmStage.clear(own, 0.0F);
			stage.draw(own, actor.draw());
			cast[i] = own;
			if (level < 2 && actor.blur() > 0.02F && FilmPass.works(BOKEH)) {
				FilmStage.clear(stage.glow, 0.0F);
				BOKEH.run(own, stage.glow, FxMath.clamp01(actor.blur()), 0.0F, 0.0F, 0.0F);
				FilmStage.clear(own, 0.0F);
				stage.draw(own, graphics -> stage.blit(stage.glow, FxPipelines.LAYER, 0xFFFFFFFF));
			}
		}

		// 3. All of it together.
		RenderTarget film = stage.film;
		RenderTarget other = stage.frame;
		FilmStage.clear(film);
		FilmStage.COPY.run(stage.sharp, film);
		stage.draw(film, graphics -> {
			if (pan) {
				stage.blit(stage.nearSoft, FxPipelines.LAYER, 0xFFFFFFFF);
			} else if (lens) {
				stage.blit(stage.background, FxPipelines.LAYER, 0xFFFFFFFF);
			}
			graphics.nextStratum();
			for (int i = 0; i < cast.length; i++) {
				Actor actor = actors.get(i);
				if (actor.mirror() != null && actor.mirrored() > 0.01F && level < 1 && shaded) {
					stage.blit(cast[i], SHADE, FxMath.argb(actor.mirrored(), 0xB8A8E0), actor.mirror());
					graphics.nextStratum();
				}
				if (actor.shadow() != null && actor.shadowed() > 0.01F && shaded) {
					stage.blit(cast[i], SHADE, FxMath.argb(actor.shadowed(), 0x000000), actor.shadow());
					graphics.nextStratum();
				}
			}
			scene.behind(graphics);
			graphics.nextStratum();
			boolean taken = false;
			for (int i = 0; i < cast.length; i++) {
				Lamp lamp = lit ? actors.get(i).lamp() : null;
				TextureSetup own = FilmStage.texture(cast[i]);
				scene.aura(graphics, i, own, false);
				graphics.nextStratum();
				if (lamp != null) {
					if (taken) {
						// The actors are lit on the same picture one after the other: the last one must be in the film by now.
						stage.flush();
					}
					lamp.light(cast[i], stage.frame);
					taken = true;
				}
				stage.blit(lamp != null ? stage.frame : cast[i], FxPipelines.LAYER, 0xFFFFFFFF);
				graphics.nextStratum();
				if (level < 2) {
					scene.aura(graphics, i, own, true);
					graphics.nextStratum();
				}
				if (i == 0) {
					scene.between(graphics);
					graphics.nextStratum();
				}
			}
			if (cast.length == 0) {
				scene.between(graphics);
				graphics.nextStratum();
			}
			scene.front(graphics);
		});

		// 4. The beams: only what shines, the actors black before it, dragged away from the source.
		if (look.shafts > 0.01F && level < 2 && shaded && FilmPass.works(SPOT, SHAFTS)) {
			float shaftX = look.shaftX / width;
			float shaftY = 1.0F - look.shaftY / height;
			FilmStage.clear(stage.glow);
			if (look.shaftSpot > 0.0F) {
				SPOT.run(stage.sharp, stage.glow, FxMath.clamp01(shaftX), FxMath.clamp01(shaftY), FxMath.clamp01(look.shaftSpot / height), 0.0F);
			}
			stage.draw(stage.glow, graphics -> {
				scene.shine(graphics);
				graphics.nextStratum();
				for (RenderTarget actor : cast) {
					stage.blit(actor, SHADE, 0xFF000000);
				}
			});
			FilmStage.clear(stage.background);
			SHAFTS.run(stage.glow, stage.background, source(shaftX), source(shaftY), FxMath.clamp01(look.shaftClear), FxMath.clamp01(look.shafts));
			FilmStage.ADD.run(stage.background, film, 1.0F, 0.0F, 0.0F, 0.0F);
		}

		// 5. What the glass adds.
		if (look.bloom > 0.01F && level < 3) {
			stage.bloom(film, look.bloom);
		}
		if (look.flare > 0.01F && level < 1 && FilmPass.works(FLARE)) {
			FilmStage.COPY.run(film, stage.background);
			FilmStage.clear(stage.glow);
			FLARE.run(stage.background, stage.glow, FxMath.clamp01(look.flare), FxMath.clamp01(look.flareWarm), 0.0F, 0.0F);
			FilmStage.ADD.run(stage.glow, film, 1.0F, 0.0F, 0.0F, 0.0F);
		}

		// 6. The tricks. Each reads one picture and writes the other.
		if (look.shock > 0.01F && FilmPass.works(SHOCK)) {
			SHOCK.run(film, other, FxMath.clamp01(look.shockX / width), FxMath.clamp01(1.0F - look.shockY / height), Math.clamp(look.shockRadius / height, 0.0F, 1.6F),
					FxMath.clamp01(look.shock));
			film = other;
			other = film == stage.film ? stage.frame : stage.film;
		}
		if ((look.split > 0.001F || look.cutGlow > 0.01F) && FilmPass.works(SPLIT)) {
			SPLIT.run(film, other, (float) Math.toRadians(Math.clamp(look.splitAngle, -90.0F, 90.0F)), FxMath.clamp01(look.split), FxMath.clamp01(look.cutGlow),
					Math.clamp(look.cutRun, 0.02F, 1.0F));
			film = other;
			other = film == stage.film ? stage.frame : stage.film;
		}
		if (!FilmPass.works(GRADE)) {
			return film;
		}
		GRADE.run(film, other, Math.clamp(look.exposure, -2.0F, 2.0F), FxMath.clamp01(look.colour), Math.clamp(look.bars / height, 0.0F, 0.25F), FxMath.clamp01(look.violet));
		return other;
	}

	/** At most a quarter of the picture to either side. */
	private static float quarter(float way) {
		return Math.clamp(way, -0.25F, 0.25F);
	}

	/** The source of the beams may lie a little outside the picture. */
	private static float source(float at) {
		return Math.clamp(at, -0.25F, 1.25F);
	}
}
