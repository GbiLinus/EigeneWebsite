package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Phoenix pet drop as a long film in black nothing; {@link PhoenixAnimation} is the shorter flight that plays if the
 * player chose that one.
 *
 * <ol>
 *   <li><b>Dark.</b> The game turns black, and it is quiet.</li>
 *   <li><b>Cry.</b> A phoenix cries somewhere in the dark. Then nothing.</li>
 *   <li><b>Wings.</b> Its wings are heard, and they come closer.</li>
 *   <li><b>Flight.</b> It crosses the picture once, from the left to the right, and loses embers.</li>
 *   <li><b>Embers.</b> They hang in the dark, and something begins to pull at them.</li>
 *   <li><b>Birth.</b> A singularity opens in the middle; its ring catches fire.</li>
 *   <li><b>Feed.</b> The camera goes down to the edge of the ring. Beams shoot out along the axis.</li>
 *   <li><b>Collapse.</b> Everything falls into one point; silence, in which a heart begins to beat.</li>
 *   <li><b>Nova.</b> The point explodes.</li>
 *   <li><b>Rebirth.</b> The phoenix builds itself out of the fire, box by box, and throws its wings open.</li>
 *   <li><b>Reveal.</b> Before its breast hangs the pet.</li>
 *   <li><b>Outro.</b> It beats its wings once and is gone.</li>
 * </ol>
 *
 * <p>What is to be seen at which moment is written down in {@link PhoenixStory}. The {@link PhoenixStudio} films it, or
 * the {@link PhoenixPainter} draws it plainly. The music with the cry and the beats of the wings is one piece and cut to
 * the picture, so this film always runs at its own pace.
 */
final class PhoenixRebirth implements HudAnimation {
	static final int REVEAL = 10;
	static final int OUTRO = 11;
	static final String[] PARTS = {"DARK", "CRY", "WINGS", "FLIGHT", "EMBERS", "BIRTH", "FEED", "COLLAPSE", "NOVA", "REBIRTH", "REVEAL", "OUTRO"};
	static final float[] LENGTHS = {1.4F, 2.8F, 1.8F, 3.0F, 1.5F, 2.5F, 2.0F, 2.0F, 1.5F, 4.0F, 6.0F, 2.0F};
	/** A hurried reveal still lasts this long. */
	private static final float MIN_REVEAL = 2.4F;
	/** So long it takes to fade out when the player skips it. */
	private static final float SKIPPED = 0.5F;
	static final String MUSIC = "phoenix_film";

	private static final int FIRE = 0xFF7A1A;
	/** The titles come up so long after the pet, and are gone so soon when the phoenix leaves. */
	private static final float TITLES = 0.7F;
	private static final float TITLES_OUT = 0.25F;
	/** The colours of the name from its middle to both ends. */
	private static final int[] GOLD = {0xFF841E, 0xFFBA3E, 0xFFDE80};
	private static final int SHADOW = 0x1E0400;

	private final DropEvent event;
	private final int dropNumber;
	private final boolean preview;
	private boolean fullscreen;
	private final SceneClock clock = new SceneClock(PARTS, LENGTHS, REVEAL, MIN_REVEAL);
	private long startNanos = -1L;
	/** From here on a hurried reveal runs faster; and when the film was skipped. */
	private float hurriedAt = Float.MAX_VALUE;
	private float skippedAt = Float.MAX_VALUE;
	private ItemStack fallback;
	private MusicClip music;

	/**
	 * @param preview true in the menu preview: no skip hint and no shaders of the stage
	 */
	PhoenixRebirth(DropEvent event, int dropNumber, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.PHOENIX);
	}

	/** Works out the ways of the embers in the background. */
	static void prepare() {
		Util.backgroundExecutor().execute(PhoenixEmbers::get);
	}

	// ----- Running it -----

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.PHOENIX;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		startNanos = SceneTime.nanos();
		fallback = Stacks.of(Items.BLAZE_POWDER);
		music = MusicClip.play(minecraft, MUSIC);
	}

	@Override
	public void tick(Minecraft minecraft) {
		// A hurried film is over before its music.
		if (music != null && hurriedAt < Float.MAX_VALUE && clock.partAt(time()) >= OUTRO) {
			music.fadeOut(30);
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
			return PhoenixStory.LEAVE + t - leave;
		}
		if (t > hurried) {
			double from = PhoenixStory.told(hurried);
			return from + (PhoenixStory.LEAVE - from) * (t - hurried) / (leave - hurried);
		}
		return PhoenixStory.told(t);
	}

	/** How much of the film lies over the game: the game turns black, and the phoenix leaves into it. */
	private float cover(float t) {
		double in = PhoenixStory.ss(t, 0.1, 0.8);
		double out = 1.0 - PhoenixStory.ss(t - clock.start(OUTRO), 1.1, LENGTHS[OUTRO] - 0.05);
		return (float) (in * out) * (1.0F - FxMath.clamp01((t - skippedAt) / SKIPPED));
	}

	// ----- Drawing it -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || isDone(t)) {
			return;
		}
		// Asks for the skin of the pet's head early, so it is there when the pet appears.
		ItemImages.cube(SceneReveal.imageName(event));
		// The shaders are made ready while the picture is still the game's.
		boolean staged = FilmWindow.staged(preview) && PhoenixStudio.works();
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen, 1.5F);
		FilmWindow window = FilmWindow.of(graphics, frame, cover(t), FIRE);
		double moment = story(clock, hurriedAt, t);
		if (window.cover() <= 0.0F) {
			return;
		}
		if (!staged || !film(graphics, window, moment)) {
			if (moment <= PhoenixStory.DARK) {
				window.under(graphics);
				Paint.fill(graphics, window.x0(), window.y0(), window.x1(), window.y1(), FxMath.argb(window.cover(), 0x000000));
			} else {
				window.plain(graphics, () -> plain(graphics, frame, window, moment));
			}
		}
		titles(graphics, font, frame, t, window.cover());
		if (!preview && skippedAt == Float.MAX_VALUE && clock.partAt(t) < OUTRO) {
			String key = RngDropFxClient.skipKeyName();
			// Not before there is a picture: the dark is dark.
			float seen = window.cover() * (float) PhoenixStory.ss(moment, PhoenixStory.DARK, PhoenixStory.DARK + 1.0);
			if (!key.isEmpty() && seen > 0.02F) {
				String hint = Component.translatable("rngdropfx.movie.skip", key).getString();
				graphics.text(font, hint, graphics.guiWidth() - font.width(hint) - 6, graphics.guiHeight() - 12, FxMath.argb(0.45F * seen, 0xFFFFFF), false);
			}
		}
	}

	private boolean film(GuiGraphicsExtractor graphics, FilmWindow window, double moment) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame stage = SceneFrame.fit(width, height, true);
		boolean whole = window.frame().fullscreen;
		float left = whole ? 0.0F : stage.left;
		float top = whole ? 0.0F : stage.top;
		return FilmStage.INSTANCE.film(graphics, left, top, width - left, height - top, window,
				plain -> plain(plain, stage, FilmWindow.of(plain, stage, 1.0F, FIRE), moment),
				(film, level) -> PhoenixStudio.shoot(film, stage, moment, level, picture -> pet(picture, stage, moment)));
	}

	private void plain(GuiGraphicsExtractor graphics, SceneFrame frame, FilmWindow window, double moment) {
		PhoenixPainter.Picture picture = new PhoenixPainter.Picture(frame, moment);
		picture.draw(graphics, window, preview);
		pet(graphics, frame, moment);
		picture.front(graphics, window, RngConfig.get().screenFlash);
	}

	/** The pet before the breast of the phoenix, and a dark bed for the titles. */
	private void pet(GuiGraphicsExtractor graphics, SceneFrame frame, double moment) {
		float size = (float) PhoenixStory.pet(moment);
		if (moment <= PhoenixStory.DROP) {
			return;
		}
		frame.push(graphics);
		frame.clip(graphics);
		float bed = titlesSeen(moment) * (float) PhoenixStory.ss(moment, PhoenixStory.DROP + 0.4, PhoenixStory.DROP + 0.9);
		Shapes.shadow(graphics, 160.0F, 144.0F, 176.0F, 50.0F, 0.85F * bed);
		Shapes.shadow(graphics, 160.0F, 142.0F, 130.0F, 38.0F, 0.75F * bed);
		if (size > 0.01F) {
			PhoenixStory.Camera camera = PhoenixStory.camera(moment);
			double[] at = PhoenixStory.petPlace(moment);
			double[] seen = camera.see(at[0], at[1], at[2]);
			float x = 160.0F + (float) seen[0] * 90.0F;
			float y = 90.0F - (float) seen[1] * 90.0F;
			// A head is drawn a little smaller than it is asked for, see TotemReveal.
			float edge = 2.0F * (float) PhoenixStory.PET_HALF * 90.0F / (float) (camera.tangent() * seen[2]) * size;
			float turn = (float) PhoenixStory.petTurn(moment);
			boolean solid = ItemImages.cube(SceneReveal.imageName(event)) != null;
			TotemReveal.body(graphics, SceneReveal.imageName(event), fallback, x, y, edge / 0.6F, solid ? turn - (float) Math.PI / 4.0F : turn, 0.0F, 1.0F, 0xFF6A1E);
		}
		frame.unclip(graphics);
		frame.pop(graphics);
	}

	private static float titlesSeen(double moment) {
		return 1.0F - FxMath.clamp01((float) (moment - PhoenixStory.LEAVE) / TITLES_OUT);
	}

	private void titles(GuiGraphicsExtractor graphics, Font font, SceneFrame frame, float t, float cover) {
		if (clock.partAt(t) < REVEAL) {
			return;
		}
		float seen = cover * (1.0F - FxMath.clamp01((t - clock.start(OUTRO)) / TITLES_OUT));
		float since = clock.sinceReveal(t) - TITLES;
		if (seen <= 0.02F || since < 0.0F) {
			return;
		}
		frame.push(graphics);
		frame.clip(graphics);
		// Lower than in other films, below the beads around the pet.
		float line = 88.0F * FxMath.easeOutCubic(FxMath.clamp01((since - 0.35F) / 0.6F));
		graphics.pose().pushMatrix();
		graphics.pose().translate(160.0F, 133.0F);
		graphics.pose().scale(1.0F, 0.22F);
		Shapes.light(graphics, 0.0F, 0.0F, 92.0F, FxMath.argb(0.32F * seen * FxMath.clamp01(since / 0.6F), 0xFF5A14));
		graphics.pose().popMatrix();
		String headline = event.headline().isEmpty() ? "PET DROP!" : event.headline();
		FilmDrop.credit(graphics, font, headline, 160.0F, 114.5F, 0.8F, 2.5F, since, place -> 0xFFD66E, SHADOW, seen);
		FilmDrop.credit(graphics, font, event.itemName(), 160.0F, 124.0F, 2.4F, 1.0F, since - 0.12F, PhoenixRebirth::gold, SHADOW, seen);
		Paint.fillAcross(graphics, 160.0F - line, 146.5F, 160.0F, 147.1F, FxMath.argb(0.0F, 0xFFB046), FxMath.argb(0.85F * seen, 0xFFB046));
		Paint.fillAcross(graphics, 160.0F, 146.5F, 160.0F + line, 147.1F, FxMath.argb(0.85F * seen, 0xFFB046), FxMath.argb(0.0F, 0xFFB046));
		FilmDrop.credit(graphics, font, Component.translatable("rngdropfx.phoenix.subtitle").getString(), 160.0F, 150.5F, 0.7F, 1.0F, since - 0.45F, place -> 0xFFD9B0, SHADOW, seen);
		PriceTag.draw(graphics, font, event, 160.0F, 160.0F, 0.75F, seen * FxMath.clamp01((since - 0.8F) / 0.4F), 0.0F, SceneFrame.WIDTH);
		SceneReveal.fitted(graphics, font, FilmDrop.footer(event, dropNumber), 160.0F, 169.5F, 0.5F, FxMath.argb(0.75F * seen * FxMath.clamp01((since - 0.95F) / 0.4F), 0xE8C8B0),
				false);
		frame.unclip(graphics);
		frame.pop(graphics);
	}

	private static int gold(float place) {
		float at = Math.abs(place - 0.5F) * 2.0F * (GOLD.length - 1);
		int i = Math.min(GOLD.length - 2, (int) at);
		return FxMath.mix(GOLD[i], GOLD[i + 1], at - i);
	}
}
