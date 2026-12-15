package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.fx.Boxes3D.Basis;
import dev.rngdropfx.fx.Boxes3D.Piece;
import dev.rngdropfx.fx.Boxes3D.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * A Revenant Horror drop as a short 3D film on a graveyard at night. The Revenant, in diamond
 * armour, lies on the bench of a guillotine with its head through the lunette and glares at you
 * with red eyes. A drum roll; the camera looks up at the trembling blade, at the Revenant's face,
 * at you raising your sword at the rope. You cut the rope and the blade falls.
 *
 * <p>A good drop: the head comes off, falls, bounces, rolls off the scaffold towards the camera and
 * the drop rolls out of it. A poor drop: the blade gets stuck in the neck with a clang, the head
 * stays on and green zombie sauce runs down the guillotine; the drop slides out with it.
 */
final class RevenantAnimation implements HudAnimation {
	private static final String[] GOOD_PARTS = {"INTRO", "SETUP", "TENSION", "DROP", "CUT", "ROLL", "SPILL", "REVEAL", "OUTRO"};
	private static final float[] GOOD_LENGTHS = {0.6F, 1.0F, 1.3F, 0.3F, 0.7F, 0.9F, 0.7F, 3.0F, 0.5F};
	private static final String[] POOR_PARTS = {"INTRO", "SETUP", "TENSION", "DROP", "CLANG", "OOZE", "REVEAL", "OUTRO"};
	private static final float[] POOR_LENGTHS = {0.6F, 1.0F, 1.3F, 0.28F, 0.6F, 1.5F, 2.6F, 0.5F};

	// ----- Textures -----

	private static final Skin ZOMBIE = new Skin(Sprites.ZOMBIE, 64, 64);
	private static final Boxes3D.Armor DIAMOND = new Boxes3D.Armor(
			new Skin(Identifier.withDefaultNamespace("textures/entity/equipment/humanoid/diamond.png"), 64, 32),
			new Skin(Identifier.withDefaultNamespace("textures/entity/equipment/humanoid_leggings/diamond.png"), 64, 32));
	private static final Skin PLANKS = block("dark_oak_planks");
	private static final Skin LOG = block("stripped_dark_oak_log");
	private static final Skin LOG_TOP = block("stripped_dark_oak_log_top");
	private static final Skin SPRUCE = block("spruce_planks");
	private static final Skin IRON = block("iron_block");
	private static final Skin GRASS = block("grass_block_top");
	private static final Skin PODZOL = block("podzol_top");
	private static final Skin COARSE = block("coarse_dirt");
	private static final Skin STONE = block("stone_bricks");
	private static final Skin MOSSY = block("mossy_stone_bricks");
	private static final Skin COBBLE = block("mossy_cobblestone");
	private static final Skin DEAD_BUSH = block("dead_bush");

	/** Moonlight: everything a little dark and blue. */
	private static final int NIGHT = 0xB2BAD6;
	private static final int GRASS_TINT = 0x4E6E36;

	// ----- The world, in blocks -----

	private static final float PLATFORM_TOP = 0.5F;
	private static final float BENCH_TOP = 0.95F;
	/** The middle of the Revenant's body as it lies on the bench, and where its shoulders meet the lunette. */
	private static final float BODY_Y = BENCH_TOP + 0.125F;
	private static final float NECK_Z = 0.36F;
	private static final float HOLE = 0.16F;
	private static final float POST_IN = 0.55F;
	private static final float POST_OUT = 0.8F;
	private static final float POST_TOP = 4.4F;
	/** The lowest point of the blade's slanted edge: raised, after the cut, stuck in the neck. */
	private static final float BLADE_UP = 3.3F;
	private static final float BLADE_CUT = 0.52F;
	private static final float BLADE_STUCK = 1.12F;
	private static final float BLADE_Z = 0.1F;
	/** Where the rope is tied on the right post, and where you stand to cut it. */
	private static final float CLEAT_X = 0.85F;
	private static final float CLEAT_Y = 1.55F;
	private static final float CLEAT_Z = 0.05F;
	private static final float[] PLAYER_START = {1.7F, 1.15F};
	private static final float[] PLAYER_ROPE = {1.32F, 0.3F};
	/** The head's attached turn: looking out of the lunette, a little towards the left. */
	private static final float HEAD_PITCH = (float) -Math.PI / 2.0F;
	private static final float HEAD_TURN = 0.35F;
	/** Where the head starts to roll, and where it stops: one and three quarter turns later its neck faces the camera. */
	private static final float ROLL_START_Z = NECK_Z + 0.4F;
	private static final float HEAD_REST_Z = 2.37F;
	/** Gravestones: x, z, height, kind (0 stone bricks, 1 mossy with a cross, 2 low cobblestone). */
	private static final float[][] GRAVES = {{-4.4F, -3.2F, 1.0F, 1}, {-2.6F, -4.8F, 0.8F, 0}, {3.4F, -3.6F, 1.1F, 0}, {5.0F, -1.0F, 0.7F, 2},
			{-5.4F, 0.6F, 0.9F, 0}, {4.6F, 2.4F, 1.0F, 1}, {-3.8F, 3.2F, 0.7F, 2}, {1.6F, -5.4F, 1.2F, 1}, {-6.2F, -5.2F, 0.9F, 0},
			{6.2F, -5.0F, 0.8F, 2}};
	private static final float[][] BUSHES = {{-2.8F, -1.8F}, {2.9F, 1.6F}, {-1.6F, 2.6F}, {3.8F, -1.9F}, {-4.6F, 1.6F}, {0.8F, -3.6F}};

	private static final int SAUCE = 0x6CC23A;
	private static final int SAUCE_DARK = 0x3B7A1E;
	private static final int SAUCE_LIGHT = 0xB8F07A;
	private static final int STEEL = 0xA8B2C0;
	private static final int LANTERN = 0xFFB040;
	private static final float LETTERBOX = 12.0F;

	private final DropEvent event;
	private final int dropNumber;
	private final boolean good;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final int drop;
	private final int impact;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;

	private boolean groaned;
	private int drums;
	private boolean swung;
	private boolean released;
	private boolean hit;
	private boolean bounced;
	private boolean spilled;
	private boolean oozed;
	private boolean revealed;
	private boolean impactBurst;
	private boolean revealBurst;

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
		this.clock = good
				? new SceneClock(GOOD_PARTS, GOOD_LENGTHS, 7, 2.2F)
				: new SceneClock(POOR_PARTS, POOR_LENGTHS, 6, 1.8F);
		this.drop = clock.indexOf("DROP");
		this.impact = clock.indexOf(good ? "CUT" : "CLANG");
	}

	private static Skin block(String name) {
		return new Skin(Identifier.withDefaultNamespace("textures/block/" + name + ".png"), 16, 16);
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
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	private float since(String part, float t) {
		int index = clock.indexOf(part);
		return index < 0 ? -1.0F : clock.since(index, t);
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		this.fallback = event.category().icon().copy();
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.4F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		if (!RngConfig.get().sounds || clock.partAt(t) > clock.indexOf("REVEAL")) {
			return;
		}
		if (!groaned && since("SETUP", t) >= 0.3F) {
			groaned = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_AMBIENT, 0.6F, 0.8F);
		}
		float tension = since("TENSION", t);
		if (tension >= 0.0F && clock.partAt(t) == clock.indexOf("TENSION")) {
			// A drum roll that gets faster and louder.
			float f = clock.local(clock.indexOf("TENSION"), t);
			int beats = (int) (tension * (7.0F + 16.0F * f));
			while (drums < beats) {
				drums++;
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_SNARE.value(), 1.0F, 0.25F + 0.5F * f);
			}
		}
		if (!swung && clock.since(drop, t) >= 0.0F) {
			swung = true;
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.7F);
		}
		if (!released && clock.since(drop, t) >= 0.07F) {
			released = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ITEM_BREAK.value(), 0.7F, 0.7F);
		}
		if (!hit && clock.since(impact, t) >= 0.0F) {
			hit = true;
			if (good) {
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 0.9F);
				SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_STRONG, 0.7F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_DEATH, 0.8F, 0.8F);
			} else {
				SoundScheduler.playNow(minecraft, SoundEvents.ANVIL_LAND, 1.4F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_HURT, 0.7F, 0.7F);
			}
		}
		if (good) {
			if (!bounced && since("CUT", t) >= 0.36F) {
				bounced = true;
				SoundScheduler.playNow(minecraft, SoundEvents.ROOTED_DIRT_BREAK, 0.6F, 0.9F);
			}
			if (!spilled && since("SPILL", t) >= 0.1F) {
				spilled = true;
				SoundScheduler.playNow(minecraft, SoundEvents.ITEM_PICKUP, 0.6F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 1.2F, 0.5F);
			}
		} else if (!oozed && since("OOZE", t) >= 0.0F) {
			oozed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 0.6F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.ZOMBIE_AMBIENT, 1.3F, 0.6F);
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playNow(minecraft, good ? SoundEvents.TOTEM_USE : SoundEvents.EXPERIENCE_ORB_PICKUP, good ? 1.1F : 0.8F, good ? 0.4F : 0.6F);
			if (good && sounds != null) {
				sounds.playJackpot();
			}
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
		return clock.phaseAt(time());
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	// ----- Where everything is -----

	private static float radians(float degrees) {
		return degrees * (float) Math.PI / 180.0F;
	}

	private static float easeInOut(float x) {
		x = FxMath.clamp01(x);
		return x * x * (3.0F - 2.0F * x);
	}

	private static float lerp(float a, float b, float f) {
		return a + (b - a) * f;
	}

	/** The lowest point of the blade's edge. */
	private float bladeLow(float t) {
		float sinceDrop = clock.since(drop, t) - 0.07F;
		if (sinceDrop < 0.0F) {
			// It trembles more and more during the drum roll.
			float tension = since("TENSION", t);
			float tremble = tension >= 0.0F ? (float) Math.sin(t * 50.0F) * 0.03F * clock.local(clock.indexOf("TENSION"), t) : 0.0F;
			return BLADE_UP + tremble;
		}
		float end = good ? BLADE_CUT : BLADE_STUCK;
		float f = FxMath.clamp01(sinceDrop / (clock.length(drop) - 0.07F));
		float low = BLADE_UP + (end - BLADE_UP) * f * f;
		float sinceImpact = clock.since(impact, t);
		if (!good && sinceImpact >= 0.0F) {
			// Stuck: it jumps back a little and settles.
			low = end + 0.18F * (float) Math.sin(Math.PI * FxMath.clamp01(sinceImpact / 0.25F)) * (1.0F - FxMath.clamp01(sinceImpact / 0.5F));
		}
		return low;
	}

	/** You: x, z, facing. */
	private float[] player(float t, Camera3D camera) {
		float setup = clock.local(clock.indexOf("SETUP"), t);
		int part = clock.partAt(t);
		float walk = part < clock.indexOf("SETUP") ? 0.0F : easeInOut((setup - 0.15F) / 0.7F);
		if (part > clock.indexOf("SETUP")) {
			walk = 1.0F;
		}
		float x = lerp(PLAYER_START[0], PLAYER_ROPE[0], walk);
		float z = lerp(PLAYER_START[1], PLAYER_ROPE[1], walk);
		float facing = Camera3D.facing(x, z, CLEAT_X, CLEAT_Z);
		if (clock.since(impact, t) >= 0.15F) {
			// Turning to watch the head (or the sauce).
			float[] look = good ? headCenter(t) : new float[] {0.0F, 0.6F, 0.5F};
			float turn = FxMath.clamp01((clock.since(impact, t) - 0.15F) / 0.3F);
			facing = lerpAngle(facing, Camera3D.facing(x, z, look[0], look[2]), turn);
		}
		if (clock.sinceReveal(t) >= 0.0F) {
			facing = lerpAngle(facing, camera.yaw + (float) Math.PI + 0.45F, FxMath.clamp01(clock.sinceReveal(t) / 0.4F));
		}
		return new float[] {x, z, facing};
	}

	private static float lerpAngle(float a, float b, float f) {
		float d = (float) Math.atan2(Math.sin(b - a), Math.cos(b - a));
		return a + d * f;
	}

	/** The Revenant as it lies on the bench, feet away from the lunette, head through it. */
	private static Basis revenantRoot() {
		return Basis.model(0.0F, BODY_Y, NECK_Z - 1.5F, (float) Math.PI, (float) Math.PI / 2.0F);
	}

	private Boxes3D.Limbs limbs(float t) {
		Boxes3D.Limbs limbs = new Boxes3D.Limbs();
		float cut = good ? since("CUT", t) : -1.0F;
		boolean dead = cut >= 0.0F;
		// It turns its head to glare at you; the arms hang down beside the bench and sway.
		float tension = clock.local(clock.indexOf("TENSION"), t);
		float growl = clock.partAt(t) == clock.indexOf("TENSION") && tension > 0.35F && tension < 0.65F
				? 0.06F * (float) Math.sin(t * 40.0F) : 0.0F;
		limbs.head[0] = HEAD_PITCH + 0.06F * (float) Math.sin(t * 1.1F);
		limbs.head[2] = HEAD_TURN + 0.1F * (float) Math.sin(t * 1.3F) + growl;
		float twitch = dead ? 0.25F * (float) Math.sin(cut * 30.0F) * (1.0F - FxMath.clamp01(cut / 0.6F)) : 0.0F;
		float sway = dead ? 0.0F : 0.08F;
		limbs.rightArm[0] = -1.45F + sway * (float) Math.sin(t * 2.0F) + twitch;
		limbs.rightArm[1] = 0.22F;
		limbs.leftArm[0] = -1.45F + sway * (float) Math.sin(t * 2.0F + 1.7F) - twitch;
		limbs.leftArm[1] = -0.22F;
		limbs.rightLeg[0] = twitch * 0.5F;
		limbs.leftLeg[0] = -twitch * 0.5F;
		if (!good && clock.since(impact, t) >= 0.0F) {
			// Stuck: it thrashes, then tries to look up at you.
			float s = clock.since(impact, t);
			float thrash = 0.3F * (float) Math.sin(s * 26.0F) * (1.0F - FxMath.clamp01(s / 0.8F));
			limbs.rightArm[0] += thrash;
			limbs.leftArm[0] -= thrash;
			limbs.head[2] += 0.12F * (float) Math.sin(s * 34.0F) * (1.0F - FxMath.clamp01(s / 0.5F));
		}
		return limbs;
	}

	private static float glow(float t) {
		return 0.65F + 0.35F * (float) Math.sin(t * 4.0F);
	}

	private static Boxes3D.Decal eyes(float brightness) {
		int color = FxMath.argb(FxMath.clamp01(brightness), 0xFF3020);
		return graphics -> {
			graphics.fill(1, 4, 3, 5, color);
			graphics.fill(5, 4, 7, 5, color);
		};
	}

	/** The head once it is off: where it is and how it is turned. */
	private Basis headAt(float t) {
		Basis attached = revenantRoot().part(0.0F, 0.0F, 0.0F, HEAD_PITCH, 0.0F, HEAD_TURN);
		float[] center = headCenter(t);
		float angle = headAngle(t);
		return attached.turned(1.0F, 0.0F, 0.0F, angle).placed(0.0F, -4.0F, 0.0F, center[0], center[1], center[2]);
	}

	/** Where the middle of the cut head is: it falls, bounces, rolls off the scaffold and stops. */
	private float[] headCenter(float t) {
		float startZ = NECK_Z;
		float startY = BODY_Y + 0.25F;
		float cut = since("CUT", t);
		float landY = PLATFORM_TOP + 0.25F;
		if (cut < 0.08F) {
			return new float[] {0.0F, startY, startZ};
		}
		if (cut < 0.36F) {
			float f = (cut - 0.08F) / 0.28F;
			return new float[] {0.0F, lerp(startY, landY, f * f), startZ + 0.15F * f};
		}
		float bounceZ = startZ + 0.15F;
		float rollZ = ROLL_START_Z;
		if (clock.partAt(t) == clock.indexOf("CUT")) {
			float f = FxMath.clamp01((cut - 0.36F) / (clock.length(clock.indexOf("CUT")) - 0.36F));
			return new float[] {0.02F * f, landY + 0.28F * (float) Math.sin(Math.PI * f), bounceZ + 0.25F * f};
		}
		float roll = FxMath.easeOutCubic(FxMath.clamp01(since("ROLL", t) / clock.length(clock.indexOf("ROLL"))));
		float z = lerp(rollZ, HEAD_REST_Z, roll);
		// Off the edge of the platform onto the step, then onto the ground.
		float y = landY - 0.25F * FxMath.clamp01((z - 1.4F) / 0.15F) - 0.25F * FxMath.clamp01((z - 1.9F) / 0.15F);
		return new float[] {0.02F + 0.06F * roll, y, z};
	}

	/** How far the head has turned over (around the world's x axis) since it came off. */
	private float headAngle(float t) {
		float cut = since("CUT", t);
		if (cut < 0.08F) {
			return 0.0F;
		}
		if (cut < 0.36F) {
			return 0.6F * (cut - 0.08F) / 0.28F;
		}
		if (clock.partAt(t) == clock.indexOf("CUT")) {
			return 0.6F + 0.8F * FxMath.clamp01((cut - 0.36F) / (clock.length(clock.indexOf("CUT")) - 0.36F));
		}
		float[] center = headCenter(t);
		float rolled = center[2] - ROLL_START_Z;
		return 1.4F + rolled / 0.25F;
	}

	/** The drop as it rolls out of the head's neck towards the camera: x, y, z and its turn. */
	private float[] spilledDrop(float f) {
		float roll = FxMath.easeOutCubic(FxMath.clamp01((f - 0.15F) / 0.85F));
		return new float[] {0.12F + 0.45F * roll, 0.2F, HEAD_REST_Z + 0.32F + 0.55F * roll, -roll * 4.0F};
	}

	/** The drop as it slides down the lunette in the sauce: x, y, z. */
	private static float[] slidDrop(float f) {
		float eased = f * f;
		return new float[] {0.05F * (float) Math.sin(f * 6.0F), lerp(BODY_Y - 0.1F, PLATFORM_TOP + 0.12F, eased), lerp(0.2F, 0.45F, eased)};
	}

	private Camera3D camera(float t) {
		int part = clock.partAt(t);
		String name = clock.phaseAt(t);
		Camera3D camera;
		float shake = 0.0F;
		if (part == clock.indexOf("INTRO")) {
			float u = FxMath.easeOutCubic(clock.local(part, t));
			camera = new Camera3D(0.0F, 1.6F, -0.3F, radians(-100.0F + 26.0F * u), radians(26.0F - 10.0F * u), 0.0F, 11.0F + 5.0F * u, 160.0F, 98.0F);
		} else if (part == clock.indexOf("SETUP")) {
			float u = easeInOut(clock.local(part, t));
			camera = new Camera3D(0.2F, 1.3F, -0.5F, radians(-76.0F + 30.0F * u), radians(14.0F - 3.0F * u), 0.0F, 20.0F + 5.0F * u, 160.0F, 100.0F);
		} else if (part == clock.indexOf("TENSION")) {
			float s = clock.since(part, t);
			if (s < 0.45F) {
				// Up at the blade, trembling over the moon.
				float u = s / 0.45F;
				camera = new Camera3D(0.0F, BLADE_UP + 0.5F, 0.2F, radians(-12.0F + 8.0F * u), radians(-12.0F), radians(3.0F), 36.0F + 6.0F * u,
						160.0F, 96.0F);
			} else if (s < 0.85F) {
				// Close on the Revenant's face.
				float u = (s - 0.45F) / 0.4F;
				camera = new Camera3D(0.0F, BODY_Y + 0.25F, NECK_Z, radians(-16.0F + 8.0F * u), radians(6.0F), 0.0F, 72.0F + 10.0F * u, 160.0F, 92.0F);
			} else {
				// You, sword raised at the rope.
				float u = (s - 0.85F) / 0.45F;
				camera = new Camera3D(1.05F, 1.5F, 0.3F, radians(8.0F + 8.0F * u), radians(6.0F), 0.0F, 40.0F + 4.0F * u, 150.0F, 96.0F);
			}
		} else if (part == drop) {
			camera = new Camera3D(0.3F, 2.0F, 0.0F, radians(-40.0F), radians(8.0F), 0.0F, 22.0F, 160.0F, 96.0F);
		} else if ("CUT".equals(name)) {
			float[] head = headCenter(t);
			float u = clock.local(part, t);
			camera = new Camera3D(head[0], head[1] + 0.35F, head[2], radians(-32.0F + 10.0F * u), radians(10.0F), 0.0F, 32.0F, 160.0F, 100.0F);
		} else if ("ROLL".equals(name) || "SPILL".equals(name)) {
			float[] head = headCenter(t);
			float u = clock.local(part, t);
			boolean spill = "SPILL".equals(name);
			float yaw = spill ? -6.0F - 8.0F * u : -22.0F + 16.0F * u;
			camera = new Camera3D(head[0], head[1] + 0.15F, head[2] + (spill ? 0.3F : 0.0F), radians(yaw), radians(spill ? 9.0F : 5.0F), 0.0F,
					spill ? 52.0F + 8.0F * u : 48.0F, 160.0F, 104.0F);
		} else if ("CLANG".equals(name)) {
			camera = new Camera3D(0.0F, BODY_Y + 0.15F, 0.2F, radians(-30.0F), radians(8.0F), 0.0F, 46.0F, 160.0F, 96.0F);
		} else if ("OOZE".equals(name)) {
			float u = easeInOut(clock.local(part, t));
			camera = new Camera3D(0.0F, lerp(BODY_Y, 0.8F, u), lerp(0.2F, 0.35F, u), radians(-30.0F + 14.0F * u), radians(10.0F + 4.0F * u), 0.0F,
					lerp(46.0F, 36.0F, u), 160.0F, 98.0F);
		} else {
			float v = FxMath.easeOutCubic(FxMath.clamp01(clock.since(clock.indexOf("REVEAL"), t) / 3.0F));
			camera = new Camera3D(0.4F, 1.3F, 0.8F, radians(-8.0F - 10.0F * v), radians(12.0F), 0.0F, 24.0F, 160.0F, 106.0F);
		}
		float sinceImpact = clock.since(impact, t);
		if (sinceImpact >= 0.0F && sinceImpact < 0.35F) {
			shake = 3.0F * (1.0F - sinceImpact / 0.35F);
		}
		if (shake <= 0.0F) {
			return camera;
		}
		int frame = (int) (t * 60.0F);
		return camera.shaken(shake * (Shapes.hash(frame) - 0.5F) * 2.0F, shake * (Shapes.hash(frame + 5) - 0.5F));
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		RngConfig config = RngConfig.get();
		float cover = clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		frame.drawBackdrop(graphics, cover, SAUCE);
		Minecraft minecraft = Minecraft.getInstance();
		Camera3D camera = camera(t);
		float sinceImpact = clock.since(impact, t);

		frame.push(graphics);
		frame.clip(graphics);
		drawSky(graphics, camera, t, cover);
		drawGround(graphics, camera, t, cover);

		// Gravestones behind the scaffold first, then the scaffold, then everything on and before it by depth.
		float platformDepth = camera.depth(0.0F, 0.25F, -0.6F);
		List<Piece> back = new ArrayList<>();
		List<Piece> pieces = new ArrayList<>();
		for (float[] grave : GRAVES) {
			float depth = camera.depth(grave[0], grave[2] / 2.0F, grave[1]);
			(depth < platformDepth - 1.0F ? back : pieces).add(new Piece(depth, () -> drawGrave(graphics, camera, grave, cover)));
		}
		for (float[] bush : BUSHES) {
			float depth = camera.depth(bush[0], 0.4F, bush[1]);
			(depth < platformDepth - 1.0F ? back : pieces).add(new Piece(depth, () -> drawBush(graphics, camera, bush[0], bush[1], t, cover)));
		}
		back.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : back) {
			piece.draw().run();
		}
		drawScaffold(graphics, camera, cover);

		addGuillotine(pieces, graphics, camera, t, cover);
		addRevenant(pieces, graphics, camera, t, cover);
		// The sauce lies just in front of the lunette: behind the head, under the arms.
		float sauceDepth = camera.depth(0.0F, 0.8F, 0.12F);
		pieces.add(new Piece(sauceDepth, good ? () -> drawGoodSauce(graphics, camera, t, cover) : () -> drawPoorSauce(graphics, camera, t, cover)));
		float[] you = player(t, camera);
		pieces.add(new Piece(camera.depth(you[0], 1.4F, you[1]), () -> drawPlayer(graphics, frame, camera, minecraft, t, you)));
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : pieces) {
			piece.draw().run();
		}

		drawLanternGlow(graphics, camera, t, cover);
		if (good) {
			drawGoodEffects(graphics, camera, t, cover, config, confetti, frame);
		} else {
			drawPoorEffects(graphics, camera, t, cover);
		}
		drawFog(graphics, camera, t, cover, true);
		if (sinceImpact >= 0.0F && sinceImpact < 0.25F && config.screenFlash) {
			float f = 1.0F - sinceImpact / 0.25F;
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.3F * f * cover, good ? 0xFFFFFF : 0xFFE6A0));
		}
		drawNameplate(graphics, font, camera, t, cover);

		float sinceReveal = clock.sinceReveal(t);
		if (sinceReveal >= 0.0F) {
			drawReveal(graphics, font, camera, t, sinceReveal, cover, config, confetti, frame, width);
		}
		drawLetterbox(graphics, t, cover);
		frame.unclip(graphics);
		frame.pop(graphics);

		if (!preview && clock.partAt(t) < clock.indexOf("OUTRO")) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	private static int night(int rgb) {
		return FxMath.mix(0x000000, multiply(rgb, NIGHT), 0.95F);
	}

	private static int multiply(int a, int b) {
		int r = ((a >> 16) & 0xFF) * ((b >> 16) & 0xFF) / 255;
		int g = ((a >> 8) & 0xFF) * ((b >> 8) & 0xFF) / 255;
		int bl = (a & 0xFF) * (b & 0xFF) / 255;
		return (r << 16) | (g << 8) | bl;
	}

	// ----- The graveyard -----

	/** Night sky: a gradient, stars and the moon that turn with the camera, bats crossing the moon. */
	private static void drawSky(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		float horizon = camera.centerY - camera.pitch * 200.0F;
		graphics.fillGradient(0, 0, w, h, FxMath.argb(alpha, 0x05080F), FxMath.argb(alpha, 0x16241E));
		for (int i = 0; i < 90; i++) {
			float x = skyX(camera, Math.PI * 2.0 * Shapes.hash(i * 3 + 51));
			float y = horizon - (0.08F + 0.9F * Shapes.hash(i * 3 + 52)) * 200.0F;
			if (x < -2.0F || x > SceneFrame.WIDTH + 2.0F || y < -2.0F || y > SceneFrame.HEIGHT) {
				continue;
			}
			float twinkle = 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(t * 1.7F + i * 2.1F));
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * twinkle * 0.6F, 0xFFFFFF));
		}
		// The moon, high behind the guillotine.
		float mx = skyX(camera, Math.PI + 0.45);
		float my = horizon - 0.42F * 200.0F;
		Shapes.softDisc(graphics, mx, my, 34.0F, FxMath.argb(0.06F * alpha, 0xE8F0D8), 2);
		Shapes.softDisc(graphics, mx, my, 20.0F, FxMath.argb(0.08F * alpha, 0xE8F0D8), 2);
		Shapes.disc(graphics, mx, my, 12.0F, FxMath.argb(alpha, 0xE6EBD2));
		Shapes.disc(graphics, mx - 4.0F, my - 3.0F, 3.0F, FxMath.argb(alpha * 0.35F, 0xB0B69C));
		Shapes.disc(graphics, mx + 4.0F, my + 4.0F, 2.0F, FxMath.argb(alpha * 0.35F, 0xB0B69C));
		Shapes.disc(graphics, mx + 3.0F, my - 5.0F, 1.4F, FxMath.argb(alpha * 0.3F, 0xB0B69C));
		// Bats circling.
		for (int i = 0; i < 3; i++) {
			double around = t * (0.7 + 0.2 * i) + i * 2.1;
			float bx = mx + (float) Math.cos(around) * (26.0F + 10.0F * i);
			float by = my + (float) Math.sin(around * 1.3) * 10.0F + 6.0F * i;
			float flap = (float) Math.sin(t * 22.0F + i * 1.7F);
			int bat = FxMath.argb(alpha * 0.9F, 0x050608);
			Sprites.triangle(graphics, bx, by, bx - 5.0F, by - 2.5F * flap, bx - 1.5F, by + 0.8F, bat);
			Sprites.triangle(graphics, bx, by, bx + 5.0F, by - 2.5F * flap, bx + 1.5F, by + 0.8F, bat);
			Shapes.disc(graphics, bx, by, 1.1F, bat);
		}
		// Far hills along the horizon.
		int hills = FxMath.argb(alpha, 0x0A120E);
		for (int x = 0; x < w; x += 2) {
			double azimuth = camera.yaw + (x - 160.0F) / 200.0F;
			float top = horizon - 6.0F - 7.0F * (float) (0.5 + 0.5 * Math.sin(azimuth * 3.0)) - 4.0F * (float) Math.sin(azimuth * 7.0 + 1.0);
			graphics.fill(x, Math.round(top), x + 2, Math.round(horizon + 4.0F), hills);
		}
	}

	/** Where a direction in the sky (an angle around the upright axis) lands on the stage. */
	private static float skyX(Camera3D camera, double azimuth) {
		double delta = Math.atan2(Math.sin(azimuth - camera.yaw), -Math.cos(azimuth - camera.yaw));
		return camera.centerX + (float) delta * 200.0F;
	}

	/** The graveyard's ground: dark earth far out, then grass, podzol and coarse dirt block by block. */
	private static void drawGround(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		camera.disc(graphics, 0.0F, -0.01F, 0.0F, 12.0F, 48, FxMath.argb(alpha, 0x101A12));
		int grass = night(GRASS_TINT);
		int earth = night(0xD8D8D8);
		for (int i = -7; i < 7; i++) {
			for (int j = -7; j < 7; j++) {
				float distance = (float) Math.sqrt((i + 0.5F) * (i + 0.5F) + (j + 0.5F) * (j + 0.5F));
				if (distance > 7.2F) {
					continue;
				}
				float fade = alpha * (1.0F - FxMath.clamp01((distance - 5.8F) / 1.4F));
				float pick = Shapes.hash(i * 31 + j * 7 + 400);
				Skin skin = pick < 0.62F ? GRASS : pick < 0.82F ? PODZOL : COARSE;
				Boxes3D.tiled(graphics, camera, i, 0.0F, j, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, skin, skin == GRASS ? grass : earth, fade, 0.0F, 1.0F,
						0.0F);
			}
		}
		drawFog(graphics, camera, t, alpha, false);
	}

	/** Low banks of fog drifting over the ground, behind everything or (thinner) in front. */
	private static void drawFog(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha, boolean front) {
		float[] p = new float[3];
		for (int i = 0; i < 12; i++) {
			float angle = (float) (Math.PI * 2.0 * Shapes.hash(i + 920));
			float radius = 2.0F + 5.0F * Shapes.hash(i + 930);
			float drift = t * (0.15F + 0.1F * Shapes.hash(i + 940));
			float x = (float) Math.cos(angle) * radius + drift;
			float z = (float) Math.sin(angle) * radius;
			boolean near = camera.depth(x, 0.2F, z) > 1.5F;
			if (near != front) {
				continue;
			}
			camera.project(x, 0.25F, z, p);
			float size = camera.zoom * p[2] * (1.2F + 0.8F * Shapes.hash(i + 950));
			graphics.pose().pushMatrix();
			graphics.pose().translate(p[0], p[1]);
			graphics.pose().scale(1.0F, 0.3F);
			graphics.pose().scale(1.6F, 1.0F);
			Shapes.softDisc(graphics, 0.0F, 0.0F, size, FxMath.argb((front ? 0.025F : 0.04F) * alpha, 0xB8D8C8), 3);
			graphics.pose().popMatrix();
		}
	}

	private static void drawGrave(GuiGraphicsExtractor graphics, Camera3D camera, float[] grave, float alpha) {
		float x = grave[0];
		float z = grave[1];
		float h = grave[2];
		int kind = (int) grave[3];
		int tint = night(0xFFFFFF);
		Skin stone = kind == 0 ? STONE : kind == 1 ? MOSSY : COBBLE;
		float half = kind == 2 ? 0.45F : 0.38F;
		// The mound in front of the stone.
		Boxes3D.block(graphics, camera, x - 0.35F, 0.0F, z + 0.13F, x + 0.35F, 0.12F, z + 1.5F, COARSE, COARSE, tint, alpha);
		Boxes3D.block(graphics, camera, x - half, 0.0F, z - 0.11F, x + half, h, z + 0.11F, stone, stone, tint, alpha);
		if (kind == 1) {
			Boxes3D.block(graphics, camera, x - 0.07F, h, z - 0.07F, x + 0.07F, h + 0.55F, z + 0.07F, stone, stone, tint, alpha);
			Boxes3D.block(graphics, camera, x - 0.26F, h + 0.28F, z - 0.07F, x + 0.26F, h + 0.42F, z + 0.07F, stone, stone, tint, alpha);
		}
	}

	/** A dead bush: two crossed pictures, swaying a little. */
	private static void drawBush(GuiGraphicsExtractor graphics, Camera3D camera, float x, float z, float t, float alpha) {
		float sway = 0.05F * (float) Math.sin(t * 1.5F + x);
		int tint = night(0xFFFFFF);
		for (int k = 0; k < 2; k++) {
			float dx = k == 0 ? 0.35F : 0.35F;
			float dz = k == 0 ? 0.35F : -0.35F;
			float[] a = {x - dx + sway, 0.75F, z - dz};
			float[] b = {x + dx + sway, 0.75F, z + dz};
			float[] c = {x - dx, 0.0F, z - dz};
			Boxes3D.quad(graphics, camera, a, b, c, DEAD_BUSH, 0, 0, 16, 16, false, tint, alpha, null);
			Boxes3D.quad(graphics, camera, b, a, new float[] {x + dx, 0.0F, z + dz}, DEAD_BUSH, 0, 0, 16, 16, false, tint, alpha, null);
		}
	}

	/** The wooden scaffold the guillotine stands on, with steps at its front. */
	private static void drawScaffold(GuiGraphicsExtractor graphics, Camera3D camera, float alpha) {
		int tint = night(0xFFFFFF);
		Boxes3D.block(graphics, camera, -2.0F, 0.0F, -2.6F, 2.0F, PLATFORM_TOP, 1.4F, PLANKS, PLANKS, tint, alpha);
		Boxes3D.block(graphics, camera, -0.8F, 0.0F, 1.4F, 0.8F, 0.25F, 1.9F, PLANKS, PLANKS, tint, alpha);
	}

	/** The guillotine: posts, beam, lunette, bench, blade, rope and lanterns, each in depth order. */
	private void addGuillotine(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		int tint = night(0xFFFFFF);
		for (int side = -1; side <= 1; side += 2) {
			float x0 = side < 0 ? -POST_OUT : POST_IN;
			float x1 = side < 0 ? -POST_IN : POST_OUT;
			pieces.add(new Piece(camera.depth((x0 + x1) / 2.0F, 2.4F, 0.0F),
					() -> Boxes3D.block(graphics, camera, x0, PLATFORM_TOP, -0.15F, x1, POST_TOP, 0.15F, LOG, LOG_TOP, tint, alpha)));
			// A brace at the foot of each post.
			float bx0 = side < 0 ? -1.25F : POST_OUT;
			float bx1 = side < 0 ? -POST_OUT : 1.25F;
			pieces.add(new Piece(camera.depth((bx0 + bx1) / 2.0F, 0.7F, 0.0F),
					() -> Boxes3D.block(graphics, camera, bx0, PLATFORM_TOP, -0.12F, bx1, PLATFORM_TOP + 0.3F, 0.12F, LOG, LOG_TOP, tint, alpha)));
		}
		pieces.add(new Piece(camera.depth(0.0F, POST_TOP + 0.2F, 0.0F),
				() -> Boxes3D.block(graphics, camera, -1.05F, POST_TOP, -0.22F, 1.05F, POST_TOP + 0.35F, 0.22F, LOG, LOG_TOP, tint, alpha)));
		// The lunette: a board below the neck, one above it.
		pieces.add(new Piece(camera.depth(0.0F, BODY_Y, -0.02F), () -> {
			Boxes3D.block(graphics, camera, -POST_IN, PLATFORM_TOP, -0.08F, POST_IN, BODY_Y - HOLE, 0.08F, SPRUCE, SPRUCE, tint, alpha);
			Boxes3D.block(graphics, camera, -POST_IN, BODY_Y + HOLE, -0.08F, POST_IN, BODY_Y + HOLE + 0.4F, 0.08F, SPRUCE, SPRUCE, tint, alpha);
		}));
		// The bench the Revenant lies on.
		pieces.add(new Piece(camera.depth(0.0F, 0.72F, -1.3F),
				() -> Boxes3D.block(graphics, camera, -0.2F, PLATFORM_TOP, -2.3F, 0.2F, BENCH_TOP, -0.1F, SPRUCE, SPRUCE, tint, alpha)));
		float low = bladeLow(t);
		pieces.add(new Piece(camera.depth(0.0F, low + 0.5F, BLADE_Z), () -> drawBlade(graphics, camera, t, low, alpha)));
		pieces.add(new Piece(camera.depth(0.4F, 3.0F, CLEAT_Z), () -> drawRope(graphics, camera, t, low, alpha)));
		for (int side = -1; side <= 1; side += 2) {
			float x = side * 0.95F;
			pieces.add(new Piece(camera.depth(x, 4.1F, 0.0F), () -> drawLantern(graphics, camera, x, t, alpha)));
		}
	}

	/** The blade: steel with a slanted edge, an iron weight on top, sauce on its edge once it has cut. */
	private void drawBlade(GuiGraphicsExtractor graphics, Camera3D camera, float t, float low, float alpha) {
		float high = low + 0.32F;
		float top = low + 0.62F;
		int tint = night(0xFFFFFF);
		Boxes3D.block(graphics, camera, -POST_IN, top, BLADE_Z - 0.01F, POST_IN, top + 0.3F, BLADE_Z + 0.1F, IRON, IRON, tint, alpha);
		float shade = camera.facesCamera(0.0F, 0.0F, 1.0F) ? 1.0F : 0.7F;
		camera.face(graphics, new float[][] {{-POST_IN, top, BLADE_Z}, {POST_IN, top, BLADE_Z}, {POST_IN, high, BLADE_Z}, {-POST_IN, low, BLADE_Z}},
				Camera3D.shaded(night(STEEL), shade, alpha));
		// The bevel along the edge, brighter.
		camera.face(graphics, new float[][] {{-POST_IN, low + 0.1F, BLADE_Z + 0.005F}, {POST_IN, high + 0.1F, BLADE_Z + 0.005F},
				{POST_IN, high, BLADE_Z + 0.005F}, {-POST_IN, low, BLADE_Z + 0.005F}}, Camera3D.shaded(0xD8E0EA, shade, alpha));
		camera.line(graphics, -POST_IN, low, BLADE_Z + 0.01F, POST_IN, high, BLADE_Z + 0.01F, 0.6F, FxMath.argb(alpha, 0xFFFFFF));
		if (good && since("CUT", t) >= 0.0F) {
			camera.face(graphics, new float[][] {{-0.3F, low + 0.12F, BLADE_Z + 0.01F}, {0.3F, low + 0.29F, BLADE_Z + 0.01F},
					{0.3F, low + 0.17F, BLADE_Z + 0.01F}, {-0.3F, low, BLADE_Z + 0.01F}}, FxMath.argb(alpha, SAUCE));
		}
		// A glint that runs along the edge while it hangs.
		if (clock.since(drop, t) < 0.0F) {
			float g = (t * 0.6F) % 1.6F;
			if (g < 1.0F) {
				float[] p = new float[3];
				camera.project(lerp(-POST_IN, POST_IN, g), lerp(low, high, g), BLADE_Z + 0.01F, p);
				Shapes.disc(graphics, p[0], p[1], 1.6F * p[2], FxMath.argb(alpha * 0.85F, 0xFFFFFF));
			}
		}
	}

	/** The rope from the blade over the pulley down to the cleat on the right post; cut, it whips away. */
	private void drawRope(GuiGraphicsExtractor graphics, Camera3D camera, float t, float low, float alpha) {
		int rope = FxMath.argb(alpha, night(0xC8B080));
		float top = low + 0.92F;
		float pulley = POST_TOP - 0.08F;
		float cut = clock.since(drop, t) - 0.07F;
		if (cut < 0.0F) {
			camera.line(graphics, 0.0F, top, BLADE_Z - 0.02F, 0.0F, pulley, BLADE_Z - 0.02F, 0.5F, rope);
			camera.line(graphics, 0.0F, pulley, BLADE_Z - 0.02F, CLEAT_X, pulley, CLEAT_Z, 0.5F, rope);
			camera.line(graphics, CLEAT_X, pulley, CLEAT_Z, CLEAT_X, CLEAT_Y, CLEAT_Z, 0.5F, rope);
		} else {
			// The upper end flies up over the pulley, the lower end drops.
			float f = FxMath.clamp01(cut / 0.35F);
			camera.line(graphics, 0.0F, pulley, BLADE_Z - 0.02F, CLEAT_X, pulley, CLEAT_Z, 0.5F, rope);
			camera.line(graphics, CLEAT_X, pulley, CLEAT_Z, CLEAT_X + 0.3F * f, lerp(CLEAT_Y + 0.2F, pulley - 0.3F, f), CLEAT_Z + 0.2F * f, 0.5F, rope);
			camera.line(graphics, CLEAT_X, CLEAT_Y - 0.05F, CLEAT_Z, CLEAT_X + 0.08F * f, lerp(CLEAT_Y - 0.05F, CLEAT_Y - 0.55F, f), CLEAT_Z + 0.1F,
					0.5F, rope);
		}
		// The cleat and the pulley.
		camera.line(graphics, CLEAT_X - 0.05F, CLEAT_Y, CLEAT_Z, CLEAT_X + 0.05F, CLEAT_Y, CLEAT_Z, 1.2F, FxMath.argb(alpha, 0x3A3A44));
		float[] p = new float[3];
		camera.project(0.0F, pulley, BLADE_Z - 0.02F, p);
		Shapes.disc(graphics, p[0], p[1], 2.2F * p[2] * camera.zoom / 24.0F, FxMath.argb(alpha, 0x3A3A44));
	}

	/** A lantern hanging from an end of the beam. */
	private static void drawLantern(GuiGraphicsExtractor graphics, Camera3D camera, float x, float t, float alpha) {
		camera.line(graphics, x, POST_TOP, 0.0F, x, 4.06F, 0.0F, 0.5F, FxMath.argb(alpha, 0x2A2A30));
		camera.box(graphics, x - 0.13F, 3.72F, -0.13F, x + 0.13F, 4.06F, 0.13F, 0x3A3A44, 0x2A2A30, alpha);
		float flicker = 0.85F + 0.15F * (float) Math.sin(t * 13.0F + x * 5.0F);
		float[] p = new float[3];
		camera.project(x, 3.89F, 0.0F, p);
		float size = camera.zoom * p[2] * 0.09F;
		Shapes.disc(graphics, p[0], p[1], size + 0.6F, FxMath.argb(alpha * flicker, LANTERN));
		Shapes.disc(graphics, p[0], p[1], size * 0.55F + 0.3F, FxMath.argb(alpha, 0xFFF0C0));
	}

	private static void drawLanternGlow(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float[] p = new float[3];
		for (int side = -1; side <= 1; side += 2) {
			float flicker = 0.85F + 0.15F * (float) Math.sin(t * 13.0F + side * 4.75F);
			camera.project(side * 0.95F, 3.89F, 0.0F, p);
			Shapes.softDisc(graphics, p[0], p[1], camera.zoom * p[2] * 0.9F, FxMath.argb(0.07F * flicker * alpha, LANTERN), 2);
		}
	}

	// ----- The Revenant and you -----

	private void addRevenant(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		Basis root = revenantRoot();
		Boxes3D.Limbs limbs = limbs(t);
		boolean headOn = !good || since("CUT", t) < 0.0F;
		int tint = 0xD8DEEA;
		float tension = clock.partAt(t) == clock.indexOf("TENSION") ? clock.local(clock.indexOf("TENSION"), t) : 0.0F;
		float brightness = glow(t) + (tension > 0.35F && tension < 0.65F ? 0.5F : 0.0F);
		Boxes3D.humanoid(pieces, graphics, camera, root, limbs, ZOMBIE, DIAMOND, headOn, tint, alpha, eyes(brightness));
		if (!headOn) {
			// The cut neck: green flesh in the collar of the chestplate.
			Basis body = root.part(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
			float[] p = new float[3];
			body.point(0.0F, -1.0F, 0.0F, p);
			pieces.add(new Piece(camera.depth(p[0], p[1], p[2]) + 0.01F, () -> flesh(graphics, camera, body, -1.05F, 3.6F, 1.6F, true, alpha)));
			Basis head = headAt(t);
			float[] c = new float[3];
			head.point(0.0F, -4.0F, 0.0F, c);
			pieces.add(new Piece(camera.depth(c[0], c[1], c[2]), () -> {
				Boxes3D.box(graphics, camera, head, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, ZOMBIE, 0, 0, false, tint, alpha,
						eyes(glow(t) * (1.0F - FxMath.clamp01(since("CUT", t) / 1.4F))));
				flesh(graphics, camera, head, 0.05F, 3.6F, 3.6F, false, alpha);
			}));
		}
	}

	/** Green flesh on a cut: a square in the basis' x-z plane at height {@code y}, facing up (-y) or down (+y) in the basis. */
	private static void flesh(GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, float y, float halfX, float halfZ, boolean up, float alpha) {
		float sign = up ? -1.0F : 1.0F;
		float length = (float) Math.sqrt(basis.y[0] * basis.y[0] + basis.y[1] * basis.y[1] + basis.y[2] * basis.y[2]);
		if (!camera.facesCamera(sign * basis.y[0] / length, sign * basis.y[1] / length, sign * basis.y[2] / length)) {
			return;
		}
		float[][] corners = new float[4][3];
		float[][] local = {{-halfX, -halfZ}, {halfX, -halfZ}, {halfX, halfZ}, {-halfX, halfZ}};
		for (int i = 0; i < 4; i++) {
			basis.point(local[i][0], y, local[i][1], corners[i]);
		}
		camera.face(graphics, corners, FxMath.argb(alpha, SAUCE_DARK));
		for (int i = 0; i < 4; i++) {
			basis.point(local[i][0] * 0.6F, y + sign * 0.02F, local[i][1] * 0.6F, corners[i]);
		}
		camera.face(graphics, corners, FxMath.argb(alpha, SAUCE));
	}

	private void drawPlayer(GuiGraphicsExtractor graphics, SceneFrame frame, Camera3D camera, Minecraft minecraft, float t, float[] you) {
		HumanoidRenderState state = Models3D.player(minecraft);
		if (state == null) {
			return;
		}
		state.ageInTicks = t * 20.0F;
		int part = clock.partAt(t);
		if (part == clock.indexOf("SETUP")) {
			float setup = clock.local(part, t);
			if (setup > 0.15F && setup < 0.85F) {
				state.walkAnimationSpeed = 0.8F;
				state.walkAnimationPos = t * 9.0F;
			}
		}
		float tension = clock.since(clock.indexOf("TENSION"), t);
		float sinceDrop = clock.since(drop, t);
		if (sinceDrop >= 0.0F && sinceDrop < 0.3F) {
			state.attackTime = FxMath.clamp01(sinceDrop / 0.24F);
		} else if (sinceDrop < 0.0F && tension >= 0.85F) {
			mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
		} else if (good && clock.sinceReveal(t) >= 0.0F) {
			mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
		}
		float[] p = new float[3];
		camera.project(you[0], PLATFORM_TOP + 0.9F, you[1], p);
		Models3D.draw(graphics, state, frame.screenX(p[0]), frame.screenY(p[1]), camera.zoom * p[2] * frame.scale, camera.modelRotation(you[2], 0.0F),
				0.9F, 2.2F);
	}

	private static void mainArmPose(HumanoidRenderState state, HumanoidModel.ArmPose pose) {
		if (state.mainArm == HumanoidArm.LEFT) {
			state.leftArmPose = pose;
		} else {
			state.rightArmPose = pose;
		}
	}

	// ----- After the blade -----

	private void drawGoodEffects(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha, RngConfig config, Confetti confetti,
			SceneFrame frame) {
		float cut = since("CUT", t);
		if (cut < 0.0F) {
			return;
		}
		float[] p = new float[3];
		if (!impactBurst) {
			impactBurst = true;
			if (config.confetti) {
				camera.project(0.0F, BODY_Y, NECK_Z, p);
				confetti.burst(frame.screenX(p[0]), frame.screenY(p[1]), 50, new int[] {SAUCE, SAUCE_LIGHT, SAUCE_DARK}, 0.7F);
			}
		}
		// A splash of green from the neck, falling onto the platform.
		float splash = FxMath.clamp01(cut / 0.6F);
		if (splash < 1.0F) {
			for (int i = 0; i < 18; i++) {
				double angle = Math.PI * 2.0 * Shapes.hash(i + 960);
				float out = 0.8F * Shapes.hash(i + 970) * splash;
				float x = (float) Math.cos(angle) * out;
				float z = NECK_Z + 0.1F + Math.abs((float) Math.sin(angle)) * out;
				float y = BODY_Y + 1.6F * splash * (0.5F + Shapes.hash(i + 980)) * 0.5F - 4.0F * splash * splash;
				if (y < PLATFORM_TOP) {
					continue;
				}
				camera.project(x, y, z, p);
				Shapes.disc(graphics, p[0], p[1], 1.4F * p[2] * camera.zoom / 30.0F + 0.4F, FxMath.argb(alpha * (1.0F - splash), SAUCE));
			}
		}
		// The drop rolls out of the head's neck once it lies still.
		float spill = since("SPILL", t);
		if (spill >= 0.0F && clock.sinceReveal(t) < 0.0F) {
			float f = FxMath.clamp01(spill / clock.length(clock.indexOf("SPILL")));
			float[] item = spilledDrop(f);
			camera.project(item[0], item[1], item[2], p);
			float size = 0.45F * camera.zoom * p[2] * FxMath.easeOutBack(FxMath.clamp01(f / 0.3F));
			graphics.pose().pushMatrix();
			graphics.pose().translate(p[0], p[1]);
			graphics.pose().rotate(item[3]);
			dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, 0.0F, 0.0F, size);
			graphics.pose().popMatrix();
			if (f > 0.85F) {
				for (int i = 0; i < 6; i++) {
					double angle = t * 3.0 + Math.PI * 2.0 * i / 6.0;
					Shapes.disc(graphics, p[0] + (float) Math.cos(angle) * size * 0.7F, p[1] + (float) Math.sin(angle) * size * 0.5F, 1.0F,
							FxMath.argb(alpha, 0xFFF3B0));
				}
			}
		}
	}

	private void drawPoorEffects(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float clang = since("CLANG", t);
		float[] p = new float[3];
		// Sparks where the blade hit the neck.
		if (clang >= 0.0F && clang < 0.5F) {
			float f = clang / 0.5F;
			for (int i = 0; i < 18; i++) {
				int side = i % 2 == 0 ? -1 : 1;
				double angle = Math.PI * 2.0 * Shapes.hash(i + 980);
				float out = 0.9F * FxMath.easeOutCubic(f) * (0.4F + 0.6F * Shapes.hash(i + 990));
				camera.project(side * 0.2F + (float) Math.cos(angle) * out, BODY_Y + 0.2F + 0.6F * f * Shapes.hash(i + 995) - 1.2F * f * f,
						BLADE_Z + (float) Math.sin(angle) * out * 0.5F, p);
				graphics.fill(Math.round(p[0]), Math.round(p[1]), Math.round(p[0]) + 1, Math.round(p[1]) + 1,
						FxMath.argb(alpha * (1.0F - f), i % 3 == 0 ? 0xFFFFFF : 0xFFC040));
			}
		}
		float ooze = since("OOZE", t);
		// The drop slides down in the sauce.
		if (ooze >= 0.6F && clock.sinceReveal(t) < 0.0F) {
			float s = FxMath.clamp01((ooze - 0.6F) / 0.8F);
			float[] item = slidDrop(s);
			camera.project(item[0], item[1], item[2], p);
			dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, p[0], p[1], (0.2F + 0.15F * s) * camera.zoom * p[2]);
		}
	}

	/** Green sauce under the cut, drawn in depth order with the guillotine: a puddle where the neck was. */
	private void drawGoodSauce(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float puddle = FxMath.easeOutCubic(FxMath.clamp01((since("CUT", t) - 0.3F) / 1.2F));
		if (puddle > 0.0F) {
			camera.disc(graphics, 0.0F, PLATFORM_TOP + 0.01F, NECK_Z + 0.25F, 0.15F + 0.35F * puddle, 20, FxMath.argb(alpha, SAUCE_DARK));
			camera.disc(graphics, -0.05F, PLATFORM_TOP + 0.012F, NECK_Z + 0.22F, 0.1F + 0.22F * puddle, 16, FxMath.argb(alpha, SAUCE));
		}
	}

	/** Green sauce out of the stuck neck: down the lunette, off the blade in drips, into a puddle. Drawn in depth order with the guillotine. */
	private void drawPoorSauce(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float ooze = since("OOZE", t);
		if (ooze < 0.0F) {
			return;
		}
		float[] p = new float[3];
		float f = FxMath.clamp01(ooze / 1.2F);
		float front = 0.085F;
		// Streams down the front of the lower lunette board.
		float[] streams = {-0.18F, -0.05F, 0.07F, 0.2F};
		for (int i = 0; i < streams.length; i++) {
			float grow = FxMath.clamp01(f * 1.6F - i * 0.12F);
			float bottom = lerp(BODY_Y - HOLE, PLATFORM_TOP, grow);
			float w = i == 1 ? 1.6F : 1.1F;
			camera.line(graphics, streams[i], BODY_Y - 0.08F, front, streams[i], bottom, front, w, FxMath.argb(alpha, SAUCE));
			camera.line(graphics, streams[i] - 0.015F, BODY_Y - 0.08F, front + 0.002F, streams[i] - 0.015F, bottom, front + 0.002F, w * 0.35F,
					FxMath.argb(alpha, SAUCE_LIGHT));
			camera.project(streams[i], bottom, front, p);
			Shapes.disc(graphics, p[0], p[1], w * 0.7F * p[2] * camera.zoom / 30.0F + 0.5F, FxMath.argb(alpha, SAUCE));
		}
		// Drops off the blade's edge.
		float low = bladeLow(t);
		for (int i = 0; i < 5; i++) {
			if (ooze < 0.2F + i * 0.12F) {
				continue;
			}
			float cycle = (ooze * (1.1F + 0.3F * Shapes.hash(i + 1000)) + Shapes.hash(i + 1010)) % 1.0F;
			float x = -0.35F + 0.7F * Shapes.hash(i + 1020);
			float edge = low + 0.32F * (x + POST_IN) / (2.0F * POST_IN);
			float y = lerp(edge, PLATFORM_TOP, cycle * cycle);
			camera.project(x, y, BLADE_Z + 0.02F, p);
			Shapes.disc(graphics, p[0], p[1], 1.1F * p[2] * camera.zoom / 30.0F + 0.4F, FxMath.argb(alpha, SAUCE));
		}
		// The puddle grows on the platform, with bubbles.
		float puddle = FxMath.easeOutCubic(FxMath.clamp01((ooze - 0.3F) / 1.1F));
		if (puddle > 0.0F) {
			camera.disc(graphics, 0.0F, PLATFORM_TOP + 0.01F, 0.42F, 0.12F + 0.5F * puddle, 22, FxMath.argb(alpha, SAUCE_DARK));
			camera.disc(graphics, -0.04F, PLATFORM_TOP + 0.012F, 0.4F, 0.08F + 0.38F * puddle, 20, FxMath.argb(alpha, SAUCE));
			for (int i = 0; i < 4; i++) {
				float b = (ooze * 0.9F + Shapes.hash(i + 1030)) % 1.0F;
				float bx = (Shapes.hash(i + 1040) - 0.5F) * 0.6F * puddle;
				float bz = 0.4F + (Shapes.hash(i + 1050) - 0.5F) * 0.5F * puddle;
				camera.project(bx, PLATFORM_TOP + 0.02F + b * 0.05F, bz, p);
				Shapes.disc(graphics, p[0], p[1], (0.6F + b) * p[2] * camera.zoom / 30.0F, FxMath.argb(alpha * (1.0F - b) * 0.8F, SAUCE_LIGHT));
			}
		}
	}

	// ----- On top -----

	/**
	 * The boss bar at the top of the picture, like Hypixel's: the name, and a health bar that empties
	 * when the blade hits. It stays out of the 3D picture, where you stand right next to the head.
	 */
	private void drawNameplate(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float alpha) {
		int part = clock.partAt(t);
		float sinceImpact = clock.since(impact, t);
		if (!good && sinceImpact >= 0.4F && clock.sinceReveal(t) < 0.0F) {
			drawStuck(graphics, font, t, alpha);
		}
		if (part < clock.indexOf("SETUP") || sinceImpact > 0.45F) {
			return;
		}
		float fade = alpha * FxMath.clamp01(clock.since(clock.indexOf("SETUP"), t) / 0.3F)
				* (1.0F - FxMath.clamp01((sinceImpact - 0.2F) / 0.25F));
		float y = LETTERBOX + 5.0F;
		SceneReveal.centered(graphics, font, "☠ Revenant Horror", 160.0F, y, 0.75F, FxMath.argb(fade, 0xFF5555), true);
		// The bar drains in a blink when the blade hits.
		float health = 1.0F - FxMath.clamp01(sinceImpact / 0.12F);
		int left = 160 - 40;
		int right = 160 + 40;
		int top = Math.round(y + 9.0F);
		graphics.fill(left - 1, top - 1, right + 1, top + 3, FxMath.argb(fade * 0.8F, 0x000000));
		graphics.fill(left, top, left + Math.round((right - left) * health), top + 2, FxMath.argb(fade, 0x55FF55));
	}

	private void drawStuck(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		String text = Component.translatable("rngdropfx.revenant.stuck").getString();
		float in = FxMath.clamp01((clock.since(impact, t) - 0.4F) / 0.3F);
		SceneReveal.fitted(graphics, font, text, 160.0F, LETTERBOX + 8.0F, 0.9F, FxMath.argb(alpha * in, SAUCE_LIGHT), true);
	}

	private void drawReveal(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float sinceReveal, float cover, RngConfig config,
			Confetti confetti, SceneFrame frame, int width) {
		float alpha = clock.revealVisibility(t) * cover;
		graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
				FxMath.argb((good ? 0.55F : 0.45F) * FxMath.clamp01(sinceReveal / 0.5F) * alpha, 0x030805));
		if (!revealBurst && config.confetti && good) {
			revealBurst = true;
			int[] palette = {SAUCE, SAUCE_LIGHT, 0xFFFFFF, 0xFFD700};
			confetti.burst(frame.screenX(160.0F), frame.screenY(60.0F), 130, palette, 1.3F);
			confetti.rain(width, 60, palette);
		}
		float[] start = good ? spilledDrop(1.0F) : slidDrop(1.0F);
		float[] p = new float[3];
		camera.project(start[0], start[1], start[2], p);
		float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.7F));
		float itemX = lerp(p[0], 160.0F, rise);
		float itemY = lerp(p[1], good ? 58.0F : 64.0F, rise);
		SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, good ? 40.0F : 28.0F, 160.0F, good ? 88.0F : 86.0F,
				alpha, good ? 0x8CFF5A : SAUCE, "Revenant Horror", good, config.lightRays);
	}

	/** Black bars over and under the picture while the film runs; they slide away for the reveal. */
	private void drawLetterbox(GuiGraphicsExtractor graphics, float t, float alpha) {
		float open = clock.sinceReveal(t) >= 0.0F ? FxMath.easeOutCubic(FxMath.clamp01(clock.sinceReveal(t) / 0.45F)) : 0.0F;
		int bar = Math.round(LETTERBOX * (1.0F - open));
		if (bar <= 0) {
			return;
		}
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		graphics.fill(0, 0, w, bar, FxMath.argb(alpha, 0x000000));
		graphics.fill(0, h - bar, w, h, FxMath.argb(alpha, 0x000000));
	}
}
