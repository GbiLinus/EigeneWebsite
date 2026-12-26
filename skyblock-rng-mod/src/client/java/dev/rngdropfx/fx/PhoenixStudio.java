package dev.rngdropfx.fx;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Films the long Phoenix film in real 3D. What {@link PhoenixStory} tells of a moment is worked out here for every
 * picture anew, as sharp as the window:
 *
 * <ol>
 *   <li><b>The set.</b> Soft lights in the dark, and before them the singularity or the cloud of the explosion
 *       ({@code cosmos.fsh}).</li>
 *   <li><b>The phoenix.</b> The boxes of {@link PhoenixModel} with a depth buffer. The game knows no smooth edges for
 *       that, so the picture is taken several times, each time moved by less than a pixel, and the mean of all of them
 *       is used. While something moves fast they are also taken one after the other, as if the shutter stayed open.</li>
 *   <li><b>The burning air</b> behind and before it ({@code fire_aura.fsh}).</li>
 *   <li><b>The embers</b>, hidden by the phoenix and by the hole.</li>
 *   <li><b>The glass and the laboratory</b> of the {@link CinemaStage}, with a film stock for fire.</li>
 * </ol>
 *
 * <p>It works with the pictures, the frame rate governor and the safety net of the {@link FilmStage}: when frames are
 * slow there are fewer pictures and fewer, bigger embers, then no beams and no glow of the lens.
 */
final class PhoenixStudio {
	private static final Vector4f NOTHING = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);
	private static final float NEAR = 0.04F;
	private static final float FAR = 120.0F;
	/** The most pictures one frame is made of. */
	private static final int TAKES = 6;
	/** By how much each of them is moved, in pixels: no two of them in one row or one column. */
	private static final float[][][] MOVED = {{{0.0F, 0.0F}}, {{-0.25F, -0.25F}, {0.25F, 0.25F}}, {{-0.333F, 0.0F}, {0.0F, -0.333F}, {0.333F, 0.333F}},
			{{-0.125F, -0.375F}, {0.375F, -0.125F}, {0.125F, 0.375F}, {-0.375F, 0.125F}},
			{{-0.4F, -0.2F}, {-0.2F, 0.2F}, {0.0F, -0.4F}, {0.2F, 0.0F}, {0.4F, 0.4F}},
			{{-0.417F, -0.083F}, {-0.25F, 0.25F}, {-0.083F, -0.417F}, {0.083F, 0.417F}, {0.25F, -0.25F}, {0.417F, 0.083F}}};

	/** Every block of numbers of the shaders is made of rows of four; none has more of them. */
	private static final int NUMBERS = 72;

	private static final VertexFormat CUBE = VertexFormat.builder(0).addAttribute("Corner", GpuFormat.RGB32_FLOAT).addAttribute("Side", GpuFormat.RGB32_FLOAT).build();
	/** The same numbers as in {@link PhoenixModel}. */
	private static final VertexFormat BOX = VertexFormat.builder(1).addAttribute("Middle", GpuFormat.RGB32_FLOAT).addAttribute("AxisX", GpuFormat.RGB32_FLOAT)
			.addAttribute("AxisY", GpuFormat.RGB32_FLOAT).addAttribute("AxisZ", GpuFormat.RGB32_FLOAT).addAttribute("Heat", GpuFormat.RG32_FLOAT)
			.addAttribute("Own", GpuFormat.RGB32_FLOAT).build();
	/** The same numbers as in {@link PhoenixEmbers}. */
	private static final VertexFormat EMBER = VertexFormat.builder(1).addAttribute("Spot", GpuFormat.RGBA32_FLOAT).addAttribute("Turn", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Pull", GpuFormat.RGB32_FLOAT).addAttribute("Tint", GpuFormat.RGBA32_FLOAT).build();
	private static final RenderPipeline BOXES = solid("phoenix_box", BOX);
	private static final RenderPipeline EMBERS = solid("phoenix_ember", EMBER);
	private static final RenderPipeline GLOW = flat("phoenix_glow", "film", "phoenix_glow", "GlowNumbers", false, null);
	private static final RenderPipeline SKY = flat("phoenix_sky", "phoenix_sky", "cosmos", "SkyNumbers", false, BlendFunction.ADDITIVE);
	private static final RenderPipeline AURA = flat("phoenix_aura", "phoenix_sky", "fire_aura", "SkyNumbers", true, BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);

	private static final RenderPipeline FLASH = flat("phoenix_flash", "film", "film_fill", "FilmNumbers", false, BlendFunction.ADDITIVE);
	private static final RenderPipeline DARK = flat("phoenix_dark", "film", "film_fill", "FilmNumbers", false, BlendFunction.TRANSLUCENT);

	private static final FilmPass MEAN = new FilmPass("film_mean", "film_mean", BlendFunction.ADDITIVE, GpuFormat.RGBA16_FLOAT);
	private static final FilmPass LAY = new FilmPass("film_lay", "film_copy", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, GpuFormat.RGBA8_UNORM);
	private static final FilmPass BRIGHT = new FilmPass("film_bright", null);

	/** A block of numbers for a shader. */
	private record Block(float[] numbers) implements DynamicUniformStorage.DynamicUniform {
		@Override
		public void write(ByteBuffer buffer) {
			buffer.asFloatBuffer().put(numbers);
		}
	}

	private static DynamicUniformStorage<Block> storage;
	private static GpuBuffer cube;
	private static MappableRingBuffer boxes;
	private static MappableRingBuffer embers;
	private static TextureTarget meanBird;
	private static TextureTarget meanEmbers;

	private static final PhoenixModel MODEL = new PhoenixModel();
	private static final PhoenixEmbers.Rows ROWS = new PhoenixEmbers.Rows();

	private PhoenixStudio() {
	}

	private static BindGroupLayout layout(String numbers, boolean picture) {
		BindGroupLayout.Builder layout = BindGroupLayout.builder().withUniform(numbers, UniformType.UNIFORM_BUFFER);
		return (picture ? layout.withSampler("Sampler0") : layout).build();
	}

	/** Cubes, each with numbers of its own, that hide each other. */
	private static RenderPipeline solid(String name, VertexFormat own) {
		return RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/" + name))
				.withVertexShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/" + name))
				.withFragmentShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/" + name))
				.withBindGroupLayout(layout("PhoenixNumbers", false))
				.withVertexBinding(0, CUBE)
				.withVertexBinding(1, own)
				.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
				.withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN, true))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withCull(true)
				.build();
	}

	/** A piece of the picture or all of it. */
	private static RenderPipeline flat(String name, String vertex, String fragment, String numbers, boolean picture, BlendFunction blend) {
		return RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/" + name))
				.withVertexShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/" + vertex))
				.withFragmentShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/" + fragment))
				.withBindGroupLayout(layout(numbers, picture))
				.withColorTargetState(new ColorTargetState(Optional.ofNullable(blend), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withCull(false)
				.build();
	}

	/** The shaders of its own besides its steps, for {@link FilmWarmUp}. */
	static java.util.List<RenderPipeline> shaders() {
		return java.util.List.of(BOXES, EMBERS, GLOW, SKY, AURA, FLASH, DARK);
	}

	/**
	 * Whether the graphics card takes everything the film cannot do without. If the shaders are not ready yet (see
	 * {@link FilmWarmUp}), the first call compiles them, so it belongs into the dark at the beginning of the film.
	 */
	static boolean works() {
		return FilmStage.works(BOXES, EMBERS, GLOW, SKY, AURA, FLASH, DARK) && FilmPass.works(MEAN, LAY, BRIGHT) && CinemaStage.glassWorks();
	}

	/**
	 * Makes the picture of a moment.
	 *
	 * @param frame where the stage of 320 × 180 units lies on the whole screen
	 * @param t     the moment of the story, see {@link PhoenixStory}
	 * @param pet   draws the pet and the dark bed of the titles over the phoenix, in GUI units
	 */
	static RenderTarget shoot(FilmStage stage, SceneFrame frame, double t, int level, Consumer<GuiGraphicsExtractor> pet) {
		if (t <= PhoenixStory.DARK) {
			FilmStage.clear(stage.film);
			return stage.film;
		}
		start();
		try {
			return new Take(stage, frame, t, level).develop(pet);
		} finally {
			storage.endFrame();
			boxes.rotate();
			embers.rotate();
		}
	}

	private static void start() {
		if (storage != null) {
			return;
		}
		storage = new DynamicUniformStorage<>("RNG Drop FX phoenix numbers", NUMBERS * Float.BYTES, 32);
		cube = RenderSystem.getDevice().createBuffer(() -> "RNG Drop FX cube", GpuBuffer.USAGE_VERTEX, cube());
		int mapped = GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE;
		boxes = new MappableRingBuffer(() -> "RNG Drop FX phoenix", mapped, TAKES * PhoenixModel.BOXES * PhoenixModel.ROW * Float.BYTES);
		embers = new MappableRingBuffer(() -> "RNG Drop FX embers", mapped, PhoenixEmbers.MOST * PhoenixEmbers.ROW * Float.BYTES);
	}

	/** The six sides of a cube from -1 to 1 as twelve triangles: each corner's place and the way its side looks. */
	private static ByteBuffer cube() {
		ByteBuffer buffer = ByteBuffer.allocateDirect(36 * 6 * Float.BYTES).order(ByteOrder.nativeOrder());
		int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
		for (int axis = 0; axis < 3; axis++) {
			for (int side = -1; side <= 1; side += 2) {
				for (int[] corner : corners) {
					float[] at = new float[6];
					at[axis] = side;
					// Seen from outside each goes around against the clock.
					at[(axis + 1) % 3] = corner[0] * side;
					at[(axis + 2) % 3] = corner[1];
					at[3 + axis] = side;
					for (float number : at) {
						buffer.putFloat(number);
					}
				}
			}
		}
		return buffer.flip();
	}

	private static TextureTarget sized(TextureTarget target, String name, RenderTarget like) {
		if (target == null) {
			return new TextureTarget("RNG Drop FX film " + name, like.width, like.height, false, GpuFormat.RGBA16_FLOAT);
		}
		if (target.width != like.width || target.height != like.height) {
			target.resize(like.width, like.height);
		}
		return target;
	}

	/** One finished picture in the making. */
	private static final class Take {
		private final FilmStage stage;
		private final double t;
		private final int level;
		private final PhoenixStory.Look look;
		private final PhoenixStory.Camera camera;
		private final float width;
		private final float height;
		/** The height of the stage as a share of the height of the picture. */
		private final float share;
		/** The hole hides what is behind this. */
		private final float shadow;

		Take(FilmStage stage, SceneFrame frame, double t, int level) {
			this.stage = stage;
			this.t = t;
			this.level = level;
			this.look = PhoenixStory.look(t);
			this.camera = PhoenixStory.camera(t);
			this.width = stage.film.width;
			this.height = stage.film.height;
			this.share = SceneFrame.HEIGHT * frame.scale / stage.guiHeight();
			this.shadow = look.hole * 2.45F;
		}

		/** The place of something on the stage as a share of the picture from the left, or from below. */
		private float acrossOf(double x) {
			return 0.5F + (float) (x - 0.5) * SceneFrame.WIDTH / SceneFrame.HEIGHT * share * height / width;
		}

		private float upOf(double y) {
			return 0.5F + (float) (y - 0.5) * share;
		}

		RenderTarget develop(Consumer<GuiGraphicsExtractor> pet) {
			TextureTarget film = stage.film;
			glows(film);
			if (look.hole > 0.004F || look.light > 0.002F) {
				sky(film);
			}
			actors(film);
			stage.draw(film, pet);
			glass(film);
			TextureTarget other = stage.frame;
			RenderTarget now = film;
			if (look.shock > 0.01F) {
				CinemaStage.SHOCK.run(now, other, acrossOf(look.shockX), upOf(look.shockY), Math.clamp(look.shockRadius * share, 0.0F, 1.6F), -FxMath.clamp01(look.shock));
				now = other;
				other = film;
			}
			boolean flash = RngConfig.get().screenFlash;
			float white = flash ? look.white : 0.25F * look.white;
			if (white > 0.003F) {
				// White hot first, then through yellow and red back into the dark.
				fill(FLASH, now, white, 0.95F * (float) Math.pow(white, 2.7), 0.85F * (float) Math.pow(white, 4.6), 0.0F);
			}
			CinemaStage.GRADE.run(now, other, flash ? look.exposure : Math.min(look.exposure, 0.2F), 1.0F, 0.0F, -1.0F);
			if (look.black > 0.003F) {
				fill(DARK, other, 0.0F, 0.0F, 0.0F, FxMath.clamp01(look.black));
			}
			return other;
		}

		// ----- The set -----

		private void glows(RenderTarget to) {
			float[] numbers = new float[NUMBERS];
			for (int i = 0; i < look.lights; i++) {
				float[] glow = look.glows[i];
				put(numbers, i * 4, acrossOf(glow[0]), upOf(glow[1]), glow[2] * share, glow[3] * share);
				put(numbers, (PhoenixStory.Look.GLOWS + i) * 4, glow[4], glow[5], glow[6], 0.0F);
			}
			numbers[PhoenixStory.Look.GLOWS * 8] = width / height;
			flat(GLOW, "GlowNumbers", numbers, null, to, 3);
		}

		/** The singularity or the explosion. Its shader sees everything from 20 units away. */
		private void sky(RenderTarget to) {
			double[] eye = camera.eye();
			double far = Math.sqrt(eye[0] * eye[0] + eye[1] * eye[1] + eye[2] * eye[2]);
			float scale = (float) (Cosmos.FAR / far);
			// The cloud alone is dim and soft: more steps would cost much and show nothing.
			int quality = level >= 2 ? Cosmos.CHEAP : level == 1 || look.hole <= 0.004F ? Cosmos.GOOD : Cosmos.FINE_RAYS;
			float[] numbers = new float[NUMBERS];
			put(numbers, 0, look.hole * scale, (float) Math.asin(eye[2] / far), (float) Math.atan2(eye[0], -eye[1]), look.cloud * scale);
			put(numbers, 4, look.ring, look.ringWhite, look.beams, look.light);
			float up = (float) camera.tangent() / share;
			put(numbers, 8, up * width / height, up, (float) camera.roll(), 1000.0F * quality + (float) t);
			put(numbers, 12, 0.0F, 0.0F, 1.0F, 1.0F);
			flat(SKY, "SkyNumbers", numbers, null, to, 6);
		}

		// ----- The phoenix and the embers -----

		private void actors(RenderTarget film) {
			double open = level < 3 ? PhoenixStory.shutter(t) : 0.0;
			int takes = level >= 3 ? 1 : level == 2 ? 2 : level == 1 ? 3 : open > 0.0 ? TAKES : 4;
			TextureTarget birds = stage.near;
			TextureTarget sparks = stage.second();
			PhoenixStory.Bird bird = PhoenixStory.bird(t);
			PhoenixEmbers.get().at(t, level == 0 ? 1.0 : level == 1 ? 0.8 : level == 2 ? 0.55 : 0.35, ROWS);
			boolean glowing = ROWS.count > 0;
			if (bird == null && !glowing) {
				return;
			}
			if (glowing) {
				try (GpuBufferSlice.MappedView view = embers.currentBuffer().map(0L, (long) ROWS.count * PhoenixEmbers.ROW * Float.BYTES, false, true)) {
					view.data().order(ByteOrder.nativeOrder()).asFloatBuffer().put(ROWS.rows, 0, ROWS.count * PhoenixEmbers.ROW);
				}
			}
			if (takes > 1) {
				meanBird = sized(meanBird, "mean of the phoenix", film);
				meanEmbers = sized(meanEmbers, "mean of the embers", film);
				RenderSystem.getDevice().createCommandEncoder().clearColorTexture(meanBird.getColorTexture(), NOTHING);
				RenderSystem.getDevice().createCommandEncoder().clearColorTexture(meanEmbers.getColorTexture(), NOTHING);
			}
			// Around the middles of the boxes on the picture: left, bottom, right, top.
			float[] around = {1.0F, 1.0F, 0.0F, 0.0F};
			if (bird != null && bird.grown() < 1.5) {
				// While it builds itself its boxes may still be anywhere.
				around = new float[] {0.0F, 0.0F, 1.0F, 1.0F};
			}
			double cut = PhoenixStory.cut(t);
			for (int i = 0; i < takes; i++) {
				double moment = open > 0.0 ? Math.max(cut, t - open * (takes - 1 - i) / (takes - 1.0)) : t;
				PhoenixStory.Bird now = moment == t ? bird : PhoenixStory.bird(moment);
				float[] numbers = numbers(moment == t ? camera : PhoenixStory.camera(moment), now, MOVED[takes - 1][i]);
				GpuBufferSlice block = storage.writeUniform(new Block(numbers));
				GpuBufferSlice own = null;
				if (now != null) {
					MODEL.build(now.pose());
					long size = (long) PhoenixModel.BOXES * PhoenixModel.ROW * Float.BYTES;
					own = boxes.currentBuffer().slice(i * size, size);
					try (GpuBufferSlice.MappedView view = own.map(false, true)) {
						view.data().order(ByteOrder.nativeOrder()).asFloatBuffer().put(MODEL.rows);
					}
					surround(numbers, around);
				}
				cubes(BOXES, birds, birds.getDepthTextureView(), true, block, own, own == null ? 0 : PhoenixModel.BOXES);
				if (glowing) {
					// On a picture of their own, but behind what stands before them.
					cubes(EMBERS, sparks, birds.getDepthTextureView(), false, block, embers.currentBuffer().slice(), ROWS.count);
				}
				if (takes > 1) {
					MEAN.run(birds, meanBird, 1.0F / takes, 0.0F, 0.0F, 0.0F);
					if (glowing) {
						MEAN.run(sparks, meanEmbers, 1.0F / takes, 0.0F, 0.0F, 0.0F);
					}
				}
			}
			if (bird != null) {
				RenderTarget seen = takes > 1 ? meanBird : birds;
				float[] numbers = aura(bird, around);
				if (numbers != null) {
					flat(AURA, "SkyNumbers", numbers, seen, film, 6);
				}
				LAY.run(seen, film);
				if (numbers != null && level < 2) {
					// The few flames that lick over it.
					numbers = numbers.clone();
					numbers[6] = 1.0F;
					flat(AURA, "SkyNumbers", numbers, seen, film, 6);
				}
			}
			if (glowing) {
				LAY.run(takes > 1 ? meanEmbers : sparks, film);
			}
		}

		private float[] numbers(PhoenixStory.Camera from, PhoenixStory.Bird bird, float[] moved) {
			double[] b = from.basis();
			double[] e = from.eye();
			Matrix4f view = new Matrix4f((float) b[0], (float) b[3], (float) b[6], 0.0F, (float) b[1], (float) b[4], (float) b[7], 0.0F, (float) b[2], (float) b[5],
					(float) b[8], 0.0F, (float) -(b[0] * e[0] + b[1] * e[1] + b[2] * e[2]), (float) -(b[3] * e[0] + b[4] * e[1] + b[5] * e[2]),
					(float) -(b[6] * e[0] + b[7] * e[1] + b[8] * e[2]), 1.0F);
			boolean zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
			Matrix4f seen = new Matrix4f().translation(2.0F * moved[0] / width, 2.0F * moved[1] / height, 0.0F)
					.perspective(2.0F * (float) Math.atan(from.tangent() / share), width / height, NEAR, FAR, zeroToOne).mul(view);
			float[] numbers = new float[NUMBERS];
			seen.get(numbers, 0);
			if (bird != null) {
				double[] s = PhoenixStory.stand(bird);
				double[] at = bird.at();
				put(numbers, 16, (float) s[0], (float) s[1], (float) s[2], 0.0F);
				put(numbers, 20, (float) s[3], (float) s[4], (float) s[5], 0.0F);
				put(numbers, 24, (float) s[6], (float) s[7], (float) s[8], 0.0F);
				put(numbers, 28, (float) at[0], (float) at[1], (float) at[2], 1.0F);
			}
			put(numbers, 32, (float) e[0], (float) e[1], (float) e[2], (float) t);
			put(numbers, 36, 0.0F, 0.0F, 0.0F, shadow);
			put(numbers, 40, bird == null ? 2.0F : (float) bird.grown(), look.scatter, look.heat, PhoenixModel.PIXEL);
			put(numbers, 44, look.glow, 1.0F, 0.0F, 0.0F);
			way(numbers, 48, look.keyWay);
			put(numbers, 52, look.key[0], look.key[1], look.key[2], 0.0F);
			way(numbers, 56, look.rimWay);
			put(numbers, 60, look.rim[0], look.rim[1], look.rim[2], 0.0F);
			put(numbers, 64, look.low[0], look.low[1], look.low[2], 0.0F);
			put(numbers, 68, 0.95F, 0.92F, 0.95F, 0.0F);
			return numbers;
		}

		/** Widens a piece of the picture until the middles of all boxes are in it. */
		private void surround(float[] n, float[] around) {
			Vector4f at = new Vector4f();
			Matrix4f all = new Matrix4f().set(n, 0).mul(new Matrix4f().set(n, 16));
			for (int i = 0; i < PhoenixModel.BOXES; i++) {
				int row = i * PhoenixModel.ROW;
				all.transform(MODEL.rows[row], MODEL.rows[row + 1], MODEL.rows[row + 2], 1.0F, at);
				if (at.w < 0.05F) {
					// Beside or behind the lens: it may be anywhere.
					around[0] = 0.0F;
					around[1] = 0.0F;
					around[2] = 1.0F;
					around[3] = 1.0F;
					return;
				}
				float x = at.x / at.w * 0.5F + 0.5F;
				float y = at.y / at.w * 0.5F + 0.5F;
				around[0] = Math.min(around[0], x);
				around[1] = Math.min(around[1], y);
				around[2] = Math.max(around[2], x);
				around[3] = Math.max(around[3], y);
			}
		}

		/** The numbers of the burning air, or null if there is none to be seen. */
		private float[] aura(PhoenixStory.Bird bird, float[] around) {
			double[] at = bird.at();
			double[] seen = camera.see(at[0], at[1], at[2]);
			float reach = look.auraReach * share;
			float beside = reach * height / width;
			float x0 = Math.max(0.0F, around[0] - beside);
			float y0 = Math.max(0.0F, around[1] - reach);
			float x1 = Math.min(1.0F, around[2] + beside);
			float y1 = Math.min(1.0F, around[3] + reach);
			if (look.aura <= 0.01F || seen[2] <= 0.05 || x1 <= x0 || y1 <= y0) {
				return null;
			}
			float[] numbers = new float[NUMBERS];
			float size = (float) Math.max(0.05, 1.0 / (2.0 * camera.tangent() * Math.max(0.1, seen[2]))) * share;
			put(numbers, 0, acrossOf(seen[0] / PhoenixStory.ASPECT * 0.5 + 0.5), upOf(seen[1] * 0.5 + 0.5), size, reach);
			float turn = look.auraWay / ((float) Math.PI * 2.0F);
			put(numbers, 4, turn - (float) Math.floor(turn), look.aura, 0.0F, 1.0F);
			put(numbers, 8, 0.0F, 0.0F, 0.0F, (float) t);
			put(numbers, 12, x0, y0, x1, y1);
			return numbers;
		}

		// ----- The glass -----

		private void glass(RenderTarget film) {
			if (look.shafts > 0.01F && level < 2) {
				BRIGHT.run(film, stage.glow, 0.55F, 0.0F, 0.0F, 0.0F);
				CinemaStage.SHAFTS.run(stage.glow, stage.background, acrossOf(look.shaftX), upOf(look.shaftY), look.shaftClear, look.shafts);
				FilmStage.ADD.run(stage.background, film, 1.0F, 0.0F, 0.0F, 0.0F);
			}
			if (look.bloom > 0.01F && level < 3) {
				stage.bloom(film, look.bloom);
			}
			if (look.flare > 0.01F && level < 1) {
				FilmStage.COPY.run(film, stage.background);
				CinemaStage.FLARE.run(stage.background, stage.glow, FxMath.clamp01(look.flare), 1.0F, 0.0F, 0.0F);
				FilmStage.ADD.run(stage.glow, film, 1.0F, 0.0F, 0.0F, 0.0F);
			}
		}
	}

	// ----- The passes -----

	private static void put(float[] to, int at, float x, float y, float z, float w) {
		to[at] = x;
		to[at + 1] = y;
		to[at + 2] = z;
		to[at + 3] = w;
	}

	private static void way(float[] to, int at, float[] way) {
		double[] unit = PhoenixStory.unit(way[0], way[1], way[2]);
		put(to, at, (float) unit[0], (float) unit[1], (float) unit[2], 0.0F);
	}

	private static void cubes(RenderPipeline pipeline, RenderTarget to, GpuTextureView depth, boolean first, GpuBufferSlice numbers, GpuBufferSlice own, int count) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "RNG Drop FX phoenix", to.getColorTextureView(), Optional.of(NOTHING),
				depth, first ? OptionalDouble.of(1.0) : OptionalDouble.empty())) {
			if (count > 0) {
				pass.setPipeline(pipeline);
				pass.setUniform("PhoenixNumbers", numbers);
				pass.setVertexBuffer(0, cube.slice());
				pass.setVertexBuffer(1, own);
				pass.draw(36, count, 0, 0);
			}
		}
	}

	private static void fill(RenderPipeline pipeline, RenderTarget to, float red, float green, float blue, float alpha) {
		float[] numbers = new float[NUMBERS];
		put(numbers, 0, red, green, blue, alpha);
		flat(pipeline, "FilmNumbers", numbers, null, to, 3);
	}

	private static void flat(RenderPipeline pipeline, String name, float[] numbers, RenderTarget from, RenderTarget to, int corners) {
		GpuBufferSlice block = storage.writeUniform(new Block(numbers));
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "RNG Drop FX phoenix", to.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(pipeline);
			pass.setUniform(name, block);
			if (from != null) {
				pass.bindTexture("Sampler0", from.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			}
			pass.draw(corners, 1, 0, 0);
		}
	}
}
