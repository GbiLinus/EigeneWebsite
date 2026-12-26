package dev.rngdropfx.fx;

import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * How the films of the {@link CinemaStage} end: the drop lights up like a welder's torch, throws sparks and settles
 * before a set that has gone out of focus, and its name comes up in the widely set letters of a film's titles.
 *
 * <p>Everything is a function of the film's time and in stage units.
 */
final class FilmDrop {
	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;

	private final DropEvent event;
	private final int dropNumber;
	private final ItemStack fallback;
	private final Font font;
	private final float t;
	private final boolean great;
	private final int light;
	private final String place;
	private final int placeColor;
	/** Seconds since the drop came up. */
	private final float since;
	private final float visible;

	/**
	 * @param delay      seconds from the reveal's start until it appears
	 * @param light      the colour of the light around a drop that has none of its own
	 * @param place      where it came from, as it stands in the titles
	 * @param placeColor its colour there after a great drop
	 */
	FilmDrop(DropEvent event, int dropNumber, ItemStack fallback, Font font, SceneClock clock, float t, boolean great, float delay, int light, String place,
			int placeColor) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.fallback = fallback;
		this.font = font;
		this.t = t;
		this.great = great;
		this.light = light;
		this.place = place;
		this.placeColor = placeColor;
		this.since = clock.sinceReveal(t) - delay;
		this.visible = clock.revealVisibility(t);
	}

	/** The height at which it hangs. */
	float y() {
		float bob = since >= TotemReveal.FLIGHT ? (float) Math.sin(t * 2.2F) * 1.3F : 0.0F;
		return (great ? 70.0F : 67.0F) + bob;
	}

	int color() {
		return event.itemColor() == 0 ? light : FxMath.mix(event.itemColor(), 0xFFFFFF, 0.15F);
	}

	/** What shines of it: the source of the beams in the air. */
	void shine(GuiGraphicsExtractor graphics) {
		int color = color();
		float y = y();
		Shapes.light(graphics, 160.0F, y, great ? 48.0F : 38.0F, FxMath.argb(visible, color));
		Shapes.light(graphics, 160.0F, y, great ? 34.0F : 26.0F, FxMath.argb(visible, FxMath.mix(color, 0xFFFFFF, 0.6F)));
		if (RngConfig.get().lightRays) {
			// Two fans of beams that turn against each other: where they meet, a beam flares up.
			float far = great ? 150.0F : 100.0F;
			Shapes.rays(graphics, 160.0F, y, far, t * 0.10F, FxMath.argb(0.75F * visible, color));
			Shapes.rays(graphics, 160.0F, y, far * 0.8F, 1.3F - t * 0.07F, FxMath.argb(0.75F * visible, FxMath.mix(color, 0xFFFFFF, 0.4F)));
		}
	}

	/** The set darkens behind it, its light and its sparks. */
	void behind(GuiGraphicsExtractor graphics, boolean plain) {
		float seen = visible * FxMath.clamp01(since / 0.35F);
		int color = color();
		// Far beyond the stage: on a wide screen more is seen beside it.
		Paint.fill(graphics, -200, -200, (int) W + 200, (int) H + 200, FxMath.argb(0.28F * seen, 0x0A0616));
		Shapes.light(graphics, 160.0F, y(), 96.0F, FxMath.argb(0.30F * seen, color));
		Shapes.light(graphics, 160.0F, y(), 40.0F, FxMath.argb(0.38F * seen, FxMath.mix(color, 0xFFFFFF, 0.4F)));
		ignition(graphics);
		if (plain && RngConfig.get().lightRays) {
			Shapes.rays(graphics, 160.0F, y(), 130.0F, t * 0.12F, FxMath.argb(0.30F * seen, color));
		}
	}

	/** Sparks that the drop throws off when it lights up, as from a welder's torch. */
	void ignition(GuiGraphicsExtractor graphics) {
		if (since < 0.0F || since > 1.6F) {
			return;
		}
		int color = color();
		int count = !RngConfig.get().confetti ? 0 : great ? 150 : 80;
		for (int i = 0; i < count; i++) {
			float own = 0.45F + 1.1F * Shapes.hash(i * 7 + 9000);
			if (since >= own) {
				continue;
			}
			double angle = Math.PI * 2.0 * Shapes.hash(i * 7 + 9001);
			float force = (great ? 520.0F : 420.0F) * (0.2F + 0.8F * Shapes.hash(i * 7 + 9002));
			float vx = (float) Math.cos(angle) * force;
			float vy = (float) Math.sin(angle) * force * 0.8F - 35.0F;
			float x = spark(vx, 0.0F, since);
			float y = spark(vy, 70.0F, since);
			float before = Math.max(0.0F, since - 0.03F);
			float heat = 1.0F - since / own;
			int tint = FxMath.mix(color, 0xFFFFFF, FxMath.clamp01(heat * 1.5F - 0.5F));
			Sprites.bar(graphics, 160.0F + spark(vx, 0.0F, before), y() + spark(vy, 70.0F, before), 160.0F + x, y() + y, 0.35F + 0.75F * heat,
					FxMath.argb(FxMath.clamp01(heat * 1.8F), tint));
			Shapes.light(graphics, 160.0F + x, y() + y, 2.0F * heat, FxMath.argb(0.8F * heat, tint));
		}
	}

	/** Where a spark is after a while: slowed by the air, pulled down by its weight. */
	private static float spark(float speed, float weight, float since) {
		return speed * (1.0F - (float) Math.exp(-3.0F * since)) / 3.0F + weight * since * since;
	}

	void draw(GuiGraphicsExtractor graphics) {
		TotemReveal.draw(graphics, SceneReveal.imageName(event), fallback, 160.0F, y(), great ? 50.0F : 38.0F, since, TotemReveal.FLIGHT, visible, false);
	}

	/** Its name, where it came from, what it is worth and which one it is. */
	void titles(GuiGraphicsExtractor graphics) {
		float shown = since - TotemReveal.TEXT;
		if (shown < 0.0F) {
			return;
		}
		int color = event.itemColor() == 0 ? 0xFFFFFF : event.itemColor();
		float bright = (0.3F * (color >> 16 & 255) + 0.59F * (color >> 8 & 255) + 0.11F * (color & 255)) / 255.0F;
		color = FxMath.mix(color, 0xFFFFFF, 0.5F * FxMath.clamp01((0.5F - bright) / 0.4F));
		String tier = Component.translatable(event.tier().translationKey()).getString();
		float y = great ? 104.0F : 98.0F;
		if (great) {
			String headline = event.headline().isEmpty() ? tier.toUpperCase(Locale.ROOT) + "!" : event.headline();
			credit(graphics, font, headline, 160.0F, y, 0.8F, 2.5F, shown, event.tier().color(), visible);
			y += 10.0F;
		}
		credit(graphics, font, event.itemName(), 160.0F, y, great ? 1.9F : 1.6F, 1.0F, shown - (great ? 0.12F : 0.0F), color, visible);
		y += great ? 20.0F : 17.0F;
		float line = 90.0F * FxMath.easeOutCubic(FxMath.clamp01((shown - 0.2F) / 0.6F));
		Paint.fillAcross(graphics, 160.0F - line, y, 160.0F, y + 0.5F, FxMath.argb(0.0F, color), FxMath.argb(0.8F * visible, color));
		Paint.fillAcross(graphics, 160.0F, y, 160.0F + line, y + 0.5F, FxMath.argb(0.8F * visible, color), FxMath.argb(0.0F, color));
		String from = great ? place : tier.toUpperCase(Locale.ROOT) + "  ·  " + place;
		credit(graphics, font, from, 160.0F, y + 4.0F, 0.6F, 2.0F, shown - 0.35F, great ? placeColor : event.tier().color(), 0.95F * visible);
		PriceTag.draw(graphics, font, event, 160.0F, y + 13.0F, 0.75F, visible * FxMath.clamp01((shown - 0.6F) / 0.4F), 0.0F, W);
		SceneReveal.fitted(graphics, font, footer(event, dropNumber), 160.0F, y + 22.5F, 0.5F, FxMath.argb(0.7F * visible * FxMath.clamp01((shown - 0.75F) / 0.4F), 0xD4CCE4),
				false);
	}

	/** How rare it is, which one it is, and the Magic Find. */
	static String footer(DropEvent event, int dropNumber) {
		String footer = Component.translatable("rngdropfx.hud.footer", Component.translatable(event.tier().translationKey()).getString(), dropNumber).getString();
		return event.bonus().isEmpty() ? footer : footer + "  ·  " + event.bonus();
	}

	/** The colour of a letter by its place in the line, 0 for the first and 1 for the last. */
	interface Letters {
		int color(float place);
	}

	/**
	 * A line of a film's titles: widely set letters that fade in one after the other and drift apart a little.
	 *
	 * @param wide units between two letters, in the line's own scale
	 */
	static void credit(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, float wide, float since, int color,
			float alpha) {
		credit(graphics, font, text, x, y, scale, wide, since, place -> color, -1, alpha);
	}

	/** @param shadow the colour behind the letters, or -1 for the game's: a dark tone of their own, which is olive for gold */
	static void credit(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float scale, float wide, float since, Letters colors,
			int shadow, float alpha) {
		if (since < 0.0F || alpha <= 0.02F || text.isEmpty()) {
			return;
		}
		int[] letters = text.codePoints().toArray();
		float space = wide * (0.72F + 0.28F * FxMath.easeOutCubic(FxMath.clamp01(since / 1.6F)));
		float width = 0.0F;
		for (int letter : letters) {
			width += font.width(Character.toString(letter)) + space;
		}
		width -= space;
		float fit = Math.min(scale, 296.0F / Math.max(1.0F, width));
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(fit, fit);
		float at = -width / 2.0F;
		for (int i = 0; i < letters.length; i++) {
			String letter = Character.toString(letters[i]);
			float seen = FxMath.clamp01((since - 0.35F * i / letters.length) / 0.22F);
			if (seen > 0.02F) {
				int color = colors.color(letters.length < 2 ? 0.5F : i / (letters.length - 1.0F));
				graphics.pose().pushMatrix();
				graphics.pose().translate(at, 0.0F);
				if (shadow >= 0) {
					graphics.text(font, letter, 1, 1, FxMath.argb(0.9F * alpha * seen, shadow), false);
				}
				graphics.text(font, letter, 0, 0, FxMath.argb(alpha * seen, FxMath.mix(0xFFFFFF, color, FxMath.clamp01(since * 2.5F - 0.5F))), shadow < 0);
				graphics.pose().popMatrix();
			}
			at += font.width(letter) + space;
		}
		graphics.pose().popMatrix();
	}

	/** Glowing ash in the air: tiny where it is sharp, big pale discs right in front of the lens. */
	static void embers(GuiGraphicsExtractor graphics, int[] colors, float t, int count, float alpha) {
		for (int i = 0; i < count; i++) {
			float near = Shapes.hash(i * 5 + 5);
			float run = Shapes.hash(i * 5 + 1) + t * (0.03F + 0.09F * near);
			float u = run - (float) Math.floor(run);
			float x = W * (1.1F - 1.2F * u);
			float y = H * Shapes.hash(i * 5 + 3) - 14.0F * u + 5.0F * (float) Math.sin(t * 1.3F + i);
			float fade = alpha * (float) Math.sin(Math.PI * u) * (0.75F + 0.25F * (float) Math.sin(t * 7.0F + i * 2.0F));
			int color = colors[i % colors.length];
			if (near > 0.86F) {
				Shapes.disc(graphics, x, y, 3.0F + 14.0F * (near - 0.86F) * 7.0F * 0.5F, FxMath.argb(0.085F * fade, color));
			} else {
				Shapes.light(graphics, x, y, 0.7F + 1.3F * near, FxMath.argb(fade, 0xFFFFFF));
				Shapes.light(graphics, x, y, 2.2F + 3.0F * near, FxMath.argb(0.6F * fade, color));
			}
		}
	}
}
