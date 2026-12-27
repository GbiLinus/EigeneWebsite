package dev.rngdropfx.fx;

import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import java.util.stream.IntStream;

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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * Films the Tarantula in real 3D: a cave, a spider, a cocoon and the player, all of them boxes, in the light of a lamp
 * that throws shadows and of what glows in the cocoon.
 *
 * <p>How a picture comes about:
 * <ol>
 *   <li>The cave as the lamp sees it, and as the light in the cocoon sees it: what they do not see lies in the shadow.</li>
 *   <li>At half the size where everything is and which way it looks; from that how dark the corners are.</li>
 *   <li>The boxes themselves, up to four times across the time the shutter is open, each time moved by a part of a
 *       pixel. The mean of these pictures has smooth edges, and what moves fast is smeared along its way: what is too
 *       fast for four pictures, with the help of {@link BoxSmear}.</li>
 *   <li>The air, in which the light of both lamps can be seen.</li>
 *   <li>What is not in focus gets soft, what is bright glows, and out of the light becomes a picture.</li>
 * </ol>
 *
 * <p>Up to the last step the pictures hold light as it is, without an upper end. {@code film/tarantula/render.py} takes
 * the same steps with the same shaders outside the game.
 */
final class TarantulaStudio {
	private static final Vector4f NOTHING = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);
	/** Farther than anything a lamp sees. */
	private static final Vector4f FAR = new Vector4f(1000.0F, 0.0F, 0.0F, 0.0F);
	/** Where there is nothing, see {@code tarantula_shape.fsh}. */
	private static final Vector4f EMPTY = new Vector4f(0.0F, 0.0F, 0.0F, 60.0F);
	/** The shutter stays open so long, in seconds of the film. */
	static final double SHUTTER = 1.0 / 110.0;
	/** Meanwhile the camera moves less than this, in halves of the height of the picture. */
	static final double SHAKE = 0.05;
	/** What the lamp sees is so many pixels wide and high; what the light in the cocoon sees, half as many high. */
	private static final int LAMP_SIZE = 2048;
	private static final Identifier STUFF = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "textures/film/tarantula.png");
	/** So many boxes that move there is room for per picture; there are never more, see {@code TarantulaFilmTest}. */
	static final int ACTORS = 2600;
	/** And for so many copies of those that rush past, see {@link BoxSmear}. */
	static final int COPIES = 4000;
	/** And for so many of the cave. */
	static final int CAVE = 4300;
	private static final int BYTES = BoxList.ROW * Float.BYTES;

	/**
	 * What the quality level allows.
	 *
	 * @param takes  so many pictures at most make up one
	 * @param pixels and all of them together have at most so many
	 * @param air    steps through the air
	 */
	private record Quality(int takes, double pixels, int air, boolean lens, boolean corners) {
	}

	private static final Quality[] LEVELS = {new Quality(4, 17.0E6, 28, true, true), new Quality(3, 8.5E6, 20, true, true), new Quality(2, 4.2E6, 14, false, true),
			new Quality(1, 1.1E6, 10, false, false)};
	/** How often each of so many pictures looks up a shadow. */
	private static final int[] LOOKS = {0, 8, 7, 5, 4};

	/** The same numbers as in {@link BoxList}. */
	private static final VertexFormat BOX = VertexFormat.builder(1).addAttribute("Middle", GpuFormat.RGB32_FLOAT).addAttribute("AxisX", GpuFormat.RGB32_FLOAT)
			.addAttribute("AxisY", GpuFormat.RGB32_FLOAT).addAttribute("AxisZ", GpuFormat.RGB32_FLOAT).addAttribute("Tint", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Own", GpuFormat.RG32_FLOAT).build();
	private static final RenderPipeline LAMP = solid("tarantula_lamp", "tarantula_lamp", "tarantula_far", GpuFormat.R32_FLOAT, 0).build();
	private static final RenderPipeline HEART = solid("tarantula_heart", "tarantula_heart", "tarantula_far", GpuFormat.R32_FLOAT, 0).build();
	private static final RenderPipeline SHAPE = solid("tarantula_shape", "tarantula_box", "tarantula_shape", GpuFormat.RGBA16_FLOAT, 0).build();
	private static final RenderPipeline BOXES = solid("tarantula_box", "tarantula_box", "tarantula_box", GpuFormat.RGBA16_FLOAT, 5).build();
	/** The same for the copies {@link BoxSmear} makes. A shader that throws pixels away is slower, so only these get it. */
	private static final RenderPipeline RUSHING = solid("tarantula_rushing", "tarantula_box", "tarantula_box", GpuFormat.RGBA16_FLOAT, 5).withShaderDefine("RUSHING").build();
	private static final RenderPipeline DARK = flat("tarantula_dark", "AirNumbers", GpuFormat.RGBA16_FLOAT, 1);
	private static final RenderPipeline CALM = flat("tarantula_calm", "FilmNumbers", GpuFormat.RGBA16_FLOAT, 2);
	private static final RenderPipeline SMOOTH = flat("tarantula_smooth", "FilmNumbers", GpuFormat.RGBA16_FLOAT, 1);
	private static final RenderPipeline AIR = flat("tarantula_air", "AirNumbers", GpuFormat.RGBA16_FLOAT, 3);
	private static final RenderPipeline LENS = flat("tarantula_lens", "FilmNumbers", GpuFormat.RGBA16_FLOAT, 2);
	private static final RenderPipeline DEVELOP = flat("tarantula_develop", "DevelopNumbers", GpuFormat.RGBA8_UNORM, 2);
	private static final FilmPass SOFT = new FilmPass("tarantula_soft", "film_copy", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, GpuFormat.RGBA16_FLOAT);
	private static final FilmPass DOWN = new FilmPass("tarantula_down", "tarantula_down", null, GpuFormat.RGBA16_FLOAT);
	private static final FilmPass UP = new FilmPass("tarantula_up", "tarantula_up", BlendFunction.ADDITIVE, GpuFormat.RGBA16_FLOAT);

	private static DynamicUniformStorage<FilmBoxes.Block> storage;
	/** The boxes of one frame: those that move, once for each picture, and after them those of the cave that are seen. */
	private static MappableRingBuffer boxes;
	/** All boxes of the cave, for the lamps. */
	private static GpuBuffer cave;
	private static final BoxSight SIGHT = new BoxSight(CAVE);
	private static final BoxSmear SMEAR = new BoxSmear();
	/** What moves at the moments one picture is made of, and at the one where the shutter opened. */
	private static final BoxSmear.Moment[] MOMENTS = IntStream.rangeClosed(0, LEVELS[0].takes()).mapToObj(i -> new BoxSmear.Moment()).toArray(BoxSmear.Moment[]::new);
	private static TarantulaActors actors;
	private static boolean slim;

	private static TextureTarget lamp;
	private static TextureTarget heart;
	private static TextureTarget shape;
	/** Two pictures of half the size for one step after the other. */
	private static TextureTarget first;
	private static TextureTarget second;
	private static TextureTarget one;
	private static TextureTarget sum;
	private static final TextureTarget[] GLOW = new TextureTarget[7];

	private TarantulaStudio() {
	}

	private static BindGroupLayout layout(String numbers, int pictures) {
		BindGroupLayout.Builder layout = BindGroupLayout.builder().withUniform(numbers, UniformType.UNIFORM_BUFFER);
		for (int i = 0; i < pictures; i++) {
			layout = layout.withSampler("Sampler" + i);
		}
		return layout.build();
	}

	/** Boxes that hide each other. */
	private static RenderPipeline.Builder solid(String name, String vertex, String fragment, GpuFormat format, int pictures) {
		return RenderPipeline.builder()
				.withLocation(id("pipeline/" + name))
				.withVertexShader(id("core/" + vertex))
				.withFragmentShader(id("core/" + fragment))
				.withBindGroupLayout(layout("CaveNumbers", pictures))
				.withVertexBinding(0, FilmBoxes.CUBE)
				.withVertexBinding(1, BOX)
				.withColorTargetState(new ColorTargetState(Optional.empty(), format, ColorTargetState.WRITE_ALL))
				.withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN, true))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withCull(true);
	}

	/** A step that makes a whole picture out of others. */
	private static RenderPipeline flat(String name, String numbers, GpuFormat format, int pictures) {
		return RenderPipeline.builder()
				.withLocation(id("pipeline/" + name))
				.withVertexShader(id("core/film"))
				.withFragmentShader(id("core/" + name))
				.withBindGroupLayout(layout(numbers, pictures))
				.withColorTargetState(new ColorTargetState(Optional.empty(), format, ColorTargetState.WRITE_ALL))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withCull(false)
				.build();
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, path);
	}

	/** The shaders of its own besides its steps, for {@link FilmWarmUp}. */
	static List<RenderPipeline> shaders() {
		return List.of(LAMP, HEART, SHAPE, BOXES, RUSHING, DARK, CALM, SMOOTH, AIR, LENS, DEVELOP);
	}

	/** Whether the graphics card takes everything the film cannot do without. */
	static boolean works() {
		return FilmStage.works(LAMP, HEART, SHAPE, BOXES, RUSHING, DARK, CALM, SMOOTH, AIR, LENS, DEVELOP) && FilmPass.works(FilmStage.MEAN, SOFT, DOWN, UP);
	}

	/** Reads the picture of the materials; it takes a moment the first time. */
	static void warmUp() {
		Minecraft.getInstance().getTextureManager().getTexture(STUFF);
	}

	/**
	 * Makes the picture of a moment.
	 *
	 * @param frame where the stage of 320 × 180 units lies on the whole screen
	 * @param t     the moment of the story, see {@link TarantulaStory}
	 * @param glow  the light in the cocoon
	 * @param shown how big the picture is shown, 1 if it is as big as the window of the game
	 * @param drop  draws the drop over the finished picture, in GUI units
	 */
	static RenderTarget shoot(FilmStage stage, SceneFrame frame, double t, TarantulaStory.Glow glow, int level, float shown, Consumer<GuiGraphicsExtractor> drop) {
		if (storage == null) {
			storage = new DynamicUniformStorage<>("RNG Drop FX tarantula numbers", TarantulaTake.NUMBERS * Float.BYTES, 24);
			boxes = new MappableRingBuffer(() -> "RNG Drop FX tarantula", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
					(LEVELS[0].takes() * (ACTORS + COPIES) + TarantulaCave.set().count) * BYTES);
		}
		try {
			new Take(stage, frame, t, glow, LEVELS[Math.min(level, LEVELS.length - 1)], shown).shoot();
			stage.draw(stage.film, drop);
			return stage.film;
		} finally {
			storage.endFrame();
			boxes.rotate();
		}
	}

	/** Gives the memory of its pictures back; the next film makes new ones. */
	static void close() {
		for (TextureTarget target : Arrays.asList(lamp, heart, shape, first, second, one, sum)) {
			free(target);
		}
		lamp = heart = shape = first = second = one = sum = null;
		for (int i = 0; i < GLOW.length; i++) {
			free(GLOW[i]);
			GLOW[i] = null;
		}
	}

	private static void free(TextureTarget target) {
		if (target != null) {
			target.destroyBuffers();
		}
	}

	/** A picture that is read by a step, point by point or smoothly between its points. */
	private record Seen(GpuTextureView view, FilterMode filter) {
		static Seen soft(RenderTarget target) {
			return new Seen(target.getColorTextureView(), FilterMode.LINEAR);
		}

		static Seen sharp(RenderTarget target) {
			return new Seen(target.getColorTextureView(), FilterMode.NEAREST);
		}

		static Seen texture(Identifier name) {
			return new Seen(Minecraft.getInstance().getTextureManager().getTexture(name).getTextureView(), FilterMode.NEAREST);
		}
	}

	/** Some of the boxes in a buffer. */
	private record Part(GpuBufferSlice rows, int count) {
	}

	/** One finished picture in the making. */
	private static final class Take {
		private final FilmStage stage;
		private final double t;
		private final TarantulaStory.Glow glow;
		private final Quality quality;
		private final TarantulaStory.Light light;
		private final PhoenixStory.Camera camera;
		private final int width;
		private final int height;
		private final int takes;
		/** What the camera sees above its middle: more than the story says if the screen is higher than the stage. */
		private final double tangent;
		private final boolean zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
		private final Part[] moving;
		/** The copies of those that rush past. */
		private final Part[] rushing;
		/** Those that throw shadows, where they are at this moment. */
		private Part thick;
		/** Whether something rushes past; and the part of the picture in which it does, see {@link BoxSmear}. */
		private boolean fast;
		private double left = 1.0;
		private double low = 1.0;
		private double right = -1.0;
		private double up = -1.0;
		private Part seen;

		Take(FilmStage stage, SceneFrame frame, double t, TarantulaStory.Glow glow, Quality quality, float shown) {
			this.stage = stage;
			this.t = t;
			this.glow = glow;
			this.quality = quality;
			this.light = TarantulaStory.light(t, glow);
			this.camera = TarantulaStory.camera(t);
			double wide = Math.max(64.0, stage.film.width * (double) Math.min(1.0F, shown));
			double high = Math.max(36.0, stage.film.height * (double) Math.min(1.0F, shown));
			this.takes = (int) Math.max(1.0, Math.min(quality.takes(), Math.floor(quality.pixels() / (wide * high))));
			double size = Math.min(1.0, Math.sqrt(quality.pixels() / (wide * high)));
			this.width = (int) Math.round(wide * size);
			this.height = (int) Math.round(high * size);
			this.tangent = camera.tangent() / (SceneFrame.HEIGHT * frame.scale / stage.guiHeight());
			this.moving = new Part[takes];
			this.rushing = new Part[takes];
		}

		void shoot() {
			targets();
			build();
			double cut = TarantulaStory.cut(t);
			lamps();
			int looks = LOOKS[takes];
			double dark = quality.corners() ? 1.0 : 0.0;
			float[] numbers = TarantulaTake.cave(light, camera, t, width, height, tangent, 0.0, 0.0, looks, 0, dark, zeroToOne);
			cubes(SHAPE, shape, Optional.of(EMPTY), write(numbers), List.of(), thick, seen);
			GpuBufferSlice air = write(TarantulaTake.air(light, camera, t, width, height, tangent, quality.air()));
			if (quality.corners()) {
				step(DARK, "AirNumbers", air, first, Seen.soft(shape));
				step(CALM, "FilmNumbers", write(1.0F / shape.width, 1.0F / shape.height, 12.0F, 0.0F), second, Seen.soft(first), Seen.soft(shape));
			}
			Seen stuff = Seen.texture(STUFF);
			List<Seen> pictures = List.of(stuff, Seen.sharp(lamp), Seen.sharp(heart), quality.corners() ? Seen.soft(second) : stuff,
					Seen.texture(Sprites.skinTexture(Sprites.playerSkin())));
			TextureTarget mean = takes > 1 ? sum : one;
			if (takes > 1) {
				RenderSystem.getDevice().createCommandEncoder().clearColorTexture(sum.getColorTexture(), NOTHING);
			}
			Vector4f fog = new Vector4f((float) light.dark[0], (float) light.dark[1], (float) light.dark[2], 1.0F);
			for (int i = 0; i < takes; i++) {
				// Around the middle of each pixel, and each a little earlier than the one before.
				double r = takes == 1 ? 0.0 : Math.sqrt((i + 0.5) / takes) * 0.62;
				double a = i * 2.39996323 + 0.6;
				PhoenixStory.Camera from = i == 0 ? camera : TarantulaStory.camera(Math.max(cut, t - SHUTTER * i / takes), t);
				numbers = TarantulaTake.cave(light, from, t, width, height, tangent, 2.0 * r * Math.cos(a) / width, 2.0 * r * Math.sin(a) / height, looks, i, dark, zeroToOne);
				GpuBufferSlice written = write(numbers);
				cubes(BOXES, one, Optional.of(fog), written, pictures, moving[i], seen);
				if (rushing[i].count() > 0) {
					cubes(RUSHING, one, Optional.empty(), written, pictures, rushing[i]);
				}
				if (takes > 1) {
					FilmStage.MEAN.run(one, sum, 1.0F / takes, 0.0F, 0.0F, 0.0F);
				}
			}
			if (fast) {
				step(SMOOTH, "FilmNumbers", write(1.0F / width, 1.0F / height, 0.999F, 0.0F), one, rush(8), Seen.sharp(sum));
				step(SMOOTH, "FilmNumbers", write(3.0F / width, 3.0F / height, 0.9F, 1.0F), sum, rush(5), Seen.sharp(one));
			}
			step(AIR, "AirNumbers", air, first, Seen.soft(shape), Seen.sharp(lamp), Seen.sharp(heart));
			step(CALM, "FilmNumbers", write(1.0F / shape.width, 1.0F / shape.height, 3.0F, 0.0F), second, Seen.soft(first), Seen.soft(shape));
			FilmStage.MEAN.run(second, mean, 1.0F, 0.0F, 0.0F, 0.0F);
			if (quality.lens() && light.focus > 0.0 && light.soft > 0.0) {
				// Half as big first, then soft, then without the grain of that.
				step(CALM, "FilmNumbers", write(1.0F / width, 1.0F / height, 3.0F, 0.0F), first, Seen.soft(mean), Seen.soft(shape));
				step(LENS, "FilmNumbers", write((float) light.focus, (float) light.soft, (float) width / height, (float) light.deep), second, Seen.soft(first), Seen.sharp(shape));
				step(CALM, "FilmNumbers", write(1.0F / shape.width, 1.0F / shape.height, 3.0F, 0.0F), first, Seen.soft(second), Seen.soft(shape));
				SOFT.run(first, mean);
			}
			develop(mean);
		}

		private void targets() {
			int halfWide = Math.max(1, width / 2);
			int halfHigh = Math.max(1, height / 2);
			lamp = FilmBoxes.sized(lamp, "tarantula lamp", LAMP_SIZE, LAMP_SIZE, true, GpuFormat.R32_FLOAT);
			heart = FilmBoxes.sized(heart, "tarantula heart", LAMP_SIZE, LAMP_SIZE / 2, true, GpuFormat.R32_FLOAT);
			shape = FilmBoxes.sized(shape, "tarantula shape", halfWide, halfHigh, true, GpuFormat.RGBA16_FLOAT);
			first = FilmBoxes.sized(first, "tarantula first", halfWide, halfHigh, false, GpuFormat.RGBA16_FLOAT);
			second = FilmBoxes.sized(second, "tarantula second", halfWide, halfHigh, false, GpuFormat.RGBA16_FLOAT);
			one = FilmBoxes.sized(one, "tarantula one", width, height, true, GpuFormat.RGBA16_FLOAT);
			if (takes > 1) {
				sum = FilmBoxes.sized(sum, "tarantula sum", width, height, false, GpuFormat.RGBA16_FLOAT);
			}
		}

		/** Puts everything where it is at this moment, and hands the boxes to the graphics card. */
		private void build() {
			boolean thin = Sprites.slim(Sprites.playerSkin());
			if (actors == null || slim != thin) {
				slim = thin;
				actors = new TarantulaActors(thin);
			}
			for (int i = 0; i < takes; i++) {
				moment(i);
			}
			double wide = tangent * width / height;
			fast = takes > 1 && SMEAR.smear(MOMENTS[0], MOMENTS[1], camera, wide, tangent, ACTORS + COPIES);
			if (fast) {
				moment(takes);
			}
			for (int i = 0; i < takes; i++) {
				if (fast && (i == 0 || SMEAR.smear(MOMENTS[i], MOMENTS[i + 1], camera, wide, tangent, ACTORS + COPIES))) {
					hand(i, SMEAR.rows, SMEAR.hidden, SMEAR.solid, SMEAR.still, SMEAR.count);
					left = Math.min(left, SMEAR.left);
					low = Math.min(low, SMEAR.low);
					right = Math.max(right, SMEAR.right);
					up = Math.max(up, SMEAR.up);
				} else {
					hand(i, MOMENTS[i].rows, 0, MOMENTS[i].solid, MOMENTS[i].count, MOMENTS[i].count);
				}
			}
			BoxList set = TarantulaCave.set();
			if (cave == null) {
				java.nio.ByteBuffer all = java.nio.ByteBuffer.allocateDirect(set.count * BYTES).order(ByteOrder.nativeOrder());
				all.asFloatBuffer().put(set.rows, 0, set.count * BoxList.ROW);
				cave = RenderSystem.getDevice().createBuffer(() -> "RNG Drop FX tarantula cave", GpuBuffer.USAGE_VERTEX, all);
			}
			// While the shutter is open the camera moves a little.
			int count = SIGHT.seen(set.rows, 0, set.count, camera, wide, tangent, 0.35);
			seen = part(LEVELS[0].takes(), 0, count);
			if (count > 0) {
				try (GpuBufferSlice.MappedView view = seen.rows().map(false, true)) {
					put(view.data().order(ByteOrder.nativeOrder()).asFloatBuffer(), set.rows, count);
				}
			}
		}

		/** The part of the picture in which something rushes past: left, low, width and height, and so many pixels more around it. */
		private int[] rush(int more) {
			// The camera is not everywhere the same while the shutter is open.
			int x = (int) Math.max(0.0, Math.floor(((left + 1.0) * width - height * SHAKE) / 2.0) - more);
			int y = (int) Math.max(0.0, Math.floor((low + 1.0 - SHAKE) * height / 2.0) - more);
			int toX = (int) Math.min(width, Math.ceil(((right + 1.0) * width + height * SHAKE) / 2.0) + more);
			int toY = (int) Math.min(height, Math.ceil((up + 1.0 + SHAKE) * height / 2.0) + more);
			return new int[] {x, y, Math.max(1, toX - x), Math.max(1, toY - y)};
		}

		/** Builds what moves as it is in one of the pictures; the one after the last is the moment at which the shutter opens. */
		private void moment(int i) {
			BoxList all = actors.build(Math.max(TarantulaStory.cut(t), t - SHUTTER * i / takes), t, glow);
			all.count = Math.min(all.count, ACTORS);
			MOMENTS[i].take(all, Math.min(actors.solid, all.count));
		}

		/** Hands the boxes of one picture to the graphics card, see {@link BoxSmear}; in each stretch the near ones come first. */
		private void hand(int i, float[] rows, int hidden, int solid, int still, int count) {
			try (GpuBufferSlice.MappedView view = part(i, 0, count).rows().map(false, true)) {
				FloatBuffer to = view.data().order(ByteOrder.nativeOrder()).asFloatBuffer();
				put(to, rows, SIGHT.near(rows, 0, hidden, camera.eye()));
				put(to, rows, SIGHT.near(rows, hidden, solid, camera.eye()));
				put(to, rows, SIGHT.near(rows, solid, still, camera.eye()));
				put(to, rows, SIGHT.near(rows, still, count, camera.eye()));
			}
			moving[i] = part(i, hidden, still);
			rushing[i] = part(i, still, count);
			if (i == 0) {
				thick = part(i, 0, solid);
			}
		}

		/** A stretch of the boxes of one picture; those of the cave come after the last picture. */
		private static Part part(int picture, int from, int until) {
			long start = (long) picture * (ACTORS + COPIES) + from;
			return new Part(boxes.currentBuffer().slice(start * BYTES, (long) Math.max(1, until - from) * BYTES), until - from);
		}

		private static void put(FloatBuffer to, float[] rows, int count) {
			for (int i = 0; i < count; i++) {
				to.put(rows, SIGHT.order[i] * BoxList.ROW, BoxList.ROW);
			}
		}

		/** How far each lamp sees in every direction. */
		private void lamps() {
			Part all = new Part(cave.slice(), TarantulaCave.set().count);
			cubes(LAMP, lamp, Optional.of(FAR), write(TarantulaTake.lamp(light, zeroToOne)), List.of(), all, thick);
			if (light.warm[0] > 0.001) {
				cubes(HEART, heart, Optional.of(FAR), write(TarantulaTake.heart(light, -1.0)), List.of(), all, thick);
				cubes(HEART, heart, Optional.empty(), write(TarantulaTake.heart(light, 1.0)), List.of(), all, thick);
			}
		}

		/** The glow around what is bright, and the picture that is made of the light. */
		private void develop(TextureTarget mean) {
			int steps = Math.clamp(Math.round((float) (Math.log(height / 17.0) / Math.log(2.0))), 4, GLOW.length);
			int wide = width;
			int high = height;
			RenderTarget last = mean;
			for (int i = 0; i < steps; i++) {
				wide = Math.max(1, wide / 2);
				high = Math.max(1, high / 2);
				GLOW[i] = FilmBoxes.sized(GLOW[i], "tarantula glow " + i, wide, high, false, GpuFormat.RGBA16_FLOAT);
				DOWN.run(last, GLOW[i], 1.0F / last.width, 1.0F / last.height, i == 0 ? 0.9F : 0.0F, 0.0F);
				last = GLOW[i];
			}
			for (int i = steps - 1; i > 0; i--) {
				UP.run(GLOW[i], GLOW[i - 1], 1.0F / GLOW[i].width, 1.0F / GLOW[i].height, 0.85F, 0.0F);
			}
			if (!RngConfig.get().screenFlash) {
				light.white *= 0.25;
				light.exposure = Math.min(light.exposure, 1.35);
			}
			// A small picture has fewer steps, and must not glow less.
			light.bloom *= (1.0 - Math.pow(0.85, 6)) / (1.0 - Math.pow(0.85, steps));
			step(DEVELOP, "DevelopNumbers", write(TarantulaTake.develop(light, t, width, height)), stage.film, Seen.soft(mean), Seen.soft(GLOW[0]));
		}
	}

	// ----- The passes -----

	private static GpuBufferSlice write(float... numbers) {
		return storage.writeUniform(new FilmBoxes.Block(numbers.length == TarantulaTake.NUMBERS ? numbers : Arrays.copyOf(numbers, TarantulaTake.NUMBERS)));
	}

	/**
	 * Draws boxes.
	 *
	 * @param clear what the picture is filled with before; empty to draw on what is there
	 */
	private static void cubes(RenderPipeline pipeline, RenderTarget to, Optional<Vector4fc> clear, GpuBufferSlice numbers, List<Seen> pictures, Part... parts) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "RNG Drop FX tarantula", to.getColorTextureView(), clear,
				to.getDepthTextureView(), clear.isPresent() ? OptionalDouble.of(1.0) : OptionalDouble.empty())) {
			pass.setPipeline(pipeline);
			pass.setUniform("CaveNumbers", numbers);
			bind(pass, pictures);
			pass.setVertexBuffer(0, FilmBoxes.cube());
			for (Part part : parts) {
				if (part.count() > 0) {
					pass.setVertexBuffer(1, part.rows());
					pass.draw(FilmBoxes.CORNERS, part.count(), 0, 0);
				}
			}
		}
	}

	private static void step(RenderPipeline pipeline, String name, GpuBufferSlice numbers, RenderTarget to, Seen... pictures) {
		step(pipeline, name, numbers, to, null, pictures);
	}

	/** @param part of the picture that is worked on, or null for all of it; the rest stays as it was */
	private static void step(RenderPipeline pipeline, String name, GpuBufferSlice numbers, RenderTarget to, int[] part, Seen... pictures) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "RNG Drop FX tarantula", to.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(pipeline);
			pass.setUniform(name, numbers);
			if (part != null) {
				pass.enableScissor(part[0], part[1], part[2], part[3]);
			}
			bind(pass, List.of(pictures));
			pass.draw(3, 1, 0, 0);
		}
	}

	private static void bind(RenderPass pass, List<Seen> pictures) {
		for (int i = 0; i < pictures.size(); i++) {
			pass.bindTexture("Sampler" + i, pictures.get(i).view(), RenderSystem.getSamplerCache().getClampToEdge(pictures.get(i).filter()));
		}
	}
}
