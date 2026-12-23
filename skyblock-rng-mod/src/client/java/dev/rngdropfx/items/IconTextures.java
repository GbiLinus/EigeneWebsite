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
			return icon;
		}
		Path file = iconDir().resolve(fileName(id));
		boolean cached = Files.isRegularFile(file);
		if (!cached && !allowDownload) {
			// Remembered, so the disk is not checked every frame; forgetFailed() clears it.
			ICONS.putIfAbsent(id, FAILED);
			return FAILED;
		}
		if (ICONS.putIfAbsent(id, LOADING) != null) {
			return ICONS.get(id);
		}
		Net.EXECUTOR.execute(() -> fetch(id, url, file));
		return LOADING;
	}

	private static void fetch(String id, String url, Path file) {
		try {
			byte[] bytes;
			if (Files.isRegularFile(file)) {
				bytes = Files.readAllBytes(file);
			} else {
				bytes = Net.get(url);
				Files.createDirectories(file.getParent());
				Path temp = file.resolveSibling(file.getFileName() + ".tmp");
				Files.write(temp, bytes);
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
			}
			NativeImage image = decode(bytes);
			SkinTint.apply(id, image);
			Minecraft.getInstance().execute(() -> upload(id, image));
		} catch (IOException | RuntimeException | LinkageError e) {
			RngDropFxClient.LOGGER.debug("No picture for {}: {}", id, e.toString());
			ICONS.put(id, FAILED);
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

	/** Number of pictures stored on disk. */
	public static int cachedCount() {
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
