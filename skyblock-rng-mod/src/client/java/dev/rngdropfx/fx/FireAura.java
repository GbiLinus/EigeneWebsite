package dev.rngdropfx.fx;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;

/**
 * Sets an actor of the {@link CinemaStage} on fire ({@code shaders/core/fire_aura.fsh}): flames that start at the
 * actor's own outline and stream away from it. All places are in GUI units, on a stage that fills the picture.
 *
 * @param x        the middle of the actor
 * @param size     its size: the flames are drawn finer or coarser with it
 * @param reach    how far the flames go
 * @param way      where they go, in radians against the clock from the right
 * @param strength how bright they are, 0 to 1
 * @param t        seconds
 */
record FireAura(float x, float y, float size, float reach, float way, float strength, float t) {
	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/fire_aura"))
			.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/cosmos"))
			.withFragmentShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/fire_aura"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
			.withVertexBinding(0, Cosmos.FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.build();

	/**
	 * @param picture the actor alone on a clear picture as big as the one that is drawn
	 * @param over    false for the flames behind the actor, true for the few that lick over it
	 */
	void draw(GuiGraphicsExtractor graphics, TextureSetup picture, boolean over) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		// Beyond this there is nothing of it.
		float far = size * 1.5F + reach;
		int x0 = Math.max(0, (int) Math.floor(x - far));
		int y0 = Math.max(0, (int) Math.floor(y - far));
		int x1 = Math.min(width, (int) Math.ceil(x + far));
		int y1 = Math.min(height, (int) Math.ceil(y + far));
		if (x1 <= x0 || y1 <= y0 || strength <= 0.01F) {
			return;
		}
		float turn = way / ((float) Math.PI * 2.0F);
		int numbers = 0xFF000000 | Math.round(255.0F * (turn - (float) Math.floor(turn))) << 16 | Math.round(255.0F * FxMath.clamp01(strength)) << 8 | (over ? 255 : 0);
		ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
		Paint.element(graphics, scissor -> new Element(picture, bounds, width, height, Cosmos.fine(x / width), Cosmos.fine(1.0F - y / height),
				Cosmos.fine(size / height), Cosmos.fine(reach / height), numbers, t, scissor));
	}

	private record Element(TextureSetup textureSetup, ScreenRectangle bounds, float width, float height, int middleX, int middleY, int size, int reach, int numbers,
			float t, ScreenRectangle scissorArea) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
			corner(consumer, bounds.left(), bounds.top());
			corner(consumer, bounds.left(), bounds.bottom());
			corner(consumer, bounds.right(), bounds.bottom());
			corner(consumer, bounds.right(), bounds.top());
		}

		private void corner(VertexConsumer consumer, float x, float y) {
			consumer.addVertex(x, y, 0.0F).setColor(numbers).setUv(x / width, 1.0F - y / height).setUv1(middleX, middleY).setUv2(size, reach).setLineWidth(t);
		}

		@Override
		public RenderPipeline pipeline() {
			return PIPELINE;
		}
	}
}
