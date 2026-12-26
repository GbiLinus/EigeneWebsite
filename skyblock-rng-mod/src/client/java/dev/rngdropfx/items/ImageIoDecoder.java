package dev.rngdropfx.items;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.mojang.blaze3d.platform.NativeImage;

/** Reads GIF and JPEG pictures with Java's ImageIO; only the first frame of a GIF is used. */
final class ImageIoDecoder {
	private ImageIoDecoder() {
	}

	static NativeImage decode(byte[] bytes, int maxSize) throws IOException {
		// From the memory: ImageIO would write the bytes into a file first.
		BufferedImage buffered = ImageIO.read(new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes)));
		if (buffered == null) {
			throw new IOException("Unknown picture format");
		}
		int width = buffered.getWidth();
		int height = buffered.getHeight();
		if (width <= 0 || height <= 0 || width > maxSize || height > maxSize) {
			throw new IOException("Bad picture size");
		}
		NativeImage image = new NativeImage(width, height, false);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				image.setPixel(x, y, buffered.getRGB(x, y));
			}
		}
		return image;
	}
}
