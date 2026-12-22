package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Phoenix pet drop: the screen goes black and a burning phoenix flies across it, wings beating,
 * a long flame tail and a trail of embers behind it. The embers gather and catch fire, and the pet
 * rises from the flames between two wings of fire.
 *
 * <p>The phoenix is drawn from shapes: every feather is a turned, tapering strip that glows from
 * white-gold at the root to red at the tip.
 */
final class PhoenixAnimation implements HudAnimation {
	/** Fire colours from the hottest to the coolest. */
	private static final int[] FIRE = {0xFFF7D6, 0xFFE07A, 0xFFB238, 0xFF7A1A, 0xE8401C, 0xA81F2E};
	private static final int EMBERS = 110;
	private static final float EMBER_LIFE = 1.7F;
	/** Sub-pixel steps per GUI pixel for the feathers, so thin shapes stay smooth. */
	private static final float SUB = 4.0F;

	private final DropEvent event;
	private final int dropNumber;
	private final PhoenixTimeline timeline = new PhoenixTimeline();
	private final float speed;
	private final boolean preview;
	/** True: the screen goes fully black. False: the world stays faintly visible behind. */
	private final boolean fullscreen;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;

	private boolean entered;
	private boolean cried;
	private int flaps;
	private boolean ignited;
	private boolean revealed;
	private boolean burstPending;

	/**
	 * @param preview true in the menu preview: no skip hint
	 */
	PhoenixAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.PHOENIX);
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.PHOENIX;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.BEACON_DEACTIVATE, 0.6F, 0.6F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		boolean sound = RngConfig.get().sounds;
		PhoenixTimeline.Phase phase = timeline.phaseAt(t);
		if (!entered && phase != PhoenixTimeline.Phase.DARKEN) {
			entered = true;
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.BLAZE_SHOOT, 0.6F, 0.6F);
				SoundScheduler.playNow(minecraft, SoundEvents.FIRE_AMBIENT, 0.8F, 1.0F);
			}
		}
		if (phase == PhoenixTimeline.Phase.FLIGHT) {
			// One wing beat sound for every down-stroke.
			int beats = (int) (timeline.sinceFlight(t) * 1.7F + 0.25F);
			while (flaps < beats) {
				flaps++;
				if (sound) {
					SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_FLAP, 1.45F + 0.05F * (flaps % 3), 0.45F);
				}
			}
			if (!cried && timeline.flightProgress(t) >= 0.42F) {
				cried = true;
				if (sound) {
					SoundScheduler.playNow(minecraft, SoundEvents.BLAZE_AMBIENT, 1.7F, 0.7F);
					SoundScheduler.playNow(minecraft, SoundEvents.ENDER_DRAGON_GROWL, 2.0F, 0.22F);
				}
			}
		}
		if (!ignited && timeline.sinceIgnite(t) >= 0.0F) {
			ignited = true;
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.FIRECHARGE_USE, 0.7F, 0.5F);
			}
		}
		if (!revealed && timeline.sinceReveal(t) >= 0.0F) {
			revealed = true;
			burstPending = true;
			if (sound) {
				SoundScheduler.playTotemReveal(minecraft);
				SoundScheduler.playNow(minecraft, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8F, 0.6F);
			}
		}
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

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || timeline.isDone(t)) {
			return;
		}
		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		float darkness = timeline.darkness(t);
		float cover = fullscreen ? 1.0F : 0.74F;
		Paint.fill(graphics, 0, 0, width, height, FxMath.argb(darkness * cover, 0x000000));
		if (darkness <= 0.01F) {
			return;
		}

		PhoenixTimeline.Phase phase = timeline.phaseAt(t);
		float unit = Math.min(width, height);
		float cx = width / 2.0F;
		float cy = height * 0.42F;

		// A warm glow rises from below while the phoenix is near.
		float p = timeline.flightProgress(t);
		float near = phase == PhoenixTimeline.Phase.FLIGHT ? (float) Math.sin(Math.PI * p) : 0.0F;
		if (near > 0.01F) {
			int edge = Math.max(10, height / 3);
			Paint.fillGradient(graphics, 0, height - edge, width, height, FxMath.argb(0.0F, FIRE[4]), FxMath.argb(0.22F * near * darkness, FIRE[4]));
		}

		drawEmbers(graphics, t, width, height, unit, darkness);
		if (phase == PhoenixTimeline.Phase.FLIGHT) {
			drawTrail(graphics, t, p, width, height, unit, darkness);
			float x = PhoenixTimeline.pathX(p) * width;
			float y = PhoenixTimeline.pathY(p) * height;
			float angle = PhoenixTimeline.heading(p, width, height);
			drawPhoenix(graphics, x, y, unit * 0.3F, angle, PhoenixTimeline.flap(t), t, darkness);
		} else if (phase == PhoenixTimeline.Phase.IGNITE) {
			drawIgnite(graphics, t, cx, cy, unit, darkness);
		} else if (phase == PhoenixTimeline.Phase.REVEAL || phase == PhoenixTimeline.Phase.OUTRO) {
			float since = timeline.sinceReveal(t);
			float alpha = timeline.revealVisibility(t) * darkness;
			if (burstPending) {
				burstPending = false;
				if (config.confetti) {
					int[] palette = {FIRE[0], FIRE[1], FIRE[2], FIRE[3], FIRE[4]};
					confetti.burst(cx, cy, 160, palette, 1.4F);
					confetti.rain(width, 90, palette);
				}
			}
			if (config.screenFlash && since < 0.35F) {
				Paint.fill(graphics, 0, 0, width, height, FxMath.argb((1.0F - since / 0.35F) * 0.55F, FxMath.mix(FIRE[1], 0xFFFFFF, 0.5F)));
			}
			drawReveal(graphics, font, t, since, cx, cy, unit, alpha, config.lightRays);
		}

		if (!preview && phase != PhoenixTimeline.Phase.OUTRO) {
			String key = RngDropFxClient.skipKeyName();
			if (!key.isEmpty()) {
				String hint = Component.translatable("rngdropfx.movie.skip", key).getString();
				graphics.text(font, hint, width - font.width(hint) - 6, height - 12, FxMath.argb(0.45F * darkness, 0xFFFFFF), false);
			}
		}
	}

	// ----- The phoenix -----

	/**
	 * Draws the phoenix centred on ({@code x}, {@code y}), looking along {@code angle}.
	 *
	 * @param size  about half its wingspan
	 * @param flap  wing beat, -1 = down, 1 = up
	 */
	private static void drawPhoenix(GuiGraphicsExtractor graphics, float x, float y, float size, float angle, float flap, float t, float alpha) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().rotate(angle);

		// Light around it.
		Shapes.halo(graphics, 0.0F, 0.0F, size * 1.35F, FxMath.argb(0.05F * alpha, FIRE[3]));
		Shapes.halo(graphics, 0.0F, 0.0F, size * 0.8F, FxMath.argb(0.07F * alpha, FIRE[2]));

		drawTail(graphics, size, t, alpha);
		// The far wing, a little behind in the beat and darker.
		drawWing(graphics, size * 0.02F, -size * 0.05F, size * 0.92F, (float) Math.sin(t * Math.PI * 2.0 * 1.7 - 0.35), t, alpha * 0.8F, true, false);
		drawBody(graphics, size, t, alpha);
		drawWing(graphics, size * 0.06F, -size * 0.06F, size, flap, t, alpha, false, false);

		graphics.pose().popMatrix();
	}

	/** Five streamers of flame that wave behind it. */
	private static void drawTail(GuiGraphicsExtractor graphics, float size, float t, float alpha) {
		int points = 36;
		for (int i = 0; i < 5; i++) {
			float length = size * (1.25F + 0.25F * (i == 2 ? 1.0F : 0.0F));
			for (int j = points - 1; j >= 0; j--) {
				float u = j / (float) (points - 1);
				float px = -size * 0.3F - u * length;
				float py = size * 0.04F + (i - 2) * size * 0.075F * u
						+ (float) Math.sin(t * 7.0F - u * 6.0F + i * 1.3F) * size * 0.1F * u;
				float radius = size * 0.055F * (1.0F - u * 0.85F) + 0.6F;
				int color = fire(0.15F + u * 0.85F);
				float a = alpha * 0.85F * (float) Math.pow(1.0F - u, 1.1F);
				Shapes.disc(graphics, px, py, radius, FxMath.argb(a, color));
			}
			// A brighter eye of flame at the end of the middle streamers.
			if (i >= 1 && i <= 3) {
				float u = 0.92F;
				float px = -size * 0.3F - u * length;
				float py = size * 0.04F + (i - 2) * size * 0.075F * u + (float) Math.sin(t * 7.0F - u * 6.0F + i * 1.3F) * size * 0.1F * u;
				Shapes.disc(graphics, px, py, size * 0.035F, FxMath.argb(alpha * 0.6F, FIRE[2]));
			}
		}
	}

	/** Body, head, beak, eye and crest. */
	private static void drawBody(GuiGraphicsExtractor graphics, float size, float t, float alpha) {
		int parts = 20;
		// First the whole body, then a bright stripe along its back, so no single disc stands out.
		for (int k = 0; k < parts; k++) {
			float u = k / (float) (parts - 1);
			float bx = -size * 0.32F + u * size * 0.66F;
			float by = size * 0.05F - u * size * 0.11F;
			float radius = size * (0.06F + 0.075F * (float) Math.sin(Math.PI * u));
			Shapes.disc(graphics, bx, by, radius, FxMath.argb(alpha, FxMath.mix(FIRE[4], FIRE[2], u)));
		}
		for (int k = 0; k < parts; k++) {
			float u = k / (float) (parts - 1);
			float bx = -size * 0.32F + u * size * 0.66F;
			float by = size * 0.05F - u * size * 0.11F;
			float radius = size * (0.06F + 0.075F * (float) Math.sin(Math.PI * u));
			Shapes.disc(graphics, bx, by - radius * 0.3F, radius * 0.5F, FxMath.argb(alpha * 0.9F, FxMath.mix(FIRE[1], FIRE[0], u)));
		}
		float hx = size * 0.42F;
		float hy = -size * 0.1F;
		// Crest: three flames that point back over the head.
		for (int i = 0; i < 3; i++) {
			float flicker = 0.85F + 0.15F * (float) Math.sin(t * 17.0F + i * 2.1F);
			feather(graphics, hx - size * 0.02F, hy - size * 0.05F, (float) Math.PI + 0.55F + i * 0.3F, size * (0.2F + 0.05F * i) * flicker,
					size * 0.035F, FIRE[1], FIRE[4], alpha);
		}
		Shapes.disc(graphics, hx, hy, size * 0.085F, FxMath.argb(alpha, FIRE[3]));
		Shapes.disc(graphics, hx + size * 0.01F, hy - size * 0.01F, size * 0.055F, FxMath.argb(alpha, FIRE[1]));
		// Beak.
		feather(graphics, hx + size * 0.07F, hy + size * 0.01F, 0.12F, size * 0.1F, size * 0.04F, 0xFFD23F, 0xC07010, alpha);
		// Eye with a glint.
		Shapes.disc(graphics, hx + size * 0.03F, hy - size * 0.02F, size * 0.018F + 0.4F, FxMath.argb(alpha, 0x3A0A00));
		Shapes.disc(graphics, hx + size * 0.036F, hy - size * 0.026F, size * 0.007F + 0.2F, FxMath.argb(alpha, 0xFFFFFF));
	}

	/**
	 * One wing, pointing backwards: up when {@code flap} is 1, down when it is -1. In front of the
	 * body unless {@code far}. {@code mirror} turns it to point forwards (+x) instead; it is mirrored
	 * by its angles, not by a negative scale, because mirrored shapes are not drawn on the GUI.
	 */
	private static void drawWing(GuiGraphicsExtractor graphics, float sx, float sy, float size, float flap, float t, float alpha, boolean far,
			boolean mirror) {
		float lift = (flap + 1.0F) / 2.0F;
		float arm = (float) Math.PI + (-0.75F + 2.0F * lift);
		float armLength = size * 0.6F;
		float dx = (float) Math.cos(arm);
		float dy = (float) Math.sin(arm);
		float deviation = arm - (float) Math.PI;
		int feathers = 9;
		for (int i = 0; i < feathers; i++) {
			float u = i / (float) (feathers - 1);
			float rootX = sx + dx * armLength * (0.2F + 0.8F * u);
			float rootY = sy + dy * armLength * (0.2F + 0.8F * u);
			float direction = (float) Math.PI + deviation * (0.35F + 0.85F * u);
			float flicker = 0.9F + 0.1F * (float) Math.sin(t * 19.0F + i * 1.9F + (far ? 1.0F : 0.0F));
			float length = size * (0.32F + 0.4F * u) * flicker;
			int root = far ? FxMath.mix(FIRE[2], 0x5A0A12, 0.35F) : FIRE[1];
			int tip = far ? FxMath.mix(FIRE[5], 0x2A0508, 0.4F) : FIRE[4];
			feather(graphics, mirrorX(sx, rootX, mirror), rootY, mirrorAngle(direction, mirror), length, size * (0.1F - 0.03F * u), root, tip, alpha);
			// Flame licks at the tips.
			float tipX = rootX + (float) Math.cos(direction) * length;
			float tipY = rootY + (float) Math.sin(direction) * length;
			Shapes.disc(graphics, mirrorX(sx, tipX, mirror), tipY, size * 0.022F * flicker, FxMath.argb(alpha * 0.45F, FIRE[3]));
		}
		// The arm itself and short bright coverts along it.
		feather(graphics, sx, sy, mirrorAngle(arm, mirror), armLength * 1.05F, size * 0.1F, far ? FIRE[2] : FIRE[0], far ? FIRE[4] : FIRE[2], alpha);
		for (int i = 0; i < 6; i++) {
			float u = i / 5.0F;
			float rootX = sx + dx * armLength * (0.15F + 0.75F * u);
			float rootY = sy + dy * armLength * (0.15F + 0.75F * u);
			float direction = (float) Math.PI + deviation * (0.5F + 0.6F * u);
			feather(graphics, mirrorX(sx, rootX, mirror), rootY, mirrorAngle(direction, mirror), size * (0.16F + 0.08F * u), size * 0.06F,
					far ? FIRE[2] : FIRE[0], FIRE[3], alpha * 0.9F);
		}
	}

	private static float mirrorX(float originX, float x, boolean mirror) {
		return mirror ? 2.0F * originX - x : x;
	}

	private static float mirrorAngle(float angle, boolean mirror) {
		return mirror ? (float) Math.PI - angle : angle;
	}

	/** A tapering strip from ({@code x}, {@code y}) along {@code angle}: wide and bright at the root, thin and red at the tip. */
	private static void feather(GuiGraphicsExtractor graphics, float x, float y, float angle, float length, float width, int root, int tip, float alpha) {
		if (alpha <= 0.01F || length <= 0.5F) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		// After this turn the strip runs along +y.
		graphics.pose().rotate(angle - (float) (Math.PI / 2.0));
		graphics.pose().scale(1.0F / SUB, 1.0F / SUB);
		int len = Math.round(length * SUB);
		int half = Math.max(1, Math.round(width * SUB / 2.0F));
		int split = Math.round(len * 0.55F);
		int mid = FxMath.mix(root, tip, 0.5F);
		Paint.fillGradient(graphics, -half, 0, half, split, FxMath.argb(alpha, root), FxMath.argb(alpha * 0.95F, mid));
		int narrow = Math.max(1, Math.round(half * 0.55F));
		Paint.fillGradient(graphics, -narrow, split, narrow, len, FxMath.argb(alpha * 0.9F, mid), FxMath.argb(0.0F, tip));
		int shaft = Math.max(1, Math.round(half * 0.25F));
		Paint.fillGradient(graphics, -shaft, 0, shaft, Math.round(len * 0.8F), FxMath.argb(alpha * 0.6F, FIRE[0]), FxMath.argb(0.0F, FIRE[0]));
		graphics.pose().popMatrix();
	}

	/** A fire colour, 0 = hottest (white-gold) to 1 = coolest (dark red). */
	private static int fire(float heat) {
		float f = FxMath.clamp01(heat) * (FIRE.length - 1);
		int index = Math.min(FIRE.length - 2, (int) f);
		return FxMath.mix(FIRE[index], FIRE[index + 1], f - index);
	}

	// ----- Around the phoenix -----

	/** The burning path it leaves behind, fading out. */
	private static void drawTrail(GuiGraphicsExtractor graphics, float t, float p, int width, int height, float unit, float alpha) {
		int steps = 52;
		for (int k = steps; k >= 1; k--) {
			float q = p - k * 0.0055F;
			if (q < 0.0F) {
				continue;
			}
			float u = k / (float) steps;
			float x = PhoenixTimeline.pathX(q) * width - 0.2F * unit * 0.3F;
			float y = PhoenixTimeline.pathY(q) * height + (float) Math.sin(t * 13.0F + k) * 1.2F;
			float radius = unit * 0.022F * (1.0F - u * 0.7F) * (0.85F + 0.15F * (float) Math.sin(t * 21.0F + k * 1.7F));
			Shapes.disc(graphics, x, y, radius, FxMath.argb(alpha * 0.55F * (1.0F - u), fire(0.3F + 0.7F * u)));
		}
	}

	/**
	 * Embers that fall off the phoenix and drift upwards; in the ignite part they are pulled into
	 * the middle. Worked out from time alone, so nothing needs to be stored.
	 */
	private void drawEmbers(GuiGraphicsExtractor graphics, float t, int width, int height, float unit, float alpha) {
		float flightStart = timeline.flightStart();
		float pull = FxMath.easeOutCubic(FxMath.clamp01(timeline.sinceIgnite(t) / PhoenixTimeline.IGNITE));
		float gone = FxMath.clamp01(timeline.sinceReveal(t) / 0.2F);
		if (gone >= 1.0F) {
			return;
		}
		float cx = width / 2.0F;
		float cy = height * 0.42F;
		for (int j = 0; j < EMBERS; j++) {
			float born = flightStart + PhoenixTimeline.FLIGHT * j / EMBERS;
			float age = t - born;
			if (age < 0.0F) {
				continue;
			}
			float life = timeline.sinceIgnite(t) >= 0.0F ? Math.min(age, EMBER_LIFE * 0.9F) : age;
			if (life > EMBER_LIFE) {
				continue;
			}
			float bornP = (born - flightStart) / PhoenixTimeline.FLIGHT;
			float h1 = Shapes.hash(j * 5 + 11);
			float h2 = Shapes.hash(j * 5 + 12);
			float h3 = Shapes.hash(j * 5 + 13);
			float x = PhoenixTimeline.pathX(bornP) * width + (h1 - 0.5F) * unit * 0.12F;
			float y = PhoenixTimeline.pathY(bornP) * height + (h2 - 0.5F) * unit * 0.08F;
			x += (-20.0F - 30.0F * h3) * life * unit / 300.0F;
			y += (-12.0F - 22.0F * h1) * life * unit / 300.0F + (float) Math.sin(life * 5.0F + j) * 2.0F;
			if (pull > 0.0F) {
				// Spiral into the middle.
				double spin = pull * 3.0 + j * 0.4;
				float rx = (float) (Math.cos(spin) * (x - cx) - Math.sin(spin) * (y - cy));
				float ry = (float) (Math.sin(spin) * (x - cx) + Math.cos(spin) * (y - cy));
				x = cx + rx * (1.0F - pull);
				y = cy + ry * (1.0F - pull);
			}
			float fade = timeline.sinceIgnite(t) >= 0.0F ? 1.0F - gone : 1.0F - life / EMBER_LIFE;
			int px = Math.round(x);
			int py = Math.round(y);
			int size = h2 > 0.7F ? 2 : 1;
			Paint.fill(graphics, px, py, px + size, py + size, FxMath.argb(alpha * fade, fire(h3 * 0.8F)));
		}
	}

	/** The embers have gathered: a ball of fire grows in the middle. */
	private void drawIgnite(GuiGraphicsExtractor graphics, float t, float cx, float cy, float unit, float alpha) {
		float e = FxMath.clamp01(timeline.sinceIgnite(t) / PhoenixTimeline.IGNITE);
		float grow = e * e;
		float flicker = 0.9F + 0.1F * (float) Math.sin(t * 30.0F);
		Shapes.halo(graphics, cx, cy, unit * (0.06F + 0.2F * grow) * flicker, FxMath.argb(0.12F * alpha, FIRE[3]));
		Shapes.disc(graphics, cx, cy, unit * (0.02F + 0.07F * grow) * flicker, FxMath.argb(0.8F * alpha, FIRE[2]));
		Shapes.disc(graphics, cx, cy, unit * (0.01F + 0.04F * grow) * flicker, FxMath.argb(alpha, FIRE[0]));
	}

	/** The pet between two wings of fire, a ring of flames, rising sparks and the texts. */
	private void drawReveal(GuiGraphicsExtractor graphics, Font font, float t, float since, float cx, float cy, float unit, float alpha,
			boolean rays) {
		if (alpha <= 0.01F) {
			return;
		}
		float in = FxMath.easeOutCubic(FxMath.clamp01(since / 0.6F));
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();

		if (rays) {
			DropAnimation.drawRays(graphics, cx, cy, t, alpha * in, 5, unit / 170.0F, FIRE[2]);
		}
		Shapes.halo(graphics, cx, cy, unit * 0.42F * in, FxMath.argb(0.06F * alpha, FIRE[4]));
		Shapes.halo(graphics, cx, cy, unit * 0.26F * in, FxMath.argb(0.08F * alpha, FIRE[2]));

		// Two wings of fire, slowly beating, opened from the middle.
		float wingSize = unit * 0.38F * in;
		float flap = 0.35F + 0.2F * (float) Math.sin(t * 1.6F);
		for (int side = -1; side <= 1; side += 2) {
			// The wing points backwards (-x): the left one as it is, the right one mirrored.
			drawWing(graphics, cx + side * unit * 0.03F, cy + unit * 0.02F, wingSize, flap, t, alpha * 0.85F, false, side > 0);
		}

		// A ring of flames that turns around the pet.
		float ring = unit * 0.13F * in;
		int flames = 30;
		for (int i = 0; i < flames; i++) {
			double angle = t * 0.9 + Math.PI * 2.0 * i / flames;
			float flicker = 0.7F + 0.3F * (float) Math.sin(t * 14.0F + i * 2.3F);
			float x = cx + (float) Math.cos(angle) * ring;
			float y = cy + (float) Math.sin(angle) * ring;
			Shapes.disc(graphics, x, y, unit * 0.012F * flicker + 0.6F, FxMath.argb(alpha * 0.8F, fire(0.2F + 0.4F * (i % 3) / 2.0F)));
		}

		// Sparks that rise over the whole screen.
		for (int j = 0; j < 70; j++) {
			float h1 = Shapes.hash(j * 7 + 101);
			float h2 = Shapes.hash(j * 7 + 102);
			float rise = 18.0F + 40.0F * h2;
			float y = height + 6.0F - ((h1 * height + since * rise) % (height + 12.0F));
			float x = Shapes.hash(j * 7 + 103) * width + (float) Math.sin(since * 2.0F + j) * 4.0F;
			int px = Math.round(x);
			int py = Math.round(y);
			Paint.fill(graphics, px, py, px + 1, py + 1, FxMath.argb(alpha * (0.4F + 0.6F * h2), fire(h1 * 0.7F)));
		}

		// The pet itself, rising from the flames.
		if (since < TotemReveal.FLIGHT) {
			// Like a totem: it rushes out of the fire at you, spinning, and settles.
			TotemReveal.draw(graphics, event.itemName() + " Pet", fallback(), cx, cy, unit * 0.16F, since, TotemReveal.FLIGHT, alpha);
		} else {
			float bob = (float) Math.sin(t * 2.2F) * unit * 0.008F;
			TotemReveal.drawResting(graphics, event.itemName() + " Pet", fallback(), cx, cy + bob, unit * 0.16F);
		}

		// Texts.
		float textAlpha = alpha * FxMath.clamp01((since - TotemReveal.TEXT) / 0.35F);
		float y = cy + unit * 0.1F + 8.0F;
		String headline = event.headline().isEmpty() ? "PET DROP!" : event.headline();
		drawCentered(graphics, font, headline, cx, y, 1.0F, FxMath.argb(textAlpha, FIRE[1]), true);
		y += 13.0F;
		String name = event.itemName();
		float nameScale = Math.max(1.6F, unit / 140.0F);
		float nameWidth = DropAnimation.textWidth(font, name, true) * nameScale;
		DropAnimation.drawChars(graphics, font, name, cx - nameWidth / 2.0F, y, nameScale, true, textAlpha, 0.8F, t,
				(index, charCenter) -> fire(0.15F + 0.35F * (0.5F + 0.5F * (float) Math.sin(t * 3.0F - index * 0.7F))));
		y += 9.0F * nameScale + 5.0F;
		drawCentered(graphics, font, Component.translatable("rngdropfx.phoenix.subtitle").getString(), cx, y, 1.0F,
				FxMath.argb(textAlpha * 0.9F, 0xFFD9B0), true);
		y += 12.0F;
		String footer = Component.translatable("rngdropfx.hud.footer", Component.translatable(event.tier().translationKey()).getString(),
				dropNumber).getString();
		if (!event.bonus().isEmpty()) {
			footer = footer + "  ·  " + event.bonus();
		}
		drawCentered(graphics, font, footer, cx, y, 0.8F, FxMath.argb(textAlpha * 0.75F, 0xD8B8A0), false);
		y += 10.0F;
		PriceTag.draw(graphics, font, event, cx, y, 0.9F, textAlpha * FxMath.clamp01((since - TotemReveal.TEXT - 0.4F) / 0.4F), cx - 200.0F, cx + 200.0F);
	}

	private ItemStack fallback() {
		if (fallback == null) {
			fallback = new ItemStack(Items.BLAZE_POWDER);
		}
		return fallback;
	}

	private static void drawCentered(GuiGraphicsExtractor graphics, Font font, String text, float centerX, float y, float scale, int argb, boolean shadow) {
		if ((argb >>> 24) <= 3 || text.isEmpty()) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX - font.width(text) * scale / 2.0F, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, argb, shadow);
		graphics.pose().popMatrix();
	}
}
