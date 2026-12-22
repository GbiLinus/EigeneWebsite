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
import dev.rngdropfx.nucleus.NucleusLoot;
import dev.rngdropfx.nucleus.NucleusReward;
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
 * down eight rows of pins into one of nine slots. The rarer the reward, the closer to the middle
 * it lands; the middle slot is the jackpot: the Quick Claw, Divan's Alloy or the Jade Dye.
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

	private static final float INTRO = 0.7F;
	private static final float ENTRY = 0.3F;
	private static final float ROW_TIME = 0.16F;
	private static final float DROP = 0.22F;
	private static final float FALL = ENTRY + ROWS * ROW_TIME + DROP;
	private static final float HOLD = 3.2F;
	private static final float OUTRO = 0.6F;

	/** Colours of the five rings, from the jackpot outwards. */
	static final int[] RING_COLORS = {0xFFD700, 0xC040FF, 0x5577FF, 0x55FF55, 0xAAAAAA};
	/** Every ball has this colour while it falls, so it does not give its reward away. */
	static final int MYSTERY = 0xD9DEEA;
	/** How long the reveal of a landed reward takes: it jumps out of its slot and settles. */
	private static final float REVEAL = 0.55F;

	private static final float TITLE_HEIGHT = 30.0F;
	private static final float BOARD_TOP = TITLE_HEIGHT + 16.0F;
	private static final float SLOT_TOP = BOARD_TOP + (ROWS - 1) * DY + 14.0F;
	private static final float SLOT_HEIGHT = 20.0F;
	private static final float BOARD_WIDTH = SLOTS * DX;
	private static final float LIST_WIDTH = 116.0F;
	private static final float PANEL_WIDTH = 12.0F + BOARD_WIDTH + 14.0F + LIST_WIDTH + 8.0F;
	private static final float PANEL_HEIGHT = SLOT_TOP + SLOT_HEIGHT + 18.0F;
	private static final float BOARD_CENTER = -PANEL_WIDTH / 2.0F + 12.0F + BOARD_WIDTH / 2.0F;
	private static final float LIST_LEFT = BOARD_CENTER + BOARD_WIDTH / 2.0F + 14.0F;
	private static final int LIST_ROWS = 11;

	private static final class Ball {
		final NucleusReward reward;
		final int slot;
		final boolean[] rights;
		final float start;
		int lastRow = -1;
		boolean landed;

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
	private final boolean fullscreen;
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

	PlinkoAnimation(List<NucleusReward> rewards, float durationMultiplier) {
		this(rewards, durationMultiplier, false);
	}

	PlinkoAnimation(List<NucleusReward> rewards, float durationMultiplier, boolean test) {
		this.test = test;
		this.speed = 1.0F / Math.max(0.3F, durationMultiplier);
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.PLINKO);
		this.startNanos = System.nanoTime();
		this.seed = startNanos;
		Random random = new Random(seed);

		// Commons first, the jackpot last for suspense.
		List<NucleusReward> ordered = new ArrayList<>(rewards);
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
		return (System.nanoTime() - startNanos) / 1.0E9F * speed;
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
					Paint.fill(graphics, 0, 0, width, height, FxMath.argb(flash, 0xFFD700));
				}
			}
			if (config.edgeGlow) {
				DropAnimation.drawEdgeGlow(graphics, width, height, time, visible * (1.0F - FxMath.clamp01((since - 2.2F) / 0.8F)), 5,
						FxMath.hsv(time * 0.4F, 0.6F, 1.0F));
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

		drawPanel(graphics, visible, time);
		drawTitle(graphics, font, visible, time);
		drawPins(graphics, visible, time);
		drawSlots(graphics, font, visible, time);
		drawBalls(graphics, font, visible, time);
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
			int split = round(LIST_LEFT - 7.0F);
			Paint.fill(graphics, split, round(TITLE_HEIGHT), split + 1, bottom - 8, FxMath.argb(visible, Theme.LINE));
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
		// Separator between board and list.
		int split = round(LIST_LEFT - 7.0F);
		Paint.fill(graphics, split, round(TITLE_HEIGHT), split + 1, bottom - 6, FxMath.argb(0.3F * visible, 0xFFFFFF));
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

	private void drawPins(GuiGraphicsExtractor graphics, float visible, float time) {
		int pinColor = FxMath.argb(0.85F * visible, Theme.hudThemed() ? Theme.TEXT_SUB : 0xD8D0E8);
		float limit = (MIDDLE + 0.3F) * DX;
		for (int row = 0; row < ROWS; row++) {
			float y = BOARD_TOP + row * DY;
			for (int j = -ROWS; j <= ROWS * 2; j++) {
				float x = (j - row / 2.0F) * DX;
				if (Math.abs(x) > limit) {
					continue;
				}
				int px = round(BOARD_CENTER + x);
				int py = round(y);
				Paint.fill(graphics, px - 1, py - 1, px + 1, py + 1, pinColor);
			}
		}
		// Pins light up for a moment when a ball hits them.
		for (Ball ball : balls) {
			float local = time - ball.start - ENTRY;
			if (local < 0.0F) {
				continue;
			}
			for (int row = 0; row < ROWS; row++) {
				float since = local - row * ROW_TIME;
				if (since < 0.0F || since > 0.3F) {
					continue;
				}
				float glow = 1.0F - since / 0.3F;
				int color = FxMath.argb(glow * visible, MYSTERY);
				int px = round(BOARD_CENTER + ball.xAt(row));
				int py = round(BOARD_TOP + row * DY);
				Paint.fill(graphics, px - 2, py - 2, px + 2, py + 2, color);
				Paint.fill(graphics, px - 1, py - 3, px + 1, py + 3, FxMath.argb(glow * 0.6F * visible, 0xFFFFFF));
				Paint.fill(graphics, px - 3, py - 1, px + 3, py + 1, FxMath.argb(glow * 0.6F * visible, 0xFFFFFF));
			}
		}
	}

	private void drawSlots(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		int slotTop = round(SLOT_TOP);
		int slotBottom = round(SLOT_TOP + SLOT_HEIGHT);
		int wall = Theme.hudThemed() ? FxMath.argb(visible, Theme.LINE_HOVER) : FxMath.argb(0.6F * visible, 0xFFFFFF);
		for (int slot = 0; slot < SLOTS; slot++) {
			int ring = Math.abs(slot - MIDDLE);
			int color = ring == 0 ? FxMath.hsv(time * 0.35F, 0.45F, 1.0F) : RING_COLORS[ring];
			float cx = BOARD_CENTER + (slot - MIDDLE) * DX;
			int left = round(cx - DX / 2.0F + 1.0F);
			int right = round(cx + DX / 2.0F - 1.0F);
			float hit = 1.0F - FxMath.clamp01((time - slotHitTime[slot]) / 0.5F);
			float fill = 0.22F + 0.45F * hit + (ring == 0 ? 0.12F * FxMath.pulse(time, 4.0F) : 0.0F);
			Paint.fillGradient(graphics, left, slotTop, right, slotBottom, FxMath.argb(fill * visible * 0.6F, color), FxMath.argb(fill * visible, color));
			Paint.fill(graphics, left, slotBottom - 1, right, slotBottom, FxMath.argb(visible, color));
			// Walls between the slots.
			Paint.fill(graphics, left - 1, slotTop - 6, left, slotBottom, wall);
			if (slot == SLOTS - 1) {
				Paint.fill(graphics, right, slotTop - 6, right + 1, slotBottom, wall);
			}
			NucleusReward last = slotLast[slot];
			if (last != null) {
				drawReveal(graphics, last, ring, color, cx, slotTop, time - slotHitTime[slot], visible);
				String count = "×" + slotCounts[slot];
				graphics.pose().pushMatrix();
				graphics.pose().translate(cx, slotTop + 14.0F);
				graphics.pose().scale(0.5F, 0.5F);
				graphics.text(font, count, -font.width(count) / 2, 0, FxMath.argb(visible, 0xFFFFFF), true);
				graphics.pose().popMatrix();
			}
			String label = Component.translatable("rngdropfx.plinko.ring." + ring).getString();
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, slotBottom + 3.0F);
			graphics.pose().scale(0.5F, 0.5F);
			graphics.text(font, label, -font.width(label) / 2, 0, FxMath.argb(visible, ring == 0 ? 0xFFD700 : RING_COLORS[ring]), true);
			graphics.pose().popMatrix();
		}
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
				Paint.fill(graphics, left, slotTop, right, Math.round(slotTop + SLOT_HEIGHT), FxMath.argb(0.75F * flash * visible, 0xFFFFFF));
			}
			float ringSize = 4.0F + 16.0F * FxMath.easeOutCubic(f) * (ring <= 1 ? 1.4F : 1.0F);
			float ringAlpha = (1.0F - f) * visible;
			for (int k = 0; k < 12; k++) {
				double angle = Math.PI * 2.0 * k / 12.0;
				float px = cx + (float) Math.cos(angle) * ringSize;
				float py = slotTop + 7.0F + (float) Math.sin(angle) * ringSize * 0.7F;
				Paint.fill(graphics, Math.round(px) - 1, Math.round(py) - 1, Math.round(px) + 1, Math.round(py) + 1, FxMath.argb(ringAlpha, color));
			}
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
			case 0 -> new ItemStack(Items.NETHERITE_INGOT);
			case 1 -> new ItemStack(Items.AMETHYST_SHARD);
			case 2 -> new ItemStack(Items.LAPIS_LAZULI);
			case 3 -> new ItemStack(Items.EMERALD);
			default -> new ItemStack(Items.FLINT);
		};
	}

	/** The falling balls. They all look alike, a "?" on silver: the reward stays a secret until it lands. */
	private void drawBalls(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		for (Ball ball : balls) {
			float local = time - ball.start;
			if (local < 0.0F || ball.landed && local > FALL + 0.05F) {
				continue;
			}
			int color = MYSTERY;
			// A short fading trail.
			for (int k = 3; k >= 1; k--) {
				float earlier = local - k * 0.035F;
				if (earlier < 0.0F) {
					continue;
				}
				float[] trail = position(ball, earlier);
				circle(graphics, trail[0], trail[1], BALL_RADIUS - k, FxMath.argb(visible * 0.18F / k, color));
			}
			float[] pos = position(ball, local);
			circle(graphics, pos[0], pos[1], BALL_RADIUS + 1.0F, FxMath.argb(visible * 0.9F, FxMath.mix(color, 0x000000, 0.45F)));
			circle(graphics, pos[0], pos[1], BALL_RADIUS, FxMath.argb(visible, color));
			// A small highlight and the question mark.
			Paint.fill(graphics, Math.round(pos[0]) - 3, Math.round(pos[1]) - 4, Math.round(pos[0]) - 1, Math.round(pos[1]) - 3,
					FxMath.argb(0.9F * visible, 0xFFFFFF));
			graphics.pose().pushMatrix();
			graphics.pose().translate(pos[0], pos[1]);
			graphics.pose().scale(0.75F, 0.75F);
			graphics.text(font, "?", -font.width("?") / 2 + 1, -font.lineHeight / 2 + 1, FxMath.argb(visible, 0x3A3F55), false);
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
			y = BOARD_TOP - 18.0F + (18.0F - BALL_RADIUS) * f * f;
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

	private static void circle(GuiGraphicsExtractor graphics, float x, float y, float radius, int color) {
		if (radius <= 0.5F) {
			return;
		}
		int r = Math.round(radius);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.round(Math.sqrt(Math.max(0, radius * radius - dy * dy)));
			Paint.fill(graphics, -half, dy, half + 1, dy + 1, color);
		}
		graphics.pose().popMatrix();
	}

	private void drawList(GuiGraphicsExtractor graphics, Font font, float visible, float time) {
		float x = LIST_LEFT;
		float y = TITLE_HEIGHT + 2.0F;
		boolean themed = Theme.hudThemed();
		String header = Component.translatable("rngdropfx.plinko.loot").getString();
		if (themed) {
			UiDraw.label(graphics, font, header, round(x), round(y), FxMath.argb(visible, Theme.TEXT_MUTED));
		} else {
			graphics.text(font, header, round(x), round(y), FxMath.argb(visible, 0xFFFFFF), true);
		}
		y += 12.0F;
		int shown = 0;
		for (int i = landedOrder.size() - 1; i >= 0 && shown < LIST_ROWS; i--, shown++) {
			Ball ball = landedOrder.get(i);
			float since = time - (ball.start + FALL);
			float slide = (1.0F - FxMath.easeOutCubic(FxMath.clamp01(since / 0.25F))) * 20.0F;
			float alpha = visible * (shown >= LIST_ROWS - 2 ? 0.5F : 1.0F);
			int ring = ball.reward.ring();
			ItemImages.draw(graphics, ball.reward.name(), fallbackStack(ring), x + 5.0F + slide, y + 4.0F, 9.0F);
			String count = ball.reward.count() > 1 ? " ×" + ball.reward.count() : "";
			String name = ball.reward.name();
			float maxWidth = (LIST_WIDTH - 14.0F - font.width(count) * 0.75F) / 0.75F;
			if (font.width(name) > maxWidth) {
				while (name.length() > 1 && font.width(name + "…") > maxWidth) {
					name = name.substring(0, name.length() - 1);
				}
				name = name + "…";
			}
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 12.0F + slide, y + 1.0F);
			graphics.pose().scale(0.75F, 0.75F);
			int color = ring == 0 ? FxMath.hsv(time * 0.5F, 0.6F, 1.0F) : ball.reward.color();
			graphics.text(font, name, 0, 0, FxMath.argb(alpha, color), true);
			graphics.text(font, count, font.width(name), 0, FxMath.argb(alpha, themed ? Theme.TEXT_FAINT : 0xAAAAAA), true);
			graphics.pose().popMatrix();
			y += 11.0F;
		}
		if (landedOrder.isEmpty()) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(0.75F, 0.75F);
			graphics.text(font, "…", 0, 0, FxMath.argb(visible * 0.6F, 0xAAAAAA), true);
			graphics.pose().popMatrix();
			return;
		}
		drawBestPrice(graphics, font, visible, themed);
	}

	/** Under the list: the most valuable reward so far and what it is worth. */
	private void drawBestPrice(GuiGraphicsExtractor graphics, Font font, float visible, boolean themed) {
		NucleusReward best = null;
		long bestCoins = -1L;
		for (Ball ball : landedOrder) {
			ItemPrices.Lookup lookup = ItemPrices.lookup(ball.reward.name());
			if (lookup.state() == ItemPrices.State.OFF) {
				return;
			}
			long coins = lookup.known() ? lookup.coins() * ball.reward.count() : -1L;
			// Without prices yet, the rarer ring counts: the jackpot before the commons.
			boolean better = best == null || coins > bestCoins
					|| coins == bestCoins && ball.reward.ring() < best.ring();
			if (better) {
				best = ball.reward;
				bestCoins = coins;
			}
		}
		if (best == null) {
			return;
		}
		float centerX = LIST_LEFT + LIST_WIDTH / 2.0F - 4.0F;
		float y = PANEL_HEIGHT - 26.0F;
		String label = Component.translatable("rngdropfx.price.best", best.name()).getString();
		SceneReveal.fitted(graphics, font, label, centerX, y, 0.65F, FxMath.argb(visible, themed ? Theme.TEXT_MUTED : 0xC8B8E0), false,
				LIST_LEFT - 6.0F, LIST_LEFT + LIST_WIDTH);
		String name = best.count() > 1 ? best.count() + "x " + best.name() : best.name();
		PriceTag.draw(graphics, PriceTag.line(name), font, centerX, y + 8.0F, 0.75F, visible, LIST_LEFT - 6.0F, LIST_LEFT + LIST_WIDTH);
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
