package dev.rngdropfx.ui;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import com.mojang.blaze3d.platform.NativeImage;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Reads JPEG pictures of the mod straight into the memory the graphics card is fed from. The game reads only PNG, and
 * a picture full of smoke is five times as big as a PNG; the JDK reads JPEG, but by way of many megabytes on the heap.
 * All pixels are {@code 0xAABBGGRR}.
 */
final class Pictures {
	private static final int WHITE = 4;

	private Pictures() {
	}

	/** A picture without transparency. */
	static NativeImage photo(byte[] jpeg) throws IOException {
		return read(jpeg, 4);
	}

	/**
	 * A picture sheet kept as two files: its colours, already multiplied with their cover, and the cover as a grey
	 * picture.
	 *
	 * @param within whether no colour may be brighter than its cover: true unless the sheet holds glowing things
	 */
	static NativeImage sheet(byte[] colors, byte[] cover, boolean within) throws IOException {
		NativeImage image = read(colors, 4);
		try (NativeImage grey = read(cover, 1)) {
			if (grey.getWidth() != image.getWidth() || grey.getHeight() != image.getHeight()) {
				throw new IOException("The cover has another size than its picture");
			}
			long to = image.getPointer();
			long from = grey.getPointer();
			long count = (long) image.getWidth() * image.getHeight();
			for (long i = 0; i < count; i++) {
				long at = to + i * 4;
				MemoryUtil.memPutInt(at, covered(MemoryUtil.memGetInt(at), MemoryUtil.memGetByte(from + i) & 0xFF, within));
			}
			// The white spot plain shapes are drawn from must be exactly white.
			for (int y = 0; y < WHITE; y++) {
				MemoryUtil.memSet(to + (long) y * image.getWidth() * 4, 0xFF, WHITE * 4L);
			}
			return image;
		} catch (IOException | RuntimeException e) {
			image.close();
			throw e;
		}
	}

	/** A colour with its cover. What JPEG leaves as a faint shimmer around things becomes nothing again. */
	static int covered(int color, int cover, boolean within) {
		int b = color >> 16 & 0xFF;
		int g = color >> 8 & 0xFF;
		int r = color & 0xFF;
		if (cover <= 3) {
			cover = 0;
			if (within || Math.max(r, Math.max(g, b)) <= 4) {
				return 0;
			}
		} else if (within) {
			b = Math.min(b, cover);
			g = Math.min(g, cover);
			r = Math.min(r, cover);
		}
		return cover << 24 | b << 16 | g << 8 | r;
	}

	/** Every four pixels become one. */
	static NativeImage halved(NativeImage image) {
		int width = image.getWidth();
		int w = width / 2;
		int h = image.getHeight() / 2;
		NativeImage out = new NativeImage(w, h, false);
		long from = image.getPointer();
		long to = out.getPointer();
		long row = width * 4L;
		for (int y = 0; y < h; y++) {
			long at = from + 2L * y * row;
			for (int x = 0; x < w; x++, at += 8, to += 4) {
				MemoryUtil.memPutInt(to, mean(MemoryUtil.memGetInt(at), MemoryUtil.memGetInt(at + 4), MemoryUtil.memGetInt(at + row), MemoryUtil.memGetInt(at + row + 4)));
			}
		}
		return out;
	}

	/** The middle of four colours, two channels at a time. */
	static int mean(int p, int q, int r, int s) {
		int even = (p & 0xFF00FF) + (q & 0xFF00FF) + (r & 0xFF00FF) + (s & 0xFF00FF) + 0x20002 >>> 2 & 0xFF00FF;
		int odd = (p >>> 8 & 0xFF00FF) + (q >>> 8 & 0xFF00FF) + (r >>> 8 & 0xFF00FF) + (s >>> 8 & 0xFF00FF) + 0x20002 >>> 2 & 0xFF00FF;
		return odd << 8 | even;
	}

	private static NativeImage read(byte[] jpeg, int channels) throws IOException {
		ByteBuffer source = MemoryUtil.memAlloc(jpeg.length);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			source.put(jpeg).flip();
			IntBuffer width = stack.mallocInt(1);
			IntBuffer height = stack.mallocInt(1);
			ByteBuffer pixels = STBImage.stbi_load_from_memory(source, width, height, stack.mallocInt(1), channels);
			if (pixels == null) {
				throw new IOException("Could not read a picture: " + STBImage.stbi_failure_reason());
			}
			return new NativeImage(channels == 1 ? NativeImage.Format.LUMINANCE : NativeImage.Format.RGBA, width.get(0), height.get(0), true,
					MemoryUtil.memAddress(pixels));
		} finally {
			MemoryUtil.memFree(source);
		}
	}
}
