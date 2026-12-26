package dev.rngdropfx.fx;

import java.util.Locale;
import java.util.Random;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * One running drop animation: screen flash, edge glow, rotating light rays,
 * a banner that pops in with the headline, the item and its category, sparkles,
 * a running light on the border, a timer bar and confetti.
 *
 * <p>Everything is computed from real time, so it runs smoothly at any frame rate.
 */
final class DropAnimation implements HudAnimation {
	private static final float INTRO_SECONDS = 0.45F;
	private static final float OUTRO_SECONDS = 0.6F;

	private final DropEvent event;
	private final int dropNumber;
	private final long startNanos;
	private final long seed;
	/** Plays big in the middle of a dark stage instead of over the world. */
	private final boolean fullscreen;
	private float durationSeconds;
	/**
	 * Seconds of build-up before the banner pops: a light in the tier's colour gathers while the sound
	 * rises, so its hit lands on the pop. None for the classic sound and the smallest tier.
	 */
	private final float charge;
	private boolean activated;
	private boolean hurried;
	private boolean burstSpawned;
	private int ticks;
	private long lastRenderNanos;
	private float rainBudget;

	DropAnimation(DropEvent event, int dropNumber, float durationMultiplier) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.startNanos = SceneTime.nanos();
		this.seed = startNanos ^ event.itemName().hashCode();
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.BANNER);
		this.durationSeconds = event.tier().baseDurationMs() / 1000.0F * durationMultiplier;
		this.charge = Math.min(1.0F, SoundScheduler.hitTicks(event.tier()) / 20.0F);
	}

	DropEvent event() {
		return event;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.BANNER;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		RngConfig config = RngConfig.get();
		if (config.sounds) {
			sounds.playFor(event);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		// The totem of the item goes off when the banner pops.
		RngConfig config = RngConfig.get();
		if (!activated && elapsed() >= 0.0F) {
			activated = true;
			if (config.totemAnimation && event.tier().atLeast(config.totemMinTierValue()) && minecraft.player != null) {
				minecraft.gameRenderer.displayItemActivation(ItemImages.bestStack(event.itemName(), event.category().icon().copy()));
			}
		}
		WorldEffects.tick(minecraft, event, ticks);
		ticks++;
	}

	/** Seconds since the banner popped; negative during the build-up. */
	private float elapsed() {
		return (SceneTime.nanos() - startNanos) / 1.0E9F - charge;
	}

	@Override
	public boolean isFinished() {
		return elapsed() >= durationSeconds;
	}

	/** Another drop is waiting: finish soon, but let the player read this one first. */
	@Override
	public void hurry() {
		if (hurried) {
			return;
		}
		hurried = true;
		float minimum = Math.max(elapsed() + 1.0F, INTRO_SECONDS + 1.2F);
		durationSeconds = Math.min(durationSeconds, minimum);
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float time = elapsed();
		if (time >= durationSeconds) {
			return;
		}
		long now = SceneTime.nanos();
		float dt = lastRenderNanos == 0L ? 0.0F : Math.min((now - lastRenderNanos) / 1.0E9F, 0.05F);
		lastRenderNanos = now;

		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		DropTier tier = event.tier();
		int tierLevel = tier.level();
		boolean rainbow = tier == DropTier.RNGESUS_INCARNATE;
		int accent = rainbow ? FxMath.hsv(time * 0.35F, 0.85F, 1.0F) : tier.color();
		if (time < 0.0F) {
			dev.rngdropfx.hud.HudLayout.Box place = dev.rngdropfx.hud.HudLayout.box(dev.rngdropfx.hud.HudPart.BANNER, Minecraft.getInstance(), width,
					height);
			float scale = fullscreen ? FullscreenStage.fit(width, height, 330.0F, 130.0F, 12.0F) : config.hudScaleValue();
			if (fullscreen) {
				FullscreenStage.draw(graphics, FxMath.clamp01((time + charge) / 0.2F), accent, time + charge);
			}
			drawCharge(graphics, fullscreen ? width / 2.0F : place.centerX(), fullscreen ? height * 0.5F : place.centerY(), scale,
					1.0F + time / Math.max(0.05F, charge), time, accent);
			return;
		}

		float intro = FxMath.clamp01(time / INTRO_SECONDS);
		float outro = FxMath.clamp01((durationSeconds - time) / OUTRO_SECONDS);
		float visible = Math.min(FxMath.clamp01(time / 0.15F), outro);

		// Where the HUD editor put the banner (by default the top middle, moved by the banner height setting).
		dev.rngdropfx.hud.HudLayout.Box place = dev.rngdropfx.hud.HudLayout.box(dev.rngdropfx.hud.HudPart.BANNER, Minecraft.getInstance(), width,
				height);
		float centerX = fullscreen ? width / 2.0F : place.centerX();
		float centerY = fullscreen ? height * 0.5F : place.centerY();
		float baseScale = fullscreen ? FullscreenStage.fit(width, height, 330.0F, 130.0F, 12.0F) : config.hudScaleValue();
		float bannerScale = baseScale * Math.max(0.01F, intro < 1.0F ? FxMath.easeOutBack(intro) : 1.0F);
		if (fullscreen) {
			FullscreenStage.draw(graphics, visible, accent, time);
		}

		if (config.screenFlash && tierLevel >= 3) {
			drawFlash(graphics, width, height, time, tierLevel, rainbow ? 0xFFFFFF : tier.color());
		}
		if (config.edgeGlow && tierLevel >= 2) {
			drawEdgeGlow(graphics, width, height, time, visible, tierLevel, accent);
		}
		if (config.lightRays && tierLevel >= 3) {
			drawRays(graphics, centerX, centerY, time, visible, tierLevel, bannerScale, accent);
		}
		if (charge > 0.0F && time < 0.55F) {
			// The pop sends out a ring.
			float wave = time / 0.55F;
			Shapes.ring(graphics, centerX, centerY, (16.0F + 170.0F * FxMath.easeOutCubic(wave)) * baseScale, 3.0F * (1.0F - wave) + 0.5F,
					FxMath.argb(0.55F * (1.0F - wave), FxMath.mix(accent, 0xFFFFFF, 0.3F)));
		}

		// Shake for the two rarest tiers, fading out after the pop.
		float shakeX = 0.0F;
		float shakeY = 0.0F;
		if (config.screenShake && tierLevel >= 4) {
			float amplitude = (tierLevel == 5 ? 5.0F : 3.0F) * (1.0F - FxMath.clamp01(time / 0.9F));
			shakeX = (float) Math.sin(time * 83.0F) * amplitude;
			shakeY = (float) Math.cos(time * 67.0F) * amplitude;
		}
		float slideUp = (1.0F - outro) * 18.0F;

		if (config.banner) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(centerX + shakeX, centerY + shakeY - slideUp);
			graphics.pose().scale(bannerScale, bannerScale);
			drawBanner(graphics, font, time, visible, accent);
			graphics.pose().popMatrix();
		}

		if (config.confetti) {
			int[] palette = {accent, event.itemColor(), event.category().color(), 0xFFFFFF, 0xFFD700};
			if (!burstSpawned && tierLevel >= 2) {
				burstSpawned = true;
				confetti.burst(centerX, centerY, 30 * tierLevel, palette, 0.8F + 0.15F * tierLevel);
			}
			if (tierLevel >= 4 && time < durationSeconds - 1.5F) {
				rainBudget += dt * (tierLevel == 5 ? 60.0F : 25.0F);
				int count = (int) rainBudget;
				if (count > 0) {
					rainBudget -= count;
					confetti.rain(width, count, palette);
				}
			}
		}
	}

	/**
	 * The build-up before the pop: a light in the tier's colour gathers where the banner will be, sparks are
	 * drawn into it and a thin line grows to the banner's width.
	 *
	 * @param progress 0 at the start of the build-up, 1 at the pop
	 */
	static void drawCharge(GuiGraphicsExtractor graphics, float cx, float cy, float scale, float progress, float time, int color) {
		float p = FxMath.clamp01(progress);
		float pulse = 0.75F + 0.25F * FxMath.pulse(time, 10.0F);
		Shapes.halo(graphics, cx, cy, (10.0F + 46.0F * p) * scale, FxMath.argb(0.13F * p, color));
		Shapes.halo(graphics, cx, cy, (4.0F + 18.0F * p) * scale, FxMath.argb(0.3F * p * pulse, color));
		Shapes.disc(graphics, cx, cy, (1.5F + 4.0F * p * pulse) * scale, FxMath.argb(0.4F + 0.5F * p, FxMath.mix(color, 0xFFFFFF, 0.6F)));
		for (int i = 0; i < 16; i++) {
			float angle = (float) (Math.PI * 2.0 * Shapes.hash(i * 3 + 900));
			float phase = (time * 1.8F + Shapes.hash(i * 3 + 901)) % 1.0F;
			if (phase < 0.0F) {
				phase += 1.0F;
			}
			float distance = 120.0F * scale * (1.0F - phase);
			float x = cx + (float) Math.cos(angle) * distance;
			float y = cy + (float) Math.sin(angle) * distance * 0.55F;
			float tx = cx + (float) Math.cos(angle) * (distance + 12.0F * scale);
			float ty = cy + (float) Math.sin(angle) * (distance + 12.0F * scale) * 0.55F;
			Sprites.bar(graphics, tx, ty, x, y, Math.max(0.6F, scale), FxMath.argb(0.75F * p * phase, color));
		}
		float half = 85.0F * scale * FxMath.easeOutCubic(p);
		Paint.fillGradient(graphics, Math.round(cx - half), Math.round(cy), Math.round(cx + half), Math.round(cy + Math.max(1.0F, scale)),
				FxMath.argb(0.7F * p, FxMath.mix(color, 0xFFFFFF, 0.5F)), FxMath.argb(0.7F * p, FxMath.mix(color, 0xFFFFFF, 0.5F)));
	}

	static void drawFlash(GuiGraphicsExtractor graphics, int width, int height, float time, int tierLevel, int color) {
		float strength = 0.18F + 0.1F * (tierLevel - 3);
		float flash = (1.0F - FxMath.clamp01(time / 0.5F)) * strength;
		if (tierLevel == 5) {
			// Two echo flashes for the rarest tier.
			flash = Math.max(flash, (1.0F - FxMath.clamp01(Math.abs(time - 1.0F) / 0.25F)) * 0.14F);
			flash = Math.max(flash, (1.0F - FxMath.clamp01(Math.abs(time - 2.0F) / 0.25F)) * 0.10F);
		}
		if (flash > 0.004F) {
			Paint.fill(graphics, 0, 0, width, height, FxMath.argb(flash, color));
		}
	}

	/** The glow of a jackpot: it wanders between violet, pink, red and gold and never through green, which looks like a faulty veil. */
	static int festive(float time) {
		return FxMath.hsv(0.95F + 0.17F * (float) Math.sin(time * 1.9F), 0.55F, 1.0F);
	}

	static void drawEdgeGlow(GuiGraphicsExtractor graphics, int width, int height, float time, float visible, int tierLevel, int accent) {
		float glow = visible * (0.10F + 0.06F * tierLevel) * (0.6F + 0.4F * FxMath.pulse(time, 5.0F));
		if (glow <= 0.004F) {
			return;
		}
		int edge = Math.max(12, height / 7);
		int strong = FxMath.argb(glow, accent);
		int clear = FxMath.argb(0.0F, accent);
		Paint.fillGradient(graphics, 0, 0, width, edge, strong, clear);
		Paint.fillGradient(graphics, 0, height - edge, width, height, clear, strong);

		int stripes = 12;
		int stripeWidth = Math.max(1, edge / stripes);
		for (int i = 0; i < stripes; i++) {
			int color = FxMath.argb(glow * (1.0F - (i + 0.5F) / stripes) * 0.6F, accent);
			Paint.fill(graphics, i * stripeWidth, 0, (i + 1) * stripeWidth, height, color);
			Paint.fill(graphics, width - (i + 1) * stripeWidth, 0, width - i * stripeWidth, height, color);
		}
	}

	static void drawRays(GuiGraphicsExtractor graphics, float centerX, float centerY, float time, float visible,
			int tierLevel, float bannerScale, int accent) {
		float alpha = visible * (0.30F + 0.06F * tierLevel) * (0.8F + 0.2F * FxMath.pulse(time, 3.0F));
		if (alpha <= 0.004F) {
			return;
		}
		// Two layers of beams that turn against each other: the wide one in the drop's colour, a white one inside.
		float length = (110.0F + 28.0F * tierLevel) * bannerScale;
		Shapes.rays(graphics, centerX, centerY, length, time * 0.22F, FxMath.argb(alpha, accent));
		Shapes.rays(graphics, centerX, centerY, length * 0.8F, 1.3F - time * 0.16F, FxMath.argb(alpha * 0.6F, FxMath.mix(accent, 0xFFFFFF, 0.6F)));
	}

	private void drawBanner(GuiGraphicsExtractor graphics, Font font, float time, float visible, int accent) {
		if (visible <= 0.01F) {
			return;
		}
		DropTier tier = event.tier();
		int tierLevel = tier.level();
		String tierName = Component.translatable(tier.translationKey()).getString();
		String categoryName = Component.translatable(event.category().translationKey()).getString();

		String headline = event.headline().isEmpty() ? tierName.toUpperCase(Locale.ROOT) + "!" : event.headline();
		String header = "✦ " + headline + " ✦";
		String item = event.itemName();
		String sub = event.bonus().isEmpty() ? categoryName : categoryName + "  •  " + event.bonus();
		String footer = Component.translatable("rngdropfx.hud.footer", tierName, dropNumber).getString();
		PriceTag.Line price = PriceTag.line(event);

		float headerScale = tierLevel >= 3 ? 2.0F : 1.5F;
		float itemScale = tierLevel >= 3 ? 1.5F : 1.25F;
		int lineHeight = font.lineHeight;

		float headerWidth = textWidth(font, header, true) * headerScale;
		float itemTextWidth = textWidth(font, item, false) * itemScale;
		// The drop itself stands on the left, as a solid body as high as the lines beside it.
		float itemRowWidth = itemTextWidth;
		float subWidth = font.width(sub);
		float footerWidth = font.width(footer);
		float priceHeight = price == null ? 0.0F : lineHeight * 0.9F + 3.0F;
		float priceWidth = price == null ? 0.0F : PriceTag.reservedWidth(font) * 0.9F;

		float bodySize = BODY + 4.0F * Math.max(0, tierLevel - 2);
		float column = bodySize + 10.0F;
		float panelWidth = Math.max(180.0F, Math.max(Math.max(headerWidth, itemRowWidth), Math.max(Math.max(subWidth, footerWidth), priceWidth))
				+ 24.0F + column);
		float headerHeight = lineHeight * headerScale;
		float itemRowHeight = lineHeight * itemScale + 2.0F;
		float panelHeight = 8 + headerHeight + 6 + itemRowHeight + 5 + lineHeight + 3 + lineHeight + priceHeight + 6 + 2 + 6;

		int left = Math.round(-panelWidth / 2.0F);
		int top = Math.round(-panelHeight / 2.0F);
		int right = left + Math.round(panelWidth);
		int bottom = top + Math.round(panelHeight);

		// Panel and border. In the menu style the tier colour fills the top, the theme accent draws the chrome.
		boolean themed = Theme.hudThemed();
		int chrome = themed ? Theme.accent() : 0xFFFFFF;
		if (themed) {
			UiDraw.shadow(graphics, left, top, right, bottom, 7, visible);
			UiDraw.roundRect(graphics, left, top, right, bottom, 7, FxMath.argb(0.94F * visible, Theme.PANEL));
			Paint.fillGradient(graphics, left + 1, top + 3, right - 1, top + (bottom - top) / 2, FxMath.argb(0.22F * visible, accent),
					FxMath.argb(0.0F, accent));
			UiDraw.roundBorder(graphics, left, top, right, bottom, 7, FxMath.argb(visible, Theme.LINE_STRONG));
			UiDraw.accentLine(graphics, left + 8, right - 8, top, visible, chrome);
			UiDraw.glowLine(graphics, left + 24, right - 24, bottom - 1, 0.6F * visible, accent);
		} else {
			Paint.fill(graphics, left, top, right, bottom, FxMath.argb(0.78F * visible, 0x0A0A12));
			Paint.fillGradient(graphics, left, top, right, top + (bottom - top) / 2, FxMath.argb(0.28F * visible, accent), FxMath.argb(0.0F, accent));
			int border = FxMath.argb(visible, accent);
			Paint.fill(graphics, left, top, right, top + 1, border);
			Paint.fill(graphics, left, bottom - 1, right, bottom, border);
			Paint.fill(graphics, left, top, left + 1, bottom, border);
			Paint.fill(graphics, right - 1, top, right, bottom, border);
		}
		drawRunningLights(graphics, left, top, right, bottom, time, visible, themed ? FxMath.mix(chrome, 0xFFFFFF, 0.35F) : 0xFFFFFF);
		drawSheen(graphics, left, top, right, bottom, time, visible);
		drawSparkles(graphics, left, top, right, bottom, time, visible, accent, 4 + 2 * tierLevel);

		float y = top + 8;
		// Everything written is centered on the part right of the drop.
		float middle = (left + column + 4.0F + right) / 2.0F;
		drawBody(graphics, left + 6.0F + bodySize / 2.0F, (top + bottom) / 2.0F - 1.0F, bodySize, bottom - 14.0F, time, visible, accent);

		// Headline.
		float headerX = middle - headerWidth / 2.0F;
		float wave = tierLevel >= 4 ? 1.2F : 0.0F;
		drawChars(graphics, font, header, headerX, y, headerScale, true, visible, wave, time,
				(index, charCenter) -> headerColor(index, charCenter, time, accent, headerWidth / headerScale));
		y += headerHeight + 6;

		// Item name.
		float rowX = middle - itemRowWidth / 2.0F;
		float textY = y + (itemRowHeight - lineHeight * itemScale) / 2.0F;
		float textWidthUnscaled = itemTextWidth / itemScale;
		int itemColor = event.itemColor();
		drawChars(graphics, font, item, rowX, textY, itemScale, false, visible, 0.0F, time,
				(index, charCenter) -> shine(itemColor, charCenter, time, textWidthUnscaled));
		y += itemRowHeight + 5;

		// Category and bonus.
		graphics.text(font, sub, Math.round(middle - subWidth / 2.0F), Math.round(y), FxMath.argb(visible, themed ? Theme.TEXT_SUB : 0xC8C8D2), !themed);
		y += lineHeight + 3;

		// Tier and drop counter.
		int footerColor = FxMath.mix(tier == DropTier.RNGESUS_INCARNATE ? accent : tier.color(), themed ? Theme.TEXT_MUTED : 0xFFFFFF,
				themed ? 0.55F : 0.25F);
		graphics.text(font, footer, Math.round(middle - footerWidth / 2.0F), Math.round(y), FxMath.argb(visible * 0.9F, footerColor), !themed);
		y += lineHeight;

		// What it is worth.
		if (price != null) {
			y += 3;
			PriceTag.draw(graphics, price, font, middle, y, 0.9F, visible, left + column, right - 6.0F);
			y += lineHeight * 0.9F;
		}
		y += 6;

		// Timer bar.
		int barLeft = left + 8;
		int barRight = right - 8;
		int barTop = Math.round(y);
		float remaining = FxMath.clamp01(1.0F - elapsed() / durationSeconds);
		if (themed) {
			Paint.fill(graphics, barLeft, barTop, barRight, barTop + 2, FxMath.argb(visible, Theme.LINE));
			Paint.fill(graphics, barLeft, barTop, barLeft + Math.round((barRight - barLeft) * remaining), barTop + 2, FxMath.argb(visible, chrome));
		} else {
			Paint.fill(graphics, barLeft, barTop, barRight, barTop + 2, FxMath.argb(0.25F * visible, 0xFFFFFF));
			Paint.fill(graphics, barLeft, barTop, barLeft + Math.round((barRight - barLeft) * remaining), barTop + 2, FxMath.argb(0.9F * visible, accent));
		}
	}

	/** Size of the drop on the banner for the first tiers; it grows with the rarer ones. */
	private static final float BODY = 42.0F;

	/** The drop on its place in the banner: it lands there like a totem, then turns slowly over a pool of light. */
	private void drawBody(GuiGraphicsExtractor graphics, float cx, float cy, float size, float ground, float time, float visible, int accent) {
		float bob = (float) Math.sin(time * 2.2F) * size * 0.035F;
		float landed = FxMath.clamp01(time / 0.7F);
		Shapes.light(graphics, cx, cy, size * 0.95F, FxMath.argb(0.42F * visible, accent));
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, ground);
		graphics.pose().scale(1.0F, 0.28F);
		Shapes.light(graphics, 0.0F, 0.0F, size * 0.62F, FxMath.argb(0.55F * visible, FxMath.mix(accent, 0xFFFFFF, 0.25F)));
		Shapes.ring(graphics, 0.0F, 0.0F, size * 0.44F, 0.8F, FxMath.argb(0.55F * visible, accent));
		graphics.pose().popMatrix();
		Shapes.shadow(graphics, cx, ground, size * (0.34F - 0.03F * bob / Math.max(1.0F, size * 0.035F)), size * 0.07F, 0.6F * visible);
		// Two quick turns while the banner pops, then on at a walking pace.
		float rest = 1.0F - landed;
		float spin = (float) (Math.PI * 4.0) * (1.0F - rest * rest * rest) + 0.75F * (float) Math.sin(Math.max(0.0F, time - 0.7F) * 1.1F);
		float grown = size * 0.92F * (0.3F + 0.7F * FxMath.easeOutBack(landed));
		TotemReveal.body(graphics, event.itemName(), event.category().icon(), cx, cy + bob, grown, spin, rest * 0.3F * (float) Math.sin(time * 14.0F),
				visible, accent);
		for (int i = 0; i < 4; i++) {
			float twinkle = FxMath.pulse(time * 0.9F + i * 0.7F, 3.0F);
			double angle = Math.PI * 2.0 * Shapes.hash(i * 17 + 40) + time * 0.3F;
			Shapes.spark(graphics, cx + (float) Math.cos(angle) * size * 0.5F, cy + (float) Math.sin(angle) * size * 0.42F, size * 0.30F * twinkle, 0.0F,
					FxMath.argb(visible * twinkle * landed, i % 2 == 0 ? 0xFFFFFF : FxMath.mix(accent, 0xFFFFFF, 0.5F)));
		}
	}

	/** Once the banner has popped, a slanted band of light passes over it from left to right. */
	private static void drawSheen(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, float time, float visible) {
		float u = (time - INTRO_SECONDS * 0.7F) / 0.75F;
		if (u <= 0.0F || u >= 1.0F) {
			return;
		}
		float height = bottom - top;
		float x = left - height + (right - left + 2.0F * height) * FilmRig.smooth(u);
		float strength = 0.22F * visible * (float) Math.sin(Math.PI * u);
		graphics.enableScissor(left + 1, top + 1, right - 1, bottom - 1);
		Sprites.quad(graphics, x, top, x + 16.0F, top, x + 16.0F - height * 0.6F, bottom, x - height * 0.6F, bottom, FxMath.argb(strength, 0xFFFFFF));
		Sprites.quad(graphics, x + 20.0F, top, x + 25.0F, top, x + 25.0F - height * 0.6F, bottom, x + 20.0F - height * 0.6F, bottom,
				FxMath.argb(strength * 0.6F, 0xFFFFFF));
		graphics.disableScissor();
	}

	/** Two bright dots that run around the border of the panel. */
	private static void drawRunningLights(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, float time, float visible,
			int color) {
		int w = right - left;
		int h = bottom - top;
		float perimeter = 2.0F * (w + h);
		for (int k = 0; k < 2; k++) {
			float position = ((time * 0.45F + k * 0.5F) % 1.0F) * perimeter;
			for (int trail = 0; trail < 6; trail++) {
				float p = position - trail * 3.0F;
				if (p < 0) {
					p += perimeter;
				}
				int[] point = perimeterPoint(left, top, w, h, p);
				int argb = FxMath.argb(visible * (1.0F - trail / 6.0F), color);
				Paint.fill(graphics, point[0] - 1, point[1] - 1, point[0] + 1, point[1] + 1, argb);
			}
		}
	}

	private static int[] perimeterPoint(int left, int top, int w, int h, float p) {
		if (p < w) {
			return new int[] {left + Math.round(p), top};
		}
		p -= w;
		if (p < h) {
			return new int[] {left + w, top + Math.round(p)};
		}
		p -= h;
		if (p < w) {
			return new int[] {left + w - Math.round(p), top + h};
		}
		p -= w;
		return new int[] {left, top + h - Math.round(Math.min(p, h))};
	}

	/** Twinkling four-point stars around the panel. */
	private void drawSparkles(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, float time, float visible,
			int accent, int count) {
		Random random = new Random(seed);
		int w = right - left;
		int h = bottom - top;
		for (int i = 0; i < count; i++) {
			int side = random.nextInt(4);
			float along = random.nextFloat();
			float out = 4.0F + random.nextFloat() * 10.0F;
			float phase = random.nextFloat() * 6.28F;
			float x;
			float y;
			switch (side) {
				case 0 -> {
					x = left + along * w;
					y = top - out;
				}
				case 1 -> {
					x = right + out;
					y = top + along * h;
				}
				case 2 -> {
					x = left + along * w;
					y = bottom + out;
				}
				default -> {
					x = left - out;
					y = top + along * h;
				}
			}
			float twinkle = FxMath.pulse(time + phase, 7.0F);
			Shapes.spark(graphics, x, y, 4.0F + twinkle * 8.0F, 0.0F, FxMath.argb(visible * (0.3F + 0.7F * twinkle), i % 3 == 0 ? accent : 0xFFFFFF));
		}
	}

	private int headerColor(int index, float charCenter, float time, int accent, float totalWidth) {
		return switch (event.tier()) {
			case RNGESUS_INCARNATE -> FxMath.hsv(time * 0.5F + index * 0.06F, 0.75F, 1.0F);
			case PRAY_RNGESUS -> FxMath.mix(accent, 0xFFFFFF, 0.45F * FxMath.pulse(time * 2.0F - index * 0.35F, 2.0F));
			default -> shine(accent, charCenter, time, totalWidth);
		};
	}

	/** A white highlight that sweeps over the text from left to right every 1.6 seconds. */
	static int shine(int color, float charCenter, float time, float totalWidth) {
		float sweep = ((time * 0.8F) % 1.6F - 0.3F) * Math.max(totalWidth, 1.0F);
		float strength = 1.0F - FxMath.clamp01(Math.abs(charCenter - sweep) / 10.0F);
		return FxMath.mix(color, 0xFFFFFF, strength * 0.85F);
	}

	@FunctionalInterface
	interface CharColor {
		int at(int index, float charCenter);
	}

	private static Component charComponent(String ch, boolean bold) {
		return bold ? Component.literal(ch).withStyle(ChatFormatting.BOLD) : Component.literal(ch);
	}

	static float textWidth(Font font, String text, boolean bold) {
		int width = 0;
		for (int i = 0; i < text.length(); ) {
			int codePoint = text.codePointAt(i);
			String ch = new String(Character.toChars(codePoint));
			i += Character.charCount(codePoint);
			width += font.width(charComponent(ch, bold));
		}
		return width;
	}

	/** Draws text character by character, so every character can have its own colour and wave offset. */
	static void drawChars(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, boolean bold,
			float alpha, float waveAmplitude, float time, CharColor colors) {
		drawChars(graphics, font, text, x, y, scale, bold, alpha, waveAmplitude, time, colors, true);
	}

	/** Like {@link #drawChars(GuiGraphicsExtractor, Font, String, float, float, float, boolean, float, float, float, CharColor)}, with or without text shadow. */
	static void drawChars(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, boolean bold,
			float alpha, float waveAmplitude, float time, CharColor colors, boolean shadow) {
		if (alpha <= 0.02F || text.isEmpty()) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		int cursor = 0;
		int index = 0;
		for (int i = 0; i < text.length(); ) {
			int codePoint = text.codePointAt(i);
			String ch = new String(Character.toChars(codePoint));
			i += Character.charCount(codePoint);
			Component component = charComponent(ch, bold);
			int charWidth = font.width(component);
			float wave = waveAmplitude == 0.0F ? 0.0F : (float) Math.sin(time * 6.0F + index * 0.55F) * waveAmplitude;
			int rgb = colors.at(index, cursor + charWidth / 2.0F);
			graphics.pose().pushMatrix();
			graphics.pose().translate(cursor, wave);
			graphics.text(font, component, 0, 0, FxMath.argb(alpha, rgb), shadow);
			graphics.pose().popMatrix();
			cursor += charWidth;
			index++;
		}
		graphics.pose().popMatrix();
	}
}
