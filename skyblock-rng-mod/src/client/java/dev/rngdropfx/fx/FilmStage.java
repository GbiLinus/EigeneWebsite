package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.FxPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector4f;

/**
 * A small film studio for the scenes. A scene is not drawn straight onto the screen: it is drawn
 * into a picture of its own, and that picture goes through the steps a film camera and a colourist
 * would add before it reaches the screen:
 *
 * <ol>
 *   <li><b>Depth of field.</b> The scene's background layer is drawn alone and blurred, so the set
 *       behind the actors is soft and only they are sharp.</li>
 *   <li><b>Motion blur.</b> During fast camera moves the scene is drawn several times across a short
 *       shutter time and the pictures are averaged, like a real shutter that stays open.</li>
 *   <li><b>Bloom.</b> The bright parts are cut out, blurred wide and added back, so lights glow.</li>
 *   <li><b>Grade.</b> A contrast curve, cool shadows and warm highlights, a vignette, lens fringes
 *       towards the edges and moving grain.</li>
 * </ol>
 *
 * <p>All of this costs time per frame. A {@link FilmGovernor} watches the frame rate and leaves out
 * the costliest parts while frames are slow, so the scenes stay between 45 and 60 frames per second:
 * level 1 draws the set behind the actors once per frame instead of once per motion blur picture and
 * takes at most 4 pictures, level 2 at most 2 and no blur in front of the lens, level 3 no motion blur
 * and no depth of field; at {@link FilmGovernor#PLAIN} the scene is drawn plainly.
 *
 * <p>The pictures are drawn by a GUI renderer of the stage's own. While it draws, the game's main
 * render target is swapped for the stage's target (see {@code GameRendererMixin}). If anything goes
 * wrong the stage switches itself off and the scenes are drawn plainly again.
 */
public final class FilmStage {
	static final FilmStage INSTANCE = new FilmStage();

	private static final Identifier BLUR = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "film_blur");
	private static final Identifier BLOOM = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "film_bloom");
	private static final Identifier GRADE = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "film_grade");
	private static final Set<Identifier> MAIN_ONLY = Set.of(PostChain.MAIN_TARGET_ID);
	/** Render targets are stored upside down: the top of the picture is at v = 1. */
	private static final float TOP_V = 1.0F;
	private static final float BOTTOM_V = 0.0F;

	/** Puts a picture in the place of another one. */
	static final FilmPass COPY = new FilmPass("film_copy", null);
	/** Adds the light of a picture to another one; its number says how much of it. */
	static final FilmPass ADD = new FilmPass("film_add", BlendFunction.ADDITIVE);
	/** Adds a share of a picture, together with how much of it is there, to a picture that becomes the mean of several. */
	static final FilmPass MEAN = new FilmPass("film_mean", "film_mean", BlendFunction.ADDITIVE, GpuFormat.RGBA16_FLOAT);
	/** The finished film on the screen: its own colours, whatever colour the corners have. */
	private static final RenderPipeline SHOW = FxPipelines.quads("film_show", BlendFunction.TRANSLUCENT, "film_show");

	private static RenderTarget override;

	/** The layers a scene draws. */
	enum Layer {
		/** The set behind the actors: sky, ground, distant pillars. Blurred by the depth of field. */
		BACKGROUND,
		/** The actors and everything around them. */
		SCENE,
		/** Things right in front of the lens, e.g. a shoulder in an over-the-shoulder shot. Blurred when the look asks for it. */
		FOREGROUND
	}

	/** A scene the stage can film. */
	interface Scene {
		/**
		 * Draws one layer of the scene as it looks at time {@code t}. Called several times per frame
		 * (for the motion blur), so it must not change any state.
		 */
		void draw(GuiGraphicsExtractor graphics, float t, Layer layer);

		/** How the camera and the colourist treat the picture at time {@code t}. */
		Look look(float t);
	}

	/**
	 * @param focusBlur how much the background is out of focus, 0..1
	 * @param bloom     how strongly bright parts glow, 0 for none
	 * @param shutter   how long the shutter stays open, in seconds of scene time; 0 for none
	 * @param samples   how many pictures make up one frame while the shutter is open
	 * @param nearBlur  true if the foreground layer is out of focus
	 */
	record Look(float focusBlur, float bloom, float shutter, int samples, boolean nearBlur) {
		static final Look PLAIN = new Look(0.0F, 0.0F, 0.0F, 1, false);

		Look(float focusBlur, float bloom, float shutter, int samples) {
			this(focusBlur, bloom, shutter, samples, false);
		}
	}

	/** Makes one finished picture out of the stage's own ones, with what the quality level leaves out left out. */
	@FunctionalInterface
	interface Studio {
		RenderTarget make(FilmStage stage, int level);
	}

	private final GuiRenderState state = new GuiRenderState();
	private final FilmGovernor governor = new FilmGovernor();
	private final FilmCheck check = new FilmCheck();
	/** Keeps the post effects' scratch pictures from frame to frame instead of making new ones each time. */
	private final CrossFrameResourcePool pool = new CrossFrameResourcePool(3);
	private GuiRenderer renderer;
	/** The stage's pictures: full size, but {@code background}, {@code glow} and {@code nearSoft} half as wide and high. */
	TextureTarget background;
	TextureTarget sharp;
	TextureTarget frame;
	TextureTarget film;
	TextureTarget glow;
	TextureTarget near;
	TextureTarget nearSoft;
	/** Made only for scenes that ask for it, see {@link #second}. */
	private TextureTarget second;
	private int guiWidth;
	private int guiHeight;
	private boolean broken;
	private boolean paced;
	private RenderTarget recording;

	private FilmStage() {
	}

	/** The target the GUI renderer draws into instead of the main one, or null. Used by the mixin. */
	public static RenderTarget targetOverride() {
		return override;
	}

	/** True while the stage works; false after an error switched it off. Used by the automated client test. */
	public static boolean isWorking() {
		return !INSTANCE.broken;
	}

	/** Whether a scene is being drawn into one of the stage's pictures now, not onto the screen. */
	static boolean isRecording() {
		return INSTANCE.recording != null;
	}

	/** The quality level the frame rate governor has settled on, 0 (full) to {@link FilmGovernor#PLAIN}. Used by the client test. */
	public static int autoLevel() {
		return INSTANCE.governor.level();
	}

	/** Whether the next picture of a film may have to do without the stage: then another one should be at hand. Render thread. */
	static boolean mayFail() {
		int fixed = RngConfig.get().filmQualityValue().fixedLevel();
		return !isWorking() || colours() == FilmColours.TINTED || (fixed >= 0 ? fixed >= FilmGovernor.PLAIN : autoLevel() >= FilmGovernor.PLAIN - 2);
	}

	/** Whether a film that was shot beforehand still waits for the picture of this moment. Used by the client test. */
	public static boolean reelIsLate() {
		return FilmReel.isLate();
	}

	/** Whether the films have the right colours on this computer, see {@link FilmCheck}. Render thread. */
	public static FilmColours colours() {
		return INSTANCE.check.colours();
	}

	/** What is known about the films on this computer, for the player's report. Render thread. */
	public static List<String> report() {
		RngConfig config = RngConfig.get();
		List<String> lines = new ArrayList<>();
		lines.add("Film look: " + (config.filmLook ? "on" : "off") + ", quality: " + config.filmQualityValue() + ", level: " + autoLevel()
				+ (isWorking() ? "" : ", the stage failed, see the log"));
		lines.addAll(INSTANCE.check.report());
		return lines;
	}

	/** Lets the next film go through the shaders again although the last ones came out green. */
	public static void tryAgain() {
		INSTANCE.check.tryAgain();
	}

	/**
	 * How many times greener the last film was than its scene, and the screen than the film; about 1 if all is well, NaN
	 * for what could not be told yet. Used by the client test.
	 */
	public static float[] lastCheck() {
		return INSTANCE.check.last();
	}

	/** Called by the mixin at the end of every frame with what the window is about to show. */
	public static void onFrameEnd(RenderTarget screen) {
		INSTANCE.check.screen(screen);
	}

	/**
	 * Films the scene at time {@code t} and shows it (the scene draws in GUI units, the same as on the screen).
	 *
	 * @return false if the stage could not film it, or the frame rate asks for the plain scene; then
	 *         draw the scene plainly
	 */
	boolean render(GuiGraphicsExtractor screen, Scene scene, float t, FilmWindow window) {
		return film(screen, window, graphics -> {
			for (Layer layer : Layer.values()) {
				scene.draw(graphics, t, layer);
			}
		}, (stage, level) -> shoot(scene, t, level));
	}

	/**
	 * Lets a studio make a picture and shows it.
	 *
	 * @param plain draws the same moment without any shader, to compare
	 * @return false if that failed, or the frame rate asks for the plain scene; then draw the scene plainly
	 */
	boolean film(GuiGraphicsExtractor screen, FilmWindow window, Consumer<GuiGraphicsExtractor> plain, Studio studio) {
		return film(screen, window.x0(), window.y0(), window.x1(), window.y1(), window, plain, studio);
	}

	/** What the graphics card said to each shader of the films when it was asked the first time. */
	private static final Map<RenderPipeline, Boolean> WORKS = new IdentityHashMap<>();

	/** The shaders of the stage itself, for {@link FilmWarmUp}. */
	static List<RenderPipeline> shaders() {
		return List.of(SHOW);
	}

	/** The game has read its resources and thrown the translated shaders away: the graphics card is asked again. */
	static void forgetShaders() {
		WORKS.clear();
	}

	/**
	 * Whether the graphics card took these shaders. A pass whose shader it refused would leave its picture empty, and an
	 * empty picture is a black one: the films leave such a pass out instead.
	 */
	static boolean works(RenderPipeline... pipelines) {
		for (RenderPipeline pipeline : pipelines) {
			Boolean known = WORKS.get(pipeline);
			if (known == null) {
				known = RenderSystem.getDevice().precompilePipeline(pipeline).isValid();
				WORKS.put(pipeline, known);
				if (!known) {
					RngDropFxClient.LOGGER.warn("The graphics card does not take {}; the films go without it", pipeline.getLocation());
				}
			}
			if (!known) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The same for a picture that fills the stage's whole target but is shown smaller: the part from ({@code fromX0},
	 * {@code fromY0}) to ({@code fromX1}, {@code fromY1}) of it lands in the window.
	 */
	boolean film(GuiGraphicsExtractor screen, float fromX0, float fromY0, float fromX1, float fromY1, FilmWindow window, Consumer<GuiGraphicsExtractor> plain,
			Studio studio) {
		if (broken) {
			return false;
		}
		Minecraft minecraft = Minecraft.getInstance();
		boolean whole = window.whole(screen);
		boolean tinted = colours() == FilmColours.TINTED;
		int level = 0;
		if (tinted) {
			if (!check.wantsPlain(whole)) {
				return false;
			}
		} else {
			int auto = pace(minecraft);
			int fixed = RngConfig.get().filmQualityValue().fixedLevel();
			level = fixed >= 0 ? fixed : auto;
			if (level >= FilmGovernor.PLAIN) {
				return false;
			}
		}
		try {
			Window screenSize = minecraft.getWindow();
			prepareTargets(Math.max(1, screenSize.getWidth()), Math.max(1, screenSize.getHeight()));
			guiWidth = screen.guiWidth();
			guiHeight = screen.guiHeight();
			if (tinted) {
				check.plain(this, plain);
				renderer().endFrame();
				FilmPass.endFrame();
				return false;
			}
			RenderTarget picture = studio.make(this, level);
			check.film(this, picture, plain, whole);
			renderer().endFrame();
			FilmPass.endFrame();
			pool.endFrame();
			GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
			float u0 = fromX0 / guiWidth;
			float u1 = fromX1 / guiWidth;
			float v0 = TOP_V + (BOTTOM_V - TOP_V) * (fromY0 / guiHeight);
			float v1 = TOP_V + (BOTTOM_V - TOP_V) * (fromY1 / guiHeight);
			window.under(screen);
			if (!works(SHOW) || !Paint.picture(screen, SHOW, texture(picture), window.x0(), window.y0(), window.x1(), window.y1(), u0, u1, v0, v1,
					FxMath.argb(window.cover(), 0xFFFFFF))) {
				screen.blit(picture.getColorTextureView(), sampler, window.x0(), window.y0(), window.x1(), window.y1(), u0, u1, v0, v1);
			}
			// What the caller draws next lies over the film.
			screen.nextStratum();
			window.covered(screen);
			return true;
		} catch (RuntimeException e) {
			broken = true;
			override = null;
			RngDropFxClient.LOGGER.error("The film stage failed; scenes are drawn plainly from now on", e);
			return false;
		}
	}

	/** The level the frame rate asks for. The first film after the start of the game goes on where the last one before it stopped. */
	private int pace(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (!paced) {
			paced = true;
			governor.startAt(FilmGovernor.remembered(config.filmPace, FilmCheck.computer()));
		}
		int before = governor.level();
		int level = governor.frame(System.nanoTime(), minecraft.getFramerateLimitTracker().getFramerateLimit());
		if (level != before) {
			config.filmPace = FilmGovernor.remember(level, FilmCheck.computer());
			RngConfig.save();
		}
		return level;
	}

	int guiWidth() {
		return guiWidth;
	}

	int guiHeight() {
		return guiHeight;
	}

	private RenderTarget shoot(Scene scene, float t, int level) {
		Look look = limit(scene.look(t), level);

		int samples = look.shutter() > 0.0001F ? Math.max(1, Math.min(12, look.samples())) : 1;

		// 1. The background alone, out of focus.
		boolean layered = look.focusBlur() > 0.01F;
		// The sharp background is kept as a picture and laid under each motion blur picture instead of
		// being drawn again for each: always when it is drawn for the blur anyway and only one picture is
		// taken, and from level 1 on also when the background then moves less smoothly.
		boolean sharpOnce = (!layered || look.focusBlur() < 0.99F) && (layered ? level >= 1 || samples == 1 : level >= 1 && samples > 1);
		if (layered || sharpOnce) {
			clear(sharp);
			draw(sharp, graphics -> scene.draw(graphics, t, Layer.BACKGROUND));
		}
		if (layered) {
			// Blurred at half the size: a quarter of the work, and out of focus nobody sees the difference.
			clear(background);
			draw(background, graphics -> blit(sharp, FxPipelines.COPY, 0xFFFFFFFF));
			process(BLUR, background);
		}

		// 2. The scene, averaged over the open shutter.
		for (int i = 0; i < samples; i++) {
			float sampleTime = samples == 1 ? t : t - look.shutter() * i / (samples - 1.0F);
			// A single picture goes straight onto the film; several are averaged there.
			TextureTarget picture = samples == 1 ? film : frame;
			clear(picture);
			draw(picture, graphics -> {
				if (sharpOnce) {
					blit(sharp, FxPipelines.COPY, 0xFFFFFFFF);
					graphics.nextStratum();
				} else if (!layered || look.focusBlur() < 0.99F) {
					// The sharp background under the blurred one: the focus can be pulled in between.
					scene.draw(graphics, sampleTime, Layer.BACKGROUND);
					graphics.nextStratum();
				}
				if (layered) {
					blit(background, FxPipelines.COPY, FxMath.argb(look.focusBlur(), 0xFFFFFF));
				}
				graphics.nextStratum();
				scene.draw(graphics, sampleTime, Layer.SCENE);
				if (!look.nearBlur()) {
					graphics.nextStratum();
					scene.draw(graphics, sampleTime, Layer.FOREGROUND);
				}
			});
			if (look.nearBlur()) {
				// The foreground alone on a clear picture, blurred, then laid over the scene.
				clear(near, 0.0F);
				draw(near, graphics -> scene.draw(graphics, sampleTime, Layer.FOREGROUND));
				clear(nearSoft, 0.0F);
				draw(nearSoft, graphics -> blit(near, FxPipelines.LAYER, 0xFFFFFFFF));
				process(BLUR, nearSoft);
				draw(picture, graphics -> blit(nearSoft, FxPipelines.LAYER, 0xFFFFFFFF));
			}
			if (samples > 1) {
				int weight = i;
				draw(film, graphics -> blit(frame, FxPipelines.COPY,
						FxMath.argb(1.0F / (weight + 1.0F), 0xFFFFFF)));
			}
		}

		// 3. Bloom.
		if (look.bloom() > 0.01F) {
			bloom(film, look.bloom());
		}

		// 4. The grade.
		process(GRADE, film);
		return film;
	}

	/** Lets the bright parts of a picture glow. */
	void bloom(RenderTarget picture, float amount) {
		COPY.run(picture, glow);
		process(BLOOM, glow);
		ADD.run(glow, picture, Math.min(1.0F, amount), 0.0F, 0.0F, 0.0F);
	}

	/** The look with what the quality level leaves out taken away. */
	static Look limit(Look look, int level) {
		if (level <= 0) {
			return look;
		}
		int samples = Math.min(look.samples(), level == 1 ? 4 : level == 2 ? 2 : 1);
		float shutter = samples > 1 ? look.shutter() : 0.0F;
		float focusBlur = level >= 3 ? 0.0F : look.focusBlur();
		boolean nearBlur = level < 2 && look.nearBlur();
		return new Look(focusBlur, look.bloom(), shutter, samples, nearBlur);
	}

	private void prepareTargets(int width, int height) {
		background = sized(background, "background", Math.max(1, width / 2), Math.max(1, height / 2));
		sharp = sized(sharp, "sharp", width, height);
		frame = sized(frame, "frame", width, height);
		film = sized(film, "film", width, height);
		glow = sized(glow, "glow", Math.max(1, width / 2), Math.max(1, height / 2));
		near = sized(near, "near", width, height);
		nearSoft = sized(nearSoft, "near soft", Math.max(1, width / 2), Math.max(1, height / 2));
	}

	/** One more picture at full size, for a scene that keeps two actors apart. */
	TextureTarget second() {
		second = sized(second, "second", film.width, film.height);
		return second;
	}

	private static TextureTarget sized(TextureTarget target, String name, int width, int height) {
		if (target == null) {
			return new TextureTarget("RNG Drop FX film " + name, width, height, true, GpuFormat.RGBA8_UNORM);
		}
		if (target.width != width || target.height != height) {
			target.resize(width, height);
		}
		return target;
	}

	static void clear(RenderTarget target) {
		clear(target, 1.0F);
	}

	static void clear(RenderTarget target, float alpha) {
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.clearColorAndDepthTextures(target.getColorTexture(), new Vector4f(0.0F, 0.0F, 0.0F, alpha), target.getDepthTexture(), 1.0);
	}

	private GuiRenderer renderer() {
		if (renderer == null) {
			Minecraft minecraft = Minecraft.getInstance();
			// The 3D models of the scenes are drawn as pictures in the picture by the entity renderer.
			renderer = new GuiRenderer(state, minecraft.gameRenderer.featureRenderDispatcher(),
					List.of(new GuiEntityRenderer(minecraft.getEntityRenderDispatcher())));
		}
		return renderer;
	}

	/** Records what the painter draws and renders it into the target. */
	void draw(RenderTarget target, Consumer<GuiGraphicsExtractor> painter) {
		GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(Minecraft.getInstance(), state, -1, -1);
		recording = target;
		try {
			painter.accept(graphics);
			flush();
		} finally {
			recording = null;
		}
	}

	/** Throws away what was recorded and not drawn because something went wrong. */
	void forget() {
		state.reset();
	}

	/** Renders what has been recorded so far into the target being drawn; the recording goes on. */
	void flush() {
		override = recording;
		try {
			renderer().render();
		} finally {
			override = null;
		}
	}

	/**
	 * Call right after a 3D model was put into the picture. The GUI renderer draws every model of one
	 * pass into the same texture, so a second model would paint over the first; while the stage
	 * records, it draws each model at once. What follows still lands on top of it.
	 */
	static void afterModel() {
		if (INSTANCE.recording != null) {
			INSTANCE.flush();
		}
	}

	/** Lays a whole picture over the one being drawn, with the given pipeline and colour. */
	void blit(RenderTarget source, RenderPipeline pipeline, int color) {
		blit(source, pipeline, color, new Matrix3x2f());
	}

	/** The same, moved by a pose. */
	void blit(RenderTarget source, RenderPipeline pipeline, int color, Matrix3x2f pose) {
		state.addGuiElement(new BlitRenderState(pipeline, texture(source), pose, 0, 0, guiWidth, guiHeight, 0.0F, 1.0F, TOP_V, BOTTOM_V, color, null));
	}

	/** The same, but only what is left of a line across the picture (GUI units). */
	void blitLeftOf(int right, RenderTarget source, RenderPipeline pipeline, int color, Matrix3x2f pose) {
		int x = Math.max(0, Math.min(guiWidth, right));
		if (x > 0) {
			state.addGuiElement(new BlitRenderState(pipeline, texture(source), pose, 0, 0, x, guiHeight, 0.0F, (float) x / guiWidth, TOP_V, BOTTOM_V, color, null));
		}
	}

	/** Lays a four-cornered piece of a picture over the one being drawn, each point where it is. */
	void blitPiece(RenderTarget source, RenderPipeline pipeline, float[] corners) {
		state.addGuiElement(new Piece(pipeline, texture(source), corners.clone(), guiWidth, guiHeight));
	}

	static TextureSetup texture(RenderTarget source) {
		return TextureSetup.singleTexture(source.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
	}

	private record Piece(RenderPipeline pipeline, TextureSetup textureSetup, float[] corners, int width, int height) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			for (int i = 0; i < corners.length; i += 2) {
				consumer.addVertex(corners[i], corners[i + 1], 0.0F)
						.setUv(corners[i] / width, TOP_V + (BOTTOM_V - TOP_V) * corners[i + 1] / height).setColor(0xFFFFFFFF);
			}
		}

		@Override
		public ScreenRectangle scissorArea() {
			return null;
		}

		@Override
		public ScreenRectangle bounds() {
			return new ScreenRectangle(0, 0, width, height);
		}
	}

	private void process(Identifier id, RenderTarget target) {
		PostChain chain = Minecraft.getInstance().getShaderManager().getPostChain(id, MAIN_ONLY);
		if (chain == null) {
			throw new IllegalStateException("Post effect missing: " + id);
		}
		chain.process(target, pool);
	}
}
