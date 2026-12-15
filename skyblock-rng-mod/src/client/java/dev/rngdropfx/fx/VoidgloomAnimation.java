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
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A Voidgloom Seraph drop: on a dark End stage you (in your own skin, with the item in your hand)
 * teleport in and fight the Voidgloom Seraph. The first hits break its Hits shield, the next ones
 * take its health; the last swing sets off a chain of Ferocity hits that tear through it until it
 * explodes into pieces. The drop rises from the explosion.
 */
final class VoidgloomAnimation implements HudAnimation {
	private static final String[] PARTS = {"DARKEN", "STANDOFF", "FIGHT", "FEROCITY", "EXPLODE", "REVEAL", "OUTRO"};
	private static final int STANDOFF = 1;
	private static final int FIGHT = 2;
	private static final int FEROCITY = 3;
	private static final int EXPLODE = 4;
	private static final int REVEAL = 5;

	private static final float GROUND = 150.0F;
	private static final float BOSS_X = 226.0F;
	private static final float BOSS_SCALE = 2.2F;
	/** Height of the Enderman in texels: head 8, body 12, legs 30. */
	private static final float BOSS_TEXELS = 50.0F;
	private static final float BOSS_CENTER_Y = GROUND - 30.0F * BOSS_SCALE;
	private static final float PLAYER_SCALE = 2.0F;
	private static final float PLAYER_START = 58.0F;
	private static final float PLAYER_BLINK = 148.0F;
	private static final float PLAYER_FIGHT = 182.0F;

	/** Hits in the fight, in seconds after it starts: three break the shield, three take health. */
	private static final int SWINGS = 6;
	private static final float SWING_START = 0.55F;
	private static final float SWING_EVERY = 0.4F;
	private static final float SWING_HIT = 0.18F;
	private static final int SHIELD_HITS = 3;
	/** The final swing and the Ferocity hits it sets off, in seconds after the Ferocity part starts. */
	private static final float FINAL_HIT = 0.22F;
	private static final int PROCS = 10;
	private static final float PROC_START = 0.36F;
	private static final float PROC_EVERY = 0.1F;

	private static final int VOID = 0xAA00AA;
	private static final int VOID_LIGHT = 0xE070FF;
	private static final int FEROCITY_RED = 0xFF3B3B;

	/** A piece of the Seraph after it exploded: a bit of its texture that flies off and spins. */
	private record Chunk(int u, int v, int w, int h, float x, float y, float vx, float vy, float spin) {
	}

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final List<Chunk> chunks = new ArrayList<>();
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private PlayerSkin skin;
	private ItemStack held;
	private ItemStack fallback;

	private boolean stared;
	private boolean blinked;
	private int hitsSounded;
	private int procsSounded;
	private boolean finalSounded;
	private boolean exploded;
	private boolean revealed;
	private boolean explosionBurst;
	private boolean revealBurst;

	VoidgloomAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.VOIDGLOOM);
		this.clock = new SceneClock(PARTS, new float[] {0.6F, 1.1F, 3.0F, 1.5F, 0.9F, 4.8F, 0.9F}, REVEAL, 2.2F);
		splitBoss();
	}

	/** Cuts the Enderman texture into the pieces it explodes into. Positions in texels from its feet. */
	private void splitBoss() {
		int seed = 0;
		// Head (front 8 × 8 at 8, 8) in 2 × 2 pieces.
		for (int i = 0; i < 4; i++) {
			for (int j = 0; j < 4; j++) {
				addChunk(8 + i * 2, 8 + j * 2, 2, 2, -4.0F + i * 2 + 1.0F, -50.0F + j * 2 + 1.0F, seed++);
			}
		}
		// Body (front 8 × 12 at 36, 20).
		for (int i = 0; i < 4; i++) {
			for (int j = 0; j < 6; j++) {
				addChunk(36 + i * 2, 20 + j * 2, 2, 2, -4.0F + i * 2 + 1.0F, -42.0F + j * 2 + 1.0F, seed++);
			}
		}
		// Arms and legs (front 2 × 30 at 58, 2) in 2 × 5 pieces.
		float[] limbX = {-5.0F, 5.0F, -2.0F, 2.0F};
		float[] limbTop = {-42.0F, -42.0F, -30.0F, -30.0F};
		for (int limb = 0; limb < 4; limb++) {
			for (int j = 0; j < 6; j++) {
				addChunk(58, 2 + j * 5, 2, 5, limbX[limb], limbTop[limb] + j * 5 + 2.5F, seed++);
			}
		}
	}

	private void addChunk(int u, int v, int w, int h, float x, float y, int seed) {
		// Away from the middle of the body, a little upwards, faster for the pieces near the middle.
		float dx = x;
		float dy = y + 30.0F;
		float distance = (float) Math.sqrt(dx * dx + dy * dy) + 4.0F;
		float power = 34.0F + 46.0F * Shapes.hash(seed * 3 + 1);
		float vx = dx / distance * power + (Shapes.hash(seed * 3 + 2) - 0.5F) * 18.0F;
		float vy = dy / distance * power - 26.0F - 20.0F * Shapes.hash(seed * 3 + 3);
		float spin = (Shapes.hash(seed * 7 + 5) - 0.5F) * 14.0F;
		chunks.add(new Chunk(u, v, w, h, x, y, vx, vy, spin));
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
		ItemStack hand = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
		this.held = hand.isEmpty() ? new ItemStack(Items.DIAMOND_SWORD) : hand.copy();
		this.fallback = event.category().icon().copy();
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.PORTAL_AMBIENT, 0.6F, 0.4F);
		}
	}

	// ----- Hits, in animation time -----

	private float hitTime(int swing) {
		return clock.start(FIGHT) + SWING_START + swing * SWING_EVERY + SWING_HIT;
	}

	private float procTime(int proc) {
		return clock.start(FEROCITY) + PROC_START + proc * PROC_EVERY * (1.0F - 0.03F * proc);
	}

	private float finalHitTime() {
		return clock.start(FEROCITY) + FINAL_HIT;
	}

	/** Hits Shield left, 1 = whole, 0 = broken. */
	private float shieldAt(float t) {
		int hits = 0;
		for (int i = 0; i < SHIELD_HITS; i++) {
			if (t >= hitTime(i)) {
				hits++;
			}
		}
		return 1.0F - hits / (float) SHIELD_HITS;
	}

	/** Health left, 1 = full, 0 = dead. */
	private float healthAt(float t) {
		float health = 1.0F;
		for (int i = SHIELD_HITS; i < SWINGS; i++) {
			if (t >= hitTime(i)) {
				health -= 0.15F;
			}
		}
		if (t >= finalHitTime()) {
			health -= 0.12F;
		}
		float procs = 0.0F;
		for (int i = 0; i < PROCS; i++) {
			if (t >= procTime(i)) {
				procs++;
			}
		}
		health -= health * procs / PROCS;
		return Math.max(0.0F, health);
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		if (!RngConfig.get().sounds) {
			return;
		}
		if (!stared && clock.since(STANDOFF, t) >= 0.0F) {
			stared = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ENDERMAN_STARE, 0.8F, 0.5F);
		}
		if (!blinked && clock.since(FIGHT, t) >= 0.15F) {
			blinked = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.7F);
		}
		while (hitsSounded < SWINGS && t >= hitTime(hitsSounded) && clock.partAt(t) < REVEAL) {
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_CRIT, 0.9F + 0.05F * hitsSounded, 0.7F);
			SoundScheduler.playNow(minecraft, SoundEvents.ENDERMAN_HURT, 0.6F, 0.5F);
			if (hitsSounded == SHIELD_HITS - 1) {
				SoundScheduler.playNow(minecraft, SoundEvents.GLASS_BREAK, 0.7F, 0.8F);
			}
			hitsSounded++;
		}
		if (!finalSounded && t >= finalHitTime() && clock.partAt(t) < REVEAL) {
			finalSounded = true;
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 0.9F);
			SoundScheduler.playNow(minecraft, SoundEvents.IRON_GOLEM_ATTACK, 0.7F, 0.6F);
		}
		while (procsSounded < PROCS && t >= procTime(procsSounded) && clock.partAt(t) < REVEAL) {
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F + 0.08F * procsSounded, 0.55F);
			procsSounded++;
		}
		if (!exploded && clock.since(EXPLODE, t) >= 0.0F) {
			exploded = true;
			SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.9F);
			SoundScheduler.playNow(minecraft, SoundEvents.ENDERMAN_DEATH, 0.6F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7F, 0.6F);
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.TOTEM_USE, 1.1F, 0.4F);
			if (sounds != null) {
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

		int part = clock.partAt(t);
		float sinceExplode = clock.since(EXPLODE, t);
		if (!explosionBurst && sinceExplode >= 0.0F && part == EXPLODE) {
			explosionBurst = true;
		}
		if (explosionBurst && sinceExplode < 0.1F && config.confetti && !explosionConfetti) {
			explosionConfetti = true;
			confetti.burst(frame.screenX(BOSS_X), frame.screenY(BOSS_CENTER_Y), 120, new int[] {VOID, VOID_LIGHT, 0xFFFFFF, 0x2BD4C4}, 1.2F);
		}

		frame.push(graphics);
		frame.clip(graphics);
		float shake = shake(t);
		graphics.pose().pushMatrix();
		graphics.pose().translate(shake * (Shapes.hash((int) (t * 60.0F)) - 0.5F) * 2.0F, shake * (Shapes.hash((int) (t * 60.0F) + 9) - 0.5F) * 2.0F);

		drawSky(graphics, t, cover);
		drawGround(graphics, t, cover);

		if (part < EXPLODE) {
			drawBoss(graphics, t, cover);
		} else {
			drawDebris(graphics, t, sinceExplode, cover);
		}
		drawPlayer(graphics, t, cover);
		if (part >= FIGHT && part < EXPLODE + 1) {
			drawSlashes(graphics, t, cover);
		}
		drawNumbers(graphics, font, t, cover);
		if (part >= EXPLODE && sinceExplode < 1.2F) {
			drawExplosion(graphics, sinceExplode, cover, config.screenFlash);
		}
		graphics.pose().popMatrix();

		if (part < EXPLODE) {
			drawNameplate(graphics, font, t, cover);
		}
		if (part == FEROCITY) {
			drawFerocityLabel(graphics, font, t, cover);
		}
		float sinceReveal = clock.sinceReveal(t);
		if (sinceReveal >= 0.0F) {
			float alpha = clock.revealVisibility(t) * cover;
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.55F * FxMath.clamp01(sinceReveal / 0.5F) * alpha, 0x05020A));
			if (!revealBurst && config.confetti) {
				revealBurst = true;
				int[] palette = {VOID, VOID_LIGHT, 0xFFFFFF, 0xFFD700};
				confetti.burst(frame.screenX(160.0F), frame.screenY(58.0F), 140, palette, 1.3F);
				confetti.rain(width, 60, palette);
			}
			float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.7F));
			float itemX = BOSS_X + (160.0F - BOSS_X) * rise;
			float itemY = BOSS_CENTER_Y + (56.0F - BOSS_CENTER_Y) * rise;
			SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, 40.0F, 160.0F, 88.0F, alpha, VOID_LIGHT,
					"Voidgloom Seraph", true, config.lightRays);
		}
		frame.unclip(graphics);
		frame.pop(graphics);

		if (!preview && part < PARTS.length - 1) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	private boolean explosionConfetti;

	/** How hard the screen shakes: on every hit, during the Ferocity chain and in the explosion. */
	private float shake(float t) {
		float shake = 0.0F;
		for (int i = 0; i < SWINGS; i++) {
			float since = t - hitTime(i);
			if (since >= 0.0F && since < 0.15F) {
				shake = Math.max(shake, 1.2F * (1.0F - since / 0.15F));
			}
		}
		float ferocity = clock.since(FEROCITY, t);
		if (ferocity >= FINAL_HIT && clock.partAt(t) == FEROCITY) {
			shake = Math.max(shake, 1.0F + 1.5F * clock.local(FEROCITY, t));
		}
		float explode = clock.since(EXPLODE, t);
		if (explode >= 0.0F && explode < 0.8F) {
			shake = Math.max(shake, 5.0F * (1.0F - explode / 0.8F));
		}
		return shake;
	}

	private void drawSky(GuiGraphicsExtractor graphics, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		graphics.fillGradient(0, 0, w, Math.round(GROUND), FxMath.argb(alpha, 0x0B0614), FxMath.argb(alpha, 0x22103A));
		// Stars.
		for (int i = 0; i < 70; i++) {
			float x = Shapes.hash(i * 3 + 1) * SceneFrame.WIDTH;
			float y = Shapes.hash(i * 3 + 2) * (GROUND - 20.0F);
			float twinkle = 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(t * (1.0F + Shapes.hash(i) * 2.0F) + i));
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * twinkle * 0.7F, i % 5 == 0 ? VOID_LIGHT : 0xFFFFFF));
		}
		// Far End islands, dark against the sky.
		int island = FxMath.argb(alpha, 0x140A20);
		Sprites.quad(graphics, 10.0F, 112.0F, 70.0F, 108.0F, 62.0F, 122.0F, 22.0F, 124.0F, island);
		Sprites.triangle(graphics, 22.0F, 124.0F, 62.0F, 122.0F, 40.0F, 140.0F, island);
		Sprites.quad(graphics, 262.0F, 98.0F, 312.0F, 96.0F, 306.0F, 106.0F, 270.0F, 108.0F, island);
		Sprites.triangle(graphics, 270.0F, 108.0F, 306.0F, 106.0F, 292.0F, 122.0F, island);
		// Portal dust rising in the void.
		for (int i = 0; i < 40; i++) {
			float x = Shapes.hash(i * 5 + 31) * SceneFrame.WIDTH;
			float rise = (Shapes.hash(i * 5 + 32) * GROUND + t * (8.0F + 10.0F * Shapes.hash(i))) % GROUND;
			float y = GROUND - rise;
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * 0.6F * (rise / GROUND), VOID_LIGHT));
		}
	}

	private void drawGround(GuiGraphicsExtractor graphics, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		int ground = Math.round(GROUND);
		graphics.fill(0, ground, w, Math.round(SceneFrame.HEIGHT), FxMath.argb(alpha, 0x100A18));
		graphics.fill(0, ground, w, ground + 1, FxMath.argb(alpha, 0x4A3A66));
		// End stone tiles along the floor, darker further down.
		for (int i = 0; i < 20; i++) {
			int x = i * 16 + ((i % 2) * 5);
			graphics.fill(x, ground + 2, x + 14, ground + 6, FxMath.argb(alpha * 0.55F, 0x3A3350));
			graphics.fill(x + 6, ground + 9, x + 18, ground + 13, FxMath.argb(alpha * 0.35F, 0x2A2440));
		}
		// The Seraph's glow on the floor.
		if (clock.partAt(t) < EXPLODE) {
			Shapes.softDisc(graphics, BOSS_X, GROUND + 4.0F, 34.0F, FxMath.argb(0.12F * alpha, VOID), 2);
		}
	}

	// ----- The Voidgloom Seraph -----

	private void drawBoss(GuiGraphicsExtractor graphics, float t, float alpha) {
		// Recoil after every hit, trembling in the Ferocity chain.
		float recoil = 0.0F;
		float flash = 0.0F;
		for (int i = 0; i < SWINGS; i++) {
			float since = t - hitTime(i);
			if (since >= 0.0F && since < 0.35F) {
				recoil = Math.max(recoil, 4.0F * (1.0F - since / 0.35F));
				flash = Math.max(flash, 1.0F - since / 0.25F);
			}
		}
		float ferocity = clock.since(FEROCITY, t);
		float tremble = 0.0F;
		float cracks = 0.0F;
		if (clock.partAt(t) == FEROCITY && ferocity >= FINAL_HIT) {
			float f = clock.local(FEROCITY, t);
			tremble = (Shapes.hash((int) (t * 40.0F)) - 0.5F) * 3.0F * f;
			cracks = FxMath.clamp01((ferocity - FINAL_HIT) / (clock.length(FEROCITY) - FINAL_HIT));
			for (int i = 0; i < PROCS; i++) {
				float since = t - procTime(i);
				if (since >= 0.0F && since < 0.12F) {
					flash = Math.max(flash, 1.0F - since / 0.12F);
				}
			}
			if (ferocity - FINAL_HIT < 0.25F && ferocity >= FINAL_HIT) {
				flash = Math.max(flash, 1.0F - (ferocity - FINAL_HIT) / 0.25F);
			}
		}
		float idle = (float) Math.sin(t * 2.2F);
		float shield = shieldAt(t);
		float x = BOSS_X + recoil + tremble;

		// Aura behind it.
		Shapes.softDisc(graphics, x, BOSS_CENTER_Y - 10.0F, 46.0F + 3.0F * idle, FxMath.argb(0.08F * alpha, VOID), 2);
		Shapes.softDisc(graphics, x, BOSS_CENTER_Y - 10.0F, 30.0F, FxMath.argb(0.08F * alpha, VOID_LIGHT), 2);

		graphics.pose().pushMatrix();
		graphics.pose().translate(x, GROUND);
		graphics.pose().scale(BOSS_SCALE, BOSS_SCALE);
		int tint = Sprites.tint(alpha, 1.0F);
		// Legs.
		Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, 58, 2, 2, 30, -3.0F, -30.0F, tint);
		Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, 58, 2, 2, 30, 1.0F, -30.0F, tint);
		// Arms, swaying from the shoulders.
		for (int side = -1; side <= 1; side += 2) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(side * 5.0F, -40.0F);
			graphics.pose().rotate(side * (0.08F + 0.04F * idle) + recoil * 0.03F);
			Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, 58, 2, 2, 30, -1.0F, -2.0F, tint);
			graphics.pose().popMatrix();
		}
		// Body.
		Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, 36, 20, 8, 12, -4.0F, -42.0F, tint);
		// Head with its jaw, a little bob.
		float bob = 0.3F * idle;
		Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, 8, 8, 8, 8, -4.0F, -50.0F + bob, tint);
		Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, 8, 24, 8, 8, -4.0F, -50.0F + bob, tint);
		// Glowing eyes.
		Shapes.softDisc(graphics, 0.0F, -45.5F + bob, 5.0F, FxMath.argb(0.25F * alpha, VOID_LIGHT), 1);
		Sprites.part(graphics, Sprites.ENDERMAN_EYES, 64, 32, 8, 8, 8, 8, -4.0F, -50.0F + bob, tint);

		// Red flash when it is hit.
		if (flash > 0.01F) {
			int red = FxMath.argb(0.45F * flash * alpha, 0xFF2020);
			graphics.fill(-4, -50, 4, -42, red);
			graphics.fill(-4, -42, 4, -30, red);
			graphics.fill(-6, -42, -4, -12, red);
			graphics.fill(4, -42, 6, -12, red);
			graphics.fill(-3, -30, -1, 0, red);
			graphics.fill(1, -30, 3, 0, red);
		}
		// Cracks of light that grow while the Ferocity hits tear through it.
		if (cracks > 0.0F) {
			for (int i = 0; i < 9; i++) {
				float grow = FxMath.clamp01(cracks * 1.6F - i * 0.1F);
				if (grow <= 0.0F) {
					continue;
				}
				double angle = Math.PI * 2.0 * Shapes.hash(i * 11 + 3);
				float length = (4.0F + 9.0F * Shapes.hash(i * 11 + 4)) * grow;
				float sx = (Shapes.hash(i * 11 + 5) - 0.5F) * 6.0F;
				float sy = -36.0F + (Shapes.hash(i * 11 + 6) - 0.5F) * 14.0F;
				float ex = sx + (float) Math.cos(angle) * length;
				float ey = sy + (float) Math.sin(angle) * length;
				Sprites.bar(graphics, sx, sy, ex, ey, 0.9F, FxMath.argb(alpha * 0.9F, FxMath.mix(VOID_LIGHT, 0xFFFFFF, cracks)));
			}
			graphics.fill(-6, -50, 6, 0, FxMath.argb(0.3F * cracks * cracks * alpha, FxMath.mix(VOID_LIGHT, 0xFFFFFF, 0.5F)));
		}
		graphics.pose().popMatrix();

		// The Hits shield: a pink bubble that cracks with every hit and shatters with the third.
		if (shield > 0.0F) {
			float pulse = 0.85F + 0.15F * (float) Math.sin(t * 5.0F);
			for (int i = 0; i < 40; i++) {
				double angle = Math.PI * 2.0 * i / 40.0 + t * 0.6;
				float rx = 26.0F;
				float ry = 62.0F;
				float px = x + (float) Math.cos(angle) * rx;
				float py = BOSS_CENTER_Y - 14.0F + (float) Math.sin(angle) * ry;
				Shapes.disc(graphics, px, py, 1.3F, FxMath.argb(alpha * 0.55F * shield * pulse, 0xFF7AD9));
			}
			Shapes.softDisc(graphics, x, BOSS_CENTER_Y - 14.0F, 28.0F, FxMath.argb(0.06F * shield * alpha, 0xFF7AD9), 3);
		}
		// Shards of the shield when it breaks.
		float sinceBreak = t - hitTime(SHIELD_HITS - 1);
		if (sinceBreak >= 0.0F && sinceBreak < 0.8F) {
			float f = sinceBreak / 0.8F;
			for (int i = 0; i < 26; i++) {
				double angle = Math.PI * 2.0 * i / 26.0 + i * 0.3;
				float distance = 26.0F + 40.0F * FxMath.easeOutCubic(f) * (0.5F + 0.5F * Shapes.hash(i + 700));
				float px = x + (float) Math.cos(angle) * distance;
				float py = BOSS_CENTER_Y - 14.0F + (float) Math.sin(angle) * distance * 1.4F + 30.0F * f * f;
				Sprites.triangle(graphics, px, py - 2.0F, px + 2.0F, py + 1.5F, px - 1.5F, py + 1.0F, FxMath.argb(alpha * (1.0F - f), 0xFF9CE4));
			}
		}
	}

	private void drawNameplate(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		float x = BOSS_X;
		float y = GROUND - BOSS_TEXELS * BOSS_SCALE - 22.0F;
		SceneReveal.centered(graphics, font, "☠ Voidgloom Seraph", x, y, 0.75F, FxMath.argb(alpha, 0xFF5555), true);
		float shield = shieldAt(t);
		float health = healthAt(t);
		int left = Math.round(x - 30.0F);
		int right = Math.round(x + 30.0F);
		int top = Math.round(y + 9.0F);
		graphics.fill(left - 1, top - 1, right + 1, top + 4, FxMath.argb(alpha, 0x000000));
		graphics.fill(left, top, right, top + 3, FxMath.argb(alpha, 0x3A0A0A));
		graphics.fill(left, top, left + Math.round(60.0F * health), top + 3, FxMath.argb(alpha, FxMath.mix(0xFF5555, 0x55FF55, health)));
		if (shield > 0.0F) {
			graphics.fill(left, top, left + Math.round(60.0F * shield), top + 3, FxMath.argb(alpha, 0xFF7AD9));
			String hits = Component.translatable("rngdropfx.voidgloom.hits", Math.round(shield * SHIELD_HITS)).getString();
			SceneReveal.centered(graphics, font, hits, x, top + 5.0F, 0.6F, FxMath.argb(alpha, 0xFF9CE4), true);
		}
	}

	// ----- You -----

	private void drawPlayer(GuiGraphicsExtractor graphics, float t, float alpha) {
		int part = clock.partAt(t);
		float fight = clock.since(FIGHT, t);
		float x = PLAYER_START;
		float lean = 0.0F;
		float nearArm = 0.15F;
		float farArm = -0.1F;
		float nearLeg = 0.0F;
		float farLeg = 0.0F;
		float breathe = (float) Math.sin(t * 2.5F) * 0.04F;
		boolean running = false;
		float blinkFade = 1.0F;

		if (fight >= 0.0F) {
			if (fight < 0.15F) {
				x = PLAYER_START;
				blinkFade = 1.0F - fight / 0.15F * 0.6F;
			} else if (fight < 0.5F) {
				// Teleported closer, then the last steps.
				float f = (fight - 0.15F) / 0.35F;
				x = PLAYER_BLINK + (PLAYER_FIGHT - PLAYER_BLINK) * FxMath.easeOutCubic(f);
				running = true;
				lean = 0.25F;
			} else {
				x = PLAYER_FIGHT;
			}
		}
		if (running) {
			float cycle = (float) Math.sin(t * 22.0F);
			nearLeg = 0.7F * cycle;
			farLeg = -0.7F * cycle;
			nearArm = -0.6F * cycle;
			farArm = 0.6F * cycle;
		}
		// Sword swings: raised back, a fast strike forward and down, then back up.
		float swing = swingAngle(t);
		if (swing >= 0.0F) {
			nearArm = swing;
			lean = 0.12F;
			farArm = -0.3F;
			nearLeg = 0.25F;
			farLeg = -0.2F;
		}
		if (part >= REVEAL) {
			// Victory: the sword held high.
			nearArm = (float) Math.PI * 0.92F;
			lean = -0.05F;
		}
		float a = alpha * blinkFade;
		// A trail of portal particles where you teleported from and to.
		if (fight >= 0.1F && fight < 0.8F) {
			float f = FxMath.clamp01((fight - 0.1F) / 0.7F);
			for (int i = 0; i < 24; i++) {
				float px = PLAYER_START + (PLAYER_BLINK - PLAYER_START) * Shapes.hash(i * 3 + 401) + (Shapes.hash(i * 3 + 402) - 0.5F) * 8.0F;
				float py = GROUND - 8.0F - 50.0F * Shapes.hash(i * 3 + 403) - 14.0F * f;
				graphics.fill(Math.round(px), Math.round(py), Math.round(px) + 1, Math.round(py) + 1, FxMath.argb(alpha * (1.0F - f), VOID_LIGHT));
			}
		}
		// Shadow on the floor.
		Shapes.softDisc(graphics, x, GROUND + 1.0F, 9.0F, FxMath.argb(0.35F * a, 0x000000), 1);
		final ItemStack item = held;
		Sprites.playerSide(graphics, skin, x, GROUND, PLAYER_SCALE, nearArm + breathe, farArm - breathe, nearLeg, farLeg, lean, a, () -> {
			graphics.pose().pushMatrix();
			graphics.pose().rotate(1.85F);
			graphics.pose().scale(0.8F, 0.8F);
			graphics.item(item, -3, -13);
			graphics.pose().popMatrix();
		});
		// The arc of the swing.
		if (swing >= 0.0F) {
			float sweep = swingSweep(t);
			if (sweep > 0.0F) {
				float shoulderX = x;
				float shoulderY = GROUND - 22.0F * PLAYER_SCALE;
				for (int k = 0; k < 10; k++) {
					float angle = swing + k * 0.12F;
					float reach = 26.0F * PLAYER_SCALE * 0.95F;
					float px = shoulderX + (float) Math.sin(angle) * reach;
					float py = shoulderY + (float) Math.cos(angle) * reach;
					Shapes.disc(graphics, px, py, 2.4F - k * 0.2F, FxMath.argb(alpha * sweep * 0.5F * (1.0F - k / 10.0F), 0xE8F6FF));
				}
			}
		}
	}

	/** The near arm while it swings, or -1 when it does not. */
	private float swingAngle(float t) {
		float fight = clock.since(FIGHT, t);
		for (int i = 0; i < SWINGS; i++) {
			float local = fight - SWING_START - i * SWING_EVERY;
			if (local >= 0.0F && local < SWING_EVERY) {
				return swingPose(local / SWING_EVERY, SWING_HIT / SWING_EVERY);
			}
		}
		float ferocity = clock.since(FEROCITY, t);
		if (ferocity >= 0.0F && clock.partAt(t) == FEROCITY) {
			float span = 0.45F;
			if (ferocity < span) {
				return swingPose(ferocity / span, FINAL_HIT / span);
			}
			return 1.0F;
		}
		return -1.0F;
	}

	/** Arm angle over one swing: wind up until {@code hit}, strike just before it, follow through after. */
	private static float swingPose(float f, float hit) {
		float raised = 3.5F;
		float struck = 1.0F;
		float windUp = hit * 0.6F;
		if (f < windUp) {
			return 0.6F + (raised - 0.6F) * FxMath.easeOutCubic(f / windUp);
		}
		if (f < hit) {
			float g = (f - windUp) / (hit - windUp);
			return raised + (struck - raised) * g * g;
		}
		float g = FxMath.clamp01((f - hit) / (1.0F - hit));
		return struck + (0.6F - struck) * g;
	}

	/** How bright the arc of the swing is: only during the strike. */
	private float swingSweep(float t) {
		float fight = clock.since(FIGHT, t);
		for (int i = 0; i < SWINGS; i++) {
			float local = fight - SWING_START - i * SWING_EVERY;
			float strike = SWING_HIT * 0.6F;
			if (local >= strike && local < SWING_HIT + 0.08F) {
				return 1.0F - (local - strike) / (SWING_HIT + 0.08F - strike);
			}
		}
		float ferocity = clock.since(FEROCITY, t);
		if (ferocity >= FINAL_HIT * 0.6F && ferocity < FINAL_HIT + 0.1F) {
			return 1.0F;
		}
		return 0.0F;
	}

	// ----- Hits and Ferocity -----

	/** The red lines of the Ferocity hits: each one cuts across the Seraph and fades. */
	private void drawSlashes(GuiGraphicsExtractor graphics, float t, float alpha) {
		for (int i = 0; i < PROCS; i++) {
			float since = t - procTime(i);
			if (since < 0.0F || since > 0.32F) {
				continue;
			}
			float grow = FxMath.clamp01(since / 0.06F);
			float fade = 1.0F - FxMath.clamp01((since - 0.1F) / 0.22F);
			double angle = -0.9 + 1.8 * Shapes.hash(i * 13 + 17) + (i % 2 == 0 ? 0.0 : Math.PI);
			float length = 52.0F + 24.0F * Shapes.hash(i * 13 + 18);
			float cx = BOSS_X + (Shapes.hash(i * 13 + 19) - 0.5F) * 14.0F;
			float cy = BOSS_CENTER_Y - 20.0F + (Shapes.hash(i * 13 + 20) - 0.5F) * 40.0F;
			float dx = (float) Math.cos(angle) * length / 2.0F;
			float dy = (float) Math.sin(angle) * length / 2.0F;
			float x1 = cx - dx;
			float y1 = cy - dy;
			float x2 = cx - dx + 2.0F * dx * grow;
			float y2 = cy - dy + 2.0F * dy * grow;
			Sprites.bar(graphics, x1, y1, x2, y2, 4.0F, FxMath.argb(alpha * fade * 0.35F, FEROCITY_RED));
			Sprites.bar(graphics, x1, y1, x2, y2, 1.8F, FxMath.argb(alpha * fade, FEROCITY_RED));
			Sprites.bar(graphics, x1, y1, x2, y2, 0.7F, FxMath.argb(alpha * fade, 0xFFE0E0));
		}
		// The final swing leaves a big white cut.
		float since = t - finalHitTime();
		if (since >= 0.0F && since < 0.4F && clock.partAt(t) <= EXPLODE) {
			float fade = 1.0F - since / 0.4F;
			Sprites.bar(graphics, BOSS_X - 30.0F, BOSS_CENTER_Y - 52.0F, BOSS_X + 26.0F, BOSS_CENTER_Y + 18.0F, 5.0F, FxMath.argb(alpha * fade * 0.4F, 0xFFFFFF));
			Sprites.bar(graphics, BOSS_X - 30.0F, BOSS_CENTER_Y - 52.0F, BOSS_X + 26.0F, BOSS_CENTER_Y + 18.0F, 1.6F, FxMath.argb(alpha * fade, 0xFFFFFF));
		}
	}

	/** Damage numbers in the colours of a critical hit; the Ferocity hits in red. */
	private void drawNumbers(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		if (clock.partAt(t) >= REVEAL) {
			return;
		}
		for (int i = 0; i < SWINGS + 1 + PROCS; i++) {
			float at;
			boolean ferocity = false;
			if (i < SWINGS) {
				at = hitTime(i);
			} else if (i == SWINGS) {
				at = finalHitTime();
			} else {
				at = procTime(i - SWINGS - 1);
				ferocity = true;
			}
			float since = t - at;
			float life = ferocity ? 0.7F : 0.9F;
			if (since < 0.0F || since > life) {
				continue;
			}
			long value = 1_200_000L + (long) (Shapes.hash(i * 17 + 3) * 4_800_000L);
			if (i == SWINGS) {
				value *= 3;
			}
			String text = ferocity ? String.format(Locale.ROOT, "%,d", value) : "✧" + String.format(Locale.ROOT, "%,d", value) + "✧";
			float x;
			float y;
			if (ferocity) {
				// The Ferocity hits stack up in two columns beside the Seraph, so they never cover each other.
				int proc = i - SWINGS - 1;
				x = BOSS_X + (proc % 2 == 0 ? -48.0F : 48.0F);
				y = BOSS_CENTER_Y - 58.0F + (proc / 2) * 11.0F - since * 6.0F;
			} else if (i == SWINGS) {
				// The final hit stands low in front of the Seraph, clear of the name plate and the Ferocity columns.
				x = BOSS_X;
				y = GROUND - 34.0F - since * 8.0F;
			} else {
				// Below the name plate, around the Seraph's chest.
				x = BOSS_X - 34.0F + Shapes.hash(i * 17 + 4) * 60.0F;
				y = BOSS_CENTER_Y - 30.0F + Shapes.hash(i * 17 + 5) * 40.0F - since * 12.0F;
			}
			float a = alpha * (1.0F - FxMath.clamp01((since - (life - 0.35F)) / 0.35F));
			float scale = (i == SWINGS ? 1.0F : 0.7F) * (since < 0.1F ? 1.0F + 0.6F * (1.0F - since / 0.1F) : 1.0F);
			float textWidth = font.width(text) * scale;
			boolean red = ferocity;
			DropAnimation.drawChars(graphics, font, text, x - textWidth / 2.0F, y, scale, false, a, 0.0F, t,
					(index, center) -> red ? (index % 2 == 0 ? FEROCITY_RED : 0xFF7A7A) : Sprites.CRIT_COLORS[index % Sprites.CRIT_COLORS.length]);
		}
	}

	private void drawFerocityLabel(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		int procs = 0;
		for (int i = 0; i < PROCS; i++) {
			if (t >= procTime(i)) {
				procs++;
			}
		}
		if (procs == 0) {
			return;
		}
		String text = "⫽ " + Component.translatable("rngdropfx.voidgloom.ferocity").getString() + " ×" + procs;
		float pop = 1.0F + 0.25F * (1.0F - FxMath.clamp01((t - procTime(procs - 1)) / 0.1F));
		float scale = 1.3F * pop;
		float width = DropAnimation.textWidth(font, text, true) * scale;
		// Top left, above you: the Seraph's name plate keeps the top right.
		DropAnimation.drawChars(graphics, font, text, 92.0F - width / 2.0F, 18.0F, scale, true, alpha, 0.6F, t,
				(index, center) -> FxMath.mix(FEROCITY_RED, 0xFFFFFF, 0.25F * (0.5F + 0.5F * (float) Math.sin(t * 20.0F + index))));
	}

	// ----- The explosion -----

	private void drawExplosion(GuiGraphicsExtractor graphics, float since, float alpha, boolean flash) {
		float cy = BOSS_CENTER_Y - 14.0F;
		if (flash && since < 0.35F) {
			float f = 1.0F - since / 0.35F;
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.7F * f * alpha, FxMath.mix(VOID_LIGHT, 0xFFFFFF, f)));
		}
		float core = 1.0F - FxMath.clamp01(since / 0.5F);
		if (core > 0.0F) {
			Shapes.softDisc(graphics, BOSS_X, cy, 10.0F + 40.0F * (1.0F - core), FxMath.argb(0.5F * core * alpha, VOID_LIGHT), 2);
			Shapes.disc(graphics, BOSS_X, cy, 4.0F + 14.0F * core, FxMath.argb(core * alpha, 0xFFFFFF));
		}
		ring(graphics, BOSS_X, cy, since, 0.0F, 0.7F, 90.0F, VOID_LIGHT, alpha);
		ring(graphics, BOSS_X, cy, since, 0.1F, 0.9F, 130.0F, 0xFFFFFF, alpha * 0.7F);
		// Ender pearls and portal sparks thrown out.
		for (int i = 0; i < 40; i++) {
			double angle = Math.PI * 2.0 * Shapes.hash(i * 5 + 600);
			float power = 30.0F + 90.0F * Shapes.hash(i * 5 + 601);
			float px = BOSS_X + (float) Math.cos(angle) * power * since;
			float py = cy + (float) Math.sin(angle) * power * since * 0.8F + 60.0F * since * since;
			float fade = 1.0F - FxMath.clamp01(since / 1.1F);
			if (i % 4 == 0) {
				Shapes.disc(graphics, px, py, 2.2F, FxMath.argb(alpha * fade, 0x0F5C55));
				Shapes.disc(graphics, px - 0.4F, py - 0.4F, 1.4F, FxMath.argb(alpha * fade, 0x2BD4C4));
			} else {
				graphics.fill(Math.round(px), Math.round(py), Math.round(px) + 1, Math.round(py) + 1, FxMath.argb(alpha * fade, i % 2 == 0 ? VOID_LIGHT : 0xFFFFFF));
			}
		}
	}

	private static void ring(GuiGraphicsExtractor graphics, float x, float y, float since, float delay, float duration, float size, int color,
			float alpha) {
		float f = (since - delay) / duration;
		if (f < 0.0F || f > 1.0F) {
			return;
		}
		float radius = size * FxMath.easeOutCubic(f);
		int dots = 64;
		for (int i = 0; i < dots; i++) {
			double angle = Math.PI * 2.0 * i / dots;
			float px = x + (float) Math.cos(angle) * radius;
			float py = y + (float) Math.sin(angle) * radius * 0.75F;
			Shapes.disc(graphics, px, py, 1.6F * (1.0F - f) + 0.5F, FxMath.argb(alpha * (1.0F - f), color));
		}
	}

	/** The pieces of the Seraph fly off, spin and fall to the floor, where they lie and fade. */
	private void drawDebris(GuiGraphicsExtractor graphics, float t, float since, float alpha) {
		float fade = 1.0F - FxMath.clamp01((clock.sinceReveal(t) - 1.0F) / 1.5F);
		if (fade <= 0.0F) {
			return;
		}
		float gravity = 140.0F;
		for (Chunk chunk : chunks) {
			float s = Math.max(0.0F, since);
			float startY = GROUND + chunk.y() * BOSS_SCALE;
			// When the piece reaches the floor, it stays there.
			float drop = startY - (GROUND - 2.0F);
			float land = (-chunk.vy() + (float) Math.sqrt(Math.max(0.0F, chunk.vy() * chunk.vy() - 2.0F * gravity * drop))) / gravity;
			float flight = Math.min(s, land);
			float x = BOSS_X + chunk.x() * BOSS_SCALE + chunk.vx() * flight;
			float y = startY + chunk.vy() * flight + 0.5F * gravity * flight * flight;
			float angle = chunk.spin() * flight;
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().rotate(angle);
			graphics.pose().scale(BOSS_SCALE, BOSS_SCALE);
			Sprites.part(graphics, Sprites.ENDERMAN, 64, 32, chunk.u(), chunk.v(), chunk.w(), chunk.h(), -chunk.w() / 2.0F, -chunk.h() / 2.0F,
					Sprites.tint(alpha * fade, 1.0F));
			graphics.pose().popMatrix();
		}
	}
}
