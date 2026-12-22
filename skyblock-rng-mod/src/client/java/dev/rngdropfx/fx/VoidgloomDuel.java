package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * The duel with the Voidgloom Seraph: the story, the sounds, the camera and the actors that the {@link VoidgloomAnime}
 * and the {@link VoidgloomCinema} share. How it looks is up to them.
 *
 * <ol>
 *   <li><b>Stare.</b> You and the Seraph face each other before a broken moon.</li>
 *   <li><b>Dash.</b> You run at it bent low.</li>
 *   <li><b>Clash.</b> Three strokes from three sides; the action holds still for a moment on every hit. Ferocity
 *       follows in red.</li>
 *   <li><b>Vanish.</b> You are here, there and gone; then high up with a drawn blade before the moon.</li>
 *   <li><b>Cut.</b> One stroke. You stand behind the Seraph, and the picture itself is cut in two.</li>
 *   <li><b>Blast.</b> The Seraph goes up while you do not look back.</li>
 * </ol>
 *
 * <p>Then the drop, with a cut to black before the great ones.
 */
abstract class VoidgloomDuel implements HudAnimation {
	static final String[] SHORT_PARTS = {"IN", "STARE", "DASH", "CLASH", "VANISH", "CUT", "BLAST", "REVEAL", "OUTRO"};
	static final String[] BIG_PARTS = {"IN", "STARE", "DASH", "CLASH", "VANISH", "CUT", "BLAST", "BLACK", "REVEAL", "OUTRO"};
	static final int IN = 0;
	static final int STARE = 1;
	static final int DASH = 2;
	static final int CLASH = 3;
	static final int VANISH = 4;
	static final int CUT = 5;
	static final int BLAST = 6;

	static final float W = SceneFrame.WIDTH;
	static final float H = SceneFrame.HEIGHT;

	// ----- The world, in blocks -----

	static final float BOSS_X = 1.6F;
	static final float HOME_X = -4.6F;
	static final float CLOSE_X = 0.1F;
	static final float BEHIND_X = 4.9F;
	static final float PLAYER_PIVOT = 0.9F;
	static final float BOSS_PIVOT = 1.45F;

	// ----- The action, in seconds of its shot -----

	/** The three strokes of the clash, in story time; the picture holds still on each. */
	static final float[] STROKES = {0.17F, 0.55F, 0.92F};
	static final float HOLD = 0.1F;
	/** The story times at which the camera cuts to the next side. */
	static final float[] CUTS = {0.36F, 0.74F};
	static final float[][] FEROCITY = {{}, {0.62F, 0.68F}, {0.97F, 1.01F, 1.05F, 1.09F}};
	/** Where you strike from: beside the Seraph, x and z. */
	static final float[][] STANDS = {{CLOSE_X, 0.0F}, {1.9F, 1.5F}, {0.5F, -1.1F}};
	/** You vanish, show up for a moment in three places, and are gone; then the leap. */
	static final float GONE = 0.08F;
	static final float[] STEPS = {0.13F, 0.24F, 0.35F};
	static final float STEP_LENGTH = 0.085F;
	static final float[][] STEP_PLACES = {{-0.4F, 0.0F, 1.7F}, {3.5F, 0.0F, 1.0F}, {1.5F, 2.7F, 0.2F}};
	static final float LEAP = 0.46F;
	/** The cut: the line, the picture in halves, and closed again. */
	static final float LINE = 0.12F;
	static final float CLOSED = 0.78F;
	/** The angle of the cut in degrees. */
	static final float CUT_ANGLE = 17.0F;

	static final int VOID = 0xAA00AA;
	static final int VOID_LIGHT = 0xE070FF;
	static final int PINK = 0xFF4FD8;
	static final int INK = 0x0A0214;

	private record Cue(float at, SoundEvent sound, float pitch, float volume) {
	}

	final DropEvent event;
	final int dropNumber;
	final float speed;
	final boolean preview;
	final boolean fullscreen;
	final boolean great;
	final String[] parts;
	/** The cut to black before a great drop, or -1. */
	final int black;
	final int reveal;
	final SceneClock clock;
	final TimeWarp clash;
	final List<Cue> cues = new ArrayList<>();
	private long startNanos = -1L;
	ItemStack fallback;
	int cuesPlayed;
	boolean revealBurst;
	boolean silenced;

	/**
	 * @param shortLengths seconds of each part before an ordinary drop
	 * @param bigLengths   seconds of each part before a great one, which has the cut to black
	 */
	VoidgloomDuel(DropEvent event, int dropNumber, float durationMultiplier, boolean preview, float[] shortLengths, float[] bigLengths) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.VOIDGLOOM);
		this.great = VoidgloomAnimation.isGreatDrop(event.itemName());
		this.parts = great ? BIG_PARTS : SHORT_PARTS;
		this.reveal = java.util.Arrays.asList(parts).indexOf("REVEAL");
		this.black = great ? reveal - 1 : -1;
		this.clock = new SceneClock(parts, great ? bigLengths : shortLengths, reveal, great ? 2.4F : 1.6F);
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

	/** The sounds of the stare besides the heartbeat: how the eyes are shown differs from film to film. */
	abstract void stareCues();

	void cue(int part, float at, SoundEvent sound, float pitch, float volume) {
		cues.add(new Cue(clock.start(part) + at, sound, pitch, volume));
	}

	void buildCues() {
		cue(IN, 0.0F, SoundEvents.PORTAL_AMBIENT, 0.5F, 0.5F);
		cue(STARE, 0.0F, SoundEvents.WARDEN_HEARTBEAT, 0.7F, 0.9F);
		stareCues();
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

	float time() {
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
	abstract class Moment {
		final Minecraft minecraft = Minecraft.getInstance();
		final Font font;
		final Confetti confetti;
		final SceneFrame frame;
		final int screenWidth;
		final float t;
		final int part;
		/** Seconds into the part. */
		final float s;
		/** The same for the figures, which may move in steps. */
		final float pose;
		/** Counts the poses: what jitters from drawing to drawing. */
		final int drawing;
		final Camera3D camera;
		final float[] p = new float[3];

		/** @param poses how many poses a second the figures take; 0 to move smoothly */
		Moment(Font font, Confetti confetti, SceneFrame frame, int screenWidth, float t, float poses) {
			this.font = font;
			this.confetti = confetti;
			this.frame = frame;
			this.screenWidth = screenWidth;
			this.t = t;
			this.part = clock.partAt(t);
			this.s = clock.since(Math.min(part, parts.length - 1), t);
			this.drawing = (int) (s * (poses > 0.0F ? poses : 24.0F)) + part * 40;
			this.pose = poses > 0.0F ? (int) (s * poses) / poses : s;
			this.camera = camera();
		}

		boolean dark() {
			return great && part >= black;
		}

		// ----- The story -----

		float story() {
			return clash.story(s);
		}

		/** Which of the three sides of the clash is on: 0, 1 or 2. */
		int side() {
			float story = story();
			return story < CUTS[0] ? 0 : story < CUTS[1] ? 1 : 2;
		}

		/** The flash step on screen now, or -1. */
		int step() {
			for (int i = 0; i < STEPS.length; i++) {
				if (s >= STEPS[i] && s < STEPS[i] + STEP_LENGTH) {
					return i;
				}
			}
			return -1;
		}

		boolean leaping() {
			return part == VANISH && s >= LEAP;
		}

		/** Trauma of the hits: what shakes the camera. */
		float trauma() {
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

		float dashX() {
			float u = clock.local(DASH, t);
			return FilmRig.lerp(HOME_X, CLOSE_X, u * u * (2.0F - u));
		}

		Camera3D camera() {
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

		// ----- The actors -----

		/** Where you stand: x, y, z, the direction you face and how far you lean forwards; null while you are gone. */
		float[] you() {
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

		/** Whether the Seraph turns red when it is hit, as mobs do in the game. */
		boolean bleeds() {
			return true;
		}

		/** The height a model turns around, which is also the middle of its picture. */
		float pivot(boolean boss) {
			return boss ? BOSS_PIVOT : PLAYER_PIVOT;
		}

		/** How many blocks around that must be on its picture. */
		float reach(boolean boss) {
			return boss ? 2.6F : 2.2F;
		}

		void drawYou(GuiGraphicsExtractor graphics, float[] you) {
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
			Models3D.stand(graphics, camera, state, you[0], you[1], you[2], you[3], you[4], pivot(false), reach(false));
		}

		void drawBoss(GuiGraphicsExtractor graphics) {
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
						state.hasRedOverlay = bleeds() && since < 0.1F;
					}
					for (float hit : FEROCITY[i]) {
						state.hasRedOverlay |= bleeds() && story - hit >= 0.0F && story - hit < 0.04F;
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
			Models3D.stand(graphics, camera, state, x, 0.0F, z, facing, lean, pivot(true), reach(true));
		}
	}

	// ----- Rendering -----

	/** Draws the film at one moment into the given rectangle of the screen (GUI units), with its shaders or without. */
	abstract void show(GuiGraphicsExtractor graphics, Font font, Confetti confetti, SceneFrame frame, float t, int x0, int y0, int x1, int y1);

	@Override
	public final void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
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
		int x0 = fullscreen ? 0 : Math.round(frame.left);
		int y0 = fullscreen ? 0 : Math.round(frame.top);
		int x1 = fullscreen ? width : Math.round(frame.left + W * frame.scale);
		int y1 = fullscreen ? height : Math.round(frame.top + H * frame.scale);
		show(graphics, font, confetti, frame, t, x0, y0, x1, y1);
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
