package dev.rngdropfx.items;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import com.mojang.blaze3d.platform.NativeImage;

import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Item pictures from the internet. They come from the public icon service of
 * <a href="https://sky.coflnet.com">sky.coflnet.com</a>, are stored in
 * {@code config/rngdropfx/icons/} and turned into textures the first time they are drawn.
 */
public final class IconTextures {
	private static final String ICON_URL = "https://sky.coflnet.com/static/icon/";
	/** Mojang's texture server: the skins behind player heads, by their hash. */
	private static final String SKIN_URL = "https://textures.minecraft.net/texture/";
	private static final int MAX_SIZE = 512;

	public enum State {
		LOADING, READY, FAILED
	}

	/** A downloaded picture. {@code texture} is only set when {@code state} is READY. */
	public record Icon(State state, Identifier texture, int width, int height) {
	}

	private static final Icon LOADING = new Icon(State.LOADING, null, 0, 0);
	private static final Icon FAILED = new Icon(State.FAILED, null, 0, 0);

	private static final Map<String, Icon> ICONS = new ConcurrentHashMap<>();
	/** Pictures that did not come because of the connection, and when to ask for them again. */
	private static final Map<String, Long> RETRY_AT = new ConcurrentHashMap<>();
	private static final long RETRY_NANOS = 180_000_000_000L;

	/** A picture that was read and waits for the graphics card. */
	private record Decoded(String id, NativeImage image) {
	}

	private static final java.util.Queue<Decoded> WAITING = new java.util.concurrent.ConcurrentLinkedQueue<>();
	/** How long a frame may spend on handing pictures over. */
	private static final long UPLOAD_NANOS = 1_000_000L;
	/** Reads pictures from the disk: a slow download must not hold up those that are there already. */
	private static final java.util.concurrent.ExecutorService READER = java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX icons");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});
	private static final long COUNT_NANOS = 5_000_000_000L;
	private static volatile int stored = -1;
	private static volatile boolean counting;
	private static long countedAt;

	private IconTextures() {
	}

	private static Path iconDir() {
		return SkyblockItemIndex.cacheDir().resolve("icons");
	}

	private static String fileName(String id) {
		return id.replaceAll("[^A-Za-z0-9_]", "_") + ".img";
	}

	/**
	 * The picture of a SkyBlock item. Starts the download the first time and returns
	 * LOADING until the picture is ready.
	 *
	 * @param allowDownload whether the picture may be fetched from the internet if it is not cached yet
	 */
	public static Icon get(String id, boolean allowDownload) {
		if (!ItemNames.isSafeId(id)) {
			return FAILED;
		}
		return load(id, ICON_URL + URLEncoder.encode(id, StandardCharsets.UTF_8), allowDownload);
	}

	/**
	 * The 64 × 64 skin of a player head, from Mojang's texture server, by the hash at the end of its
	 * texture URL. Stored with the item pictures; the same states as {@link #get}.
	 */
	public static Icon skin(String hash, boolean allowDownload) {
		if (hash == null || !hash.matches("[0-9a-f]{16,80}")) {
			return FAILED;
		}
		return load("skin_" + hash, SKIN_URL + hash, allowDownload);
	}

	private static Icon load(String id, String url, boolean allowDownload) {
		Icon icon = ICONS.get(id);
		if (icon != null) {
			Long again = icon.state() == State.FAILED ? RETRY_AT.get(id) : null;
			if (again == null || System.nanoTime() - again < 0L || !ICONS.replace(id, icon, LOADING)) {
				return icon;
			}
			RETRY_AT.remove(id);
			READER.execute(() -> read(id, url, allowDownload));
			return LOADING;
		}
		if (ICONS.putIfAbsent(id, LOADING) != null) {
			return ICONS.get(id);
		}
		READER.execute(() -> read(id, url, allowDownload));
		return LOADING;
	}

	/** Takes the picture from the disk, or hands it on to the download. */
	private static void read(String id, String url, boolean allowDownload) {
		Path file = iconDir().resolve(fileName(id));
		if (Files.isRegularFile(file)) {
			fetch(id, url, file);
		} else if (allowDownload) {
			Net.EXECUTOR.execute(() -> fetch(id, url, file));
		} else {
			// Remembered, so the disk is not checked again and again; forgetFailed() clears it.
			ICONS.put(id, FAILED);
		}
	}

	private static void fetch(String id, String url, Path file) {
		try {
			byte[] bytes;
			boolean kept = Files.isRegularFile(file);
			if (kept) {
				bytes = Files.readAllBytes(file);
			} else {
				bytes = Net.get(url);
			}
			NativeImage image;
			try {
				image = decode(bytes);
			} catch (IOException | RuntimeException e) {
				if (kept) {
					// Broken on the disk: away with it, so that it is loaded anew.
					Files.deleteIfExists(file);
				}
				throw e;
			}
			if (!kept) {
				store(file, bytes);
			}
			SkinTint.apply(id, image);
			WAITING.add(new Decoded(id, image));
		} catch (IOException | RuntimeException | LinkageError e) {
			RngDropFxClient.LOGGER.debug("No picture for {}: {}", id, e.toString());
			if (e instanceof IOException && !String.valueOf(e.getMessage()).startsWith("HTTP 4")) {
				RETRY_AT.put(id, System.nanoTime() + RETRY_NANOS);
			}
			ICONS.put(id, FAILED);
		}
	}

	private static void store(Path file, byte[] bytes) {
		try {
			stored = -1;
			Files.createDirectories(file.getParent());
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.write(temp, bytes);
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			// A full disk is no reason not to show the picture.
			RngDropFxClient.LOGGER.debug("Could not keep the picture {}: {}", file, e.toString());
		}
	}

	/** PNG is read directly; GIF and JPEG (some icons are animated GIFs) use their first frame. */
	static NativeImage decode(byte[] bytes) throws IOException {
		boolean png = bytes.length > 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
		if (png) {
			NativeImage image = NativeImage.read(bytes);
			if (image.getWidth() > MAX_SIZE || image.getHeight() > MAX_SIZE) {
				image.close();
				throw new IOException("Picture too large");
			}
			return image;
		}
		// Kept in its own class: it needs the java.desktop module, which is only loaded here.
		return ImageIoDecoder.decode(bytes, MAX_SIZE);
	}

	/**
	 * Hands pictures that were read to the graphics card. A page of the menu can ask for a hundred of them at once, so
	 * only as many as fit into a moment go over in one frame. Render thread, once per frame.
	 */
	public static void frame() {
		Decoded next = WAITING.poll();
		if (next == null) {
			return;
		}
		long deadline = System.nanoTime() + UPLOAD_NANOS;
		while (next != null) {
			upload(next.id(), next.image());
			next = System.nanoTime() < deadline ? WAITING.poll() : null;
		}
	}

	/** Runs on the render thread: GPU textures must be created there. */
	private static void upload(String id, NativeImage image) {
		try {
			String path = "icon/" + id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
			Identifier location = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, path);
			int width = image.getWidth();
			int height = image.getHeight();
			DynamicTexture texture = new DynamicTexture(() -> "RNG Drop FX icon " + id, image);
			Minecraft.getInstance().getTextureManager().register(location, texture);
			ICONS.put(id, new Icon(State.READY, location, width, height));
		} catch (RuntimeException e) {
			image.close();
			RngDropFxClient.LOGGER.warn("Picture for {} could not be loaded", id, e);
			ICONS.put(id, FAILED);
		}
	}

	/** Lets pictures that were missing be tried again, e.g. after downloads were switched on. */
	public static void forgetFailed() {
		ICONS.values().removeIf(icon -> icon.state() == State.FAILED);
	}

	public static int loadedCount() {
		int count = 0;
		for (Icon icon : ICONS.values()) {
			if (icon.state() == State.READY) {
				count++;
			}
		}
		return count;
	}

	/** Number of pictures stored on disk. The menu asks in every frame, so they are counted in the background and only now and then. */
	public static int cachedCount() {
		long now = System.nanoTime();
		if (!counting && (stored < 0 || now - countedAt > COUNT_NANOS)) {
			counting = true;
			countedAt = now;
			READER.execute(() -> {
				stored = countStored();
				counting = false;
			});
		}
		return Math.max(0, stored);
	}

	private static int countStored() {
		Path dir = iconDir();
		if (!Files.isDirectory(dir)) {
			return 0;
		}
		try (Stream<Path> files = Files.list(dir)) {
			return (int) files.filter(file -> file.getFileName().toString().endsWith(".img")).count();
		} catch (IOException e) {
			return 0;
		}
	}

	/** Forgets all pictures and deletes the files, so they are downloaded again. Render thread only. */
	public static void clear() {
		for (Icon icon : ICONS.values()) {
			if (icon.texture() != null) {
				Minecraft.getInstance().getTextureManager().release(icon.texture());
			}
		}
		ICONS.clear();
		for (Decoded waiting = WAITING.poll(); waiting != null; waiting = WAITING.poll()) {
			waiting.image().close();
		}
		stored = -1;
		Path dir = iconDir();
		if (!Files.isDirectory(dir)) {
			return;
		}
		try (Stream<Path> files = Files.list(dir)) {
			files.forEach(file -> {
				try {
					Files.deleteIfExists(file);
				} catch (IOException e) {
					RngDropFxClient.LOGGER.warn("Could not delete {}", file, e);
				}
			});
		} catch (IOException e) {
			RngDropFxClient.LOGGER.warn("Could not clear {}", dir, e);
		}
	}
}
