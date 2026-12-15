package dev.rngdropfx.fx;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * A Revenant Horror drop: on a graveyard at night the Revenant waits with its head in a guillotine.
 * A drum roll, the rope snaps, the blade falls.
 *
 * <p>A good drop: the head comes off, falls, bounces and rolls away, and the drop rolls out of it.
 * A poor drop: the blade gets stuck in the neck with a clang, the head stays on, and green zombie
 * sauce runs down the guillotine; the drop slides out with it.
 */
final class RevenantAnimation implements HudAnimation {
	private static final String[] GOOD_PARTS = {"DARKEN", "SETUP", "TENSION", "DROP", "CUT", "ROLL", "SPILL", "REVEAL", "OUTRO"};
	private static final float[] GOOD_LENGTHS = {0.6F, 1.0F, 1.6F, 0.3F, 0.7F, 1.1F, 0.9F, 4.6F, 0.9F};
	private static final String[] POOR_PARTS = {"DARKEN", "SETUP", "TENSION", "DROP", "CLANG", "OOZE", "REVEAL", "OUTRO"};
	private static final float[] POOR_LENGTHS = {0.6F, 1.0F, 1.6F, 0.28F, 0.6F, 1.8F, 3.4F, 0.9F};

	private static final float GROUND = 152.0F;
	private static final float PLATFORM = 146.0F;
	private static final float CENTER = 160.0F;
	private static final float POST_INNER = 18.0F;
	private static final float POST_WIDTH = 6.0F;
	private static final float BEAM_TOP = 18.0F;
	private static final float LUNETTE_TOP = 112.0F;
	private static final float LUNETTE_BOTTOM = 132.0F;
	private static final float NECK_Y = 122.0F;
	private static final float HEAD_SCALE = 2.4F;
	private static final float HEAD_HALF = 4.0F * HEAD_SCALE;
	private static final float HEAD_Y = 113.0F;
	/** Top of the blade when it is raised, when it has cut, and when it got stuck. */
	private static final float BLADE_UP = 34.0F;
	private static final float BLADE_CUT = 112.0F;
	private static final float BLADE_STUCK = 101.0F;
	private static final float ROLL_START_X = CENTER + 14.0F;
	/** The head ends lying on its side, neck to the left: one and a quarter turns. */
	private static final float ROLL_END_ANGLE = (float) (Math.PI * 2.5);
	private static final float LAND_ANGLE = 0.8F;
	private static final float ROLL_END_X = ROLL_START_X + (ROLL_END_ANGLE - LAND_ANGLE) * HEAD_HALF;

	private static final int SAUCE = 0x6CC23A;
	private static final int SAUCE_DARK = 0x3B7A1E;
	private static final int SAUCE_LIGHT = 0xB8F07A;
	private static final int WOOD = 0x5A3A22;
	private static final int WOOD_DARK = 0x35210F;
	private static final int WOOD_LIGHT = 0x7E5634;

	private final DropEvent event;
	private final int dropNumber;
	private final boolean good;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final int drop;
	private final int impact;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;

	private boolean groaned;
	private int drums;
	private boolean released;
	private boolean hit;
	private boolean bounced;
	private boolean spilled;
	private boolean oozed;
	private boolean revealed;
	private boolean impactBurst;
	private boolean revealBurst;

	/**
	 * @param good true if the drop is good enough for the head to come off
	 */
	RevenantAnimation(DropEvent event, int dropNumber, boolean good, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.good = good;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.REVENANT);
		this.clock = good
				? new SceneClock(GOOD_PARTS, GOOD_LENGTHS, 7, 2.2F)
				: new SceneClock(POOR_PARTS, POOR_LENGTHS, 6, 1.8F);
		this.drop = clock.indexOf("DROP");
		this.impact = clock.indexOf(good ? "CUT" : "CLANG");
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.REVENANT;
	}

	/** True if the head comes off. Used by the automated client test. */
	boolean good() {
		return good;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	private float since(String part, float t) {
		int index = clock.indexOf(part);
		return index < 0 ? -1.0F : clock.since(index, t);
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		this.fallback = event.category().icon().copy();
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.4F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		if (!RngConfig.get().sounds) {
			return;
		}
		if (!groaned && since("SETUP", t) >= 0.2F) {
			groaned = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_AMBIENT, 0.6F, 0.8F);
		}
		float tension = since("TENSION", t);
		if (tension >= 0.0F && clock.partAt(t) == clock.indexOf("TENSION")) {
			// A drum roll that gets faster and louder.
			float f = clock.local(clock.indexOf("TENSION"), t);
			int beats = (int) (tension * (6.0F + 14.0F * f));
			while (drums < beats) {
				drums++;
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_SNARE.value(), 1.0F, 0.25F + 0.5F * f);
			}
		}
		if (!released && clock.since(drop, t) >= 0.0F) {
			released = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ITEM_BREAK.value(), 0.7F, 0.7F);
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 0.6F);
		}
		if (!hit && clock.since(impact, t) >= 0.0F) {
			hit = true;
			if (good) {
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 0.9F);
				SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_STRONG, 0.7F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_DEATH, 0.8F, 0.8F);
			} else {
				SoundScheduler.playNow(minecraft, SoundEvents.ANVIL_LAND, 1.4F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_HURT, 0.7F, 0.7F);
			}
		}
		if (good) {
			if (!bounced && since("CUT", t) >= 0.45F) {
				bounced = true;
				SoundScheduler.playNow(minecraft, SoundEvents.ROOTED_DIRT_BREAK, 0.6F, 0.9F);
			}
			if (!spilled && since("SPILL", t) >= 0.1F) {
				spilled = true;
				SoundScheduler.playNow(minecraft, SoundEvents.ITEM_PICKUP, 0.6F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 1.2F, 0.5F);
			}
		} else if (!oozed && since("OOZE", t) >= 0.0F) {
			oozed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 0.6F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_AMBIENT, 1.3F, 0.6F);
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playNow(minecraft, good ? SoundEvents.TOTEM_USE : SoundEvents.EXPERIENCE_ORB_PICKUP, good ? 1.1F : 0.8F, good ? 0.4F : 0.6F);
			if (good && sounds != null) {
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
		frame.drawBackdrop(graphics, cover, SAUCE);

		float sinceImpact = clock.since(impact, t);
		if (!impactBurst && sinceImpact >= 0.0F && clock.partAt(t) == impact) {
			impactBurst = true;
			if (config.confetti && good) {
				confetti.burst(frame.screenX(CENTER), frame.screenY(NECK_Y), 50, new int[] {SAUCE, SAUCE_LIGHT, SAUCE_DARK}, 0.7F);
			}
		}

		frame.push(graphics);
		frame.clip(graphics);
		float shake = sinceImpact >= 0.0F && sinceImpact < 0.35F ? 3.0F * (1.0F - sinceImpact / 0.35F) : 0.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(shake * (Shapes.hash((int) (t * 60.0F)) - 0.5F) * 2.0F, shake * (Shapes.hash((int) (t * 60.0F) + 5) - 0.5F));

		drawNight(graphics, t, cover);
		drawGuillotineBack(graphics, t, cover);
		drawBlade(graphics, t, cover);
		if (!good || since("CUT", t) < 0.1F) {
			// The neck in the hole of the lunette, while the head is still on.
			Shapes.disc(graphics, CENTER, NECK_Y, 7.5F, FxMath.argb(cover, 0x355E24));
		}
		drawLunette(graphics, cover);
		if (good) {
			drawGoodEnding(graphics, t, cover);
		} else {
			drawPoorEnding(graphics, t, cover);
		}
		if (sinceImpact >= 0.0F && sinceImpact < 0.25F && config.screenFlash) {
			float f = 1.0F - sinceImpact / 0.25F;
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.45F * f * cover, good ? 0xFFFFFF : 0xFFE6A0));
		}
		graphics.pose().popMatrix();
		drawNameplate(graphics, font, t, cover);

		float sinceReveal = clock.sinceReveal(t);
		if (sinceReveal >= 0.0F) {
			float alpha = clock.revealVisibility(t) * cover;
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
					FxMath.argb((good ? 0.55F : 0.45F) * FxMath.clamp01(sinceReveal / 0.5F) * alpha, 0x030805));
			if (!revealBurst && config.confetti && good) {
				revealBurst = true;
				int[] palette = {SAUCE, SAUCE_LIGHT, 0xFFFFFF, 0xFFD700};
				confetti.burst(frame.screenX(CENTER), frame.screenY(60.0F), 130, palette, 1.3F);
				confetti.rain(width, 60, palette);
			}
			float[] start = good ? spilledDropAt(1.0F) : slidDropAt(1.0F);
			float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.7F));
			float itemX = start[0] + (CENTER - start[0]) * rise;
			float itemY = start[1] + ((good ? 58.0F : 64.0F) - start[1]) * rise;
			float size = good ? 40.0F : 28.0F;
			SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, size, CENTER, good ? 88.0F : 86.0F, alpha,
					good ? 0x8CFF5A : SAUCE, "Revenant Horror", good, config.lightRays);
		}
		frame.unclip(graphics);
		frame.pop(graphics);

		if (!preview && clock.partAt(t) < clock.indexOf("OUTRO")) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	// ----- The graveyard -----

	private void drawNight(GuiGraphicsExtractor graphics, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		graphics.fillGradient(0, 0, w, Math.round(GROUND), FxMath.argb(alpha, 0x060B10), FxMath.argb(alpha, 0x18261C));
		// Moon with a glow.
		Shapes.softDisc(graphics, 262.0F, 38.0F, 30.0F, FxMath.argb(0.06F * alpha, 0xE8F0D8), 2);
		Shapes.disc(graphics, 262.0F, 38.0F, 13.0F, FxMath.argb(alpha, 0xE6EBD2));
		Shapes.disc(graphics, 258.0F, 35.0F, 3.0F, FxMath.argb(alpha * 0.4F, 0xB8BEA4));
		Shapes.disc(graphics, 266.0F, 42.0F, 2.0F, FxMath.argb(alpha * 0.4F, 0xB8BEA4));
		// Stars.
		for (int i = 0; i < 40; i++) {
			float x = Shapes.hash(i * 3 + 51) * SceneFrame.WIDTH;
			float y = Shapes.hash(i * 3 + 52) * 90.0F;
			float twinkle = 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(t * 1.7F + i * 2.1F));
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * twinkle * 0.6F, 0xFFFFFF));
		}
		// Graves on the hill.
		int stone = FxMath.argb(alpha, 0x0E1612);
		float[] graves = {18.0F, 52.0F, 88.0F, 236.0F, 274.0F, 304.0F};
		for (int i = 0; i < graves.length; i++) {
			float x = graves[i];
			float h = 12.0F + 6.0F * Shapes.hash(i + 900);
			graphics.fill(Math.round(x - 5.0F), Math.round(GROUND - h), Math.round(x + 5.0F), Math.round(GROUND), stone);
			Shapes.disc(graphics, x, GROUND - h, 5.0F, stone);
			if (i % 2 == 0) {
				// A cross on some of them.
				graphics.fill(Math.round(x - 0.5F), Math.round(GROUND - h - 10.0F), Math.round(x + 1.0F), Math.round(GROUND - h - 2.0F), stone);
				graphics.fill(Math.round(x - 3.0F), Math.round(GROUND - h - 8.0F), Math.round(x + 3.5F), Math.round(GROUND - h - 6.5F), stone);
			}
		}
		// Ground and a band of fog that drifts.
		graphics.fill(0, Math.round(GROUND), w, Math.round(SceneFrame.HEIGHT), FxMath.argb(alpha, 0x161008));
		graphics.fill(0, Math.round(GROUND), w, Math.round(GROUND) + 2, FxMath.argb(alpha, 0x26401A));
		// Low, wide banks of fog, each three flat layers that thin out towards the edge.
		for (int i = 0; i < 9; i++) {
			float x = ((Shapes.hash(i + 920) * SceneFrame.WIDTH + t * (6.0F + 4.0F * Shapes.hash(i + 930))) % (SceneFrame.WIDTH + 120.0F)) - 60.0F;
			float width = 44.0F + 22.0F * Shapes.hash(i + 940);
			float height = 9.0F + 4.0F * Shapes.hash(i + 950);
			for (int layer = 0; layer < 3; layer++) {
				float size = 1.0F - layer * 0.28F;
				fogBank(graphics, x, GROUND - 3.0F, width * size, height * size, FxMath.argb(0.035F * alpha, 0xB8D8C0));
			}
		}
	}

	/** A flat ellipse of fog, drawn in rows. */
	private static void fogBank(GuiGraphicsExtractor graphics, float cx, float cy, float rx, float ry, int argb) {
		int top = Math.round(cy - ry);
		int bottom = Math.round(cy + ry);
		for (int y = top; y < bottom; y++) {
			float dy = (y + 0.5F - cy) / ry;
			float half = rx * (float) Math.sqrt(Math.max(0.0F, 1.0F - dy * dy));
			int left = Math.round(cx - half);
			int right = Math.round(cx + half);
			if (right > left) {
				graphics.fill(left, y, right, y + 1, argb);
			}
		}
	}

	private void drawGuillotineBack(GuiGraphicsExtractor graphics, float t, float alpha) {
		// Platform.
		int left = Math.round(CENTER - 44.0F);
		int right = Math.round(CENTER + 44.0F);
		graphics.fill(left, Math.round(PLATFORM), right, Math.round(GROUND), FxMath.argb(alpha, WOOD_DARK));
		graphics.fill(left, Math.round(PLATFORM), right, Math.round(PLATFORM) + 1, FxMath.argb(alpha, WOOD_LIGHT));
		for (int x = left + 8; x < right; x += 10) {
			graphics.fill(x, Math.round(PLATFORM) + 1, x + 1, Math.round(GROUND), FxMath.argb(alpha * 0.5F, 0x1E1208));
		}
		// Two posts with their grooves.
		for (int side = -1; side <= 1; side += 2) {
			float inner = CENTER + side * POST_INNER;
			float outer = inner + side * POST_WIDTH;
			int x0 = Math.round(Math.min(inner, outer));
			int x1 = Math.round(Math.max(inner, outer));
			graphics.fill(x0, Math.round(BEAM_TOP), x1, Math.round(PLATFORM), FxMath.argb(alpha, WOOD));
			graphics.fill(x0, Math.round(BEAM_TOP), x0 + 1, Math.round(PLATFORM), FxMath.argb(alpha, WOOD_LIGHT));
			graphics.fill(x1 - 1, Math.round(BEAM_TOP), x1, Math.round(PLATFORM), FxMath.argb(alpha, WOOD_DARK));
			// Feet that brace the post.
			Sprites.triangle(graphics, inner + side * 3.0F, PLATFORM - 14.0F, inner + side * 3.0F, PLATFORM, inner + side * 16.0F, PLATFORM,
					FxMath.argb(alpha, WOOD_DARK));
		}
		// Top beam.
		int beamLeft = Math.round(CENTER - POST_INNER - POST_WIDTH - 6.0F);
		int beamRight = Math.round(CENTER + POST_INNER + POST_WIDTH + 6.0F);
		graphics.fill(beamLeft, Math.round(BEAM_TOP - 8.0F), beamRight, Math.round(BEAM_TOP), FxMath.argb(alpha, WOOD));
		graphics.fill(beamLeft, Math.round(BEAM_TOP - 8.0F), beamRight, Math.round(BEAM_TOP - 7.0F), FxMath.argb(alpha, WOOD_LIGHT));
		graphics.fill(beamLeft, Math.round(BEAM_TOP - 1.0F), beamRight, Math.round(BEAM_TOP), FxMath.argb(alpha, WOOD_DARK));
		// The pulley.
		Shapes.disc(graphics, CENTER, BEAM_TOP + 2.0F, 3.0F, FxMath.argb(alpha, 0x3A3A44));
		Shapes.disc(graphics, CENTER, BEAM_TOP + 2.0F, 1.2F, FxMath.argb(alpha, 0x8A8A94));
	}

	/** Top of the blade at time {@code t}. */
	private float bladeTop(float t) {
		float sinceDrop = clock.since(drop, t);
		if (sinceDrop < 0.0F) {
			// It trembles more and more during the drum roll.
			float tension = since("TENSION", t);
			float tremble = tension >= 0.0F ? (float) Math.sin(t * 50.0F) * 0.6F * clock.local(clock.indexOf("TENSION"), t) : 0.0F;
			return BLADE_UP + tremble;
		}
		float end = good ? BLADE_CUT : BLADE_STUCK;
		float f = FxMath.clamp01(sinceDrop / clock.length(drop));
		float top = BLADE_UP + (end - BLADE_UP) * f * f;
		float sinceImpact = clock.since(impact, t);
		if (!good && sinceImpact >= 0.0F) {
			// Stuck: it jumps back a little and settles.
			top = end - 4.0F * (float) Math.sin(Math.PI * FxMath.clamp01(sinceImpact / 0.25F)) * (1.0F - FxMath.clamp01(sinceImpact / 0.5F));
		}
		return top;
	}

	private void drawBlade(GuiGraphicsExtractor graphics, float t, float alpha) {
		float top = bladeTop(t);
		float left = CENTER - POST_INNER;
		float right = CENTER + POST_INNER;
		// Rope from the pulley to the weight, gone once it snapped.
		boolean snapped = clock.since(drop, t) >= 0.0F;
		if (!snapped) {
			graphics.fill(Math.round(CENTER - 0.5F), Math.round(BEAM_TOP + 3.0F), Math.round(CENTER + 0.5F), Math.round(top - 6.0F),
					FxMath.argb(alpha, 0xC8B080));
		} else {
			// The end of the snapped rope whips up.
			float f = FxMath.clamp01(clock.since(drop, t) / 0.4F);
			float end = BEAM_TOP + 3.0F + (top - 6.0F - BEAM_TOP - 3.0F) * (1.0F - f) * 0.4F;
			Sprites.bar(graphics, CENTER, BEAM_TOP + 3.0F, CENTER + 6.0F * f, end, 1.0F, FxMath.argb(alpha, 0xC8B080));
		}
		// Iron weight.
		graphics.fill(Math.round(left), Math.round(top - 7.0F), Math.round(right), Math.round(top), FxMath.argb(alpha, 0x2A2A30));
		graphics.fill(Math.round(left), Math.round(top - 7.0F), Math.round(right), Math.round(top - 6.0F), FxMath.argb(alpha, 0x55555E));
		// The blade: slanted edge from low on the left to high on the right.
		int steel = FxMath.argb(alpha, 0x9AA4B0);
		Sprites.quad(graphics, left, top, right, top, right, top + 9.0F, left, top + 21.0F, steel);
		Sprites.quad(graphics, left, top + 4.0F, right, top + 4.0F, right, top + 7.0F, left, top + 17.0F, FxMath.argb(alpha * 0.6F, 0xD8E0EA));
		Sprites.bar(graphics, left, top + 20.5F, right, top + 8.5F, 1.2F, FxMath.argb(alpha, 0xFFFFFF));
		// A glint that runs along the edge while it hangs.
		if (!snapped) {
			float g = (t * 0.6F) % 1.6F;
			if (g < 1.0F) {
				float gx = left + (right - left) * g;
				float gy = top + 21.0F - 12.0F * g;
				Shapes.disc(graphics, gx, gy - 0.5F, 1.6F, FxMath.argb(alpha * 0.8F, 0xFFFFFF));
			}
		}
	}

	private void drawLunette(GuiGraphicsExtractor graphics, float alpha) {
		float left = CENTER - POST_INNER - 1.0F;
		float right = CENTER + POST_INNER + 1.0F;
		int wood = FxMath.argb(alpha, WOOD);
		// Two boards with a round hole for the neck.
		for (int row = Math.round(LUNETTE_TOP); row < Math.round(LUNETTE_BOTTOM); row++) {
			float dy = row + 0.5F - NECK_Y;
			float half = dy * dy < 64.0F ? (float) Math.sqrt(64.0F - dy * dy) : 0.0F;
			if (half <= 0.0F) {
				graphics.fill(Math.round(left), row, Math.round(right), row + 1, wood);
			} else {
				graphics.fill(Math.round(left), row, Math.round(CENTER - half), row + 1, wood);
				graphics.fill(Math.round(CENTER + half), row, Math.round(right), row + 1, wood);
			}
		}
		graphics.fill(Math.round(left), Math.round(LUNETTE_TOP), Math.round(right), Math.round(LUNETTE_TOP) + 1, FxMath.argb(alpha, WOOD_LIGHT));
		graphics.fill(Math.round(left), Math.round(NECK_Y), Math.round(CENTER - 8.0F), Math.round(NECK_Y) + 1, FxMath.argb(alpha, WOOD_DARK));
		graphics.fill(Math.round(CENTER + 8.0F), Math.round(NECK_Y), Math.round(right), Math.round(NECK_Y) + 1, FxMath.argb(alpha, WOOD_DARK));
		graphics.fill(Math.round(left), Math.round(LUNETTE_BOTTOM) - 1, Math.round(right), Math.round(LUNETTE_BOTTOM), FxMath.argb(alpha, WOOD_DARK));
	}

	// ----- The head -----

	/** The Zombie face, centred on ({@code x}, {@code y}) and turned by {@code angle}, with the green neck below it once it is cut. */
	private static void drawHead(GuiGraphicsExtractor graphics, float x, float y, float angle, float alpha, boolean cut, float t) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().rotate(angle);
		if (cut) {
			// The neck: green flesh where it was cut.
			graphics.fill(Math.round(-HEAD_HALF * 0.7F), Math.round(HEAD_HALF - 1.0F), Math.round(HEAD_HALF * 0.7F), Math.round(HEAD_HALF + 2.0F),
					FxMath.argb(alpha, SAUCE_DARK));
			graphics.fill(Math.round(-HEAD_HALF * 0.55F), Math.round(HEAD_HALF), Math.round(HEAD_HALF * 0.55F), Math.round(HEAD_HALF + 1.5F),
					FxMath.argb(alpha, SAUCE));
		}
		graphics.pose().scale(HEAD_SCALE, HEAD_SCALE);
		Sprites.part(graphics, Sprites.ZOMBIE, 64, 64, 8, 8, 8, 8, -4.0F, -4.0F, Sprites.tint(alpha, 1.0F));
		// Red, glowing eyes: it is a Revenant.
		float glow = 0.6F + 0.4F * (float) Math.sin(t * 4.0F);
		graphics.fill(-3, 0, -1, 1, FxMath.argb(alpha * glow, 0xFF3020));
		graphics.fill(1, 0, 3, 1, FxMath.argb(alpha * glow, 0xFF3020));
		graphics.pose().popMatrix();
	}

	private void drawGoodEnding(GuiGraphicsExtractor graphics, float t, float alpha) {
		float sinceCut = since("CUT", t);
		if (sinceCut < 0.0F) {
			drawHead(graphics, CENTER, HEAD_Y, 0.0F, alpha, false, t);
			return;
		}
		// A splash of green where the head was.
		float splash = FxMath.clamp01(sinceCut / 0.5F);
		for (int i = 0; i < 14; i++) {
			double angle = Math.PI + Math.PI * Shapes.hash(i + 960);
			float distance = 4.0F + 22.0F * FxMath.easeOutCubic(splash) * Shapes.hash(i + 970);
			float px = CENTER + (float) Math.cos(angle) * distance;
			float py = NECK_Y + (float) Math.sin(angle) * distance * 0.7F + 30.0F * splash * splash;
			Shapes.disc(graphics, px, py, 1.4F, FxMath.argb(alpha * (1.0F - splash), SAUCE));
		}
		Shapes.disc(graphics, CENTER, NECK_Y - 1.0F, 5.0F, FxMath.argb(alpha, SAUCE_DARK));
		Shapes.disc(graphics, CENTER, NECK_Y - 1.5F, 3.5F, FxMath.argb(alpha, SAUCE));

		float[] head = headAt(t);
		drawHead(graphics, head[0], head[1], head[2], alpha, true, t);
		float sinceSpill = since("SPILL", t);
		if (sinceSpill >= 0.0F && clock.sinceReveal(t) < 0.0F) {
			float f = FxMath.clamp01(sinceSpill / clock.length(clock.indexOf("SPILL")));
			float[] item = spilledDropAt(f);
			float size = 16.0F * FxMath.easeOutBack(FxMath.clamp01(f / 0.3F));
			graphics.pose().pushMatrix();
			graphics.pose().translate(item[0], item[1]);
			graphics.pose().rotate(-item[2]);
			dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, 0.0F, 0.0F, size);
			graphics.pose().popMatrix();
			// Sparkles once it lies still.
			if (f > 0.85F) {
				for (int i = 0; i < 6; i++) {
					double angle = t * 3.0 + Math.PI * 2.0 * i / 6.0;
					Shapes.disc(graphics, item[0] + (float) Math.cos(angle) * 11.0F, item[1] + (float) Math.sin(angle) * 8.0F, 1.0F,
							FxMath.argb(alpha, 0xFFF3B0));
				}
			}
		}
	}

	/** The head after the cut: x, y and angle. It falls, bounces once, rolls away and stops on its side. */
	private float[] headAt(float t) {
		float landY = PLATFORM - HEAD_HALF;
		float sinceCut = since("CUT", t);
		float cutLength = clock.length(clock.indexOf("CUT"));
		if (sinceCut < 0.1F) {
			return new float[] {CENTER, HEAD_Y, 0.0F};
		}
		if (sinceCut < 0.45F) {
			float f = (sinceCut - 0.1F) / 0.35F;
			return new float[] {CENTER + 6.0F * f, HEAD_Y + (landY - HEAD_Y) * f * f, 0.5F * f};
		}
		if (sinceCut < cutLength) {
			float f = (sinceCut - 0.45F) / (cutLength - 0.45F);
			float hop = 7.0F * (float) Math.sin(Math.PI * f);
			return new float[] {CENTER + 6.0F + (ROLL_START_X - CENTER - 6.0F) * f, landY - hop, 0.5F + (LAND_ANGLE - 0.5F) * f};
		}
		float roll = FxMath.easeOutCubic(FxMath.clamp01(since("ROLL", t) / clock.length(clock.indexOf("ROLL"))));
		float x = ROLL_START_X + (ROLL_END_X - ROLL_START_X) * roll;
		float angle = LAND_ANGLE + (x - ROLL_START_X) / HEAD_HALF;
		// Down the step at the edge of the platform onto the ground.
		float step = FxMath.clamp01((x - (CENTER + 38.0F)) / 12.0F);
		float y = landY + (GROUND - PLATFORM) * step;
		return new float[] {x, y, angle};
	}

	/** The drop as it rolls out of the head's neck to the left: x, y and how far it has turned. */
	private float[] spilledDropAt(float f) {
		float startX = ROLL_END_X - HEAD_HALF - 2.0F;
		float endX = ROLL_END_X - 28.0F;
		float y = GROUND - 8.0F;
		float roll = FxMath.easeOutCubic(FxMath.clamp01((f - 0.15F) / 0.85F));
		float x = startX + (endX - startX) * roll;
		return new float[] {x, y, (startX - x) / 8.0F};
	}

	private void drawPoorEnding(GuiGraphicsExtractor graphics, float t, float alpha) {
		float sinceClang = since("CLANG", t);
		float jolt = sinceClang >= 0.0F && sinceClang < 0.3F ? (float) Math.sin(sinceClang * 60.0F) * 1.5F * (1.0F - sinceClang / 0.3F) : 0.0F;
		float tilt = sinceClang >= 0.0F ? 0.12F * FxMath.clamp01(sinceClang / 0.3F) : 0.0F;
		drawSauce(graphics, t, alpha);
		drawHead(graphics, CENTER + jolt, HEAD_Y, tilt, alpha, false, t);
		// Sparks where the blade hit the neck.
		if (sinceClang >= 0.0F && sinceClang < 0.5F) {
			float f = sinceClang / 0.5F;
			for (int i = 0; i < 16; i++) {
				int side = i % 2 == 0 ? -1 : 1;
				double angle = -Math.PI / 2.0 + side * (0.4 + 1.0 * Shapes.hash(i + 980));
				float distance = 26.0F * FxMath.easeOutCubic(f) * (0.4F + 0.6F * Shapes.hash(i + 990));
				float px = CENTER + side * HEAD_HALF + (float) Math.cos(angle) * distance * side;
				float py = LUNETTE_TOP - 1.0F + (float) Math.sin(angle) * distance + 20.0F * f * f;
				graphics.fill(Math.round(px), Math.round(py), Math.round(px) + 1, Math.round(py) + 1, FxMath.argb(alpha * (1.0F - f), i % 3 == 0 ? 0xFFFFFF : 0xFFC040));
			}
		}
		// The drop slides out with the sauce.
		float sinceOoze = since("OOZE", t);
		if (sinceOoze >= 0.9F && clock.sinceReveal(t) < 0.0F) {
			float f = FxMath.clamp01((sinceOoze - 0.9F) / 0.8F);
			float[] item = slidDropAt(f);
			dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, item[0], item[1], 8.0F + 6.0F * f);
		}
	}

	/** Where the drop is while it slides down with the sauce, 0..1. */
	private static float[] slidDropAt(float f) {
		float eased = f * f;
		return new float[] {CENTER + 2.0F * (float) Math.sin(f * 6.0F), NECK_Y + 3.0F + (PLATFORM - 4.0F - NECK_Y - 3.0F) * eased};
	}

	/** Green sauce out of the neck: down the lunette, off its edge in drips, into a puddle on the platform. */
	private void drawSauce(GuiGraphicsExtractor graphics, float t, float alpha) {
		float sinceOoze = since("OOZE", t);
		if (sinceOoze < 0.0F) {
			return;
		}
		float f = FxMath.clamp01(sinceOoze / 1.4F);
		// Over the front of the lunette, from under the chin.
		float[] streams = {-5.0F, -1.0F, 3.0F, 6.0F};
		for (int i = 0; i < streams.length; i++) {
			float x = CENTER + streams[i];
			float grow = FxMath.clamp01(f * 1.6F - i * 0.12F);
			float bottom = NECK_Y + (PLATFORM - NECK_Y) * grow;
			float w = i == 1 ? 3.0F : 2.0F;
			graphics.fill(Math.round(x - w / 2.0F), Math.round(NECK_Y), Math.round(x + w / 2.0F), Math.round(bottom), FxMath.argb(alpha, SAUCE));
			graphics.fill(Math.round(x - w / 2.0F), Math.round(NECK_Y), Math.round(x - w / 2.0F) + 1, Math.round(bottom), FxMath.argb(alpha, SAUCE_LIGHT));
			Shapes.disc(graphics, x, bottom, w * 0.8F, FxMath.argb(alpha, SAUCE));
		}
		// A blob under the chin.
		Shapes.disc(graphics, CENTER, NECK_Y + 1.0F, 6.0F * FxMath.clamp01(f * 3.0F), FxMath.argb(alpha, SAUCE));
		Shapes.disc(graphics, CENTER - 2.0F, NECK_Y, 2.0F * FxMath.clamp01(f * 3.0F), FxMath.argb(alpha, SAUCE_LIGHT));
		// Drops that fall off the bottom of the lunette.
		for (int i = 0; i < 6; i++) {
			float cycle = (sinceOoze * (1.1F + 0.3F * Shapes.hash(i + 1000)) + Shapes.hash(i + 1010)) % 1.0F;
			if (sinceOoze < 0.4F + i * 0.1F) {
				continue;
			}
			float x = CENTER - 12.0F + 24.0F * Shapes.hash(i + 1020);
			float y = LUNETTE_BOTTOM + (PLATFORM - LUNETTE_BOTTOM) * cycle * cycle;
			Shapes.disc(graphics, x, y, 1.3F, FxMath.argb(alpha, SAUCE));
			graphics.fill(Math.round(x - 0.5F), Math.round(LUNETTE_BOTTOM - 1.0F), Math.round(x + 0.5F), Math.round(LUNETTE_BOTTOM + 2.0F),
					FxMath.argb(alpha, SAUCE));
		}
		// The puddle grows on the platform.
		float puddle = FxMath.clamp01((sinceOoze - 0.3F) / 1.3F);
		if (puddle > 0.0F) {
			float rx = 6.0F + 30.0F * FxMath.easeOutCubic(puddle);
			for (int row = 0; row < 4; row++) {
				float half = rx * (float) Math.sqrt(1.0F - (row / 4.0F) * (row / 4.0F));
				graphics.fill(Math.round(CENTER - half), Math.round(PLATFORM - 1.0F - row * 0.5F), Math.round(CENTER + half),
						Math.round(PLATFORM + 1.0F), FxMath.argb(alpha, row == 0 ? SAUCE_DARK : SAUCE));
			}
			graphics.fill(Math.round(CENTER - rx * 0.6F), Math.round(PLATFORM - 2.0F), Math.round(CENTER - rx * 0.2F), Math.round(PLATFORM - 1.0F),
					FxMath.argb(alpha * 0.8F, SAUCE_LIGHT));
			// Bubbles.
			for (int i = 0; i < 4; i++) {
				float b = (sinceOoze * 0.9F + Shapes.hash(i + 1030)) % 1.0F;
				float bx = CENTER + (Shapes.hash(i + 1040) - 0.5F) * rx * 1.5F;
				Shapes.disc(graphics, bx, PLATFORM - 2.0F - b * 2.0F, 1.0F + b, FxMath.argb(alpha * (1.0F - b) * 0.8F, SAUCE_LIGHT));
			}
		}
	}

	private void drawNameplate(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		if (clock.sinceReveal(t) >= 0.0F) {
			return;
		}
		float y = 2.0F;
		SceneReveal.centered(graphics, font, "☠ Revenant Horror", CENTER, y, 0.7F, FxMath.argb(alpha, 0xFF5555), true);
		float health = clock.since(impact, t) >= 0.0F ? 0.0F : 1.0F;
		int left = Math.round(CENTER - 24.0F);
		int right = Math.round(CENTER + 24.0F);
		int top = Math.round(y + 7.0F);
		graphics.fill(left - 1, top - 1, right + 1, top + 3, FxMath.argb(alpha, 0x000000));
		graphics.fill(left, top, left + Math.round(48.0F * health), top + 2, FxMath.argb(alpha, 0x55FF55));
		if (!good && clock.since(impact, t) >= 0.4F && clock.sinceReveal(t) < 0.0F) {
			String text = Component.translatable("rngdropfx.revenant.stuck").getString();
			SceneReveal.centered(graphics, font, text, CENTER, 30.0F, 0.9F, FxMath.argb(alpha * FxMath.clamp01((clock.since(impact, t) - 0.4F) / 0.3F), SAUCE_LIGHT), true);
		}
	}
}
