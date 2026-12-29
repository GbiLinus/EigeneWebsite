package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.nucleus.NucleusLoot;
import dev.rngdropfx.nucleus.NucleusReward;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.profit.ProfitValues;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A Plinko board for the loot of a Crystal Nucleus run. Every reward is a ball that bounces
 * down eight rows of pins into one of nine slots. The more a reward is worth, the closer to the middle
 * it lands (see {@link NucleusLoot#ringByWorth}); the middle slot is the jackpot: the Quick Claw, Divan's
 * Alloy or the Jade Dye. Beside it the loot with its worth and what the run made: loot, costs and profit.
 *
 * <p>As on a real board every slot has a multiplier, {@link #MULTIPLIERS}: it jumps out of the slot when a ball lands, and
 * all of them add up to the multiplier of the run at the top.
 *
 * <p>The balls all look the same while they fall: a reward is only revealed when its ball drops
 * into its slot. The path of each ball is fixed before it falls (left or right at every pin), so it
 * always ends in the slot that belongs to its reward.
 */
final class PlinkoAnimation implements HudAnimation {
	static final int ROWS = 8;
	static final int SLOTS = ROWS + 1;
	private static final int MIDDLE = ROWS / 2;

	private static final float DX = 18.0F;
	private static final float DY = 14.0F;
	private static final float BALL_RADIUS = 5.0F;
	private static final float PIN_RADIUS = 1.7F;
	private static final Atlas.Flipbook BALL = Atlas.book("ball");
	private static final Atlas.Sprite PIN = Atlas.sprite("peg");
	/** The board with its frame, pegs and slots, painted in Blender (blender/casino.py); it covers this many units. */
	private static final Atlas.Sprite BOARD = Atlas.sprite("board");
	private static final float PICTURE_WIDTH = 172.0F;
	private static final float PICTURE_TOP = 31.0F;
	private static final float PICTURE_HEIGHT = 158.0F;

	private static final float INTRO = 0.7F;
	private static final float ENTRY = 0.3F;
	private static final float ROW_TIME = 0.16F;
	private static final float DROP = 0.22F;
	private static final float FALL = ENTRY + ROWS * ROW_TIME + DROP;
	private static final float HOLD = 4.2F;
	private static final float OUTRO = 0.6F;

	/** Colours of the five rings, from the jackpot outwards. */
	static final int[] RING_COLORS = {0xFFD24A, 0xC95CFF, 0x6C93FF, 0x5CE87A, 0xB4BCCB};
	/** The multipliers of the five rings, from the jackpot outwards. */
	static final float[] MULTIPLIERS = {100.0F, 25.0F, 5.0F, 2.0F, 0.5F};
	/** So long the multiplier of a ball floats over its slot, and so long the sum takes to reach it. */
	private static final float GAIN_TIME = 1.15F;
	private static final float COUNT_TIME = 0.35F;
	/** This long after the last ball the sum gets its final punch. */
	private static final float SUM_AFTER = 0.4F;
	/** Every ball has this colour while it falls, so it does not give its reward away. */
	private static final int SHINE = 0xFFD98A;
	/** How long the reveal of a landed reward takes: it jumps out of its slot and settles. */
	private static final float REVEAL = 0.55F;

	private static final float TITLE_HEIGHT = 30.0F;
	private static final float BOARD_TOP = TITLE_HEIGHT + 16.0F;
	private static final float SLOT_TOP = BOARD_TOP + (ROWS - 1) * DY + 14.0F;
	private static final float SLOT_HEIGHT = 20.0F;
	private static final float BOARD_WIDTH = SLOTS * DX;
	private static final float LIST_WIDTH = 124.0F;
	private static final float PANEL_WIDTH = 7.0F + PICTURE_WIDTH + 9.0F + LIST_WIDTH + 7.0F;
	private static final float PANEL_HEIGHT = PICTURE_TOP + PICTURE_HEIGHT + 7.0F;
	private static final float BOARD_CENTER = -PANEL_WIDTH / 2.0F + 7.0F + PICTURE_WIDTH / 2.0F;
	private static final float LIST_LEFT = BOARD_CENTER + PICTURE_WIDTH / 2.0F + 9.0F;
	private static final float LIST_TOP = PICTURE_TOP + 13.0F;
	private static final float LIST_ROW = 10.5F;
	private static final int LIST_ROWS = 8;
	/** Once the last ball lay for this long, the list puts the most worth first; this is how long the rows take. */
	private static final float SORT_AFTER = 0.7F;
	private static final float SORT_TIME = 0.6F;

	private static final class Ball {
		final NucleusReward reward;
		final int slot;
		final boolean[] rights;
		final float start;
		int lastRow = -1;
		boolean landed;
		/** What the reward is worth with its count; 0 without a price, -1 while it loads. */
		long worth;

		Ball(NucleusReward reward, int slot, boolean[] rights, float start) {
			this.reward = reward;
			this.slot = slot;
			this.rights = rights;
			this.start = start;
		}

		/** Horizontal offset from the middle after {@code row} pins. */
		float xAt(int row) {
			int right = 0;
			for (int i = 0; i < row && i < rights.length; i++) {
				if (rights[i]) {
					right++;
				}
			}
			return (right - row / 2.0F) * DX;
		}
	}

	private final List<Ball> balls = new ArrayList<>();
	private final List<Ball> landedOrder = new ArrayList<>();
	private final int[] slotCounts = new int[SLOTS];
	private final NucleusReward[] slotLast = new NucleusReward[SLOTS];
	private final float[] slotHitTime = new float[SLOTS];
	private final List<Integer> pendingBursts = new ArrayList<>();
	private final float speed;
	/** The board fills the screen on a dark stage. */
	private boolean fullscreen;
	private final long startNanos;
	private final long seed;
	private float endTime;
	private float jackpotTime = -1.0F;
	/** The jackpot that landed last, for the JACKPOT! text. */
	private NucleusReward jackpot;
	/** The biggest jackpot of the run (Dye before Alloy before Quick Claw): it gets the drop animation afterwards. */
	private NucleusReward bestJackpot;
	private SoundScheduler sounds;

	/** A test board: its jackpot is a test drop, not counted and not in the album. */
	private final boolean test;
	/** What the profit tracker made of the run, or null if it is off. */
	private final ProfitTrackers.Run run;
	/** Whether the board shows what things are worth. */
	private final boolean priced;
	/** The balls with the most worth first, once the list is sorted. */
	private List<Ball> sorted;
	/** The run's costs and the average profit of a run, worked out now and then. */
	private long costs;
	private long average;
	private float valuedAt = -10.0F;
	/** Whether slots, balls and run have a multiplier. */
	private final boolean multiplied;
	private boolean summed;

	PlinkoAnimation(List<NucleusReward> rewards, float durationMultiplier, ProfitTrackers.Run run, boolean test) {
		this.test = test;
		this.run = run;
		RngConfig config = RngConfig.get();
		this.priced = config.showPrices && config.internetAccess;
		this.multiplied = config.plinkoMultiplier;
		this.speed = 1.0F / Math.max(0.3F, durationMultiplier);
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.PLINKO);
		this.startNanos = SceneTime.nanos();
		this.seed = startNanos;
		Random random = new Random(seed);

		// Commons first, the jackpot last for suspense.
		List<NucleusReward> ordered = new ArrayList<>();
		for (NucleusReward reward : rewards) {
			ordered.add(reward.inRing(NucleusLoot.ringByWorth(reward, ProfitValues.worth(reward.name(), reward.count(), config.profitInstaSell))));
		}
		Collections.shuffle(ordered, random);
		ordered.sort((a, b) -> Integer.compare(b.ring(), a.ring()));

		float interval = Math.max(0.18F, Math.min(0.45F, 4.5F / Math.max(1, ordered.size())));
		for (int i = 0; i < ordered.size(); i++) {
			NucleusReward reward = ordered.get(i);
			int ring = reward.ring();
			int slot = ring == 0 ? MIDDLE : (random.nextBoolean() ? MIDDLE - ring : MIDDLE + ring);
			balls.add(new Ball(reward, slot, path(slot, random), INTRO + i * interval));
		}
		Arrays.fill(slotHitTime, -10.0F);
		float lastStart = balls.isEmpty() ? INTRO : balls.get(balls.size() - 1).start;
		endTime = lastStart + FALL + HOLD;
	}

	/** A random left/right path over all rows that ends in {@code slot}: exactly {@code slot} steps go right. */
	static boolean[] path(int slot, Random random) {
		boolean[] rights = new boolean[ROWS];
		List<Integer> rows = new ArrayList<>();
		for (int i = 0; i < ROWS; i++) {
			rows.add(i);
		}
		Collections.shuffle(rows, random);
		for (int i = 0; i < Math.max(0, Math.min(ROWS, slot)); i++) {
			rights[rows.get(i)] = true;
		}
		return rights;
	}

	private float time() {
		return (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.PLINKO;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		if (RngConfig.get().sounds) {
			sounds.schedule(0, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 0.8F);
			sounds.schedule(4, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4F, 0.6F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		float time = time();
		boolean clicked = false;
		for (Ball ball : balls) {
			float local = time - ball.start;
			if (ball.landed || local < ENTRY) {
				continue;
			}
			int row = Math.min(ROWS - 1, (int) Math.floor((local - ENTRY) / ROW_TIME));
			if (row > ball.lastRow) {
				ball.lastRow = row;
				if (!clicked && config.sounds && config.plinkoSounds) {
					clicked = true;
					float pitch = 1.3F + 0.08F * row + (ball.rights[row] ? 0.05F : 0.0F);
					SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_HAT.value(), Math.min(pitch, 2.0F), 0.25F);
				}
			}
			if (local >= FALL) {
				land(minecraft, ball, time);
			}
		}
		if (multiplied && !summed && !balls.isEmpty() && time >= lastLanding() + SUM_AFTER) {
			summed = true;
			if (config.sounds) {
				float total = total(time);
				SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_LEVELUP, total >= MULTIPLIERS[1] ? 1.5F : 1.1F, 0.5F);
				if (total >= MULTIPLIERS[0]) {
					SoundScheduler.playNow(minecraft, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.5F);
				}
			}
		}
	}

	/** The multiplier of the run at this moment: what has landed, the last ones still counting up. */
	private float total(float time) {
		float total = 0.0F;
		for (Ball ball : landedOrder) {
			total += MULTIPLIERS[ball.reward.ring()] * FxMath.easeOutCubic(FxMath.clamp01((time - ball.start - FALL) / COUNT_TIME));
		}
		return total;
	}

	/** A multiplier as the board writes it: "0.5x", "25x", "132.5x". */
	static String multiplier(float value) {
		int tenths = Math.round(value * 10.0F);
		return tenths % 10 == 0 ? tenths / 10 + "x" : tenths / 10 + "." + tenths % 10 + "x";
	}

	private void land(Minecraft minecraft, Ball ball, float time) {
		ball.landed = true;
		landedOrder.add(ball);
		slotCounts[ball.slot]++;
		slotLast[ball.slot] = ball.reward;
		slotHitTime[ball.slot] = time;
		RngConfig config = RngConfig.get();
		if (config.confetti) {
			pendingBursts.add(ball.slot);
		}
		int ring = ball.reward.ring();
		if (config.sounds) {
			float pitch = 0.7F + 0.25F * (NucleusLoot.RINGS - 1 - ring);
			SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_PLING.value(), Math.min(pitch, 2.0F), 0.5F);
		}
		if (ball.reward.isJackpot()) {
			jackpot = ball.reward;
			jackpotTime = time;
			if (NucleusLoot.jackpotRank(ball.reward) > NucleusLoot.jackpotRank(bestJackpot)) {
				bestJackpot = ball.reward;
			}
			if (config.sounds && sounds != null) {
				sounds.playJackpot();
			}
			endTime = Math.max(endTime, time + HOLD + 1.0F);
		}
	}

	@Override
	public boolean isFinished() {
		return time() >= endTime;
	}

	@Override
	public void hurry() {
		// Let the balls finish, but shorten the pause at the end.
		float lastLanding = balls.isEmpty() ? 0.0F : balls.get(balls.size() - 1).start + FALL;
		endTime = Math.min(endTime, Math.max(lastLanding + 1.2F, time() + 1.0F));
	}

	@Override
	public void complete(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (bestJackpot == null || !config.plinkoJackpotDrop) {
			return;
		}
		DropTier tier = switch (NucleusLoot.jackpotRank(bestJackpot)) {
			case 3 -> DropTier.RNGESUS_INCARNATE;
			case 2 -> DropTier.PRAY_RNGESUS;
			default -> DropTier.CRAZY_RARE;
		};
		String headline = Component.translatable("rngdropfx.plinko.jackpot_headline").getString();
		DropEvent jackpot = new DropEvent(tier, DropCategory.MINING, headline, bestJackpot.name(), bestJackpot.color(),
				Component.translatable("rngdropfx.plinko.source").getString(), "Crystal Nucleus");
		if (test) {
			DropPipeline.playTest(jackpot);
		} else {
			DropPipeline.play(jackpot);
		}
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float time = time();
		if (time >= endTime) {
			return;
		}
		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		float visible = Math.min(FxMath.clamp01(time / 0.35F), FxMath.clamp01((endTime - time) / OUTRO));
		if (visible <= 0.01F) {
			return;
		}

		float scale = fullscreen
				? FullscreenStage.fit(width, height, PANEL_WIDTH, PANEL_HEIGHT, 10.0F)
				: Math.min(config.hudScaleValue(), Math.min((width - 8) / PANEL_WIDTH, (height - 8) / PANEL_HEIGHT));
		float pop = time < 0.35F ? FxMath.easeOutBack(FxMath.clamp01(time / 0.35F)) : 1.0F;
		float centerX = width / 2.0F;
		float top = fullscreen
				? (height - PANEL_HEIGHT * scale) / 2.0F
				: Math.max(4.0F, Math.min(height * 0.12F + config.hudYOffset, height - PANEL_HEIGHT * scale - 4.0F));
		if (fullscreen) {
			FullscreenStage.draw(graphics, visible, Theme.hudThemed() ? Theme.accent() : 0xFFD700, time);
		}

		boolean jackpotActive = jackpotTime >= 0.0F && time - jackpotTime < 3.0F;
		if (jackpotActive) {
			float since = time - jackpotTime;
			if (config.screenFlash) {
				float flash = (1.0F - FxMath.clamp01(since / 0.45F)) * 0.35F;
				if (flash > 0.004F) {
					// Warm white: gold over a blue picture turns into a green veil.
					Paint.fill(graphics, 0, 0, width, height, FxMath.argb(flash, 0xFFEBD2));
				}
			}
			if (config.edgeGlow) {
				DropAnimation.drawEdgeGlow(graphics, width, height, time, visible * (1.0F - FxMath.clamp01((since - 2.2F) / 0.8F)), 5,
						DropAnimation.festive(time));
			}
		}

		// Confetti bursts for balls that landed since the last frame, in screen coordinates.
		if (!pendingBursts.isEmpty()) {
			for (int slot : pendingBursts) {
				float sx = centerX + (BOARD_CENTER + (slot - MIDDLE) * DX) * scale;
				float sy = top + SLOT_TOP * scale;
				boolean isJackpot = slot == MIDDLE && jackpotTime >= 0.0F && time - jackpotTime < 0.5F;
				int ring = Math.abs(slot - MIDDLE);
				int[] palette = isJackpot
						? new int[] {0xFFD700, 0xFFFFFF, 0xFF55FF, 0x55FFFF, 0xFFAA00}
						: new int[] {RING_COLORS[ring], 0xFFFFFF};
				confetti.burst(sx, sy, isJackpot ? 220 : 6 + (NucleusLoot.RINGS - ring) * 3, palette, isJackpot ? 1.6F : 0.45F);
			}
			pendingBursts.clear();
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, top);
		graphics.pose().scale(scale * pop, scale * pop);

		value(time);
		drawPanel(graphics, visible, time);
		drawTitle(graphics, font, visible, time);
		Paint.sprite(graphics, BOARD, BOARD_CENTER - PICTURE_WIDTH / 2.0F, PICTURE_TOP, BOARD_CENTER + PICTURE_WIDTH / 2.0F,
				PICTURE_TOP + PICTURE_HEIGHT, FxMath.argb(visible, 0xFFFFFF));
		drawPins(graphics, visible, time);
		drawSlots(graphics, font, visible, time);
		drawBalls(graphics, font, visible, time);
		if (multiplied) {
			drawGains(graphics, font, visible, time);
			drawTotal(graphics, font, visible, time);
		}
		drawList(graphics, font, visible, time);
		if (jackpotActive) {
			drawJackpotText(graphics, font, time - jackpotTime, time);
		}

		graphics.pose().popMatrix();
	}

	private static int round(float value) {
		return Math.round(value);
	}

	private void drawPanel(GuiGraphicsExtractor graphics, float visible, float time) {
		int left = round(-PANEL_WIDTH / 2.0F);
		int right = round(PANEL_WIDTH / 2.0F);
		int bottom = round(PANEL_HEIGHT);
		if (Theme.hudThemed()) {
			int chrome = jackpotTime >= 0.0F ? FxMath.hsv(time * 0.3F, 0.7F, 1.0F) : Theme.accent();
			UiDraw.shadow(graphics, left, 0, right, bottom, 8, visible);
			UiDraw.roundRect(graphics, left, 0, right, bottom, 8, FxMath.argb(0.94F * visible, Theme.PANEL));
			Paint.fillGradient(graphics, left + 1, 3, right - 1, round(TITLE_HEIGHT + 8), FxMath.argb(0.2F * visible, chrome), FxMath.argb(0.0F, chrome));
			UiDraw.roundBorder(graphics, left, 0, right, bottom, 8, FxMath.argb(visible, Theme.LINE_STRONG));
			UiDraw.glowLine(graphics, left + 10, right - 10, 0, visible, chrome);
			return;
		}
		int accent = jackpotTime >= 0.0F ? FxMath.hsv(time * 0.3F, 0.7F, 1.0F) : 0xB57EDC;
		Paint.fill(graphics, left, 0, right, bottom, FxMath.argb(0.82F * visible, 0x0B0814));
		Paint.fillGradient(graphics, left, 0, right, round(TITLE_HEIGHT + 6), FxMath.argb(0.35F * visible, 0x6A2CA0), FxMath.argb(0.0F, 0x6A2CA0));
		int border = FxMath.argb(visible, accent);
		Paint.fill(graphics, left, 0, right, 1, border);
		Paint.fill(graphics, left, bottom - 1, right, bottom, border);
		Paint.fill(graphics, left, 0, left + 1, bottom, border);
		Paint.fill(graphics, right - 1, 0, right, bottom, border);
	}

	private void drawTitle(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		String title = "✦ " + Component.translatable("rngdropfx.plinko.title").getString() + " ✦";
		float titleScale = 1.5F;
		float titleWidth = DropAnimation.textWidth(font, title, true) * titleScale;
		boolean themed = Theme.hudThemed();
		int titleColor = themed ? Theme.palette().text() : 0xFFAA00;
		DropAnimation.drawChars(graphics, font, title, -titleWidth / 2.0F, 6.0F, titleScale, true, visible, 0.0F, time,
				(index, charCenter) -> DropAnimation.shine(titleColor, charCenter, time, titleWidth / titleScale));
		String sub = Component.translatable("rngdropfx.plinko.subtitle", balls.size()).getString();
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, 20.0F);
		graphics.pose().scale(0.75F, 0.75F);
		graphics.text(font, sub, -font.width(sub) / 2, 0, FxMath.argb(visible, themed ? Theme.TEXT_MUTED : 0xC8B8E0), !themed);
		graphics.pose().popMatrix();
	}

	/** The pegs are on the board's picture; those a ball just hit light up for a moment. */
	private void drawPins(GuiGraphicsExtractor graphics, float visible, float time) {
		for (Ball ball : balls) {
			float local = time - ball.start - ENTRY;
			if (local < 0.0F) {
				continue;
			}
			for (int row = 0; row < ROWS; row++) {
				float since = local - row * ROW_TIME;
				if (since < 0.0F || since > 0.35F) {
					continue;
				}
				float glow = 1.0F - since / 0.35F;
				float x = BOARD_CENTER + ball.xAt(row);
				float y = BOARD_TOP + row * DY;
				Shapes.light(graphics, x, y, 11.0F, FxMath.argb(0.9F * glow * visible, SHINE));
				Shapes.ring(graphics, x, y, 2.0F + 7.0F * (1.0F - glow), 0.7F, FxMath.argb(0.6F * glow * glow * visible, 0xFFF0C8));
				pin(graphics, x, y, PIN_RADIUS * (1.0F + 0.5F * glow), FxMath.argb(visible, 0xFFFFFF));
			}
		}
	}

	private static void pin(GuiGraphicsExtractor graphics, float x, float y, float radius, int color) {
		Paint.sprite(graphics, PIN, x - radius, y - radius, x + radius, y + radius, color);
	}

	private void drawSlots(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		int slotTop = round(SLOT_TOP);
		for (int slot = 0; slot < SLOTS; slot++) {
			int ring = Math.abs(slot - MIDDLE);
			int color = RING_COLORS[ring];
			float cx = BOARD_CENTER + (slot - MIDDLE) * DX;
			// The lamp at the bottom of a slot flares when a ball lands; the jackpot's never rests.
			float hit = 1.0F - FxMath.clamp01((time - slotHitTime[slot]) / 0.6F);
			float lamp = 0.3F * hit + (ring == 0 ? 0.2F + 0.14F * FxMath.pulse(time, 4.0F) : 0.0F);
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, SLOT_TOP + SLOT_HEIGHT - 1.0F);
			graphics.pose().scale(1.0F, 1.5F);
			Shapes.light(graphics, 0.0F, 0.0F, 11.0F + 5.0F * hit, FxMath.argb(lamp * visible, color));
			graphics.pose().popMatrix();
			NucleusReward last = slotLast[slot];
			if (last != null) {
				drawReveal(graphics, last, ring, color, cx, slotTop, time - slotHitTime[slot], visible);
				if (slotCounts[slot] > 1) {
					small(graphics, font, "×" + slotCounts[slot], cx + 7.5F, slotTop + 13.0F, 0.5F, FxMath.argb(visible, 0xFFFFFF), 1.0F);
				}
			}
			if (multiplied) {
				// The number jumps when a ball lands in its slot.
				float size = 0.62F * (1.0F + 0.45F * hit);
				small(graphics, font, multiplier(MULTIPLIERS[ring]), cx, SLOT_TOP + SLOT_HEIGHT + 5.2F - 4.5F * size, size,
						FxMath.argb(visible, FxMath.mix(color, 0xFFFFFF, 0.7F * hit)), 0.5F);
			} else {
				small(graphics, font, label(ring), cx, SLOT_TOP + SLOT_HEIGHT + 2.9F, ring == 0 ? 0.42F : 0.5F, FxMath.argb(visible, color), 0.5F);
			}
		}
	}

	/** The multiplier of every ball that just landed: it shoots up out of the slot, the bigger the better, and fades. */
	private void drawGains(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		for (Ball ball : landedOrder) {
			float since = time - ball.start - FALL;
			if (since < 0.0F || since >= GAIN_TIME) {
				continue;
			}
			int ring = ball.reward.ring();
			float f = since / GAIN_TIME;
			float size = (ring == 0 ? 2.0F : ring == 1 ? 1.5F : ring == 2 ? 1.15F : 0.9F) * FxMath.easeOutBack(FxMath.clamp01(since / 0.22F));
			float alpha = visible * FxMath.clamp01((1.0F - f) / 0.3F);
			float x = BOARD_CENTER + (ball.slot - MIDDLE) * DX;
			float y = SLOT_TOP - 9.0F - 20.0F * FxMath.easeOutCubic(f);
			String text = "+" + multiplier(MULTIPLIERS[ring]);
			// It never leaves the board.
			float half = font.width(text) * size / 2.0F;
			float edge = PICTURE_WIDTH / 2.0F - 5.0F;
			x = Math.max(BOARD_CENTER - edge + half, Math.min(BOARD_CENTER + edge - half, x));
			if (size <= 0.05F) {
				continue;
			}
			if (ring <= 2) {
				Shapes.halo(graphics, x, y, half + 5.0F, FxMath.argb(0.4F * alpha * (1.0F - f), RING_COLORS[ring]));
			}
			small(graphics, font, text, x, y - 4.0F * size, size, FxMath.argb(alpha, FxMath.mix(RING_COLORS[ring], 0xFFFFFF, 0.8F * (1.0F - FxMath.clamp01(since / 0.3F)))), 0.5F);
		}
	}

	/** Top right: the multiplier of the run. It jumps with every ball, and once more when all are in. */
	private void drawTotal(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		float total = total(time);
		float punch = 0.0F;
		for (Ball ball : landedOrder) {
			float since = time - ball.start - FALL;
			punch = Math.max(punch, (0.28F - 0.05F * ball.reward.ring()) * (1.0F - FxMath.clamp01(since / 0.3F)));
		}
		float done = landedOrder.size() == balls.size() && !balls.isEmpty() ? time - lastLanding() - SUM_AFTER : -1.0F;
		if (done >= 0.0F && done < 0.5F) {
			punch = Math.max(punch, 0.4F * (float) Math.sin(Math.PI * done / 0.5F));
		}
		int ring = 0;
		while (ring < MULTIPLIERS.length - 1 && total < MULTIPLIERS[ring]) {
			ring++;
		}
		String text = multiplier(total);
		float right = PANEL_WIDTH / 2.0F - 8.0F;
		float room = 53.0F;
		// The middle stays where it is, so the number grows to all sides.
		float size = Math.min(1.7F, room / Math.max(1, font.width(text)));
		float half = font.width(text) * size / 2.0F;
		float x = right - half;
		float y = 12.5F;
		int color = ring == 0 ? FxMath.hsv(0.11F + 0.03F * (float) Math.sin(time * 5.0F), 0.6F, 1.0F) : RING_COLORS[ring];
		if (done >= 0.0F && done < 1.4F) {
			Shapes.halo(graphics, x, y, half + 14.0F, FxMath.argb(0.5F * (1.0F - done / 1.4F) * visible, color));
			Shapes.ring(graphics, x, y, 8.0F + 34.0F * FxMath.easeOutCubic(done / 1.4F), 1.0F, FxMath.argb(0.5F * (1.0F - done / 1.4F) * visible, color));
		}
		float grown = size * (1.0F + Math.min(punch, 3.5F / half));
		small(graphics, font, text, x, y - 4.0F * grown, grown, FxMath.argb(visible, FxMath.mix(color, 0xFFFFFF, Math.min(0.8F, 2.0F * punch))), 0.5F);
		small(graphics, font, Component.translatable("rngdropfx.plinko.multiplier").getString(), right, 22.5F, 0.6F,
				FxMath.argb(visible, Theme.hudThemed() ? Theme.TEXT_MUTED : 0xC8B8E0), 1.0F);
	}

	/** What lands in a ring: the jackpots, or how much it is worth at least. */
	private static String label(int ring) {
		if (ring == 0) {
			return Component.translatable("rngdropfx.plinko.ring.0").getString();
		}
		return ring == NucleusLoot.RINGS - 1 ? "<" + PriceTag.coins(NucleusLoot.worthOf(ring - 1)) : PriceTag.coins(NucleusLoot.worthOf(ring)) + "+";
	}

	/** Small text with its {@code anchor} (0 left, 0.5 middle, 1 right) at {@code x}. */
	private static void small(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, int argb, float anchor) {
		if ((argb >>> 24) <= 3) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x - font.width(text) * scale * anchor, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, argb, true);
		graphics.pose().popMatrix();
	}

	/**
	 * The reward of a ball that just landed: a flash and a ring burst in its slot, then the item jumps
	 * out of the slot, bigger than it will stay, and settles in it.
	 */
	private static void drawReveal(GuiGraphicsExtractor graphics, NucleusReward reward, int ring, int color, float cx, int slotTop, float since,
			float visible) {
		float f = FxMath.clamp01(since / REVEAL);
		if (f < 1.0F) {
			float flash = 1.0F - FxMath.clamp01(since / 0.25F);
			if (flash > 0.01F) {
				int left = Math.round(cx - DX / 2.0F + 1.0F);
				int right = Math.round(cx + DX / 2.0F - 1.0F);
				Paint.fill(graphics, left, slotTop, right, Math.round(slotTop + SLOT_HEIGHT), FxMath.argb(0.45F * flash * visible, FxMath.mix(color, 0xFFFFFF, 0.5F)));
			}
			float ringSize = 4.0F + 16.0F * FxMath.easeOutCubic(f) * (ring <= 1 ? 1.4F : 1.0F);
			float ringAlpha = (1.0F - f) * visible;
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, slotTop + 7.0F);
			graphics.pose().scale(1.0F, 0.7F);
			Shapes.ring(graphics, 0.0F, 0.0F, ringSize, 0.6F + 1.8F * (1.0F - f), FxMath.argb(ringAlpha, color));
			graphics.pose().popMatrix();
			Shapes.light(graphics, cx, slotTop + 7.0F, ringSize * 1.8F, FxMath.argb((ring <= 1 ? 0.6F : 0.3F) * ringAlpha, color));
		}
		// Up out of the slot and back, a bit bigger on the way.
		float jump = (float) Math.sin(Math.PI * f) * 11.0F;
		float size = 10.0F + 6.0F * (float) Math.sin(Math.PI * f) * (1.0F - 0.3F * f);
		if (f < 1.0F) {
			Shapes.halo(graphics, cx, slotTop + 7.0F - jump, size * 0.9F, FxMath.argb(0.35F * (1.0F - f) * visible, color));
		}
		ItemImages.draw(graphics, reward.name(), fallbackStack(ring), cx, slotTop + 7.0F - jump, size);
	}

	private static ItemStack fallbackStack(int ring) {
		return switch (ring) {
			case 0 -> Stacks.of(Items.NETHERITE_INGOT);
			case 1 -> Stacks.of(Items.AMETHYST_SHARD);
			case 2 -> Stacks.of(Items.LAPIS_LAZULI);
			case 3 -> Stacks.of(Items.EMERALD);
			default -> Stacks.of(Items.FLINT);
		};
	}

	/** The falling balls. They all look alike, a "?" on gold: the reward stays a secret until it lands. */
	private void drawBalls(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		for (Ball ball : balls) {
			float local = time - ball.start;
			if (local < 0.0F || ball.landed && local > FALL + 0.05F) {
				continue;
			}
			// A short trail of light.
			for (int k = 4; k >= 1; k--) {
				float earlier = local - k * 0.03F;
				if (earlier < 0.0F) {
					continue;
				}
				float[] trail = position(ball, earlier);
				Shapes.light(graphics, trail[0], trail[1], BALL_RADIUS * (2.0F - 0.25F * k), FxMath.argb(visible * 0.5F / k, SHINE));
			}
			float[] pos = position(ball, local);
			// Its shadow on the wall behind, away from the lamp at the upper left.
			Shapes.shadow(graphics, pos[0] + 2.4F, pos[1] + 3.4F, BALL_RADIUS * 1.5F, BALL_RADIUS * 1.5F, 0.55F * visible);
			// It rolls the way it goes: a turn for every length of its rim.
			float r = BALL_RADIUS * 1.12F;
			float turns = pos[0] / (float) (Math.PI * 2.0 * BALL_RADIUS) + local * 0.4F;
			Paint.sprite(graphics, BALL.loop(turns), pos[0] - r, pos[1] - r, pos[0] + r, pos[1] + r, FxMath.argb(visible * FxMath.clamp01(local / 0.12F), 0xFFFFFF));
			graphics.pose().pushMatrix();
			graphics.pose().translate(pos[0], pos[1]);
			graphics.pose().scale(0.75F, 0.75F);
			graphics.text(font, "?", -font.width("?") / 2 + 1, -font.lineHeight / 2 + 1, FxMath.argb(visible, 0x3A1E05), false);
			graphics.pose().popMatrix();
		}
	}

	/** Position of a ball {@code local} seconds after it was released, in panel coordinates. */
	private static float[] position(Ball ball, float local) {
		float x;
		float y;
		if (local < ENTRY) {
			float f = local / ENTRY;
			x = 0.0F;
			y = BOARD_TOP - 10.0F + (10.0F - BALL_RADIUS) * f * f;
		} else if (local < ENTRY + ROWS * ROW_TIME) {
			float progress = (local - ENTRY) / ROW_TIME;
			int row = Math.min(ROWS - 1, (int) progress);
			float f = progress - row;
			x = ball.xAt(row) + (ball.xAt(row + 1) - ball.xAt(row)) * f;
			y = BOARD_TOP + row * DY - BALL_RADIUS + DY * f * f - 5.0F * (float) Math.sin(Math.PI * f) * (1.0F - f);
		} else {
			float f = FxMath.clamp01((local - ENTRY - ROWS * ROW_TIME) / DROP);
			x = ball.xAt(ROWS);
			float from = BOARD_TOP + ROWS * DY - BALL_RADIUS;
			float to = SLOT_TOP + SLOT_HEIGHT / 2.0F;
			y = from + (to - from) * f * f;
		}
		return new float[] {BOARD_CENTER + x, y};
	}

	// ----- Worth -----

	/** Asks what the rewards, the costs and an average run are worth, a few times a second at most. */
	private void value(float time) {
		if (!priced || time - valuedAt < 0.3F) {
			return;
		}
		valuedAt = time;
		boolean instaSell = RngConfig.get().profitInstaSell;
		for (Ball ball : balls) {
			ball.worth = ProfitValues.worth(ball.reward.name(), ball.reward.count(), instaSell);
		}
		if (run != null) {
			costs = ProfitValues.cost(run.costs());
			if (run.session() != null && run.session().runs > 1) {
				average = ProfitValues.of(run.session(), instaSell).total() / run.session().runs;
			}
		}
	}

	/** What a reward counts for in the sorted list: its worth, or while that loads at least what its slot stands for. */
	private static long rank(Ball ball) {
		if (ball.worth >= 0L) {
			return ball.worth;
		}
		return ball.reward.isJackpot() ? Long.MAX_VALUE : NucleusLoot.worthOf(ball.reward.ring());
	}

	/** When the last ball lands. */
	private float lastLanding() {
		return balls.isEmpty() ? 0.0F : balls.get(balls.size() - 1).start + FALL;
	}

	private void drawList(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		boolean themed = Theme.hudThemed();
		String header = Component.translatable("rngdropfx.plinko.loot").getString();
		if (themed) {
			UiDraw.label(graphics, font, header, round(LIST_LEFT), round(PICTURE_TOP + 1.0F), FxMath.argb(visible, Theme.TEXT_MUTED));
		} else {
			graphics.text(font, header, round(LIST_LEFT), round(PICTURE_TOP + 1.0F), FxMath.argb(visible, 0xFFFFFF), true);
		}
		if (landedOrder.isEmpty()) {
			small(graphics, font, "…", LIST_LEFT, LIST_TOP, 0.75F, FxMath.argb(visible * 0.6F, 0xAAAAAA), 0.0F);
			return;
		}
		float sort = time - lastLanding() - SORT_AFTER;
		if (sort >= 0.0F && sorted == null && landedOrder.size() == balls.size()) {
			sorted = new ArrayList<>(landedOrder);
			sorted.sort((a, b) -> Long.compare(rank(b), rank(a)));
		}
		float moved = sorted == null ? 0.0F : FxMath.easeOutCubic(FxMath.clamp01(sort / SORT_TIME));
		int last = landedOrder.size() - 1;
		for (int i = last; i >= 0; i--) {
			Ball ball = landedOrder.get(i);
			float place = last - i;
			if (sorted != null) {
				place += (sorted.indexOf(ball) - place) * moved;
			}
			float inside = FxMath.clamp01(LIST_ROWS - 0.5F - place);
			if (inside > 0.01F) {
				drawListRow(graphics, font, ball, LIST_TOP + place * LIST_ROW, visible * inside, time, themed);
			}
		}
		int more = landedOrder.size() - LIST_ROWS;
		if (more > 0) {
			small(graphics, font, Component.translatable("rngdropfx.profit.more", more).getString(), LIST_LEFT + 12.0F, LIST_TOP + LIST_ROWS * LIST_ROW - 0.5F,
					0.6F, FxMath.argb(0.8F * visible, themed ? Theme.TEXT_FAINT : 0xAAAAAA), 0.0F);
		}
		if (priced) {
			drawProfit(graphics, font, visible, time, themed);
		}
	}

	/** One reward in the list: its picture, its name and count, and what it is worth. */
	private void drawListRow(GuiGraphicsExtractor graphics, Font font, Ball ball, float y, float alpha, float time, boolean themed) {
		float since = time - (ball.start + FALL);
		float x = LIST_LEFT + (1.0F - FxMath.easeOutCubic(FxMath.clamp01(since / 0.25F))) * 20.0F;
		int ring = ball.reward.ring();
		// A bar in the colour of its slot, bright while it is new.
		float fresh = 1.0F - FxMath.clamp01(since / 0.9F);
		Paint.fillAcross(graphics, LIST_LEFT - 3.0F, y - 0.9F, LIST_LEFT + LIST_WIDTH, y + LIST_ROW - 1.9F, FxMath.argb((0.13F + 0.4F * fresh) * alpha, RING_COLORS[ring]),
				FxMath.argb(0.0F, RING_COLORS[ring]));
		Paint.rect(graphics, LIST_LEFT - 3.0F, y - 0.9F, LIST_LEFT - 2.0F, y + LIST_ROW - 1.9F, FxMath.argb(alpha, RING_COLORS[ring]));
		ItemImages.draw(graphics, ball.reward.name(), fallbackStack(ring), x + 5.0F, y + 4.0F, 9.0F);
		String worth = !priced || ItemPrices.neverSold(ball.reward.name()) || ball.worth == 0L ? "" : ball.worth < 0L ? "…" : PriceTag.coins(ball.worth);
		float worthWidth = font.width(worth) * 0.7F;
		if (!worth.isEmpty()) {
			small(graphics, font, worth, LIST_LEFT + LIST_WIDTH - 1.0F, y + 1.2F, 0.7F, FxMath.argb(alpha, ring <= 1 ? PriceTag.GOLD : 0xE8DDB8), 1.0F);
		}
		String count = ball.reward.count() > 1 ? " ×" + PriceTag.count(ball.reward.count()) : "";
		float room = (LIST_WIDTH - 15.0F - worthWidth) / 0.7F - font.width(count);
		String name = UiDraw.ellipsize(font, ball.reward.name(), Math.round(room));
		int color = ring == 0 ? FxMath.hsv(time * 0.5F, 0.6F, 1.0F) : FxMath.mix(ball.reward.color(), 0xFFFFFF, 0.28F);
		small(graphics, font, name, x + 12.0F, y + 1.2F, 0.7F, FxMath.argb(alpha, color), 0.0F);
		small(graphics, font, count, x + 12.0F + font.width(name) * 0.7F, y + 1.2F, 0.7F, FxMath.argb(alpha, themed ? Theme.TEXT_FAINT : 0xAAAAAA), 0.0F);
	}

	/** Under the list: what the loot is worth so far, what the run used up, and the profit. */
	private void drawProfit(GuiGraphicsExtractor graphics, Font font, float visible, float time, boolean themed) {
		double loot = 0.0;
		boolean loading = false;
		for (Ball ball : landedOrder) {
			loading |= ball.worth < 0L;
			loot += Math.max(0L, ball.worth) * (double) FxMath.easeOutCubic(FxMath.clamp01((time - ball.start - FALL) / 0.5F));
		}
		if (loot <= 0.0 && !loading) {
			return;
		}
		float left = LIST_LEFT - 3.0F;
		float right = LIST_LEFT + LIST_WIDTH;
		float bottom = PICTURE_TOP + PICTURE_HEIGHT;
		// Without the profit tracker nobody noted what the run used up: then only the loot's worth.
		boolean tracked = run != null;
		float top = bottom - (tracked ? 41.0F : 18.0F);
		int line = themed ? Theme.LINE_STRONG : 0x6A5A90;
		UiDraw.roundRect(graphics, round(left), round(top), round(right), round(bottom), 5, FxMath.argb(0.55F * visible, themed ? Theme.BG : 0x05030A));
		UiDraw.roundBorder(graphics, round(left), round(top), round(right), round(bottom), 5, FxMath.argb(visible, line));
		int muted = FxMath.argb(visible, themed ? Theme.TEXT_MUTED : 0xC8B8E0);
		if (tracked) {
			small(graphics, font, Component.translatable("rngdropfx.plinko.worth").getString(), left + 6.0F, top + 5.0F, 0.7F, muted, 0.0F);
			small(graphics, font, PriceTag.coins(Math.round(loot)) + (loading ? " …" : ""), right - 6.0F, top + 5.0F, 0.7F, FxMath.argb(visible, 0xE8DDB8), 1.0F);
			small(graphics, font, Component.translatable(test ? "rngdropfx.plinko.costs_test" : "rngdropfx.plinko.costs").getString(), left + 6.0F, top + 13.0F, 0.7F, muted, 0.0F);
			small(graphics, font, costs > 0L ? PriceTag.coins(-costs) : run.costs().isEmpty() ? "0" : "…", right - 6.0F, top + 13.0F, 0.7F, FxMath.argb(visible, costs > 0L ? 0xFF8A7A : 0xE8DDB8), 1.0F);
			Paint.rect(graphics, left + 6.0F, top + 21.0F, right - 6.0F, top + 21.6F, FxMath.argb(visible, line));
		}
		float y = top + (tracked ? 25.0F : 5.5F);
		long profit = Math.round(loot) - (tracked ? costs : 0L);
		// Once everything is in, the sum gets its moment.
		float done = time - lastLanding();
		float pop = done > 0.4F && done < 0.8F ? 0.12F * (float) Math.sin(Math.PI * (done - 0.4F) / 0.4F) : 0.0F;
		if (done > 0.4F && done < 1.6F) {
			Shapes.halo(graphics, right - 26.0F, y + 3.0F, 16.0F, FxMath.argb(0.35F * (1.0F - (done - 0.4F) / 1.2F) * visible, PriceTag.GOLD));
		}
		small(graphics, font, Component.translatable(tracked ? "rngdropfx.plinko.profit" : "rngdropfx.plinko.worth").getString(), left + 6.0F, y, 0.85F, FxMath.argb(visible, themed ? Theme.TEXT : 0xFFFFFF), 0.0F);
		small(graphics, font, PriceTag.coins(profit), right - 6.0F, y - 1.0F - 4.0F * pop, 1.05F * (1.0F + pop), FxMath.argb(visible, profit < 0L ? 0xFF8A7A : PriceTag.GOLD), 1.0F);
		if (tracked && run.number() > 0) {
			String text = Component.translatable("rngdropfx.plinko.run", run.number()).getString();
			if (average != 0L) {
				text += "  ·  " + Component.translatable("rngdropfx.plinko.average", PriceTag.coins(average)).getString();
			}
			small(graphics, font, text, left + 6.0F, top + 34.0F, 0.55F, muted, 0.0F);
		}
	}

	private void drawJackpotText(GuiGraphicsExtractor graphics, Font font, float since, float time) {
		float alpha = Math.min(FxMath.clamp01(since / 0.2F), FxMath.clamp01((3.0F - since) / 0.5F));
		if (alpha <= 0.02F || jackpot == null) {
			return;
		}
		float pop = FxMath.easeOutBack(FxMath.clamp01(since / 0.4F));
		String text = Component.translatable("rngdropfx.plinko.jackpot").getString();
		float textScale = 2.6F * Math.max(0.05F, pop);
		float textWidth = DropAnimation.textWidth(font, text, true) * textScale;
		float y = BOARD_TOP + DY * 2.0F;
		int left = round(BOARD_CENTER - BOARD_WIDTH / 2.0F + 4.0F);
		int right = round(BOARD_CENTER + BOARD_WIDTH / 2.0F - 4.0F);
		if (Theme.hudThemed()) {
			int boxBottom = round(y + font.lineHeight * 2.6F + 20.0F);
			UiDraw.roundRect(graphics, left, round(y - 6.0F), right, boxBottom, 6, FxMath.argb(0.9F * alpha, Theme.BG));
			UiDraw.roundBorder(graphics, left, round(y - 6.0F), right, boxBottom, 6,
					FxMath.argb(alpha, FxMath.hsv(time * 0.6F, 0.6F, 1.0F)));
		} else {
			Paint.fill(graphics, left, round(y - 6.0F), right, round(y + font.lineHeight * 2.6F + 20.0F), FxMath.argb(0.7F * alpha, 0x120A00));
		}
		DropAnimation.drawChars(graphics, font, text, BOARD_CENTER - textWidth / 2.0F, y, textScale, true, alpha, 1.5F, time,
				(index, charCenter) -> FxMath.hsv(time * 0.6F + index * 0.08F, 0.7F, 1.0F));
		String name = jackpot.name();
		float nameScale = 1.0F;
		float nameWidth = font.width(name) * nameScale;
		DropAnimation.drawChars(graphics, font, name, BOARD_CENTER - nameWidth / 2.0F, y + font.lineHeight * 2.6F + 6.0F, nameScale, false,
				alpha, 0.0F, time, (index, charCenter) -> DropAnimation.shine(jackpot.color(), charCenter, time, nameWidth));
	}
}
