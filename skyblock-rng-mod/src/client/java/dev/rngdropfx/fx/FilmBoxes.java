package dev.rngdropfx.fx;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.DynamicUniformStorage;

/** What the films in real 3D have in common: the cube that every one of their boxes is, and the numbers their shaders read. */
final class FilmBoxes {
	/** Of the cube: where a corner is, from -1 to 1, and which way its side looks. */
	static final VertexFormat CUBE = VertexFormat.builder(0).addAttribute("Corner", GpuFormat.RGB32_FLOAT).addAttribute("Side", GpuFormat.RGB32_FLOAT).build();
	/** So many corners the cube has: two triangles on each of its sides. */
	static final int CORNERS = 36;

	/** A block of numbers for a shader. */
	record Block(float[] numbers) implements DynamicUniformStorage.DynamicUniform {
		@Override
		public void write(ByteBuffer buffer) {
			buffer.asFloatBuffer().put(numbers);
		}
	}

	private static GpuBuffer cube;

	private FilmBoxes() {
	}

	/** The corners of the cube on the graphics card. */
	static GpuBufferSlice cube() {
		if (cube == null) {
			cube = RenderSystem.getDevice().createBuffer(() -> "RNG Drop FX cube", GpuBuffer.USAGE_VERTEX, corners());
		}
		return cube.slice();
	}

	/** The six sides of a cube from -1 to 1 as twelve triangles: each corner's place and the way its side looks. */
	private static ByteBuffer corners() {
		ByteBuffer buffer = ByteBuffer.allocateDirect(CORNERS * 6 * Float.BYTES).order(ByteOrder.nativeOrder());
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

	/** A picture of this size: the one there is, made bigger or smaller if it must be, or a new one. */
	static TextureTarget sized(TextureTarget target, String name, int width, int height, boolean depth, GpuFormat format) {
		if (target == null) {
			return new TextureTarget("RNG Drop FX film " + name, width, height, depth, format);
		}
		if (target.width != width || target.height != height) {
			target.resize(width, height);
		}
		return target;
	}
}
