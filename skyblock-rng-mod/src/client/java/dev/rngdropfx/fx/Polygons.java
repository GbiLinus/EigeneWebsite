package dev.rngdropfx.fx;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

/**
 * Filled convex shapes as one GUI element each, with slanted edges drawn by the graphics card.
 *
 * <p>The GUI only knows axis-aligned rectangles, so shapes used to be drawn as a stack of thin
 * rows, hundreds of rectangles per shape. Each new GUI element is checked for overlap against the
 * ones before it, so a scene full of such shapes cost more and more time per element and the 3D
 * scenes dropped far below 45 frames per second. Here a shape is one element with its own corners.
 *
 * <p>The element is handed to the GUI's render state directly; the field it is kept in is read
 * once by reflection. Should that ever fail, {@link #polygon} returns false and the callers draw
 * the shape row by row as before.
 */
final class Polygons {
	/** The GUI's colour pipeline, but drawn whichever way round the corners go. */
	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/shape"))
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
			.withVertexShader("core/gui")
			.withFragmentShader("core/gui")
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.build();

	/** (GuiGraphicsExtractor) → GuiRenderState, or null if it could not be found. */
	private static final MethodHandle STATE;
	/** (GuiGraphicsExtractor) → the current scissor rectangle or null. */
	private static final MethodHandle SCISSOR;

	static {
		MethodHandle state = null;
		MethodHandle scissor = null;
		try {
			MethodHandles.Lookup lookup = MethodHandles.lookup();
			Field stateField = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
			stateField.setAccessible(true);
			Field stackField = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
			stackField.setAccessible(true);
			Method peek = stackField.getType().getDeclaredMethod("peek");
			peek.setAccessible(true);
			state = lookup.unreflectGetter(stateField)
					.asType(MethodType.methodType(GuiRenderState.class, GuiGraphicsExtractor.class));
			scissor = MethodHandles.filterReturnValue(lookup.unreflectGetter(stackField), lookup.unreflect(peek))
					.asType(MethodType.methodType(ScreenRectangle.class, GuiGraphicsExtractor.class));
		} catch (ReflectiveOperationException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Shapes are drawn row by row: the GUI render state is not reachable", e);
			state = null;
			scissor = null;
		}
		STATE = state;
		SCISSOR = scissor;
	}

	private Polygons() {
	}

	/**
	 * Fills the convex polygon with the given corners (in order around it) in the graphics' current
	 * pose, one colour throughout.
	 *
	 * @return false if shapes cannot be drawn this way; then draw it some other way
	 */
	static boolean polygon(GuiGraphicsExtractor graphics, float[] xs, float[] ys, int n, int argb) {
		if (STATE == null) {
			return false;
		}
		if ((argb >>> 24) == 0 || n < 3) {
			return true;
		}
		GuiRenderState state;
		ScreenRectangle scissor;
		try {
			state = (GuiRenderState) STATE.invokeExact(graphics);
			scissor = (ScreenRectangle) SCISSOR.invokeExact(graphics);
		} catch (Throwable e) {
			return false;
		}
		Matrix3x2f pose = new Matrix3x2f(graphics.pose());
		ScreenRectangle bounds = bounds(pose, xs, ys, n, scissor);
		if (bounds == null) {
			// Wholly outside the scissor (or the screen).
			return true;
		}
		state.addGuiElement(new Polygon(pose, fan(xs, ys, n), argb, scissor, bounds));
		return true;
	}

	/**
	 * Many small four-cornered shapes of one colour as one element: dots of a ring, sparks. The
	 * corners are x, y pairs, four corners per shape, in order around it.
	 *
	 * @param corners x, y pairs; only the first {@code count} shapes are drawn
	 * @return false if shapes cannot be drawn this way; then draw them some other way
	 */
	static boolean quads(GuiGraphicsExtractor graphics, float[] corners, int count, int argb) {
		if (STATE == null) {
			return false;
		}
		if ((argb >>> 24) == 0 || count <= 0) {
			return true;
		}
		GuiRenderState state;
		ScreenRectangle scissor;
		try {
			state = (GuiRenderState) STATE.invokeExact(graphics);
			scissor = (ScreenRectangle) SCISSOR.invokeExact(graphics);
		} catch (Throwable e) {
			return false;
		}
		int n = count * 4;
		float[] xs = new float[n];
		float[] ys = new float[n];
		for (int i = 0; i < n; i++) {
			xs[i] = corners[i * 2];
			ys[i] = corners[i * 2 + 1];
		}
		Matrix3x2f pose = new Matrix3x2f(graphics.pose());
		ScreenRectangle bounds = bounds(pose, xs, ys, n, scissor);
		if (bounds == null) {
			return true;
		}
		state.addGuiElement(new Polygon(pose, java.util.Arrays.copyOf(corners, n * 2), argb, scissor, bounds));
		return true;
	}

	/** A filled triangle; see {@link #polygon}. */
	static boolean triangle(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
		return polygon(graphics, new float[] {x1, x2, x3}, new float[] {y1, y2, y3}, 3, argb);
	}

	/** A filled four-cornered shape, corners in order around it; see {@link #polygon}. */
	static boolean quad(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4,
			int argb) {
		return polygon(graphics, new float[] {x1, x2, x3, x4}, new float[] {y1, y2, y3, y4}, 4, argb);
	}

	/**
	 * Splits a convex polygon into four-cornered pieces that share its first corner, as x, y pairs:
	 * (0, 1, 2, 3), (0, 3, 4, 5) and so on; a last piece of three corners repeats its last corner.
	 */
	static float[] fan(float[] xs, float[] ys, int n) {
		int pieces = (n - 1) / 2;
		float[] corners = new float[pieces * 8];
		int k = 0;
		for (int i = 1; i + 1 < n; i += 2) {
			int c = Math.min(i + 2, n - 1);
			int[] order = {0, i, i + 1, c};
			for (int index : order) {
				corners[k++] = xs[index];
				corners[k++] = ys[index];
			}
		}
		return corners;
	}

	/** The screen rectangle the polygon covers after the pose, cut to the scissor; null if nothing is left. */
	private static ScreenRectangle bounds(Matrix3x2fc pose, float[] xs, float[] ys, int n, ScreenRectangle scissor) {
		float minX = Float.MAX_VALUE;
		float minY = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		Vector2f point = new Vector2f();
		for (int i = 0; i < n; i++) {
			pose.transformPosition(xs[i], ys[i], point);
			minX = Math.min(minX, point.x);
			minY = Math.min(minY, point.y);
			maxX = Math.max(maxX, point.x);
			maxY = Math.max(maxY, point.y);
		}
		if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
			return null;
		}
		// Far beyond any screen: keep the numbers small.
		int x0 = (int) Math.floor(Math.max(-100000.0F, minX));
		int y0 = (int) Math.floor(Math.max(-100000.0F, minY));
		int x1 = (int) Math.ceil(Math.min(100000.0F, maxX));
		int y1 = (int) Math.ceil(Math.min(100000.0F, maxY));
		if (x1 <= x0 || y1 <= y0) {
			return null;
		}
		ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
		return scissor == null ? bounds : scissor.intersection(bounds);
	}

	/** One filled polygon, already split into four-cornered pieces. */
	private record Polygon(Matrix3x2fc pose, float[] corners, int color, ScreenRectangle scissorArea, ScreenRectangle bounds)
			implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			for (int i = 0; i < corners.length; i += 2) {
				consumer.addVertexWith2DPose(pose, corners[i], corners[i + 1]).setColor(color);
			}
		}

		@Override
		public RenderPipeline pipeline() {
			return PIPELINE;
		}

		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}
	}
}
