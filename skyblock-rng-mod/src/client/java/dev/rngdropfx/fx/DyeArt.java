package dev.rngdropfx.fx;

import java.util.Locale;

import dev.rngdropfx.items.Dyes;
import dev.rngdropfx.ui.Atlas;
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
	/** Where things are in the baked pictures, measured in the units of their Blender scenes. */
	private static final float CROWN_WIDTH = 2.9F;
	private static final float CROWN_GROUND = 0.674F;
	private static final float SPLAT_WIDTH = 2.9F;
	private static final float SPLAT_MIDDLE = 0.459F;
	private static final float TEAR_WIDTH = 2.23F;
	private static final float TEAR_HEIGHT = 3.9F;
	private static final float TEAR_MIDDLE = 0.685F;
	private static final float FLASK_FILLS = 0.935F;
	private static final float FLASK_BELLY = 0.651F;
	private static final float FLASK_RADIUS = 0.303F;

	private static final Atlas.Flipbook CROWN = Atlas.book("crown");
	private static final Atlas.Flipbook SPLAT = Atlas.book("splat");
	private static final Atlas.Flipbook SLOSH = Atlas.book("slosh");
	private static final Atlas.Flipbook CALM = Atlas.book("calm");
	private static final Atlas.Sprite DROP = Atlas.sprite("drop");
	private static final Atlas.Sprite TEAR = Atlas.sprite("tear");
	private static final Atlas.Sprite FLASK = Atlas.sprite("flask");

	private DyeArt() {
	}

	/** Reads the pictures of the paint, so they are there when the first drop falls. */
	static void prepare() {
		Atlas.prepare("paint", "slosh");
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
		// The picture is a little higher than the flask in it.
		float height = size / FLASK_FILLS;
		float width = height * 0.75F;
		float top = cy - height * 0.49F;
		float left = cx - width / 2.0F;
		float bodyY = top + height * FLASK_BELLY;
		float radius = height * FLASK_RADIUS;
		int paint = color(dye, time, 0.0F);

		// A glow of its colour around it, and the glass dark inside.
		Shapes.light(graphics, cx, bodyY, radius * 2.6F, FxMath.argb(0.35F * alpha, paint));
		Shapes.disc(graphics, cx, bodyY, radius * 0.97F, FxMath.argb(0.55F * alpha, 0x0B0F1C));

		// The paint: a film of it at rest, and one of it sloshing drawn over that as long as it is jolted.
		int fill = FxMath.argb(alpha, paint);
		float jolt = FxMath.clamp01(slosh * 1.5F);
		if (jolt < 0.98F) {
			Paint.film(graphics, CALM, time * 0.45F, left, top, left + width, top + height, fill);
		}
		if (jolt > 0.02F) {
			Paint.film(graphics, SLOSH, time * 0.95F, left, top, left + width, top + height, FxMath.argb(alpha * jolt, paint));
		}

		// Bubbles that rise through the paint.
		for (int i = 0; i < 6; i++) {
			float period = 1.4F + Shapes.hash(i * 7 + 400) * 1.2F;
			float phase = ((time + Shapes.hash(i * 7 + 401) * period) % period) / period;
			float bx = cx + (Shapes.hash(i * 7 + 402) - 0.5F) * radius * 1.1F + (float) Math.sin(time * 3.0F + i) * radius * 0.05F;
			float by = bodyY + radius * 0.75F - phase * radius * 0.72F;
			float bubble = size * (0.010F + 0.010F * Shapes.hash(i * 7 + 403)) * (0.6F + 0.4F * phase);
			Shapes.disc(graphics, bx, by, bubble, FxMath.argb(0.35F * alpha * (1.0F - phase), 0xFFFFFF));
		}
		Paint.sprite(graphics, FLASK, left, top, left + width, top + height, FxMath.argb(alpha, 0xFFFFFF));
	}

	// ----- The head -----

	/**
	 * The dye as its own SkyBlock head: a 3D cube with its skin that turns all the way round and rocks up and
	 * down, so every side shows, the top and the bottom too. Around it streams of its paint on a tilted orbit
	 * (behind it on the far side, in front on the near side) and drops that fall from its bottom. Kept crisp:
	 * one soft glow behind it, everything else with hard edges. Without its skin yet, its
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
			Shapes.light(graphics, cx, cy, size * 1.2F, FxMath.argb(0.22F * alpha, paint));
			// A shadow under it, on the paint.
			Shapes.shadow(graphics, cx, cy + dripTo, size * 0.62F, size * 0.13F, 0.55F * alpha);
			drawOrbit(graphics, dye, cx, cy, size, time, alpha, false);
			drawDrips(graphics, dye, cx, cy + bob, size, time, alpha, dripTo - bob, ripples);
		}

		dev.rngdropfx.items.ItemImages.Cube cube = dev.rngdropfx.items.ItemImages.cube(itemName);
		if (cube != null) {
			TotemReveal.drawCube(graphics, cube, cx, cy + bob, size, spin, tilt, pitch, alpha, paint);
		} else if (!TotemReveal.drawPlainCube(graphics, cx, cy + bob, size, spin, tilt, pitch, alpha, paint)) {
			TotemReveal.body(graphics, itemName, fallback, cx, cy + bob, size, spin, tilt, alpha, paint);
		}
		if (!extras) {
			return;
		}
		drawOrbit(graphics, dye, cx, cy, size, time, alpha, true);
		// Glints on its edges.
		for (int i = 0; i < 5; i++) {
			float twinkle = FxMath.pulse(time * 0.8F + i * 0.61F, 3.0F);
			if (twinkle < 0.45F) {
				continue;
			}
			double angle = Math.PI * 2.0 * Shapes.hash(i * 13 + 700) + time * 0.2F;
			Shapes.spark(graphics, cx + (float) Math.cos(angle) * size * 0.62F, cy + (float) Math.sin(angle) * size * 0.62F,
					size * 0.55F * (twinkle - 0.35F), 0.0F, FxMath.argb(alpha * twinkle, 0xFFFFFF));
		}
	}

	/** Across a stream, from one edge to the other; beyond them it fades out, so its edges are smooth. */
	private static final float[] ACROSS = {-1.16F, -1.0F, -0.72F, -0.36F, 0.0F, 0.36F, 0.72F, 1.0F, 1.16F};
	private static final int STREAM_STEPS = 26;
	private static final float[] STREAM_X = new float[STREAM_STEPS + 1];
	private static final float[] STREAM_Y = new float[STREAM_STEPS + 1];
	private static final float[] STREAM_R = new float[STREAM_STEPS + 1];
	private static final float[] STREAM_Z = new float[STREAM_STEPS + 1];
	private static final int[][] STREAM_COLORS = new int[STREAM_STEPS + 1][ACROSS.length];
	/** How far across the stream the lamp's reflection lies. */
	private static final float[] STREAM_LAMP = new float[STREAM_STEPS + 1];
	private static final int[] STREAM_SHINE = new int[STREAM_STEPS + 1];

	/**
	 * Three streams of paint that fly on a tilted ring around the head: each a round, wet band that swells at its
	 * front and runs out into a thin tail with a few drops after it. Drawn twice: the far half before the head, the
	 * near half after it, so they pass behind and in front of it.
	 */
	private static void drawOrbit(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float size, float time, float alpha,
			boolean front) {
		int streams = 3;
		for (int stream = 0; stream < streams; stream++) {
			double head = Math.PI * 2.0 * stream / streams + time * 1.5F;
			float length = 1.35F + 0.25F * (float) Math.sin(time * 1.1F + stream * 2.1F);
			for (int k = 0; k <= STREAM_STEPS; k++) {
				float u = k / (float) STREAM_STEPS;
				orbit(head - u * length, cx, cy, size, time, u, k);
				// Full right behind the front, then ever thinner, with a slow swell running through it.
				float body = (float) Math.pow(1.0F - u, 0.75) * (1.0F + 0.16F * (float) Math.sin(u * 11.0F - time * 7.0F));
				STREAM_R[k] = size * 0.088F * (0.74F + 0.26F * STREAM_Z[k]) * body + size * 0.004F;
			}
			// The drops after the tail.
			for (int k = 0; k < 3; k++) {
				double angle = head - length - 0.13F * (k + 1);
				float depth = (float) Math.sin(angle);
				if (depth > 0.0F == front) {
					float x = orbitX(angle, cx, size);
					float y = orbitY(angle, cy, size, time, 1.0F);
					int paint = color(dye, time, stream * 0.33F + 0.25F);
					drop(graphics, x, y, size * (0.024F - 0.006F * k), FxMath.argb(alpha, shade(paint, Math.min(0.0F, 0.3F * depth))));
				}
			}
			for (int k = 0; k <= STREAM_STEPS; k++) {
				int before = Math.max(0, k - 1);
				int after = Math.min(STREAM_STEPS, k + 1);
				float dx = STREAM_X[after] - STREAM_X[before];
				float dy = STREAM_Y[after] - STREAM_Y[before];
				float along = Math.max(0.001F, (float) Math.sqrt(dx * dx + dy * dy));
				float nx = -dy / along;
				float ny = dx / along;
				STREAM_LAMP[k] = 0.6F * (nx * -0.59F + ny * -0.81F);
				int paint = color(dye, time, stream * 0.33F + 0.25F * k / STREAM_STEPS);
				float far = Math.min(0.0F, 0.32F * STREAM_Z[k]);
				for (int a = 0; a < ACROSS.length; a++) {
					float o = Math.max(-1.0F, Math.min(1.0F, ACROSS[a]));
					// The band is round: its side towards the lamp (up to the left) is lit, the other one in shade.
					float lit = o * (nx * -0.50F + ny * -0.68F) + (float) Math.sqrt(1.0F - o * o) * 0.54F;
					float tone = 0.62F * lit - 0.30F + far;
					STREAM_COLORS[k][a] = FxMath.argb(a == 0 || a == ACROSS.length - 1 ? 0.0F : alpha, shade(paint, tone));
				}
				STREAM_SHINE[k] = FxMath.argb(alpha * 0.75F * (1.0F + far * 2.0F) * (1.0F - 0.7F * k / STREAM_STEPS), shade(paint, 0.85F));
			}
			// The tail first, so the front lies on top.
			for (int k = STREAM_STEPS - 1; k >= 0; k--) {
				if (STREAM_Z[k] + STREAM_Z[k + 1] > 0.0F != front) {
					continue;
				}
				for (int a = 0; a + 1 < ACROSS.length; a++) {
					band(graphics, k, ACROSS[a], ACROSS[a + 1], STREAM_COLORS[k][a], STREAM_COLORS[k][a + 1], STREAM_COLORS[k + 1][a + 1],
							STREAM_COLORS[k + 1][a]);
				}
				if (k > 0) {
					// The wet light along the side towards the lamp.
					float side = STREAM_LAMP[k];
					band(graphics, k, side - 0.10F, side + 0.10F, STREAM_SHINE[k], STREAM_SHINE[k], STREAM_SHINE[k + 1], STREAM_SHINE[k + 1]);
				}
			}
			if (STREAM_Z[0] > 0.0F == front) {
				int paint = color(dye, time, stream * 0.33F);
				drop(graphics, STREAM_X[0], STREAM_Y[0], STREAM_R[0] * 1.03F, FxMath.argb(alpha, shade(paint, Math.min(0.0F, 0.3F * STREAM_Z[0]))));
			}
		}
	}

	private static float orbitX(double angle, float cx, float size) {
		return cx + (float) Math.cos(angle) * size * 0.92F;
	}

	private static float orbitY(double angle, float cy, float size, float time, float u) {
		float wave = (float) Math.sin(angle * 3.0 + time * 2.0F) * size * 0.035F * u;
		return cy + (float) Math.sin(angle) * size * 0.28F - (float) Math.cos(angle) * size * 0.12F + wave;
	}

	private static void orbit(double angle, float cx, float cy, float size, float time, float u, int k) {
		STREAM_X[k] = orbitX(angle, cx, size);
		STREAM_Y[k] = orbitY(angle, cy, size, time, u);
		STREAM_Z[k] = (float) Math.sin(angle);
	}

	/** A piece of a stream between two of its steps, from {@code a0} to {@code a1} across it. */
	private static void band(GuiGraphicsExtractor graphics, int k, float a0, float a1, int c0, int c1, int c2, int c3) {
		float[] x = STREAM_X;
		float[] y = STREAM_Y;
		int before = Math.max(0, k - 1);
		int after = Math.min(STREAM_STEPS, k + 2);
		float ax = x[k + 1] - x[before];
		float ay = y[k + 1] - y[before];
		float al = Math.max(0.001F, (float) Math.sqrt(ax * ax + ay * ay));
		float bx = x[after] - x[k];
		float by = y[after] - y[k];
		float bl = Math.max(0.001F, (float) Math.sqrt(bx * bx + by * by));
		float nx = -ay / al * STREAM_R[k];
		float ny = ax / al * STREAM_R[k];
		float mx = -by / bl * STREAM_R[k + 1];
		float my = bx / bl * STREAM_R[k + 1];
		Paint.quad(graphics, x[k] + nx * a0, y[k] + ny * a0, x[k] + nx * a1, y[k] + ny * a1, x[k + 1] + mx * a1, y[k + 1] + my * a1,
				x[k + 1] + mx * a0, y[k + 1] + my * a0, c0, c1, c2, c3);
	}

	/** A round drop of paint. */
	private static void drop(GuiGraphicsExtractor graphics, float x, float y, float radius, int argb) {
		float r = radius * 1.1F;
		Paint.sprite(graphics, DROP, x - r, y - r, x + r, y + r, argb);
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
			float drop = size * 0.045F;
			if (phase < 0.45F) {
				// The drop gathers at the bottom edge.
				float grow = phase / 0.45F;
				tear(graphics, x, start + drop * grow, drop * (0.4F + 0.6F * grow), 0.7F, FxMath.argb(alpha, paint));
			} else if (phase < 0.8F) {
				float u = (phase - 0.45F) / 0.35F;
				tear(graphics, x, start + drop + fall * u * u, drop, 0.8F + 0.5F * u, FxMath.argb(alpha * (ripples ? 1.0F : 1.0F - u), paint));
			} else if (ripples) {
				float u = (phase - 0.8F) / 0.2F;
				float reach = size * (0.05F + 0.18F * u);
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, start + drop + fall);
				graphics.pose().scale(1.0F, 0.42F);
				Shapes.ring(graphics, 0.0F, 0.0F, reach, Math.max(0.5F, size * 0.02F), FxMath.argb(0.7F * alpha * (1.0F - u), shade(paint, 0.45F)));
				graphics.pose().popMatrix();
			}
		}
	}

	/** A drop that hangs or falls, its round part at ({@code x}, {@code y}); {@code length} 1 is a drop at rest. */
	private static void tear(GuiGraphicsExtractor graphics, float x, float y, float radius, float length, int argb) {
		float width = TEAR_WIDTH * radius;
		float height = TEAR_HEIGHT * radius * length;
		// The point is drawn out upwards; the round part stays where it is.
		float top = y - TEAR_MIDDLE * height;
		Paint.sprite(graphics, TEAR, x - width / 2.0F, top, x + width / 2.0F, top + height, argb);
	}

	// ----- The splash -----

	/**
	 * The drop lands: a crown of the dye's paint rises, throws off drops and falls back into a puddle that stays.
	 * Seen at a slant from above.
	 *
	 * @param cy     where the ground is
	 * @param radius the radius of the puddle
	 * @param since  seconds since the drop landed; before 0 nothing is drawn
	 */
	static void crown(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float radius, float since, float time, float alpha) {
		if (since < 0.0F || alpha <= 0.01F) {
			return;
		}
		float width = CROWN_WIDTH * radius;
		float height = width * 0.75F;
		float top = cy - CROWN_GROUND * height;
		// Up fast, down slower.
		float progress = (float) Math.pow(FxMath.clamp01(since / 1.05F), 0.85);
		painted(graphics, dye, CROWN.at(progress), cx - width / 2.0F, top, cx + width / 2.0F, top + height, time, alpha);
	}

	/**
	 * A splash of the dye's paint on a wall: it bursts open and drips run down from it.
	 *
	 * @param size  the radius of the splash
	 * @param since seconds since the paint hit; before 0 nothing is drawn
	 */
	static void splash(GuiGraphicsExtractor graphics, Dyes.Dye dye, float cx, float cy, float size, float since, float time, float alpha) {
		if (since < 0.0F || alpha <= 0.01F) {
			return;
		}
		float side = SPLAT_WIDTH * size * 0.95F;
		float top = cy - SPLAT_MIDDLE * side;
		// The burst is the first third of the film; the drips take their time.
		float progress = since < 0.2F ? since / 0.2F * 0.3F : 0.3F + 0.7F * FxMath.clamp01((since - 0.2F) / 2.4F);
		painted(graphics, dye, SPLAT.at(progress), cx - side / 2.0F, top, cx + side / 2.0F, top + side, time, alpha);
	}

	/** A picture of paint in the dye's colour; the colours of an animated dye flow through it from left to right. */
	private static void painted(GuiGraphicsExtractor graphics, Dyes.Dye dye, Atlas.Sprite picture, float x1, float y1, float x2, float y2, float time,
			float alpha) {
		if (dye.animated()) {
			Paint.spriteAcross(graphics, picture, x1, y1, x2, y2, FxMath.argb(alpha, color(dye, time, 0.0F)), FxMath.argb(alpha, color(dye, time, 0.8F)));
		} else {
			Paint.sprite(graphics, picture, x1, y1, x2, y2, FxMath.argb(alpha, color(dye, time, 0.0F)));
		}
	}

	/** A falling drop of paint, longer the faster it falls; its round part at ({@code x}, {@code y}). */
	static void fallingDrop(GuiGraphicsExtractor graphics, Dyes.Dye dye, float x, float y, float size, float stretch, float time, float alpha) {
		tear(graphics, x, y, size, 0.7F + 0.7F * stretch, FxMath.argb(alpha, color(dye, time, 0.0F)));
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
