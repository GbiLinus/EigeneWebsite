package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Plate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3d;

/**
 * A drop of the Inferno Demonlord as a film: the devil's dice.
 *
 * <ol>
 *   <li><b>Strike.</b> An altar of obsidian over a lake of lava, and silence. Two burning dice fall out of the sky.</li>
 *   <li><b>Roll.</b> They bounce over the floor in slow motion, and the first one lies.</li>
 *   <li><b>Edge.</b> The second one stands on its edge, between two numbers, and falls.</li>
 *   <li><b>Sum.</b> The better the numbers, the rarer the drop, see {@link InfernoThrow}. Then the dice crack.</li>
 *   <li><b>Reveal.</b> They burst, and the drop rises from the embers. After the devil's roll the whole arena burns.</li>
 *   <li><b>Outro.</b></li>
 * </ol>
 *
 * <p>Shot on painted sets, see {@link PlateShot} and {@code blender/inferno.py}; the dice, their fire and their splinters
 * are made of big pixels, see {@link InfernoDie} and {@link InfernoFire}. What happens when is written down in
 * {@link InfernoStory}. The sound is one piece and cut to the picture, so this film always runs at its own pace.
 */
final class InfernoAnimation implements HudAnimation {
	static final int REVEAL = 4;
	static final int OUTRO = 5;
	static final String[] PARTS = {"STRIKE", "ROLL", "EDGE", "SUM", "REVEAL", "OUTRO"};
	private static final double[] STARTS = {0.0, InfernoStory.STRIKE, InfernoStory.EDGE, InfernoStory.SLAP, InfernoStory.BURST, InfernoStory.LEAVE, InfernoStory.END};
	private static final float MIN_REVEAL = 2.2F;
	/** So long it takes to fade out when the player skips it. */
	private static final float SKIPPED = 0.45F;
	static final String MUSIC = "inferno_film";

	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;
	private static final float BARS = 11.0F;
	private static final int ACCENT = 0xFF8A3D;
	private static final int FIRELIGHT = 0xFF8438;

	/** The sets: the whole arena, the floor the dice roll over, close to the edge, and from above. */
	private static final String[] SETS = {"inferno_wide", "inferno_table", "inferno_edge", "inferno_top"};
	private static final String[] PLATES = {"inferno_wide", "inferno_wide_fire", "inferno_table", "inferno_table_fire", "inferno_edge", "inferno_edge_fire", "inferno_top",
			"inferno_top_fire"};
	/** How high the fires of the arena burn after the throw, for each tier. */
	private static final float[] BLAZE = {0.30F, 0.45F, 0.65F, 0.90F, 1.25F};

	// ----- The arena, in blocks; the same numbers as in blender/inferno.py -----

	/** The blocks that burn: on their pillars around the altar, and the ring in its floor; from the far ones to the near ones. */
	private static final float[][] BOWLS = {{4, -10}, {-4, -10}, {10, -4}, {-10, -4}, {10, 4}, {-10, 4}};
	private static final float BOWL_Y = 3.0F;
	private static final float[][] RING = ring();

	private final DropEvent event;
	private final int dropNumber;
	private final boolean preview;
	private boolean fullscreen;
	private final int level;
	private final boolean great;
	private final InfernoThrow numbers;
	private final InfernoStory.Die[] dice;
	private final InfernoDie[] bodies;
	/** When each die touches the floor, and how hard. */
	private final double[][] touches;
	private final InfernoStory.Gaze gaze;
	private final InfernoFire.Trail[] trails;
	private final InfernoFire.Scar[] scars = new InfernoFire.Scar[2];
	private final SceneClock clock = new SceneClock(PARTS, lengths(), REVEAL, MIN_REVEAL);
	private long askedNanos;
	private long startNanos = -1L;
	private float hurriedAt = Float.MAX_VALUE;
	private float skippedAt = Float.MAX_VALUE;
	private boolean revealed;
	private ItemStack fallback;
	private MusicClip music;

	/**
	 * @param preview true in the menu preview: no skip hint
	 */
	InfernoAnimation(DropEvent event, int dropNumber, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.INFERNO);
		this.level = Math.clamp(event.tier().level(), 1, 5);
		this.great = event.tier().atLeast(DropTier.PRAY_RNGESUS);
		this.numbers = InfernoThrow.roll(level, SceneTime.nanos() ^ ((long) dropNumber << 20) ^ event.itemName().hashCode());
		this.dice = new InfernoStory.Die[] {InfernoStory.first(numbers), InfernoStory.second(numbers)};
		this.bodies = new InfernoDie[] {new InfernoDie(InfernoDie.Body.CRIMSON, 3), new InfernoDie(InfernoDie.Body.OBSIDIAN, 8)};
		this.touches = new double[][] {dice[0].touches(), dice[1].touches()};
		this.gaze = new InfernoStory.Gaze(dice);
		this.trails = new InfernoFire.Trail[] {new InfernoFire.Trail(dice[0], 0), new InfernoFire.Trail(dice[1], 1)};
		for (int die = 0; die < 2; die++) {
			Vector3d at = dice[die].touch(0);
			scars[die] = new InfernoFire.Scar((float) at.x, (float) at.z, 700 + die * 900);
		}
	}

	static float[] lengths() {
		float[] lengths = new float[PARTS.length];
		for (int i = 0; i < lengths.length; i++) {
			lengths[i] = (float) (STARTS[i + 1] - STARTS[i]);
		}
		return lengths;
	}

	/** What the dice show. Used by the automated client test. */
	InfernoThrow numbers() {
		return numbers;
	}

	// ----- Running it -----

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.INFERNO;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		askedNanos = SceneTime.nanos();
		fallback = event.category().icon().copy();
		PlateShot.prepare(AnimationKind.INFERNO, PLATES);
		roll(minecraft);
	}

	/** The camera rolls once the sets are there. */
	private void roll(Minecraft minecraft) {
		if (startNanos >= 0L || !PlateShot.ready(askedNanos, PLATES)) {
			return;
		}
		startNanos = SceneTime.nanos();
		music = MusicClip.play(minecraft, MUSIC);
	}

	@Override
	public void tick(Minecraft minecraft) {
		roll(minecraft);
		if (startNanos < 0L) {
			return;
		}
		float t = time();
		if (!revealed && t >= clock.start(REVEAL) && skippedAt == Float.MAX_VALUE) {
			revealed = true;
			// The film's own sound has the burst in it. Without it: what the other scenes play.
			if (music == null && RngConfig.get().sounds) {
				SoundScheduler.playTotemReveal(minecraft);
			}
		}
		// A hurried film is over before its music.
		if (music != null && hurriedAt < Float.MAX_VALUE && clock.partAt(t) >= OUTRO) {
			music.fadeOut(20);
		}
	}

	@Override
	public void complete(Minecraft minecraft) {
		// The last note may fade away by itself.
		if (skippedAt == Float.MAX_VALUE) {
			music = null;
		}
	}

	@Override
	public void end(Minecraft minecraft) {
		if (music != null) {
			music.fadeOut();
			music = null;
		}
	}

	private boolean isDone(float t) {
		return clock.isDone(t) || t >= skippedAt + SKIPPED;
	}

	@Override
	public boolean isFinished() {
		return startNanos >= 0L && isDone(time());
	}

	@Override
	public void hurry() {
		float t = time();
		float before = clock.start(OUTRO);
		clock.hurry(t);
		if (clock.start(OUTRO) < before) {
			hurriedAt = Math.min(hurriedAt, t);
		}
	}

	@Override
	public boolean skip() {
		// It fades out where it is.
		skippedAt = Math.min(skippedAt, time());
		if (music != null) {
			music.fadeOut(Math.round(SKIPPED * 20.0F));
			music = null;
		}
		return true;
	}

	@Override
	public String phase() {
		if (startNanos < 0L) {
			return "";
		}
		float t = time();
		return isDone(t) ? "DONE" : clock.phaseAt(t);
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	/** How much of the film lies over the game: it comes out of the game and melts back into it. */
	private float cover(float t) {
		float in = FilmRig.smooth(t / 0.40F);
		float out = 1.0F - FilmRig.smooth((t - clock.start(OUTRO)) / (clock.length(OUTRO) - 0.03F));
		return in * out * (1.0F - FxMath.clamp01((t - skippedAt) / SKIPPED));
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || isDone(t)) {
			return;
		}
		// Asks for the skin of a head early, so it is there when the drop appears.
		ItemImages.cube(SceneReveal.imageName(event));
		Atlas.keepPlates(PLATES);
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen, 1.5F);
		FilmWindow window = FilmWindow.of(graphics, frame, cover(t), ACCENT);
		if (window.cover() <= 0.01F) {
			return;
		}
		PlateShot.show(graphics, window, preview, (on, plain) -> new Shot(font, on, t, plain), shown -> shown.titles(graphics, frame));
		if (!preview && skippedAt == Float.MAX_VALUE && clock.partAt(t) < OUTRO) {
			SceneReveal.skipHint(graphics, font, window.cover());
		}
	}

	// ----- What happens when -----

	/** The blocks of the burning ring: a circle as it is drawn in blocks. */
	private static float[][] ring() {
		java.util.List<float[]> cells = new java.util.ArrayList<>();
		for (int z = -4; z <= 4; z++) {
			for (int x = -4; x <= 4; x++) {
				double far = Math.sqrt(x * x + z * z);
				if (far > 2.75 && far < 3.25) {
					cells.add(new float[] {x * 2.0F, z * 2.0F});
				}
			}
		}
		return cells.toArray(float[][]::new);
	}

	/** Seconds since a moment; negative before it. */
	private static float since(float t, double moment) {
		return (float) (t - moment);
	}

	/** 1 at a moment, fading at this speed after it. */
	private static float flash(float t, double moment, float speed) {
		float since = since(t, moment);
		return since < 0.0F ? 0.0F : (float) Math.exp(-since * speed);
	}

	/** How high the fires of the arena burn: a flash with each strike, and after the throw as high as it was good. */
	private float burning(float t) {
		float fire = 0.50F * flash(t, InfernoStory.STRIKE, 3.2F) + 0.35F * flash(t, InfernoStory.STRIKE_SECOND, 3.2F);
		fire += BLAZE[level - 1] * FilmRig.smooth(since(t, InfernoStory.SLAP) / 0.18F) * (0.65F + 0.35F * FilmRig.smooth(since(t, InfernoStory.BURST) / 0.10F));
		fire += (0.25F * flash(t, InfernoStory.SLAP, 6.0F) + 0.45F * flash(t, InfernoStory.BURST, 4.0F)) * (0.5F + 0.5F * BLAZE[level - 1]);
		return fire * (0.93F + 0.07F * FilmRig.noise(t * 9.0F, 71));
	}

	/** How much the dice themselves burn. */
	private static float ablaze(float t) {
		float rest = FilmRig.smooth(since(t, InfernoStory.LIES - 0.5) / 0.9F);
		return FilmRig.lerp(1.0F, 0.62F, rest) + 0.38F * FilmRig.smooth(since(t, InfernoStory.CRACK) / 0.3F);
	}

	/** One moment of the film. */
	private final class Shot extends PlateShot {
		/** Which camera films it, and whether the dice have burst. */
		private final int set;
		private final boolean burst;
		private final boolean arena;
		private final float fire;
		private final InfernoStory.Pose[] poses = new InfernoStory.Pose[2];
		private final FilmDrop prize;
		/** The dice, the farther one first. */
		private final int[] order;

		Shot(Font font, SceneFrame frame, float t, boolean plain) {
			super(font, frame, t, plain);
			this.arena = t >= InfernoStory.ARENA;
			this.burst = t >= InfernoStory.BURST;
			this.set = t < InfernoStory.TABLE || arena ? 0 : t < InfernoStory.CLOSE ? 1 : t < InfernoStory.ABOVE ? 2 : 3;
			film(SETS[set]);
			this.fire = burning(t);
			for (int i = 0; i < 2; i++) {
				poses[i] = dice[i].at(Math.min(t, InfernoStory.BURST));
			}
			this.order = depth(0) <= depth(1) ? new int[] {0, 1} : new int[] {1, 0};
			light();
			this.prize = new FilmDrop(event, dropNumber, fallback, font, clock, t, great, 0.14F, 0xFFB45A, "INFERNO DEMONLORD  ·  " + numbers.sum(), 0xFFC9A0);
			cameraman();
		}

		private float depth(int die) {
			Vector3d at = poses[die].at();
			return camera.depth((float) at.x, (float) at.y, (float) at.z);
		}

		/** The cold light from high up, the glow of the lava behind and below, the fires, and what the dice throw on each other. */
		private void light() {
			float gain = plain ? 0.95F : 1.10F;
			camera.ambient = new float[] {0.25F * gain, 0.20F * gain, 0.30F * gain};
			List<Camera3D.Lamp> lamps = new ArrayList<>();
			lamps.add(new Camera3D.Lamp(-0.42F, 0.72F, 0.55F, true, 0xD6CCFF, 0.66F * gain));
			lamps.add(new Camera3D.Lamp(-0.46F, 0.66F, -0.59F, true, 0x8E96FF, 0.45F * gain));
			lamps.add(new Camera3D.Lamp(0.30F, 0.05F, -0.95F, true, 0xFF6A22, 0.55F * gain));
			lamps.add(new Camera3D.Lamp(0.96F, -0.05F, 0.28F, true, 0xFF6A22, 0.42F * gain));
			if (fire > 0.01F) {
				lamps.add(new Camera3D.Lamp(0.10F, 0.60F, -0.79F, true, FIRELIGHT, 0.55F * fire * gain));
				lamps.add(new Camera3D.Lamp(0.55F, 0.50F, 0.67F, true, FIRELIGHT, 0.40F * fire * gain));
			}
			if (!burst) {
				for (InfernoStory.Pose pose : poses) {
					lamps.add(new Camera3D.Lamp((float) pose.at().x, (float) pose.at().y, (float) pose.at().z, false, 0xFF7A2A, 2.6F * ablaze(t) * gain));
				}
			}
			camera.lamps = lamps.toArray(new Camera3D.Lamp[0]);
		}

		// ----- The camera -----

		/** Where the dice are on the picture: one, or the middle between both, without the jerks of their bounces. */
		private void look(float second, float[] out) {
			double[] at = new double[2];
			gaze.at(t, second, at);
			camera.project((float) at[0], 0.9F, (float) at[1], out);
		}

		private void cameraman() {
			float[] hand = FilmRig.handheld(t, 1.5F);
			float far = plate.zoom * plate.distance;
			float x = hand[0] * far;
			float y = hand[1] * far;
			float zoom;
			float trauma = 0.0F;
			if (arena) {
				float u = FilmRig.settle(since(t, InfernoStory.ARENA) / 1.1F);
				zoom = FilmRig.lerp(1.32F, 1.0F, u) + 0.012F * since(t, InfernoStory.ARENA);
				y += FilmRig.lerp(-16.0F, 0.0F, u);
				trauma = FilmRig.trauma(since(t, InfernoStory.BURST), 0.85F + 0.1F * BLAZE[level - 1], 0.8F);
			} else if (set == 0) {
				zoom = FilmRig.lerp(0.98F, 1.08F, FilmRig.smooth(t / 0.95F));
				y += FilmRig.lerp(6.0F, -2.0F, FilmRig.smooth(t / 0.9F));
			} else if (set == 1) {
				float u = FilmRig.smooth(since(t, InfernoStory.TABLE) / (float) (InfernoStory.CLOSE - InfernoStory.TABLE));
				zoom = FilmRig.lerp(1.16F, 1.34F, u);
				look(FilmRig.lerp(0.38F, 0.58F, u), p);
				x -= (p[0] - W / 2.0F) * zoom * 0.85F;
				y -= (p[1] - H / 2.0F) * zoom * 0.80F - 4.0F;
			} else if (set == 2) {
				float u = FilmRig.smooth(since(t, InfernoStory.CLOSE) / (float) (InfernoStory.SLAP - InfernoStory.CLOSE));
				zoom = FilmRig.lerp(0.95F, 1.08F, u);
				look(0.90F, p);
				x -= (p[0] - W / 2.0F) * zoom;
				y -= (p[1] - H / 2.0F) * zoom * 0.7F - 2.0F;
			} else {
				float u = FilmRig.settle(since(t, InfernoStory.ABOVE) / 0.35F);
				float crack = FilmRig.smooth(since(t, InfernoStory.CRACK) / (float) (InfernoStory.BURST - InfernoStory.CRACK));
				zoom = FilmRig.lerp(1.25F, 1.02F, u) + 0.10F * crack;
				look(0.5F, p);
				x -= (p[0] - W / 2.0F) * zoom;
				y -= (p[1] - H / 2.0F) * zoom + 12.0F;
				hand[2] += 0.05F * (1.0F - u) - 0.02F * crack;
				trauma = 0.42F * crack + FilmRig.trauma(since(t, InfernoStory.BURST), 0.9F, 0.8F);
			}
			// Only the strikes shake the camera. The small bounces give it a soft nudge: one tremor after the other looks as if the game stuttered.
			float nudge = nudge(InfernoStory.LIES, 2.2F);
			for (int die = 0; die < 2; die++) {
				trauma = Math.max(trauma, FilmRig.trauma(since(t, touches[die][0]), 0.95F, 0.45F));
				for (int i = 1; i < touches[die].length; i++) {
					nudge += nudge(touches[die][i], 3.4F - 0.8F * i);
				}
			}
			trauma = Math.max(trauma, FilmRig.trauma(since(t, InfernoStory.SLAP), 0.75F, 0.40F));
			float[] shake = FilmRig.shake(t, trauma);
			move(zoom, x + shake[0], y + shake[1] + nudge, hand[2] + shake[2] * 0.6F);
		}

		/** The camera gives way to a soft blow and swings back, {@code far} stage units at most. */
		private float nudge(double moment, float far) {
			float since = since(t, moment);
			return since <= 0.0F ? 0.0F : far * (float) (Math.exp(-since * 9.0) * Math.sin(since * 20.0));
		}

		private float bars() {
			return arena ? FilmRig.lerp(BARS, 9.0F, FilmRig.smooth(since(t, InfernoStory.ARENA) / 0.6F)) : BARS;
		}

		@Override
		public CinemaStage.Look look() {
			CinemaStage.Look look = new CinemaStage.Look();
			boolean flash = RngConfig.get().screenFlash;
			boolean rays = RngConfig.get().lightRays;
			look.violet = 0.75F;
			look.bars = SceneFrame.bar(bars()) * frame.scale;
			look.bloom = 0.34F;
			look.flare = 0.16F;
			look.flareWarm = 1.0F;
			if (arena) {
				float gone = clock.sinceReveal(t);
				// The arena steps back by getting darker. Out of focus its pixels would only look washed out.
				float back = FilmRig.smooth((gone - 0.15F) / 0.5F);
				look.blur = 0.16F * back;
				look.shaftX = frame.screenX(W / 2.0F);
				look.shaftY = frame.screenY(prize.y());
				look.shaftClear = 0.0F;
				look.shafts = rays ? 0.55F * FxMath.clamp01((gone - 0.1F) / 0.3F) * clock.revealVisibility(t) : 0.0F;
				look.flare = 0.30F;
				look.exposure = (flash ? 1.5F * (1.0F - FxMath.clamp01((gone - 0.08F) / 0.24F)) : 0.0F) - 0.45F * back;
				return look;
			}
			if (set == 0) {
				// Out of the gate.
				camera.project(0.0F, 2.6F, -38.0F, p);
				look.shaftX = screenX(p[0]);
				look.shaftY = screenY(p[1]);
				look.shaftSpot = 16.0F * grown * frame.scale;
				look.shafts = rays ? 0.22F : 0.0F;
			} else {
				look(set == 1 ? 0.4F : set == 2 ? 1.0F : 0.5F, p);
				look.shaftX = screenX(p[0]);
				look.shaftY = screenY(p[1]);
				look.shaftClear = 0.35F;
				look.shafts = rays ? 0.20F + 0.35F * FilmRig.smooth(since(t, InfernoStory.CRACK) / 0.4F) : 0.0F;
			}
			wave(look, InfernoStory.STRIKE, 0, 0.60F, 0.50F);
			wave(look, InfernoStory.STRIKE_SECOND, 1, 0.50F, 0.35F);
			float slap = since(t, InfernoStory.SLAP);
			if (slap >= 0.0F && slap < 0.35F) {
				look(1.0F, p);
				shock(look, p, slap / 0.35F, 0.40F);
				look.exposure = flash ? 0.30F * (1.0F - FxMath.clamp01(slap / 0.15F)) : 0.0F;
			}
			if (flash) {
				look.exposure += 1.3F * (float) Math.pow(FxMath.clamp01((since(t, InfernoStory.BURST) + 0.06F) / 0.16F), 2.0);
			}
			return look;
		}

		/** The pressure of a die that strikes, and the flash of it. */
		private void wave(CinemaStage.Look look, double moment, int die, float strength, float bright) {
			float since = since(t, moment);
			if (since < 0.0F || since >= 0.45F) {
				return;
			}
			Vector3d at = dice[die].touch(0);
			camera.project((float) at.x, 0.0F, (float) at.z, p);
			shock(look, p, since / 0.45F, strength);
			look.flare = 0.16F + 0.5F * (1.0F - since / 0.45F);
			look.exposure += RngConfig.get().screenFlash ? bright * (1.0F - FxMath.clamp01(since / 0.16F)) : 0.0F;
		}

		private void shock(CinemaStage.Look look, float[] at, float u, float strength) {
			look.shockX = screenX(at[0]);
			look.shockY = screenY(at[1]);
			look.shockRadius = (8.0F + 190.0F * FxMath.easeOutCubic(u)) * frame.scale;
			look.shock = strength * (1.0F - u);
		}

		// ----- The set -----

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			onStage(graphics);
			frame.fill(graphics, 0xFF14060A);
			off(graphics);
			on(graphics);
			if (plate.ready()) {
				plate.draw(graphics, 0xFFFFFFFF);
			} else {
				Paint.fillGradient(graphics, -20, -12, 340, 90, 0xFF1C1030, 0xFF6A1E10);
				Paint.fillGradient(graphics, -20, 90, 340, 192, 0xFF2A1830, 0xFF120A18);
			}
			// The light of the fires is a picture of its own.
			Plate lit = Atlas.plate(SETS[set] + "_fire");
			if (fire > 0.01F && lit.ready()) {
				lit.light(graphics, FxMath.argb(Math.min(1.0F, 0.78F * fire), FIRELIGHT));
			}
			if (arena) {
				fires(graphics, true);
				pieces(graphics);
				fires(graphics, false);
			}
			off(graphics);
		}

		/**
		 * The fires of the arena: in the bowls around it, and for a good throw out of the ring in the floor.
		 *
		 * @param back those behind the dice, or the ones before them
		 */
		private void fires(GuiGraphicsExtractor graphics, boolean back) {
			float high = Math.min(1.35F, fire);
			if (back) {
				for (int i = 0; i < BOWLS.length; i++) {
					flame(graphics, BOWLS[i][0], BOWL_Y, BOWLS[i][1], 1.25F, high, i, 0xFFFFFF);
				}
			}
			if (level < 4 || t < InfernoStory.SLAP) {
				return;
			}
			// It burns down to a red glow before the name of the drop is written over it.
			float sunk = FilmRig.smooth((clock.sinceReveal(t) - 0.25F) / 0.6F);
			float up = FilmRig.smooth(since(t, level == 5 ? InfernoStory.SLAP : InfernoStory.BURST) / 0.25F) * (1.0F - 0.5F * sunk);
			int color = FxMath.mix(0xFFFFFF, 0xFF7038, sunk);
			for (int i = 0; i < RING.length; i++) {
				if (camera.depth(RING[i][0], 0.0F, RING[i][1]) < 0.0F == back) {
					float tall = (level == 5 ? 1.15F : 0.60F) * up * (0.75F + 0.35F * Shapes.hash(i + 40)) * (0.8F + 0.3F * FilmRig.noise(t * 2.2F, 300 + i));
					flame(graphics, RING[i][0], 0.0F, RING[i][1], 1.0F, tall * Math.min(1.1F, fire), i + 9, color);
				}
			}
		}

		private void flame(GuiGraphicsExtractor graphics, float x, float y, float z, float big, float high, int i, int color) {
			camera.project(x, y, z, p);
			float unit = camera.zoom * p[2];
			float px = p[0];
			float py = p[1];
			Shapes.light(graphics, px, py - 1.0F * unit * high, 2.6F * unit * big, FxMath.argb(0.30F * Math.min(1.0F, high), FIRELIGHT));
			InfernoFire.flame(graphics, px, py, unit * InfernoDie.PIXEL * big, high, t + i * 0.37F, FxMath.argb(FxMath.clamp01(high * 5.0F), color));
		}

		private void pieces(GuiGraphicsExtractor graphics) {
			float since = since(t, InfernoStory.BURST);
			for (int die : order) {
				bodies[die].burst(graphics, camera, poses[die], since, 0.9F + 0.35F * BLAZE[level - 1], 1.0F);
			}
		}

		@Override
		public void shine(GuiGraphicsExtractor graphics) {
			frame.push(graphics);
			if (arena) {
				prize.shine(graphics);
				frame.pop(graphics);
				return;
			}
			graphics.pose().translate(W / 2.0F + moveX, H / 2.0F + moveY);
			graphics.pose().rotate(super.turned);
			graphics.pose().scale(grown, grown);
			graphics.pose().translate(-W / 2.0F, -H / 2.0F);
			for (int die : order) {
				Vector3d at = poses[die].at();
				camera.project((float) at.x, (float) at.y, (float) at.z, p);
				float unit = camera.zoom * p[2];
				float hot = ablaze(t);
				Shapes.light(graphics, p[0], p[1], 2.6F * unit, FxMath.argb(0.55F * hot, 0xFF6A1E));
				Shapes.light(graphics, p[0], p[1], 1.3F * unit, FxMath.argb(0.50F * hot, 0xFFC070));
			}
			frame.pop(graphics);
		}

		// ----- On the floor -----

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			if (arena) {
				onStage(graphics);
				prize.behind(graphics, plain);
				off(graphics);
				return;
			}
			on(graphics);
			if (set > 0) {
				for (int die = 0; die < 2; die++) {
					scars[die].draw(graphics, camera, since(t, die == 0 ? InfernoStory.STRIKE : InfernoStory.STRIKE_SECOND));
				}
			}
			for (int die : order) {
				ground(graphics, die);
			}
			off(graphics);
		}

		/** What a die does to the floor below it: its light, its shadow and its picture in the polish. */
		private void ground(GuiGraphicsExtractor graphics, int die) {
			Vector3d at = poses[die].at();
			float x = (float) at.x;
			float y = (float) at.y;
			float z = (float) at.z;
			float near = FxMath.clamp01(1.0F - (y - 1.0F) / 7.0F);
			if (near <= 0.0F) {
				return;
			}
			camera.project(x, 0.0F, z, p);
			float unit = camera.zoom * p[2];
			float flat = (float) Math.sin(camera.pitch);
			float hot = ablaze(t);
			graphics.pose().pushMatrix();
			graphics.pose().translate(p[0], p[1]);
			graphics.pose().scale(1.0F, Math.max(0.2F, flat));
			Shapes.light(graphics, 0.0F, 0.0F, 4.6F * unit, FxMath.argb(0.42F * near * near * hot, 0xFF6A22));
			graphics.pose().popMatrix();
			if (burst) {
				return;
			}
			InfernoDie.Look look = look(die);
			look.mirrored = true;
			look.alpha = 0.30F * near;
			bodies[die].draw(graphics, camera, poses[die], look);
			float wide = 1.0F + 0.25F * (y - 1.0F);
			shadow(graphics, x + 0.25F * (y - 0.5F), 0.0F, z - 0.1F, 1.15F * wide, 1.15F * wide, 0.72F * near * near);
		}

		private InfernoDie.Look look(int die) {
			InfernoDie.Look look = new InfernoDie.Look();
			look.time = t;
			float crack = since(t, InfernoStory.CRACK) / (float) (InfernoStory.BURST - InfernoStory.CRACK);
			double lies = die == 0 ? InfernoStory.LIES : InfernoStory.SLAP;
			// What lies glows once; with the sum both glow up.
			look.heat = 0.85F + 0.15F * (float) Math.sin(t * 5.0F + die) + 0.5F * FxMath.clamp01(crack);
			look.top = 0.9F * flash(t, lies, 3.0F) + 0.9F * flash(t, InfernoStory.SLAP + 0.12, 2.5F);
			look.cracked = crack <= 0.0F ? 0.0F : FxMath.clamp01(crack) * 1.05F;
			return look;
		}

		// ----- The dice -----

		@Override
		public List<CinemaStage.Actor> actors() {
			if (arena) {
				// An actor and not a part of the front, so it stands before the beams of its own light.
				return List.of(CinemaStage.Actor.plain(graphics -> {
					onStage(graphics);
					prize.draw(graphics);
					off(graphics);
				}));
			}
			return List.of(CinemaStage.Actor.plain(graphics -> {
				on(graphics);
				if (burst) {
					pieces(graphics);
				} else {
					blows(graphics, false);
					for (int die : order) {
						die(graphics, die);
					}
				}
				off(graphics);
			}));
		}

		/** What the dice throw up from the floor: before them, or behind them. */
		private void blows(GuiGraphicsExtractor graphics, boolean before) {
			if (!RngConfig.get().confetti) {
				return;
			}
			double now = InfernoStory.world(t);
			for (int die = 0; die < 2; die++) {
				for (int i = 0; i < touches[die].length; i++) {
					Vector3d at = dice[die].touch(i);
					float age = (float) (now - InfernoStory.world(touches[die][i]));
					InfernoFire.blow(graphics, camera, (float) at.x, (float) at.z, 0.5F, age, i == 0 ? 1.0F : 0.55F - 0.10F * i, 11 + die * 7 + i, i == 0 ? 74 : 26, before);
				}
				Vector3d at = poses[die].at();
				double lies = die == 0 ? InfernoStory.LIES : InfernoStory.SLAP;
				InfernoFire.blow(graphics, camera, (float) at.x, (float) at.z, 1.35F, since(t, lies), die == 0 ? 0.35F : 0.55F, 51 + die, die == 0 ? 24 : 64, before);
			}
		}

		private void die(GuiGraphicsExtractor graphics, int die) {
			Vector3d at = poses[die].at();
			camera.project((float) at.x, (float) at.y, (float) at.z, p);
			float unit = camera.zoom * p[2];
			float hot = ablaze(t);
			Shapes.light(graphics, p[0], p[1] - 0.3F * unit, 3.1F * unit, FxMath.argb(0.34F * hot, FIRELIGHT));
			List<InfernoFire.Square> squares = trails[die].at(camera, poses[die], t, hot);
			InfernoFire.mantle(graphics, camera, dice[die], t, die, hot);
			InfernoFire.squares(graphics, squares, false);
			bodies[die].draw(graphics, camera, poses[die], look(die));
			InfernoFire.squares(graphics, squares, true);
		}

		// ----- In front of them -----

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			if (arena) {
				onStage(graphics);
				InfernoFire.embers(graphics, frame, t, 40 + 16 * level, 0.9F * clock.revealVisibility(t));
				off(graphics);
				return;
			}
			on(graphics);
			blows(graphics, true);
			off(graphics);
			onStage(graphics);
			InfernoFire.embers(graphics, frame, t, set == 0 ? 26 : 34, set == 0 ? 0.6F : 0.8F);
			off(graphics);
		}

		// ----- The titles, sharp over the film -----

		void titles(GuiGraphicsExtractor graphics, SceneFrame on) {
			on.push(graphics);
			on.clip(graphics);
			bars(graphics, on, bars());
			if (arena) {
				// The fire behind them is as bright as the letters.
				Shapes.shadow(graphics, W / 2.0F, 132.0F, 134.0F, 44.0F, FxMath.argb(0.66F * FilmRig.smooth((clock.sinceReveal(t) - 0.5F) / 0.5F) * clock.revealVisibility(t), 0x260608));
				prize.titles(graphics);
			} else {
				float out = 1.0F - FxMath.clamp01(since(t, InfernoStory.BURST) / 0.05F);
				SceneReveal.fitted(graphics, font, Component.translatable("rngdropfx.inferno.rule").getString(), W / 2.0F, H - 8.5F, 0.68F,
						FxMath.argb(FxMath.clamp01((t - 0.25F) / 0.3F) * (1.0F - FxMath.clamp01(since(t, InfernoStory.SLAP) / 0.12F)), 0xF2E6E0), true);
				if (set == 2) {
					// What lies, and what is still open.
					float seen = FxMath.clamp01(since(t, InfernoStory.CLOSE + 0.12) / 0.15F);
					float breath = 1.0F + 0.05F * (float) Math.sin(t * 9.0F);
					word(graphics, numbers.first + " + ?", 46.0F, 126.0F, 2.1F * breath, 0xFFD070, seen);
				} else if (set == 3) {
					float since = since(t, InfernoStory.SLAP + 0.06);
					word(graphics, numbers.first + " + " + numbers.second, W / 2.0F, 14.0F, 1.5F, 0xFFD070, out * FxMath.clamp01((since - 0.12F) / 0.1F));
					String sum = numbers.devil() ? Component.translatable("rngdropfx.inferno.devil").getString() : numbers.sum() + "!";
					slam(graphics, sum, since - 0.10F, numbers.devil() ? 150.0F : 140.0F, numbers.devil() ? 2.4F : 3.5F, event.tier().color(), out);
				}
			}
			on.unclip(graphics);
			on.pop(graphics);
		}

		private void word(GuiGraphicsExtractor graphics, String text, float middle, float top, float scale, int color, float seen) {
			float width = DropAnimation.textWidth(font, text, true);
			letters(graphics, text, middle - width * scale / 2.0F, top, scale, color, seen);
		}

		/** Text over a shadow as dark and warm as the arena: the one Minecraft gives to golden letters is olive. */
		private void letters(GuiGraphicsExtractor graphics, String text, float x, float y, float scale, int color, float seen) {
			DropAnimation.drawChars(graphics, font, text, x + scale, y + scale, scale, true, seen * seen, 0.0F, t, (i, center) -> 0x34100C, false);
			DropAnimation.drawChars(graphics, font, text, x, y, scale, true, seen, 0.0F, t, (i, center) -> color, false);
		}

		/** A word slammed over the picture; red and blue slip apart as it hits, then they fall into place. */
		private void slam(GuiGraphicsExtractor graphics, String text, float since, float top, float scale, int color, float seen) {
			if (since < 0.0F) {
				return;
			}
			float hit = 1.0F - FxMath.clamp01(since / 0.10F);
			float width = DropAnimation.textWidth(font, text, true);
			float pop = Math.min(scale, 290.0F / Math.max(1.0F, width)) * (1.0F + 0.6F * hit * hit + 0.05F * since);
			float[] shake = FilmRig.shake(t, FilmRig.trauma(since, 0.6F, 0.3F));
			float x = W / 2.0F - width * pop / 2.0F + shake[0];
			float y = top + shake[1];
			Shapes.shadow(graphics, W / 2.0F, y + 4.5F * pop, width * pop * 0.75F + 12.0F, 11.0F * pop, FxMath.argb(0.55F * seen, 0x0C0410));
			float slip = 4.5F * (float) Math.exp(-since * 12.0F);
			if (slip > 0.15F) {
				DropAnimation.drawChars(graphics, font, text, x - slip, y, pop, true, 0.55F * seen, 0.0F, t, (i, center) -> 0xFF2A3C, false);
				DropAnimation.drawChars(graphics, font, text, x + slip, y, pop, true, 0.55F * seen, 0.0F, t, (i, center) -> 0x5A6CFF, false);
			}
			letters(graphics, text, x, y, pop, FxMath.mix(0xFFFFFF, color, FxMath.clamp01(since * 5.0F)), seen);
		}
	}
}
