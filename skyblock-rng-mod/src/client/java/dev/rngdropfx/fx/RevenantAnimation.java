package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.fx.Boxes3D.Basis;
import dev.rngdropfx.fx.Boxes3D.Piece;
import dev.rngdropfx.fx.Boxes3D.Skin;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * A Revenant Horror drop as a short film: a graveyard at night, a scaffold between lanterns, a chapel under the moon.
 * The Revenant, in diamond armour, lies on the bench of a guillotine with its head through the lunette and glares. A
 * quick drum roll, the blade trembles, and after half a second the rope snaps by itself; nobody has to pull it.
 *
 * <p>A good drop: the head comes off, falls on the boards, tumbles down the steps right before the lens, and the drop
 * shoots out of its neck. A poor drop: the blade gets stuck with a clang, the head stays on and green zombie sauce runs
 * down the guillotine.
 *
 * <p>The sets are {@link Plate}s, painted in Blender through the lens of each shot; the game draws what moves in them:
 * the Revenant, the blade and its rope, sauce, sparks, mist. The camera of a shot stands still, only its picture moves.
 * All of it is a function of the film's time and is filmed on the {@link CinemaStage}.
 */
final class RevenantAnimation implements HudAnimation {
	/** The blade falls by itself when INTRO ends, half a second in. */
	private static final String[] GOOD_PARTS = {"INTRO", "DROP", "CUT", "ROLL", "SPILL", "REVEAL", "OUTRO"};
	private static final float[] GOOD_LENGTHS = {0.5F, 0.34F, 0.75F, 0.9F, 0.55F, 2.6F, 0.5F};
	private static final String[] POOR_PARTS = {"INTRO", "DROP", "CLANG", "OOZE", "REVEAL", "OUTRO"};
	private static final float[] POOR_LENGTHS = {0.5F, 0.34F, 0.6F, 1.2F, 2.4F, 0.5F};
	private static final int INTRO = 0;
	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;
	private static final float BARS = 13.0F;

	/** The painted sets: from afar, up at the blade, close at the lunette, from the path before the steps. */
	private static final String WIDE = "revenant_wide";
	private static final String UP = "revenant_up";
	private static final String CLOSE = "revenant_cut";
	private static final String LOW = "revenant_low";
	private static final String[] SETS = {WIDE, UP, CLOSE, LOW};

	private static final Skin ZOMBIE = new Skin(Sprites.ZOMBIE, 64, 64);
	private static final Boxes3D.Armor DIAMOND = new Boxes3D.Armor(
			new Skin(Identifier.withDefaultNamespace("textures/entity/equipment/humanoid/diamond.png"), 64, 32),
			new Skin(Identifier.withDefaultNamespace("textures/entity/equipment/humanoid_leggings/diamond.png"), 64, 32));
	private static final Atlas.Sprite BLADE = Atlas.sprite("blade");
	private static final Atlas.Sprite STREAK = Atlas.sprite("streak");
	private static final Atlas.Flipbook SMOKE = Atlas.book("smoke");
	private static final Atlas.Flipbook CROWN = Atlas.book("crown");
	private static final Atlas.Flipbook SPLAT = Atlas.book("splat");
	private static final Atlas.Sprite TEAR = Atlas.sprite("tear");
	private static final Atlas.Sprite BLOB = Atlas.sprite("drop");

	// ----- The world, in blocks; the same numbers as in blender/graveyard.py -----

	private static final float DECK = 1.0F;
	private static final float BEAM = 5.4F;
	private static final float GROUND = -0.02F;
	/** The middle of the neck in the hole of the lunette, where the shoulders end and where the head begins. */
	private static final float NECK_Y = 1.575F;
	private static final float NECK_Z = -0.12F;
	private static final float HEAD_Y = 1.66F;
	private static final float HEAD_Z = 0.47F;
	private static final float HEAD_PITCH = (float) -Math.PI / 2.0F;
	private static final float HEAD_TURN = 0.45F;
	/** The blade runs right in front of the lunette. Its picture: how far it reaches around the lowest point of the edge. */
	private static final float BLADE_Z = 0.17F;
	private static final float BLADE_SIDE = 0.84F;
	private static final float BLADE_BELOW = 0.04F;
	private static final float BLADE_ABOVE = 1.30F;
	private static final float BLADE_RING = 1.21F;
	private static final float SLANT = 0.30F;
	/** The lowest point of its edge: raised, after the cut, stuck in the neck. */
	private static final float BLADE_UP = 3.95F;
	private static final float BLADE_CUT = 1.02F;
	private static final float BLADE_STUCK = 1.50F;
	/** The rope runs over the beam and down the right post to a cleat. */
	private static final float ROPE_X = 0.93F;
	private static final float CLEAT_Y = 2.1F;
	/** Where the head lands, where the shot changes, and where it comes to rest on the path. */
	private static final float LAND_Z = 0.80F;
	private static final float EDGE_Z = 1.25F;
	private static final float REST_X = -0.25F;
	private static final float REST_Z = 3.2F;
	private static final float LANDED = 0.36F;
	/** Lanterns and candles that flicker: place and size of their light. */
	private static final float[][] LIGHTS = {{-1.18F, 4.55F, 0.0F, 0.62F}, {1.18F, 4.55F, 0.0F, 0.62F}, {1.62F, 0.22F, 2.75F, 0.5F},
			{-1.12F, 1.32F, 1.30F, 0.22F}, {-1.02F, 1.21F, 1.52F, 0.18F}, {-0.88F, 1.26F, 1.36F, 0.2F}, {1.35F, 1.28F, 1.38F, 0.2F},
			{1.52F, 1.19F, 1.22F, 0.18F}};
	/** Where the moon stands: a direction. */
	private static final float[] MOON = {0.1224F, 0.3107F, -0.9426F};

	/** The sets are painted for the eye; the film's own contrast comes on top of them. */
	private static final int SET = 0xFFC6CCD4;
	private static final int SAUCE = 0x4F9428;
	private static final int SAUCE_DARK = 0x2C5C16;
	private static final int SAUCE_LIGHT = 0xB8F07A;
	private static final int FLESH = 0x35571F;
	private static final int BONE = 0xC9CDA2;
	private static final int CANDLE = 0xFFA848;
	private static final int MOONSHINE = 0xBFD4FF;
	private static final int HAZE = 0x8CA6D0;
	/** Splinters of steel, fresh and dying. */
	private static final int HOT = 0xFFF4D0;
	private static final int COLD = 0xFF7A20;
	private static final int[] EMBERS = {0xFFD9A0, 0xFFB050, 0xBFD4FF};

	private final DropEvent event;
	private final int dropNumber;
	private final boolean good;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final int drop;
	private final int impact;
	private final int reveal;
	private long askedNanos;
	private long startNanos = -1L;
	private ItemStack fallback;

	private boolean groaned;
	private int drums;
	private boolean swung;
	private boolean released;
	private boolean hit;
	private boolean landed;
	private int steps;
	private boolean spilled;
	private boolean oozed;
	private boolean revealed;

	/**
	 * @param good true if the drop is good enough for the head to come off
	 */
	RevenantAnimation(DropEvent event, int dropNumber, boolean good, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.good = good;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.REVENANT);
		this.reveal = good ? 5 : 4;
		this.clock = good
				? new SceneClock(GOOD_PARTS, GOOD_LENGTHS, reveal, 2.0F)
				: new SceneClock(POOR_PARTS, POOR_LENGTHS, reveal, 1.6F);
		this.drop = clock.indexOf("DROP");
		this.impact = clock.indexOf(good ? "CUT" : "CLANG");
	}

	/** Reads the sets of the film in the background. */
	static void prepare() {
		PlateShot.prepare(AnimationKind.REVENANT, SETS);
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.REVENANT;
	}

	/** True if the head comes off. Used by the automated client test. */
	boolean good() {
		return good;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	/** Seconds since a part of the film began; negative before it, and if this film has no such part. */
	private float since(String part, float t) {
		int index = clock.indexOf(part);
		return index < 0 ? -1.0F : clock.since(index, t);
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.askedNanos = SceneTime.nanos();
		this.fallback = event.category().icon().copy();
		prepare();
		roll(minecraft);
	}

	/** The camera rolls once the sets are there. */
	private void roll(Minecraft minecraft) {
		if (startNanos >= 0L) {
			return;
		}
		if (PlateShot.ready(askedNanos, SETS)) {
			startNanos = SceneTime.nanos();
			if (RngConfig.get().sounds) {
				SoundScheduler.playNow(minecraft, SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.4F);
				SoundScheduler.playNow(minecraft, SoundEvents.BELL_BLOCK, 0.5F, 0.55F);
			}
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		roll(minecraft);
		float t = time();
		if (startNanos < 0L || !RngConfig.get().sounds || clock.partAt(t) > reveal) {
			return;
		}
		if (!groaned && t >= 0.05F) {
			groaned = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_AMBIENT, 0.6F, 0.8F);
		}
		if (clock.partAt(t) == INTRO) {
			// A short drum roll that gets faster and louder until the rope gives way.
			float f = clock.local(INTRO, t);
			int beats = (int) (t * (14.0F + 26.0F * f));
			while (drums < beats) {
				drums++;
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_SNARE.value(), 1.0F, 0.3F + 0.5F * f);
			}
		}
		if (!released && clock.since(drop, t) >= 0.0F) {
			// The rope snaps by itself, the blade rushes down.
			released = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ITEM_BREAK.value(), 0.7F, 0.7F);
			SoundScheduler.playNow(minecraft, SoundEvents.GRINDSTONE_USE, 1.6F, 0.35F);
		}
		if (!swung && clock.since(drop, t) >= 0.05F) {
			swung = true;
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 0.7F);
		}
		if (!hit && clock.since(impact, t) >= 0.0F) {
			hit = true;
			if (good) {
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 0.9F);
				SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_STRONG, 0.7F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_DEATH, 0.8F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 0.35F);
			} else {
				SoundScheduler.playNow(minecraft, SoundEvents.ANVIL_LAND, 1.4F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.ANVIL_LAND, 0.6F, 0.4F);
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_HURT, 0.7F, 0.7F);
			}
		}
		if (good) {
			if (!landed && since("CUT", t) >= LANDED) {
				landed = true;
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.5F, 0.35F);
				SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 0.8F, 0.6F);
			}
			while (steps < 3 && since("ROLL", t) >= 0.16F + 0.15F * steps) {
				// Down the steps.
				steps++;
				SoundScheduler.playNow(minecraft, SoundEvents.ROOTED_DIRT_BREAK, 0.75F - 0.08F * steps, 0.9F);
			}
			if (!spilled && since("SPILL", t) >= 0.12F) {
				spilled = true;
				SoundScheduler.playNow(minecraft, SoundEvents.ITEM_PICKUP, 0.6F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 1.2F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.3F, 0.4F);
			}
		} else if (!oozed && since("OOZE", t) >= 0.0F) {
			oozed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 0.6F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_AMBIENT, 1.3F, 0.6F);
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playTotemReveal(minecraft);
		}
	}

	@Override
	public boolean isFinished() {
		return startNanos >= 0L && clock.isDone(time());
	}

	@Override
	public void hurry() {
		clock.hurry(time());
	}

	@Override
	public boolean skip() {
		clock.skip(time());
		return true;
	}

	@Override
	public String phase() {
		return startNanos < 0L ? "" : clock.phaseAt(time());
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		float cover = clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		// Asks for the skin of a head early, so it is there when the drop appears.
		ItemImages.cube(SceneReveal.imageName(event));
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		Atlas.keepPlates(SETS);
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		frame.drawBackdrop(graphics, cover, SAUCE);
		Shot shown = PlateShot.show(graphics, frame, fullscreen, preview, (on, plain) -> new Shot(font, on, t, plain));
		shown.titles(graphics, frame, 1.0F - cover);
		if (!preview && clock.partAt(t) <= reveal) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	// ----- Where everything is -----

	/** The lowest point of the blade's edge. */
	private float bladeLow(float t) {
		float since = clock.since(drop, t);
		if (since < 0.0F) {
			// It trembles more and more during the drum roll.
			return BLADE_UP + 0.03F * (float) Math.sin(t * 50.0F) * clock.local(INTRO, t);
		}
		float end = good ? BLADE_CUT : BLADE_STUCK;
		float f = FxMath.clamp01(since / clock.length(drop));
		float low = BLADE_UP + (end - BLADE_UP) * f * f;
		float struck = clock.since(impact, t);
		if (struck >= 0.0F) {
			// It jumps back a little and settles.
			float back = good ? 0.05F : 0.16F;
			low = end + back * (float) Math.sin(Math.PI * FxMath.clamp01(struck / 0.22F)) * (1.0F - FxMath.clamp01(struck / 0.5F));
		}
		return low;
	}

	/** The Revenant as it lies on the bench, feet away from the lunette. */
	private static Basis body() {
		return Basis.model(0.0F, NECK_Y, NECK_Z - 1.5F, (float) Math.PI, (float) Math.PI / 2.0F);
	}

	private Boxes3D.Limbs limbs(float t) {
		Boxes3D.Limbs limbs = new Boxes3D.Limbs();
		float struck = clock.since(impact, t);
		boolean dead = good && struck >= 0.0F;
		// Its arms lie along its body and twitch; they jerk when the blade hits.
		float jerk = struck < 0.0F ? 0.0F : 0.30F * (float) Math.sin(struck * 28.0F) * (1.0F - FxMath.clamp01(struck / 0.7F));
		float sway = dead ? 0.0F : 0.08F;
		limbs.rightArm[0] = -0.10F + sway * (float) Math.sin(t * 2.0F) + jerk;
		limbs.leftArm[0] = -0.10F + sway * (float) Math.sin(t * 2.0F + 1.7F) - jerk;
		limbs.rightLeg[0] = jerk * 0.5F;
		limbs.leftLeg[0] = -jerk * 0.5F;
		return limbs;
	}

	/** Whether the head is off. */
	private boolean off(float t) {
		return good && since("CUT", t) >= 0.05F;
	}

	/** How far the cut head has come from where it landed to where it rests, 0 to 1. */
	private float rolled(float t) {
		float roll = since("ROLL", t);
		float z;
		if (roll >= 0.0F) {
			float u = FxMath.clamp01(roll / clock.length(clock.indexOf("ROLL")));
			z = FilmRig.lerp(EDGE_Z, REST_Z, 1.0F - (float) Math.pow(1.0F - u, 2.2));
		} else {
			float cut = since("CUT", t);
			z = FilmRig.lerp(LAND_Z, EDGE_Z, FxMath.clamp01((cut - LANDED) / (clock.length(clock.indexOf("CUT")) - LANDED)));
		}
		return (z - LAND_Z) / (REST_Z - LAND_Z);
	}

	/** The head, on its neck or off it: turned as it is, its middle where it is. */
	private Basis head(float t) {
		float cut = since("CUT", t);
		float struck = clock.since(impact, t);
		// It looks out of the lunette at the camera, growls, and shakes when it is hit.
		float turn = HEAD_TURN + 0.08F * (float) Math.sin(t * 1.3F);
		float nod = 0.05F * (float) Math.sin(t * 1.1F);
		if (clock.partAt(t) == INTRO) {
			turn += 0.05F * (float) Math.sin(t * 40.0F) * FxMath.clamp01((t - 0.12F) / 0.1F);
		} else if (!good && struck >= 0.0F) {
			float shaken = 1.0F - FxMath.clamp01(struck / 0.6F);
			turn += 0.16F * (float) Math.sin(struck * 34.0F) * shaken;
			nod -= 0.22F * shaken * shaken - 0.10F;
		}
		if (!off(t)) {
			return body().part(0.0F, 0.0F, 0.0F, HEAD_PITCH + nod, 0.0F, turn).placed(0.0F, -4.0F, 0.0F, 0.0F, HEAD_Y, HEAD_Z);
		}
		float fall = FxMath.clamp01((cut - 0.05F) / (LANDED - 0.05F));
		float way = cut < LANDED ? 0.0F : rolled(t);
		float angle = 0.5F * fall + (float) (Math.PI * 4.0 - 0.5) * way;
		float still = since("SPILL", t) >= 0.0F ? since("SPILL", t) : 0.0F;
		if (way >= 1.0F) {
			// It rocks once more before it lies still.
			angle += 0.16F * (float) Math.sin(still * 16.0F) * (float) Math.exp(-still * 7.0F);
		}
		float half = 0.25F * (Math.abs((float) Math.cos(angle)) + Math.abs((float) Math.sin(angle)));
		float x = REST_X * way;
		float y;
		float z;
		if (cut < LANDED) {
			y = FilmRig.lerp(HEAD_Y, DECK + half, fall * fall);
			z = FilmRig.lerp(HEAD_Z, LAND_Z, fall);
		} else {
			z = FilmRig.lerp(LAND_Z, REST_Z, way);
			y = floor(z) + half + hop(z);
		}
		// Onto its cheek, so it rolls like a wheel; at rest it looks into the lens.
		return body().part(0.0F, 0.0F, 0.0F, HEAD_PITCH, 0.0F, HEAD_TURN * (1.0F - fall)).turned(0.0F, 0.0F, 1.0F, (float) -Math.PI / 2.0F * FilmRig.smooth(fall))
				.turned(1.0F, 0.0F, 0.0F, angle).turned(0.0F, 1.0F, 0.0F, -0.30F * way * way).placed(0.0F, -4.0F, 0.0F, x, y, z);
	}

	/** The height of the ground the head rolls over: the boards, then a line down the steps, then the path. */
	private static float floor(float z) {
		return FilmRig.lerp(DECK, GROUND, FxMath.clamp01((z - 1.9F) / 0.95F));
	}

	private static float hop(float z) {
		if (z < 1.9F) {
			return 0.13F * (float) Math.sin(Math.PI * FxMath.clamp01((z - LAND_Z) / (EDGE_Z - LAND_Z)));
		}
		if (z < 2.85F) {
			return 0.15F * Math.abs((float) Math.sin(Math.PI * (z - 1.9F) / 0.3167F));
		}
		return 0.07F * (float) Math.sin(Math.PI * FxMath.clamp01((z - 2.85F) / 0.22F));
	}

	/** One moment of the film. */
	private final class Shot extends PlateShot {
		private final int part;
		/** Seconds into the part, how far through it, and seconds since the blade hit (negative before). */
		private final float s;
		private final float u;
		private final float struck;
		private final String set;
		private final FilmDrop prize;

		Shot(Font font, SceneFrame frame, float t, boolean plain) {
			super(font, frame, t, plain);
			this.part = Math.min(clock.partAt(t), reveal + 1);
			this.s = clock.since(part, t);
			this.u = clock.local(part, t);
			this.struck = clock.since(impact, t);
			this.set = part == INTRO ? WIDE : part == drop ? UP : part >= reveal || good && part > impact ? LOW : CLOSE;
			film(set);
			light();
			this.prize = new FilmDrop(event, dropNumber, fallback, font, clock, t, good, 0.0F, SAUCE_LIGHT, "REVENANT HORROR", 0xD6E6C0);
			cameraman();
		}

		/** The lanterns, the candles and the moon shine on what the game draws as they do on the painted set. */
		private void light() {
			boolean low = LOW.equals(set);
			float gain = plain ? 1.0F : 1.25F;
			camera.ambient = new float[] {0.20F * gain, 0.24F * gain, 0.33F * gain};
			camera.lamps = new Camera3D.Lamp[] {
					new Camera3D.Lamp(-0.537F, 0.537F, -0.650F, true, 0x9CC0FF, 0.95F * gain),
					// The lens' own soft light over the cameraman's shoulder.
					new Camera3D.Lamp(-0.67F, 0.45F, 0.59F, true, 0x8CB4FF, 0.42F * gain),
					lantern(0, low ? 2.0F : 4.2F * gain), lantern(1, low ? 2.0F : 4.6F * gain), lantern(2, 1.5F * gain),
					new Camera3D.Lamp(-1.0F, 1.30F, 1.40F, false, 0xFF9A48, (low ? 0.2F : 0.75F) * gain),
					new Camera3D.Lamp(1.43F, 1.28F, 1.30F, false, 0xFF9A48, (low ? 0.2F : 0.6F) * gain)};
		}

		private Camera3D.Lamp lantern(int index, float power) {
			float[] light = LIGHTS[index];
			return new Camera3D.Lamp(light[0], light[1], light[2], false, 0xFFA050, power * (0.85F + 0.15F * burn(index) * 2.0F));
		}

		/** How high a flame burns now, about 0 to 1. */
		private float burn(int index) {
			return 0.5F + 0.35F * FilmRig.noise(t * 9.0F, 70 + index) + 0.15F * FilmRig.noise(t * 23.0F, 90 + index);
		}

		// ----- The camera -----

		/** The cameraman: how much closer he goes, where he swings and how a hit shakes him. */
		private void cameraman() {
			float[] hand = FilmRig.handheld(t, 1.6F);
			float far = plate.zoom * plate.distance;
			float x = hand[0] * far;
			float y = hand[1] * far;
			float zoom;
			float trauma = 0.0F;
			if (part == INTRO) {
				zoom = FilmRig.lerp(1.02F, 1.13F, FilmRig.smooth(u));
				y += FilmRig.lerp(3.0F, -4.0F, u);
			} else if (part == drop) {
				// Up at the blade; then the camera is thrown down after it.
				zoom = 1.10F;
				y += FilmRig.lerp(12.0F, -22.0F, throwDown(u));
				trauma = 0.35F * u;
			} else if (part == impact) {
				zoom = FilmRig.lerp(1.05F, 1.13F, FilmRig.settle(u));
				y += FilmRig.lerp(14.0F, good ? -9.0F * FilmRig.smooth((s - 0.08F) / 0.3F) : 0.0F, FilmRig.settle(s / 0.10F));
				trauma = Math.max(FilmRig.trauma(s, 1.0F, 0.42F), good ? FilmRig.trauma(s - LANDED, 0.45F, 0.2F) : 0.0F);
			} else if (part < reveal && !good) {
				zoom = FilmRig.lerp(1.13F, 1.22F, FilmRig.smooth(u));
				y -= 10.0F * FilmRig.smooth(u);
			} else if (part < reveal) {
				float close = "ROLL".equals(clock.phaseAt(t)) ? 0.35F * FilmRig.smooth(u) : 0.35F + 0.65F * FilmRig.smooth(u);
				zoom = FilmRig.lerp(1.03F, 1.16F, close);
				y -= 7.0F * close;
				x += 5.0F * close;
				trauma = "SPILL".equals(clock.phaseAt(t)) ? FilmRig.trauma(s - 0.12F, 0.45F, 0.3F) : 0.0F;
				for (int i = 0; i < 3; i++) {
					trauma = Math.max(trauma, FilmRig.trauma(since("ROLL", t) - 0.16F - 0.15F * i, 0.36F, 0.14F));
				}
			} else {
				float gone = clock.sinceReveal(t);
				zoom = FilmRig.lerp(good ? 1.16F : 1.12F, 1.05F, FilmRig.settle(gone / 2.6F));
				y -= 4.0F;
				trauma = FilmRig.trauma(gone, 0.4F, 0.3F);
			}
			float[] shake = FilmRig.shake(t, trauma);
			move(zoom, x + shake[0], y + shake[1], hand[2] + shake[2] * 0.6F);
		}

		private static float throwDown(float u) {
			float f = FxMath.clamp01((u - 0.42F) / 0.58F);
			return f * f * f;
		}

		/** Where the moon is on the picture, into {@link #p}. */
		private void moon() {
			float x = camera.targetX + camera.distance * (float) (Math.sin(camera.yaw) * Math.cos(camera.pitch));
			float y = camera.targetY + camera.distance * (float) Math.sin(camera.pitch);
			float z = camera.targetZ + camera.distance * (float) (Math.cos(camera.yaw) * Math.cos(camera.pitch));
			camera.project(x + MOON[0] * 200.0F, y + MOON[1] * 200.0F, z + MOON[2] * 200.0F, p);
		}

		@Override
		public CinemaStage.Look look() {
			CinemaStage.Look look = new CinemaStage.Look();
			boolean flash = RngConfig.get().screenFlash;
			look.violet = 0.0F;
			look.colour = 0.96F;
			look.bars = frame.top + bars() * frame.scale;
			look.bloom = 0.26F;
			look.flare = 0.16F;
			if (part == INTRO) {
				moon();
				look.shaftX = screenX(p[0]);
				look.shaftY = screenY(p[1]);
				look.shaftSpot = 15.0F * frame.scale;
				look.shafts = 0.34F;
			} else if (part == drop) {
				// The whip of the camera smears the picture.
				float moved = 22.0F * (throwDown(u) - throwDown(u - 0.10F));
				look.panY = -moved * 1.6F * frame.scale;
				look.flare = 0.25F;
			} else if (part == impact) {
				look.panY = 26.0F * frame.scale * (1.0F - FxMath.clamp01(s / 0.07F));
				camera.project(0.0F, NECK_Y, BLADE_Z, p);
				look.shockX = screenX(p[0]);
				look.shockY = screenY(p[1]);
				look.shockRadius = (8.0F + 190.0F * FxMath.easeOutCubic(s / 0.34F)) * frame.scale;
				look.shock = 0.55F * (1.0F - FxMath.clamp01(s / 0.34F));
				look.exposure = flash ? (good ? 1.1F : 1.4F) * (1.0F - FxMath.clamp01(s / 0.15F)) : 0.0F;
				look.flare = 0.18F + 0.5F * (1.0F - FxMath.clamp01(s / 0.3F));
			} else if (part >= reveal) {
				float gone = clock.sinceReveal(t);
				look.blur = 0.62F * FilmRig.smooth(gone / 0.5F);
				look.colour = 0.86F;
				look.shaftX = frame.screenX(W / 2.0F);
				look.shaftY = frame.screenY(prize.y());
				look.shaftSpot = 0.0F;
				look.shaftClear = 0.0F;
				look.shafts = RngConfig.get().lightRays ? 0.55F * FxMath.clamp01(gone / 0.3F) * clock.revealVisibility(t) : 0.0F;
				look.flare = 0.3F;
				look.exposure = flash ? 1.2F * (1.0F - FxMath.clamp01(gone / 0.18F)) : 0.0F;
			} else if ("SPILL".equals(clock.phaseAt(t))) {
				look.flare = 0.18F + 0.4F * u;
				look.exposure = 0.25F * u;
			}
			return look;
		}

		private float bars() {
			return part < reveal ? BARS : FilmRig.lerp(BARS, 9.0F, FilmRig.smooth(clock.sinceReveal(t) / 0.6F));
		}

		// ----- The set -----

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (plate.ready()) {
				plate.draw(graphics, plain ? 0xFFFFFFFF : SET);
			} else {
				Paint.fillGradient(graphics, -20, -12, 340, 120, 0xFF060A14, 0xFF16233A);
				Paint.fillGradient(graphics, -20, 120, 340, 192, 0xFF10161C, 0xFF05070A);
			}
			flicker(graphics);
			if (part == INTRO) {
				bats(graphics);
			}
			mist(graphics, 0);
			if (part >= reveal) {
				// All of it goes out of focus together.
				guillotine(graphics);
				if (good) {
					shadow(graphics, REST_X, GROUND + 0.01F, REST_Z, 0.42F, 0.34F, 0.75F);
					headSauce(graphics);
				}
				drawHead(graphics);
			}
			off(graphics);
		}

		/** Flames are never still. */
		private void flicker(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < LIGHTS.length; i++) {
				float[] light = LIGHTS[i];
				camera.project(light[0], light[1], light[2], p);
				if (p[0] < -40.0F || p[0] > 360.0F || p[1] < -40.0F || p[1] > 220.0F) {
					continue;
				}
				float burn = burn(i);
				float size = light[3] * camera.zoom * p[2];
				Shapes.light(graphics, p[0], p[1], size, FxMath.argb(0.20F * burn, CANDLE));
				Shapes.light(graphics, p[0], p[1], size * 2.6F, FxMath.argb(0.10F * burn, CANDLE));
			}
		}

		/** They were hanging under the beam when the drums began. */
		private void bats(GuiGraphicsExtractor graphics) {
			moon();
			float mx = p[0];
			float my = p[1];
			for (int i = 0; i < 7; i++) {
				float run = t * (0.9F + 0.5F * Shapes.hash(i * 3 + 700)) + 0.35F * Shapes.hash(i * 3 + 701);
				float x = mx + 46.0F - 105.0F * run + 26.0F * Shapes.hash(i * 3 + 702);
				float y = my + 20.0F - 44.0F * run * Shapes.hash(i * 3 + 703) + 16.0F * (Shapes.hash(i * 5 + 704) - 0.5F) + 2.0F * (float) Math.sin(t * 9.0F + i);
				float size = 2.6F + 2.8F * Shapes.hash(i * 3 + 705);
				float beat = (float) Math.sin(t * 34.0F + i * 1.7F);
				int black = 0xF0060810;
				for (int side = -1; side <= 1; side += 2) {
					// A wing of two pieces: up from the shoulder, down to the tip, its edge scalloped.
					float ex = x + side * size * 0.55F;
					float ey = y - size * 0.55F * beat;
					float tx = x + side * size * 1.25F;
					float ty = y + size * 0.15F * beat;
					Paint.quad(graphics, x, y - size * 0.12F, ex, ey, ex, ey + size * 0.42F, x, y + size * 0.30F, black);
					Paint.triangle(graphics, ex, ey, tx, ty, ex, ey + size * 0.42F, black);
				}
				Paint.quad(graphics, x - size * 0.14F, y - size * 0.22F, x + size * 0.14F, y - size * 0.22F, x + size * 0.10F, y + size * 0.38F, x - size * 0.10F,
						y + size * 0.38F, black);
			}
		}

		/** Two banks of mist that drift past each other: one behind the actors, one before them. */
		private void mist(GuiGraphicsExtractor graphics, int layer) {
			boolean low = LOW.equals(set);
			if (UP.equals(set)) {
				if (layer == 0) {
					bank(graphics, 40.0F, 150.0F, 9.0F, 0.13F, 3.0F, HAZE);
				}
				return;
			}
			if (layer == 0) {
				bank(graphics, WIDE.equals(set) ? 92.0F : low ? 62.0F : 88.0F, low ? 78.0F : 70.0F, 7.0F, low ? 0.20F : 0.26F, 0.0F, HAZE);
			} else {
				bank(graphics, WIDE.equals(set) ? 124.0F : low ? 128.0F : 122.0F, 82.0F, 19.0F, low ? 0.34F : 0.24F, 180.0F, HAZE);
			}
		}

		// ----- Between the set and the actors -----

		@Override
		public void shine(GuiGraphicsExtractor graphics) {
			if (part < reveal) {
				return;
			}
			// Not clipped: the picture of what shines is smaller than the screen.
			frame.push(graphics);
			prize.shine(graphics);
			frame.pop(graphics);
		}

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			if (part >= reveal) {
				onStage(graphics);
				prize.behind(graphics, plain);
				off(graphics);
				return;
			}
			on(graphics);
			if (part == impact || !good) {
				// The head's shadow on the boards.
				Basis head = head(t);
				head.point(0.0F, -4.0F, 0.0F, p);
				float up = FxMath.clamp01((p[1] - DECK) / 1.2F);
				shadow(graphics, p[0], DECK + 0.02F, p[2], 0.36F + 0.2F * up, 0.32F + 0.2F * up, 0.72F * (1.0F - 0.6F * up));
			} else if (part > impact) {
				Basis head = head(t);
				head.point(0.0F, -4.0F, 0.0F, p);
				float ground = p[2] < 1.9F ? DECK : p[2] < 2.2F ? 0.75F : p[2] < 2.5F ? 0.5F : p[2] < 2.82F ? 0.25F : GROUND;
				float up = FxMath.clamp01((p[1] - 0.25F - ground) / 0.6F);
				shadow(graphics, p[0], ground + 0.01F, p[2], 0.40F, 0.33F, 0.78F * (1.0F - 0.55F * up));
			}
			if (struck >= 0.0F && CLOSE.equals(set)) {
				puddle(graphics);
			}
			if (good && part > impact) {
				trail(graphics);
				headSauce(graphics);
			}
			off(graphics);
		}

		// ----- The actors -----

		@Override
		public List<CinemaStage.Actor> actors() {
			if (part >= reveal) {
				// An actor and not a part of the front, so it stands before the beams of its own light.
				return List.of(CinemaStage.Actor.plain(this::drawPrize));
			}
			boolean low = LOW.equals(set);
			// The game's lamps light them; the stage adds the thin cold edge of the moon.
			int moon = CinemaStage.lamp(2.36F, 0.30F, 0.0F, CinemaStage.FROST);
			CinemaStage.Actor far = new CinemaStage.Actor(low ? this::drawFar : this::drawBody, moon, low ? 0.30F : 0.0F, null, 0.0F, null, 0.0F);
			return List.of(far, new CinemaStage.Actor(this::drawHeadActor, moon, 0.0F, null, 0.0F, null, 0.0F));
		}

		private void drawPrize(GuiGraphicsExtractor graphics) {
			onStage(graphics);
			prize.draw(graphics);
			off(graphics);
		}

		/** What stands on the scaffold when the camera lies before the steps. */
		private void drawFar(GuiGraphicsExtractor graphics) {
			on(graphics);
			guillotine(graphics);
			off(graphics);
		}

		private void drawBody(GuiGraphicsExtractor graphics) {
			on(graphics);
			List<Piece> pieces = new ArrayList<>();
			Boxes3D.humanoid(pieces, graphics, camera, body(), limbs(t), ZOMBIE, DIAMOND, false, 0xFFFFFF, 1.0F, null);
			pieces.sort(Comparator.comparingDouble(Piece::depth));
			for (Piece piece : pieces) {
				piece.draw().run();
			}
			off(graphics);
		}

		private void drawHeadActor(GuiGraphicsExtractor graphics) {
			on(graphics);
			drawHead(graphics);
			off(graphics);
		}

		private void drawHead(GuiGraphicsExtractor graphics) {
			Basis head = head(t);
			boolean cut = RevenantAnimation.this.off(t);
			head.point(0.0F, 0.0F, 0.0F, p);
			head.point(0.0F, -8.0F, 0.0F, q);
			boolean neckInFront = camera.depth(p[0], p[1], p[2]) > camera.depth(q[0], q[1], q[2]);
			if (cut && !neckInFront) {
				stump(graphics, head);
			}
			int eyes = FxMath.argb(eyes(), 0xFF3A22);
			Boxes3D.box(graphics, camera, head, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, ZOMBIE, 0, 0, false, 0xFFFFFF, 1.0F, face -> {
				Paint.fill(face, 1, 4, 3, 5, eyes);
				Paint.fill(face, 5, 4, 7, 5, eyes);
			});
			if (cut && neckInFront) {
				stump(graphics, head);
			}
		}

		/** What is left of the neck under the head: a finger's breadth, its cut and a bit of bone. */
		private void stump(GuiGraphicsExtractor graphics, Basis head) {
			Boxes3D.box(graphics, camera, head, -2.0F, 0.0F, -2.0F, 4, 1, 4, 0.0F, ZOMBIE, 40, 28, false, 0xFFFFFF, 1.0F, null);
			float[] normal = head.y;
			head.point(0.0F, 1.0F, 0.0F, p);
			if (camera.sees(p[0], p[1], p[2], normal[0], normal[1], normal[2])) {
				camera.face(graphics, cap(head, 2.0F), 0xFF000000 | FLESH);
				camera.face(graphics, cap(head, 0.8F), 0xFF000000 | BONE);
			}
		}

		private float[][] cap(Basis head, float half) {
			float[][] corners = new float[4][3];
			for (int i = 0; i < 4; i++) {
				head.point(i == 0 || i == 3 ? -half : half, 1.02F, i < 2 ? -half : half, corners[i]);
			}
			return corners;
		}

		/** How bright its eyes burn: they go out after the head came off. */
		private float eyes() {
			float glow = 0.72F + 0.28F * (float) Math.sin(t * 5.0F);
			if (!RevenantAnimation.this.off(t)) {
				return glow;
			}
			float spill = since("SPILL", t);
			if (spill < 0.0F) {
				return glow;
			}
			// Twice they flicker, then they are out.
			return spill > 0.30F ? 0.0F : glow * (Math.sin(spill * 70.0F) > -0.1F ? 1.0F - spill / 0.30F : 0.1F);
		}

		// ----- Between the body and the head -----

		@Override
		public void between(GuiGraphicsExtractor graphics) {
			if (LOW.equals(set)) {
				return;
			}
			on(graphics);
			plate.drawCutout(graphics, plain ? 0xFFFFFFFF : SET);
			guillotine(graphics);
			off(graphics);
		}

		/** What the plate leaves out: the neck, the blade with its rope, and what runs down them. */
		private void guillotine(GuiGraphicsExtractor graphics) {
			float low = bladeLow(t);
			boolean cut = RevenantAnimation.this.off(t);
			if (!cut) {
				Boxes3D.box(graphics, camera, body(), -2.0F, -6.0F, -2.0F, 4, 6, 4, 0.0F, ZOMBIE, 40, 22, false, 0xB8B0A4, 1.0F, null);
			}
			rope(graphics, low);
			bladeShadow(graphics, low);
			// The shutter is open while it falls: it is in many places at once.
			float moved = part == drop ? (low - bladeLow(t - 0.022F)) : part == impact && s < 0.05F ? 0.45F * (s / 0.05F - 1.0F) : 0.0F;
			int copies = Math.abs(moved) > 0.03F ? 7 : 1;
			for (int i = copies - 1; i >= 0; i--) {
				float at = low - (copies == 1 ? 0.0F : moved * i / (copies - 1));
				float alpha = copies == 1 || i == 0 && part == impact ? 1.0F : 0.34F;
				onBlade(graphics, BLADE, -BLADE_SIDE, at + BLADE_ABOVE, BLADE_SIDE, at - BLADE_BELOW, FxMath.argb(alpha, bladeTint()));
			}
			glint(graphics, low);
			if (struck >= 0.0F) {
				streams(graphics, low);
			}
		}

		private int bladeTint() {
			return UP.equals(set) ? 0xC4D0EC : LOW.equals(set) ? 0xA6A8AC : WIDE.equals(set) ? 0xB4BCCC : 0xD0C8BC;
		}

		/** A picture in the plane of the blade, in patches, so the perspective is right within it. */
		private void onBlade(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float left, float top, float right, float bottom, int argb) {
			int columns = 4;
			int rows = 3;
			int tint = Paint.premultiply(argb);
			float[][] above = new float[columns + 1][2];
			float[][] below = new float[columns + 1][2];
			for (int row = 0; row <= rows; row++) {
				for (int i = 0; i <= columns; i++) {
					camera.project(FilmRig.lerp(left, right, i / (float) columns), FilmRig.lerp(top, bottom, row / (float) rows), BLADE_Z, q);
					below[i][0] = q[0];
					below[i][1] = q[1];
				}
				if (row > 0) {
					for (int i = 0; i < columns; i++) {
						Paint.sprite(graphics, sprite.piece(i / (float) columns, (row - 1) / (float) rows, (i + 1) / (float) columns, row / (float) rows), above[i][0],
								above[i][1], above[i + 1][0], above[i + 1][1], below[i + 1][0], below[i + 1][1], below[i][0], below[i][1], tint);
					}
				}
				float[][] swap = above;
				above = below;
				below = swap;
			}
		}

		/** The blade darkens what is right behind and below it. */
		private void bladeShadow(GuiGraphicsExtractor graphics, float low) {
			if (UP.equals(set) || low > 2.6F) {
				return;
			}
			float left = 0.62F;
			float[] a = new float[3];
			float[] b = new float[3];
			camera.project(-left, low + 0.12F, 0.10F, a);
			camera.project(left, low + SLANT + 0.12F, 0.10F, b);
			camera.project(-left, low - 0.16F, 0.10F, p);
			camera.project(left, low + SLANT - 0.16F, 0.10F, q);
			Paint.quad(graphics, a[0], a[1], b[0], b[1], q[0], q[1], p[0], p[1], 0xA0000000, 0xA0000000, 0x00000000, 0x00000000);
		}

		/** The moon runs along the edge once before it falls. */
		private void glint(GuiGraphicsExtractor graphics, float low) {
			float run = part == INTRO ? (t - 0.18F) / 0.26F : part == drop ? s / 0.12F : -1.0F;
			if (run <= 0.0F || run >= 1.0F) {
				return;
			}
			float x = FilmRig.lerp(-0.66F, 0.66F, run);
			camera.project(x, low + 0.05F + SLANT * (x + 0.66F) / 1.32F, BLADE_Z, p);
			float shine = (float) Math.sin(Math.PI * run);
			float size = camera.zoom * p[2];
			Shapes.light(graphics, p[0], p[1], 0.34F * size, FxMath.argb(0.9F * shine, 0xFFFFFF));
			Paint.sprite(graphics, STREAK, p[0], p[1], 2.6F * size, 0.10F * size, -0.12F, FxMath.argb(0.8F * shine, MOONSHINE), true);
		}

		/** From the ring of the blade over the beam and down to the cleat; once it snaps its end whips up after the blade. */
		private void rope(GuiGraphicsExtractor graphics, float low) {
			float ring = low + BLADE_RING;
			boolean snapped = part >= drop;
			if (BEAM > ring) {
				float slack = struck < 0.0F ? 0.0F : 0.05F * (float) Math.sin(struck * 17.0F) * (float) Math.exp(-struck * 3.0F);
				strand(graphics, 0.0F, BEAM, 0.02F, slack, (BEAM + ring) / 2.0F, 0.04F, 0.0F, ring, BLADE_Z - 0.10F);
			}
			if (!snapped) {
				strand(graphics, ROPE_X, BEAM, 0.05F, ROPE_X, (BEAM + CLEAT_Y) / 2.0F, 0.06F, ROPE_X, CLEAT_Y, 0.08F);
				return;
			}
			float gone = clock.since(drop, t);
			float end = Math.min(BEAM - 0.35F, CLEAT_Y + (BLADE_UP - low));
			float whip = 0.28F * (float) Math.exp(-gone * 2.2F);
			float lastX = ROPE_X;
			float lastY = BEAM;
			for (int i = 1; i <= 8; i++) {
				float f = i / 8.0F;
				float x = ROPE_X + whip * f * (float) Math.sin(f * 7.0F - gone * 26.0F);
				float y = FilmRig.lerp(BEAM, end, f);
				strand(graphics, lastX, lastY, 0.06F, (lastX + x) / 2.0F, (lastY + y) / 2.0F, 0.06F, x, y, 0.06F);
				lastX = x;
				lastY = y;
			}
		}

		private void strand(GuiGraphicsExtractor graphics, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
			float[] a = new float[3];
			camera.project(x1, y1, z1, p);
			camera.project(x3, y3, z3, q);
			camera.project(x2, y2, z2, a);
			float width = 0.055F * camera.zoom * a[2];
			for (int half = 0; half < 2; half++) {
				float ax = half == 0 ? p[0] : a[0];
				float ay = half == 0 ? p[1] : a[1];
				float bx = half == 0 ? a[0] : q[0];
				float by = half == 0 ? a[1] : q[1];
				Sprites.bar(graphics, ax, ay, bx, by, width, 0xFF2A2018);
				Sprites.bar(graphics, ax - width * 0.12F, ay, bx - width * 0.12F, by, width * 0.62F, 0xFF7A6246);
				// The turns of its strands.
				float length = (float) Math.hypot(bx - ax, by - ay);
				int turns = Math.min(60, (int) (length / Math.max(0.6F, width * 0.9F)));
				for (int i = 0; i < turns; i++) {
					float f = (i + 0.5F) / turns;
					float x = FilmRig.lerp(ax, bx, f);
					float y = FilmRig.lerp(ay, by, f);
					Sprites.bar(graphics, x - width * 0.40F, y + width * 0.22F, x + width * 0.36F, y - width * 0.22F, width * 0.20F, 0xFF3A2C1E);
				}
			}
		}

		// ----- Sauce -----

		/** Its colour in the light of the shot; {@code deep} from 0 to 1 is darker. */
		private int sauce(float deep) {
			int color = FxMath.mix(SAUCE, SAUCE_DARK, deep);
			return 0xFF000000 | (LOW.equals(set) ? FxMath.mix(color, 0x10201C, part >= reveal ? 0.55F : 0.42F) : FxMath.mix(color, 0x3A2408, 0.22F));
		}

		/** It bursts out where the blade went through and runs down the steel and the wood. */
		private void streams(GuiGraphicsExtractor graphics, float low) {
			float burst = struck < 0.2F ? struck / 0.2F * 0.3F : 0.3F + 0.7F * FxMath.clamp01((struck - 0.2F) / 2.0F);
			float side = 2.9F * 0.95F * (good ? 0.42F : 0.34F);
			float middle = NECK_Y - 0.02F;
			onBlade(graphics, SPLAT.at(burst), -side / 2.0F, middle + 0.459F * side, side / 2.0F, middle - 0.541F * side, sauce(0.0F));
			int count = good ? 5 : 9;
			for (int i = 0; i < count; i++) {
				float x = -0.27F + 0.54F * (i + 0.5F) / count + 0.03F * (Shapes.hash(i + 810) - 0.5F);
				float begin = 0.08F + 0.22F * Shapes.hash(i + 820);
				float run = FxMath.clamp01((struck - begin) / (1.1F + 0.7F * Shapes.hash(i + 830)));
				if (run <= 0.0F) {
					continue;
				}
				float top = NECK_Y - 0.10F - 0.05F * Shapes.hash(i + 840);
				float bottom = FilmRig.lerp(top, DECK + 0.02F, FilmRig.smooth(run) * (0.55F + 0.45F * Shapes.hash(i + 850)));
				drip(graphics, x, top, bottom, 0.030F + 0.022F * Shapes.hash(i + 860));
			}
			if (!good && struck > 0.35F) {
				// It drips off the lowest corner of the blade.
				for (int i = 0; i < 3; i++) {
					float cycle = (struck * 1.3F + i / 3.0F) % 1.0F;
					float y = low - 1.6F * cycle * cycle;
					if (y > DECK) {
						drip(graphics, -0.60F + 0.02F * i, y + 0.08F, y, 0.026F);
					}
				}
			}
		}

		/** A thread of sauce that runs down, thick at its end. */
		private void drip(GuiGraphicsExtractor graphics, float x, float top, float bottom, float radius) {
			camera.project(x, top, BLADE_Z + 0.02F, p);
			camera.project(x, bottom, BLADE_Z + 0.02F, q);
			float r = radius * camera.zoom * q[2];
			float height = Math.max(q[1] - p[1], r * 1.5F);
			Paint.sprite(graphics, TEAR, q[0] - 1.1F * r, q[1] - height, q[0] + 1.1F * r, q[1] + r * 0.9F, sauce(0.0F));
		}

		/** It spreads over the boards under the lunette. */
		private void puddle(GuiGraphicsExtractor graphics) {
			float grown = FxMath.clamp01((struck - 0.25F) / (good ? 1.0F : 1.5F));
			if (grown <= 0.0F) {
				return;
			}
			camera.project(-0.05F, DECK + 0.01F, 0.34F, p);
			float width = 2.9F * (0.20F + 0.42F * FxMath.easeOutCubic(grown)) * camera.zoom * p[2];
			float height = width * 0.75F * 0.42F;
			Paint.sprite(graphics, CROWN.at(1.0F), p[0] - width / 2.0F, p[1] - 0.674F * height, p[0] + width / 2.0F, p[1] + 0.326F * height, sauce(0.0F));
		}

		/** What the head left on the path. */
		private void trail(GuiGraphicsExtractor graphics) {
			float reached = FilmRig.lerp(LAND_Z, REST_Z, rolled(t));
			for (int i = 0; i < 4; i++) {
				float z = 2.90F + 0.08F * i;
				if (reached > z) {
					blot(graphics, REST_X * 0.7F - 0.10F + 0.16F * Shapes.hash(i + 870), GROUND + 0.01F, z, 0.03F + 0.05F * Shapes.hash(i + 880));
				}
			}
		}

		/** A flat drop lying on the ground. */
		private void blot(GuiGraphicsExtractor graphics, float x, float y, float z, float radius) {
			camera.project(x, y, z, p);
			float r = radius * camera.zoom * p[2];
			Paint.sprite(graphics, BLOB, p[0] - 1.6F * r, p[1] - 0.42F * r, p[0] + 1.6F * r, p[1] + 0.42F * r, sauce(0.0F));
		}

		/** The puddle at the neck of the head on the path. */
		private void headSauce(GuiGraphicsExtractor graphics) {
			float since = since("SPILL", t);
			if (since <= 0.0F) {
				return;
			}
			float grown = FxMath.easeOutCubic(FxMath.clamp01(since / 0.9F));
			camera.project(REST_X - 0.40F, GROUND + 0.01F, REST_Z + 0.05F, p);
			float width = 2.9F * (0.08F + 0.17F * grown) * camera.zoom * p[2];
			float height = width * 0.75F * 0.40F;
			Paint.sprite(graphics, CROWN.at(1.0F), p[0] - width / 2.0F, p[1] - 0.674F * height, p[0] + width / 2.0F, p[1] + 0.326F * height, sauce(0.0F));
		}

		/** Drops that fly from a point: drawn out along their way, flat blots where they land. */
		private void spray(GuiGraphicsExtractor graphics, int seed, int count, float x, float y, float z, float since, float ground, float power, float up) {
			for (int i = 0; i < count; i++) {
				int n = seed + i * 6;
				float late = 0.05F * Shapes.hash(n);
				float age = since - late;
				if (age <= 0.0F) {
					continue;
				}
				double around = Math.PI * 2.0 * Shapes.hash(n + 1);
				float force = power * (0.25F + 0.75F * Shapes.hash(n + 2));
				float vx = (float) Math.cos(around) * force;
				float vz = (float) Math.sin(around) * force * 0.6F + power * 0.25F;
				float vy = up * (0.35F + 0.65F * Shapes.hash(n + 3));
				float radius = 0.006F + 0.026F * Shapes.hash(n + 4) * Shapes.hash(n + 5);
				float lands = (vy + (float) Math.sqrt(vy * vy + 2.0F * 9.8F * Math.max(0.0F, y - ground))) / 9.8F;
				if (age >= lands) {
					float px = x + vx * lands;
					float pz = z + vz * lands;
					if (ground < DECK || pz < 1.85F && Math.abs(px) < 2.2F) {
						blot(graphics, px, ground + 0.01F, pz, radius * 1.5F);
					}
					continue;
				}
				float startX = x + 0.22F * (Shapes.hash(n + 5) - 0.5F);
				float startY = y + 0.22F * (Shapes.hash(n + 4) - 0.5F);
				camera.project(startX + vx * age, startY + vy * age - 4.9F * age * age, z + vz * age, p);
				float before = Math.max(0.0F, age - 0.02F);
				camera.project(startX + vx * before, startY + vy * before - 4.9F * before * before, z + vz * before, q);
				float dx = p[0] - q[0];
				float dy = p[1] - q[1];
				float size = radius * camera.zoom * p[2];
				float length = 3.0F * size + (float) Math.hypot(dx, dy) * 1.1F;
				Paint.sprite(graphics, TEAR, p[0], p[1], 2.2F * size, length, (float) (Math.atan2(dy, dx) - Math.PI / 2.0),
						sauce(Shapes.hash(n + 5)), false);
			}
		}

		// ----- In front of the actors -----

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (part < reveal) {
				gaze(graphics);
			}
			if (part == drop) {
				scrape(graphics);
			}
			if (part == impact || !good && part < reveal) {
				if (good) {
					spray(graphics, 2000, 90, 0.0F, NECK_Y, 0.24F, struck, DECK + 0.01F, 3.1F, 3.6F);
				} else {
					spray(graphics, 2600, 26, 0.0F, NECK_Y + 0.05F, 0.24F, struck, DECK + 0.01F, 1.2F, 2.0F);
					strike(graphics);
				}
				dust(graphics);
				if (good && s > LANDED) {
					spray(graphics, 3100, 22, 0.0F, DECK + 0.05F, LAND_Z, s - LANDED, DECK + 0.01F, 1.2F, 1.6F);
				}
			}
			if ("SPILL".equals(clock.phaseAt(t))) {
				spray(graphics, 3600, 46, REST_X - 0.30F, 0.24F, REST_Z, s - 0.10F, GROUND, 0.9F, 3.0F);
				comet(graphics);
			} else if (!good && part > impact && part < reveal) {
				glimmer(graphics);
			}
			mist(graphics, 1);
			off(graphics);
			onStage(graphics);
			FilmDrop.embers(graphics, EMBERS, t, part >= reveal ? 24 : 14, part >= reveal ? clock.revealVisibility(t) : 0.7F);
			off(graphics);
		}

		/** Its eyes are the only red in the picture. */
		private void gaze(GuiGraphicsExtractor graphics) {
			Basis head = head(t);
			head.point(0.0F, -4.0F, -4.1F, p);
			float[] forward = head.z;
			if (!camera.sees(p[0], p[1], p[2], -forward[0], -forward[1], -forward[2])) {
				return;
			}
			float glow = eyes();
			for (int side = -1; side <= 1; side += 2) {
				head.point(side * 2.0F, -3.5F, -4.1F, p);
				camera.project(p[0], p[1], p[2], q);
				float size = camera.zoom * q[2];
				Shapes.light(graphics, q[0], q[1], 0.13F * size, FxMath.argb(0.42F * glow, 0xFF3A18));
				Shapes.light(graphics, q[0], q[1], 0.32F * size, FxMath.argb(0.08F * glow, 0xFF2A10));
			}
		}

		/** The iron shoes strike sparks from the posts while the blade falls. */
		private void scrape(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 70; i++) {
				float born = clock.length(drop) * (0.08F + 0.92F * Shapes.hash(i * 5 + 1500));
				float age = s - born;
				float own = 0.10F + 0.16F * Shapes.hash(i * 5 + 1501);
				if (age < 0.0F || age > own) {
					continue;
				}
				float side = i % 2 == 0 ? -0.72F : 0.72F;
				float y = bladeLow(clock.start(drop) + born) + (i % 4 < 2 ? 1.1F : 0.75F);
				spark(graphics, side, y, 0.14F, (side > 0.0F ? 1.0F : -1.0F) * (0.6F + 2.4F * Shapes.hash(i * 5 + 1502)), 1.5F + 4.5F * Shapes.hash(i * 5 + 1503),
						0.4F + 2.2F * Shapes.hash(i * 5 + 1504), age, own, HOT, COLD);
			}
		}

		/** Steel on bone: a fountain of sparks where the blade got stuck. */
		private void strike(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 120; i++) {
				float own = 0.25F + 0.55F * Shapes.hash(i * 5 + 1900);
				if (struck > own) {
					continue;
				}
				double around = Math.PI * 2.0 * Shapes.hash(i * 5 + 1901);
				float force = 0.8F + 4.6F * Shapes.hash(i * 5 + 1902);
				spark(graphics, -0.1F + 0.2F * Shapes.hash(i * 5 + 1903), NECK_Y + 0.08F, 0.24F, (float) Math.cos(around) * force, (float) Math.sin(around) * force + 1.4F,
						1.2F * Shapes.hash(i * 5 + 1904), struck, own, HOT, COLD);
			}
			float flash = 1.0F - FxMath.clamp01(struck / 0.16F);
			camera.project(0.0F, NECK_Y + 0.08F, 0.2F, p);
			Shapes.light(graphics, p[0], p[1], 1.6F * camera.zoom * flash, FxMath.argb(flash, 0xFFE0A0));
		}

		/** Dust that the blow shakes out of the boards and the lunette. */
		private void dust(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 9; i++) {
				float side = i % 2 == 0 ? -1.0F : 1.0F;
				float own = 0.7F + 0.5F * Shapes.hash(i * 4 + 1700);
				float f = struck / own;
				if (f >= 1.0F) {
					continue;
				}
				float out = FxMath.easeOutCubic(f);
				float y = i < 5 ? DECK + 0.12F + 0.30F * out : 2.25F + 0.15F * out;
				camera.project(side * (0.25F + 0.95F * out * (0.4F + 0.6F * Shapes.hash(i * 4 + 1701))), y, 0.25F + 0.2F * Shapes.hash(i * 4 + 1702), p);
				float size = (0.7F + 1.5F * out) * camera.zoom * p[2];
				Paint.sprite(graphics, SMOKE.at(0.15F + 0.8F * f), p[0], p[1], size, size, i * 1.3F, FxMath.argb(0.13F * (1.0F - f), 0x9C8A74), false);
			}
		}

		/** The drop shoots out of the neck as a bright point and climbs to the middle of the picture. */
		private void comet(GuiGraphicsExtractor graphics) {
			float glow = FxMath.clamp01(s / 0.12F);
			camera.project(REST_X - 0.30F, 0.24F, REST_Z, p);
			float fromX = p[0];
			float fromY = p[1];
			int color = prize.color();
			Shapes.light(graphics, fromX, fromY, (6.0F + 20.0F * glow) * (1.0F - 0.6F * u), FxMath.argb(0.8F * glow, color));
			float fly = (s - 0.12F) / (clock.length(part) - 0.12F);
			if (fly <= 0.0F) {
				return;
			}
			float toX = pictureX(W / 2.0F);
			float toY = pictureY(prize.y());
			for (int i = 14; i >= 0; i--) {
				float f = fly - i * 0.022F;
				if (f <= 0.0F) {
					continue;
				}
				float e = 1.0F - (1.0F - f) * (1.0F - f);
				float x = FilmRig.lerp(fromX, toX, f) - 26.0F * (float) Math.sin(Math.PI * f);
				float y = FilmRig.lerp(fromY, toY, e) - 10.0F * (float) Math.sin(Math.PI * f);
				float head = 1.0F - i / 15.0F;
				Shapes.light(graphics, x, y, (3.0F + 9.0F * head) * (0.7F + 0.6F * f), FxMath.argb(0.55F * head, color));
				if (i == 0) {
					Shapes.light(graphics, x, y, 6.5F + 5.0F * f, 0xFFFFFFFF);
					Paint.sprite(graphics, STREAK, x, y, 90.0F * f + 20.0F, 3.0F, 0.0F, FxMath.argb(0.7F * f, color), true);
				}
			}
		}

		/** Something shines in the sauce and slides down with it. */
		private void glimmer(GuiGraphicsExtractor graphics) {
			float slide = FilmRig.smooth(FxMath.clamp01((u - 0.15F) / 0.7F));
			camera.project(0.04F * (float) Math.sin(u * 7.0F), FilmRig.lerp(NECK_Y - 0.12F, DECK + 0.08F, slide), 0.28F + 0.5F * slide * slide, p);
			float size = camera.zoom * p[2] * (0.6F + 0.8F * u);
			float beat = 0.8F + 0.2F * (float) Math.sin(t * 16.0F);
			int color = prize.color();
			Shapes.light(graphics, p[0], p[1], 0.36F * size * beat, FxMath.argb(0.9F * u, color));
			Shapes.light(graphics, p[0], p[1], 0.13F * size, FxMath.argb(0.9F * u, 0xFFFFFF));
			Paint.sprite(graphics, STREAK, p[0], p[1], 2.4F * size * u, 0.07F * size, 0.0F, FxMath.argb(0.7F * u * beat, color), true);
		}

		// ----- Over the film -----

		/** Sharp over the picture: the bars, its name with its health, the titles of the drop, the fades. */
		void titles(GuiGraphicsExtractor graphics, SceneFrame on, float fade) {
			on.push(graphics);
			on.clip(graphics);
			bars(graphics, bars());
			if (part >= reveal) {
				prize.titles(graphics);
			} else if (struck < 0.5F) {
				float out = 1.0F - FxMath.clamp01((struck - 0.25F) / 0.25F);
				float y = BARS + 6.0F;
				FilmDrop.credit(graphics, font, "REVENANT HORROR", 160.0F, y, 0.7F, 2.5F, t - 0.04F, 0xFFD8CC, out);
				// Its health is gone in a blink when the blade hits.
				float health = 1.0F - FxMath.clamp01(struck / 0.12F);
				float shown = out * FxMath.clamp01((t - 0.08F) / 0.2F);
				Paint.rect(graphics, 118.0F, y + 9.0F, 202.0F, y + 10.4F, FxMath.argb(0.55F * shown, 0x000000));
				Paint.fillAcross(graphics, 118.0F, y + 9.0F, 118.0F + 84.0F * health, y + 10.4F, FxMath.argb(shown, 0xC02818), FxMath.argb(shown, 0xFF6A4A));
			}
			if (!good && part < reveal && struck > 0.4F) {
				FilmDrop.credit(graphics, font, Component.translatable("rngdropfx.revenant.stuck").getString(), 160.0F, BARS + 6.0F, 0.8F, 2.0F, struck - 0.4F, SAUCE_LIGHT,
						1.0F);
			}
			if (fade > 0.01F) {
				Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(fade, 0x000000));
			}
			on.unclip(graphics);
			on.pop(graphics);
		}
	}
}
