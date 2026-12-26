package dev.rngdropfx.clips;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Compresses screen pictures to JPEG and back, with the JDK's own codec. One instance per thread: it
 * keeps its picture buffer and writer between frames.
 */
public final class JpegCodec {
	private BufferedImage canvas;
	private ImageWriter writer;
	private ImageWriteParam param;
	private float quality = -1.0F;

	/** A picture buffer of this size to fill with {@code 0xRRGGBB} pixels, row by row from the top. */
	public int[] canvas(int width, int height) {
		if (canvas == null || canvas.getWidth() != width || canvas.getHeight() != height) {
			canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		}
		return ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
	}

	/** Compresses what was put into {@link #canvas}. */
	public byte[] encode(float jpegQuality) throws IOException {
		if (writer == null) {
			Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
			if (!writers.hasNext()) {
				throw new IOException("No JPEG writer in this Java");
			}
			writer = writers.next();
			param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
		}
		if (jpegQuality != quality) {
			quality = jpegQuality;
			param.setCompressionQuality(jpegQuality);
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
		// ImageIO's own streams would write every picture into a file first.
		try (ImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
			writer.setOutput(stream);
			writer.write(null, new IIOImage(canvas, null, null), param);
		}
		return out.toByteArray();
	}

	/**
	 * Decodes a JPEG picture into {@code 0xAABBGGRR} pixels, the order Minecraft's textures use.
	 *
	 * @return width, height and the pixels, or null if the picture cannot be read
	 */
	public static Decoded decode(byte[] jpeg) throws IOException {
		try (ImageInputStream stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(jpeg))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
			if (!readers.hasNext()) {
				return null;
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(stream, true, true);
				BufferedImage image = reader.read(0);
				int width = image.getWidth();
				int height = image.getHeight();
				int[] argb = image.getRGB(0, 0, width, height, null, 0, width);
				for (int i = 0; i < argb.length; i++) {
					int p = argb[i];
					argb[i] = 0xFF000000 | (p & 0xFF) << 16 | (p & 0xFF00) | (p >> 16 & 0xFF);
				}
				return new Decoded(width, height, argb);
			} finally {
				reader.dispose();
			}
		}
	}

	/** A decoded picture in {@code 0xAABBGGRR} pixels. */
	public record Decoded(int width, int height, int[] abgr) {
	}

	/**
	 * Copies a picture read back from the graphics card (pixels {@code 0xAABBGGRR}, bottom row first)
	 * into a smaller one ({@code 0xRRGGBB}, top row first), averaging the pixels each target pixel covers.
	 */
	public static void downscale(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight) {
		int[] x0 = new int[targetWidth];
		int[] x1 = new int[targetWidth];
		for (int x = 0; x < targetWidth; x++) {
			x0[x] = (int) ((long) x * sourceWidth / targetWidth);
			x1[x] = Math.max(x0[x] + 1, (int) ((long) (x + 1) * sourceWidth / targetWidth));
		}
		for (int y = 0; y < targetHeight; y++) {
			int y0 = (int) ((long) y * sourceHeight / targetHeight);
			int y1 = Math.max(y0 + 1, (int) ((long) (y + 1) * sourceHeight / targetHeight));
			int row = y * targetWidth;
			for (int x = 0; x < targetWidth; x++) {
				int r = 0;
				int g = 0;
				int b = 0;
				int n = 0;
				for (int sy = y0; sy < y1; sy++) {
					// The graphics card's picture starts with the bottom row.
					int sourceRow = (sourceHeight - 1 - sy) * sourceWidth;
					for (int sx = x0[x]; sx < x1[x]; sx++) {
						int p = source[sourceRow + sx];
						r += p & 0xFF;
						g += p >> 8 & 0xFF;
						b += p >> 16 & 0xFF;
						n++;
					}
				}
				target[row + x] = (r / n) << 16 | (g / n) << 8 | (b / n);
			}
		}
	}

	/** The size a clip is stored at: at most {@code maxHeight} tall, same shape, even width and height. */
	public static int[] targetSize(int width, int height, int maxHeight) {
		int targetHeight = Math.min(height, maxHeight);
		int targetWidth = (int) Math.round((double) width * targetHeight / height);
		return new int[] {Math.max(2, targetWidth & ~1), Math.max(2, targetHeight & ~1)};
	}
}
