package dev.rngdropfx.ui;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;

/**
 * The pictures baked in Blender: single pictures (a soft glow, light rays, a drop of paint) and flipbooks
 * (a splash, an explosion), packed onto a few picture sheets. The scripts that make them are in the
 * {@code blender} folder of the project; {@code atlas.json} says where on the sheets each picture is.
 *
 * <p>The sheets hold colours already multiplied with their alpha, and each has a white spot, so {@link Paint}
 * can draw plain shapes from any of them. The common sheet is always there; a scene's own sheet is read in the
 * background when the scene is asked for, and given back to the graphics card some minutes after its last use.
 */
public final class Atlas {
	private static final String FOLDER = "/assets/rngdropfx/textures/baked/";
	/** The usage flags of the game's own pictures: written to and drawn from. */
	private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
	private static final long KEEP_NANOS = 180_000_000_000L;
	/** A painted set is as big as the screen: it goes soon after its film. */
	private static final long KEEP_PLATE_NANOS = 45_000_000_000L;

	/**
	 * A sheet comes in its full size, half and a quarter of it: a picture shown small is drawn from a smaller one, which
	 * is calmer to look at and less work.
	 */
	private static final int SIZES = 3;
	/** How long a frame may spend on handing a sheet to the graphics card, and how much goes over at once. */
	private static final long UPLOAD_NANOS = 2_500_000L;
	private static final int STRIP_BYTES = 1 << 20;

	private static final Map<String, Page> PAGES = new HashMap<>();
	private static final Map<String, Flipbook> BOOKS = new HashMap<>();
	private static final Map<String, Plate> PLATES = new HashMap<>();
	private static final Page COMMON;
	/** Set once the sheet that everything uses was asked for. */
	private static boolean started;
	/** Whether the pipelines are ready. The game throws them away each time it reads its resources. */
	private static boolean warm;
	private static final ExecutorService READER = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX pictures");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});

	static {
		try (InputStream in = Atlas.class.getResourceAsStream(FOLDER + "atlas.json")) {
			if (in == null) {
				throw new IOException("atlas.json is missing");
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				read(JsonParser.parseReader(reader).getAsJsonObject());
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("The baked pictures could not be read", e);
		}
		COMMON = PAGES.computeIfAbsent("common", name -> new Page(name, 1, 1, 0.5F, 0.5F, false));
	}

	private Atlas() {
	}

	private static void read(JsonObject root) {
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("pages").entrySet()) {
			JsonObject page = entry.getValue().getAsJsonObject();
			int width = page.get("width").getAsInt();
			int height = page.get("height").getAsInt();
			Page sheet = new Page(entry.getKey(), width, height, 2.0F / width, 2.0F / height, page.has("wet"));
			sheet.photo = page.has("photo");
			sheet.within = !page.has("glows");
			PAGES.put(entry.getKey(), sheet);
		}
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("pictures").entrySet()) {
			JsonObject picture = entry.getValue().getAsJsonObject();
			Page page = PAGES.get(picture.get("page").getAsString());
			JsonArray size = picture.getAsJsonArray("size");
			float w = size.get(0).getAsInt();
			float h = size.get(1).getAsInt();
			JsonArray frames = picture.getAsJsonArray("frames");
			Sprite[] sprites = new Sprite[frames.size()];
			for (int i = 0; i < sprites.length; i++) {
				// Where it is on the sheet, how big, and where in the whole picture; the empty rest was cut away.
				JsonArray frame = frames.get(i).getAsJsonArray();
				int x = frame.get(0).getAsInt();
				int y = frame.get(1).getAsInt();
				int across = frame.get(2).getAsInt();
				int down = frame.get(3).getAsInt();
				int left = frame.get(4).getAsInt();
				int top = frame.get(5).getAsInt();
				// Half a texel inside, so the neighbour does not bleed in when the picture is stretched.
				sprites[i] = new Sprite(page, (x + 0.5F) / page.width, (y + 0.5F) / page.height, (x + across - 0.5F) / page.width,
						(y + down - 0.5F) / page.height, (left + 0.5F) / w, (top + 0.5F) / h, (left + across - 0.5F) / w, (top + down - 0.5F) / h);
			}
			BOOKS.put(entry.getKey(), new Flipbook(sprites));
		}
		if (root.has("plates")) {
			for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("plates").entrySet()) {
				Plate plate = Plate.read(entry.getKey(), entry.getValue().getAsJsonObject());
				PLATES.put(entry.getKey(), plate);
				PAGES.put("plate " + entry.getKey(), plate.picture.page());
				if (plate.cutout != null) {
					PAGES.put("cutout " + entry.getKey(), plate.cutout.page());
				}
			}
		}
	}

	/**
	 * One picture on a sheet.
	 *
	 * @param left what part of the picture is on the sheet, 0 to 1, with {@code top}, {@code right} and {@code bottom}: around it
	 *             the picture is empty
	 */
	public record Sprite(Page page, float u0, float v0, float u1, float v1, float left, float top, float right, float bottom) {
		/** A part of the picture, its corners from 0 to 1. */
		public Sprite piece(float fromX, float fromY, float toX, float toY) {
			float x0 = Math.max(fromX, left);
			float y0 = Math.max(fromY, top);
			float x1 = Math.max(x0, Math.min(toX, right));
			float y1 = Math.max(y0, Math.min(toY, bottom));
			float across = (u1 - u0) / (right - left);
			float down = (v1 - v0) / (bottom - top);
			return new Sprite(page, u0 + (x0 - left) * across, v0 + (y0 - top) * down, u0 + (x1 - left) * across, v0 + (y1 - top) * down,
					(x0 - fromX) / (toX - fromX), (y0 - fromY) / (toY - fromY), (x1 - fromX) / (toX - fromX), (y1 - fromY) / (toY - fromY));
		}
	}

	/** The pictures of a short film, in order; a single picture is a film of one. */
	public record Flipbook(Sprite[] frames) {
		private static final Flipbook NONE = new Flipbook(new Sprite[1]);

		/** The picture at {@code progress} 0 to 1 through the film; before and after, the first and the last. */
		public Sprite at(float progress) {
			int index = (int) (progress * frames.length);
			return frames[Math.max(0, Math.min(frames.length - 1, index))];
		}

		/** The picture of a film that starts over again and again, {@code cycles} films in. */
		public Sprite loop(float cycles) {
			float part = cycles - (float) Math.floor(cycles);
			return frames[Math.min(frames.length - 1, (int) (part * frames.length))];
		}

		/** The picture after {@link #loop}'s, and how far the film is on its way to it, 0 to 1. */
		Sprite next(float cycles) {
			return loop(cycles + 1.0F / frames.length);
		}

		float toNext(float cycles) {
			float at = (cycles - (float) Math.floor(cycles)) * frames.length;
			return at - (float) Math.floor(at);
		}

		public Sprite first() {
			return frames[0];
		}

		public int length() {
			return frames.length;
		}
	}

	/** The sheet with the pictures every scene uses. */
	static Page common() {
		return COMMON;
	}

	/** A picture that is one frame, by its name. Look it up once and keep it. */
	public static Sprite sprite(String name) {
		return book(name).first();
	}

	/** A flipbook by its name. Look it up once and keep it. */
	public static Flipbook book(String name) {
		Flipbook book = BOOKS.get(name);
		if (book == null) {
			RngDropFxClient.LOGGER.warn("There is no baked picture {}", name);
			BOOKS.put(name, Flipbook.NONE);
			return Flipbook.NONE;
		}
		return book;
	}

	/** Reads a scene's sheet in the background, so it is there when the scene needs it. */
	public static void prepare(String... pages) {
		for (String name : pages) {
			Page page = PAGES.get(name);
			if (page != null) {
				page.request();
			}
		}
	}

	/** A painted set by its name, or null. */
	public static Plate plate(String name) {
		return PLATES.get(name);
	}

	/**
	 * Reads painted sets in the background.
	 *
	 * @param pixels how wide the film is on the screen: for a small window half the size is enough, and looks cleaner
	 */
	public static void preparePlates(float pixels, String... names) {
		for (String name : names) {
			Plate plate = PLATES.get(name);
			if (plate != null) {
				plate.request(pixels * Plate.REACH < plate.picture.page().width * 0.55F);
			}
		}
	}

	/** Painted sets a film is showing or will show soon: they stay, and come back if they were taken away. */
	public static void keepPlates(String... names) {
		for (String name : names) {
			Plate plate = PLATES.get(name);
			if (plate != null) {
				plate.keep();
			}
		}
	}

	/** Whether pictures are still being read. Used by the automated client test. */
	public static boolean busy() {
		for (Page page : PAGES.values()) {
			if (page.reading || page.decoded != null) {
				return true;
			}
		}
		return false;
	}

	static byte[] bytes(String file) throws IOException {
		try (InputStream in = Atlas.class.getResourceAsStream(FOLDER + file)) {
			if (in == null) {
				throw new IOException(file + " is missing");
			}
			return in.readAllBytes();
		}
	}

	/** Reads on the background thread. */
	static void read(Runnable job) {
		READER.execute(job);
	}

	/** Asks for the common sheet and takes back the sheets not used for long. Render thread. */
	public static void tick() {
		if (!started) {
			started = true;
			COMMON.request();
		}
		// The mod's own shaders can be compiled once the loading screen has gone, and have to be again after the next one.
		if (Minecraft.getInstance().gui.overlay() != null) {
			warm = false;
		} else if (!warm) {
			warm = true;
			Paint.warmUp();
		}
		long now = System.nanoTime();
		for (Page page : PAGES.values()) {
			if (page != COMMON && page.setup != null && now - page.usedAt > (page.plate == null ? KEEP_NANOS : KEEP_PLATE_NANOS)) {
				page.close();
			}
		}
	}

	/**
	 * Hands the next bit of a sheet that was read to the graphics card. A big sheet has 80 MB: all of it at once would hold
	 * up a frame, so it goes over in strips, for a short time in every frame. Render thread, once per frame.
	 */
	public static void frame() {
		for (Page page : PAGES.values()) {
			if (page.decoded != null) {
				page.upload(System.nanoTime() + UPLOAD_NANOS);
				return;
			}
		}
	}

	/** One picture sheet. */
	public static final class Page {
		private final String name;
		private final int width;
		private final int height;
		private final float whiteU;
		private final float whiteV;
		private final boolean wet;
		/** Kept as two JPEG pictures instead of a PNG: its colours and its cover. */
		private boolean photo;
		/** Whether no colour on it is brighter than its cover. */
		private boolean within;
		/** The painted set it belongs to, which reads it; null for a sheet. */
		private Plate plate;
		/** Whether it was read at half its size. */
		private boolean halved;
		/** The picture that was read, and after it the same picture at half and at a quarter of its size. */
		private volatile NativeImage[] decoded;
		/** How far the picture is on the graphics card: the size it is at, and the rows of that size that are there. */
		private int sentSizes;
		private int sentRows;
		private volatile boolean reading;
		private volatile boolean failed;
		private GpuTexture texture;
		private GpuTextureView view;
		private TextureSetup setup;
		private long usedAt;

		Page(String name, int width, int height, Plate plate) {
			this(name, width, height, -1.0F, -1.0F, false);
			this.plate = plate;
		}

		private Page(String name, int width, int height, float whiteU, float whiteV, boolean wet) {
			this.name = name;
			this.width = width;
			this.height = height;
			this.whiteU = whiteU;
			this.whiteV = whiteV;
			this.wet = wet;
		}

		/** Whether it holds paint, which {@link Paint} colours with its own shader. */
		boolean wet() {
			return wet;
		}

		/** Whether plain shapes can be drawn from it: a painted set has no white spot. */
		boolean white() {
			return whiteU >= 0.0F;
		}

		int width() {
			return width;
		}

		int height() {
			return height;
		}

		float whiteU() {
			return whiteU;
		}

		float whiteV() {
			return whiteV;
		}

		/** Whether it should be read now, at this size; if so, it counts as being read. */
		boolean claim(boolean half) {
			usedAt = System.nanoTime();
			if (reading || failed || decoded != null || setup != null && (half || !halved)) {
				return false;
			}
			if (setup != null) {
				// It was read for a small window and is now shown big.
				close();
			}
			halved = half;
			reading = true;
			return true;
		}

		/** What the background thread made of it; null if it could not. */
		void deliver(NativeImage image) {
			decoded = image == null ? null : new NativeImage[] {image};
			failed = image == null;
			reading = false;
		}

		private void request() {
			if (plate != null) {
				plate.request(halved);
				return;
			}
			if (setup == null && decoded == null && !reading && !failed) {
				reading = true;
				READER.execute(() -> {
					try {
						decoded = decode();
					} catch (IOException | RuntimeException e) {
						failed = true;
						RngDropFxClient.LOGGER.error("The baked picture sheet {} could not be read", name, e);
					} finally {
						reading = false;
					}
				});
			}
		}

		private NativeImage[] decode() throws IOException {
			NativeImage[] sizes = new NativeImage[SIZES];
			sizes[0] = photo ? Pictures.sheet(bytes(name + ".jpg"), bytes(name + "_cover.jpg"), within) : NativeImage.read(bytes(name + ".png"));
			for (int i = 1; i < SIZES; i++) {
				sizes[i] = Pictures.halved(sizes[i - 1]);
			}
			return sizes;
		}

		/** Hands the picture to the graphics card, or as much of it as fits in until {@code deadline}; at least one strip. */
		private void upload(long deadline) {
			NativeImage[] sizes = decoded;
			if (sizes == null) {
				return;
			}
			if (setup != null) {
				release(sizes);
				return;
			}
			try {
				var device = RenderSystem.getDevice();
				if (texture == null) {
					sentSizes = 0;
					sentRows = 0;
					texture = device.createTexture(() -> "RNG Drop FX " + name, USAGE, GpuFormat.RGBA8_UNORM, sizes[0].getWidth(), sizes[0].getHeight(), 1, sizes.length);
				}
				do {
					NativeImage size = sizes[sentSizes];
					int row = size.getWidth() * 4;
					int rows = Math.min(size.getHeight() - sentRows, Math.max(1, STRIP_BYTES / row));
					java.nio.ByteBuffer strip = org.lwjgl.system.MemoryUtil.memByteBuffer(size.getPointer() + (long) sentRows * row, rows * row);
					device.createCommandEncoder().writeToTexture(texture, strip, sentSizes, 0, 0, sentRows, size.getWidth(), rows);
					sentRows += rows;
					if (sentRows >= size.getHeight()) {
						sentRows = 0;
						sentSizes++;
					}
				} while (sentSizes < sizes.length && System.nanoTime() < deadline);
				if (sentSizes < sizes.length) {
					return;
				}
				view = device.createTextureView(texture);
				setup = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, sizes.length > 1));
				usedAt = System.nanoTime();
				if (wet) {
					Paint.warmUpWet();
				}
			} catch (RuntimeException e) {
				failed = true;
				if (texture != null && setup == null) {
					texture.close();
					texture = null;
				}
				RngDropFxClient.LOGGER.error("The baked picture sheet {} could not be used", name, e);
			}
			release(sizes);
		}

		/** The picture is not needed in the memory any more. Giving back that much takes a moment, so another thread does it. */
		private void release(NativeImage[] sizes) {
			decoded = null;
			READER.execute(() -> {
				for (NativeImage size : sizes) {
					size.close();
				}
			});
		}

		/** Counts as used now; false if it is not on the graphics card. */
		boolean keep() {
			usedAt = System.nanoTime();
			return setup != null;
		}

		/** Whether it was read at half its size. */
		boolean halved() {
			return halved;
		}

		/** Whether its pictures can be drawn already. */
		public boolean ready() {
			return setup != null;
		}

		/** The sheet for drawing, or null while it is still being read. The common sheet is read at once if it must be. */
		TextureSetup texture() {
			if (setup != null) {
				usedAt = System.nanoTime();
				return setup;
			}
			if (this == COMMON && !failed) {
				try {
					if (decoded == null) {
						decoded = decode();
					}
					upload(Long.MAX_VALUE);
				} catch (IOException | RuntimeException e) {
					failed = true;
					RngDropFxClient.LOGGER.error("The baked picture sheet {} could not be read", name, e);
				}
				return setup;
			}
			request();
			return null;
		}

		private void close() {
			setup = null;
			view.close();
			texture.close();
			view = null;
			texture = null;
		}
	}
}
