package dev.rngdropfx.fx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Stacks;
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
 * Dragon Crash: the gamble game Crash, played with Ender Dragon loot. An Ender Dragon flies along a
 * rising line while the multiplier climbs, beating its wings faster the higher it gets; the line crashes at the value of the loot. The rarer
 * the drop, the higher it goes: 100x for the Legendary Ender Dragon pet, 75x for Power VII, and
 * everything above 100x (120x up to 1000x) for the Pearlescent Dye. Then the loot is revealed.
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
	private static final float LADDER_WIDTH = 122.0F;
	private static final float GRAPH_LEFT = -PANEL_WIDTH / 2.0F + 30.0F;
	private static final float LABEL_GAP = 9.0F;
	private static final float GRAPH_RIGHT = PANEL_WIDTH / 2.0F - LADDER_WIDTH - 14.0F;
	private static final float GRAPH_TOP = HEADER + 8.0F;
	private static final float GRAPH_BOTTOM = PANEL_HEIGHT - 24.0F;
	private static final float LADDER_LEFT = GRAPH_RIGHT + 10.0F;
	private static final int HISTORY_SIZE = 5;
	private static final int CRASH_RED = 0xFF4A3D;
	/** Size of the Ender Dragon that flies the line: about 44 pixels from tail to snout. */
	private static final Atlas.Flipbook FIREBALL = Atlas.book("fireball");
	/** How far the flame trail starts behind the dragon's chest, so it burns behind the tail and not under the body. */
	private static final float TRAIL_OFFSET = 30.0F;
	private static final float DRAGON_SIZE = 1.25F;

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
	/** The panel fills the screen on a dark stage. */
	private boolean fullscreen;
	private Loot best;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	/** Fallback pictures of the ladder rows, made once. */
	private final Map<DragonLoot.Kind, ItemStack> ladderIcons = new EnumMap<>(DragonLoot.Kind.class);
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
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.CRASH);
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
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.CRASH;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = SceneTime.nanos();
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
			if (sound) {
				SoundScheduler.playTotemReveal(minecraft);
			}
			if (sound && timeline.target() >= 75.0F) {
				SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_DEATH, 1.3F, 0.25F);
			}
		}
	}

	private void passMilestones(Minecraft minecraft, float multiplier, float t, boolean sound) {
		int[] semitones = {0, 4, 7, 12, 16, 19, 24, 24, 24, 24};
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
			if (milestone >= 250.0F) {
				SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F + milestone / 1000.0F, 0.8F);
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
		float scale = fullscreen
				? FullscreenStage.fit(width, height, PANEL_WIDTH, PANEL_HEIGHT, 8.0F)
				: Math.min(config.hudScaleValue(), Math.min((width - 8) / PANEL_WIDTH, (height - 8) / PANEL_HEIGHT));
		float pop = t < 0.35F ? FxMath.easeOutBack(FxMath.clamp01(t / 0.35F)) : 1.0F;
		float centerX = width / 2.0F;
		float top = fullscreen
				? (height - PANEL_HEIGHT * scale) / 2.0F
				: Math.max(4.0F, Math.min(height * 0.1F + config.hudYOffset, height - PANEL_HEIGHT * scale - 4.0F));
		if (fullscreen) {
			FullscreenStage.draw(graphics, visible, chrome(t), t);
		}

		float sinceCrash = timeline.sinceCrash(t);
		float sinceReveal = timeline.sinceReveal(t);
		float shake = sinceCrash >= 0.0F && sinceCrash < 0.6F ? (1.0F - sinceCrash / 0.6F) * 5.0F : 0.0F;
		float shakeX = shake * (float) Math.sin(t * 83.0F);
		float shakeY = shake * (float) Math.cos(t * 71.0F);

		if (config.screenFlash && sinceCrash >= 0.0F && sinceCrash < 0.5F) {
			Paint.fill(graphics, 0, 0, width, height, FxMath.argb((1.0F - sinceCrash / 0.5F) * 0.3F * visible, CRASH_RED));
		}
		if (config.edgeGlow && sinceReveal >= 0.0F && timeline.target() >= 25.0F) {
			int glow = timeline.target() >= 75.0F ? DropAnimation.festive(t) : lootColor(best);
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
		boolean themed = Theme.hudThemed();
		if (themed) {
			UiDraw.shadow(graphics, left, 0, right, bottom, 8, visible);
			UiDraw.roundRect(graphics, left, 0, right, bottom, 8, FxMath.argb(0.94F * visible, Theme.PANEL));
			Paint.fillGradient(graphics, left + 1, 3, right - 1, round(HEADER + 8), FxMath.argb(0.2F * visible, chrome), FxMath.argb(0.0F, chrome));
			UiDraw.roundBorder(graphics, left, 0, right, bottom, 8, FxMath.argb(visible, Theme.LINE_STRONG));
			UiDraw.glowLine(graphics, left + 10, right - 10, 0, visible, chrome);
		} else {
			Paint.fillGradient(graphics, left, 0, right, bottom, FxMath.argb(0.88F * visible, 0x140B26), FxMath.argb(0.9F * visible, 0x05030A));
			Paint.fillGradient(graphics, left, 0, right, round(HEADER + 6), FxMath.argb(0.35F * visible, 0x4A1A7A), FxMath.argb(0.0F, 0x4A1A7A));
			int border = FxMath.argb(visible, chrome);
			Paint.fill(graphics, left, 0, right, 1, border);
			Paint.fill(graphics, left, bottom - 1, right, bottom, border);
			Paint.fill(graphics, left, 0, left + 1, bottom, border);
			Paint.fill(graphics, right - 1, 0, right, bottom, border);
		}
		drawBorderRunners(graphics, visible, t, left, right, bottom, chrome, themed);
		int split = round(LADDER_LEFT - 5.0F);
		Paint.fill(graphics, split, round(GRAPH_TOP), split + 1, round(GRAPH_BOTTOM), FxMath.argb(visible, themed ? Theme.LINE : 0x3A2A55));
	}

	/** Two bright sparks with a tail that run around the panel border, on opposite sides. */
	private static void drawBorderRunners(GuiGraphicsExtractor graphics, float visible, float t, int left, int right, int bottom, int color,
			boolean rounded) {
		float width = right - left;
		float height = bottom;
		float perimeter = 2.0F * (width + height);
		int tail = 30;
		for (int runner = 0; runner < 2; runner++) {
			float head = t * 110.0F + runner * perimeter / 2.0F;
			for (int k = 0; k < tail; k++) {
				float along = head - k * 2.0F;
				along -= perimeter * (float) Math.floor(along / perimeter);
				float x;
				float y;
				boolean horizontal;
				float corner;
				if (along < width) {
					x = left + along;
					y = 0.0F;
					horizontal = true;
					corner = Math.min(along, width - along);
				} else if (along < width + height) {
					x = right - 1.0F;
					y = along - width;
					horizontal = false;
					corner = Math.min(y, height - y);
				} else if (along < 2.0F * width + height) {
					x = right - (along - width - height);
					y = bottom - 1.0F;
					horizontal = true;
					corner = Math.min(x - left, right - x);
				} else {
					x = left;
					y = bottom - (along - 2.0F * width - height);
					horizontal = false;
					corner = Math.min(y, height - y);
				}
				// The rounded corners of the themed panel: the spark fades out there instead of cutting the corner.
				float cornerFade = rounded ? FxMath.clamp01((corner - 5.0F) / 6.0F) : 1.0F;
				float fade = 1.0F - k / (float) tail;
				float alpha = visible * fade * fade * cornerFade;
				if (alpha <= 0.01F) {
					continue;
				}
				int argb = FxMath.argb(alpha, k < 3 ? FxMath.mix(color, 0xFFFFFF, 0.7F) : color);
				int px = round(x);
				int py = round(y);
				Paint.fill(graphics, px, py, px + (horizontal ? 2 : 1), py + (horizontal ? 1 : 2), argb);
				if (k == 0) {
					Paint.fill(graphics, px - 1, py - 1, px + 2, py + 2, FxMath.argb(0.35F * alpha, color));
				}
			}
		}
	}

	private void drawHeader(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		// Title and subtitle centred over the graph, like the Plinko board.
		float center = (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F;
		String title = "✦ " + tr("rngdropfx.crash.title") + " ✦";
		float titleScale = 1.5F;
		float titleWidth = DropAnimation.textWidth(font, title, true) * titleScale;
		boolean themed = Theme.hudThemed();
		int titleColor = themed ? Theme.palette().text() : 0xE0B0FF;
		DropAnimation.drawChars(graphics, font, title, center - titleWidth / 2.0F, 6.0F, titleScale, true, visible, 0.0F, t,
				(index, charCenter) -> DropAnimation.shine(titleColor, charCenter, t, titleWidth / titleScale));
		String sub = timeline.eyes() > 0
				? tr("rngdropfx.crash.subtitle_eyes", loot.size(), timeline.eyes())
				: tr("rngdropfx.crash.subtitle", loot.size());
		centered(graphics, font, sub, center, 20.0F, 0.75F, FxMath.argb(visible, themed ? Theme.TEXT_MUTED : 0xC8B8E0), !themed);

		// Earlier rounds of this session over the ladder, newest first, like the history bar of a Crash table.
		Float[] history = HISTORY.toArray(new Float[0]);
		if (history.length == 0) {
			return;
		}
		String label = tr("rngdropfx.crash.history");
		text(graphics, font, label.toUpperCase(Locale.ROOT), LADDER_LEFT, 7.0F, 0.55F, FxMath.argb(0.8F * visible, Theme.TEXT_MUTED), false);
		float x = LADDER_LEFT;
		float right = PANEL_WIDTH / 2.0F - 8.0F;
		for (int i = history.length - 1, shown = 0; i >= 0 && shown < HISTORY_SIZE; i--, shown++) {
			float value = history[i];
			String pill = formatShort(value);
			float pillWidth = font.width(pill) * 0.6F + 8.0F;
			if (x + pillWidth > right) {
				break;
			}
			int color = multiplierColor(value, t);
			// The newest round stands out; older ones fade a little.
			float age = shown == 0 ? 1.0F : 0.75F;
			UiDraw.roundRect(graphics, round(x), 15, round(x + pillWidth), 25, 4, FxMath.argb((shown == 0 ? 0.3F : 0.18F) * visible, color));
			text(graphics, font, pill, x + 4.0F, 17.5F, 0.6F, FxMath.argb(age * visible, color), false);
			x += pillWidth + 3.0F;
		}
	}

	private float lineY(float multiplier, float axisTop) {
		float height = GRAPH_BOTTOM - GRAPH_TOP;
		return GRAPH_BOTTOM - (multiplier - 1.0F) / (axisTop - 1.0F) * height;
	}

	private static float wrap(float value, float range) {
		return value - range * (float) Math.floor(value / range);
	}

	/** A colour from a list of colours, blended at {@code f} from 0 (first) to 1 (last). */
	private static int gradient(int[] colors, float f) {
		float scaled = FxMath.clamp01(f) * (colors.length - 1);
		int index = Math.min(colors.length - 2, (int) scaled);
		return FxMath.mix(colors[index], colors[index + 1], scaled - index);
	}

	/** Colours of the line from 1x up to 75x; from there on it turns into the rainbow of 100x. */
	private static final float[] COLOR_STOPS = {1.0F, 2.0F, 5.0F, 10.0F, 25.0F, 50.0F, 75.0F};
	private static final int[] COLOR_VALUES = {0xE8ECF5, 0x55FFFF, 0x55FF55, 0x5599FF, 0xC040FF, 0xFF55FF, 0xFFAA00};
	private static final int[] FIRE = {0xFFF7D6, 0xFFE07A, 0xFFB238, 0xFF7A1A, 0xE0402A, 0xB04DFF};

	/** Like {@link #multiplierColor}, but blends smoothly from band to band: for the line and the big number. */
	static int smoothColor(float multiplier, float time) {
		if (multiplier >= 100.0F) {
			return multiplierColor(100.0F, time);
		}
		if (multiplier >= 75.0F) {
			float f = (float) (Math.log(multiplier / 75.0) / Math.log(100.0 / 75.0));
			return FxMath.mix(0xFFAA00, multiplierColor(100.0F, time), FxMath.clamp01(f));
		}
		for (int i = COLOR_STOPS.length - 2; i >= 0; i--) {
			if (multiplier >= COLOR_STOPS[i]) {
				float f = (float) (Math.log(multiplier / COLOR_STOPS[i]) / Math.log(COLOR_STOPS[i + 1] / COLOR_STOPS[i]));
				return FxMath.mix(COLOR_VALUES[i], COLOR_VALUES[i + 1], FxMath.clamp01(f));
			}
		}
		return COLOR_VALUES[0];
	}

	private void drawGraph(GuiGraphicsExtractor graphics, Font font, float visible, float t) {
		float graphWidth = GRAPH_RIGHT - GRAPH_LEFT;
		CrashTimeline.Phase phase = timeline.phaseAt(t);
		float multiplier = timeline.multiplierAt(t);
		float flown = timeline.flightSeconds(t);
		drawSky(graphics, visible, t, multiplier, flown, phase == CrashTimeline.Phase.FLIGHT);

		if (phase == CrashTimeline.Phase.EYES) {
			drawAltar(graphics, font, visible, t);
			return;
		}
		// The graph fades in after the eyes.
		float since = timeline.eyes() > 0 ? timeline.sinceBetting(t) : 1.0F;
		visible *= FxMath.clamp01(since / 0.3F);

		float axisTop = CrashTimeline.axisTop(multiplier);
		float axisSeconds = CrashTimeline.axisSeconds(flown);
		float sinceCrash = timeline.sinceCrash(t);

		// Grid lines with labels: multipliers on the left, seconds below.
		int grid = FxMath.argb(0.07F * visible, 0xFFFFFF);
		int gridText = FxMath.argb(0.7F * visible, Theme.TEXT_MUTED);
		float step = CrashTimeline.gridStep(axisTop);
		// The dragon hovers over the origin until takeoff, so "1x" sits in the corner below the axis.
		text(graphics, font, "1x", GRAPH_LEFT - LABEL_GAP - font.width("1x") * 0.5F, GRAPH_BOTTOM + 2.0F, 0.5F, gridText, false);
		for (float value = CrashTimeline.firstGridLine(step); value < axisTop; value += step) {
			int y = round(lineY(value, axisTop));
			Paint.fill(graphics, round(GRAPH_LEFT), y, round(GRAPH_RIGHT), y + 1, grid);
			String label = formatShort(value);
			text(graphics, font, label, GRAPH_LEFT - LABEL_GAP - font.width(label) * 0.5F, y - 2.0F, 0.5F, gridText, false);
		}
		float secondStep = axisSeconds > 30.0F ? 10.0F : axisSeconds > 14.0F ? 5.0F : 2.0F;
		for (float second = secondStep; second < axisSeconds; second += secondStep) {
			int x = round(GRAPH_LEFT + second / axisSeconds * graphWidth);
			Paint.fill(graphics, x, round(GRAPH_TOP), x + 1, round(GRAPH_BOTTOM), grid);
			String label = Math.round(second) + "s";
			text(graphics, font, label, x - font.width(label) * 0.25F, GRAPH_BOTTOM + 2.0F, 0.5F, gridText, false);
		}

		float headX = GRAPH_LEFT + graphWidth * FxMath.clamp01(flown / axisSeconds);
		float headY = lineY(multiplier, axisTop);
		int color = sinceCrash >= 0.0F ? CRASH_RED : smoothColor(multiplier, t);

		graphics.enableScissor(round(GRAPH_LEFT), round(GRAPH_TOP), round(GRAPH_RIGHT), round(GRAPH_BOTTOM) + 1);
		drawLine(graphics, visible, t, flown, axisTop, axisSeconds, graphWidth, sinceCrash);
		drawPops(graphics, font, visible, t, axisTop, headX);
		boolean flying = phase == CrashTimeline.Phase.FLIGHT;
		if (flying) {
			drawTrail(graphics, visible, t, headX, headY, multiplier, axisTop, axisSeconds, graphWidth);
		} else if (sinceCrash >= 0.0F && sinceCrash < 1.6F) {
			drawCrash(graphics, visible, sinceCrash, headX, headY);
		}
		graphics.disableScissor();
		if (sinceCrash >= 0.0F && sinceCrash < 1.6F) {
			drawCrashBurst(graphics, visible, sinceCrash, headX, headY);
		}

		// The dragon is drawn unclipped: it hovers half outside the graph, at the origin.
		if (phase == CrashTimeline.Phase.BETTING || flying) {
			float tilt = 0.0F;
			if (flying) {
				float back = Math.max(0.0F, flown - 0.25F);
				float backX = GRAPH_LEFT + graphWidth * FxMath.clamp01(back / axisSeconds);
				float backY = lineY(Math.min(timeline.target(), CrashTimeline.multiplierAfter(back)), axisTop);
				if (headX - backX > 0.5F) {
					tilt = 0.85F * Math.max(-0.8F, Math.min(0.0F, (float) Math.atan2(headY - backY, headX - backX)));
				}
			}
			// The dragon beats its wings faster the higher it climbs; on the ground it hovers and waits.
			float heat = flying ? FxMath.clamp01((float) Math.log(multiplier) / (float) Math.log(25.0)) : 0.0F;
			float beat = flying ? t * (8.0F + 5.0F * heat) : t * 4.5F;
			// The body rises a little on each down stroke.
			float bob = flying ? (float) Math.cos(beat) * 1.3F : (float) Math.sin(t * 2.2F) * 0.9F - 6.0F;
			float glowY = headY + bob - 3.0F;
			Shapes.light(graphics, headX - 2.0F, glowY, 34.0F, FxMath.argb((0.22F + 0.18F * heat) * visible, color));
			graphics.pose().pushMatrix();
			graphics.pose().translate(headX - 1.0F, headY + bob - 3.0F);
			graphics.pose().rotate(tilt);
			graphics.pose().scale(DRAGON_SIZE);
			DragonSprite.draw(graphics, beat / (float) (Math.PI * 2.0), visible, 0.0F, 0.6F + 0.4F * heat, color, 0.7F + 0.3F * heat);
			graphics.pose().popMatrix();
		}

		if (timeline.sinceReveal(t) < 0.0F) {
			drawBigNumber(graphics, font, visible, t, multiplier, phase);
		}
		if (sinceCrash >= 0.0F && timeline.sinceReveal(t) < 0.5F) {
			drawStamp(graphics, font, visible, sinceCrash);
		}
	}

	/** The backdrop of the graph: a deep End sky whose stars race past faster the higher the multiplier climbs. */
	private void drawSky(GuiGraphicsExtractor graphics, float visible, float t, float multiplier, float flown, boolean flying) {
		boolean themed = Theme.hudThemed();
		int left = round(GRAPH_LEFT);
		int top = round(GRAPH_TOP);
		int right = round(GRAPH_RIGHT);
		int bottom = round(GRAPH_BOTTOM);
		float width = GRAPH_RIGHT - GRAPH_LEFT;
		float height = GRAPH_BOTTOM - GRAPH_TOP;
		int skyTop = themed ? FxMath.mix(Theme.BG_DEEP, 0x2A1248, 0.35F) : 0x1A0B2E;
		int skyBottom = themed ? Theme.BG_DEEP : 0x05030A;
		Paint.fillGradient(graphics, left, top, right, bottom, FxMath.argb(0.72F * visible, skyTop), FxMath.argb(0.72F * visible, skyBottom));
		// A rounded frame with a faint light along its top edge, like the slots of the Plinko board.
		int frame = themed ? Theme.LINE : 0x3A2A55;
		UiDraw.roundBorder(graphics, left - 2, top - 2, right + 2, bottom + 2, 4, FxMath.argb(visible, frame));
		Paint.fillGradient(graphics, left, top, right, top + 6, FxMath.argb(0.08F * visible, 0xFFFFFF), FxMath.argb(0.0F, 0xFFFFFF));

		graphics.enableScissor(left, top, right, bottom);
		float breathe = 0.5F + 0.5F * (float) Math.sin(t * 0.7F);
		Shapes.halo(graphics, GRAPH_LEFT + width * 0.72F, GRAPH_TOP + height * 0.28F, 50.0F + 5.0F * breathe,
				FxMath.argb(0.045F * visible, 0x8A3DFF));
		Shapes.halo(graphics, GRAPH_LEFT + width * 0.72F, GRAPH_TOP + height * 0.28F, 28.0F + 3.0F * breathe,
				FxMath.argb(0.04F * visible, 0xC07BFF));
		Shapes.halo(graphics, GRAPH_LEFT + width * 0.22F, GRAPH_TOP + height * 0.8F, 40.0F - 4.0F * breathe,
				FxMath.argb(0.04F * visible, 0x3D7BFF));

		float drift = 5.0F * t + 16.0F * flown * (1.0F + 0.45F * (float) Math.log(Math.max(1.0F, multiplier)));
		float rush = flying ? FxMath.clamp01((float) Math.log(multiplier) / (float) Math.log(50.0)) : 0.0F;
		for (int i = 0; i < 48; i++) {
			float depth = 0.25F + 0.75F * Shapes.hash(i * 3 + 1);
			float x = GRAPH_LEFT + wrap(Shapes.hash(i * 3 + 2) * width - drift * depth, width);
			float y = GRAPH_TOP + 2.0F + Shapes.hash(i * 3 + 3) * (height - 4.0F);
			float twinkle = 0.5F + 0.5F * (float) Math.sin(t * (1.5F + 3.0F * Shapes.hash(i + 200)) + i);
			float alpha = visible * (0.15F + 0.5F * twinkle) * depth;
			int color = i % 5 == 0 ? 0xC9A6FF : i % 7 == 0 ? 0x9FE8FF : 0xFFFFFF;
			int length = 1 + round(rush * 8.0F * depth);
			Paint.fill(graphics, round(x), round(y), round(x) + length, round(y) + 1, FxMath.argb(alpha, color));
		}
		// The land lies far below the higher the dragon is.
		float high = FxMath.clamp01((float) Math.log(Math.max(1.0F, multiplier)) / (float) Math.log(30.0));
		if (high < 1.0F) {
			drawLand(graphics, visible, drift * 0.45F, high * 46.0F, 0.55F, 17.0F, 0x2B2046, 0x4A3B72, 0);
			drawLand(graphics, visible, drift * 1.1F, high * 74.0F, 1.0F, 7.0F, 0x1B1230, 0x57496F, 400);
		}
		graphics.disableScissor();
	}

	/** End stone hills with towers of obsidian and their crystals, passing by below. */
	private static void drawLand(GuiGraphicsExtractor graphics, float visible, float passed, float sunk, float near, float level, int color, int edge,
			int seed) {
		float cell = 7.0F * near;
		int first = (int) Math.floor(passed / cell);
		int cells = (int) Math.ceil((GRAPH_RIGHT - GRAPH_LEFT) / cell) + 1;
		float ground = GRAPH_BOTTOM - level + sunk;
		// One further to the left: a tower is wider than its cell.
		for (int k = -1; k <= cells; k++) {
			int at = first + k;
			float x = GRAPH_LEFT + at * cell - passed;
			// Hills of steps, a slow wave with some blocks more or less.
			float top = ground - near * (5.0F * (float) Math.sin(at * 0.37F + seed) + 3.0F * (float) Math.round(2.0F * Shapes.hash(at + seed)));
			if (Shapes.hash(at * 5 + seed + 3) > 0.9F) {
				float height = near * (26.0F + 34.0F * Shapes.hash(at * 7 + seed));
				float width = 9.0F * near;
				Paint.rect(graphics, x, top - height, x + width, GRAPH_BOTTOM, FxMath.argb(visible, FxMath.mix(color, 0x000000, 0.35F)));
				Paint.rect(graphics, x, top - height, x + 1.2F * near, GRAPH_BOTTOM, FxMath.argb(0.5F * visible, edge));
				Shapes.light(graphics, x + width / 2.0F, top - height - 2.5F * near, 9.0F * near, FxMath.argb(0.5F * visible, 0xE070FF));
				Paint.rect(graphics, x + width / 2.0F - 1.2F * near, top - height - 3.7F * near, x + width / 2.0F + 1.2F * near, top - height - 1.3F * near,
						FxMath.argb(visible, 0xFFD8FF));
			}
			Paint.rect(graphics, x, top, x + cell, GRAPH_BOTTOM, FxMath.argb(visible, color));
			Paint.rect(graphics, x, top, x + cell, top + 1.2F * near, FxMath.argb(0.8F * visible, edge));
		}
	}

	/** The line with a soft glow, a bright core and a fading area under it; its colour follows the multiplier. */
	private void drawLine(GuiGraphicsExtractor graphics, float visible, float t, float flown, float axisTop, float axisSeconds, float graphWidth,
			float sinceCrash) {
		float crashMix = sinceCrash >= 0.0F ? FxMath.clamp01(sinceCrash / 0.25F) : 0.0F;
		float length = graphWidth * FxMath.clamp01(flown / axisSeconds);
		int pieces = (int) Math.ceil(length / 2.0F);
		if (pieces == 0) {
			return;
		}
		// The first point, then piece by piece: where the line is, which way is across it, and its colour.
		float x0 = GRAPH_LEFT;
		float y0 = lineY(1.0F, axisTop);
		float nx0 = 0.0F;
		float ny0 = -1.0F;
		int c0 = FxMath.mix(smoothColor(1.0F, t), CRASH_RED, crashMix);
		for (int i = 1; i <= pieces; i++) {
			float x = GRAPH_LEFT + length * i / pieces;
			float value = Math.min(timeline.target(), CrashTimeline.multiplierAfter((x - GRAPH_LEFT) / graphWidth * axisSeconds));
			float y = lineY(value, axisTop);
			float span = (float) Math.hypot(x - x0, y - y0);
			float nx = (y - y0) / span;
			float ny = (x0 - x) / span;
			int c = FxMath.mix(smoothColor(value, t), CRASH_RED, crashMix);
			// The area fades out towards the dragon, or it would end in a wall.
			float lit0 = visible * FxMath.clamp01((GRAPH_LEFT + length - x0) / 14.0F);
			float lit = visible * FxMath.clamp01((GRAPH_LEFT + length - x) / 14.0F);
			Paint.quad(graphics, x0, y0, x, y, x, GRAPH_BOTTOM, x0, GRAPH_BOTTOM, FxMath.argb(0.26F * lit0, c0), FxMath.argb(0.26F * lit, c),
					FxMath.argb(0.0F, c), FxMath.argb(0.0F, c0));
			Paint.quad(graphics, x0, y0, x, y, x, Math.min(GRAPH_BOTTOM, y + 9.0F), x0, Math.min(GRAPH_BOTTOM, y0 + 9.0F), FxMath.argb(0.22F * lit0, c0),
					FxMath.argb(0.22F * lit, c), FxMath.argb(0.0F, c), FxMath.argb(0.0F, c0));
			along(graphics, x0, y0, nx0, ny0, x, y, nx, ny, 0.8F, 4.2F, FxMath.argb(0.3F * visible, c0), FxMath.argb(0.3F * visible, c), false);
			along(graphics, x0, y0, nx0, ny0, x, y, nx, ny, 0.85F, 1.15F, FxMath.argb(visible, c0), FxMath.argb(visible, c), true);
			along(graphics, x0, y0, nx0, ny0, x, y, nx, ny, 0.25F, 0.6F, FxMath.argb(0.75F * visible, FxMath.mix(c0, 0xFFFFFF, 0.75F)),
					FxMath.argb(0.75F * visible, FxMath.mix(c, 0xFFFFFF, 0.75F)), true);
			x0 = x;
			y0 = y;
			nx0 = nx;
			ny0 = ny;
			c0 = c;
		}
	}

	/** A piece of a line with soft edges: full up to {@code inner} from its middle, gone at {@code outer}. */
	private static void along(GuiGraphicsExtractor graphics, float x0, float y0, float nx0, float ny0, float x1, float y1, float nx1, float ny1, float inner,
			float outer, int c0, int c1, boolean filled) {
		int none0 = c0 & 0xFFFFFF;
		int none1 = c1 & 0xFFFFFF;
		for (int side = -1; side <= 1; side += 2) {
			float in = inner * side;
			float out = outer * side;
			Paint.quad(graphics, x0 + nx0 * in, y0 + ny0 * in, x1 + nx1 * in, y1 + ny1 * in, x1 + nx1 * out, y1 + ny1 * out, x0 + nx0 * out, y0 + ny0 * out,
					c0, c1, none1, none0);
		}
		if (filled) {
			Paint.quad(graphics, x0 + nx0 * inner, y0 + ny0 * inner, x1 + nx1 * inner, y1 + ny1 * inner, x1 - nx1 * inner, y1 - ny1 * inner, x0 - nx0 * inner,
					y0 - ny0 * inner, c0, c1, c1, c0);
		}
	}

	/** Your stake: the eight frames of the altar, your Summoning Eyes light up one by one and open the portal. */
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

		// The portal in the middle: a dark hole with End specks and a swirl that grows with every eye.
		float glow = lit / 8.0F;
		Shapes.halo(graphics, centerX, centerY, 30.0F + 18.0F * glow, FxMath.argb(0.06F * alpha * (0.5F + glow), purple));
		Shapes.halo(graphics, centerX, centerY, 22.0F + 10.0F * glow, FxMath.argb(0.08F * alpha * (0.5F + glow), purple));
		float hole = 13.0F + 9.0F * glow;
		Shapes.disc(graphics, centerX, centerY, hole, FxMath.argb(0.85F * alpha, 0x07040E));
		for (int i = 0; i < 22; i++) {
			double angle = i * 2.399 + t * (0.4F + 0.5F * Shapes.hash(i + 500));
			float radius = (hole - 2.0F) * (float) Math.sqrt(Shapes.hash(i + 520));
			int px = round(centerX + (float) Math.cos(angle) * radius);
			int py = round(centerY + (float) Math.sin(angle) * radius);
			float twinkle = 0.4F + 0.6F * (0.5F + 0.5F * (float) Math.sin(t * 4.0F + i * 1.3F));
			int speck = i % 3 == 0 ? 0x7FE8D8 : i % 3 == 1 ? 0x3C9C8A : 0xC9A6FF;
			Paint.fill(graphics, px, py, px + 1, py + 1, FxMath.argb(alpha * twinkle, speck));
		}
		if (lit > 0) {
			for (int i = 0; i < 44; i++) {
				float f = i / 44.0F;
				double angle = f * Math.PI * 4.0 + t * 2.2;
				float radius = hole + 2.0F + f * (14.0F + 12.0F * glow);
				int px = round(centerX + (float) Math.cos(angle) * radius);
				int py = round(centerY + (float) Math.sin(angle) * radius * 0.8F);
				Paint.fill(graphics, px, py, px + 1, py + 1, FxMath.argb(alpha * (1.0F - f) * (0.3F + 0.5F * glow), FxMath.mix(0xE0B0FF, purple, f)));
			}
		}

		float radiusX = 48.0F;
		float radiusY = 38.0F;
		for (int i = 0; i < SummoningEyes.ALTAR_SIZE; i++) {
			double angle = -Math.PI / 2.0 + Math.PI * 2.0 * i / SummoningEyes.ALTAR_SIZE;
			float x = centerX + (float) Math.cos(angle) * radiusX;
			float y = centerY + (float) Math.sin(angle) * radiusY;
			if (i < lit) {
				// A beam of light flows from the eye into the portal.
				for (int d = 0; d < 9; d++) {
					float s = wrap(d / 9.0F + t * 1.3F, 1.0F);
					int bx = round(x + (centerX - x) * s);
					int by = round(y + (centerY - y) * s);
					Paint.fill(graphics, bx, by, bx + 1, by + 1, FxMath.argb(alpha * 0.7F * (1.0F - s * 0.6F), 0xD08CFF));
				}
			}
			drawFrame(graphics, x, y, alpha, i < lit);
			if (i < lit) {
				float since = timeline.sinceEyeLit(t, i);
				float pop = FxMath.easeOutBack(FxMath.clamp01(since / 0.25F));
				float flash = 1.0F - FxMath.clamp01(since / 0.4F);
				Shapes.disc(graphics, x, y, 8.0F + 7.0F * flash, FxMath.argb((0.2F + 0.45F * flash) * alpha, purple));
				ItemImages.draw(graphics, "Summoning Eye", summoningEye(), x, y, 12.0F * pop);
			} else if (i >= eyes) {
				// Eyes of the other players: only a faint mark, they are not yours.
				Paint.fill(graphics, round(x) - 1, round(y) - 1, round(x) + 1, round(y) + 1, FxMath.argb(0.4F * alpha, Theme.TEXT_FAINT));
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

	/** One End Portal frame seen from above: pale green stone with a socket for the eye. */
	private static void drawFrame(GuiGraphicsExtractor graphics, float x, float y, float alpha, boolean lit) {
		int x1 = round(x - 8.0F);
		int y1 = round(y - 8.0F);
		Paint.fill(graphics, x1, y1, x1 + 16, y1 + 16, FxMath.argb(0.95F * alpha, 0x6F7A5A));
		Paint.fill(graphics, x1, y1, x1 + 16, y1 + 1, FxMath.argb(alpha, 0xA9B58A));
		Paint.fill(graphics, x1, y1 + 1, x1 + 1, y1 + 16, FxMath.argb(alpha, 0x97A37B));
		Paint.fill(graphics, x1 + 1, y1 + 15, x1 + 16, y1 + 16, FxMath.argb(alpha, 0x3E4632));
		Paint.fill(graphics, x1 + 15, y1 + 1, x1 + 16, y1 + 15, FxMath.argb(alpha, 0x46503A));
		int speck = FxMath.argb(0.55F * alpha, 0xC9D3A2);
		Paint.fill(graphics, x1 + 2, y1 + 2, x1 + 3, y1 + 3, speck);
		Paint.fill(graphics, x1 + 12, y1 + 3, x1 + 13, y1 + 4, speck);
		Paint.fill(graphics, x1 + 3, y1 + 12, x1 + 4, y1 + 13, speck);
		int socket = FxMath.argb(alpha, lit ? 0x2A1240 : 0x1E3A32);
		Paint.fill(graphics, x1 + 4, y1 + 4, x1 + 12, y1 + 12, socket);
		Paint.fill(graphics, x1 + 3, y1 + 5, x1 + 4, y1 + 11, socket);
		Paint.fill(graphics, x1 + 12, y1 + 5, x1 + 13, y1 + 11, socket);
		Paint.fill(graphics, x1 + 5, y1 + 3, x1 + 11, y1 + 4, socket);
		Paint.fill(graphics, x1 + 5, y1 + 12, x1 + 11, y1 + 13, socket);
	}

	private ItemStack summoningEye() {
		if (summoningEye == null) {
			summoningEye = Stacks.of(Items.ENDER_EYE);
		}
		return summoningEye;
	}

	/** Flames along the line behind the dragon, embers that fly off and speed streaks once it really flies. */
	private void drawTrail(GuiGraphicsExtractor graphics, float visible, float t, float headX, float headY, float multiplier, float axisTop,
			float axisSeconds, float graphWidth) {
		float heat = FxMath.clamp01((float) Math.log(multiplier) / (float) Math.log(25.0));
		// Flames placed along the curve by distance, so they stay close together where the line is steep.
		int flames = 9 + round(5.0F * heat);
		float spacing = 2.6F;
		float x = headX;
		float y = headY;
		// The trail starts behind the dragon's tail.
		float travelled = -TRAIL_OFFSET;
		int placed = 0;
		while (placed < flames) {
			float nextX = x - 0.5F;
			if (nextX < GRAPH_LEFT) {
				break;
			}
			float seconds = (nextX - GRAPH_LEFT) / graphWidth * axisSeconds;
			float nextY = lineY(Math.min(timeline.target(), CrashTimeline.multiplierAfter(seconds)), axisTop);
			travelled += (float) Math.hypot(nextX - x, nextY - y);
			x = nextX;
			y = nextY;
			if (travelled < spacing) {
				continue;
			}
			travelled -= spacing;
			placed++;
			float flicker = 0.75F + 0.25F * (float) Math.sin(t * 31.0F + placed * 1.7F);
			float f = (placed - 1) / (float) (flames - 1);
			float radius = (4.4F - 3.6F * f) * flicker;
			Shapes.light(graphics, x, y + (float) Math.sin(t * 23.0F + placed) * 0.8F, radius * 2.4F,
					FxMath.argb(visible * 0.42F * (1.0F - f * 0.8F), gradient(FIRE, 0.25F + 0.75F * f)));
		}
		for (int i = 0; i < 16; i++) {
			float life = wrap(t * (1.1F + 0.6F * Shapes.hash(i + 40)) + Shapes.hash(i + 60), 1.0F);
			float emberX = headX - TRAIL_OFFSET - life * (14.0F + 18.0F * Shapes.hash(i + 80)) * (0.7F + heat);
			float emberY = headY + (Shapes.hash(i + 100) - 0.5F) * 7.0F + life * life * 10.0F * Shapes.hash(i + 120);
			if (emberX < GRAPH_LEFT) {
				continue;
			}
			Shapes.light(graphics, emberX, emberY, 1.2F + 2.4F * (1.0F - life), FxMath.argb(visible * (1.0F - life), gradient(FIRE, life)));
		}
		float streak = FxMath.clamp01((multiplier - 1.5F) / 8.0F);
		if (streak > 0.01F) {
			int length = round(6.0F + 10.0F * streak);
			for (int i = 0; i < 6; i++) {
				float cycle = wrap(t * (2.2F + Shapes.hash(i + 140)) + Shapes.hash(i + 160), 1.0F);
				int streakX = round(headX - TRAIL_OFFSET - 6.0F - cycle * 44.0F);
				int streakY = round(headY + (Shapes.hash(i + 180) - 0.5F) * 18.0F);
				Paint.fill(graphics, streakX, streakY, streakX + length, streakY + 1, FxMath.argb(visible * streak * 0.45F * (1.0F - cycle), 0xFFFFFF));
			}
		}
	}

	/** The fireball, the flash and the two shock waves of the crash, drawn over the frame of the graph. */
	private static void drawCrashBurst(GuiGraphicsExtractor graphics, float visible, float since, float x, float y) {
		float flash = 1.0F - FxMath.clamp01(since / 0.3F);
		if (since < 1.5F) {
			float size = 84.0F + 14.0F * since;
			Paint.sprite(graphics, FIREBALL.at(since / 1.5F), x - size / 2.0F, y - size / 2.0F - 10.0F * since, x + size / 2.0F, y + size / 2.0F - 10.0F * since,
					FxMath.argb(visible, 0xFFFFFF));
		}
		if (flash > 0.0F) {
			Shapes.light(graphics, x, y, 60.0F, FxMath.argb(visible * flash, 0xFFE6B0));
			Shapes.spark(graphics, x, y, 90.0F * flash + 20.0F, 0.4F, FxMath.argb(visible * flash, 0xFFFFFF));
		}
		drawShockwave(graphics, x, y, since, 0.0F, 0.7F, 44.0F, CRASH_RED, visible);
		drawShockwave(graphics, x, y, since, 0.12F, 0.9F, 66.0F, 0xFFC040, visible);
	}

	/** The crash inside the graph: cracks, debris, and the dragon tumbles down. */
	private void drawCrash(GuiGraphicsExtractor graphics, float visible, float since, float x, float y) {
		drawCracks(graphics, x, y, since, visible);
		float debris = FxMath.clamp01(since / 1.2F);
		for (int i = 0; i < 18; i++) {
			double angle = Math.PI * 2.0 * (i + 0.5) / 18.0 + i * 0.37;
			float distance = 4.0F + 30.0F * FxMath.easeOutCubic(debris) * (0.5F + 0.5F * Shapes.hash(i + 320));
			int px = round(x + (float) Math.cos(angle) * distance);
			int py = round(y + (float) Math.sin(angle) * distance + 26.0F * debris * debris);
			int size = i % 3 == 0 ? 2 : 1;
			Paint.fill(graphics, px - 1, py - 1, px - 1 + size + 1, py - 1 + size + 1,
					FxMath.argb(visible * (1.0F - debris), i % 2 == 0 ? 0xFFC040 : 0xB04DFF));
		}
		// The dragon is hit: it jerks up once, its wings fold, its eyes go dark and it tumbles out of the graph.
		float fx = x + 18.0F * since;
		float fy = y - 3.0F - 30.0F * since + 0.5F * 300.0F * since * since;
		if (fy < GRAPH_BOTTOM + 24.0F) {
			float hurt = 1.0F - 0.6F * FxMath.clamp01(since / 0.6F);
			// Its wings go up from the blow and stay there, dragged behind the fall.
			float beats = 0.05F + 0.24F * FxMath.easeOutCubic(FxMath.clamp01(since / 0.35F)) + 0.03F * (float) Math.sin(since * 17.0F);
			graphics.pose().pushMatrix();
			graphics.pose().translate(fx, fy);
			graphics.pose().rotate(since * 4.2F);
			graphics.pose().scale(DRAGON_SIZE);
			DragonSprite.draw(graphics, beats, visible, hurt, 1.0F - FxMath.clamp01(since / 0.4F), CRASH_RED, 1.0F - FxMath.clamp01(since / 1.2F));
			graphics.pose().popMatrix();
		}
	}

	private static void drawShockwave(GuiGraphicsExtractor graphics, float x, float y, float since, float delay, float duration, float size,
			int color, float visible) {
		float f = (since - delay) / duration;
		if (f <= 0.0F || f >= 1.0F) {
			return;
		}
		float radius = 4.0F + size * FxMath.easeOutCubic(f);
		float alpha = visible * (1.0F - f);
		Shapes.ring(graphics, x, y, radius, 2.6F * (1.0F - f) + 0.6F, FxMath.argb(alpha, color));
		Shapes.ring(graphics, x, y, radius - 3.0F, 1.0F, FxMath.argb(alpha * 0.35F, FxMath.mix(color, 0xFFFFFF, 0.4F)));
	}

	private static void drawCracks(GuiGraphicsExtractor graphics, float x, float y, float since, float visible) {
		float grow = FxMath.easeOutCubic(FxMath.clamp01(since / 0.18F));
		float alpha = visible * (1.0F - FxMath.clamp01((since - 0.7F) / 0.7F));
		if (alpha <= 0.01F || grow <= 0.01F) {
			return;
		}
		for (int crack = 0; crack < 7; crack++) {
			double angle = Math.PI * 2.0 * crack / 7.0 + Shapes.hash(crack + 400) * 0.6;
			float length = (16.0F + 22.0F * Shapes.hash(crack + 410)) * grow;
			float px = x;
			float py = y;
			for (int segment = 0; segment < 5; segment++) {
				angle += (Shapes.hash(crack * 13 + segment + 420) - 0.5F) * 0.9F;
				float nx = px + (float) Math.cos(angle) * length / 5.0F;
				float ny = py + (float) Math.sin(angle) * length / 5.0F;
				Sprites.bar(graphics, px, py, nx, ny, 1.3F - 0.18F * segment, FxMath.argb(alpha * (1.0F - segment * 0.15F), segment < 2 ? 0xFFF0D0 : 0xFF9A50));
				px = nx;
				py = ny;
			}
		}
	}

	/** The "CRASHED!" stamp that slams onto the graph. */
	private void drawStamp(GuiGraphicsExtractor graphics, Font font, float visible, float sinceCrash) {
		float since = sinceCrash - 0.08F;
		if (since < 0.0F) {
			return;
		}
		float slam = FxMath.clamp01(since / 0.22F);
		float scale = 4.4F + (2.0F - 4.4F) * FxMath.easeOutBack(slam);
		float alpha = visible * FxMath.clamp01(since / 0.08F);
		String text = tr("rngdropfx.crash.stamp");
		float centerX = (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F;
		float centerY = GRAPH_TOP + (GRAPH_BOTTOM - GRAPH_TOP) * 0.6F;
		int width = font.width(text);
		int half = width / 2 + 5;
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, centerY);
		graphics.pose().rotate(-0.16F);
		// Dust where the stamp hits.
		float dust = FxMath.clamp01((since - 0.2F) / 0.45F);
		if (dust > 0.0F && dust < 1.0F) {
			for (int i = 0; i < 14; i++) {
				float px = (Shapes.hash(i + 600) - 0.5F) * 2.0F * half * 2.0F;
				float py = (i % 2 == 0 ? -1.0F : 1.0F) * (16.0F + 10.0F * FxMath.easeOutCubic(dust) * (0.5F + Shapes.hash(i + 620)));
				Shapes.disc(graphics, px, py, 1.6F - dust, FxMath.argb(alpha * 0.6F * (1.0F - dust), 0xE8D6C0));
			}
		}
		graphics.pose().scale(scale, scale);
		Paint.fill(graphics, -half, -7, half, 7, FxMath.argb(alpha * 0.2F, CRASH_RED));
		int border = FxMath.argb(alpha, CRASH_RED);
		Paint.fill(graphics, -half, -7, half, -6, border);
		Paint.fill(graphics, -half, 6, half, 7, border);
		Paint.fill(graphics, -half, -6, -half + 1, 6, border);
		Paint.fill(graphics, half - 1, -6, half, 6, border);
		int inner = FxMath.argb(alpha * 0.5F, CRASH_RED);
		Paint.fill(graphics, -half + 2, -5, half - 2, -4, inner);
		Paint.fill(graphics, -half + 2, 4, half - 2, 5, inner);
		graphics.text(font, text, -width / 2, -4, FxMath.argb(alpha, FxMath.mix(CRASH_RED, 0xFFFFFF, 0.15F)), false);
		graphics.pose().popMatrix();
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
					Paint.fill(graphics, round(x), round(y), round(Math.min(GRAPH_RIGHT, x + 3.0F)), round(y) + 1, line);
				}
			}
			if (timeline.sinceCrash(t) >= 0.0F) {
				// After the crash the big number and the stamp say it; a label would only cover them.
				continue;
			}
			float grow = FxMath.easeOutBack(FxMath.clamp01(age / 0.25F));
			String label = formatShort(pop.milestone()) + "!";
			float labelScale = 0.9F * grow + (pop.milestone() >= 75.0F ? 0.4F : 0.0F);
			float labelY = Math.max(GRAPH_TOP + 2.0F, Math.min(GRAPH_BOTTOM - 12.0F, y - 12.0F - age * 10.0F));
			float labelWidth = font.width(label) * labelScale;
			// Right of the dragon, or left of it near the right edge, never on top of it.
			float labelX = headX + 23.0F + labelWidth <= GRAPH_RIGHT - 2.0F ? headX + 23.0F : headX - 30.0F - labelWidth;
			text(graphics, font, label, labelX, labelY, labelScale, FxMath.argb(fade * visible, color), true);
		}
	}

	private void drawBigNumber(GuiGraphicsExtractor graphics, Font font, float visible, float t, float multiplier, CrashTimeline.Phase phase) {
		// Left of the middle: the dragon climbs to the top right, and the number should never sit on it.
		float centerX = GRAPH_LEFT + (GRAPH_RIGHT - GRAPH_LEFT) * 0.3F;
		float y = GRAPH_TOP + 10.0F;
		float sinceCrash = timeline.sinceCrash(t);
		String number = format(multiplier);
		int rgb;
		float alpha = visible;
		float scale = 2.6F;
		if (phase == CrashTimeline.Phase.BETTING) {
			rgb = Theme.TEXT_SUB;
			alpha = 0.45F * visible;
		} else if (sinceCrash >= 0.0F) {
			float blink = sinceCrash < 0.6F && (int) (sinceCrash * 10.0F) % 2 == 0 ? 1.0F : 0.0F;
			rgb = FxMath.mix(CRASH_RED, 0xFFFFFF, blink * 0.5F);
			scale += 0.6F * (1.0F - FxMath.clamp01(sinceCrash / 0.3F));
		} else {
			rgb = smoothColor(multiplier, t);
			scale += 0.15F * (float) Math.log(multiplier) / (float) Math.log(100.0);
			// A small kick at every milestone.
			if (!pops.isEmpty()) {
				float age = t - pops.get(pops.size() - 1).time();
				if (age >= 0.0F && age < 0.3F) {
					scale += 0.35F * (1.0F - age / 0.3F);
				}
			}
		}
		if (phase != CrashTimeline.Phase.BETTING) {
			// Glow: soft copies around the number.
			int glow = FxMath.argb(0.22F * alpha, rgb);
			float offset = 0.45F * scale;
			centered(graphics, font, number, centerX - offset, y, scale, glow, false);
			centered(graphics, font, number, centerX + offset, y, scale, glow, false);
			centered(graphics, font, number, centerX, y - offset, scale, glow, false);
			centered(graphics, font, number, centerX, y + offset, scale, glow, false);
		}
		if (sinceCrash >= 0.0F && sinceCrash < 0.45F) {
			// The crash tears the number into its colour channels for a moment.
			float split = 1.0F - sinceCrash / 0.45F;
			centered(graphics, font, number, centerX - 3.5F * split, y - split, scale, FxMath.argb(0.65F * split * alpha, 0xFF2050), false);
			centered(graphics, font, number, centerX + 3.5F * split, y + split, scale, FxMath.argb(0.65F * split * alpha, 0x20E0FF), false);
		}
		centered(graphics, font, number, centerX, y, scale, FxMath.argb(alpha, rgb), true);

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
			Paint.fill(graphics, x1, barY, x1 + barWidth, barY + 2, FxMath.argb(0.25F * visible, 0xFFFFFF));
			Paint.fill(graphics, x1, barY, x1 + round(barWidth * share), barY + 2, FxMath.argb(visible, chrome(t)));
			Paint.fill(graphics, x1 + round(barWidth * share) - 1, barY - 1, x1 + round(barWidth * share) + 1, barY + 3, FxMath.argb(visible, 0xFFFFFF));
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
		boolean flying = timeline.phaseAt(t) == CrashTimeline.Phase.FLIGHT;
		int maxName = round((LADDER_WIDTH - 40.0F) / 0.6F);

		// The rail on the left fills up to the marker, which climbs with the multiplier.
		float[] rows = new float[kinds.length];
		for (int i = 0; i < kinds.length; i++) {
			rows[i] = kinds[i].multiplier();
		}
		float markerY = Math.min(GRAPH_BOTTOM - 1.0F, rowsTop + (CrashTimeline.ladderPosition(multiplier, rows) + 0.5F) * rowHeight);
		int railX = round(x);
		int railColor = landed ? lootColor(best) : smoothColor(multiplier, t);
		Paint.fill(graphics, railX, round(rowsTop), railX + 2, round(GRAPH_BOTTOM), FxMath.argb(0.12F * visible, 0xFFFFFF));
		Paint.fillGradient(graphics, railX, round(markerY), railX + 2, round(GRAPH_BOTTOM), FxMath.argb(visible, railColor),
				FxMath.argb(0.3F * visible, railColor));

		int next = -1;
		for (int i = kinds.length - 1; i >= 0 && flying; i--) {
			if (multiplier + 0.001F < kinds[i].multiplier() * 0.96F) {
				next = i;
				break;
			}
		}
		for (int i = 0; i < kinds.length; i++) {
			DragonLoot.Kind kind = kinds[i];
			float y = rowsTop + i * rowHeight;
			boolean reached = multiplier + 0.001F >= kind.multiplier() * 0.96F;
			boolean isResult = landed && kind == best.kind();
			// The moment the line passes a step, its row flashes and its picture pops, like a Plinko slot.
			float sinceReached = reached ? timeline.flightSeconds(t) - CrashTimeline.flightTime(kind.multiplier() * 0.96F) : -1.0F;
			float flash = sinceReached >= 0.0F && !landed ? 1.0F - FxMath.clamp01(sinceReached / 0.6F) : 0.0F;
			if (flash > 0.0F) {
				Paint.fill(graphics, round(x + 4.0F), round(y - 1.0F), round(x + LADDER_WIDTH - 6.0F), round(y + rowHeight - 1.0F),
						FxMath.argb(0.4F * flash * visible, kind.color()));
			}
			if (isResult) {
				float pulse = 0.25F + 0.2F * FxMath.pulse(t, 6.0F);
				int color = lootColor(best);
				Paint.fill(graphics, round(x + 4.0F), round(y - 1.0F), round(x + LADDER_WIDTH - 6.0F), round(y + rowHeight - 1.0F),
						FxMath.argb(pulse * visible, color));
				Paint.fill(graphics, round(x + 4.0F), round(y - 1.0F), round(x + 5.0F), round(y + rowHeight - 1.0F), FxMath.argb(visible, color));
			} else if (i == next) {
				// The next step up waits, gently pulsing.
				float pulse = 0.06F + 0.08F * FxMath.pulse(t, 5.0F);
				Paint.fill(graphics, round(x + 4.0F), round(y - 1.0F), round(x + LADDER_WIDTH - 6.0F), round(y + rowHeight - 1.0F),
						FxMath.argb(pulse * visible, kind.color()));
			}
			int color = reached || isResult ? kind.color() : Theme.TEXT_FAINT;
			float alpha = (reached || isResult ? 1.0F : i == next ? 0.85F : 0.7F) * visible;
			String value = kind.isOpenEnded() ? "100x+" : formatShort(kind.multiplier());
			text(graphics, font, value, x + 21.0F - font.width(value) * 0.6F, y + 1.5F, 0.6F, FxMath.argb(alpha, color), false);
			// The loot's picture, like the list next to the Plinko board; it grows a little while its row is the result.
			float iconSize = isResult ? 8.0F + 1.0F * FxMath.pulse(t, 4.0F) : 7.5F + 3.0F * flash * flash;
			ItemImages.draw(graphics, ladderImageName(kind), ladderIcon(kind), x + 28.0F, y + rowHeight / 2.0F - 0.5F, iconSize);
			String name = UiDraw.ellipsize(font, tr(kind.translationKey()), maxName);
			int nameColor = isResult ? 0xFFFFFF : reached ? Theme.TEXT_SUB : Theme.TEXT_FAINT;
			text(graphics, font, name, x + 34.0F, y + 1.5F, 0.6F, FxMath.argb(alpha, nameColor), false);
		}
		Shapes.disc(graphics, railX + 1.0F, markerY, 4.5F, FxMath.argb(0.3F * visible, railColor));
		Shapes.disc(graphics, railX + 1.0F, markerY, 2.2F, FxMath.argb(visible, FxMath.mix(railColor, 0xFFFFFF, 0.5F)));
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
		int top = round(GRAPH_TOP);
		int bottom = round(GRAPH_BOTTOM) + 2;
		Paint.fill(graphics, left, top, right, bottom, FxMath.argb(0.9F * alpha, Theme.BG_DEEP));

		float centerX = (GRAPH_LEFT + GRAPH_RIGHT) / 2.0F;
		float centerY = (GRAPH_TOP + GRAPH_BOTTOM) / 2.0F + 4.0F;
		float itemY = centerY - 10.0F;
		int color = lootColor(best);
		boolean jackpot = timeline.target() >= 75.0F;
		int frame = jackpot ? FxMath.hsv(t * 0.4F, 0.6F, 1.0F) : color;

		graphics.enableScissor(left, top, right, bottom);
		// Turning rays and a soft glow behind the item.
		DropAnimation.drawRays(graphics, centerX, itemY, t, alpha, best.event().tier().level(), 0.42F, frame);
		Shapes.halo(graphics, centerX, itemY, 40.0F * in, FxMath.argb(0.06F * alpha, color));
		Shapes.halo(graphics, centerX, itemY, 27.0F * in, FxMath.argb(0.09F * alpha, color));
		Shapes.disc(graphics, centerX, itemY, 17.0F * in, FxMath.argb(0.13F * alpha, color));
		// Glow along the frame, in the colour of the loot.
		Paint.fillGradient(graphics, left, top, right, top + 10, FxMath.argb(0.25F * alpha, frame), FxMath.argb(0.0F, frame));
		Paint.fillGradient(graphics, left, bottom - 10, right, bottom, FxMath.argb(0.0F, frame), FxMath.argb(0.25F * alpha, frame));
		graphics.disableScissor();
		int border = FxMath.argb(alpha, frame);
		Paint.fill(graphics, left, top, right, top + 1, border);
		Paint.fill(graphics, left, bottom - 1, right, bottom, border);
		Paint.fill(graphics, left, top + 1, left + 1, bottom - 1, border);
		Paint.fill(graphics, right - 1, top + 1, right, bottom - 1, border);

		// Four-pointed sparkles turning around the item.
		int sparkles = jackpot ? 14 : 9;
		for (int i = 0; i < sparkles; i++) {
			double angle = t * 0.8 + Math.PI * 2.0 * i / sparkles;
			float radius = 28.0F + 5.0F * (float) Math.sin(t * 3.0F + i);
			float px = centerX + (float) Math.cos(angle) * radius * in;
			float py = itemY + (float) Math.sin(angle) * radius * 0.7F * in;
			float twinkle = 0.5F + 0.5F * (float) Math.sin(t * 6.0F + i * 2.1F);
			int sparkle = jackpot ? FxMath.hsv(t * 0.5F + i * 0.06F, 0.6F, 1.0F) : color;
			drawSparkle(graphics, px, py, 1.0F + 2.0F * twinkle, alpha, sparkle);
		}

		// The crash point as a badge on top.
		String badge = tr("rngdropfx.crash.crashed", format(timeline.target()));
		int badgeColor = jackpot ? FxMath.hsv(t * 0.5F, 0.55F, 1.0F) : color;
		float badgeWidth = font.width(badge) + 12.0F;
		int bx1 = round(centerX - badgeWidth / 2.0F);
		int bx2 = round(centerX + badgeWidth / 2.0F);
		int by1 = round(GRAPH_TOP + 4.0F);
		UiDraw.roundRect(graphics, bx1, by1, bx2, by1 + 13, 6, FxMath.argb(0.25F * alpha, badgeColor));
		UiDraw.roundBorder(graphics, bx1, by1, bx2, by1 + 13, 6, FxMath.argb(0.8F * alpha, badgeColor));
		centered(graphics, font, badge, centerX, by1 + 3.0F, 1.0F, FxMath.argb(alpha, badgeColor), true);

		float itemPop = 1.0F;
		if (since < TotemReveal.FLIGHT) {
			// Like a totem: the best drop rushes at you spinning and settles.
			TotemReveal.draw(graphics, imageName(best), fallbackStack(best.kind()), centerX, itemY, 30.0F, since, TotemReveal.FLIGHT, visible);
		} else {
			float bob = (float) Math.sin(t * 2.4F) * 1.5F * in;
			TotemReveal.drawResting(graphics, imageName(best), fallbackStack(best.kind()), centerX, itemY + bob, 30.0F * itemPop,
					since - TotemReveal.FLIGHT);
		}

		float maxWidth = GRAPH_RIGHT - GRAPH_LEFT - 12.0F;
		String name = UiDraw.ellipsize(font, best.event().itemName(), round(maxWidth / 1.1F));
		float nameScale = 1.1F;
		float nameWidth = DropAnimation.textWidth(font, name, true) * nameScale;
		float nameAlpha = FxMath.clamp01((since - TotemReveal.TEXT) / 0.3F) * visible;
		DropAnimation.drawChars(graphics, font, name, centerX - nameWidth / 2.0F, centerY + 12.0F, nameScale, true, nameAlpha, jackpot ? 1.0F : 0.0F,
				t, (index, charCenter) -> jackpot
						? FxMath.hsv(t * 0.5F + index * 0.06F, 0.55F, 1.0F)
						: DropAnimation.shine(color, charCenter, t, nameWidth / nameScale));

		String detail = tr(best.kind().translationKey()) + "  ·  " + tr(best.event().tier().translationKey());
		centered(graphics, font, UiDraw.ellipsize(font, detail, round(maxWidth / 0.65F)), centerX, centerY + 25.0F, 0.65F,
				FxMath.argb(nameAlpha, Theme.TEXT_SUB), false);
		// What the best drop is worth.
		float priceHeight = PriceTag.draw(graphics, font, best.event(), centerX, centerY + 34.0F, 0.8F,
				FxMath.clamp01((since - TotemReveal.TEXT - 0.25F) / 0.3F) * visible, GRAPH_LEFT, GRAPH_RIGHT);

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
			centered(graphics, font, UiDraw.ellipsize(font, others.toString(), round(maxWidth / 0.55F)), centerX, centerY + 34.0F + priceHeight, 0.55F,
					FxMath.argb(nameAlpha * 0.85F, Theme.TEXT_MUTED), false);
		}
	}

	private static void drawSparkle(GuiGraphicsExtractor graphics, float x, float y, float size, float alpha, int color) {
		int px = round(x);
		int py = round(y);
		int arm = Math.max(1, round(size));
		Paint.fill(graphics, px - arm, py, px + arm + 1, py + 1, FxMath.argb(0.55F * alpha, color));
		Paint.fill(graphics, px, py - arm, px + 1, py + arm + 1, FxMath.argb(0.55F * alpha, color));
		Paint.fill(graphics, px, py, px + 1, py + 1, FxMath.argb(alpha, 0xFFFFFF));
	}

	/** The name a ladder row looks its picture up by. */
	private static String ladderImageName(DragonLoot.Kind kind) {
		return kind.isPet() ? kind.sampleName() + " Pet" : kind.sampleName();
	}

	private ItemStack ladderIcon(DragonLoot.Kind kind) {
		return ladderIcons.computeIfAbsent(kind, CrashAnimation::fallbackStack);
	}

	/** The name to look the picture up by: dragon pets are found as "Ender Dragon Pet". */
	private static String imageName(Loot entry) {
		String name = entry.event().itemName();
		boolean pet = entry.kind() == DragonLoot.Kind.PET_LEGENDARY || entry.kind() == DragonLoot.Kind.PET_EPIC;
		return pet && !name.toLowerCase(Locale.ROOT).endsWith(" pet") ? name + " Pet" : name;
	}

	private static ItemStack fallbackStack(DragonLoot.Kind kind) {
		return switch (kind) {
			case PET_LEGENDARY, PET_EPIC -> Stacks.of(Items.DRAGON_HEAD);
			case POWER_VII -> Stacks.of(Items.ENCHANTED_BOOK);
			case PEARLESCENT_DYE -> Stacks.of(Items.BONE_MEAL);
			case ASPECT_OF_THE_DRAGONS -> Stacks.of(Items.DIAMOND_SWORD);
			case DRAGON_HORN -> Stacks.of(Items.GOAT_HORN);
			case DRAGON_CLAW -> Stacks.of(Items.PRISMARINE_SHARD);
			case DRAGON_SCALE -> Stacks.of(Items.PHANTOM_MEMBRANE);
			case CHESTPLATE -> Stacks.of(Items.LEATHER_CHESTPLATE);
			case LEGGINGS -> Stacks.of(Items.LEATHER_LEGGINGS);
			case HELMET -> Stacks.of(Items.LEATHER_HELMET);
			case BOOTS -> Stacks.of(Items.LEATHER_BOOTS);
			case TRAVEL_SCROLL -> Stacks.of(Items.PAPER);
		};
	}
}
