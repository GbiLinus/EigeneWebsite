package dev.rngdropfx.clips;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;

import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.Screenshot;

/**
 * Takes pictures of the finished frame, the same way Minecraft takes a screenshot: the graphics card
 * makes the frame as small as the clip will be, copies it into a buffer and reports when it is done, so
 * the game never waits for it. The picture is then compressed to JPEG on two background threads. When the
 * computer cannot keep up, pictures are skipped instead of slowing the game down.
 *
 * <p>Nothing that goes wrong ends the recording for good: after a short pause it starts anew, and if one way to read the
 * screen keeps failing (a driver or another mod in the way), the next {@link Way} is tried.
 */
final class FrameGrabber {
	/** Pictures that may be on their way at once (copying or compressing). */
	private static final int IN_FLIGHT = 4;
	/** So many failures in a row, and the next way is tried. */
	private static final int TRIES = 3;
	/** The graphics card has forgotten the pictures it was asked for when it says nothing for this long and this many frames. */
	private static final long LOST_NANOS = 4_000_000_000L;
	private static final int LOST_FRAMES = 40;

	/** How the screen is read. */
	enum Way {
		/** Made smaller on the graphics card, then copied. */
		SMALL,
		/** Copied as it is and made smaller by the processor. */
		WHOLE,
		/** Minecraft's own screenshot. */
		SCREENSHOT
	}

	private final FrameRing ring;
	private final SmallPicture small = new SmallPicture();
	/** The pictures on their way; one that is not in here any more was given up. */
	private final Set<Object> flights = ConcurrentHashMap.newKeySet();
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
	private final Set<String> logged = ConcurrentHashMap.newKeySet();
	private ExecutorService encoders;
	private int bufferWidth;
	private int bufferHeight;
	private long nextCapture;
	private volatile Way way = Way.SMALL;
	private volatile int failures;
	private volatile long pausedUntil = Long.MIN_VALUE;
	private volatile boolean startAnew;
	private volatile long lastSign;
	private volatile int framesSinceSign;
	/** For the tests: so many of the next pictures fail, or are never answered. */
	volatile int failNext;
	volatile int loseNext;

	FrameGrabber(FrameRing ring) {
		this.ring = ring;
	}

	/** Called at the end of every frame on the render thread. */
	void capture(RenderTarget frame, int fps, int maxHeight, float quality) {
		long now = System.nanoTime();
		if (startAnew) {
			startAnew = false;
			release();
		}
		if (now < pausedUntil) {
			return;
		}
		framesSinceSign++;
		long interval = 1_000_000_000L / Math.max(1, fps);
		if (now < nextCapture) {
			return;
		}
		// Keep an even rhythm; after a pause start again from now.
		nextCapture = now - nextCapture > interval * 2 ? now + interval : nextCapture + interval;
		if (frame == null || frame.getColorTexture() == null || frame.width <= 0 || frame.height <= 0) {
			return;
		}
		if (flights.size() >= IN_FLIGHT) {
			if (now - lastSign > LOST_NANOS && framesSinceSign > LOST_FRAMES) {
				trouble("the graphics card does not answer", null);
				return;
			}
			skipped.incrementAndGet();
			return;
		}
		if (flights.isEmpty()) {
			sign(now);
		}
		Object flight = new Object();
		try {
			if (failNext > 0) {
				failNext--;
				throw new IllegalStateException("on purpose, for the test");
			}
			if (loseNext > 0) {
				loseNext--;
				flights.add(flight);
				return;
			}
			if (way == Way.SCREENSHOT) {
				flights.add(flight);
				requested.incrementAndGet();
				Screenshot.takeScreenshot(frame, image -> screenshot(flight, image, now, maxHeight, quality));
				return;
			}
			// Only 8-bit RGBA can be read back; a frame in another format (shader packs) is drawn into one of those first.
			boolean plain = frame.getColorTexture().getFormat().blockSize() == 4;
			RenderTarget target = way == Way.SMALL ? small.of(frame, maxHeight, !plain) : frame;
			GpuTexture texture = target.getColorTexture();
			int blockSize = texture.getFormat().blockSize();
			if (blockSize != 4) {
				throw new IllegalStateException("the frame has " + blockSize + " bytes per pixel");
			}
			int width = target.width;
			int height = target.height;
			GpuBuffer buffer = takeBuffer(width, height, blockSize);
			if (buffer == null) {
				skipped.incrementAndGet();
				return;
			}
			flights.add(flight);
			requested.incrementAndGet();
			RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture, buffer, 0L,
					() -> readBack(flight, buffer, width, height, now, maxHeight, quality), 0);
		} catch (RuntimeException | LinkageError | OutOfMemoryError e) {
			flights.remove(flight);
			trouble("the screen cannot be read (" + way + ")", e);
		}
	}

	private void sign(long now) {
		lastSign = now;
		framesSinceSign = 0;
	}

	/** Something failed: what is on its way is given up, and after a pause the recording goes on, in the end in another way. */
	private synchronized void trouble(String what, Throwable e) {
		if (logged.add(what)) {
			RngDropFxClient.LOGGER.warn("Clips: {}; trying again", what, e);
		}
		int count = ++failures;
		if (count % TRIES == 0) {
			way = Way.values()[(way.ordinal() + 1) % Way.values().length];
			RngDropFxClient.LOGGER.info("Clips: the screen is now read as {}", way);
		}
		flights.clear();
		pausedUntil = System.nanoTime() + Math.min(10_000L, 200L * count) * 1_000_000L;
		startAnew = true;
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
	private void readBack(Object flight, GpuBuffer buffer, int width, int height, long nanos, int maxHeight, float quality) {
		readBack.incrementAndGet();
		sign(System.nanoTime());
		if (!flights.contains(flight)) {
			returnBuffer(buffer, width, height);
			return;
		}
		int[] pixels;
		try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
			pixels = pixels(width * height);
			ByteBuffer data = view.data().duplicate().order(ByteOrder.LITTLE_ENDIAN);
			data.asIntBuffer().get(pixels, 0, Math.min(pixels.length, data.remaining() / 4));
		} catch (RuntimeException | OutOfMemoryError e) {
			returnBuffer(buffer, width, height);
			trouble("a picture cannot be fetched from the graphics card", e);
			return;
		}
		returnBuffer(buffer, width, height);
		compress(flight, pixels, width, height, nanos, maxHeight, quality, true);
	}

	private void screenshot(Object flight, NativeImage image, long nanos, int maxHeight, float quality) {
		readBack.incrementAndGet();
		sign(System.nanoTime());
		int width;
		int height;
		int[] pixels;
		try (image) {
			if (!flights.contains(flight)) {
				return;
			}
			width = image.getWidth();
			height = image.getHeight();
			pixels = image.getPixelsABGR();
		} catch (RuntimeException | OutOfMemoryError e) {
			trouble("a screenshot cannot be read", e);
			return;
		}
		compress(flight, pixels, width, height, nanos, maxHeight, quality, false);
	}

	private void compress(Object flight, int[] pixels, int width, int height, long nanos, int maxHeight, float quality, boolean bottomFirst) {
		try {
			encoders().execute(() -> encode(flight, pixels, width, height, nanos, maxHeight, quality, bottomFirst));
		} catch (RuntimeException | OutOfMemoryError e) {
			trouble("no thread to compress pictures", e);
		}
	}

	private void returnBuffer(GpuBuffer buffer, int width, int height) {
		if (width == bufferWidth && height == bufferHeight && !buffer.isClosed() && allBuffers.contains(buffer)) {
			freeBuffers.addLast(buffer);
		} else {
			allBuffers.remove(buffer);
			if (!buffer.isClosed()) {
				buffer.close();
			}
		}
	}

	private void encode(Object flight, int[] pixels, int width, int height, long nanos, int maxHeight, float quality, boolean bottomFirst) {
		try {
			int[] size = JpegCodec.targetSize(width, height, maxHeight);
			JpegCodec codec = codecs.get();
			int[] canvas = codec.canvas(size[0], size[1]);
			JpegCodec.downscale(pixels, width, height, canvas, size[0], size[1], bottomFirst);
			ring.add(new EncodedFrame(nanos, codec.encode(quality), size[0], size[1]));
			encoded.incrementAndGet();
			failures = 0;
		} catch (OutOfMemoryError e) {
			ring.useLess();
			trouble("not enough memory, the clips keep fewer pictures", e);
		} catch (Exception | LinkageError e) {
			trouble("a picture cannot be compressed", e);
		} finally {
			pixelPool.offer(pixels);
			flights.remove(flight);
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

	/** Whether no picture has come for several tries; it goes on trying. */
	boolean failed() {
		return failures >= TRIES;
	}

	/** How the screen is read at the moment. */
	Way way() {
		return way;
	}

	/** Frees the buffers on the graphics card; called on the render thread when recording stops. */
	void release() {
		for (GpuBuffer buffer : freeBuffers) {
			buffer.close();
		}
		freeBuffers.clear();
		// Those still on their way are closed when they come back.
		allBuffers.clear();
		flights.clear();
		small.release();
		bufferWidth = 0;
		bufferHeight = 0;
		nextCapture = 0L;
	}
}
