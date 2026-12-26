package dev.rngdropfx.fx;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.resources.Identifier;

/**
 * One step of a film: a shader that reads one whole picture and writes another.
 *
 * <p>The step has no corners and no colours of its own. What it must know, such as how bright to make the picture, are
 * up to four numbers that go to the shader as numbers (see {@code FilmNumbers} in {@code shaders/core/cine_*.fsh}).
 * They used to travel as the colour of the picture's corners. A computer that shows the finished film in that colour
 * instead of reading the numbers leaves half of the red, all of the green and none of the blue: that is most likely the
 * green veil some players saw over the films. It could only be brought about here by breaking the shaders on purpose.
 */
final class FilmPass {
	private static final BindGroupLayout NUMBERS = BindGroupLayout.builder().withUniform("FilmNumbers", UniformType.UNIFORM_BUFFER).withSampler("Sampler0").build();
	/** Four numbers of a shader take this many bytes. */
	private static final int SIZE = 16;
	/** A film has about a dozen steps; there is room for more if one needs it. */
	private static final int STEPS = 32;

	private static DynamicUniformStorage<Numbers> storage;
	private static final List<FilmPass> ALL = new ArrayList<>();

	private record Numbers(float x, float y, float z, float w) implements DynamicUniformStorage.DynamicUniform {
		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer).putVec4(x, y, z, w);
		}
	}

	private final String name;
	final RenderPipeline pipeline;
	/** Of the pictures it writes. */
	final GpuFormat format;

	/**
	 * @param name  of the fragment shader in {@code shaders/core}
	 * @param blend how the result is laid over what the other picture already holds, or null to replace it
	 */
	FilmPass(String name, BlendFunction blend) {
		this(name, name, blend, GpuFormat.RGBA8_UNORM);
	}

	/**
	 * @param name   of the step itself, if its shader is used by several
	 * @param shader of the fragment shader in {@code shaders/core}
	 * @param format of the pictures it writes
	 */
	FilmPass(String name, String shader, BlendFunction blend, GpuFormat format) {
		this.name = name;
		this.format = format;
		pipeline = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "pipeline/" + name))
				.withBindGroupLayout(BindGroupLayouts.GLOBALS)
				.withVertexShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/film"))
				.withFragmentShader(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "core/" + shader))
				.withBindGroupLayout(NUMBERS)
				.withColorTargetState(new ColorTargetState(Optional.ofNullable(blend), format, ColorTargetState.WRITE_ALL))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withCull(false)
				.build();
		ALL.add(this);
	}

	/** The steps of every stage that was loaded so far, for {@link FilmWarmUp}. */
	static List<FilmPass> all() {
		return List.copyOf(ALL);
	}

	/** Whether the graphics card took these shaders; a step it refused is left out, see {@link FilmStage#works}. */
	static boolean works(FilmPass... passes) {
		for (FilmPass pass : passes) {
			if (!FilmStage.works(pass.pipeline)) {
				return false;
			}
		}
		return true;
	}

	/** Does the step at once; never while a picture is being recorded that needs {@code to} as it was. */
	void run(RenderTarget from, RenderTarget to) {
		run(from, to, 0.0F, 0.0F, 0.0F, 0.0F);
	}

	void run(RenderTarget from, RenderTarget to, float x, float y, float z, float w) {
		if (storage == null) {
			storage = new DynamicUniformStorage<>("RNG Drop FX film numbers", SIZE, STEPS);
		}
		GpuBufferSlice numbers = storage.writeUniform(new Numbers(x, y, z, w));
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "RNG Drop FX " + name, to.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(pipeline);
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("FilmNumbers", numbers);
			pass.bindTexture("Sampler0", from.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.draw(3, 1, 0, 0);
		}
	}

	/** Call once after the last step of a film in a frame. */
	static void endFrame() {
		if (storage != null) {
			storage.endFrame();
		}
	}
}
