package dev.rngdropfx.clips;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;

import dev.rngdropfx.RngDropFxClient;

/**
 * Takes pictures of the finished frame, the same way Minecraft takes a screenshot: the graphics card
 * makes the frame as small as the clip will be, copies it into a buffer and reports when it is done, so
 * the game never waits for it. The picture is then compressed to JPEG on two background threads. When the
 * computer cannot keep up, pictures are skipped instead of slowing the game down.
 */
final class FrameGrabber {
	/** Pictures that may be on their way at once (copying or compressing). */
	private static final int IN_FLIGHT = 4;

	private final FrameRing ring;
	private final SmallPicture small = new SmallPicture();
	private final AtomicInteger inFlight = new AtomicInteger();
	private final AtomicInteger skipped = new AtomicInteger();
	/** Totals since the start, for the status line and tests: copies asked for, read back, compressed. */
	final AtomicInteger requested = new AtomicInteger();
	final AtomicInteger readBack = new AtomicInteger();
	final AtomicInteger encoded = new AtomicInteger();
	private final ArrayDeque<GpuBuffer> freeBuffers = new ArrayDeque<>();
	private final List<GpuBuffer> allBuffers = new ArrayList<>();
	private final ThreadLocal<JpegCodec> codecs = ThreadLocal.withInitial(JpegCodec::new);
	/** Pixel arrays are reused: a frame of a 720p clip is 4 MB, thirty times a second. */
	private final ConcurrentLinkedQueue<int[]> pixelPool = new ConcurrentLinkedQueue<>();
	private ExecutorService encoders;
	private int bufferWidth;
	private int bufferHeight;
	private long nextCapture;
	private volatile boolean failed;

	FrameGrabber(FrameRing ring) {
		this.ring = ring;
	}

	/** Called at the end of every frame on the render thread. */
	void capture(RenderTarget frame, int fps, int maxHeight, float quality) {
		if (failed) {
			return;
		}
		long now = System.nanoTime();
		long interval = 1_000_000_000L / Math.max(1, fps);
		if (now < nextCapture) {
			return;
		}
		// Keep an even rhythm; after a pause start again from now.
		nextCapture = now - nextCapture > interval * 2 ? now + interval : nextCapture + interval;
		if (frame.getColorTexture() == null || frame.width <= 0 || frame.height <= 0) {
			return;
		}
		if (inFlight.get() >= IN_FLIGHT) {
			skipped.incrementAndGet();
			return;
		}
		int blockSize = frame.getColorTexture().getFormat().blockSize();
		if (blockSize != 4) {
			// Only 8-bit RGBA frames are understood, the format Minecraft's screenshots use too.
			failed = true;
			RngDropFxClient.LOGGER.error("Clips: the frame has an unknown pixel format ({} bytes per pixel); recording stops", blockSize);
			return;
		}
		try {
			RenderTarget target = small.of(frame, maxHeight);
			GpuTexture texture = target.getColorTexture();
			int width = target.width;
			int height = target.height;
			GpuBuffer buffer = takeBuffer(width, height, blockSize);
			if (buffer == null) {
				skipped.incrementAndGet();
				return;
			}
			inFlight.incrementAndGet();
			requested.incrementAndGet();
			long nanos = now;
			RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture, buffer, 0L,
					() -> readBack(buffer, width, height, nanos, maxHeight, quality), 0);
		} catch (RuntimeException e) {
			failed = true;
			RngDropFxClient.LOGGER.error("Clips: the screen cannot be read; recording stops", e);
		}
	}

	private GpuBuffer takeBuffer(int width, int height, int blockSize) {
		if (width != bufferWidth || height != bufferHeight) {
			// The window changed size: buffers of the old size are closed once they come back.
			for (GpuBuffer old : freeBuffers) {
				old.close();
				allBuffers.remove(old);
			}
			freeBuffers.clear();
			bufferWidth = width;
			bufferHeight = height;
		}
		GpuBuffer buffer = freeBuffers.pollFirst();
		if (buffer == null && allBuffers.size() < IN_FLIGHT + 2) {
			buffer = RenderSystem.getDevice().createBuffer(() -> "RNG Drop FX clip frame", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST,
					(long) width * height * blockSize);
			allBuffers.add(buffer);
		}
		return buffer;
	}

	/** Runs on the render thread once the graphics card has copied the frame. */
	private void readBack(GpuBuffer buffer, int width, int height, long nanos, int maxHeight, float quality) {
		readBack.incrementAndGet();
		int[] pixels = pixels(width * height);
		try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
			ByteBuffer data = view.data().duplicate().order(ByteOrder.LITTLE_ENDIAN);
			data.asIntBuffer().get(pixels, 0, Math.min(pixels.length, data.remaining() / 4));
		} catch (RuntimeException e) {
			inFlight.decrementAndGet();
			returnBuffer(buffer, width, height);
			pixelPool.offer(pixels);
			skipped.incrementAndGet();
			return;
		}
		returnBuffer(buffer, width, height);
		try {
			encoders().execute(() -> encode(pixels, width, height, nanos, maxHeight, quality));
		} catch (RuntimeException e) {
			inFlight.decrementAndGet();
		}
	}

	private void returnBuffer(GpuBuffer buffer, int width, int height) {
		if (width == bufferWidth && height == bufferHeight && !buffer.isClosed()) {
			freeBuffers.addLast(buffer);
		} else {
			buffer.close();
			allBuffers.remove(buffer);
		}
	}

	private void encode(int[] pixels, int width, int height, long nanos, int maxHeight, float quality) {
		try {
			int[] size = JpegCodec.targetSize(width, height, maxHeight);
			JpegCodec codec = codecs.get();
			int[] canvas = codec.canvas(size[0], size[1]);
			JpegCodec.downscale(pixels, width, height, canvas, size[0], size[1]);
			ring.add(new EncodedFrame(nanos, codec.encode(quality), size[0], size[1]));
			encoded.incrementAndGet();
		} catch (Exception | LinkageError e) {
			if (!failed) {
				failed = true;
				RngDropFxClient.LOGGER.error("Clips: pictures cannot be compressed; recording stops", e);
			}
		} finally {
			pixelPool.offer(pixels);
			inFlight.decrementAndGet();
		}
	}

	private int[] pixels(int size) {
		int[] pixels;
		while ((pixels = pixelPool.poll()) != null) {
			if (pixels.length == size) {
				return pixels;
			}
		}
		return new int[size];
	}

	private synchronized ExecutorService encoders() {
		if (encoders == null) {
			AtomicInteger number = new AtomicInteger();
			encoders = new ThreadPoolExecutor(2, 2, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), runnable -> {
				Thread thread = new Thread(runnable, "RNG Drop FX clip encoder " + number.incrementAndGet());
				thread.setDaemon(true);
				thread.setPriority(Thread.NORM_PRIORITY - 1);
				return thread;
			});
		}
		return encoders;
	}

	/** Pictures skipped because the computer could not keep up, since the last call. */
	int takeSkipped() {
		return skipped.getAndSet(0);
	}

	/** How many pictures the graphics card made smaller; for the tests. */
	int shrunk() {
		return small.count();
	}

	boolean failed() {
		return failed;
	}

	/** Frees the buffers on the graphics card; called on the render thread when recording stops. */
	void release() {
		for (GpuBuffer buffer : freeBuffers) {
			buffer.close();
			allBuffers.remove(buffer);
		}
		freeBuffers.clear();
		small.release();
		bufferWidth = 0;
		bufferHeight = 0;
		nextCapture = 0L;
	}
}
