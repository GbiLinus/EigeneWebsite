package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Stacks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A drop of the Tarantula Broodfather as a film.
 *
 * <ol>
 *   <li><b>Eyes.</b> The player stands in a dark cave, and red eyes open all around.</li>
 *   <li><b>Shadow.</b> Something creeps over the hole in the ceiling; its shadow runs over the player's face.</li>
 *   <li><b>Descent.</b> The spider comes down on her thread, opens her eyes and shrieks.</li>
 *   <li><b>Blow.</b> The player jumps at her, and the blade hits.</li>
 *   <li><b>Fall.</b> Her eyes go out, she curls up, the thread tears.</li>
 *   <li><b>Cocoon.</b> On another thread hangs a cocoon in which something glows.</li>
 *   <li><b>Tear.</b> It kicks, and its bands tear one after the other. The rarer the drop, the brighter the light.</li>
 *   <li><b>Reveal.</b> It bursts, and out of the light comes the drop.</li>
 *   <li><b>Outro.</b> The light fades, and in the dark the red eyes open again.</li>
 * </ol>
 *
 * <p>What is to be seen at which moment is written down in {@link TarantulaStory}, and the {@link TarantulaStudio} films
 * it. Without its shaders the {@link FilmReel} plays: the same film, shot beforehand. The sound is one piece and cut to
 * the picture, so this film always runs at its own pace.
 */
final class TarantulaAnimation implements HudAnimation {
	static final int REVEAL = 7;
	static final int OUTRO = 8;
	static final String[] PARTS = {"EYES", "SHADOW", "DESCENT", "BLOW", "FALL", "COCOON", "TEAR", "REVEAL", "OUTRO"};
	private static final double[] STARTS = {0.0, TarantulaStory.SHADOW, TarantulaStory.DESCENT, TarantulaStory.BLOW, TarantulaStory.BEHIND, TarantulaStory.COCOON,
			TarantulaStory.CLOSER, TarantulaStory.BURST, TarantulaStory.LEAVE, TarantulaStory.END};
	/** A hurried reveal still lasts this long. */
	private static final float MIN_REVEAL = 2.4F;
	/** So long it takes to fade out when the player skips it. */
	private static final float SKIPPED = 0.5F;
	static final String MUSIC = "tarantula_film";

	/** The light in the cocoon. */
	private static final int GOLD = 0xFFB052;
	private static final int PLACE_COLOR = 0xFFC9A8;
	/** Where the cocoon hangs, and the drop after it, on the stage. */
	private static final float DROP_X = 160.0F;
	private static final float DROP_Y = 70.0F;
	/** How bright that light is for each tier. */
	private static final double[] RARE = {0.45, 0.60, 0.80, 1.00, 1.30};

	private final DropEvent event;
	private final int dropNumber;
	private final boolean preview;
	private final boolean fullscreen;
	private final boolean great;
	private final TarantulaStory.Glow glow;
	private final SceneClock clock = new SceneClock(PARTS, lengths(), REVEAL, MIN_REVEAL);
	private long startNanos = -1L;
	/** From here on a hurried reveal runs faster; and when the film was skipped. */
	private float hurriedAt = Float.MAX_VALUE;
	private float skippedAt = Float.MAX_VALUE;
	private boolean revealed;
	private ItemStack fallback;
	private MusicClip music;
	private final FilmReel reel = new FilmReel("tarantula");

	/**
	 * @param preview true in the menu preview: no skip hint
	 */
	TarantulaAnimation(DropEvent event, int dropNumber, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.TARANTULA);
		this.great = event.tier().atLeast(DropTier.PRAY_RNGESUS);
		this.glow = TarantulaStory.Glow.of(RARE[Math.clamp(event.tier().level() - 1, 0, RARE.length - 1)], event.itemColor());
	}

	/** Builds the cave in the background. */
	static void prepare() {
		Util.backgroundExecutor().execute(TarantulaCave::set);
	}

	static float[] lengths() {
		float[] lengths = new float[PARTS.length];
		for (int i = 0; i < lengths.length; i++) {
			lengths[i] = (float) (STARTS[i + 1] - STARTS[i]);
		}
		return lengths;
	}

	// ----- Running it -----

	@Override
	public AnimationKind kind() {
		return AnimationKind.TARANTULA;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		startNanos = SceneTime.nanos();
		fallback = Stacks.of(Items.SPIDER_EYE);
		reel.open();
		music = MusicClip.play(minecraft, MUSIC);
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		if (!revealed && t >= clock.start(REVEAL) && skippedAt == Float.MAX_VALUE) {
			revealed = true;
			// In the film's own sound the cocoon bursts and a great chord is struck. Without it: what the other scenes play.
			if (music == null && RngConfig.get().sounds) {
				SoundScheduler.playTotemReveal(minecraft);
			}
		}
		// A hurried film is over before its music.
		if (music != null && hurriedAt < Float.MAX_VALUE && clock.partAt(t) >= OUTRO) {
			music.fadeOut(24);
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
		TarantulaStudio.close();
		reel.close();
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
			hurriedAt = Math.min(hurriedAt, Math.max(t, clock.start(REVEAL)));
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
		float t = time();
		return isDone(t) ? "DONE" : clock.phaseAt(t);
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	/**
	 * The moment of the story that is seen after so many seconds.
	 *
	 * @param hurried from when on the reveal runs faster to be done before the outro
	 */
	static double story(SceneClock clock, float hurried, float t) {
		float leave = clock.start(OUTRO);
		if (t >= leave) {
			return TarantulaStory.LEAVE + t - leave;
		}
		if (t > hurried) {
			return hurried + (TarantulaStory.LEAVE - hurried) * (t - hurried) / (leave - hurried);
		}
		return t;
	}

	/** How much of the film lies over the game: it comes out of the game and melts back into it. */
	private float cover(float t) {
		double in = PhoenixStory.ss(t, 0.0, 0.45);
		double out = 1.0 - PhoenixStory.ss(t - clock.start(OUTRO), 0.70, clock.length(OUTRO) - 0.05);
		return (float) (in * out) * (1.0F - FxMath.clamp01((t - skippedAt) / SKIPPED));
	}

	// ----- Drawing it -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || isDone(t)) {
			return;
		}
		// Asks for the skin of a head early, so it is there when the drop appears.
		ItemImages.cube(SceneReveal.imageName(event));
		// The shaders are made ready while the picture is still the game's.
		boolean staged = FilmWindow.filmed(preview) && TarantulaStudio.works();
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen, 1.5F);
		FilmWindow window = FilmWindow.of(graphics, frame, cover(t), GOLD);
		if (window.cover() <= 0.0F) {
			return;
		}
		double moment = story(clock, hurriedAt, t);
		if (!staged || FilmStage.mayFail()) {
			reel.roll(moment);
		}
		FilmDrop drop = new FilmDrop(event, dropNumber, fallback, font, clock, t, great, 0.04F, GOLD, "TARANTULA BROODFATHER", PLACE_COLOR);
		if (staged && film(graphics, window, moment, drop)) {
			reel.rest();
		} else {
			window.plain(graphics, () -> plain(graphics, frame, moment, drop));
		}
		if (moment >= TarantulaStory.BURST) {
			frame.push(graphics);
			frame.clip(graphics);
			drop.titles(graphics);
			frame.unclip(graphics);
			frame.pop(graphics);
		}
		if (!preview && skippedAt == Float.MAX_VALUE && clock.partAt(t) < OUTRO) {
			SceneReveal.skipHint(graphics, font, window.cover());
		}
	}

	private boolean film(GuiGraphicsExtractor graphics, FilmWindow window, double moment, FilmDrop drop) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame stage = SceneFrame.fit(width, height, true);
		boolean whole = window.frame().fullscreen;
		float left = whole ? 0.0F : stage.left;
		float top = whole ? 0.0F : stage.top;
		float shown = (window.x1() - window.x0()) / (width - 2.0F * left) * graphics.pose().m00();
		return FilmStage.INSTANCE.film(graphics, left, top, width - left, height - top, window,
				plain -> plain(plain, stage, moment, drop),
				(film, level) -> TarantulaStudio.shoot(film, stage, moment, glow, level, shown, picture -> drop(picture, stage, moment, drop)));
	}

	/** The same film, shot beforehand: so big that it covers all that can be seen, with the cocoon where the drop comes out. */
	private void plain(GuiGraphicsExtractor graphics, SceneFrame frame, double moment, FilmDrop drop) {
		float right = SceneFrame.WIDTH - DROP_X;
		float below = SceneFrame.HEIGHT - DROP_Y;
		float big = Math.max(Math.max((DROP_X - frame.seenLeft) / DROP_X, (frame.seenRight - DROP_X) / right),
				Math.max((DROP_Y - frame.seenTop) / DROP_Y, (frame.seenBottom - DROP_Y) / below));
		frame.push(graphics);
		frame.clip(graphics);
		reel.draw(graphics, moment, DROP_X * (1.0F - big), DROP_Y * (1.0F - big), DROP_X + right * big, DROP_Y + below * big);
		frame.unclip(graphics);
		frame.pop(graphics);
		drop(graphics, frame, moment, drop);
	}

	/** The drop where the cocoon hung, its light and its sparks, and a dark bed for the titles. */
	private void drop(GuiGraphicsExtractor graphics, SceneFrame frame, double moment, FilmDrop drop) {
		if (moment < TarantulaStory.BURST) {
			return;
		}
		frame.push(graphics);
		frame.clip(graphics);
		// The floor of the cave is pale: the titles get something dark to stand on.
		double bed = PhoenixStory.ss(moment, TarantulaStory.NAME, TarantulaStory.NAME + 0.6) * (1.0 - PhoenixStory.ss(moment, TarantulaStory.LEAVE, TarantulaStory.LEAVE + 0.7));
		float middle = great ? 138.0F : 127.0F;
		Shapes.shadow(graphics, 160.0F, middle, 190.0F, 58.0F, FxMath.argb((float) (0.66 * bed), 0x0B0510));
		// The last line is the smallest and stands where the floor is brightest.
		Shapes.shadow(graphics, 160.0F, middle + 22.0F, 240.0F, 34.0F, FxMath.argb((float) (0.60 * bed), 0x0B0510));
		drop.behind(graphics, false);
		drop.draw(graphics);
		frame.unclip(graphics);
		frame.pop(graphics);
	}
}
