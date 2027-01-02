package dev.rngdropfx.clips;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import dev.rngdropfx.RngDropFxClient;
import org.lwjgl.stb.STBIWriteCallback;
import org.lwjgl.stb.STBImage;
import org.lwjgl.stb.STBImageWrite;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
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

	/** Set once the JDK's own codec turned out not to work here (a Java without it): then Minecraft's library does it. */
	private static volatile boolean useStb;

	/** For the tests. */
	static void useStbForTest(boolean on) {
		useStb = on;
	}

	/** Compresses what was put into {@link #canvas}. */
	public byte[] encode(float jpegQuality) throws IOException {
		if (!useStb) {
			try {
				return encodeWithJava(jpegQuality);
			} catch (IOException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.warn("Clips: this Java cannot compress pictures; Minecraft's library does it", e);
				useStb = true;
				writer = null;
			}
		}
		return encodeWithStb(jpegQuality);
	}

	private byte[] encodeWithStb(float jpegQuality) throws IOException {
		int width = canvas.getWidth();
		int height = canvas.getHeight();
		int[] source = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
		ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
		ByteBuffer data = MemoryUtil.memAlloc(width * height * 3);
		try (STBIWriteCallback callback = STBIWriteCallback.create((context, bytes, size) -> {
			byte[] part = new byte[size];
			STBIWriteCallback.getData(bytes, size).get(part);
			out.write(part, 0, size);
		})) {
			for (int i = 0; i < width * height; i++) {
				int p = source[i];
				data.put(i * 3, (byte) (p >> 16)).put(i * 3 + 1, (byte) (p >> 8)).put(i * 3 + 2, (byte) p);
			}
			if (STBImageWrite.stbi_write_jpg_to_func(callback, 0L, width, height, 3, data, Math.round(jpegQuality * 100.0F)) == 0 || out.size() == 0) {
				throw new IOException("The picture could not be compressed");
			}
		} finally {
			MemoryUtil.memFree(data);
		}
		return out.toByteArray();
	}

	private byte[] encodeWithJava(float jpegQuality) throws IOException {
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
		if (!useStb) {
			try {
				return decodeWithJava(jpeg);
			} catch (LinkageError e) {
				RngDropFxClient.LOGGER.warn("Clips: this Java cannot read pictures; Minecraft's library does it", e);
				useStb = true;
			}
		}
		return decodeWithStb(jpeg);
	}

	private static Decoded decodeWithStb(byte[] jpeg) {
		ByteBuffer data = MemoryUtil.memAlloc(jpeg.length);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			data.put(jpeg).flip();
			IntBuffer width = stack.mallocInt(1);
			IntBuffer height = stack.mallocInt(1);
			ByteBuffer pixels = STBImage.stbi_load_from_memory(data, width, height, stack.mallocInt(1), 4);
			if (pixels == null) {
				return null;
			}
			try {
				int[] abgr = new int[width.get(0) * height.get(0)];
				pixels.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(abgr);
				return new Decoded(width.get(0), height.get(0), abgr);
			} finally {
				STBImage.stbi_image_free(pixels);
			}
		} finally {
			MemoryUtil.memFree(data);
		}
	}

	/** The same picture in another size, with black bars where the shapes differ; null if it cannot be read. */
	byte[] fit(byte[] jpeg, int width, int height, float jpegQuality) throws IOException {
		Decoded picture = decode(jpeg);
		if (picture == null) {
			return null;
		}
		double scale = Math.min((double) width / picture.width(), (double) height / picture.height());
		int w = Math.max(1, Math.min(width, (int) Math.round(picture.width() * scale)));
		int h = Math.max(1, Math.min(height, (int) Math.round(picture.height() * scale)));
		int[] scaled = new int[w * h];
		downscale(picture.abgr(), picture.width(), picture.height(), scaled, w, h, false);
		int[] target = canvas(width, height);
		java.util.Arrays.fill(target, 0);
		for (int y = 0; y < h; y++) {
			System.arraycopy(scaled, y * w, target, ((height - h) / 2 + y) * width + (width - w) / 2, w);
		}
		return encode(jpegQuality);
	}

	private static Decoded decodeWithJava(byte[] jpeg) throws IOException {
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
	 * Copies a picture (pixels {@code 0xAABBGGRR}; read back from the graphics card with the bottom row first)
	 * into a smaller one ({@code 0xRRGGBB}, top row first), averaging the pixels each target pixel covers.
	 */
	public static void downscale(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight,
			boolean bottomFirst) {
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
					int sourceRow = (bottomFirst ? sourceHeight - 1 - sy : sy) * sourceWidth;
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
