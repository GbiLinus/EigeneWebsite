package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.ScathaPet;
import dev.rngdropfx.fx.Boxes3D.Basis;
import dev.rngdropfx.fx.Boxes3D.Piece;
import dev.rngdropfx.fx.Boxes3D.Skin;
import dev.rngdropfx.items.IconTextures;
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
 * The Scatha pet as a sniper film in the Crystal Hollows. The Scatha crawls out of the dark into a hall full of glowing
 * crystals; you lie at the end of an old mine tunnel with a rifle and take it apart through the scope, tail first. A
 * Scatha is a chain of heads, and each of its five parts carries crystals of what it drops: the Worm Membranes from the
 * tail, the Flawed Gemstones from the body, sometimes the Dwarven O's Block Bran from the neck. The last shot is a
 * headshot with a film of its own: the breath is held, the camera flies beside the bullet in slow motion, the head
 * bursts, and out of it comes the Scatha pet, which drops at Common rarity only.
 *
 * <p>Shot on painted sets, see {@link PlateShot} and {@code blender/cavern.py}, and filmed on the {@link CinemaStage}.
 * The scope, the loot list and the titles lie sharp over the film.
 */
final class ScathaAnimation implements HudAnimation {
	private static final String[] PARTS = {"IN", "INTRO", "SCOPE", "SHOT1", "SHOT2", "SHOT3", "SHOT4", "AIM", "BULLET", "HEADSHOT", "REVEAL", "OUTRO"};
	private static final float[] LENGTHS = {0.35F, 1.35F, 0.8F, 0.74F, 0.74F, 0.74F, 0.74F, 0.85F, 1.2F, 1.0F, 2.6F, 0.5F};
	/** The scene fades in during IN; INTRO is the Scatha crawling out of the dark. */
	private static final int INTRO = 1;
	private static final int SCOPE = 2;
	private static final int SHOT1 = 3;
	private static final int SHOTS = 4;
	private static final int AIM = 7;
	private static final int BULLET = 8;
	private static final int HEADSHOT = 9;
	private static final int REVEAL = 10;
	/** The film of a kill that left no pet: it starts with the held breath, and the last shot misses. */
	private static final float[] KILL_LENGTHS = {0.35F, 1.35F, 0.8F, 0.74F, 0.74F, 0.74F, 0.74F, 0.85F, 1.2F, 1.15F, 0.0F, 0.45F};
	private static final float KILL_FADE = 0.25F;
	/** It plays faster than the film of the pet. */
	private static final float KILL_SPEED = 1.3F;
	/** The bullet that misses ends in a crystal behind the Scatha, so many seconds after it passed the head. */
	private static final float[] ASTRAY = {-3.2F, 1.3F, -17.2F};
	private static final float PASSES = 0.12F;
	/** Then the Scatha digs itself in: from here on, for so long. */
	private static final float DIGS = 0.36F;
	private static final float DIG_TIME = 0.42F;
	/** In a shot: the trigger is pulled after this many seconds, and the bullet takes {@link #FLIGHT_TIME} to arrive. */
	private static final float FIRE = 0.27F;
	private static final float FLIGHT_TIME = 0.05F;
	/** The camera flies beside the last bullet for so long, then it waits at the Scatha's head. */
	private static final float BESIDE = 0.66F;
	/** The head holds still for a moment when the bullet hits it. */
	private static final float HOLD = 0.12F;
	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;
	private static final float BARS = 13.0F;

	/** The painted sets: the hall from the ground, through the scope, beside the bullet, before the head. */
	private static final String LAIR = "scatha_lair";
	private static final String SCOPED = "scatha_scope";
	private static final String FLIGHT = "scatha_flight";
	private static final String FACE = "scatha_head";
	private static final String[] SETS = {LAIR, SCOPED, FLIGHT, FACE};

	/** The Scatha's heads have the Scatha pet's skin; it is on Mojang's texture server under this hash. */
	static final String SKIN_HASH = "df03ad96092f3f789902436709cdf69de6b727c121b3c2daef9ffa1ccaed186c";
	/** Until the skin is there (or without the internet): dark heads of polished blackstone. */
	private static final Skin FALLBACK = new Skin(Identifier.withDefaultNamespace("textures/block/polished_blackstone.png"), 16, 16);
	/** What the head is made of inside: the crystal it ate. */
	private static final Skin CRYSTAL = new Skin(Identifier.withDefaultNamespace("textures/block/amethyst_block.png"), 16, 16);
	private static final Atlas.Flipbook BALL = Atlas.book("bullet");
	private static final Atlas.Flipbook SMOKE = Atlas.book("smoke");
	private static final Atlas.Sprite STREAK = Atlas.sprite("streak");

	// ----- The hall and the worm, in blocks; the same numbers as in blender/cavern.py -----

	/** Where you lie with the rifle, and where its muzzle is. */
	private static final float[] EYE = {0.35F, 1.62F, 15.0F};
	private static final float[] MUZZLE = {0.35F, 1.48F, 14.3F};
	/** Where along the hall the head is when the last bullet hits it, and how fast the Scatha crawls. */
	private static final float HIT_Z = -5.7F;
	private static final float CRAWL = 1.55F;
	/** Distance between the parts, and the size of one head. */
	private static final float GAP = 0.8F;
	private static final float HEAD = 0.9F;
	/** A head is 8 texture pixels wide; this many sixteenths of a block per pixel make it {@link #HEAD} wide. */
	private static final float SCALE = HEAD / 0.5F;
	private static final float GRAVITY = 14.0F;
	private static final int VIOLET = 0xA468FF;
	private static final int MAGENTA = 0xFF5CC8;
	private static final int CYAN = 0x4FC8FF;
	private static final int SAPPHIRE = 0x5C8CFF;
	private static final int AMBER = 0xFFB050;
	/** The crystals that light the hall: place, how big they are, colour. */
	private static final float[][] CRYSTALS = {{-4.0F, 1.7F, -8.7F, 3.0F, VIOLET}, {-3.7F, 3.0F, -12.6F, 2.1F, VIOLET}, {4.2F, 1.6F, -11.1F, 2.7F, CYAN},
			{4.1F, 2.9F, -8.0F, 1.7F, CYAN}, {-3.0F, 4.9F, -10.4F, 1.9F, MAGENTA}, {3.2F, 1.2F, -16.6F, 2.0F, MAGENTA}, {-3.2F, 1.3F, -17.2F, 2.2F, CYAN},
			{-1.4F, 1.6F, -23.9F, 2.6F, MAGENTA}, {-2.5F, 0.4F, -6.2F, 1.0F, SAPPHIRE}, {2.4F, 0.4F, -14.2F, 0.9F, AMBER}};

	/** The sets are painted for the eye; the film's own contrast comes on top of them. */
	private static final int SET = 0xFFCDCED6;
	private static final int ACCENT = 0xC9B8FF;
	private static final int RED = 0xFF4040;
	private static final int FIRELIGHT = 0xFFB45A;
	private static final int HAZE = 0x9A8CD8;
	/** What the pieces of the head are tinted with. */
	private static final int[] GEMS = {0xFFFFFF, 0xFFD8F4, 0xE0E4FF, 0xFFFFFF, 0xF4D0FF};
	private static final int MEMBRANE = 0xD9C6F2;
	/** What a burst throws into the air of the hall: pale smoke and white light, whatever the part carried. */
	private static final int DUST = 0xD6CCEC;
	private static final int GLARE = 0xE6DAFF;
	private static final int[] MOTES = {0xC8A0FF, 0x90D8FF, 0xFFA8E0};
	/** The scope: centre and radius on the stage. */
	private static final float SCOPE_X = 160.0F;
	private static final float SCOPE_Y = 90.0F;
	private static final float SCOPE_R = 78.0F;
	/** The length of the rifle scope's lens in stage units: as it is raised, at every shot, while the breath is held. */
	private static final float LENS_RAISED = 1160.0F;
	private static final float LENS_SHOT = 1300.0F;
	private static final float LENS_HELD = 1680.0F;
	/** Where the icons of the loot list are, and how long an item flies until it is there. */
	private static final float FEED_X = 250.0F;
	private static final float ARRIVES = 0.52F;

	/** A piece of a head flying off: where it starts, how fast, how it spins and which bit of the skin it shows. */
	private record Chunk(float x, float y, float z, float vx, float vy, float vz, float[] axis, float spin, int u, int v, float size, int gem) {
	}

	private final DropEvent event;
	/** Without a pet, see {@link #KILL_LENGTHS}; it starts so many seconds into the film. */
	private final boolean kill;
	private final float from;
	private final int dropNumber;
	private final ScathaPet.Rarity rarity;
	private final float speed;
	private final boolean preview;
	private boolean fullscreen;
	private final SceneClock clock;
	/** The Scatha slows down with the bullet. */
	private final TimeWarp crawl;
	/** The head's place along the hall at the start. */
	private final float start;
	/** What each part drops, head (0) to tail (4). */
	private final List<List<ScathaPet.Loot>> loot = new ArrayList<>();
	private final List<List<Chunk>> chunks = new ArrayList<>();
	private long askedNanos;
	private long startNanos = -1L;
	private ItemStack fallback;

	private int squelches;
	private boolean scoped;
	private int fired;
	private int hit;
	private int heartbeats;
	private boolean bulletSound;
	private boolean headshot;
	private boolean revealed;

	ScathaAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this(event, dropNumber, durationMultiplier, preview, false);
	}

	/** The missed shot for a Scatha that left no pet. */
	static ScathaAnimation kill(float durationMultiplier) {
		return new ScathaAnimation(ScathaPet.killed(), 0, durationMultiplier, false, true);
	}

	private ScathaAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview, boolean kill) {
		this.event = event;
		this.kill = kill;
		this.dropNumber = dropNumber;
		this.rarity = ScathaPet.rarity(event);
		this.speed = (kill ? KILL_SPEED : 1.0F) / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.SCATHA);
		this.clock = new SceneClock(PARTS, kill ? KILL_LENGTHS : LENGTHS, REVEAL, kill ? 0.0F : 2.0F);
		this.from = kill ? clock.start(AIM) : 0.0F;
		if (kill) {
			// The body is gone already, and so are its sounds.
			this.squelches = 3;
			this.scoped = true;
			this.fired = SHOTS;
			this.hit = SHOTS;
		}
		float bullet = clock.start(BULLET);
		this.crawl = new TimeWarp(List.of(new TimeWarp.Segment(bullet, kill ? clock.start(HEADSHOT) : bullet + 20.0F, 0.08F, 0.3F, 0.0F)), clock.duration() + 1.0F);
		float at = impact(ScathaPet.HEAD);
		float lurches = 0.0F;
		for (int part = ScathaPet.TAIL; part > ScathaPet.HEAD; part--) {
			lurches += lurch(at - impact(part));
		}
		this.start = HIT_Z - CRAWL * crawl.story(at) - lurches;
		int seed = dropNumber * 7919 + event.itemName().hashCode();
		// The film cannot know of the Bran, so it promises none.
		while (kill && ScathaPet.branDrops(seed)) {
			seed++;
		}
		for (int part = 0; part < ScathaPet.PARTS; part++) {
			loot.add(ScathaPet.loot(part, seed));
			chunks.add(makeChunks(part, part == ScathaPet.HEAD ? 46 : 16, seed + part * 101));
		}
		// The skin is small; ask for it now, so it is there when the Scatha comes out of the dark.
		IconTextures.skin(SKIN_HASH, RngConfig.get().internetAccess);
	}

	/** Reads the sets of the film in the background. */
	static void prepare() {
		PlateShot.prepare(AnimationKind.SCATHA, SETS);
	}

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.SCATHA;
	}

	private float time() {
		return startNanos < 0L ? from : from + (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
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
		if (startNanos >= 0L || !PlateShot.ready(askedNanos, SETS)) {
			return;
		}
		startNanos = SceneTime.nanos();
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.AMBIENT_CAVE.value(), 0.8F, 0.5F);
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
		return FxMath.clamp01((time() - from) / Math.max(0.01F, clock.duration() - from));
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		float cover = kill ? Math.min(clock.cover(t), FxMath.clamp01((t - from) / KILL_FADE)) : clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		// Asks for the skin of a head early, so it is there when the drop appears.
		ItemImages.cube(SceneReveal.imageName(event));
		Atlas.keepPlates(SETS);
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen);
		Skin skin = skin();
		PlateShot.show(graphics, FilmWindow.of(graphics, frame, cover, ACCENT), preview, (on, plain) -> new Shot(font, on, t, plain, skin),
				shown -> shown.titles(graphics, frame));
		if (!preview && clock.partAt(t) <= REVEAL) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	/** The Scatha's skin once it is loaded, or null for the stand-in heads. */
	private static Skin skin() {
		IconTextures.Icon icon = IconTextures.skin(SKIN_HASH, RngConfig.get().internetAccess);
		if (icon.state() != IconTextures.State.READY || icon.width() != 64 || icon.height() != 64) {
			return null;
		}
		return new Skin(BrightSkin.of(icon.texture()), 64, 64);
	}

	// ----- Sound -----

	@Override
	public void tick(Minecraft minecraft) {
		roll(minecraft);
		float t = time();
		if (startNanos < 0L || !RngConfig.get().sounds || clock.partAt(t) > REVEAL) {
			return;
		}
		// "You hear the sound of something approaching…": the Scatha's squelch, three times.
		while (squelches < 3 && t >= 0.25F + squelches * 0.35F && clock.partAt(t) <= SCOPE) {
			squelches++;
			SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 0.55F + 0.05F * squelches, 0.9F);
			if (squelches == 3) {
				SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_AMBIENT, 0.5F, 0.8F);
			}
		}
		if (!scoped && clock.partAt(t) >= SCOPE) {
			scoped = true;
			SoundScheduler.playNow(minecraft, SoundEvents.SPYGLASS_USE, 0.8F, 1.0F);
		}
		while (fired < SHOTS && t >= fireTime(fired)) {
			fired++;
			SoundScheduler.playNow(minecraft, SoundEvents.CROSSBOW_SHOOT, 0.65F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.FIREWORK_ROCKET_BLAST, 1.7F, 0.55F);
		}
		while (hit < SHOTS && t >= impact(ScathaPet.TAIL - hit)) {
			int part = ScathaPet.TAIL - hit;
			hit++;
			SoundScheduler.playNow(minecraft, SoundEvents.SLIME_SQUISH, 0.8F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_HURT, 0.55F, 0.9F);
			for (ScathaPet.Loot item : loot.get(part)) {
				if (item.gem() >= 0) {
					SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.1F + 0.1F * hit, 0.7F);
				} else if (item.count() == 1) {
					// The Bran: a lucky one.
					SoundScheduler.playNow(minecraft, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, 0.7F);
				}
			}
			SoundScheduler.playNow(minecraft, SoundEvents.ITEM_PICKUP, 0.8F + 0.1F * hit, 0.6F);
		}
		float aim = clock.since(AIM, t);
		if (clock.partAt(t) == AIM) {
			// Breath held: the heart beats.
			int beats = (int) (aim / 0.36F) + 1;
			while (heartbeats < beats) {
				heartbeats++;
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.55F, 1.0F);
			}
		}
		if (!bulletSound && clock.partAt(t) >= BULLET) {
			bulletSound = true;
			SoundScheduler.playNow(minecraft, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.5F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.45F, 0.8F);
		}
		if (!headshot && clock.partAt(t) >= HEADSHOT) {
			headshot = true;
			if (kill) {
				SoundScheduler.playNow(minecraft, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.5F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.7F, 0.9F);
				SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_AMBIENT, 0.5F, 1.0F);
				SoundScheduler.playNow(minecraft, SoundEvents.GRAVEL_BREAK, 0.6F, 1.0F);
				return;
			}
			SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_BLOCK_BREAK, 0.8F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_CRIT, 0.9F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_DEATH, 0.5F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.5F);
		}
		if (!kill && !revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playTotemReveal(minecraft);
		}
	}

	// ----- When things happen -----

	/** Film time the trigger is pulled for body shot {@code shot} (0 is the tail). */
	private float fireTime(int shot) {
		return clock.start(SHOT1 + shot) + FIRE;
	}

	/** Film time the bullet reaches a part; the head is hit when the headshot begins. */
	private float impact(int part) {
		if (part == ScathaPet.HEAD) {
			return clock.start(HEADSHOT);
		}
		return fireTime(ScathaPet.TAIL - part) + FLIGHT_TIME;
	}

	// ----- Where the Scatha is -----

	/** How far the head has crawled at film time {@code t}: its z. Every hit makes the rest of it lurch forwards. */
	private float headZ(float t) {
		float z = start + CRAWL * crawl.story(t);
		for (int part = ScathaPet.TAIL; part > ScathaPet.HEAD; part--) {
			float since = t - impact(part);
			z += lurch(since);
		}
		return z;
	}

	/** How far a hit made the rest of it jump forwards, so many seconds later. */
	private static float lurch(float since) {
		return since > 0.0F ? 0.45F * (1.0F - (float) Math.exp(-4.0F * since)) : 0.0F;
	}

	private static float pathX(float z) {
		return 1.05F * (float) Math.sin(0.55F * z + 0.7F);
	}

	/** The centre of a part at film time {@code t}, or where it was when it was shot off: x, y, z and its facing. */
	private float[] part(int part, float t) {
		boolean dodges = kill && part == ScathaPet.HEAD;
		float at = dodges ? t : Math.min(t, impact(part));
		float z = headZ(at) - part * GAP;
		float x = pathX(z);
		float y = HEAD / 2.0F + 0.03F + 0.06F * (float) Math.sin(3.1F * at + z * 2.0F);
		// The parts that are left flinch at every hit.
		for (int other = ScathaPet.TAIL; other > part; other--) {
			float since = at - impact(other);
			if (since > 0.0F) {
				float jolt = (float) Math.exp(-5.0F * since);
				x += 0.22F * (float) Math.sin(18.0F * since + part) * jolt;
				if (part == ScathaPet.HEAD) {
					y += 0.3F * jolt * (float) Math.sin(Math.PI * Math.min(1.0F, since * 3.0F));
				}
			}
		}
		if (part == ScathaPet.HEAD && at >= clock.start(AIM)) {
			// It senses you: the head rises.
			y += 0.25F * FilmRig.smooth((at - clock.start(AIM)) / 0.5F);
		}
		float ahead = z + 0.1F;
		float facing = Camera3D.facing(x, z, pathX(ahead), ahead);
		if (dodges && t > impact(part)) {
			// Off to the side, and head first into the ground.
			float since = t - impact(part);
			x += 0.5F * FilmRig.smooth(since / 0.2F);
			y += 0.3F * (float) Math.sin(Math.PI * Math.min(1.0F, since / 0.32F)) - 1.5F * buried(t) * buried(t);
		}
		return new float[] {x, y, z, facing};
	}

	/** How far the Scatha that got away is in the ground: 0 to 1. */
	private float buried(float t) {
		return kill ? FxMath.clamp01((t - impact(ScathaPet.HEAD) - DIGS) / DIG_TIME) : 0.0F;
	}

	/** The middle of a part's face, the side it turns towards you: where the scope aims and the bullet hits. */
	private float[] face(int part, float t) {
		float[] p = part(part, t);
		float half = HEAD * 0.5F;
		return new float[] {p[0] - (float) Math.sin(p[3]) * half, p[1], p[2] - (float) Math.cos(p[3]) * half};
	}

	private static Basis headBasis(float x, float y, float z, float facing, float roll) {
		return Basis.model(x, y, z, facing, 0.0F).scaled(SCALE).placed(0.0F, -4.0F, 0.0F, x, y, z).part(0.0F, -4.0F, 0.0F, 0.0F, 0.0F, roll);
	}

	private List<Chunk> makeChunks(int part, int count, int salt) {
		float[] c = part(part, impact(part));
		List<Chunk> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			float h1 = Shapes.hash(salt + i * 7);
			float h2 = Shapes.hash(salt + i * 7 + 1);
			float h3 = Shapes.hash(salt + i * 7 + 2);
			float h4 = Shapes.hash(salt + i * 7 + 3);
			float angle = (float) (Math.PI * 2.0 * h1);
			float out = part == ScathaPet.HEAD ? 3.0F + 4.0F * h2 : 1.8F + 2.6F * h2;
			float ox = (float) Math.cos(angle);
			float oz = (float) Math.sin(angle);
			// Pushed on by the bullet, away from you.
			float push = part == ScathaPet.HEAD ? -2.2F : -1.2F;
			float[] axis = {h3 - 0.5F, 0.6F, h4 - 0.5F};
			float length = (float) Math.sqrt(axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2]);
			axis[0] /= length;
			axis[1] /= length;
			axis[2] /= length;
			// A bit of the head's sides and face, or of the teeth layer.
			boolean teeth = i % 5 == 0;
			int u = teeth ? 32 + 6 * (i % 4) : 6 * (i % 5);
			int v = (i / 5) % 2 == 0 ? 8 : 12;
			float spread = HEAD * 0.35F;
			list.add(new Chunk(c[0] + ox * spread * h3, c[1] + (h4 - 0.5F) * HEAD * 0.6F, c[2] + oz * spread * h2, ox * out, 2.0F + 3.5F * h3,
					oz * out + push, axis, part == ScathaPet.HEAD ? 3.0F + 4.0F * h4 : 6.0F + 10.0F * h4, u, v, part == ScathaPet.HEAD ? 1.3F + 0.8F * h1 : 1.6F + 0.6F * h1, part == ScathaPet.HEAD ? GEMS[i % GEMS.length] : -1));
		}
		return list;
	}

	/** Where a chunk is {@code s} seconds after the hit: thrown, falling, then sliding on the floor. */
	private static float[] chunkAt(Chunk c, float s) {
		float floor = 0.08F;
		float a = 0.5F * GRAVITY;
		float land = (c.vy() + (float) Math.sqrt(c.vy() * c.vy() + 4.0F * a * Math.max(0.0F, c.y() - floor))) / (2.0F * a);
		if (s <= land) {
			return new float[] {c.x() + c.vx() * s, c.y() + c.vy() * s - a * s * s, c.z() + c.vz() * s, s};
		}
		float slide = (1.0F - (float) Math.exp(-3.0F * (s - land))) / 3.0F * 0.35F;
		return new float[] {c.x() + c.vx() * (land + slide), floor, c.z() + c.vz() * (land + slide), land + 0.3F * (s - land)};
	}

	// ----- The rifle -----

	/** Where the scope points: at the part to be shot, moving on from the last one. */
	private float[] aim(float t, int stage) {
		if (stage == SCOPE) {
			float[] tail = face(ScathaPet.TAIL, t);
			float u = FilmRig.smooth(clock.since(SCOPE, t) / 0.7F);
			return new float[] {tail[0] + 1.1F * (1.0F - u), tail[1] + 0.6F * (1.0F - u), tail[2]};
		}
		if (stage == AIM) {
			float[] neck = face(1, t);
			float[] head = face(ScathaPet.HEAD, t);
			float u = FilmRig.smooth(clock.since(AIM, t) / 0.32F);
			return new float[] {FilmRig.lerp(neck[0], head[0], u), FilmRig.lerp(neck[1], head[1], u), FilmRig.lerp(neck[2], head[2], u)};
		}
		int shot = stage - SHOT1;
		int target = ScathaPet.TAIL - shot;
		float[] now = face(target, t);
		if (shot == 0) {
			return new float[] {now[0], now[1], now[2]};
		}
		float[] before = face(target + 1, t);
		float u = FilmRig.smooth(clock.since(stage, t) / 0.26F);
		return new float[] {FilmRig.lerp(before[0], now[0], u), FilmRig.lerp(before[1], now[1], u), FilmRig.lerp(before[2], now[2], u)};
	}

	/** The kick of every shot, in stage units: the picture jumps down and settles. */
	private float recoil(float t) {
		float kick = 0.0F;
		for (int shot = 0; shot < SHOTS; shot++) {
			float since = t - fireTime(shot);
			if (since >= 0.0F) {
				// Up in 30 ms, then settling.
				kick += 14.0F * since / 0.03F * (float) Math.exp(1.0F - since / 0.03F);
			}
		}
		return kick;
	}

	/** Sway of the hands on the rifle, in stage units; gone while the breath is held. */
	private float[] sway(float t, int stage) {
		float amount = 1.0F;
		if (stage == AIM) {
			amount = 1.0F - FilmRig.smooth(clock.since(AIM, t) / 0.45F);
		}
		return new float[] {3.2F * amount * FilmRig.noise(t * 0.8F, 11), 2.6F * amount * FilmRig.noise(t * 0.7F, 21)};
	}

	/** The colour of a part's loot: its first gem, the membrane's pale violet, white for the head. */
	private int lootColor(int part) {
		for (ScathaPet.Loot item : loot.get(part)) {
			if (item.gem() >= 0) {
				return item.gem();
			}
		}
		return part == ScathaPet.HEAD ? 0xFFFFFF : MEMBRANE;
	}

	/** "Flawed Jade Gemstone" is "Flawed Jade" in the small labels. */
	private static String shortName(String name) {
		return name.endsWith(" Gemstone") ? name.substring(0, name.length() - " Gemstone".length()) : name;
	}

	/** Where the last bullet is: {@code u} of the way from the muzzle to the head's face. */
	private float[] bullet(float u) {
		float[] face = face(ScathaPet.HEAD, impact(ScathaPet.HEAD));
		if (kill) {
			// Past the head: the way to the crystal behind it, as far as the head is.
			u *= (MUZZLE[2] - face[2]) / (MUZZLE[2] - ASTRAY[2]);
			face = ASTRAY;
		}
		return new float[] {FilmRig.lerp(MUZZLE[0], face[0], u), FilmRig.lerp(MUZZLE[1], face[1], u), FilmRig.lerp(MUZZLE[2], face[2], u)};
	}

	/** One moment of the film. */
	private final class Shot extends PlateShot {
		private final Skin skin;
		private final int part;
		/** Seconds into the part, how far through it, and seconds since the head burst (negative before). */
		private final float s;
		private final float u;
		private final float burst;
		private final String set;
		private final FilmDrop prize;

		Shot(Font font, SceneFrame frame, float t, boolean plain, Skin skin) {
			super(font, frame, t, plain);
			this.skin = skin;
			this.part = kill ? killPart(t) : Math.min(clock.partAt(t), REVEAL + 1);
			this.s = clock.since(part, t);
			this.u = clock.local(part, t);
			this.burst = t - impact(ScathaPet.HEAD) - HOLD;
			this.set = part <= INTRO ? LAIR : part <= AIM ? SCOPED : part == BULLET && s < BESIDE ? FLIGHT : FACE;
			film(set);
			light();
			this.prize = new FilmDrop(event, dropNumber, fallback, font, clock, t, true, 0.0F, ACCENT, "SCATHA", 0xE4D8FF);
			cameraman();
		}

		/** Without a drop the last picture stays while it fades, also when it was skipped before the shot. */
		private int killPart(float t) {
			return t >= clock.start(HEADSHOT) ? HEADSHOT : t >= clock.start(BULLET) ? BULLET : AIM;
		}

		/** The crystals shine on the Scatha as they do on the painted set. */
		private void light() {
			float gain = plain ? 0.9F : 1.1F;
			camera.ambient = new float[] {0.44F * gain, 0.40F * gain, 0.54F * gain};
			camera.lamps = new Camera3D.Lamp[CRYSTALS.length + 3];
			for (int i = 0; i < CRYSTALS.length; i++) {
				float[] crystal = CRYSTALS[i];
				camera.lamps[i] = new Camera3D.Lamp(crystal[0], crystal[1], crystal[2], false, (int) crystal[4], 1.15F * crystal[3] * crystal[3] * gain);
			}
			// The shaft of daylight, the lens' own soft light, and the fire of the rifle.
			camera.lamps[CRYSTALS.length] = new Camera3D.Lamp(1.4F, 6.0F, -13.4F, false, 0xC8E4FF, 20.0F * gain);
			float cos = (float) Math.cos(camera.pitch);
			camera.lamps[CRYSTALS.length + 1] = new Camera3D.Lamp((float) Math.sin(camera.yaw) * cos * 0.85F, 0.52F, (float) Math.cos(camera.yaw) * cos * 0.85F, true,
					0xBCC8FF, (FACE.equals(set) ? 0.42F : 0.36F) * gain);
			camera.lamps[CRYSTALS.length + 2] = new Camera3D.Lamp(0.0F, 0.35F, 0.94F, true, FIRELIGHT, 1.3F * muzzle());
		}

		/** How bright the rifle's muzzle burns, 0 to 1. */
		private float muzzle() {
			float flash = 0.0F;
			for (int shot = 0; shot < SHOTS; shot++) {
				float since = t - fireTime(shot);
				if (since >= 0.0F) {
					flash = Math.max(flash, 1.0F - FxMath.clamp01(since / 0.09F));
				}
			}
			return flash;
		}

		// ----- The camera -----

		/** The cameraman: how much closer he goes, where he swings and how a hit shakes him. */
		private void cameraman() {
			float[] hand = FilmRig.handheld(t, 1.6F);
			float far = plate.zoom * plate.distance;
			if (SCOPED.equals(set)) {
				float[] aim = aim(t, part);
				camera.project(aim[0], aim[1], aim[2], p);
				float zoom = lens() / far;
				float[] sway = sway(t, part);
				float roll = 0.004F * FilmRig.noise(t, 31) + 0.0010F * recoil(t);
				move(zoom, (W / 2.0F - p[0]) * zoom + sway[0], (H / 2.0F - p[1]) * zoom + sway[1] + recoil(t), roll, SCOPE_R, SCOPE_R);
				return;
			}
			float x = hand[0] * far;
			float y = hand[1] * far;
			float zoom;
			float trauma = 0.0F;
			if (LAIR.equals(set)) {
				float f = t / clock.start(SCOPE);
				zoom = FilmRig.lerp(1.02F, 1.17F, FilmRig.smooth(f));
				x += FilmRig.lerp(8.0F, -3.0F, f);
				y += FilmRig.lerp(-4.0F, -21.0F, FilmRig.smooth(f));
				// The ground trembles under it.
				trauma = 0.13F * f;
			} else if (FLIGHT.equals(set)) {
				float f = s / BESIDE;
				zoom = FilmRig.lerp(1.10F, 1.24F, f);
				x = FilmRig.lerp(28.0F, -26.0F, f);
				y += FilmRig.lerp(-3.0F, 4.0F, f);
				trauma = 0.45F * (1.0F - FxMath.clamp01(s / 0.35F)) + 0.10F;
			} else if (part == BULLET) {
				float f = (s - BESIDE) / (clock.length(BULLET) - BESIDE);
				zoom = FilmRig.lerp(1.04F, 1.12F, f);
			} else if (part == HEADSHOT) {
				zoom = kill ? 1.12F + 0.02F * u : 1.12F + 0.10F * (float) Math.exp(-Math.max(0.0F, burst) * 7.0F) + 0.02F * u;
				trauma = kill ? 0.35F * (1.0F - FxMath.clamp01(s / 0.7F)) : burst < 0.0F ? 0.55F * (1.0F - s / HOLD) : FilmRig.trauma(burst, 1.0F, 0.6F);
			} else {
				zoom = FilmRig.lerp(1.14F, 1.05F, FilmRig.settle(clock.sinceReveal(t) / 2.6F));
				trauma = FilmRig.trauma(clock.sinceReveal(t), 0.4F, 0.3F);
			}
			float[] shake = FilmRig.shake(t, trauma);
			move(zoom, x + shake[0], y + shake[1], hand[2] + shake[2] * 0.6F);
		}

		/** The length of the lens the scope is set to. */
		private float lens() {
			if (part == SCOPE) {
				return FilmRig.lerp(LENS_RAISED, LENS_SHOT, FilmRig.smooth(u));
			}
			if (part == AIM) {
				// The breath is held; only the heart still moves the rifle.
				float beat = (s % 0.36F) / 0.36F;
				return FilmRig.lerp(LENS_SHOT, LENS_HELD, FilmRig.smooth(s / 0.6F)) * (1.0F + 0.012F * (float) Math.exp(-beat * 6.0F));
			}
			return LENS_SHOT;
		}

		@Override
		public CinemaStage.Look look() {
			CinemaStage.Look look = new CinemaStage.Look();
			boolean flash = RngConfig.get().screenFlash;
			look.violet = 0.45F;
			look.colour = 1.0F;
			look.bars = SceneFrame.bar(bars()) * frame.scale;
			look.bloom = 0.28F;
			look.flare = 0.14F;
			if (LAIR.equals(set)) {
				camera.project(-0.6F, 1.7F, -24.2F, p);
				look.shaftX = screenX(p[0]);
				look.shaftY = screenY(p[1]);
				look.shaftSpot = 24.0F * frame.scale;
				look.shafts = RngConfig.get().lightRays ? 0.30F : 0.0F;
			} else if (SCOPED.equals(set)) {
				look.exposure = flash ? 0.7F * muzzle() : 0.0F;
				look.panY = 0.9F * (recoil(t) - recoil(t - 0.016F)) * frame.scale;
				look.colour = part == AIM ? 1.0F - 0.25F * FilmRig.smooth(s / 0.5F) : 1.0F;
				for (int body = ScathaPet.TAIL; body > ScathaPet.HEAD; body--) {
					float since = t - impact(body);
					if (since >= 0.0F && since < 0.3F) {
						float[] at = face(body, impact(body));
						camera.project(at[0], at[1], at[2], p);
						look.shockX = screenX(p[0]);
						look.shockY = screenY(p[1]);
						look.shockRadius = (5.0F + 64.0F * FxMath.easeOutCubic(since / 0.3F)) * frame.scale;
						look.shock = 0.42F * (1.0F - since / 0.3F);
						look.flare = 0.14F + 0.4F * (1.0F - since / 0.3F);
					}
				}
			} else if (FLIGHT.equals(set)) {
				look.panX = 15.0F * frame.scale;
				look.flare = 0.30F;
				look.exposure = flash ? 0.9F * (1.0F - FxMath.clamp01(s / 0.12F)) : 0.0F;
			} else if (kill) {
				look.flare = 0.14F + 0.3F * (1.0F - FxMath.clamp01(s / 0.3F));
			} else if (part == HEADSHOT) {
				float[] face = face(ScathaPet.HEAD, t);
				camera.project(face[0], face[1], face[2], p);
				look.shockX = screenX(p[0]);
				look.shockY = screenY(p[1]);
				if (burst < 0.0F) {
					// One flash and no more: it comes when the head bursts.
					look.exposure = 0.0F;
				} else {
					look.shockRadius = (12.0F + 230.0F * FxMath.easeOutCubic(burst / 0.42F)) * frame.scale;
					look.shock = 0.7F * (1.0F - FxMath.clamp01(burst / 0.42F));
					look.exposure = flash ? 1.1F * (1.0F - FxMath.clamp01(burst / 0.2F)) : 0.0F;
					look.flare = 0.16F + 0.6F * (1.0F - FxMath.clamp01(burst / 0.4F));
				}
			} else if (part >= REVEAL) {
				float gone = clock.sinceReveal(t);
				look.blur = 0.62F * FilmRig.smooth(gone / 0.5F);
				look.colour = 0.9F;
				look.shaftX = frame.screenX(W / 2.0F);
				look.shaftY = frame.screenY(prize.y());
				look.shaftClear = 0.0F;
				look.shafts = RngConfig.get().lightRays ? 0.55F * FxMath.clamp01(gone / 0.3F) * clock.revealVisibility(t) : 0.0F;
				look.flare = 0.3F;
				look.exposure = flash ? 1.2F * (1.0F - FxMath.clamp01(gone / 0.18F)) : 0.0F;
			}
			return look;
		}

		private float bars() {
			return SCOPED.equals(set) ? 0.0F : part < REVEAL ? BARS : FilmRig.lerp(BARS, 9.0F, FilmRig.smooth(clock.sinceReveal(t) / 0.6F));
		}

		// ----- The set -----

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			onStage(graphics);
			frame.fill(graphics, 0xFF0C0818);
			off(graphics);
			on(graphics);
			if (plate.ready()) {
				if (SCOPED.equals(set)) {
					// Beside the tube more is seen of the hall than was painted.
					plate.drawEndless(graphics, plain ? 0xFFFFFFFF : SET);
				} else {
					plate.draw(graphics, plain ? 0xFFFFFFFF : SET);
				}
			} else {
				Paint.fillGradient(graphics, -20, -12, 340, 110, 0xFF2A1C48, 0xFF5E3E8C);
				Paint.fillGradient(graphics, -20, 110, 340, 192, 0xFF3C305E, 0xFF1E1834);
			}
			if (!FLIGHT.equals(set)) {
				glints(graphics);
				bank(graphics, LAIR.equals(set) ? 88.0F : 70.0F, 66.0F, 6.0F, 0.13F, 0.0F, HAZE);
			}
			if (part >= REVEAL) {
				// All of it goes out of focus together.
				worm(graphics);
			}
			off(graphics);
		}

		/** Light plays on the crystals: here and there a face catches it. */
		private void glints(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < CRYSTALS.length * 3; i++) {
				float[] crystal = CRYSTALS[i % CRYSTALS.length];
				float reach = 0.42F * crystal[3];
				float x = crystal[0] + reach * (Shapes.hash(i * 4 + 300) - 0.5F);
				float y = crystal[1] + reach * (Shapes.hash(i * 4 + 301) - 0.3F);
				if (camera.depth(x, y, crystal[2]) > camera.distance - 1.5F) {
					continue;
				}
				camera.project(x, y, crystal[2], p);
				float beat = (float) Math.pow(0.5 + 0.5 * Math.sin(t * (1.6F + Shapes.hash(i * 4 + 302)) + i * 2.1F), 14.0);
				float size = Math.min(9.0F, 0.30F * camera.zoom * p[2] * (0.5F + 0.5F * Shapes.hash(i * 4 + 303)));
				Shapes.spark(graphics, p[0], p[1], size * (0.6F + 0.4F * beat), 0.0F, FxMath.argb(0.8F * beat, FxMath.mix((int) crystal[4], 0xFFFFFF, 0.7F)));
			}
		}

		// ----- Between the set and the actors -----

		@Override
		public void shine(GuiGraphicsExtractor graphics) {
			if (part < REVEAL) {
				return;
			}
			// Not clipped: the picture of what shines is smaller than the screen.
			frame.push(graphics);
			prize.shine(graphics);
			frame.pop(graphics);
		}

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			if (part >= REVEAL) {
				onStage(graphics);
				prize.behind(graphics, plain);
				off(graphics);
				return;
			}
			if (FLIGHT.equals(set)) {
				onStage(graphics);
				wake(graphics);
				off(graphics);
				return;
			}
			on(graphics);
			for (int body = 0; body < ScathaPet.PARTS; body++) {
				if (t >= gone(body) || body == ScathaPet.HEAD && buried(t) > 0.5F) {
					continue;
				}
				float[] at = part(body, t);
				if (camera.depth(at[0], at[1], at[2]) < camera.distance - 1.2F) {
					shadow(graphics, at[0], 0.015F, at[2], 0.56F, 0.50F, 0.42F);
				}
			}
			dust(graphics);
			off(graphics);
		}

		/** Film time at which a part flies apart: the head holds still for a moment first. */
		private float gone(int body) {
			return body != ScathaPet.HEAD ? impact(body) : kill ? Float.MAX_VALUE : impact(body) + HOLD;
		}

		/** What it stirs up as it crawls. */
		private void dust(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < 12; i++) {
				float own = 1.1F;
				float age = (t + i * own / 12.0F) % own;
				float born = t - age;
				int body = i % ScathaPet.PARTS;
				if (born < 0.0F || born >= gone(body)) {
					continue;
				}
				float[] at = part(body, born);
				float f = age / own;
				float side = i % 2 == 0 ? -1.0F : 1.0F;
				float x = at[0] + side * (0.38F + 0.35F * f);
				if (camera.depth(x, 0.2F, at[2]) > camera.distance - 1.2F) {
					continue;
				}
				camera.project(x, 0.10F + 0.22F * f, at[2] - 0.1F, p);
				float size = (0.5F + 0.9F * f) * camera.zoom * p[2];
				Paint.sprite(graphics, SMOKE.at(0.1F + 0.8F * f), p[0], p[1], size, size, i * 1.7F, FxMath.argb(0.22F * FxMath.clamp01(f * 6.0F) * (1.0F - f), 0x9C90B8),
						false);
			}
		}

		// ----- The actors -----

		@Override
		public List<CinemaStage.Actor> actors() {
			if (part >= REVEAL) {
				// An actor and not a part of the front, so it stands before the beams of its own light.
				return List.of(CinemaStage.Actor.plain(this::drawPrize));
			}
			if (FLIGHT.equals(set)) {
				return List.of(CinemaStage.Actor.plain(this::ball));
			}
			// The game's lamps light it; the stage adds a thin edge of light from above.
			CinemaStage.Lamp edge = new CinemaStage.Lamp(LAIR.equals(set) ? 1.1F : 2.0F, 0.34F, 0.0F, CinemaStage.MOON);
			return List.of(new CinemaStage.Actor(this::wormActor, edge, 0.0F, null, 0.0F, null, 0.0F));
		}

		private void drawPrize(GuiGraphicsExtractor graphics) {
			onStage(graphics);
			prize.draw(graphics);
			off(graphics);
		}

		private void wormActor(GuiGraphicsExtractor graphics) {
			on(graphics);
			worm(graphics);
			off(graphics);
		}

		/** What is left of the Scatha, and what flew off it. */
		private void worm(GuiGraphicsExtractor graphics) {
			List<Piece> pieces = new ArrayList<>();
			for (int body = 0; body < ScathaPet.PARTS; body++) {
				if (t < gone(body)) {
					float[] at = part(body, t);
					if (camera.depth(at[0], at[1], at[2]) > camera.distance - 1.2F || body == ScathaPet.HEAD && buried(t) >= 1.0F) {
						continue;
					}
					int index = body;
					// A slow twist along the chain, so it does not look like a row of boxes.
					float roll = 0.12F * (float) Math.sin(t * 2.4F + body * 0.9F);
					pieces.add(new Piece(camera.depth(at[0], at[1], at[2]), () -> {
						boolean digs = index == ScathaPet.HEAD && buried(t) > 0.0F;
						if (digs) {
							// What is in the ground cannot be seen.
							camera.project(at[0], 0.0F, at[2] + 0.3F, p);
							graphics.enableScissor(-40, -40, 360, Math.round(p[1]));
						}
						segment(graphics, index, at, roll);
						if (digs) {
							graphics.disableScissor();
						}
					}));
				}
				float since = t - gone(body);
				if (since >= 0.0F && (since < 3.0F || part >= REVEAL)) {
					float seen = part >= REVEAL ? 1.0F : 1.0F - FxMath.clamp01((since - 2.2F) / 0.8F);
					for (Chunk chunk : chunks.get(body)) {
						float[] at = chunkAt(chunk, since);
						// Pieces of the head end well before the lens: a big dark block that shoots past would flicker.
						if (camera.depth(at[0], at[1], at[2]) < camera.distance - (chunk.gem() >= 0 ? 3.2F : 1.0F)) {
							pieces.add(new Piece(camera.depth(at[0], at[1], at[2]), () -> chunk(graphics, chunk, at, seen)));
						}
					}
				}
			}
			pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
			for (Piece piece : pieces) {
				piece.draw().run();
			}
		}

		/** One part of the Scatha: a head with the pet's skin and its layer of teeth, and the crystals that grow on it. */
		private void segment(GuiGraphicsExtractor graphics, int body, float[] at, float roll) {
			Basis basis = headBasis(at[0], at[1], at[2], at[3], roll);
			if (skin != null) {
				Boxes3D.box(graphics, camera, basis, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F, skin, 0, 0, false, 0xFFFFFF, 1.0F, null);
				Boxes3D.box(graphics, camera, basis, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.5F, skin, 32, 0, false, 0xFFFFFF, 1.0F, null);
			} else {
				Boxes3D.cube(graphics, camera, basis, 8.0F, FALLBACK, 0xD8CCF4, 1.0F);
			}
			if (body == ScathaPet.HEAD) {
				return;
			}
			List<ScathaPet.Loot> items = loot.get(body);
			for (int i = 0; i < 3; i++) {
				ScathaPet.Loot item = items.get(i % items.size());
				int color = item.gem() >= 0 ? item.gem() : lootColor(body);
				int n = body * 40 + i * 5;
				float x = -2.3F + 4.6F * (i / 2.0F) + 0.8F * (Shapes.hash(n + 500) - 0.5F);
				float z = 3.6F * (Shapes.hash(n + 501) - 0.5F);
				crystal(graphics, basis, x, z, 0.28F * x + 1.4F * (Shapes.hash(n + 502) - 0.5F), 1.2F * (Shapes.hash(n + 503) - 0.2F),
						2.6F + 2.4F * Shapes.hash(n + 504), color);
			}
		}

		/** A crystal on a head's back, in the head's pixels: four sides that taper to a point, each in its own light. */
		private void crystal(GuiGraphicsExtractor graphics, Basis basis, float x, float z, float leanX, float leanZ, float length, int color) {
			float half = 0.26F * length;
			float[] tip = new float[3];
			basis.point(x + leanX, -4.3F - length, z + leanZ, tip);
			camera.project(tip[0], tip[1], tip[2], q);
			float tipX = q[0];
			float tipY = q[1];
			float[][] foot = new float[4][3];
			float[][] waist = new float[4][3];
			for (int i = 0; i < 4; i++) {
				float cx = i == 0 || i == 3 ? -half : half;
				float cz = i < 2 ? -half : half;
				basis.point(x + cx * 0.8F, -4.0F, z + cz * 0.8F, p);
				camera.project(p[0], p[1], p[2], foot[i]);
				basis.point(x + cx + leanX * 0.6F, -4.0F - length * 0.62F, z + cz + leanZ * 0.6F, p);
				camera.project(p[0], p[1], p[2], waist[i]);
			}
			for (int i = 0; i < 4; i++) {
				int j = (i + 1) % 4;
				float[] a = foot[i];
				float[] b = foot[j];
				float[] c = waist[j];
				float[] d = waist[i];
				// Only the sides towards the camera.
				if ((b[0] - a[0]) * (d[1] - a[1]) - (b[1] - a[1]) * (d[0] - a[0]) > 0.0F) {
					continue;
				}
				float face = i % 2 == 0 ? 0.40F : 0.72F;
				int low = 0xFF000000 | FxMath.mix(0x120A20, color, face * 0.75F);
				int high = 0xFF000000 | FxMath.mix(FxMath.mix(0x120A20, color, Math.min(1.0F, face + 0.25F)), 0xFFFFFF, i % 2 == 0 ? 0.0F : 0.14F);
				Paint.quad(graphics, a[0], a[1], b[0], b[1], c[0], c[1], d[0], d[1], low, low, high, high);
				Paint.triangle(graphics, d[0], d[1], c[0], c[1], tipX, tipY, 0xFF000000 | (i % 2 == 0 ? FxMath.mix(0x120A20, color, 0.66F) : FxMath.mix(color, 0xFFFFFF, 0.28F)));
			}
			Shapes.light(graphics, (tipX + foot[0][0]) / 2.0F, (tipY + foot[0][1]) / 2.0F, 0.075F * length * camera.zoom * q[2], FxMath.argb(0.18F, color));
		}

		private void chunk(GuiGraphicsExtractor graphics, Chunk chunk, float[] at, float alpha) {
			Basis basis = Basis.upright(at[0], at[1], at[2]).scaled(SCALE * chunk.size() / 2.0F).turned(chunk.axis()[0], chunk.axis()[1], chunk.axis()[2],
					chunk.spin() * at[3]);
			if (chunk.gem() >= 0) {
				Boxes3D.cube(graphics, camera, basis, 2.0F, CRYSTAL, chunk.gem(), alpha);
				camera.project(at[0], at[1], at[2], p);
				Shapes.light(graphics, p[0], p[1], 0.055F * chunk.size() * camera.zoom * p[2], FxMath.argb(0.45F * alpha, FxMath.mix(VIOLET, chunk.gem(), 0.35F)));
			} else if (skin != null) {
				Boxes3D.box(graphics, camera, basis, -1.0F, -1.0F, -1.0F, 2, 2, 2, 0.0F, skin, chunk.u(), chunk.v(), false, 0xFFFFFF, alpha, null);
			} else {
				Boxes3D.cube(graphics, camera, basis, 2.0F, FALLBACK, 0xD8CCF4, alpha);
			}
		}

		// ----- The bullet -----

		private float ballX() {
			return FilmRig.lerp(146.0F, 168.0F, FilmRig.smooth(s / BESIDE)) + 1.2F * FilmRig.noise(t * 7.0F, 51);
		}

		private float ballY() {
			return 92.0F + 1.0F * FilmRig.noise(t * 6.0F, 52);
		}

		/** The bullet beside the camera; it turns as the barrel taught it. */
		private void ball(GuiGraphicsExtractor graphics) {
			onStage(graphics);
			float wide = FilmRig.lerp(236.0F, 214.0F, FilmRig.smooth(s / BESIDE));
			Paint.sprite(graphics, BALL.loop(s * 9.0F), ballX(), ballY(), wide, wide / 2.0F, 0.0F, 0xFFFFFFFF, false);
			off(graphics);
		}

		/** What it drags behind it: hot gas, smoke and a thread of light back to the rifle. */
		private void wake(GuiGraphicsExtractor graphics) {
			float x = ballX() - 84.0F;
			float y = ballY() + 5.0F;
			for (int i = 0; i < 16; i++) {
				float f = ((i + s * 11.0F) % 16.0F) / 16.0F;
				float size = 26.0F + 70.0F * f;
				float px = x + 6.0F - 150.0F * f;
				float py = y + 9.0F * f + 5.0F * f * (float) Math.sin(i * 2.3F);
				Paint.sprite(graphics, SMOKE.at(0.1F + 0.6F * f), px, py, size * 1.5F, size, i * 0.9F,
						FxMath.argb(0.20F * (1.0F - f), FxMath.mix(0xFFC88A, 0x9088B8, FxMath.clamp01(f * 2.0F))), false);
			}
			float fire = 1.0F - FxMath.clamp01(s / 0.5F);
			Shapes.light(graphics, x + 4.0F, y, 34.0F + 60.0F * fire, FxMath.argb(0.55F + 0.35F * fire, FIRELIGHT));
			Paint.sprite(graphics, STREAK, x - 70.0F, y + 5.0F, 190.0F, 9.0F, 0.07F, FxMath.argb(0.75F, FIRELIGHT), true);
			Paint.sprite(graphics, STREAK, x - 70.0F, y + 5.0F, 170.0F, 3.0F, 0.07F, FxMath.argb(0.9F, 0xFFF4DC), true);
			// The muzzle still burns far behind it.
			Shapes.light(graphics, -10.0F, y + 14.0F, 130.0F, FxMath.argb(0.8F * fire * fire, 0xFF9A40));
		}

		/** The air it pushes aside: rings around its path, dust that shoots past. */
		private void rush(GuiGraphicsExtractor graphics) {
			float x = ballX();
			float y = ballY();
			for (int i = 0; i < 4; i++) {
				float f = (s * 2.6F + i / 4.0F) % 1.0F;
				float radius = 8.0F + 58.0F * FxMath.easeOutCubic(f);
				float cx = x + 78.0F - 200.0F * f;
				graphics.pose().pushMatrix();
				graphics.pose().translate(cx, y - 3.0F + 8.0F * f);
				graphics.pose().scale(0.42F, 1.0F);
				Shapes.ring(graphics, 0.0F, 0.0F, radius, 1.3F * (1.0F - f) + 0.3F, FxMath.argb(0.22F * (1.0F - f) * FxMath.clamp01(f * 5.0F), 0xD8E4FF));
				graphics.pose().popMatrix();
			}
			for (int i = 0; i < 34; i++) {
				float near = Shapes.hash(i * 3 + 600);
				float run = Shapes.hash(i * 3 + 601) + s * (1.4F + 3.6F * near);
				float px = W + 40.0F - (run - (float) Math.floor(run)) * (W + 120.0F);
				float py = H * Shapes.hash(i * 3 + 602 + 7 * (int) Math.floor(run));
				float length = 8.0F + 46.0F * near;
				int color = MOTES[i % MOTES.length];
				Paint.sprite(graphics, STREAK, px, py, length, 0.7F + 2.2F * near, 0.0F, FxMath.argb(0.22F + 0.25F * (1.0F - near), color), true);
			}
		}

		/** The bullet comes from beside the lens and shrinks towards the head: nearly still in the air. */
		private void arrival(GuiGraphicsExtractor graphics) {
			float f = (s - BESIDE) / (clock.length(BULLET) - BESIDE);
			arrival(graphics, FilmRig.lerp(0.878F, 0.995F, f * (0.6F + 0.4F * f)));
		}

		/** The bullet in the air, {@code way} of the way to the head's face. */
		private void arrival(GuiGraphicsExtractor graphics, float way) {
			float[] at = bullet(way);
			camera.project(at[0], at[1], at[2], p);
			float x = p[0];
			float y = p[1];
			float size = 0.62F * camera.zoom * p[2];
			// The thread it leaves in the air.
			float lastX = x;
			float lastY = y;
			for (int i = 1; i <= 14; i++) {
				float[] back = bullet(way - i * 0.012F);
				if (camera.depth(back[0], back[1], back[2]) > camera.distance - 0.6F) {
					break;
				}
				camera.project(back[0], back[1], back[2], q);
				float fade = 1.0F - i / 15.0F;
				Sprites.bar(graphics, lastX, lastY, q[0], q[1], (0.8F + 2.2F * (1.0F - fade)) * fade, FxMath.argb(0.55F * fade, FxMath.mix(0xB8C4FF, FIRELIGHT, fade)));
				if (i % 3 == 0) {
					float grow = (0.10F + 0.35F * (1.0F - fade)) * camera.zoom * q[2];
					graphics.pose().pushMatrix();
					graphics.pose().translate(q[0], q[1]);
					graphics.pose().scale(0.45F, 1.0F);
					Shapes.ring(graphics, 0.0F, 0.0F, grow, 0.8F, FxMath.argb(0.24F * fade, 0xDCE6FF));
					graphics.pose().popMatrix();
				}
				lastX = q[0];
				lastY = q[1];
			}
			camera.project(at[0], at[1], at[2] + 0.25F, q);
			float angle = (float) Math.atan2(y - q[1], x - q[0]);
			Shapes.light(graphics, x, y, 0.55F * size, FxMath.argb(0.55F, FIRELIGHT));
			Paint.sprite(graphics, BALL.loop(s * 9.0F), x, y, size, size / 2.0F, angle + 0.06F, 0xFFFFFFFF, false);
		}

		// ----- In front of the actors -----

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			if (FLIGHT.equals(set)) {
				onStage(graphics);
				rush(graphics);
				off(graphics);
				return;
			}
			on(graphics);
			if (part < REVEAL) {
				if (t < gone(ScathaPet.HEAD) && buried(t) < 0.35F) {
					gaze(graphics);
				}
				if (SCOPED.equals(set)) {
					hits(graphics);
				}
				if (part == BULLET) {
					arrival(graphics);
				} else if (part == HEADSHOT && kill) {
					missed(graphics);
				} else if (part == HEADSHOT) {
					headBurst(graphics);
				}
			}
			bank(graphics, SCOPED.equals(set) ? 96.0F : 124.0F, 78.0F, 15.0F, SCOPED.equals(set) ? 0.12F : 0.22F, 170.0F, HAZE);
			off(graphics);
			onStage(graphics);
			if (SCOPED.equals(set)) {
				tracers(graphics);
			} else {
				FilmDrop.embers(graphics, MOTES, t, part >= REVEAL ? 24 : 18, part >= REVEAL ? clock.revealVisibility(t) : 0.75F);
			}
			off(graphics);
		}

		/** Its eyes, red in the dark. */
		private void gaze(GuiGraphicsExtractor graphics) {
			float[] at = part(ScathaPet.HEAD, t);
			Basis basis = headBasis(at[0], at[1], at[2], at[3], 0.12F * (float) Math.sin(t * 2.4F));
			float glow = 0.8F + 0.2F * (float) Math.sin(t * 6.0F);
			if (part >= AIM) {
				// It has seen you.
				glow = 1.25F;
			}
			for (int side = -1; side <= 1; side += 2) {
				basis.point(side * 2.0F, -1.0F, -4.6F, p);
				if (camera.depth(p[0], p[1], p[2]) < camera.depth(at[0], at[1], at[2]) || camera.depth(p[0], p[1], p[2]) > camera.distance - 1.0F) {
					continue;
				}
				camera.project(p[0], p[1], p[2], q);
				float size = camera.zoom * q[2] * HEAD;
				Shapes.light(graphics, q[0], q[1], 0.10F * size, FxMath.argb(FxMath.clamp01(0.85F * glow), 0xFF5048));
				Shapes.light(graphics, q[0], q[1], 0.30F * size, FxMath.argb(0.30F * glow, 0xFF2018));
				Shapes.disc(graphics, q[0], q[1], Math.max(0.5F, 0.028F * size), FxMath.argb(FxMath.clamp01(glow), 0xFFD0C0));
			}
		}

		/** Splinters of crystal thrown from a point: they tumble, flash in the light and stay lying on the ground. */
		private void splinters(GuiGraphicsExtractor graphics, int seed, int count, float x, float y, float z, int body, float since, float power, float size) {
			List<ScathaPet.Loot> items = loot.get(body);
			for (int i = 0; i < count; i++) {
				int n = seed + i * 7;
				double around = Math.PI * 2.0 * Shapes.hash(n);
				float force = power * (0.25F + 0.75F * Shapes.hash(n + 1));
				float vx = (float) Math.cos(around) * force;
				float vz = (float) Math.sin(around) * force * 0.8F - 0.25F * power;
				float vy = power * (0.35F + 0.95F * Shapes.hash(n + 2));
				float lands = (vy + (float) Math.sqrt(vy * vy + 19.6F * Math.max(0.0F, y - 0.03F))) / 9.8F;
				float age = Math.min(since, lands);
				float px = x + vx * age;
				float py = y + vy * age - 4.9F * age * age;
				float pz = z + vz * age;
				if (camera.depth(px, py, pz) > camera.distance - 0.6F) {
					continue;
				}
				float fade = 1.0F - FxMath.clamp01((since - 0.9F - 0.5F * Shapes.hash(n + 3)) / 0.4F);
				if (fade <= 0.0F) {
					continue;
				}
				camera.project(px, py, pz, p);
				float length = size * (0.35F + 0.9F * Shapes.hash(n + 4) * Shapes.hash(n + 5)) * camera.zoom * p[2];
				boolean down = since >= lands;
				float spin = (float) (around + age * (6.0F + 14.0F * Shapes.hash(n + 6)));
				float flat = down ? 0.35F : Math.abs((float) Math.cos(age * 11.0F + i)) * 0.38F + 0.08F;
				ScathaPet.Loot item = items.get(i % items.size());
				int color = body == ScathaPet.HEAD ? i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? 0xB490FF : 0x5C4A90 : item.gem() >= 0 ? item.gem() : lootColor(body);
				float cos = (float) Math.cos(spin);
				float sin = down ? 0.25F * (float) Math.sin(spin) : (float) Math.sin(spin);
				float ax = p[0] + cos * length;
				float ay = p[1] + sin * length;
				float bx = p[0] - cos * length;
				float by = p[1] - sin * length;
				float sx = -sin * length * flat;
				float sy = cos * length * flat * (down ? 0.5F : 1.0F);
				float glint = down ? 0.0F : (float) Math.pow(Math.abs(Math.sin(age * 9.0F + i * 1.3F)), 8.0);
				Paint.triangle(graphics, ax, ay, bx, by, p[0] + sx, p[1] + sy, FxMath.argb(fade, FxMath.mix(FxMath.mix(color, 0xFFFFFF, 0.35F), 0xFFFFFF, glint)));
				Paint.triangle(graphics, ax, ay, bx, by, p[0] - sx, p[1] - sy, FxMath.argb(fade, FxMath.mix(color, 0x0C0618, 0.45F)));
				if (glint > 0.3F || i % 4 == 0) {
					Shapes.light(graphics, p[0], p[1], length * (0.9F + 1.4F * glint), FxMath.argb(fade * (0.25F + 0.5F * glint), color));
				}
			}
		}

		/** The body shots: the part bursts into splinters of its crystals, smoke and sparks. */
		private void hits(GuiGraphicsExtractor graphics) {
			for (int shot = 0; shot < SHOTS; shot++) {
				int body = ScathaPet.TAIL - shot;
				float since = t - impact(body);
				if (since < 0.0F || since > 1.9F) {
					continue;
				}
				float[] at = part(body, impact(body));
				int color = lootColor(body);
				camera.project(at[0], at[1], at[2], p);
				float x = p[0];
				float y = p[1];
				float size = HEAD * camera.zoom * p[2];
				puffs(graphics, body * 50, 6, at[0], at[1], at[2], since, 0.9F, 0.8F, DUST, 0x8C82AC);
				splinters(graphics, 4000 + body * 400, 34, at[0], at[1], at[2], body, since, 3.4F, 0.15F);
				for (int i = 0; i < 26; i++) {
					int n = 6000 + body * 200 + i * 5;
					float own = 0.18F + 0.32F * Shapes.hash(n);
					if (since < own) {
						double around = Math.PI * 2.0 * Shapes.hash(n + 1);
						float force = 2.0F + 5.0F * Shapes.hash(n + 2);
						spark(graphics, at[0], at[1], at[2] + 0.4F, (float) Math.cos(around) * force, (float) Math.sin(around) * force + 1.0F, 1.5F * Shapes.hash(n + 3), since,
								own, 0xFFFFFF, i % 4 == 0 ? color : FIRELIGHT);
					}
				}
				float flash = 1.0F - FxMath.clamp01(since / 0.14F);
				if (flash > 0.0F) {
					Shapes.light(graphics, x, y, size * 1.7F * flash, FxMath.argb(flash, GLARE));
					Shapes.light(graphics, x, y, size * 0.7F * flash, FxMath.argb(flash, 0xFFFFFF));
					Paint.sprite(graphics, STREAK, x, y, size * 6.0F * flash, size * 0.22F, 0.0F, FxMath.argb(flash, GLARE), true);
				}
				float after = FxMath.clamp01(since / 0.7F);
				Shapes.light(graphics, x, y, size * (0.8F + 0.8F * after), FxMath.argb(0.32F * (1.0F - after), GLARE));
			}
		}

		/** Smoke that a burst leaves, lit in its colour at first. */
		private void puffs(GuiGraphicsExtractor graphics, int seed, int count, float x, float y, float z, float since, float own, float spread, int color, int cooled) {
			for (int i = 0; i < count; i++) {
				float life = own * (0.8F + 0.6F * Shapes.hash(seed + i * 4));
				float f = since / life;
				if (f >= 1.0F) {
					continue;
				}
				float out = FxMath.easeOutCubic(f) * spread;
				double around = Math.PI * 2.0 * (i + Shapes.hash(seed + i * 4 + 1)) / count;
				camera.project(x + (float) Math.cos(around) * out * 0.7F, y + (float) Math.sin(around) * out * 0.45F + 0.25F * f, z, p);
				float size = (0.7F + 1.5F * FxMath.easeOutCubic(f)) * spread * camera.zoom * p[2];
				Paint.sprite(graphics, SMOKE.at(0.05F + 0.9F * f), p[0], p[1], size, size, i * 1.9F + seed,
						FxMath.argb(0.34F * (1.0F - f) * FxMath.clamp01(f * 12.0F), FxMath.mix(color, cooled, FxMath.clamp01(f * 2.5F))), false);
			}
		}

		/** The bullets of the body shots, a stroke of light from under the scope to the part, and the rifle's smoke. */
		private void tracers(GuiGraphicsExtractor graphics) {
			for (int shot = 0; shot < SHOTS; shot++) {
				int body = ScathaPet.TAIL - shot;
				float since = t - fireTime(shot);
				if (since < 0.0F || since > 1.0F) {
					continue;
				}
				if (since < FLIGHT_TIME + 0.09F) {
					float[] target = face(body, impact(body));
					camera.project(target[0], target[1], target[2], p);
					float tx = stageX(p[0]);
					float ty = stageY(p[1]);
					float head = FxMath.clamp01(since / FLIGHT_TIME);
					float tail = Math.max(0.0F, head - 0.6F);
					float fade = since < FLIGHT_TIME ? 1.0F : 1.0F - (since - FLIGHT_TIME) / 0.09F;
					float hx = FilmRig.lerp(168.0F, tx, head);
					float hy = FilmRig.lerp(176.0F, ty, head);
					float bx = FilmRig.lerp(168.0F, tx, tail);
					float by = FilmRig.lerp(176.0F, ty, tail);
					Sprites.bar(graphics, bx, by, hx, hy, 5.0F * (1.0F - 0.6F * head), FxMath.argb(0.30F * fade, FIRELIGHT));
					Sprites.bar(graphics, bx, by, hx, hy, 1.6F * (1.0F - 0.5F * head), FxMath.argb(0.95F * fade, 0xFFF6DC));
				}
				// The flash under the scope and the smoke that drifts across it.
				float flash = 1.0F - FxMath.clamp01(since / 0.09F);
				Shapes.light(graphics, 164.0F, 178.0F, 90.0F, FxMath.argb(0.9F * flash, FIRELIGHT));
				for (int i = 0; i < 4; i++) {
					float f = since / (0.7F + 0.1F * i);
					if (f < 1.0F) {
						float size = 34.0F + 80.0F * f;
						Paint.sprite(graphics, SMOKE.at(0.1F + 0.8F * f), 140.0F + 18.0F * i + 16.0F * f, 172.0F - 46.0F * FxMath.easeOutCubic(f), size, size, i * 1.4F + shot,
								FxMath.argb(0.13F * (1.0F - f), 0xC8C0E0), false);
					}
				}
			}
		}

		/** The shot that misses: past the head into a crystal behind it, and the Scatha is gone into the ground. */
		private void missed(GuiGraphicsExtractor graphics) {
			if (s < PASSES) {
				float[] face = face(ScathaPet.HEAD, impact(ScathaPet.HEAD));
				arrival(graphics, FilmRig.lerp(0.995F, (MUZZLE[2] - ASTRAY[2]) / (MUZZLE[2] - face[2]), s / PASSES));
			} else {
				float since = s - PASSES;
				puffs(graphics, 720, 7, ASTRAY[0], ASTRAY[1], ASTRAY[2], since, 0.8F, 1.0F, DUST, 0x8C82AC);
				splinters(graphics, 8600, 40, ASTRAY[0], ASTRAY[1], ASTRAY[2], 3, since, 4.0F, 0.20F);
				for (int i = 0; i < 40; i++) {
					int n = 9600 + i * 5;
					float own = 0.2F + 0.4F * Shapes.hash(n);
					if (since < own) {
						double around = Math.PI * 2.0 * Shapes.hash(n + 1);
						float force = 2.0F + 6.0F * Shapes.hash(n + 2);
						spark(graphics, ASTRAY[0], ASTRAY[1], ASTRAY[2], (float) Math.cos(around) * force, (float) Math.sin(around) * force + 1.0F, 4.0F * Shapes.hash(n + 3),
								since, own, 0xFFFFFF, i % 3 == 0 ? CYAN : FIRELIGHT);
					}
				}
				float flash = 1.0F - FxMath.clamp01(since / 0.2F);
				camera.project(ASTRAY[0], ASTRAY[1], ASTRAY[2], p);
				Shapes.light(graphics, p[0], p[1], 2.4F * camera.zoom * p[2] * flash, FxMath.argb(0.8F * flash, 0xC8F0FF));
			}
			float digging = s - DIGS;
			if (digging > 0.0F) {
				float[] at = part(ScathaPet.HEAD, t);
				puffs(graphics, 760, 11, at[0], 0.15F, at[2] + 0.45F, digging, 0.85F, 1.05F, 0xB4A8CC, 0x5C5478);
				for (int i = 0; i < 46; i++) {
					int n = 9900 + i * 5;
					float born = DIG_TIME * Shapes.hash(n + 4);
					float own = 0.35F + 0.35F * Shapes.hash(n);
					if (digging > born && digging < born + own) {
						spark(graphics, at[0] + 0.8F * (Shapes.hash(n + 1) - 0.5F), 0.05F, at[2] + 0.45F, 3.4F * (Shapes.hash(n + 2) - 0.5F), 1.6F + 2.6F * Shapes.hash(n + 3), 0.8F,
								digging - born, own, 0xC8BCE4, 0x5A4C80);
					}
				}
			}
		}

		/** The head: hit, still for a moment, then it bursts, and what was in it rises as a bright point. */
		private void headBurst(GuiGraphicsExtractor graphics) {
			float[] face = face(ScathaPet.HEAD, t);
			camera.project(face[0], face[1], face[2], p);
			float size = HEAD * camera.zoom * p[2];
			if (burst < 0.0F) {
				float f = s / HOLD;
				Shapes.light(graphics, p[0], p[1], size * 0.8F * (1.0F - 0.4F * f), FxMath.argb(1.0F, 0xFFF0D8));
				Shapes.ring(graphics, p[0], p[1], size * (0.15F + 0.9F * FxMath.easeOutCubic(f)), 2.2F * (1.0F - f) + 0.4F, FxMath.argb(0.9F * (1.0F - f), 0xFFFFFF));
				Paint.sprite(graphics, STREAK, p[0], p[1], size * 7.0F, size * 0.16F, 0.0F, FxMath.argb(1.0F - 0.5F * f, 0xFFE0B0), true);
				return;
			}
			float[] at = part(ScathaPet.HEAD, t);
			puffs(graphics, 700, 9, at[0], at[1], at[2], burst, 1.0F, 1.15F, 0x8A70CC, 0x3A3158);
			splinters(graphics, 8000, 90, at[0], at[1], at[2], ScathaPet.HEAD, burst, 4.2F, 0.20F);
			for (int i = 0; i < 110; i++) {
				int n = 9000 + i * 5;
				float own = 0.25F + 0.6F * Shapes.hash(n);
				if (burst < own) {
					double around = Math.PI * 2.0 * Shapes.hash(n + 1);
					float force = 1.5F + 7.0F * Shapes.hash(n + 2);
					spark(graphics, at[0], at[1], at[2], (float) Math.cos(around) * force, (float) Math.sin(around) * force + 1.2F, 3.0F * (Shapes.hash(n + 3) - 0.4F), burst, own,
							0xFFFFFF, i % 3 == 0 ? FIRELIGHT : 0xB080FF);
				}
			}
			camera.project(at[0], at[1], at[2], p);
			float x = p[0];
			float y = p[1];
			float flash = 1.0F - FxMath.clamp01(burst / 0.22F);
			Shapes.light(graphics, x, y, size * 2.1F * flash, FxMath.argb(0.8F * flash, 0xC8A8FF));
			Shapes.light(graphics, x, y, size * 0.9F * flash, FxMath.argb(flash, 0xFFFFFF));
			comet(graphics, x, y);
		}

		/** The pet shoots out of the cloud as a point of light and climbs to the middle of the picture. */
		private void comet(GuiGraphicsExtractor graphics, float fromX, float fromY) {
			int color = prize.color();
			float glow = FxMath.clamp01((burst - 0.15F) / 0.2F);
			Shapes.light(graphics, fromX, fromY, 26.0F * glow * (1.0F - 0.7F * u), FxMath.argb(0.7F * glow, color));
			float fly = (burst - 0.34F) / (clock.length(HEADSHOT) - HOLD - 0.34F);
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
				float x = FilmRig.lerp(fromX, toX, f) + 30.0F * (float) Math.sin(Math.PI * f);
				float y = FilmRig.lerp(fromY, toY, e) - 12.0F * (float) Math.sin(Math.PI * f);
				float head = 1.0F - i / 15.0F;
				Shapes.light(graphics, x, y, (3.0F + 9.0F * head) * (0.7F + 0.6F * f), FxMath.argb(0.55F * head, color));
				if (i == 0) {
					Shapes.light(graphics, x, y, 6.5F + 5.0F * f, 0xFFFFFFFF);
					Paint.sprite(graphics, STREAK, x, y, 90.0F * f + 20.0F, 3.0F, 0.0F, FxMath.argb(0.7F * f, color), true);
				}
			}
		}

		// ----- Over the film -----

		/** Sharp over the picture: the scope with its lists, the bars, the titles, the fades. */
		void titles(GuiGraphicsExtractor graphics, SceneFrame on) {
			on.push(graphics);
			on.clip(graphics);
			if (SCOPED.equals(set)) {
				scope(graphics, on);
				pops(graphics, on);
			}
			bars(graphics, on, bars());
			if (part >= REVEAL) {
				prize.titles(graphics);
			} else if (part <= INTRO) {
				float out = 1.0F - FxMath.clamp01((t - clock.start(SCOPE) + 0.22F) / 0.2F);
				SceneReveal.fitted(graphics, font, Component.translatable("rngdropfx.scatha.approach").getString(), 160.0F, H - 9.5F, 0.72F,
						FxMath.argb(out * FxMath.clamp01((t - 0.3F) / 0.3F), 0xE8E0F4), true);
				FilmDrop.credit(graphics, font, "SCATHA", 160.0F, BARS + 6.0F, 0.9F, 4.0F, t - 0.45F, 0xFF9A90, out);
			} else if (part == HEADSHOT) {
				headshotTitle(graphics);
			}
			on.unclip(graphics);
			on.pop(graphics);
		}

		/** "HEADSHOT!", slammed over the burst; or that it went wrong, in cold white. */
		private void headshotTitle(GuiGraphicsExtractor graphics) {
			float burst = kill ? s - PASSES : this.burst;
			if (burst < 0.0F) {
				return;
			}
			String text = Component.translatable(kill ? "rngdropfx.scatha.missed" : "rngdropfx.scatha.headshot").getString();
			float slam = 1.0F - FxMath.clamp01(burst / 0.11F);
			float pop = 2.7F + 1.6F * slam * slam + 0.10F * burst;
			float seen = 1.0F - FxMath.clamp01((burst - (kill ? 0.8F : 0.62F)) / 0.2F);
			float textWidth = DropAnimation.textWidth(font, text, true) * pop;
			float[] shake = FilmRig.shake(t, FilmRig.trauma(burst, 0.7F, 0.35F));
			float x = 160.0F - textWidth / 2.0F + shake[0];
			float y = 27.0F - 4.0F * slam + shake[1];
			// Red and cyan slip apart as it hits, then they fall into place.
			float slip = 5.0F * (float) Math.exp(-burst * 11.0F);
			if (slip > 0.15F) {
				DropAnimation.drawChars(graphics, font, text, x - slip, y, pop, true, 0.55F * seen, 0.0F, t, (i, center) -> 0xFF2A3C, false);
				DropAnimation.drawChars(graphics, font, text, x + slip, y, pop, true, 0.55F * seen, 0.0F, t, (i, center) -> 0x28D8FF, false);
			}
			DropAnimation.drawChars(graphics, font, text, x, y, pop, true, seen, 0.0F, t, (i, center) -> FxMath.mix(0xFFFFFF, kill ? 0x9CB2E8 : 0xFF5048, FxMath.clamp01(burst * 2.4F)));
			float line = FxMath.easeOutCubic(FxMath.clamp01((burst - 0.06F) / 0.2F));
			Paint.sprite(graphics, STREAK, 160.0F, y + 9.0F * pop + 2.0F, textWidth * 1.25F * line, 2.4F, 0.0F, FxMath.argb(seen, kill ? 0x9CB2E8 : 0xFF8A70), true);
			String kind = (kill ? Component.translatable("rngdropfx.scatha.no_pet").getString() : ScathaPet.NAME + "  ·  " + rarity.label()).toUpperCase(Locale.ROOT);
			FilmDrop.credit(graphics, font, kind, 160.0F, y + 9.0F * pop + 6.0F, 0.55F, 2.5F, burst - 0.12F, 0xF0E8FF, seen);
		}

		/** The scope: the dim hall around a round view with the glass' own reflections, a fine reticle, the lists beside it. */
		private void scope(GuiGraphicsExtractor graphics, SceneFrame on) {
			// Raising it to the eye: the tube closes in from outside the picture.
			float raise = part == SCOPE ? FxMath.easeOutCubic(FxMath.clamp01(s / 0.28F)) : 1.0F;
			float kick = recoil(t);
			float cx = SCOPE_X + 0.10F * kick * FilmRig.noise(t * 3.0F, 41);
			float cy = SCOPE_Y - 0.22F * kick;
			float r = SCOPE_R * FilmRig.lerp(2.5F, 1.0F, raise) * (1.0F - 0.0022F * kick);
			float outer = Math.max((float) Math.hypot(W / 2.0F - on.seenLeft, H / 2.0F - on.seenTop) + 80.0F, r + 14.0F);
			// Beside the tube the other eye still sees the hall, dim and violet.
			Shapes.ring(graphics, cx, cy, (r + outer) / 2.0F, outer - r, FxMath.argb(0.74F * raise, 0x140C26));
			// The tube: turned metal that catches the hall's colours.
			Shapes.ring(graphics, cx, cy, r + 7.0F, 7.0F, 0xFF0D0B14);
			Shapes.ring(graphics, cx, cy, r + 3.6F, 0.8F, 0xFF262233);
			Shapes.ring(graphics, cx, cy, r + 10.6F, 0.6F, 0xFF1C1928);
			arc(graphics, cx, cy, r + 6.8F, 4.4F, -2.5F, 1.1F, VIOLET, 0.34F);
			arc(graphics, cx, cy, r + 6.8F, 4.4F, 0.5F, 0.9F, CYAN, 0.26F);
			float fire = muzzle();
			if (fire > 0.0F) {
				arc(graphics, cx, cy, r + 6.8F, 5.4F, 1.6F, 1.3F, FIRELIGHT, 0.9F * fire);
			}
			// The eye's own shadow at the rim, and the coloured fringe of the glass.
			band(graphics, cx, cy, r - 9.0F, r, 0x33020104, 0xC8020104);
			band(graphics, cx, cy, r - 26.0F, r - 9.0F, 0x00020104, 0x33020104);
			Shapes.ring(graphics, cx, cy, r - 0.4F, 0.8F, FxMath.argb(0.35F, 0x6A7CFF));
			arc(graphics, cx, cy, r - 6.0F, 2.2F, -2.2F, 0.7F, 0xDCE8FF, 0.16F);
			arc(graphics, cx, cy, r - 10.0F, 1.2F, -2.1F, 0.45F, 0xDCE8FF, 0.12F);
			if (raise < 0.6F) {
				return;
			}
			reticle(graphics, cx, cy, r);
			float in = FxMath.clamp01((raise - 0.6F) / 0.4F);
			status(graphics, in);
			feed(graphics, in);
		}

		/** A ring whose colour changes from its inner to its outer edge. */
		private static void band(GuiGraphicsExtractor graphics, float cx, float cy, float in, float out, int inner, int outer) {
			int steps = 96;
			float c0 = 1.0F;
			float s0 = 0.0F;
			for (int i = 1; i <= steps; i++) {
				double angle = Math.PI * 2.0 * i / steps;
				float c1 = (float) Math.cos(angle);
				float s1 = (float) Math.sin(angle);
				Paint.quad(graphics, cx + c0 * in, cy + s0 * in, cx + c1 * in, cy + s1 * in, cx + c1 * out, cy + s1 * out, cx + c0 * out, cy + s0 * out, inner, inner, outer,
						outer);
				c0 = c1;
				s0 = s1;
			}
		}

		/** A band of light on a ring, fading out to both ends. */
		private static void arc(GuiGraphicsExtractor graphics, float cx, float cy, float radius, float width, float middle, float half, int color, float alpha) {
			int steps = 18;
			for (int i = 0; i < steps; i++) {
				float a = middle - half + 2.0F * half * i / steps;
				float b = middle - half + 2.0F * half * (i + 1) / steps;
				int from = FxMath.argb(alpha * (float) Math.pow(Math.cos((a - middle) / half * Math.PI / 2.0), 2.0), color);
				int to = FxMath.argb(alpha * (float) Math.pow(Math.cos((b - middle) / half * Math.PI / 2.0), 2.0), color);
				float in = radius - width / 2.0F;
				float out = radius + width / 2.0F;
				Paint.quad(graphics, cx + in * (float) Math.cos(a), cy + in * (float) Math.sin(a), cx + in * (float) Math.cos(b), cy + in * (float) Math.sin(b),
						cx + out * (float) Math.cos(b), cy + out * (float) Math.sin(b), cx + out * (float) Math.cos(a), cy + out * (float) Math.sin(a), from, to,
						to & 0xFFFFFF, from & 0xFFFFFF);
			}
		}

		private void reticle(GuiGraphicsExtractor graphics, float cx, float cy, float r) {
			int ink = 0xE6060509;
			float inner = r * 0.40F;
			// Thick posts from the edge, a thin cross in the middle with a scale on it.
			Sprites.bar(graphics, cx - r, cy, cx - inner, cy, 1.8F, ink);
			Sprites.bar(graphics, cx + inner, cy, cx + r, cy, 1.8F, ink);
			Sprites.bar(graphics, cx, cy + inner, cx, cy + r, 1.8F, ink);
			Sprites.bar(graphics, cx - inner, cy, cx - 2.6F, cy, 0.45F, ink);
			Sprites.bar(graphics, cx + 2.6F, cy, cx + inner, cy, 0.45F, ink);
			Sprites.bar(graphics, cx, cy - r, cx, cy - 2.6F, 0.45F, ink);
			Sprites.bar(graphics, cx, cy + 2.6F, cx, cy + inner, 0.45F, ink);
			for (int i = 1; i <= 8; i++) {
				float at = i * inner / 8.5F;
				float tick = i % 2 == 0 ? 2.0F : 1.1F;
				Sprites.bar(graphics, cx - at, cy - tick, cx - at, cy + tick, 0.4F, ink);
				Sprites.bar(graphics, cx + at, cy - tick, cx + at, cy + tick, 0.4F, ink);
				Sprites.bar(graphics, cx - tick, cy + at, cx + tick, cy + at, 0.4F, ink);
			}
			boolean held = part == AIM;
			float beat = held ? (float) Math.exp(-(s % 0.36F) / 0.36F * 4.0F) : 0.3F;
			Shapes.light(graphics, cx, cy, held ? 5.0F + 3.0F * beat : 3.0F, FxMath.argb(held ? 0.7F : 0.35F, 0xFF3028));
			Shapes.disc(graphics, cx, cy, held ? 0.95F : 0.7F, 0xFFFF5A4A);
			if (held) {
				// The corners close in on the head.
				float close = FilmRig.smooth(s / 0.45F);
				float half = FilmRig.lerp(44.0F, 26.0F, close);
				int color = FxMath.argb(0.9F * close, 0xFF5A4A);
				for (int i = 0; i < 4; i++) {
					float sx = i % 2 == 0 ? -1.0F : 1.0F;
					float sy = i < 2 ? -1.0F : 1.0F;
					Sprites.bar(graphics, cx + sx * half, cy + sy * half, cx + sx * (half - 7.0F), cy + sy * half, 0.8F, color);
					Sprites.bar(graphics, cx + sx * half, cy + sy * half, cx + sx * half, cy + sy * (half - 7.0F), 0.8F, color);
				}
			}
		}

		/** Left of the scope: its name, the five parts with the ones shot off, how far it is. */
		private void status(GuiGraphicsExtractor graphics, float alpha) {
			float x = 37.0F;
			FilmDrop.credit(graphics, font, "SCATHA", x, 24.0F, 0.7F, 2.6F, t - clock.start(SCOPE) - 0.15F, 0xFF9A90, alpha);
			SceneReveal.centered(graphics, font, "Lv181", x, 33.5F, 0.42F, FxMath.argb(0.6F * alpha, 0xB8B0C8), false);
			for (int body = 0; body < ScathaPet.PARTS; body++) {
				float since = t - impact(body);
				boolean lost = since >= 0.0F;
				float left = x - 27.0F + body * 11.0F;
				float top = 41.0F + (lost ? 0.0F : 1.2F * (float) Math.sin(t * 3.0F + body));
				int color = body == ScathaPet.HEAD ? 0xFF7A6A : lootColor(body);
				float flash = lost ? 1.0F - FxMath.clamp01(since / 0.25F) : 0.0F;
				int high = FxMath.mix(lost ? 0x1A1624 : FxMath.mix(0x4A4262, color, 0.35F), 0xFFFFFF, flash);
				int low = FxMath.mix(lost ? 0x100D18 : 0x2A2440, 0xFFFFFF, flash);
				Paint.quad(graphics, left, top, left + 9.0F, top, left + 9.0F, top + 9.0F, left, top + 9.0F, FxMath.argb(alpha, high), FxMath.argb(alpha, high),
						FxMath.argb(alpha, low), FxMath.argb(alpha, low));
				if (body == ScathaPet.HEAD) {
					Paint.rect(graphics, left + 2.0F, top + 3.5F, left + 3.5F, top + 5.0F, FxMath.argb(alpha, RED));
					Paint.rect(graphics, left + 5.5F, top + 3.5F, left + 7.0F, top + 5.0F, FxMath.argb(alpha, RED));
				} else if (!lost) {
					Paint.rect(graphics, left + 3.0F, top + 3.0F, left + 6.0F, top + 6.0F, FxMath.argb(alpha, color));
				}
				if (lost) {
					float f = FxMath.clamp01(since / 0.15F);
					Sprites.bar(graphics, left + 1.5F, top + 1.5F, left + 1.5F + 6.0F * f, top + 1.5F + 6.0F * f, 0.9F, FxMath.argb(alpha, RED));
					Sprites.bar(graphics, left + 7.5F, top + 1.5F, left + 7.5F - 6.0F * f, top + 1.5F + 6.0F * f, 0.9F, FxMath.argb(alpha, RED));
				}
			}
			float[] target = aim(t, part);
			float dx = target[0] - EYE[0];
			float dy = target[1] - EYE[1];
			float dz = target[2] - EYE[2];
			String range = String.format(Locale.ROOT, "%.1f m", Math.sqrt(dx * dx + dy * dy + dz * dz));
			SceneReveal.centered(graphics, font, range, x, 142.0F, 0.75F, FxMath.argb(0.9F * alpha, 0xF0ECF8), false);
			SceneReveal.centered(graphics, font, String.format(Locale.ROOT, "×%.1f", lens() / 130.0F), x, 151.0F, 0.5F, FxMath.argb(0.6F * alpha, 0xB8B0C8), false);
		}

		/** The place of a line in the loot list. */
		private float slot(int body, int index) {
			int line = index;
			for (int before = ScathaPet.TAIL; before > body; before--) {
				line += loot.get(before).size();
			}
			return 39.0F + 11.0F * line;
		}

		/** Right of the scope: every item so far, as it flies in from the parts. */
		private void feed(GuiGraphicsExtractor graphics, float alpha) {
			FilmDrop.credit(graphics, font, Component.translatable("rngdropfx.scatha.loot").getString(), 283.0F, 24.0F, 0.6F, 2.6F, t - clock.start(SCOPE) - 0.25F, 0xD8D0F0, alpha);
			for (int body = ScathaPet.TAIL; body > ScathaPet.HEAD; body--) {
				List<ScathaPet.Loot> items = loot.get(body);
				for (int i = 0; i < items.size(); i++) {
					float since = t - impact(body) - ARRIVES - 0.05F * i;
					if (since < 0.0F) {
						continue;
					}
					ScathaPet.Loot item = items.get(i);
					float y = slot(body, i);
					float bump = 1.0F + 0.35F * (1.0F - FxMath.clamp01(since / 0.16F));
					ItemImages.draw(graphics, item.name(), fallback, FEED_X, y, 9.0F * bump);
					int color = item.gem() >= 0 ? FxMath.mix(item.gem(), 0xFFFFFF, 0.25F) : FxMath.mix(item.color(), 0xFFFFFF, 0.15F);
					String text = item.count() + "× " + shortName(item.name());
					float scale = Math.min(0.5F, 55.0F / Math.max(1.0F, font.width(text)));
					float in = FxMath.easeOutCubic(FxMath.clamp01(since / 0.2F));
					graphics.pose().pushMatrix();
					graphics.pose().translate(FEED_X + 7.0F + 6.0F * (1.0F - in), y - 4.0F * scale);
					graphics.pose().scale(scale, scale);
					graphics.text(font, text, 0, 0, FxMath.argb(in * alpha, color), true);
					graphics.pose().popMatrix();
				}
			}
		}

		/** What a part drops jumps out of it, says how many it is and flies into the list. */
		private void pops(GuiGraphicsExtractor graphics, SceneFrame on) {
			for (int body = ScathaPet.TAIL; body > ScathaPet.HEAD; body--) {
				float since = t - impact(body);
				if (since < 0.0F || since > ARRIVES + 0.2F) {
					continue;
				}
				float[] at = part(body, impact(body));
				camera.project(at[0], at[1], at[2], p);
				// On a screen of another shape the picture is bigger than the stage of the lists.
				float bigger = frame.fullscreen && on.fullscreen ? frame.scale / on.scale : 1.0F;
				float x = W / 2.0F + (stageX(p[0]) - W / 2.0F) * bigger;
				float y = H / 2.0F + (stageY(p[1]) - H / 2.0F) * bigger;
				List<ScathaPet.Loot> items = loot.get(body);
				for (int i = 0; i < items.size(); i++) {
					ScathaPet.Loot item = items.get(i);
					float own = since - 0.05F * i;
					if (own < 0.0F || own >= ARRIVES) {
						continue;
					}
					float out = FxMath.easeOutCubic(FxMath.clamp01(own / 0.22F));
					float midX = x + (i - (items.size() - 1) / 2.0F) * 30.0F * out;
					float midY = y - 30.0F * out;
					float fly = FilmRig.smooth((own - 0.26F) / (ARRIVES - 0.26F));
					float px = FilmRig.lerp(midX, FEED_X, fly);
					float py = FilmRig.lerp(midY, slot(body, i), fly) - 14.0F * (float) Math.sin(Math.PI * fly);
					int color = item.gem() >= 0 ? item.gem() : item.color();
					Shapes.light(graphics, px, py, 13.0F, FxMath.argb(0.55F * out, color));
					ItemImages.draw(graphics, item.name(), fallback, px, py, FilmRig.lerp(17.0F, 9.0F, fly) * out);
					float text = out * (1.0F - FxMath.clamp01(fly * 4.0F));
					SceneReveal.centered(graphics, font, "+" + item.count(), px, py + 9.0F, 0.7F, FxMath.argb(text, FxMath.mix(color, 0xFFFFFF, 0.4F)), true);
				}
			}
		}
	}
}
