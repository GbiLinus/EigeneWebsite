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
 * A Voidgloom Seraph drop as a short action film on an End island, shot like a film and not like
 * the game: a camera that is always held by hand, cuts, a whip pan, slow motion, a lens with depth
 * of field, and the picture graded by the {@link FilmStage}.
 *
 * <ol>
 *   <li><b>Over the shoulder.</b> A long lens behind your shoulder, which is out of focus in front of
 *       the lens; the Seraph stares back across the island. Its name types itself in.</li>
 *   <li><b>Sprint.</b> Cut to a low tracking shot from the side as you run at it.</li>
 *   <li><b>Two hits from the front.</b> Each hit stops the action for a moment and shakes the
 *       picture; the Ferocity hits follow as red cuts through its body with red numbers.</li>
 *   <li><b>Teleport.</b> You vanish in a burst of void, the camera whips round the Seraph, and you
 *       stand behind it.</li>
 *   <li><b>The kill.</b> Slow motion: the blade comes down on its back, the Ferocity tears it apart.</li>
 *   <li><b>Explosion.</b> It bursts into void fire, pearls and pieces of itself.</li>
 * </ol>
 *
 * <p>Then the drop. An ordinary drop jumps out of the explosion with its name. The great drops (the
 * Judgement Core, the Byzantium Dye, the Exceedingly Rare Ender Artifact Upgrader and the Void
 * Conqueror skin) get a cut to black and a moment of silence, then a light ignites in the dark and
 * becomes the drop.
 */
final class VoidgloomAnimation implements HudAnimation {
	private static final String[] SHORT_PARTS = {"IN", "OTS", "SPRINT", "HITS", "TELEPORT", "KILL", "EXPLODE", "REVEAL", "OUTRO"};
	private static final float[] SHORT_LENGTHS = {0.25F, 1.2F, 0.7F, 1.4F, 0.55F, 1.2F, 0.9F, 2.4F, 0.45F};
	private static final String[] BIG_PARTS = {"IN", "OTS", "SPRINT", "HITS", "TELEPORT", "KILL", "EXPLODE", "BLACK", "REVEAL", "OUTRO"};
	private static final float[] BIG_LENGTHS = {0.25F, 1.2F, 0.7F, 1.4F, 0.55F, 1.2F, 0.7F, 0.6F, 3.4F, 0.55F};
	private static final int IN = 0;
	private static final int OTS = 1;
	private static final int SPRINT = 2;
	private static final int HITS = 3;
	private static final int TELEPORT = 4;
	private static final int KILL = 5;
	private static final int EXPLODE = 6;

	/** The drops that get the cut to black and the light. */
	private static final String[] GREAT_DROPS = {"judgement core", "byzantium dye", "exceedingly rare ender artifact upgrade", "void conqueror"};

	// ----- The world, in blocks -----

	private static final float ISLAND = 11.0F;
	private static final float BOSS_X = 1.6F;
	private static final float HOME_X = -4.6F;
	private static final float CLOSE_X = 0.15F;
	private static final float BEHIND_X = 3.05F;
	/** Body middles above the feet: the models turn around these. */
	private static final float PLAYER_PIVOT = 0.9F;
	private static final float BOSS_PIVOT = 1.45F;
	private static final float BOSS_HEIGHT = 2.9F;
	/** Obsidian pillars around the island: angle (degrees), height. */
	private static final float[][] PILLARS = {{20.0F, 6.5F}, {80.0F, 9.0F}, {140.0F, 5.5F}, {200.0F, 8.0F}, {260.0F, 7.0F}, {320.0F, 9.5F}};
	private static final float PILLAR_RADIUS = 9.4F;
	private static final float PILLAR_HALF = 0.75F;

	// ----- The action, in story seconds after its shot starts -----

	/** The two hits from the front: when the blade lands, and the Ferocity hits after each. */
	private static final float[] HIT_CONTACTS = {0.14F, 0.62F};
	private static final float[][] HIT_PROCS = {{0.24F, 0.32F}, {0.72F, 0.80F, 0.88F}};
	/** How long the action holds still on a hit. */
	private static final float HOLD = 0.07F;
	private static final float SWING = 0.3F;
	private static final float SWING_LEAD = 0.08F;
	/** The teleport: gone, and there again behind the Seraph (film seconds in its shot). */
	private static final float VANISH = 0.08F;
	private static final float APPEAR = 0.3F;
	/** The kill: the blade lands, then the big Ferocity burst. */
	private static final float KILL_CONTACT = 0.12F;
	private static final int KILL_PROCS = 5;
	private static final float KILL_PROC_START = 0.16F;
	private static final float KILL_PROC_EVERY = 0.05F;

	private static final int VOID = 0xAA00AA;
	private static final int VOID_LIGHT = 0xE070FF;
	private static final int ACCENT = 0xFF4FD8;
	private static final int FEROCITY_RED = 0xFF3B3B;
	private static final float LETTERBOX = 21.0F;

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
	private final boolean great;
	private final String[] parts;
	private final int reveal;
	private final SceneClock clock;
	private final TimeWarp hitsWarp;
	private final TimeWarp killWarp;
	private final List<Cue> cues = new ArrayList<>();
	private final List<Chunk> chunks = new ArrayList<>();
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;
	private int cuesPlayed;
	private boolean jackpot;
	private boolean explosionBurst;
	private boolean revealBurst;
	private boolean silenced;

	VoidgloomAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.VOIDGLOOM);
		this.great = isGreatDrop(event.itemName());
		this.parts = great ? BIG_PARTS : SHORT_PARTS;
		this.reveal = parts.length - 2;
		this.clock = new SceneClock(parts, great ? BIG_LENGTHS : SHORT_LENGTHS, reveal, great ? 2.4F : 1.6F);
		List<TimeWarp.Segment> holds = new ArrayList<>();
		for (float contact : HIT_CONTACTS) {
			holds.add(TimeWarp.Segment.hold(filmTimeBeforeHolds(contact, holds), HOLD));
		}
		this.hitsWarp = new TimeWarp(holds, 2.0F);
		this.killWarp = new TimeWarp(List.of(new TimeWarp.Segment(0.16F, 0.62F, 0.18F, 0.1F, 0.25F)), 2.0F);
		buildCues();
		splitBoss();
	}

	/** True for the drops that get the cut to black: the Judgement Core, the Byzantium Dye, the Upgrader and the skin. */
	static boolean isGreatDrop(String itemName) {
		String name = itemName.toLowerCase(Locale.ROOT);
		for (String great : GREAT_DROPS) {
			if (name.contains(great)) {
				return true;
			}
		}
		return false;
	}

	/** Film time of a story moment, given the holds before it. */
	private static float filmTimeBeforeHolds(float story, List<TimeWarp.Segment> holds) {
		float film = story;
		for (TimeWarp.Segment hold : holds) {
			film += hold.end() - hold.start();
		}
		return film;
	}

	private void cue(int part, float at, SoundEvent sound, float pitch, float volume) {
		cues.add(new Cue(clock.start(part) + at, sound, pitch, volume));
	}

	private void buildCues() {
		cue(IN, 0.0F, SoundEvents.PORTAL_AMBIENT, 0.5F, 0.5F);
		cue(OTS, 0.0F, SoundEvents.ENDER_DRAGON_GROWL, 0.5F, 0.2F);
		cue(OTS, 0.55F, SoundEvents.ENDERMAN_STARE, 0.8F, 0.5F);
		cue(SPRINT, 0.0F, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 0.6F);
		for (int i = 0; i < 4; i++) {
			cue(SPRINT, 0.08F + i * 0.15F, SoundEvents.STONE_STEP, 0.9F + 0.05F * i, 0.6F);
		}
		for (int hit = 0; hit < HIT_CONTACTS.length; hit++) {
			float contact = hitsFilmTime(HIT_CONTACTS[hit]);
			cue(HITS, contact, SoundEvents.PLAYER_ATTACK_CRIT, 0.85F + 0.1F * hit, 0.8F);
			cue(HITS, contact, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F, 0.7F);
			cue(HITS, contact + 0.02F, SoundEvents.ENDERMAN_HURT, 0.7F + 0.1F * hit, 0.5F);
			for (int i = 0; i < HIT_PROCS[hit].length; i++) {
				cue(HITS, hitsFilmTime(HIT_PROCS[hit][i]), SoundEvents.PLAYER_ATTACK_SWEEP, 1.35F + 0.1F * i, 0.6F);
			}
		}
		cue(TELEPORT, VANISH, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.8F);
		cue(TELEPORT, 0.12F, SoundEvents.ENDER_DRAGON_FLAP, 1.3F, 0.5F);
		cue(TELEPORT, APPEAR, SoundEvents.ENDERMAN_TELEPORT, 1.3F, 0.7F);
		cue(KILL, 0.0F, SoundEvents.WARDEN_HEARTBEAT, 0.8F, 0.9F);
		cue(KILL, killFilmTime(KILL_CONTACT), SoundEvents.PLAYER_ATTACK_STRONG, 0.55F, 1.0F);
		cue(KILL, killFilmTime(KILL_CONTACT), SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.8F, 0.6F);
		for (int i = 0; i < KILL_PROCS; i++) {
			cue(KILL, killFilmTime(KILL_PROC_START + i * KILL_PROC_EVERY), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F + 0.08F * i, 0.7F);
		}
		cue(KILL, 0.55F, SoundEvents.WARDEN_HEARTBEAT, 0.6F, 0.9F);
		cue(EXPLODE, 0.0F, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.9F);
		cue(EXPLODE, 0.0F, SoundEvents.ENDERMAN_DEATH, 0.7F, 0.7F);
		cue(EXPLODE, 0.05F, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7F, 0.7F);
		if (great) {
			cue(reveal, 0.0F, SoundEvents.BEACON_ACTIVATE, 1.5F, 0.9F);
			cue(reveal, 0.3F, SoundEvents.TOTEM_USE, 1.1F, 0.45F);
			cue(reveal, 0.3F, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.0F);
		} else {
			cue(reveal, 0.05F, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.0F);
			cue(reveal, 0.1F, SoundEvents.PLAYER_LEVELUP, 1.4F, 0.35F);
		}
		cues.sort((a, b) -> Float.compare(a.at(), b.at()));
	}

	/** Film seconds into the hits shot at which the story reaches {@code story}. */
	private float hitsFilmTime(float story) {
		return inverse(hitsWarp, story);
	}

	private float killFilmTime(float story) {
		return inverse(killWarp, story);
	}

	private static float inverse(TimeWarp warp, float story) {
		float low = 0.0F;
		float high = 4.0F;
		for (int i = 0; i < 30; i++) {
			float middle = (low + high) / 2.0F;
			if (warp.story(middle) < story) {
				low = middle;
			} else {
				high = middle;
			}
		}
		return high;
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
			if (sound && t - cue.at() < 0.3F && clock.partAt(t) <= reveal) {
				SoundScheduler.playNow(minecraft, cue.sound(), cue.pitch(), cue.volume());
			}
		}
		// The cut to black is silent: the explosion stops with the picture.
		if (great && !silenced && clock.partAt(t) == reveal - 1) {
			silenced = true;
			minecraft.getSoundManager().stop(SoundEvents.GENERIC_EXPLODE.value().location(), null);
			minecraft.getSoundManager().stop(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST.location(), null);
			minecraft.getSoundManager().stop(SoundEvents.ENDERMAN_DEATH.location(), null);
		}
		if (!jackpot && clock.sinceReveal(t) >= (great ? 0.3F : 0.0F)) {
			jackpot = true;
			if (great && sound && sounds != null && clock.partAt(t) == reveal) {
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

	// ----- The story -----

	private float hitsStory(float t) {
		return hitsWarp.story(clock.since(HITS, t));
	}

	private float killStory(float t) {
		return killWarp.story(clock.since(KILL, t));
	}

	/** The arm while it swings: wind up, follow through. 0 when not swinging. */
	private static float swing(float sinceStart) {
		if (sinceStart < 0.0F || sinceStart >= SWING) {
			return 0.0F;
		}
		return 0.12F + 0.88F * sinceStart / SWING;
	}

	/** Every Ferocity hit so far in the hits shot, as story times. */
	private static List<Float> hitProcs() {
		List<Float> procs = new ArrayList<>();
		for (float[] hit : HIT_PROCS) {
			for (float proc : hit) {
				procs.add(proc);
			}
		}
		return procs;
	}

	private static float killProc(int i) {
		return KILL_PROC_START + i * KILL_PROC_EVERY;
	}

	/** The Seraph, pushed back a little by every hit and Ferocity hit. */
	private float bossX(float t, int part) {
		float x = BOSS_X;
		if (part >= HITS) {
			float h = part == HITS ? hitsStory(t) : 10.0F;
			for (float contact : HIT_CONTACTS) {
				x += 0.08F * FxMath.easeOutCubic(FxMath.clamp01((h - contact) / 0.1F));
			}
			for (float proc : hitProcs()) {
				x += 0.03F * FxMath.easeOutCubic(FxMath.clamp01((h - proc) / 0.08F));
			}
		}
		if (part >= KILL) {
			// The kill from behind throws it forwards again.
			float k = part == KILL ? killStory(t) : 10.0F;
			x -= 0.18F * FxMath.easeOutCubic(FxMath.clamp01((k - KILL_CONTACT) / 0.15F));
		}
		return x;
	}

	private Actor player(float t, int part) {
		if (part <= OTS) {
			return new Actor(HOME_X, 0.0F, 0.0F, Camera3D.facing(HOME_X, 0.0F, BOSS_X, 0.0F), 0.0F);
		}
		if (part == SPRINT) {
			float u = clock.local(SPRINT, t);
			float x = FilmRig.lerp(HOME_X, CLOSE_X, u * u * (2.2F - 1.2F * u));
			return new Actor(x, 0.0F, 0.0F, Camera3D.facing(x, 0.0F, BOSS_X, 0.0F), 0.32F * (float) Math.sin(Math.PI * Math.min(1.0F, u * 1.1F)));
		}
		if (part == HITS) {
			float h = hitsStory(t);
			float x = CLOSE_X;
			float tilt = 0.0F;
			for (float contact : HIT_CONTACTS) {
				float since = h - (contact - SWING_LEAD);
				if (since >= 0.0F && since < SWING) {
					float lunge = (float) Math.sin(Math.PI * since / SWING);
					x += 0.18F * lunge;
					tilt = 0.2F * lunge;
				}
			}
			return new Actor(x, 0.0F, 0.0F, Camera3D.facing(x, 0.0F, BOSS_X, 0.0F), tilt);
		}
		if (part == TELEPORT && clock.since(TELEPORT, t) < APPEAR) {
			return new Actor(CLOSE_X, 0.0F, 0.0F, Camera3D.facing(CLOSE_X, 0.0F, BOSS_X, 0.0F), 0.0F);
		}
		// Behind the Seraph, facing its back.
		float tilt = 0.0F;
		if (part == KILL) {
			float since = killStory(t) - (KILL_CONTACT - SWING_LEAD);
			if (since >= 0.0F && since < SWING) {
				tilt = 0.28F * (float) Math.sin(Math.PI * since / SWING);
			}
		}
		return new Actor(BEHIND_X, 0.0F, 0.0F, Camera3D.facing(BEHIND_X, 0.0F, BOSS_X, 0.0F), tilt);
	}

	private boolean playerVisible(float t, int part) {
		if (part != TELEPORT) {
			return true;
		}
		float since = clock.since(TELEPORT, t);
		return since < VANISH || since >= APPEAR;
	}

	// ----- The camera -----

	private static float radians(float degrees) {
		return degrees * (float) Math.PI / 180.0F;
	}

	/** Trauma of the hits at film time {@code t}: what shakes the camera. */
	private float trauma(float t, int part) {
		float trauma = 0.0F;
		if (part == HITS) {
			float u = clock.since(HITS, t);
			for (float contact : HIT_CONTACTS) {
				trauma = Math.max(trauma, FilmRig.trauma(u - hitsFilmTime(contact), 0.75F, 0.35F));
			}
			for (float proc : hitProcs()) {
				trauma = Math.max(trauma, FilmRig.trauma(u - hitsFilmTime(proc), 0.35F, 0.2F));
			}
		} else if (part == KILL) {
			float u = clock.since(KILL, t);
			trauma = FilmRig.trauma(u - killFilmTime(KILL_CONTACT), 0.6F, 0.9F);
			for (int i = 0; i < KILL_PROCS; i++) {
				trauma = Math.max(trauma, FilmRig.trauma(u - killFilmTime(killProc(i)), 0.3F, 0.25F));
			}
		} else if (part == EXPLODE) {
			trauma = FilmRig.trauma(clock.since(EXPLODE, t), 1.0F, 0.8F);
		} else if (part == SPRINT) {
			trauma = 0.18F;
		}
		return trauma;
	}

	private Camera3D camera(float t, int part, Actor you) {
		float tx;
		float ty;
		float tz = 0.0F;
		float yaw;
		float pitch;
		float roll = 0.0F;
		float zoom;
		float centerX = 160.0F;
		float centerY = 92.0F;
		float lens;
		float hand = 1.0F;
		if (part <= OTS) {
			// A long lens over your right shoulder, pushing in slowly on the Seraph.
			float u = part == IN ? 0.0F : FilmRig.smooth(clock.local(OTS, t));
			tx = BOSS_X - 0.55F;
			ty = 1.95F;
			yaw = radians(FilmRig.lerp(-74.0F, -70.0F, u));
			pitch = radians(-2.0F);
			zoom = FilmRig.lerp(30.0F, 34.0F, u);
			centerX = 196.0F;
			centerY = 84.0F;
			lens = 8.0F;
		} else if (part == SPRINT) {
			// Low, from the side, tracking along with you.
			float u = clock.local(SPRINT, t);
			tx = you.x() + 1.1F - 0.5F * u;
			ty = 1.0F;
			yaw = radians(FilmRig.lerp(4.0F, 14.0F, u));
			pitch = radians(1.5F);
			zoom = 38.0F;
			centerY = 100.0F;
			lens = 11.0F;
			hand = 1.8F;
		} else if (part == HITS) {
			// Three quarters from the front: your face, its shoulder. Every hit punches in.
			float u = clock.local(HITS, t);
			tx = 0.85F;
			ty = 1.85F;
			yaw = radians(36.0F + 6.0F * u);
			pitch = radians(5.0F);
			zoom = 30.0F * (1.0F + 0.08F * trauma(t, part));
			lens = 16.0F;
		} else if (part == TELEPORT) {
			// The whip pan round the Seraph.
			float w = FilmRig.whip(clock.since(TELEPORT, t) / 0.45F);
			tx = FilmRig.lerp(0.85F, BOSS_X + 0.45F, w);
			ty = FilmRig.lerp(1.85F, 1.65F, w);
			yaw = radians(FilmRig.lerp(42.0F, 196.0F, w));
			pitch = radians(5.0F);
			roll = radians(-7.0F * (float) Math.sin(Math.PI * w));
			zoom = FilmRig.lerp(30.0F, 46.0F, w);
			lens = 16.0F;
		} else if (part == KILL) {
			// Slow motion, a slow push in, the frame tilted.
			float u = clock.local(KILL, t);
			tx = BOSS_X + 0.6F;
			ty = 1.65F;
			yaw = radians(196.0F + 6.0F * u);
			pitch = radians(4.0F);
			roll = radians(-5.0F);
			zoom = FilmRig.lerp(50.0F, 60.0F, FilmRig.smooth(u));
			lens = 18.0F;
			hand = 0.6F;
		} else if (part == EXPLODE) {
			// The blast throws the camera back.
			float e = FilmRig.settle(clock.local(EXPLODE, t));
			tx = BOSS_X + 0.4F;
			ty = FilmRig.lerp(1.5F, 1.8F, e);
			yaw = radians(FilmRig.lerp(202.0F, 214.0F, e));
			pitch = radians(FilmRig.lerp(6.0F, 11.0F, e));
			zoom = FilmRig.lerp(48.0F, 30.0F, e);
			lens = 14.0F;
		} else {
			float v = FilmRig.smooth(FxMath.clamp01(clock.sinceReveal(t) / clock.length(reveal)));
			tx = BOSS_X;
			ty = 1.9F;
			yaw = radians(FilmRig.lerp(214.0F, 222.0F, v));
			pitch = radians(8.0F);
			zoom = FilmRig.lerp(34.0F, 39.0F, v);
			lens = 14.0F;
		}
		float[] handheld = FilmRig.handheld(t, hand);
		float[] shake = FilmRig.shake(t, trauma(t, part));
		return new Camera3D(tx, ty, tz, yaw + handheld[0], pitch + handheld[1], roll + handheld[2] + shake[2], zoom, centerX + shake[0],
				centerY + shake[1], lens);
	}

	/** How the film stage treats each shot. */
	private FilmStage.Look look(float t) {
		int part = clock.partAt(t);
		return switch (part) {
			case IN, OTS -> new FilmStage.Look(0.9F, 0.6F, 1.0F / 48.0F, 1, true);
			case SPRINT -> new FilmStage.Look(0.6F, 0.6F, 1.0F / 40.0F, 6, false);
			case HITS -> new FilmStage.Look(0.6F, 0.8F, 1.0F / 48.0F, 3, false);
			case TELEPORT -> new FilmStage.Look(0.5F, 0.8F, 1.0F / 28.0F, 10, false);
			case KILL -> new FilmStage.Look(0.85F, 0.8F, 1.0F / 48.0F, 2, false);
			case EXPLODE -> new FilmStage.Look(0.4F, 0.6F, 1.0F / 40.0F, 4, false);
			default -> great && part >= reveal - 1 ? new FilmStage.Look(0.0F, 1.0F, 0.0F, 1, false)
					// A focus pull from the island to the drop.
					: new FilmStage.Look(0.95F * FilmRig.smooth(clock.sinceReveal(t) / 0.45F), 0.9F, 0.0F, 1, false);
		};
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
		FilmStage.Scene scene = new FilmStage.Scene() {
			@Override
			public void draw(GuiGraphicsExtractor stage, float time, FilmStage.Layer layer) {
				// Confetti starts once, from the picture at the real time.
				drawLayer(stage, font, time == t ? confetti : null, time, frame, width, layer);
			}

			@Override
			public FilmStage.Look look(float time) {
				return VoidgloomAnimation.this.look(time);
			}
		};
		int x0 = fullscreen ? 0 : Math.round(frame.left);
		int y0 = fullscreen ? 0 : Math.round(frame.top);
		int x1 = fullscreen ? width : Math.round(frame.left + SceneFrame.WIDTH * frame.scale);
		int y1 = fullscreen ? height : Math.round(frame.top + SceneFrame.HEIGHT * frame.scale);
		if (preview || !RngConfig.get().filmLook || !FilmStage.INSTANCE.render(graphics, scene, t, x0, y0, x1, y1)) {
			for (FilmStage.Layer layer : FilmStage.Layer.values()) {
				drawLayer(graphics, font, confetti, t, frame, width, layer);
			}
		}

		// Over the film: the black bars and the fades, sharp and untouched by the grade.
		frame.push(graphics);
		frame.clip(graphics);
		drawLetterbox(graphics, t, cover);
		float fade = 1.0F - cover;
		if (fade > 0.01F) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(fade, 0x000000));
		}
		frame.unclip(graphics);
		frame.pop(graphics);
		if (!preview && clock.partAt(t) < parts.length - 1) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	/** Draws one layer of the stage as it looks at film time {@code t}. */
	private void drawLayer(GuiGraphicsExtractor graphics, Font font, Confetti confetti, float t, SceneFrame frame, int width, FilmStage.Layer layer) {
		int part = clock.partAt(t);
		frame.push(graphics);
		frame.clip(graphics);
		if (great && part >= reveal - 1) {
			if (layer == FilmStage.Layer.SCENE) {
				drawGreatReveal(graphics, font, confetti, t, part, frame, width);
			}
		} else {
			Minecraft minecraft = Minecraft.getInstance();
			Actor you = player(t, part);
			Camera3D camera = camera(t, part, you);
			boolean revealing = part >= reveal;
			switch (layer) {
				case BACKGROUND -> {
					drawBackground(graphics, camera, t);
					if (revealing) {
						// The focus moves from the island to the drop: everything behind it goes soft and dark.
						drawScene(graphics, font, confetti, minecraft, camera, t, part, you, frame, width);
						float dim = 0.45F * FxMath.clamp01(clock.sinceReveal(t) / 0.5F);
						graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(dim, 0x05020A));
					}
				}
				case SCENE -> {
					if (revealing) {
						drawShortReveal(graphics, font, camera, t, confetti, frame, width);
					} else {
						drawScene(graphics, font, confetti, minecraft, camera, t, part, you, frame, width);
					}
				}
				case FOREGROUND -> {
					// Over the shoulder, you are in front of the lens.
					if (part <= OTS) {
						drawPlayer(graphics, frame, camera, minecraft, t, part, you);
					}
				}
			}
		}
		frame.unclip(graphics);
		frame.pop(graphics);
	}

	private static void drawBackground(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		drawSky(graphics, camera, t);
		List<Piece> pillars = new ArrayList<>();
		for (float[] pillar : PILLARS) {
			float px = (float) Math.cos(radians(pillar[0])) * PILLAR_RADIUS;
			float pz = (float) Math.sin(radians(pillar[0])) * PILLAR_RADIUS;
			float depth = camera.depth(px, pillar[1] / 2.0F, pz);
			// A pillar between the camera and the fight is moved out of the way, as on a film set.
			float clear = 1.0F - FxMath.clamp01((depth - 1.0F) / 3.0F);
			if (clear > 0.03F) {
				pillars.add(new Piece(depth, () -> drawPillar(graphics, camera, px, pz, pillar[1], t, clear)));
			}
		}
		pillars.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : pillars) {
			piece.draw().run();
		}
	}

	private void drawScene(GuiGraphicsExtractor graphics, Font font, Confetti confetti, Minecraft minecraft, Camera3D camera, float t, int part,
			Actor you, SceneFrame frame, int width) {
		drawIsland(graphics, camera);
		float bx = bossX(t, part);
		List<Piece> pieces = new ArrayList<>();
		if (part < EXPLODE) {
			camera.disc(graphics, bx, 0.02F, 0.0F, 0.55F, 18, FxMath.argb(0.45F, 0x000000));
			pieces.add(new Piece(camera.depth(bx, 1.4F, 0.0F), () -> drawBoss(graphics, frame, camera, minecraft, t, part, you, bx)));
		}
		if (part > OTS && playerVisible(t, part)) {
			camera.disc(graphics, you.x(), 0.02F, you.z(), 0.4F, 16, FxMath.argb(0.45F, 0x000000));
			pieces.add(new Piece(camera.depth(you.x(), you.y() + 1.0F, you.z()), () -> drawPlayer(graphics, frame, camera, minecraft, t, part, you)));
		}
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : pieces) {
			piece.draw().run();
		}
		drawEffects(graphics, font, camera, t, part, you, bx, confetti, frame);
		if (part == OTS) {
			drawTitle(graphics, font, t);
		}
		drawFlashes(graphics, t, part);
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
		if (part == SPRINT) {
			state.walkAnimationSpeed = 1.0F;
			state.walkAnimationPos = clock.since(SPRINT, t) * 26.0F;
		} else if (part == HITS) {
			float h = hitsStory(t);
			for (float contact : HIT_CONTACTS) {
				float progress = swing(h - (contact - SWING_LEAD));
				if (progress > 0.0F) {
					state.attackTime = progress;
				}
			}
		} else if (part == TELEPORT) {
			if (clock.since(TELEPORT, t) >= APPEAR) {
				mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
			}
		} else if (part == KILL) {
			float k = killStory(t);
			float since = k - (KILL_CONTACT - SWING_LEAD);
			if (since < 0.0F) {
				mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
			} else {
				state.attackTime = Math.max(0.12F, swing(since));
			}
		}
		Actor shown = you;
		if (part >= reveal) {
			// Turned towards the camera, the blade held high.
			shown = new Actor(you.x(), you.y(), you.z(), camera.yaw + (float) Math.PI + 0.6F, 0.0F);
			mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
		}
		model(graphics, frame, camera, state, shown, PLAYER_PIVOT, 2.2F);
	}

	private void drawBoss(GuiGraphicsExtractor graphics, SceneFrame frame, Camera3D camera, Minecraft minecraft, float t, int part, Actor you,
			float bx) {
		EndermanRenderState state = Models3D.enderman(minecraft);
		if (state == null) {
			return;
		}
		float facing = Camera3D.facing(bx, 0.0F, part >= KILL ? CLOSE_X : you.x(), you.z());
		Actor boss = new Actor(bx, 0.0F, 0.0F, facing, 0.0F);
		state.ageInTicks = t * 20.0F;
		state.isCreepy = part > OTS || clock.since(OTS, t) > 0.5F;
		if (part == HITS) {
			float h = hitsStory(t);
			for (float contact : HIT_CONTACTS) {
				state.hasRedOverlay |= h - contact >= 0.0F && h - contact < 0.12F;
			}
			for (float proc : hitProcs()) {
				state.hasRedOverlay |= h - proc >= 0.0F && h - proc < 0.05F;
			}
		} else if (part == TELEPORT) {
			// It looks round for you.
			state.yRot = 50.0F * FilmRig.smooth((clock.since(TELEPORT, t) - APPEAR) / 0.25F);
		} else if (part == KILL) {
			float k = killStory(t);
			state.yRot = 50.0F;
			state.hasRedOverlay = k >= KILL_CONTACT;
			if (k >= KILL_CONTACT) {
				// Bent forwards by the blow, shaking as it is torn apart.
				int seed = (int) (t * 60.0F);
				float jitter = 0.04F + 0.05F * FxMath.clamp01((k - KILL_CONTACT) / 0.3F);
				boss = new Actor(bx + (Shapes.hash(seed) - 0.5F) * jitter, 0.0F, (Shapes.hash(seed + 3) - 0.5F) * jitter, facing,
						-0.25F * FxMath.easeOutCubic(FxMath.clamp01((k - KILL_CONTACT) / 0.12F)));
			}
		}
		model(graphics, frame, camera, state, boss, BOSS_PIVOT, 2.6F);
	}

	// ----- The world -----

	/** The void of the End: a dark sky with stars that turn with the camera, and a glow low down. */
	private static void drawSky(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		float horizon = SceneFrame.HEIGHT / 2.0F - camera.pitch * 210.0F;
		graphics.fillGradient(0, 0, w, h, 0xFF030108, 0xFF1C0A33);
		Shapes.softDisc(graphics, 160.0F + (float) Math.sin(camera.yaw) * 60.0F, horizon + 24.0F, 170.0F, FxMath.argb(0.09F, VOID), 4);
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
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(0.75F * twinkle, color));
		}
	}

	/** The End island: a disc of end stone with a rim of rock under it and the block grid on top. */
	private static void drawIsland(GuiGraphicsExtractor graphics, Camera3D camera) {
		int segments = 40;
		float[] p = new float[3];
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
					Camera3D.shaded(0x221E1A, 0.6F + 0.3F * Math.max(0.0F, -nx * 0.4F + nz * 0.5F), 1.0F));
			camera.face(graphics, new float[][] {{x1, 0.0F, z1}, {x2, 0.0F, z2}, {x2 * 0.92F, -1.3F, z2 * 0.92F}, {x1 * 0.92F, -1.3F, z1 * 0.92F}},
					Camera3D.shaded(0x4A4636, Camera3D.light(nx, 0.0F, nz), 1.0F));
		}
		float[] xs = new float[segments];
		float[] ys = new float[segments];
		for (int i = 0; i < segments; i++) {
			double angle = Math.PI * 2.0 * i / segments;
			camera.project((float) Math.cos(angle) * ISLAND, 0.0F, (float) Math.sin(angle) * ISLAND, p);
			xs[i] = p[0];
			ys[i] = p[1];
		}
		// End stone in the dark: dimmer and cooler than in the game, lit by the void.
		Camera3D.fillPolygon(graphics, xs, ys, segments, Camera3D.shaded(0x8C8A64, 0.62F, 1.0F));
		int grid = FxMath.argb(0.2F, 0x2E2A1E);
		for (int k = -10; k <= 10; k += 2) {
			float half = (float) Math.sqrt(Math.max(0.0F, ISLAND * ISLAND - k * k)) - 0.3F;
			if (half <= 0.5F) {
				continue;
			}
			camera.line(graphics, k, 0.01F, -half, k, 0.01F, half, 0.5F, grid);
			camera.line(graphics, -half, 0.01F, k, half, 0.01F, k, 0.5F, grid);
		}
		for (int i = 0; i < segments; i++) {
			int j = (i + 1) % segments;
			double middle = Math.PI * 2.0 * (i + 0.5) / segments;
			if (camera.facesCamera((float) Math.cos(middle), 0.0F, (float) Math.sin(middle))) {
				Sprites.bar(graphics, xs[i], ys[i], xs[j], ys[j], 0.8F, FxMath.argb(0.45F, 0xA89CB8));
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
		Shapes.softDisc(graphics, p[0], p[1], size * 3.0F, FxMath.argb(0.14F * alpha, 0xFF7AD9), 2);
		graphics.pose().pushMatrix();
		graphics.pose().translate(p[0], p[1]);
		graphics.pose().rotate(t * 1.6F + x);
		float r = size;
		Sprites.quad(graphics, 0.0F, -r, r * 0.8F, 0.0F, 0.0F, r, -r * 0.8F, 0.0F, FxMath.argb(0.85F * alpha, 0xD85AC8));
		Sprites.quad(graphics, 0.0F, -r * 0.55F, r * 0.45F, 0.0F, 0.0F, r * 0.55F, -r * 0.45F, 0.0F, FxMath.argb(alpha, 0xFFD8F4));
		graphics.pose().popMatrix();
	}

	// ----- Hits, Ferocity, the teleport and the explosion -----

	private void drawEffects(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, int part, Actor you, float bx, Confetti confetti,
			SceneFrame frame) {
		float[] p = new float[3];
		if (part == SPRINT) {
			drawSpeedLines(graphics, camera, t, you);
		}
		if (part == HITS) {
			float h = hitsStory(t);
			for (int i = 0; i < HIT_CONTACTS.length; i++) {
				float since = h - HIT_CONTACTS[i];
				camera.project(bx - 0.45F, 1.7F + 0.25F * i, -0.2F + 0.3F * i, p);
				hitSpark(graphics, p[0], p[1], since, 15.0F * p[2], 0xFFE2A0, 1.0F, i);
				if (since >= 0.0F && since < 0.9F) {
					camera.project(bx - 0.2F, 2.5F + since * 0.6F, 0.7F - 0.5F * i, p);
					long value = 1_200_000L + (long) (Shapes.hash(i * 17 + 3) * 1_800_000L);
					damageNumber(graphics, font, "✧" + String.format(Locale.ROOT, "%,d", value) + "✧", p[0], p[1], since, 0.8F * Math.min(1.3F, p[2]), t,
							false);
				}
			}
			List<Float> procs = hitProcs();
			for (int i = 0; i < procs.size(); i++) {
				drawFerocityCut(graphics, font, camera, t, h - procs.get(i), bx, i, 1.0F);
			}
		}
		if (part == TELEPORT) {
			float since = clock.since(TELEPORT, t);
			drawVoidBurst(graphics, camera, since - VANISH, CLOSE_X, 31, false);
			drawVoidBurst(graphics, camera, since - APPEAR + 0.12F, BEHIND_X, 47, true);
		}
		if (part == KILL) {
			float k = killStory(t);
			camera.project(bx + 0.35F, 1.9F, 0.0F, p);
			hitSpark(graphics, p[0], p[1], k - KILL_CONTACT, 30.0F * p[2], 0xFFF0C0, 1.0F, 70);
			for (int i = 0; i < KILL_PROCS; i++) {
				drawFerocityCut(graphics, font, camera, t, k - killProc(i), bx, i + 10, 1.5F);
			}
			drawCracks(graphics, camera, FxMath.clamp01((k - 0.22F) / 0.4F), bx);
		}
		if (part == EXPLODE) {
			// Before a great drop the picture cuts to black: no confetti may fall into the dark.
			if (!great && !explosionBurst && RngConfig.get().confetti && confetti != null) {
				explosionBurst = true;
				camera.project(bx, BOSS_PIVOT, 0.0F, p);
				confetti.burst(frame.screenX(p[0]), frame.screenY(p[1]), 110, new int[] {VOID, VOID_LIGHT, 0xFFFFFF, 0x2BD4C4}, 1.2F);
			}
			drawExplosion(graphics, camera, clock.since(EXPLODE, t), bx);
		}
		if (part >= EXPLODE) {
			drawDebris(graphics, camera, t);
		}
	}

	/** Streaks of wind along your run, in the world, so they stream past the tracking camera. */
	private void drawSpeedLines(GuiGraphicsExtractor graphics, Camera3D camera, float t, Actor you) {
		for (int i = 0; i < 9; i++) {
			float y = 0.3F + 1.6F * Shapes.hash(i * 7 + 1);
			float z = (Shapes.hash(i * 7 + 2) - 0.5F) * 1.6F;
			float length = 1.0F + 1.4F * Shapes.hash(i * 7 + 3);
			float start = you.x() - 0.4F - length - 1.2F * Shapes.hash(i * 7 + 4);
			camera.line(graphics, start, y, z, start + length, y, z, 0.6F, FxMath.argb(0.35F, 0xE8DCFF));
		}
	}

	/**
	 * One Ferocity hit: a red cut through the body at its own angle in the world, a burst of red light
	 * and a red number.
	 */
	private static void drawFerocityCut(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float since, float bx, int seed,
			float size) {
		if (since < 0.0F) {
			return;
		}
		float[] a = new float[3];
		float[] b = new float[3];
		float[] p = new float[3];
		if (since < 0.3F) {
			double yaw = Math.PI * 2.0 * Shapes.hash(seed * 13 + 17);
			float rise = (Shapes.hash(seed * 13 + 18) - 0.5F) * 1.8F;
			float cx = bx + (Shapes.hash(seed * 13 + 19) - 0.5F) * 0.3F;
			float cy = 0.9F + 1.5F * Shapes.hash(seed * 13 + 20);
			float dx = (float) Math.cos(yaw) * 2.4F * size;
			float dz = (float) Math.sin(yaw) * 2.4F * size;
			float grow = FxMath.clamp01(since / 0.045F);
			float fade = 1.0F - FxMath.clamp01((since - 0.08F) / 0.22F);
			camera.project(cx - dx, cy - rise, -dz, a);
			camera.project(cx - dx + 2.0F * dx * grow, cy - rise + 2.0F * rise * grow, -dz + 2.0F * dz * grow, b);
			Sprites.bar(graphics, a[0], a[1], b[0], b[1], 9.0F * size, FxMath.argb(fade * 0.22F, FEROCITY_RED));
			Sprites.bar(graphics, a[0], a[1], b[0], b[1], 3.2F * size, FxMath.argb(fade, FEROCITY_RED));
			Sprites.bar(graphics, a[0], a[1], b[0], b[1], 1.1F * size, FxMath.argb(fade, 0xFFFFFF));
			camera.project(cx, cy, 0.0F, p);
			hitSpark(graphics, p[0], p[1], since, 13.0F * size * p[2], FEROCITY_RED, 1.0F, seed + 20);
		}
		if (since < 0.75F) {
			float side = seed % 2 == 0 ? -1.0F : 1.0F;
			camera.project(bx + side * 0.2F, 2.3F + 0.35F * (seed % 4) + since * 0.8F, side * (0.9F + 0.2F * (seed % 3)), p);
			long value = 900_000L + (long) (Shapes.hash(seed * 17 + 30) * 3_600_000L);
			damageNumber(graphics, font, String.format(Locale.ROOT, "%,d", value), p[0], p[1], since, 0.75F * size * Math.min(1.3F, p[2]), t, true);
		}
	}

	/** Cracks of light spread over the Seraph as the Ferocity tears it apart. */
	private static void drawCracks(GuiGraphicsExtractor graphics, Camera3D camera, float cracks, float bx) {
		if (cracks <= 0.0F) {
			return;
		}
		float[] p = new float[3];
		camera.project(bx, BOSS_PIVOT, 0.0F, p);
		float unit = camera.zoom * p[2];
		for (int i = 0; i < 14; i++) {
			float grow = FxMath.clamp01(cracks * 1.8F - i * 0.07F);
			if (grow <= 0.0F) {
				continue;
			}
			double angle = Math.PI * 2.0 * Shapes.hash(i * 11 + 3);
			float length = (0.25F + 0.45F * Shapes.hash(i * 11 + 4)) * unit * grow;
			float sx = p[0] + (Shapes.hash(i * 11 + 5) - 0.5F) * 0.5F * unit;
			float sy = p[1] + (Shapes.hash(i * 11 + 6) - 0.5F) * 1.6F * unit;
			Sprites.bar(graphics, sx, sy, sx + (float) Math.cos(angle) * length, sy + (float) Math.sin(angle) * length, 1.3F,
					FxMath.argb(0.95F, FxMath.mix(VOID_LIGHT, 0xFFFFFF, cracks)));
		}
		Shapes.softDisc(graphics, p[0], p[1], unit * (0.6F + cracks), FxMath.argb(0.16F * cracks, 0xFFFFFF), 2);
	}

	/**
	 * The teleport: void particles burst out where you were, or rush in where you appear.
	 *
	 * @param since seconds since the burst (negative before it)
	 */
	private static void drawVoidBurst(GuiGraphicsExtractor graphics, Camera3D camera, float since, float x, int seed, boolean inwards) {
		float life = 0.35F;
		if (since < 0.0F || since > life) {
			return;
		}
		float f = since / life;
		float spread = inwards ? 1.0F - FxMath.easeOutCubic(f) : FxMath.easeOutCubic(f);
		float[] p = new float[3];
		for (int i = 0; i < 40; i++) {
			double yaw = Math.PI * 2.0 * Shapes.hash(seed * 50 + i * 3);
			float up = Shapes.hash(seed * 50 + i * 3 + 1) * 2.0F;
			float out = (0.3F + 1.4F * Shapes.hash(seed * 50 + i * 3 + 2)) * spread;
			camera.project(x + (float) Math.cos(yaw) * out, 0.2F + up + (inwards ? 0.0F : 0.4F * f), (float) Math.sin(yaw) * out, p);
			float size = (1.6F - f) * p[2];
			int color = i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? VOID_LIGHT : VOID;
			graphics.fill(Math.round(p[0] - size), Math.round(p[1] - size), Math.round(p[0] + size), Math.round(p[1] + size),
					FxMath.argb(1.0F - f * 0.7F, color));
		}
		camera.project(x, 1.0F, 0.0F, p);
		Shapes.softDisc(graphics, p[0], p[1], camera.zoom * p[2] * (0.8F + 0.6F * f), FxMath.argb(0.35F * (1.0F - f), VOID_LIGHT), 2);
	}

	/** The explosion: a flash, a ball of void fire, shockwaves over the island, pearls and sparks. */
	private static void drawExplosion(GuiGraphicsExtractor graphics, Camera3D camera, float e, float bx) {
		float[] p = new float[3];
		camera.project(bx, BOSS_PIVOT, 0.0F, p);
		float unit = camera.zoom * p[2];
		float core = 1.0F - FxMath.clamp01(e / 0.55F);
		if (core > 0.0F) {
			Shapes.softDisc(graphics, p[0], p[1], unit * (0.6F + 2.0F * (1.0F - core)), FxMath.argb(0.3F * core, VOID_LIGHT), 2);
			Shapes.softDisc(graphics, p[0], p[1], unit * (0.4F + 1.0F * (1.0F - core)), FxMath.argb(0.4F * core, 0xFFFFFF), 2);
			Shapes.disc(graphics, p[0], p[1], unit * 0.5F * core + 1.0F, FxMath.argb(core, 0xFFFFFF));
		}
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
				Shapes.disc(graphics, q[0], q[1], (1.8F * (1.0F - f) + 0.5F) * q[2], FxMath.argb(1.0F - f, color));
			}
		}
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
				Shapes.disc(graphics, q[0], q[1], 2.4F * q[2], FxMath.argb(fade, 0x0F5C55));
				Shapes.disc(graphics, q[0] - 0.4F, q[1] - 0.4F, 1.5F * q[2], FxMath.argb(fade, 0x2BD4C4));
			} else {
				Shapes.disc(graphics, q[0], q[1], 0.8F * q[2], FxMath.argb(fade, i % 2 == 0 ? VOID_LIGHT : 0xFFFFFF));
			}
		}
	}

	/** The pieces of the Seraph fly through the world, spin, land on the island and fade. */
	private void drawDebris(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		float since = clock.since(EXPLODE, t);
		float fade = 1.0F - FxMath.clamp01((clock.sinceReveal(t) - 1.0F) / 1.0F);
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
			Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, chunk.u(), chunk.v(), 2, 2, -1.0F, -1.0F, Sprites.tint(fade, 1.0F));
			graphics.pose().popMatrix();
		}
	}

	// ----- Type, reveals, bars and flashes -----

	/**
	 * Text that types itself in, letter by letter; the newest letters glow in the accent colour and
	 * cool down to white.
	 *
	 * @param align -1 to start the line at {@code x}, 0 to centre the finished line on it, 1 to end it there
	 */
	private static void typed(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, float since,
			float lettersPerSecond, int accent, float alpha, int align, float t) {
		if (since < 0.0F || alpha <= 0.02F) {
			return;
		}
		int shown = Math.min(text.length(), (int) (since * lettersPerSecond) + 1);
		float width = DropAnimation.textWidth(font, text, true) * scale;
		float left = align < 0 ? x : align == 0 ? x - width / 2.0F : x - width;
		String visible = text.substring(0, shown);
		DropAnimation.drawChars(graphics, font, visible, left, y, scale, true, alpha, 0.0F, t, (index, center) -> {
			float age = (shown - 1 - index) / Math.max(1.0F, lettersPerSecond) + (since * lettersPerSecond - (shown - 1)) / lettersPerSecond;
			return FxMath.mix(accent, 0xFFFFFF, FxMath.clamp01(age / 0.35F));
		});
	}

	/** The Seraph's name types itself in at the top left while it stares at you. */
	private void drawTitle(GuiGraphicsExtractor graphics, Font font, float t) {
		float since = clock.since(OTS, t) - 0.25F;
		float out = 1.0F - FxMath.clamp01((clock.since(OTS, t) - (clock.length(OTS) - 0.2F)) / 0.2F);
		// Top left, in the empty sky: the shoulder fills the lower left and the Seraph the middle.
		float y = LETTERBOX + 8.0F;
		float left = 20.0F;
		typed(graphics, font, "VOIDGLOOM SERAPH", left, y, 1.35F, since, 26.0F, ACCENT, out, -1, t);
		float line = FxMath.easeOutCubic(FxMath.clamp01((since - 0.1F) / 0.5F));
		graphics.fill(Math.round(left), Math.round(y + 14.0F), Math.round(left + 108.0F * line), Math.round(y + 15.0F), FxMath.argb(0.8F * out, ACCENT));
		typed(graphics, font, Component.translatable("rngdropfx.voidgloom.title_sub").getString(), left, y + 18.0F, 0.6F, since - 0.4F, 40.0F,
				VOID_LIGHT, 0.85F * out, -1, t);
	}

	/** An ordinary drop jumps out of the explosion, turns in the air and its name types itself in. */
	private void drawShortReveal(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, Confetti confetti, SceneFrame frame, int width) {
		float since = clock.sinceReveal(t);
		float visible = clock.revealVisibility(t);
		if (!revealBurst && RngConfig.get().confetti && confetti != null) {
			revealBurst = true;
			confetti.burst(frame.screenX(160.0F), frame.screenY(70.0F), 70, new int[] {VOID, VOID_LIGHT, 0xFFFFFF, event.tier().color()}, 1.0F);
		}
		float[] p = new float[3];
		float jump = FxMath.easeOutCubic(FxMath.clamp01(since / 0.55F));
		camera.project(BOSS_X, 0.8F + 1.6F * jump, 0.0F, p);
		float itemX = FilmRig.lerp(p[0], 160.0F, jump);
		float itemY = FilmRig.lerp(p[1], 68.0F, jump) + (float) Math.sin(t * 2.4F) * 1.2F;
		float size = 10.0F + 26.0F * FxMath.easeOutBack(FxMath.clamp01(since / 0.5F));
		dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, itemX, itemY, size);
		int color = event.itemColor() == 0 ? 0xFFFFFF : event.itemColor();
		typed(graphics, font, event.itemName(), 160.0F, 98.0F, 1.5F, since - 0.35F, 30.0F, color, visible, 0, t);
		String line = Component.translatable(event.tier().translationKey()).getString().toUpperCase(Locale.ROOT) + "  ·  VOIDGLOOM SERAPH";
		typed(graphics, font, line, 160.0F, 117.0F, 0.6F, since - 0.75F, 55.0F, event.tier().color(), 0.85F * visible, 0, t);
		String footer = Component.translatable("rngdropfx.hud.footer", Component.translatable(event.tier().translationKey()).getString(), dropNumber)
				.getString();
		SceneReveal.fitted(graphics, font, footer, 160.0F, 128.0F, 0.55F, FxMath.argb(0.6F * visible * FxMath.clamp01(since - 1.0F), 0xC8C0D8), false);
	}

	/**
	 * The great drop: black and silence, then a point of light ignites in the dark, flares across the
	 * lens, opens into rays and becomes the drop, and its name types itself in.
	 */
	private void drawGreatReveal(GuiGraphicsExtractor graphics, Font font, Confetti confetti, float t, int part, SceneFrame frame, int width) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		graphics.fill(0, 0, w, h, 0xFF000000);
		if (part < reveal) {
			return;
		}
		float since = clock.sinceReveal(t);
		float visible = clock.revealVisibility(t);
		float cx = 160.0F;
		float cy = 72.0F;
		int accent = event.itemColor() == 0 ? ACCENT : event.itemColor();
		// A faint haze of void around the light.
		float haze = FxMath.clamp01((since - 0.2F) / 0.8F) * visible;
		Shapes.softDisc(graphics, cx, cy + 10.0F, 190.0F, FxMath.argb(0.12F * haze, VOID), 4);
		// The point of light grows, then flares.
		float ignite = FxMath.clamp01(since / 0.3F);
		float flare = FxMath.clamp01((since - 0.25F) / 0.25F);
		float flareFade = 1.0F - FxMath.clamp01((since - 0.5F) / 1.2F);
		float spark = 1.0F - 0.75F * FxMath.clamp01((since - 0.4F) / 0.5F);
		Shapes.softDisc(graphics, cx, cy, 3.0F + 16.0F * ignite * ignite, FxMath.argb(0.5F * spark * visible, 0xFFFFFF), 2);
		Shapes.disc(graphics, cx, cy, 1.0F + 2.5F * ignite, FxMath.argb(spark * visible, 0xFFFFFF));
		if (flare > 0.0F) {
			// An anamorphic streak across the frame.
			float streak = 300.0F * FxMath.easeOutCubic(flare);
			float a = 0.9F * flareFade * visible;
			Sprites.bar(graphics, cx - streak, cy, cx + streak, cy, 3.0F, FxMath.argb(0.35F * a, accent));
			Sprites.bar(graphics, cx - streak * 0.7F, cy, cx + streak * 0.7F, cy, 1.0F, FxMath.argb(a, 0xFFFFFF));
			Shapes.ring(graphics, cx, cy, 12.0F + 120.0F * FxMath.easeOutCubic(flare), 1.5F * (1.0F - flare) + 0.4F,
					FxMath.argb(0.6F * (1.0F - flare) * visible, 0xFFFFFF));
		}
		if (since >= 0.3F && !revealBurst && RngConfig.get().confetti && confetti != null) {
			revealBurst = true;
			int[] palette = {VOID, VOID_LIGHT, 0xFFFFFF, 0xFFD700};
			confetti.burst(frame.screenX(cx), frame.screenY(cy), 140, palette, 1.4F);
			confetti.rain(width, 60, palette);
		}
		if (since < 0.3F) {
			return;
		}
		float pop = FxMath.easeOutBack(FxMath.clamp01((since - 0.3F) / 0.5F));
		if (RngConfig.get().lightRays) {
			DropAnimation.drawRays(graphics, cx, cy, t, visible * FxMath.clamp01((since - 0.3F) / 0.4F), 5, 1.3F, accent);
		}
		Shapes.softDisc(graphics, cx, cy, 44.0F * pop, FxMath.argb(0.08F * visible, accent), 2);
		float bob = (float) Math.sin(t * 2.2F) * 1.4F;
		dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, cx, cy + bob, 52.0F * pop);
		String headline = event.headline().isEmpty()
				? Component.translatable(event.tier().translationKey()).getString().toUpperCase(Locale.ROOT) + "!"
				: event.headline();
		typed(graphics, font, headline, cx, 108.0F, 0.85F, since - 0.7F, 40.0F, event.tier().color(), visible, 0, t);
		typed(graphics, font, event.itemName(), cx, 119.0F, 1.9F, since - 0.9F, 22.0F, accent, visible, 0, t);
		String footer = Component.translatable("rngdropfx.hud.footer", Component.translatable(event.tier().translationKey()).getString(), dropNumber)
				.getString();
		if (!event.bonus().isEmpty()) {
			footer = footer + "  ·  " + event.bonus();
		}
		SceneReveal.fitted(graphics, font, "VOIDGLOOM SERAPH", cx, 141.0F, 0.6F, FxMath.argb(0.8F * visible * FxMath.clamp01(since - 1.6F), VOID_LIGHT),
				false);
		SceneReveal.fitted(graphics, font, footer, cx, 150.0F, 0.55F, FxMath.argb(0.6F * visible * FxMath.clamp01(since - 1.8F), 0xC8C0D8), false);
	}

	/** Wide-screen bars over and under the picture; they open for an ordinary reveal. */
	private void drawLetterbox(GuiGraphicsExtractor graphics, float t, float alpha) {
		int part = clock.partAt(t);
		float open = !great && part >= reveal ? FxMath.easeOutCubic(FxMath.clamp01(clock.since(reveal, t) / 0.6F)) * 0.6F : 0.0F;
		int bar = Math.round(LETTERBOX * (1.0F - open));
		if (bar <= 0) {
			return;
		}
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		graphics.fill(0, 0, w, bar, FxMath.argb(alpha, 0x000000));
		graphics.fill(0, h - bar, w, h, FxMath.argb(alpha, 0x000000));
	}

	/** Impact frames: a flash on the hits, red on the Ferocity, white on the blast. */
	private void drawFlashes(GuiGraphicsExtractor graphics, float t, int part) {
		if (!RngConfig.get().screenFlash) {
			return;
		}
		float flash = 0.0F;
		int color = 0xFFFFFF;
		if (part == HITS) {
			float h = hitsStory(t);
			for (float contact : HIT_CONTACTS) {
				float since = h - contact;
				if (since >= 0.0F && since < 0.06F) {
					flash = Math.max(flash, 0.35F * (1.0F - since / 0.06F));
				}
			}
		} else if (part == TELEPORT) {
			float since = clock.since(TELEPORT, t) - APPEAR;
			if (since >= 0.0F && since < 0.1F) {
				flash = 0.3F * (1.0F - since / 0.1F);
				color = VOID_LIGHT;
			}
		} else if (part == KILL) {
			float since = clock.since(KILL, t) - killFilmTime(KILL_CONTACT);
			if (since >= 0.0F && since < 0.08F) {
				flash = 0.3F * (1.0F - since / 0.08F);
			}
		} else if (part == EXPLODE) {
			float e = clock.since(EXPLODE, t);
			flash = 0.6F * (1.0F - FxMath.clamp01(e / 0.3F));
			color = FxMath.mix(0xFFFFFF, VOID_LIGHT, FxMath.clamp01(e / 0.35F));
		}
		if (flash > 0.01F) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(flash, color));
		}
	}

	// ----- Small pieces -----

	/** A damage number that pops, floats and fades: gold and starred for a hit, red for Ferocity. */
	private static void damageNumber(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float since, float scale, float t,
			boolean ferocity) {
		float life = ferocity ? 0.75F : 0.9F;
		float a = 1.0F - FxMath.clamp01((since - (life - 0.3F)) / 0.3F);
		float s = scale * (since < 0.08F ? 1.0F + 0.6F * (1.0F - since / 0.08F) : 1.0F);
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
	}
}
