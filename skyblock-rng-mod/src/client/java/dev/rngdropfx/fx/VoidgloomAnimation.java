package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.joml.Matrix3x2f;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;

/**
 * A Voidgloom Seraph drop as a short fight film in the style of a platform fighter's finish, with
 * the real 3D models of you and an Enderman. A versus screen slams in, the two face off on a
 * floating End platform ("READY?" … "GO!"), you dash in and break its Hits shield, the Seraph is
 * stunned, you charge a smash; a close-up of your swing cuts to the Seraph torn by ten Ferocity
 * hits while its damage percent runs up to 999 %. The last hit freezes the frame on the Seraph,
 * then launches it off the top of the screen, where it bursts at the edge: "GAME!". Then the drop.
 * The whole film lasts ten seconds.
 */
final class VoidgloomAnimation implements HudAnimation {
	private static final String[] PARTS = {"CUTIN", "STANDOFF", "FIGHT", "SMASH", "KO", "REVEAL", "OUTRO"};
	private static final int CUTIN = 0;
	private static final int STANDOFF = 1;
	private static final int FIGHT = 2;
	private static final int SMASH = 3;
	private static final int KO = 4;
	private static final int REVEAL = 5;

	/** Stage units per block: you stand 47 units tall on the platform, the Seraph 75. */
	private static final float PPB = 26.0F;
	private static final float FLOOR = 126.0F;
	private static final float PLAYER_HOME = 92.0F;
	private static final float PLAYER_FIGHT = 176.0F;
	private static final float PLAYER_REVEAL = 78.0F;
	/** In the reveal you stand in front of the platform, larger. */
	private static final float REVEAL_FEET = 156.0F;
	private static final float REVEAL_PPB = 42.0F;
	private static final float BOSS_HOME = 222.0F;
	/** Body middles above the feet, in blocks: the models turn around these. */
	private static final float PLAYER_PIVOT = 0.9F;
	private static final float BOSS_PIVOT = 1.45F;
	/** The camera looks down on the platform a little; both fighters stand three quarters to it. */
	private static final float VIEW_PITCH = -0.2F;
	private static final float FACE_RIGHT = 1.12F;

	/** Swings in the fight, seconds after it starts; the first three break the Hits shield. */
	private static final float[] SWINGS = {0.36F, 0.6F, 0.84F, 1.3F, 1.52F, 1.74F};
	private static final int[] HIT_DAMAGE = {3, 4, 3, 17, 19, 23};
	private static final int SHIELD_HITS = 3;
	private static final float SWING_LENGTH = 0.24F;
	private static final float SWING_IMPACT = 0.06F;
	/** How long the swing stops at the hit, so every hit lands with weight. */
	private static final float HITLAG = 0.05F;
	private static final float DASH = 0.36F;
	private static final float STUN_END = 1.26F;
	private static final float CHARGE = 1.98F;
	private static final float LUNGE = 2.08F;
	private static final float KNOCKBACK = 2.5F;

	/** The final smash: a close-up of you until SHOT_CUT, then the Seraph and the Ferocity hits. */
	private static final float STRIKE = 0.36F;
	private static final float SHOT_CUT = 0.5F;
	private static final int STRIKE_DAMAGE = 41;
	private static final int PROCS = 10;
	private static final float PROC_START = 0.58F;
	private static final float PROC_EVERY = 0.068F;

	/** The KO: frozen until FREEZE, then the Seraph flies off and bursts at the edge. */
	private static final float FREEZE = 0.55F;
	private static final float LAUNCH = 0.4F;
	private static final float BLAST_AT = 0.84F;
	private static final float GAME_AT = 0.95F;

	private static final int VOID = 0xAA00AA;
	private static final int VOID_LIGHT = 0xE070FF;
	private static final int SHIELD = 0xFF7AD9;
	private static final int FEROCITY_RED = 0xFF3B3B;
	private static final int GOLD = 0xFFD54A;
	private static final int P1_RED = 0xE8343A;

	/** Where the camera looks (stage units), how far it zooms in and how it shakes. */
	private record Camera(float x, float y, float zoom, float shakeX, float shakeY) {
		static final Camera STILL = new Camera(SceneFrame.WIDTH / 2.0F, SceneFrame.HEIGHT / 2.0F, 1.0F, 0.0F, 0.0F);

		float viewX(float stageX) {
			return SceneFrame.WIDTH / 2.0F + (stageX - x) * zoom + shakeX;
		}

		float viewY(float stageY) {
			return SceneFrame.HEIGHT / 2.0F + (stageY - y) * zoom + shakeY;
		}

		void push(GuiGraphicsExtractor graphics) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(SceneFrame.WIDTH / 2.0F + shakeX, SceneFrame.HEIGHT / 2.0F + shakeY);
			graphics.pose().scale(zoom, zoom);
			graphics.pose().translate(-x, -y);
		}
	}

	/** Where the Seraph is: feet, tumble, size (it shrinks as it flies away) and whether it is still there. */
	private record Spot(float x, float feet, float roll, float size, boolean visible) {
	}

	private record Cue(float at, SoundEvent sound, float pitch, float volume) {
	}

	private interface Face {
		void draw(GuiGraphicsExtractor graphics);
	}

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final List<Cue> cues = new ArrayList<>();
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private PlayerSkin skin;
	private String playerName = "";
	private ItemStack fallback;
	private int cuesPlayed;
	private boolean jackpot;
	private boolean blastBurst;
	private boolean revealBurst;

	VoidgloomAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.VOIDGLOOM);
		this.clock = new SceneClock(PARTS, new float[] {0.9F, 1.0F, 2.4F, 1.3F, 1.5F, 2.4F, 0.5F}, REVEAL, 1.8F);
		buildCues();
	}

	private void cue(int part, float at, SoundEvent sound, float pitch, float volume) {
		cues.add(new Cue(clock.start(part) + at, sound, pitch, volume));
	}

	private void buildCues() {
		cue(CUTIN, 0.0F, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 0.7F);
		cue(CUTIN, 0.02F, SoundEvents.ENDERMAN_SCREAM, 0.7F, 0.4F);
		cue(CUTIN, 0.3F, SoundEvents.ANVIL_LAND, 1.3F, 0.5F);
		cue(STANDOFF, 0.05F, SoundEvents.ENDERMAN_STARE, 0.8F, 0.4F);
		cue(STANDOFF, 0.15F, SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 0.6F);
		cue(STANDOFF, 0.62F, SoundEvents.NOTE_BLOCK_PLING.value(), 2.0F, 0.7F);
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
		cue(FIGHT, CHARGE, SoundEvents.BEACON_ACTIVATE, 1.6F, 0.6F);
		cue(FIGHT, LUNGE, SoundEvents.ENDERMAN_SCREAM, 0.9F, 0.45F);
		cue(SMASH, 0.0F, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F, 0.25F);
		cue(SMASH, STRIKE, SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 0.9F);
		cue(SMASH, STRIKE, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.5F);
		for (int i = 0; i < PROCS; i++) {
			cue(SMASH, PROC_START + i * PROC_EVERY, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F + 0.08F * i, 0.5F);
		}
		cue(KO, 0.0F, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.7F, 1.0F);
		cue(KO, 0.0F, SoundEvents.IRON_GOLEM_ATTACK, 0.6F, 0.6F);
		cue(KO, FREEZE, SoundEvents.ENDERMAN_DEATH, 0.8F, 0.6F);
		cue(KO, FREEZE, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 0.6F);
		cue(KO, BLAST_AT, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.8F);
		cue(KO, BLAST_AT, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7F, 0.7F);
		cue(KO, GAME_AT, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.6F);
		cue(REVEAL, 0.0F, SoundEvents.TOTEM_USE, 1.1F, 0.4F);
		cues.sort((a, b) -> Float.compare(a.at(), b.at()));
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
		this.skin = Sprites.playerSkin();
		this.playerName = minecraft.player == null ? "" : minecraft.player.getName().getString();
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

	private float strikeTime() {
		return clock.start(SMASH) + STRIKE;
	}

	private float procTime(int proc) {
		return clock.start(SMASH) + PROC_START + proc * PROC_EVERY;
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

	/** The Seraph's damage percent: small hits on the shield, real ones after it, 999 % at the end. */
	private float percentAt(float t) {
		float percent = 0.0F;
		for (int i = 0; i < SWINGS.length; i++) {
			if (t >= hitTime(i)) {
				percent += HIT_DAMAGE[i];
			}
		}
		if (t >= strikeTime()) {
			percent += STRIKE_DAMAGE;
		}
		int procs = procsBy(t);
		if (procs > 0) {
			percent += (999.0F - percent) * procs / PROCS;
		}
		return Math.min(999.0F, percent);
	}

	/** The percent as the counter shows it: it runs up over a tenth of a second after each hit. */
	private float shownPercent(float t) {
		float sum = 0.0F;
		for (int i = 0; i < 6; i++) {
			sum += percentAt(t - i * 0.02F);
		}
		return sum / 6.0F;
	}

	/** Seconds since the last hit on the Seraph, or a large number. */
	private float sinceLastHit(float t) {
		float last = -100.0F;
		for (int i = 0; i < SWINGS.length; i++) {
			if (t >= hitTime(i)) {
				last = hitTime(i);
			}
		}
		if (t >= strikeTime()) {
			last = strikeTime();
		}
		for (int i = 0; i < PROCS; i++) {
			if (t >= procTime(i)) {
				last = procTime(i);
			}
		}
		return t - last;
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

	// ----- Where everyone is -----

	private float playerX(float t, int part) {
		if (part >= REVEAL) {
			return PLAYER_REVEAL;
		}
		if (part == FIGHT) {
			return PLAYER_HOME + (PLAYER_FIGHT - PLAYER_HOME) * easeInOut(clock.since(FIGHT, t) / DASH);
		}
		return part == KO ? PLAYER_FIGHT : PLAYER_HOME;
	}

	/** The Seraph's x in the fight: pushed back a little by every hit, then it lunges at you. */
	private static float fightBossX(float fight) {
		float x = BOSS_HOME;
		for (int i = 0; i < SWINGS.length; i++) {
			float since = fight - SWINGS[i] - SWING_IMPACT;
			if (since >= 0.0F) {
				x += KNOCKBACK * FxMath.easeOutCubic(FxMath.clamp01(since / 0.12F));
			}
		}
		return x - 10.0F * easeInOut((fight - LUNGE) / 0.3F);
	}

	private Spot bossSpot(float t, int part) {
		if (part == STANDOFF) {
			return new Spot(BOSS_HOME, FLOOR, 0.0F, 1.0F, true);
		}
		if (part == FIGHT) {
			return new Spot(fightBossX(clock.since(FIGHT, t)), FLOOR, 0.0F, 1.0F, true);
		}
		if (part != KO) {
			return new Spot(0.0F, FLOOR, 0.0F, 1.0F, false);
		}
		float k = clock.since(KO, t);
		float startX = fightBossX(clock.length(FIGHT));
		if (k < FREEZE) {
			// Frozen in the air just after the hit, drifting in slow motion.
			float f = k / FREEZE;
			return new Spot(startX + 5.0F * f, FLOOR - 8.0F - 6.0F * f, -0.45F - 0.15F * f, 1.0F, true);
		}
		float u = (k - FREEZE) / LAUNCH;
		if (u >= 1.0F) {
			return new Spot(0.0F, FLOOR, 0.0F, 1.0F, false);
		}
		float pull = (float) Math.pow(u, 1.5);
		float x0 = startX + 5.0F;
		float y0 = FLOOR - 14.0F;
		return new Spot(x0 + (352.0F - x0) * pull, y0 + (-70.0F - y0) * pull, -0.6F - 16.0F * (k - FREEZE), 1.0F - 0.55F * u, true);
	}

	private Camera arenaCamera(float t, int part) {
		float shake = 0.0F;
		Camera camera;
		if (part == STANDOFF) {
			float f = FxMath.easeOutCubic(clock.local(STANDOFF, t));
			camera = new Camera(160.0F, 96.0F - 6.0F * f, 1.4F - 0.4F * f, 0.0F, 0.0F);
		} else if (part == FIGHT) {
			float fight = clock.since(FIGHT, t);
			float dash = easeInOut(fight / DASH);
			float charge = easeInOut((fight - CHARGE) / 0.42F);
			camera = new Camera(160.0F + 40.0F * dash, 92.0F + 4.0F * dash, 1.0F + 0.18F * dash + 0.12F * charge, 0.0F, 0.0F);
			for (int i = 0; i < SWINGS.length; i++) {
				float since = t - hitTime(i);
				if (since >= 0.0F && since < 0.16F) {
					shake = Math.max(shake, (i == SHIELD_HITS - 1 ? 3.0F : 1.6F) * (1.0F - since / 0.16F));
				}
			}
			if (fight >= CHARGE) {
				shake = Math.max(shake, 0.5F);
			}
		} else if (part == KO) {
			float k = clock.since(KO, t);
			if (k < FREEZE) {
				Spot boss = bossSpot(t, part);
				camera = new Camera(boss.x(), boss.feet() - BOSS_PIVOT * PPB, 1.25F + 0.4F * FxMath.easeOutCubic(k / FREEZE), 0.0F, 0.0F);
				shake = k < 0.12F ? 4.0F * (1.0F - k / 0.12F) : 0.0F;
			} else {
				float back = FxMath.easeOutCubic(FxMath.clamp01((k - FREEZE) / 0.18F));
				float fromX = fightBossX(clock.length(FIGHT)) + 5.0F;
				float fromY = FLOOR - 14.0F - BOSS_PIVOT * PPB;
				camera = new Camera(fromX + (160.0F - fromX) * back, fromY + (90.0F - fromY) * back, 1.65F - 0.65F * back, 0.0F, 0.0F);
				if (k >= BLAST_AT && k < BLAST_AT + 0.5F) {
					shake = 5.0F * (1.0F - (k - BLAST_AT) / 0.5F);
				}
			}
		} else {
			camera = Camera.STILL;
		}
		if (shake <= 0.0F) {
			return camera;
		}
		int frame = (int) (t * 60.0F);
		return new Camera(camera.x(), camera.y(), camera.zoom(), shake * (Shapes.hash(frame) - 0.5F) * 2.0F,
				shake * (Shapes.hash(frame + 9) - 0.5F) * 2.0F);
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t) || skin == null) {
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

		frame.push(graphics);
		frame.clip(graphics);
		if (part == CUTIN) {
			drawCutIn(graphics, font, frame, minecraft, t, cover);
		} else if (part == SMASH) {
			drawSmash(graphics, font, frame, minecraft, t, cover);
		} else {
			drawArena(graphics, frame, minecraft, font, t, cover, part);
		}
		if (part >= STANDOFF && part <= KO) {
			drawPercentHud(graphics, font, t, cover, part);
		}
		drawCaptions(graphics, font, t, cover, part);
		if (config.screenFlash) {
			drawFlashes(graphics, t, cover, part);
		}

		float sinceBlast = clock.since(KO, t) - BLAST_AT;
		if (!blastBurst && part == KO && sinceBlast >= 0.0F && config.confetti) {
			blastBurst = true;
			confetti.burst(frame.screenX(300.0F), frame.screenY(14.0F), 90, new int[] {VOID, VOID_LIGHT, 0xFFFFFF, SHIELD}, 1.1F);
		}
		float sinceReveal = clock.sinceReveal(t);
		if (sinceReveal >= 0.0F) {
			float alpha = clock.revealVisibility(t) * cover;
			if (!revealBurst && config.confetti) {
				revealBurst = true;
				int[] palette = {VOID, VOID_LIGHT, 0xFFFFFF, GOLD};
				confetti.burst(frame.screenX(208.0F), frame.screenY(60.0F), 130, palette, 1.3F);
				confetti.rain(width, 60, palette);
			}
			float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.6F));
			float itemX = 300.0F + (208.0F - 300.0F) * rise;
			float itemY = 12.0F + (58.0F - 12.0F) * rise;
			SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, 38.0F, 208.0F, 90.0F, alpha, VOID_LIGHT,
					"Voidgloom Seraph", true, config.lightRays);
		}
		frame.unclip(graphics);
		frame.pop(graphics);

		if (!preview && part < PARTS.length - 1) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	/** Draws a model at a stage point, through the camera, in screen coordinates as the entity renderer wants them. */
	private static void model(GuiGraphicsExtractor graphics, SceneFrame frame, Camera camera, HumanoidRenderState state, float x, float y,
			float pixelsPerBlock, float yaw, float pitch, float roll, float pivot, float reach) {
		if (state == null) {
			return;
		}
		Models3D.draw(graphics, state, frame.screenX(camera.viewX(x)), frame.screenY(camera.viewY(y)), pixelsPerBlock * camera.zoom() * frame.scale,
				yaw, pitch, roll, pivot, reach);
	}

	private static void mainArmPose(HumanoidRenderState state, HumanoidModel.ArmPose pose) {
		if (state.mainArm == HumanoidArm.LEFT) {
			state.leftArmPose = pose;
		} else {
			state.rightArmPose = pose;
		}
	}

	// ----- The versus screen -----

	private void drawCutIn(GuiGraphicsExtractor graphics, Font font, SceneFrame frame, Minecraft minecraft, float t, float alpha) {
		float c = clock.since(CUTIN, t);
		float slide = FxMath.easeOutCubic(FxMath.clamp01(c / 0.28F));
		float slam = c >= 0.3F && c < 0.5F ? 3.0F * (1.0F - (c - 0.3F) / 0.2F) : 0.0F;
		float jitter = slam * (Shapes.hash((int) (t * 60.0F)) - 0.5F);
		float left = -200.0F * (1.0F - slide) + jitter;
		float right = 200.0F * (1.0F - slide) - jitter;

		// Your side: blue, its lines rushing to the right; the Seraph's: void purple, rushing left.
		Sprites.quad(graphics, left - 20.0F, 0.0F, left + 188.0F, 0.0F, left + 136.0F, 180.0F, left - 20.0F, 180.0F, FxMath.argb(alpha, 0x141C52));
		Sprites.quad(graphics, right + 192.0F, 0.0F, right + 340.0F, 0.0F, right + 340.0F, 180.0F, right + 140.0F, 180.0F, FxMath.argb(alpha, 0x3E0A36));
		for (int i = 0; i < 34; i++) {
			float length = 18.0F + 50.0F * Shapes.hash(i * 7 + 2);
			float y = Shapes.hash(i * 7 + 1) * 180.0F;
			float edge = 188.0F - 52.0F * y / 180.0F;
			float x = (Shapes.hash(i * 7 + 3) * 260.0F + c * 520.0F) % 260.0F - 60.0F;
			float x1 = Math.min(left + x, left + edge);
			float x2 = Math.min(left + x + length, left + edge);
			if (x2 > x1) {
				graphics.fill(Math.round(x1), Math.round(y), Math.round(x2), Math.round(y) + 1, FxMath.argb(alpha * 0.5F, 0x4A64D8));
			}
			float ry = Shapes.hash(i * 7 + 4) * 180.0F;
			float redge = 192.0F - 52.0F * ry / 180.0F;
			float rx = 320.0F - ((Shapes.hash(i * 7 + 5) * 260.0F + c * 520.0F) % 260.0F - 60.0F);
			float rx1 = Math.max(right + rx - length, right + redge);
			float rx2 = Math.max(right + rx, right + redge);
			if (rx2 > rx1) {
				graphics.fill(Math.round(rx1), Math.round(ry), Math.round(rx2), Math.round(ry) + 1, FxMath.argb(alpha * 0.5F, 0xB03A90));
			}
		}

		// The fighters, big, each on its side.
		HumanoidRenderState you = Models3D.player(minecraft);
		if (you != null) {
			you.ageInTicks = t * 20.0F;
			model(graphics, frame, Camera.STILL, you, 74.0F + left, 102.0F, 64.0F, 0.6F, 0.06F, 0.0F, PLAYER_PIVOT, 1.9F);
		}
		EndermanRenderState seraph = Models3D.enderman(minecraft);
		if (seraph != null) {
			seraph.ageInTicks = t * 20.0F;
			seraph.isCreepy = true;
			model(graphics, frame, Camera.STILL, seraph, 252.0F + right, 98.0F, 44.0F, -0.6F, 0.06F, 0.0F, BOSS_PIVOT, 1.9F);
		}

		// The line between the two sides, crackling.
		if (slide > 0.05F) {
			float a = alpha * slide;
			Sprites.bar(graphics, 191.0F, -2.0F, 137.0F, 182.0F, 6.0F, FxMath.argb(0.3F * a, 0xFFFFFF));
			Sprites.bar(graphics, 191.0F, -2.0F, 137.0F, 182.0F, 2.0F, FxMath.argb(a, 0xFFFFFF));
			int seed = (int) (t * 20.0F);
			float px = 191.0F;
			float py = -2.0F;
			for (int i = 1; i <= 8; i++) {
				float f = i / 8.0F;
				float nx = 191.0F - 54.0F * f + (i < 8 ? (Shapes.hash(seed * 13 + i) - 0.5F) * 10.0F : 0.0F);
				float ny = -2.0F + 184.0F * f;
				Sprites.bar(graphics, px, py, nx, ny, 1.0F, FxMath.argb(0.8F * a, VOID_LIGHT));
				px = nx;
				py = ny;
			}
		}

		// Names.
		String name = playerName.isEmpty() ? Component.translatable("rngdropfx.voidgloom.you").getString() : playerName;
		smashText(graphics, font, name.toUpperCase(Locale.ROOT), 70.0F + left, 162.0F, 1.5F, 0xFFFFFF, 0x6A86FF, alpha * slide, 0.2F);
		smashText(graphics, font, "VOIDGLOOM SERAPH", 250.0F + right, 16.0F, 1.1F, 0xFFE6FA, VOID_LIGHT, alpha * slide, 0.2F);

		// VS slams in between them.
		if (c >= 0.3F) {
			float v = FxMath.clamp01((c - 0.3F) / 0.14F);
			float scale = 2.6F + 3.4F * (1.0F - FxMath.easeOutCubic(v));
			ring(graphics, 164.0F, 90.0F, c - 0.36F, 0.0F, 0.45F, 70.0F, GOLD, alpha, 1.0F);
			smashText(graphics, font, "VS", 164.0F, 90.0F, scale, GOLD, 0xC0601A, alpha * v, 0.18F);
		}
	}

	// ----- The arena -----

	private void drawArena(GuiGraphicsExtractor graphics, SceneFrame frame, Minecraft minecraft, Font font, float t, float alpha, int part) {
		Camera camera = arenaCamera(t, part);
		float fight = clock.since(FIGHT, t);
		float k = clock.since(KO, t);
		Spot boss = bossSpot(t, part);
		float playerX = playerX(t, part);

		drawSky(graphics, t, alpha);
		camera.push(graphics);
		drawPlatform(graphics, t, alpha);
		if (part < REVEAL) {
			shadow(graphics, playerX, 13.0F, alpha);
		}
		if (boss.visible()) {
			float lift = FxMath.clamp01((FLOOR - boss.feet()) / 60.0F);
			shadow(graphics, boss.x(), 16.0F * (1.0F - 0.5F * lift), alpha * (1.0F - lift));
		}
		graphics.pose().popMatrix();

		if (part == KO && k < FREEZE) {
			drawFreezeBackdrop(graphics, camera, boss, t, k, alpha);
		}
		if (part >= REVEAL) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
					FxMath.argb(0.55F * FxMath.clamp01(clock.sinceReveal(t) / 0.5F) * alpha, 0x05020A));
		}

		// The Seraph.
		if (boss.visible()) {
			EndermanRenderState seraph = Models3D.enderman(minecraft);
			if (seraph != null) {
				seraph.ageInTicks = t * 20.0F;
				seraph.isCreepy = part == KO || (part == FIGHT && fight >= SWINGS[SHIELD_HITS - 1]);
				if (part == FIGHT) {
					for (int i = SHIELD_HITS; i < SWINGS.length; i++) {
						float since = t - hitTime(i);
						seraph.hasRedOverlay |= since >= 0.0F && since < 0.16F;
					}
					float stun = fight - SWINGS[SHIELD_HITS - 1] - SWING_IMPACT;
					if (stun > 0.1F && fight < STUN_END) {
						seraph.yRot = 32.0F * (float) Math.sin(t * 11.0F);
						seraph.xRot = 18.0F;
					}
					if (fight >= LUNGE) {
						seraph.attackTime = FxMath.clamp01((fight - LUNGE) / 0.3F);
					}
				}
				if (part == KO) {
					seraph.hasRedOverlay = k < FREEZE + 0.1F;
					seraph.xRot = -25.0F;
				}
				model(graphics, frame, camera, seraph, boss.x(), boss.feet() - BOSS_PIVOT * PPB * boss.size(), PPB * boss.size(), -FACE_RIGHT,
						VIEW_PITCH, boss.roll(), BOSS_PIVOT, 1.8F);
			}
		}

		// You.
		HumanoidRenderState you = Models3D.player(minecraft);
		if (you != null) {
			you.ageInTicks = t * 20.0F;
			float yaw = FACE_RIGHT;
			if (part == FIGHT) {
				if (fight < DASH) {
					you.walkAnimationSpeed = 1.0F;
					you.walkAnimationPos = fight * 26.0F;
				}
				for (float swing : SWINGS) {
					float progress = swingProgress(fight - swing);
					if (progress > 0.0F) {
						you.attackTime = progress;
					}
				}
				if (fight >= CHARGE) {
					mainArmPose(you, HumanoidModel.ArmPose.THROW_TRIDENT);
				}
			} else if (part == KO) {
				you.attackTime = k < FREEZE ? 0.72F : 0.0F;
			} else if (part >= REVEAL) {
				yaw = 0.42F + 0.14F * (float) Math.sin(t * 1.3F);
				mainArmPose(you, HumanoidModel.ArmPose.THROW_TRIDENT);
			}
			if (part >= REVEAL) {
				model(graphics, frame, camera, you, playerX, REVEAL_FEET - PLAYER_PIVOT * REVEAL_PPB, REVEAL_PPB, yaw, -0.08F, 0.0F, PLAYER_PIVOT, 2.1F);
			} else {
				model(graphics, frame, camera, you, playerX, FLOOR - PLAYER_PIVOT * PPB, PPB, yaw, VIEW_PITCH, 0.0F, PLAYER_PIVOT, 2.1F);
			}
		}

		camera.push(graphics);
		if (part == FIGHT || part == STANDOFF) {
			drawShield(graphics, t, boss, alpha);
		}
		if (part == FIGHT) {
			drawFightEffects(graphics, font, t, fight, boss, playerX, alpha);
		}
		if (part == KO) {
			drawLaunch(graphics, k, alpha);
		}
		graphics.pose().popMatrix();
		if (part == KO && k >= BLAST_AT) {
			drawBlast(graphics, k - BLAST_AT, alpha);
		}
	}

	private static void shadow(GuiGraphicsExtractor graphics, float x, float radius, float alpha) {
		if (alpha <= 0.02F) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, FLOOR + 0.5F);
		graphics.pose().scale(1.0F, 0.28F);
		Shapes.softDisc(graphics, 0.0F, 0.0F, radius, FxMath.argb(0.5F * alpha, 0x000000), 2);
		graphics.pose().popMatrix();
	}

	/** Deep space over the End: a slow vortex of portal dust, stars, far islands. */
	private static void drawSky(GuiGraphicsExtractor graphics, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		graphics.fillGradient(0, 0, w, h, FxMath.argb(alpha, 0x04020A), FxMath.argb(alpha, 0x1C0B33));
		Shapes.softDisc(graphics, 160.0F, 62.0F, 90.0F, FxMath.argb(0.05F * alpha, VOID), 3);
		Shapes.softDisc(graphics, 160.0F, 62.0F, 46.0F, FxMath.argb(0.06F * alpha, 0x2BD4C4), 3);
		for (int i = 0; i < 90; i++) {
			double angle = i * 0.37 + t * 0.25;
			float radius = 6.0F + i * 1.35F;
			float x = 160.0F + (float) Math.cos(angle) * radius * 1.7F;
			float y = 62.0F + (float) Math.sin(angle) * radius * 0.5F;
			int color = Shapes.hash(i + 40) < 0.5F ? VOID_LIGHT : 0x7FF0E6;
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(0.45F * alpha * (1.0F - i / 90.0F), color));
		}
		for (int i = 0; i < 70; i++) {
			float x = Shapes.hash(i * 3 + 1) * SceneFrame.WIDTH;
			float y = Shapes.hash(i * 3 + 2) * 150.0F;
			float twinkle = 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(t * (1.0F + Shapes.hash(i) * 2.0F) + i));
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * twinkle * 0.7F, 0xFFFFFF));
		}
		int island = FxMath.argb(alpha, 0x140A22);
		Sprites.quad(graphics, 4.0F, 92.0F, 56.0F, 88.0F, 50.0F, 100.0F, 12.0F, 102.0F, island);
		Sprites.triangle(graphics, 12.0F, 102.0F, 50.0F, 100.0F, 30.0F, 118.0F, island);
		Sprites.quad(graphics, 272.0F, 74.0F, 318.0F, 72.0F, 312.0F, 82.0F, 278.0F, 84.0F, island);
		Sprites.triangle(graphics, 278.0F, 84.0F, 312.0F, 82.0F, 298.0F, 98.0F, island);
	}

	/** The floating platform the two fight on: an End stone slab with glowing veins underneath. */
	private static void drawPlatform(GuiGraphicsExtractor graphics, float t, float alpha) {
		Shapes.softDisc(graphics, 160.0F, 150.0F, 120.0F, FxMath.argb(0.05F * alpha, VOID), 3);
		Sprites.quad(graphics, 56.0F, 118.0F, 264.0F, 118.0F, 286.0F, 132.0F, 34.0F, 132.0F, FxMath.argb(alpha, 0x2E2446));
		for (int i = 1; i < 12; i++) {
			Sprites.bar(graphics, 56.0F + i * 208.0F / 12.0F, 118.0F, 34.0F + i * 252.0F / 12.0F, 132.0F, 0.5F, FxMath.argb(0.3F * alpha, 0x4A3B6E));
		}
		Sprites.bar(graphics, 45.0F, 125.0F, 275.0F, 125.0F, 0.5F, FxMath.argb(0.3F * alpha, 0x4A3B6E));
		Sprites.quad(graphics, 34.0F, 132.0F, 286.0F, 132.0F, 278.0F, 141.0F, 42.0F, 141.0F, FxMath.argb(alpha, 0x1A1328));
		Sprites.quad(graphics, 42.0F, 141.0F, 278.0F, 141.0F, 198.0F, 178.0F, 122.0F, 178.0F, FxMath.argb(alpha, 0x0E0A18));
		float pulse = 0.6F + 0.4F * (float) Math.sin(t * 3.0F);
		for (int i = 0; i < 7; i++) {
			float x1 = 60.0F + i * 33.0F;
			float x2 = 140.0F + i * 7.0F;
			Sprites.bar(graphics, x1, 141.0F, x2, 172.0F, 0.8F, FxMath.argb(0.45F * pulse * alpha, VOID_LIGHT));
		}
		Sprites.bar(graphics, 34.0F, 132.0F, 286.0F, 132.0F, 1.0F, FxMath.argb(0.9F * alpha, 0x9A7AE0));
		Sprites.bar(graphics, 56.0F, 118.0F, 264.0F, 118.0F, 0.6F, FxMath.argb(0.5F * alpha, 0x6E58A8));
	}

	/** The Hits shield: a pink bubble around the Seraph that flashes on every hit and shatters with the third. */
	private void drawShield(GuiGraphicsExtractor graphics, float t, Spot boss, float alpha) {
		float centerY = boss.feet() - BOSS_PIVOT * PPB;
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
			for (int i = 0; i < 44; i++) {
				double angle = Math.PI * 2.0 * i / 44.0 + t * 0.6;
				float px = boss.x() + (float) Math.cos(angle) * 27.0F;
				float py = centerY + (float) Math.sin(angle) * 46.0F;
				Shapes.disc(graphics, px, py, 1.2F + flash, FxMath.argb(alpha * (0.5F * pulse + 0.5F * flash), FxMath.mix(SHIELD, 0xFFFFFF, flash)));
			}
			graphics.pose().pushMatrix();
			graphics.pose().translate(boss.x(), centerY);
			graphics.pose().scale(0.6F, 1.0F);
			Shapes.softDisc(graphics, 0.0F, 0.0F, 44.0F, FxMath.argb((0.07F + 0.15F * flash) * alpha, SHIELD), 3);
			graphics.pose().popMatrix();
		} else if (broken < 0.8F) {
			float f = broken / 0.8F;
			for (int i = 0; i < 30; i++) {
				double angle = Math.PI * 2.0 * i / 30.0 + i * 0.3;
				float distance = 28.0F + 46.0F * FxMath.easeOutCubic(f) * (0.5F + 0.5F * Shapes.hash(i + 700));
				float px = boss.x() + (float) Math.cos(angle) * distance;
				float py = centerY + (float) Math.sin(angle) * distance * 1.4F + 30.0F * f * f;
				Sprites.triangle(graphics, px, py - 2.2F, px + 2.2F, py + 1.6F, px - 1.6F, py + 1.1F, FxMath.argb(alpha * (1.0F - f), 0xFF9CE4));
			}
		}
	}

	/** Hit sparks, damage numbers, the stun stars and the glints of the charged smash. */
	private void drawFightEffects(GuiGraphicsExtractor graphics, Font font, float t, float fight, Spot boss, float playerX, float alpha) {
		float chest = FLOOR - 1.35F * PPB;
		for (int i = 0; i < SWINGS.length; i++) {
			float since = t - hitTime(i);
			float x = boss.x() - 16.0F + (Shapes.hash(i * 5 + 1) - 0.5F) * 8.0F;
			float y = chest - 6.0F + (Shapes.hash(i * 5 + 2) - 0.5F) * 16.0F;
			hitSpark(graphics, x, y, since, i < SHIELD_HITS ? 12.0F : 16.0F, i < SHIELD_HITS ? SHIELD : 0xFFB13B, alpha, i);
			if (since >= 0.0F && since < 0.8F) {
				long value = 600_000L + (long) (Shapes.hash(i * 17 + 3) * 2_400_000L);
				String text = "✧" + String.format(Locale.ROOT, "%,d", value) + "✧";
				float scale = 0.62F * (since < 0.1F ? 1.0F + 0.6F * (1.0F - since / 0.1F) : 1.0F);
				float a = alpha * (1.0F - FxMath.clamp01((since - 0.45F) / 0.35F));
				// Beside the Seraph, away from you and below the words over its head.
				float nx = boss.x() + 34.0F + Shapes.hash(i * 17 + 4) * 16.0F;
				float ny = FLOOR - 66.0F + Shapes.hash(i * 17 + 5) * 24.0F - since * 14.0F;
				float width = font.width(text) * scale;
				DropAnimation.drawChars(graphics, font, text, nx - width / 2.0F, ny, scale, false, a, 0.0F, t,
						(index, center) -> Sprites.CRIT_COLORS[index % Sprites.CRIT_COLORS.length]);
			}
		}

		// Stunned after the shield broke: stars circle its head.
		float stun = fight - SWINGS[SHIELD_HITS - 1] - SWING_IMPACT;
		if (stun > 0.05F && fight < STUN_END + 0.1F) {
			float a = alpha * FxMath.clamp01((stun - 0.05F) / 0.1F) * (1.0F - FxMath.clamp01((fight - STUN_END) / 0.1F));
			float headY = boss.feet() - 2.95F * PPB - 3.0F;
			for (int i = 0; i < 3; i++) {
				double angle = t * 7.0 + i * Math.PI * 2.0 / 3.0;
				float sx = boss.x() + (float) Math.cos(angle) * 12.0F;
				float sy = headY + (float) Math.sin(angle) * 3.0F;
				sparkle(graphics, sx, sy, 3.2F, FxMath.argb(a, 0xFFE95A));
			}
		}

		// The smash charges: light gathers around you and glints flash on the blade.
		if (fight >= CHARGE) {
			float charge = FxMath.clamp01((fight - CHARGE) / 0.42F);
			float centerY = FLOOR - PLAYER_PIVOT * PPB;
			for (int i = 0; i < 16; i++) {
				float phase = (fight * 2.4F + Shapes.hash(i * 3 + 11)) % 1.0F;
				double angle = Math.PI * 2.0 * Shapes.hash(i * 3 + 12);
				float distance = 34.0F * (1.0F - phase);
				float px = playerX + (float) Math.cos(angle) * distance;
				float py = centerY + (float) Math.sin(angle) * distance * 1.2F;
				graphics.fill(Math.round(px), Math.round(py), Math.round(px) + 1, Math.round(py) + 1, FxMath.argb(alpha * phase * charge, 0xFFFFFF));
			}
			float glint = (fight * 6.0F) % 1.0F;
			sparkle(graphics, playerX + 4.0F, FLOOR - 2.6F * PPB, 3.0F + 6.0F * (1.0F - glint), FxMath.argb(alpha * (1.0F - glint), 0xFFFFFF));
			Shapes.softDisc(graphics, playerX, centerY, 20.0F + 6.0F * charge, FxMath.argb(0.08F * charge * alpha, 0xFFF4C0), 2);
		}

		// Little puffs of dust kicked up behind your feet as you dash.
		if (fight < DASH + 0.3F) {
			for (int i = 0; i < 5; i++) {
				float at = (i + 0.5F) * DASH / 5.0F;
				float since = fight - at;
				if (since < 0.0F || since > 0.28F) {
					continue;
				}
				float fade = 1.0F - since / 0.28F;
				float x = PLAYER_HOME + (PLAYER_FIGHT - PLAYER_HOME) * easeInOut(at / DASH) - 5.0F - since * 16.0F;
				float y = FLOOR - 1.5F - since * 10.0F;
				for (int j = 0; j < 3; j++) {
					float px = x - j * 2.5F + (Shapes.hash(i * 9 + j) - 0.5F) * 3.0F;
					float py = y - (Shapes.hash(i * 9 + j + 4)) * 3.0F;
					Shapes.disc(graphics, px, py, 1.0F + since * 5.0F, FxMath.argb(0.3F * fade * alpha, 0xD8CCF0));
				}
			}
		}
	}

	/** The KO freeze: everything but the two fighters turns into a red spinning burst. */
	private static void drawFreezeBackdrop(GuiGraphicsExtractor graphics, Camera camera, Spot boss, float t, float k, float alpha) {
		float in = FxMath.clamp01(k / 0.08F);
		float cx = camera.viewX(boss.x());
		float cy = camera.viewY(boss.feet() - BOSS_PIVOT * PPB);
		graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.82F * in * alpha, 0x12030A));
		burst(graphics, cx, cy, t * 0.7F, 18, 0x9A1030, 0x3A0A40, 0.55F * in * alpha);
		Shapes.softDisc(graphics, cx, cy, 36.0F, FxMath.argb(0.07F * in * alpha, 0xFFFFFF), 2);
		// The big spark of the hit that sent it flying.
		hitSpark(graphics, cx - 14.0F, cy + 4.0F, k, 34.0F, 0xFFE95A, alpha, 99);
	}

	/** Smoke behind the Seraph as it flies off. */
	private void drawLaunch(GuiGraphicsExtractor graphics, float k, float alpha) {
		if (k < FREEZE) {
			return;
		}
		for (int i = 0; i < 16; i++) {
			float at = FREEZE + i * LAUNCH / 16.0F;
			float age = k - at;
			if (age < 0.0F || age > 0.7F) {
				continue;
			}
			Spot spot = bossSpot(clock.start(KO) + at, KO);
			if (!spot.visible()) {
				continue;
			}
			float y = spot.feet() - BOSS_PIVOT * PPB * spot.size();
			float fade = 1.0F - age / 0.7F;
			Shapes.softDisc(graphics, spot.x(), y, (4.0F + age * 18.0F) * spot.size(), FxMath.argb(0.4F * fade * alpha, 0xD8C8F0), 2);
			if (i % 3 == 0) {
				sparkle(graphics, spot.x(), y, 4.0F * fade, FxMath.argb(fade * alpha, 0xFFFFFF));
			}
		}
	}

	/** The KO burst where the Seraph left the screen: a cone of light from the corner. */
	private static void drawBlast(GuiGraphicsExtractor graphics, float since, float alpha) {
		if (since > 0.9F) {
			return;
		}
		float ox = 318.0F;
		float oy = -4.0F;
		float grow = FxMath.easeOutCubic(FxMath.clamp01(since / 0.22F));
		float fade = 1.0F - FxMath.clamp01((since - 0.25F) / 0.65F);
		double direction = Math.atan2(96.0, -160.0);
		float[] spread = {0.5F, 0.32F, 0.12F};
		int[] colors = {VOID, VOID_LIGHT, 0xFFFFFF};
		float[] alphas = {0.45F, 0.6F, 0.9F};
		for (int layer = 0; layer < 3; layer++) {
			float length = 300.0F * grow * (1.0F - 0.15F * layer);
			for (int side = -1; side <= 1; side += 2) {
				double edge = direction + side * spread[layer];
				Sprites.triangle(graphics, ox, oy, ox + (float) Math.cos(direction) * length, oy + (float) Math.sin(direction) * length,
						ox + (float) Math.cos(edge) * length, oy + (float) Math.sin(edge) * length, FxMath.argb(alphas[layer] * fade * alpha, colors[layer]));
			}
		}
		ring(graphics, ox, oy, since, 0.0F, 0.6F, 120.0F, 0xFFFFFF, alpha, 1.0F);
		ring(graphics, ox, oy, since, 0.1F, 0.7F, 170.0F, VOID_LIGHT, alpha, 1.0F);
		for (int i = 0; i < 24; i++) {
			double angle = direction + (Shapes.hash(i * 5 + 300) - 0.5F) * 1.4F;
			float distance = (40.0F + 180.0F * Shapes.hash(i * 5 + 301)) * grow;
			float px = ox + (float) Math.cos(angle) * distance;
			float py = oy + (float) Math.sin(angle) * distance;
			sparkle(graphics, px, py, 2.0F + 3.0F * Shapes.hash(i * 5 + 302), FxMath.argb(fade * alpha, i % 3 == 0 ? GOLD : 0xFFFFFF));
		}
	}

	// ----- The final smash -----

	private void drawSmash(GuiGraphicsExtractor graphics, Font font, SceneFrame frame, Minecraft minecraft, float t, float alpha) {
		float s = clock.since(SMASH, t);
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		if (s < SHOT_CUT) {
			// You, close up from below, the blade raised; then the strike.
			graphics.fillGradient(0, 0, w, h, FxMath.argb(alpha, 0x0C0620), FxMath.argb(alpha, 0x2A0C44));
			burst(graphics, 236.0F, 70.0F, t, 22, 0x6A2AA8, 0x14082A, alpha * 0.8F);
			speedLines(graphics, 236.0F, 70.0F, t, 0xE8D8FF, alpha);
			HumanoidRenderState you = Models3D.player(minecraft);
			if (you != null) {
				you.ageInTicks = t * 20.0F;
				if (s < STRIKE) {
					mainArmPose(you, HumanoidModel.ArmPose.THROW_TRIDENT);
				} else {
					you.attackTime = 0.2F + 0.6F * FxMath.clamp01((s - STRIKE) / 0.12F);
				}
				float push = 56.0F + 10.0F * FxMath.easeOutCubic(s / SHOT_CUT);
				model(graphics, frame, Camera.STILL, you, 116.0F, 104.0F, push, 0.75F, 0.16F, 0.0F, PLAYER_PIVOT, 2.0F);
			}
			if (s < STRIKE) {
				float glint = (s * 5.0F) % 1.0F;
				sparkle(graphics, 128.0F, 22.0F, 4.0F + 10.0F * (1.0F - glint), FxMath.argb(alpha * (1.0F - glint), 0xFFFFFF));
			}
			// The name of the move on a red band across the screen.
			float band = FxMath.easeOutCubic(FxMath.clamp01((s - 0.04F) / 0.18F));
			float shift = 340.0F * (1.0F - band) - s * 20.0F;
			Sprites.quad(graphics, shift - 40.0F, 142.0F, shift + 360.0F, 128.0F, shift + 360.0F, 154.0F, shift - 40.0F, 168.0F, FxMath.argb(0.92F * alpha, 0xB01020));
			Sprites.bar(graphics, shift - 40.0F, 142.0F, shift + 360.0F, 128.0F, 1.0F, FxMath.argb(alpha, 0xFFFFFF));
			Sprites.bar(graphics, shift - 40.0F, 168.0F, shift + 360.0F, 154.0F, 1.0F, FxMath.argb(alpha, 0xFFFFFF));
			String name = "⫽ " + Component.translatable("rngdropfx.voidgloom.ferocity").getString().toUpperCase(Locale.ROOT) + " ⫽";
			smashText(graphics, font, name, 176.0F + shift * 0.6F, 148.0F, 2.1F, 0xFFFFFF, 0xFF9A9A, alpha * band, 0.25F);
			return;
		}

		// The Seraph, close up, torn by the Ferocity hits.
		float b = s - SHOT_CUT;
		graphics.fillGradient(0, 0, w, h, FxMath.argb(alpha, 0x1A030A), FxMath.argb(alpha, 0x3A0614));
		burst(graphics, 196.0F, 92.0F, t, 20, 0x7A0E24, 0x1A030A, alpha * 0.85F);
		speedLines(graphics, 196.0F, 92.0F, t, 0xFFC8C8, alpha);
		float tremble = sinceLastHit(t) < 0.06F ? 1.0F : 0.3F;
		int seed = (int) (t * 60.0F);
		float jx = tremble * (Shapes.hash(seed) - 0.5F) * 3.0F;
		float jy = tremble * (Shapes.hash(seed + 5) - 0.5F) * 3.0F;
		EndermanRenderState seraph = Models3D.enderman(minecraft);
		if (seraph != null) {
			seraph.ageInTicks = t * 20.0F;
			seraph.isCreepy = true;
			seraph.hasRedOverlay = sinceLastHit(t) < 0.04F || b < 0.06F;
			seraph.xRot = -10.0F;
			float push = 40.0F + 6.0F * FxMath.clamp01(b / 0.8F);
			model(graphics, frame, Camera.STILL, seraph, 196.0F + jx, 94.0F + jy, push, -0.65F, 0.08F, 0.06F * jx, BOSS_PIVOT, 1.8F);
		}
		for (int i = 0; i < PROCS; i++) {
			float since = t - procTime(i);
			if (since < 0.0F || since > 0.62F) {
				continue;
			}
			if (since <= 0.24F) {
				float grow = FxMath.clamp01(since / 0.05F);
				float fade = 1.0F - FxMath.clamp01((since - 0.08F) / 0.16F);
				double angle = -0.9 + 1.8 * Shapes.hash(i * 13 + 17) + (i % 2 == 0 ? 0.0 : Math.PI);
				float cx = 196.0F + (Shapes.hash(i * 13 + 19) - 0.5F) * 30.0F;
				float cy = 84.0F + (Shapes.hash(i * 13 + 20) - 0.5F) * 60.0F;
				float dx = (float) Math.cos(angle) * 180.0F;
				float dy = (float) Math.sin(angle) * 180.0F;
				float x1 = cx - dx;
				float y1 = cy - dy;
				float x2 = x1 + 2.0F * dx * grow;
				float y2 = y1 + 2.0F * dy * grow;
				Sprites.bar(graphics, x1, y1, x2, y2, 6.0F, FxMath.argb(alpha * fade * 0.3F, FEROCITY_RED));
				Sprites.bar(graphics, x1, y1, x2, y2, 2.4F, FxMath.argb(alpha * fade, FEROCITY_RED));
				Sprites.bar(graphics, x1, y1, x2, y2, 0.8F, FxMath.argb(alpha * fade, 0xFFFFFF));
				hitSpark(graphics, cx, cy, since, 14.0F, FEROCITY_RED, alpha, i + 20);
			}
			long value = 900_000L + (long) (Shapes.hash(i * 17 + 30) * 3_600_000L);
			String text = String.format(Locale.ROOT, "%,d", value);
			float a = alpha * (1.0F - FxMath.clamp01((since - 0.3F) / 0.32F));
			float scale = 0.72F * (since < 0.08F ? 1.0F + 0.5F * (1.0F - since / 0.08F) : 1.0F);
			float tx = 196.0F + (i % 2 == 0 ? -82.0F : 82.0F);
			float ty = 28.0F + (i / 2) * 13.0F - since * 6.0F;
			float width = font.width(text) * scale;
			DropAnimation.drawChars(graphics, font, text, tx - width / 2.0F, ty, scale, false, a, 0.0F, t,
					(index, center) -> index % 2 == 0 ? FEROCITY_RED : 0xFF7A7A);
		}
		int procs = procsBy(t);
		if (procs > 0) {
			String text = "⫽ " + Component.translatable("rngdropfx.voidgloom.ferocity").getString() + " ×" + procs;
			float pop = 1.0F + 0.25F * (1.0F - FxMath.clamp01(sinceLastHit(t) / 0.1F));
			smashText(graphics, font, text, 74.0F, 18.0F, 1.3F * pop, 0xFFFFFF, FEROCITY_RED, alpha, 0.2F);
		}
	}

	/** Wedges turning around a point, two colours in turn: the background of a big moment. */
	private static void burst(GuiGraphicsExtractor graphics, float cx, float cy, float t, int rays, int light, int dark, float alpha) {
		for (int i = 0; i < rays; i++) {
			double a1 = Math.PI * 2.0 * i / rays + t * 0.5;
			double a2 = a1 + Math.PI / rays;
			float reach = 400.0F;
			Sprites.triangle(graphics, cx, cy, cx + (float) Math.cos(a1) * reach, cy + (float) Math.sin(a1) * reach, cx + (float) Math.cos(a2) * reach,
					cy + (float) Math.sin(a2) * reach, FxMath.argb(alpha, i % 2 == 0 ? light : dark));
		}
	}

	/** Thin lines rushing out from a point. */
	private static void speedLines(GuiGraphicsExtractor graphics, float cx, float cy, float t, int color, float alpha) {
		for (int i = 0; i < 40; i++) {
			double angle = Math.PI * 2.0 * Shapes.hash(i * 3 + 500);
			float phase = (t * 2.2F + Shapes.hash(i * 3 + 501)) % 1.0F;
			float r1 = 40.0F + 260.0F * phase;
			float r2 = r1 + 30.0F + 40.0F * Shapes.hash(i * 3 + 502);
			Sprites.bar(graphics, cx + (float) Math.cos(angle) * r1, cy + (float) Math.sin(angle) * r1, cx + (float) Math.cos(angle) * r2,
					cy + (float) Math.sin(angle) * r2, 0.8F, FxMath.argb(0.5F * alpha * (1.0F - phase), color));
		}
	}

	// ----- On top: the damage percent, the big words and the flashes -----

	/** The two damage cards at the bottom, like in a fighting game: you stay at 0 %, the Seraph climbs to 999 %. */
	private void drawPercentHud(GuiGraphicsExtractor graphics, Font font, float t, float alpha, int part) {
		float in = part == STANDOFF ? FxMath.easeOutCubic(FxMath.clamp01((clock.since(STANDOFF, t) - 0.2F) / 0.35F)) : 1.0F;
		float out = part == KO ? 1.0F - FxMath.clamp01((clock.since(KO, t) - GAME_AT) / 0.2F) : 1.0F;
		if (part == SMASH && clock.since(SMASH, t) < SHOT_CUT) {
			return;
		}
		float a = alpha * in * out;
		if (a <= 0.02F) {
			return;
		}
		float drop = 30.0F * (1.0F - in);
		Identifier skinTexture = Sprites.skinTexture(skin);
		card(graphics, font, 104.0F, 151.0F + drop, P1_RED, 0.0F, 10.0F, t, a, playerName.isEmpty() ? "P1" : playerName, g -> {
			Sprites.part(g, skinTexture, 64, 64, 8, 8, 8, 8, 0.0F, 0.0F, Sprites.tint(a, 1.0F));
			Sprites.part(g, skinTexture, 64, 64, 40, 8, 8, 8, 0.0F, 0.0F, Sprites.tint(a, 1.0F));
		});
		card(graphics, font, 216.0F, 151.0F + drop, VOID, shownPercent(t), sinceLastHit(t), t, a, "SERAPH", g -> {
			Sprites.part(g, Sprites.ENDERMAN, 64, 32, 8, 8, 8, 8, 0.0F, 0.0F, Sprites.tint(a, 1.0F));
			Sprites.part(g, Sprites.ENDERMAN_EYES, 64, 32, 8, 8, 8, 8, 0.0F, 0.0F, Sprites.tint(a, 1.0F));
		});
	}

	private static void card(GuiGraphicsExtractor graphics, Font font, float cx, float top, int color, float percent, float sinceHit, float t,
			float alpha, String name, Face face) {
		int x0 = Math.round(cx - 38.0F);
		int x1 = Math.round(cx + 38.0F);
		int y0 = Math.round(top);
		int y1 = Math.round(top + 24.0F);
		UiDraw.roundRect(graphics, x0, y0, x1, y1, 4, FxMath.argb(0.85F * alpha, 0x0B0714));
		UiDraw.roundBorder(graphics, x0, y0, x1, y1, 4, FxMath.argb(0.9F * alpha, color));
		graphics.fill(x0 + 1, y0 + 3, x0 + 3, y1 - 3, FxMath.argb(alpha, color));
		graphics.pose().pushMatrix();
		graphics.pose().translate(x0 + 6.0F, y0 + 4.0F);
		graphics.pose().scale(2.0F, 2.0F);
		face.draw(graphics);
		graphics.pose().popMatrix();
		float hit = sinceHit < 0.15F ? 1.0F - sinceHit / 0.15F : 0.0F;
		int seed = (int) (t * 60.0F);
		float jx = hit * (Shapes.hash(seed + 3) - 0.5F) * 4.0F;
		float jy = hit * (Shapes.hash(seed + 7) - 0.5F) * 4.0F;
		int shown = percentColor(percent);
		smashText(graphics, font, Math.round(percent) + "%", cx + 12.0F + jx, y0 + 10.0F + jy, 1.35F + 0.3F * hit, shown, FxMath.mix(shown, 0x000000, 0.5F),
				alpha, 0.15F);
		SceneReveal.centered(graphics, font, UiDraw.ellipsize(font, name, 100), cx + 12.0F, y0 + 17.0F, 0.5F, FxMath.argb(0.85F * alpha, 0xFFFFFF), false);
	}

	private static int percentColor(float percent) {
		if (percent < 60.0F) {
			return FxMath.mix(0xFFFFFF, 0xFFE14A, percent / 60.0F);
		}
		if (percent < 130.0F) {
			return FxMath.mix(0xFFE14A, 0xFF7A1A, (percent - 60.0F) / 70.0F);
		}
		if (percent < 260.0F) {
			return FxMath.mix(0xFF7A1A, 0xF0201E, (percent - 130.0F) / 130.0F);
		}
		return FxMath.mix(0xF0201E, 0xA00A14, FxMath.clamp01((percent - 260.0F) / 600.0F));
	}

	private void drawCaptions(GuiGraphicsExtractor graphics, Font font, float t, float alpha, int part) {
		if (part == STANDOFF) {
			float s = clock.since(STANDOFF, t);
			float ready = FxMath.clamp01((s - 0.12F) / 0.12F) * (1.0F - FxMath.clamp01((s - 0.5F) / 0.08F));
			smashText(graphics, font, Component.translatable("rngdropfx.voidgloom.ready").getString(), 160.0F, 58.0F, 2.0F, 0xFFFFFF, 0x9A88C8,
					alpha * ready, 0.2F);
		}
		float go = part == STANDOFF ? clock.since(STANDOFF, t) - 0.62F : part == FIGHT ? clock.length(STANDOFF) - 0.62F + clock.since(FIGHT, t) : -1.0F;
		if (go >= 0.0F && go < 0.7F) {
			float pop = FxMath.easeOutCubic(FxMath.clamp01(go / 0.1F));
			float fade = 1.0F - FxMath.clamp01((go - 0.5F) / 0.2F);
			smashText(graphics, font, Component.translatable("rngdropfx.voidgloom.go").getString(), 160.0F, 58.0F, 4.6F - 1.6F * pop, GOLD, 0xC0601A,
					alpha * pop * fade, 0.2F);
		}
		if (part == FIGHT) {
			float since = t - hitTime(SHIELD_HITS - 1);
			if (since >= 0.0F && since < 0.75F) {
				float pop = FxMath.easeOutBack(FxMath.clamp01(since / 0.15F));
				float fade = 1.0F - FxMath.clamp01((since - 0.55F) / 0.2F);
				Camera camera = arenaCamera(t, part);
				Spot boss = bossSpot(t, part);
				float x = camera.viewX(boss.x());
				float y = camera.viewY(boss.feet() - 3.4F * PPB) - since * 6.0F;
				smashText(graphics, font, Component.translatable("rngdropfx.voidgloom.shield_break").getString(), x, y, 1.1F * pop, 0xFFFFFF, SHIELD,
						alpha * fade, 0.2F);
			}
		}
		float game = part == KO ? clock.since(KO, t) - GAME_AT : part == REVEAL ? clock.length(KO) - GAME_AT + clock.since(REVEAL, t) : -1.0F;
		if (game >= 0.0F && game < 0.75F) {
			float slam = FxMath.clamp01(game / 0.12F);
			float fade = 1.0F - FxMath.clamp01((game - 0.5F) / 0.2F);
			float scale = 3.3F + 3.5F * (1.0F - FxMath.easeOutCubic(slam));
			smashText(graphics, font, Component.translatable("rngdropfx.voidgloom.game").getString(), 160.0F, 84.0F, scale, GOLD, 0xC0601A,
					alpha * slam * fade, 0.18F);
			ring(graphics, 160.0F, 84.0F, game - 0.12F, 0.0F, 0.5F, 110.0F, GOLD, alpha, 1.0F);
		}
	}

	/** White flashes over the cuts, and the colour of the KO burst. */
	private void drawFlashes(GuiGraphicsExtractor graphics, float t, float alpha, int part) {
		float flash = 0.0F;
		int color = 0xFFFFFF;
		if (part == CUTIN) {
			float c = clock.since(CUTIN, t);
			flash = FxMath.clamp01((c - 0.74F) / 0.16F);
			if (c >= 0.3F && c < 0.4F) {
				flash = Math.max(flash, 0.5F * (1.0F - (c - 0.3F) / 0.1F));
			}
		} else if (part == STANDOFF) {
			flash = 1.0F - FxMath.clamp01(clock.since(STANDOFF, t) / 0.22F);
		} else if (part == SMASH) {
			float s = clock.since(SMASH, t);
			flash = 1.0F - FxMath.clamp01(s / 0.12F);
			if (s >= STRIKE && s < STRIKE + 0.1F) {
				flash = Math.max(flash, 0.8F * (1.0F - (s - STRIKE) / 0.1F));
			}
			if (s >= SHOT_CUT && s < SHOT_CUT + 0.1F) {
				flash = Math.max(flash, 0.7F * (1.0F - (s - SHOT_CUT) / 0.1F));
			}
		} else if (part == KO) {
			float k = clock.since(KO, t);
			flash = 1.0F - FxMath.clamp01(k / 0.1F);
			if (k >= BLAST_AT && k < BLAST_AT + 0.3F) {
				flash = Math.max(flash, 0.55F * (1.0F - (k - BLAST_AT) / 0.3F));
				color = FxMath.mix(0xFFFFFF, VOID_LIGHT, FxMath.clamp01((k - BLAST_AT) / 0.15F));
			}
		}
		if (flash > 0.01F) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(flash * alpha, color));
		}
	}

	// ----- Small pieces -----

	/** Big words in the style of a fighting game: bold, leaning forwards, with a dark edge. */
	private static void smashText(GuiGraphicsExtractor graphics, Font font, String text, float cx, float cy, float scale, int fill, int shade,
			float alpha, float lean) {
		if (alpha <= 0.02F || text.isEmpty() || scale <= 0.05F) {
			return;
		}
		Component line = Component.literal(text).withStyle(ChatFormatting.BOLD);
		int width = font.width(line);
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, cy);
		graphics.pose().scale(scale, scale);
		graphics.pose().mul(new Matrix3x2f(1.0F, 0.0F, -lean, 1.0F, 0.0F, 0.0F));
		int x = -width / 2;
		int y = -4;
		int edge = FxMath.argb(alpha, 0x000000);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 2; dy++) {
				if (dx != 0 || dy != 0) {
					graphics.text(font, line, x + dx, y + dy, edge, false);
				}
			}
		}
		graphics.text(font, line, x, y + 1, FxMath.argb(alpha, shade), false);
		graphics.text(font, line, x, y, FxMath.argb(alpha, fill), false);
		graphics.pose().popMatrix();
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
		ring(graphics, x, y, since, 0.0F, life, size * 1.4F, color, alpha, 0.6F);
	}

	/** A four-pointed glint. */
	private static void sparkle(GuiGraphicsExtractor graphics, float x, float y, float radius, int argb) {
		if (radius < 0.3F || (argb >>> 24) < 3) {
			return;
		}
		Sprites.quad(graphics, x, y - radius, x + radius * 0.22F, y, x, y + radius, x - radius * 0.22F, y, argb);
		Sprites.quad(graphics, x - radius, y, x, y - radius * 0.22F, x + radius, y, x, y + radius * 0.22F, argb);
	}

	private static void ring(GuiGraphicsExtractor graphics, float x, float y, float since, float delay, float duration, float size, int color,
			float alpha, float squash) {
		float f = (since - delay) / duration;
		if (f < 0.0F || f > 1.0F) {
			return;
		}
		float radius = size * FxMath.easeOutCubic(f);
		int dots = 48;
		for (int i = 0; i < dots; i++) {
			double angle = Math.PI * 2.0 * i / dots;
			float px = x + (float) Math.cos(angle) * radius;
			float py = y + (float) Math.sin(angle) * radius * squash;
			Shapes.disc(graphics, px, py, 1.5F * (1.0F - f) + 0.4F, FxMath.argb(alpha * (1.0F - f), color));
		}
	}
}
