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
 * A Scatha pet drop as a sniper film in a tunnel of the Crystal Hollows. The Scatha slithers out of
 * the dark: a chain of five heads with the Scatha pet's own skin, as it looks in the game. Through a
 * scope you shoot it off part by part, tail first, and every part drops its share of the Scatha's
 * loot: the Worm Membranes from the tail, the Flawed Gemstones from the body, sometimes the Dwarven
 * O's Block Bran from the neck. The last shot is a headshot with a film of its own: the breath is
 * held, the bullet flies in slow motion with the camera behind it, the head bursts, and out of it
 * comes the Scatha pet, which drops at Common rarity only.
 *
 * <p>Filmed on the {@link FilmStage}: depth of field, motion blur on the recoil and the bullet, glow
 * on the gems. The scope, the loot list and the titles lie sharp over the film.
 */
final class ScathaAnimation implements HudAnimation {
	private static final Atlas.Flipbook GEM = Atlas.book("gem");
	private static final String[] PARTS = {"IN", "INTRO", "SCOPE", "SHOT1", "SHOT2", "SHOT3", "SHOT4", "AIM", "BULLET", "HEADSHOT", "REVEAL", "OUTRO"};
	private static final float[] LENGTHS = {0.35F, 1.45F, 0.8F, 0.8F, 0.8F, 0.8F, 0.8F, 0.85F, 1.1F, 1.0F, 2.6F, 0.5F};
	/** The scene fades in during IN; INTRO is the Scatha crawling out of the dark. */
	private static final int IN = 0;
	private static final int INTRO = 1;
	private static final int SCOPE = 2;
	private static final int SHOT1 = 3;
	private static final int SHOTS = 4;
	private static final int AIM = 7;
	private static final int BULLET = 8;
	private static final int HEADSHOT = 9;
	private static final int REVEAL = 10;
	/** In a shot: the trigger is pulled after this many seconds, and the bullet takes {@link #FLIGHT} to arrive. */
	private static final float FIRE = 0.3F;
	private static final float FLIGHT = 0.06F;
	/** The head holds still for a moment when the bullet hits it. */
	private static final float HOLD = 0.14F;

	// ----- Textures -----

	/** The Scatha's heads have the Scatha pet's skin; it is on Mojang's texture server under this hash. */
	static final String SKIN_HASH = "df03ad96092f3f789902436709cdf69de6b727c121b3c2daef9ffa1ccaed186c";
	/** Until the skin is there (or without the internet): dark heads of polished blackstone. */
	private static final Skin FALLBACK = block("polished_blackstone");
	private static final Skin STONE = block("stone");
	private static final Skin ANDESITE = block("andesite");
	private static final Skin TUFF = block("tuff");
	private static final Skin COBBLE = block("cobblestone");
	private static final Skin GRAVEL = block("gravel");
	private static final Skin DEEPSLATE = block("deepslate");

	/** A gemstone vein in the tunnel: a block of stained glass in a wall or the roof, and its glow. */
	private record Vein(float x, float y, float z, int side, int color, Skin glass) {
	}

	/** Walls are side 0 (left, x = -2.5) and 1 (right, x = 2.5); 2 is the roof. */
	private static final Vein[] VEINS = {
			new Vein(-2.5F, 2.0F, -3.0F, 0, 0xB65CFF, glass("purple")), new Vein(2.5F, 1.0F, -6.0F, 1, 0x6CFF4A, glass("lime")),
			new Vein(-2.5F, 1.0F, -9.0F, 0, 0x4FB8FF, glass("light_blue")), new Vein(0.5F, 4.0F, -7.0F, 2, 0xFFA531, glass("orange")),
			new Vein(2.5F, 3.0F, -1.0F, 1, 0xFFEE4A, glass("yellow")), new Vein(-2.5F, 3.0F, 2.0F, 0, 0xFF4A4A, glass("red")),
			new Vein(2.5F, 2.0F, -12.0F, 1, 0xB65CFF, glass("purple")), new Vein(-1.5F, 4.0F, -13.0F, 2, 0xFF5CD6, glass("magenta")),
			new Vein(-2.5F, 2.0F, -16.0F, 0, 0x6CFF4A, glass("lime")), new Vein(2.5F, 1.0F, 5.0F, 1, 0x4FB8FF, glass("light_blue")),
			new Vein(1.5F, 4.0F, 0.0F, 2, 0xB65CFF, glass("purple"))};

	// ----- The tunnel and the worm, in blocks -----

	private static final float HALF_WIDTH = 2.5F;
	private static final float ROOF = 4.0F;
	private static final int FAR = -26;
	private static final int NEAR = 18;
	/** Where you lie with the rifle, and where its muzzle is. */
	private static final float[] EYE = {0.35F, 1.62F, 15.0F};
	private static final float[] MUZZLE = {0.35F, 1.48F, 14.3F};
	/** The head's place along the tunnel at the start, and how fast the Scatha crawls. */
	private static final float START = -18.0F;
	private static final float CRAWL = 1.55F;
	/** Distance between the parts, and the size of one head. */
	private static final float GAP = 0.8F;
	private static final float HEAD = 0.9F;
	/** A head is 8 texture pixels wide; this many sixteenths of a block per pixel make it {@link #HEAD} wide. */
	private static final float SCALE = HEAD / 0.5F;
	private static final float GRAVITY = 14.0F;
	/** Cool light of the hollows, multiplied into every block. */
	private static final int CAVE = 0xA9A4C8;
	private static final int ACCENT = 0xC9B8FF;
	private static final int RED = 0xFF4040;
	private static final float LETTERBOX = 14.0F;
	/** The scope: centre and radius on the stage. */
	private static final float SCOPE_X = 160.0F;
	private static final float SCOPE_Y = 90.0F;
	private static final float SCOPE_R = 78.0F;

	/** A piece of a head flying off: where it starts, how fast, how it spins and which bit of the skin it shows. */
	private record Chunk(float x, float y, float z, float vx, float vy, float vz, float[] axis, float spin, int u, int v, float size) {
	}

	private final DropEvent event;
	private final int dropNumber;
	private final ScathaPet.Rarity rarity;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	/** The Scatha slows down with the bullet. */
	private final TimeWarp crawl;
	/** What each part drops, head (0) to tail (4). */
	private final List<List<ScathaPet.Loot>> loot = new ArrayList<>();
	private final List<List<Chunk>> chunks = new ArrayList<>();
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
	private boolean headConfetti;
	private boolean revealConfetti;

	ScathaAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.rarity = ScathaPet.rarity(event);
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.SCATHA);
		this.clock = new SceneClock(PARTS, LENGTHS, REVEAL, 2.0F);
		float bullet = clock.start(BULLET);
		this.crawl = new TimeWarp(List.of(new TimeWarp.Segment(bullet, bullet + 20.0F, 0.08F, 0.3F, 0.0F)), clock.duration() + 1.0F);
		int seed = dropNumber * 7919 + event.itemName().hashCode();
		for (int part = 0; part < ScathaPet.PARTS; part++) {
			loot.add(ScathaPet.loot(part, seed));
			chunks.add(makeChunks(part, part == ScathaPet.HEAD ? 46 : 16, seed + part * 101));
		}
		// The skin is small; ask for it now, so it is there when the Scatha comes out of the dark.
		IconTextures.skin(SKIN_HASH, RngConfig.get().internetAccess);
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

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.startNanos = SceneTime.nanos();
		this.fallback = event.category().icon().copy();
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
		return clock.phaseAt(time());
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	// ----- Sound -----

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		if (!RngConfig.get().sounds || clock.partAt(t) > REVEAL) {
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
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_ATTACK_CRIT, 0.9F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.SILVERFISH_DEATH, 0.5F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.5F);
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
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
		return fireTime(ScathaPet.TAIL - part) + FLIGHT;
	}

	/** Seconds since a part was hit, negative before. The head holds still for a moment first. */
	private float sinceHit(int part, float t) {
		float since = t - impact(part);
		if (part == ScathaPet.HEAD && since >= 0.0F) {
			return Math.max(0.0F, since - HOLD);
		}
		return since;
	}

	// ----- Where the Scatha is -----

	/** How far the head has crawled at film time {@code t}: its z. Every hit makes the rest of it lurch forwards. */
	private float headZ(float t) {
		float z = START + CRAWL * crawl.story(t);
		for (int part = ScathaPet.TAIL; part > ScathaPet.HEAD; part--) {
			float since = t - impact(part);
			if (since > 0.0F) {
				z += 0.45F * (1.0F - (float) Math.exp(-4.0F * since));
			}
		}
		return z;
	}

	private static float pathX(float z) {
		return 1.05F * (float) Math.sin(0.55F * z + 0.7F);
	}

	/** The centre of a part at film time {@code t}, or where it was when it was shot off: x, y, z and its facing. */
	private float[] part(int part, float t) {
		float at = Math.min(t, impact(part));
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
		return new float[] {x, y, z, facing};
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
					oz * out + push, axis, 6.0F + 10.0F * h4, u, v, part == ScathaPet.HEAD ? 1.6F + 0.8F * h1 : 1.6F + 0.6F * h1));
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

	// ----- The cameras -----

	/** A camera at the eye ({@code ex}, {@code ey}, {@code ez}) looking at the target, {@code zoom} stage units per block there. */
	private static Camera3D lookAt(float ex, float ey, float ez, float tx, float ty, float tz, float zoom, float roll) {
		float dx = ex - tx;
		float dy = ey - ty;
		float dz = ez - tz;
		float distance = Math.max(1.6F, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
		float yaw = (float) Math.atan2(dx, dz);
		float pitch = (float) Math.asin(Math.max(-1.0F, Math.min(1.0F, dy / distance)));
		return new Camera3D(tx, ty, tz, yaw, pitch, roll, zoom, SceneFrame.WIDTH / 2.0F, SceneFrame.HEIGHT / 2.0F, distance);
	}

	/** Like {@link #lookAt}, with a lens of this half angle across the stage's width. */
	private static Camera3D lens(float ex, float ey, float ez, float tx, float ty, float tz, float halfDegrees, float roll) {
		float dx = ex - tx;
		float dy = ey - ty;
		float dz = ez - tz;
		float distance = Math.max(1.6F, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
		float zoom = SceneFrame.WIDTH / 2.0F / ((float) Math.tan(Math.toRadians(halfDegrees)) * distance);
		return lookAt(ex, ey, ez, tx, ty, tz, zoom, roll);
	}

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

	private float scopeZoom(float t, int stage) {
		if (stage == SCOPE) {
			return 30.0F + 10.0F * FilmRig.smooth(clock.local(SCOPE, t));
		}
		if (stage == AIM) {
			return 40.0F + 24.0F * FilmRig.smooth(clock.since(AIM, t) / 0.6F);
		}
		return 40.0F;
	}

	/** Where the headshot's bullet is after {@code u} of its flight, from the muzzle to the head's face. */
	private float[] bullet(float u, float[] head) {
		return new float[] {FilmRig.lerp(MUZZLE[0], head[0], u), FilmRig.lerp(MUZZLE[1], head[1], u), FilmRig.lerp(MUZZLE[2], head[2], u)};
	}

	private Camera3D camera(float t, int stage) {
		float[] head = part(ScathaPet.HEAD, impact(ScathaPet.HEAD));
		float[] headFace = face(ScathaPet.HEAD, impact(ScathaPet.HEAD));
		switch (stage) {
			case IN, INTRO -> {
				// Low on the floor, backing away from the Scatha as it crawls out of the dark.
				float u = FilmRig.smooth(t / (clock.start(SCOPE)));
				float[] p = part(ScathaPet.HEAD, t);
				float[] hand = FilmRig.handheld(t, 1.6F);
				Camera3D camera = lens(-1.5F + 0.4F * u, 0.38F + 0.12F * u, p[2] + 6.2F + 0.4F * u, p[0] * 0.5F, 0.55F, p[2] - 1.2F, 31.0F, hand[2]);
				return camera.shaken(hand[0] * 900.0F, hand[1] * 900.0F);
			}
			case BULLET -> {
				float u = clock.local(BULLET, t);
				float[] b = bullet(u, headFace);
				float turn = 2.2F * u;
				float back = 2.0F - 1.2F * FilmRig.smooth((u - 0.7F) / 0.3F);
				float ex = b[0] + 0.3F * (float) Math.cos(turn);
				float ey = b[1] + 0.22F + 0.3F * (float) Math.sin(turn);
				float ez = b[2] + back;
				return lens(ex, ey, ez, headFace[0], headFace[1], headFace[2], 32.0F, 0.25F * (float) Math.sin(turn));
			}
			case HEADSHOT -> {
				float s = clock.since(HEADSHOT, t);
				float[] shake = FilmRig.shake(t, FilmRig.trauma(s - HOLD, 1.0F, 0.7F));
				// The head low in the picture, so the pet rises into the middle under the title.
				Camera3D camera = lens(head[0] + 2.4F - 0.4F * FilmRig.settle(s), head[1] + 0.75F, head[2] + 1.9F, head[0], head[1] + 0.45F, head[2], 29.0F,
						shake[2]);
				return camera.shaken(shake[0], shake[1]);
			}
			case REVEAL, REVEAL + 1, REVEAL + 2 -> {
				float drift = FilmRig.smooth(clock.sinceReveal(t) / 3.0F);
				return lens(head[0] - 1.2F + 0.4F * drift, head[1] + 0.9F, head[2] + 6.0F - 0.6F * drift, head[0], head[1] + 0.3F, head[2], 30.0F, 0.0F);
			}
			default -> {
				// Through the scope: from where you lie, at the part being aimed at.
				float[] target = aim(t, stage);
				float[] sway = sway(t, stage);
				Camera3D camera = lookAt(EYE[0], EYE[1], EYE[2], target[0], target[1], target[2], scopeZoom(t, stage), 0.004F * FilmRig.noise(t, 31));
				return camera.shaken(sway[0], sway[1] + recoil(t));
			}
		}
	}

	/** How the film stage treats each shot. */
	private FilmStage.Look look(float t) {
		int stage = clock.partAt(t);
		return switch (stage) {
			case IN, INTRO -> new FilmStage.Look(0.4F, 0.7F, 1.0F / 48.0F, 1, false);
			case BULLET -> new FilmStage.Look(0.3F, 0.95F, 1.0F / 20.0F, 8, false);
			case HEADSHOT -> {
				float since = sinceHit(ScathaPet.HEAD, t);
				yield new FilmStage.Look(0.5F, 1.0F, 1.0F / 40.0F, since > 0.0F && since < 0.35F ? 4 : 1, false);
			}
			case SCOPE, SHOT1, SHOT1 + 1, SHOT1 + 2, SHOT1 + 3, AIM -> {
				// The recoil smears for a moment.
				boolean kick = false;
				for (int shot = 0; shot < SHOTS; shot++) {
					float since = t - fireTime(shot);
					kick |= since >= 0.0F && since < 0.12F;
				}
				yield new FilmStage.Look(0.6F, 0.8F, kick ? 1.0F / 30.0F : 0.0F, kick ? 4 : 1, false);
			}
			default -> new FilmStage.Look(0.95F * FilmRig.smooth(clock.sinceReveal(t) / 0.45F), 0.9F, 0.0F, 1, false);
		};
	}

	// ----- Rendering -----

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
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		frame.drawBackdrop(graphics, cover, ACCENT);
		Skin skin = skin();
		FilmStage.Scene scene = new FilmStage.Scene() {
			@Override
			public void draw(GuiGraphicsExtractor stage, float time, FilmStage.Layer layer) {
				drawLayer(stage, font, time == t ? confetti : null, time, frame, width, layer, skin);
			}

			@Override
			public FilmStage.Look look(float time) {
				return ScathaAnimation.this.look(time);
			}
		};
		int x0 = fullscreen ? 0 : Math.round(frame.left);
		int y0 = fullscreen ? 0 : Math.round(frame.top);
		int x1 = fullscreen ? width : Math.round(frame.left + SceneFrame.WIDTH * frame.scale);
		int y1 = fullscreen ? height : Math.round(frame.top + SceneFrame.HEIGHT * frame.scale);
		if (preview || !RngConfig.get().filmLook || !FilmStage.INSTANCE.render(graphics, scene, t, x0, y0, x1, y1)) {
			for (FilmStage.Layer layer : FilmStage.Layer.values()) {
				drawLayer(graphics, font, confetti, t, frame, width, layer, skin);
			}
		}

		// Over the film, sharp: the scope, the loot, the titles, the bars and the fades.
		frame.push(graphics);
		frame.clip(graphics);
		int stage = clock.partAt(t);
		if (stage >= SCOPE && stage <= AIM) {
			drawScope(graphics, font, t, stage, cover);
		}
		drawLetterbox(graphics, t, stage, cover);
		drawApproach(graphics, font, t, cover);
		drawHeadshot(graphics, font, t, cover);
		float fade = 1.0F - cover;
		if (fade > 0.01F) {
			Paint.fill(graphics, 0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(fade, 0x000000));
		}
		frame.unclip(graphics);
		frame.pop(graphics);
		if (!preview && stage < PARTS.length - 1) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	/** The Scatha's skin once it is loaded, or null for the stand-in heads. */
	private static Skin skin() {
		IconTextures.Icon icon = IconTextures.skin(SKIN_HASH, RngConfig.get().internetAccess);
		if (icon.state() != IconTextures.State.READY || icon.width() != 64 || icon.height() != 64) {
			return null;
		}
		return new Skin(icon.texture(), 64, 64);
	}

	private void drawLayer(GuiGraphicsExtractor graphics, Font font, Confetti confetti, float t, SceneFrame frame, int width, FilmStage.Layer layer,
			Skin skin) {
		int stage = Math.min(clock.partAt(t), PARTS.length - 1);
		Camera3D camera = camera(t, stage);
		frame.push(graphics);
		frame.clip(graphics);
		switch (layer) {
			case BACKGROUND -> drawTunnel(graphics, camera, t);
			case SCENE -> {
				drawActors(graphics, camera, t, stage, skin);
				drawShots(graphics, camera, t, stage);
				drawBullet(graphics, camera, t, stage);
				drawLootPops(graphics, font, camera, t, stage);
				drawBurst(graphics, camera, t, stage, confetti, frame, width);
				if (stage >= REVEAL) {
					drawReveal(graphics, font, camera, t, confetti, frame, width);
				}
			}
			case FOREGROUND -> drawDust(graphics, camera, t);
		}
		frame.unclip(graphics);
		frame.pop(graphics);
	}

	// ----- The tunnel -----

	/** How much light reaches a point: the middle of the tunnel is lit by the gems, both ends fall into the dark. */
	private static float light(float x, float y, float z) {
		float d = z + 6.0F;
		float light = 0.2F + 0.9F * (float) Math.exp(-d * d / 230.0F);
		return light * FxMath.clamp01((z - FAR) / 5.0F);
	}

	/** The colour a block texture is multiplied with: the cave light, tinted by the gems nearby. */
	private static int shade(float x, float y, float z, float face) {
		int color = FxMath.mix(0x000000, CAVE, FxMath.clamp01(light(x, y, z) * face));
		for (Vein vein : VEINS) {
			float dx = x - vein.x();
			float dy = y - vein.y();
			float dz = z - vein.z();
			float glow = 0.4F * (float) Math.exp(-(dx * dx + dy * dy + dz * dz) / 3.0F);
			if (glow > 0.01F) {
				color = FxMath.mix(color, FxMath.mix(vein.color(), 0x000000, 0.35F), glow);
			}
		}
		return color;
	}

	private static Skin rock(int a, int b, int salt) {
		float pick = Shapes.hash(a * 31 + b * 17 + salt);
		return pick < 0.55F ? STONE : pick < 0.7F ? ANDESITE : pick < 0.83F ? TUFF : pick < 0.93F ? COBBLE : DEEPSLATE;
	}

	/**
	 * One block-sized tile of the tunnel, if the camera sees its face and it is wholly in front of the
	 * lens (a camera inside the tunnel would bend tiles beside it). Seen from its front, {@code u} runs
	 * to the right and {@code v} down. A tile is drawn as a flat parallelogram, which is not quite right
	 * in a strong perspective; close to the lens it is cut into smaller pieces, so no gaps open between
	 * the tiles.
	 */
	private static void tile(GuiGraphicsExtractor graphics, Camera3D camera, float ox, float oy, float oz, float ux, float uy, float uz, float vx,
			float vy, float vz, Skin skin, int tint, float nx, float ny, float nz) {
		float cx = ox + (ux + vx) / 2.0F;
		float cy = oy + (uy + vy) / 2.0F;
		float cz = oz + (uz + vz) / 2.0F;
		if (!camera.sees(cx, cy, cz, nx, ny, nz)) {
			return;
		}
		float near = camera.distance - 0.7F;
		float closest = Math.max(Math.max(camera.depth(ox, oy, oz), camera.depth(ox + ux, oy + uy, oz + uz)),
				Math.max(camera.depth(ox + vx, oy + vy, oz + vz), camera.depth(ox + ux + vx, oy + uy + vy, oz + uz + vz)));
		if (closest > near) {
			return;
		}
		float away = camera.distance - closest;
		int pieces = away < 5.0F ? 4 : away < 11.0F ? 2 : 1;
		int argb = Camera3D.shaded(tint, Camera3D.light(nx, ny, nz), 1.0F);
		int texels = 16 / pieces;
		float[] a = new float[3];
		float[] b = new float[3];
		float[] c = new float[3];
		for (int i = 0; i < pieces; i++) {
			float s0 = i / (float) pieces;
			float s1 = (i + 1) / (float) pieces;
			for (int j = 0; j < pieces; j++) {
				float t0 = j / (float) pieces;
				float t1 = (j + 1) / (float) pieces;
				camera.project(ox + ux * s0 + vx * t0, oy + uy * s0 + vy * t0, oz + uz * s0 + vz * t0, a);
				camera.project(ox + ux * s1 + vx * t0, oy + uy * s1 + vy * t0, oz + uz * s1 + vz * t0, b);
				camera.project(ox + ux * s0 + vx * t1, oy + uy * s0 + vy * t1, oz + uz * s0 + vz * t1, c);
				float dx = b[0] + c[0] - a[0];
				float dy = b[1] + c[1] - a[1];
				float minX = Math.min(Math.min(a[0], b[0]), Math.min(c[0], dx));
				float maxX = Math.max(Math.max(a[0], b[0]), Math.max(c[0], dx));
				float minY = Math.min(Math.min(a[1], b[1]), Math.min(c[1], dy));
				float maxY = Math.max(Math.max(a[1], b[1]), Math.max(c[1], dy));
				if (maxX < -4.0F || minX > SceneFrame.WIDTH + 4.0F || maxY < -4.0F || minY > SceneFrame.HEIGHT + 4.0F) {
					continue;
				}
				Boxes3D.texture(graphics, a[0], a[1], b[0], b[1], c[0], c[1], skin, i * texels, j * texels, texels, texels, argb, null);
			}
		}
	}

	private void drawTunnel(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		Paint.fill(graphics, 0, 0, w, h, 0xFF050409);
		for (int z = FAR; z < NEAR; z++) {
			float z0 = z;
			float z1 = z + 1.0F;
			for (int row = 0; row < (int) ROOF; row++) {
				float y1 = row + 1.0F;
				tile(graphics, camera, -HALF_WIDTH, y1, z1, 0.0F, 0.0F, -1.0F, 0.0F, -1.0F, 0.0F, rock(z, row, 10),
						shade(-HALF_WIDTH, row + 0.5F, z + 0.5F, 1.15F), 1.0F, 0.0F, 0.0F);
				tile(graphics, camera, HALF_WIDTH, y1, z0, 0.0F, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, rock(z, row, 20),
						shade(HALF_WIDTH, row + 0.5F, z + 0.5F, 1.05F), -1.0F, 0.0F, 0.0F);
			}
			for (int column = 0; column < (int) (HALF_WIDTH * 2.0F); column++) {
				float x0 = column - HALF_WIDTH;
				float pick = Shapes.hash(z * 13 + column * 29 + 700);
				Skin floor = pick < 0.55F ? STONE : pick < 0.72F ? GRAVEL : pick < 0.86F ? ANDESITE : TUFF;
				tile(graphics, camera, x0, 0.0F, z0, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, floor, shade(x0 + 0.5F, 0.0F, z + 0.5F, 1.0F), 0.0F, 1.0F, 0.0F);
				tile(graphics, camera, x0, ROOF, z1, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, rock(z, column, 30), shade(x0 + 0.5F, ROOF, z + 0.5F, 0.8F),
						0.0F, -1.0F, 0.0F);
			}
		}
		drawVeins(graphics, camera, t);
	}

	/** The gemstone veins: stained glass in the rock, glowing in their colour. */
	private static void drawVeins(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		float[] p = new float[3];
		for (int i = 0; i < VEINS.length; i++) {
			Vein vein = VEINS[i];
			int bright = FxMath.mix(vein.color(), 0xFFFFFF, 0.35F);
			switch (vein.side()) {
				case 0 -> tile(graphics, camera, vein.x() + 0.01F, vein.y() + 1.0F, vein.z() + 1.0F, 0.0F, 0.0F, -1.0F, 0.0F, -1.0F, 0.0F, vein.glass(), bright,
						1.0F, 0.0F, 0.0F);
				case 1 -> tile(graphics, camera, vein.x() - 0.01F, vein.y() + 1.0F, vein.z(), 0.0F, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, vein.glass(), bright, -1.0F,
						0.0F, 0.0F);
				default -> tile(graphics, camera, vein.x(), vein.y() - 0.01F, vein.z() + 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, vein.glass(), bright,
						0.0F, -1.0F, 0.0F);
			}
			float cx = vein.side() == 2 ? vein.x() + 0.5F : vein.x();
			float cy = vein.side() == 2 ? vein.y() : vein.y() + 0.5F;
			float cz = vein.z() + 0.5F;
			if (camera.depth(cx, cy, cz) > camera.distance - 1.0F) {
				continue;
			}
			camera.project(cx, cy, cz, p);
			float size = camera.zoom * p[2];
			float pulse = 0.75F + 0.25F * (float) Math.sin(t * 2.0F + i * 1.3F);
			drawCrystals(graphics, i, vein, p[0], p[1], size, bright);
			Shapes.light(graphics, p[0], p[1], size * 1.3F, FxMath.argb(0.22F * pulse, vein.color()));
			Shapes.spark(graphics, p[0] + size * 0.14F, p[1] - size * 0.2F, size * 0.8F * pulse * pulse, 0.0F,
					FxMath.argb(0.55F * (float) Math.pow(0.5 + 0.5 * Math.sin(t * 1.7F + i * 2.6F), 6.0), 0xFFFFFF));
		}
	}

	/** Crystals growing out of a vein: three in different sizes, leaning apart, in the gemstone's colour. */
	private static void drawCrystals(GuiGraphicsExtractor graphics, int index, Vein vein, float x, float y, float size, int color) {
		// They stand on the side walls and hang from the ceiling.
		float out = vein.side() == 2 ? (float) Math.PI : vein.side() == 0 ? 0.5F : -0.5F;
		for (int i = 0; i < 3; i++) {
			float lean = (i - 1) * 0.55F + (Shapes.hash(index * 5 + i + 810) - 0.5F) * 0.3F;
			float tall = size * (i == 1 ? 0.95F : 0.62F) * (0.85F + 0.3F * Shapes.hash(index * 5 + i + 820));
			float angle = out + lean;
			float cx = x + (float) Math.sin(angle) * tall * 0.32F;
			float cy = y - (float) Math.cos(angle) * tall * 0.32F;
			Atlas.Sprite picture = GEM.at((Shapes.hash(index * 5 + i + 830) * 0.97F));
			Paint.sprite(graphics, picture, cx, cy, tall, tall, angle, FxMath.argb(1.0F, i == 1 ? color : FxMath.mix(color, 0x000000, 0.22F)), false);
		}
	}

	// ----- The Scatha -----

	private void drawActors(GuiGraphicsExtractor graphics, Camera3D camera, float t, int stage, Skin skin) {
		List<Piece> pieces = new ArrayList<>();
		for (int part = 0; part < ScathaPet.PARTS; part++) {
			if (t < impact(part)) {
				float[] p = part(part, t);
				if (camera.depth(p[0], p[1], p[2]) > camera.distance - 1.2F) {
					continue;
				}
				int index = part;
				// A slow twist along the chain, so it does not look like a row of boxes.
				float roll = 0.12F * (float) Math.sin(t * 2.4F + part * 0.9F);
				pieces.add(new Piece(camera.depth(p[0], p[1], p[2]), () -> drawPart(graphics, camera, skin, index, p, roll)));
			}
			float since = sinceHit(part, t);
			if (since >= 0.0F && since < 3.0F) {
				float fade = 1.0F - FxMath.clamp01((since - 2.2F) / 0.8F);
				for (Chunk chunk : chunks.get(part)) {
					float[] c = chunkAt(chunk, since);
					if (camera.depth(c[0], c[1], c[2]) > camera.distance - 1.0F) {
						continue;
					}
					pieces.add(new Piece(camera.depth(c[0], c[1], c[2]), () -> drawChunk(graphics, camera, skin, chunk, c, fade)));
				}
			}
		}
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Piece piece : pieces) {
			piece.draw().run();
		}
	}

	/** One part of the Scatha: a head with the pet's skin and its layer of teeth, and glowing eyes on the real head. */
	private void drawPart(GuiGraphicsExtractor graphics, Camera3D camera, Skin skin, int part, float[] p, float roll) {
		Basis basis = headBasis(p[0], p[1], p[2], p[3], roll);
		int tint = shade(p[0], p[1], p[2], 1.25F);
		if (skin != null) {
			Boxes3D.box(graphics, camera, basis, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F, skin, 0, 0, false, tint, 1.0F, null);
			Boxes3D.box(graphics, camera, basis, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.5F, skin, 32, 0, false, tint, 1.0F, null);
		} else {
			Boxes3D.cube(graphics, camera, basis, 8.0F, FALLBACK, FxMath.mix(tint, 0x5A4A8A, 0.3F), 1.0F);
		}
		if (part == ScathaPet.HEAD) {
			// The eyes, red in the dark.
			float[] eye = new float[3];
			float[] q = new float[3];
			for (int side = -1; side <= 1; side += 2) {
				basis.point(side * 2.0F, -1.0F, -4.3F, eye);
				if (camera.depth(eye[0], eye[1], eye[2]) < camera.depth(p[0], p[1], p[2])) {
					continue;
				}
				camera.project(eye[0], eye[1], eye[2], q);
				float size = camera.zoom * q[2] * HEAD;
				Shapes.halo(graphics, q[0], q[1], size * 0.07F, FxMath.argb(0.3F, RED));
				Shapes.disc(graphics, q[0], q[1], Math.max(0.5F, size * 0.02F), FxMath.argb(0.85F, 0xFF8080));
			}
		}
	}

	private void drawChunk(GuiGraphicsExtractor graphics, Camera3D camera, Skin skin, Chunk chunk, float[] c, float alpha) {
		Basis basis = Basis.upright(c[0], c[1], c[2]).scaled(SCALE * chunk.size() / 2.0F).turned(chunk.axis()[0], chunk.axis()[1], chunk.axis()[2],
				chunk.spin() * c[3]);
		int tint = shade(c[0], c[1], c[2], 1.25F);
		if (skin != null) {
			Boxes3D.box(graphics, camera, basis, -1.0F, -1.0F, -1.0F, 2, 2, 2, 0.0F, skin, chunk.u(), chunk.v(), false, tint, alpha, null);
		} else {
			Boxes3D.cube(graphics, camera, basis, 2.0F, FALLBACK, tint, alpha);
		}
	}

	// ----- Shots -----

	/** The body shots: a flash in the scope, the tracer to the part and the hit on it. */
	private void drawShots(GuiGraphicsExtractor graphics, Camera3D camera, float t, int stage) {
		float[] p = new float[3];
		for (int shot = 0; shot < SHOTS; shot++) {
			int part = ScathaPet.TAIL - shot;
			float since = t - fireTime(shot);
			if (since < 0.0F || since > 0.6F) {
				continue;
			}
			// The muzzle flash lights the scope for a moment.
			float flash = 1.0F - FxMath.clamp01(since / 0.08F);
			if (flash > 0.0F) {
				Paint.fill(graphics, 0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.22F * flash, 0xFFC070));
			}
			float[] target = face(part, impact(part));
			camera.project(target[0], target[1], target[2], p);
			float tx = p[0];
			float ty = p[1];
			float scale = p[2];
			// The tracer comes from below the scope and shrinks into the distance.
			float flight = FxMath.clamp01(since / FLIGHT);
			if (since < FLIGHT + 0.08F) {
				float head = flight;
				float tail = Math.max(0.0F, flight - 0.45F);
				float sx = SceneFrame.WIDTH / 2.0F + 6.0F;
				float sy = SceneFrame.HEIGHT + 10.0F;
				float hx = FilmRig.lerp(sx, tx, head);
				float hy = FilmRig.lerp(sy, ty, head);
				float bx = FilmRig.lerp(sx, tx, tail);
				float by = FilmRig.lerp(sy, ty, tail);
				float fade = since < FLIGHT ? 1.0F : 1.0F - (since - FLIGHT) / 0.08F;
				Sprites.bar(graphics, bx, by, hx, hy, 4.0F * (1.0F - 0.6F * head), FxMath.argb(0.25F * fade, 0xFFB050));
				Sprites.bar(graphics, bx, by, hx, hy, 1.4F * (1.0F - 0.5F * head), FxMath.argb(0.95F * fade, 0xFFF4D0));
			}
			// The hit: a white flash, a ring in the colour of what comes out, and the smoke of the part.
			float hitSince = t - impact(part);
			if (hitSince >= 0.0F) {
				float size = camera.zoom * scale * HEAD;
				int color = lootColor(part);
				float f = FxMath.clamp01(hitSince / 0.45F);
				Shapes.light(graphics, tx, ty, size * (0.9F + 1.2F * f), FxMath.argb(0.5F * (1.0F - f), color));
				float cloud = FxMath.clamp01(hitSince / 0.6F);
				Flames.puff(graphics, tx, ty, size * (1.5F + 1.1F * cloud), shot * 2.1F, cloud, FxMath.argb(0.62F, FxMath.mix(0x8A8494, color, 0.25F)));
				Shapes.ring(graphics, tx, ty, size * (0.25F + 1.1F * FxMath.easeOutCubic(f)), 1.4F * (1.0F - f) + 0.3F, FxMath.argb(0.75F * (1.0F - f), color));
				float white = 1.0F - FxMath.clamp01(hitSince / 0.1F);
				if (white > 0.0F) {
					Shapes.light(graphics, tx, ty, size * 0.9F * white, FxMath.argb(white, 0xFFFFFF));
					Shapes.spark(graphics, tx, ty, size * 2.4F * white, 0.4F, FxMath.argb(white, 0xFFFFFF));
				}
			}
		}
	}

	/** The colour of a part's loot: its first gem, the membrane's green, white for the head. */
	private int lootColor(int part) {
		for (ScathaPet.Loot item : loot.get(part)) {
			if (item.gem() >= 0) {
				return item.gem();
			}
		}
		return part == ScathaPet.HEAD ? 0xFFFFFF : 0x7CFF6A;
	}

	/** The headshot's bullet, seen from behind it in slow motion, with the rings it leaves in the air. */
	private void drawBullet(GuiGraphicsExtractor graphics, Camera3D camera, float t, int stage) {
		if (stage != BULLET) {
			return;
		}
		float u = clock.local(BULLET, t);
		float[] head = face(ScathaPet.HEAD, impact(ScathaPet.HEAD));
		float[] p = new float[3];
		// Rings of pushed air, left behind every few steps.
		for (int i = 0; i < 8; i++) {
			float born = 0.06F + i * 0.11F;
			float age = u - born;
			if (age < 0.0F || age > 0.45F) {
				continue;
			}
			float[] at = bullet(born, head);
			if (camera.depth(at[0], at[1], at[2]) > camera.distance - 0.8F) {
				continue;
			}
			camera.project(at[0], at[1], at[2], p);
			float f = age / 0.45F;
			float radius = camera.zoom * p[2] * (0.12F + 0.5F * FxMath.easeOutCubic(f));
			Shapes.ring(graphics, p[0], p[1], radius, 1.2F, FxMath.argb(0.45F * (1.0F - f), 0xE8E0FF));
		}
		float[] b = bullet(u, head);
		if (camera.depth(b[0], b[1], b[2]) > camera.distance - 0.5F) {
			return;
		}
		camera.project(b[0], b[1], b[2], p);
		float bx = p[0];
		float by = p[1];
		float size = camera.zoom * p[2];
		float[] trail = bullet(Math.max(0.0F, u - 0.05F), head);
		if (camera.depth(trail[0], trail[1], trail[2]) < camera.distance - 0.5F) {
			camera.project(trail[0], trail[1], trail[2], p);
			Sprites.bar(graphics, p[0], p[1], bx, by, Math.min(3.0F, Math.max(1.2F, size * 0.06F)), FxMath.argb(0.35F, 0xFFB050));
		}
		Shapes.light(graphics, bx, by, Math.min(20.0F, Math.max(8.0F, size * 0.5F)), FxMath.argb(0.6F, 0xFFB45A));
		Shapes.disc(graphics, bx, by, Math.min(2.4F, Math.max(1.2F, size * 0.05F)), 0xFFFFF4E0);
	}

	/** The head bursting: a flash, a ring and the pet rising out of the cloud. */
	private void drawBurst(GuiGraphicsExtractor graphics, Camera3D camera, float t, int stage, Confetti confetti, SceneFrame frame, int width) {
		if (stage != HEADSHOT) {
			return;
		}
		float s = clock.since(HEADSHOT, t);
		float[] head = part(ScathaPet.HEAD, impact(ScathaPet.HEAD));
		float[] p = new float[3];
		camera.project(head[0], head[1], head[2], p);
		float size = camera.zoom * p[2] * HEAD;
		float flash = 1.0F - FxMath.clamp01(s / 0.2F);
		if (flash > 0.0F) {
			Paint.fill(graphics, 0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.45F * flash, 0xFFFFFF));
		}
		float since = sinceHit(ScathaPet.HEAD, t);
		if (since > 0.0F) {
			float f = FxMath.clamp01(since / 0.6F);
			Shapes.light(graphics, p[0], p[1], size * (1.0F + 1.0F * f), FxMath.argb(0.5F * (1.0F - f), ACCENT));
			// The bang itself, then the dust it leaves, spreading to three sides.
			float cloud = FxMath.clamp01(since / 1.1F);
			for (int i = 0; i < 3; i++) {
				double side = Math.PI * 2.0 * i / 3.0 + 0.5;
				float out = size * 0.45F * FxMath.easeOutCubic(cloud);
				Flames.puff(graphics, p[0] + (float) Math.cos(side) * out, p[1] + (float) Math.sin(side) * out * 0.6F, size * (1.3F + 0.9F * cloud), (float) side,
						cloud, FxMath.argb(0.6F, 0x6E6684));
			}
			Flames.fireball(graphics, p[0], p[1], size * 2.5F, 0.0F, since / 0.8F, 1.0F);
			Shapes.ring(graphics, p[0], p[1], size * (0.3F + 0.9F * FxMath.easeOutCubic(f)), 2.0F * (1.0F - f) + 0.4F, FxMath.argb(0.85F * (1.0F - f), 0xFFFFFF));
		}
		if (since > 0.0F && !headConfetti && confetti != null && RngConfig.get().confetti) {
			headConfetti = true;
			confetti.burst(frame.screenX(p[0]), frame.screenY(p[1]), 70, new int[] {0x2A2438, 0x5A4A8A, 0xFFFFFF, RED, ACCENT}, 1.1F);
		}
		// The pet comes out of the cloud.
		float rise = FilmRig.smooth((s - 0.35F) / 0.6F);
		if (rise > 0.0F) {
			camera.project(head[0], head[1] + 0.5F * rise, head[2], p);
			float itemSize = Math.min(34.0F, camera.zoom * p[2] * 0.6F) * FxMath.easeOutBack(FxMath.clamp01((s - 0.35F) / 0.45F));
			Shapes.light(graphics, p[0], p[1], itemSize * 1.7F, FxMath.argb(0.45F * rise, FxMath.mix(ACCENT, 0xFFFFFF, 0.5F)));
			if (itemSize > 0.5F) {
				ItemImages.draw(graphics, SceneReveal.imageName(event), fallback, p[0], p[1], itemSize);
			}
		}
	}

	// ----- Loot -----

	/** "+32 Flawed Jade": what a part drops, rising out of the hit and fading. */
	private void drawLootPops(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, int stage) {
		if (stage > AIM) {
			return;
		}
		float[] p = new float[3];
		for (int part = ScathaPet.TAIL; part > ScathaPet.HEAD; part--) {
			float since = t - impact(part);
			if (since < 0.0F || since > 1.0F) {
				continue;
			}
			float[] at = part(part, impact(part));
			camera.project(at[0], at[1], at[2], p);
			List<ScathaPet.Loot> items = loot.get(part);
			for (int i = 0; i < items.size(); i++) {
				ScathaPet.Loot item = items.get(i);
				float s = since - 0.08F * i;
				if (s < 0.0F) {
					continue;
				}
				float rise = FxMath.easeOutCubic(FxMath.clamp01(s / 0.5F));
				float fade = FxMath.clamp01(s / 0.12F) * (1.0F - FxMath.clamp01((s - 0.55F) / 0.25F));
				float x = p[0] + (i - (items.size() - 1) / 2.0F) * 34.0F * rise;
				float y = p[1] - 14.0F - 20.0F * rise - 9.0F * i;
				int color = item.gem() >= 0 ? FxMath.mix(item.gem(), 0xFFFFFF, 0.2F) : item.color();
				String text = "+" + item.count() + " " + shortName(item.name());
				float textWidth = font.width(text) * 0.6F;
				ItemImages.draw(graphics, item.name(), fallback, x - textWidth / 2.0F - 6.0F, y + 2.5F, 9.0F * Math.min(1.0F, fade + 0.3F));
				SceneReveal.centered(graphics, font, text, x + 2.0F, y, 0.6F, FxMath.argb(fade, color), true);
			}
		}
	}

	/** "Flawed Jade Gemstone" is "Flawed Jade" in the small labels. */
	private static String shortName(String name) {
		return name.endsWith(" Gemstone") ? name.substring(0, name.length() - " Gemstone".length()) : name;
	}

	/** Dust drifting in the light right in front of the lens. */
	private static void drawDust(GuiGraphicsExtractor graphics, Camera3D camera, float t) {
		for (int i = 0; i < 26; i++) {
			float x = (Shapes.hash(i * 3 + 400) * SceneFrame.WIDTH + t * (4.0F + 6.0F * Shapes.hash(i + 410))) % SceneFrame.WIDTH;
			float y = (Shapes.hash(i * 3 + 401) * SceneFrame.HEIGHT + 3.0F * (float) Math.sin(t * 0.7F + i)) % SceneFrame.HEIGHT;
			float twinkle = 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(t * 1.9F + i * 2.3F));
			Shapes.disc(graphics, x, y, 0.6F + 0.6F * Shapes.hash(i + 420), FxMath.argb(0.12F * twinkle, 0xD8D0F0));
		}
	}

	// ----- Over the film -----

	/** The scope: black around a round view, a fine reticle, the range and, beside it, the Scatha's parts and the loot so far. */
	private void drawScope(GuiGraphicsExtractor graphics, Font font, float t, int stage, float alpha) {
		// Raising the scope to the eye: the view closes in.
		float raise = stage == SCOPE ? FxMath.easeOutCubic(FxMath.clamp01(clock.since(SCOPE, t) / 0.25F)) : 1.0F;
		float kick = 0.3F * recoil(t);
		float cx = SCOPE_X;
		float cy = SCOPE_Y - kick;
		float r = FilmRig.lerp(230.0F, SCOPE_R, raise);
		float outer = 260.0F;
		Shapes.ring(graphics, cx, cy, (r + outer) / 2.0F, outer - r, FxMath.argb(0.97F * alpha, 0x000000));
		for (int i = 0; i < 6; i++) {
			Shapes.ring(graphics, cx, cy, r - 1.5F - 3.0F * i, 3.0F, FxMath.argb(0.32F * (1.0F - i / 6.0F) * alpha, 0x000000));
		}
		Shapes.ring(graphics, cx, cy, r + 0.6F, 1.2F, FxMath.argb(0.8F * alpha, 0x2A2834));
		if (raise < 0.5F) {
			return;
		}
		boolean held = stage == AIM;
		int ink = FxMath.argb(0.85F * alpha, 0x080808);
		float inner = r * 0.36F;
		// Thick posts from the edge, a thin cross in the middle, mil dots on it.
		Sprites.bar(graphics, cx - r, cy, cx - inner, cy, 2.2F, ink);
		Sprites.bar(graphics, cx + inner, cy, cx + r, cy, 2.2F, ink);
		Sprites.bar(graphics, cx, cy + inner, cx, cy + r, 2.2F, ink);
		Sprites.bar(graphics, cx - inner, cy, cx + inner, cy, 0.6F, ink);
		Sprites.bar(graphics, cx, cy - r, cx, cy + inner, 0.6F, ink);
		for (int i = -4; i <= 4; i++) {
			if (i != 0) {
				Shapes.disc(graphics, cx + i * inner / 4.5F, cy, 0.9F, ink);
				Shapes.disc(graphics, cx, cy + i * inner / 4.5F, 0.9F, ink);
			}
		}
		int dot = held ? FxMath.argb(alpha * (0.75F + 0.25F * (float) Math.sin(t * 9.0F)), RED) : ink;
		Shapes.disc(graphics, cx, cy, held ? 1.6F : 1.0F, dot);
		// The range to the target, under the cross.
		float[] target = aim(t, stage);
		float dx = target[0] - EYE[0];
		float dy = target[1] - EYE[1];
		float dz = target[2] - EYE[2];
		int metres = Math.round((float) Math.sqrt(dx * dx + dy * dy + dz * dz));
		String range = metres + " m  ·  ×" + Math.round(scopeZoom(t, stage) / 5.0F);
		SceneReveal.centered(graphics, font, range, cx + inner * 0.8F, cy + 6.0F, 0.5F, FxMath.argb(0.7F * alpha, 0xE8E8F0), false);
		drawWormStatus(graphics, font, t, alpha);
		drawLootFeed(graphics, font, t, alpha);
	}

	/** Left of the scope: the Scatha's five parts, the ones shot off crossed out, and what each gives. */
	private void drawWormStatus(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		float x = 8.0F;
		float y = 26.0F;
		SceneReveal.centered(graphics, font, "Scatha", x + 26.0F, y, 0.7F, FxMath.argb(alpha, 0xFF5555), true);
		SceneReveal.centered(graphics, font, "[Lv181]", x + 26.0F, y + 7.5F, 0.45F, FxMath.argb(0.7F * alpha, 0xAAAAAA), false);
		y += 20.0F;
		for (int part = 0; part < ScathaPet.PARTS; part++) {
			float since = t - impact(part);
			boolean gone = since >= 0.0F;
			float bx = x + 4.0F + part * 9.0F;
			float by = y + 2.0F * (float) Math.sin(t * 3.0F + part);
			int fill = gone ? FxMath.argb(0.3F * alpha, 0x3A3448) : FxMath.argb(alpha, part == ScathaPet.HEAD ? 0x6A5A9A : 0x4A4060);
			Paint.fill(graphics, Math.round(bx), Math.round(by), Math.round(bx) + 7, Math.round(by) + 7, fill);
			if (part == ScathaPet.HEAD && !gone) {
				Paint.fill(graphics, Math.round(bx) + 1, Math.round(by) + 2, Math.round(bx) + 2, Math.round(by) + 3, FxMath.argb(alpha, RED));
			}
			if (gone) {
				float f = FxMath.clamp01(since / 0.15F);
				Sprites.bar(graphics, bx, by, bx + 7.0F * f, by + 7.0F * f, 1.0F, FxMath.argb(alpha, RED));
				Sprites.bar(graphics, bx + 7.0F, by, bx + 7.0F - 7.0F * f, by + 7.0F * f, 1.0F, FxMath.argb(alpha, RED));
			}
		}
		String hint = Component.translatable("rngdropfx.scatha.parts").getString();
		SceneReveal.centered(graphics, font, hint, x + 26.0F, y + 12.0F, 0.42F, FxMath.argb(0.6F * alpha, 0xB8B0C8), false);
	}

	/** Right of the scope: every item so far, as it comes out of the parts. */
	private void drawLootFeed(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		float x = 254.0F;
		float y = 26.0F;
		SceneReveal.centered(graphics, font, Component.translatable("rngdropfx.scatha.loot").getString(), x + 28.0F, y, 0.6F,
				FxMath.argb(0.8F * alpha, 0xD8D0F0), false);
		y += 11.0F;
		for (int part = ScathaPet.TAIL; part > ScathaPet.HEAD; part--) {
			float since = t - impact(part) - 0.25F;
			if (since < 0.0F) {
				continue;
			}
			for (ScathaPet.Loot item : loot.get(part)) {
				float in = FxMath.easeOutCubic(FxMath.clamp01(since / 0.25F));
				float slide = (1.0F - in) * 10.0F;
				ItemImages.draw(graphics, item.name(), fallback, x + 4.0F + slide, y + 3.0F, 8.0F);
				int color = item.gem() >= 0 ? FxMath.mix(item.gem(), 0xFFFFFF, 0.2F) : item.color();
				String text = item.count() + "× " + shortName(item.name());
				float scale = Math.min(0.5F, 52.0F / Math.max(1.0F, font.width(text)));
				graphics.pose().pushMatrix();
				graphics.pose().translate(x + 10.0F + slide, y + 0.5F);
				graphics.pose().scale(scale, scale);
				graphics.text(font, text, 0, 0, FxMath.argb(in * alpha, color), true);
				graphics.pose().popMatrix();
				y += 9.0F;
			}
		}
	}

	/** "You hear the sound of something approaching…", as the game says it, while the Scatha comes out of the dark. */
	private void drawApproach(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		if (clock.partAt(t) > INTRO) {
			return;
		}
		String text = Component.translatable("rngdropfx.scatha.approach").getString();
		int shown = Math.min(text.length(), Math.max(0, (int) ((t - 0.15F) * 40.0F)));
		float fade = 1.0F - FxMath.clamp01((t - clock.start(SCOPE) + 0.25F) / 0.25F);
		if (shown > 0) {
			SceneReveal.fitted(graphics, font, text.substring(0, shown), 160.0F, LETTERBOX + 7.0F, 0.8F, FxMath.argb(alpha * fade, 0xFF5555), true);
		}
	}

	/** "HEADSHOT!" slammed over the burst. */
	private void drawHeadshot(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		if (clock.partAt(t) != HEADSHOT) {
			return;
		}
		float since = sinceHit(ScathaPet.HEAD, t);
		if (since <= 0.0F) {
			return;
		}
		String text = Component.translatable("rngdropfx.scatha.headshot").getString();
		float pop = since < 0.12F ? 3.6F - 1.0F * (since / 0.12F) : 2.6F;
		float fade = alpha * (1.0F - FxMath.clamp01((since - 0.65F) / 0.2F));
		float textWidth = DropAnimation.textWidth(font, text, true) * pop;
		float[] shake = FilmRig.shake(t, FilmRig.trauma(since, 0.8F, 0.4F));
		float x = 160.0F - textWidth / 2.0F + shake[0];
		float y = 26.0F + shake[1];
		DropAnimation.drawChars(graphics, font, text, x, y, pop, true, fade, 0.6F, t,
				(index, charCenter) -> FxMath.mix(0xFFD040, RED, FxMath.clamp01(index / Math.max(1.0F, text.length() - 1.0F))));
		String line = ScathaPet.NAME + "  ·  " + rarity.label();
		SceneReveal.centered(graphics, font, line.toUpperCase(Locale.ROOT), 160.0F, y + 9.0F * pop + 3.0F, 0.6F, FxMath.argb(fade, 0xFFFFFF), true);
	}

	/** Bars over and under the picture outside the scope; they slide away for the reveal. */
	private void drawLetterbox(GuiGraphicsExtractor graphics, float t, int stage, float alpha) {
		float open = clock.sinceReveal(t) >= 0.0F ? FxMath.easeOutCubic(FxMath.clamp01(clock.sinceReveal(t) / 0.45F)) : 0.0F;
		if (stage >= SCOPE && stage <= AIM) {
			return;
		}
		int bar = Math.round(LETTERBOX * (1.0F - open));
		if (bar <= 0) {
			return;
		}
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		Paint.fill(graphics, 0, 0, w, bar, FxMath.argb(alpha, 0x000000));
		Paint.fill(graphics, 0, h - bar, w, h, FxMath.argb(alpha, 0x000000));
	}

	// ----- The reveal -----

	private void drawReveal(GuiGraphicsExtractor graphics, Font font, Camera3D camera, float t, Confetti confetti, SceneFrame frame, int width) {
		float sinceReveal = clock.sinceReveal(t);
		float alpha = clock.revealVisibility(t);
		Paint.fill(graphics, 0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT), FxMath.argb(0.45F * FxMath.clamp01(sinceReveal / 0.5F) * alpha,
				0x05040A));
		if (!revealConfetti && confetti != null && RngConfig.get().confetti) {
			revealConfetti = true;
			int[] palette = {0xFFFFFF, ACCENT, 0x6CFF4A, 0xB65CFF, 0x4FB8FF, 0xFFA531, 0xFFEE4A};
			confetti.burst(frame.screenX(160.0F), frame.screenY(58.0F), 110, palette, 1.2F);
			confetti.rain(width, 50, palette);
		}
		float[] head = part(ScathaPet.HEAD, impact(ScathaPet.HEAD));
		float[] p = new float[3];
		camera.project(head[0], head[1] + 0.7F, head[2], p);
		float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.7F));
		float itemX = FilmRig.lerp(p[0], 160.0F, rise);
		float itemY = FilmRig.lerp(p[1], 58.0F, rise);
		String subtitle = Component.translatable("rngdropfx.scatha.subtitle").getString();
		SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, 40.0F, 160.0F, 88.0F, alpha, ACCENT, subtitle,
				true, RngConfig.get().lightRays);
	}
}
