package dev.rngdropfx.fx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.items.ItemImages;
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
 * Dragon Crash: the gamble game Crash, played with Ender Dragon loot. A dragon head rides a
 * rising line while the multiplier climbs; the line crashes at the value of the loot. The rarer
 * the drop, the higher it goes: 100x for the Legendary Ender Dragon pet or the Pearlescent Dye,
 * 75x for Power VII. Then the loot is revealed.
 *
 * <p>The round opens with your stake: the Summoning Eyes you placed light up on the altar.
 *
 * <p>Loot that drops while the line still flies joins the round: the line then flies on to the
 * highest value, and the other drops are listed in the reveal.
 */
final class CrashAnimation implements HudAnimation {
	private static final float PANEL_WIDTH = 360.0F;
	private static final float PANEL_HEIGHT = 208.0F;
	private static final float HEADER = 32.0F;
	private static final float LADDER_WIDTH = 112.0F;
	private static final float GRAPH_LEFT = -PANEL_WIDTH / 2.0F + 30.0F;
	private static final float LABEL_GAP = 9.0F;
	private static final float GRAPH_RIGHT = PANEL_WIDTH / 2.0F - LADDER_WIDTH - 14.0F;
	private static final float GRAPH_TOP = HEADER + 8.0F;
	private static final float GRAPH_BOTTOM = PANEL_HEIGHT - 24.0F;
	private static final float LADDER_LEFT = GRAPH_RIGHT + 10.0F;
	private static final int HISTORY_SIZE = 5;
	private static final int CRASH_RED = 0xFF4A3D;

	/** Crash points of this session, newest last. */
	private static final Deque<Float> HISTORY = new ArrayDeque<>();

	private record Loot(DropEvent event, DragonLoot.Kind kind, float multiplier) {
	}

	/** A milestone the line passed, for the pop on screen. */
	private record Pop(float milestone, float time) {
	}

	private final List<Loot> loot = new ArrayList<>();
	private final List<Pop> pops = new ArrayList<>();
	private final CrashTimeline timeline;
	private final float speed;
	private final boolean preview;
	private Loot best;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack dragonHead;
	private ItemStack summoningEye;

	private float lastTickSound = -10.0F;
	private float lastFlap;
	private float lastMultiplier = 1.0F;
	private int countdownBeeps;
	private int eyesSounded;
	private boolean tookOff;
	private boolean crashed;
	private boolean revealed;
	private boolean burstPending;

	/**
	 * @param multiplier the crash point, from {@link DragonLoot#multiplier}
	 * @param eyes       your Summoning Eyes in this fight, shown first; 0 leaves that part out
	 * @param preview    true in the menu preview: the round is not added to the session history
	 */
	CrashAnimation(DropEvent event, DragonLoot.Kind kind, float multiplier, int eyes, float durationMultiplier, boolean preview) {
		this.best = new Loot(event, kind, multiplier);
		this.loot.add(best);
		this.timeline = new CrashTimeline(multiplier, eyes);
		this.speed = 1.0F / Math.max(0.3F, durationMultiplier);
		this.preview = preview;
	}

	/**
	 * More dragon loot arrived: it joins this round if the line has not crashed yet.
	 *
	 * @return true if it joined; false if a new round must start for it
	 */
	boolean absorb(DropEvent event, DragonLoot.Kind kind, float multiplier) {
		if (!timeline.raise(time(), multiplier)) {
			return false;
		}
		Loot added = new Loot(event, kind, multiplier);
		loot.add(added);
		if (multiplier > best.multiplier()) {
			best = added;
		}
		return true;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		if (RngConfig.get().sounds) {
			sounds.schedule(0, SoundEvents.ENDER_DRAGON_GROWL, 1.25F, 0.3F);
			sounds.schedule(3, SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.5F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		boolean sound = RngConfig.get().sounds;
		CrashTimeline.Phase phase = timeline.phaseAt(t);

		// Your eyes light up on the altar, one by one.
		int lit = timeline.eyesLit(t);
		while (eyesSounded < lit) {
			eyesSounded++;
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.END_PORTAL_FRAME_FILL, 0.9F + 0.06F * eyesSounded, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_CHIME.value(),
						Math.min(2.0F, 0.6F * (float) Math.pow(2.0, (eyesSounded - 1) * 2 / 12.0)), 0.4F);
				if (eyesSounded == timeline.eyes()) {
					SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.6F);
				}
			}
		}

		// Countdown before take-off: two beeps, then the launch.
		float left = timeline.bettingLeft(t);
		int beepsDue = left <= 0.0F ? 3 : left <= 1.0F ? 2 : left <= 2.0F ? 1 : 0;
		while (countdownBeeps < beepsDue) {
			countdownBeeps++;
			if (sound && countdownBeeps < 3) {
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_BIT.value(), 1.0F + 0.12F * countdownBeeps, 0.5F);
			}
		}
		if (!tookOff && phase != CrashTimeline.Phase.BETTING) {
			tookOff = true;
			lastFlap = t;
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.FIRECHARGE_USE, 0.8F, 0.5F);
				SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_FLAP, 1.0F, 0.6F);
			}
		}

		if (phase == CrashTimeline.Phase.FLIGHT) {
			float multiplier = timeline.multiplierAt(t);
			passMilestones(minecraft, multiplier, t, sound);
			if (t - lastTickSound >= CrashTimeline.tickInterval(multiplier)) {
				lastTickSound = t;
				if (sound) {
					float pitch = Math.min(2.0F, 0.9F + 0.22F * (float) Math.log(multiplier));
					SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.3F);
				}
			}
			if (t - lastFlap >= 1.3F) {
				lastFlap = t;
				if (sound) {
					SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_FLAP, 0.9F + 0.05F * (float) Math.log(multiplier), 0.25F);
				}
			}
		}

		if (!crashed && timeline.sinceCrash(t) >= 0.0F) {
			crashed = true;
			passMilestones(minecraft, timeline.target(), t, sound);
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 0.7F);
			}
			if (!preview) {
				HISTORY.addLast(timeline.target());
				while (HISTORY.size() > HISTORY_SIZE) {
					HISTORY.pollFirst();
				}
			}
		}

		if (!revealed && timeline.sinceReveal(t) >= 0.0F) {
			revealed = true;
			burstPending = true;
			if (sound && sounds != null) {
				if (timeline.target() >= 50.0F) {
					sounds.playJackpot();
				} else {
					sounds.playFor(best.event());
				}
			}
			if (sound && timeline.target() >= 75.0F) {
				SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_DEATH, 1.3F, 0.25F);
			}
		}
	}

	private void passMilestones(Minecraft minecraft, float multiplier, float t, boolean sound) {
		int[] semitones = {0, 4, 7, 12, 16, 19, 24};
		for (float milestone : CrashTimeline.milestonesBetween(lastMultiplier, multiplier)) {
			pops.add(new Pop(milestone, t));
			if (!sound) {
				continue;
			}
			int index = 0;
			while (index < CrashTimeline.MILESTONES.length - 1 && CrashTimeline.MILESTONES[index] < milestone) {
				index++;
			}
			float pitch = Math.min(2.0F, 0.6F * (float) Math.pow(2.0, semitones[index] / 12.0));
			SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_PLING.value(), pitch, 0.6F);
			if (milestone >= 25.0F) {
				SoundScheduler.playNow(minecraft, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F + 0.1F * index, 0.4F);
			}
			if (milestone >= 75.0F) {
				SoundScheduler.playNow(minecraft, SoundEvents.BEACON_POWER_SELECT, 1.4F, 0.4F);
			}
		}
		lastMultiplier = Math.max(lastMultiplier, multiplier);
	}

	@Override
	public boolean isFinished() {
		return startNanos >= 0L && timeline.isDone(time());
	}

	@Override
	public void hurry() {
		timeline.hurry(time());
	}

	@Override
	public boolean skip() {
		timeline.skip(time());
		return true;
	}

	@Override
	public String phase() {
		return timeline.phaseAt(time()).name();
	}

	@Override
	public float progress() {
		return timeline.progress(time());
	}

	/** The crash point of this round. Used by the automated client test. */
	float target() {
		return timeline.target();
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || timeline.isDone(t)) {
			return;
		}
		float visible = timeline.visibility(t);
		if (visible <= 0.01F) {
			return;
		}
		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		float scale = Math.min(config.hudScaleValue(), Math.min((width - 8) / PANEL_WIDTH, (height - 8) / PANEL_HEIGHT));
		float pop = t < 0.35F ? FxMath.easeOutBack(FxMath.clamp01(t / 0.35F)) : 1.0F;
		float centerX = width / 2.0F;
		float top = Math.max(4.0F, Math.min(height * 0.1F + config.hudYOffset, height - PANEL_HEIGHT * scale - 4.0F));

		float sinceCrash = timeline.sinceCrash(t);
		float sinceReveal = timeline.sinceReveal(t);
		float shake = sinceCrash >= 0.0F && sinceCrash < 0.6F ? (1.0F - sinceCrash / 0.6F) * 5.0F : 0.0F;
		float shakeX = shake * (float) Math.sin(t * 83.0F);
		float shakeY = shake * (float) Math.cos(t * 71.0F);

		if (config.screenFlash && sinceCrash >= 0.0F && sinceCrash < 0.5F) {
			graphics.fill(0, 0, width, height, FxMath.argb((1.0F - sinceCrash / 0.5F) * 0.3F * visible, CRASH_RED));
		}
		if (config.edgeGlow && sinceReveal >= 0.0F && timeline.target() >= 25.0F) {
			int glow = timeline.target() >= 75.0F ? FxMath.hsv(t * 0.4F, 0.6F, 1.0F) : lootColor(best);
			DropAnimation.drawEdgeGlow(graphics, width, height, t, visible, best.event().tier().level(), glow);
		}
		if (burstPending) {
			burstPending = false;
			if (config.confetti) {
				float bx = centerX + (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F * scale;
				float by = top + (GRAPH_TOP + GRAPH_BOTTOM) / 2.0F * scale;
				int[] palette = timeline.target() >= 75.0F
						? new int[] {0xFFD700, 0xFFFFFF, 0xFF55FF, 0x55FFFF, 0xB04DFF}
						: new int[] {lootColor(best), 0xFFFFFF, 0xB04DFF};
				int count = Math.round(30.0F + 40.0F * (float) Math.log(timeline.target()));
				confetti.burst(bx, by, count, palette, timeline.target() >= 50.0F ? 1.5F : 1.0F);
				if (timeline.target() >= 75.0F) {
					confetti.rain(width, 120, palette);
				}
			}
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX + shakeX, top + shakeY);
		graphics.pose().scale(scale * pop, scale * pop);
		drawPanel(graphics, visible, t);
		drawHeader(graphics, font, visible, t);
		drawGraph(graphics, font, visible, t);
		drawLadder(graphics, font, visible, t);
		drawFooter(graphics, font, visible, t);
		if (sinceReveal >= 0.0F) {
			drawReveal(graphics, font, visible, t, sinceReveal);
		}
		graphics.pose().popMatrix();
	}

	private static int round(float value) {
		return Math.round(value);
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	/** The multiplier as the round shows it, e.g. "12.34x". */
	static String format(float multiplier) {
		return String.format(Locale.ROOT, "%.2fx", multiplier);
	}

	/** Short form for the ladder: "100x", "3.5x". */
	private static String formatShort(float multiplier) {
		if (Math.abs(multiplier - Math.round(multiplier)) < 0.01F) {
			return Math.round(multiplier) + "x";
		}
		return String.format(Locale.ROOT, "%.1fx", multiplier);
	}

	/** Colour of the multiplier: it turns warmer and rarer the higher it climbs. */
	static int multiplierColor(float multiplier, float time) {
		if (multiplier >= 100.0F) {
			return FxMath.hsv(time * 0.5F, 0.55F, 1.0F);
		}
		if (multiplier >= 75.0F) {
			return 0xFFAA00;
		}
		if (multiplier >= 50.0F) {
			return 0xFF55FF;
		}
		if (multiplier >= 25.0F) {
			return 0xC040FF;
		}
		if (multiplier >= 10.0F) {
			return 0x5599FF;
		}
		if (multiplier >= 5.0F) {
			return 0x55FF55;
		}
		if (multiplier >= 2.0F) {
			return 0x55FFFF;
		}
		return 0xE8ECF5;
	}

	private static int lootColor(Loot entry) {
		int color = entry.event().itemColor();
		return color == 0 ? entry.kind().color() : color;
	}

	private static void text(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, int argb, boolean shadow) {
		if ((argb >>> 24) <= 3 || text.isEmpty()) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, argb, shadow);
		graphics.pose().popMatrix();
	}

	private static void centered(GuiGraphicsExtractor graphics, Font font, String text, float centerX, float y, float scale, int argb,
			boolean shadow) {
		text(graphics, font, text, centerX - font.width(text) * scale / 2.0F, y, scale, argb, shadow);
	}

	private int chrome(float t) {
		if (timeline.sinceCrash(t) < 0.0F) {
			return Theme.hudThemed() ? Theme.accent() : 0xB04DFF;
		}
		return timeline.target() >= 75.0F ? FxMath.hsv(t * 0.3F, 0.7F, 1.0F) : lootColor(best);
	}

	private void drawPanel(GuiGraphicsExtractor graphics, float visible, float t) {
		int left = round(-PANEL_WIDTH / 2.0F);
		int right = round(PANEL_WIDTH / 2.0F);
		int bottom = round(PANEL_HEIGHT);
		int chrome = chrome(t);
		if (Theme.hudThemed()) {
			UiDraw.shadow(graphics, left, 0, right, bottom, 8, visible);
			UiDraw.roundRect(graphics, left, 0, right, bottom, 8, FxMath.argb(0.94F * visible, Theme.PANEL));
			graphics.fillGradient(left + 1, 3, right - 1, round(HEADER + 8), FxMath.argb(0.2F * visible, chrome), FxMath.argb(0.0F, chrome));
			UiDraw.roundBorder(graphics, left, 0, right, bottom, 8, FxMath.argb(visible, Theme.LINE_STRONG));
			UiDraw.glowLine(graphics, left + 10, right - 10, 0, visible, chrome);
		} else {
			graphics.fill(left, 0, right, bottom, FxMath.argb(0.84F * visible, 0x0B0814));
			graphics.fillGradient(left, 0, right, round(HEADER + 6), FxMath.argb(0.35F * visible, 0x4A1A7A), FxMath.argb(0.0F, 0x4A1A7A));
			int border = FxMath.argb(visible, chrome);
			graphics.fill(left, 0, right, 1, border);
			graphics.fill(left, bottom - 1, right, bottom, border);
			graphics.fill(left, 0, left + 1, bottom, border);
			graphics.fill(right - 1, 0, right, bottom, border);
		}
		int split = round(LADDER_LEFT - 5.0F);
		graphics.fill(split, round(GRAPH_TOP), split + 1, round(GRAPH_BOTTOM), FxMath.argb(visible, Theme.hudThemed() ? Theme.LINE : 0x3A2A55));
	}

	private void drawHeader(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		float left = -PANEL_WIDTH / 2.0F;
		ItemImages.draw(graphics, "", dragonHead(), left + 17.0F, 15.0F, 16.0F);
		String title = tr("rngdropfx.crash.title");
		float titleScale = 1.35F;
		float titleWidth = DropAnimation.textWidth(font, title, true) * titleScale;
		boolean themed = Theme.hudThemed();
		int titleColor = themed ? Theme.palette().text() : 0xE0B0FF;
		DropAnimation.drawChars(graphics, font, title, left + 30.0F, 5.0F, titleScale, true, visible, 0.0F, t,
				(index, charCenter) -> DropAnimation.shine(titleColor, charCenter, t, titleWidth / titleScale));
		String sub = timeline.eyes() > 0
				? tr("rngdropfx.crash.subtitle_eyes", loot.size(), timeline.eyes())
				: tr("rngdropfx.crash.subtitle", loot.size());
		text(graphics, font, sub, left + 30.0F, 20.0F, 0.65F, FxMath.argb(visible, themed ? Theme.TEXT_MUTED : 0xB8A8D0), !themed);

		// Earlier rounds of this session, newest first, like the history bar of a Crash table.
		float x = PANEL_WIDTH / 2.0F - 10.0F;
		int shown = 0;
		Float[] history = HISTORY.toArray(new Float[0]);
		for (int i = history.length - 1; i >= 0 && shown < HISTORY_SIZE; i--, shown++) {
			float value = history[i];
			String label = formatShort(value);
			float pillWidth = font.width(label) * 0.6F + 8.0F;
			int color = multiplierColor(value, t);
			int x1 = round(x - pillWidth);
			UiDraw.roundRect(graphics, x1, 8, round(x), 18, 4, FxMath.argb(0.22F * visible, color));
			text(graphics, font, label, x1 + 4.0F, 10.5F, 0.6F, FxMath.argb(visible, color), false);
			x -= pillWidth + 4.0F;
		}
		if (shown > 0) {
			String label = tr("rngdropfx.crash.history");
			text(graphics, font, label, x - font.width(label) * 0.55F, 10.8F, 0.55F, FxMath.argb(0.8F * visible, Theme.TEXT_MUTED), false);
		}
	}

	private ItemStack dragonHead() {
		if (dragonHead == null) {
			dragonHead = new ItemStack(Items.DRAGON_HEAD);
		}
		return dragonHead;
	}

	private float lineY(float multiplier, float axisTop) {
		float height = GRAPH_BOTTOM - GRAPH_TOP;
		return GRAPH_BOTTOM - (multiplier - 1.0F) / (axisTop - 1.0F) * height;
	}

	private void drawGraph(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		boolean themed = Theme.hudThemed();
		float graphWidth = GRAPH_RIGHT - GRAPH_LEFT;
		graphics.fill(round(GRAPH_LEFT), round(GRAPH_TOP), round(GRAPH_RIGHT), round(GRAPH_BOTTOM),
				FxMath.argb(0.55F * visible, themed ? Theme.BG_DEEP : 0x05030A));

		if (timeline.phaseAt(t) == CrashTimeline.Phase.EYES) {
			drawAltar(graphics, font, visible, t);
			return;
		}
		// The graph fades in after the eyes.
		float since = timeline.eyes() > 0 ? timeline.sinceBetting(t) : 1.0F;
		visible *= FxMath.clamp01(since / 0.3F);

		float multiplier = timeline.multiplierAt(t);
		float flown = timeline.flightSeconds(t);
		float axisTop = CrashTimeline.axisTop(multiplier);
		float axisSeconds = CrashTimeline.axisSeconds(flown);
		float sinceCrash = timeline.sinceCrash(t);

		// Grid lines with labels: multipliers on the left, seconds below.
		int grid = FxMath.argb(0.08F * visible, 0xFFFFFF);
		int gridText = FxMath.argb(0.7F * visible, Theme.TEXT_MUTED);
		float step = CrashTimeline.gridStep(axisTop);
		// Labels end left of the dragon head, which waits at the origin until takeoff.
		text(graphics, font, "1x", GRAPH_LEFT - LABEL_GAP - font.width("1x") * 0.5F, GRAPH_BOTTOM - 2.0F, 0.5F, gridText, false);
		for (float value = CrashTimeline.firstGridLine(step); value < axisTop; value += step) {
			int y = round(lineY(value, axisTop));
			graphics.fill(round(GRAPH_LEFT), y, round(GRAPH_RIGHT), y + 1, grid);
			String label = formatShort(value);
			text(graphics, font, label, GRAPH_LEFT - LABEL_GAP - font.width(label) * 0.5F, y - 2.0F, 0.5F, gridText, false);
		}
		float secondStep = axisSeconds > 30.0F ? 10.0F : axisSeconds > 14.0F ? 5.0F : 2.0F;
		for (float second = secondStep; second < axisSeconds; second += secondStep) {
			int x = round(GRAPH_LEFT + second / axisSeconds * graphWidth);
			graphics.fill(x, round(GRAPH_TOP), x + 1, round(GRAPH_BOTTOM), grid);
			String label = Math.round(second) + "s";
			text(graphics, font, label, x - font.width(label) * 0.25F, GRAPH_BOTTOM + 2.0F, 0.5F, gridText, false);
		}

		// The line and the area under it.
		int color = sinceCrash >= 0.0F ? CRASH_RED : multiplierColor(multiplier, t);
		int columns = round(graphWidth * FxMath.clamp01(flown / axisSeconds));
		float previousY = GRAPH_BOTTOM;
		int lineColor = FxMath.argb(visible, color);
		for (int column = 0; column <= columns; column++) {
			float seconds = column / graphWidth * axisSeconds;
			float value = Math.min(timeline.target(), CrashTimeline.multiplierAfter(seconds));
			float y = lineY(value, axisTop);
			int x = round(GRAPH_LEFT) + column;
			graphics.fillGradient(x, round(y), x + 1, round(GRAPH_BOTTOM), FxMath.argb(0.3F * visible, color), FxMath.argb(0.02F * visible, color));
			graphics.fill(x, round(Math.min(previousY, y)) - 1, x + 1, round(Math.max(previousY, y)) + 1, lineColor);
			previousY = y;
		}
		float headX = GRAPH_LEFT + graphWidth * FxMath.clamp01(flown / axisSeconds);
		float headY = lineY(multiplier, axisTop);

		drawPops(graphics, font, visible, t, axisTop, headX);

		CrashTimeline.Phase phase = timeline.phaseAt(t);
		if (phase == CrashTimeline.Phase.BETTING || phase == CrashTimeline.Phase.FLIGHT) {
			drawFlame(graphics, visible, t, headX, headY, axisTop, axisSeconds, graphWidth, phase == CrashTimeline.Phase.FLIGHT);
			float bob = phase == CrashTimeline.Phase.FLIGHT ? (float) Math.sin(t * 9.0F) * 1.2F : 0.0F;
			UiDraw.circle(graphics, headX, headY + bob, 8.0F, FxMath.argb(0.22F * visible, color));
			ItemImages.draw(graphics, "", dragonHead(), headX, headY + bob - 2.0F, 14.0F);
		} else if (sinceCrash < 1.2F) {
			drawExplosion(graphics, visible, sinceCrash, headX, headY);
		}

		if (timeline.sinceReveal(t) < 0.0F) {
			drawBigNumber(graphics, font, visible, t, multiplier, phase);
		}
	}

	/** Your stake: the eight frames of the altar, your Summoning Eyes light up one by one. */
	private void drawAltar(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		float centerX = (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F;
		float centerY = GRAPH_TOP + (GRAPH_BOTTOM - GRAPH_TOP) * 0.5F;
		int eyes = timeline.eyes();
		int lit = timeline.eyesLit(t);
		float fadeOut = 1.0F - FxMath.clamp01((timeline.sinceBetting(t) + 0.3F) / 0.3F);
		float alpha = visible * fadeOut;
		int purple = 0xB04DFF;

		String title = tr("rngdropfx.crash.eyes_title");
		int titleWidth = UiDraw.labelWidth(font, title);
		UiDraw.label(graphics, font, title, round(centerX - titleWidth / 2.0F), round(GRAPH_TOP + 6.0F), FxMath.argb(alpha, Theme.TEXT_MUTED));

		// A soft purple glow that grows with every eye.
		float glow = lit / 8.0F;
		UiDraw.circle(graphics, centerX, centerY, 26.0F + 18.0F * glow, FxMath.argb(0.06F * alpha * (0.5F + glow), purple));
		UiDraw.circle(graphics, centerX, centerY, 18.0F + 10.0F * glow, FxMath.argb(0.08F * alpha * (0.5F + glow), purple));

		float radiusX = 48.0F;
		float radiusY = 38.0F;
		for (int i = 0; i < SummoningEyes.ALTAR_SIZE; i++) {
			double angle = -Math.PI / 2.0 + Math.PI * 2.0 * i / SummoningEyes.ALTAR_SIZE;
			float x = centerX + (float) Math.cos(angle) * radiusX;
			float y = centerY + (float) Math.sin(angle) * radiusY;
			int x1 = round(x - 8.0F);
			int y1 = round(y - 8.0F);
			UiDraw.roundRect(graphics, x1, y1, x1 + 16, y1 + 16, 3, FxMath.argb(0.95F * alpha, 0x1C2A26));
			UiDraw.roundBorder(graphics, x1, y1, x1 + 16, y1 + 16, 3, FxMath.argb(alpha, 0x4C7A62));
			if (i < lit) {
				float since = timeline.sinceEyeLit(t, i);
				float pop = FxMath.easeOutBack(FxMath.clamp01(since / 0.25F));
				float flash = 1.0F - FxMath.clamp01(since / 0.4F);
				UiDraw.circle(graphics, x, y, 9.0F + 6.0F * flash, FxMath.argb((0.25F + 0.45F * flash) * alpha, purple));
				ItemImages.draw(graphics, "Summoning Eye", summoningEye(), x, y, 12.0F * pop);
			} else if (i >= eyes) {
				// Eyes of the other players: only a faint mark, they are not yours.
				graphics.fill(round(x) - 1, round(y) - 1, round(x) + 1, round(y) + 1, FxMath.argb(0.4F * alpha, Theme.TEXT_FAINT));
			}
		}

		String count = Integer.toString(lit);
		float countScale = 3.0F + 0.4F * (1.0F - FxMath.clamp01(timeline.sinceEyeLit(t, Math.max(0, lit - 1)) / 0.2F)) * (lit > 0 ? 1.0F : 0.0F);
		float countWidth = font.width(count) * countScale;
		float slashWidth = font.width("/8") * 1.2F;
		float startX = centerX - (countWidth + slashWidth) / 2.0F;
		text(graphics, font, count, startX, centerY - 4.5F * countScale, countScale, FxMath.argb(alpha, lit > 0 ? 0xE0B0FF : Theme.TEXT_FAINT), true);
		text(graphics, font, "/8", startX + countWidth + 1.0F, centerY + 4.5F * countScale - 11.0F, 1.2F, FxMath.argb(alpha, Theme.TEXT_MUTED), false);

		String placed = tr(eyes == 1 ? "rngdropfx.crash.eyes_placed_one" : "rngdropfx.crash.eyes_placed", eyes);
		centered(graphics, font, placed, centerX, centerY + radiusY + 13.0F, 0.8F, FxMath.argb(alpha, Theme.TEXT_SUB), false);
		float qualityAlpha = lit >= eyes ? FxMath.clamp01(timeline.sinceEyeLit(t, eyes - 1) / 0.3F) : 0.0F;
		String quality = tr("rngdropfx.crash.eyes_quality", eyes * SummoningEyes.QUALITY_PER_EYE);
		centered(graphics, font, quality, centerX, centerY + radiusY + 23.0F, 0.7F, FxMath.argb(alpha * qualityAlpha, 0xE0B0FF), false);
	}

	private ItemStack summoningEye() {
		if (summoningEye == null) {
			summoningEye = new ItemStack(Items.ENDER_EYE);
		}
		return summoningEye;
	}

	private void drawFlame(GuiGraphicsExtractor graphics, float visible, float t, float headX, float headY, float axisTop, float axisSeconds,
			float graphWidth, boolean flying) {
		if (!flying) {
			return;
		}
		int[] colors = {0xFFF3B0, 0xFFC040, 0xFF7A1A, 0xE0402A, 0xB04DFF};
		for (int k = 1; k <= 9; k++) {
			float x = headX - k * 2.6F;
			if (x < GRAPH_LEFT) {
				break;
			}
			float seconds = (x - GRAPH_LEFT) / graphWidth * axisSeconds;
			float y = lineY(Math.min(timeline.target(), CrashTimeline.multiplierAfter(seconds)), axisTop);
			float flicker = 0.75F + 0.25F * (float) Math.sin(t * 31.0F + k * 1.7F);
			float radius = (4.2F - k * 0.36F) * flicker;
			float f = (k - 1) / 8.0F;
			int color = FxMath.mix(colors[Math.min(3, (int) (f * 4))], colors[Math.min(4, (int) (f * 4) + 1)], (f * 4) % 1.0F);
			UiDraw.circle(graphics, x, y + (float) Math.sin(t * 23.0F + k) * 0.8F, radius, FxMath.argb(visible * 0.75F * (1.0F - f * 0.8F), color));
		}
	}

	private void drawExplosion(GuiGraphicsExtractor graphics, float visible, float since, float x, float y) {
		float f = FxMath.clamp01(since / 1.2F);
		float alpha = visible * (1.0F - f);
		UiDraw.circle(graphics, x, y, 3.0F + 10.0F * FxMath.easeOutCubic(FxMath.clamp01(since / 0.25F)) * (1.0F - f),
				FxMath.argb(alpha * 0.8F, 0xFFE0A0));
		float ring = 6.0F + 34.0F * FxMath.easeOutCubic(f);
		int ringColor = FxMath.argb(alpha, CRASH_RED);
		for (int i = 0; i < 28; i++) {
			double angle = Math.PI * 2.0 * i / 28.0;
			int px = round(x + (float) Math.cos(angle) * ring);
			int py = round(y + (float) Math.sin(angle) * ring);
			graphics.fill(px - 1, py - 1, px + 1, py + 1, ringColor);
		}
		for (int i = 0; i < 12; i++) {
			double angle = Math.PI * 2.0 * (i + 0.5) / 12.0 + i * 0.37;
			float distance = 4.0F + 26.0F * FxMath.easeOutCubic(f) * (0.6F + 0.4F * ((i * 7) % 5) / 4.0F);
			int px = round(x + (float) Math.cos(angle) * distance);
			int py = round(y + (float) Math.sin(angle) * distance + 12.0F * f * f);
			graphics.fill(px - 1, py - 1, px + 2, py + 2, FxMath.argb(alpha, i % 2 == 0 ? 0xFFC040 : 0xB04DFF));
		}
	}

	private void drawPops(GuiGraphicsExtractor graphics, Font font, float visible, float t, float axisTop, float headX) {
		for (Pop pop : pops) {
			float age = t - pop.time();
			if (age < 0.0F || age > 1.1F) {
				continue;
			}
			float fade = 1.0F - FxMath.clamp01((age - 0.6F) / 0.5F);
			int color = multiplierColor(pop.milestone(), t);
			float y = lineY(pop.milestone(), axisTop);
			if (y >= GRAPH_TOP) {
				int line = FxMath.argb(0.5F * fade * visible, color);
				for (float x = GRAPH_LEFT; x < GRAPH_RIGHT; x += 6.0F) {
					graphics.fill(round(x), round(y), round(Math.min(GRAPH_RIGHT, x + 3.0F)), round(y) + 1, line);
				}
			}
			float grow = FxMath.easeOutBack(FxMath.clamp01(age / 0.25F));
			String label = formatShort(pop.milestone()) + "!";
			float labelScale = 0.9F * grow + (pop.milestone() >= 75.0F ? 0.4F : 0.0F);
			float labelY = Math.max(GRAPH_TOP + 2.0F, Math.min(GRAPH_BOTTOM - 12.0F, y - 12.0F - age * 10.0F));
			float labelWidth = font.width(label) * labelScale;
			// Right of the dragon head, or left of it near the right edge, never on top of it.
			float labelX = headX + 9.0F + labelWidth <= GRAPH_RIGHT - 2.0F ? headX + 9.0F : headX - 11.0F - labelWidth;
			text(graphics, font, label, labelX, labelY, labelScale, FxMath.argb(fade * visible, color), true);
		}
	}

	private void drawBigNumber(GuiGraphicsExtractor graphics, Font font, float visible, float t, float multiplier, CrashTimeline.Phase phase) {
		float centerX = (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F;
		float y = GRAPH_TOP + 10.0F;
		float sinceCrash = timeline.sinceCrash(t);
		String number = format(multiplier);
		int color;
		float scale = 2.6F;
		if (phase == CrashTimeline.Phase.BETTING) {
			color = FxMath.argb(0.45F * visible, Theme.TEXT_SUB);
		} else if (sinceCrash >= 0.0F) {
			float blink = sinceCrash < 0.6F && (int) (sinceCrash * 10.0F) % 2 == 0 ? 1.0F : 0.0F;
			color = FxMath.argb(visible, FxMath.mix(CRASH_RED, 0xFFFFFF, blink * 0.5F));
			scale += 0.6F * (1.0F - FxMath.clamp01(sinceCrash / 0.3F));
		} else {
			color = FxMath.argb(visible, multiplierColor(multiplier, t));
			scale += 0.15F * (float) Math.log(multiplier) / (float) Math.log(100.0);
		}
		centered(graphics, font, number, centerX, y, scale, color, true);

		String status;
		int statusColor;
		if (phase == CrashTimeline.Phase.BETTING) {
			float left = timeline.bettingLeft(t);
			status = tr("rngdropfx.crash.starting", String.format(Locale.ROOT, "%.1f", left));
			statusColor = Theme.TEXT_MUTED;
			// A bar that runs out until take-off.
			float share = FxMath.clamp01(left / CrashTimeline.BETTING);
			int barWidth = 70;
			int x1 = round(centerX - barWidth / 2.0F);
			int barY = round(y + 9.0F * scale + 14.0F);
			graphics.fill(x1, barY, x1 + barWidth, barY + 2, FxMath.argb(0.25F * visible, 0xFFFFFF));
			graphics.fill(x1, barY, x1 + round(barWidth * share), barY + 2, FxMath.argb(visible, chrome(t)));
		} else if (sinceCrash >= 0.0F) {
			status = tr("rngdropfx.crash.crashed", format(timeline.target()));
			statusColor = CRASH_RED;
		} else {
			status = tr("rngdropfx.crash.flying");
			statusColor = Theme.TEXT_SUB;
		}
		centered(graphics, font, status, centerX, y + 9.0F * scale + 3.0F, 0.75F, FxMath.argb(visible, statusColor), true);
	}

	private void drawLadder(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		float x = LADDER_LEFT;
		boolean themed = Theme.hudThemed();
		String header = tr("rngdropfx.crash.ladder");
		if (themed) {
			UiDraw.label(graphics, font, header, round(x), round(GRAPH_TOP), FxMath.argb(visible, Theme.TEXT_MUTED));
		} else {
			graphics.text(font, header, round(x), round(GRAPH_TOP), FxMath.argb(visible, 0xFFFFFF), true);
		}
		DragonLoot.Kind[] kinds = DragonLoot.Kind.values();
		float rowsTop = GRAPH_TOP + 12.0F;
		float rowHeight = (GRAPH_BOTTOM - rowsTop) / kinds.length;
		float multiplier = timeline.multiplierAt(t);
		boolean landed = timeline.sinceCrash(t) >= 0.0F;
		int maxName = round((LADDER_WIDTH - 30.0F) / 0.6F);
		for (int i = 0; i < kinds.length; i++) {
			DragonLoot.Kind kind = kinds[i];
			float y = rowsTop + i * rowHeight;
			boolean reached = multiplier + 0.001F >= kind.multiplier() * 0.96F;
			boolean isResult = landed && kind == best.kind();
			if (isResult) {
				float pulse = 0.25F + 0.2F * FxMath.pulse(t, 6.0F);
				int color = lootColor(best);
				graphics.fill(round(x - 3.0F), round(y - 1.0F), round(x + LADDER_WIDTH - 6.0F), round(y + rowHeight - 1.0F),
						FxMath.argb(pulse * visible, color));
				graphics.fill(round(x - 3.0F), round(y - 1.0F), round(x - 2.0F), round(y + rowHeight - 1.0F), FxMath.argb(visible, color));
			}
			int color = reached || isResult ? kind.color() : Theme.TEXT_FAINT;
			float alpha = (reached || isResult ? 1.0F : 0.7F) * visible;
			String value = formatShort(kind.multiplier());
			text(graphics, font, value, x + 22.0F - font.width(value) * 0.6F, y + 1.5F, 0.6F, FxMath.argb(alpha, color), false);
			String name = UiDraw.ellipsize(font, tr(kind.translationKey()), maxName);
			int nameColor = isResult ? 0xFFFFFF : reached ? Theme.TEXT_SUB : Theme.TEXT_FAINT;
			text(graphics, font, name, x + 26.0F, y + 1.5F, 0.6F, FxMath.argb(alpha, nameColor), false);
		}
	}

	private void drawFooter(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		float y = PANEL_HEIGHT - 11.0F;
		String hint = tr("rngdropfx.crash.footer");
		text(graphics, font, hint, -PANEL_WIDTH / 2.0F + 10.0F, y, 0.6F, FxMath.argb(0.8F * visible, Theme.TEXT_MUTED), false);
		String key = preview ? "" : RngDropFxClient.skipKeyName();
		if (!key.isEmpty()) {
			String skip = tr("rngdropfx.movie.skip", key);
			text(graphics, font, skip, PANEL_WIDTH / 2.0F - 10.0F - font.width(skip) * 0.6F, y, 0.6F,
					FxMath.argb(0.6F * visible, Theme.TEXT_FAINT), false);
		}
	}

	private void drawReveal(GuiGraphicsExtractor graphics, Font font, float visible, float t, float since) {
		float in = FxMath.easeOutCubic(FxMath.clamp01(since / 0.5F));
		float alpha = in * visible;
		int left = round(GRAPH_LEFT);
		int right = round(GRAPH_RIGHT);
		graphics.fill(left, round(GRAPH_TOP), right, round(GRAPH_BOTTOM) + 2, FxMath.argb(0.9F * alpha, Theme.BG_DEEP));

		float centerX = (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F;
		float centerY = (GRAPH_TOP + GRAPH_BOTTOM) / 2.0F + 4.0F;
		int color = lootColor(best);
		boolean jackpot = timeline.target() >= 75.0F;

		// Soft glow and turning sparkles behind the item.
		UiDraw.circle(graphics, centerX, centerY - 10.0F, 34.0F * in, FxMath.argb(0.07F * alpha, color));
		UiDraw.circle(graphics, centerX, centerY - 10.0F, 24.0F * in, FxMath.argb(0.1F * alpha, color));
		UiDraw.circle(graphics, centerX, centerY - 10.0F, 16.0F * in, FxMath.argb(0.14F * alpha, color));
		int sparkles = jackpot ? 16 : 10;
		for (int i = 0; i < sparkles; i++) {
			double angle = t * 0.8 + Math.PI * 2.0 * i / sparkles;
			float radius = 26.0F + 4.0F * (float) Math.sin(t * 3.0F + i);
			int px = round(centerX + (float) Math.cos(angle) * radius * in);
			int py = round(centerY - 10.0F + (float) Math.sin(angle) * radius * 0.7F * in);
			int sparkle = jackpot ? FxMath.hsv(t * 0.5F + i * 0.06F, 0.6F, 1.0F) : color;
			graphics.fill(px, py, px + 1, py + 1, FxMath.argb(alpha, 0xFFFFFF));
			graphics.fill(px - 1, py, px + 2, py + 1, FxMath.argb(0.5F * alpha, sparkle));
			graphics.fill(px, py - 1, px + 1, py + 2, FxMath.argb(0.5F * alpha, sparkle));
		}

		String top = tr("rngdropfx.crash.crashed", format(timeline.target()));
		int topColor = jackpot ? FxMath.hsv(t * 0.5F, 0.55F, 1.0F) : color;
		centered(graphics, font, top, centerX, GRAPH_TOP + 6.0F, 1.0F, FxMath.argb(alpha, topColor), true);

		float itemPop = FxMath.easeOutBack(FxMath.clamp01((since - 0.1F) / 0.45F));
		if (itemPop > 0.01F) {
			ItemImages.draw(graphics, best.event().itemName(), fallbackStack(best.kind()), centerX, centerY - 10.0F, 30.0F * itemPop);
		}

		float maxWidth = GRAPH_RIGHT - GRAPH_LEFT - 12.0F;
		String name = UiDraw.ellipsize(font, best.event().itemName(), round(maxWidth / 1.1F));
		float nameScale = 1.1F;
		float nameWidth = DropAnimation.textWidth(font, name, true) * nameScale;
		float nameAlpha = FxMath.clamp01((since - 0.25F) / 0.3F) * visible;
		DropAnimation.drawChars(graphics, font, name, centerX - nameWidth / 2.0F, centerY + 12.0F, nameScale, true, nameAlpha, jackpot ? 1.0F : 0.0F,
				t, (index, charCenter) -> jackpot
						? FxMath.hsv(t * 0.5F + index * 0.06F, 0.55F, 1.0F)
						: DropAnimation.shine(color, charCenter, t, nameWidth / nameScale));

		String detail = tr(best.kind().translationKey()) + "  ·  " + tr(best.event().tier().translationKey());
		centered(graphics, font, UiDraw.ellipsize(font, detail, round(maxWidth / 0.65F)), centerX, centerY + 25.0F, 0.65F,
				FxMath.argb(nameAlpha, Theme.TEXT_SUB), false);

		if (loot.size() > 1) {
			StringBuilder others = new StringBuilder("+ ");
			boolean first = true;
			for (Loot entry : loot) {
				if (entry == best) {
					continue;
				}
				if (!first) {
					others.append(", ");
				}
				others.append(entry.event().itemName());
				first = false;
			}
			centered(graphics, font, UiDraw.ellipsize(font, others.toString(), round(maxWidth / 0.55F)), centerX, centerY + 34.0F, 0.55F,
					FxMath.argb(nameAlpha * 0.85F, Theme.TEXT_MUTED), false);
		}
	}

	private static ItemStack fallbackStack(DragonLoot.Kind kind) {
		return switch (kind) {
			case PET_LEGENDARY, PET_EPIC -> new ItemStack(Items.DRAGON_HEAD);
			case POWER_VII -> new ItemStack(Items.ENCHANTED_BOOK);
			case PEARLESCENT_DYE -> new ItemStack(Items.BONE_MEAL);
			case ASPECT_OF_THE_DRAGONS -> new ItemStack(Items.DIAMOND_SWORD);
			case DRAGON_HORN -> new ItemStack(Items.GOAT_HORN);
			case DRAGON_CLAW -> new ItemStack(Items.PRISMARINE_SHARD);
			case DRAGON_SCALE -> new ItemStack(Items.PHANTOM_MEMBRANE);
			case CHESTPLATE -> new ItemStack(Items.LEATHER_CHESTPLATE);
			case LEGGINGS -> new ItemStack(Items.LEATHER_LEGGINGS);
			case HELMET -> new ItemStack(Items.LEATHER_HELMET);
			case BOOTS -> new ItemStack(Items.LEATHER_BOOTS);
			case TRAVEL_SCROLL -> new ItemStack(Items.PAPER);
		};
	}
}
