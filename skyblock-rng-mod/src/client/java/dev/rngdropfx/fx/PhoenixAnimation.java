package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Atlas;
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
 * rises from the flames before the breast of the phoenix, which was born again with it.
 *
 * <p>It is the phoenix of the long film, {@link PhoenixRebirth}, made of the same boxes: one beat of its wings and one
 * breath of it upright were filmed with {@code film/phoenix/sheets.py}, so this flight costs next to nothing.
 */
final class PhoenixAnimation implements HudAnimation {
	/** Fire colours from the hottest to the coolest. */
	private static final int NIGHT = 0x1C1026;
	private static final int EMBER_GLOW = 0x6E2A12;
	private static final int[] FIRE = {0xFFF7D6, 0xFFE07A, 0xFFB238, 0xFF7A1A, 0xE8401C, 0xA81F2E};
	private static final int EMBERS = 110;
	private static final float EMBER_LIFE = 1.7F;
	/** The picture of the phoenix: how wide it is for a phoenix of size 1, and where in it the bird's breast is. */
	private static final float PICTURE_WIDTH = 2.8F;
	private static final float PICTURE_HEIGHT = PICTURE_WIDTH * 880.0F / 1040.0F;
	private static final float BREAST_X = 0.726F;
	private static final float BREAST_Y = 0.604F;
	/** The picture of it upright: its height as a share of the screen, its shape, and how far down in it the pet hangs. */
	private static final float REBORN_HEIGHT = 0.92F;
	private static final float REBORN_SHAPE = 1120.0F / 1080.0F;
	private static final float REBORN_PET = 0.45F;
	/** Breaths a second. */
	private static final float BREATH = 1.0F / 3.3F;
	/** Behind the letters: a dark red. The game would take a dark tone of their own, and that of gold is olive. */
	private static final int SHADOW = 0x1E0400;

	private static final Atlas.Flipbook PHOENIX = Atlas.book("phoenix");
	private static final Atlas.Flipbook REBORN = Atlas.book("reborn");
	private static final Atlas.Flipbook FIREBALL = Atlas.book("fireball");

	private final DropEvent event;
	private final int dropNumber;
	private final PhoenixTimeline timeline = new PhoenixTimeline();
	private final float speed;
	private final boolean preview;
	/** True: the screen goes fully black. False: the world stays faintly visible behind. */
	private boolean fullscreen;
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

	/** Reads its sheets in the background; the long film needs none. */
	static void prepare() {
		Atlas.prepare("phoenix", "fire", "reborn");
	}

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.PHOENIX;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = SceneTime.nanos();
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
			int beats = (int) (timeline.sinceFlight(t) * PhoenixTimeline.BEATS + 0.25F);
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
		// A night sky that glows from the embers below: dark enough for the fire, but never a black picture.
		Paint.fillGradient(graphics, 0, 0, width, height, FxMath.argb(darkness * cover, NIGHT), FxMath.argb(darkness * cover, EMBER_GLOW));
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
			drawPhoenix(graphics, x, y, unit * 0.3F, angle, t, darkness);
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
	 * Draws the phoenix with its breast at ({@code x}, {@code y}), looking along {@code angle}.
	 *
	 * @param size about half its wingspan
	 */
	private static void drawPhoenix(GuiGraphicsExtractor graphics, float x, float y, float size, float angle, float t, float alpha) {
		float flicker = 0.92F + 0.08F * (float) Math.sin(t * 19.0F);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().rotate(angle);
		Shapes.light(graphics, -size * 0.2F, 0.0F, size * 2.1F * flicker, FxMath.argb(0.34F * alpha, FIRE[4]));
		Shapes.light(graphics, 0.0F, 0.0F, size * 1.2F, FxMath.argb(0.30F * alpha, FIRE[2]));
		float width = PICTURE_WIDTH * size;
		float height = PICTURE_HEIGHT * size;
		float left = -BREAST_X * width;
		float top = -BREAST_Y * height;
		Paint.film(graphics, PHOENIX, t * PhoenixTimeline.BEATS, left, top, left + width, top + height, FxMath.argb(alpha, 0xFFFFFF));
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
			float radius = unit * 0.075F * (1.0F - u * 0.6F) * (0.8F + 0.2F * (float) Math.sin(t * 21.0F + k * 1.7F));
			Shapes.light(graphics, x, y, radius, FxMath.argb(alpha * 0.34F * (1.0F - u), fire(0.25F + 0.75F * u)));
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
			float size = unit * (h2 > 0.7F ? 0.013F : 0.007F) * (0.75F + 0.25F * (float) Math.sin(t * 17.0F + j));
			Shapes.light(graphics, x, y, size, FxMath.argb(alpha * fade, fire(0.15F + h3 * 0.7F)));
		}
	}

	/** The embers have gathered: a ball of fire grows in the middle. */
	private void drawIgnite(GuiGraphicsExtractor graphics, float t, float cx, float cy, float unit, float alpha) {
		float e = FxMath.clamp01(timeline.sinceIgnite(t) / PhoenixTimeline.IGNITE);
		float grow = e * e;
		float flicker = 0.9F + 0.1F * (float) Math.sin(t * 30.0F);
		Shapes.light(graphics, cx, cy, unit * (0.10F + 0.42F * grow) * flicker, FxMath.argb(0.8F * alpha, FIRE[3]));
		Shapes.light(graphics, cx, cy, unit * (0.05F + 0.20F * grow) * flicker, FxMath.argb(alpha, FIRE[1]));
		Shapes.spark(graphics, cx, cy, unit * (0.1F + 0.7F * grow) * flicker, t * 0.7F, FxMath.argb(alpha, FIRE[0]));
	}

	/** The pet before the phoenix that was born again, rising sparks and the texts. */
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
		Shapes.light(graphics, cx, cy, unit * 0.62F * in, FxMath.argb(0.38F * alpha, FIRE[4]));

		// The phoenix, reborn: it grows out of the flames around the pet, throws its wings open and breathes.
		float tall = unit * REBORN_HEIGHT * (0.35F + 0.65F * FxMath.easeOutBack(FxMath.clamp01(since / 0.7F)));
		float wide = tall * REBORN_SHAPE;
		float top = cy - tall * REBORN_PET;
		Paint.film(graphics, REBORN, since * BREATH, cx - wide / 2.0F, top, cx + wide / 2.0F, top + tall, FxMath.argb(alpha * in, 0xFFFFFF));
		// Darker where the texts will be; first red, because darkened yellow is olive.
		float bed = alpha * FxMath.clamp01((since - TotemReveal.TEXT) / 0.35F);
		Shapes.shadow(graphics, cx, cy + unit * 0.23F, unit * 0.62F, unit * 0.29F, FxMath.argb(bed, 0x8A2000));
		Shapes.shadow(graphics, cx, cy + unit * 0.25F, unit * 0.62F, unit * 0.27F, 0.85F * bed);
		Shapes.shadow(graphics, cx, cy + unit * 0.23F, unit * 0.48F, unit * 0.20F, 0.70F * bed);

		// The fireball the pet comes out of.
		if (since < 1.3F) {
			float ball = unit * (0.75F + 0.12F * since);
			float ballY = cy - unit * 0.05F * since;
			Paint.sprite(graphics, FIREBALL.at(since / 1.3F), cx - ball / 2.0F, ballY - ball / 2.0F, cx + ball / 2.0F, ballY + ball / 2.0F,
					FxMath.argb(alpha, 0xFFFFFF));
		}

		// Sparks that rise over the whole screen.
		for (int j = 0; j < 70; j++) {
			float h1 = Shapes.hash(j * 7 + 101);
			float h2 = Shapes.hash(j * 7 + 102);
			float rise = 18.0F + 40.0F * h2;
			float y = height + 6.0F - ((h1 * height + since * rise) % (height + 12.0F));
			float x = Shapes.hash(j * 7 + 103) * width + (float) Math.sin(since * 2.0F + j) * 4.0F;
			Shapes.light(graphics, x, y, 1.4F + 1.6F * h2, FxMath.argb(alpha * (0.4F + 0.6F * h2), fire(0.1F + h1 * 0.7F)));
		}

		// The pet itself, rising from the flames.
		if (since < TotemReveal.FLIGHT) {
			// Like a totem: it rushes out of the fire at you, spinning, and settles.
			TotemReveal.draw(graphics, event.itemName() + " Pet", fallback(), cx, cy, unit * 0.16F, since, TotemReveal.FLIGHT, alpha);
		} else {
			float bob = (float) Math.sin(t * 2.2F) * unit * 0.008F;
			TotemReveal.drawResting(graphics, event.itemName() + " Pet", fallback(), cx, cy + bob, unit * 0.16F, since - TotemReveal.FLIGHT);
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
		DropAnimation.drawChars(graphics, font, name, cx - nameWidth / 2.0F + nameScale, y + nameScale, nameScale, true, 0.9F * textAlpha, 0.8F, t,
				(index, charCenter) -> SHADOW, false);
		DropAnimation.drawChars(graphics, font, name, cx - nameWidth / 2.0F, y, nameScale, true, textAlpha, 0.8F, t,
				(index, charCenter) -> fire(0.15F + 0.35F * (0.5F + 0.5F * (float) Math.sin(t * 3.0F - index * 0.7F))), false);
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
			fallback = Stacks.of(Items.BLAZE_POWDER);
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
		if (shadow) {
			graphics.text(font, text, 1, 1, FxMath.argb(0.9F * (argb >>> 24) / 255.0F, SHADOW), false);
		}
		graphics.text(font, text, 0, 0, argb, false);
		graphics.pose().popMatrix();
	}
}
