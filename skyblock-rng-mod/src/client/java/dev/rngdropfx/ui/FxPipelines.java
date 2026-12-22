package dev.rngdropfx.ui;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

/** How the mod's own shapes are drawn: four corners with a place on one texture and a colour, and a shader. */
public final class FxPipelines {
	/** A picture as it is, times the corners' colour. */
	public static final RenderPipeline COPY = quads("copy", BlendFunction.TRANSLUCENT, null);

	private FxPipelines() {
	}

	/**
	 * @param name   of the pipeline, unique in the mod
	 * @param shader a fragment shader of the mod in {@code shaders/core}; null for the game's: texture times colour
	 */
	public static RenderPipeline quads(String name, BlendFunction blend, String shader) {
		return RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/" + name))
				.withBindGroupLayout(BindGroupLayouts.GLOBALS)
				.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
				.withVertexShader("core/position_tex_color")
				.withFragmentShader(shader == null ? Identifier.withDefaultNamespace("core/position_tex_color")
						: Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/" + shader))
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				.withColorTargetState(new ColorTargetState(blend))
				.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withCull(false)
				.build();
	}
}
