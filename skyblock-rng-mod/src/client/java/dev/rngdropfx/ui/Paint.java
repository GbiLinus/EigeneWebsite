package dev.rngdropfx.ui;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rngdropfx.RngDropFxClient;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Draws everything of this mod that is not text or an item: filled rectangles, slanted shapes, the pictures
 * baked in Blender (see {@link Atlas}) and pieces of the game's textures.
 *
 * <p>The game's GUI makes one element of every rectangle. For each new element it looks for the lowest layer
 * where nothing below is covered, by comparing it with the ones before; a HUD panel of a hundred rectangles or
 * a scene of a thousand shapes spends most of its time there. Here one element holds as many shapes as
 * possible: a <em>batch</em>. A shape joins the open batch as long as nothing the game drew since then (a
 * text, an item) lies under it, so the picture is the same as if each were drawn in order.
 *
 * <p>All shapes and baked pictures share one pipeline: rectangles use a white spot of the baked picture sheet,
 * and light that adds to what is below is a colour without cover (premultiplied alpha). So they mix freely in
 * one batch. The arrays behind a batch are used again in later frames; drawing allocates next to nothing.
 *
 * <p>Whether something was drawn in between is told by {@code GuiRenderStateMixin}. Should it not be there,
 * every shape gets a batch of its own: slower, but the same picture.
 */
public final class Paint {
	/** Shapes and baked pictures: the colours already multiplied with their alpha, whichever way round the corners go. */
	private static final RenderPipeline BAKED = pipeline("paint_baked", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
	/** Wet paint: a baked picture of its light and gloss, coloured by the corners. */
	private static final RenderPipeline WET = pipeline("paint_wet", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA,
			Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/paint_wet"));
	/** Pieces of ordinary textures, their colours not multiplied. */
	private static final RenderPipeline TEXTURED = pipeline("paint_textured", BlendFunction.TRANSLUCENT);
	/** How many things drawn in between are remembered; with more, a new batch starts. */
	private static final int MAX_BETWEEN = 96;

	private static final MethodHandle STATE;
	private static final MethodHandle SCISSOR;

	static {
		MethodHandle state;
		MethodHandle scissor;
		try {
			MethodHandles.Lookup lookup = MethodHandles.lookup();
			Field stateField = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
			stateField.setAccessible(true);
			Field stackField = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
			stackField.setAccessible(true);
			Method peek = stackField.getType().getDeclaredMethod("peek");
			peek.setAccessible(true);
			state = lookup.unreflectGetter(stateField).asType(MethodType.methodType(GuiRenderState.class, GuiGraphicsExtractor.class));
			scissor = MethodHandles.filterReturnValue(lookup.unreflectGetter(stackField), lookup.unreflect(peek))
					.asType(MethodType.methodType(ScreenRectangle.class, GuiGraphicsExtractor.class));
		} catch (ReflectiveOperationException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Shapes are drawn one by one: the GUI render state is not reachable", e);
			state = null;
			scissor = null;
		}
		STATE = state;
		SCISSOR = scissor;
	}

	/**
	 * Draws a texture that is no picture of the {@link Atlas} (a film the mod shot itself) in a colour, or partly clear.
	 *
	 * @return false if the GUI's render state is not reachable; then nothing was drawn
	 */
	public static boolean picture(GuiGraphicsExtractor graphics, TextureSetup texture, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1, int argb) {
		if (STATE == null) {
			return false;
		}
		try {
			GuiRenderState state = (GuiRenderState) STATE.invokeExact(graphics);
			ScreenRectangle scissor = (ScreenRectangle) SCISSOR.invokeExact(graphics);
			state.addGuiElement(new BlitRenderState(RenderPipelines.GUI_TEXTURED, texture, new Matrix3x2f(graphics.pose()), x0, y0, x1, y1, u0, u1, v0, v1, argb, scissor));
			return true;
		} catch (Throwable e) {
			return false;
		}
	}

	/**
	 * Adds an element of the mod's own; it gets what of the screen may be drawn on (null for all).
	 *
	 * @return false if the GUI's render state is not reachable; then nothing was drawn
	 */
	public static boolean element(GuiGraphicsExtractor graphics, java.util.function.Function<ScreenRectangle, GuiElementRenderState> element) {
		if (STATE == null) {
			return false;
		}
		try {
			GuiRenderState state = (GuiRenderState) STATE.invokeExact(graphics);
			ScreenRectangle scissor = (ScreenRectangle) SCISSOR.invokeExact(graphics);
			state.addGuiElement(element.apply(scissor));
			return true;
		} catch (Throwable e) {
			return false;
		}
	}

	// ----- The open batch (render thread only) -----

	private static Batch open;
	private static boolean adding;
	/** Set once the mixin has reported an element: only then is it known what was drawn in between. */
	private static boolean watched;
	private static final float[] BETWEEN = new float[MAX_BETWEEN * 4];
	private static int between;
	private static final Map<Identifier, Region> BLOCKS = new HashMap<>();
	private static TextureAtlas blockSheet;
	private static GpuTextureView blockView;
	private static TextureSetup blockTexture;
	private static final List<Batch> LIVE = new ArrayList<>();
	private static final List<Batch> FREE = new ArrayList<>();

	/** The four corners of the shape being drawn, on the screen: x, y pairs. */
	private static final float[] C = new float[8];
	private static float minX;
	private static float minY;
	private static float maxX;
	private static float maxY;

	private Paint() {
	}

	private static RenderPipeline pipeline(String name, BlendFunction blend) {
		return pipeline(name, blend, Identifier.withDefaultNamespace("core/position_tex_color"));
	}

	private static RenderPipeline pipeline(String name, BlendFunction blend, Identifier fragmentShader) {
		return RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/" + name))
				.withBindGroupLayout(BindGroupLayouts.GLOBALS)
				.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
				.withVertexShader("core/position_tex_color")
				.withFragmentShader(fragmentShader)
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				.withColorTargetState(new ColorTargetState(blend))
				.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withCull(false)
				.build();
	}

	/** Prepares the pipelines before the first drop, so it does not stutter. Render thread. */
	public static void warmUp() {
		RenderSystem.getDevice().precompilePipeline(BAKED);
		RenderSystem.getDevice().precompilePipeline(TEXTURED);
	}

	/** The same for wet paint, once its first sheet is there. */
	static void warmUpWet() {
		RenderSystem.getDevice().precompilePipeline(WET);
	}

	// ----- Told by the mixin -----

	/** Something is about to be added to a GUI state: a text, an item, a rectangle of the game or a batch. */
	public static void onElement(GuiRenderState state, ScreenRectangle bounds) {
		watched = true;
		if (adding || open == null || open.state != state || bounds == null) {
			return;
		}
		if (between >= MAX_BETWEEN) {
			open = null;
			return;
		}
		int i = between++ * 4;
		BETWEEN[i] = bounds.left();
		BETWEEN[i + 1] = bounds.top();
		BETWEEN[i + 2] = bounds.right();
		BETWEEN[i + 3] = bounds.bottom();
	}

	/** A new stratum begins (or the blur): nothing may join what lies below it. */
	public static void onStratum(GuiRenderState state) {
		if (open != null && open.state == state) {
			open = null;
		}
	}

	/** The state was drawn and is empty again: its batches are free. */
	public static void onReset(GuiRenderState state) {
		onStratum(state);
		for (int i = LIVE.size() - 1; i >= 0; i--) {
			Batch batch = LIVE.get(i);
			if (batch.state == state) {
				LIVE.set(i, LIVE.get(LIVE.size() - 1));
				LIVE.remove(LIVE.size() - 1);
				batch.release();
				if (FREE.size() < 256) {
					FREE.add(batch);
				}
			}
		}
	}

	// ----- Rectangles and slanted shapes -----

	/** A filled rectangle, like the game's own. */
	public static void fill(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int argb) {
		rect(graphics, x1, y1, x2, y2, argb, argb, argb, argb);
	}

	/** A filled rectangle between any two corners, not only whole pixels. */
	public static void rect(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, int argb) {
		rect(graphics, x1, y1, x2, y2, argb, argb, argb, argb);
	}

	/** A rectangle whose colour runs from the top to the bottom. */
	public static void fillGradient(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int top, int bottom) {
		rect(graphics, x1, y1, x2, y2, top, top, bottom, bottom);
	}

	/** A rectangle whose colour runs from the left to the right. */
	public static void fillAcross(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, int left, int right) {
		rect(graphics, x1, y1, x2, y2, left, right, right, left);
	}

	private static void rect(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, int topLeft, int topRight, int bottomRight,
			int bottomLeft) {
		quad(graphics, x1, y1, x2, y1, x2, y2, x1, y2, topLeft, topRight, bottomRight, bottomLeft);
	}

	/** A four-cornered shape in one colour, its corners in order around it. */
	public static void quad(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int argb) {
		quad(graphics, x1, y1, x2, y2, x3, y3, x4, y4, argb, argb, argb, argb);
	}

	/** A triangle in one colour. */
	public static void triangle(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
		quad(graphics, x1, y1, x2, y2, x3, y3, x3, y3, argb, argb, argb, argb);
	}

	/** A four-cornered shape with a colour at each corner. */
	public static void quad(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int c1,
			int c2, int c3, int c4) {
		if (((c1 | c2 | c3 | c4) >>> 24) == 0 || !place(graphics, x1, y1, x2, y2, x3, y3, x4, y4)) {
			return;
		}
		Batch batch = join(graphics, null);
		if (batch != null) {
			int k = batch.quad();
			float u = batch.whiteU;
			float v = batch.whiteV;
			batch.uv(k, u, v, u, v, u, v, u, v);
			batch.colors(k, premultiply(c1), premultiply(c2), premultiply(c3), premultiply(c4));
		}
	}

	// ----- Baked pictures -----

	/** A baked picture stretched to the rectangle, tinted. */
	public static void sprite(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float x1, float y1, float x2, float y2, int argb) {
		sprite(graphics, sprite, x1, y1, x2, y1, x2, y2, x1, y2, premultiply(argb));
	}

	/** Like {@link #sprite}, its tint running from {@code left} to {@code right}. */
	public static void spriteAcross(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float x1, float y1, float x2, float y2, int left, int right) {
		sprite(graphics, sprite, x1, y1, x2, y1, x2, y2, x1, y2, premultiply(left), premultiply(right));
	}

	/**
	 * A film that starts over again and again, {@code cycles} films in. The next picture is faded in over each, so a
	 * slow film does not jump from one to the next.
	 */
	public static void film(GuiGraphicsExtractor graphics, Atlas.Flipbook book, float cycles, float x1, float y1, float x2, float y2, int argb) {
		sprite(graphics, book.loop(cycles), x1, y1, x2, y2, argb);
		float next = book.toNext(cycles);
		if (book.length() > 1 && next > 0.02F) {
			sprite(graphics, book.next(cycles), x1, y1, x2, y2, Math.round((argb >>> 24) * next) << 24 | argb & 0xFFFFFF);
		}
	}

	/** Like {@link #sprite}, but as light: it brightens what is below instead of covering it. */
	public static void light(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float x1, float y1, float x2, float y2, int argb) {
		sprite(graphics, sprite, x1, y1, x2, y1, x2, y2, x1, y2, glow(argb));
	}

	/** A baked picture around a point, {@code size} wide and high, turned by {@code angle} (radians). */
	public static void sprite(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float cx, float cy, float width, float height, float angle, int argb,
			boolean light) {
		float hx = width / 2.0F;
		float hy = height / 2.0F;
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		float ax = cos * hx;
		float ay = sin * hx;
		float bx = -sin * hy;
		float by = cos * hy;
		sprite(graphics, sprite, cx - ax - bx, cy - ay - by, cx + ax - bx, cy + ay - by, cx + ax + bx, cy + ay + by, cx - ax + bx, cy - ay + by,
				light ? glow(argb) : premultiply(argb));
	}

	/** A baked picture on a four-cornered shape: its top left, top right, bottom right and bottom left corner. */
	public static void sprite(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float x1, float y1, float x2, float y2, float x3, float y3, float x4,
			float y4, int premultiplied) {
		sprite(graphics, sprite, x1, y1, x2, y2, x3, y3, x4, y4, premultiplied, premultiplied);
	}

	private static void sprite(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, float x1, float y1, float x2, float y2, float x3, float y3, float x4,
			float y4, int left, int right) {
		if (sprite == null || (left | right) == 0) {
			return;
		}
		// Only the part of the picture that is not empty is drawn.
		float l = sprite.left();
		float t = sprite.top();
		float r = sprite.right();
		float b = sprite.bottom();
		if (l >= r || t >= b || !place(graphics, inside(x1, x2, x3, x4, l, t), inside(y1, y2, y3, y4, l, t), inside(x1, x2, x3, x4, r, t),
				inside(y1, y2, y3, y4, r, t), inside(x1, x2, x3, x4, r, b), inside(y1, y2, y3, y4, r, b), inside(x1, x2, x3, x4, l, b),
				inside(y1, y2, y3, y4, l, b))) {
			return;
		}
		if (left != right) {
			int from = left;
			left = between(from, right, l);
			right = between(from, right, r);
		}
		TextureSetup page = sprite.page().texture();
		if (page == null) {
			return;
		}
		Batch batch = join(graphics, sprite.page());
		if (batch != null) {
			int k = batch.quad();
			batch.uv(k, sprite.u0(), sprite.v0(), sprite.u1(), sprite.v0(), sprite.u1(), sprite.v1(), sprite.u0(), sprite.v1());
			batch.colors(k, left, right, right, left);
		}
	}

	/** A place within a four-cornered shape, {@code u} across and {@code v} down, from the values at its corners. */
	private static float inside(float a, float b, float c, float d, float u, float v) {
		float above = a + (b - a) * u;
		float below = d + (c - d) * u;
		return above + (below - above) * v;
	}

	/** A colour between two others, each channel by itself. */
	static int between(int from, int to, float f) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int a = from >>> shift & 0xFF;
			int b = to >>> shift & 0xFF;
			out |= Math.round(a + (b - a) * f) << shift;
		}
		return out;
	}

	// ----- Pieces of ordinary textures -----

	/**
	 * A piece of a texture of the game or a resource pack: the region ({@code u}, {@code v}, {@code w} × {@code h})
	 * in texels, one texel one unit, its top left corner at ({@code x}, {@code y}).
	 */
	public static void texture(GuiGraphicsExtractor graphics, Identifier texture, int textureWidth, int textureHeight, float u, float v, int w, int h,
			float x, float y, int argb) {
		texture(graphics, texture, textureWidth, textureHeight, u, v, w, h, x, y, argb, argb, argb, argb);
	}

	/** Like the other {@code texture}, with a colour for each corner: top left, top right, bottom right, bottom left. */
	public static void texture(GuiGraphicsExtractor graphics, Identifier texture, int textureWidth, int textureHeight, float u, float v, int w, int h,
			float x, float y, int c1, int c2, int c3, int c4) {
		if (((c1 | c2 | c3 | c4) >>> 24) == 0 || !place(graphics, x, y, x + w, y, x + w, y + h, x, y + h)) {
			return;
		}
		Region region = block(texture);
		if (region != Region.NONE) {
			Batch batch = join(graphics, Region.class);
			if (batch != null) {
				int k = batch.quad();
				float du = (region.u1 - region.u0) / textureWidth;
				float dv = (region.v1 - region.v0) / textureHeight;
				float u0 = region.u0 + u * du;
				float v0 = region.v0 + v * dv;
				float u1 = u0 + w * du;
				float v1 = v0 + h * dv;
				batch.uv(k, u0, v0, u1, v0, u1, v1, u0, v1);
				batch.colors(k, c1, c2, c3, c4);
			}
			return;
		}
		AbstractTexture found = Minecraft.getInstance().getTextureManager().getTexture(texture);
		Batch batch = join(graphics, found);
		if (batch != null) {
			int k = batch.quad();
			float u0 = u / textureWidth;
			float v0 = v / textureHeight;
			float u1 = (u + w) / textureWidth;
			float v1 = (v + h) / textureHeight;
			batch.uv(k, u0, v0, u1, v0, u1, v1, u0, v1);
			batch.colors(k, c1, c2, c3, c4);
		}
	}

	/**
	 * A piece of a texture on a four-cornered shape: its top left, top right, bottom right and bottom left corner,
	 * each with its own tint. The region is in texels, like in {@link #texture}, but may be parts of texels.
	 */
	public static void texture(GuiGraphicsExtractor graphics, Identifier texture, int textureWidth, int textureHeight, float u0, float v0, float u1,
			float v1, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int c1, int c2, int c3, int c4) {
		if (((c1 | c2 | c3 | c4) >>> 24) == 0 || !place(graphics, x1, y1, x2, y2, x3, y3, x4, y4)) {
			return;
		}
		Region region = block(texture);
		boolean onSheet = region != Region.NONE;
		Batch batch = join(graphics, onSheet ? Region.class : Minecraft.getInstance().getTextureManager().getTexture(texture));
		if (batch == null) {
			return;
		}
		float left = u0 / textureWidth;
		float top = v0 / textureHeight;
		float right = u1 / textureWidth;
		float bottom = v1 / textureHeight;
		if (onSheet) {
			left = region.u0 + left * (region.u1 - region.u0);
			right = region.u0 + right * (region.u1 - region.u0);
			top = region.v0 + top * (region.v1 - region.v0);
			bottom = region.v0 + bottom * (region.v1 - region.v0);
		}
		int k = batch.quad();
		batch.uv(k, left, top, right, top, right, bottom, left, bottom);
		batch.colors(k, c1, c2, c3, c4);
	}

	/** Where a block's picture lies on the sheet with all of them, 0..1. */
	private record Region(float u0, float v0, float u1, float v1) {
		static final Region NONE = new Region(0.0F, 0.0F, 0.0F, 0.0F);
	}

	/**
	 * Blocks are drawn from the game's own sheet of all block pictures: walls and floors made of different
	 * blocks then go into one batch instead of a new one at every change of block.
	 *
	 * @return {@link Region#NONE} if the texture is no still picture on that sheet
	 */
	private static Region block(Identifier texture) {
		Region known = BLOCKS.get(texture);
		if (known != null && blockSheet != null && blockSheet.getTextureView() == blockView) {
			return known;
		}
		String path = texture.getPath();
		if (!path.startsWith("textures/block/") || !path.endsWith(".png")) {
			BLOCKS.put(texture, Region.NONE);
			if (blockSheet == null) {
				findBlockSheet();
			}
			return Region.NONE;
		}
		if (blockSheet == null || blockSheet.getTextureView() != blockView) {
			// The first block, or the resource packs were loaded anew.
			BLOCKS.clear();
			if (!findBlockSheet()) {
				return Region.NONE;
			}
		}
		TextureAtlasSprite sprite = blockSheet.getSprite(texture.withPath(path.substring("textures/".length(), path.length() - ".png".length())));
		Region region = sprite == blockSheet.missingSprite() || sprite.isAnimated() ? Region.NONE
				: new Region(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
		BLOCKS.put(texture, region);
		return region;
	}

	private static boolean findBlockSheet() {
		try {
			blockSheet = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
			blockView = blockSheet.getTextureView();
			blockTexture = TextureSetup.singleTexture(blockView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			return true;
		} catch (RuntimeException e) {
			// Not stitched yet.
			blockSheet = null;
			return false;
		}
	}

	// ----- Colours -----

	/** A colour multiplied with its own alpha, as the baked pictures are. */
	public static int premultiply(int argb) {
		int a = argb >>> 24;
		if (a == 255) {
			return argb;
		}
		int r = ((argb >> 16 & 0xFF) * a + 127) / 255;
		int g = ((argb >> 8 & 0xFF) * a + 127) / 255;
		int b = ((argb & 0xFF) * a + 127) / 255;
		return a << 24 | r << 16 | g << 8 | b;
	}

	/** A colour as light: it adds to what is below. The alpha is as good as none; none at all would not be drawn. */
	static int glow(int argb) {
		int color = premultiply(argb);
		return (color & 0xFFFFFF) == 0 ? 0 : color & 0xFFFFFF | 0x01000000;
	}

	// ----- Batches -----

	/** Puts the corners where the pose has them on the screen; false if the shape is wholly outside what is drawn. */
	private static boolean place(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
		Matrix3x2fc pose = graphics.pose();
		float m00 = pose.m00();
		float m01 = pose.m01();
		float m10 = pose.m10();
		float m11 = pose.m11();
		float m20 = pose.m20();
		float m21 = pose.m21();
		float ax = m00 * x1 + m10 * y1 + m20;
		float ay = m01 * x1 + m11 * y1 + m21;
		float bx = m00 * x2 + m10 * y2 + m20;
		float by = m01 * x2 + m11 * y2 + m21;
		float cx = m00 * x3 + m10 * y3 + m20;
		float cy = m01 * x3 + m11 * y3 + m21;
		float dx = m00 * x4 + m10 * y4 + m20;
		float dy = m01 * x4 + m11 * y4 + m21;
		minX = Math.min(Math.min(ax, bx), Math.min(cx, dx));
		maxX = Math.max(Math.max(ax, bx), Math.max(cx, dx));
		minY = Math.min(Math.min(ay, by), Math.min(cy, dy));
		maxY = Math.max(Math.max(ay, by), Math.max(cy, dy));
		// Also false for NaN and infinite corners.
		if (!(maxX > minX && maxY > minY && maxX - minX < 1.0E6F && maxY - minY < 1.0E6F)) {
			return false;
		}
		C[0] = ax;
		C[1] = ay;
		C[2] = bx;
		C[3] = by;
		C[4] = cx;
		C[5] = cy;
		C[6] = dx;
		C[7] = dy;
		return true;
	}

	/**
	 * The batch the placed shape goes into.
	 *
	 * @param source an {@link Atlas.Page}, a texture, {@code Region.class} for the sheet of blocks, or null for a plain shape,
	 *               which fits any page
	 */
	private static Batch join(GuiGraphicsExtractor graphics, Object source) {
		if (STATE == null) {
			return null;
		}
		GuiRenderState state;
		ScreenRectangle scissor;
		try {
			state = (GuiRenderState) STATE.invokeExact(graphics);
			scissor = (ScreenRectangle) SCISSOR.invokeExact(graphics);
		} catch (Throwable e) {
			return null;
		}
		boolean clipped = scissor != null;
		if (!clipped) {
			scissor = new ScreenRectangle(0, 0, graphics.guiWidth(), graphics.guiHeight());
		}
		// Two clips that do not meet leave an empty one at 0, 0. The game crashes when it draws with that.
		if (scissor.width() <= 0 || scissor.height() <= 0 || maxX <= scissor.left() || minX >= scissor.right() || maxY <= scissor.top()
				|| minY >= scissor.bottom()) {
			return null;
		}
		Batch batch = open;
		if (batch != null && watched && batch.state == state && batch.clipped == clipped && (batch.scissor == scissor || batch.scissor.equals(scissor)) && batch.takes(source)
				&& !coveredBetween()) {
			return batch;
		}
		batch = FREE.isEmpty() ? new Batch() : FREE.remove(FREE.size() - 1);
		if (!batch.begin(state, scissor, clipped, source)) {
			FREE.add(batch);
			return null;
		}
		adding = true;
		try {
			state.addGuiElement(batch);
		} finally {
			adding = false;
		}
		if (LIVE.size() < 100_000) {
			LIVE.add(batch);
		}
		between = 0;
		open = batch;
		return batch;
	}

	/** Whether something drawn since the open batch lies under the placed shape. */
	private static boolean coveredBetween() {
		for (int i = 0, n = between * 4; i < n; i += 4) {
			if (minX < BETWEEN[i + 2] && maxX > BETWEEN[i] && minY < BETWEEN[i + 3] && maxY > BETWEEN[i + 1]) {
				return true;
			}
		}
		return false;
	}

	/** Many four-cornered shapes of one texture as one element of the GUI. */
	private static final class Batch implements GuiElementRenderState {
		private GuiRenderState state;
		private ScreenRectangle scissor;
		/** False if nothing clips it but the edge of the screen: a picture of another size has another edge. */
		private boolean clipped;
		private RenderPipeline pipeline;
		private TextureSetup texture;
		private Object source;
		private float whiteU;
		private float whiteV;
		private float[] xy = new float[64 * 8];
		private float[] uv = new float[64 * 8];
		private int[] color = new int[64 * 4];
		private int count;

		boolean begin(GuiRenderState state, ScreenRectangle scissor, boolean clipped, Object source) {
			this.state = state;
			this.scissor = scissor;
			this.clipped = clipped;
			this.count = 0;
			if (source == null || source instanceof Atlas.Page) {
				Atlas.Page page = source == null ? Atlas.common() : (Atlas.Page) source;
				texture = page.texture();
				if (texture == null) {
					return false;
				}
				this.source = page;
				pipeline = page.wet() ? WET : BAKED;
				whiteU = page.whiteU();
				whiteV = page.whiteV();
				return true;
			}
			if (source == Region.class) {
				this.source = source;
				pipeline = TEXTURED;
				texture = blockTexture;
				return true;
			}
			AbstractTexture plain = (AbstractTexture) source;
			this.source = plain;
			pipeline = TEXTURED;
			texture = TextureSetup.singleTexture(plain.getTextureView(), plain.getSampler());
			return true;
		}

		/** Plain shapes go into any page that is not paint: each has a white spot. */
		boolean takes(Object other) {
			return other == null ? pipeline == BAKED && whiteU >= 0.0F : other == source;
		}

		int quad() {
			int k = count++;
			if (k * 8 >= xy.length) {
				xy = Arrays.copyOf(xy, xy.length * 2);
				uv = Arrays.copyOf(uv, uv.length * 2);
				color = Arrays.copyOf(color, color.length * 2);
			}
			System.arraycopy(C, 0, xy, k * 8, 8);
			return k;
		}

		void uv(int k, float u1, float v1, float u2, float v2, float u3, float v3, float u4, float v4) {
			int i = k * 8;
			uv[i] = u1;
			uv[i + 1] = v1;
			uv[i + 2] = u2;
			uv[i + 3] = v2;
			uv[i + 4] = u3;
			uv[i + 5] = v3;
			uv[i + 6] = u4;
			uv[i + 7] = v4;
		}

		void colors(int k, int c1, int c2, int c3, int c4) {
			int i = k * 4;
			color[i] = c1;
			color[i + 1] = c2;
			color[i + 2] = c3;
			color[i + 3] = c4;
		}

		void release() {
			state = null;
			scissor = null;
			texture = null;
			source = null;
			count = 0;
		}

		@Override
		public void buildVertices(VertexConsumer consumer) {
			for (int i = 0, n = count * 4; i < n; i++) {
				consumer.addVertex(xy[i * 2], xy[i * 2 + 1], 0.0F).setUv(uv[i * 2], uv[i * 2 + 1]).setColor(color[i]);
			}
		}

		@Override
		public RenderPipeline pipeline() {
			return pipeline;
		}

		@Override
		public TextureSetup textureSetup() {
			return texture;
		}

		@Override
		public ScreenRectangle scissorArea() {
			return clipped ? scissor : null;
		}

		/** Everything that may still join must fit, so the batch claims all of the drawn area. */
		@Override
		public ScreenRectangle bounds() {
			return scissor;
		}
	}
}
