package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * The fight against the Voidgloom Seraph as an anime, drawn by the {@link AnimeStage}: the same story as the film
 * of {@link VoidgloomAnimation}, told with an animator's means.
 *
 * <ol>
 *   <li><b>Stare.</b> The Seraph stands before a huge broken moon; two slanted panels cut in, its eyes and
 *       yours, and its name.</li>
 *   <li><b>Dash.</b> You run at it bent low, with afterimages and lines of wind.</li>
 *   <li><b>Clash.</b> Three strokes from three sides, each a crescent of light; the picture holds still on every
 *       hit, and on two of them it is only ink and paper for a moment. Ferocity follows in red.</li>
 *   <li><b>Vanish.</b> You are here, there and gone; then a silhouette with a drawn blade before the moon.</li>
 *   <li><b>Cut.</b> Black, one white line. You stand behind it, and the picture itself is cut in two.</li>
 *   <li><b>Blast.</b> The Seraph goes up in a cloud of drawn smoke while you do not look back.</li>
 * </ol>
 *
 * <p>Then the drop, with the cut to black before the great ones as in the film. The figures move on twos (twelve
 * poses a second) like drawn ones, while the camera moves smoothly.
 */
final class VoidgloomAnime implements HudAnimation {
	private static final String[] SHORT_PARTS = {"IN", "STARE", "DASH", "CLASH", "VANISH", "CUT", "BLAST", "REVEAL", "OUTRO"};
	private static final float[] SHORT_LENGTHS = {0.2F, 1.5F, 0.65F, 1.5F, 0.9F, 1.1F, 0.85F, 2.4F, 0.45F};
	private static final String[] BIG_PARTS = {"IN", "STARE", "DASH", "CLASH", "VANISH", "CUT", "BLAST", "BLACK", "REVEAL", "OUTRO"};
	private static final float[] BIG_LENGTHS = {0.2F, 1.5F, 0.65F, 1.5F, 0.9F, 1.1F, 0.7F, 0.5F, 3.3F, 0.55F};
	private static final int IN = 0;
	private static final int STARE = 1;
	private static final int DASH = 2;
	private static final int CLASH = 3;
	private static final int VANISH = 4;
	private static final int CUT = 5;
	private static final int BLAST = 6;

	/** Poses a second. */
	private static final float POSES = 12.0F;
	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;

	// ----- The world, in blocks -----

	private static final float BOSS_X = 1.6F;
	private static final float HOME_X = -4.6F;
	private static final float CLOSE_X = 0.1F;
	private static final float BEHIND_X = 4.9F;
	private static final float PLAYER_PIVOT = 0.9F;
	private static final float BOSS_PIVOT = 1.45F;

	// ----- The action, in seconds of its shot -----

	/** When the panels with the eyes cut in and when they are gone. */
	private static final float EYES_IN = 0.5F;
	private static final float EYES_OUT = 1.38F;
	/** The three strokes of the clash, in story time; the picture holds still on each. */
	static final float[] STROKES = {0.17F, 0.55F, 0.92F};
	static final float HOLD = 0.1F;
	/** The story times at which the camera cuts to the next side. */
	private static final float[] CUTS = {0.36F, 0.74F};
	private static final float[][] FEROCITY = {{}, {0.62F, 0.68F}, {0.97F, 1.01F, 1.05F, 1.09F}};
	/** Where you strike from: beside the Seraph, x and z. */
	private static final float[][] STANDS = {{CLOSE_X, 0.0F}, {1.9F, 1.5F}, {0.5F, -1.1F}};
	/** You vanish, show up for a moment in three places, and are gone; then the leap. */
	private static final float GONE = 0.08F;
	private static final float[] STEPS = {0.13F, 0.24F, 0.35F};
	private static final float STEP_LENGTH = 0.085F;
	private static final float[][] STEP_PLACES = {{-0.4F, 0.0F, 1.7F}, {3.5F, 0.0F, 1.0F}, {1.5F, 2.7F, 0.2F}};
	private static final float LEAP = 0.46F;
	/** The cut: the line, the picture in halves, and closed again. */
	private static final float LINE = 0.12F;
	private static final float CLOSED = 0.78F;
	/** The angle of the cut in degrees. */
	private static final float CUT_ANGLE = 17.0F;

	private static final int VOID = 0xAA00AA;
	private static final int VOID_LIGHT = 0xE070FF;
	private static final int PINK = 0xFF4FD8;
	private static final int INK = 0x0A0214;
	private static final int BLADE = 0xDFF6FF;
	private static final int BLOOD = 0xFF2B4A;
	private static final int ECHO = 0x7DF3FF;
	private static final int RIM = 0xF2B8FF;

	private static final Atlas.Flipbook SLASH = Atlas.book("slash");
	private static final Atlas.Flipbook AURA = Atlas.book("aura");
	private static final Atlas.Flipbook TOON_BLAST = Atlas.book("blast");

	private record Cue(float at, SoundEvent sound, float pitch, float volume) {
	}

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final boolean great;
	private final String[] parts;
	/** The cut to black before a great drop, or -1. */
	private final int black;
	private final int reveal;
	private final SceneClock clock;
	private final TimeWarp clash;
	private final List<Cue> cues = new ArrayList<>();
	private long startNanos = -1L;
	private ItemStack fallback;
	private int cuesPlayed;
	private boolean revealBurst;
	private boolean silenced;

	VoidgloomAnime(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.VOIDGLOOM);
		this.great = VoidgloomAnimation.isGreatDrop(event.itemName());
		this.parts = great ? BIG_PARTS : SHORT_PARTS;
		this.reveal = java.util.Arrays.asList(parts).indexOf("REVEAL");
		this.black = great ? reveal - 1 : -1;
		this.clock = new SceneClock(parts, great ? BIG_LENGTHS : SHORT_LENGTHS, reveal, great ? 2.4F : 1.6F);
		this.clash = clashWarp();
		buildCues();
	}

	/** The clash holds still on every stroke. */
	static TimeWarp clashWarp() {
		List<TimeWarp.Segment> holds = new ArrayList<>();
		for (int i = 0; i < STROKES.length; i++) {
			holds.add(TimeWarp.Segment.hold(clashFilmTime(i), HOLD));
		}
		return new TimeWarp(holds, 2.0F);
	}

	private void cue(int part, float at, SoundEvent sound, float pitch, float volume) {
		cues.add(new Cue(clock.start(part) + at, sound, pitch, volume));
	}

	private void buildCues() {
		cue(IN, 0.0F, SoundEvents.PORTAL_AMBIENT, 0.5F, 0.5F);
		cue(STARE, 0.0F, SoundEvents.WARDEN_HEARTBEAT, 0.7F, 0.9F);
		cue(STARE, EYES_IN, SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.7F);
		cue(STARE, EYES_IN + 0.02F, SoundEvents.ENDERMAN_STARE, 0.8F, 0.5F);
		cue(STARE, EYES_IN + 0.14F, SoundEvents.PLAYER_ATTACK_SWEEP, 1.9F, 0.7F);
		cue(STARE, EYES_IN + 0.34F, SoundEvents.AMETHYST_BLOCK_CHIME, 1.8F, 0.9F);
		cue(DASH, 0.0F, SoundEvents.ENDER_DRAGON_FLAP, 1.7F, 0.6F);
		for (int i = 0; i < 5; i++) {
			cue(DASH, 0.05F + i * 0.11F, SoundEvents.STONE_STEP, 1.1F + 0.06F * i, 0.6F);
		}
		for (int i = 0; i < STROKES.length; i++) {
			float hit = clashFilmTime(i);
			cue(CLASH, hit, SoundEvents.PLAYER_ATTACK_STRONG, 0.75F + 0.12F * i, 1.0F);
			cue(CLASH, hit, SoundEvents.PLAYER_ATTACK_CRIT, 0.8F + 0.1F * i, 0.8F);
			cue(CLASH, hit + 0.02F, SoundEvents.ENDERMAN_HURT, 0.7F + 0.1F * i, 0.5F);
			if (i != 1) {
				cue(CLASH, hit, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.1F, 0.6F);
			}
			for (int k = 0; k < FEROCITY[i].length; k++) {
				cue(CLASH, inverse(FEROCITY[i][k]), SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F + 0.1F * k, 0.6F);
			}
		}
		cue(VANISH, GONE, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.8F);
		for (int i = 0; i < STEPS.length; i++) {
			cue(VANISH, STEPS[i], SoundEvents.ENDERMAN_TELEPORT, 1.5F + 0.2F * i, 0.45F);
		}
		cue(VANISH, LEAP, SoundEvents.WARDEN_HEARTBEAT, 0.6F, 1.0F);
		cue(VANISH, LEAP + 0.2F, SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 1.0F);
		cue(CUT, 0.0F, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.0F);
		cue(CUT, 0.02F, SoundEvents.PLAYER_ATTACK_STRONG, 0.5F, 1.0F);
		cue(CUT, CLOSED, SoundEvents.AMETHYST_BLOCK_PLACE, 1.9F, 1.0F);
		cue(CUT, CLOSED, SoundEvents.IRON_DOOR_CLOSE, 2.0F, 0.35F);
		cue(BLAST, 0.0F, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.9F);
		cue(BLAST, 0.0F, SoundEvents.ENDERMAN_DEATH, 0.7F, 0.7F);
		cue(BLAST, 0.05F, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7F, 0.7F);
		float drop = great ? 0.3F : 0.0F;
		if (great) {
			cue(reveal, 0.0F, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 0.9F);
			cue(reveal, 0.0F, SoundEvents.BEACON_ACTIVATE, 1.5F, 0.9F);
		}
		cue(reveal, drop, SoundEvents.TOTEM_USE, 1.0F, 0.55F * RngConfig.get().totemSoundVolumeValue());
		cue(reveal, drop, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, RngConfig.get().fanfareVolumeValue());
		cues.sort((a, b) -> Float.compare(a.at(), b.at()));
	}

	/** Film seconds into the clash at which stroke {@code i} lands. */
	static float clashFilmTime(int i) {
		return STROKES[i] + HOLD * i;
	}

	/** Film seconds into the clash at which the story reaches {@code story}. */
	static float inverse(float story) {
		float film = story;
		for (float stroke : STROKES) {
			if (story > stroke) {
				film += HOLD;
			}
		}
		return film;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.VOIDGLOOM;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.startNanos = SceneTime.nanos();
		this.fallback = event.category().icon().copy();
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		boolean sound = RngConfig.get().sounds;
		while (cuesPlayed < cues.size() && t >= cues.get(cuesPlayed).at()) {
			Cue cue = cues.get(cuesPlayed++);
			// A skip jumps over the rest of the film: those sounds stay quiet.
			if (sound && t - cue.at() < 0.3F && clock.partAt(t) <= reveal) {
				SoundScheduler.playNow(minecraft, cue.sound(), cue.pitch(), cue.volume());
			}
		}
		if (great && !silenced && clock.partAt(t) == black) {
			silenced = true;
			minecraft.getSoundManager().stop(SoundEvents.GENERIC_EXPLODE.value().location(), null);
			minecraft.getSoundManager().stop(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST.location(), null);
			minecraft.getSoundManager().stop(SoundEvents.ENDERMAN_DEATH.location(), null);
		}
	}

	@Override
	public boolean isFinished() {
		return startNanos >= 0L && clock.isDone(time());
	}

	@Override
	public void hurry() {
		clock.hurry(time());
	}

	@Override
	public boolean skip() {
		clock.skip(time());
		return true;
	}

	@Override
	public String phase() {
		return clock.phaseAt(time());
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	// ----- One moment -----

	/** Everything that is needed to draw the film at one moment: worked out once, used by every layer. */
	private final class Moment implements AnimeStage.Scene {
		private final Minecraft minecraft = Minecraft.getInstance();
		private final Font font;
		private final Confetti confetti;
		private final SceneFrame frame;
		private final int screenWidth;
		private final float t;
		private final int part;
		/** Seconds into the part. */
		private final float s;
		/** The same for the figures, which move twelve times a second. */
		private final float pose;
		/** Counts the poses: what jitters from drawing to drawing. */
		private final int drawing;
		private final Camera3D camera;
		private final float[] p = new float[3];
		/** Drawn straight onto the screen, without the stage's shaders. */
		private boolean plain;

		Moment(Font font, Confetti confetti, SceneFrame frame, int screenWidth, float t) {
			this.font = font;
			this.confetti = confetti;
			this.frame = frame;
			this.screenWidth = screenWidth;
			this.t = t;
			this.part = clock.partAt(t);
			this.s = clock.since(Math.min(part, parts.length - 1), t);
			this.drawing = (int) (s * POSES) + part * 40;
			this.pose = (int) (s * POSES) / POSES;
			this.camera = camera();
		}

		private boolean dark() {
			return great && part >= black;
		}

		// ----- The story -----

		private float story() {
			return clash.story(s);
		}

		/** Which of the three sides of the clash is on: 0, 1 or 2. */
		private int side() {
			float story = story();
			return story < CUTS[0] ? 0 : story < CUTS[1] ? 1 : 2;
		}

		/** The flash step on screen now, or -1. */
		private int step() {
			for (int i = 0; i < STEPS.length; i++) {
				if (s >= STEPS[i] && s < STEPS[i] + STEP_LENGTH) {
					return i;
				}
			}
			return -1;
		}

		private boolean leaping() {
			return part == VANISH && s >= LEAP;
		}

		/** Trauma of the hits: what shakes the camera. */
		private float trauma() {
			float trauma = 0.0F;
			if (part == CLASH) {
				for (int i = 0; i < STROKES.length; i++) {
					trauma = Math.max(trauma, FilmRig.trauma(s - clashFilmTime(i), 0.85F, 0.35F));
					for (float hit : FEROCITY[i]) {
						trauma = Math.max(trauma, FilmRig.trauma(s - inverse(hit), 0.4F, 0.2F));
					}
				}
			} else if (part == CUT) {
				trauma = FilmRig.trauma(s - LINE, 0.5F, 0.3F);
			} else if (part == BLAST) {
				trauma = FilmRig.trauma(s, 1.0F, 0.8F);
			} else if (part == DASH) {
				trauma = 0.25F;
			}
			return trauma;
		}

		private float dashX() {
			float u = clock.local(DASH, t);
			return FilmRig.lerp(HOME_X, CLOSE_X, u * u * (2.0F - u));
		}

		private Camera3D camera() {
			float tx;
			float ty;
			float yaw;
			float pitch;
			float roll = 0.0F;
			float zoom;
			float centerX = 160.0F;
			float centerY = 92.0F;
			float lens = 14.0F;
			float u = part < parts.length ? clock.local(part, t) : 1.0F;
			if (part <= STARE) {
				// Low behind you, looking up at the Seraph before the moon.
				u = part == IN ? 0.0F : u;
				tx = BOSS_X;
				ty = 1.75F;
				yaw = FilmRig.lerp(-84.0F, -80.0F, u);
				pitch = -7.0F;
				zoom = FilmRig.lerp(30.0F, 35.0F, FilmRig.settle(u));
				centerX = 206.0F;
				centerY = 100.0F;
				lens = 9.5F;
			} else if (part == DASH) {
				// Beside you, close, the frame tilted into the run.
				tx = dashX() + 0.35F;
				ty = 0.95F;
				yaw = FilmRig.lerp(-6.0F, 10.0F, u);
				pitch = 0.5F;
				roll = 5.0F;
				zoom = FilmRig.lerp(50.0F, 46.0F, u);
				centerX = 150.0F;
				centerY = 98.0F;
				lens = 10.0F;
			} else if (part == CLASH) {
				int side = side();
				float in = side == 0 ? s : s - inverse(CUTS[side - 1]);
				tx = side == 0 ? 0.95F : side == 1 ? 1.75F : 1.1F;
				ty = side == 1 ? 1.55F : 1.7F;
				yaw = side == 0 ? 24.0F + 14.0F * in : side == 1 ? 82.0F + 16.0F * in : -30.0F - 14.0F * in;
				pitch = side == 0 ? 3.0F : side == 1 ? -5.0F : 12.0F;
				roll = side == 0 ? -4.0F : side == 1 ? 7.0F : -9.0F;
				zoom = (side == 0 ? 40.0F : side == 1 ? 44.0F : 47.0F) * (1.0F + 0.10F * trauma());
				lens = side == 1 ? 9.0F : 12.0F;
			} else if (part == VANISH && s < LEAP) {
				tx = BOSS_X;
				ty = 1.85F;
				yaw = 30.0F + 22.0F * s;
				pitch = 4.0F;
				roll = 4.0F * (float) Math.sin(s * 9.0F);
				zoom = 29.0F;
				lens = 11.0F;
			} else if (part == VANISH) {
				// From far below: you before the moon.
				float in = (s - LEAP) / (clock.length(VANISH) - LEAP);
				tx = 2.6F;
				ty = 5.95F;
				yaw = -82.0F;
				pitch = -16.0F;
				roll = -8.0F + 5.0F * in;
				zoom = FilmRig.lerp(37.0F, 43.0F, FilmRig.settle(in));
				centerY = 90.0F;
				lens = 16.0F;
			} else if (part == CUT) {
				// Straight from the side, still.
				tx = 3.2F;
				ty = 1.75F;
				yaw = 2.0F;
				pitch = 1.0F;
				zoom = FilmRig.lerp(37.0F, 40.0F, u);
				centerY = 100.0F;
				lens = 18.0F;
			} else {
				// The blast throws the camera back; it stays there for the drop.
				float back = part == BLAST ? FilmRig.settle(u) : 1.0F;
				float drift = part >= reveal ? FilmRig.smooth(FxMath.clamp01(clock.sinceReveal(t) / clock.length(reveal))) : 0.0F;
				tx = FilmRig.lerp(3.4F, 2.7F, back);
				ty = FilmRig.lerp(1.7F, 2.1F, back);
				yaw = 2.0F + 10.0F * back + 8.0F * drift;
				pitch = 1.0F + 2.0F * back;
				roll = -3.0F * (1.0F - back);
				zoom = FilmRig.lerp(42.0F, 29.0F, back) + 3.0F * drift;
				centerY = 98.0F;
			}
			float[] shake = FilmRig.shake(t, trauma());
			float[] hand = FilmRig.handheld(t, 0.5F);
			return new Camera3D(tx, ty, 0.0F, (float) Math.toRadians(yaw) + hand[0], (float) Math.toRadians(pitch) + hand[1],
					(float) Math.toRadians(roll) + shake[2], zoom, centerX + shake[0], centerY + shake[1], lens);
		}

		// ----- How the stage treats it -----

		@Override
		public AnimeStage.Look look() {
			boolean flash = RngConfig.get().screenFlash;
			AnimeStage.Look look = AnimeStage.Look.of(FxMath.argb(0.9F, RIM), part == BLAST ? 0.3F : 0.45F);
			switch (part) {
				case STARE -> {
					if (s < EYES_IN && s > EYES_IN - 0.1F) {
						look = look.withZoom(frame.screenX(190.0F), frame.screenY(70.0F), (s - EYES_IN + 0.1F) * 6.0F, 0.4F);
					}
				}
				case DASH -> {
					List<AnimeStage.Ghost> ghosts = new ArrayList<>();
					float speed = FxMath.clamp01(s / 0.2F);
					// Only you run; the Seraph waits and leaves no afterimages.
					camera.project(BOSS_X - 0.55F, 1.5F, 0.0F, p);
					int right = (int) frame.screenX(p[0]);
					for (int i = 4; i >= 1; i--) {
						ghosts.add(new AnimeStage.Ghost(-i * 17.0F * speed * frame.scale, i * 0.8F * frame.scale, right,
								FxMath.argb(0.8F - 0.14F * i, FxMath.mix(ECHO, 0x3A1CFF, i / 4.0F))));
					}
					look = look.withGhosts(ghosts).withZoom(frame.screenX(250.0F), frame.screenY(92.0F), 0.06F, 0.2F);
				}
				case CLASH -> {
					for (int i = 0; i < STROKES.length; i++) {
						float since = s - clashFilmTime(i);
						if (since < 0.0F || since >= 0.24F) {
							continue;
						}
						camera.project(BOSS_X - 0.2F, 1.7F, 0.0F, p);
						look = look.withZoom(frame.screenX(p[0]), frame.screenY(p[1]), 0.2F * (1.0F - since / 0.24F), 0.6F * (1.0F - since / 0.24F));
						if (flash && i != 1 && since < HOLD) {
							look = look.withImpact(1.0F, 0.33F, since < HOLD / 2.0F);
						}
					}
				}
				case VANISH -> {
					if (leaping()) {
						look = look.withSilhouette(FxMath.argb(1.0F, INK)).withZoom(frame.screenX(160.0F), frame.screenY(80.0F), 0.0F, 0.5F);
					}
				}
				case CUT -> {
					if (s >= LINE && s < CLOSED) {
						float open = FilmRig.settle((s - LINE) / 0.5F);
						float glow = FxMath.clamp01(1.3F - (s - LINE) / 0.45F);
						look = look.withSplit(CUT_ANGLE, 0.42F * open, glow);
						if (flash && s < LINE + 0.07F) {
							look = look.withImpact(1.0F, 0.3F, true);
						}
					} else if (s >= CLOSED) {
						// The blade is back in its sheath: the halves snap together.
						float shut = FxMath.clamp01((s - CLOSED) / 0.06F);
						look = look.withSplit(CUT_ANGLE, 0.42F * (1.0F - shut), 0.9F * (1.0F - FxMath.clamp01((s - CLOSED) / 0.3F)));
					}
				}
				case BLAST -> {
					camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
					look = look.withZoom(frame.screenX(p[0]), frame.screenY(p[1]), 0.32F * (1.0F - FxMath.clamp01(s / 0.4F)), 0.7F * (1.0F - FxMath.clamp01(s / 0.4F)));
					if (flash && s < 0.09F) {
						look = look.withImpact(1.0F, 0.4F, s < 0.045F);
					}
				}
				default -> {
				}
			}
			return look;
		}

		// ----- Behind the actors -----

		private void on(GuiGraphicsExtractor graphics) {
			frame.push(graphics);
			frame.clip(graphics);
		}

		private void off(GuiGraphicsExtractor graphics) {
			frame.unclip(graphics);
			frame.pop(graphics);
		}

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (dark()) {
				Paint.fill(graphics, 0, 0, (int) W, (int) H, 0xFF000000);
			} else {
				AnimeSky.draw(graphics, camera, t, moon());
				VoidSepulture.drawArena(graphics, camera, t, VoidSepulture.Beams.NONE);
			}
			off(graphics);
		}

		/** Where the moon hangs in this shot: how far right of the picture's middle, how high, how big. */
		private AnimeSky.Moon moon() {
			if (part <= STARE) {
				return new AnimeSky.Moon(212.0F - 4.0F * s, 60.0F, 156.0F);
			}
			if (leaping()) {
				return new AnimeSky.Moon(160.0F, 88.0F, 196.0F);
			}
			if (part == CUT) {
				return new AnimeSky.Moon(168.0F, 66.0F, 150.0F);
			}
			if (part >= BLAST) {
				return new AnimeSky.Moon(172.0F, 58.0F, 120.0F);
			}
			return null;
		}

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (dark()) {
				if (part >= reveal) {
					behindGreatDrop(graphics);
				}
			} else if (part >= reveal) {
				behindDrop(graphics);
			} else {
				if (part == DASH) {
					wind(graphics, 34, 1.0F, false);
				} else if (part == CLASH) {
					clashLines(graphics);
				} else if (part == VANISH && !leaping()) {
					Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(0.42F, INK));
				} else if (leaping()) {
					camera.project(2.6F, 5.3F, 0.0F, p);
					aura(graphics, p[0], p[1] + 44.0F, 96.0F, 134.0F, 0.9F, 0x8A2BE8);
				}
				shadows(graphics);
				if (part <= STARE) {
					camera.project(BOSS_X, 0.0F, 0.0F, p);
					float unit = camera.zoom * p[2];
					aura(graphics, p[0], p[1] + 0.3F * unit, 2.7F * unit, 4.1F * unit, 0.9F, VOID_LIGHT);
				} else if (part == BLAST) {
					blast(graphics);
				}
			}
			off(graphics);
		}

		private void aura(GuiGraphicsExtractor graphics, float x, float bottom, float width, float height, float alpha, int color) {
			Atlas.Sprite picture = AURA.loop(t * 1.6F);
			Paint.sprite(graphics, picture, x - width / 2.0F, bottom - height, x + width / 2.0F, bottom, FxMath.argb(alpha, color));
		}

		private void shadows(GuiGraphicsExtractor graphics) {
			if (part < BLAST && !leaping()) {
				camera.disc(graphics, BOSS_X, 0.02F, 0.0F, 0.6F, 14, FxMath.argb(0.6F, INK));
			}
			if (part > STARE && !leaping()) {
				float[] you = you();
				if (you != null) {
					camera.disc(graphics, you[0], 0.02F, you[2], 0.45F, 14, FxMath.argb(0.6F, INK));
				}
			}
		}

		/** Lines that run towards the Seraph while the picture holds still on a hit. */
		private void clashLines(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < STROKES.length; i++) {
				float since = s - clashFilmTime(i);
				if (since >= -0.04F && since < 0.26F) {
					Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(0.5F, i == 2 ? 0x3A0416 : 0x1A0538));
					camera.project(BOSS_X, 1.7F, 0.0F, p);
					rays(graphics, p[0], p[1], 46.0F, 60, 0.85F, i == 2 ? 0xFF7A96 : VOID_LIGHT);
				}
			}
		}

		/** Lines of a drawn burst: thin wedges from the border towards a point, new ones in every drawing. */
		private void rays(GuiGraphicsExtractor graphics, float x, float y, float hole, int count, float alpha, int color) {
			for (int i = 0; i < count; i++) {
				int seed = drawing * 131 + i * 7;
				double angle = Math.PI * 2.0 * (i + Shapes.hash(seed)) / count;
				double half = 0.008 + 0.022 * Shapes.hash(seed + 1);
				float near = hole * (0.8F + 1.1F * Shapes.hash(seed + 2));
				float far = 380.0F;
				Paint.triangle(graphics, x + (float) Math.cos(angle) * near, y + (float) Math.sin(angle) * near,
						x + (float) Math.cos(angle - half) * far, y + (float) Math.sin(angle - half) * far,
						x + (float) Math.cos(angle + half) * far, y + (float) Math.sin(angle + half) * far,
						FxMath.argb(alpha * (0.35F + 0.65F * Shapes.hash(seed + 3)), i % 3 == 0 ? 0xFFFFFF : color));
			}
		}

		/** Wind along the run: long wedges that rush past from right to left. */
		private void wind(GuiGraphicsExtractor graphics, int count, float strength, boolean near) {
			for (int i = 0; i < count; i++) {
				int seed = i * 11 + (near ? 900 : 0);
				float run = Shapes.hash(seed) + s * (2.2F + 2.0F * Shapes.hash(seed + 1));
				float x = W + 160.0F - (run - (float) Math.floor(run)) * (W + 320.0F);
				float y = H * Shapes.hash(seed + 2 + (int) Math.floor(run) * 3);
				float length = 60.0F + 130.0F * Shapes.hash(seed + 3);
				float thick = (near ? 1.6F : 0.5F) + (near ? 2.6F : 1.5F) * Shapes.hash(seed + 4);
				int color = i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? VOID_LIGHT : 0x9FD8FF;
				float slope = (float) Math.tan(Math.toRadians(5.0));
				Paint.quad(graphics, x, y, x + length * 0.3F, y - thick + length * 0.3F * slope, x + length, y + length * slope,
						x + length * 0.3F, y + thick + length * 0.3F * slope, FxMath.argb(strength * (0.3F + 0.45F * Shapes.hash(seed + 5)), color));
			}
		}

		/** The Seraph goes up in drawn smoke, with a ring over the ground. */
		private void blast(GuiGraphicsExtractor graphics) {
			camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
			float x = p[0];
			float y = p[1];
			float unit = camera.zoom * p[2];
			rays(graphics, x, y, 60.0F + 160.0F * s, 70, 0.8F * (1.0F - FxMath.clamp01((s - 0.35F) / 0.4F)), VOID_LIGHT);
			for (int i = 0; i < 2; i++) {
				float f = FxMath.clamp01((s - 0.1F * i) / 0.6F);
				if (f > 0.0F && f < 1.0F) {
					ring(graphics, BOSS_X, 0.05F, 0.0F, 1.0F + 7.5F * FxMath.easeOutCubic(f), 0.5F * (1.0F - f), FxMath.argb(1.0F, i == 0 ? 0xFFFFFF : PINK));
				}
			}
			float size = unit * (5.2F + 2.6F * FxMath.easeOutCubic(FxMath.clamp01(s / 0.5F)));
			Atlas.Sprite picture = TOON_BLAST.at((int) (s * 24.0F) / 24.0F / 0.95F);
			Paint.sprite(graphics, picture, x - size / 2.0F, y - size * 0.55F, x + size / 2.0F, y + size * 0.45F, 0xFFFFFFFF);
		}

		/** A flat ring on the ground with hard edges. */
		private void ring(GuiGraphicsExtractor graphics, float x, float y, float z, float radius, float width, int argb) {
			float[] a = new float[3];
			float[] b = new float[3];
			float[] c = new float[3];
			float[] d = new float[3];
			int n = 40;
			for (int i = 0; i < n; i++) {
				double from = Math.PI * 2.0 * i / n;
				double to = Math.PI * 2.0 * (i + 1) / n;
				camera.project(x + (float) Math.cos(from) * radius, y, z + (float) Math.sin(from) * radius, a);
				camera.project(x + (float) Math.cos(to) * radius, y, z + (float) Math.sin(to) * radius, b);
				camera.project(x + (float) Math.cos(to) * (radius - width), y, z + (float) Math.sin(to) * (radius - width), c);
				camera.project(x + (float) Math.cos(from) * (radius - width), y, z + (float) Math.sin(from) * (radius - width), d);
				Paint.quad(graphics, a[0], a[1], b[0], b[1], c[0], c[1], d[0], d[1], argb);
			}
		}

		// ----- The actors -----

		/** Where you stand: x, y, z, the direction you face and how far you lean forwards; null while you are gone. */
		private float[] you() {
			if (part <= STARE) {
				return new float[] {HOME_X, 0.0F, -0.35F, Camera3D.facing(HOME_X, -0.35F, BOSS_X, 0.0F), 0.12F};
			}
			if (part == DASH) {
				float x = dashX();
				return new float[] {x, 0.0F, 0.0F, Camera3D.facing(x, 0.0F, BOSS_X, 0.0F), 0.62F};
			}
			if (part == CLASH) {
				int side = side();
				float x = STANDS[side][0];
				float z = STANDS[side][1];
				float since = story() - (STROKES[side] - 0.1F);
				float lunge = since < 0.0F ? 0.0F : (float) Math.sin(Math.PI * FxMath.clamp01(since / 0.32F));
				float dx = BOSS_X - x;
				float dz = -z;
				float far = (float) Math.sqrt(dx * dx + dz * dz);
				return new float[] {x + dx / far * 0.3F * lunge, side == 2 ? 0.55F * (1.0F - FxMath.clamp01(since / 0.3F)) : 0.0F, z + dz / far * 0.3F * lunge,
						Camera3D.facing(x, z, BOSS_X, 0.0F), since < 0.0F ? -0.18F : 0.38F * lunge};
			}
			if (part == VANISH) {
				if (s < GONE) {
					return new float[] {STANDS[2][0], 0.0F, STANDS[2][1], Camera3D.facing(STANDS[2][0], STANDS[2][1], BOSS_X, 0.0F), 0.1F};
				}
				if (leaping()) {
					float in = (pose - LEAP) / (clock.length(VANISH) - LEAP);
					return new float[] {2.6F, 5.25F - 0.45F * in * in, 0.0F, Camera3D.facing(0.0F, 0.0F, -0.35F, 1.0F), 0.3F + 0.3F * in};
				}
				int step = step();
				if (step >= 0) {
					float[] place = STEP_PLACES[step];
					return new float[] {place[0], place[1], place[2], Camera3D.facing(place[0], place[2], BOSS_X, 0.0F), 0.4F};
				}
				return null;
			}
			// Behind the Seraph, your back to it.
			float stand = part == CUT ? FxMath.clamp01((pose - CLOSED + 0.1F) / 0.2F) : 1.0F;
			float slide = part == CUT ? 0.5F * (1.0F - FilmRig.settle(FxMath.clamp01((s - LINE) / 0.35F))) : 0.0F;
			float x = BEHIND_X - slide;
			return new float[] {x, 0.0F, 0.35F, Camera3D.facing(x, 0.35F, 20.0F, 0.0F), 0.5F * (1.0F - stand)};
		}

		@Override
		public void actors(GuiGraphicsExtractor graphics) {
			if (dark() || part >= reveal) {
				return;
			}
			on(graphics);
			float[] you = you();
			boolean boss = part < BLAST && !leaping();
			boolean bossFirst = you == null || !boss || camera.depth(BOSS_X, 1.4F, 0.0F) < camera.depth(you[0], you[1] + 1.0F, you[2]);
			if (boss && bossFirst) {
				drawBoss(graphics);
			}
			if (you != null) {
				drawYou(graphics, you);
			}
			if (boss && !bossFirst) {
				drawBoss(graphics);
			}
			off(graphics);
		}

		private void drawYou(GuiGraphicsExtractor graphics, float[] you) {
			HumanoidRenderState state = Models3D.player(minecraft);
			if (state == null) {
				return;
			}
			state.ageInTicks = pose * 20.0F;
			if (part == DASH) {
				state.walkAnimationSpeed = 1.0F;
				state.walkAnimationPos = pose * 27.0F;
			} else if (part == CLASH) {
				float since = story() - (STROKES[side()] - 0.1F);
				if (since < 0.0F) {
					Models3D.mainArm(state, HumanoidModel.ArmPose.THROW_TRIDENT);
				} else if (since < 0.32F) {
					state.attackTime = 0.15F + 0.8F * since / 0.32F;
				}
			} else if (leaping()) {
				Models3D.mainArm(state, HumanoidModel.ArmPose.THROW_TRIDENT);
				state.walkAnimationSpeed = 0.9F;
				state.walkAnimationPos = 2.4F;
			} else if (part == VANISH && step() >= 0) {
				state.walkAnimationSpeed = 1.0F;
				state.walkAnimationPos = 2.0F + step() * 2.4F;
			} else if (part == CUT && s < CLOSED) {
				state.isCrouching = true;
				state.attackTime = 0.55F;
				state.walkAnimationSpeed = 0.8F;
				state.walkAnimationPos = 2.2F;
			}
			Models3D.stand(graphics, frame, camera, state, you[0], you[1], you[2], you[3], you[4], PLAYER_PIVOT, 2.2F);
		}

		private void drawBoss(GuiGraphicsExtractor graphics) {
			EndermanRenderState state = Models3D.enderman(minecraft);
			if (state == null) {
				return;
			}
			state.ageInTicks = pose * 20.0F;
			state.isCreepy = part > STARE || s > 0.35F;
			float x = BOSS_X;
			float z = 0.0F;
			float lean = 0.0F;
			float facing = Camera3D.facing(BOSS_X, 0.0F, HOME_X, 0.0F);
			if (part == CLASH) {
				float story = story();
				float[] stand = STANDS[side()];
				facing = Camera3D.facing(BOSS_X, 0.0F, stand[0], stand[1]);
				for (int i = 0; i < STROKES.length; i++) {
					float since = story - STROKES[i];
					if (since >= 0.0F && i == side()) {
						// Thrown back by the stroke, shaking while the picture holds.
						float push = FxMath.easeOutCubic(FxMath.clamp01(since / 0.12F));
						lean = -0.3F * push;
						float away = (float) Math.sqrt((BOSS_X - STANDS[i][0]) * (BOSS_X - STANDS[i][0]) + STANDS[i][1] * STANDS[i][1]);
						x += (BOSS_X - STANDS[i][0]) / away * 0.25F * push;
						z -= STANDS[i][1] / away * 0.25F * push;
						state.hasRedOverlay = since < 0.1F;
					}
					for (float hit : FEROCITY[i]) {
						state.hasRedOverlay |= story - hit >= 0.0F && story - hit < 0.04F;
					}
				}
			} else if (part == VANISH) {
				// It looks for you, always too late.
				state.yRot = s < STEPS[0] ? 0.0F : s < STEPS[1] ? -55.0F : s < STEPS[2] ? 60.0F : 0.0F;
				state.xRot = s > STEPS[2] + 0.04F ? -45.0F : 0.0F;
			} else if (part == CUT) {
				lean = s < CLOSED ? 0.0F : 0.22F * FxMath.clamp01((pose - CLOSED) / 0.2F);
				state.isCreepy = false;
				if (s >= CLOSED) {
					x += (Shapes.hash(drawing) - 0.5F) * 0.08F;
				}
			}
			Models3D.stand(graphics, frame, camera, state, x, 0.0F, z, facing, lean, BOSS_PIVOT, 2.6F);
		}

		// ----- In front of the actors -----

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (dark()) {
				if (part >= reveal) {
					greatDrop(graphics);
				}
			} else if (part >= reveal) {
				drop(graphics);
			} else {
				switch (part) {
					case STARE -> {
						title(graphics);
						petals(graphics);
					}
					case DASH -> {
						dust(graphics);
						wind(graphics, 9, 0.9F, true);
					}
					case CLASH -> strokes(graphics);
					case VANISH -> steps(graphics);
					case CUT -> cut(graphics);
					case BLAST -> shards(graphics);
					default -> {
					}
				}
			}
			off(graphics);
		}

		/** Glowing bits of void that drift past like petals. */
		private void petals(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 26; i++) {
				float run = Shapes.hash(i * 5 + 1) + t * (0.10F + 0.12F * Shapes.hash(i * 5 + 2));
				float u = run - (float) Math.floor(run);
				float x = W * (1.15F - 1.3F * u);
				float y = H * Shapes.hash(i * 5 + 3) + 26.0F * u + 6.0F * (float) Math.sin(t * 2.0F + i);
				float size = 1.0F + 2.0F * Shapes.hash(i * 5 + 4);
				double turn = t * 2.0 + i;
				float cos = (float) Math.cos(turn) * size;
				float sin = (float) Math.sin(turn) * size;
				Paint.quad(graphics, x - cos, y - sin, x + sin * 0.5F, y - cos * 0.5F, x + cos, y + sin, x - sin * 0.5F, y + cos * 0.5F,
						FxMath.argb(0.9F, i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? VOID_LIGHT : PINK));
			}
		}

		private void dust(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 6; i++) {
				float age = s - 0.04F - i * 0.1F;
				if (age < 0.0F || age > 0.32F) {
					continue;
				}
				float u = clock.length(DASH) <= 0.0F ? 0.0F : FxMath.clamp01((0.04F + i * 0.1F) / clock.length(DASH));
				float x = FilmRig.lerp(HOME_X, CLOSE_X, u * u * (2.0F - u));
				camera.project(x - 0.2F, 0.12F, 0.1F, p);
				float size = camera.zoom * p[2] * (0.5F + 2.0F * age);
				Flames.puff(graphics, p[0] - 40.0F * age, p[1], size, i, age / 0.32F, FxMath.argb(0.9F, 0xD9A8FF));
			}
		}

		/** The blade's crescents, the Ferocity's red ones, sparks and numbers. */
		private void strokes(GuiGraphicsExtractor graphics) {
			float story = story();
			float[][] turns = {{-22.0F, 1.0F}, {28.0F, -1.0F}, {78.0F, 1.0F}};
			for (int i = 0; i < STROKES.length; i++) {
				if (i != side()) {
					continue;
				}
				float since = story - STROKES[i] + 0.05F;
				camera.project(BOSS_X - 0.15F, 1.65F, 0.0F, p);
				float x = p[0];
				float y = p[1];
				float unit = camera.zoom * p[2];
				if (since >= 0.0F && since < 0.36F) {
					crescent(graphics, x, y, unit * 4.6F, turns[i][0], turns[i][1], since / 0.36F, 1.0F, BLADE);
				}
				float hit = s - clashFilmTime(i);
				if (hit >= 0.0F && hit < 0.3F) {
					star(graphics, x, y, unit * (0.9F + 1.6F * FxMath.easeOutCubic(hit / 0.3F)), hit / 0.3F, 0xFFFFFF, i);
					sparks(graphics, x, y, unit, hit / 0.3F, BLADE, i * 40);
				}
				for (int k = 0; k < FEROCITY[i].length; k++) {
					float red = story - FEROCITY[i][k];
					if (red < 0.0F) {
						continue;
					}
					int seed = i * 10 + k;
					float ox = x + (Shapes.hash(seed * 13 + 1) - 0.5F) * unit * 1.7F;
					float oy = y + (Shapes.hash(seed * 13 + 2) - 0.5F) * unit * 1.9F;
					if (red < 0.26F) {
						crescent(graphics, ox, oy, unit * 3.0F, 360.0F * Shapes.hash(seed * 13 + 3), k % 2 == 0 ? 1.0F : -1.0F, red / 0.26F, 1.0F, BLOOD);
					}
					number(graphics, 900_000L + (long) (Shapes.hash(seed * 17 + 30) * 3_600_000L), ox + (k % 2 == 0 ? -1.0F : 1.0F) * unit * 1.1F,
							oy - unit * (0.5F + 1.2F * red), red, 0.95F, true);
				}
				if (hit >= 0.0F && hit < 0.8F) {
					number(graphics, 1_800_000L + (long) (Shapes.hash(i * 17 + 3) * 2_400_000L), x + (i == 1 ? 1.0F : -1.0F) * unit * 0.3F,
							y - unit * (1.5F + 0.5F * hit), hit, 1.25F, false);
				}
			}
		}

		private void crescent(GuiGraphicsExtractor graphics, float x, float y, float size, float degrees, float flip, float progress, float alpha,
				int color) {
			float angle = (float) Math.toRadians(degrees);
			// The Ferocity cuts thinner than the blade.
			float height = size * (color == BLOOD ? 0.44F : 0.625F);
			Paint.sprite(graphics, SLASH.at(progress), x, y, size * flip, height, angle, FxMath.argb(alpha, color), false);
		}

		/** A drawn flash: a star of hard spikes, white with an ink border. */
		private void star(GuiGraphicsExtractor graphics, float x, float y, float size, float progress, int color, int seed) {
			float a = 1.0F - FxMath.clamp01((progress - 0.35F) / 0.65F);
			for (int pass = 0; pass < 2; pass++) {
				for (int i = 0; i < 9; i++) {
					double angle = Math.PI * 2.0 * (i + Shapes.hash(seed * 31 + i + drawing)) / 9.0;
					float length = size * (0.45F + 0.75F * Shapes.hash(seed * 31 + i * 3 + drawing)) * (pass == 0 ? 1.12F : 1.0F);
					float half = size * (pass == 0 ? 0.13F : 0.085F) * (1.0F - 0.7F * progress);
					float nx = -(float) Math.sin(angle) * half;
					float ny = (float) Math.cos(angle) * half;
					Paint.triangle(graphics, x + nx, y + ny, x - nx, y - ny, x + (float) Math.cos(angle) * length, y + (float) Math.sin(angle) * length,
							FxMath.argb(a, pass == 0 ? INK : color));
				}
			}
		}

		private void sparks(GuiGraphicsExtractor graphics, float x, float y, float unit, float progress, int color, int seed) {
			for (int i = 0; i < 16; i++) {
				double angle = Math.PI * 2.0 * Shapes.hash(seed + i * 3);
				float far = unit * (0.6F + 2.4F * Shapes.hash(seed + i * 3 + 1)) * FxMath.easeOutCubic(progress);
				float long_ = unit * 0.35F * (1.0F - progress);
				float cx = x + (float) Math.cos(angle) * far;
				float cy = y + (float) Math.sin(angle) * far + unit * progress * progress;
				Sprites.bar(graphics, cx, cy, cx + (float) Math.cos(angle) * long_, cy + (float) Math.sin(angle) * long_, 1.6F * (1.0F - progress) + 0.4F,
						FxMath.argb(1.0F, i % 3 == 0 ? 0xFFFFFF : color));
			}
		}

		/** A damage number like in a manga: bold, tilted, with an ink border. */
		private void number(GuiGraphicsExtractor graphics, long value, float x, float y, float since, float scale, boolean red) {
			float a = 1.0F - FxMath.clamp01((since - 0.4F) / 0.3F);
			if (a <= 0.02F) {
				return;
			}
			float pop = scale * (since < 0.1F ? 1.0F + 1.2F * (1.0F - since / 0.1F) : 1.0F);
			outlined(graphics, String.format(Locale.ROOT, "%,d", value), x, y, pop, red ? -6.0F : -9.0F, red ? 0xFF5A74 : 0xFFF3B0, a);
		}

		/** Bold text, centred and turned, with an ink border around every letter. */
		private void outlined(GuiGraphicsExtractor graphics, String text, float x, float y, float scale, float degrees, int color, float alpha) {
			if (alpha <= 0.02F || text.isEmpty()) {
				return;
			}
			Component bold = Component.literal(text).withStyle(net.minecraft.ChatFormatting.BOLD);
			int width = font.width(bold);
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().rotate((float) Math.toRadians(degrees));
			graphics.pose().scale(scale, scale);
			graphics.pose().translate(-width / 2.0F, -4.0F);
			int ink = FxMath.argb(alpha, INK);
			for (int i = 0; i < 8; i++) {
				float dx = i % 4 == 0 ? 0.0F : i < 4 ? 1.0F : -1.0F;
				float dy = i == 2 || i == 6 ? 0.0F : i == 0 || i == 1 || i == 7 ? -1.0F : 1.0F;
				graphics.pose().pushMatrix();
				graphics.pose().translate(dx, dy);
				graphics.text(font, bold, 0, 0, ink, false);
				graphics.pose().popMatrix();
			}
			graphics.text(font, bold, 0, 0, FxMath.argb(alpha, color), false);
			graphics.pose().popMatrix();
		}

		/** The flash steps: a burst where you vanish, a streak where you show up, a glint on the blade. */
		private void steps(GuiGraphicsExtractor graphics) {
			if (leaping()) {
				float in = s - LEAP - 0.18F;
				if (in >= 0.0F && in < 0.3F) {
					float[] you = you();
					camera.project(you[0], you[1] + 1.75F, you[2], p);
					p[0] -= 7.0F;
					p[1] -= 24.0F;
					float open = (float) Math.sin(Math.PI * FxMath.clamp01(in / 0.3F));
					Shapes.spark(graphics, p[0], p[1], 74.0F * open, 0.35F * in, 0xFFFFFFFF);
					Shapes.light(graphics, p[0], p[1], 34.0F * open, FxMath.argb(0.9F, VOID_LIGHT));
				}
				return;
			}
			int[] order = {-1, 0, 1, 2};
			for (int i : order) {
				float since = s - (i < 0 ? GONE : STEPS[i]);
				if (since < 0.0F || since > 0.22F) {
					continue;
				}
				float[] place = i < 0 ? new float[] {STANDS[2][0], 0.0F, STANDS[2][1]} : STEP_PLACES[i];
				camera.project(place[0], place[1] + 0.95F, place[2], p);
				float unit = camera.zoom * p[2];
				float f = since / 0.22F;
				// Flat wedges to both sides, like a figure drawn too fast.
				for (int k = 0; k < 7; k++) {
					float y = p[1] + (Shapes.hash(i * 50 + k * 3 + 160) - 0.5F) * unit * 1.9F;
					float half = unit * (0.5F + 1.6F * Shapes.hash(i * 50 + k * 3 + 161)) * (0.4F + 0.6F * f);
					float thick = unit * 0.07F * (1.0F - f);
					Paint.quad(graphics, p[0] - half, y, p[0], y - thick, p[0] + half, y, p[0], y + thick,
							FxMath.argb(1.0F, k % 2 == 0 ? 0xFFFFFF : VOID_LIGHT));
				}
				star(graphics, p[0], p[1], unit * 1.5F * (1.0F - 0.4F * f), f, i % 2 == 0 ? 0xFFFFFF : VOID_LIGHT, i + 5);
			}
		}

		/** One white line across the black, then the glow of what was cut. */
		private void cut(GuiGraphicsExtractor graphics) {
			if (s < LINE) {
				Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(1.0F, 0x050009));
				float run = FxMath.easeOutCubic(FxMath.clamp01(s / (LINE * 0.8F)));
				float angle = (float) Math.toRadians(-CUT_ANGLE);
				float dx = (float) Math.cos(angle) * 200.0F;
				float dy = (float) Math.sin(angle) * 200.0F;
				float x0 = 160.0F - dx;
				float y0 = 90.0F - dy;
				float x1 = x0 + 2.0F * dx * run;
				float y1 = y0 + 2.0F * dy * run;
				Sprites.bar(graphics, x0, y0, x1, y1, 5.0F, FxMath.argb(0.5F, VOID_LIGHT));
				Sprites.bar(graphics, x0, y0, x1, y1, 1.8F, 0xFFFFFFFF);
				Shapes.spark(graphics, x1, y1, 46.0F, 0.0F, 0xFFFFFFFF);
				return;
			}
			petals(graphics);
			if (plain) {
				// Without the shaders the picture is not cut; the line stays and fades.
				float glow = FxMath.clamp01(1.3F - (s - LINE) / 0.45F);
				float dy = 200.0F * (float) Math.tan(Math.toRadians(CUT_ANGLE));
				Sprites.bar(graphics, -40.0F, 90.0F + dy, 360.0F, 90.0F - dy, 7.0F * glow, FxMath.argb(0.4F * glow, VOID_LIGHT));
				Sprites.bar(graphics, -40.0F, 90.0F + dy, 360.0F, 90.0F - dy, 3.0F * glow, FxMath.argb(glow, 0xFFFFFF));
			}
			if (s >= CLOSED) {
				// Light breaks out of the Seraph.
				float f = FxMath.clamp01((s - CLOSED) / (clock.length(CUT) - CLOSED));
				camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
				float unit = camera.zoom * p[2];
				Shapes.light(graphics, p[0], p[1], unit * 2.6F * f, FxMath.argb(0.8F * f, VOID_LIGHT));
				// Long thin spikes out of every part of the body, one after the other, first their ink.
				int rays = 16;
				for (int pass = 0; pass < 2; pass++) {
					for (int i = 0; i < rays; i++) {
						float grown = FxMath.easeOutCubic(FxMath.clamp01(f * 1.7F - 0.7F * i / rays));
						if (grown <= 0.0F) {
							continue;
						}
						double angle = Math.PI * 2.0 * (i * 7 % rays + 0.7F * Shapes.hash(i * 11 + 3)) / rays;
						float dx = (float) Math.cos(angle);
						float dy = (float) Math.sin(angle);
						float length = unit * (1.3F + 2.4F * Shapes.hash(i * 11 + 4)) * grown;
						float half = unit * (0.05F + 0.05F * Shapes.hash(i * 11 + 5)) + (pass == 0 ? 0.9F : 0.0F);
						float y = p[1] + (Shapes.hash(i * 11 + 6) - 0.5F) * unit * 1.7F;
						length += pass == 0 ? 4.0F : 0.0F;
						Paint.triangle(graphics, p[0] - dy * half, y + dx * half, p[0] + dy * half, y - dx * half, p[0] + dx * length, y + dy * length,
								FxMath.argb(1.0F, pass == 0 ? INK : i % 3 == 0 ? VOID_LIGHT : 0xFFFFFF));
					}
				}
				camera.project(BEHIND_X - 0.35F, 0.95F, 0.6F, p);
				float glint = (float) Math.sin(Math.PI * FxMath.clamp01((s - CLOSED) / 0.22F));
				Shapes.spark(graphics, p[0], p[1], 40.0F * glint, 0.0F, 0xFFFFFFFF);
			}
		}

		/** Pieces of void glass that fly out of the blast. */
		private void shards(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 46; i++) {
				double yaw = Math.PI * 2.0 * Shapes.hash(i * 5 + 600);
				float power = 3.0F + 8.0F * Shapes.hash(i * 5 + 602);
				float up = 2.0F + 6.5F * Shapes.hash(i * 5 + 601);
				float x = BOSS_X + (float) Math.cos(yaw) * power * s;
				float y = BOSS_PIVOT + up * s - 7.0F * s * s;
				float z = (float) Math.sin(yaw) * power * s;
				if (y < 0.0F) {
					continue;
				}
				camera.project(x, y, z, p);
				float size = (1.2F + 3.4F * Shapes.hash(i * 5 + 603)) * p[2] * (1.0F - 0.5F * FxMath.clamp01(s / 0.85F));
				double turn = i + s * 14.0F * (Shapes.hash(i) - 0.5F);
				float ax = (float) Math.cos(turn) * size;
				float ay = (float) Math.sin(turn) * size;
				Paint.triangle(graphics, p[0] + ax * 1.5F, p[1] + ay * 1.5F, p[0] - ay, p[1] + ax, p[0] - ax * 0.6F, p[1] - ay * 0.6F,
						FxMath.argb(1.0F, i % 4 == 0 ? 0xFFFFFF : i % 4 == 1 ? 0x2BD4C4 : i % 4 == 2 ? PINK : 0x6A1FC0));
			}
		}

		// ----- Title and panels -----

		private void title(GuiGraphicsExtractor graphics) {
			float since = s - EYES_IN - 0.06F;
			if (since < 0.0F) {
				return;
			}
			float in = FxMath.easeOutCubic(FxMath.clamp01(since / 0.14F));
			float out = FxMath.clamp01((EYES_OUT + 0.04F - s) / 0.08F);
			float x = 160.0F + 90.0F * (1.0F - in);
			outlined(graphics, "虚空", x - 104.0F, 90.0F, 3.0F * in, -4.0F, 0xFFFFFF, out);
			outlined(graphics, "VOIDGLOOM SERAPH", x + 22.0F, 86.0F, 1.55F, -4.0F, PINK, out);
			outlined(graphics, Component.translatable("rngdropfx.voidgloom.title_sub").getString(), x + 26.0F, 99.0F, 0.7F, -4.0F, 0xFFFFFF, out);
		}

		@Override
		public List<AnimeStage.Panel> panels() {
			if (part != STARE || s < EYES_IN || s >= EYES_OUT + 0.1F) {
				return List.of();
			}
			List<AnimeStage.Panel> panels = new ArrayList<>(2);
			float out = FxMath.clamp01((s - EYES_OUT) / 0.1F);
			float first = FxMath.easeOutCubic(FxMath.clamp01((s - EYES_IN) / 0.14F));
			panels.add(new Eyes(true, 330.0F * (1.0F - first) + 330.0F * out * out));
			if (s >= EYES_IN + 0.12F) {
				float second = FxMath.easeOutCubic(FxMath.clamp01((s - EYES_IN - 0.12F) / 0.14F));
				panels.add(new Eyes(false, -330.0F * (1.0F - second) - 330.0F * out * out));
			}
			return panels;
		}

		/** A slanted panel with a pair of eyes: the Seraph's above, yours below. */
		private final class Eyes implements AnimeStage.Panel {
			private final boolean boss;
			private final float shift;

			Eyes(boolean boss, float shift) {
				this.boss = boss;
				this.shift = shift;
			}

			/** The corners on the stage. */
			private float[] stage() {
				return boss ? new float[] {96.0F + shift, 24.0F, 330.0F + shift, 14.0F, 330.0F + shift, 62.0F, 78.0F + shift, 74.0F}
						: new float[] {-10.0F + shift, 116.0F, 238.0F + shift, 104.0F, 220.0F + shift, 154.0F, -10.0F + shift, 164.0F};
			}

			@Override
			public float[] corners() {
				float[] c = stage();
				for (int i = 0; i < c.length; i += 2) {
					c[i] = frame.screenX(c[i]);
					c[i + 1] = frame.screenY(c[i + 1]);
				}
				return c;
			}

			@Override
			public void background(GuiGraphicsExtractor graphics) {
				on(graphics);
				int top = boss ? 0xFF2A0350 : 0xFF07264F;
				int bottom = boss ? 0xFFB01FC8 : 0xFF2C8BE0;
				Paint.fillGradient(graphics, 0, boss ? 10 : 100, (int) W, boss ? 78 : 168, top, bottom);
				float cx = (boss ? 205.0F : 104.0F) + shift;
				float cy = boss ? 44.0F : 134.0F;
				rays(graphics, cx, cy, 40.0F, 44, 0.75F, boss ? VOID_LIGHT : 0x9FD8FF);
				off(graphics);
			}

			@Override
			public void face(GuiGraphicsExtractor graphics) {
				on(graphics);
				HumanoidRenderState state = boss ? Models3D.enderman(minecraft) : Models3D.player(minecraft);
				if (state != null) {
					float drift = 5.0F * (s - EYES_IN);
					float x = frame.screenX((boss ? 205.0F - drift : 104.0F + drift) + shift);
					float y = frame.screenY(boss ? 44.0F : 134.0F);
					float turn = boss ? -0.38F : 0.42F;
					Models3D.draw(graphics, state, x, y, (boss ? 150.0F : 138.0F) * frame.scale, turn, boss ? 0.10F : 0.06F, 0.0F, boss ? 2.58F : 1.64F, 1.1F);
				}
				off(graphics);
			}

			/** The panel's border and the glint in the eyes. */
			@Override
			public void border(GuiGraphicsExtractor graphics) {
				on(graphics);
				float[] c = stage();
				for (int i = 0; i < 8; i += 2) {
					int j = (i + 2) % 8;
					Sprites.bar(graphics, c[i], c[i + 1], c[j], c[j + 1], 4.4F, FxMath.argb(1.0F, INK));
				}
				for (int i = 0; i < 8; i += 2) {
					int j = (i + 2) % 8;
					Sprites.bar(graphics, c[i], c[i + 1], c[j], c[j + 1], 1.8F, 0xFFFFFFFF);
				}
				float glint = (float) Math.sin(Math.PI * FxMath.clamp01((s - EYES_IN - 0.3F - (boss ? 0.0F : 0.12F)) / 0.3F));
				if (glint > 0.02F) {
					float x = (boss ? 214.0F : 126.0F) + shift;
					float y = boss ? 42.0F : 132.0F;
					Shapes.spark(graphics, x, y, 52.0F * glint, 0.2F, 0xFFFFFFFF);
				}
				off(graphics);
			}
		}

		// ----- The drop -----

		private void behindDrop(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t);
			float visible = clock.revealVisibility(t);
			// What is left of the smoke, then the picture steps back behind the drop.
			camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
			float size = camera.zoom * p[2] * 7.8F;
			float smoke = clock.length(BLAST) + since;
			if (smoke < 0.95F) {
				Paint.sprite(graphics, TOON_BLAST.at(smoke / 0.95F), p[0] - size / 2.0F, p[1] - size * 0.55F, p[0] + size / 2.0F, p[1] + size * 0.45F, 0xFFFFFFFF);
			}
			Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(0.52F * FxMath.clamp01(since / 0.3F), INK));
			burst(graphics, 160.0F, 68.0F, since, visible, event.itemColor() == 0 ? VOID_LIGHT : FxMath.mix(event.itemColor(), PINK, 0.4F));
		}

		/** Flat rays that turn slowly behind the drop, in two tones, and lines from the border. */
		private void burst(GuiGraphicsExtractor graphics, float x, float y, float since, float visible, int color) {
			float open = FxMath.easeOutBack(FxMath.clamp01(since / 0.4F));
			for (int ring = 0; ring < 2; ring++) {
				int count = 12;
				float reach = (ring == 0 ? 300.0F : 86.0F) * open;
				for (int i = 0; i < count; i++) {
					double angle = Math.PI * 2.0 * i / count + t * (ring == 0 ? 0.16 : -0.22);
					double half = Math.PI / count * (ring == 0 ? 0.52 : 0.42);
					Paint.triangle(graphics, x, y, x + (float) Math.cos(angle - half) * reach, y + (float) Math.sin(angle - half) * reach,
							x + (float) Math.cos(angle + half) * reach, y + (float) Math.sin(angle + half) * reach,
							FxMath.argb((ring == 0 ? 0.34F : 0.55F) * visible, ring == 0 ? color : 0xFFFFFF));
				}
			}
			rays(graphics, x, y, 112.0F, 40, 0.55F * visible, 0xFFFFFF);
			Shapes.disc(graphics, x, y, 33.0F * open, FxMath.argb(0.9F * visible, INK));
			Shapes.disc(graphics, x, y, 31.0F * open, FxMath.argb(0.9F * visible, FxMath.mix(color, 0x2A0350, 0.45F)));
			Shapes.disc(graphics, x, y, 24.0F * open, FxMath.argb(0.9F * visible, FxMath.mix(color, 0xFFFFFF, 0.35F)));
		}

		private void drop(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t);
			float visible = clock.revealVisibility(t);
			if (!revealBurst && RngConfig.get().confetti && confetti != null) {
				revealBurst = true;
				confetti.burst(frame.screenX(160.0F), frame.screenY(70.0F), 70, new int[] {VOID, VOID_LIGHT, 0xFFFFFF, event.tier().color()}, 1.0F);
			}
			float bob = since >= TotemReveal.FLIGHT ? (float) Math.sin(t * 2.4F) * 1.2F : 0.0F;
			TotemReveal.draw(graphics, SceneReveal.imageName(event), fallback, 160.0F, 68.0F + bob, 36.0F, since, TotemReveal.FLIGHT, visible);
			name(graphics, since - TotemReveal.TEXT, visible, 108.0F, 1.9F);
		}

		/** The drop's name slams onto the picture, then the small print under it. */
		private void name(GuiGraphicsExtractor graphics, float since, float visible, float y, float scale) {
			if (since < 0.0F) {
				return;
			}
			int color = event.itemColor() == 0 ? 0xFFFFFF : event.itemColor();
			// Dark blue on violet is hard to read.
			float light = (0.3F * (color >> 16 & 255) + 0.59F * (color >> 8 & 255) + 0.11F * (color & 255)) / 255.0F;
			color = FxMath.mix(color, 0xFFFFFF, 0.6F * FxMath.clamp01((0.62F - light) / 0.4F));
			band(graphics, y + 15.0F, 31.0F * FxMath.easeOutCubic(FxMath.clamp01(since / 0.14F)), visible);
			float fit = Math.min(scale, 290.0F / Math.max(1.0F, DropAnimation.textWidth(font, event.itemName(), true)));
			float slam = fit * (1.0F + 1.6F * (1.0F - FxMath.easeOutCubic(FxMath.clamp01(since / 0.16F))));
			outlined(graphics, event.itemName(), 160.0F, y, slam, -3.0F, color, visible * FxMath.clamp01(since / 0.08F));
			float late = since - 0.25F;
			String tier = Component.translatable(event.tier().translationKey()).getString();
			outlined(graphics, tier.toUpperCase(Locale.ROOT) + "  ·  VOIDGLOOM SERAPH", 160.0F, y + 17.0F, 0.75F, -3.0F, event.tier().color(),
					visible * FxMath.clamp01(late / 0.2F));
			PriceTag.draw(graphics, font, event, 160.0F, y + 26.0F, 0.8F, visible * FxMath.clamp01((late - 0.25F) / 0.3F), 0.0F, W);
			String footer = Component.translatable("rngdropfx.hud.footer", tier, dropNumber).getString();
			if (!event.bonus().isEmpty()) {
				footer = footer + "  ·  " + event.bonus();
			}
			SceneReveal.fitted(graphics, font, footer, 160.0F, y + 37.0F, 0.55F, FxMath.argb(0.8F * visible * FxMath.clamp01((late - 0.35F) / 0.3F), 0xE6DCF5),
					true);
		}

		/** The dark strip across the picture that the text stands on, with a bright edge above and below. */
		private void band(GuiGraphicsExtractor graphics, float y, float half, float visible) {
			float slope = 170.0F * (float) Math.tan(Math.toRadians(3.0));
			Paint.quad(graphics, -10.0F, y - half + slope, 330.0F, y - half - slope, 330.0F, y + half - slope, -10.0F, y + half + slope,
					FxMath.argb(0.62F * visible, INK));
			for (int side = -1; side <= 1; side += 2) {
				Sprites.bar(graphics, -10.0F, y + side * half + slope, 330.0F, y + side * half - slope, 1.2F, FxMath.argb(0.85F * visible, VOID_LIGHT));
			}
		}

		private void behindGreatDrop(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t);
			float visible = clock.revealVisibility(t);
			int color = event.itemColor() == 0 ? PINK : event.itemColor();
			// The black is cut open: a line of light, then two edges that draw apart with the light behind them.
			float open = FxMath.easeOutCubic(FxMath.clamp01((since - 0.12F) / 0.4F));
			if (open > 0.0F) {
				Paint.fillGradient(graphics, 0, 0, (int) W, (int) H, FxMath.argb(visible, 0x1B0440), FxMath.argb(visible, 0x7A1AA8));
				burst(graphics, 160.0F, 70.0F, since - 0.12F, visible, FxMath.mix(color, PINK, 0.55F));
				float slope = (float) Math.tan(Math.toRadians(-CUT_ANGLE));
				float gap = 190.0F * open;
				for (int half = -1; half <= 1; half += 2) {
					float left = 90.0F - 170.0F * slope + half * gap;
					float right = 90.0F + 170.0F * slope + half * gap;
					Paint.quad(graphics, -10.0F, left, 330.0F, right, 330.0F, right + half * 400.0F, -10.0F, left + half * 400.0F, FxMath.argb(1.0F, 0x050009));
					Sprites.bar(graphics, -10.0F, left, 330.0F, right, 2.6F, 0xFFFFFFFF);
				}
			}
			if (since < 0.13F) {
				float run = FxMath.clamp01(since / 0.1F);
				float angle = (float) Math.toRadians(-CUT_ANGLE);
				float dx = (float) Math.cos(angle) * 200.0F;
				float dy = (float) Math.sin(angle) * 200.0F;
				Sprites.bar(graphics, 160.0F - dx, 90.0F - dy, 160.0F - dx + 2.0F * dx * run, 90.0F - dy + 2.0F * dy * run, 2.2F, 0xFFFFFFFF);
			}
		}

		private void greatDrop(GuiGraphicsExtractor graphics) {
			float since = clock.sinceReveal(t) - 0.3F;
			float visible = clock.revealVisibility(t);
			if (since < 0.0F) {
				return;
			}
			if (!revealBurst && RngConfig.get().confetti && confetti != null) {
				revealBurst = true;
				int[] palette = {VOID, VOID_LIGHT, 0xFFFFFF, 0xFFD700};
				confetti.burst(frame.screenX(160.0F), frame.screenY(70.0F), 140, palette, 1.4F);
				confetti.rain(screenWidth, 60, palette);
			}
			petals(graphics);
			float bob = since >= TotemReveal.FLIGHT ? (float) Math.sin(t * 2.2F) * 1.4F : 0.0F;
			TotemReveal.draw(graphics, SceneReveal.imageName(event), fallback, 160.0F, 70.0F + bob, 48.0F, since, TotemReveal.FLIGHT, visible);
			String headline = event.headline().isEmpty()
					? Component.translatable(event.tier().translationKey()).getString().toUpperCase(Locale.ROOT) + "!"
					: event.headline();
			float text = since - TotemReveal.TEXT;
			float in = FxMath.easeOutCubic(FxMath.clamp01(text / 0.2F));
			outlined(graphics, headline, 160.0F - 120.0F * (1.0F - in), 17.0F, 1.2F, -3.0F, event.tier().color(), visible * FxMath.clamp01(text / 0.1F));
			name(graphics, text - 0.15F, visible, 121.0F, 2.3F);
		}
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		float cover = clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		frame.drawBackdrop(graphics, cover, VOID);
		Moment moment = new Moment(font, confetti, frame, width, t);
		int x0 = fullscreen ? 0 : Math.round(frame.left);
		int y0 = fullscreen ? 0 : Math.round(frame.top);
		int x1 = fullscreen ? width : Math.round(frame.left + W * frame.scale);
		int y1 = fullscreen ? height : Math.round(frame.top + H * frame.scale);
		if (preview || !RngConfig.get().filmLook || !AnimeStage.render(graphics, moment, x0, y0, x1, y1)) {
			moment.plain = true;
			AnimeStage.plain(graphics, moment);
		}
		float fade = 1.0F - cover;
		if (fade > 0.01F) {
			frame.push(graphics);
			frame.clip(graphics);
			Paint.fill(graphics, 0, 0, Math.round(W), Math.round(H), FxMath.argb(fade, 0x000000));
			frame.unclip(graphics);
			frame.pop(graphics);
		}
		if (!preview && clock.partAt(t) < parts.length - 1) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}
}
