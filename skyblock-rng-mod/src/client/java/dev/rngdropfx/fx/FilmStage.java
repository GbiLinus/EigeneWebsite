package dev.rngdropfx.fx;

import java.util.Set;
import java.util.function.Consumer;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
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

	/** Like the GUI's textured pipeline, but it adds light instead of covering what is below. */
	private static final RenderPipeline ADD = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/film_add"))
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
			.withVertexShader("core/position_tex_color")
			.withFragmentShader("core/position_tex_color")
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.build();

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

	private final GuiRenderState state = new GuiRenderState();
	private final FilmGovernor governor = new FilmGovernor();
	/** Keeps the post effects' scratch pictures from frame to frame instead of making new ones each time. */
	private final CrossFrameResourcePool pool = new CrossFrameResourcePool(3);
	private GuiRenderer renderer;
	private TextureTarget background;
	private TextureTarget sharp;
	private TextureTarget frame;
	private TextureTarget film;
	private TextureTarget glow;
	private TextureTarget near;
	private TextureTarget nearSoft;
	private boolean broken;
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

	/** The quality level the frame rate governor has settled on, 0 (full) to {@link FilmGovernor#PLAIN}. Used by the client test. */
	public static int autoLevel() {
		return INSTANCE.governor.level();
	}

	/**
	 * Films the scene at time {@code t} and puts the picture on the screen, inside the given
	 * rectangle (GUI units; the scene draws in GUI units too, the same as on the screen).
	 *
	 * @return false if the stage could not film it, or the frame rate asks for the plain scene; then
	 *         draw the scene plainly
	 */
	boolean render(GuiGraphicsExtractor screen, Scene scene, float t, int x0, int y0, int x1, int y1) {
		if (broken) {
			return false;
		}
		Minecraft minecraft = Minecraft.getInstance();
		int auto = governor.frame(System.nanoTime(), minecraft.getFramerateLimitTracker().getFramerateLimit());
		int fixed = RngConfig.get().filmQualityValue().fixedLevel();
		int level = fixed >= 0 ? fixed : auto;
		if (level >= FilmGovernor.PLAIN) {
			return false;
		}
		try {
			film(screen, scene, t, x0, y0, x1, y1, level);
			return true;
		} catch (RuntimeException e) {
			broken = true;
			override = null;
			RngDropFxClient.LOGGER.error("The film stage failed; scenes are drawn plainly from now on", e);
			return false;
		}
	}

	private void film(GuiGraphicsExtractor screen, Scene scene, float t, int x0, int y0, int x1, int y1, int level) {
		Minecraft minecraft = Minecraft.getInstance();
		Window window = minecraft.getWindow();
		int width = Math.max(1, window.getWidth());
		int height = Math.max(1, window.getHeight());
		prepareTargets(width, height);
		int guiWidth = screen.guiWidth();
		int guiHeight = screen.guiHeight();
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
			draw(minecraft, sharp, graphics -> scene.draw(graphics, t, Layer.BACKGROUND));
		}
		if (layered) {
			// Blurred at half the size: a quarter of the work, and out of focus nobody sees the difference.
			clear(background);
			draw(minecraft, background, graphics -> blit(guiWidth, guiHeight, sharp, RenderPipelines.GUI_TEXTURED, 0xFFFFFFFF));
			process(minecraft, BLUR, background);
		}

		// 2. The scene, averaged over the open shutter.
		for (int i = 0; i < samples; i++) {
			float sampleTime = samples == 1 ? t : t - look.shutter() * i / (samples - 1.0F);
			// A single picture goes straight onto the film; several are averaged there.
			TextureTarget picture = samples == 1 ? film : frame;
			clear(picture);
			draw(minecraft, picture, graphics -> {
				if (sharpOnce) {
					blit(guiWidth, guiHeight, sharp, RenderPipelines.GUI_TEXTURED, 0xFFFFFFFF);
					graphics.nextStratum();
				} else if (!layered || look.focusBlur() < 0.99F) {
					// The sharp background under the blurred one: the focus can be pulled in between.
					scene.draw(graphics, sampleTime, Layer.BACKGROUND);
					graphics.nextStratum();
				}
				if (layered) {
					blit(guiWidth, guiHeight, background, RenderPipelines.GUI_TEXTURED, FxMath.argb(look.focusBlur(), 0xFFFFFF));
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
				draw(minecraft, near, graphics -> scene.draw(graphics, sampleTime, Layer.FOREGROUND));
				clear(nearSoft, 0.0F);
				draw(minecraft, nearSoft, graphics -> blit(guiWidth, guiHeight, near, RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, 0xFFFFFFFF));
				process(minecraft, BLUR, nearSoft);
				draw(minecraft, picture, graphics -> blit(guiWidth, guiHeight, nearSoft, RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, 0xFFFFFFFF));
			}
			if (samples > 1) {
				int weight = i;
				draw(minecraft, film, graphics -> blit(guiWidth, guiHeight, frame, RenderPipelines.GUI_TEXTURED,
						FxMath.argb(1.0F / (weight + 1.0F), 0xFFFFFF)));
			}
		}

		// 3. Bloom.
		if (look.bloom() > 0.01F) {
			clear(glow);
			draw(minecraft, glow, graphics -> blit(guiWidth, guiHeight, film, RenderPipelines.GUI_TEXTURED, 0xFFFFFFFF));
			process(minecraft, BLOOM, glow);
			int strength = Math.round(255.0F * Math.min(1.0F, look.bloom()));
			int gray = 0xFF000000 | strength << 16 | strength << 8 | strength;
			draw(minecraft, film, graphics -> blit(guiWidth, guiHeight, glow, ADD, gray));
		}

		// 4. The grade.
		process(minecraft, GRADE, film);
		renderer().endFrame();
		pool.endFrame();

		// 5. Onto the screen.
		GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		float u0 = x0 / (float) guiWidth;
		float u1 = x1 / (float) guiWidth;
		float v0 = TOP_V + (BOTTOM_V - TOP_V) * (y0 / (float) guiHeight);
		float v1 = TOP_V + (BOTTOM_V - TOP_V) * (y1 / (float) guiHeight);
		screen.blit(film.getColorTextureView(), sampler, x0, y0, x1, y1, u0, u1, v0, v1);
		// What the caller draws next lies over the film.
		screen.nextStratum();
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

	private static TextureTarget sized(TextureTarget target, String name, int width, int height) {
		if (target == null) {
			return new TextureTarget("RNG Drop FX film " + name, width, height, true, GpuFormat.RGBA8_UNORM);
		}
		if (target.width != width || target.height != height) {
			target.resize(width, height);
		}
		return target;
	}

	private static void clear(RenderTarget target) {
		clear(target, 1.0F);
	}

	private static void clear(RenderTarget target, float alpha) {
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.clearColorAndDepthTextures(target.getColorTexture(), new Vector4f(0.0F, 0.0F, 0.0F, alpha), target.getDepthTexture(), 1.0);
	}

	private GuiRenderer renderer() {
		if (renderer == null) {
			Minecraft minecraft = Minecraft.getInstance();
			// The 3D models of the scenes are drawn as pictures in the picture by the entity renderer.
			renderer = new GuiRenderer(state, minecraft.gameRenderer.featureRenderDispatcher(),
					java.util.List.of(new GuiEntityRenderer(minecraft.getEntityRenderDispatcher())));
		}
		return renderer;
	}

	/** Records what the painter draws and renders it into the target. */
	private void draw(Minecraft minecraft, RenderTarget target, Consumer<GuiGraphicsExtractor> painter) {
		GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(minecraft, state, -1, -1);
		recording = target;
		try {
			painter.accept(graphics);
			flush();
		} finally {
			recording = null;
		}
	}

	/** Renders what has been recorded so far into the target being drawn; the recording goes on. */
	private void flush() {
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

	/** Lays a whole target over the picture being recorded, with the given pipeline and colour. */
	private void blit(int guiWidth, int guiHeight, RenderTarget source, RenderPipeline pipeline, int color) {
		GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		state.addGuiElement(new BlitRenderState(pipeline, TextureSetup.singleTexture(source.getColorTextureView(), sampler), new Matrix3x2f(),
				0, 0, guiWidth, guiHeight, 0.0F, 1.0F, TOP_V, BOTTOM_V, color, null));
	}

	private void process(Minecraft minecraft, Identifier id, RenderTarget target) {
		PostChain chain = minecraft.getShaderManager().getPostChain(id, MAIN_ONLY);
		if (chain == null) {
			throw new IllegalStateException("Post effect missing: " + id);
		}
		chain.process(target, pool);
	}
}
