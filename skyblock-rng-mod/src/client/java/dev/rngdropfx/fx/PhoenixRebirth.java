package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Phoenix pet drop as a film in black nothing, filmed by the {@link CinemaStage}; {@link PhoenixAnimation} is the
 * shorter flight that plays unless the player chose this one.
 *
 * <ol>
 *   <li><b>Flight.</b> A light far away becomes the phoenix, wrapped in its own fire; it sweeps past the lens and leaves
 *       embers hanging in the dark.</li>
 *   <li><b>Hush.</b> The embers stop, and begin to turn around something that is not there.</li>
 *   <li><b>Birth.</b> A singularity opens: the fire of the phoenix falls into a ring that circles it, and its light bends
 *       around the hole.</li>
 *   <li><b>Feed.</b> The camera goes down to the edge of the ring. It turns white, beams shoot out along the axis.</li>
 *   <li><b>Collapse.</b> Everything falls into one point.</li>
 *   <li><b>Nova.</b> The point explodes.</li>
 *   <li><b>Rebirth.</b> The phoenix rises out of the fire, throws its wings open and cries; before its breast hangs the
 *       pet.</li>
 * </ol>
 *
 * <p>The singularity and the explosion are painted by {@link Cosmos}, the burning air around the phoenix by
 * {@link FireAura}. Everything is a function of the film's
 * time.
 */
final class PhoenixRebirth implements HudAnimation {
	static final int IN = 0;
	static final int FLIGHT = 1;
	static final int HUSH = 2;
	static final int BIRTH = 3;
	static final int FEED = 4;
	static final int COLLAPSE = 5;
	static final int NOVA = 6;
	static final int REBIRTH = 7;
	static final int REVEAL = 8;
	static final String[] PARTS = {"IN", "FLIGHT", "HUSH", "BIRTH", "FEED", "COLLAPSE", "NOVA", "REBIRTH", "REVEAL", "OUTRO"};
	static final float[] LENGTHS = {0.7F, 4.0F, 1.2F, 3.4F, 3.6F, 1.1F, 1.4F, 2.9F, 5.6F, 1.0F};
	/** A hurried reveal still lasts this long. */
	private static final float MIN_REVEAL = 2.4F;
	/** Seconds into the rebirth at which the wings begin to open, and how long that takes. */
	private static final float UNFOLD = 0.55F;
	private static final float UNFOLDING = 1.05F;
	/** Beats of its wings per second: in flight, and hanging in the air. */
	private static final float BEATS = 1.5F;
	private static final float HOVER = 0.62F;

	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;
	/** Where the singularity is on the stage. */
	private static final float MIDDLE_X = 160.0F;
	private static final float MIDDLE_Y = 86.0F;
	private static final float BARS = 19.0F;
	/** The pet hangs a little lower than in other scenes, so the phoenix looks over it. */
	private static final float PET_LOWER = 8.0F;
	private static final int EMBERS = 900;
	private static final int[] FIRE = {0xFFF7D6, 0xFFE07A, 0xFFB238, 0xFF7A1A, 0xE8401C, 0xA81F2E};

	/** The picture of the phoenix in flight: how wide it is for a phoenix of size 1 and where in it the breast is. */
	private static final float PICTURE_WIDTH = 2.35F;
	private static final float PICTURE_HEIGHT = PICTURE_WIDTH * 15.0F / 16.0F;
	private static final float BREAST_X = 0.585F;
	private static final float BREAST_Y = 0.602F;

	private static final Atlas.Flipbook FLYING = Atlas.book("phoenix_far");
	private static final Atlas.Flipbook RISING = Atlas.book("phoenix_rise");
	private static final Atlas.Flipbook HOVERING = Atlas.book("phoenix_hover");
	private static final Atlas.Flipbook FLAME = Atlas.book("flame");
	private static final Atlas.Sprite STREAK = Atlas.sprite("streak");

	private record Cue(float at, SoundEvent sound, float pitch, float volume) {
	}

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock = new SceneClock(PARTS, LENGTHS, REVEAL, MIN_REVEAL);
	private final List<Cue> cues = new ArrayList<>();
	private long startNanos = -1L;
	private ItemStack fallback;
	private int cuesPlayed;
	private int musicPart = -1;
	private MusicClip music;

	/**
	 * @param preview true in the menu preview: no skip hint and no shaders of the stage
	 */
	PhoenixRebirth(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.PHOENIX);
		buildCues();
	}

	/** Reads the pictures of the film in the background. */
	static void prepare() {
		Atlas.prepare("phoenix_far", "phoenix_rise", "phoenix_hover", "fire");
	}

	private void cue(int part, float at, SoundEvent sound, float pitch, float volume) {
		cues.add(new Cue(clock.start(part) + at, sound, pitch, volume));
	}

	private void buildCues() {
		for (int beat = 0; beat < 7; beat++) {
			float at = beat / BEATS;
			float near = FxMath.clamp01(at / 3.6F);
			cue(FLIGHT, at, SoundEvents.ENDER_DRAGON_FLAP, 1.35F - 0.45F * near, 0.12F + 0.75F * near * near);
		}
		cue(FLIGHT, 0.9F, SoundEvents.FIRE_AMBIENT, 0.9F, 0.8F);
		cue(FLIGHT, 2.5F, SoundEvents.PHANTOM_AMBIENT, 0.8F, 0.7F);
		cue(FLIGHT, 2.9F, SoundEvents.BLAZE_SHOOT, 0.55F, 0.8F);
		cue(HUSH, 0.45F, SoundEvents.WARDEN_HEARTBEAT, 0.6F, 0.8F);
		cue(BIRTH, 0.1F, SoundEvents.WARDEN_HEARTBEAT, 0.5F, 1.0F);
		cue(BIRTH, 0.15F, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.5F, 0.8F);
		cue(BIRTH, 1.7F, SoundEvents.PORTAL_AMBIENT, 0.5F, 0.4F);
		cue(FEED, 1.5F, SoundEvents.BEACON_ACTIVATE, 0.5F, 0.8F);
		cue(COLLAPSE, 0.1F, SoundEvents.BEACON_DEACTIVATE, 0.5F, 0.9F);
		cue(NOVA, 0.0F, SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.0F);
		cue(NOVA, 0.0F, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.5F, 1.0F);
		cue(NOVA, 0.35F, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.5F);
		cue(REBIRTH, UNFOLD, SoundEvents.FIRECHARGE_USE, 0.6F, 0.8F);
		cue(REBIRTH, UNFOLD + 0.45F, SoundEvents.PHANTOM_AMBIENT, 1.1F, 1.0F);
		cue(REBIRTH, UNFOLD + 0.45F, SoundEvents.PHANTOM_FLAP, 0.6F, 1.0F);
		for (int beat = 0; beat < 5; beat++) {
			cue(REBIRTH, UNFOLD + UNFOLDING + beat / HOVER, SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 0.45F - 0.06F * beat);
		}
		cue(REVEAL, 0.0F, SoundEvents.TOTEM_USE, 1.0F, 0.55F * RngConfig.get().totemSoundVolumeValue());
		cue(REVEAL, 0.0F, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, RngConfig.get().fanfareVolumeValue());
		cues.sort((a, b) -> Float.compare(a.at(), b.at()));
	}

	// ----- Running it -----

	@Override
	public AnimationKind kind() {
		return AnimationKind.PHOENIX;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		startNanos = SceneTime.nanos();
		fallback = new ItemStack(Items.BLAZE_POWDER);
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		int part = clock.partAt(t);
		boolean sound = RngConfig.get().sounds;
		while (cuesPlayed < cues.size() && t >= cues.get(cuesPlayed).at()) {
			Cue cue = cues.get(cuesPlayed++);
			// A skip jumps over the rest of the film: those sounds stay quiet.
			if (sound && t - cue.at() < 0.3F && part <= REVEAL) {
				SoundScheduler.playNow(minecraft, cue.sound(), cue.pitch(), cue.volume());
			}
		}
		// The music comes in three pieces, so each begins with its picture however fast the film runs.
		int piece = part < BIRTH ? IN : part < NOVA ? BIRTH : part <= REVEAL ? NOVA : -1;
		if (piece != musicPart) {
			musicPart = piece;
			if (music != null) {
				music.fadeOut(piece == NOVA ? 2 : 16);
			}
			music = piece < 0 ? null : MusicClip.play(minecraft, piece == IN ? "phoenix_flight" : piece == BIRTH ? "phoenix_singularity" : "phoenix_rebirth");
		}
	}

	@Override
	public void end(Minecraft minecraft) {
		if (music != null) {
			music.fadeOut();
			music = null;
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

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		// Asks for the skin of the pet's head early, so it is there when the pet appears.
		ItemImages.cube(SceneReveal.imageName(event));
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen, 1.5F);
		FilmWindow window = FilmWindow.of(graphics, frame, clock.cover(t), FIRE[3]);
		boolean filmed = false;
		if (FilmWindow.staged(preview)) {
			SceneFrame stage = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), true);
			Shot shot = new Shot(font, stage, t, false, 0, 0, graphics.guiWidth(), graphics.guiHeight());
			filmed = CinemaStage.render(graphics, shot, stage, window);
		}
		if (!filmed) {
			window.plain(graphics, () -> CinemaStage.plain(graphics, new Shot(font, frame, t, true, window.x0(), window.y0(), window.x1(), window.y1())));
		}
		Shot over = new Shot(font, frame, t, !filmed, window.x0(), window.y0(), window.x1(), window.y1());
		over.titles(graphics);
		if (!preview && clock.partAt(t) <= REVEAL) {
			String key = RngDropFxClient.skipKeyName();
			if (!key.isEmpty()) {
				String hint = Component.translatable("rngdropfx.movie.skip", key).getString();
				graphics.text(font, hint, graphics.guiWidth() - font.width(hint) - 6, graphics.guiHeight() - 12, FxMath.argb(0.45F * window.cover(), 0xFFFFFF), false);
			}
		}
	}

	// ----- The path of the flight, on the stage -----

	/** How far it has flown, 0..1 (in time), as a place along the path: far away it hardly seems to move. */
	static float flightX(float p) {
		float fast = p * p * p * p;
		return -14.0F + 90.0F * p + 300.0F * fast + 260.0F * fast * fast;
	}

	static float flightY(float p) {
		return 65.0F + 50.0F * (float) Math.sin(Math.PI * 1.05 * p) * (1.0F - 0.35F * p) - 26.0F * p * p * p;
	}

	/** Its size: half its wingspan, about. */
	static float flightSize(float p) {
		return 5.0F + 10.0F * p + 150.0F * p * p * p * p;
	}

	private static int fire(float heat) {
		float f = FxMath.clamp01(heat) * (FIRE.length - 1);
		int index = Math.min(FIRE.length - 2, (int) f);
		return FxMath.mix(FIRE[index], FIRE[index + 1], f - index);
	}

	private static float ease(float u) {
		return FilmRig.smooth(u);
	}

	/** One moment of the film. */
	private final class Shot implements CinemaStage.Scene {
		private final Font font;
		private final SceneFrame frame;
		private final float t;
		private final int part;
		private final float s;
		private final boolean plain;
		private final float[] area;
		private final Cosmos space = new Cosmos();
		private final FilmDrop drop;
		/** How many stage units a length around the singularity takes up. */
		private final float unit;
		private final float middleX;
		private final float middleY;

		Shot(Font font, SceneFrame frame, float t, boolean plain, float x0, float y0, float x1, float y1) {
			this.font = font;
			this.frame = frame;
			this.t = t;
			this.part = clock.partAt(t);
			this.s = clock.since(Math.min(part, PARTS.length - 1), t);
			this.plain = plain;
			this.area = new float[] {x0, y0, x1, y1};
			this.drop = new FilmDrop(event, dropNumber, fallback, font, clock, t, true, 0.0F, FIRE[2],
					Component.translatable("rngdropfx.phoenix.subtitle").getString(), 0xFFD9B0);
			float[] shake = FilmRig.shake(t, trauma());
			float[] hand = FilmRig.handheld(t, 0.5F);
			this.middleX = MIDDLE_X + shake[0] + hand[0] * 200.0F;
			this.middleY = MIDDLE_Y + shake[1] + hand[1] * 200.0F;
			stageSpace();
			space.tilt += shake[2] + hand[2];
			this.unit = space.unit() / frame.scale;
		}

		/** How hard the camera shakes. */
		private float trauma() {
			return switch (part) {
				case FEED -> 0.10F + 0.34F * FxMath.clamp01(s / LENGTHS[FEED]);
				case COLLAPSE -> 0.44F * (1.0F - FxMath.clamp01(s / 0.7F));
				case NOVA -> FilmRig.trauma(s, 1.0F, 1.4F);
				case REBIRTH -> FilmRig.trauma(s - UNFOLD - 0.45F, 0.45F, 0.8F);
				default -> 0.0F;
			};
		}

		private void stageSpace() {
			space.x = frame.screenX(middleX);
			space.y = frame.screenY(middleY);
			space.half = H / 2.0F * frame.scale;
			float birth = FxMath.clamp01(clock.since(BIRTH, t) / LENGTHS[BIRTH]);
			float feed = FxMath.clamp01(clock.since(FEED, t) / LENGTHS[FEED]);
			float fall = FxMath.clamp01(clock.since(COLLAPSE, t) / (LENGTHS[COLLAPSE] - 0.28F));
			float nova = clock.since(NOVA, t);
			// The camera follows the phoenix, then goes around the singularity and down to the edge of its ring.
			float flight = FxMath.clamp01((t - clock.start(FLIGHT)) / LENGTHS[FLIGHT]);
			space.around = 0.9F + 0.012F * t - 0.34F * ease(flight) - 0.9F * ease(0.55F * birth + 0.45F * feed);
			space.down = nova >= 0.0F ? 0.12F : FilmRig.lerp(FilmRig.lerp(0.10F, 0.62F, ease(clock.since(FLIGHT, t) / 4.0F)), 0.135F, ease(0.5F * birth + 0.62F * feed));
			space.tilt = nova >= 0.0F ? 0.0F : -0.20F * ease(0.6F * birth + 0.4F * feed);
			if (nova < 0.0F) {
				float trembling = 1.0F + 0.012F * feed * (float) Math.sin(t * 47.0F);
				space.size = (0.86F * FxMath.easeOutBack(FxMath.clamp01((birth - 0.02F) / 0.62F)) * (birth > 0.02F ? 1.0F : 0.0F) + 0.30F * ease(feed)) * trembling
						* (1.0F - fall * fall * fall);
				space.zoom = 1.0F + 0.20F * ease(feed) + 0.55F * fall * fall;
				space.ring = ease((birth - 0.12F) / 0.5F);
				space.white = 0.85F * feed * feed + 0.6F * fall;
				float beam = FxMath.clamp01((clock.since(FEED, t) - 1.45F) / 0.22F);
				space.beams = beam * (0.78F + 0.22F * (float) Math.sin(t * 61.0F)) * (1.0F - FxMath.clamp01(fall * 1.6F));
			} else {
				float grown = 1.0F - (float) Math.exp(-2.6F * nova);
				space.cloud = 0.3F + 8.6F * grown + 0.34F * nova;
				space.light = nova < 0.25F ? 1.0F : 0.05F + 0.95F * (float) Math.exp(-(nova - 0.25F) * 0.72F);
				space.zoom = 1.0F + 0.10F * (float) Math.exp(-3.0F * nova) + 0.006F * nova;
			}
		}

		private float grownBars() {
			return part < REVEAL ? BARS : FilmRig.lerp(BARS, 10.0F, ease(clock.sinceReveal(t) / 0.6F));
		}

		@Override
		public CinemaStage.Look look() {
			CinemaStage.Look look = new CinemaStage.Look();
			boolean flash = RngConfig.get().screenFlash;
			float scale = frame.scale;
			look.bars = SceneFrame.bar(grownBars()) * scale;
			look.colour = 1.06F;
			look.violet = 0.0F;
			look.bloom = 0.38F;
			look.flare = 0.18F;
			look.flareWarm = 1.0F;
			look.shockX = space.x;
			look.shockY = space.y;
			look.shaftX = space.x;
			look.shaftY = space.y;
			look.shaftClear = 0.35F;
			switch (part) {
				case FLIGHT -> look.flare = 0.18F + 0.2F * FxMath.clamp01((s - 2.4F) / 0.8F);
				case HUSH -> {
					// The first sign: the picture bends around a point where nothing is to be seen.
					float u = ease(s / LENGTHS[HUSH]);
					look.shockRadius = 9.0F * u * scale;
					look.shock = 0.55F * u;
				}
				case BIRTH -> {
					float ring = FxMath.clamp01(s / 0.7F);
					look.shockRadius = (9.0F + 190.0F * FxMath.easeOutCubic(ring)) * scale;
					look.shock = 0.6F * (1.0F - ring);
				}
				case FEED -> {
					float u = FxMath.clamp01(s / LENGTHS[FEED]);
					look.flare = 0.18F + 0.14F * u;
					float shot = FxMath.clamp01((s - 1.45F) / 0.5F);
					look.shockRadius = 260.0F * FxMath.easeOutCubic(shot) * scale;
					look.shock = s < 1.45F ? 0.0F : 0.5F * (1.0F - shot);
					look.exposure = 0.14F * u + (flash && s >= 1.45F ? 0.5F * (1.0F - FxMath.clamp01((s - 1.45F) / 0.18F)) : 0.0F);
				}
				case COLLAPSE -> {
					float u = FxMath.clamp01(s / LENGTHS[COLLAPSE]);
					look.flare = 0.6F;
					look.exposure = 0.14F - 0.75F * ease((u - 0.25F) / 0.6F);
					look.shockRadius = 150.0F * (1.0F - u) * scale;
					look.shock = 0.7F * u;
				}
				case NOVA -> {
					look.flare = 0.6F - 0.4F * FxMath.clamp01(s / 1.2F);
					look.exposure = flash ? 1.9F * (1.0F - FxMath.clamp01(s / 0.34F)) : 0.15F * (1.0F - FxMath.clamp01(s / 0.34F));
					look.shockRadius = (6.0F + 330.0F * FxMath.easeOutCubic(FxMath.clamp01(s / 0.9F))) * scale;
					look.shock = 1.0F - FxMath.clamp01(s / 0.9F);
					look.shafts = 0.9F * (1.0F - FxMath.clamp01(s / 1.4F));
				}
				case REBIRTH -> {
					look.shafts = 0.55F * FxMath.clamp01((s - UNFOLD) / 0.5F);
					look.exposure = -0.06F;
				}
				default -> {
					if (part >= REVEAL) {
						look.shafts = 0.32F * clock.revealVisibility(t);
						look.shaftY = frame.screenY(drop.y());
						look.exposure = -0.10F * ease(clock.sinceReveal(t) / 0.5F);
					}
				}
			}
			return look;
		}

		private void on(GuiGraphicsExtractor graphics) {
			frame.push(graphics);
			if (!frame.fullscreen) {
				frame.clip(graphics);
			}
		}

		private void off(GuiGraphicsExtractor graphics) {
			if (!frame.fullscreen) {
				frame.unclip(graphics);
			}
			frame.pop(graphics);
		}

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			int fixed = RngConfig.get().filmQualityValue().fixedLevel();
			int level = fixed >= 0 ? fixed : FilmStage.autoLevel();
			int quality = plain ? preview ? Cosmos.GOOD : Cosmos.CHEAP : level >= 2 ? Cosmos.CHEAP : level == 1 ? Cosmos.GOOD : Cosmos.FINE_RAYS;
			// From the rebirth on there is only a dim, soft cloud: more steps would cost much and show nothing.
			space.draw(graphics, area[0], area[1], area[2], area[3], t, part >= REBIRTH ? Math.min(quality, Cosmos.GOOD) : quality);
		}

		@Override
		public void shine(GuiGraphicsExtractor graphics) {
			frame.push(graphics);
			if (part == NOVA) {
				float grown = FxMath.clamp01(s / 0.5F);
				Shapes.light(graphics, middleX, middleY, 26.0F + 60.0F * grown, FxMath.argb(1.0F - 0.75F * grown, 0xFFD9A0));
				Shapes.light(graphics, middleX, middleY, 16.0F + 20.0F * grown, FxMath.argb(1.0F - 0.6F * grown, 0xFFFFFF));
			} else if (part == REBIRTH) {
				float glare = 1.0F - FxMath.clamp01((s - UNFOLD) / 0.8F);
				Shapes.light(graphics, middleX, birdY(), 70.0F, FxMath.argb(0.30F + 0.4F * glare, FIRE[2]));
				Shapes.light(graphics, middleX, birdY(), 34.0F, FxMath.argb(0.9F * glare, FIRE[0]));
			} else if (part >= REVEAL) {
				drop.shine(graphics);
			}
			frame.pop(graphics);
		}

		// ----- What the game draws into the dark -----

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (part <= COLLAPSE) {
				embers(graphics);
			}
			if (part == FLIGHT) {
				burningPath(graphics);
			}
			if (part == FEED || part == COLLAPSE) {
				inrush(graphics);
			}
			if (part == COLLAPSE) {
				point(graphics);
			}
			if (part >= NOVA) {
				debris(graphics);
			}
			if (isRisen()) {
				fireAround(graphics);
			}
			off(graphics);
		}

		private boolean isRisen() {
			return part >= REBIRTH || part == NOVA && s > LENGTHS[NOVA] - 0.45F;
		}

		/** Between the phoenix and the pet. */
		@Override
		public void between(GuiGraphicsExtractor graphics) {
			on(graphics);
			if (isRisen()) {
				wingSparks(graphics);
			}
			if (part >= REVEAL) {
				float seen = clock.revealVisibility(t) * FxMath.clamp01(clock.sinceReveal(t) / 0.35F);
				Shapes.light(graphics, 160.0F, drop.y() + PET_LOWER, 46.0F, FxMath.argb(0.30F * seen, FIRE[2]));
				Shapes.shadow(graphics, 160.0F, 128.0F, 150.0F, 40.0F, 0.80F * seen);
				drop.ignition(graphics);
			}
			off(graphics);
		}

		/** The fire that fell off the phoenix. It hangs in the dark until the singularity takes it. */
		private void embers(GuiGraphicsExtractor graphics) {
			float flightStart = clock.start(FLIGHT);
			float hush = clock.since(HUSH, t);
			for (int i = 0; i < EMBERS; i++) {
				float p = (i + Shapes.hash(i * 7 + 1)) / EMBERS;
				// More of it where it flew close by.
				p = 1.0F - (1.0F - p) * (1.0F - 0.35F * p);
				float age = t - flightStart - p * LENGTHS[FLIGHT];
				if (age < 0.0F) {
					continue;
				}
				float h1 = Shapes.hash(i * 7 + 2);
				float h2 = Shapes.hash(i * 7 + 3);
				float h3 = Shapes.hash(i * 7 + 4);
				float near = flightSize(p) / 60.0F;
				float slowed = 1.0F - (float) Math.exp(-1.4F * age);
				float x = flightX(p) + near * ((h1 - 0.5F) * 30.0F - 24.0F * slowed * h3);
				float y = flightY(p) + near * ((h2 - 0.5F) * 26.0F + 14.0F * slowed * (h1 - 0.35F)) + 0.8F * (float) Math.sin(t * 1.7F + i);
				float size = (0.42F + 1.25F * h2 * h2 * h2) * (0.45F + 0.9F * Math.min(1.4F, near));
				float heat = 0.10F + 0.55F * h3 + 0.25F * FxMath.clamp01(age / 4.0F);
				float bright = (0.75F + 0.25F * (float) Math.sin(t * (6.0F + 7.0F * h1) + i)) * FxMath.clamp01(age / 0.08F);
				if (hush > 0.0F) {
					swallowed(graphics, i, x, y, size, heat, bright, hush, h1, h2);
					continue;
				}
				ember(graphics, x, y, size, heat, bright);
			}
		}

		private void ember(GuiGraphicsExtractor graphics, float x, float y, float size, float heat, float bright) {
			Shapes.light(graphics, x, y, size * 2.4F, FxMath.argb(0.42F * bright, fire(heat + 0.25F)));
			Shapes.light(graphics, x, y, size, FxMath.argb(bright, fire(heat * 0.6F)));
		}

		/** An ember on its way down: it circles the middle in the plane of the ring, ever faster, drawn out to a thread. */
		private void swallowed(GuiGraphicsExtractor graphics, int i, float x, float y, float size, float heat, float bright, float hush, float h1, float h2) {
			float start = 0.30F + 2.1F * h1 * h1 + 0.4F * h2;
			float length = 1.5F + 1.2F * h2;
			float u = (hush - start) / length;
			float leaning = FxMath.clamp01(hush / 1.1F);
			if (u >= 1.0F) {
				return;
			}
			float[] now = fall(x, y, Math.max(0.0F, u), leaning * hush);
			if (u <= 0.0F) {
				ember(graphics, now[0], now[1], size, heat, bright);
				return;
			}
			float[] before = fall(x, y, Math.max(0.0F, u - 0.075F / length), leaning * Math.max(0.0F, hush - 0.075F));
			float hot = heat * (1.0F - 0.8F * u);
			float gone = 1.0F - FxMath.clamp01((u - 0.86F) / 0.14F);
			// Before the hole itself nothing is seen of it: that way it is already falling in.
			float shadow = 2.6F * space.size * unit;
			gone *= shadow < 1.0F ? 1.0F : FxMath.clamp01(((float) Math.hypot(now[0] - middleX, (now[1] - middleY) * 1.6F) / shadow - 0.8F) / 0.3F);
			trail(graphics, before[0], before[1], now[0], now[1], 0.5F + 0.5F * size, 0.9F * bright * gone, fire(hot));
			ember(graphics, now[0], now[1], size * (0.75F - 0.35F * u), hot, bright * gone);
		}

		/** The trail of a spark: sharp and bright where the spark is, thin and gone at its other end. */
		private static void trail(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float thick, float alpha, int color) {
			float dx = x1 - x0;
			float dy = y1 - y0;
			float length = (float) Math.hypot(dx, dy);
			if (length < 0.2F || alpha <= 0.02F) {
				return;
			}
			float nx = -dy / length * thick * 0.5F;
			float ny = dx / length * thick * 0.5F;
			int head = FxMath.argb(alpha, color);
			int tail = FxMath.argb(0.0F, color);
			Paint.quad(graphics, x0 - nx * 0.3F, y0 - ny * 0.3F, x0 + nx * 0.3F, y0 + ny * 0.3F, x1 + nx, y1 + ny, x1 - nx, y1 - ny, tail, tail, head, head);
		}

		/** Where something that was at ({@code x}, {@code y}) is after the share {@code u} of its fall. */
		private float[] fall(float x, float y, float u, float drift) {
			float flat = (float) Math.sin(Math.max(0.16F, space.down));
			float leaned = ease(FxMath.clamp01(u * 2.5F));
			float dx = x - middleX;
			float dy = (y - middleY) / FilmRig.lerp(1.0F, flat, leaned) * FilmRig.lerp(1.0F, 0.42F, leaned);
			float far = (float) Math.hypot(dx, dy);
			float rim = 3.1F * Math.max(0.12F, space.size) * unit;
			float r = FilmRig.lerp(far, Math.min(far, rim), 1.0F - (float) Math.pow(1.0F - u, 1.7F));
			// The closer, the faster it goes round.
			float turned = 0.05F * drift + 4.6F * u * u * (1.0F + 0.8F * u);
			double angle = Math.atan2(dy, dx) - turned;
			float px = (float) Math.cos(angle) * r;
			float py = (float) Math.sin(angle) * r * FilmRig.lerp(1.0F, flat, leaned);
			float tilt = -space.tilt * leaned;
			float cos = (float) Math.cos(tilt);
			float sin = (float) Math.sin(tilt);
			return new float[] {middleX + cos * px - sin * py, middleY + sin * px + cos * py};
		}

		/** The turn of the phoenix along its path, in radians with the clock. */
		private static float heading(float p) {
			return 0.7F * (float) Math.atan2(flightY(Math.min(1.0F, p + 0.01F)) - flightY(p - 0.01F), flightX(Math.min(1.0F, p + 0.01F)) - flightX(p - 0.01F));
		}

		/** The light it throws and the burning path behind it. */
		private void burningPath(GuiGraphicsExtractor graphics) {
			float p = FxMath.clamp01(s / LENGTHS[FLIGHT]);
			for (int k = 70; k >= 1; k--) {
				float u = k / 70.0F;
				float q = p - 0.30F * u * (0.35F + 0.65F * u);
				if (q < 0.0F) {
					continue;
				}
				float wide = flightSize(q);
				float x = flightX(q) - 0.25F * wide;
				float y = flightY(q) + 0.03F * wide * (float) Math.sin(t * 11.0F + k * 0.8F);
				float radius = wide * 0.24F * (1.0F - 0.75F * u) * (0.85F + 0.15F * (float) Math.sin(t * 19.0F + k * 1.7F));
				Shapes.light(graphics, x, y, radius, FxMath.argb(0.20F * (1.0F - u), fire(0.3F + 0.7F * u)));
			}
			float x = flightX(p);
			float y = flightY(p);
			float size = flightSize(p);
			float flicker = 0.93F + 0.07F * (float) Math.sin(t * 21.0F);
			Shapes.light(graphics, x - size * 0.15F, y, size * 2.3F * flicker, FxMath.argb(0.30F, FIRE[4]));
			Shapes.light(graphics, x, y, size * 1.2F, FxMath.argb(0.26F, FIRE[3]));
		}

		/** Like {@link Paint#film}, but each picture stands sharp for a while before it melts into the next. */
		private static void beat(GuiGraphicsExtractor graphics, Atlas.Flipbook book, float cycles, float x0, float y0, float x1, float y1, int tint) {
			float at = cycles * book.length();
			float whole = (float) Math.floor(at);
			float melting = ease((at - whole - 0.55F) / 0.45F);
			Paint.film(graphics, book, (whole + 0.001F + 0.998F * melting) / book.length(), x0, y0, x1, y1, tint);
		}

		private void flyingBird(GuiGraphicsExtractor graphics) {
			float p = FxMath.clamp01(s / LENGTHS[FLIGHT]);
			float size = flightSize(p);
			float width = PICTURE_WIDTH * size;
			float height = PICTURE_HEIGHT * size;
			graphics.pose().pushMatrix();
			graphics.pose().translate(flightX(p), flightY(p));
			graphics.pose().rotate(heading(p));
			beat(graphics, FLYING, s * BEATS, -BREAST_X * width, -BREAST_Y * height, (1.0F - BREAST_X) * width, (1.0F - BREAST_Y) * height, 0xFFFFFFFF);
			graphics.pose().popMatrix();
		}

		/** Far away it is only a star that burns. */
		private void star(GuiGraphicsExtractor graphics) {
			float p = FxMath.clamp01(s / LENGTHS[FLIGHT]);
			float star = 1.0F - FxMath.clamp01((p - 0.12F) / 0.3F);
			if (star > 0.0F) {
				Shapes.spark(graphics, flightX(p), flightY(p), 16.0F * star, 0.0F, FxMath.argb(0.9F * star, FIRE[0]));
				Shapes.light(graphics, flightX(p), flightY(p), 5.0F, FxMath.argb(star, FIRE[1]));
			}
		}

		@Override
		public void aura(GuiGraphicsExtractor graphics, int actor, TextureSetup picture, boolean over) {
			if (actor != 0) {
				return;
			}
			float scale = frame.scale;
			if (part == FLIGHT) {
				float p = FxMath.clamp01(s / LENGTHS[FLIGHT]);
				float size = flightSize(p) * scale;
				// Back along its way, and a little up as fire does.
				new FireAura(frame.screenX(flightX(p)), frame.screenY(flightY(p)), size, size * 0.95F, (float) Math.PI - heading(p) - 0.30F, 1.0F, t).draw(graphics, picture, over);
			} else if (isRisen()) {
				float size = risenSize() * 0.5F * scale;
				float open = FxMath.clamp01((clock.since(REBIRTH, t) - UNFOLD) / UNFOLDING);
				new FireAura(frame.screenX(middleX), frame.screenY(birdY()), size, size * (0.70F + 0.25F * open), (float) Math.PI * 0.5F, risenSeen() * (0.25F + 0.75F * open), t).draw(graphics, picture, over);
			}
		}

		/** Light that is torn out of the dark and drawn into the ring. */
		private void inrush(GuiGraphicsExtractor graphics) {
			float since = clock.since(FEED, t);
			float strength = part == FEED ? FxMath.clamp01(s / 0.8F) : 1.0F - FxMath.clamp01((s - 0.55F) / 0.3F);
			float hurry = part == COLLAPSE ? 1.0F + 2.0F * s : 1.0F;
			for (int i = 0; i < 90; i++) {
				float h = Shapes.hash(i * 5 + 700);
				float run = (since * (0.42F + 0.5F * h) * hurry + Shapes.hash(i * 5 + 701)) % 1.0F;
				double angle = Math.PI * 2.0 * Shapes.hash(i * 5 + 702);
				float x = middleX + 230.0F * (float) Math.cos(angle);
				float y = middleY + 150.0F * (float) Math.sin(angle);
				float[] now = fall(x, y, run, 0.0F);
				float[] before = fall(x, y, Math.max(0.0F, run - 0.02F - 0.02F * run), 0.0F);
				float seen = strength * FxMath.clamp01(run / 0.2F) * (1.0F - FxMath.clamp01((run - 0.85F) / 0.15F));
				int color = fire(0.75F - 0.7F * run);
				trail(graphics, before[0], before[1], now[0], now[1], 0.4F + 0.5F * h, 0.8F * seen, color);
				Shapes.light(graphics, now[0], now[1], 0.8F + 0.9F * h, FxMath.argb(0.8F * seen, color));
			}
		}

		/** What is left of it all: one point, and the streak of light it throws across the lens. */
		private void point(GuiGraphicsExtractor graphics) {
			float u = FxMath.clamp01((s - 0.35F) / (LENGTHS[COLLAPSE] - 0.35F));
			if (u <= 0.0F) {
				return;
			}
			float in = ease(u * 2.0F);
			float tremble = 0.85F + 0.15F * (float) Math.sin(t * 90.0F);
			float wide = (150.0F - 110.0F * u) * in * tremble;
			Paint.sprite(graphics, STREAK, middleX, middleY, wide * 2.0F, 3.4F, 0.0F, FxMath.argb(0.9F * in, 0xFFE6C4), true);
			Shapes.light(graphics, middleX, middleY, 20.0F * in * (1.0F - 0.5F * u), FxMath.argb(0.8F * in, 0xFFD9A8));
			Shapes.spark(graphics, middleX, middleY, 26.0F * in * tremble, t * 0.6F, FxMath.argb(in, 0xFFFFFF));
			Shapes.light(graphics, middleX, middleY, 5.0F * in, FxMath.argb(in, 0xFFFFFF));
		}

		/** What the explosion throws out: glowing splinters that slow down and stay as embers in the cloud. */
		private void debris(GuiGraphicsExtractor graphics) {
			float since = clock.since(NOVA, t);
			float visible = part <= REVEAL ? 1.0F : clock.revealVisibility(t);
			for (int i = 0; i < 300; i++) {
				double angle = Math.PI * 2.0 * Shapes.hash(i * 6 + 1200);
				float force = 24.0F + 250.0F * Shapes.hash(i * 6 + 1201);
				float life = 1.2F + 2.6F * Shapes.hash(i * 6 + 1202);
				if (since >= life) {
					continue;
				}
				float now = force * (1.0F - (float) Math.exp(-2.1F * since));
				float before = force * (1.0F - (float) Math.exp(-2.1F * Math.max(0.0F, since - 0.05F)));
				float cos = (float) Math.cos(angle);
				float sin = (float) Math.sin(angle);
				float heat = since / life;
				float seen = visible * FxMath.clamp01((1.0F - heat) * 2.0F);
				trail(graphics, middleX + cos * before, middleY + sin * before, middleX + cos * now, middleY + sin * now, 0.5F + 0.6F * (1.0F - heat), seen,
						fire(0.1F + 0.8F * heat));
				Shapes.light(graphics, middleX + cos * now, middleY + sin * now, 1.7F * (1.0F - 0.6F * heat), FxMath.argb(0.8F * seen, fire(0.15F + 0.7F * heat)));
			}
			float ring = FxMath.clamp01(since / 1.0F);
			if (ring < 1.0F) {
				Shapes.ring(graphics, middleX, middleY, 8.0F + 300.0F * FxMath.easeOutCubic(ring), 1.0F + 5.0F * ring, FxMath.argb(0.55F * (1.0F - ring), 0xFFDDB0));
			}
			// Ash that rises for as long as the phoenix stays.
			for (int i = 0; i < 80; i++) {
				float h = Shapes.hash(i * 4 + 3000);
				float rise = (since * (0.05F + 0.10F * h) + Shapes.hash(i * 4 + 3001)) % 1.0F;
				float x = W * Shapes.hash(i * 4 + 3002) + 5.0F * (float) Math.sin(t * 1.1F + i);
				float seen = visible * FxMath.clamp01(since - 0.8F) * (float) Math.sin(Math.PI * rise);
				ember(graphics, x, H * (1.05F - 1.1F * rise), 0.5F + 0.8F * h * h, 0.2F + 0.6F * h, seen);
			}
		}

		// ----- The phoenix that rises -----

		private float birdY() {
			float since = clock.since(REBIRTH, t);
			float up = ease(since / 1.3F);
			return MIDDLE_Y + 22.0F * (1.0F - up) - 38.0F * ease(clock.sinceReveal(t) / 0.8F) + 2.4F * (float) Math.sin(t * HOVER * Math.PI * 2.0) * ease(since - 1.6F);
		}

		private float risenSeen() {
			return (part <= REVEAL ? 1.0F : clock.revealVisibility(t)) * FxMath.clamp01((clock.since(REBIRTH, t) + 0.45F) / 0.5F);
		}

		private float risenSize() {
			float since = clock.since(REBIRTH, t);
			float open = FxMath.clamp01((since - UNFOLD) / UNFOLDING);
			return 70.0F + 60.0F * ease((since + 0.45F) / 1.1F) + 66.0F * FxMath.easeOutBack(open) - 46.0F * ease(clock.sinceReveal(t) / 0.8F);
		}

		/** The light and the dark behind it. Without the stage its fire is made of the baked flames. */
		private void fireAround(GuiGraphicsExtractor graphics) {
			float open = FxMath.clamp01((clock.since(REBIRTH, t) - UNFOLD) / UNFOLDING);
			float seen = risenSeen();
			float size = risenSize();
			float x = middleX;
			float y = birdY();
			// Dark smoke behind it as the fire cools: its feathers are the brightest thing in the picture.
			Shapes.shadow(graphics, x, y, size * 0.80F, size * 0.70F, 0.70F * seen * open);
			for (int i = 0; plain && i < 13; i++) {
				float fan = i / 6.0F - 1.0F;
				float angle = fan * 1.35F + 0.06F * (float) Math.sin(t * 1.3F + i);
				float tall = size * (0.52F - 0.16F * fan * fan) * (0.55F + 0.45F * open) * (0.92F + 0.08F * (float) Math.sin(t * 5.0F + i * 1.9F));
				float reach = size * 0.05F + tall * 0.44F;
				Paint.sprite(graphics, FLAME.loop(t * 1.4F + i * 0.37F), x + (float) Math.sin(angle) * reach, y + size * 0.05F - (float) Math.cos(angle) * reach, tall * 0.62F,
						tall, angle, FxMath.argb(0.62F * seen, 0xFF9A48), false);
			}
			Shapes.light(graphics, x, y, size * 0.85F, FxMath.argb(0.20F * seen, FIRE[4]));
		}

		private void risenBird(GuiGraphicsExtractor graphics) {
			float since = clock.since(REBIRTH, t);
			float open = FxMath.clamp01((since - UNFOLD) / UNFOLDING);
			float seen = risenSeen();
			float size = risenSize();
			float x = middleX;
			float half = size / 2.0F;
			float top = birdY() - half + size * 0.04F;
			int tint = FxMath.argb(seen, 0xFFFFFF);
			if (open < 1.0F) {
				Paint.sprite(graphics, RISING.at(Math.min(0.999F, open)), x - half, top, x + half, top + size, tint);
				float step = open * RISING.length();
				float next = step - (float) Math.floor(step);
				if (open > 0.0F && step + 1.0F < RISING.length()) {
					Paint.sprite(graphics, RISING.at((step + 1.0F) / RISING.length()), x - half, top, x + half, top + size, FxMath.argb(seen * next, 0xFFFFFF));
				}
			} else {
				beat(graphics, HOVERING, (since - UNFOLD - UNFOLDING) * HOVER, x - half, top, x + half, top + size, tint);
			}
		}

		/** First it is only a shape of light in the fire; later its wings throw off sparks. */
		private void wingSparks(GuiGraphicsExtractor graphics) {
			float since = clock.since(REBIRTH, t);
			float visible = part <= REVEAL ? 1.0F : clock.revealVisibility(t);
			float size = risenSize();
			float x = middleX;
			float y = birdY();
			float glare = 1.0F - ease((since - 0.1F) / 0.95F);
			Shapes.light(graphics, x, y, size * (0.25F + 0.35F * glare), FxMath.argb(0.9F * glare * visible, FIRE[0]));
			for (int i = 0; i < 220; i++) {
				float h = Shapes.hash(i * 5 + 5000);
				float own = 0.7F + 0.8F * Shapes.hash(i * 5 + 5001);
				float run = since - UNFOLD - 0.25F - i * 0.007F;
				if (run < 0.0F) {
					continue;
				}
				float age = run % (own + 0.9F);
				if (age > own) {
					continue;
				}
				float side = i % 2 == 0 ? 1.0F : -1.0F;
				float sx = x + side * size * (0.10F + 0.36F * h + 0.10F * age);
				float sy = y - size * (0.30F * h - 0.02F) + 26.0F * age * age + 6.0F * age;
				ember(graphics, sx, sy, 0.4F + 0.6F * Shapes.hash(i * 5 + 5002), 0.1F + 0.7F * age / own, visible * (1.0F - age / own));
			}
		}

		// ----- The pet -----

		@Override
		public List<CinemaStage.Actor> actors() {
			if (part == FLIGHT) {
				return List.of(CinemaStage.Actor.plain(graphics -> {
					on(graphics);
					flyingBird(graphics);
					star(graphics);
					off(graphics);
				}));
			}
			if (!isRisen()) {
				return List.of();
			}
			CinemaStage.Actor phoenix = CinemaStage.Actor.plain(graphics -> {
				on(graphics);
				risenBird(graphics);
				off(graphics);
			});
			if (part < REVEAL) {
				return List.of(phoenix);
			}
			return List.of(phoenix, CinemaStage.Actor.plain(graphics -> {
				on(graphics);
				graphics.pose().translate(0.0F, PET_LOWER);
				drop.draw(graphics);
				off(graphics);
			}));
		}

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			if (!plain) {
				return;
			}
			// The stage makes the flash and the bars; here they are drawn.
			on(graphics);
			if (part == NOVA && RngConfig.get().screenFlash) {
				Paint.fill(graphics, -200, 0, (int) W + 200, (int) H, FxMath.argb(0.85F * (1.0F - FxMath.clamp01(s / 0.4F)), 0xFFF3DC));
			}
			off(graphics);
			int bar = Math.round(SceneFrame.bar(grownBars()) * frame.scale);
			if (bar <= 0) {
				return;
			}
			Paint.fill(graphics, (int) area[0], (int) area[1], (int) area[2], Math.round(frame.top) + bar, 0xFF000000);
			Paint.fill(graphics, (int) area[0], Math.round(frame.top + H * frame.scale) - bar, (int) area[2], (int) area[3], 0xFF000000);
		}

		private void titles(GuiGraphicsExtractor graphics) {
			if (part >= REVEAL) {
				on(graphics);
				drop.titles(graphics);
				off(graphics);
			}
		}
	}
}
