package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.joml.Matrix3x2f;

/**
 * The {@link VoidgloomDuel} as a film shot with a real camera, by the {@link CinemaStage}: the same story as the
 * {@link VoidgloomAnime}, but nothing in it is drawn. No ink, no panels, no stars around a hit: moonlight from behind,
 * beams of light in the haze, a lens that is only sharp where it should be, smoke and fire from a simulation.
 *
 * <ol>
 *   <li><b>Stare.</b> Over your shoulder: the Seraph before the moon. Then its eyes, then yours, as close as a lens
 *       gets.</li>
 *   <li><b>Dash.</b> The camera runs beside you, the ruins smear past.</li>
 *   <li><b>Clash.</b> Three strokes, each a trail of light in the air and a rain of sparks. Ferocity cuts in red.</li>
 *   <li><b>Vanish.</b> You go up in smoke, here and there and gone; then you hang in the light of the moon.</li>
 *   <li><b>Cut.</b> A hair of light runs through the picture, and space slips apart along it.</li>
 *   <li><b>Blast.</b> The void burns behind your back; the wave of pressure bends the picture.</li>
 * </ol>
 */
final class VoidgloomCinema extends VoidgloomDuel {
	private static final float[] SHORT_LENGTHS = {0.2F, 1.95F, 0.65F, 1.5F, 0.9F, 1.1F, 0.85F, 2.4F, 0.45F};
	private static final float[] BIG_LENGTHS = {0.2F, 1.95F, 0.65F, 1.5F, 0.9F, 1.1F, 0.8F, 0.55F, 3.4F, 0.55F};
	/** When the stare cuts to the Seraph's eyes and when to yours. */
	private static final float ITS_EYES = 0.98F;
	private static final float YOUR_EYES = 1.48F;
	/** How long the shutter stays open: a film frame. */
	private static final float SHUTTER = 1.0F / 24.0F;
	/** Height of the wide-screen bars, in stage units. */
	private static final float BARS = 21.0F;
	/** Where the light comes from in the world: the moon stands behind the Seraph, high up. */
	private static final float[] MOONLIGHT = {0.80F, 0.52F, -0.28F};

	private static final Atlas.Flipbook VOID_FIRE = Atlas.book("voidfire");
	private static final Atlas.Sprite GLOW = Atlas.sprite("glow");
	private static final Atlas.Flipbook WISP = Atlas.book("smoke");
	private static final Boxes3D.Skin OBSIDIAN = new Boxes3D.Skin(Identifier.withDefaultNamespace("textures/block/obsidian.png"), 16, 16);
	private static final Boxes3D.Skin CRYING = new Boxes3D.Skin(Identifier.withDefaultNamespace("textures/block/crying_obsidian.png"), 16, 16);

	/** Height of the Seraph's eyes. */
	private static final float EYES_Y = 2.835F;

	private static final int MOONSHINE = 0xD8C6FF;
	private static final int EDGE = 0xEAF6FF;
	private static final int TRAIL = 0x7A6CFF;
	private static final int BLOOD = 0xFF2A3C;
	private static final int SMOKE = 0x4A3A66;

	VoidgloomCinema(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		super(event, dropNumber, durationMultiplier, preview, SHORT_LENGTHS, BIG_LENGTHS);
	}

	@Override
	void stareCues() {
		cue(STARE, ITS_EYES, SoundEvents.ENDERMAN_STARE, 0.7F, 0.55F);
		cue(STARE, ITS_EYES, SoundEvents.WARDEN_HEARTBEAT, 0.8F, 1.0F);
		cue(STARE, YOUR_EYES, SoundEvents.WARDEN_HEARTBEAT, 1.0F, 1.0F);
		cue(STARE, YOUR_EYES + 0.18F, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.8F);
	}

	@Override
	void show(GuiGraphicsExtractor graphics, Font font, Confetti confetti, SceneFrame frame, float t, int x0, int y0, int x1, int y1) {
		// Asks for the skin of a head early, so it is there when the drop appears.
		ItemImages.cube(SceneReveal.imageName(event));
		Shot shown = null;
		if (!preview && RngConfig.get().filmLook) {
			// The stage films the whole picture; in a window it is shown smaller.
			SceneFrame stage = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), true);
			Shot shot = new Shot(font, confetti, stage, graphics.guiWidth(), t, false);
			if (CinemaStage.render(graphics, shot, stage, fullscreen, x0, y0, x1, y1)) {
				shown = shot;
			}
		}
		if (shown == null) {
			shown = new Shot(font, confetti, frame, graphics.guiWidth(), t, true);
			CinemaStage.plain(graphics, shown);
			shown.plainBars(graphics, frame);
		}
		shown.titles(graphics, frame);
	}

	/** One moment of the film. */
	private final class Shot extends Moment implements CinemaStage.Scene {
		/** Drawn straight onto the screen, without the stage's shaders. */
		private final boolean plain;

		Shot(Font font, Confetti confetti, SceneFrame frame, int screenWidth, float t, boolean plain) {
			super(font, confetti, frame, screenWidth, t, 0.0F);
			this.plain = plain;
			this.camera.daylight = part == BLAST || part >= reveal ? 0xA68CC8 : 0x8E80B8;
		}

		// ----- The camera -----

		/** Which piece of the stare is on: 0 for the wide shot, 1 for its eyes, 2 for yours. */
		private int close() {
			return part != STARE || s < ITS_EYES ? 0 : s < YOUR_EYES ? 1 : 2;
		}

		/** A number for every uninterrupted shot: between two of them the camera jumps instead of moving. */
		private int take() {
			return part * 10 + (part == STARE ? close() : part == CLASH ? side() : leaping() ? 1 : 0);
		}

		@Override
		Camera3D camera() {
			int close = close();
			if (close == 0) {
				return super.camera();
			}
			float[] hand = FilmRig.handheld(t, 0.7F);
			if (close == 1) {
				float u = (s - ITS_EYES) / (YOUR_EYES - ITS_EYES);
				return new Camera3D(BOSS_X, 2.80F, 0.0F, (float) Math.toRadians(-63.0F + 3.0F * u) + hand[0], (float) Math.toRadians(-3.0F) + hand[1],
						(float) Math.toRadians(2.0F), 205.0F + 24.0F * u, 164.0F, 91.0F, 6.0F);
			}
			float u = (s - YOUR_EYES) / (clock.length(STARE) - YOUR_EYES);
			return new Camera3D(HOME_X, 1.60F, -0.35F, (float) Math.toRadians(66.0F - 4.0F * u) + hand[0], (float) Math.toRadians(2.0F) + hand[1],
					(float) Math.toRadians(-2.0F), 205.0F + 24.0F * u, 150.0F, 90.0F, 6.0F);
		}

		@Override
		float pivot(boolean boss) {
			return close() == 0 ? super.pivot(boss) : boss ? 2.62F : 1.56F;
		}

		@Override
		float reach(boolean boss) {
			return close() == 0 ? super.reach(boss) : 0.95F;
		}

		@Override
		boolean bleeds() {
			// Light, not colour, tells of the hits.
			return false;
		}

		// ----- How it is filmed -----

		@Override
		public CinemaStage.Look look() {
			CinemaStage.Look look = new CinemaStage.Look();
			look.colour = 0.88F;
			boolean flash = RngConfig.get().screenFlash;
			float scale = frame.scale;
			// On an ultra-wide or a narrow screen the film has black borders of its own.
			look.bars = bars() <= 0.0F ? 0.0F : frame.top + bars() * scale;
			look.bloom = 0.42F;
			look.flare = 0.35F;
			CinemaSky.Moon moon = moon();
			if (moon != null) {
				look.shaftX = frame.screenX(moon.x());
				look.shaftY = frame.screenY(moon.y());
				look.shaftSpot = moon.size() * 0.72F * scale;
				look.shafts = 0.55F;
			}
			pan(look);
			camera.project(BOSS_X, 0.0F, 0.0F, p);
			look.focusY = frame.screenY(p[1]);
			switch (part) {
				case IN, STARE -> {
					if (close() == 0) {
						look.blur = 0.30F;
						look.focusRange = 60.0F * scale;
						look.shafts = 0.75F;
					} else {
						look.blur = 0.85F;
						look.shafts = 0.0F;
						look.flare = 0.6F;
					}
				}
				case DASH -> {
					look.blur = 0.22F;
					look.focusRange = 70.0F * scale;
				}
				case CLASH -> {
					look.blur = 0.34F;
					look.focusRange = 64.0F * scale;
					for (int i = 0; i < STROKES.length; i++) {
						float since = s - clashFilmTime(i);
						if (since >= 0.0F && since < 0.22F) {
							look.exposure = flash ? 0.9F * (1.0F - since / 0.22F) : 0.0F;
							camera.project(BOSS_X - 0.2F, 1.65F, 0.0F, p);
							look.shockX = frame.screenX(p[0]);
							look.shockY = frame.screenY(p[1]);
							look.shockRadius = (6.0F + 120.0F * FxMath.easeOutCubic(since / 0.22F)) * scale;
							look.shock = 0.35F * (1.0F - since / 0.22F);
						}
					}
				}
				case VANISH -> {
					if (leaping()) {
						look.blur = 0.10F;
						look.shafts = 1.0F;
						look.flare = 0.8F;
						look.exposure = 0.12F;
					} else {
						look.blur = 0.40F;
						look.focusRange = 60.0F * scale;
						look.exposure = -0.55F * FxMath.clamp01(s / 0.1F);
						look.colour = 0.80F;
					}
				}
				case CUT -> {
					look.blur = 0.16F;
					look.focusRange = 70.0F * scale;
					look.splitAngle = CUT_ANGLE;
					if (s < LINE) {
						look.exposure = -1.5F;
						look.colour = 0.45F;
						look.cutRun = FxMath.easeOutCubic(s / LINE);
						look.cutGlow = 1.0F;
					} else if (s < CLOSED) {
						float open = FilmRig.settle((s - LINE) / 0.55F);
						look.split = 0.40F * open;
						look.cutGlow = 0.25F + 0.75F * (1.0F - FxMath.clamp01((s - LINE) / 0.45F));
						look.exposure = flash ? 1.3F * (1.0F - FxMath.clamp01((s - LINE) / 0.16F)) - 0.25F * open : -0.25F * open;
						look.colour = 0.45F + 0.40F * open;
					} else {
						float shut = FxMath.clamp01((s - CLOSED) / 0.05F);
						look.split = 0.40F * (1.0F - shut);
						look.cutGlow = 0.8F * (1.0F - FxMath.clamp01((s - CLOSED) / 0.2F));
						float grown = FxMath.clamp01((s - CLOSED) / (clock.length(CUT) - CLOSED));
						camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
						look.shaftX = frame.screenX(p[0]);
						look.shaftY = frame.screenY(p[1]);
						look.shaftSpot = 0.0F;
						look.shafts = 0.35F + 0.65F * grown;
						look.flare = 0.35F + 0.65F * grown;
						look.exposure = 0.5F * grown;
					}
				}
				case BLAST -> {
					float burn = 1.0F - FxMath.clamp01(s / 0.75F);
					look.blur = 0.20F;
					look.focusRange = 70.0F * scale;
					camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
					look.shaftX = frame.screenX(p[0]);
					look.shaftY = frame.screenY(p[1]);
					look.shaftSpot = 0.0F;
					look.shafts = 0.42F * burn;
					look.flare = 0.9F * burn;
					look.exposure = flash ? 1.3F * (1.0F - FxMath.clamp01(s / 0.13F)) : 0.0F;
					look.shockX = look.shaftX;
					look.shockY = look.shaftY;
					look.shockRadius = (10.0F + 260.0F * FxMath.easeOutCubic(FxMath.clamp01(s / 0.6F))) * scale;
					look.shock = 1.0F - FxMath.clamp01(s / 0.6F);
				}
				default -> {
					look.flare = 0.55F;
					look.shaftSpot = 0.0F;
					look.shaftClear = 0.0F;
					look.shaftX = frame.screenX(160.0F);
					look.shaftY = frame.screenY(dropY());
					float since = clock.sinceReveal(t);
					if (dark()) {
						look.shafts = part < reveal ? 0.0F : 0.8F * FxMath.clamp01((since - 0.3F) / 0.25F) * clock.revealVisibility(t);
						look.flare = part < reveal ? 0.0F : 1.0F;
						look.exposure = part < reveal || !flash ? 0.0F : 1.2F * (1.0F - FxMath.clamp01(Math.abs(since - 0.32F) / 0.14F));
					} else {
						// The focus is pulled from the island to the drop.
						float pulled = FilmRig.smooth(since / 0.5F);
						look.blur = 0.20F + 0.55F * pulled;
						look.focusRange = 70.0F * scale * (1.0F - pulled);
						look.shafts = 0.55F * pulled * clock.revealVisibility(t);
						look.exposure = -0.25F * pulled;
					}
				}
			}
			return look;
		}

		/** How far the set moves across the picture while the shutter is open: from where it was a film frame ago. */
		private void pan(CinemaStage.Look look) {
			if (part >= reveal || s < SHUTTER) {
				return;
			}
			Shot before = new Shot(font, confetti, frame, screenWidth, t - SHUTTER, plain);
			if (before.take() != take()) {
				return;
			}
			// A point of the set far behind what the camera looks at.
			float away = 7.0F;
			float x = camera.targetX - (float) Math.sin(camera.yaw) * away;
			float z = camera.targetZ - (float) Math.cos(camera.yaw) * away;
			camera.project(x, 1.5F, z, p);
			float nowX = p[0];
			float nowY = p[1];
			before.camera.project(x, 1.5F, z, p);
			// The shaking of a hit is quicker than a shutter: smeared whole, nothing would be left of the picture.
			float open = part == DASH || part == VANISH ? 1.0F : 0.4F;
			look.panX = (nowX - p[0]) * frame.scale * open;
			look.panY = (nowY - p[1]) * frame.scale * open;
		}

		private float bars() {
			if (part < reveal) {
				return BARS;
			}
			// They open for the drop and its name.
			return FilmRig.lerp(BARS, 11.0F, FilmRig.smooth(clock.sinceReveal(t) / 0.6F));
		}

		private float dropY() {
			float since = clock.sinceReveal(t) - (great ? 0.3F : 0.0F);
			float bob = since >= TotemReveal.FLIGHT ? (float) Math.sin(t * 2.2F) * 1.3F : 0.0F;
			return (great ? 70.0F : 67.0F) + bob;
		}

		// ----- The set -----

		private void on(GuiGraphicsExtractor graphics) {
			frame.push(graphics);
			frame.clip(graphics);
		}

		private void off(GuiGraphicsExtractor graphics) {
			frame.unclip(graphics);
			frame.pop(graphics);
		}

		/** Where the moon hangs in this shot, or null. */
		private CinemaSky.Moon moon() {
			if (part <= STARE) {
				return close() == 0 ? new CinemaSky.Moon(214.0F - 3.0F * s, 62.0F, 116.0F) : null;
			}
			if (leaping()) {
				return new CinemaSky.Moon(163.0F, 86.0F, 150.0F);
			}
			if (part == CUT) {
				return new CinemaSky.Moon(214.0F, 58.0F, 62.0F);
			}
			if (part >= BLAST) {
				return new CinemaSky.Moon(214.0F, 52.0F, 52.0F);
			}
			return null;
		}

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (dark()) {
				Paint.fill(graphics, 0, 0, (int) W, (int) H, 0xFF000000);
			} else {
				CinemaSky.draw(graphics, camera, t, moon());
				VoidSepulture.drawArena(graphics, camera, t, VoidSepulture.Beams.NONE);
			}
			off(graphics);
		}

		@Override
		public void shine(GuiGraphicsExtractor graphics) {
			// This picture is half as big as the others, so nothing may be clipped to theirs.
			frame.push(graphics);
			if (part == CUT && s >= CLOSED) {
				float grown = FxMath.clamp01((s - CLOSED) / (clock.length(CUT) - CLOSED));
				camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
				float unit = camera.zoom * p[2];
				Shapes.light(graphics, p[0], p[1], unit * (1.1F + 1.0F * grown), FxMath.argb(1.0F, 0xE9C8FF));
				Shapes.light(graphics, p[0], p[1], unit * (0.7F + 0.7F * grown), 0xFFFFFFFF);
			} else if (part == BLAST) {
				fire(graphics, 1.0F);
			} else if (part >= reveal) {
				float visible = clock.revealVisibility(t);
				int color = dropColor();
				float y = dropY();
				Shapes.light(graphics, 160.0F, y, great ? 48.0F : 38.0F, FxMath.argb(visible, color));
				Shapes.light(graphics, 160.0F, y, great ? 34.0F : 26.0F, FxMath.argb(visible, FxMath.mix(color, 0xFFFFFF, 0.6F)));
				if (RngConfig.get().lightRays) {
					// Two fans of beams that turn against each other: where they meet, a beam flares up.
					float far = great ? 150.0F : 100.0F;
					Shapes.rays(graphics, 160.0F, y, far, t * 0.10F, FxMath.argb(0.75F * visible, color));
					Shapes.rays(graphics, 160.0F, y, far * 0.8F, 1.3F - t * 0.07F, FxMath.argb(0.75F * visible, FxMath.mix(color, 0xFFFFFF, 0.4F)));
				}
			}
			frame.pop(graphics);
		}

		private int dropColor() {
			return event.itemColor() == 0 ? VOID_LIGHT : FxMath.mix(event.itemColor(), 0xFFFFFF, 0.15F);
		}

		// ----- Between the set and the actors -----

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (dark()) {
				if (part >= reveal) {
					behindGreatDrop(graphics);
				}
			} else {
				if (plain) {
					plainShadows(graphics);
				}
				if (close() == 0 && !leaping()) {
					groundFog(graphics);
				}
				if (part == BLAST || part >= reveal) {
					groundRing(graphics);
					fire(graphics, 1.0F);
				}
				if (part >= reveal) {
					behindDrop(graphics);
				}
			}
			off(graphics);
		}

		private void plainShadows(GuiGraphicsExtractor graphics) {
			if (part < BLAST && !leaping()) {
				camera.disc(graphics, BOSS_X, 0.02F, 0.0F, 0.6F, 14, FxMath.argb(0.5F, 0x000000));
			}
			float[] you = leaping() || part >= reveal ? null : you();
			if (you != null && close() == 0) {
				camera.disc(graphics, you[0], 0.02F, you[2], 0.45F, 14, FxMath.argb(0.5F, 0x000000));
			}
		}

		/** Thin mist that creeps over the floor, lit by the moon. */
		private void groundFog(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 16; i++) {
				double angle = Math.PI * 2.0 * Shapes.hash(i * 7 + 300);
				float far = 2.5F + 6.0F * Shapes.hash(i * 7 + 301);
				float x = 0.6F + (float) Math.cos(angle) * far + 0.35F * t * (Shapes.hash(i * 7 + 302) - 0.2F);
				float z = (float) Math.sin(angle) * far;
				if (camera.depth(x, 0.3F, z) > 2.5F) {
					continue;
				}
				camera.project(x, 0.35F, z, p);
				float size = camera.zoom * p[2] * (2.4F + 1.6F * Shapes.hash(i * 7 + 303));
				Shapes.light(graphics, p[0], p[1], size * 0.62F, FxMath.argb(0.075F, 0xA48CE0));
			}
		}

		/** The void burns: a ball of violet fire that turns to smoke, with a smaller one inside it. */
		private void fire(GuiGraphicsExtractor graphics, float alpha) {
			float since = part == BLAST ? s : clock.length(BLAST) + clock.sinceReveal(t);
			float life = 1.55F;
			if (part < BLAST || since >= life) {
				return;
			}
			camera.project(BOSS_X, BOSS_PIVOT + 0.55F * since, 0.0F, p);
			float unit = camera.zoom * p[2];
			float grown = FxMath.easeOutCubic(FxMath.clamp01(since / 0.5F));
			float size = unit * (4.4F + 5.0F * grown);
			float glow = 1.0F - FxMath.clamp01(since / 0.6F);
			Shapes.light(graphics, p[0], p[1], size * 0.75F, FxMath.argb(0.40F * glow * alpha, 0x8A38F0));
			// White hot at the bang: held back, or nothing but white would be left of it.
			float held = 1.0F - FxMath.clamp01((since - 0.15F) / 0.35F);
			burn(graphics, since / life, p[0] - unit * 0.5F, p[1] - unit * 0.1F, size * 0.86F, 2.2F, FxMath.argb(0.9F * alpha, FxMath.mix(0xD8C8FF, 0x8850C8, held)));
			burn(graphics, since / life * 1.12F, p[0], p[1], size, 0.0F, FxMath.argb(alpha, FxMath.mix(0xE4C0FF, 0xB880F0, held)));
			float flash = 1.0F - FxMath.clamp01(since / 0.16F);
			Shapes.light(graphics, p[0], p[1], unit * (1.2F + 2.4F * grown), FxMath.argb(flash * alpha, 0xFFE8FF));
		}

		/** The film of the fire, each picture melting into the next. */
		private void burn(GuiGraphicsExtractor graphics, float progress, float x, float y, float size, float angle, int argb) {
			if (progress >= 1.0F) {
				return;
			}
			int frames = VOID_FIRE.length();
			float at = progress * frames;
			float next = at - (float) Math.floor(at);
			Paint.sprite(graphics, VOID_FIRE.at(progress), x, y, size, size, angle, argb, false);
			if (at + 1.0F < frames) {
				Paint.sprite(graphics, VOID_FIRE.at(progress + 1.0F / frames), x, y, size, size, angle, Math.round((argb >>> 24) * next) << 24 | argb & 0xFFFFFF,
						false);
			}
		}

		/** Dust that the wave of pressure drives over the floor. */
		private void groundRing(GuiGraphicsExtractor graphics) {
			float since = part == BLAST ? s : clock.length(BLAST) + clock.sinceReveal(t);
			float life = 1.1F;
			if (since >= life) {
				return;
			}
			float f = since / life;
			float radius = 1.0F + 6.4F * FxMath.easeOutCubic(f);
			for (int i = 0; i < 30; i++) {
				double angle = Math.PI * 2.0 * (i + 0.6F * Shapes.hash(i * 3 + 50)) / 30.0;
				float r = radius * (0.85F + 0.3F * Shapes.hash(i * 3 + 51));
				float x = BOSS_X + (float) Math.cos(angle) * r;
				float z = (float) Math.sin(angle) * r;
				if (camera.depth(x, 0.3F, z) > 4.0F) {
					continue;
				}
				camera.project(x, 0.30F + 0.4F * f, z, p);
				float size = camera.zoom * p[2] * (1.1F + 1.7F * f);
				smoke(graphics, p[0], p[1], size, i, 0.1F + 0.85F * f, FxMath.argb(0.55F, FxMath.mix(0xC79CFF, SMOKE, FxMath.clamp01(f * 2.2F))));
			}
		}

		private void behindDrop(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t);
			float visible = clock.revealVisibility(t) * FxMath.clamp01(since / 0.35F);
			int color = dropColor();
			Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(0.42F * visible, 0x05020C));
			Shapes.light(graphics, 160.0F, dropY(), 96.0F, FxMath.argb(0.30F * visible, color));
			Shapes.light(graphics, 160.0F, dropY(), 40.0F, FxMath.argb(0.38F * visible, FxMath.mix(color, 0xFFFFFF, 0.4F)));
			ignition(graphics);
			if (plain && RngConfig.get().lightRays) {
				Shapes.rays(graphics, 160.0F, dropY(), 130.0F, t * 0.12F, FxMath.argb(0.30F * visible, color));
			}
		}

		/** Black. A point of light ignites, flares across the lens, and smoke drifts through its glow. */
		private void behindGreatDrop(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t);
			float visible = clock.revealVisibility(t);
			int color = dropColor();
			float x = 160.0F;
			float y = dropY();
			float haze = FxMath.clamp01((since - 0.3F) / 0.7F) * visible;
			for (int i = 0; i < 12; i++) {
				float drift = Shapes.hash(i * 5 + 80) + t * (0.02F + 0.03F * Shapes.hash(i * 5 + 81));
				float px = W * (1.3F * (drift - (float) Math.floor(drift)) - 0.15F);
				float py = 40.0F + 120.0F * Shapes.hash(i * 5 + 82) + 6.0F * (float) Math.sin(t * 0.6F + i);
				float near = 1.0F - FxMath.clamp01((float) Math.hypot(px - x, py - y) / 170.0F);
				Shapes.light(graphics, px, py, 58.0F + 40.0F * Shapes.hash(i * 5 + 83), FxMath.argb(0.13F * haze * (0.3F + near), FxMath.mix(color, 0x7A3CFF, 0.5F)));
			}
			ignition(graphics);
			float ignite = FxMath.clamp01(since / 0.3F);
			float after = FxMath.clamp01((since - 0.3F) / 0.6F);
			Shapes.light(graphics, x, y, 4.0F + 30.0F * ignite * ignite + 80.0F * FxMath.easeOutCubic(after), FxMath.argb(visible * (0.9F - 0.60F * after), color));
			Shapes.light(graphics, x, y, 2.0F + 12.0F * ignite + 26.0F * FxMath.easeOutCubic(after), FxMath.argb(visible * (1.0F - 0.55F * after), 0xFFFFFF));
			if (plain && since > 0.3F && RngConfig.get().lightRays) {
				Shapes.rays(graphics, x, y, 150.0F, t * 0.12F, FxMath.argb(0.35F * haze, color));
			}
		}

		// ----- The actors -----

		@Override
		public List<CinemaStage.Actor> actors() {
			List<CinemaStage.Actor> cast = new ArrayList<>(2);
			if (part >= reveal) {
				if (clock.sinceReveal(t) >= (great ? 0.3F : 0.0F)) {
					cast.add(CinemaStage.Actor.plain(this::drawDrop));
				}
				return cast;
			}
			if (dark()) {
				return cast;
			}
			float[] you = close() == 1 ? null : you();
			boolean boss = part < BLAST && !leaping() && close() != 2;
			boolean bossFirst = you == null || !boss || camera.depth(BOSS_X, 1.4F, 0.0F) < camera.depth(you[0], you[1] + 1.0F, you[2]);
			CinemaStage.Actor seraph = boss ? actor(true, new float[] {BOSS_X, 0.0F, 0.0F}) : null;
			if (boss && bossFirst) {
				cast.add(seraph);
			}
			if (you != null) {
				cast.add(actor(false, you));
			}
			if (boss && !bossFirst) {
				cast.add(seraph);
			}
			return cast;
		}

		private CinemaStage.Actor actor(boolean boss, float[] place) {
			float blur = 0.0F;
			if (part <= STARE && close() == 0) {
				// The focus is pulled from you to the Seraph.
				float pulled = part == IN ? 0.0F : FilmRig.smooth((s - 0.10F) / 0.42F);
				blur = boss ? 0.42F * (1.0F - pulled) : 0.45F * pulled;
			}
			Matrix3x2f shadow = null;
			Matrix3x2f mirror = null;
			if (close() == 0 && !leaping()) {
				float height = boss ? 2.9F : 1.85F;
				float[] foot = new float[3];
				float[] head = new float[3];
				camera.project(place[0], 0.0F, place[2], foot);
				camera.project(place[0], height, place[2], head);
				// Away from the light, longer than the body is high.
				float[] from = light(place);
				float flat = (float) Math.hypot(from[0], from[2]);
				float length = Math.min(3.0F, height * flat / Math.max(0.35F, from[1]));
				camera.project(place[0] - from[0] / flat * length, 0.0F, place[2] - from[2] / flat * length, p);
				float lift = place[1];
				if (lift < 0.05F) {
					shadow = leaned(foot, head[0] - foot[0], head[1] - foot[1], p[0] - foot[0], p[1] - foot[1]);
					mirror = leaned(foot, head[0] - foot[0], head[1] - foot[1], foot[0] - head[0], (foot[1] - head[1]) * 0.92F);
				}
			}
			return new CinemaStage.Actor(boss ? wrapped(this::drawBoss) : wrapped(graphics -> drawYou(graphics, place)), lampFor(boss, place), blur, shadow, 0.62F, mirror,
					0.16F);
		}

		private java.util.function.Consumer<GuiGraphicsExtractor> wrapped(java.util.function.Consumer<GuiGraphicsExtractor> draw) {
			return graphics -> {
				on(graphics);
				draw.accept(graphics);
				off(graphics);
			};
		}

		/** The movement of the screen that keeps the foot and what is beside it and brings the head from one place to another. */
		private Matrix3x2f leaned(float[] foot, float headX, float headY, float toX, float toY) {
			float up = Math.abs(headY) < 0.5F ? -0.5F : headY;
			float m10 = (toX - headX) / up;
			float m11 = toY / up;
			float fx = frame.screenX(foot[0]);
			float fy = frame.screenY(foot[1]);
			return new Matrix3x2f(1.0F, 0.0F, m10, m11, -m10 * fy, fy - m11 * fy);
		}

		/** Where the light of this shot comes from for someone at this place, as a direction in the world. */
		private float[] light(float[] place) {
			if (part == BLAST || part == CUT && s >= CLOSED && place[0] > BOSS_X + 1.0F) {
				float x = BOSS_X - place[0];
				float z = -place[2];
				float far = Math.max(0.5F, (float) Math.sqrt(x * x + z * z));
				return new float[] {x / far, 0.45F, z / far};
			}
			return MOONLIGHT;
		}

		private int lampFor(boolean boss, float[] place) {
			float[] from = light(place);
			float[] view = new float[3];
			camera.view(camera.targetX + from[0], camera.targetY + from[1], camera.targetZ + from[2], view);
			float angle = (float) Math.atan2(view[1], view[0]);
			// The more it stands behind them, the brighter the edge and the darker the front.
			float back = FxMath.clamp01(0.5F - 0.55F * view[2]);
			float strength = 0.42F + 0.50F * back;
			float dark = 0.22F + 0.45F * back;
			float color = 0.0F;
			if (close() == 2) {
				strength = 0.60F;
				dark = 0.35F;
				angle = 2.2F;
			} else if (close() == 1) {
				strength = 0.75F;
				angle = 0.9F;
			} else if (leaping()) {
				strength = 1.0F;
				dark = 0.80F;
				angle = 1.75F;
			} else if (part == CLASH) {
				float story = story();
				for (int i = 0; i < STROKES.length; i++) {
					float since = s - clashFilmTime(i);
					if (since >= 0.0F && since < 0.2F) {
						strength = FilmRig.lerp(1.0F, strength, since / 0.2F);
						dark *= 0.4F + 0.6F * since / 0.2F;
						color = 0.25F;
					}
					for (float hit : FEROCITY[i]) {
						if (story >= hit && story < hit + 0.09F) {
							strength = 1.0F;
							color = 1.0F;
						}
					}
				}
			} else if (part == CUT && s >= CLOSED) {
				float grown = FxMath.clamp01((s - CLOSED) / (clock.length(CUT) - CLOSED));
				color = 0.4F;
				strength = boss ? 1.0F : FilmRig.lerp(strength, 1.0F, grown);
				dark = boss ? 0.55F : dark;
			} else if (part == CUT && boss) {
				// Its outline must show in the dark.
				strength = 1.0F;
			} else if (part == BLAST) {
				float burn = 1.0F - 0.6F * FxMath.clamp01(s / 0.8F);
				strength = burn;
				dark = 0.55F;
				color = 0.45F;
			}
			return CinemaStage.lamp(angle, strength, dark, color);
		}

		private void drawDrop(GuiGraphicsExtractor graphics) {
			on(graphics);
			float since = clock.sinceReveal(t) - (great ? 0.3F : 0.0F);
			TotemReveal.draw(graphics, SceneReveal.imageName(event), fallback, 160.0F, dropY(), great ? 50.0F : 38.0F, since, TotemReveal.FLIGHT,
					clock.revealVisibility(t), false);
			off(graphics);
		}

		// ----- In front of the actors -----

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (part >= reveal) {
				if (!great) {
					debris(graphics);
				}
				embers(graphics, great ? 26 : 34, clock.revealVisibility(t) * (great ? FxMath.clamp01((clock.sinceReveal(t) - 0.5F) / 0.6F) : 1.0F));
			} else if (!dark()) {
				switch (part) {
					case IN, STARE -> {
						if (close() == 1) {
							eyes(graphics);
						}
						embers(graphics, close() == 0 ? 30 : 12, 1.0F);
					}
					case DASH -> dust(graphics);
					case CLASH -> strokes(graphics);
					case VANISH -> vanish(graphics);
					case CUT -> cut(graphics);
					case BLAST -> {
						debris(graphics);
						sparks(graphics, BOSS_X, BOSS_PIVOT, 0.0F, s, 90, 11.0F, 700, 0xF0B8FF, 1.1F);
					}
					default -> {
					}
				}
			}
			off(graphics);
		}

		/** The light of the Seraph's eyes, which come up slowly out of the dark. */
		private void eyes(GuiGraphicsExtractor graphics) {
			float glow = FilmRig.smooth((s - ITS_EYES) / 0.22F) * (0.92F + 0.08F * (float) Math.sin(t * 31.0F));
			for (int i = -1; i <= 1; i += 2) {
				camera.project(BOSS_X - 0.24F, EYES_Y, 0.158F * i, p);
				float unit = camera.zoom * p[2];
				Shapes.light(graphics, p[0], p[1], unit * 0.34F, FxMath.argb(0.50F * glow, 0xB030FF));
				Shapes.light(graphics, p[0], p[1], unit * 0.13F, FxMath.argb(0.38F * glow, 0xFF9CFF));
			}
		}

		/** Sparks that the drop throws off when it lights up, as from a welder's torch. */
		private void ignition(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t) - (great ? 0.3F : 0.0F);
			if (since < 0.0F || since > 1.6F) {
				return;
			}
			int color = dropColor();
			int count = !RngConfig.get().confetti ? 0 : great ? 150 : 80;
			for (int i = 0; i < count; i++) {
				float own = 0.45F + 1.1F * Shapes.hash(i * 7 + 9000);
				if (since >= own) {
					continue;
				}
				double angle = Math.PI * 2.0 * Shapes.hash(i * 7 + 9001);
				float force = (great ? 520.0F : 420.0F) * (0.2F + 0.8F * Shapes.hash(i * 7 + 9002));
				float vx = (float) Math.cos(angle) * force;
				float vy = (float) Math.sin(angle) * force * 0.8F - 35.0F;
				float x = spark(vx, 0.0F, since);
				float y = spark(vy, 70.0F, since);
				float before = Math.max(0.0F, since - 0.03F);
				float heat = 1.0F - since / own;
				int tint = FxMath.mix(color, 0xFFFFFF, FxMath.clamp01(heat * 1.5F - 0.5F));
				Sprites.bar(graphics, 160.0F + spark(vx, 0.0F, before), dropY() + spark(vy, 70.0F, before), 160.0F + x, dropY() + y, 0.35F + 0.75F * heat,
						FxMath.argb(FxMath.clamp01(heat * 1.8F), tint));
				Shapes.light(graphics, 160.0F + x, dropY() + y, 2.0F * heat, FxMath.argb(0.8F * heat, tint));
			}
		}

		/** Where a spark is after a while: slowed by the air, pulled down by its weight. */
		private static float spark(float speed, float weight, float since) {
			return speed * (1.0F - (float) Math.exp(-3.0F * since)) / 3.0F + weight * since * since;
		}

		/** Glowing ash in the air: tiny where it is sharp, big pale discs right in front of the lens. */
		private void embers(GuiGraphicsExtractor graphics, int count, float alpha) {
			for (int i = 0; i < count; i++) {
				float near = Shapes.hash(i * 5 + 5);
				float run = Shapes.hash(i * 5 + 1) + t * (0.03F + 0.09F * near);
				float u = run - (float) Math.floor(run);
				float x = W * (1.1F - 1.2F * u);
				float y = H * Shapes.hash(i * 5 + 3) - 14.0F * u + 5.0F * (float) Math.sin(t * 1.3F + i);
				float fade = alpha * (float) Math.sin(Math.PI * u) * (0.75F + 0.25F * (float) Math.sin(t * 7.0F + i * 2.0F));
				int color = i % 3 == 0 ? 0xFFD8FF : i % 3 == 1 ? 0xC77CFF : 0x8A6CFF;
				if (near > 0.86F) {
					Shapes.disc(graphics, x, y, 3.0F + 14.0F * (near - 0.86F) * 7.0F * 0.5F, FxMath.argb(0.085F * fade, color));
				} else {
					Shapes.light(graphics, x, y, 0.7F + 1.3F * near, FxMath.argb(fade, 0xFFFFFF));
					Shapes.light(graphics, x, y, 2.2F + 3.0F * near, FxMath.argb(0.6F * fade, color));
				}
			}
		}

		/** A wisp of smoke: {@code progress} 0 where it leaves the ground, 1 when it is gone. */
		private void smoke(GuiGraphicsExtractor graphics, float x, float y, float size, float angle, float progress, int argb) {
			if (progress >= 0.0F && progress < 1.0F) {
				Paint.sprite(graphics, WISP.at(progress), x, y, size * 1.5F, size * 1.5F, angle, argb, false);
			}
		}

		private void dust(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 12; i++) {
				float start = 0.03F + i * 0.052F;
				float age = s - start;
				if (age < 0.0F || age > 0.5F) {
					continue;
				}
				float u = FxMath.clamp01(start / clock.length(DASH));
				float x = FilmRig.lerp(HOME_X, CLOSE_X, u * u * (2.0F - u));
				camera.project(x - 0.15F, 0.14F + 0.25F * age, 0.25F * (i % 2 == 0 ? 1.0F : -1.0F), p);
				float size = camera.zoom * p[2] * (0.45F + 1.5F * age);
				smoke(graphics, p[0], p[1], size, i * 1.7F, age / 0.5F, FxMath.argb(0.32F, 0x9C8CB4));
			}
			// Grit that the feet kick up.
			for (int i = 0; i < 26; i++) {
				float start = 0.02F + 0.6F * Shapes.hash(i * 9 + 400);
				float age = s - start;
				if (age < 0.0F || age > 0.35F) {
					continue;
				}
				float u = FxMath.clamp01(start / clock.length(DASH));
				float x = FilmRig.lerp(HOME_X, CLOSE_X, u * u * (2.0F - u)) - (0.5F + 2.0F * Shapes.hash(i * 9 + 401)) * age;
				float y = 0.05F + (1.2F + 2.2F * Shapes.hash(i * 9 + 402)) * age - 8.0F * age * age;
				if (y < 0.0F) {
					continue;
				}
				camera.project(x, y, 0.6F * (Shapes.hash(i * 9 + 403) - 0.5F), p);
				Shapes.disc(graphics, p[0], p[1], 0.45F + 0.5F * Shapes.hash(i * 9 + 404), FxMath.argb(0.8F, 0xB8A8C8));
			}
		}

		/** The trail a blade leaves in the air: a ribbon in the world that sweeps open and burns away from its beginning. */
		private void trail(GuiGraphicsExtractor graphics, float cx, float cy, float cz, float[] forward, float[] up, float from, float to, float inner,
				float outer, float since, float life, int edge, int haze) {
			float f = since / life;
			if (f < 0.0F || f >= 1.0F) {
				return;
			}
			float head = FxMath.easeOutCubic(FxMath.clamp01(f / 0.40F));
			float tail = FilmRig.smooth(FxMath.clamp01((f - 0.15F) / 0.85F));
			float fade = 1.0F - FxMath.clamp01((f - 0.45F) / 0.55F);
			int steps = 30;
			float[] a = new float[3];
			float[] b = new float[3];
			float[] c = new float[3];
			float[] d = new float[3];
			float[] e = new float[3];
			float[] g = new float[3];
			for (int i = 0; i < steps; i++) {
				float u0 = FilmRig.lerp(tail, head, i / (float) steps);
				float u1 = FilmRig.lerp(tail, head, (i + 1.0F) / steps);
				if (u1 <= u0) {
					return;
				}
				// Brightest where the blade is now, thin and gone where it was.
				float w0 = ribbon(i / (float) steps);
				float w1 = ribbon((i + 1.0F) / steps);
				double a0 = FilmRig.lerp(from, to, u0);
				double a1 = FilmRig.lerp(from, to, u1);
				float body = outer - inner;
				point(cx, cy, cz, forward, up, a0, outer, a);
				point(cx, cy, cz, forward, up, a1, outer, b);
				point(cx, cy, cz, forward, up, a1, outer - body * w1, c);
				point(cx, cy, cz, forward, up, a0, outer - body * w0, d);
				point(cx, cy, cz, forward, up, a1, outer - 0.10F * w1, e);
				point(cx, cy, cz, forward, up, a0, outer - 0.10F * w0, g);
				Paint.quad(graphics, a[0], a[1], b[0], b[1], c[0], c[1], d[0], d[1], FxMath.argb(0.42F * w0 * fade, haze), FxMath.argb(0.42F * w1 * fade, haze),
						FxMath.argb(0.0F, haze), FxMath.argb(0.0F, haze));
				Paint.quad(graphics, a[0], a[1], b[0], b[1], e[0], e[1], g[0], g[1], FxMath.argb(w0 * fade, edge), FxMath.argb(w1 * fade, edge),
						FxMath.argb(0.25F * w1 * fade, edge), FxMath.argb(0.25F * w0 * fade, edge));
			}
		}

		private static float ribbon(float along) {
			return (float) Math.pow(along, 1.6) * FxMath.clamp01((1.0F - along) / 0.08F);
		}

		private void point(float cx, float cy, float cz, float[] forward, float[] up, double angle, float radius, float[] out) {
			float cos = (float) Math.cos(angle) * radius;
			float sin = (float) Math.sin(angle) * radius;
			camera.project(cx + forward[0] * cos + up[0] * sin, cy + forward[1] * cos + up[1] * sin, cz + forward[2] * cos + up[2] * sin, out);
		}

		/** A line of light that a bright point draws across the lens. */
		private void streak(GuiGraphicsExtractor graphics, float x, float y, float length, float height, int argb) {
			Paint.light(graphics, GLOW, x - length, y - height, x + length, y + height, argb);
		}

		/** Sparks that fly off in all directions, fall and draw a line of light behind them. */
		private void sparks(GuiGraphicsExtractor graphics, float x, float y, float z, float since, int count, float power, int seed, int color, float life) {
			float[] q = new float[3];
			for (int i = 0; i < count; i++) {
				float own = life * (0.35F + 0.65F * Shapes.hash(seed + i * 7));
				if (since < 0.0F || since >= own) {
					continue;
				}
				double yaw = Math.PI * 2.0 * Shapes.hash(seed + i * 7 + 1);
				double lift = Math.asin(1.7F * Shapes.hash(seed + i * 7 + 2) - 0.7F);
				float force = power * (0.25F + 0.75F * Shapes.hash(seed + i * 7 + 3));
				float vx = (float) (Math.cos(yaw) * Math.cos(lift)) * force;
				float vy = (float) Math.sin(lift) * force;
				float vz = (float) (Math.sin(yaw) * Math.cos(lift)) * force;
				float before = Math.max(0.0F, since - 0.028F);
				// The air slows them.
				float way = (1.0F - (float) Math.exp(-3.2F * since)) / 3.2F;
				float wayBefore = (1.0F - (float) Math.exp(-3.2F * before)) / 3.2F;
				float ny = y + vy * way - 5.5F * since * since;
				if (ny < 0.0F) {
					continue;
				}
				camera.project(x + vx * way, ny, z + vz * way, p);
				camera.project(x + vx * wayBefore, y + vy * wayBefore - 5.5F * before * before, z + vz * wayBefore, q);
				float heat = 1.0F - since / own;
				int tint = FxMath.mix(color, 0xFFFFFF, FxMath.clamp01(heat * 1.6F - 0.5F));
				Sprites.bar(graphics, q[0], q[1], p[0], p[1], (0.35F + 0.75F * heat) * Math.min(1.6F, p[2]), FxMath.argb(FxMath.clamp01(heat * 1.8F), tint));
				Shapes.light(graphics, p[0], p[1], 1.6F * heat * Math.min(1.6F, p[2]), FxMath.argb(0.8F * heat, tint));
			}
		}

		private void strokes(GuiGraphicsExtractor graphics) {
			float story = story();
			int side = side();
			for (int i = 0; i < STROKES.length; i++) {
				if (i != side) {
					continue;
				}
				float[] stand = STANDS[i];
				float dx = BOSS_X - stand[0];
				float dz = -stand[1];
				float far = (float) Math.sqrt(dx * dx + dz * dz);
				float[] forward = {dx / far, 0.0F, dz / far};
				// The plane of the stroke: from above, from the side, and a diagonal from high up.
				float tilt = i == 0 ? 0.55F : i == 1 ? -1.15F : 0.15F;
				float[] up = {-forward[2] * (float) Math.sin(tilt), (float) Math.cos(tilt), forward[0] * (float) Math.sin(tilt)};
				float cx = stand[0] + 0.15F * forward[0];
				float cz = stand[1] + 0.15F * forward[2];
				float cy = i == 2 ? 1.75F : 1.45F;
				float hit = s - clashFilmTime(i);
				float swing = story - STROKES[i] + 0.07F;
				trail(graphics, cx, cy, cz, forward, up, 2.2F, -1.05F, 1.25F, 2.15F, swing, 0.34F, EDGE, TRAIL);
				float px = BOSS_X - 0.25F * forward[0];
				float pz = -0.25F * forward[2];
				if (hit >= 0.0F) {
					camera.project(px, 1.65F, pz, p);
					float flash = 1.0F - FxMath.clamp01(hit / 0.16F);
					float unit = camera.zoom * p[2];
					Shapes.light(graphics, p[0], p[1], unit * (0.8F + 1.2F * flash), FxMath.argb(0.60F * flash, 0xB4A4FF));
					Shapes.light(graphics, p[0], p[1], unit * 0.34F * flash, FxMath.argb(0.85F * flash, 0xFFFFFF));
					streak(graphics, p[0], p[1], unit * 2.6F * (0.4F + 0.6F * flash), unit * 0.10F, FxMath.argb(flash, 0xBCB0FF));
					streak(graphics, p[0], p[1], unit * 1.2F * flash, unit * 0.05F, FxMath.argb(flash, 0xFFFFFF));
					sparks(graphics, px, 1.65F, pz, hit, 46, 7.5F, 60 + i * 400, 0xB9A4FF, 0.55F);
				}
				for (int k = 0; k < FEROCITY[i].length; k++) {
					float red = story - FEROCITY[i][k];
					if (red < 0.0F) {
						continue;
					}
					int seed = i * 10 + k;
					double turn = Math.PI * 2.0 * Shapes.hash(seed * 13 + 3);
					double lean = Math.PI * (Shapes.hash(seed * 13 + 4) - 0.5F) * 0.9;
					float[] across = {(float) Math.cos(turn), 0.0F, (float) Math.sin(turn)};
					float[] rise = {-(float) (Math.sin(turn) * Math.sin(lean)), (float) Math.cos(lean), (float) (Math.cos(turn) * Math.sin(lean))};
					float y = 1.1F + 1.0F * Shapes.hash(seed * 13 + 2);
					trail(graphics, BOSS_X, y, 0.0F, across, rise, 2.5F, -0.7F, 1.05F, 1.55F, red, 0.24F, 0xFFC0C4, BLOOD);
					sparks(graphics, BOSS_X, y, 0.0F, red, 14, 5.0F, 2000 + seed * 200, BLOOD, 0.4F);
					camera.project(BOSS_X, y, 0.0F, p);
					float unit = camera.zoom * p[2];
					Shapes.light(graphics, p[0], p[1], unit * 1.2F, FxMath.argb(0.45F * (1.0F - FxMath.clamp01(red / 0.12F)), BLOOD));
					long value = 900_000L + (long) (Shapes.hash(seed * 17 + 30) * 3_600_000L);
					VoidgloomAnimation.damageNumber(graphics, font, String.format(Locale.ROOT, "%,d", value), p[0] + (k % 2 == 0 ? -1.0F : 1.0F) * unit * 0.95F,
							p[1] - unit * (0.35F + 0.9F * red), red, 0.72F, t, true);
				}
				if (hit >= 0.0F && hit < 0.9F) {
					camera.project(px, 2.35F + 0.45F * hit, pz, p);
					long value = 1_800_000L + (long) (Shapes.hash(i * 17 + 3) * 2_400_000L);
					VoidgloomAnimation.damageNumber(graphics, font, "✧" + String.format(Locale.ROOT, "%,d", value) + "✧", p[0], p[1], hit, 0.92F, t, false);
				}
			}
		}

		/** Smoke and embers where you were and where you are for a blink. */
		private void vanish(GuiGraphicsExtractor graphics) {
			if (leaping()) {
				float in = s - LEAP;
				embers(graphics, 30, 1.0F);
				float glint = (float) Math.sin(Math.PI * FxMath.clamp01((in - 0.16F) / 0.26F));
				if (glint > 0.02F) {
					// The moon runs along the blade.
					float[] you = you();
					camera.project(you[0], you[1] + 1.75F, you[2], p);
					float x = p[0] - 7.0F;
					float y = p[1] - 24.0F;
					Shapes.light(graphics, x, y, 20.0F * glint, FxMath.argb(0.8F * glint, MOONSHINE));
					Shapes.light(graphics, x, y, 7.0F * glint, FxMath.argb(glint, 0xFFFFFF));
				}
				return;
			}
			for (int i = -1; i < STEPS.length; i++) {
				float since = s - (i < 0 ? GONE : STEPS[i]);
				if (since < 0.0F || since > 0.42F) {
					continue;
				}
				float[] place = i < 0 ? new float[] {STANDS[2][0], 0.0F, STANDS[2][1]} : STEP_PLACES[i];
				float f = since / 0.42F;
				for (int k = 0; k < 5; k++) {
					int seed = i * 40 + k * 6 + 500;
					camera.project(place[0] + 0.5F * (Shapes.hash(seed) - 0.5F), place[1] + 0.35F + 1.3F * Shapes.hash(seed + 1) + 0.5F * f,
							place[2] + 0.5F * (Shapes.hash(seed + 2) - 0.5F), p);
					float size = camera.zoom * p[2] * (0.9F + 1.5F * f);
					smoke(graphics, p[0], p[1], size, seed, 0.12F + 0.85F * f, FxMath.argb(0.50F, FxMath.mix(0x9A5CFF, 0x2A1A44, FxMath.clamp01(f * 1.6F))));
				}
				camera.project(place[0], place[1] + 1.0F, place[2], p);
				float unit = camera.zoom * p[2];
				float flash = 1.0F - FxMath.clamp01(since / 0.12F);
				Shapes.light(graphics, p[0], p[1], unit * (0.9F + 0.8F * f), FxMath.argb(0.75F * flash, 0xB06CFF));
				sparks(graphics, place[0], place[1] + 1.0F, place[2], since, 30, 4.2F, 3000 + i * 300, 0xC47CFF, 0.42F);
			}
		}

		private void cut(GuiGraphicsExtractor graphics) {
			embers(graphics, 26, 1.0F);
			if (plain && s < CLOSED) {
				// Without the shaders the picture is not cut; the line runs across it and fades.
				float glow = s < LINE ? 1.0F : FxMath.clamp01(1.3F - (s - LINE) / 0.45F);
				float run = s < LINE ? FxMath.easeOutCubic(s / LINE) : 1.0F;
				float dy = 200.0F * (float) Math.tan(Math.toRadians(CUT_ANGLE));
				float endX = -40.0F + 400.0F * run;
				float endY = 90.0F + dy - 2.0F * dy * run;
				Sprites.bar(graphics, -40.0F, 90.0F + dy, endX, endY, 5.0F * glow, FxMath.argb(0.30F * glow, 0x9A5CFF));
				Sprites.bar(graphics, -40.0F, 90.0F + dy, endX, endY, 1.3F * glow, FxMath.argb(glow, 0xFFFFFF));
			}
			if (s < CLOSED) {
				return;
			}
			// Light breaks through its skin.
			float grown = FxMath.clamp01((s - CLOSED) / (clock.length(CUT) - CLOSED));
			VoidgloomAnimation.drawCracks(graphics, camera, grown, BOSS_X);
			camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
			float unit = camera.zoom * p[2];
			Shapes.light(graphics, p[0], p[1], unit * (0.6F + 1.9F * grown), FxMath.argb(0.75F * grown, 0xC890FF));
			Shapes.light(graphics, p[0], p[1], unit * 1.1F * grown, FxMath.argb(0.8F * grown * grown, 0xFFFFFF));
			camera.project(BEHIND_X - 0.35F, 0.95F, 0.6F, p);
			float glint = (float) Math.sin(Math.PI * FxMath.clamp01((s - CLOSED) / 0.2F));
			Shapes.light(graphics, p[0], p[1], 9.0F * glint, FxMath.argb(glint, 0xE8E0FF));
		}

		/** Blocks of obsidian that the blast tears loose: they tumble, catch the fire's light and fall. */
		private void debris(GuiGraphicsExtractor graphics) {
			float since = part == BLAST ? s : clock.length(BLAST) + clock.sinceReveal(t);
			float fade = 1.0F - FxMath.clamp01((since - 1.4F) / 0.6F);
			if (fade <= 0.0F) {
				return;
			}
			List<Boxes3D.Piece> pieces = new ArrayList<>();
			int before = camera.daylight;
			camera.daylight = FxMath.mix(0x7A6A9C, 0xF0C8FF, 1.0F - FxMath.clamp01(since / 0.6F));
			for (int i = 0; i < 46; i++) {
				int seed = i * 9 + 5000;
				double yaw = Math.PI * 2.0 * Shapes.hash(seed);
				float power = 2.5F + 6.5F * Shapes.hash(seed + 1);
				float up = 2.0F + 7.0F * Shapes.hash(seed + 2);
				float gravity = 13.0F;
				float start = 0.4F + 2.0F * Shapes.hash(seed + 3);
				float land = (up + (float) Math.sqrt(up * up + 2.0F * gravity * start)) / gravity;
				float flight = Math.min(since, land);
				float x = BOSS_X + (float) Math.cos(yaw) * power * flight * 0.75F;
				float y = Math.max(0.07F, start + up * flight - 0.5F * gravity * flight * flight);
				float z = (float) Math.sin(yaw) * power * flight * 0.75F;
				if (camera.depth(x, y, z) > 7.5F) {
					continue;
				}
				float size = 1.2F + 3.6F * Shapes.hash(seed + 4) * Shapes.hash(seed + 5);
				float turn = flight * (4.0F + 9.0F * Shapes.hash(seed + 6));
				Boxes3D.Skin skin = i % 4 == 0 ? CRYING : OBSIDIAN;
				Boxes3D.Basis basis = Boxes3D.Basis.world(x, y, z).turned(0.7071F, 0.0F, 0.7071F, turn).turned(0.0F, 1.0F, 0.0F, turn * 0.7F + i);
				pieces.add(new Boxes3D.Piece(camera.depth(x, y, z), () -> Boxes3D.cube(graphics, camera, basis, size, skin, 0xFFFFFF, fade)));
			}
			pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
			for (Boxes3D.Piece piece : pieces) {
				piece.draw().run();
			}
			camera.daylight = before;
		}

		// ----- Type, over the finished picture -----

		/** The wide-screen bars without the shaders. */
		void plainBars(GuiGraphicsExtractor graphics, SceneFrame on) {
			int bar = Math.round(bars());
			on.push(graphics);
			on.clip(graphics);
			Paint.fill(graphics, 0, 0, (int) W, bar, 0xFF000000);
			Paint.fill(graphics, 0, (int) H - bar, (int) W, (int) H, 0xFF000000);
			on.unclip(graphics);
			on.pop(graphics);
		}

		void titles(GuiGraphicsExtractor graphics, SceneFrame on) {
			on.push(graphics);
			on.clip(graphics);
			if (part == STARE && close() == 0) {
				float since = s - 0.12F;
				float out = FxMath.clamp01((ITS_EYES - s) / 0.12F);
				Paint.fillGradient(graphics, 0, 104, (int) W, 160, 0x00000000, FxMath.argb(0.55F * out * FxMath.clamp01(since / 0.2F), 0x000000));
				credit(graphics, "VOIDGLOOM SERAPH", 88.0F, 126.0F, 1.0F, 3.0F, since, 0xF4ECFF, out);
				float line = FxMath.easeOutCubic(FxMath.clamp01((since - 0.12F) / 0.5F));
				Paint.fillAcross(graphics, 88.0F - 66.0F * line, 138.4F, 88.0F, 138.9F, FxMath.argb(0.0F, MOONSHINE), FxMath.argb(0.8F * out, MOONSHINE));
				Paint.fillAcross(graphics, 88.0F, 138.4F, 88.0F + 66.0F * line, 138.9F, FxMath.argb(0.8F * out, MOONSHINE), FxMath.argb(0.0F, MOONSHINE));
				credit(graphics, Component.translatable("rngdropfx.voidgloom.title_sub").getString(), 88.0F, 143.0F, 0.5F, 1.5F, since - 0.2F, 0xC8B4F0, 0.9F * out);
			} else if (part >= reveal) {
				dropTitles(graphics);
			}
			on.unclip(graphics);
			on.pop(graphics);
		}

		private void dropTitles(GuiGraphicsExtractor graphics) {
			float visible = clock.revealVisibility(t);
			float since = clock.sinceReveal(t) - (great ? 0.3F : 0.0F) - TotemReveal.TEXT;
			if (since < 0.0F) {
				return;
			}
			int color = event.itemColor() == 0 ? 0xFFFFFF : event.itemColor();
			float light = (0.3F * (color >> 16 & 255) + 0.59F * (color >> 8 & 255) + 0.11F * (color & 255)) / 255.0F;
			color = FxMath.mix(color, 0xFFFFFF, 0.5F * FxMath.clamp01((0.5F - light) / 0.4F));
			String tier = Component.translatable(event.tier().translationKey()).getString();
			float y = great ? 104.0F : 98.0F;
			if (great) {
				String headline = event.headline().isEmpty() ? tier.toUpperCase(Locale.ROOT) + "!" : event.headline();
				credit(graphics, headline, 160.0F, y, 0.8F, 2.5F, since, event.tier().color(), visible);
				y += 10.0F;
			}
			credit(graphics, event.itemName(), 160.0F, y, great ? 1.9F : 1.6F, 1.0F, since - (great ? 0.12F : 0.0F), color, visible);
			y += great ? 20.0F : 17.0F;
			float line = 90.0F * FxMath.easeOutCubic(FxMath.clamp01((since - 0.2F) / 0.6F));
			Paint.fillAcross(graphics, 160.0F - line, y, 160.0F, y + 0.5F, FxMath.argb(0.0F, color), FxMath.argb(0.8F * visible, color));
			Paint.fillAcross(graphics, 160.0F, y, 160.0F + line, y + 0.5F, FxMath.argb(0.8F * visible, color), FxMath.argb(0.0F, color));
			String place = great ? "VOIDGLOOM SERAPH" : tier.toUpperCase(Locale.ROOT) + "  ·  VOIDGLOOM SERAPH";
			credit(graphics, place, 160.0F, y + 4.0F, 0.6F, 2.0F, since - 0.35F, great ? 0xD8C6FF : event.tier().color(), 0.95F * visible);
			PriceTag.draw(graphics, font, event, 160.0F, y + 13.0F, 0.75F, visible * FxMath.clamp01((since - 0.6F) / 0.4F), 0.0F, W);
			String footer = Component.translatable("rngdropfx.hud.footer", tier, dropNumber).getString();
			if (!event.bonus().isEmpty()) {
				footer = footer + "  ·  " + event.bonus();
			}
			SceneReveal.fitted(graphics, font, footer, 160.0F, y + 22.5F, 0.5F, FxMath.argb(0.7F * visible * FxMath.clamp01((since - 0.75F) / 0.4F), 0xD4CCE4),
					false);
		}

		/**
		 * A line of a film's titles: widely set letters that fade in one after the other and drift apart a little.
		 *
		 * @param wide units between two letters, in the line's own scale
		 */
		private void credit(GuiGraphicsExtractor graphics, String text, float x, float y, float scale, float wide, float since, int color, float alpha) {
			if (since < 0.0F || alpha <= 0.02F || text.isEmpty()) {
				return;
			}
			int[] letters = text.codePoints().toArray();
			float space = wide * (0.72F + 0.28F * FxMath.easeOutCubic(FxMath.clamp01(since / 1.6F)));
			float width = 0.0F;
			for (int letter : letters) {
				width += font.width(Character.toString(letter)) + space;
			}
			width -= space;
			float fit = Math.min(scale, 296.0F / Math.max(1.0F, width));
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(fit, fit);
			float at = -width / 2.0F;
			for (int i = 0; i < letters.length; i++) {
				String letter = Character.toString(letters[i]);
				float seen = FxMath.clamp01((since - 0.35F * i / letters.length) / 0.22F);
				if (seen > 0.02F) {
					graphics.pose().pushMatrix();
					graphics.pose().translate(at, 0.0F);
					graphics.text(font, letter, 0, 0, FxMath.argb(alpha * seen, FxMath.mix(0xFFFFFF, color, FxMath.clamp01(since * 2.5F - 0.5F))), true);
					graphics.pose().popMatrix();
				}
				at += font.width(letter) + space;
			}
			graphics.pose().popMatrix();
		}
	}
}
