package dev.rngdropfx.fx;

import java.util.Locale;

import dev.rngdropfx.items.Dyes;
import dev.rngdropfx.ui.Paint;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * How a dye is drawn in the animations: as a round glass flask filled with its colour, which sloshes and
 * bubbles; as a splash of its paint with drops and drips; and as a colour card with its name, its hex
 * code and its rarity. Animated dyes run through their colours in all three.
 *
 * <p>Everything is a pure function of its arguments, in the units of the current pose.
 */
final class DyeArt {
	private static final int COLUMNS = 22;
	private static final int STOPPER = 0x8A5A34;
	private static final int GLASS = 0xE8F4FF;

	private DyeArt() {
	}

	/** The dye's colour at a moment, a little ahead or behind for {@code offset}: animated dyes flow. */
	static int color(Dyes.Dye dye, float time, float offset) {
		return dye.colorAt(time + offset);
	}

	/** A colour lighter (amount > 0, towards white) or darker (amount < 0, towards black). */
	static int shade(int rgb, float amount) {
		return amount >= 0.0F ? FxMath.mix(rgb, 0xFFFFFF, amount) : FxMath.mix(rgb, 0x000000, -amount);
	}

	/** The colour of a rarity as the wiki names it, in SkyBlock's colours. */
	static int rarityColor(String rarity) {
		return switch (rarity.toLowerCase(Locale.ROOT)) {
			case "mythic" -> 0xFF55FF;
			case "epic" -> 0xAA00AA;
			case "rare" -> 0x5555FF;
			default -> 0xFFAA00;
		};
	}

	// ----- The flask -----

	/**
	 * The dye as a round glass flask with a cork, filled with its colour.
	 *
	 * @param cx    the middle of the flask
	 * @param cy    the middle of the flask, from the cork to the bottom
	 * @param size  the flask's height
	 * @param slosh how much the paint sloshes: 1 right after a jolt, 0 at rest
	 */
	static void flask(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float size, float time, float alpha, float slosh) {
		if (alpha <= 0.01F || size <= 1.0F) {
			return;
		}
		float radius = size * 0.34F;
		float bodyY = cy + size * 0.14F;
		float neckHalf = size * 0.105F;
		float neckTop = cy - size * 0.36F;
		float neckBottom = bodyY - radius * 0.8F;
		int paint = color(dye, time, 0.0F);

		// A glow of its colour around it.
		Shapes.halo(graphics, cx, bodyY, radius * 1.9F, FxMath.argb(0.10F * alpha, paint));
		Shapes.halo(graphics, cx, bodyY, radius * 1.35F, FxMath.argb(0.16F * alpha, paint));

		// The glass, dark inside.
		Shapes.disc(graphics, cx, bodyY, radius, FxMath.argb(0.55F * alpha, 0x0B0F1C));
		Sprites.quad(graphics, cx - neckHalf, neckTop, cx + neckHalf, neckTop, cx + neckHalf, neckBottom + 2.0F, cx - neckHalf, neckBottom + 2.0F,
				FxMath.argb(0.55F * alpha, 0x0B0F1C));

		drawPaint(graphics, dye, cx, bodyY, radius * 0.88F, size, time, alpha, slosh);

		// Bubbles that rise through the paint.
		for (int i = 0; i < 5; i++) {
			float period = 1.4F + Shapes.hash(i * 7 + 400) * 1.2F;
			float phase = ((time + Shapes.hash(i * 7 + 401) * period) % period) / period;
			float bx = cx + (Shapes.hash(i * 7 + 402) - 0.5F) * radius * 1.1F + (float) Math.sin(time * 3.0F + i) * radius * 0.05F;
			float by = bodyY + radius * 0.75F - phase * radius * 0.95F;
			float bubble = size * (0.018F + 0.014F * Shapes.hash(i * 7 + 403));
			Shapes.ring(graphics, bx, by, bubble, Math.max(0.5F, bubble * 0.5F), FxMath.argb(0.5F * alpha * (1.0F - phase), 0xFFFFFF));
		}

		// The glass: its rim, the neck's sides, the lip and the cork.
		float line = Math.max(0.75F, size * 0.026F);
		Shapes.ring(graphics, cx, bodyY, radius, line, FxMath.argb(0.8F * alpha, GLASS));
		Sprites.bar(graphics, cx - neckHalf, neckTop, cx - neckHalf, neckBottom + line, line, FxMath.argb(0.8F * alpha, GLASS));
		Sprites.bar(graphics, cx + neckHalf, neckTop, cx + neckHalf, neckBottom + line, line, FxMath.argb(0.8F * alpha, GLASS));
		float lipHalf = size * 0.14F;
		float lipTop = neckTop - size * 0.02F;
		Sprites.quad(graphics, cx - lipHalf, lipTop, cx + lipHalf, lipTop, cx + lipHalf, lipTop + size * 0.055F, cx - lipHalf, lipTop + size * 0.055F,
				FxMath.argb(0.9F * alpha, GLASS));
		float corkHalf = size * 0.085F;
		float corkTop = lipTop - size * 0.1F;
		Sprites.quad(graphics, cx - corkHalf, corkTop, cx + corkHalf, corkTop, cx + corkHalf * 0.92F, lipTop + size * 0.01F,
				cx - corkHalf * 0.92F, lipTop + size * 0.01F, FxMath.argb(alpha, STOPPER));
		Sprites.quad(graphics, cx - corkHalf, corkTop, cx - corkHalf * 0.3F, corkTop, cx - corkHalf * 0.3F, lipTop, cx - corkHalf * 0.92F, lipTop,
				FxMath.argb(0.5F * alpha, shade(STOPPER, 0.35F)));

		// Light on the glass: a bright curve at the top left, a soft one at the bottom right.
		for (int i = 0; i < 7; i++) {
			double angle = Math.toRadians(198.0 + i * 8.0);
			float hx = cx + (float) Math.cos(angle) * radius * 0.74F;
			float hy = bodyY + (float) Math.sin(angle) * radius * 0.74F;
			Shapes.disc(graphics, hx, hy, size * (0.03F - 0.0025F * Math.abs(i - 3)), FxMath.argb(0.6F * alpha, 0xFFFFFF));
		}
		Shapes.disc(graphics, cx - radius * 0.38F, bodyY - radius * 0.5F, size * 0.026F, FxMath.argb(0.9F * alpha, 0xFFFFFF));
		for (int i = 0; i < 6; i++) {
			double angle = Math.toRadians(20.0 + i * 10.0);
			Shapes.disc(graphics, cx + (float) Math.cos(angle) * radius * 0.8F, bodyY + (float) Math.sin(angle) * radius * 0.8F, size * 0.018F,
					FxMath.argb(0.2F * alpha, 0xFFFFFF));
		}
		Sprites.bar(graphics, cx - neckHalf * 0.45F, neckTop + size * 0.04F, cx - neckHalf * 0.45F, neckBottom, Math.max(0.5F, size * 0.02F),
				FxMath.argb(0.45F * alpha, 0xFFFFFF));
	}

	/** The paint in the round body, in columns so its surface can wave; darker towards the bottom. */
	private static void drawPaint(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float inner, float size, float time, float alpha,
			float slosh) {
		float level = cy - inner * 0.22F;
		float amplitude = size * (0.012F + 0.045F * slosh);
		float tilt = 0.18F * slosh * (float) Math.sin(time * 5.0F);
		float step = inner * 2.0F / COLUMNS;
		for (int pass = 0; pass < 3; pass++) {
			for (int i = 0; i < COLUMNS; i++) {
				float x0 = cx - inner + i * step;
				float x1 = x0 + step;
				float top0 = surface(x0, cx, level, amplitude, tilt, time, size);
				float top1 = surface(x1, cx, level, amplitude, tilt, time, size);
				float half0 = (float) Math.sqrt(Math.max(0.0F, inner * inner - (x0 - cx) * (x0 - cx)));
				float half1 = (float) Math.sqrt(Math.max(0.0F, inner * inner - (x1 - cx) * (x1 - cx)));
				float bottom0 = cy + half0;
				float bottom1 = cy + half1;
				top0 = Math.max(top0, cy - half0);
				top1 = Math.max(top1, cy - half1);
				int base = color(dye, time, (x0 - cx) / Math.max(1.0F, size) * 0.9F);
				int argb;
				if (pass == 0) {
					argb = FxMath.argb(alpha, base);
				} else if (pass == 1) {
					// The lower part in shadow.
					float shadowTop = cy + inner * 0.2F;
					top0 = Math.max(top0, shadowTop);
					top1 = Math.max(top1, shadowTop);
					argb = FxMath.argb(0.3F * alpha, 0x000000);
				} else {
					// A bright line along the surface.
					bottom0 = Math.min(bottom0, top0 + Math.max(0.6F, size * 0.03F));
					bottom1 = Math.min(bottom1, top1 + Math.max(0.6F, size * 0.03F));
					argb = FxMath.argb(0.8F * alpha, shade(base, 0.55F));
				}
				if (bottom0 - top0 < 0.05F && bottom1 - top1 < 0.05F) {
					continue;
				}
				Sprites.quad(graphics, x0, top0, x1, top1, x1, Math.max(top1, bottom1), x0, Math.max(top0, bottom0), argb);
			}
		}
	}

	private static float surface(float x, float cx, float level, float amplitude, float tilt, float time, float size) {
		float u = (x - cx) / Math.max(1.0F, size);
		return level + (float) Math.sin(u * 14.0F + time * 4.2F) * amplitude + (float) Math.sin(u * 23.0F - time * 6.1F) * amplitude * 0.4F
				+ (x - cx) * tilt;
	}

	// ----- The head -----

	/**
	 * The dye as its own SkyBlock head: a 3D cube with its skin that turns all the way round and rocks up and
	 * down, so every side shows, the top and the bottom too. Around it a ring of its colour, drops of its paint
	 * on a tilted orbit (behind it on the far side, in front on the near side) and drops that fall from its
	 * bottom. Kept crisp: one soft glow behind it, everything else with hard edges. Without its skin yet, its
	 * flat picture.
	 *
	 * @param size   the cube's size, as in {@link TotemReveal#drawCube}
	 * @param dripTo how far below the middle the drips fall before they vanish; with {@code ripples} they land
	 *               there and send out rings
	 * @param settle 0 at rest; up to 1 right after it arrived, when it rocks more
	 */
	static void head(GuiGraphicsExtractor graphics, Dyes.Dye dye, String itemName, net.minecraft.world.item.ItemStack fallback, float cx, float cy,
			float size, float time, float alpha, float settle, float dripTo, boolean ripples) {
		// One whole turn every five and a half seconds; it rocks from seen from above to seen from below.
		float spin = time * 1.15F;
		float pitch = 0.42F * (float) Math.cos(time * 0.75F) + settle * 0.25F * (float) Math.sin(time * 8.0F);
		float tilt = (float) Math.sin(time * 1.3F) * 0.07F + settle * (float) Math.sin(time * 9.0F) * 0.12F;
		headAt(graphics, dye, itemName, fallback, cx, cy, size, time, alpha, spin, pitch, tilt, dripTo, ripples, true);
	}

	/**
	 * The head as in {@link #head}, turned as given.
	 *
	 * @param spin     how far it has turned around its upright axis, in radians
	 * @param pitch    how far the camera looks down onto it (negative: up from below), in radians
	 * @param extras   false while it flies in: no orbit, drips or ring
	 */
	static void headAt(GuiGraphicsExtractor graphics, Dyes.Dye dye, String itemName, net.minecraft.world.item.ItemStack fallback, float cx, float cy,
			float size, float time, float alpha, float spin, float pitch, float tilt, float dripTo, boolean ripples, boolean extras) {
		if (alpha <= 0.01F || size <= 1.0F) {
			return;
		}
		int paint = color(dye, time, 0.0F);
		float bob = extras ? (float) Math.sin(time * 2.1F) * size * 0.04F : 0.0F;
		if (extras) {
			Shapes.halo(graphics, cx, cy, size * 0.95F, FxMath.argb(0.13F * alpha, paint));
			// A shadow under it, on the paint.
			Sprites.quad(graphics, cx - size * 0.45F, cy + dripTo - size * 0.04F, cx + size * 0.45F, cy + dripTo - size * 0.04F,
					cx + size * 0.38F, cy + dripTo + size * 0.04F, cx - size * 0.38F, cy + dripTo + size * 0.04F,
					FxMath.argb(0.35F * alpha, 0x000000));
			float turn = time * 0.6F;
			for (int i = 0; i < 24; i++) {
				// A dashed ring of its colour turning slowly.
				if (i % 2 == 1) {
					continue;
				}
				double a0 = Math.PI * 2.0 * i / 24.0 + turn;
				double a1 = Math.PI * 2.0 * (i + 1) / 24.0 + turn;
				float r = size * 0.84F;
				Sprites.bar(graphics, cx + (float) Math.cos(a0) * r, cy + (float) Math.sin(a0) * r, cx + (float) Math.cos(a1) * r,
						cy + (float) Math.sin(a1) * r, Math.max(1.0F, size * 0.03F), FxMath.argb(0.75F * alpha, shade(color(dye, time, i * 0.04F), 0.2F)));
			}
			drawOrbit(graphics, dye, cx, cy, size, time, alpha, false);
			drawDrips(graphics, dye, cx, cy + bob, size, time, alpha, dripTo - bob, ripples);
		}

		dev.rngdropfx.items.ItemImages.Cube cube = dev.rngdropfx.items.ItemImages.cube(itemName);
		if (cube != null) {
			TotemReveal.drawCube(graphics, cube, cx, cy + bob, size, spin, tilt, pitch);
		} else {
			float squeeze = Math.max(0.06F, Math.abs((float) Math.cos(spin)));
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy + bob);
			graphics.pose().rotate(tilt);
			graphics.pose().scale(squeeze, 1.0F);
			dev.rngdropfx.items.ItemImages.draw(graphics, itemName, fallback, 0.0F, 0.0F, size);
			graphics.pose().popMatrix();
		}
		if (!extras) {
			return;
		}
		drawOrbit(graphics, dye, cx, cy, size, time, alpha, true);
		// Twinkles on its edges.
		for (int i = 0; i < 5; i++) {
			float twinkle = FxMath.pulse(time * 0.8F + i * 0.61F, 3.0F);
			if (twinkle < 0.55F) {
				continue;
			}
			double angle = Math.PI * 2.0 * Shapes.hash(i * 13 + 700) + time * 0.2F;
			float x = cx + (float) Math.cos(angle) * size * 0.66F;
			float y = cy + (float) Math.sin(angle) * size * 0.66F;
			float arm = size * 0.09F * (twinkle - 0.4F);
			int color = FxMath.argb(alpha * twinkle, 0xFFFFFF);
			Sprites.bar(graphics, x - arm, y, x + arm, y, Math.max(0.8F, size * 0.018F), color);
			Sprites.bar(graphics, x, y - arm, x, y + arm, Math.max(0.8F, size * 0.018F), color);
		}
	}

	/**
	 * Drops of paint on a tilted ring around the head. Drawn twice: the far half before the head, the near half
	 * after it, so they pass behind and in front of it.
	 */
	private static void drawOrbit(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float size, float time, float alpha,
			boolean front) {
		int count = 9;
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2.0 * i / count + time * 1.1F;
			float depth = (float) Math.sin(angle);
			if ((depth > 0.0F) != front) {
				continue;
			}
			float x = cx + (float) Math.cos(angle) * size * 0.9F;
			float y = cy + depth * size * 0.28F - (float) Math.cos(angle) * size * 0.12F;
			float near = 0.5F + 0.5F * depth;
			float drop = size * (0.045F + 0.03F * near) * (0.8F + 0.4F * Shapes.hash(i + 760));
			int paint = color(dye, time, i * 0.12F);
			// A short trail behind each drop.
			double back = angle - 0.25;
			float tx = cx + (float) Math.cos(back) * size * 0.9F;
			float ty = cy + (float) Math.sin(back) * size * 0.28F - (float) Math.cos(back) * size * 0.12F;
			Sprites.bar(graphics, tx, ty, x, y, drop * 0.9F, FxMath.argb(0.35F * alpha * (0.5F + near), paint));
			Shapes.disc(graphics, x, y, drop * 1.2F, FxMath.argb(alpha, shade(paint, -0.5F)));
			Shapes.disc(graphics, x, y, drop, FxMath.argb(alpha, shade(paint, -0.2F + 0.3F * near)));
			Shapes.disc(graphics, x - drop * 0.35F, y - drop * 0.35F, drop * 0.32F, FxMath.argb(0.85F * alpha, 0xFFFFFF));
		}
	}

	/** Drops that gather under the head, fall and, with {@code ripples}, land in rings. */
	private static void drawDrips(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float size, float time, float alpha, float dripTo,
			boolean ripples) {
		float start = cy + size * 0.5F;
		float fall = Math.max(size * 0.3F, dripTo - size * 0.5F);
		for (int i = 0; i < 3; i++) {
			float period = 1.1F + 0.3F * i;
			float phase = ((time + i * 0.43F) % period) / period;
			float x = cx + (i - 1) * size * 0.28F;
			int paint = color(dye, time, i * 0.25F);
			float drop = size * 0.04F;
			if (phase < 0.45F) {
				// The drop gathers at the bottom edge.
				float grow = phase / 0.45F;
				Shapes.disc(graphics, x, start + drop * grow, drop * (0.4F + 0.6F * grow), FxMath.argb(alpha, paint));
			} else if (phase < 0.8F) {
				float u = (phase - 0.45F) / 0.35F;
				float y = start + drop + fall * u * u;
				float fade = ripples ? 1.0F : 1.0F - u;
				Sprites.bar(graphics, x, y - drop * 2.5F, x, y, drop * 0.9F, FxMath.argb(0.5F * alpha * fade, paint));
				Shapes.disc(graphics, x, y, drop, FxMath.argb(alpha * fade, paint));
			} else if (ripples) {
				float u = (phase - 0.8F) / 0.2F;
				float y = start + drop + fall;
				Shapes.ring(graphics, x, y, size * (0.05F + 0.18F * u), Math.max(0.5F, size * 0.015F), FxMath.argb(0.6F * alpha * (1.0F - u), shade(paint, 0.3F)));
			}
		}
	}

	// ----- The splash -----

	/**
	 * A splash of the dye's paint: it bursts open, throws drops, and drips run down from it.
	 *
	 * @param size  the radius of the splash
	 * @param since seconds since the paint hit; before 0 nothing is drawn
	 */
	static void splash(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float size, float since, float time, float alpha,
			int seed) {
		if (since < 0.0F || alpha <= 0.01F) {
			return;
		}
		float grow = FxMath.easeOutBack(FxMath.clamp01(since / 0.22F));
		float core = size * 0.42F * grow;
		for (int pass = 0; pass < 2; pass++) {
			// First a darker rim a little bigger, then the paint over it.
			float extra = pass == 0 ? size * 0.035F : 0.0F;
			float strength = pass == 0 ? 0.85F : 1.0F;
			for (int i = 0; i < 12; i++) {
				float angle = (float) (Math.PI * 2.0 * i / 12.0) + (Shapes.hash(seed + i * 5) - 0.5F) * 0.5F;
				float reach = size * (0.55F + 0.5F * Shapes.hash(seed + i * 5 + 1)) * grow;
				float width = size * (0.05F + 0.05F * Shapes.hash(seed + i * 5 + 2));
				int paint = shade(color(dye, time, i * 0.11F), pass == 0 ? -0.35F : 0.0F);
				float tipX = cx + (float) Math.cos(angle) * reach;
				float tipY = cy + (float) Math.sin(angle) * reach;
				float sideX = (float) -Math.sin(angle) * (width + extra);
				float sideY = (float) Math.cos(angle) * (width + extra);
				Sprites.triangle(graphics, cx + sideX * 2.2F, cy + sideY * 2.2F, cx - sideX * 2.2F, cy - sideY * 2.2F, tipX, tipY,
						FxMath.argb(strength * alpha, paint));
				Shapes.disc(graphics, tipX, tipY, width * 1.25F + extra, FxMath.argb(strength * alpha, paint));
			}
			for (int i = 0; i < 9; i++) {
				float angle = (float) (Math.PI * 2.0 * (i + 0.5F) / 9.0) + Shapes.hash(seed + 90 + i) * 0.4F;
				float distance = core * (0.45F + 0.4F * Shapes.hash(seed + 100 + i));
				float lobe = size * (0.14F + 0.1F * Shapes.hash(seed + 110 + i)) * grow + extra;
				int paint = shade(color(dye, time, 0.3F + i * 0.13F), pass == 0 ? -0.35F : 0.0F);
				Shapes.disc(graphics, cx + (float) Math.cos(angle) * distance, cy + (float) Math.sin(angle) * distance, lobe,
						FxMath.argb(strength * alpha, paint));
			}
			int middle = shade(color(dye, time, 0.0F), pass == 0 ? -0.35F : 0.0F);
			Shapes.disc(graphics, cx, cy, core + extra, FxMath.argb(strength * alpha, middle));
		}
		// Gloss: the paint is wet.
		Shapes.disc(graphics, cx - core * 0.35F, cy - core * 0.4F, core * 0.22F, FxMath.argb(0.22F * alpha, 0xFFFFFF));
		Shapes.disc(graphics, cx - core * 0.48F, cy - core * 0.52F, core * 0.08F, FxMath.argb(0.5F * alpha, 0xFFFFFF));

		// Drips that run down from its lower half, slowing as they go.
		for (int i = 0; i < 6; i++) {
			float start = 0.15F + 0.25F * Shapes.hash(seed + 200 + i);
			float run = FxMath.easeOutCubic(FxMath.clamp01((since - start) / 2.6F));
			if (run <= 0.0F) {
				continue;
			}
			float dx = (Shapes.hash(seed + 210 + i) - 0.5F) * core * 1.5F;
			float topY = cy + (float) Math.sqrt(Math.max(0.0F, core * core - dx * dx)) * 0.8F;
			float length = size * (0.25F + 0.55F * Shapes.hash(seed + 220 + i)) * run;
			float width = size * (0.035F + 0.03F * Shapes.hash(seed + 230 + i));
			int paint = color(dye, time, 0.5F + i * 0.2F);
			Sprites.bar(graphics, cx + dx, topY - width, cx + dx, topY + length, width * 2.0F, FxMath.argb(alpha, paint));
			Shapes.disc(graphics, cx + dx, topY + length, width * 1.35F, FxMath.argb(alpha, paint));
			Shapes.disc(graphics, cx + dx - width * 0.4F, topY + length - width * 0.4F, width * 0.4F, FxMath.argb(0.4F * alpha, 0xFFFFFF));
		}

		// Drops thrown out, falling as they fly.
		if (since < 1.1F) {
			for (int i = 0; i < 18; i++) {
				float angle = (float) (Math.PI * (1.05 + 0.9 * Shapes.hash(seed + 300 + i)));
				if (i % 3 == 0) {
					angle += (float) Math.PI * 0.9F;
				}
				float speed = size * (2.0F + 2.6F * Shapes.hash(seed + 310 + i));
				float age = since;
				float px = cx + (float) Math.cos(angle) * speed * age;
				float py = cy + (float) Math.sin(angle) * speed * age + size * 4.5F * age * age;
				float fade = 1.0F - since / 1.1F;
				float drop = size * (0.025F + 0.035F * Shapes.hash(seed + 320 + i)) * (0.5F + 0.5F * fade);
				Shapes.disc(graphics, px, py, drop, FxMath.argb(alpha * fade, color(dye, time, i * 0.07F)));
			}
		}
	}

	/** A falling drop of paint, longer the faster it falls; its tip at ({@code x}, {@code y}). */
	static void fallingDrop(GuiGraphicsExtractor graphics, Dyes.Dye dye, float x, float y, float size, float stretch, float time, float alpha) {
		int paint = color(dye, time, 0.0F);
		float tail = size * (1.0F + 2.5F * stretch);
		Sprites.triangle(graphics, x - size * 0.8F, y - size * 0.2F, x + size * 0.8F, y - size * 0.2F, x, y - tail, FxMath.argb(alpha, paint));
		Shapes.disc(graphics, x, y, size, FxMath.argb(alpha, paint));
		Shapes.disc(graphics, x - size * 0.35F, y - size * 0.3F, size * 0.3F, FxMath.argb(0.6F * alpha, 0xFFFFFF));
	}

	// ----- The colour card -----

	/**
	 * A colour card like a paint sample: a big field of the dye's colour (flowing for an animated dye) with a
	 * sheen passing over it, and below it the dye's name, its hex code and its rarity.
	 *
	 * @param x      left edge
	 * @param y      top edge
	 * @param width  the card's width; it is a third taller than wide
	 * @param shine  0 to 1 while a sheen passes over the colour; outside, no sheen
	 */
	static void card(GuiGraphicsExtractor graphics, Font font, Dyes.Dye dye, float x, float y, float width, float time, float alpha, float shine) {
		if (alpha <= 0.01F) {
			return;
		}
		float height = width * 1.34F;
		int x0 = Math.round(x);
		int y0 = Math.round(y);
		int x1 = Math.round(x + width);
		int y1 = Math.round(y + height);
		// A soft shadow, then the paper.
		for (int i = 3; i >= 1; i--) {
			Paint.fill(graphics, x0 + i, y0 + i + 1, x1 + i, y1 + i + 1, FxMath.argb(0.12F * alpha, 0x000000));
		}
		Paint.fill(graphics, x0, y0, x1, y1, FxMath.argb(alpha, 0xF6F3EC));
		int pad = Math.max(2, Math.round(width * 0.06F));
		int fieldBottom = y0 + Math.round(height * 0.64F);
		if (dye.animated()) {
			int strips = Math.max(8, (x1 - x0 - 2 * pad) / 2);
			float stripWidth = (x1 - x0 - 2 * pad) / (float) strips;
			for (int i = 0; i < strips; i++) {
				int sx0 = x0 + pad + Math.round(i * stripWidth);
				int sx1 = x0 + pad + Math.round((i + 1) * stripWidth);
				Paint.fill(graphics, sx0, y0 + pad, sx1, fieldBottom, FxMath.argb(alpha, color(dye, time, i * 0.06F)));
			}
		} else {
			int paint = dye.main();
			Paint.fillGradient(graphics, x0 + pad, y0 + pad, x1 - pad, fieldBottom, FxMath.argb(alpha, shade(paint, 0.12F)), FxMath.argb(alpha, shade(paint, -0.12F)));
		}
		if (shine > 0.0F && shine < 1.0F) {
			// A slanted band of light crossing the colour once.
			graphics.enableScissor(x0 + pad, y0 + pad, x1 - pad, fieldBottom);
			float span = (x1 - x0) + (fieldBottom - y0);
			float band = x0 - (fieldBottom - y0) + span * 1.2F * FxMath.easeOutCubic(shine);
			float w = width * 0.22F;
			Sprites.quad(graphics, band, y0 + pad, band + w, y0 + pad, band + w - (fieldBottom - y0), fieldBottom, band - (fieldBottom - y0), fieldBottom,
					FxMath.argb(0.35F * alpha * (1.0F - shine), 0xFFFFFF));
			graphics.disableScissor();
		}
		// The name, the hex code and the rarity, scaled to the card.
		String name = dye.name().toUpperCase(Locale.ROOT);
		if (name.endsWith(" DYE")) {
			name = name.substring(0, name.length() - 4);
		}
		float textLeft = x0 + pad;
		float room = x1 - x0 - 2 * pad;
		Component title = Component.literal(name).withStyle(ChatFormatting.BOLD);
		float titleScale = Math.min(width / 70.0F, room / Math.max(1.0F, font.width(title)));
		float lineY = fieldBottom + pad * 0.8F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(textLeft, lineY);
		graphics.pose().scale(titleScale, titleScale);
		graphics.text(font, title, 0, 0, FxMath.argb(alpha, 0x22232A), false);
		graphics.pose().popMatrix();
		lineY += 9.0F * titleScale + 1.0F;
		// The hex code, then the rarity, each on its own line.
		String rarity = dye.rarity().toUpperCase(Locale.ROOT) + (dye.animated() ? " ✦" : "");
		float small = Math.min(width / 100.0F, room / Math.max(1.0F, Math.max(font.width(dye.hex()), font.width(rarity))));
		graphics.pose().pushMatrix();
		graphics.pose().translate(textLeft, lineY);
		graphics.pose().scale(small, small);
		graphics.text(font, dye.hex(), 0, 0, FxMath.argb(alpha, 0x6B6E78), false);
		graphics.text(font, rarity, 0, 10, FxMath.argb(alpha, shade(rarityColor(dye.rarity()), -0.15F)), false);
		graphics.pose().popMatrix();
	}

	/** Text in the dye's colours, flowing along it; each letter slightly lighter so it reads on dark ground. */
	static DropAnimation.CharColor nameColors(Dyes.Dye dye, float time) {
		return (index, charCenter) -> shade(color(dye, time, -charCenter * 0.012F), 0.25F + 0.2F * FxMath.pulse(time - index * 0.12F, 1.5F));
	}
}
