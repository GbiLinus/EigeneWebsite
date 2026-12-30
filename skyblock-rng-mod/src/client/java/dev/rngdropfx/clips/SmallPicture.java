package dev.rngdropfx.clips;

import java.util.Optional;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;

import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

/**
 * Makes the finished frame smaller on the graphics card before it is read back for a clip. The game's thread has to copy
 * what comes back: 15 MB from a window with 2560 × 1440 pixels, thirty times a second, but only 4 MB at the size of the clip.
 */
final class SmallPicture {
	private static final RenderPipeline SHRINK = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/clip_small"))
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withVertexShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/film"))
			.withFragmentShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/clip_small"))
			.withBindGroupLayout(BindGroupLayout.builder().withSampler("Sampler0").build())
			.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.withCull(false)
			.build();

	private RenderTarget small;
	/** Whether the graphics card took the shader; null until it was asked. */
	private Boolean works;
	private int count;

	/**
	 * The frame at the size of a clip, or the frame itself if it is no bigger or the graphics card cannot do it. Render thread.
	 *
	 * @param always also if it is no bigger: its format cannot be read back
	 */
	RenderTarget of(RenderTarget frame, int maxHeight, boolean always) {
		if (frame.height <= maxHeight && !always || frame.getColorTextureView() == null || !works()) {
			return frame;
		}
		int[] size = JpegCodec.targetSize(frame.width, frame.height, maxHeight);
		if (small == null || small.width != size[0] || small.height != size[1]) {
			release();
			small = new TextureTarget("RNG Drop FX clip", size[0], size[1], false, GpuFormat.RGBA8_UNORM);
		}
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "RNG Drop FX clip", small.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(SHRINK);
			RenderSystem.bindDefaultUniforms(pass);
			pass.bindTexture("Sampler0", frame.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.draw(3, 1, 0, 0);
		}
		count++;
		return small;
	}

	private boolean works() {
		if (works == null) {
			works = RenderSystem.getDevice().precompilePipeline(SHRINK).isValid();
			if (!works) {
				RngDropFxClient.LOGGER.warn("The graphics card cannot make the pictures of clips smaller; the processor does it");
			}
		}
		return works;
	}

	int count() {
		return count;
	}

	void release() {
		if (small != null) {
			small.destroyBuffers();
			small = null;
		}
	}
}
