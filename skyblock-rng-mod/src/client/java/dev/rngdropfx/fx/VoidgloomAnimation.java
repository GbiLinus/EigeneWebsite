package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * A Voidgloom Seraph drop as a short 3D film on an End island, with the real models of you and an
 * Enderman and a camera that keeps moving like in a fighting game's intro trailer. The camera sweeps
 * in over the island and its obsidian pillars, looks over your shoulder at the Seraph, circles the
 * fight while you break its Hits shield, and shakes when the Seraph throws you back. You leap at it;
 * in slow motion the camera swings around you in the air, then you come down on it and the Ferocity
 * hits devour it, cut after cut, until it explodes. The drop rises from the explosion. Ten seconds
 * in all.
 */
final class VoidgloomAnimation implements HudAnimation {
	private static final String[] PARTS = {"INTRO", "STANDOFF", "FIGHT", "LEAP", "FEROCITY", "EXPLODE", "REVEAL", "OUTRO"};
	private static final int INTRO = 0;
	private static final int STANDOFF = 1;
	private static final int FIGHT = 2;
	private static final int LEAP = 3;
	private static final int FEROCITY = 4;
	private static final int EXPLODE = 5;
	private static final int REVEAL = 6;

	// ----- The world, in blocks -----

	private static final float ISLAND = 11.0F;
	private static final float BOSS_X = 1.6F;
	private static final float PLAYER_HOME = -2.6F;
	private static final float PLAYER_CLOSE = -0.2F;
	private static final float PLAYER_KNOCKED = -3.4F;
	private static final float PLAYER_LANDED = 0.5F;
	/** Body middles above the feet: the models turn around these. */
	private static final float PLAYER_PIVOT = 0.9F;
	private static final float BOSS_PIVOT = 1.45F;
	private static final float BOSS_HEIGHT = 2.9F;
	/** Obsidian pillars around the island: angle (degrees), height. */
	private static final float[][] PILLARS = {{20.0F, 6.5F}, {80.0F, 9.0F}, {140.0F, 5.5F}, {200.0F, 8.0F}, {260.0F, 7.0F}, {320.0F, 9.5F}};
	private static final float PILLAR_RADIUS = 9.4F;
	private static final float PILLAR_HALF = 0.75F;

	// ----- The fight, in seconds after it starts -----

	private static final float DASH = 0.3F;
	/** Your swings; the first three break the Hits shield. */
	private static final float[] SWINGS = {0.32F, 0.56F, 0.8F, 1.1F, 1.34F, 1.58F};
	private static final int SHIELD_HITS = 3;
	private static final float SWING_LENGTH = 0.24F;
	private static final float SWING_IMPACT = 0.06F;
	/** How long the swing stops on the hit, so every hit lands with weight. */
	private static final float HITLAG = 0.05F;
	/** The Seraph strikes back and throws you away. */
	private static final float COUNTER = 1.74F;
	private static final float KNOCKED = 1.82F;
	private static final float KNOCK_LENGTH = 0.36F;

	/** The leap: crouch, jump, slow motion at the top, the strike on landing. */
	private static final float CROUCH = 0.15F;
	private static final float LAND = 0.92F;
	private static final float APEX = 3.4F;

	/** The Ferocity hits that devour the Seraph, in seconds after the Ferocity part starts. */
	private static final int PROCS = 10;
	private static final float PROC_START = 0.06F;
	private static final float PROC_EVERY = 0.085F;

	private static final int VOID = 0xAA00AA;
	private static final int VOID_LIGHT = 0xE070FF;
	private static final int SHIELD = 0xFF7AD9;
	private static final int FEROCITY_RED = 0xFF3B3B;
	private static final float LETTERBOX = 15.0F;

	/** Where someone is: feet, facing in the world and a lean forwards. */
	private record Actor(float x, float y, float z, float facing, float tilt) {
	}

	/** A piece of the Seraph after the explosion: a bit of its texture that flies through the world. */
	private record Chunk(int u, int v, float x, float y, float z, float vx, float vy, float vz, float spin) {
	}

	/** Something drawn in depth order: the far things first. */
	private record Piece(float depth, Runnable draw) {
	}

	private record Cue(float at, SoundEvent sound, float pitch, float volume) {
	}

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final List<Cue> cues = new ArrayList<>();
	private final List<Chunk> chunks = new ArrayList<>();
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;
	private int cuesPlayed;
	private boolean jackpot;
	private boolean explosionBurst;
	private boolean revealBurst;

	VoidgloomAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.VOIDGLOOM);
		this.clock = new SceneClock(PARTS, new float[] {0.5F, 1.2F, 2.2F, 1.0F, 1.0F, 0.9F, 2.7F, 0.5F}, REVEAL, 1.8F);
		buildCues();
		splitBoss();
	}

	private void cue(int part, float at, SoundEvent sound, float pitch, float volume) {
		cues.add(new Cue(clock.start(part) + at, sound, pitch, volume));
	}

	private void buildCues() {
		cue(INTRO, 0.0F, SoundEvents.PORTAL_AMBIENT, 0.5F, 0.5F);
		cue(INTRO, 0.05F, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 0.25F);
		cue(STANDOFF, 0.2F, SoundEvents.ENDERMAN_STARE, 0.8F, 0.45F);
		cue(FIGHT, 0.0F, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.5F);
		for (int i = 0; i < SWINGS.length; i++) {
			float hit = SWINGS[i] + SWING_IMPACT;
			cue(FIGHT, hit, SoundEvents.PLAYER_ATTACK_CRIT, 0.9F + 0.05F * i, 0.7F);
			if (i < SHIELD_HITS) {
				cue(FIGHT, hit, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F + 0.2F * i, 0.8F);
			} else {
				cue(FIGHT, hit, SoundEvents.ENDERMAN_HURT, 0.6F + 0.05F * i, 0.5F);
			}
		}
		cue(FIGHT, SWINGS[SHIELD_HITS - 1] + SWING_IMPACT, SoundEvents.GLASS_BREAK, 0.7F, 0.8F);
		cue(FIGHT, COUNTER, SoundEvents.ENDERMAN_SCREAM, 0.9F, 0.5F);
		cue(FIGHT, KNOCKED, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8F, 0.9F);
		cue(FIGHT, KNOCKED, SoundEvents.PLAYER_HURT, 1.0F, 0.6F);
		cue(LEAP, CROUCH, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 0.7F);
		cue(LEAP, 0.4F, SoundEvents.ENDER_DRAGON_FLAP, 0.6F, 0.5F);
		cue(LEAP, LAND, SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 1.0F);
		cue(LEAP, LAND, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.6F);
		for (int i = 0; i < PROCS; i++) {
			cue(FEROCITY, PROC_START + i * PROC_EVERY, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F + 0.08F * i, 0.55F);
			if (i % 3 == 1) {
				cue(FEROCITY, PROC_START + i * PROC_EVERY, SoundEvents.ENDERMAN_HURT, 0.7F + 0.05F * i, 0.4F);
			}
		}
		cue(EXPLODE, 0.0F, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.9F);
		cue(EXPLODE, 0.0F, SoundEvents.ENDERMAN_DEATH, 0.7F, 0.7F);
		cue(EXPLODE, 0.05F, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7F, 0.7F);
		cue(REVEAL, 0.0F, SoundEvents.TOTEM_USE, 1.1F, 0.4F);
		cues.sort((a, b) -> Float.compare(a.at(), b.at()));
	}

	/** Cuts the Enderman texture into the pieces it explodes into, placed on its body in the world. */
	private void splitBoss() {
		int seed = 0;
		float texel = BOSS_HEIGHT / 50.0F;
		// Head (front 8 × 8 at 8, 8), body (front 8 × 12 at 36, 20), arms and legs (2 × 30 at 58, 2).
		for (int i = 0; i < 4; i++) {
			for (int j = 0; j < 4; j++) {
				addChunk(8 + i * 2, 8 + j * 2, (-3.0F + i * 2) * texel, (49.0F - j * 2) * texel, seed++);
			}
		}
		for (int i = 0; i < 4; i++) {
			for (int j = 0; j < 6; j++) {
				addChunk(36 + i * 2, 20 + j * 2, (-3.0F + i * 2) * texel, (41.0F - j * 2) * texel, seed++);
			}
		}
		float[] limbSide = {-5.0F, 5.0F, -2.0F, 2.0F};
		float[] limbTop = {42.0F, 42.0F, 30.0F, 30.0F};
		for (int limb = 0; limb < 4; limb++) {
			for (int j = 0; j < 5; j++) {
				addChunk(58, 2 + j * 6, limbSide[limb] * texel, (limbTop[limb] - j * 6 - 3) * texel, seed++);
			}
		}
	}

	private void addChunk(int u, int v, float side, float height, int seed) {
		double angle = Math.PI * 2.0 * Shapes.hash(seed * 5 + 1);
		float out = 2.5F + 4.5F * Shapes.hash(seed * 5 + 2);
		float vx = (float) Math.cos(angle) * out;
		float vz = (float) Math.sin(angle) * out + side * 2.0F;
		float vy = 3.0F + 6.0F * Shapes.hash(seed * 5 + 3) + (height - 1.5F) * 1.2F;
		float spin = (Shapes.hash(seed * 5 + 4) - 0.5F) * 16.0F;
		chunks.add(new Chunk(u, v, BOSS_X + (Shapes.hash(seed * 5 + 6) - 0.5F) * 0.3F, height, side, vx, vy, vz, spin));
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.VOIDGLOOM;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		this.fallback = event.category().icon().copy();
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		boolean sound = RngConfig.get().sounds;
		while (cuesPlayed < cues.size() && t >= cues.get(cuesPlayed).at()) {
			Cue cue = cues.get(cuesPlayed++);
			// A skip jumps over the rest of the film: those sounds stay quiet.
			if (sound && t - cue.at() < 0.3F && clock.partAt(t) <= REVEAL) {
				SoundScheduler.playNow(minecraft, cue.sound(), cue.pitch(), cue.volume());
			}
		}
		if (!jackpot && clock.sinceReveal(t) >= 0.0F) {
			jackpot = true;
			if (sound && sounds != null && clock.partAt(t) == REVEAL) {
				sounds.playJackpot();
			}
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

	// ----- The schedule -----

	private float hitTime(int swing) {
		return clock.start(FIGHT) + SWINGS[swing] + SWING_IMPACT;
	}

	private float procTime(int proc) {
		return clock.start(FEROCITY) + PROC_START + proc * PROC_EVERY;
	}

	private int procsBy(float t) {
		int procs = 0;
		for (int i = 0; i < PROCS; i++) {
			if (t >= procTime(i)) {
				procs++;
			}
		}
		return procs;
	}

	private float sinceLastProc(float t) {
		float last = -100.0F;
		for (int i = 0; i < PROCS; i++) {
			if (t >= procTime(i)) {
				last = procTime(i);
			}
		}
		return t - last;
	}

	/** Hits Shield left: 1 whole, 0 broken. */
	private float shieldAt(float t) {
		int hits = 0;
		for (int i = 0; i < SHIELD_HITS; i++) {
			if (t >= hitTime(i)) {
				hits++;
			}
		}
		return 1.0F - hits / (float) SHIELD_HITS;
	}

	/** Health left: 1 full, 0 dead. */
	private float healthAt(float t) {
		float health = 1.0F;
		for (int i = SHIELD_HITS; i < SWINGS.length; i++) {
			if (t >= hitTime(i)) {
				health -= 0.14F;
			}
		}
		if (t >= clock.start(FEROCITY)) {
			health -= 0.1F;
		}
		return Math.max(0.0F, health * (1.0F - procsBy(t) / (float) PROCS));
	}

	/** The arm while it swings: wind up, stop on the hit for a moment, follow through. 0 when not swinging. */
	private static float swingProgress(float since) {
		if (since < 0.0F || since >= SWING_LENGTH) {
			return 0.0F;
		}
		if (since < SWING_IMPACT) {
			return 0.42F * since / SWING_IMPACT;
		}
		if (since < SWING_IMPACT + HITLAG) {
			return 0.42F;
		}
		return 0.42F + 0.58F * (since - SWING_IMPACT - HITLAG) / (SWING_LENGTH - SWING_IMPACT - HITLAG);
	}

	private static float easeInOut(float x) {
		x = FxMath.clamp01(x);
		return x * x * (3.0F - 2.0F * x);
	}

	/** Progress through the jump: normal speed at take-off and landing, slow motion at the top. */
	private static float leapWarp(float u) {
		u = FxMath.clamp01(u);
		float d = u - 0.5F;
		return 0.4F * u + 0.6F * (0.5F + 4.0F * d * d * d);
	}

	private float leapProgress(float t) {
		return leapWarp((clock.since(LEAP, t) - CROUCH) / (LAND - CROUCH));
	}

	private static float radians(float degrees) {
		return degrees * (float) Math.PI / 180.0F;
	}

	// ----- Where everyone is -----

	/** The Seraph, pushed back a little by every hit on its health. */
	private float bossX(float t) {
		float x = BOSS_X;
		for (int i = SHIELD_HITS; i < SWINGS.length; i++) {
			float since = t - hitTime(i);
			if (since >= 0.0F) {
				x += 0.12F * FxMath.easeOutCubic(FxMath.clamp01(since / 0.12F));
			}
		}
		return x;
	}

	private Actor player(float t, int part) {
		if (part <= STANDOFF) {
			return new Actor(PLAYER_HOME, 0.0F, 0.0F, Camera3D.facing(PLAYER_HOME, 0.0F, BOSS_X, 0.0F), 0.0F);
		}
		if (part == FIGHT) {
			float fight = clock.since(FIGHT, t);
			float x = PLAYER_HOME + (PLAYER_CLOSE - PLAYER_HOME) * easeInOut(fight / DASH);
			float y = 0.0F;
			float tilt = fight < DASH ? 0.25F * (float) Math.sin(Math.PI * fight / DASH) : 0.0F;
			float knock = (fight - KNOCKED) / KNOCK_LENGTH;
			if (knock >= 0.0F) {
				float u = FxMath.clamp01(knock);
				x = PLAYER_CLOSE + (PLAYER_KNOCKED - PLAYER_CLOSE) * FxMath.easeOutCubic(u);
				y = 1.1F * (float) Math.sin(Math.PI * u);
				tilt = -0.5F * (float) Math.sin(Math.PI * u);
			}
			return new Actor(x, y, 0.0F, Camera3D.facing(x, 0.0F, BOSS_X, 0.0F), tilt);
		}
		if (part == LEAP) {
			float leap = clock.since(LEAP, t);
			if (leap < CROUCH) {
				return new Actor(PLAYER_KNOCKED, 0.0F, 0.0F, Camera3D.facing(PLAYER_KNOCKED, 0.0F, BOSS_X, 0.0F), 0.0F);
			}
			float w = leapProgress(t);
			float x = PLAYER_KNOCKED + (PLAYER_LANDED - PLAYER_KNOCKED) * w;
			float y = APEX * (float) Math.sin(Math.PI * w);
			// Leaning ever further into the dive, upright again as the blade comes down.
			float tilt = leap >= LAND ? 0.15F : w * (1.0F - 0.6F * FxMath.clamp01((w - 0.8F) / 0.2F));
			return new Actor(x, leap >= LAND ? 0.0F : y, 0.0F, Camera3D.facing(x, 0.0F, BOSS_X, 0.0F), tilt);
		}
		return new Actor(PLAYER_LANDED, 0.0F, 0.0F, Camera3D.facing(PLAYER_LANDED, 0.0F, BOSS_X, 0.0F), 0.0F);
	}

	private Camera3D camera(float t, int part, Actor you) {
		Camera3D camera;
		float shake = 0.0F;
		if (part == INTRO) {
			// Swooping in over the island.
			float u = FxMath.easeOutCubic(clock.local(INTRO, t));
			camera = new Camera3D(0.0F, 1.0F, 0.0F, radians(-150.0F + 62.0F * u), radians(30.0F - 9.0F * u), 0.0F, 12.0F + 7.0F * u, 160.0F, 102.0F);
		} else if (part == STANDOFF) {
			// Over your shoulder, at the Seraph.
			float u = easeInOut(clock.local(STANDOFF, t));
			camera = new Camera3D(0.2F, 1.55F, 0.0F, radians(-74.0F + 26.0F * u), radians(9.0F), 0.0F, 26.0F + 9.0F * u, 176.0F, 96.0F);
		} else if (part == FIGHT) {
			// Circling the two of them.
			float fight = clock.since(FIGHT, t);
			float middle = (you.x() + bossX(t)) / 2.0F;
			float knock = easeInOut((fight - KNOCKED) / KNOCK_LENGTH);
			camera = new Camera3D(middle, 1.4F, 0.0F, radians(-28.0F + 118.0F * easeInOut(fight / 2.2F)), radians(14.0F - 4.0F * knock), 0.0F,
					34.0F - 6.0F * knock, 160.0F, 98.0F);
			for (int i = 0; i < SWINGS.length; i++) {
				float since = t - hitTime(i);
				if (since >= 0.0F && since < 0.16F) {
					shake = Math.max(shake, (i == SHIELD_HITS - 1 ? 3.0F : 1.6F) * (1.0F - since / 0.16F));
				}
			}
			float since = fight - KNOCKED;
			if (since >= 0.0F && since < 0.25F) {
				shake = Math.max(shake, 3.5F * (1.0F - since / 0.25F));
			}
		} else if (part == LEAP) {
			// Bullet time: while you hang in the air, the camera swings around you.
			float leap = clock.since(LEAP, t);
			float w = leap < CROUCH ? 0.0F : leapProgress(t);
			float swing = easeInOut((w - 0.2F) / 0.6F);
			float focusX = you.x() * 0.65F + BOSS_X * 0.35F;
			float focusY = 1.2F + you.y() * 0.5F;
			float punch = 5.0F * (float) Math.sin(Math.PI * w);
			camera = new Camera3D(focusX, focusY, 0.0F, radians(-62.0F + 100.0F * swing), radians(5.0F + 5.0F * (1.0F - swing)), radians(-4.0F * swing),
					30.0F + punch, 160.0F, 100.0F);
			float since = leap - LAND;
			if (since >= 0.0F) {
				shake = 5.0F * (1.0F - FxMath.clamp01(since / 0.2F));
			}
		} else if (part == FEROCITY) {
			// Close on the Seraph, spinning round it as it is torn apart.
			float spin = clock.since(FEROCITY, t) / clock.length(FEROCITY);
			camera = new Camera3D(bossX(t), 1.55F, 0.0F, radians(28.0F + 175.0F * spin), radians(12.0F), 0.09F * (float) Math.sin(spin * 9.0F),
					48.0F + 6.0F * spin, 160.0F, 94.0F);
			float since = sinceLastProc(t);
			if (since < 0.08F) {
				shake = 2.2F * (1.0F - since / 0.08F) + 0.8F * spin;
			}
		} else if (part == EXPLODE) {
			// Thrown back by the blast.
			float e = clock.since(EXPLODE, t);
			float u = FxMath.easeOutCubic(FxMath.clamp01(e / clock.length(EXPLODE)));
			camera = new Camera3D(bossX(t) - 0.6F * u, 1.5F - 0.3F * u, 0.0F, radians(203.0F + 30.0F * u), radians(12.0F + 10.0F * u), 0.0F,
					54.0F - 28.0F * u, 160.0F, 98.0F);
			shake = 6.0F * (1.0F - FxMath.clamp01(e / 0.6F));
		} else {
			float v = FxMath.easeOutCubic(FxMath.clamp01(clock.since(REVEAL, t) / clock.length(REVEAL)));
			camera = new Camera3D(PLAYER_LANDED, 1.0F, 0.0F, radians(-34.0F + 22.0F * v), radians(10.0F), 0.0F, 40.0F, 84.0F, 106.0F);
		}
		if (shake <= 0.0F) {
			return camera;
		}
		int frame = (int) (t * 60.0F);
		return camera.shaken(shake * (Shapes.hash(frame) - 0.5F) * 2.0F, shake * (Shapes.hash(frame + 9) - 0.5F) * 2.0F);
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		RngConfig config = RngConfig.get();
		float cover = clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		frame.drawBackdrop(graphics, cover, VOID);
		Minecraft minecraft = Minecraft.getInstance();
		int part = clock.partAt(t);
		Actor you = player(t, part);
		Camera3D camera = camera(t, part, you);

		frame.push(graphics);
		frame.clip(graphics);
		drawSky(graphics, camera, t, cover);
		drawIsland(graphics, camera, cover);
		if (part >= REVEAL) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
					FxMath.argb(0.5F * FxMath.clamp01(clock.sinceReveal(t) / 0.5F) * cover, 0x05020A));
		}

		// Pillars, you and the Seraph, the far ones first.
		List<Piece> pieces = new ArrayList<>();
		for (float[] pillar : PILLARS) {
			float px = (float) Math.cos(radians(pillar[0])) * PILLAR_RADIUS;
			float pz = (float) Math.sin(radians(pillar[0])) * PILLAR_RADIUS;
			float depth = camera.depth(px, pillar[1] / 2.0F, pz);
			// A pillar between the camera and the fight fades away, as a film set would move it.
			float clear = cover * (1.0F - FxMath.clamp01((depth - 1.0F) / 3.0F));
			if (clear > 0.03F) {
				pieces.add(new Piece(depth, () -> drawPillar(graphics, camera, px, pz, pillar[1], t, clear)));
			}
		}
		if (part < EXPLODE) {
			float bx = bossX(t);
			camera.disc(graphics, bx, 0.02F, 0.0F, 0.55F, 18, FxMath.argb(0.45F * cover, 0x000000));
			pieces.add(new Piece(camera.depth(bx, 1.4F, 0.0F), () -> drawBoss(graphics, frame, camera, minecraft, t, part, you, cover)));
		}
		float shadow = 1.0F - FxMath.clamp01(you.y() / 3.0F);
		camera.disc(graphics, you.x(), 0.02F, you.z(), 0.4F * (0.5F + 0.5F * shadow), 16, FxMath.argb(0.45F * shadow * cover, 0x000000));
		pieces.add(new Piece(camera.depth(you.x(), you.y() + 1.0F, you.z()), () -> drawPlayer(graphics, frame, camera, minecraft, t, part, you)));
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : pieces) {
			piece.draw().run();
		}

		drawEffects(graphics, font, camera, t, part, you, cover, config, confetti, frame);
		if (part >= REVEAL) {
			drawReveal(graphics, font, camera, t, cover, config, confetti, frame, width);
		}
		drawLetterbox(graphics, t, part, cover);
		if (part == FEROCITY || (part == EXPLODE && clock.since(EXPLODE, t) < 0.5F)) {
			drawFerocityLabel(graphics, font, t, cover, part);
		}
		if (config.screenFlash) {
			drawFlashes(graphics, t, part, cover);
		}
		frame.unclip(graphics);
		frame.pop(graphics);

		if (!preview && part < PARTS.length - 1) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	/** Draws a model standing at a world point, turned and sized as the camera sees it. */
	private static void model(GuiGraphicsExtractor graphics, SceneFrame frame, Camera3D camera, HumanoidRenderState state, Actor actor, float pivot,
			float reach) {
		if (state == null) {
			return;
		}
		float[] p = new float[3];
		camera.project(actor.x(), actor.y() + pivot, actor.z(), p);
		Models3D.draw(graphics, state, frame.screenX(p[0]), frame.screenY(p[1]), camera.zoom * p[2] * frame.scale,
				camera.modelRotation(actor.facing(), actor.tilt()), pivot, reach);
	}

	private static void mainArmPose(HumanoidRenderState state, HumanoidModel.ArmPose pose) {
		if (state.mainArm == HumanoidArm.LEFT) {
			state.leftArmPose = pose;
		} else {
			state.rightArmPose = pose;
		}
	}

	private void drawPlayer(GuiGraphicsExtractor graphics, SceneFrame frame, Camera3D camera, Minecraft minecraft, float t, int part, Actor you) {
		HumanoidRenderState state = Models3D.player(minecraft);
		if (state == null) {
			return;
		}
		state.ageInTicks = t * 20.0F;
		Actor shown = you;
		if (part == FIGHT) {
			float fight = clock.since(FIGHT, t);
			if (fight < DASH) {
				state.walkAnimationSpeed = 1.0F;
				state.walkAnimationPos = fight * 28.0F;
			}
			for (float swing : SWINGS) {
				float progress = swingProgress(fight - swing);
				if (progress > 0.0F) {
					state.attackTime = progress;
				}
			}
			float since = fight - KNOCKED;
			state.hasRedOverlay = since >= 0.0F && since < 0.18F;
		} else if (part == LEAP) {
			float leap = clock.since(LEAP, t);
			if (leap < CROUCH) {
				state.isCrouching = true;
			} else if (leap < LAND - 0.12F) {
				mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
			} else {
				state.attackTime = 0.15F + 0.4F * FxMath.clamp01((leap - (LAND - 0.12F)) / 0.12F);
			}
		} else if (part == FEROCITY) {
			// A flurry: one quick swing with every Ferocity hit.
			float since = sinceLastProc(t);
			state.attackTime = since < PROC_EVERY ? 0.15F + 0.75F * since / PROC_EVERY : 0.0F;
		} else if (part >= REVEAL) {
			// Facing the camera, the blade held high.
			shown = new Actor(you.x(), you.y(), you.z(), camera.yaw + (float) Math.PI + 0.5F, 0.0F);
			mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
		}
		model(graphics, frame, camera, state, shown, PLAYER_PIVOT, 2.2F);
	}

	private void drawBoss(GuiGraphicsExtractor graphics, SceneFrame frame, Camera3D camera, Minecraft minecraft, float t, int part, Actor you,
			float alpha) {
		EndermanRenderState state = Models3D.enderman(minecraft);
		float bx = bossX(t);
		Actor boss = new Actor(bx, 0.0F, 0.0F, Camera3D.facing(bx, 0.0F, you.x(), you.z()), 0.0F);
		if (state != null) {
			state.ageInTicks = t * 20.0F;
			state.isCreepy = part >= FIGHT && t >= hitTime(SHIELD_HITS - 1) || part == STANDOFF && clock.since(STANDOFF, t) > 0.5F;
			if (part == FIGHT) {
				float fight = clock.since(FIGHT, t);
				for (int i = SHIELD_HITS; i < SWINGS.length; i++) {
					float since = t - hitTime(i);
					state.hasRedOverlay |= since >= 0.0F && since < 0.16F;
				}
				if (fight >= COUNTER) {
					state.attackTime = FxMath.clamp01((fight - COUNTER) / 0.3F);
				}
			} else if (part == LEAP) {
				// Looking up at you in the air.
				state.xRot = -35.0F * (float) Math.sin(Math.PI * leapProgress(t));
				state.hasRedOverlay = clock.since(LEAP, t) >= LAND;
			} else if (part == FEROCITY) {
				float r = clock.since(FEROCITY, t);
				state.hasRedOverlay = sinceLastProc(t) < 0.045F || r < 0.08F;
				// The death tilt starts at 1: the renderer takes a square root of (deathTime - 1).
				state.deathTime = r < 0.12F ? 0.0F : 1.0F + 2.2F * FxMath.clamp01((r - 0.12F) / (clock.length(FEROCITY) - 0.12F));
				state.xRot = -20.0F;
				int seed = (int) (t * 60.0F);
				float jitter = 0.05F + 0.06F * r;
				boss = new Actor(bx + (Shapes.hash(seed) - 0.5F) * jitter, 0.0F, (Shapes.hash(seed + 3) - 0.5F) * jitter, boss.facing(), 0.0F);
			}
			model(graphics, frame, camera, state, boss, BOSS_PIVOT, 2.6F);
		}
		if (part <= LEAP) {
			drawShield(graphics, camera, t, bx, alpha);
		}
	}

	// ----- The world -----

	/** The void of the End: a dark sky with stars that turn with the camera, and a glow low down. */
	private static void drawSky(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		float horizon = SceneFrame.HEIGHT / 2.0F - camera.pitch * 210.0F;
		graphics.fillGradient(0, 0, w, h, FxMath.argb(alpha, 0x040209), FxMath.argb(alpha, 0x1E0C36));
		Shapes.softDisc(graphics, 160.0F, horizon + 30.0F, 150.0F, FxMath.argb(0.05F * alpha, VOID), 4);
		for (int i = 0; i < 110; i++) {
			double azimuth = Math.PI * 2.0 * Shapes.hash(i * 3 + 1);
			float elevation = -0.15F + 1.1F * Shapes.hash(i * 3 + 2);
			double delta = Math.atan2(Math.sin(azimuth - camera.yaw), -Math.cos(azimuth - camera.yaw));
			float x = 160.0F + (float) delta * 190.0F;
			float y = horizon - elevation * 210.0F;
			if (x < -2.0F || x > SceneFrame.WIDTH + 2.0F || y < -2.0F || y > SceneFrame.HEIGHT + 2.0F) {
				continue;
			}
			float twinkle = 0.35F + 0.65F * (0.5F + 0.5F * (float) Math.sin(t * (1.0F + Shapes.hash(i) * 2.0F) + i));
			int color = i % 6 == 0 ? VOID_LIGHT : 0xFFFFFF;
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(0.75F * twinkle * alpha, color));
		}
	}

	/** The End island: a disc of end stone with a rim of rock under it and the block grid on top. */
	private static void drawIsland(GuiGraphicsExtractor graphics, Camera3D camera, float alpha) {
		int segments = 40;
		float[] p = new float[3];
		// The rock under the rim, narrowing to a point far below.
		float[] tip = new float[3];
		camera.project(0.0F, -6.5F, 0.0F, tip);
		float[] a = new float[3];
		float[] b = new float[3];
		for (int i = 0; i < segments; i++) {
			double a1 = Math.PI * 2.0 * i / segments;
			double a2 = Math.PI * 2.0 * (i + 1) / segments;
			float x1 = (float) Math.cos(a1) * ISLAND;
			float z1 = (float) Math.sin(a1) * ISLAND;
			float x2 = (float) Math.cos(a2) * ISLAND;
			float z2 = (float) Math.sin(a2) * ISLAND;
			double middle = (a1 + a2) / 2.0;
			float nx = (float) Math.cos(middle);
			float nz = (float) Math.sin(middle);
			if (!camera.facesCamera(nx, 0.0F, nz)) {
				continue;
			}
			camera.project(x1 * 0.92F, -1.3F, z1 * 0.92F, a);
			camera.project(x2 * 0.92F, -1.3F, z2 * 0.92F, b);
			Camera3D.fillPolygon(graphics, new float[] {a[0], b[0], tip[0]}, new float[] {a[1], b[1], tip[1]}, 3,
					Camera3D.shaded(0x2A2620, 0.6F + 0.3F * Math.max(0.0F, -nx * 0.4F + nz * 0.5F), alpha));
			camera.face(graphics, new float[][] {{x1, 0.0F, z1}, {x2, 0.0F, z2}, {x2 * 0.92F, -1.3F, z2 * 0.92F}, {x1 * 0.92F, -1.3F, z1 * 0.92F}},
					Camera3D.shaded(0x5C5840, Camera3D.light(nx, 0.0F, nz), alpha));
		}
		// The top.
		float[] xs = new float[segments];
		float[] ys = new float[segments];
		for (int i = 0; i < segments; i++) {
			double angle = Math.PI * 2.0 * i / segments;
			camera.project((float) Math.cos(angle) * ISLAND, 0.0F, (float) Math.sin(angle) * ISLAND, p);
			xs[i] = p[0];
			ys[i] = p[1];
		}
		Camera3D.fillPolygon(graphics, xs, ys, segments, Camera3D.shaded(0x9C9A68, 0.82F, alpha));
		// The block grid, every two blocks.
		int grid = FxMath.argb(0.22F * alpha, 0x3A3626);
		for (int k = -10; k <= 10; k += 2) {
			float half = (float) Math.sqrt(Math.max(0.0F, ISLAND * ISLAND - k * k)) - 0.3F;
			if (half <= 0.5F) {
				continue;
			}
			camera.line(graphics, k, 0.01F, -half, k, 0.01F, half, 0.5F, grid);
			camera.line(graphics, -half, 0.01F, k, half, 0.01F, k, 0.5F, grid);
		}
		// The rim catches the light.
		for (int i = 0; i < segments; i++) {
			int j = (i + 1) % segments;
			double middle = Math.PI * 2.0 * (i + 0.5) / segments;
			if (camera.facesCamera((float) Math.cos(middle), 0.0F, (float) Math.sin(middle))) {
				Sprites.bar(graphics, xs[i], ys[i], xs[j], ys[j], 0.8F, FxMath.argb(0.6F * alpha, 0xB8B088));
			}
		}
	}

	/** An obsidian pillar with an End crystal glowing on top. */
	private static void drawPillar(GuiGraphicsExtractor graphics, Camera3D camera, float x, float z, float height, float t, float alpha) {
		camera.box(graphics, x - PILLAR_HALF, -0.5F, z - PILLAR_HALF, x + PILLAR_HALF, height, z + PILLAR_HALF, 0x2A1C42, 0x170E26, alpha);
		float[] p = new float[3];
		float bob = 0.15F * (float) Math.sin(t * 2.0F + x);
		camera.project(x, height + 1.0F + bob, z, p);
		float size = camera.zoom * p[2] * 0.45F;
		if (size < 0.6F) {
			return;
		}
		Shapes.softDisc(graphics, p[0], p[1], size * 2.6F, FxMath.argb(0.1F * alpha, 0xFF7AD9), 2);
		graphics.pose().pushMatrix();
		graphics.pose().translate(p[0], p[1]);
		graphics.pose().rotate(t * 1.6F + x);
		float r = size;
		Sprites.quad(graphics, 0.0F, -r, r * 0.8F, 0.0F, 0.0F, r, -r * 0.8F, 0.0F, FxMath.argb(0.85F * alpha, 0xD85AC8));
		Sprites.quad(graphics, 0.0F, -r * 0.55F, r * 0.45F, 0.0F, 0.0F, r * 0.55F, -r * 0.45F, 0.0F, FxMath.argb(alpha, 0xFFD8F4));
		graphics.pose().popMatrix();
	}

	/** The Hits shield: a pink bubble that flashes on every hit and shatters with the third. */
	private void drawShield(GuiGraphicsExtractor graphics, Camera3D camera, float t, float bx, float alpha) {
		float[] p = new float[3];
		camera.project(bx, BOSS_PIVOT, 0.0F, p);
		float rx = 0.95F * camera.zoom * p[2];
		float ry = 1.75F * camera.zoom * p[2];
		float broken = t - hitTime(SHIELD_HITS - 1);
		if (broken < 0.0F) {
			float flash = 0.0F;
			for (int i = 0; i < SHIELD_HITS; i++) {
				float since = t - hitTime(i);
				if (since >= 0.0F && since < 0.2F) {
					flash = Math.max(flash, 1.0F - since / 0.2F);
				}
			}
			float pulse = 0.8F + 0.2F * (float) Math.sin(t * 5.0F);
			for (int i = 0; i < 48; i++) {
				double angle = Math.PI * 2.0 * i / 48.0 + t * 0.6;
				float px = p[0] + (float) Math.cos(angle) * rx;
				float py = p[1] + (float) Math.sin(angle) * ry;
				Shapes.disc(graphics, px, py, (1.0F + flash) * Math.max(0.6F, p[2]),
						FxMath.argb(alpha * (0.45F * pulse + 0.55F * flash), FxMath.mix(SHIELD, 0xFFFFFF, flash)));
			}
			graphics.pose().pushMatrix();
			graphics.pose().translate(p[0], p[1]);
			graphics.pose().scale(rx / ry, 1.0F);
			Shapes.softDisc(graphics, 0.0F, 0.0F, ry, FxMath.argb((0.06F + 0.15F * flash) * alpha, SHIELD), 3);
			graphics.pose().popMatrix();
		} else if (broken < 0.8F) {
			// The shards fly apart in the world and fall.
			float f = broken / 0.8F;
			float[] q = new float[3];
			for (int i = 0; i < 34; i++) {
				double yaw = Math.PI * 2.0 * Shapes.hash(i * 3 + 700);
				float up = (Shapes.hash(i * 3 + 701) - 0.4F) * 2.0F;
				float out = (1.0F + 3.5F * FxMath.easeOutCubic(f)) * (0.6F + 0.4F * Shapes.hash(i * 3 + 702));
				camera.project(bx + (float) Math.cos(yaw) * out, BOSS_PIVOT + up * out * 0.8F - 2.5F * f * f, (float) Math.sin(yaw) * out, q);
				float s = 2.2F * q[2];
				Sprites.triangle(graphics, q[0], q[1] - s, q[0] + s, q[1] + s * 0.7F, q[0] - s * 0.7F, q[1] + s * 0.5F,
						FxMath.argb(alpha * (1.0F - f), 0xFF9CE4));
			}
		}
	}

	// ----- Hits, Ferocity and the explosion -----

	private void drawEffects(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, int part, Actor you, float alpha, RngConfig config,
			Confetti confetti, SceneFrame frame) {
		float bx = bossX(t);
		float[] p = new float[3];
		if (part == STANDOFF || part == FIGHT || part == LEAP) {
			drawNameplate(graphics, font, camera, t, bx, alpha);
		}
		if (part == FIGHT) {
			for (int i = 0; i < SWINGS.length; i++) {
				float since = t - hitTime(i);
				camera.project(bx - 0.5F, 1.55F + (Shapes.hash(i * 5 + 2) - 0.5F) * 0.5F, (Shapes.hash(i * 5 + 1) - 0.5F) * 0.4F, p);
				hitSpark(graphics, p[0], p[1], since, (i < SHIELD_HITS ? 9.0F : 12.0F) * p[2], i < SHIELD_HITS ? SHIELD : 0xFFB13B, alpha, i);
				if (since >= 0.0F && since < 0.8F) {
					camera.project(bx + 0.4F, 2.4F + since * 0.7F, 0.6F + (Shapes.hash(i * 17 + 4) - 0.5F) * 0.8F, p);
					long value = 600_000L + (long) (Shapes.hash(i * 17 + 3) * 2_400_000L);
					critNumber(graphics, font, "✧" + String.format(Locale.ROOT, "%,d", value) + "✧", p[0], p[1], since, 0.62F, t, alpha, false);
				}
			}
			float since = clock.since(FIGHT, t) - KNOCKED;
			camera.project(you.x() + 0.2F, you.y() + 1.3F, you.z(), p);
			hitSpark(graphics, p[0], p[1], since, 14.0F * p[2], FEROCITY_RED, alpha, 40);
		}
		if (part == LEAP) {
			float leap = clock.since(LEAP, t);
			if (leap >= CROUCH && leap < LAND) {
				// Wind lines along your dive.
				float w = leapProgress(t);
				for (int i = 0; i < 6; i++) {
					float w2 = Math.max(0.0F, w - 0.15F - i * 0.06F);
					float x2 = PLAYER_KNOCKED + (PLAYER_LANDED - PLAYER_KNOCKED) * w2;
					float y2 = APEX * (float) Math.sin(Math.PI * w2) + 0.6F + (Shapes.hash(i + 80) - 0.5F) * 1.2F;
					camera.line(graphics, x2, y2, (Shapes.hash(i + 90) - 0.5F) * 0.8F, you.x(), you.y() + 0.9F, 0.0F, 0.5F,
							FxMath.argb(0.4F * alpha * (1.0F - i / 6.0F), 0xFFFFFF));
				}
			}
			camera.project(bx - 0.4F, 2.0F, 0.0F, p);
			hitSpark(graphics, p[0], p[1], leap - LAND, 24.0F * p[2], 0xFFE95A, alpha, 60);
		}
		if (part == FEROCITY) {
			drawFerocity(graphics, font, camera, t, bx, alpha);
		}
		if (part == EXPLODE) {
			if (!explosionBurst && config.confetti) {
				explosionBurst = true;
				camera.project(bx, BOSS_PIVOT, 0.0F, p);
				confetti.burst(frame.screenX(p[0]), frame.screenY(p[1]), 120, new int[] {VOID, VOID_LIGHT, 0xFFFFFF, 0x2BD4C4}, 1.2F);
			}
			drawExplosion(graphics, camera, clock.since(EXPLODE, t), bx, alpha);
		}
		if (part >= EXPLODE) {
			drawDebris(graphics, camera, t, alpha);
		}
	}

	/** The name, health bar and Hits over the Seraph's head, as in the game. */
	private void drawNameplate(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float bx, float alpha) {
		float[] p = new float[3];
		camera.project(bx, BOSS_HEIGHT + 0.45F, 0.0F, p);
		float scale = Math.max(0.55F, Math.min(1.0F, 0.75F * p[2] * camera.zoom / 34.0F));
		float y = p[1] - 16.0F * scale;
		SceneReveal.centered(graphics, font, "☠ Voidgloom Seraph", p[0], y, scale, FxMath.argb(alpha, 0xFF5555), true);
		float shield = shieldAt(t);
		float health = healthAt(t);
		float half = 28.0F * scale;
		int left = Math.round(p[0] - half);
		int right = Math.round(p[0] + half);
		int top = Math.round(y + 10.0F * scale);
		int length = right - left;
		graphics.fill(left - 1, top - 1, right + 1, top + 3, FxMath.argb(alpha, 0x000000));
		graphics.fill(left, top, right, top + 2, FxMath.argb(alpha, 0x3A0A0A));
		graphics.fill(left, top, left + Math.round(length * health), top + 2, FxMath.argb(alpha, FxMath.mix(0xFF5555, 0x55FF55, health)));
		if (shield > 0.0F) {
			graphics.fill(left, top, left + Math.round(length * shield), top + 2, FxMath.argb(alpha, SHIELD));
			String hits = Component.translatable("rngdropfx.voidgloom.hits", Math.round(shield * SHIELD_HITS)).getString();
			SceneReveal.centered(graphics, font, hits, p[0], top + 4.0F, 0.55F * scale / 0.75F, FxMath.argb(alpha, 0xFF9CE4), true);
		}
	}

	/** Ten Ferocity hits tear through the Seraph from every side: red cuts across it, cracks of light, numbers. */
	private void drawFerocity(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float bx, float alpha) {
		float[] a = new float[3];
		float[] b = new float[3];
		float[] p = new float[3];
		float r = clock.since(FEROCITY, t);
		// Cracks of light spread over its body as it comes apart.
		float cracks = FxMath.clamp01((r - 0.25F) / 0.7F);
		if (cracks > 0.0F) {
			camera.project(bx, BOSS_PIVOT, 0.0F, p);
			float unit = camera.zoom * p[2];
			for (int i = 0; i < 12; i++) {
				float grow = FxMath.clamp01(cracks * 1.8F - i * 0.08F);
				if (grow <= 0.0F) {
					continue;
				}
				double angle = Math.PI * 2.0 * Shapes.hash(i * 11 + 3);
				float length = (0.25F + 0.45F * Shapes.hash(i * 11 + 4)) * unit * grow;
				float sx = p[0] + (Shapes.hash(i * 11 + 5) - 0.5F) * 0.5F * unit;
				float sy = p[1] + (Shapes.hash(i * 11 + 6) - 0.5F) * 1.6F * unit;
				Sprites.bar(graphics, sx, sy, sx + (float) Math.cos(angle) * length, sy + (float) Math.sin(angle) * length, 1.2F,
						FxMath.argb(alpha * 0.9F, FxMath.mix(VOID_LIGHT, 0xFFFFFF, cracks)));
			}
			Shapes.softDisc(graphics, p[0], p[1], unit * (0.6F + cracks), FxMath.argb(0.12F * cracks * alpha, 0xFFFFFF), 2);
		}
		for (int i = 0; i < PROCS; i++) {
			float since = t - procTime(i);
			if (since < 0.0F) {
				continue;
			}
			if (since < 0.26F) {
				// A cut through the body at its own angle in the world, so it turns with the camera.
				double yaw = Math.PI * 2.0 * Shapes.hash(i * 13 + 17);
				float rise = (Shapes.hash(i * 13 + 18) - 0.5F) * 1.6F;
				float cx = bx + (Shapes.hash(i * 13 + 19) - 0.5F) * 0.4F;
				float cy = 0.7F + 1.6F * Shapes.hash(i * 13 + 20);
				float dx = (float) Math.cos(yaw) * 2.6F;
				float dz = (float) Math.sin(yaw) * 2.6F;
				float grow = FxMath.clamp01(since / 0.05F);
				float fade = 1.0F - FxMath.clamp01((since - 0.08F) / 0.18F);
				camera.project(cx - dx, cy - rise, -dz, a);
				camera.project(cx - dx + 2.0F * dx * grow, cy - rise + 2.0F * rise * grow, -dz + 2.0F * dz * grow, b);
				Sprites.bar(graphics, a[0], a[1], b[0], b[1], 7.0F, FxMath.argb(alpha * fade * 0.28F, FEROCITY_RED));
				Sprites.bar(graphics, a[0], a[1], b[0], b[1], 2.6F, FxMath.argb(alpha * fade, FEROCITY_RED));
				Sprites.bar(graphics, a[0], a[1], b[0], b[1], 0.9F, FxMath.argb(alpha * fade, 0xFFFFFF));
				camera.project(cx, cy, 0.0F, p);
				hitSpark(graphics, p[0], p[1], since, 12.0F * p[2], FEROCITY_RED, alpha, i + 20);
			}
			if (since < 0.62F) {
				// The numbers stack up in two columns beside it.
				float side = i % 2 == 0 ? -1.0F : 1.0F;
				float tx = 160.0F + side * 92.0F;
				float ty = 36.0F + (i / 2) * 15.0F - since * 6.0F;
				long value = 900_000L + (long) (Shapes.hash(i * 17 + 30) * 3_600_000L);
				critNumber(graphics, font, String.format(Locale.ROOT, "%,d", value), tx, ty, since, 0.8F, t, alpha, true);
			}
		}
	}

	private void drawFerocityLabel(GuiGraphicsExtractor graphics, Font font, float t, float alpha, int part) {
		int procs = procsBy(t);
		if (procs == 0) {
			return;
		}
		String text = "⫽ " + Component.translatable("rngdropfx.voidgloom.ferocity").getString() + " ×" + procs;
		float pop = 1.0F + 0.25F * (1.0F - FxMath.clamp01(sinceLastProc(t) / 0.1F));
		float scale = 1.3F * pop;
		float fade = part == EXPLODE ? 1.0F - FxMath.clamp01((clock.since(EXPLODE, t) - 0.3F) / 0.2F) : 1.0F;
		float width = DropAnimation.textWidth(font, text, true) * scale;
		DropAnimation.drawChars(graphics, font, text, 160.0F - width / 2.0F, LETTERBOX + 5.0F, scale, true, alpha * fade, 0.6F, t,
				(index, center) -> FxMath.mix(FEROCITY_RED, 0xFFFFFF, 0.25F * (0.5F + 0.5F * (float) Math.sin(t * 20.0F + index))));
	}

	/** The explosion: a flash, a ball of void fire, shockwaves over the island, pearls and sparks. */
	private static void drawExplosion(GuiGraphicsExtractor graphics, Camera3D camera, float e, float bx, float alpha) {
		float[] p = new float[3];
		camera.project(bx, BOSS_PIVOT, 0.0F, p);
		float unit = camera.zoom * p[2];
		float core = 1.0F - FxMath.clamp01(e / 0.55F);
		if (core > 0.0F) {
			Shapes.softDisc(graphics, p[0], p[1], unit * (0.6F + 2.2F * (1.0F - core)), FxMath.argb(0.45F * core * alpha, VOID_LIGHT), 2);
			Shapes.softDisc(graphics, p[0], p[1], unit * (0.4F + 1.2F * (1.0F - core)), FxMath.argb(0.5F * core * alpha, 0xFFFFFF), 2);
			Shapes.disc(graphics, p[0], p[1], unit * 0.5F * core + 1.0F, FxMath.argb(core * alpha, 0xFFFFFF));
		}
		// Shockwaves along the ground, in the world, so they lie flat on the island.
		float[] q = new float[3];
		for (int wave = 0; wave < 2; wave++) {
			float f = (e - wave * 0.12F) / 0.7F;
			if (f < 0.0F || f > 1.0F) {
				continue;
			}
			float radius = (1.0F + 7.0F * FxMath.easeOutCubic(f)) * (wave == 0 ? 1.0F : 0.75F);
			int color = wave == 0 ? 0xFFFFFF : VOID_LIGHT;
			for (int i = 0; i < 72; i++) {
				double angle = Math.PI * 2.0 * i / 72.0;
				camera.project(bx + (float) Math.cos(angle) * radius, 0.05F, (float) Math.sin(angle) * radius, q);
				Shapes.disc(graphics, q[0], q[1], (1.8F * (1.0F - f) + 0.5F) * q[2], FxMath.argb(alpha * (1.0F - f), color));
			}
		}
		// Ender pearls and portal sparks thrown out in every direction.
		float fade = 1.0F - FxMath.clamp01(e / 0.9F);
		for (int i = 0; i < 44; i++) {
			double yaw = Math.PI * 2.0 * Shapes.hash(i * 5 + 600);
			float up = (Shapes.hash(i * 5 + 601) - 0.3F) * 1.6F;
			float power = 3.0F + 7.0F * Shapes.hash(i * 5 + 602);
			float x = bx + (float) Math.cos(yaw) * power * e;
			float y = BOSS_PIVOT + up * power * e - 6.0F * e * e;
			float z = (float) Math.sin(yaw) * power * e;
			if (y < 0.0F) {
				continue;
			}
			camera.project(x, y, z, q);
			if (i % 4 == 0) {
				Shapes.disc(graphics, q[0], q[1], 2.4F * q[2], FxMath.argb(alpha * fade, 0x0F5C55));
				Shapes.disc(graphics, q[0] - 0.4F, q[1] - 0.4F, 1.5F * q[2], FxMath.argb(alpha * fade, 0x2BD4C4));
			} else {
				Shapes.disc(graphics, q[0], q[1], 0.8F * q[2], FxMath.argb(alpha * fade, i % 2 == 0 ? VOID_LIGHT : 0xFFFFFF));
			}
		}
	}

	/** The pieces of the Seraph fly through the world, spin, land on the island and fade. */
	private void drawDebris(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float since = clock.since(EXPLODE, t);
		float fade = 1.0F - FxMath.clamp01((clock.sinceReveal(t) - 1.0F) / 1.2F);
		if (since < 0.0F || fade <= 0.0F) {
			return;
		}
		float gravity = 16.0F;
		float texel = BOSS_HEIGHT / 50.0F;
		float[] p = new float[3];
		for (Chunk chunk : chunks) {
			float land = (chunk.vy() + (float) Math.sqrt(chunk.vy() * chunk.vy() + 2.0F * gravity * chunk.y())) / gravity;
			float flight = Math.min(since, land);
			float x = chunk.x() + chunk.vx() * flight * 0.6F;
			float y = Math.max(0.05F, chunk.y() + chunk.vy() * flight - 0.5F * gravity * flight * flight);
			float z = chunk.z() + chunk.vz() * flight * 0.6F;
			camera.project(x, y, z, p);
			float size = 2.6F * texel * camera.zoom * p[2];
			graphics.pose().pushMatrix();
			graphics.pose().translate(p[0], p[1]);
			graphics.pose().rotate(chunk.spin() * flight);
			graphics.pose().scale(size / 2.0F, size / 2.0F);
			Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, chunk.u(), chunk.v(), 2, 2, -1.0F, -1.0F, Sprites.tint(alpha * fade, 1.0F));
			graphics.pose().popMatrix();
		}
	}

	// ----- The reveal, the frame and the flashes -----

	private void drawReveal(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float alpha, RngConfig config, Confetti confetti,
			SceneFrame frame, int width) {
		float since = clock.sinceReveal(t);
		float visible = clock.revealVisibility(t) * alpha;
		if (!revealBurst && config.confetti) {
			revealBurst = true;
			int[] palette = {VOID, VOID_LIGHT, 0xFFFFFF, 0xFFD700};
			confetti.burst(frame.screenX(214.0F), frame.screenY(60.0F), 130, palette, 1.3F);
			confetti.rain(width, 60, palette);
		}
		// The drop rises from where the Seraph exploded.
		float[] p = new float[3];
		camera.project(BOSS_X, BOSS_PIVOT, 0.0F, p);
		float rise = FxMath.easeOutCubic(FxMath.clamp01(since / 0.6F));
		float itemX = p[0] + (214.0F - p[0]) * rise;
		float itemY = p[1] + (60.0F - p[1]) * rise;
		SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, since, itemX, itemY, 38.0F, 214.0F, 92.0F, visible, VOID_LIGHT,
				"Voidgloom Seraph", true, config.lightRays);
	}

	/** Black bars over and under the picture while the film runs; they slide away for the reveal. */
	private void drawLetterbox(GuiGraphicsExtractor graphics, float t, int part, float alpha) {
		float open = part >= REVEAL ? FxMath.easeOutCubic(FxMath.clamp01(clock.since(REVEAL, t) / 0.45F)) : 0.0F;
		int bar = Math.round(LETTERBOX * (1.0F - open));
		if (bar <= 0) {
			return;
		}
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		graphics.fill(0, 0, w, bar, FxMath.argb(alpha, 0x000000));
		graphics.fill(0, h - bar, w, h, FxMath.argb(alpha, 0x000000));
	}

	/** White over the hard cuts and the big hits. */
	private void drawFlashes(GuiGraphicsExtractor graphics, float t, int part, float alpha) {
		float flash = 0.0F;
		int color = 0xFFFFFF;
		if (part == STANDOFF) {
			flash = 0.5F * (1.0F - FxMath.clamp01(clock.since(STANDOFF, t) / 0.15F));
		} else if (part == LEAP) {
			float since = clock.since(LEAP, t) - LAND;
			if (since >= 0.0F) {
				flash = 0.85F * (1.0F - FxMath.clamp01(since / 0.12F));
			}
		} else if (part == FEROCITY) {
			flash = 0.4F * (1.0F - FxMath.clamp01(clock.since(FEROCITY, t) / 0.1F));
			float since = sinceLastProc(t);
			if (since < 0.05F) {
				flash = Math.max(flash, 0.18F * (1.0F - since / 0.05F));
				color = FEROCITY_RED;
			}
		} else if (part == EXPLODE) {
			float e = clock.since(EXPLODE, t);
			flash = 0.9F * (1.0F - FxMath.clamp01(e / 0.35F));
			color = FxMath.mix(0xFFFFFF, VOID_LIGHT, FxMath.clamp01(e / 0.35F));
		}
		if (flash > 0.01F) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(flash * alpha, color));
		}
	}

	// ----- Small pieces -----

	private static void critNumber(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float since, float scale, float t,
			float alpha, boolean ferocity) {
		float life = ferocity ? 0.62F : 0.8F;
		float a = alpha * (1.0F - FxMath.clamp01((since - (life - 0.32F)) / 0.32F));
		float s = scale * (since < 0.08F ? 1.0F + 0.5F * (1.0F - since / 0.08F) : 1.0F);
		float width = font.width(text) * s;
		DropAnimation.drawChars(graphics, font, text, x - width / 2.0F, y, s, false, a, 0.0F, t,
				(index, center) -> ferocity ? (index % 2 == 0 ? FEROCITY_RED : 0xFF7A7A) : Sprites.CRIT_COLORS[index % Sprites.CRIT_COLORS.length]);
	}

	/** A hit spark: a star of spikes that springs open and fades, white in the middle. */
	private static void hitSpark(GuiGraphicsExtractor graphics, float x, float y, float since, float size, int color, float alpha, int seed) {
		float life = 0.2F;
		if (since < 0.0F || since > life) {
			return;
		}
		float f = since / life;
		float a = alpha * (1.0F - f);
		float radius = size * (0.6F + 0.8F * FxMath.easeOutCubic(f));
		double turn = Shapes.hash(seed * 7 + 1) * Math.PI;
		for (int i = 0; i < 8; i++) {
			double angle = turn + Math.PI * 2.0 * i / 8.0;
			float length = (i % 2 == 0 ? 1.0F : 0.55F) * radius;
			float ex = x + (float) Math.cos(angle) * length;
			float ey = y + (float) Math.sin(angle) * length;
			float width = (i % 2 == 0 ? 2.4F : 1.5F) * (1.0F - 0.6F * f);
			float nx = -(float) Math.sin(angle) * width;
			float ny = (float) Math.cos(angle) * width;
			Sprites.triangle(graphics, x + nx, y + ny, x - nx, y - ny, ex, ey, FxMath.argb(a, color));
			Sprites.triangle(graphics, x + nx * 0.4F, y + ny * 0.4F, x - nx * 0.4F, y - ny * 0.4F, x + (ex - x) * 0.75F, y + (ey - y) * 0.75F,
					FxMath.argb(a, 0xFFFFFF));
		}
		Shapes.disc(graphics, x, y, size * 0.3F * (1.0F - f) + 1.0F, FxMath.argb(a, 0xFFFFFF));
	}
}
