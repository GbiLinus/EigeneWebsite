package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SceneDrops;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.Dyes;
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
 *   <li><b>Strike.</b> An altar of obsidian over a lake of lava, and silence. A burning die falls out of the sky.</li>
 *   <li><b>Roll.</b> It bounces over the floor in slow motion.</li>
 *   <li><b>Edge.</b> It stands on its edge, between two numbers, and falls. From one to five that was it.</li>
 *   <li><b>Ask.</b> After a six: does another one come? Not always.</li>
 *   <li><b>Again, tip.</b> If it does, it strikes, rolls and stands on its edge like the first one.</li>
 *   <li><b>Third.</b> Only for a dye: every die shows a seven, and a third one falls.</li>
 *   <li><b>Sum.</b> The higher, the rarer the drop, see {@link InfernoThrow}. Then the dice crack.</li>
 *   <li><b>Reveal.</b> They burst, and the drop rises from the embers. After the devil's roll the whole arena burns.</li>
 *   <li><b>Outro.</b></li>
 * </ol>
 *
 * <p>Shot on painted sets, see {@link PlateShot} and {@code blender/inferno.py}; the dice, their fire and their splinters
 * are made of big pixels, see {@link InfernoDie} and {@link InfernoFire}. What happens when is written down in
 * {@link InfernoStory}. The sound is one piece and cut to the picture, so this film always runs at its own pace.
 */
final class InfernoAnimation implements HudAnimation {
	private static final float MIN_REVEAL = 2.2F;
	/** So long it takes to fade out when the player skips it. */
	private static final float SKIPPED = 0.45F;

	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;
	private static final float BARS = 11.0F;
	private static final int ACCENT = 0xFF8A3D;
	private static final int FIRELIGHT = 0xFF8438;
	private static final int GOLD = 0xFFD070;
	private static final int DEVIL = 0xFF4A34;
	/** The middle of the sevens: on the left, where no die lies. */
	private static final float SEVENS = 84.0F;
	/** Our seven: where each of its rows begins. */
	private static final int[] SEVEN = {0, 4, 4, 3, 2, 2, 2};

	/** The sets, one for each camera of {@link InfernoStory}. */
	static final String[] SETS = {"inferno_wide", "inferno_table", "inferno_first", "inferno_edge", "inferno_top"};
	private static final InfernoDie.Body[] BODIES = {InfernoDie.Body.CRIMSON, InfernoDie.Body.OBSIDIAN, InfernoDie.Body.BONE};

	// ----- The arena, in blocks; the same numbers as in blender/inferno.py -----

	/** The blocks that burn: on their pillars around the altar, and the ring in its floor; from the far ones to the near ones. */
	private static final float[][] BOWLS = {{4, -10}, {-4, -10}, {10, -4}, {-10, -4}, {10, 4}, {-10, 4}};
	private static final float BOWL_Y = 3.0F;
	private static final float[][] RING = ring();

	private final DropEvent event;
	private final int dropNumber;
	private final boolean preview;
	private boolean fullscreen;
	private final boolean great;
	private final InfernoThrow numbers;
	private final InfernoStory.Course course;
	private final InfernoStory.Die[] dice;
	private final InfernoDie[] bodies;
	/** When each die touches the floor, and how hard. */
	private final double[][] touches;
	private final InfernoStory.Gaze gaze;
	private final InfernoFire.Trail[] trails;
	private final InfernoFire.Scar[] scars;
	/** How high the fires of the arena burn after the throw: the better it was, the higher. */
	private final float blaze;
	/** The sets this throw needs, each with the picture of its fires. */
	private final String[] plates;
	private final SceneClock clock;
	private final int reveal;
	private final int outro;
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
		this.great = event.tier().atLeast(DropTier.PRAY_RNGESUS);
		SceneDrops.Drop known = SceneDrops.find(AnimationKind.INFERNO, event);
		this.numbers = InfernoThrow.of(known == null ? null : known.key(), event.tier().level(), Dyes.find(event.itemName()) != null,
				SceneTime.nanos() ^ ((long) dropNumber << 20) ^ event.itemName().hashCode());
		this.course = InfernoStory.Course.of(numbers);
		this.blaze = 0.30F + 0.95F * numbers.worth();
		this.dice = InfernoStory.dice(numbers);
		this.gaze = new InfernoStory.Gaze(course, dice);
		this.bodies = new InfernoDie[dice.length];
		this.touches = new double[dice.length][];
		this.trails = new InfernoFire.Trail[dice.length];
		this.scars = new InfernoFire.Scar[dice.length];
		for (int die = 0; die < dice.length; die++) {
			bodies[die] = new InfernoDie(BODIES[die], 3 + die * 5);
			touches[die] = dice[die].touches();
			trails[die] = new InfernoFire.Trail(dice[die], die, course.end);
			Vector3d at = dice[die].touch(0);
			scars[die] = new InfernoFire.Scar((float) at.x, (float) at.z, 700 + die * 900);
		}
		List<String> sets = new ArrayList<>();
		for (int camera = 0; camera < SETS.length; camera++) {
			if (camera != InfernoStory.SECOND || dice.length > 1) {
				sets.add(SETS[camera]);
				sets.add(SETS[camera] + "_fire");
			}
		}
		this.plates = sets.toArray(String[]::new);
		this.clock = clock(course);
		this.reveal = clock.indexOf("REVEAL");
		this.outro = clock.indexOf("OUTRO");
	}

	/** The parts of a film. */
	static SceneClock clock(InfernoStory.Course course) {
		List<String> names = new ArrayList<>(List.of("STRIKE", "ROLL", "EDGE"));
		List<Double> starts = new ArrayList<>(List.of(0.0, InfernoStory.STRIKE, InfernoStory.EDGE));
		if (course != InfernoStory.Course.LOW) {
			names.add("ASK");
			starts.add(InfernoStory.FALL);
		}
		if (course.dice() > 1) {
			names.addAll(List.of("AGAIN", "TIP"));
			starts.addAll(List.of(course.call(), course.stands[1]));
		}
		if (course.dice() > 2) {
			names.add("THIRD");
			starts.add(course.falls[1]);
		}
		names.addAll(List.of("SUM", "REVEAL", "OUTRO"));
		starts.addAll(List.of(course == InfernoStory.Course.SIX ? course.number : course.lies(), course.burst, course.leave, course.end));
		float[] lengths = new float[names.size()];
		for (int i = 0; i < lengths.length; i++) {
			lengths[i] = (float) (starts.get(i + 1) - starts.get(i));
		}
		return new SceneClock(names.toArray(String[]::new), lengths, names.indexOf("REVEAL"), MIN_REVEAL);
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
		PlateShot.prepare(AnimationKind.INFERNO, plates);
		roll(minecraft);
	}

	/** The camera rolls once the sets are there. */
	private void roll(Minecraft minecraft) {
		if (startNanos >= 0L || !PlateShot.ready(askedNanos, plates)) {
			return;
		}
		startNanos = SceneTime.nanos();
		music = MusicClip.play(minecraft, course.sound);
	}

	@Override
	public void tick(Minecraft minecraft) {
		roll(minecraft);
		if (startNanos < 0L) {
			return;
		}
		float t = time();
		if (!revealed && t >= clock.start(reveal) && skippedAt == Float.MAX_VALUE) {
			revealed = true;
			// The film's own sound has the burst in it. Without it: what the other scenes play.
			if (music == null && RngConfig.get().sounds) {
				SoundScheduler.playTotemReveal(minecraft);
			}
		}
		// A hurried film is over before its music.
		if (music != null && hurriedAt < Float.MAX_VALUE && clock.partAt(t) >= outro) {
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
		float before = clock.start(outro);
		clock.hurry(t);
		if (clock.start(outro) < before) {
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
		float out = 1.0F - FilmRig.smooth((t - clock.start(outro)) / (clock.length(outro) - 0.03F));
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
		Atlas.keepPlates(plates);
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen, 1.5F);
		FilmWindow window = FilmWindow.of(graphics, frame, cover(t), ACCENT);
		if (window.cover() <= 0.01F) {
			return;
		}
		PlateShot.show(graphics, window, preview, (on, plain) -> new Shot(font, on, t, plain), shown -> shown.titles(graphics, frame));
		if (!preview && skippedAt == Float.MAX_VALUE && clock.partAt(t) < outro) {
			SceneReveal.skipHint(graphics, font, window.cover());
		}
	}

	// ----- What happens when -----

	/** The blocks of the burning ring: a circle as it is drawn in blocks. */
	private static float[][] ring() {
		List<float[]> cells = new ArrayList<>();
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

	/** How high the fires of the arena burn: a flash with each strike, lower while everything waits, and after the throw as high as it was good. */
	private float burning(float t) {
		float fire = 0.0F;
		float held = 0.0F;
		for (int die = 0; die < dice.length; die++) {
			fire += (die == 0 ? 0.50F : 0.60F) * flash(t, course.strikes[die], 3.2F) + 0.15F * flash(t, course.falls[die], 6.0F);
			boolean last = die == dice.length - 1;
			held = FilmRig.lerp(held, last ? blaze : 0.45F + 0.25F * die, FilmRig.smooth(since(t, course.falls[die]) / 0.18F));
		}
		if (course != InfernoStory.Course.LOW) {
			// The arena holds its breath, until the number is clear or the next die strikes.
			double until = dice.length > 1 ? course.strikes[1] : course.number;
			held *= 1.0F - 0.75F * FilmRig.smooth(since(t, InfernoStory.ASK) / 0.35F) * (1.0F - FilmRig.smooth(since(t, until) / 0.12F));
		}
		if (numbers.devil()) {
			fire += 0.7F * flash(t, InfernoStory.ASK, 4.0F);
		}
		fire += held * (0.65F + 0.35F * FilmRig.smooth(since(t, course.burst) / 0.10F));
		fire += (0.10F * flash(t, course.lies(), 6.0F) + 0.45F * flash(t, course.burst, 4.0F)) * (0.5F + 0.5F * blaze);
		return fire * (0.93F + 0.07F * FilmRig.noise(t * 9.0F, 71));
	}

	/** How much a die itself burns. */
	private float ablaze(int die, float t) {
		float rest = FilmRig.smooth(since(t, course.falls[die] - 0.5) / 0.9F);
		return FilmRig.lerp(1.0F, 0.62F, rest) + 0.38F * FilmRig.smooth(since(t, course.crack) / 0.3F);
	}

	/** Whether a die of the devil already shows its seven: the first one pretends to be a six. */
	private boolean seven(int die, float t) {
		return numbers.devil() && (die > 0 || t >= InfernoStory.ASK);
	}

	/** One moment of the film. */
	private final class Shot extends PlateShot {
		/** Which camera films it, since when, and whether the dice have burst. */
		private final int set;
		private final float rolling;
		private final boolean burst;
		private final boolean arena;
		private final float fire;
		private final InfernoStory.Pose[] poses;
		private final FilmDrop prize;
		/** The dice that can be seen, the farthest one first. */
		private final int[] order;
		private final double[] place = new double[2];

		Shot(Font font, SceneFrame frame, float t, boolean plain) {
			super(font, frame, t, plain);
			this.arena = t >= course.arena();
			this.burst = t >= course.burst;
			this.set = course.camera(t);
			this.rolling = since(t, course.cut(t));
			film(SETS[set]);
			this.fire = burning(t);
			this.poses = new InfernoStory.Pose[dice.length];
			for (int die = 0; die < dice.length; die++) {
				poses[die] = dice[die].at(Math.min(t, course.burst));
			}
			this.order = IntStream.range(0, dice.length).filter(this::visible).boxed().sorted(Comparator.comparingDouble(this::depth)).mapToInt(Integer::intValue).toArray();
			light();
			this.prize = new FilmDrop(event, dropNumber, fallback, font, clock, t, great, 0.14F, 0xFFB45A, "INFERNO DEMONLORD  ·  " + numbers.words(), 0xFFC9A0);
			cameraman();
		}

		/** A die that is still up in the sky behind the camera is not in the picture. */
		private boolean visible(int die) {
			return t >= course.seen(die) && depth(die) < camera.distance * 0.72F;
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
				for (int die : order) {
					Vector3d at = poses[die].at();
					lamps.add(new Camera3D.Lamp((float) at.x, (float) at.y, (float) at.z, false, 0xFF7A2A, 2.6F * ablaze(die, t) * gain));
				}
			}
			camera.lamps = lamps.toArray(new Camera3D.Lamp[0]);
		}

		// ----- The camera -----

		/**
		 * Where a place between the dice is on the picture, without the jerks of their bounces.
		 *
		 * @param second how far from the first die to the second one
		 * @param third  how far from there to the third one
		 */
		private void look(float second, float third, float[] out) {
			gaze.at(t, 0, place);
			double x = place[0];
			double z = place[1];
			if (second > 0.0F && dice.length > 1) {
				gaze.at(t, 1, place);
				x += (place[0] - x) * second;
				z += (place[1] - z) * second;
			}
			if (third > 0.0F && dice.length > 2) {
				gaze.at(t, 2, place);
				x += (place[0] - x) * third;
				z += (place[1] - z) * third;
			}
			camera.project((float) x, 0.9F, (float) z, out);
		}

		/** What this camera looks at. */
		private void look(float[] out) {
			boolean first = t < course.call();
			switch (set) {
				case InfernoStory.FIRST -> look(0.0F, 0.0F, out);
				case InfernoStory.SECOND -> look(0.90F, 0.0F, out);
				case InfernoStory.TABLE -> look(first ? 0.0F : 0.72F, 0.0F, out);
				default -> look(first ? 0.0F : 0.5F, dice.length > 2 ? 0.34F * FilmRig.smooth(since(t, course.strikes[2] - 0.35) / 0.45F) : 0.0F, out);
			}
		}

		private void cameraman() {
			float[] hand = FilmRig.handheld(t, 1.5F);
			float far = plate.zoom * plate.distance;
			float x = hand[0] * far;
			float y = hand[1] * far;
			float zoom;
			float trauma = 0.0F;
			boolean first = t < course.call();
			int die = first ? 0 : 1;
			if (arena) {
				float u = FilmRig.settle(rolling / 1.1F);
				zoom = FilmRig.lerp(1.32F, 1.0F, u) + 0.012F * rolling;
				y += FilmRig.lerp(-16.0F, 0.0F, u);
				trauma = FilmRig.trauma(since(t, course.burst), 0.85F + 0.1F * blaze, 0.8F);
			} else if (set == InfernoStory.WIDE) {
				zoom = FilmRig.lerp(0.98F, 1.08F, FilmRig.smooth(rolling / 0.95F)) + (first ? 0.0F : 0.10F);
				y += FilmRig.lerp(6.0F, -2.0F, FilmRig.smooth(rolling / 0.9F));
			} else if (set == InfernoStory.TABLE) {
				float u = FilmRig.smooth(rolling / (float) (course.stands[die] - course.strikes[die]));
				zoom = FilmRig.lerp(1.16F, 1.34F, u);
				look(p);
				x -= (p[0] - W / 2.0F) * zoom * 0.85F;
				y -= (p[1] - H / 2.0F) * zoom * 0.80F - 4.0F;
			} else if (set != InfernoStory.TOP) {
				float u = FilmRig.smooth(rolling / (float) (course.falls[die] - course.stands[die]));
				zoom = FilmRig.lerp(0.95F, 1.08F, u);
				look(p);
				x -= (p[0] - W / 2.0F) * zoom;
				y -= (p[1] - H / 2.0F) * zoom * 0.7F - 2.0F;
			} else {
				float u = FilmRig.settle(rolling / 0.35F);
				float crack = FilmRig.smooth(since(t, course.crack) / (float) (course.burst - course.crack));
				// The more dice, the more there is to see.
				float wide = first ? 1.58F : FilmRig.lerp(1.02F, 0.90F, dice.length > 2 ? FilmRig.smooth(since(t, course.strikes[2] - 0.35) / 0.45F) : 0.0F);
				zoom = FilmRig.lerp(wide + 0.23F, wide, u) + 0.10F * crack;
				if (first && course != InfernoStory.Course.LOW) {
					zoom += 0.10F * FilmRig.smooth(since(t, InfernoStory.ASK) / 1.1F);
				}
				look(p);
				x -= (p[0] - W / 2.0F) * zoom;
				y -= (p[1] - H / 2.0F) * zoom + 12.0F;
				hand[2] += 0.05F * (1.0F - u) - 0.02F * crack;
				trauma = 0.42F * crack + FilmRig.trauma(since(t, course.burst), 0.9F, 0.8F);
			}
			// Only the strikes shake the camera. The small bounces give it a soft nudge: one tremor after the other looks as if the game stuttered.
			float nudge = 0.0F;
			for (int one = 0; one < dice.length; one++) {
				trauma = Math.max(trauma, FilmRig.trauma(since(t, touches[one][0]), 0.95F, 0.45F));
				trauma = Math.max(trauma, FilmRig.trauma(since(t, course.falls[one]), 0.75F, 0.40F));
				for (int i = 1; i < touches[one].length; i++) {
					nudge += nudge(touches[one][i], 3.4F - 0.8F * i);
				}
			}
			if (numbers.devil()) {
				trauma = Math.max(trauma, FilmRig.trauma(since(t, InfernoStory.ASK), 0.55F, 0.45F));
			}
			float[] shake = FilmRig.shake(t, trauma);
			move(zoom, x + shake[0], y + shake[1] + nudge, hand[2] + shake[2] * 0.6F);
		}

		/** The camera gives way to a soft blow and swings back, {@code far} stage units at most. */
		private float nudge(double moment, float far) {
			float since = since(t, moment);
			return since <= 0.0F ? 0.0F : far * (float) (Math.exp(-since * 9.0) * Math.sin(since * 20.0));
		}

		private float bars() {
			return arena ? FilmRig.lerp(BARS, 9.0F, FilmRig.smooth(since(t, course.arena()) / 0.6F)) : BARS;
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
				look.shaftX = frame.screenX(W / 2.0F);
				look.shaftY = frame.screenY(prize.y());
				look.shaftClear = 0.0F;
				look.shafts = rays ? 0.55F * FxMath.clamp01((gone - 0.1F) / 0.3F) * clock.revealVisibility(t) : 0.0F;
				look.flare = 0.30F;
				look.exposure = (flash ? 1.5F * (1.0F - FxMath.clamp01((gone - 0.08F) / 0.24F)) : 0.0F) - 0.45F * back;
				return look;
			}
			if (set == InfernoStory.WIDE) {
				// Out of the gate.
				camera.project(0.0F, 2.6F, -38.0F, p);
				look.shaftX = screenX(p[0]);
				look.shaftY = screenY(p[1]);
				look.shaftSpot = 16.0F * grown * frame.scale;
				look.shafts = rays ? 0.22F : 0.0F;
			} else {
				look(p);
				look.shaftX = screenX(p[0]);
				look.shaftY = screenY(p[1]);
				look.shaftClear = 0.35F;
				look.shafts = rays ? 0.20F + 0.35F * FilmRig.smooth(since(t, course.crack) / 0.4F) : 0.0F;
			}
			for (int die = 0; die < dice.length; die++) {
				wave(look, course.strikes[die], die, 0.60F, die == 0 ? 0.50F : 0.40F);
				slap(look, course.falls[die], die, flash);
			}
			if (numbers.devil()) {
				slap(look, InfernoStory.ASK, 0, flash);
			}
			if (flash) {
				look.exposure += 1.3F * (float) Math.pow(FxMath.clamp01((since(t, course.burst) + 0.06F) / 0.16F), 2.0);
			}
			return look;
		}

		/** A die falls flat. */
		private void slap(CinemaStage.Look look, double moment, int die, boolean flash) {
			float since = since(t, moment);
			if (since < 0.0F || since >= 0.35F) {
				return;
			}
			Vector3d at = poses[die].at();
			camera.project((float) at.x, 0.0F, (float) at.z, p);
			shock(look, p, since / 0.35F, 0.40F);
			look.exposure += flash ? 0.30F * (1.0F - FxMath.clamp01(since / 0.15F)) : 0.0F;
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
			if (numbers.sum() < 10 || t < course.lies()) {
				return;
			}
			boolean all = numbers.sum() >= 12;
			// It burns down to a red glow before the name of the drop is written over it.
			float sunk = FilmRig.smooth((clock.sinceReveal(t) - 0.25F) / 0.6F);
			float up = FilmRig.smooth(since(t, all ? course.lies() : course.burst) / 0.25F) * (1.0F - 0.5F * sunk);
			int color = FxMath.mix(0xFFFFFF, 0xFF7038, sunk);
			for (int i = 0; i < RING.length; i++) {
				if (camera.depth(RING[i][0], 0.0F, RING[i][1]) < 0.0F == back) {
					float tall = (all ? 1.15F : 0.60F) * up * (0.75F + 0.35F * Shapes.hash(i + 40)) * (0.8F + 0.3F * FilmRig.noise(t * 2.2F, 300 + i));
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
			float since = since(t, course.burst);
			for (int die : order) {
				bodies[die].burst(graphics, camera, poses[die], since, 0.9F + 0.35F * blaze, numbers.devil(), 1.0F);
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
				float hot = ablaze(die, t);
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
			for (int die : order) {
				ground(graphics, die);
			}
			// The scars glow by themselves. Below the shadow of a die their yellow was olive.
			if (set != InfernoStory.WIDE) {
				for (int die = 0; die < dice.length; die++) {
					scars[die].draw(graphics, camera, since(t, course.strikes[die]));
				}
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
			float hot = ablaze(die, t);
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
			float crack = since(t, course.crack) / (float) (course.burst - course.crack);
			look.seven = seven(die, t);
			// What lies glows once; with the sum all of them glow up.
			look.heat = 0.85F + 0.15F * (float) Math.sin(t * 5.0F + die) + 0.5F * FxMath.clamp01(crack);
			look.top = 0.9F * flash(t, course.falls[die], 3.0F) + 0.9F * flash(t, course.number, 2.5F);
			if (numbers.devil() && die == 0) {
				look.top += 2.2F * flash(t, InfernoStory.ASK, 2.2F);
			}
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
			for (int die = 0; die < dice.length; die++) {
				double now = dice[die].world(t);
				for (int i = 0; i < touches[die].length; i++) {
					Vector3d at = dice[die].touch(i);
					float age = (float) (now - dice[die].world(touches[die][i]));
					InfernoFire.blow(graphics, camera, (float) at.x, (float) at.z, 0.5F, age, i == 0 ? 1.0F : 0.55F - 0.10F * i, 11 + die * 7 + i, i == 0 ? 74 : 26, before);
				}
				Vector3d at = poses[die].at();
				InfernoFire.blow(graphics, camera, (float) at.x, (float) at.z, 1.35F, since(t, course.falls[die]), 0.55F, 51 + die, 64, before);
				if (numbers.devil() && die == 0) {
					// The seventh eye burns its way out.
					InfernoFire.blow(graphics, camera, (float) at.x, (float) at.z, 1.1F, since(t, InfernoStory.ASK), 0.9F, 61, 90, before);
				}
			}
		}

		private void die(GuiGraphicsExtractor graphics, int die) {
			Vector3d at = poses[die].at();
			camera.project((float) at.x, (float) at.y, (float) at.z, p);
			float unit = camera.zoom * p[2];
			float hot = ablaze(die, t);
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
				InfernoFire.embers(graphics, frame, t, (int) (50.0F + 70.0F * numbers.worth()), 0.9F * clock.revealVisibility(t));
				off(graphics);
				return;
			}
			on(graphics);
			blows(graphics, true);
			off(graphics);
			onStage(graphics);
			InfernoFire.embers(graphics, frame, t, set == InfernoStory.WIDE ? 26 : 34, set == InfernoStory.WIDE ? 0.6F : 0.8F);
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
				SceneReveal.fitted(graphics, font, Component.translatable("rngdropfx.inferno.rule").getString(), W / 2.0F, H - 8.5F, 0.68F,
						FxMath.argb(FxMath.clamp01((t - 0.25F) / 0.3F) * (1.0F - FxMath.clamp01(since(t, InfernoStory.FALL) / 0.12F)), 0xF2E6E0), true);
				numbers(graphics);
			}
			on.unclip(graphics);
			on.pop(graphics);
		}

		/** What lies, and what is still open. */
		private void numbers(GuiGraphicsExtractor graphics) {
			float out = 1.0F - FxMath.clamp01(since(t, course.burst) / 0.05F);
			float breath = 1.0F + 0.05F * (float) Math.sin(t * 9.0F);
			boolean first = t < course.call();
			String lies = String.valueOf(numbers.shown(0));
			if (set == InfernoStory.FIRST || set == InfernoStory.SECOND) {
				word(graphics, set == InfernoStory.FIRST ? "?" : lies + " + ?", 46.0F, 126.0F, (set == InfernoStory.FIRST ? 2.8F : 2.1F) * breath, numbers.devil() && !first ? DEVIL : GOLD,
						FxMath.clamp01((rolling - 0.12F) / 0.15F));
			} else if (set == InfernoStory.TOP && first && course != InfernoStory.Course.LOW) {
				float clear = course == InfernoStory.Course.SIX ? since(t, course.number) : -1.0F;
				float seven = numbers.devil() ? since(t, InfernoStory.ASK) : -1.0F;
				float asked = since(t, InfernoStory.ASK + (numbers.devil() ? 0.42 : 0.0));
				if (clear >= 0.0F) {
					slam(graphics, InfernoThrow.SIX + "!", clear, 140.0F, 3.5F, event.tier().color(), out);
				} else if (asked >= 0.0F) {
					// Everything waits for another one.
					word(graphics, lies + " + ?", W / 2.0F, 140.0F, 3.1F * breath, numbers.devil() ? DEVIL : GOLD, 1.0F);
				} else if (seven >= 0.0F) {
					slam(graphics, lies, seven, 140.0F, 3.5F, DEVIL, 1.0F);
				} else {
					slam(graphics, String.valueOf(InfernoThrow.SIX), since(t, InfernoStory.FALL + 0.12), 140.0F, 3.5F, GOLD, 1.0F);
				}
			} else if (set == InfernoStory.TOP && first) {
				slam(graphics, lies + "!", since(t, course.number), 140.0F, 3.5F, event.tier().color(), out);
			} else if (set == InfernoStory.TOP && numbers.devil()) {
				float all = since(t, course.number);
				float two = FxMath.clamp01(since(t, course.falls[1] + 0.12) / 0.1F);
				if (all < 0.0F) {
					word(graphics, lies + " " + numbers.shown(1), SEVENS, 13.0F, 2.2F, DEVIL, two);
				} else {
					slam(graphics, numbers.words(), all, SEVENS, 12.0F, 2.8F, DEVIL, out);
					slam(graphics, Component.translatable("rngdropfx.inferno.devil").getString(), all - 0.16F, 150.0F, 2.4F, event.tier().color(), out);
				}
			} else if (set == InfernoStory.TOP) {
				word(graphics, numbers.words(), W / 2.0F, 14.0F, 1.5F, GOLD, out * FxMath.clamp01(since(t, course.number + 0.02) / 0.1F));
				slam(graphics, numbers.sum() + "!", since(t, course.number), 140.0F, 3.5F, event.tier().color(), out);
			}
		}

		private void word(GuiGraphicsExtractor graphics, String text, float middle, float top, float scale, int color, float seen) {
			float width = DropAnimation.textWidth(font, text, true);
			letters(graphics, text, middle - width * scale / 2.0F, top, scale, color, seen);
		}

		/** Text over a shadow as dark and warm as the arena: the one Minecraft gives to golden letters is olive. */
		private void letters(GuiGraphicsExtractor graphics, String text, float x, float y, float scale, int color, float seen) {
			glyphs(graphics, text, x + scale, y + scale, scale, 0x34100C, seen * seen);
			glyphs(graphics, text, x, y, scale, color, seen);
		}

		/** Letters of the game, but with a seven of our own: in the game's font it has a hook and is taken for a question mark. */
		private void glyphs(GuiGraphicsExtractor graphics, String text, float x, float y, float scale, int color, float seen) {
			int from = 0;
			for (int i = 0; i <= text.length(); i++) {
				if (i < text.length() && text.charAt(i) != '7') {
					continue;
				}
				String before = text.substring(from, i);
				if (!before.isEmpty()) {
					DropAnimation.drawChars(graphics, font, before, x, y, scale, true, seen, 0.0F, t, (k, center) -> color, false);
					x += DropAnimation.textWidth(font, before, true) * scale;
				}
				if (i < text.length()) {
					for (int row = 0; row < SEVEN.length; row++) {
						float left = x + SEVEN[row] * scale;
						Paint.rect(graphics, left, y + row * scale, left + (row == 0 ? 6.0F : 2.0F) * scale, y + (row + 1) * scale, FxMath.argb(seen, color));
					}
					x += DropAnimation.textWidth(font, "7", true) * scale;
				}
				from = i + 1;
			}
		}

		/** A word slammed over the picture; red and blue slip apart as it hits, then they fall into place. */
		private void slam(GuiGraphicsExtractor graphics, String text, float since, float top, float scale, int color, float seen) {
			slam(graphics, text, since, W / 2.0F, top, scale, color, seen);
		}

		private void slam(GuiGraphicsExtractor graphics, String text, float since, float middle, float top, float scale, int color, float seen) {
			if (since < 0.0F) {
				return;
			}
			float hit = 1.0F - FxMath.clamp01(since / 0.10F);
			float width = DropAnimation.textWidth(font, text, true);
			float pop = Math.min(scale, 290.0F / Math.max(1.0F, width)) * (1.0F + 0.6F * hit * hit + 0.05F * since);
			float[] shake = FilmRig.shake(t, FilmRig.trauma(since, 0.6F, 0.3F));
			float x = middle - width * pop / 2.0F + shake[0];
			float y = top + shake[1];
			Shapes.shadow(graphics, middle, y + 4.5F * pop, width * pop * 0.75F + 12.0F, 11.0F * pop, FxMath.argb(0.50F * seen, 0x2A0812));
			float slip = 4.5F * (float) Math.exp(-since * 12.0F);
			if (slip > 0.15F) {
				glyphs(graphics, text, x - slip, y, pop, 0xFF2A3C, 0.55F * seen);
				glyphs(graphics, text, x + slip, y, pop, 0x5A6CFF, 0.55F * seen);
			}
			letters(graphics, text, x, y, pop, FxMath.mix(0xFFFFFF, color, FxMath.clamp01(since * 5.0F)), seen);
		}
	}
}
