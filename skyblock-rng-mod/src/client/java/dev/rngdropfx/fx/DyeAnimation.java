package dev.rngdropfx.fx;

import java.util.Locale;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.DyeLook;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.Dyes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * The animation of a dye drop. The stage darkens and a light in the tier's colour gathers in the middle,
 * so you know how rare it is before you know what it is. Then a drop of paint falls and bursts into a
 * splash of the dye's colour, and the dye rises out of it: by default its own SkyBlock head, turning in a
 * halo of its colour with paint orbiting it and dripping from it into the splash; or, as an option, a glass
 * flask full of its paint, sloshing. A colour card with its name, hex code and rarity slides in beside it.
 * The name is written in the dye's own colours; animated dyes run through all of theirs.
 *
 * <p>The sound's hit lands on the splash.
 */
final class DyeAnimation implements HudAnimation {
	/** Seconds until the paint hits. */
	static final float IMPACT = 0.7F;
	private static final float DROP_START = 0.38F;
	private static final float RISE = 0.55F;
	private static final float CARD_IN = 1.25F;
	private static final float OUTRO = 0.6F;
	private static final float FLASK_X = 118.0F;
	private static final float FLASK_Y = 78.0F;
	private static final float FLASK_SIZE = 74.0F;
	private static final float SPLASH_Y = 100.0F;
	private static final float CARD_X = 210.0F;
	private static final float CARD_Y = 30.0F;
	private static final float CARD_WIDTH = 70.0F;

	private final DropEvent event;
	private final Dyes.Dye dye;
	private final int dropNumber;
	private final long startNanos;
	private final boolean fullscreen;
	/** How the dye itself is drawn: its head (the default) or its flask. */
	private final DyeLook look;
	private final int seed;
	private float durationSeconds;
	private boolean hurried;
	private int ticks;

	DyeAnimation(DropEvent event, Dyes.Dye dye, int dropNumber, float durationMultiplier) {
		this.event = event;
		this.dye = dye;
		this.dropNumber = dropNumber;
		this.startNanos = System.nanoTime();
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.DYE);
		this.look = RngConfig.get().dyeLookValue();
		// Asks for the head's skin now, so it is there when the dye rises.
		dev.rngdropfx.items.ItemImages.cube(event.itemName());
		this.seed = event.itemName().hashCode() & 0xFFFF;
		this.durationSeconds = Math.max(5.5F, event.tier().baseDurationMs() / 1000.0F) * Math.max(0.6F, durationMultiplier);
	}

	private float elapsed() {
		return (System.nanoTime() - startNanos) / 1.0E9F;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.DYE;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		if (!RngConfig.get().sounds) {
			return;
		}
		int impact = Math.round(IMPACT * 20.0F);
		sounds.playFor(event.tier(), event.category().sound(), impact);
		// The paint: it splats, the flask fills, a few drips, the card is laid down.
		sounds.schedule(impact, SoundEvents.SLIME_SQUISH, 0.8F, 0.8F);
		sounds.schedule(impact, SoundEvents.DYE_USE, 1.0F, 0.8F);
		sounds.schedule(impact, SoundEvents.GENERIC_SPLASH, 1.5F, 0.35F);
		sounds.schedule(impact + 3, SoundEvents.BOTTLE_FILL, 1.2F, 0.7F);
		sounds.schedule(Math.round(CARD_IN * 20.0F), SoundEvents.BOOK_PAGE_TURN, 1.1F, 0.8F);
		sounds.schedule(Math.round(CARD_IN * 20.0F) + 8, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.6F);
		sounds.schedule(impact + 22, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 1.4F, 0.4F);
		sounds.schedule(impact + 37, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 1.6F, 0.35F);
	}

	@Override
	public void tick(Minecraft minecraft) {
		if (!fullscreen) {
			WorldEffects.tick(minecraft, event, ticks);
		}
		ticks++;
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
	public void hurry() {
		if (hurried) {
			return;
		}
		hurried = true;
		durationSeconds = Math.min(durationSeconds, Math.max(elapsed() + 1.0F, CARD_IN + 1.6F));
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float time = elapsed();
		if (time >= durationSeconds) {
			return;
		}
		draw(graphics, font, time, durationSeconds);
	}

	/** Draws the animation at {@code time} seconds of {@code duration}. */
	void draw(GuiGraphicsExtractor graphics, Font font, float time, float duration) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		DropTier tier = event.tier();
		float cover = Math.min(FxMath.clamp01(time / 0.3F), FxMath.clamp01((duration - time) / OUTRO));
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		int paint = dye.colorAt(time);
		frame.drawBackdrop(graphics, 0.88F * cover, paint);
		frame.push(graphics);
		frame.clip(graphics);

		// A short jolt when the paint hits.
		float since = time - IMPACT;
		if (since >= 0.0F && since < 0.35F) {
			float amount = (1.0F - since / 0.35F) * (tier.level() >= 4 ? 3.0F : 2.0F);
			graphics.pose().translate((float) Math.sin(time * 90.0F) * amount, (float) Math.cos(time * 71.0F) * amount);
		}

		drawBackground(graphics, time, cover, paint);
		if (since < 0.0F) {
			drawGathering(graphics, time, cover, tier);
		} else {
			drawReveal(graphics, font, time, since, cover, paint);
		}
		// The flash of the splash, in the dye's colour.
		if (since >= 0.0F && since < 0.4F) {
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
					FxMath.argb(0.32F * (1.0F - since / 0.4F) * cover, DyeArt.shade(paint, 0.4F)));
		}
		frame.unclip(graphics);
		frame.pop(graphics);
	}

	/** A dark stage lit from the middle in the dye's colour, once it is there. */
	private void drawBackground(GuiGraphicsExtractor graphics, float time, float cover, int paint) {
		float lit = FxMath.clamp01((time - IMPACT) / 0.5F);
		graphics.fillGradient(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.5F * cover, 0x07070D),
				FxMath.argb(0.5F * cover, FxMath.mix(0x07070D, paint, 0.18F * lit)));
		if (lit > 0.0F) {
			Shapes.softDisc(graphics, FLASK_X, FLASK_Y, 120.0F, FxMath.argb(0.08F * lit * cover, paint), 3);
			Shapes.softDisc(graphics, FLASK_X, FLASK_Y, 70.0F, FxMath.argb(0.08F * lit * cover, paint), 2);
		}
	}

	/** Before the drop: a light in the tier's colour gathers and pulses, sparks are drawn into it; then the paint falls. */
	private void drawGathering(GuiGraphicsExtractor graphics, float time, float cover, DropTier tier) {
		int tierColor = tier.color();
		float charge = FxMath.clamp01(time / IMPACT);
		float pulse = 0.7F + 0.3F * FxMath.pulse(time, 9.0F);
		Shapes.softDisc(graphics, FLASK_X, SPLASH_Y, 6.0F + 30.0F * charge, FxMath.argb(0.12F * cover * pulse, tierColor), 2);
		Shapes.disc(graphics, FLASK_X, SPLASH_Y, 2.0F + 5.0F * charge * pulse, FxMath.argb(0.8F * cover, FxMath.mix(tierColor, 0xFFFFFF, 0.5F)));
		for (int i = 0; i < 14; i++) {
			float angle = (float) (Math.PI * 2.0 * Shapes.hash(seed + i * 3));
			float phase = (time * 1.6F + Shapes.hash(seed + i * 3 + 1)) % 1.0F;
			float distance = 70.0F * (1.0F - phase);
			float x = FLASK_X + (float) Math.cos(angle) * distance;
			float y = SPLASH_Y + (float) Math.sin(angle) * distance * 0.7F;
			float tailX = FLASK_X + (float) Math.cos(angle) * (distance + 8.0F);
			float tailY = SPLASH_Y + (float) Math.sin(angle) * (distance + 8.0F) * 0.7F;
			Sprites.bar(graphics, tailX, tailY, x, y, 1.0F, FxMath.argb(0.7F * cover * phase, tierColor));
		}
		if (time >= DROP_START) {
			float fall = FxMath.clamp01((time - DROP_START) / (IMPACT - DROP_START));
			float y = -10.0F + (SPLASH_Y + 10.0F) * fall * fall;
			DyeArt.fallingDrop(graphics, dye, FLASK_X, y, 4.5F, fall, time, cover);
		}
	}

	/** From the splash on: the splash, rays, the flask rising, the card, the name and the lines under it. */
	private void drawReveal(GuiGraphicsExtractor graphics, Font font, float time, float since, float cover, int paint) {
		DyeArt.splash(graphics, dye, FLASK_X, SPLASH_Y, 46.0F, since, time, cover, seed);
		float rise = FxMath.clamp01((since - 0.05F) / RISE);
		if (rise > 0.0F) {
			float pop = FxMath.easeOutBack(rise);
			float flaskY = SPLASH_Y + 8.0F + (FLASK_Y - SPLASH_Y - 8.0F) * pop;
			float size = FLASK_SIZE * (0.25F + 0.75F * pop);
			DropAnimation.drawRays(graphics, FLASK_X, flaskY, time, cover * rise, Math.max(3, event.tier().level()), 0.55F, paint);
			float settle = (float) Math.exp(-since * 1.6F);
			float wobble = (float) Math.sin(since * 9.0F) * 0.22F * settle;
			float bob = (float) Math.sin(time * 2.1F) * 1.5F * (1.0F - settle);
			if (look == DyeLook.FLASK) {
				graphics.pose().pushMatrix();
				graphics.pose().translate(FLASK_X, flaskY + bob);
				graphics.pose().rotate(wobble);
				DyeArt.flask(graphics, dye, 0.0F, 0.0F, size, time, cover, Math.min(1.0F, settle * 1.4F));
				graphics.pose().popMatrix();
			} else {
				// Its own head, a little smaller than the flask, dripping into the splash.
				float head = size * 0.6F;
				DyeArt.head(graphics, dye, event.itemName(), event.category().icon(), FLASK_X, flaskY + bob, head, time, cover, settle,
						SPLASH_Y - flaskY - bob, true);
			}
			drawSparkles(graphics, time, cover * rise, paint);
		}

		// The colour card slides in from the right and lands a little tilted.
		float cardTime = time - CARD_IN;
		if (cardTime > 0.0F) {
			float slide = FxMath.easeOutCubic(FxMath.clamp01(cardTime / 0.5F));
			float x = CARD_X + (SceneFrame.WIDTH + 20.0F - CARD_X) * (1.0F - slide);
			float tilt = 0.06F + 0.4F * (1.0F - slide);
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + CARD_WIDTH / 2.0F, CARD_Y + CARD_WIDTH * 0.67F);
			graphics.pose().rotate(tilt);
			graphics.pose().translate(-CARD_WIDTH / 2.0F, -CARD_WIDTH * 0.67F);
			DyeArt.card(graphics, font, dye, 0.0F, 0.0F, CARD_WIDTH, time, cover, FxMath.clamp01((cardTime - 0.55F) / 0.8F));
			graphics.pose().popMatrix();
		}

		drawText(graphics, font, time, since, cover);
	}

	/** Small four-point stars in the dye's colour around the flask. */
	private void drawSparkles(GuiGraphicsExtractor graphics, float time, float alpha, int paint) {
		for (int i = 0; i < 12; i++) {
			float angle = (float) (Math.PI * 2.0 * Shapes.hash(seed + 500 + i)) + time * 0.25F;
			float distance = 34.0F + 22.0F * Shapes.hash(seed + 520 + i);
			float x = FLASK_X + (float) Math.cos(angle) * distance;
			float y = FLASK_Y + (float) Math.sin(angle) * distance * 0.75F;
			float twinkle = FxMath.pulse(time + Shapes.hash(seed + 540 + i) * 3.0F, 4.0F);
			float arm = 1.0F + 2.5F * twinkle;
			int color = FxMath.argb(alpha * (0.3F + 0.7F * twinkle), i % 3 == 0 ? 0xFFFFFF : DyeArt.shade(paint, 0.35F));
			Sprites.bar(graphics, x - arm, y, x + arm, y, 0.8F, color);
			Sprites.bar(graphics, x, y - arm, x, y + arm, 0.8F, color);
		}
	}

	/** The headline, the dye's name in its colours, where it came from, its price and the drop number. */
	private void drawText(GuiGraphicsExtractor graphics, Font font, float time, float since, float cover) {
		DropTier tier = event.tier();
		float headAlpha = cover * FxMath.clamp01((since - 0.15F) / 0.3F);
		String tierName = Component.translatable(tier.translationKey()).getString();
		String headline = "✦ " + (event.headline().isEmpty() ? tierName.toUpperCase(Locale.ROOT) + "!" : event.headline()) + " ✦";
		float headScale = 1.25F;
		float headWidth = DropAnimation.textWidth(font, headline, true) * headScale;
		int tierColor = tier.color();
		DropAnimation.drawChars(graphics, font, headline, SceneFrame.WIDTH / 2.0F - headWidth / 2.0F, 8.0F, headScale, true, headAlpha, 0.0F, time,
				(index, center) -> DropAnimation.shine(tierColor, center, time, headWidth / headScale));

		float nameIn = FxMath.clamp01((since - 0.35F) / 0.35F);
		if (nameIn <= 0.0F) {
			return;
		}
		String name = event.itemName();
		float nameScale = 2.0F * (0.85F + 0.15F * FxMath.easeOutBack(nameIn));
		float maxWidth = SceneFrame.WIDTH - 20.0F;
		float nameWidth = DropAnimation.textWidth(font, name, true) * nameScale;
		if (nameWidth > maxWidth) {
			nameScale *= maxWidth / nameWidth;
			nameWidth = maxWidth;
		}
		float nameY = 128.0F;
		// A dark band behind the text so it reads over the splash.
		graphics.fillGradient(0, Math.round(nameY - 6.0F), Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
				FxMath.argb(0.0F, 0x000000), FxMath.argb(0.55F * cover * nameIn, 0x000000));
		DropAnimation.drawChars(graphics, font, name, SceneFrame.WIDTH / 2.0F - nameWidth / 2.0F, nameY, nameScale, true, cover * nameIn, 0.6F, time,
				DyeArt.nameColors(dye, time));

		float lineAlpha = cover * FxMath.clamp01((since - 0.7F) / 0.35F);
		if (lineAlpha <= 0.02F) {
			return;
		}
		float y = nameY + 9.0F * nameScale + 4.0F;
		String categoryName = Component.translatable(event.category().translationKey()).getString();
		String sub = event.bonus().isEmpty() ? categoryName : categoryName + "  •  " + event.bonus();
		centered(graphics, font, sub, y, 0.9F, FxMath.argb(lineAlpha, 0xD8DAE4));
		y += 10.0F;
		PriceTag.Line price = PriceTag.line(event);
		if (price != null) {
			PriceTag.draw(graphics, price, font, SceneFrame.WIDTH / 2.0F, y, 0.85F, lineAlpha, 10.0F, SceneFrame.WIDTH - 10.0F);
			y += 9.0F;
		}
		String footer = Component.translatable("rngdropfx.hud.footer", tierName, dropNumber).getString();
		centered(graphics, font, footer, Math.min(y, SceneFrame.HEIGHT - 9.0F), 0.75F, FxMath.argb(lineAlpha * 0.9F, FxMath.mix(tierColor, 0xFFFFFF, 0.3F)));
	}

	private static void centered(GuiGraphicsExtractor graphics, Font font, String text, float y, float scale, int argb) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(SceneFrame.WIDTH / 2.0F - font.width(text) * scale / 2.0F, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, argb, true);
		graphics.pose().popMatrix();
	}
}
