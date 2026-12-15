package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.ScathaPet;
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
import net.minecraft.world.item.Items;

/**
 * A Scatha pet drop as a short 3D film in a tunnel of the Crystal Hollows. You mine into a wall of
 * hard stone block by block; behind every block a gemstone flashes up, and the rarer the pet, the
 * better the gems: Fine ones for a Rare pet, Flawless for an Epic one, Perfect for a Legendary one.
 * Then the tunnel rumbles, something approaches, and the Scatha, a giant silverfish, bursts through
 * the wall. One strike and it rolls over; the pet comes out of the cloud it leaves.
 */
final class ScathaAnimation implements HudAnimation {
	private static final String[] PARTS = {"INTRO", "MINE", "RUMBLE", "BURST", "STRIKE", "REVEAL", "OUTRO"};
	private static final float[] LENGTHS = {0.6F, 2.4F, 0.9F, 0.9F, 0.8F, 2.6F, 0.5F};

	// ----- Textures -----

	private static final Skin STONE = block("stone");
	private static final Skin ANDESITE = block("andesite");
	private static final Skin TUFF = block("tuff");
	private static final Skin GRANITE = block("granite");
	private static final Skin COBBLE = block("cobblestone");
	private static final Skin GRAVEL = block("gravel");
	private static final Skin DEEPSLATE = block("deepslate");
	private static final Skin TORCH = block("torch");
	private static final Skin CLUSTER = block("amethyst_cluster");
	private static final Skin[] CRACKS = new Skin[10];
	private static final Skin SILVERFISH = new Skin(Identifier.withDefaultNamespace("textures/entity/silverfish/silverfish.png"), 64, 32);

	static {
		for (int i = 0; i < CRACKS.length; i++) {
			CRACKS[i] = block("destroy_stage_" + i);
		}
	}

	/** A kind of gemstone: its name, the colour of its glow and the stained glass it is made of. */
	private record Gem(String name, int color, Skin glass) {
	}

	private static final Gem[] GEMS = {
			new Gem("Ruby", 0xFF4A4A, glass("red")), new Gem("Amber", 0xFFA531, glass("orange")),
			new Gem("Sapphire", 0x4FB8FF, glass("light_blue")), new Gem("Jade", 0x6CFF4A, glass("lime")),
			new Gem("Amethyst", 0xB65CFF, glass("purple")), new Gem("Topaz", 0xFFEE4A, glass("yellow")),
			new Gem("Jasper", 0xFF5CD6, glass("magenta")), new Gem("Opal", 0xF2F2FF, glass("white"))};

	// ----- The tunnel, in blocks -----

	/** The wall's face is the plane z = 0; it is one block thick. The mined part is 5 wide and 4 high. */
	private static final int COLUMNS = 5;
	private static final int ROWS = 4;
	private static final float POCKET_BACK = -3.2F;
	private static final float GEM_Z = -1.55F;
	private static final float GEM_SIZE = 0.66F;
	/** The cells you mine, in order: column (x = column - 2) and row (y = row). */
	private static final int[][] MINED = {{1, 1}, {1, 2}, {2, 1}, {2, 2}, {0, 1}, {0, 2}, {3, 1}, {3, 2}};
	private static final float BLOCK_TIME = 0.3F;
	private static final float CRACK_TIME = 0.24F;
	private static final float SWING_TIME = 0.15F;
	/** Where you stand to mine, where you are thrown to, and where you strike. */
	private static final float[] YOU_MINE = {-1.85F, 1.5F};
	private static final float[] YOU_BACK = {-2.0F, 1.95F};
	private static final float[] YOU_THROWN = {-2.4F, 2.6F};
	private static final float[] YOU_STRIKE = {-1.25F, 2.35F};
	/** The Scatha: where it starts in the dark, where it lands, how big it is. */
	private static final float[] SCATHA_START = {0.0F, -2.4F};
	private static final float[] SCATHA_LAND = {0.95F, 2.0F};
	private static final float SCATHA_SCALE = 4.0F;
	private static final float[] TORCH_AT = {-3.5F, 2.45F};
	private static final float[][] CRYSTALS = {{-4.8F, 0.5F}, {4.1F, 0.6F}, {5.8F, 1.9F}, {-6.1F, 2.3F}, {-4.6F, 4.6F}, {6.6F, 4.2F}};

	/** The silverfish model, as in Minecraft: box sizes, texture corners and where each segment sits along the body. */
	private static final int[][] SEGMENT_SIZES = {{3, 2, 2}, {4, 3, 2}, {6, 4, 3}, {3, 3, 3}, {2, 2, 3}, {2, 1, 2}, {1, 1, 2}};
	private static final int[][] SEGMENT_TEXTURES = {{0, 0}, {0, 4}, {0, 9}, {0, 16}, {0, 22}, {11, 0}, {13, 4}};
	private static final float[] SEGMENT_Z = new float[SEGMENT_SIZES.length];

	static {
		float z = -3.5F;
		for (int i = 0; i < SEGMENT_SIZES.length; i++) {
			SEGMENT_Z[i] = z;
			if (i < SEGMENT_SIZES.length - 1) {
				z += (SEGMENT_SIZES[i][2] + SEGMENT_SIZES[i + 1][2]) * 0.5F;
			}
		}
	}

	/** Cool cave light, multiplied into every block. */
	private static final int CAVE = 0xAAA6C4;
	private static final int TORCHLIGHT = 0xFFB25A;
	private static final float GRAVITY = 16.0F;
	private static final float LETTERBOX = 12.0F;

	private final DropEvent event;
	private final int dropNumber;
	private final ScathaPet.Rarity rarity;
	private final ScathaPet.Quality[] qualities;
	private final int[] gemKinds;
	private final List<Chunk> chunks = new ArrayList<>();
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;

	private int hits;
	private int breaks;
	private int heartbeats;
	private boolean hissed;
	private boolean hissedAgain;
	private boolean burst;
	private boolean landed;
	private boolean struck;
	private boolean poofed;
	private boolean revealed;
	private boolean burstConfetti;
	private boolean revealConfetti;

	ScathaAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.rarity = ScathaPet.rarity(event);
		this.qualities = ScathaPet.gems(rarity);
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.SCATHA);
		this.clock = new SceneClock(PARTS, LENGTHS, 5, 2.0F);
		// A different gem behind every block, shuffled per drop.
		this.gemKinds = new int[MINED.length];
		int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
		int seed = dropNumber * 7919 + event.itemName().hashCode();
		for (int i = order.length - 1; i > 0; i--) {
			int j = Math.floorMod(Math.round(Shapes.hash(seed + i * 13) * 1000.0F), i + 1);
			int swap = order[i];
			order[i] = order[j];
			order[j] = swap;
		}
		for (int k = 0; k < MINED.length; k++) {
			gemKinds[k] = order[k % order.length];
		}
		makeChunks();
	}

	private static Skin block(String name) {
		return new Skin(Identifier.withDefaultNamespace("textures/block/" + name + ".png"), 16, 16);
	}

	private static Skin glass(String color) {
		return block(color + "_stained_glass");
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.SCATHA;
	}

	/** The pet's rarity. Used by the automated client test. */
	ScathaPet.Rarity rarity() {
		return rarity;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	private float since(String part, float t) {
		int index = clock.indexOf(part);
		return index < 0 ? -1.0F : clock.since(index, t);
	}

	private boolean in(String part, float t) {
		return clock.partAt(t) == clock.indexOf(part);
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		this.fallback = event.category().icon().copy();
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.AMBIENT_CAVE.value(), 1.2F, 0.4F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		if (!RngConfig.get().sounds || clock.partAt(t) > clock.indexOf("REVEAL")) {
			return;
		}
		float mine = since("MINE", t);
		if (mine >= 0.0F && in("MINE", t)) {
			int swings = Math.min(MINED.length * 2, (int) (mine / SWING_TIME) + 1);
			while (hits < swings) {
				hits++;
				SoundScheduler.playNow(minecraft, SoundEvents.STONE_HIT, 0.75F + 0.1F * (hits % 3), 0.45F);
			}
		}
		int broken = broken(t);
		while (breaks < broken) {
			ScathaPet.Quality quality = qualities[breaks];
			breaks++;
			SoundScheduler.playNow(minecraft, SoundEvents.STONE_BREAK, 0.9F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8F + 0.15F * quality.ordinal(), 0.7F);
			// A chime that climbs with every gem and rings higher for better ones.
			SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_CHIME.value(), semitone(breaks + 2 * quality.ordinal()), 0.45F);
			if (quality == ScathaPet.Quality.PERFECT) {
				SoundScheduler.playNow(minecraft, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3F, 0.5F);
			}
		}
		float rumble = since("RUMBLE", t);
		if (!hissed && rumble >= 0.0F) {
			hissed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_AMBIENT, 0.5F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.DEEPSLATE_BREAK, 0.5F, 0.7F);
		}
		if (in("RUMBLE", t)) {
			int beats = (int) (rumble / 0.22F) + 1;
			while (heartbeats < beats) {
				heartbeats++;
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.5F + 0.05F * heartbeats, 0.8F);
			}
		}
		if (!hissedAgain && rumble >= 0.5F) {
			hissedAgain = true;
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_STEP, 0.6F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_AMBIENT, 0.4F, 1.0F);
		}
		float sinceBurst = since("BURST", t);
		if (!burst && sinceBurst >= 0.0F) {
			burst = true;
			SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.6F);
			SoundScheduler.playNow(minecraft, SoundEvents.STONE_BREAK, 0.6F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_HURT, 0.4F, 1.0F);
		}
		if (!landed && sinceBurst >= 0.5F) {
			landed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.STONE_FALL, 0.5F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_AMBIENT, 0.45F, 1.0F);
		}
		float strike = since("STRIKE", t);
		if (!struck && strike >= 0.3F) {
			struck = true;
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_DEATH, 0.5F, 1.0F);
		}
		if (!poofed && strike >= 0.6F) {
			poofed = true;
			SoundScheduler.playNow(minecraft, SoundEvents.ITEM_PICKUP, 0.8F, 0.6F);
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			switch (rarity) {
				case LEGENDARY -> {
					SoundScheduler.playNow(minecraft, SoundEvents.TOTEM_USE, 1.1F, 0.4F);
					if (sounds != null) {
						sounds.playJackpot();
					}
				}
				case EPIC -> {
					SoundScheduler.playNow(minecraft, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.7F);
					SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_LEVELUP, 1.0F, 0.6F);
				}
				default -> SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_LEVELUP, 1.2F, 0.6F);
			}
		}
	}

	private static float semitone(int steps) {
		return (float) Math.pow(2.0, (steps - 12) / 12.0);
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

	private static float lerpAngle(float a, float b, float f) {
		float d = (float) Math.atan2(Math.sin(b - a), Math.cos(b - a));
		return a + d * f;
	}

	/** How many blocks have broken by now. */
	private int broken(float t) {
		float mine = since("MINE", t);
		if (mine < 0.0F) {
			return 0;
		}
		if (clock.partAt(t) > clock.indexOf("MINE")) {
			return MINED.length;
		}
		return Math.max(0, Math.min(MINED.length, (int) Math.floor((mine - CRACK_TIME) / BLOCK_TIME) + 1));
	}

	/** Seconds since block {@code k} broke, or a negative number. */
	private float sinceBreak(int k, float t) {
		float mine = since("MINE", t);
		if (mine < 0.0F) {
			return -1.0F;
		}
		return mine - (k * BLOCK_TIME + CRACK_TIME);
	}

	/** Which mined block {@code (column, row)} is, or -1 if it is never mined. */
	private static int minedIndex(int column, int row) {
		for (int k = 0; k < MINED.length; k++) {
			if (MINED[k][0] == column && MINED[k][1] == row) {
				return k;
			}
		}
		return -1;
	}

	/** True if the cell is still there. */
	private boolean solid(int column, int row, float t) {
		if (column < 0 || column >= COLUMNS || row < 0 || row >= ROWS) {
			return true;
		}
		if (since("BURST", t) >= 0.0F) {
			return false;
		}
		int k = minedIndex(column, row);
		return k < 0 || sinceBreak(k, t) < 0.0F;
	}

	/** You: x, z, facing, how high you jump. */
	private float[] you(float t, Camera3D camera) {
		float x = YOU_MINE[0];
		float z = YOU_MINE[1];
		float y = 0.0F;
		float facing;
		int part = clock.partAt(t);
		if (part <= clock.indexOf("MINE")) {
			int k = Math.max(0, Math.min(MINED.length - 1, (int) (Math.max(0.0F, since("MINE", t)) / BLOCK_TIME)));
			float[] cell = cellCenter(k);
			facing = Camera3D.facing(x, z, cell[0], -0.2F);
			if (k > 0) {
				float[] before = cellCenter(k - 1);
				float turn = FxMath.clamp01((since("MINE", t) - k * BLOCK_TIME) / 0.08F);
				facing = lerpAngle(Camera3D.facing(x, z, before[0], -0.2F), facing, turn);
			}
		} else if (part == clock.indexOf("RUMBLE")) {
			float u = easeInOut(clock.local(part, t) / 0.5F);
			x = lerp(YOU_MINE[0], YOU_BACK[0], u);
			z = lerp(YOU_MINE[1], YOU_BACK[1], u);
			// Looking around: where does that sound come from?
			facing = Camera3D.facing(x, z, 0.0F, 0.0F) + 0.5F * (float) Math.sin(since("RUMBLE", t) * 7.0F) * u;
		} else if (part == clock.indexOf("BURST")) {
			float s = since("BURST", t);
			float u = FxMath.easeOutCubic(FxMath.clamp01((s - 0.12F) / 0.35F));
			x = lerp(YOU_BACK[0], YOU_THROWN[0], u);
			z = lerp(YOU_BACK[1], YOU_THROWN[1], u);
			y = 0.5F * (float) Math.sin(Math.PI * u);
			float[] head = scathaRoot(t);
			facing = Camera3D.facing(x, z, head[0], head[1]);
		} else if (part == clock.indexOf("STRIKE")) {
			float s = since("STRIKE", t);
			float u = easeInOut(s / 0.22F);
			x = lerp(YOU_THROWN[0], YOU_STRIKE[0], u);
			z = lerp(YOU_THROWN[1], YOU_STRIKE[1], u);
			y = 0.45F * (float) Math.sin(Math.PI * FxMath.clamp01(s / 0.32F));
			facing = Camera3D.facing(x, z, SCATHA_LAND[0] + 0.5F, SCATHA_LAND[1]);
		} else {
			x = YOU_STRIKE[0];
			z = YOU_STRIKE[1];
			facing = Camera3D.facing(x, z, SCATHA_LAND[0] + 0.5F, SCATHA_LAND[1]);
			facing = lerpAngle(facing, camera.yaw + (float) Math.PI + 0.45F, FxMath.clamp01(clock.sinceReveal(t) / 0.4F));
		}
		return new float[] {x, z, facing, y};
	}

	private static float[] cellCenter(int k) {
		return new float[] {MINED[k][0] - 2.0F, MINED[k][1] + 0.5F};
	}

	/** The Scatha's feet (x, z), its facing and how far it rears up. */
	private float[] scathaRoot(float t) {
		float s = since("BURST", t);
		float landFacing = Camera3D.facing(SCATHA_LAND[0], SCATHA_LAND[1], YOU_THROWN[0], YOU_THROWN[1]);
		if (s < 0.0F) {
			return new float[] {SCATHA_START[0], SCATHA_START[1], (float) Math.PI, 0.0F, 0.0F};
		}
		float u = FxMath.easeOutCubic(FxMath.clamp01(s / 0.5F));
		float x = lerp(SCATHA_START[0], SCATHA_LAND[0], u);
		float z = lerp(SCATHA_START[1], SCATHA_LAND[1], u);
		float facing = lerpAngle((float) Math.PI, landFacing, easeInOut((s - 0.2F) / 0.4F));
		float hop = 0.7F * (float) Math.sin(Math.PI * FxMath.clamp01(s / 0.5F));
		float rear = -0.45F * (1.0F - FxMath.clamp01(s / 0.45F)) - 0.25F * (float) Math.sin(Math.PI * FxMath.clamp01((s - 0.5F) / 0.4F));
		float strike = since("STRIKE", t);
		if (strike >= 0.3F) {
			// Knocked away from you.
			float k = FxMath.easeOutCubic(FxMath.clamp01((strike - 0.3F) / 0.2F));
			x += 0.35F * k;
			z -= 0.05F * k;
		}
		return new float[] {x, z, facing, hop, rear};
	}

	/** The silverfish as a giant: its basis, rolled over by {@code roll} around its own length. */
	private static Basis giant(float x, float y, float z, float facing, float tilt, float roll) {
		Basis basis = Basis.model(x, y, z, facing, tilt).scaled(SCATHA_SCALE);
		if (roll != 0.0F) {
			basis = basis.turned(-(float) Math.sin(facing), 0.0F, -(float) Math.cos(facing), roll);
		}
		return basis.placed(0.0F, 24.0F, 0.0F, x, y, z);
	}

	/** Seconds since the Scatha was struck, or a negative number. */
	private float sinceHit(float t) {
		float strike = since("STRIKE", t);
		return strike < 0.0F ? -1.0F : strike - 0.3F;
	}

	/** Where the pet comes out: the middle of the Scatha once it has rolled over. */
	private float[] petPlace(float t) {
		float[] root = scathaRoot(t);
		float back = 0.9F;
		return new float[] {root[0] + (float) Math.sin(root[2]) * back, 0.8F, root[1] + (float) Math.cos(root[2]) * back};
	}

	private Camera3D camera(float t) {
		int part = clock.partAt(t);
		String name = clock.phaseAt(t);
		float s = clock.since(part, t);
		float u = clock.local(part, t);
		Camera3D camera;
		float shake = 0.0F;
		switch (name) {
			case "INTRO" -> {
				float e = FxMath.easeOutCubic(u);
				camera = new Camera3D(-0.3F, 1.7F, 0.4F, radians(-36.0F + 12.0F * e), radians(15.0F - 5.0F * e), 0.0F, 15.0F + 8.0F * e, 160.0F, 100.0F);
			}
			case "MINE" -> {
				if (s < 1.2F) {
					// Over your shoulder at the wall.
					float e = easeInOut(s / 1.2F);
					camera = new Camera3D(-0.5F, 1.65F, 0.3F, radians(-28.0F + 8.0F * e), radians(9.0F), 0.0F, 26.0F + 4.0F * e, 160.0F, 100.0F);
				} else {
					// Close on the holes and the gems in them.
					float e = easeInOut((s - 1.2F) / 1.2F);
					camera = new Camera3D(-0.2F, 1.95F, -0.4F, radians(20.0F - 8.0F * e), radians(6.0F), 0.0F, 40.0F + 6.0F * e, 160.0F, 98.0F);
				}
			}
			case "RUMBLE" -> {
				camera = new Camera3D(-0.2F, 1.9F, -0.6F, radians(-4.0F + 4.0F * u), radians(5.0F), radians(1.5F * (float) Math.sin(s * 9.0F)),
						36.0F + 10.0F * u, 160.0F, 98.0F);
				shake = 0.6F + 1.8F * u;
			}
			case "BURST" -> {
				float e = FxMath.easeOutCubic(FxMath.clamp01((s - 0.08F) / 0.5F));
				camera = new Camera3D(lerp(-0.2F, 0.0F, e), lerp(1.9F, 1.3F, e), lerp(-0.6F, 1.7F, e), radians(lerp(0.0F, 8.0F, e)),
						radians(lerp(5.0F, 9.0F, e)), 0.0F, lerp(46.0F, 25.0F, e), 160.0F, 102.0F);
				shake = 4.0F * (1.0F - FxMath.clamp01(s / 0.6F));
			}
			case "STRIKE" -> {
				camera = new Camera3D(-0.1F, 1.1F, 2.2F, radians(6.0F + 8.0F * u), radians(7.0F), 0.0F, 30.0F + 4.0F * u, 160.0F, 104.0F);
				float hit = sinceHit(t);
				if (hit >= 0.0F && hit < 0.3F) {
					shake = 2.5F * (1.0F - hit / 0.3F);
				}
			}
			default -> {
				float v = FxMath.easeOutCubic(FxMath.clamp01(clock.sinceReveal(t) / 2.6F));
				camera = new Camera3D(0.0F, 1.2F, 1.9F, radians(16.0F - 10.0F * v), radians(10.0F), 0.0F, 25.0F, 160.0F, 108.0F);
			}
		}
		if (shake <= 0.0F) {
			return camera;
		}
		int frame = (int) (t * 60.0F);
		return camera.shaken(shake * (Shapes.hash(frame) - 0.5F) * 2.0F, shake * (Shapes.hash(frame + 5) - 0.5F));
	}

	// ----- Light -----

	/** How much light reaches a point: bright around you and the wall, dark further away. */
	private static float light(float x, float y, float z) {
		float dx = x + 0.4F;
		float dy = (y - 1.6F) * 0.8F;
		float dz = z - 1.6F;
		float light = 0.14F + 0.86F * (float) Math.exp(-(dx * dx + dy * dy + dz * dz) / 30.0F);
		if (z < -0.05F) {
			light *= 0.55F;
		}
		return light;
	}

	/** The colour a block texture is multiplied with at a point: cave light, plus the torch's warm glow. */
	private static int shade(float x, float y, float z, float extra) {
		int base = FxMath.mix(0x000000, CAVE, FxMath.clamp01(light(x, y, z) * extra));
		float tx = x - TORCH_AT[0];
		float ty = y - TORCH_AT[1];
		float tz = z - 0.3F;
		float warm = 0.45F * (float) Math.exp(-(tx * tx + ty * ty + tz * tz) / 3.0F);
		return FxMath.mix(base, TORCHLIGHT, warm);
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
		frame.drawBackdrop(graphics, cover, rarity.color());
		Minecraft minecraft = Minecraft.getInstance();
		Camera3D camera = camera(t);
		float sinceBurst = since("BURST", t);

		frame.push(graphics);
		frame.clip(graphics);
		drawBackdrop(graphics, camera, t, cover);
		drawCeiling(graphics, camera, cover);
		drawFloor(graphics, camera, cover);
		drawPocket(graphics, camera, t, cover, sinceBurst);
		if (sinceBurst < 0.0F) {
			drawGems(graphics, camera, t, cover);
		}
		drawWall(graphics, camera, t, cover);
		drawTorch(graphics, camera, t, cover);
		drawGemGlow(graphics, camera, t, cover);

		List<Piece> pieces = new ArrayList<>();
		for (float[] crystal : CRYSTALS) {
			pieces.add(new Piece(camera.depth(crystal[0], 0.4F, crystal[1]), () -> drawCrystal(graphics, camera, crystal[0], crystal[1], t, cover)));
		}
		if (sinceBurst >= 0.0F) {
			addChunks(pieces, graphics, camera, sinceBurst, cover);
		}
		addScatha(pieces, graphics, camera, t, cover);
		float[] you = you(t, camera);
		pieces.add(new Piece(camera.depth(you[0], 0.9F + you[3], you[1]), () -> drawYou(graphics, frame, camera, minecraft, t, you)));
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : pieces) {
			piece.draw().run();
		}

		drawDust(graphics, camera, t, cover);
		drawPoof(graphics, camera, t, cover);
		drawPet(graphics, camera, t, cover);
		drawFloaters(graphics, font, camera, t, cover);
		drawNameplate(graphics, font, camera, t, cover);
		if (sinceBurst >= 0.0F && sinceBurst < 0.3F && config.screenFlash) {
			float f = 1.0F - sinceBurst / 0.3F;
			graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.35F * f * cover, FxMath.mix(rarity.color(), 0xFFFFFF, 0.5F)));
		}
		if (sinceBurst >= 0.0F && !burstConfetti && config.confetti) {
			burstConfetti = true;
			float[] p = new float[3];
			camera.project(0.0F, 2.0F, 0.0F, p);
			confetti.burst(frame.screenX(p[0]), frame.screenY(p[1]), 40, gemPalette(), 0.8F);
		}
		drawApproach(graphics, font, t, cover);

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

	private int[] gemPalette() {
		int[] palette = new int[MINED.length + 1];
		for (int k = 0; k < MINED.length; k++) {
			palette[k] = GEMS[gemKinds[k]].color();
		}
		palette[MINED.length] = 0xFFFFFF;
		return palette;
	}

	// ----- The tunnel -----

	/** Darkness, with far crystals glinting where the tunnel goes on. */
	private static void drawBackdrop(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		graphics.fillGradient(0, 0, w, h, FxMath.argb(alpha, 0x06050B), FxMath.argb(alpha, 0x0E0B16));
		float horizon = camera.centerY - camera.pitch * 200.0F;
		for (int i = 0; i < 40; i++) {
			double azimuth = Math.PI * 2.0 * Shapes.hash(i * 3 + 211);
			double delta = Math.atan2(Math.sin(azimuth - camera.yaw), -Math.cos(azimuth - camera.yaw));
			float x = camera.centerX + (float) delta * 200.0F;
			float y = horizon + (Shapes.hash(i * 3 + 212) - 0.6F) * 160.0F;
			if (x < -2.0F || x > w + 2.0F || y < -2.0F || y > h + 2.0F) {
				continue;
			}
			float twinkle = 0.25F + 0.75F * (0.5F + 0.5F * (float) Math.sin(t * 2.3F + i * 1.7F));
			int color = GEMS[i % GEMS.length].color();
			graphics.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * twinkle * 0.5F, color));
		}
	}

	private static Skin rock(int column, int row, int salt) {
		float pick = Shapes.hash(column * 31 + row * 17 + salt);
		return pick < 0.58F ? STONE : pick < 0.72F ? ANDESITE : pick < 0.84F ? TUFF : pick < 0.93F ? COBBLE : GRANITE;
	}

	private static void drawCeiling(GuiGraphicsExtractor graphics, Camera3D camera, float alpha) {
		for (int i = -9; i <= 9; i++) {
			for (int j = 0; j < 7; j++) {
				float x = i - 0.5F;
				Skin skin = rock(i, j, 600);
				Boxes3D.tiled(graphics, camera, x, 7.0F, j + 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, skin, shade(i, 7.0F, j + 0.5F, 0.5F), alpha, 0.0F,
						-1.0F, 0.0F);
			}
		}
	}

	private static void drawFloor(GuiGraphicsExtractor graphics, Camera3D camera, float alpha) {
		for (int i = -9; i <= 9; i++) {
			for (int j = 0; j < 8; j++) {
				float x = i - 0.5F;
				float pick = Shapes.hash(i * 13 + j * 29 + 700);
				Skin skin = pick < 0.5F ? STONE : pick < 0.68F ? GRAVEL : pick < 0.84F ? ANDESITE : TUFF;
				Boxes3D.tiled(graphics, camera, x, 0.0F, j, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, skin, shade(i, 0.0F, j + 0.5F, 1.0F), alpha, 0.0F, 1.0F,
						0.0F);
			}
		}
	}

	/**
	 * The pocket behind the mined part of the wall, seen through the holes: its sides, floor and roof
	 * run back into the dark; until the Scatha breaks it, a back wall closes it.
	 */
	private void drawPocket(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha, float sinceBurst) {
		if (broken(t) == 0) {
			// Nothing is open yet; drawn, it would shine through the wall while the scene fades in.
			return;
		}
		float left = -COLUMNS / 2.0F;
		float right = COLUMNS / 2.0F;
		float deep = -7.0F;
		for (float z = deep; z < 0.0F; z += 1.0F) {
			float z0 = z;
			float z1 = Math.min(0.0F, z + 1.0F);
			// Drawn whichever way they turn: the wall in front hides what cannot be seen through the holes.
			for (int row = 0; row < ROWS; row++) {
				Boxes3D.tiled(graphics, camera, left, row + 1.0F, z0, 0.0F, 0.0F, z1 - z0, 0.0F, -1.0F, 0.0F, DEEPSLATE, shade(left, row + 0.5F, z0, 0.8F),
						alpha, 1.0F, 0.0F, 0.0F);
				Boxes3D.tiled(graphics, camera, right, row + 1.0F, z1, 0.0F, 0.0F, z0 - z1, 0.0F, -1.0F, 0.0F, DEEPSLATE,
						shade(right, row + 0.5F, z0, 0.8F), alpha, -1.0F, 0.0F, 0.0F);
			}
			for (int column = 0; column < COLUMNS; column++) {
				float x = left + column;
				Boxes3D.tiled(graphics, camera, x, 0.0F, z0, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, z1 - z0, TUFF, shade(x + 0.5F, 0.0F, z0, 0.8F), alpha, 0.0F,
						1.0F, 0.0F);
				Boxes3D.tiled(graphics, camera, x, ROWS, z1, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, z0 - z1, DEEPSLATE, shade(x + 0.5F, ROWS, z0, 0.6F), alpha,
						0.0F, -1.0F, 0.0F);
			}
		}
		if (sinceBurst >= 0.0F) {
			return;
		}
		// The back wall, cracking while the Scatha comes closer.
		float rumble = since("RUMBLE", t);
		int stage = rumble < 0.0F ? -1 : Math.min(9, (int) (rumble / clock.length(clock.indexOf("RUMBLE")) * 10.0F));
		for (int column = 0; column < COLUMNS; column++) {
			for (int row = 0; row < ROWS; row++) {
				float x = left + column;
				int tint = shade(x + 0.5F, row + 0.5F, POCKET_BACK, 0.8F);
				Boxes3D.tiled(graphics, camera, x, row + 1.0F, POCKET_BACK, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, DEEPSLATE, tint, alpha, 0.0F, 0.0F, 1.0F);
				if (stage >= 0 && Shapes.hash(column * 5 + row + 300) < 0.3F + 0.08F * stage) {
					Boxes3D.tiled(graphics, camera, x, row + 1.0F, POCKET_BACK + 0.01F, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, CRACKS[stage], 0x3C3646,
							alpha * 0.75F, 0.0F, 0.0F, 1.0F);
				}
			}
		}
		if (rumble >= 0.0F) {
			// Light of the coming Scatha's colour seeping through the cracks.
			float[] p = new float[3];
			camera.project(0.0F, 1.5F, POCKET_BACK + 0.05F, p);
			float f = FxMath.clamp01(rumble / clock.length(clock.indexOf("RUMBLE")));
			float flicker = 0.7F + 0.3F * (float) Math.sin(t * 31.0F);
			Shapes.softDisc(graphics, p[0], p[1], camera.zoom * p[2] * (0.6F + 0.8F * f), FxMath.argb(alpha * 0.16F * f * flicker, rarity.color()), 2);
		}
	}

	/** The gems in the pocket, each behind its block. */
	private void drawGems(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		List<Piece> gems = new ArrayList<>();
		for (int k = 0; k < MINED.length; k++) {
			if (sinceBreak(k, t) < 0.0F) {
				continue;
			}
			float[] cell = cellCenter(k);
			int index = k;
			gems.add(new Piece(camera.depth(cell[0], cell[1], GEM_Z), () -> drawGem(graphics, camera, index, cell[0], cell[1], GEM_Z,
					0.6F * t + index * 0.7F, GEM_SIZE, t, alpha)));
		}
		gems.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece gem : gems) {
			gem.draw().run();
		}
	}

	/** A gemstone: a block of stained glass around a bright core, turned by {@code angle}. */
	private void drawGem(GuiGraphicsExtractor graphics, Camera3D camera, int k, float x, float y, float z, float angle, float size, float t,
			float alpha) {
		Gem gem = GEMS[gemKinds[k]];
		float shine = 0.6F + 0.4F * (0.5F + 0.5F * (float) Math.sin(t * 3.0F + k));
		float core = size * 0.42F;
		camera.box(graphics, x - core / 2.0F, y - core / 2.0F, z - core / 2.0F, x + core / 2.0F, y + core / 2.0F, z + core / 2.0F,
				FxMath.mix(gem.color(), 0xFFFFFF, 0.5F * shine), gem.color(), alpha);
		Basis basis = Basis.world(x, y, z).scaled(size).turned(0.0F, 1.0F, 0.0F, angle);
		Boxes3D.cube(graphics, camera, basis, 16.0F, gem.glass(), FxMath.mix(0xFFFFFF, gem.color(), 0.25F), alpha);
	}

	/** The wall: its face of mixed stone, and the mined part block by block, with cracks on the block being mined. */
	private void drawWall(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		if (camera.facesCamera(0.0F, 0.0F, 1.0F)) {
			for (int i = -9; i <= 9; i++) {
				for (int row = 0; row < 7; row++) {
					if (Math.abs(i) <= COLUMNS / 2 && row < ROWS) {
						continue;
					}
					float x = i - 0.5F;
					Boxes3D.tiled(graphics, camera, x, row + 1.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, rock(i, row, 500),
							shade(i, row + 0.5F, 0.0F, 1.0F), alpha, 0.0F, 0.0F, 1.0F);
				}
			}
		}
		if (since("BURST", t) >= 0.0F) {
			return;
		}
		float rumble = since("RUMBLE", t);
		float rumbleLength = clock.length(clock.indexOf("RUMBLE"));
		List<Piece> blocks = new ArrayList<>();
		for (int column = 0; column < COLUMNS; column++) {
			for (int row = 0; row < ROWS; row++) {
				if (!solid(column, row, t)) {
					continue;
				}
				int c = column;
				int r = row;
				float x0 = column - COLUMNS / 2.0F;
				int stage = -1;
				int k = minedIndex(column, row);
				float mine = since("MINE", t);
				if (k >= 0 && mine >= k * BLOCK_TIME) {
					stage = Math.min(9, (int) ((mine - k * BLOCK_TIME) / CRACK_TIME * 10.0F));
				}
				float jitterX = 0.0F;
				float jitterY = 0.0F;
				if (rumble >= 0.0F) {
					float f = FxMath.clamp01(rumble / rumbleLength);
					stage = Math.max(stage, Math.min(9, (int) (f * 9.0F * (0.6F + 0.4F * Shapes.hash(column * 7 + row + 40)))));
					int frame = (int) (t * 40.0F);
					jitterX = 0.03F * f * (Shapes.hash(frame + column * 3 + row * 11) - 0.5F);
					jitterY = 0.03F * f * (Shapes.hash(frame + column * 5 + row * 7 + 2) - 0.5F);
				}
				int crack = stage;
				float jx = jitterX;
				float jy = jitterY;
				blocks.add(new Piece(camera.depth(x0 + 0.5F, row + 0.5F, -0.5F),
						() -> drawCell(graphics, camera, c, r, x0 + jx, r + jy, crack, t, alpha)));
			}
		}
		blocks.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece block : blocks) {
			block.draw().run();
		}
	}

	/** One block of the mined part: only the faces that border a hole or the tunnel are drawn. */
	private void drawCell(GuiGraphicsExtractor graphics, Camera3D camera, int column, int row, float x0, float y0, int crack, float t,
			float alpha) {
		float x1 = x0 + 1.0F;
		float y1 = y0 + 1.0F;
		int tint = shade(x0 + 0.5F, y0 + 0.5F, 0.0F, 1.0F);
		Skin skin = STONE;
		if (camera.facesCamera(0.0F, 0.0F, 1.0F)) {
			Boxes3D.tiled(graphics, camera, x0, y1, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, skin, tint, alpha, 0.0F, 0.0F, 1.0F);
			if (crack >= 0) {
				Boxes3D.tiled(graphics, camera, x0, y1, 0.002F, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, CRACKS[crack], 0x3C3646, alpha * 0.75F, 0.0F, 0.0F,
						1.0F);
			}
		}
		if (camera.sees(x0, y0 + 0.5F, -0.5F, -1.0F, 0.0F, 0.0F) && column > 0 && !solid(column - 1, row, t)) {
			Boxes3D.tiled(graphics, camera, x0, y1, -1.0F, 0.0F, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, skin, shade(x0, y0 + 0.5F, -0.5F, 0.8F), alpha, -1.0F,
					0.0F, 0.0F);
		}
		if (camera.sees(x1, y0 + 0.5F, -0.5F, 1.0F, 0.0F, 0.0F) && column < COLUMNS - 1 && !solid(column + 1, row, t)) {
			Boxes3D.tiled(graphics, camera, x1, y1, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, -1.0F, 0.0F, skin, shade(x1, y0 + 0.5F, -0.5F, 0.8F), alpha, 1.0F,
					0.0F, 0.0F);
		}
		if (camera.sees(x0 + 0.5F, y1, -0.5F, 0.0F, 1.0F, 0.0F) && row < ROWS - 1 && !solid(column, row + 1, t)) {
			Boxes3D.tiled(graphics, camera, x0, y1, -1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, skin, shade(x0 + 0.5F, y1, -0.5F, 0.9F), alpha, 0.0F,
					1.0F, 0.0F);
		}
		if (camera.sees(x0 + 0.5F, y0, -0.5F, 0.0F, -1.0F, 0.0F) && row > 0 && !solid(column, row - 1, t)) {
			Boxes3D.tiled(graphics, camera, x0, y0, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, skin, shade(x0 + 0.5F, y0, -0.5F, 0.7F), alpha, 0.0F,
					-1.0F, 0.0F);
		}
	}

	/** A torch on the wall left of the mined part, flickering. */
	private static void drawTorch(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float x = TORCH_AT[0];
		float y = TORCH_AT[1];
		Boxes3D.quad(graphics, camera, new float[] {x - 0.07F, y + 0.32F, 0.06F}, new float[] {x + 0.07F, y + 0.32F, 0.06F},
				new float[] {x - 0.07F, y - 0.38F, 0.06F}, TORCH, 7, 6, 2, 10, false, 0xFFFFFF, alpha, null);
		float flicker = 0.85F + 0.15F * (float) Math.sin(t * 13.0F) * (float) Math.sin(t * 7.3F);
		float[] p = new float[3];
		camera.project(x, y + 0.34F, 0.08F, p);
		float size = camera.zoom * p[2];
		Shapes.softDisc(graphics, p[0], p[1], size * 0.8F, FxMath.argb(0.06F * flicker * alpha, TORCHLIGHT), 2);
		Shapes.softDisc(graphics, p[0], p[1], size * 0.3F, FxMath.argb(0.16F * flicker * alpha, 0xFFD890), 2);
		Shapes.disc(graphics, p[0], p[1], size * 0.06F + 0.5F, FxMath.argb(alpha, 0xFFF0C0));
	}

	/** A purple crystal cluster on the floor: two crossed pictures with a glow. */
	private static void drawCrystal(GuiGraphicsExtractor graphics, Camera3D camera, float x, float z, float t, float alpha) {
		float size = 0.5F;
		for (int k = 0; k < 2; k++) {
			float dz = k == 0 ? size : -size;
			float[] a = {x - size, size * 2.0F, z - dz};
			float[] b = {x + size, size * 2.0F, z + dz};
			float[] c = {x - size, 0.0F, z - dz};
			Boxes3D.quad(graphics, camera, a, b, c, CLUSTER, 0, 0, 16, 16, false, 0xFFFFFF, alpha, null);
			Boxes3D.quad(graphics, camera, b, a, new float[] {x + size, 0.0F, z + dz}, CLUSTER, 0, 0, 16, 16, false, 0xFFFFFF, alpha, null);
		}
		float[] p = new float[3];
		camera.project(x, 0.4F, z, p);
		float pulse = 0.7F + 0.3F * (float) Math.sin(t * 2.0F + x);
		Shapes.softDisc(graphics, p[0], p[1], camera.zoom * p[2] * 0.6F, FxMath.argb(0.05F * pulse * alpha, 0xB65CFF), 2);
	}

	/** The glow of every gem that is out, a flash when it appears, and sparkles on the good ones. */
	private void drawGemGlow(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float sinceBurst = since("BURST", t);
		float fade = sinceBurst < 0.0F ? 1.0F : 1.0F - FxMath.clamp01(sinceBurst / 0.25F);
		if (fade <= 0.0F) {
			return;
		}
		float[] p = new float[3];
		for (int k = 0; k < MINED.length; k++) {
			float s = sinceBreak(k, t);
			if (s < 0.0F) {
				continue;
			}
			float[] cell = cellCenter(k);
			camera.project(cell[0], cell[1], GEM_Z + 0.3F, p);
			Gem gem = GEMS[gemKinds[k]];
			ScathaPet.Quality quality = qualities[k];
			float q = quality.ordinal() / 4.0F;
			float size = camera.zoom * p[2];
			float pulse = 0.75F + 0.25F * (float) Math.sin(t * 4.0F + k * 1.3F);
			Shapes.softDisc(graphics, p[0], p[1], size * (0.45F + 0.2F * q), FxMath.argb(alpha * fade * (0.08F + 0.07F * q) * pulse, gem.color()), 2);
			// The flash as the block breaks.
			float flash = 1.0F - FxMath.clamp01(s / 0.3F);
			if (flash > 0.0F) {
				Shapes.softDisc(graphics, p[0], p[1], size * (0.55F + 0.35F * q) * (1.15F - 0.3F * flash), FxMath.argb(alpha * 0.3F * flash, gem.color()), 2);
				Shapes.disc(graphics, p[0], p[1], size * 0.12F * flash, FxMath.argb(alpha * flash, 0xFFFFFF));
			}
			// Sparkles: one for a Flawless gem, three for a Perfect one, always for the best.
			int sparkles = quality == ScathaPet.Quality.PERFECT ? 3 : quality == ScathaPet.Quality.FLAWLESS ? 1 : 0;
			for (int i = 0; i < sparkles; i++) {
				float phase = (t * 1.3F + Shapes.hash(k * 7 + i)) % 1.0F;
				float sx = p[0] + (Shapes.hash(k * 11 + i * 3 + (int) (t * 1.3F + Shapes.hash(k * 7 + i))) - 0.5F) * size * 0.9F;
				float sy = p[1] + (Shapes.hash(k * 13 + i * 5 + (int) (t * 1.3F + Shapes.hash(k * 7 + i))) - 0.5F) * size * 0.9F;
				float twinkle = (float) Math.sin(Math.PI * phase);
				star(graphics, sx, sy, 1.0F + 2.5F * twinkle, FxMath.argb(alpha * fade * twinkle, quality == ScathaPet.Quality.PERFECT ? 0xFFF0A0 : 0xFFFFFF));
			}
		}
	}

	/** A four-pointed sparkle. */
	private static void star(GuiGraphicsExtractor graphics, float x, float y, float length, int argb) {
		int cx = Math.round(x);
		int cy = Math.round(y);
		int l = Math.round(length);
		graphics.fill(cx - l, cy, cx + l + 1, cy + 1, argb);
		graphics.fill(cx, cy - l, cx + 1, cy + l + 1, argb);
	}

	// ----- The burst -----

	/** A piece of wall or a gem flying out when the Scatha breaks through. */
	private record Chunk(float x, float y, float z, float vx, float vy, float vz, float[] axis, float spin, float size, Skin skin, int gem) {
	}

	private void makeChunks() {
		int salt = 900;
		for (int column = 0; column < COLUMNS; column++) {
			for (int row = 0; row < ROWS; row++) {
				if (minedIndex(column, row) >= 0) {
					continue;
				}
				float x = column - 2.0F;
				float y = row + 0.5F;
				chunks.add(chunk(x, y, -0.5F, salt++, 0.45F + 0.25F * Shapes.hash(salt * 3), row == 0 ? COBBLE : STONE, -1));
				chunks.add(chunk(x + 0.2F, y - 0.2F, -0.3F, salt++, 0.25F + 0.15F * Shapes.hash(salt * 3), STONE, -1));
			}
		}
		for (int i = 0; i < 6; i++) {
			chunks.add(chunk(-2.0F + 4.0F * Shapes.hash(salt * 5), 0.5F + 3.0F * Shapes.hash(salt * 5 + 1), POCKET_BACK + 0.3F, salt++, 0.5F,
					DEEPSLATE, -1));
		}
		for (int k = 0; k < MINED.length; k++) {
			float[] cell = cellCenter(k);
			chunks.add(chunk(cell[0], cell[1], GEM_Z, salt++, 0.34F, GEMS[gemKinds[k]].glass(), k));
		}
	}

	private static Chunk chunk(float x, float y, float z, int salt, float size, Skin skin, int gem) {
		float vx = x * 0.7F + (Shapes.hash(salt * 7 + 1) - 0.5F) * 2.0F;
		float vy = 2.0F + 3.0F * Shapes.hash(salt * 7 + 2);
		float vz = 1.5F + 2.2F * Shapes.hash(salt * 7 + 3) + (z < -1.0F ? 1.5F : 0.0F);
		float ax = Shapes.hash(salt * 7 + 4) - 0.5F;
		float ay = Shapes.hash(salt * 7 + 5) - 0.5F;
		float az = Shapes.hash(salt * 7 + 6) - 0.5F;
		float length = Math.max(0.01F, (float) Math.sqrt(ax * ax + ay * ay + az * az));
		float spin = (6.0F + 8.0F * Shapes.hash(salt * 7 + 7)) * (Shapes.hash(salt * 7 + 8) < 0.5F ? -1.0F : 1.0F);
		return new Chunk(x, y, z, vx, vy, vz, new float[] {ax / length, ay / length, az / length}, spin, size, skin, gem);
	}

	/** Where a chunk is {@code s} seconds after the burst: x, y, z and its turn. It bounces once and lies still. */
	private static float[] chunkAt(Chunk chunk, float s) {
		float r = chunk.size() / 2.0F;
		float land = (chunk.vy() + (float) Math.sqrt(chunk.vy() * chunk.vy() + 2.0F * GRAVITY * Math.max(0.0F, chunk.y() - r))) / GRAVITY;
		if (s <= land) {
			return new float[] {chunk.x() + chunk.vx() * s, chunk.y() + chunk.vy() * s - 0.5F * GRAVITY * s * s, chunk.z() + chunk.vz() * s,
					chunk.spin() * s};
		}
		float lx = chunk.x() + chunk.vx() * land;
		float lz = chunk.z() + chunk.vz() * land;
		float impact = GRAVITY * land - chunk.vy();
		float up = 0.3F * impact;
		float hop = 2.0F * up / GRAVITY;
		float u = Math.min(s - land, hop);
		float y = r + up * u - 0.5F * GRAVITY * u * u;
		return new float[] {lx + 0.35F * chunk.vx() * u, Math.max(r, y), lz + 0.35F * chunk.vz() * u, chunk.spin() * (land + 0.5F * u)};
	}

	private void addChunks(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, float s, float alpha) {
		for (Chunk chunk : chunks) {
			float[] at = chunkAt(chunk, s);
			pieces.add(new Piece(camera.depth(at[0], at[1], at[2]), () -> {
				if (chunk.gem() >= 0) {
					drawGem(graphics, camera, chunk.gem(), at[0], at[1], at[2], at[3], chunk.size(), s, alpha);
					float[] p = new float[3];
					camera.project(at[0], at[1], at[2], p);
					Shapes.softDisc(graphics, p[0], p[1], camera.zoom * p[2] * 0.3F,
							FxMath.argb(0.12F * alpha, GEMS[gemKinds[chunk.gem()]].color()), 2);
				} else {
					Basis basis = Basis.world(at[0], at[1], at[2]).scaled(chunk.size()).turned(chunk.axis()[0], chunk.axis()[1], chunk.axis()[2], at[3]);
					Boxes3D.cube(graphics, camera, basis, 16.0F, chunk.skin(), shade(at[0], at[1], at[2], 1.0F), alpha);
				}
			}));
		}
	}

	/** Dust that trickles from the roof while the tunnel rumbles, and a cloud when the wall breaks. */
	private void drawDust(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float rumble = since("RUMBLE", t);
		float sinceBurst = since("BURST", t);
		float[] p = new float[3];
		if (rumble >= 0.0F && (sinceBurst < 0.4F)) {
			for (int i = 0; i < 26; i++) {
				float start = 0.9F * Shapes.hash(i + 1100);
				float s = rumble - start;
				if (s < 0.0F) {
					continue;
				}
				float fall = (s * 0.9F) % 1.0F;
				float x = -3.0F + 6.0F * Shapes.hash(i + 1110);
				float z = 0.1F + 1.2F * Shapes.hash(i + 1120);
				float y = 6.8F - 7.0F * fall * fall;
				if (y < 0.0F) {
					continue;
				}
				camera.project(x, y, z, p);
				graphics.fill(Math.round(p[0]), Math.round(p[1]), Math.round(p[0]) + 1, Math.round(p[1]) + 2, FxMath.argb(alpha * 0.7F, 0x9A94A8));
			}
		}
		if (sinceBurst >= 0.0F && sinceBurst < 1.4F) {
			float f = sinceBurst / 1.4F;
			for (int i = 0; i < 16; i++) {
				float angle = (float) (Math.PI * 2.0 * Shapes.hash(i + 1130));
				float out = (0.6F + 2.2F * Shapes.hash(i + 1140)) * FxMath.easeOutCubic(f);
				float x = (float) Math.cos(angle) * out;
				float y = 0.4F + 3.0F * Shapes.hash(i + 1150) + 0.4F * f;
				float z = 0.3F + Math.abs((float) Math.sin(angle)) * out;
				camera.project(x, y, z, p);
				Shapes.softDisc(graphics, p[0], p[1], camera.zoom * p[2] * (0.4F + 0.6F * f), FxMath.argb(alpha * 0.16F * (1.0F - f), 0x8C8698), 2);
			}
		}
	}

	// ----- The Scatha and you -----

	private void addScatha(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float sinceBurst = since("BURST", t);
		if (sinceBurst < 0.0F) {
			return;
		}
		float hit = sinceHit(t);
		float fade = hit < 0.0F ? 1.0F : 1.0F - FxMath.clamp01((hit - 0.3F) / 0.2F);
		if (fade <= 0.01F) {
			return;
		}
		float[] root = scathaRoot(t);
		float roll = hit < 0.0F ? 0.0F : (float) Math.sqrt(FxMath.clamp01(hit / 0.35F)) * (float) Math.PI / 2.0F;
		Basis basis = giant(root[0], root[3], root[1], root[2], root[4], roll);
		// It writhes, faster while it bursts out; it stops once dead.
		float age = hit >= 0.0F ? (since("STRIKE", t) - hit) * 12.0F : t * (sinceBurst < 0.6F ? 22.0F : 12.0F);
		int tint = FxMath.mix(shade(root[0], 1.0F, root[1], 1.2F), 0xFFFFFF, 0.15F);
		if (hit >= 0.0F) {
			tint = FxMath.mix(tint, 0xFF3030, 0.55F);
		}
		float a = alpha * fade;
		float[] p = new float[3];
		float[] offsets = new float[SEGMENT_SIZES.length];
		float[] turns = new float[SEGMENT_SIZES.length];
		for (int i = 0; i < SEGMENT_SIZES.length; i++) {
			float wave = age * 0.9F + i * 0.15F * (float) Math.PI;
			turns[i] = (float) Math.cos(wave) * (float) Math.PI * 0.05F * (1 + Math.abs(i - 2));
			offsets[i] = (float) Math.sin(wave) * (float) Math.PI * 0.2F * Math.abs(i - 2);
		}
		int skinTint = tint;
		for (int i = 0; i < SEGMENT_SIZES.length; i++) {
			int[] size = SEGMENT_SIZES[i];
			int[] uv = SEGMENT_TEXTURES[i];
			Basis segment = basis.part(offsets[i], 24 - size[1], SEGMENT_Z[i], 0.0F, turns[i], 0.0F);
			segment.point(0.0F, size[1] / 2.0F, 0.0F, p);
			Boxes3D.Decal decal = i == 0 && hit < 0.0F ? eyes(t) : null;
			pieces.add(new Piece(camera.depth(p[0], p[1], p[2]), () -> Boxes3D.box(graphics, camera, segment, -size[0] / 2.0F, 0.0F, -size[2] / 2.0F,
					size[0], size[1], size[2], 0.0F, SILVERFISH, uv[0], uv[1], false, skinTint, a, decal)));
		}
		// The grey fur along its back, as in Minecraft: over segments 2, 4 and 1.
		addFur(pieces, graphics, camera, basis, offsets[2], 16.0F, SEGMENT_Z[2], turns[2], -5.0F, 10, 8, SEGMENT_SIZES[2][2], 20, 0, skinTint, a);
		addFur(pieces, graphics, camera, basis, offsets[4], 20.0F, SEGMENT_Z[4], turns[4], -3.0F, 6, 4, SEGMENT_SIZES[4][2], 20, 11, skinTint, a);
		addFur(pieces, graphics, camera, basis, offsets[1], 19.0F, SEGMENT_Z[1], turns[1], -3.0F, 6, 5, SEGMENT_SIZES[1][2], 20, 18, skinTint, a);
		// A glow of the pet's colour around it.
		float[] mid = new float[3];
		basis.point(0.0F, 20.0F, 2.0F, mid);
		pieces.add(new Piece(camera.depth(mid[0], mid[1], mid[2]) - 2.0F, () -> {
			float[] q = new float[3];
			camera.project(mid[0], mid[1], mid[2], q);
			Shapes.softDisc(graphics, q[0], q[1], camera.zoom * q[2] * 1.8F, FxMath.argb(0.06F * a, rarity.color()), 2);
		}));
	}

	/** Two glowing red eyes on the front of its head. */
	private static Boxes3D.Decal eyes(float t) {
		int color = FxMath.argb(0.75F + 0.25F * (float) Math.sin(t * 6.0F), 0xFF3A3A);
		return graphics -> {
			graphics.fill(0, 0, 1, 1, color);
			graphics.fill(2, 0, 3, 1, color);
		};
	}

	private static void addFur(List<Piece> pieces, GuiGraphicsExtractor graphics, Camera3D camera, Basis basis, float x, float y, float z, float turn,
			float x0, int w, int h, int d, int u, int v, int tint, float alpha) {
		Basis fur = basis.part(x, y, z, 0.0F, turn, 0.0F);
		float[] p = new float[3];
		fur.point(0.0F, h / 2.0F, 0.0F, p);
		pieces.add(new Piece(camera.depth(p[0], p[1], p[2]) + 0.05F,
				() -> Boxes3D.box(graphics, camera, fur, x0, 0.0F, -SEGMENT_SIZES[4][2] * 0.5F, w, h, d, 0.0F, SILVERFISH, u, v, false, tint, alpha, null)));
	}

	private void drawYou(GuiGraphicsExtractor graphics, SceneFrame frame, Camera3D camera, Minecraft minecraft, float t, float[] you) {
		HumanoidRenderState state = Models3D.player(minecraft, Items.DIAMOND_PICKAXE);
		if (state == null) {
			return;
		}
		state.ageInTicks = t * 20.0F;
		int part = clock.partAt(t);
		float mine = since("MINE", t);
		if (part == clock.indexOf("MINE") && mine >= 0.0F && mine < MINED.length * BLOCK_TIME) {
			state.attackTime = FxMath.clamp01((mine % SWING_TIME) / (SWING_TIME * 0.9F));
			int k = Math.min(MINED.length - 1, (int) (mine / BLOCK_TIME));
			float[] cell = cellCenter(k);
			float dx = cell[0] - you[0];
			float dz = -0.2F - you[1];
			state.xRot = -(float) Math.toDegrees(Math.atan2(cell[1] - 1.62F, Math.sqrt(dx * dx + dz * dz)));
		} else if (part == clock.indexOf("RUMBLE")) {
			state.walkAnimationSpeed = 0.5F;
			state.walkAnimationPos = t * 6.0F;
		} else if (part == clock.indexOf("STRIKE")) {
			float s = since("STRIKE", t);
			if (s >= 0.15F && s < 0.45F) {
				state.attackTime = FxMath.clamp01((s - 0.15F) / 0.25F);
			} else if (s < 0.15F) {
				state.walkAnimationSpeed = 1.0F;
				state.walkAnimationPos = t * 12.0F;
			}
		} else if (clock.sinceReveal(t) >= 0.0F) {
			mainArmPose(state, HumanoidModel.ArmPose.THROW_TRIDENT);
		}
		float[] p = new float[3];
		camera.project(you[0], 0.9F + you[3], you[1], p);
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

	/** The white cloud the Scatha leaves when it dies, as in Minecraft. */
	private void drawPoof(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float hit = sinceHit(t);
		if (hit < 0.25F || clock.sinceReveal(t) >= 0.4F) {
			return;
		}
		float f = FxMath.clamp01((hit - 0.25F) / 0.8F);
		float[] root = scathaRoot(t);
		float[] p = new float[3];
		for (int i = 0; i < 16; i++) {
			float along = -0.6F + 2.6F * Shapes.hash(i + 1200);
			float x = root[0] + (float) Math.sin(root[2]) * along + (Shapes.hash(i + 1210) - 0.5F) * 0.8F;
			float z = root[1] + (float) Math.cos(root[2]) * along + (Shapes.hash(i + 1220) - 0.5F) * 0.8F;
			float y = 0.3F + 0.6F * Shapes.hash(i + 1230) + 0.7F * f;
			camera.project(x, y, z, p);
			float size = camera.zoom * p[2] * (0.08F + 0.16F * f);
			int color = i % 3 == 0 ? 0xFFFFFF : 0xC8C8D0;
			Shapes.disc(graphics, p[0], p[1], size, FxMath.argb(alpha * 0.7F * (1.0F - f), color));
		}
	}

	/** The pet as it comes out of the cloud, before the reveal takes it up. */
	private void drawPet(GuiGraphicsExtractor graphics, Camera3D camera, float t, float alpha) {
		float hit = sinceHit(t);
		if (hit < 0.3F || clock.sinceReveal(t) >= 0.0F) {
			return;
		}
		float f = FxMath.clamp01((hit - 0.3F) / 0.3F);
		float[] at = petPlace(t);
		float[] p = new float[3];
		camera.project(at[0], at[1] + 0.3F * f, at[2], p);
		float size = 0.55F * camera.zoom * p[2] * FxMath.easeOutBack(f);
		Shapes.softDisc(graphics, p[0], p[1], size * 1.4F, FxMath.argb(0.2F * alpha * f, rarity.color()), 2);
		dev.rngdropfx.items.ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, p[0], p[1], size);
	}

	// ----- On top -----

	/** "+ Perfect Ruby" rising from every gem as it appears, in the colour of its quality. */
	private void drawFloaters(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float alpha) {
		if (since("BURST", t) >= 0.0F) {
			return;
		}
		float[] p = new float[3];
		for (int k = 0; k < MINED.length; k++) {
			float s = sinceBreak(k, t);
			if (s < 0.0F || s > 1.1F) {
				continue;
			}
			float[] cell = cellCenter(k);
			camera.project(cell[0], cell[1] + 0.3F, 0.2F, p);
			float rise = 16.0F * FxMath.easeOutCubic(FxMath.clamp01(s / 1.1F));
			float fade = alpha * FxMath.clamp01(s / 0.1F) * (1.0F - FxMath.clamp01((s - 0.75F) / 0.35F));
			ScathaPet.Quality quality = qualities[k];
			Gem gem = GEMS[gemKinds[k]];
			String text = "+ " + quality.label() + " " + gem.name();
			float scale = 0.55F + 0.05F * quality.ordinal();
			float y = p[1] - 10.0F - rise;
			int width = Math.round(font.width(text) * scale);
			float left = Math.max(6.0F + 6.0F, Math.min(SceneFrame.WIDTH - 6.0F - width, p[0] - width / 2.0F));
			// A small gem before the words.
			float gx = left - 5.0F;
			float gy = y + 3.5F * scale / 0.6F;
			int gemColor = FxMath.argb(fade, gem.color());
			Sprites.triangle(graphics, gx - 3.0F, gy, gx + 3.0F, gy, gx, gy - 3.5F, gemColor);
			Sprites.triangle(graphics, gx - 3.0F, gy, gx + 3.0F, gy, gx, gy + 3.5F, gemColor);
			SceneReveal.centered(graphics, font, text, left + width / 2.0F, y, scale, FxMath.argb(fade, readable(quality.color())), true);
		}
	}

	/** Hypixel's quality colours, a little lighter so the dark ones stay readable on the cave. */
	private static int readable(int rgb) {
		return FxMath.mix(rgb, 0xFFFFFF, rgb == 0x5555FF || rgb == 0xAA00AA ? 0.3F : 0.0F);
	}

	private void drawNameplate(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float alpha) {
		float sinceBurst = since("BURST", t);
		float hit = sinceHit(t);
		if (sinceBurst < 0.45F || clock.sinceReveal(t) >= 0.0F || hit > 0.4F) {
			return;
		}
		float fade = alpha * FxMath.clamp01((sinceBurst - 0.45F) / 0.2F) * (hit < 0.0F ? 1.0F : 1.0F - FxMath.clamp01((hit - 0.2F) / 0.2F));
		float[] root = scathaRoot(t);
		float[] p = new float[3];
		camera.project(root[0], 2.0F + root[3], root[1], p);
		float scale = Math.max(0.5F, Math.min(0.9F, 0.7F * camera.zoom * p[2] / 24.0F));
		float y = p[1] - 10.0F * scale;
		SceneReveal.centered(graphics, font, "Scatha", p[0], y, scale, FxMath.argb(fade, 0xFF5555), true);
		float health = hit >= 0.0F ? 0.0F : 1.0F;
		float half = 22.0F * scale;
		int left = Math.round(p[0] - half);
		int right = Math.round(p[0] + half);
		int top = Math.round(y + 9.0F * scale);
		graphics.fill(left - 1, top - 1, right + 1, top + 3, FxMath.argb(fade, 0x000000));
		graphics.fill(left, top, left + Math.round((right - left) * health), top + 2, FxMath.argb(fade, 0x55FF55));
	}

	/** "You hear the sound of something approaching…" while the tunnel rumbles. */
	private void drawApproach(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		float rumble = since("RUMBLE", t);
		float sinceBurst = since("BURST", t);
		if (rumble < 0.0F || sinceBurst > 0.4F) {
			return;
		}
		float in = FxMath.clamp01(rumble / 0.25F) * (1.0F - FxMath.clamp01(sinceBurst / 0.4F));
		String text = Component.translatable("rngdropfx.scatha.approach").getString();
		SceneReveal.fitted(graphics, font, text, 160.0F, LETTERBOX + 8.0F, 0.85F, FxMath.argb(alpha * in, 0xFF5555), true);
	}

	private void drawReveal(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, float sinceReveal, float cover, RngConfig config,
			Confetti confetti, SceneFrame frame, int width) {
		float alpha = clock.revealVisibility(t) * cover;
		graphics.fill(0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
				FxMath.argb(0.5F * FxMath.clamp01(sinceReveal / 0.5F) * alpha, 0x05040A));
		if (!revealConfetti && config.confetti) {
			revealConfetti = true;
			int[] palette = gemPalette();
			palette[palette.length - 1] = rarity.color();
			confetti.burst(frame.screenX(160.0F), frame.screenY(58.0F), rarity == ScathaPet.Rarity.LEGENDARY ? 140 : 90, palette, 1.2F);
			if (rarity == ScathaPet.Rarity.LEGENDARY) {
				confetti.rain(width, 60, palette);
			}
		}
		float[] at = petPlace(t);
		float[] p = new float[3];
		camera.project(at[0], at[1] + 0.3F, at[2], p);
		float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.7F));
		float itemX = lerp(p[0], 160.0F, rise);
		float itemY = lerp(p[1], 58.0F, rise);
		SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, 40.0F, 160.0F, 88.0F, alpha, rarity.color(),
				subtitle(), true, config.lightRays);
	}

	/** "Crystal Hollows • 4× Perfect": how many of the best gems you mined. */
	private String subtitle() {
		ScathaPet.Quality best = ScathaPet.Quality.ROUGH;
		for (ScathaPet.Quality quality : qualities) {
			if (quality.ordinal() > best.ordinal()) {
				best = quality;
			}
		}
		int count = 0;
		for (ScathaPet.Quality quality : qualities) {
			if (quality == best) {
				count++;
			}
		}
		return "Crystal Hollows • " + count + "× " + best.label();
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
