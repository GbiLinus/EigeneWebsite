package dev.rngdropfx.fx;

import java.util.Locale;
import java.util.Random;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A short cinematic for the biggest drops: black bars slide in and the world dims, the item
 * rises from below while spinning, hits the middle with a flash and a shock wave, and its
 * name is typed out under it while light rays turn behind it. Only the HUD is changed; the
 * camera view is changed only if the player turned that on.
 */
final class Cutscene implements HudAnimation {
	private static final float BARS_IN = 0.45F;
	private static final float RISE_START = 0.35F;
	private static final float IMPACT = 1.5F;
	private static final float OUTRO = 0.7F;
	private static final float TYPE_SPEED = 26.0F;

	private final DropEvent event;
	private final int dropNumber;
	private final long startNanos;
	private final long seed;
	private final float durationSeconds;
	private int ticks;
	private boolean impactDone;
	private boolean totemSounded;
	private long lastRenderNanos;
	private float rainBudget;
	private CameraType previousCamera;
	private final boolean preview;
	/** Plays on a dark stage that covers the world, with a bigger item. */
	private final boolean fullscreen;
	/** How visible the footer (tier and drop number) is in the last frame; a film draws it itself. */
	private float footerVisible;

	Cutscene(DropEvent event, int dropNumber, float durationMultiplier) {
		this(event, dropNumber, durationMultiplier, false);
	}

	/**
	 * @param preview true in the menu preview: no camera change and no particles in the world
	 */
	Cutscene(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this(event, dropNumber, durationMultiplier, preview, RngConfig.get().isFullscreen(AnimationKind.CUTSCENE));
	}

	/**
	 * @param preview    true in the menu preview: no camera change and no particles in the world
	 * @param fullscreen true to cover the world with a dark stage; a film passes its own switch
	 */
	Cutscene(DropEvent event, int dropNumber, float durationMultiplier, boolean preview, boolean fullscreen) {
		this.preview = preview;
		this.fullscreen = fullscreen;
		this.event = event;
		this.dropNumber = dropNumber;
		this.startNanos = System.nanoTime();
		this.seed = startNanos ^ event.itemName().hashCode();
		float base = event.tier() == DropTier.RNGESUS_INCARNATE ? 7.5F : 6.2F;
		this.durationSeconds = base * Math.max(0.6F, durationMultiplier);
	}

	private float elapsed() {
		return (System.nanoTime() - startNanos) / 1.0E9F;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.CUTSCENE;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		RngConfig config = RngConfig.get();
		if (config.sounds) {
			// The jingle builds up so that its hit lands on the impact, with the totem.
			sounds.playFor(event.tier(), event.category().sound(), Math.round(IMPACT * 20.0F));
		}
		if (!preview && !fullscreen && config.cutsceneCamera && minecraft.player != null) {
			previousCamera = minecraft.options.getCameraType();
			minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		if (!preview) {
			WorldEffects.tick(minecraft, event, ticks);
		}
		ticks++;
		// At the impact: the totem and the fanfare of the hardest advancements.
		if (!totemSounded && elapsed() >= IMPACT) {
			totemSounded = true;
			if (RngConfig.get().sounds) {
				SoundScheduler.playTotemReveal(minecraft);
			}
		}
	}

	@Override
	public boolean isFinished() {
		return elapsed() >= durationSeconds;
	}

	@Override
	public float progress() {
		return FxMath.clamp01(elapsed() / durationSeconds);
	}

	@Override
	public void end(Minecraft minecraft) {
		if (previousCamera != null) {
			// Only undo our own change: if the player switched the view meanwhile, keep theirs.
			if (minecraft.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
				minecraft.options.setCameraType(previousCamera);
			}
			previousCamera = null;
		}
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		drawScene(graphics, font, confetti, elapsed(), durationSeconds, -1);
	}

	/**
	 * Draws the scene at {@code time} seconds of a scene that lasts {@code duration} seconds.
	 *
	 * @param filmBars -1 for a normal cutscene; otherwise a MovieMode film draws its own black
	 *                 bars with this height, and the scene leaves them out and adds film effects
	 */
	void drawScene(GuiGraphicsExtractor graphics, Font font, Confetti confetti, float time, float duration, int filmBars) {
		if (time < 0.0F || time >= duration) {
			return;
		}
		boolean film = filmBars >= 0;
		long now = System.nanoTime();
		float dt = lastRenderNanos == 0L ? 0.0F : Math.min((now - lastRenderNanos) / 1.0E9F, 0.05F);
		lastRenderNanos = now;

		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		DropTier tier = event.tier();
		boolean rainbow = tier == DropTier.RNGESUS_INCARNATE;
		int accent = rainbow ? FxMath.hsv(time * 0.3F, 0.8F, 1.0F) : tier.color();
		float outro = FxMath.clamp01((duration - time) / OUTRO);
		float barsIn = FxMath.easeOutCubic(Math.min(FxMath.clamp01(time / BARS_IN), outro));
		float afterImpact = time - IMPACT;

		float centerX = width / 2.0F;
		float centerY = height * 0.44F + config.hudYOffset * 0.5F;
		float itemSize = fullscreen ? Math.min(96.0F * config.hudScaleValue(), height * 0.36F) : Math.min(64.0F * config.hudScaleValue(), height * 0.28F);

		if (fullscreen) {
			// A film draws the stage itself, under its own bars.
			if (!film) {
				FullscreenStage.draw(graphics, barsIn, accent, time);
			}
		} else {
			// Dim the world, darker at the edges.
			Paint.fill(graphics, 0, 0, width, height, FxMath.argb(0.45F * barsIn, 0x000000));
			int edge = height / 3;
			Paint.fillGradient(graphics, 0, 0, width, edge, FxMath.argb(0.35F * barsIn, 0x000000), FxMath.argb(0.0F, 0x000000));
			Paint.fillGradient(graphics, 0, height - edge, width, height, FxMath.argb(0.0F, 0x000000), FxMath.argb(0.35F * barsIn, 0x000000));
		}

		// Spotlight from above.
		float beam = FxMath.clamp01((time - RISE_START) / 0.6F) * outro * (0.75F + 0.25F * FxMath.pulse(time, 2.0F));
		if (beam > 0.01F) {
			int beamHalf = Math.round(itemSize * 0.7F);
			Paint.fillGradient(graphics, Math.round(centerX) - beamHalf, 0, Math.round(centerX) + beamHalf, Math.round(centerY),
					FxMath.argb(0.0F, accent), FxMath.argb(0.22F * beam, accent));
			Paint.fillGradient(graphics, Math.round(centerX) - beamHalf / 3, 0, Math.round(centerX) + beamHalf / 3, Math.round(centerY),
					FxMath.argb(0.0F, 0xFFFFFF), FxMath.argb(0.2F * beam, 0xFFFFFF));
		}

		if (config.lightRays && afterImpact > 0.0F) {
			float raysVisible = FxMath.clamp01(afterImpact / 0.4F) * outro;
			DropAnimation.drawRays(graphics, centerX, centerY, time, raysVisible, rainbow ? 5 : 4, itemSize / 40.0F, accent);
		}

		// Shake right after the impact.
		float shakeX = 0.0F;
		float shakeY = 0.0F;
		if (config.screenShake && afterImpact > 0.0F && afterImpact < 0.6F) {
			float amplitude = 4.0F * (1.0F - afterImpact / 0.6F);
			shakeX = (float) Math.sin(time * 90.0F) * amplitude;
			shakeY = (float) Math.cos(time * 71.0F) * amplitude;
		}

		drawShockwave(graphics, centerX, centerY, afterImpact, accent, width);
		drawHalo(graphics, centerX + shakeX, centerY + shakeY, itemSize, time, afterImpact, outro, accent);
		drawItem(graphics, centerX + shakeX, centerY + shakeY, itemSize, time, height, outro);
		drawSparkles(graphics, width, height, time, barsIn, accent);

		if (config.screenFlash && afterImpact > 0.0F && afterImpact < 0.4F) {
			float flash = (1.0F - afterImpact / 0.4F) * 0.6F;
			Paint.fill(graphics, 0, 0, width, height, FxMath.argb(flash, rainbow ? 0xFFFFFF : FxMath.mix(tier.color(), 0xFFFFFF, 0.6F)));
		}

		// Letterbox bars (a film draws its own).
		int barHeight = film ? filmBars : config.cutsceneLetterbox ? Math.round(height * 0.11F * barsIn) : 0;
		if (barHeight > 0 && !film) {
			boolean themed = Theme.hudThemed();
			int bar = themed ? FxMath.argb(1.0F, Theme.BG_DEEP) : 0xFF000000;
			Paint.fill(graphics, 0, 0, width, barHeight, bar);
			Paint.fill(graphics, 0, height - barHeight, width, height, bar);
			if (themed) {
				int chrome = Theme.accent();
				Paint.fill(graphics, 0, barHeight, width, barHeight + 1, FxMath.argb(0.5F * barsIn, Theme.LINE_STRONG));
				Paint.fill(graphics, 0, height - barHeight - 1, width, height - barHeight, FxMath.argb(0.5F * barsIn, Theme.LINE_STRONG));
				UiDraw.glowLine(graphics, 0, width, barHeight, barsIn, accent);
				UiDraw.glowLine(graphics, 0, width, height - barHeight - 1, barsIn, chrome);
			} else {
				Paint.fill(graphics, 0, barHeight, width, barHeight + 1, FxMath.argb(0.8F * barsIn, accent));
				Paint.fill(graphics, 0, height - barHeight - 1, width, height - barHeight, FxMath.argb(0.8F * barsIn, accent));
			}
		}

		drawTexts(graphics, font, time, afterImpact, outro, centerX + shakeX, centerY + shakeY, itemSize, barHeight, width, height, accent, film);

		if (config.confetti) {
			int[] palette = {accent, event.itemColor(), event.category().color(), 0xFFFFFF, 0xFFD700};
			if (!impactDone && afterImpact >= 0.0F) {
				impactDone = true;
				confetti.burst(centerX, centerY, rainbow ? 260 : 180, palette, 1.5F);
			}
			if (afterImpact > 0.0F && time < duration - 1.6F) {
				rainBudget += dt * (rainbow ? 55.0F : 25.0F);
				int count = (int) rainBudget;
				if (count > 0) {
					rainBudget -= count;
					confetti.rain(width, count, palette);
				}
			}
		} else {
			impactDone = afterImpact >= 0.0F;
		}
	}

	/** 0..1: how visible the footer was in the last frame drawn. */
	float footerVisible() {
		return footerVisible;
	}

	/** The footer text: tier and drop number. */
	String footerText() {
		String tierName = Component.translatable(event.tier().translationKey()).getString();
		return Component.translatable("rngdropfx.hud.footer", tierName, dropNumber).getString();
	}

	private static void drawShockwave(GuiGraphicsExtractor graphics, float centerX, float centerY, float afterImpact, int accent, int width) {
		if (afterImpact < 0.0F || afterImpact > 0.8F) {
			return;
		}
		float progress = afterImpact / 0.8F;
		float radius = FxMath.easeOutCubic(progress) * width * 0.55F;
		float alpha = (1.0F - progress) * 0.9F;
		int points = 72;
		for (int ring = 0; ring < 2; ring++) {
			float r = radius - ring * 6.0F;
			if (r <= 2.0F) {
				continue;
			}
			int color = FxMath.argb(alpha * (ring == 0 ? 1.0F : 0.5F), ring == 0 ? 0xFFFFFF : accent);
			for (int i = 0; i < points; i++) {
				double angle = Math.PI * 2.0 * i / points;
				int x = Math.round(centerX + (float) Math.cos(angle) * r);
				int y = Math.round(centerY + (float) Math.sin(angle) * r * 0.6F);
				Paint.fill(graphics, x - 2, y - 1, x + 2, y + 1, color);
			}
		}
	}

	private static void drawHalo(GuiGraphicsExtractor graphics, float centerX, float centerY, float itemSize, float time, float afterImpact,
			float outro, int accent) {
		float visible = FxMath.clamp01((afterImpact + 0.2F) / 0.5F) * outro;
		if (visible <= 0.01F) {
			return;
		}
		// Soft glow: stacked squares that fade outwards.
		for (int i = 6; i >= 1; i--) {
			float half = itemSize * 0.35F + i * itemSize * 0.09F;
			Paint.fill(graphics, Math.round(centerX - half), Math.round(centerY - half), Math.round(centerX + half), Math.round(centerY + half),
					FxMath.argb(visible * 0.05F, accent));
		}
		// Two dotted rings turning in opposite directions.
		for (int ring = 0; ring < 2; ring++) {
			float radius = itemSize * (0.75F + ring * 0.22F) * (0.9F + 0.1F * FxMath.pulse(time, 3.0F));
			int dots = 18 + ring * 8;
			float turn = time * (ring == 0 ? 0.9F : -0.6F);
			for (int i = 0; i < dots; i++) {
				double angle = turn + Math.PI * 2.0 * i / dots;
				int x = Math.round(centerX + (float) Math.cos(angle) * radius);
				int y = Math.round(centerY + (float) Math.sin(angle) * radius);
				int size = i % 3 == 0 ? 2 : 1;
				Paint.fill(graphics, x - size, y - size, x + size, y + size, FxMath.argb(visible * (i % 2 == 0 ? 0.9F : 0.5F), i % 3 == 0 ? 0xFFFFFF : accent));
			}
		}
	}

	private void drawItem(GuiGraphicsExtractor graphics, float centerX, float centerY, float itemSize, float time, int height, float outro) {
		float since = time - RISE_START;
		if (since < 0.0F) {
			return;
		}
		if (time < IMPACT) {
			// Like a totem: it rushes at you spinning, and settles in its place at the impact.
			TotemReveal.draw(graphics, event.itemName(), event.category().icon(), centerX, centerY, itemSize, since, IMPACT - RISE_START, outro);
			return;
		}
		// Then a slow sway.
		float tilt = (float) Math.sin((time - IMPACT) * 1.6F) * 0.08F;
		float y = centerY + (float) Math.sin((time - IMPACT) * 2.2F) * 3.0F;
		float leave = 1.0F - outro;
		float size = itemSize * (1.0F + leave * 0.3F);
		y -= leave * 25.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, y);
		graphics.pose().rotate(tilt);
		TotemReveal.drawResting(graphics, event.itemName(), event.category().icon(), 0.0F, 0.0F, size);
		graphics.pose().popMatrix();
	}

	private void drawSparkles(GuiGraphicsExtractor graphics, int width, int height, float time, float visible, int accent) {
		if (visible <= 0.01F) {
			return;
		}
		Random random = new Random(seed);
		for (int i = 0; i < 40; i++) {
			int x = Math.round(random.nextFloat() * width);
			int y = Math.round(random.nextFloat() * height);
			float phase = random.nextFloat() * 6.28F;
			float twinkle = FxMath.pulse(time + phase, 5.0F + random.nextFloat() * 4.0F);
			int size = 1 + Math.round(twinkle * 2.0F);
			int color = FxMath.argb(visible * twinkle * 0.8F, i % 4 == 0 ? accent : 0xFFFFFF);
			Paint.fill(graphics, x - size, y, x + size + 1, y + 1, color);
			Paint.fill(graphics, x, y - size, x + 1, y + size + 1, color);
		}
	}

	private void drawTexts(GuiGraphicsExtractor graphics, Font font, float time, float afterImpact, float outro, float centerX, float centerY,
			float itemSize, int barHeight, int width, int height, int accent, boolean film) {
		DropTier tier = event.tier();
		String tierName = Component.translatable(tier.translationKey()).getString();
		String headline = event.headline().isEmpty() ? tierName.toUpperCase(Locale.ROOT) + "!" : event.headline();
		String header = "✦ " + headline + " ✦";

		// Headline: typed out after the impact, in the top area.
		float typed = (afterImpact - 0.15F) * TYPE_SPEED;
		if (typed > 0.0F) {
			String shown = header.substring(0, Math.min(header.length(), (int) typed));
			float headerScale = Math.min(2.4F, (width - 20.0F) / Math.max(1.0F, DropAnimation.textWidth(font, header, true)));
			float fullWidth = DropAnimation.textWidth(font, header, true) * headerScale;
			float y = Math.max(barHeight + 6.0F, centerY - itemSize * 1.25F - font.lineHeight * headerScale);
			if (film) {
				// Chromatic aberration: red and cyan copies that split apart at the impact and settle.
				float split = (0.6F + 2.4F * (float) Math.exp(-Math.max(0.0F, afterImpact - 0.15F) * 1.6F)) * headerScale * 0.5F;
				float splitAlpha = 0.45F * outro;
				DropAnimation.drawChars(graphics, font, shown, centerX - fullWidth / 2.0F - split, y, headerScale, true, splitAlpha, 1.2F, time,
						(index, charCenter) -> 0xFF3048, false);
				DropAnimation.drawChars(graphics, font, shown, centerX - fullWidth / 2.0F + split, y, headerScale, true, splitAlpha, 1.2F, time,
						(index, charCenter) -> 0x30E8FF, false);
			}
			DropAnimation.drawChars(graphics, font, shown, centerX - fullWidth / 2.0F, y, headerScale, true, outro, 1.2F, time,
					(index, charCenter) -> tier == DropTier.RNGESUS_INCARNATE
							? FxMath.hsv(time * 0.5F + index * 0.06F, 0.75F, 1.0F)
							: FxMath.mix(accent, 0xFFFFFF, 0.4F * FxMath.pulse(time * 2.0F - index * 0.35F, 2.0F)));
		}

		// Item name: typed out a little later, under the item.
		String item = event.itemName();
		float itemTyped = (afterImpact - 0.5F) * TYPE_SPEED;
		float nameY = centerY + itemSize * 0.95F;
		if (itemTyped > 0.0F && !item.isEmpty()) {
			String shown = item.substring(0, Math.min(item.length(), (int) itemTyped));
			float nameScale = Math.min(2.0F, (width - 20.0F) / Math.max(1.0F, DropAnimation.textWidth(font, item, false)));
			float fullWidth = DropAnimation.textWidth(font, item, false) * nameScale;
			int itemColor = event.itemColor();
			DropAnimation.drawChars(graphics, font, shown, centerX - fullWidth / 2.0F, nameY, nameScale, false, outro, 0.0F, time,
					(index, charCenter) -> DropAnimation.shine(itemColor, charCenter, time, fullWidth / nameScale));
			nameY += font.lineHeight * nameScale + 4.0F;
		}

		// Category and bonus fade in once the name is complete.
		float subVisible = FxMath.clamp01((itemTyped - item.length()) / 12.0F) * outro;
		if (subVisible > 0.02F) {
			String categoryName = Component.translatable(event.category().translationKey()).getString();
			String sub = event.bonus().isEmpty() ? categoryName : categoryName + "  •  " + event.bonus();
			graphics.text(font, sub, Math.round(centerX - font.width(sub) / 2.0F), Math.round(nameY), FxMath.argb(subVisible, 0xD0D0DA), true);
		}

		// Tier and drop number inside the bottom bar.
		footerVisible = subVisible;
		if (subVisible > 0.02F && !film) {
			String footer = Component.translatable("rngdropfx.hud.footer", tierName, dropNumber).getString();
			int footerY = barHeight > font.lineHeight + 4 ? height - barHeight / 2 - font.lineHeight / 2 : height - font.lineHeight - 6;
			int footerColor = FxMath.mix(tier == DropTier.RNGESUS_INCARNATE ? accent : tier.color(), 0xFFFFFF, 0.25F);
			// What it is worth, in coin gold beside the tier in the bottom bar.
			PriceTag.Line price = PriceTag.line(event);
			String gap = "   ·   ";
			int total = font.width(footer) + (price == null ? 0 : font.width(gap) + font.width(price.text()));
			int x = Math.round(centerX - total / 2.0F);
			graphics.text(font, footer, x, footerY, FxMath.argb(subVisible, footerColor), true);
			if (price != null) {
				x += font.width(footer);
				graphics.text(font, gap, x, footerY, FxMath.argb(subVisible * 0.6F, 0xD0D0DA), true);
				x += font.width(gap);
				graphics.text(font, price.text(), x, footerY, FxMath.argb(subVisible * (price.known() ? 1.0F : 0.7F), price.color()), true);
			}
		}
	}
}
