package dev.rngdropfx.fx;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/**
 * A singularity in black nothing as one shader paints it ({@code shaders/core/cosmos.fsh}): a black hole that bends the
 * light around it, its ring of fire and the cloud of an explosion. Nothing of it is a picture, so it is sharp at every
 * size. The numbers of the scene travel with the corners of the rectangle.
 */
final class Cosmos {
	/** The tangent of what the camera sees above its middle. */
	static final float VIEW = 0.36F;
	/** How far the camera stands from the middle, in the units of the sizes here. */
	static final float FAR = 20.0F;
	/** Numbers that travel as whole ones are kept this fine. */
	private static final float FINE = 2048.0F;

	/** How much work goes into the picture: short ways through the bent space, one ray for each pixel, four of them. */
	static final int CHEAP = 0;
	static final int GOOD = 1;
	static final int FINE_RAYS = 2;

	static final VertexFormat FORMAT = VertexFormat.builder(0)
			.addAttribute(DefaultVertexFormat.POSITION_SEMANTIC_NAME, com.mojang.blaze3d.GpuFormat.RGB32_FLOAT)
			.addAttribute(DefaultVertexFormat.COLOR_SEMANTIC_NAME, com.mojang.blaze3d.GpuFormat.RGBA8_UNORM)
			.addAttribute(DefaultVertexFormat.UV0_SEMANTIC_NAME, com.mojang.blaze3d.GpuFormat.RG32_FLOAT)
			.addAttribute(DefaultVertexFormat.UV1_SEMANTIC_NAME, com.mojang.blaze3d.GpuFormat.RG16_SINT)
			.addAttribute(DefaultVertexFormat.UV2_SEMANTIC_NAME, com.mojang.blaze3d.GpuFormat.RG16_SINT)
			.addAttribute(DefaultVertexFormat.LINE_WIDTH_SEMANTIC_NAME, com.mojang.blaze3d.GpuFormat.R32_FLOAT)
			.build();

	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/cosmos"))
			.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
			.withVertexShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/cosmos"))
			.withFragmentShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/cosmos"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withVertexBinding(0, FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.build();

	/** For {@link FilmWarmUp}. */
	static RenderPipeline shader() {
		return PIPELINE;
	}

	/** The hole's radius; how far the camera looks down on the ring and how far it has gone around it (radians). */
	float size;
	float down;
	float around;
	/** The radius of the explosion's cloud. */
	float cloud;
	/** How bright the ring, how white, how bright the beams along its axis and how bright the cloud, 0 to 1. */
	float ring;
	float white;
	float beams;
	float light;
	/** How far the lens is zoomed in and how the camera is tilted (radians). */
	float zoom = 1.0F;
	float tilt;
	/** Where the middle is on the screen, and how many GUI units half the picture is high. */
	float x;
	float y;
	float half;

	/** How many GUI units a length around the middle takes up on the screen. */
	float unit() {
		return half * zoom / (VIEW * FAR);
	}

	/**
	 * Paints a rectangle of the screen.
	 *
	 * @param quality {@link #CHEAP}, {@link #GOOD} or {@link #FINE_RAYS}
	 */
	void draw(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float t, int quality) {
		float scale = VIEW / (half * zoom);
		float cos = (float) Math.cos(tilt);
		float sin = (float) Math.sin(tilt);
		float[] corners = {x0, y0, x0, y1, x1, y1, x1, y0};
		float[] rays = new float[8];
		for (int i = 0; i < 8; i += 2) {
			float dx = (corners[i] - x) * scale;
			float dy = (y - corners[i + 1]) * scale;
			rays[i] = cos * dx - sin * dy;
			rays[i + 1] = sin * dx + cos * dy;
		}
		int powers = byteOf(light) << 24 | byteOf(ring) << 16 | byteOf(white) << 8 | byteOf(beams);
		// The preview in the menu draws the film smaller: the corners go where the pose puts them.
		Matrix3x2f pose = new Matrix3x2f(graphics.pose());
		float left = Float.MAX_VALUE;
		float top = Float.MAX_VALUE;
		float right = -Float.MAX_VALUE;
		float bottom = -Float.MAX_VALUE;
		for (int i = 0; i < 8; i += 2) {
			Vector2f corner = pose.transformPosition(new Vector2f(corners[i], corners[i + 1]));
			corners[i] = corner.x;
			corners[i + 1] = corner.y;
			left = Math.min(left, corner.x);
			top = Math.min(top, corner.y);
			right = Math.max(right, corner.x);
			bottom = Math.max(bottom, corner.y);
		}
		int boundsX = (int) Math.floor(left);
		int boundsY = (int) Math.floor(top);
		ScreenRectangle bounds = new ScreenRectangle(boundsX, boundsY, (int) Math.ceil(right) - boundsX, (int) Math.ceil(bottom) - boundsY);
		float time = 1000.0F * quality + Math.max(0.0F, Math.min(999.0F, t));
		Paint.element(graphics, scissor -> new Element(corners, rays, fine(size), fine(down), fine(FxMath.wrap(around)), fine(cloud), powers,
				time, scissor, scissor == null ? bounds : bounds.intersection(scissor)));
	}

	private static int byteOf(float share) {
		return Math.round(255.0F * FxMath.clamp01(share));
	}

	static int fine(float number) {
		return Math.max(-32768, Math.min(32767, Math.round(number * FINE)));
	}

	private record Element(float[] corners, float[] rays, int size, int down, int around, int cloud, int powers, float time, ScreenRectangle scissorArea,
			ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			for (int i = 0; i < corners.length; i += 2) {
				consumer.addVertex(corners[i], corners[i + 1], 0.0F).setColor(powers).setUv(rays[i], rays[i + 1]).setUv1(size, down).setUv2(around, cloud)
						.setLineWidth(time);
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
