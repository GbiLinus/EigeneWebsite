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

	private static final Map<String, Page> PAGES = new HashMap<>();
	private static final Map<String, Flipbook> BOOKS = new HashMap<>();
	private static final Page COMMON;
	private static boolean warm;
	private static final ExecutorService READER = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX pictures");
		thread.setDaemon(true);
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
			PAGES.put(entry.getKey(), new Page(entry.getKey(), width, height, 2.0F / width, 2.0F / height, page.has("wet")));
		}
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("pictures").entrySet()) {
			JsonObject picture = entry.getValue().getAsJsonObject();
			Page page = PAGES.get(picture.get("page").getAsString());
			int frames = picture.has("frames") ? picture.get("frames").getAsInt() : 1;
			int columns = picture.has("columns") ? picture.get("columns").getAsInt() : 1;
			int x = picture.get("x").getAsInt();
			int y = picture.get("y").getAsInt();
			int w = picture.get("w").getAsInt();
			int h = picture.get("h").getAsInt();
			int step = picture.has("step") ? picture.get("step").getAsInt() : 0;
			Sprite[] sprites = new Sprite[frames];
			for (int i = 0; i < frames; i++) {
				float left = x + (i % columns) * (w + step);
				float top = y + (i / columns) * (h + step);
				// Half a texel inside, so the neighbour does not bleed in when the picture is stretched.
				sprites[i] = new Sprite(page, (left + 0.5F) / page.width, (top + 0.5F) / page.height, (left + w - 0.5F) / page.width,
						(top + h - 0.5F) / page.height);
			}
			BOOKS.put(entry.getKey(), new Flipbook(sprites));
		}
	}

	/** One picture on a sheet. */
	public record Sprite(Page page, float u0, float v0, float u1, float v1) {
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

	/** Hands sheets that were read to the graphics card (one per call) and takes back those not used for long. Render thread. */
	public static void tick() {
		if (!warm) {
			warm = true;
			Paint.warmUp();
			COMMON.request();
		}
		boolean uploaded = false;
		long now = System.nanoTime();
		for (Page page : PAGES.values()) {
			if (!uploaded && page.decoded != null) {
				page.upload();
				uploaded = true;
			} else if (page != COMMON && page.setup != null && now - page.usedAt > KEEP_NANOS) {
				page.close();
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
		private volatile NativeImage decoded;
		private volatile boolean reading;
		private boolean failed;
		private GpuTexture texture;
		private GpuTextureView view;
		private TextureSetup setup;
		private long usedAt;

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

		float whiteU() {
			return whiteU;
		}

		float whiteV() {
			return whiteV;
		}

		private void request() {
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

		private NativeImage decode() throws IOException {
			try (InputStream in = Atlas.class.getResourceAsStream(FOLDER + name + ".png")) {
				if (in == null) {
					throw new IOException(name + ".png is missing");
				}
				return NativeImage.read(in);
			}
		}

		private void upload() {
			NativeImage image = decoded;
			decoded = null;
			if (image == null) {
				return;
			}
			try (image) {
				if (setup != null) {
					return;
				}
				var device = RenderSystem.getDevice();
				texture = device.createTexture(() -> "RNG Drop FX " + name, USAGE, GpuFormat.RGBA8_UNORM, image.getWidth(), image.getHeight(), 1, 1);
				view = device.createTextureView(texture);
				device.createCommandEncoder().writeToTexture(texture, image);
				setup = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
				usedAt = System.nanoTime();
				if (wet) {
					Paint.warmUpWet();
				}
			} catch (RuntimeException e) {
				failed = true;
				RngDropFxClient.LOGGER.error("The baked picture sheet {} could not be used", name, e);
			}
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
					upload();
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
